package com.engcoach.attempts;

import com.engcoach.attempts.ToeicScoreEstimator.Estimate;
import com.engcoach.attempts.ToeicScoreEstimator.PartResult;
import com.engcoach.attempts.dto.ScoreResponses.AttemptScoreResponse;
import com.engcoach.attempts.dto.ScoreResponses.PartScore;
import com.engcoach.attempts.dto.ScoreResponses.PartStatsResponse;
import com.engcoach.common.AttemptAccessDeniedException;
import com.engcoach.common.AttemptNotFoundException;
import com.engcoach.parts.Question;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Điểm theo Part và điểm TOEIC quy đổi. Câu chưa trả lời tính là sai vì tổng số câu lấy từ bộ câu được giao
 * (cùng bộ câu mà phần chấm điểm dùng), không chỉ từ các câu đã lưu đáp án.
 */
@Service
public class AttemptStatsService {

    /** Chỉ Part đã có ít nhất chừng này câu mới được gọi là "yếu nhất", tránh kết luận từ một hai câu. */
    static final int MIN_QUESTIONS_FOR_WEAKEST = 5;

    private final AttemptRepository attemptRepository;
    private final AnswerRepository answerRepository;
    private final AttemptGradingService attemptGradingService;

    public AttemptStatsService(AttemptRepository attemptRepository, AnswerRepository answerRepository,
                               AttemptGradingService attemptGradingService) {
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.attemptGradingService = attemptGradingService;
    }

    @Transactional(readOnly = true)
    public AttemptScoreResponse scoreOfAttempt(Long userId, Long attemptId) {
        Attempt attempt = attemptRepository.findById(attemptId).orElseThrow(AttemptNotFoundException::new);
        if (!attempt.getUserId().equals(userId)) {
            throw new AttemptAccessDeniedException();
        }
        if (attempt.getStatus() != AttemptStatus.SUBMITTED) {
            return new AttemptScoreResponse(List.of(), new Estimate(null, null, null));
        }
        List<PartResult> results = partResults(attempt);
        return new AttemptScoreResponse(toScores(results), ToeicScoreEstimator.estimate(results));
    }

    @Transactional(readOnly = true)
    public PartStatsResponse statsOfUser(Long userId) {
        List<Attempt> attempts = attemptRepository
                .findByUserIdAndStatusOrderByStartedAtDesc(userId, AttemptStatus.SUBMITTED);
        Map<String, int[]> sums = new TreeMap<>();   // Part -> {đúng, tổng}
        Estimate latest = null;
        // Fixed number of queries however many attempts there are (follow-up to R9): the answers of every attempt
        // come in one query, and attempts with the same set of questions share one question query.
        Map<Long, List<Answer>> answersByAttempt = new HashMap<>();
        if (!attempts.isEmpty()) {
            answerRepository.findByAttemptIdIn(attempts.stream().map(Attempt::getId).toList())
                    .forEach(answer -> answersByAttempt.computeIfAbsent(answer.getAttemptId(), id -> new ArrayList<>())
                            .add(answer));
        }
        Map<String, List<Question>> assignedBySet = new HashMap<>();
        for (Attempt attempt : attempts) {
            List<Question> assigned = assignedBySet.get(assignedSetKey(attempt));
            if (assigned == null) {
                assigned = attemptGradingService.assignedQuestions(attempt);
                assignedBySet.put(assignedSetKey(attempt), assigned);
            }
            List<PartResult> results = partResults(attempt, assigned,
                    answersByAttempt.getOrDefault(attempt.getId(), List.of()));
            for (PartResult result : results) {
                int[] sum = sums.computeIfAbsent(result.part(), key -> new int[2]);
                sum[0] += result.correct();
                sum[1] += result.total();
            }
            if (latest == null) {
                Estimate estimate = ToeicScoreEstimator.estimate(results);
                if (estimate.total() != null) {
                    latest = estimate;     // bài mới nhất có đủ cả Listening và Reading
                }
            }
        }
        List<PartResult> all = new ArrayList<>();
        sums.forEach((part, sum) -> all.add(new PartResult(part, sum[0], sum[1])));
        List<PartScore> parts = toScores(all);
        return new PartStatsResponse(attempts.size(), parts, weakest(parts), latest);
    }

    /** Điểm theo từng Part của một bài đã nộp, theo thứ tự Part. */
    List<PartResult> partResults(Attempt attempt) {
        return partResults(attempt, attemptGradingService.assignedQuestions(attempt),
                answerRepository.findByAttemptId(attempt.getId()));
    }

    /**
     * Attempts that are given the same questions share them: a Part practice by its Part, a Test or mock test by
     * the Test and the chosen Parts. Any other attempt (mistake practice) is its own set.
     */
    private static String assignedSetKey(Attempt attempt) {
        if (attempt.getType() == AttemptType.PART_PRACTICE) {
            return "PART|" + attempt.getPart();
        }
        if ((attempt.getType() == AttemptType.TEST || attempt.getType() == AttemptType.MOCK_TEST)
                && attempt.getTestId() != null) {
            return attempt.getType() + "|" + attempt.getTestId() + "|" + attempt.getSelectedParts();
        }
        return "ATTEMPT|" + attempt.getId();
    }

    private List<PartResult> partResults(Attempt attempt, List<Question> assigned, List<Answer> answers) {
        Set<Long> correctIds = new HashSet<>();
        for (Answer answer : answers) {
            if (Boolean.TRUE.equals(answer.getIsCorrect())) {
                correctIds.add(answer.getQuestionId());
            }
        }
        Map<String, int[]> byPart = new TreeMap<>();
        for (Question question : assigned) {
            int[] sum = byPart.computeIfAbsent(question.getPart(), key -> new int[2]);
            sum[1]++;
            if (correctIds.contains(question.getId())) {
                sum[0]++;
            }
        }
        List<PartResult> results = new ArrayList<>();
        byPart.forEach((part, sum) -> results.add(new PartResult(part, sum[0], sum[1])));
        return results;
    }

    private static List<PartScore> toScores(List<PartResult> results) {
        return results.stream().filter(r -> r.total() > 0)
                .map(r -> PartScore.of(r.part(), r.correct(), r.total())).toList();
    }

    static String weakest(List<PartScore> parts) {
        PartScore weakest = null;
        for (PartScore part : parts) {
            if (part.total() < MIN_QUESTIONS_FOR_WEAKEST) continue;
            if (weakest == null || part.accuracyPercent() < weakest.accuracyPercent()) {
                weakest = part;
            }
        }
        return weakest == null ? null : weakest.part();
    }
}
