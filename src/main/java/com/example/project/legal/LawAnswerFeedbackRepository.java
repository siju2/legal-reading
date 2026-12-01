package com.example.project.legal;

/** AI 답변 평가 데이터를 조회하고 저장하는 저장소입니다. */
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LawAnswerFeedbackRepository extends JpaRepository<LawAnswerFeedback, Long> {
    boolean existsByTokenHash(String tokenHash);
    long countByCreatedOnGreaterThanEqual(LocalDate date);
    long countByRatingAndCreatedOnGreaterThanEqual(String rating, LocalDate date);
    long countByReasonAndCreatedOnGreaterThanEqual(String reason, LocalDate date);
}
