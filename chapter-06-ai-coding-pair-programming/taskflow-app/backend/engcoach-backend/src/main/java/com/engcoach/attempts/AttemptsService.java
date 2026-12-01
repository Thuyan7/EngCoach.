package com.engcoach.attempts;

import com.engcoach.ai.AnthropicExplanationService;
import com.engcoach.attempts.dto.AnswerResponse;
import com.engcoach.attempts.dto.AttemptDetailResponse;
import com.engcoach.attempts.dto.AttemptResponse;
import com.engcoach.attempts.dto.AttemptSummaryResponse;
import com.engcoach.attempts.dto.ExplanationResponse;
import com.engcoach.attempts.dto.QuestionView;
import com.engcoach.attempts.dto.SaveAnswerRequest;
import com.engcoach.attempts.dto.StartAttemptRequest;
import com.engcoach.attempts.dto.SubmitAttemptResponse;
import com.engcoach.common.AnswerNotFoundException;
import com.engcoach.common.AttemptAccessDeniedException;
import com.engcoach.common.AttemptNotFoundException;
import com.engcoach.common.AttemptNotSubmittedException;
import com.engcoach.common.AttemptNotInProgressException;
import com.engcoach.common.AttemptTimeExpiredException;
import com.engcoach.common.InvalidAnswerException;
import com.engcoach.common.ExplanationRetryNotAllowedException;
import com.engcoach.common.PartHasNoQuestionsException;
import com.engcoach.common.TestNotFoundException;
import com.engcoach.common.UnsupportedAttemptTypeException;
import com.engcoach.parts.Question;
import com.engcoach.parts.QuestionRepository;
import com.engcoach.tests.TestQuestion;
import com.engcoach.tests.TestQuestionRepository;
import com.engcoach.tests.QuestionGroup;
import com.engcoach.tests.QuestionGroupRepository;
import com.engcoach.tests.TestPart;
import com.engcoach.tests.TestPartRepository;
import com.engcoach.tests.ToeicTest;
import com.engcoach.tests.ToeicTestRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Slice S6a: starting a Part practice (or mock test) attempt, and
 * auto-saving one answer during it. Implements the 5 design decisions
 * approved for this slice (see SLICE-S6A-NOTES.md):
 *
 * 1. Resume-by-(user, type, part): starting an attempt first looks for an
 *    existing {@code IN_PROGRESS} one matching the same user/type/part and
 *    returns that instead of creating a duplicate.
 * 2. {@code chosenOption} requestBody on the auto-save endpoint.
 * 3. {@code POST /attempts} for a Part with zero questions is rejected
 *    (422) rather than creating an empty, unplayable attempt.
 * 4. Ownership check on the auto-save endpoint: the attempt must belong to
 *    the caller, else 403 — the first real enforcement of the ownership
 *    rule SecurityConfig/JwtProtectionTest flagged as deferred since S3.
 * 5. {@code Attempt.status} is the plain string {@code "IN_PROGRESS"} for
 *    now; no enum until a second status value ({@code SUBMITTED}, S8a)
 *    actually exists.
 *
 * Slice S7a adds {@link #getAttemptDetail}: resuming/inspecting an attempt
 * with its saved answers and server-computed remaining time (see
 * SLICE-S7A-NOTES.md for that slice's approved design decisions).
 *
 * Slice S8a adds {@link #submitAttempt}: grading. See SLICE-S8A-NOTES.md
 * for that slice's approved design decisions (raw-count score plus a
 * persisted totalQuestions, unanswered-counts-as-incorrect, idempotent
 * resubmission, MOCK_TEST's known limitation until S11). The grading
 * itself now lives in {@link AttemptGradingService} (moved there by S8b,
 * see below) — this class just orchestrates it.
 *
 * Slice S8b adds AI-generated explanations for wrong answers
 * (ADR-004/{@link AnthropicExplanationService}). See SLICE-S8B-NOTES.md
 * for that slice's approved design decisions. Key point: this class is
 * deliberately NOT {@code @Transactional} on {@link #submitAttempt} or
 * {@link #retryExplanation} anymore — both call out to the slow, external
 * Anthropic API, and holding a DB transaction open for that whole time
 * would tie up a connection for no reason (approved decision #2). All DB
 * writes those two methods need happen through {@link AttemptGradingService},
 * a separate bean whose own methods are each individually
 * {@code @Transactional} and short-lived.
 *
 * Slice S10a adds {@link #listHistory} and {@link #deleteAttempt}. See
 * SLICE-S10A-NOTES.md for that slice's approved design decisions
 * (history is SUBMITTED-only, most-recent-first by startedAt, delete is
 * not status-gated, Answer rows are deleted explicitly since Attempt/
 * Answer have no JPA cascade relationship).
 *
 * Slice S11 extends {@link #startAttempt} for {@code MOCK_TEST}: a fixed
 * 7200-second (2-hour) time limit (approved decision #4), and the same
 * "reject if the question set is empty" rule PART_PRACTICE already had,
 * generalized to "the whole bank is empty" (approved decision #3). See
 * SLICE-S11-NOTES.md. OQ-003 (exact timer-expiry behavior) stays
 * deliberately unresolved here (approved decision #5) — that's S12's.
 */
@Service
public class AttemptsService {

    /** S11 approved decision #4: TOEIC's real test duration, 2 hours. */
    static final int MOCK_TEST_TIME_LIMIT_SECONDS = 2 * 60 * 60;

    /** Questions in one mistake-practice session. */
    static final int MISTAKE_PRACTICE_SIZE = 30;

    private final AttemptRepository attemptRepository;
    private final AnswerRepository answerRepository;
    private final QuestionRepository questionRepository;
    private final AttemptGradingService attemptGradingService;
    private final AnthropicExplanationService explanationService;

    /** How long one submit may spend generating explanations in total (finding R2). */
    @org.springframework.beans.factory.annotation.Value("${engcoach.anthropic.submit-budget:20s}")
    private java.time.Duration submitBudget = java.time.Duration.ofSeconds(20);
    private final ToeicTestRepository toeicTestRepository;
    private final TestPartRepository testPartRepository;
    private final TestQuestionRepository testQuestionRepository;
    private final QuestionGroupRepository questionGroupRepository;
    private final MistakeService mistakeService;

    public AttemptsService(AttemptRepository attemptRepository,
                            AnswerRepository answerRepository,
                            QuestionRepository questionRepository,
                            AttemptGradingService attemptGradingService,
                            AnthropicExplanationService explanationService,
                            ToeicTestRepository toeicTestRepository, TestPartRepository testPartRepository,
                            TestQuestionRepository testQuestionRepository, QuestionGroupRepository questionGroupRepository,
                            MistakeService mistakeService) {
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.questionRepository = questionRepository;
        this.attemptGradingService = attemptGradingService;
        this.explanationService = explanationService;
        this.toeicTestRepository = toeicTestRepository;
        this.testPartRepository = testPartRepository;
        this.testQuestionRepository = testQuestionRepository;
        this.questionGroupRepository = questionGroupRepository;
        this.mistakeService = mistakeService;
    }

    @Transactional
    public AttemptResponse startAttempt(Long userId, StartAttemptRequest request) {
        AttemptType type = AttemptType.parse(request.getType());
        if (type == AttemptType.TEST) {
            return startSelectedTest(userId, request);
        }
        if (type == AttemptType.MISTAKE_PRACTICE) {
            return startMistakePractice(userId, request.getPart());
        }
        if (type != AttemptType.PART_PRACTICE && type != AttemptType.MOCK_TEST) {
            throw new UnsupportedAttemptTypeException();
        }
        String part = type == AttemptType.PART_PRACTICE ? request.getPart() : null;
        Attempt existing = attemptRepository
                .findFirstByUserIdAndTypeAndPartAndStatus(userId, type, part, AttemptStatus.IN_PROGRESS)
                .orElse(null);
        existing = resumable(userId, existing);
        if (existing != null) return AttemptResponse.from(existing);

        Long mockTestId = null;
        if (type == AttemptType.PART_PRACTICE) {
            if (!questionRepository.existsByPart(part)) throw new PartHasNoQuestionsException(part);
        } else {
            mockTestId = fixedMockTestId();
        }

        Integer timeLimitSeconds = type == AttemptType.MOCK_TEST ? MOCK_TEST_TIME_LIMIT_SECONDS : null;
        Attempt attempt = new Attempt(userId, type, part, AttemptStatus.IN_PROGRESS, Instant.now(), timeLimitSeconds,
                mockTestId, null);
        return AttemptResponse.from(attemptRepository.save(attempt));
    }

    /** Practice built from the learner's current mistakes (optionally only one Part). */
    private AttemptResponse startMistakePractice(Long userId, String part) {
        String partFilter = part == null || part.isBlank() ? null : part;
        Attempt existing = attemptRepository
                .findFirstByUserIdAndTypeAndPartAndStatus(userId, AttemptType.MISTAKE_PRACTICE, partFilter, AttemptStatus.IN_PROGRESS)
                .orElse(null);
        if (existing != null) return AttemptResponse.from(existing);

        List<Long> ids = mistakeService.practiceQuestionIds(userId, partFilter, MISTAKE_PRACTICE_SIZE);
        if (ids.isEmpty()) throw new PartHasNoQuestionsException();
        Attempt attempt = new Attempt(userId, AttemptType.MISTAKE_PRACTICE, partFilter, AttemptStatus.IN_PROGRESS, Instant.now());
        attempt.setQuestionIds(ids.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")));
        return AttemptResponse.from(attemptRepository.save(attempt));
    }

    private AttemptResponse startSelectedTest(Long userId, StartAttemptRequest request) {
        if (request.getTestId() == null || request.getParts() == null || request.getParts().isEmpty()) {
            throw new PartHasNoQuestionsException();
        }
        ToeicTest test = toeicTestRepository.findById(request.getTestId())
                .filter(ToeicTest::isPublished).orElseThrow(TestNotFoundException::new);
        List<TestPart> availableParts = testPartRepository.findByTestIdOrderBySortOrderAsc(test.getId());
        Set<String> requested = Set.copyOf(request.getParts());
        if (requested.size() != request.getParts().size()) throw new PartHasNoQuestionsException();
        List<String> selected = availableParts.stream().map(TestPart::getPart)
                .filter(requested::contains).toList();
        if (selected.isEmpty() || selected.size() != requested.size()) throw new PartHasNoQuestionsException();

        String selectedKey = String.join(",", selected);
        Attempt existing = attemptRepository.findFirstByUserIdAndTestIdAndSelectedPartsAndStatus(
                userId, test.getId(), selectedKey, AttemptStatus.IN_PROGRESS).orElse(null);
        existing = resumable(userId, existing);
        if (existing != null) return AttemptResponse.from(existing);

        List<TestQuestion> links = testQuestionRepository.findByTestIdOrderBySortOrderAsc(test.getId());
        Map<Long, Question> byId = new HashMap<>();
        questionRepository.findAllById(links.stream().map(TestQuestion::getQuestionId).toList())
                .forEach(question -> byId.put(question.getId(), question));
        long assignedCount = links.stream().map(link -> byId.get(link.getQuestionId()))
                .filter(java.util.Objects::nonNull)
                .filter(question -> selected.contains(question.getPart())).count();
        if (assignedCount == 0) throw new PartHasNoQuestionsException();

        int durationSeconds = availableParts.stream().filter(part -> selected.contains(part.getPart()))
                .mapToInt(TestPart::getDurationSeconds).sum();
        Attempt attempt = new Attempt(userId, AttemptType.TEST, null, AttemptStatus.IN_PROGRESS, Instant.now(),
                durationSeconds, test.getId(), selectedKey);
        return AttemptResponse.from(attemptRepository.save(attempt));
    }

    /**
     * Finding R8: a MOCK_TEST runs on one fixed Test, the published Test with the smallest id, instead of the
     * whole question bank. No published Test, or one without questions, means there is nothing to start (422).
     */
    private Long fixedMockTestId() {
        ToeicTest test = toeicTestRepository.findFirstByPublishedTrueOrderByIdAsc()
                .orElseThrow(PartHasNoQuestionsException::new);
        if (testQuestionRepository.findByTestIdOrderBySortOrderAsc(test.getId()).isEmpty()) {
            throw new PartHasNoQuestionsException();
        }
        return test.getId();
    }

    // Not @Transactional on purpose (finding R6): if two saves race, the loser's insert violates the
    // unique (attempt, question) constraint. Each repository call here is its own short transaction,
    // so that failure can be caught below and turned into an update of the winner's row.
    public AnswerResponse saveAnswer(Long userId, Long attemptId, Long questionId, SaveAnswerRequest request) {
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(AttemptNotFoundException::new);
        if (!attempt.getUserId().equals(userId)) {
            throw new AttemptAccessDeniedException();
        }
        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw new AttemptNotInProgressException();
        }
        // The mock-test deadline is enforced by the server, not only the UI.
        // Submitting remains allowed after expiry so already-saved answers can be graded.
        if (isTimeExpired(attempt, Instant.now())) {
            throw new AttemptTimeExpiredException();
        }

        Question question = questionRepository.findById(questionId)
                .orElseThrow(InvalidAnswerException::new);
        // Finding R8: a MOCK_TEST attempt with a Test accepts only that Test's questions. An attempt started
        // before R8 has no Test and keeps the old whole-bank behavior.
        boolean belongsToAttempt = (attempt.getType() == AttemptType.MOCK_TEST
                    && (attempt.getTestId() == null
                        || testQuestionRepository.existsByTestIdAndQuestionId(attempt.getTestId(), questionId)))
                || (attempt.getType() == AttemptType.PART_PRACTICE
                    && attempt.getPart() != null && attempt.getPart().equals(question.getPart())
                    && questionRepository.findPracticeSetByPart(attempt.getPart()).stream()
                        .anyMatch(item -> item.getId().equals(questionId)))
                || (attempt.getType() == AttemptType.TEST && attempt.getTestId() != null
                    && selectedParts(attempt).contains(question.getPart())
                    && testQuestionRepository.existsByTestIdAndQuestionId(attempt.getTestId(), questionId))
                || (attempt.getType() == AttemptType.MISTAKE_PRACTICE
                    && AttemptGradingService.parseQuestionIds(attempt).contains(questionId));
        if (!belongsToAttempt || !QuestionView.from(question).options().contains(request.getChosenOption())) {
            throw new InvalidAnswerException();
        }

        Answer answer = answerRepository.findByAttemptIdAndQuestionId(attemptId, questionId)
                .orElse(null);
        if (answer == null) {
            answer = new Answer(attemptId, questionId, request.getChosenOption());
        } else {
            answer.setChosenOption(request.getChosenOption());
        }
        answer.setAnsweredAt(Instant.now());
        try {
            answer = answerRepository.save(answer);
        } catch (DataIntegrityViolationException raced) {
            Answer existing = answerRepository.findByAttemptIdAndQuestionId(attemptId, questionId)
                    .orElseThrow(() -> raced);
            existing.setChosenOption(request.getChosenOption());
            existing.setAnsweredAt(Instant.now());
            answer = answerRepository.save(existing);
        }

        return AnswerResponse.from(answer);
    }

    /** Questions with the shared image, audio or passage of their group (from the first Test that contains them). */
    private List<QuestionView> viewsWithGroups(List<Question> set, boolean revealAnswers) {
        Map<Long, Long> groupIdByQuestion = new HashMap<>();
        testQuestionRepository.findByQuestionIdInOrderByTestIdAscSortOrderAsc(
                set.stream().map(Question::getId).toList())
                .forEach(link -> groupIdByQuestion.putIfAbsent(link.getQuestionId(), link.getGroupId()));
        Map<Long, QuestionGroup> groups = new HashMap<>();
        questionGroupRepository.findAllById(groupIdByQuestion.values().stream()
                .filter(java.util.Objects::nonNull).distinct().toList())
                .forEach(group -> groups.put(group.getId(), group));
        return set.stream().map(question -> {
            Long groupId = groupIdByQuestion.get(question.getId());
            return QuestionView.from(question, groupId == null ? null : groups.get(groupId), revealAnswers);
        }).toList();
    }

    /** A TEST, or a MOCK_TEST started since R8, takes its questions from a Test. */
    private boolean isTestBased(Attempt attempt) {
        return attempt.getTestId() != null
                && (attempt.getType() == AttemptType.TEST || attempt.getType() == AttemptType.MOCK_TEST);
    }

    /** A MOCK_TEST covers every Part of its Test; a TEST covers only the Parts the learner selected. */
    private boolean inSelectedParts(Attempt attempt, String part) {
        return attempt.getType() == AttemptType.MOCK_TEST || selectedParts(attempt).contains(part);
    }

    private List<String> selectedParts(Attempt attempt) {
        return attempt.getSelectedParts() == null || attempt.getSelectedParts().isBlank()
                ? List.of() : List.of(attempt.getSelectedParts().split(","));
    }

    /**
     * An unfinished attempt is resumed when the learner starts the same practice again, but not once its time has
     * run out: resuming it would open a test with no time left that is submitted at once. Such an attempt is graded
     * with the answers it already has and the caller starts a fresh one (null is returned).
     */
    private Attempt resumable(Long userId, Attempt existing) {
        if (existing == null) return null;
        if (isTimeExpired(existing, Instant.now())) {
            attemptGradingService.gradeAndPersist(userId, existing.getId());
            return null;
        }
        return existing;
    }

    private boolean isTimeExpired(Attempt attempt, Instant now) {
        Integer limitSeconds = attempt.getTimeLimitSeconds();
        return limitSeconds != null
                && !now.isBefore(attempt.getStartedAt().plusSeconds(limitSeconds));
    }

    /**
     * S7a: {@code GET /attempts/{id}}. Not gated on {@code status} —
     * approved design decision #3 — so it works for any attempt the caller
     * owns, not only {@code IN_PROGRESS} ones; limiting it to in-progress
     * attempts only, or to viewing submitted ones, is a later slice's call
     * (S10a), not a rule invented here.
     */
    @Transactional(readOnly = true)
    public AttemptDetailResponse getAttemptDetail(Long userId, Long attemptId) {
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(AttemptNotFoundException::new);
        if (!attempt.getUserId().equals(userId)) {
            throw new AttemptAccessDeniedException();
        }

        List<Answer> answers = answerRepository.findByAttemptId(attemptId);
        Long remainingSeconds = computeRemainingSeconds(attempt);

        // S7b: a PART_PRACTICE attempt's questions are every question of its
        // Part (the same set S8a grades against). S11: a MOCK_TEST's
        // questions are the whole bank (same "whatever grading uses, the
        // detail view shows" precedent, extended to MOCK_TEST now that it
        // has a real assigned question set too — approved S11 decision #1).
        boolean revealAnswers = attempt.getStatus() == AttemptStatus.SUBMITTED;
        List<QuestionView> questions;
        if (isTestBased(attempt)) {
            List<TestQuestion> links = testQuestionRepository.findByTestIdOrderBySortOrderAsc(attempt.getTestId());
            Map<Long, Question> byId = new HashMap<>();
            questionRepository.findAllById(links.stream().map(TestQuestion::getQuestionId).toList())
                    .forEach(question -> byId.put(question.getId(), question));
            List<TestQuestion> selectedLinks = links.stream().filter(link -> {
                Question question = byId.get(link.getQuestionId());
                return question != null && inSelectedParts(attempt, question.getPart());
            }).toList();
            Map<Long, QuestionGroup> groups = new HashMap<>();
            questionGroupRepository.findAllById(selectedLinks.stream().map(TestQuestion::getGroupId)
                    .filter(java.util.Objects::nonNull).toList()).forEach(group -> groups.put(group.getId(), group));
            questions = selectedLinks.stream().map(link -> QuestionView.from(byId.get(link.getQuestionId()),
                    link.getGroupId() == null ? null : groups.get(link.getGroupId()), revealAnswers)).toList();
        } else if (attempt.getType() == AttemptType.PART_PRACTICE && attempt.getPart() != null) {
            // Luyện theo Part dùng cùng bộ câu với phần chấm điểm; câu thuộc đề kèm nhóm để có ảnh/audio/đoạn văn chung.
            questions = viewsWithGroups(questionRepository.findPracticeSetByPart(attempt.getPart()), revealAnswers);
        } else if (attempt.getType() == AttemptType.MISTAKE_PRACTICE) {
            questions = viewsWithGroups(attemptGradingService.assignedQuestions(attempt), revealAnswers);
        } else {
            List<Question> assignedQuestions = attempt.getType() == AttemptType.MOCK_TEST
                    ? questionRepository.findAllByOrderByIdAsc() : List.of();
            questions = assignedQuestions.stream().map(question -> QuestionView.from(question, revealAnswers)).toList();
        }

        return AttemptDetailResponse.from(attempt, remainingSeconds, answers, questions);
    }

    /**
     * Approved S7a design decision #2: {@code null} when the attempt has no
     * {@code timeLimitSeconds} (every {@code PART_PRACTICE} attempt —
     * every {@code MOCK_TEST} attempt has one since S11) — "no limit" is
     * not the same as "0 seconds left." When a limit does exist, remaining
     * time is always computed server-side from {@code startedAt}, per
     * ADR-003: the client's own clock is never trusted. Floors at 0 and
     * never goes negative — what happens once it reaches 0 is OQ-003,
     * deliberately left to S12 (approved S11 decision #5).
     */
    private Long computeRemainingSeconds(Attempt attempt) {
        Integer timeLimitSeconds = attempt.getTimeLimitSeconds();
        if (timeLimitSeconds == null) {
            return null;
        }
        long elapsedSeconds = Duration.between(attempt.getStartedAt(), Instant.now()).getSeconds();
        return Math.max(0L, timeLimitSeconds - elapsedSeconds);
    }

    /**
     * {@code GET /attempts/{id}/result} (finding D3): the stored graded result of a SUBMITTED attempt, in
     * the same shape as the submit response. Read-only: it never grades and never calls the AI, so it can
     * be used to revisit a result. 404 unknown, 403 another user's, 409 not submitted yet.
     */
    @Transactional(readOnly = true)
    public SubmitAttemptResponse getResult(Long userId, Long attemptId) {
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(AttemptNotFoundException::new);
        if (!attempt.getUserId().equals(userId)) {
            throw new AttemptAccessDeniedException();
        }
        if (attempt.getStatus() != AttemptStatus.SUBMITTED) {
            throw new AttemptNotSubmittedException();
        }
        return SubmitAttemptResponse.from(attempt, answerRepository.findByAttemptId(attemptId));
    }

    /**
     * S8a: {@code POST /attempts/{id}/submit}. Approved S8a design
     * decision #4 (idempotent resubmission): once {@code status} is
     * {@code SUBMITTED}, grading never runs again — see
     * {@link AttemptGradingService#gradeAndPersist}. S8b: on the first,
     * real grading pass ({@code justGraded = true}), generates an
     * explanation for every wrong answer right after grading commits —
     * not inside the grading transaction itself (approved decision #2).
     * A resubmit of an already-SUBMITTED attempt (justGraded = false)
     * never re-generates explanations; that's what
     * {@link #retryExplanation} is for.
     */
    public SubmitAttemptResponse submitAttempt(Long userId, Long attemptId) {
        AttemptGradingService.GradingResult result = attemptGradingService.gradeAndPersist(userId, attemptId);

        if (result.justGraded()) {
            // Finding R2: once the time budget is spent the rest are left UNAVAILABLE
            // (the retry endpoint can fill them in) instead of making the user wait.
            long deadline = System.nanoTime() + submitBudget.toNanos();
            for (Answer answer : result.answers()) {
                if (Boolean.FALSE.equals(answer.getIsCorrect())) {
                    if (System.nanoTime() >= deadline) {
                        attemptGradingService.saveExplanationResult(
                                answer.getId(), null, Answer.EXPLANATION_STATUS_UNAVAILABLE);
                    } else {
                        generateAndSaveExplanation(answer);
                    }
                }
            }
        }

        List<Answer> freshAnswers = answerRepository.findByAttemptId(attemptId);
        return SubmitAttemptResponse.from(result.attempt(), freshAnswers);
    }

    /**
     * S8b: {@code POST /attempts/{id}/answers/{questionId}/retry-explanation}.
     * Approved design decision #5: only re-requests the explanation for
     * one specific answer, never re-scores the attempt — distinct from
     * resubmitting (S8a's idempotent {@link #submitAttempt}, which never
     * touches explanations past the first grading pass). Allowed only
     * when the attempt is already {@code SUBMITTED} and the targeted
     * answer's current {@code explanationStatus} is
     * {@code UNAVAILABLE} — retrying an answer that already has an
     * explanation, or one that was correct and never got one, is
     * rejected (409) rather than silently no-op'd, so the caller knows
     * its request didn't do what it may have expected.
     */
    public ExplanationResponse retryExplanation(Long userId, Long attemptId, Long questionId) {
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(AttemptNotFoundException::new);
        if (!attempt.getUserId().equals(userId)) {
            throw new AttemptAccessDeniedException();
        }
        if (attempt.getStatus() != AttemptStatus.SUBMITTED) {
            throw new ExplanationRetryNotAllowedException(
                    "Explanations can only be retried once the attempt has been submitted.");
        }

        Answer answer = answerRepository.findByAttemptIdAndQuestionId(attemptId, questionId)
                .orElseThrow(AnswerNotFoundException::new);
        if (!Answer.EXPLANATION_STATUS_UNAVAILABLE.equals(answer.getExplanationStatus())) {
            throw new ExplanationRetryNotAllowedException(
                    "Only an UNAVAILABLE explanation can be retried.");
        }

        generateAndSaveExplanation(answer);

        Answer refreshed = answerRepository.findByAttemptIdAndQuestionId(attemptId, questionId)
                .orElseThrow(AnswerNotFoundException::new);
        return ExplanationResponse.from(refreshed);
    }

    /**
     * Calls Anthropic (outside any DB transaction) for one answer, then
     * persists the result (success or UNAVAILABLE) through
     * {@link AttemptGradingService#saveExplanationResult} — its own short
     * transaction, per approved decision #2. If the underlying
     * {@code Question} can no longer be found (shouldn't normally happen),
     * degrades straight to UNAVAILABLE without attempting a call.
     */
    private void generateAndSaveExplanation(Answer answer) {
        Question question = questionRepository.findById(answer.getQuestionId()).orElse(null);
        if (question == null) {
            attemptGradingService.saveExplanationResult(
                    answer.getId(), null, Answer.EXPLANATION_STATUS_UNAVAILABLE);
            return;
        }

        Optional<String> explanation = explanationService.generateExplanation(
                question.getPrompt(), question.getOptions(), question.getCorrectOption(), answer.getChosenOption());

        if (explanation.isPresent()) {
            attemptGradingService.saveExplanationResult(
                    answer.getId(), explanation.get(), Answer.EXPLANATION_STATUS_OK);
        } else {
            attemptGradingService.saveExplanationResult(
                    answer.getId(), null, Answer.EXPLANATION_STATUS_UNAVAILABLE);
        }
    }

    /**
     * S10a: {@code GET /attempts}. Approved design decision #1: only
     * {@code SUBMITTED} attempts are listed (feature-specification.md §7:
     * "reflects all completed attempts") — an {@code IN_PROGRESS} attempt
     * is resumed via {@code POST /attempts}, not shown here. Approved
     * decision #2: most-recent-first by {@code startedAt}. Approved
     * decision #3: no pagination at this project's scale.
     */
    @Transactional(readOnly = true)
    public List<AttemptSummaryResponse> listHistory(Long userId) {
        return attemptRepository.findByUserIdAndStatusOrderByStartedAtDesc(userId, AttemptStatus.SUBMITTED)
                .stream()
                .map(AttemptSummaryResponse::from)
                .toList();
    }

    /**
     * S10a: {@code DELETE /attempts/{id}}. Approved decision #5: not
     * gated on {@code status} — any attempt the caller owns can be
     * deleted, {@code IN_PROGRESS} or {@code SUBMITTED}, same precedent
     * as S7a's {@code GET /attempts/{id}}. Approved decision #6: its
     * {@code Answer} rows are deleted first/explicitly, since
     * {@code Attempt}/{@code Answer} have no JPA cascade relationship
     * (software-architecture.md §3: "Deleting an Attempt cascades to its
     * Answer rows" — the cascade is implemented here, in application
     * code, not via a JPA annotation that doesn't exist on these
     * entities).
     */
    @Transactional
    public void deleteAttempt(Long userId, Long attemptId) {
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(AttemptNotFoundException::new);
        if (!attempt.getUserId().equals(userId)) {
            throw new AttemptAccessDeniedException();
        }

        answerRepository.deleteByAttemptId(attemptId);
        attemptRepository.delete(attempt);
    }
}
