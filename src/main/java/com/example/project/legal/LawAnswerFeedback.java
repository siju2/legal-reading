package com.example.project.legal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;

/** 답변 원문이나 회원 정보를 저장하지 않고 선택한 평가 항목만 보관합니다. */
@Entity
@Table(name = "legal_ai_feedback", indexes = @Index(name = "idx_legal_ai_feedback_date", columnList = "created_on"),
        uniqueConstraints = @UniqueConstraint(name = "uk_legal_ai_feedback_token", columnNames = "token_hash"))
public class LawAnswerFeedback {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 12)
    public String rating;

    @Column(nullable = false, length = 16)
    public String reason;

    @Column(name = "token_hash", nullable = false, length = 64)
    public String tokenHash;

    @Column(name = "created_on", nullable = false)
    public LocalDate createdOn = LocalDate.now();
}
