package com.engcoach.tests;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ToeicTestRepository extends JpaRepository<ToeicTest, Long> {
    List<ToeicTest> findByPublishedTrueOrderByIdAsc();
    java.util.Optional<ToeicTest> findFirstByPublishedTrueOrderByIdAsc();

    boolean existsByTitle(String title);

    java.util.Optional<ToeicTest> findFirstByTitle(String title);
}
