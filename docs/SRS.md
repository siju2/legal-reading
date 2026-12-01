# 소프트웨어 요구사항 명세 (SRS)

> 기준일: 2026-12-01. 현재 저장소 코드와 설정을 기준으로 정리했습니다.

## 4. SRS — 소프트웨어 요구사항 명세

### 4.1 목적과 범위

이 명세는 판결읽기의 현재 목표와 현재 구현된 기능을 함께 설명합니다. 공개 자료 탐색, 출처가 표시된 생활법률 안내, 개인 사건 정리와 공식 상담 준비가 범위입니다.

포함하지 않는 범위:

- 변호사·법무사의 자문이나 대리, 확정적 법률 판단, 승소 가능성 보장
- 모든 법령·판례의 완전 수록 또는 실시간 자동 학습
- 스캔 PDF OCR, PDF 원본 장기 보관, 법원 제출 문서 자동 생성·제출
- 인터넷 검색이 차단된 환경에서의 최신 법령 보장
- 평가만으로 AI 가중치를 자동 변경하는 온라인 학습

### 4.2 사용자 및 권한

| 사용자 유형 | 권한 |
| --- | --- |
| 방문자 | 공개 판례 검색·열람·비교, 법률 용어·이용 안내·공식 검색 경로 이용 |
| 회원(USER) | 방문자 기능과 AI 채팅, 개인 사건 노트·타임라인·증거·체크리스트·상담 기록 관리 |
| 관리자(ADMIN) | 회원 기능과 판례 자료 등록·수정·공개 상태 관리, AI 품질 집계 열람 |
| 외부 서비스 | Ollama/로컬 AI 브리지, 사용자가 동의한 웹 검색, 설정된 법제처 API |

관리자는 다른 회원의 사건 노트를 열람할 수 없습니다. 관리자 역할은 공개 법률 자료 관리에 사용합니다.

### 4.3 기능 요구사항

| ID | 요구사항 | 우선순위 | 구현 근거 |
| --- | --- | --- | --- |
| FR-01 | 방문자는 키워드·분야·자료 유형으로 공개 판례를 찾고 상세 내용을 열람한다. | 필수 | `LegalController`, `LegalService` |
| FR-02 | 사용자는 두 판례·자료의 사실·쟁점·판단 차이를 비교한다. | 필수 | `/compare`, `compare.html` |
| FR-03 | 회원은 평문 비밀번호를 저장하지 않는 계정으로 로그인한다. | 필수 | `Member`, `SecurityConfig`, BCrypt |
| FR-04 | 회원은 판례를 보관하고 개인 메모를 남긴다. | 필수 | `Bookmark`, `LegalService` |
| FR-05 | 관리자는 자료를 초안으로 저장·수정하고 공개 상태를 관리한다. 수정 전 이력을 보존한다. | 필수 | `LegalController`, `Revision`, `LegalService` |
| FR-06 | 회원은 일상 표현으로 AI와 대화하고 빠른 답변 또는 자세한 답변을 선택한다. | 필수 | `LawAssistantController`, `LawAssistantService` |
| FR-07 | AI는 로컬 자료·동의한 공식 검색 결과를 답변 문맥에 사용하고, 출처 카드와 검색 상태를 분리해서 제공한다. | 필수 | `LawAssistantService`, `LocalWebSearch`, `LawApiService` |
| FR-08 | AI는 근거가 없는 법조문·판례·기간·법률 주장을 찾아 답변을 재작성하거나 확인 한계를 표시한다. | 필수 | `LegalAnswerGuard` |
| FR-09 | 회원은 PDF 최대 3개를 첨부해 요약·기한/금액 추출·문서 비교를 요청할 수 있다. 문서/쪽 표식을 답변에서 참고하도록 한다. | 높음 | `LawAssistantController`, `NotebookPdfService`, `law-chat.js` |
| FR-10 | PDF 원본과 추출 텍스트는 대화·노트에 자동 저장하지 않는다. 동의 없는 검색·법제처 API 요청에 문서 본문을 포함하지 않는다. | 필수 | 컨트롤러의 질문/문서 입력 분리, `LawAssistantService` |
| FR-11 | 회원은 사건 노트에 날짜별 경위와 증거 지도를 기록한다. | 필수 | `NotebookController`, `EvidenceMapService` |
| FR-12 | 회원은 상담 준비 요약·목표·질문과 상담 뒤 답변·다음 할 일을 기록한다. | 높음 | `ConsultationService`, `ConsultationController` |
| FR-13 | 회원은 체크리스트·노트 검색·PDF/JSON 백업·복원 기능을 사용한다. | 높음 | `NotebookFeaturesController`, `NotebookBackupController`, `NotebookSearchService` |
| FR-14 | 대화는 기본 저장하지 않고, 사용자가 선택적으로 저장한 대화만 사건 노트에 연결한다. | 필수 | `ChatSessionService`, `/legal-ai/sessions` |
| FR-15 | 답변 평가는 도움 여부와 범주만 수집하고, 질문·답변 원문과 회원 이름은 저장하지 않는다. | 높음 | `LawAnswerFeedbackService`, `LawAnswerFeedback` |
| FR-16 | 관리자는 날짜별 답변 평가 집계를 볼 수 있다. | 높음 | `/admin/ai-quality` |
| FR-17 | 사용자는 현재 자료만으로 판단이 어려우면 법률구조공단 등 공식 상담 경로로 이동할 수 있다. | 높음 | `law-assistant.html` 상담 카드 |

### 4.4 비기능 요구사항

| ID | 요구사항 | 현재 구현·제약 |
| --- | --- | --- |
| NFR-01 보안 | 인증되지 않은 사용자는 개인 기능에 접근할 수 없다. 관리자 경로는 ADMIN 권한을 확인한다. POST 요청은 CSRF 보호를 적용한다. | Spring Security 설정 적용 |
| NFR-02 개인정보 | 사건 노트·상담 기록·저장 대화의 본문은 목적별 AES-256-GCM 암호화를 사용한다. 비밀번호는 BCrypt를 쓴다. | 키 분실 시 복호화할 수 없으며 키 백업은 운영자 책임 |
| NFR-03 브라우저 보호 | CSP, Referrer-Policy, COOP, Permissions-Policy를 응답에 적용한다. | `SecurityConfig` 설정 확인; 배포 프록시 응답도 별도 확인 필요 |
| NFR-04 AI 격리 | 로컬 AI 브리지는 loopback 주소와 토큰 인증을 사용한다. 로컬 AI가 준비되지 않으면 외부 AI로 자동 전환하지 않는다. | Ollama 및 모델은 앱과 별도 설치·실행 자원 |
| NFR-05 근거성 | AI 답변은 제공된 자료 밖의 조문·사건번호·기한을 만들지 않도록 검사한다. | 자동 검사는 완전한 법률 정확성 인증이 아님 |
| NFR-06 PDF 처리 | 파일 1개 10MB 이하·100쪽 이하, 다중 첨부 총 10MB 이하·최대 3개, 추출 텍스트 합계 약 20,000자 제한. | 스캔 이미지, 암호화·손상 PDF, OCR 미지원 |
| NFR-07 가용성 | 검색 장애와 정상 검색 결과 없음 상태를 구분해 사용자에게 표시한다. | 외부 검색·법제처 API는 네트워크·인증·서비스 상태에 의존 |
| NFR-08 변경성 | 법률 출처와 사용자 노트 처리를 서비스 계층으로 분리하고 정적 공식 자료를 리소스로 관리한다. | 출처 데이터는 자동 갱신되지 않으며 확인일 관리가 필요 |
| NFR-09 접근성·사용성 | 모바일에서도 짧은 대화 흐름, 입력 설명, 출처 및 다음 조치를 제공한다. | 브라우저·화면 크기별 실제 사용성 검증은 별도 수행 필요 |
| NFR-10 백업 | 사용자는 노트 데이터를 내보내고 복원할 수 있다. | 암호화 백업과 복구 키를 같은 위치에만 두면 복구력이 낮아짐 |

### 4.5 주요 제약과 외부 의존성

- 빌드 기준은 Java 17, Spring Boot 4.2.0, Spring AI 2.1.0입니다.
- 기본 개발 DB 설정은 MySQL `project`이며, 테스트용 H2 의존성이 별도로 있습니다.
- AI 기본 모델 태그와 Ollama 연결 설정은 로컬 환경 설정을 따릅니다. 실제 모델 버전과 실행 가능 여부는 PC에서 확인해야 합니다.
- 법제처 실시간 자료는 유효한 OC 인증과 API 이용 승인에 따라 달라집니다. 코드상 키 설정 여부가 API 승인·성공을 보장하지 않습니다.
- 웹 검색 결과가 없거나 연결에 실패할 수 있으며, 실패 시 최신 정보를 확인한 것처럼 답하지 않아야 합니다.
- 법률 데이터 파일과 과거 평가 데이터는 AI 가중치 학습과 동일하지 않습니다. 모델이 계속 학습하거나 최신 법률을 자동 습득하는 기능은 없습니다.

## 8. 구성 및 배포 흐름

```mermaid
flowchart LR
    Browser[브라우저 · Thymeleaf/CSS/JS]
    Spring[Spring Boot MVC · Security · JPA]
    MySQL[(MySQL project DB)]
    AI[127.0.0.1 로컬 AI 브리지]
    Ollama[Ollama · Qwen 로컬 모델]
    Web[사용자 동의 기반 웹 검색]
    LawAPI[설정된 법제처 API]

    Browser -->|HTTPS 세션·CSRF| Spring
    Spring --> MySQL
    Spring -->|토큰 인증| AI
    AI --> Ollama
    Spring -->|정리한 주제어만, 동의 시| Web
    Spring -->|법률 키워드·필요한 날짜| LawAPI
```

구성의 세부 설정은 [README](../README.md), [AI·PDF·연동 안내](../INTEGRATIONS.md), [로컬 AI 안내](../local-ai/README.md), [암호화 안내](../SECURITY-ENCRYPTION.md)를 기준으로 합니다. 개발 기본값·로컬 설정은 배포 환경에서 다시 검토해야 합니다.