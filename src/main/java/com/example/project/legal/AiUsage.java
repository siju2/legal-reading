package com.example.project.legal;

/** 사용자별 AI 사용량 정보를 저장하는 JPA 엔티티입니다. */
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity @Table(name="legal_ai_usage", uniqueConstraints=@UniqueConstraint(columnNames={"username","usage_date"}))
public class AiUsage {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false,length=30) public String username;
    @Column(name="usage_date",nullable=false) public LocalDate date;
    public int attempts;
}
