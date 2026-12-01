package com.example.project.legal;
/** 사건 노트, 타임라인, 체크리스트, 채팅 세션의 JPA 모델을 정의합니다. */
import jakarta.persistence.*;
import java.time.*;
public final class NotebookModels {
 private NotebookModels(){}
 @org.hibernate.annotations.DynamicUpdate @Entity(name="Notebook") @Table(name="legal_notebooks") public static class Notebook {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
  @Column(nullable=false,length=30) public String username;
  @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT",nullable=false) public String title;
  @Column(nullable=false,length=30) public String category;
  public Long sourceCaseId;
  @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT") public String evidenceMap;
  @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT") public String consultationSummary;
  @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT") public String consultationQuestions;
  @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT") public String consultationGoal;
  public LocalDateTime createdAt=LocalDateTime.now();
 }
 @Entity(name="Event") @Table(name="legal_timeline") public static class Event {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
  @Column(nullable=false) public Long notebookId;
  @Column(nullable=false) public LocalDate occurredOn;
  @Column(nullable=false,length=20) public String kind;
  @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT",nullable=false) public String title;
  @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT") public String note="";
 }
 @Entity(name="CheckItem") @Table(name="legal_checklist") public static class CheckItem {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
  @Column(nullable=false) public Long notebookId;
  @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT",nullable=false) public String label;
  public boolean completed;
 }
 @Entity(name="LegalChatSession") @Table(name="legal_chat_sessions",indexes=@Index(name="idx_legal_chat_notebook",columnList="notebook_id,updated_at")) public static class ChatSession {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
  @Column(nullable=false) public Long notebookId;
  @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT",nullable=false) public String title;
  @Convert(converter=com.example.project.security.EncryptedTextConverter.class) @Column(columnDefinition="LONGTEXT",nullable=false) public String transcript;
  public LocalDateTime createdAt=LocalDateTime.now();
  public LocalDateTime updatedAt=LocalDateTime.now();
 }
}
