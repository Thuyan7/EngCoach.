package com.engcoach.attempts;

import com.engcoach.parts.Question;
import com.engcoach.parts.QuestionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;

/**
 * P7.3 / finding R10: two submits of the same attempt at the same time must grade
 * it once. Exactly one call may report "just graded" (only that one goes on to
 * request AI explanations); the other must see the already submitted attempt.
 * The overlap is forced: the first two answer lookups wait for each other
 * (briefly), so both submits have read the attempt before either one writes.
 */
@SpringBootTest
class ConcurrentSubmitTest {

    @Autowired private AttemptGradingService gradingService;
    @Autowired private AttemptRepository attemptRepository;
    @Autowired private QuestionRepository questionRepository;

    @SpyBean private AnswerRepository answerRepository;

    @BeforeEach
    void seedQuestion() {
        questionRepository.deleteAll();
        questionRepository.save(new Question("Part 5", "Pick one.", "[\"A\",\"B\",\"C\",\"D\"]", "A"));
    }

    @Test
    void twoSimultaneousSubmits_gradeTheAttemptOnlyOnce() throws Exception {
        Long userId = 920001L;
        Attempt attempt = attemptRepository.save(new Attempt(userId, AttemptType.PART_PRACTICE, "Part 5",
                AttemptStatus.IN_PROGRESS, Instant.now()));

        CyclicBarrier bothHaveRead = new CyclicBarrier(2);
        AtomicInteger lookups = new AtomicInteger();
        doAnswer(invocation -> {
            if (lookups.incrementAndGet() <= 2) {
                try {
                    bothHaveRead.await(500, TimeUnit.MILLISECONDS);
                } catch (Exception timedOutOrBroken) {
                    // The other submit is held back (for example by a row lock): carry on alone.
                }
            }
            return List.of();
        }).when(answerRepository).findByAttemptId(anyLong());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<AttemptGradingService.GradingResult> first =
                    pool.submit(() -> gradingService.gradeAndPersist(userId, attempt.getId()));
            Future<AttemptGradingService.GradingResult> second =
                    pool.submit(() -> gradingService.gradeAndPersist(userId, attempt.getId()));

            long justGradedCount = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS))
                    .stream().filter(AttemptGradingService.GradingResult::justGraded).count();

            assertEquals(1, justGradedCount, "exactly one submit may grade the attempt");
        } finally {
            pool.shutdownNow();
        }
    }
}
