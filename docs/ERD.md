# 판결읽기 데이터 모델 및 ERD

| 항목 | 내용 |
| --- | --- |
| 문서 버전 | 1.1 |
| 기준일 | 2026-12-01 |
| 범위 | JPA 엔티티·저장소·서비스 코드에서 추적한 영속 데이터 |
| 검증 상태 | 논리 모델; 실제 MySQL DDL 및 외래키 제약은 조회하지 않음 |

## 1. 해석 원칙 및 주의

아래 ERD는 코드가 사용하는 **업무상 논리 관계**를 나타냅니다. 여러 엔티티가 `username`, `caseId`, `notebookId` 같은 값을 저장하고 조회 시 서비스에서 관계를 확인하지만, 대부분 JPA의 `@ManyToOne`, `@JoinColumn`, 물리 `FOREIGN KEY`는 선언하지 않았습니다.

따라서 다이어그램의 관계선은 MySQL이 자동으로 참조 무결성·삭제 연쇄를 강제한다는 뜻이 아닙니다. `spring.jpa.hibernate.ddl-auto=update` 설정으로 실제 생성된 운영 DB 구조를 보증할 수도 없습니다. 컬럼 타입·인덱스·제약을 확정하려면 대상 DB에서 `SHOW CREATE TABLE` 등 스키마를 조회해야 합니다.

## 2. 엔티티 관계도

```mermaid
erDiagram
    MEMBERS {
        bigint id PK
        varchar username UK
        varchar password_hash
        boolean admin
    }
    LEGAL_CASES {
        bigint id PK
        bigint version
        text title_enc
        varchar category
        text tags_enc
        text summary_enc
        text case_number_enc
        text court_enc
        date decision_date
        text outcome_enc
        text facts_enc
        text claims_enc
        text issue_enc
        text reasoning_enc
        text comparison_enc
        text checklist_enc
        text excerpt_enc
        text source_url_enc
        text law_name_enc
        text law_url_enc
        boolean demo
        boolean published
        text review_status_enc
        date source_checked_at
        datetime updated_at
    }
    LEGAL_BOOKMARKS {
        bigint id PK
        varchar username FK_LOGICAL
        bigint case_id FK_LOGICAL
        datetime saved_at
        text note_enc
    }
    LEGAL_REVISIONS {
        bigint id PK
        bigint case_id FK_LOGICAL
        varchar editor
        text snapshot_enc
        datetime created_at
    }
    LEGAL_NOTEBOOKS {
        bigint id PK
        varchar username FK_LOGICAL
        text title_enc
        varchar category
        bigint source_case_id FK_LOGICAL_NULL
        text evidence_map_enc
        text consultation_summary_enc
        text consultation_questions_enc
        text consultation_goal_enc
        datetime created_at
    }
    LEGAL_TIMELINE {
        bigint id PK
        bigint notebook_id FK_LOGICAL
        date occurred_on
        varchar kind
        text title_enc
        text note_enc
    }
    LEGAL_CHECKLIST {
        bigint id PK
        bigint notebook_id FK_LOGICAL
        text label_enc
        boolean completed
    }
    LEGAL_CONSULTATION_LOGS {
        bigint id PK
        bigint notebook_id FK_LOGICAL
        date consulted_on
        text answer_enc
        text next_actions_enc
        boolean completed
    }
    LEGAL_CHAT_SESSIONS {
        bigint id PK
        bigint notebook_id FK_LOGICAL
        text title_enc
        text transcript_enc
        datetime created_at
        datetime updated_at
    }
    LEGAL_AI_USAGE {
        bigint id PK
        varchar username FK_LOGICAL
        date usage_date
        int attempts
    }
    LEGAL_AI_FEEDBACK {
        bigint id PK
        varchar rating
        varchar reason
        char token_hash UK
        date created_on
    }
    LEGAL_LOGIN_TOKENS {
        varchar series PK
        varchar username FK_LOGICAL
        text token_enc
        timestamp last_used
    }

    MEMBERS ||--o{ LEGAL_BOOKMARKS : "username"
    LEGAL_CASES ||--o{ LEGAL_BOOKMARKS : "case_id"
    LEGAL_CASES ||--o{ LEGAL_REVISIONS : "case_id"
    MEMBERS ||--o{ LEGAL_NOTEBOOKS : "username"
    LEGAL_CASES o|--o{ LEGAL_NOTEBOOKS : "optional source_case_id"
    LEGAL_NOTEBOOKS ||--o{ LEGAL_TIMELINE : "notebook_id"
    LEGAL_NOTEBOOKS ||--o{ LEGAL_CHECKLIST : "notebook_id"
    LEGAL_NOTEBOOKS ||--o{ LEGAL_CONSULTATION_LOGS : "notebook_id"
    LEGAL_NOTEBOOKS ||--o{ LEGAL_CHAT_SESSIONS : "notebook_id"
    MEMBERS ||--o{ LEGAL_AI_USAGE : "username"
    MEMBERS ||--o{ LEGAL_LOGIN_TOKENS : "username"
```

`FK_LOGICAL`과 `FK_LOGICAL_NULL`은 관계를 조회하는 필드라는 표시일 뿐 실제 FK 선언이 아닙니다. `LEGAL_AI_FEEDBACK`은 의도적으로 회원과 연결하지 않는 집계 데이터입니다.

## 3. 테이블 사전

### 3.1 회원·공개 법률자료

| 테이블 | 주요 컬럼 | 제약·의미 | 본문 보호 |
| --- | --- | --- | --- |
| `members` | `id`, `username`, `password`, `admin` | `username` unique; `admin`은 역할 판정에 사용 | 비밀번호는 BCrypt 해시; 복호화 불가 |
| `legal_cases` | `id`, `version`, `title`, `category`, `tags`, `summary`, `caseNumber`, `court`, `decisionDate`, `outcome`, `facts`, `claims`, `issue`, `reasoning`, `comparison`, `checklist`, `excerpt`, `sourceUrl`, `lawName`, `lawUrl`, `demo`, `published`, `reviewStatus`, `sourceCheckedAt`, `updatedAt` | `version`은 `@Version` 낙관적 잠금; `category`·`demo`·`published`·일자 등은 필터·상태 정보 | 대부분 텍스트 필드는 `EncryptedTextConverter` + `LONGTEXT`; 분류·상태·일자는 평문 |
| `legal_bookmarks` | `id`, `username`, `case_id`, `saved_at`, `note` | `(username, case_id)` unique; 같은 회원의 중복 보관 방지 | 메모 암호화; username과 case ID는 조회 키 |
| `legal_revisions` | `id`, `case_id`, `editor`, `snapshot`, `created_at` | 저장 전 자료 스냅샷; 명시된 unique 제약 없음 | snapshot 암호화; 편집자 식별자는 평문 |

실제 공개 판결은 서비스 계층에서 사건번호·법원·선고일·공식 출처·근거 발췌를 확인합니다. DB 컬럼만으로 해당 규칙이 강제된다고 해석하지 않습니다.

### 3.2 개인 사건 노트와 하위 자료

| 테이블 | 주요 컬럼 | 제약·서비스 규칙 | 본문 보호 |
| --- | --- | --- | --- |
| `legal_notebooks` | `id`, `username`, `title`, `category`, `sourceCaseId`, `evidenceMap`, `consultationSummary`, `consultationQuestions`, `consultationGoal`, `createdAt` | 사용자 소유는 `username`; `sourceCaseId`는 선택 참고 자료 ID | title·증거 JSON·상담 fields 암호화; category·날짜·ID 평문 |
| `legal_timeline` | `id`, `notebookId`, `occurredOn`, `kind`, `title`, `note` | `kind`는 계약·송금·통지·상담·기타; 과거 또는 오늘 날짜 | title·note 암호화; notebookId·날짜·종류 평문 |
| `legal_checklist` | `id`, `notebookId`, `label`, `completed` | 한 노트 최대 200개; 항목 수정·삭제 시 노트와 일치하는지 검사 | label 암호화; 완료 여부와 notebookId 평문 |
| `legal_consultation_logs` | `id`, `notebookId`, `consultedOn`, `answer`, `nextActions`, `completed` | 한 노트 최대 100개; 노트 소유·상담일 범위 검사 | answer·nextActions 암호화; 날짜·완료 여부 평문 |
| `legal_chat_sessions` | `id`, `notebookId`, `title`, `transcript`, `createdAt`, `updatedAt` | 노트당 최대 50개 세션; 세션당 저장 메시지 최대 50개; `(notebook_id, updated_at)` 인덱스 | 제목·transcript 암호화 |

### 3.3 운영·품질

| 테이블 | 주요 컬럼 | 제약·의미 | 보호·개인정보 |
| --- | --- | --- | --- |
| `legal_ai_usage` | `id`, `username`, `usage_date`, `attempts` | `(username, usage_date)` unique; 설정형 일일 사용량 추적 | 계정 식별자는 평문; 기본 일일 제한 설정은 0이며 코드상 제한 해제 의미 |
| `legal_ai_feedback` | `id`, `rating`, `reason`, `token_hash`, `created_on` | `token_hash` unique; 유효한 서명 토큰당 한 번 저장; 관리자 집계는 최근 30일 | 질문·답변·username을 저장하지 않음; 토큰 원문 대신 SHA-256 해시 저장 |
| `legal_login_tokens` | `series`, `username`, `token`, `lastUsed` | `series` primary key; `username` 검색용 인덱스 | 토큰 값 암호화; username·lastUsed 평문 |

## 4. 관계·무결성 규칙

| 논리 관계 | 업무 의미 | 현재 코드에서 무결성을 지키는 위치 |
| --- | --- | --- |
| Member → Bookmark | 계정별 판례 보관함 | username 조건 조회; `(username, case_id)` unique |
| Case → Bookmark / Revision | 판례 저장·수정 이력 | 서비스 조회와 이력 생성; 명시적 DB FK는 확인되지 않음 |
| Member → Notebook | 회원 개인 사건 노트 | `NotebookService.owned(user,id)` |
| Case → Notebook | 노트를 만들 때 연결한 공개 참고 사례 | 서비스에서 존재·공개·분야 확인; FK cascade 선언 없음 |
| Notebook → Timeline / Checklist / ConsultationLog / ChatSession | 노트 하위 기록 | 모든 하위 동작에서 `notebookId` 일치 확인 |
| Notebook → EvidenceMap | 노트 컬럼에 JSON 목록으로 내장 | `EvidenceMapService`의 노트 잠금, 이벤트의 동일 노트 확인 |
| Member → AIUsage / LoginToken | 일일 제한·자동 로그인 상태 | username 기반 저장소 조회; FK 선언 없음 |
| Feedback | 전체 품질 통계 | 사용자 관계를 만들지 않고 이유/점수 집계 |

노트를 삭제할 때 `NotebookService.delete`는 타임라인·체크리스트·상담 후 기록·저장 대화를 직접 삭제한 뒤 노트를 삭제합니다. 증거 지도는 노트 컬럼과 함께 사라집니다. Case, Member 등 다른 삭제 정책은 현재 문서에서 cascade 동작으로 간주하지 않습니다.

## 5. 제약·인덱스 목록

| 대상 | 코드상 제약 |
| --- | --- |
| `members` | username unique |
| `legal_bookmarks` | `(username, case_id)` unique |
| `legal_ai_usage` | `(username, usage_date)` unique |
| `legal_ai_feedback` | `token_hash` unique; `created_on` 인덱스 |
| `legal_chat_sessions` | `(notebook_id, updated_at)` 인덱스 |
| `legal_login_tokens` | `series` primary key; `username` 인덱스 |
| `legal_cases` | `version` 낙관적 잠금 필드 |

위 제약은 JPA 어노테이션과 서비스 코드에서 확인한 내용입니다. 실제 DB가 동일한지는 DDL 조회로 확인해야 합니다.

## 6. 암호화 분류

1. **암호화 본문:** 사건 설명·법률 텍스트, 개인 노트·메모·타임라인·상담 기록·저장 대화, PDF/JSON 다운로드 파일.
2. **해시:** 회원 비밀번호는 BCrypt, 일회성 평가 토큰은 SHA-256 hash와 HMAC 검증을 사용합니다.
3. **조회 메타데이터:** username, category, 날짜, 공개·완료 상태, 관계 ID 등은 일부 평문으로 유지됩니다.
4. **처리 시점:** 앱이 기능을 수행하는 동안 보호 본문은 프로세스 메모리에서 복호화됩니다. 암호화는 호스트 침해·키 탈취·메모리 접근을 방지하는 보증이 아닙니다.
5. **첨부 PDF:** 영속 업무 테이블로 저장하지 않습니다. 다만 웹 컨테이너의 임시 업로드 파일 처리 위치와 삭제 시점은 배포 설정에서 별도 확인해야 합니다.

## 7. 데이터 사전의 원본 위치와 확인 절차

- 엔티티 정의: `Member.java`, `LegalModels.java`, `NotebookModels.java`, `ConsultationLog.java`, `AiUsage.java`, `LawAnswerFeedback.java`, `PersistentLoginToken.java`
- 조회·소유권·삭제: `NotebookService.java`, `LegalService.java`, 각 Repository 인터페이스
- 암호화: `EncryptedTextConverter.java`, `DataCipher.java`, `EncryptedDownloadAdvice.java`
- 연결 설정: `src/main/resources/application.properties`의 datasource와 `spring.jpa.hibernate.ddl-auto`
- 실제 ERD 확정 전에는 운영 DB를 백업하고 해당 DB에서 테이블 DDL, FK, 인덱스, nullability, 삭제 정책을 조회해야 합니다. 이 문서 작성 중 DB에는 접속하지 않았습니다.

## 8. 관련 문서

[SRS](SRS.md) · [유즈케이스](유즈케이스.md) · [계획 대비 구현 현황](계획대비구현현황.md) · [암호화 설계](../SECURITY-ENCRYPTION.md)
