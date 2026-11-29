package com.example.project.legal;

import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LawAnswerFeedbackRepository extends JpaRepository<LawAnswerFeedback, Long> {
    boolean existsByTokenHash(String tokenHash);
    long countByCreatedOnGreaterThanEqual(LocalDate date);
    long countByRatingAndCreatedOnGreaterThanEqual(String rating, LocalDate date);
    long countByReasonAndCreatedOnGreaterThanEqual(String reason, LocalDate date);
}
