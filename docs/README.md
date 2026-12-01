# 문서 안내

먼저 현재 실행과 기능은 저장소 루트의 [README](../README.md)를 확인하세요. 날짜가 붙은 설계 자료는 당시 계획을 보존한 참고 문서이며, 현재 동작은 코드와 아래 최신 안내를 기준으로 확인하세요.

## 실행과 기능

- [AI·PDF·사건 노트 설정](../INTEGRATIONS.md)
- [로컬 법률 AI와 검색·학습 제약](../local-ai/README.md)
- [법제처 API 설정 안내](추가기능_API_설정안내.md)
- [전환 실행 안내](전환_실행안내.md)
- [더미 데이터 설정](더미데이터_설정안내.md)

## 설계 참고 자료

### 정식 문서 구조를 반영한 이미지 자료

- 선정 근거서: [PNG](../output/images/선정이유_인포그래픽.png) · [PDF](../output/pdf/선정이유_인포그래픽.pdf)
- 프로젝트 계획서: [PNG](../output/images/프로젝트계획_인포그래픽.png) · [PDF](../output/pdf/프로젝트계획_인포그래픽.pdf)
- SRS 요구사항 명세: [PNG](../output/images/SRS요구사항_인포그래픽.png) · [PDF](../output/pdf/SRS요구사항_인포그래픽.pdf)
- 논리 ERD: [PNG](../output/images/ERD데이터구조_인포그래픽.png) · [PDF](../output/pdf/ERD데이터구조_인포그래픽.pdf)
- UML 유즈케이스 명세: [PNG](../output/images/유즈케이스_인포그래픽.png) · [PDF](../output/pdf/유즈케이스_인포그래픽.pdf)
- 구현·검증 현황: [PNG](../output/images/구현현황_인포그래픽.png) · [PDF](../output/pdf/구현현황_인포그래픽.pdf)

형식 참고: 선정 근거서는 [영국 정부 Five Case Model](https://www.gov.uk/government/publications/guidance-on-developing-business-cases) 축약 구조, 프로젝트 계획서는 [NASA Project Plan](https://nodis3.gsfc.nasa.gov/displayDir.cfm?Internal_ID=N_PR_7120_005F_&page_name=AppendixH) 항목, SRS는 [ISO/IEC/IEEE 29148:2018](https://standards.ieee.org/ieee/29148/6937/) 및 [NASA SRS guidance](https://swehb.nasa.gov/spaces/SWEHBVB/pages/32604425/SRS%2B-%2BSoftware%2BRequirements%2BSpecification), 유즈케이스는 [OMG UML 2.5.1](https://www.omg.org/spec/UML/2.5.1/PDF), 구현 현황은 [NASA verification evidence guidance](https://swehb.nasa.gov/spaces/SWEHBVD/pages/102695529/SWE-194%2B-%2BDelivery%2BRequirements%2BVerification)를 참조했습니다. ERD는 Crow’s Foot 논리 표기로 작성했으며 물리 DB 스키마와 대조되지 않은 관계는 논리 참조로 표시했습니다.

이 자료는 공식 지침의 항목을 프로젝트 규모에 맞게 요약한 설명용 이미지입니다. 기관 제출·승인 문서가 아니며, 미확인된 승인·예산·일정·DB 제약은 사실처럼 기입하지 않았습니다. 시각 원칙은 [Nielsen Norman Group — Designing Effective Infographics](https://www.nngroup.com/articles/designing-effective-infographics/)과 [Information is Beautiful Awards — Infodesign judging criteria](https://www.informationisbeautifulawards.com/news/297-what-makes-for-a-show-stopping-piece-of-infodesign)를 참고했습니다.
- [프로젝트 문서 목차](판결읽기_프로젝트기획_SRS_ERD_유즈케이스_구현현황.md) — 2026-12-01 코드 기준
  - [선정 이유](선정이유.md)
  - [프로젝트 계획](프로젝트계획.md)
  - [SRS — 요구사항 명세](SRS.md)
  - [ERD — 데이터 모델](ERD.md)
  - [유즈케이스](유즈케이스.md)
  - [계획 대비 구현 현황](계획대비구현현황.md)
- [메뉴 구성도](판결읽기_메뉴구성도.svg)
- [ERD](판결읽기_추가기능_ERD.svg)
- [기능 명세 PDF](SRS_판결읽기_추가기능_v1.0.pdf)
- [프로젝트 대시보드 HTML 미리보기](project-dashboard-preview.html)

설계 자료와 실행 코드가 다르면 현재 코드와 최신 설정 안내를 우선하세요.
