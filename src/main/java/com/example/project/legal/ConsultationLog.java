package com.example.project.legal;

/** 사건 노트에 저장하는 상담 후 기록의 데이터 모델입니다. */
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity @Table(name="legal_consultation_logs")
public class ConsultationLog {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public Long notebookId;
    @Column(nullable=false) public LocalDate consultedOn;
    @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT",nullable=false) public String answer;
    @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT") public String nextActions="";
    public boolean completed;
}
