package com.example.project.legal;

/** AI 사용량 엔티티를 조회하고 저장하는 Spring Data 저장소입니다. */
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiUsageRepository extends JpaRepository<AiUsage,Long> {
    Optional<AiUsage> findByUsernameAndDate(String username, LocalDate date);
}
