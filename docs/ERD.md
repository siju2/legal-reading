# 데이터 모델 및 ERD

> 기준일: 2026-12-01. 현재 저장소 코드와 설정을 기준으로 정리했습니다.

## 5. ERD

다음 다이어그램은 엔티티·저장소에서 확인한 **논리 데이터 관계**입니다. 모델은 대부분 `@ManyToOne`/`@JoinColumn`으로 관계를 선언하지 않고 숫자 ID나 username을 저장소 조회에 사용합니다. 따라서 선은 업무 관계를 뜻하며 DB에 물리 FK 제약이 생성되었다고 단정하지 않습니다. 실제 배포 DB의 DDL을 확인하려면 DB 스키마 조회가 필요합니다.

```mermaid
erDiagram
    MEMBERS {
        bigint id PK
        varchar username UK
        varchar password "BCrypt hash"
        boolean admin
    }
    LEGAL_CASES {
        bigint id PK
        bigint version
        text title "encrypted"
        varchar category
        text case_number "encrypted"
        date decision_date
        text facts_issue_reasoning "encrypted"
        text source_urls "encrypted"
        boolean demo
        boolean published
        datetime updated_at
    }
    LEGAL_BOOKMARKS {
        bigint id PK
        varchar username "logical member key"
        bigint case_id "logical case key"
        datetime saved_at
        text note "encrypted"
    }
    LEGAL_REVISIONS {
        bigint id PK
        bigint case_id "logical case key"
        varchar editor
        text snapshot "encrypted"
        datetime created_at
    }
    LEGAL_NOTEBOOKS {
        bigint id PK
        varchar username "logical member key"
        text title "encrypted"
        varchar category
        bigint source_case_id "optional logical case key"
        text evidence_map "encrypted"
        text consultation_fields "encrypted"
        datetime created_at
    }
    LEGAL_TIMELINE {
        bigint id PK
        bigint notebook_id "logical notebook key"
        date occurred_on
        varchar kind
        text title_note "encrypted"
    }
    LEGAL_CHECKLIST {
        bigint id PK
        bigint notebook_id "logical notebook key"
        text label "encrypted"
        boolean completed
    }
    LEGAL_CONSULTATION_LOGS {
        bigint id PK
        bigint notebook_id "logical notebook key"
        date consulted_on
        text answer_next_actions "encrypted"
        boolean completed
    }
    LEGAL_CHAT_SESSIONS {
        bigint id PK
        bigint notebook_id "logical notebook key"
        text title_transcript "encrypted"
        datetime created_at
        datetime updated_at
    }
    LEGAL_AI_USAGE {
        bigint id PK
        varchar username "logical member key"
        date usage_date
        int attempts
    }
    LEGAL_AI_FEEDBACK {
        bigint id PK
        varchar rating
        varchar reason
        varchar token_hash UK
        date created_on
    }
    LEGAL_LOGIN_TOKENS {
        varchar series PK
        varchar username "logical member key"
        text token "encrypted"
        timestamp last_used
    }

    MEMBERS ||--o{ LEGAL_BOOKMARKS : "username (logical)"
    LEGAL_CASES ||--o{ LEGAL_BOOKMARKS : "case_id (logical)"
    LEGAL_CASES ||--o{ LEGAL_REVISIONS : "case_id (logical)"
    MEMBERS ||--o{ LEGAL_NOTEBOOKS : "username (logical)"
    LEGAL_CASES o|--o{ LEGAL_NOTEBOOKS : "source_case_id (optional)"
    LEGAL_NOTEBOOKS ||--o{ LEGAL_TIMELINE : "notebook_id (logical)"
    LEGAL_NOTEBOOKS ||--o{ LEGAL_CHECKLIST : "notebook_id (logical)"
    LEGAL_NOTEBOOKS ||--o{ LEGAL_CONSULTATION_LOGS : "notebook_id (logical)"
    LEGAL_NOTEBOOKS ||--o{ LEGAL_CHAT_SESSIONS : "notebook_id (logical)"
    MEMBERS ||--o{ LEGAL_AI_USAGE : "username (logical)"
    MEMBERS ||--o{ LEGAL_LOGIN_TOKENS : "username (logical)"
```

### 데이터 보호 표시

- 주요 법률 서술 본문, 저장된 개인 메모·노트·상담 기록·대화 transcript는 `EncryptedTextConverter`로 암호화됩니다.
- `members.password`는 BCrypt 해시이며 복호화 가능한 암호문이 아닙니다.
- ID, username, 분류·일자·공개/완료 상태처럼 조회에 필요한 값은 일부 평문입니다. 따라서 “모든 DB 열 암호화”가 아닙니다.
- `legal_ai_feedback`에는 평가·사유·해시 토큰·날짜를 저장하고 질문·답변 전문은 저장하지 않습니다.
- 첨부 PDF는 애플리케이션의 지속 저장 테이블에 연결되지 않습니다. 서블릿 컨테이너가 업로드를 임시 처리하는 방식과 임시 파일 위치·삭제 시점은 배포 설정에서 별도로 확인해야 하며, 이 문서는 처리 과정 전체가 메모리에만 존재한다고 보증하지 않습니다.