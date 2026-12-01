package com.engcoach.attempts;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/**
 * Maps to the {@code Attempt} entity in
 * chapter-05-ai-for-software-design-architecture/design/data-model.mmd.
 * Fields: id, user_id, type, part, status, started_at,
 * time_limit_seconds, score, created_at.
 *
 * S6a scope only: writes {@code userId}, {@code type}, {@code part},
 * {@code status}, {@code startedAt}, {@code createdAt}. {@code status} is a
 * plain string ("IN_PROGRESS") for now, per the approved S6a design
 * decision — no enum yet, since "SUBMITTED" only appears at S8a and
 * introducing an enum for a single current value is premature. (S8a does
 * add the second value, {@link AttemptStatus#SUBMITTED}, but still as a plain
 * string — two concrete values still doesn't justify an enum on its own,
 * and changing representation is a larger, separate decision.)
 * {@code timeLimitSeconds} is mapped here because it's part of the
 * approved entity. S11 is the first slice to actually set it: every
 * {@code MOCK_TEST} attempt gets a fixed 7200-second (2-hour) limit at
 * creation (approved S11 design decision #4); {@code PART_PRACTICE}
 * stays untimed ({@code null}), unchanged.
 *
 * S8a adds {@code totalQuestions} — <strong>not</strong> part of the
 * original data-model.mmd ATTEMPT entity. Approved S8a design decision #4
 * ("submitting twice is a no-op — the second call returns the exact score
 * computed by the first, never recomputed") requires persisting the
 * denominator alongside {@code score} at submit time, because
 * recomputing it on a later call could disagree with the first call's
 * value (most concretely for MOCK_TEST, whose "total" was the count of
 * saved answers until S11 generalized grading to use the full question
 * bank for MOCK_TEST too, same as PART_PRACTICE already did — more
 * answers can still be saved after submission since this slice doesn't
 * block the auto-save endpoint post-submit). Logged here, and in
 * SLICE-S8A-NOTES.md and
 * data-model.mmd, as a small schema addition that follows the same
 * precedent as S4's PASSWORD_RESET_TOKEN addition during the Chapter 5
 * architecture review — a genuine gap the approved entity didn't cover,
 * filled with the minimum needed, not invented beyond it.
 */
@Entity
// Finding R7: every attempts query (history, resume, progress, streak) filters by user_id, most also by status.
@Table(name = "attempts", indexes = @Index(name = "idx_attempts_user_status", columnList = "user_id, status"))
public class Attempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    // P1: stored as the enum name in a plain varchar column (not a database ENUM), the same text as before.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false)
    private AttemptType type;

    @Column
    private String part;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false)
    private AttemptStatus status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "time_limit_seconds")
    private Integer timeLimitSeconds;

    @Column(name = "test_id")
    private Long testId;

    @Column(name = "selected_parts", length = 128)
    private String selectedParts;

    /** Comma-separated question ids for a MISTAKE_PRACTICE attempt, in the order they are shown. */
    @Column(name = "question_ids", length = 2000)
    private String questionIds;

    @Column
    private Integer score;

    @Column(name = "total_questions")
    private Integer totalQuestions;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Attempt() {
        // required by JPA
    }

    public Attempt(Long userId, AttemptType type, String part, AttemptStatus status, Instant startedAt) {
        this(userId, type, part, status, startedAt, null);
    }

    /**
     * S11: overload taking {@code timeLimitSeconds} directly, used by
     * {@code AttemptsService.startAttempt} for {@code MOCK_TEST} (approved
     * decision #4). The 5-arg constructor above still exists and now just
     * delegates here with {@code null} (untimed) — unchanged behavior for
     * every existing caller.
     */
    public Attempt(Long userId, AttemptType type, String part, AttemptStatus status, Instant startedAt,
                   Integer timeLimitSeconds) {
        this(userId, type, part, status, startedAt, timeLimitSeconds, null, null);
    }

    public Attempt(Long userId, AttemptType type, String part, AttemptStatus status, Instant startedAt,
                   Integer timeLimitSeconds, Long testId, String selectedParts) {
        this.userId = userId;
        this.type = type;
        this.part = part;
        this.status = status;
        this.startedAt = startedAt;
        this.timeLimitSeconds = timeLimitSeconds;
        this.testId = testId;
        this.selectedParts = selectedParts;
        this.createdAt = startedAt;
    }

    public String getQuestionIds() {
        return questionIds;
    }

    public void setQuestionIds(String questionIds) {
        this.questionIds = questionIds;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public AttemptType getType() {
        return type;
    }

    public String getPart() {
        return part;
    }

    public AttemptStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Integer getTimeLimitSeconds() {
        return timeLimitSeconds;
    }

    public Long getTestId() { return testId; }

    public String getSelectedParts() { return selectedParts; }

    public Integer getScore() {
        return score;
    }

    public Integer getTotalQuestions() {
        return totalQuestions;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * S8a: records the one-time grading result and flips
     * {@code status} to {@link AttemptStatus#SUBMITTED}. Package-private — only
     * {@link AttemptsService#submitAttempt} calls this, exactly once per
     * attempt (approved decision #4: a later submit call short-circuits in
     * the service before ever reaching here, so this method itself doesn't
     * need to guard against being called twice).
     */
    void markSubmitted(int score, int totalQuestions) {
        this.status = AttemptStatus.SUBMITTED;
        this.score = score;
        this.totalQuestions = totalQuestions;
    }
}
