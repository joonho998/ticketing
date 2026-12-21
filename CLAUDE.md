# CLAUDE.md

이 저장소에서 작업하는 Claude를 위한 프로젝트 맥락. 진행 이력은 `docs/project_report.md` 참고.

## 프로젝트

공연 티켓 예매 플랫폼 사이드 프로젝트 (이직 포트폴리오용). 단계별 로드맵은 `README.md` 참고.
여러 PC(회사/집)에서 GitHub로 동기화하며 작업한다.

## 기술 스택 (확정)

- Java 8, Spring Boot 2.7.18, Maven (Wrapper로 3.8.7 고정)
- Spring Data JPA (사용자가 JPA를 처음 사용함: 개념 설명을 곁들일 것), MySQL 8.0, Redis 7, Lombok
- 기본 패키지: `ticketing`
- 로컬 인프라: Docker Compose (MySQL 호스트 포트 기본 3307, Redis 6379)
- 이후 Java 17 + Spring Boot 3.x 마이그레이션 예정 (`javax.*` → `jakarta.*`)

## 확정된 설계 결정

- 구조: 모듈러 모놀리스 (단일 Maven 모듈, 도메인별 패키지 `concert`, `seat`, `reservation`, `common` ...)
- 4단계 메시지 큐: Kafka / RabbitMQ / Redis Streams를 모두 구현하고 `messaging.broker` 설정으로 전환. 인프라는 Compose profile로 하나씩 기동
- Java 8 호환이 확인되지 않은 라이브러리 최신 버전은 사용하지 않는다 (예: kafka-clients 4.x는 Java 8 미지원)
- 스키마: Flyway 관리 (`db/migration` 스키마, `db/seed` 로컬 시드), JPA `ddl-auto: validate`
- 테스트: `test` 프로필 + 같은 MySQL 컨테이너의 `ticketing_test` DB (Testcontainers 미사용: 이 PC에서 MySQL 초기화가 매우 느림)
- 1단계 예매 흐름: 요청당 좌석 1~4개, 전부 성공 또는 전부 실패. 좌석 배치도 → 선점(HELD, 5분, 설정값) → 결제(2단계 전까지 가짜 결제) → 확정(RESERVED). 취소/만료 시 AVAILABLE. 만료는 스케줄러로 정리, 다른 사용자 화면은 새로고침으로 반영(polling은 이후). 랜덤 예매는 등급 선택 후 랜덤. 회차별 사용자 누적 한도는 이후 단계
- 1단계 동시성: 여러 좌석은 좌석 id 오름차순으로 잠가 교착 방지. `Seat.version` 컬럼은 있으나 `@Version` 매핑은 낙관적 락 단계에서 설계 (기준선 실험 보호)
- 화면: `static/` 아래 정적 HTML + 별도 JS(`static/js/`), CSS(`static/css/`) 파일. HTML 안에 인라인 스크립트/스타일 금지
- Git: 기능 브랜치 작업. 사용자가 PR을 생략하면 `main`에 fast-forward merge 후 push

## 작업 규칙

- 코드 작성 전 문제 정의 → 계획 → 위험 → 변경 범위를 먼저 제시하고 승인 후 진행
- 핵심 로직(동시성 제어, 멱등성, 보상 트랜잭션, Rate Limiter 알고리즘)은 사용자가 먼저 작성하고 Claude가 리뷰한다
- 실제 코드 수정, 설계, 디버깅은 `docs/project_report.md`에 [시간/요청/검토/결과] 형식으로 기록하고 반영 파일 경로와 커밋 ID를 남긴다
- 커밋은 사용자가 요청할 때만 한다

## 자주 쓰는 명령

```bash
docker compose up -d                 # MySQL, Redis 기동
mvnw.cmd spring-boot:run             # 애플리케이션 실행 (Windows)
mvnw.cmd test                        # 테스트 (컨테이너 기동 필요)
```

## 환경 주의

- 회사 PC: `JAVA_HOME`=JDK 8, `PATH`의 `java`=JDK 17로 서로 다름. 실행은 Maven/IDE로 통일
- 플랫폼 기본 인코딩이 MS949일 수 있어 빌드/실행 모두 UTF-8을 명시해 둠
