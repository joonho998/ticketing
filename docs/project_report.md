# Project Report

실제 코드 수정, 설계, 디버깅 작업을 시간순으로 기록한다. 형식: [시간 / 요청 / 검토 / 결과]

---

## 2026-12-17 프로젝트 골격 생성

**요청**
- Java 8 + Spring Boot + Maven + MySQL + JPA + Lombok으로 티켓 예매 사이드 프로젝트 골격 생성 (경로: `F:\projects\ticketing`, 패키지: `ticketing`)
- 이후 Java 17로 버전업 예정

**검토**
- Java 8 제약: Spring Boot 3.x는 Java 17 이상이 필요하므로 Java 8을 지원하는 마지막 라인인 2.7.18 선택. JPA는 `javax.*` 사용 (Boot 3 전환 시 `jakarta.*`로 변경 필요)
- 환경 점검
  - `JAVA_HOME`=JDK 8(1.8.0_202), `PATH`의 `java`=JDK 17로 서로 다름. Maven은 JDK 8로 빌드함. 실행은 Maven/IDE로 통일 필요
  - 플랫폼 기본 인코딩이 MS949여서 pom에 UTF-8 명시, 실행/테스트 JVM에 `-Dfile.encoding=UTF-8` 지정
  - 호스트 3306 포트를 기존 로컬 MySQL(`mysqld`)이 사용 중. 기존 DB는 건드리지 않고 컨테이너 MySQL을 3307로 노출
  - 메모리 15.7GB: 4단계 메시지 큐는 Compose profile로 하나씩 띄우기로 함
- 스키마 관리(ddl-auto vs Flyway)는 1단계 ERD 확정 시 결정하기로 하고 `ddl-auto: none`으로 둠
- 범위: 1단계에 필요한 최소 의존성만 포함 (web, data-jpa, validation, data-redis, mysql-connector-j, lombok, test)

**결과**
- Maven Wrapper(Maven 3.8.7 고정) 생성, `mvnw.cmd -DskipTests compile` 성공
- 미완료: Docker Desktop이 꺼져 있어 컨테이너 실행, DB 연결, `contextLoads` 테스트는 아직 확인하지 못함
- 커밋: `7f8aa4c` (Initial project skeleton, 아래 항목과 함께 반영)

**반영 파일**
- `pom.xml`
- `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`
- `src/main/java/ticketing/TicketingApplication.java`
- `src/main/resources/application.yml`
- `src/test/java/ticketing/TicketingApplicationTests.java`
- `docker-compose.yml`
- `.gitignore`, `.editorconfig`, `README.md`
- `docs/adr/`, `docs/troubleshooting/`, `docs/benchmark/`, `docs/project_report.md`

---

## 2026-12-17 다중 PC 작업 대비 설정 및 로컬 인프라 기동 검증

**요청**
- 회사 PC와 집 PC 양쪽에서 작업할 수 있게 구성
- Docker Desktop 기동 후 인프라와 애플리케이션 연결 확인

**검토**
- 동기화 방식: GitHub 저장소 권장 (클라우드 드라이브 동기화는 `.git` 손상 위험, 원격 접속은 보안 정책 위험으로 비권장)
- PC 간 차이 대응
  - 줄바꿈 차이(CRLF/LF)로 `mvnw` 실행 실패 가능 → `.gitattributes`로 고정
  - PC별 MySQL 포트 차이 가능 → 환경변수화 (기본값 3307 유지, 기존 동작 변경 없음)
  - 다른 PC의 Claude 세션이 맥락을 이어받도록 `CLAUDE.md` 추가
- 사용자 질문: 로컬 MySQL(3306)과 컨테이너 MySQL(3307)은 별개 서버이며 데이터도 분리됨을 설명

**디버깅**
- 현상: MySQL 컨테이너가 `healthy`인데 테스트에서 `Communications link failure`, 컨테이너 내부 접속은 `1045 Access denied`
- 원인: healthcheck가 `-h localhost`(유닉스 소켓)라서 초기화용 임시 서버(port 0)에도 응답해 healthy로 오판. 첫 초기화가 약 7분 걸려 오판 구간이 길었음
- 조치: healthcheck를 `-h 127.0.0.1`(TCP)로 변경
- 상세: `docs/troubleshooting/001-mysql-healthcheck-false-positive.md`

**결과**
- MySQL 8.0.46 (utf8mb4 / utf8mb4_unicode_ci / KST), Redis 7 정상 기동
- `mvnw.cmd test` 성공: `HikariPool-1 - Start completed`, Tests run: 1, Failures: 0
- 미확인: 볼륨 초기화 상태에서 healthcheck 수정이 오판을 막는지 재현 검증은 하지 않음
- 커밋: `7f8aa4c` (Initial project skeleton, 아래 항목과 함께 반영)

**반영 파일**
- `.gitattributes` (신규)
- `CLAUDE.md` (신규)
- `src/main/resources/application.yml` (DB 포트 `${DB_PORT:3307}`)
- `docker-compose.yml` (호스트 포트 `${MYSQL_HOST_PORT:-3307}`, healthcheck TCP 변경)
- `docs/troubleshooting/001-mysql-healthcheck-false-positive.md` (신규)
- `docs/project_report.md`

---

## 2026-12-17 GitHub 저장소 연동

**요청**
- 저장소를 GitHub(`https://github.com/joonho998/ticketing`)로 관리

**검토**
- PC 전역 Git 작성자가 회사 이메일로 설정되어 있음 → 이 저장소에만 개인 계정을 로컬 설정 (`--global` 미사용, 회사 저장소 영향 없음)
- 작성자 이메일: 공개 시 이메일 노출을 피하기 위해 GitHub noreply 주소 사용 (계정 ID는 GitHub 공개 API로 확인)
- 브랜치 전략: `main`에는 골격 커밋만 두고, 이후 단계별 작업은 `feature/*` 브랜치 + PR로 merge
- 인증: Git Credential Manager 사용. Claude 실행 환경은 로그인 창을 띄울 수 없어 최초 1회 push는 사용자가 직접 수행

**결과**
- 작성자: `joonho998 <75484261+joonho998@users.noreply.github.com>` (저장소 로컬 설정)
- 기본 브랜치 `main`, 원격 `origin` = `https://github.com/joonho998/ticketing.git`
- 첫 커밋 `7f8aa4c` 생성
- 최초 push 완료 (사용자가 직접 수행, 브라우저 인증). `git ls-remote`로 원격 `main` = `7f8aa4c` 확인

**반영 파일**
- `.git/config` (저장소 로컬 설정, 저장소에 포함되지 않음)
- `docs/project_report.md`

---

## 2026-12-17 첫 화면 (시스템 상태 페이지)

**요청**
- 브라우저로 확인할 수 있는 화면 하나 만들기

**검토**
- 방식 비교: 정적 HTML만 / 정적 HTML + Actuator / Thymeleaf → 정적 HTML + Actuator 선택
  - Actuator는 표준 상태 확인 기능이라 Java 코드 추가가 필요 없고, 4단계 모니터링(Prometheus)에서 재사용 가능
  - Thymeleaf는 현재 불필요 (이후 화면도 JS로 API 호출하는 방식 예정)
- 노출 범위: `health` 엔드포인트만 공개. `show-details: always`는 DB/Redis 상세를 노출하므로 로컬 전용이며 3단계 Gateway에서 접근 제한 예정
- 구성 요소 하나라도 DOWN이면 `/actuator/health`가 HTTP 503을 반환하지만 본문 JSON은 같으므로, 화면에서는 상태 코드와 무관하게 본문을 파싱하도록 작성
- 브랜치: `feature/welcome-page`

**결과**
- `GET /actuator/health` → 200, `status: UP`, `db: UP (MySQL)`, `redis: UP (7.4.12)`
- `GET /` → 200 `text/html` (index.html 제공)
- `mvnw.cmd test` 성공 (Tests run: 1, Failures: 0)
- 브라우저 화면 확인은 사용자 확인 대기

**반영 파일**
- `pom.xml` (`spring-boot-starter-actuator` 추가)
- `src/main/resources/application.yml` (`management.*` 설정 추가)
- `src/main/resources/static/index.html` (신규)
- `docs/project_report.md`

### 후속: 인라인 스크립트 분리

**요청**
- HTML 안에 스크립트를 두지 말고 별도 JS 파일로 분리

**검토**
- 코드 내용은 변경 없이 이동만 함. 로드 위치(`</body>` 직전)를 유지해 DOM 생성 이후 실행되는 조건도 동일
- 파일명은 기능 기준으로 `system-status.js` (이후 화면별 JS 파일 추가 예정)

**결과**
- `GET /` 응답에 인라인 `<script>` 없음, `<script src="/js/system-status.js">` 확인
- `GET /js/system-status.js` → 200 `application/javascript`

**반영 파일**
- `src/main/resources/static/js/system-status.js` (신규)
- `src/main/resources/static/index.html` (인라인 스크립트 제거)

---

## 2026-12-18 인라인 CSS 분리 및 애플리케이션 중단 확인

**요청**
- CSS도 HTML에서 분리
- `http://localhost:8080` 접속 불가 확인

**검토**
- 애플리케이션 중단 원인: Claude Code가 백그라운드로 실행한 `spring-boot:run`이 PC 메모리 부족으로 정리(종료)됨. 앱 자체 오류 아님
  - 확인 시점 여유 메모리 1.4GB / 15.7GB (IntelliJ 약 3GB, Oracle, Chrome 등 사용 중)
  - MySQL/Redis 컨테이너는 영향 없음 (healthy 유지)
  - 4단계에서 큐/모니터링 컨테이너 추가 시 메모리 부족 가능성이 커지므로 재점검 필요
- CSS: 스타일 내용 변경 없이 이동만 함. 레이아웃/카드/배지 등 이후 화면과 공유할 스타일이라 `main.css`로 명명

**결과**
- `index.html`의 `<style>` 블록 제거, `<link rel="stylesheet" href="/css/main.css">`로 교체
- 사용자가 IntelliJ에서 직접 기동 후 브라우저 화면 정상 확인
- 커밋: `1e5b594` (첫 화면 + 스크립트/CSS 분리 + 이전 작업 기록), `feature/welcome-page` 브랜치 push 완료
- 사용자 요청으로 PR 생략: `main`에 fast-forward merge 후 push (`7f8aa4c..1e5b594`)

**반영 파일**
- `src/main/resources/static/css/main.css` (신규)
- `src/main/resources/static/index.html` (인라인 CSS 제거)
- `docs/project_report.md`

---

## 2026-12-18 1단계 PR 1: 스키마, 엔티티, 좌석 조회 API

**요청**
- PR 생략하고 바로 1단계 개발 진행

**검토**
- 미결정 사항은 권장안으로 진행: 요청당 좌석 1개, 테스트 DB는 같은 컨테이너의 `ticketing_test`. 조건부 UPDATE 추가 여부, Redis 락 구현 방식, 역할 분담은 PR 2 이후 결정
- 스키마 관리: Flyway 8.5.13 (Boot 2.7 관리 버전). MySQL 지원이 `flyway-mysql`로 분리되어 있어 함께 추가. `ddl-auto: validate`로 엔티티-테이블 불일치를 기동 시점에 검출
- 시드 데이터는 `db/seed`로 분리 (운영 프로필에서 제외 가능하도록). 공연 1, 회차 1, 좌석 100 (A~J열 x 10, VIP/R/S)
- 테스트 DB: MySQL 초기화 스크립트(`/docker-entrypoint-initdb.d`)는 빈 볼륨에서만 실행되므로, 이 PC의 기존 볼륨에는 수동 생성하고 새 환경용 스크립트를 별도로 추가
- 설계 판단
  - `Seat.version` 컬럼은 만들되 `@Version`은 매핑하지 않음. 매핑하면 모든 수정 경로에 낙관적 락이 자동 적용되어 "제어 없음" 기준선 실험이 성립하지 않음. PR 4에서 설계
  - 연관관계는 모두 LAZY. 회차+공연은 fetch join으로 1쿼리, 좌석 목록은 FK 컬럼 조건으로 조인 없이 1쿼리 (총 2쿼리, 로그로 확인)
  - 엔티티는 `@Setter`/`@Data` 미사용, 기본 생성자 protected. 응답은 DTO로 변환 (엔티티 직접 노출 금지)
  - 오류 응답 공통화: `ErrorCode` enum + `BusinessException` + `@RestControllerAdvice`
  - JPA Auditing은 별도 설정 클래스(`JpaConfig`)에 둠 (슬라이스 테스트 기동 실패 방지)
- 주의 사항 (기록)
  - 벌크 UPDATE(JPQL/네이티브)는 Auditing을 거치지 않아 `updated_at`이 갱신되지 않음 → PR 5(조건부 UPDATE)에서 쿼리에 직접 포함 필요
  - FK 제약이 있으면 InnoDB는 자식 행 INSERT 시 부모 행에 공유 락을 건다. 예매 INSERT와 좌석 락이 상호작용할 수 있어 동시성 실험에서 관찰 대상

**결과**
- `mvnw.cmd test` 성공: Tests run: 4, Failures: 0 (좌석 목록 조회, 없는 회차 404, 잘못된 ID 400, 컨텍스트 로딩)
- Flyway가 `ticketing_test`에 V1(스키마), V1.1(시드) 적용 확인. 마이그레이션 실행 시간 약 13초 (이 PC의 Docker 디스크 I/O가 느린 것으로 추정)
- 개발 DB(`ticketing`)는 애플리케이션을 재기동할 때 Flyway가 자동 적용
- 2026-12-21 사용자가 브라우저에서 `/performances/1/seats` JSON 응답 확인
- 커밋: `06452d9` (`feature/stage1-schema`), PR 생략하고 `main`에 fast-forward merge 후 push (`1e5b594..06452d9`)

**반영 파일**
- `pom.xml` (flyway-core, flyway-mysql)
- `src/main/resources/application.yml` (flyway.locations, ddl-auto: validate)
- `src/main/resources/db/migration/V1__init_schema.sql` (신규)
- `src/main/resources/db/seed/V1_1__seed_local_data.sql` (신규)
- `src/main/java/ticketing/common/config/JpaConfig.java` (신규)
- `src/main/java/ticketing/common/domain/BaseTimeEntity.java` (신규)
- `src/main/java/ticketing/common/exception/{ErrorCode, BusinessException, ErrorResponse, GlobalExceptionHandler}.java` (신규)
- `src/main/java/ticketing/concert/domain/{Concert, Performance}.java` (신규)
- `src/main/java/ticketing/concert/repository/PerformanceRepository.java` (신규)
- `src/main/java/ticketing/seat/domain/{Seat, SeatGrade, SeatStatus}.java` (신규)
- `src/main/java/ticketing/seat/repository/SeatRepository.java` (신규)
- `src/main/java/ticketing/seat/service/SeatQueryService.java` (신규)
- `src/main/java/ticketing/seat/dto/PerformanceSeatsResponse.java` (신규)
- `src/main/java/ticketing/seat/controller/SeatController.java` (신규)
- `src/test/resources/application-test.yml` (신규)
- `src/test/java/ticketing/TicketingApplicationTests.java` (`@ActiveProfiles("test")` 추가)
- `src/test/java/ticketing/seat/controller/SeatControllerTest.java` (신규)
- `docker-compose.yml` (초기화 스크립트 마운트), `docker/mysql/init/01-create-test-db.sql` (신규)
- `README.md`, `CLAUDE.md`, `docs/project_report.md`

---

## 2026-12-21 애플리케이션 기동 실패 (MySQL Connection refused)

**요청**
- Docker Desktop을 켰는데 IntelliJ에서 애플리케이션 기동 시 `CommunicationsException: Communications link failure` / `ConnectException: Connection refused`

**검토 (디버깅)**
- `Connection refused`는 대상 포트(3307)에 수신 중인 프로세스가 없다는 의미 → 컨테이너 상태부터 확인
- `docker ps -a`: `ticketing-mysql`, `ticketing-redis` 모두 `Exited (255)`. 255는 PC 재부팅/절전 등으로 Docker가 비정상 종료될 때 주로 나타남 (추정)
- 컨테이너 재시작 정책이 `no`라서 Docker Desktop을 다시 켜도 컨테이너가 자동 기동되지 않음 → 근본 원인
- 부수 발견: 스택 트레이스에 `java.base/` 모듈 프레임이 있어 IntelliJ 실행 JDK가 8이 아닌 9 이상(17 추정)으로 확인됨. 연결 실패 원인은 아니지만 프로젝트 기준(JDK 8)과 불일치

**결과**
- `docker compose up -d`로 재기동 (초기화 스크립트 마운트 추가로 MySQL 컨테이너 재생성, 볼륨 데이터 유지). MySQL/Redis healthy, `ticketing`, `ticketing_test` DB 유지 확인
- 제안(미반영): Compose에 `restart: unless-stopped` 추가, IntelliJ 실행 JDK를 8로 변경

**반영 파일**
- 없음 (인프라 재기동만 수행)
- `docs/project_report.md`

---

## 2026-12-21 좌석 배치도 화면

**요청**
- 좌석 조회 API가 JSON으로만 나오니 화면으로 보여 주기

**검토**
- 서버 변경 없이 정적 화면만 추가 (첫 화면과 같은 구조: HTML + 별도 JS/CSS, API를 fetch로 호출)
- 좌석 번호(`A-3`)의 열 문자로 줄 단위 배치, 응답 순서(id 오름차순) 유지
- 등급별 색상(VIP/R/S), AVAILABLE이 아닌 좌석은 비활성. 범례의 등급/가격은 응답 데이터에서 구성 (화면에 가격 하드코딩 안 함)
- 회차는 `?performanceId=` 파라미터, 양의 정수가 아니면 1로 대체
- 오류 표시: 서버 공통 오류 응답(`{code, message}`)의 message만 그대로 노출, 네트워크 실패나 JSON이 아닌 응답은 안내 문구로 대체 (작성 중 브라우저 내부 메시지가 노출되는 문제를 발견해 수정)
- 데이터는 `textContent`/`createElement`로만 출력 (XSS 방지)
- "선점하기" 버튼은 비활성. 좌석 선점 API 작업에서 연결
- 브랜치: `feature/stage1-seat-page`

**결과**
- `/`, `/seats.html`, `/js/seats.js`, `/css/seats.css`, `/css/main.css`, `/performances/1/seats` 모두 200 확인
- 첫 화면에 좌석 배치도 링크 추가 확인
- `node --check`로 JS 문법 검사 통과
- 브라우저 렌더링은 사용자 확인 대기

**반영 파일**
- `src/main/resources/static/seats.html` (신규)
- `src/main/resources/static/js/seats.js` (신규)
- `src/main/resources/static/css/seats.css` (신규)
- `src/main/resources/static/index.html` (화면 링크 섹션 추가)
- `src/main/resources/static/css/main.css` (링크 목록 스타일 추가)
- `docs/project_report.md`

---

## 2026-12-21 1단계 예매 흐름 설계 확정 (최대 4석, 선점, 랜덤)

**요청**
- 한 번에 최대 4석 예매, 랜덤 좌석 예매 추가
- 예매 버튼을 누르면 다음 화면에서 좌석이 "찜"(선점)되고, 다른 사용자에게는 이미 예매된 자리처럼 보이게

**검토**
- 여러 좌석은 한 트랜잭션에서 전부 성공 또는 전부 실패. 좌석 id 오름차순으로 잠가 교착 방지. 조건부 UPDATE 방식은 영향받은 행 수가 요청 좌석 수와 같은지 확인해야 함
- 한 예약에 좌석 여러 개가 묶이므로 `reservation` + `reservation_seat` 구조로 V2 마이그레이션 필요 (적용된 V1은 수정하지 않음)
- 랜덤 예매는 `FOR UPDATE SKIP LOCKED` 실험 대상. `ORDER BY RAND() ... FOR UPDATE`는 스캔한 행을 모두 잠글 수 있음 (가설, 실험으로 확인 예정)
- 선점 흐름: AVAILABLE → HELD(만료 시각) → 결제 → RESERVED, 취소/만료 시 AVAILABLE. 현재 좌석 화면은 AVAILABLE이 아닌 좌석을 이미 비활성 처리하므로 선점 즉시 다른 사용자에게 회색으로 보임 (새로고침 기준)

**결과 (사용자 결정: 권장안 전부 채택)**
- 선점 유지 5분(설정값), 만료는 스케줄러로 정리, 다른 사용자 화면은 새로고침으로 시작(polling은 이후)
- 일부 좌석만 가능하면 전체 실패, 랜덤은 등급 선택 후 랜덤, 회차별 사용자 누적 한도는 이후 단계
- `CLAUDE.md`의 "요청당 좌석 1개" 결정을 위 내용으로 갱신

**반영 파일**
- `CLAUDE.md`
- `docs/project_report.md`

---

## 2026-12-22 V2 마이그레이션 + 1~4석 선점 API (방식 0: 제어 없음)

**요청**
- 다음 작업 진행 (방식 0 코드는 Claude가 작성, 조건부 UPDATE 방식은 비교 대상에 추가하기로 결정)

**검토**
- 예매 1건에 좌석 여러 개 → `reservation.seat_id` 제거, `reservation_seat` 추가 (V2, 적용된 V1은 수정 안 함). reservation은 빈 테이블이라 ALTER 즉시 완료. MySQL DDL은 트랜잭션이 아니므로 중간 실패 시 수동 복구 + `flyway repair` 필요 (SQL 주석에 명시)
- `reservation_seat.seat_id`는 UNIQUE 없음 (취소/만료 후 재선점 허용). MySQL에 부분 인덱스가 없어 "좌석당 진행 중 선점 1건"은 제약으로 강제 불가
- 예매 상태는 V1 주석과 맞춰 `HELD / CONFIRMED / CANCELLED / EXPIRED` (좌석 상태의 확정은 `RESERVED`)
- 동시성 제어는 `SeatHoldStrategy` 인터페이스로 분리, `ticketing.hold.strategy` 설정(`@ConditionalOnProperty`)으로 선택. 좌석 id는 중복 없이 오름차순으로 정렬해 전달 (이후 락 방식의 교착 방지)
- 사용자 식별은 3단계 인증 전까지 `X-User-Id` 헤더 (임의 값 전송 가능, WARNING 주석)
- **교착 가설 검증**: Reservation/ReservationSeat는 IDENTITY 키라 `save()` 즉시 INSERT되고, reservation_seat INSERT는 FK 검사로 좌석 행에 공유 잠금(S)을 건다. 좌석 UPDATE가 커밋 직전에 나가면 두 트랜잭션이 S 잠금을 쥔 채 서로 배타 잠금(X)을 기다려 교착
  - `flush()`를 빼고 동시 10건 실행 → 8건이 `Deadlock found when trying to get lock`으로 실패 (가설 확인)
  - 방식 0은 좌석 UPDATE를 먼저 flush한 뒤 INSERT하도록 구현. 방식 1~4도 같은 규칙을 인터페이스 주석에 명시

**결과**
- `POST /performances/{performanceId}/holds` (헤더 `X-User-Id`, 본문 `{"seatIds":[...]}`) → 201 `{reservationId, status, totalPrice, expiresAt, seats}`
- 오류: 좌석 수 0/5개 이상, 중복, 본문/헤더 누락 → 400 `INVALID_REQUEST` / 없는 회차 → 404 `PERFORMANCE_NOT_FOUND` / 회차에 없는 좌석 → 404 `SEAT_NOT_FOUND` / 선점 불가 좌석 포함 → 409 `SEAT_NOT_AVAILABLE` (전부 롤백)
- 테스트 11건 통과 (신규: 선점 API 6건, 동시성 1건)
- **기준선 측정**: 좌석 1개에 동시 요청 10건 → 10건 모두 성공, reservation_seat 10행 (중복 선점 재현)
- 개발 DB(`ticketing`)에는 다음 애플리케이션 기동 시 V2가 적용됨
- 이전 작업 커밋: `d4eb801` (좌석 배치도 화면, 예매 흐름 설계 확정)

**반영 파일**
- `src/main/resources/db/migration/V2__reservation_multi_seat.sql` (신규)
- `src/main/java/ticketing/reservation/domain/Reservation.java`, `ReservationSeat.java`, `ReservationStatus.java` (신규)
- `src/main/java/ticketing/reservation/repository/ReservationRepository.java` (신규)
- `src/main/java/ticketing/reservation/strategy/SeatHoldStrategy.java`, `NoControlSeatHoldStrategy.java` (신규)
- `src/main/java/ticketing/reservation/config/HoldProperties.java` (신규)
- `src/main/java/ticketing/reservation/dto/HoldRequest.java`, `HoldResponse.java` (신규)
- `src/main/java/ticketing/reservation/service/SeatHoldService.java` (신규)
- `src/main/java/ticketing/reservation/controller/SeatHoldController.java` (신규)
- `src/main/java/ticketing/seat/domain/Seat.java` (`hold()` 추가)
- `src/main/java/ticketing/seat/repository/SeatRepository.java` (회차+id 목록 조회 추가)
- `src/main/java/ticketing/common/exception/ErrorCode.java`, `GlobalExceptionHandler.java` (오류 코드, 400 처리 추가)
- `src/main/resources/application.yml` (`ticketing.hold.*`)
- `src/test/java/ticketing/reservation/controller/SeatHoldControllerTest.java`, `src/test/java/ticketing/reservation/SeatHoldConcurrencyTest.java`, `src/test/java/ticketing/support/HoldDataCleaner.java` (신규)
- `docs/project_report.md`

---

## 2026-12-22 선점/예매 좌석 색상 변경

**요청**
- 좌석 화면에서 선점된 좌석이 색으로 구분되지 않음 → 진한 회색으로 변경

**검토**
- API는 HELD를 정상 반환했고 화면도 비활성 처리 중이었음. 실제 문제는 옅은 회색(`#e5e7eb`)이 VIP 배경(`#ede9fe`)과 거의 구분되지 않는 것 (새로고침 후 사용자 확인)
- `--unavailable` 변수를 "예매하기" 버튼 비활성 글자색도 쓰고 있어, 흰색으로 바꾸면 버튼 글자가 사라짐 → 버튼은 `--unavailable-bg`(기존과 같은 `#9ca3af`)를 쓰도록 함께 수정

**결과**
- 선점/예매 좌석: 배경 `#9ca3af`, 글자 흰색. 범례 색도 같은 변수로 함께 변경

**반영 파일**
- `src/main/resources/static/css/seats.css`
- `docs/project_report.md`

---

## 2026-12-22 최대 4석 선택(드래그) + 결제 대기 화면 + 확정/취소 + 만료 스케줄러

**요청**
- 좌석 화면에서 선점 이후 흐름까지 진행, 좌석을 드래그로도 선택
- 결정: 드래그는 처음 누른 좌석 기준 추가/해제, 사용자 번호는 브라우저별 자동 생성, 터치는 탭으로만 선택

**검토**
- 확정/취소/만료가 같은 예매를 동시에 처리하는 경우(결제 순간 만료 등): 세 작업 모두 예매 행을 `SELECT ... FOR UPDATE`로 잠근 뒤 HELD 여부를 다시 확인. 먼저 잠근 쪽만 처리되고 나중 쪽은 409(이미 처리됨) 또는 건너뜀
- 남은 시간은 서버가 `remainingSeconds`로 계산해 내려줌 (브라우저 시계 오차 영향 제거)
- 다른 사용자의 예매는 403이 아니라 404 (존재 여부 비노출)
- 만료 스케줄러: 30초 주기(`fixedDelay`), 대상 조회는 기존 인덱스 `(status, expires_at)` 사용, 예매 1건마다 별도 트랜잭션(`TransactionTemplate`). 한 건 실패가 나머지를 막지 않고, 잠금을 오래 쥐지 않음. 테스트 프로필에서는 끄고 서비스를 직접 호출
- 방식 0의 중복 선점 상태 처리: 확정은 좌석이 HELD일 때만 성공(두 번째 확정은 409로 실패, 중복 선점이 결제 단계에서 드러남). 반환(취소/만료)은 HELD일 때만 AVAILABLE로 바꾸고 예외를 던지지 않음 (그렇지 않으면 남은 예매가 영영 취소/만료되지 못함)
- Hibernate 설정 추가: `default_batch_fetch_size: 100`(LAZY 연관을 IN으로 묶어 조회), `order_updates: true`(UPDATE를 PK 순으로 실행해 잠금 순서 고정)
- 선점 API 응답을 예매 조회와 같은 `ReservationResponse`로 통일 (`HoldResponse` 삭제, 사용하던 화면 없음)
- 화면: 공통 `api.js`(사용자 번호 + fetch 도우미)로 분리. 드래그는 pointer 이벤트로 구현, 마우스 클릭이 click 이벤트에서 두 번 처리되지 않도록 `detail`과 포인터 종류로 구분 (좌석 A에서 누르고 B에서 떼면 click이 부모 요소에서 발생하는 경우를 작성 중 발견해 수정)

**결과**
- API: `GET /reservations/{id}`, `POST /reservations/{id}/confirm`, `POST /reservations/{id}/cancel` (모두 `X-User-Id` 필요)
- 화면: 좌석 배치도(클릭/드래그 최대 4석, 총액, 예매하기) → `reservation.html`(카운트다운, 결제하기, 취소, 완료/취소/시간 초과 표시)
- 테스트 19건 통과 (신규: 예매 API 6건, 만료 2건)
- 브라우저 동작(드래그, 카운트다운)은 사용자 확인 대기
- 이전 작업 커밋: `1b4ee95` (V2 마이그레이션 + 선점 API)

**반영 파일**
- `src/main/java/ticketing/reservation/controller/ReservationController.java` (신규)
- `src/main/java/ticketing/reservation/service/ReservationService.java`, `ReservationExpiryService.java` (신규)
- `src/main/java/ticketing/reservation/scheduler/ReservationExpiryScheduler.java` (신규)
- `src/main/java/ticketing/common/config/SchedulingConfig.java` (신규)
- `src/main/java/ticketing/reservation/dto/ReservationResponse.java` (신규), `HoldResponse.java` (삭제)
- `src/main/java/ticketing/reservation/domain/Reservation.java` (확정/취소/만료), `src/main/java/ticketing/seat/domain/Seat.java` (reserve/release)
- `src/main/java/ticketing/reservation/repository/ReservationRepository.java` (잠금 조회, 만료 대상 조회)
- `src/main/java/ticketing/reservation/service/SeatHoldService.java`, `src/main/java/ticketing/reservation/controller/SeatHoldController.java` (응답 타입)
- `src/main/java/ticketing/common/exception/ErrorCode.java`
- `src/main/resources/application.yml`, `src/test/resources/application-test.yml`
- `src/main/resources/static/seats.html`, `js/seats.js`, `css/seats.css`, `css/main.css`
- `src/main/resources/static/reservation.html`, `js/reservation.js`, `css/reservation.css`, `js/api.js` (신규)
- `src/test/java/ticketing/reservation/controller/ReservationControllerTest.java`, `src/test/java/ticketing/reservation/service/ReservationExpiryServiceTest.java` (신규), `SeatHoldControllerTest.java` (수정)
- `docs/project_report.md`

---

## 2026-12-22 결제 화면 이탈 시 좌석 묶임 해결 (좌석 다시 선택, 결제 대기 안내, 회차당 선점 1건)

**요청**
- 결제 화면에서 취소하지 않고 좌석 화면으로 돌아가면 본인도 다른 사람도 5분 동안 그 좌석을 잡을 수 없는 문제

**검토**
- 문제 3가지: 본인 선점도 남의 선점처럼 회색이라 다시 고를 수 없음 / 결제 의사가 없는 좌석이 만료까지 묶임 / 뒤로 갔다가 다시 예매하면 같은 사용자의 선점이 계속 쌓임 (한 사람이 좌석을 무제한으로 묶을 수 있는 구멍)
- 대안: (A) 결제 화면 [좌석 다시 선택] (B) 좌석 화면 결제 대기 안내 (C) 회차당 사용자 선점 1건 (D) 화면 이탈 시 자동 취소 → 사용자 결정: A+B+C. D는 새로고침에도 취소되고 모바일에서 요청 누락이 잦아 제외
- C 구현: 새 선점 트랜잭션 안에서 같은 회차의 기존 HELD 예매를 잠그고(FOR UPDATE) 취소(시간이 지났으면 만료)한 뒤 flush, 그다음 새 좌석 선점. 기존 좌석을 먼저 풀어야 방금까지 잡고 있던 좌석을 다시 고를 수 있음. 새 선점이 실패하면 기존 취소도 함께 롤백
- reservation에 회차 컬럼이 없어 reservation_seat → seat.performance_id로 조회 (스키마 변경 없음)
- 결제 대기 예매 조회는 없으면 204. 화면 공통 fetch 도우미에 204 처리 추가
- 좌석 화면 카운트다운이 0이 될 때: 서버는 남은 초를 내림해서 주므로 화면이 1초 미만 먼저 0이 될 수 있음 → 즉시 재조회하면 서버가 아직 "시간 남음"으로 답해 재조회가 반복될 수 있어 1.5초 뒤 재조회 (작성 중 발견)
- 기존 테스트 중 같은 사용자로 두 번 선점하던 케이스(409 기대)는 새 규칙에서 성공하므로 다른 사용자로 변경

**결과**
- API: `GET /performances/{id}/reservations/active` (내 결제 대기 예매, 없으면 204), 선점 시 같은 회차 기존 선점 자동 취소
- 결제 화면: [좌석 다시 선택] (선점 취소 후 좌석 화면 이동). 결제 대기 중에는 단순 "돌아가기" 링크 숨김
- 좌석 화면: 결제 대기 안내(좌석, 총액, 남은 시간, [선점 취소], [결제 계속]), 내 선점 좌석은 점선 테두리로 표시하고 다시 선택 가능
- 테스트 22건 통과 (신규: 재선점 시 기존 취소, 실패 시 기존 유지, 결제 대기 조회)
- 브라우저 동작은 사용자 확인 대기

**반영 파일**
- `src/main/java/ticketing/reservation/repository/ReservationRepository.java` (사용자+회차 예매 조회)
- `src/main/java/ticketing/reservation/service/SeatHoldService.java` (기존 선점 자동 취소)
- `src/main/java/ticketing/reservation/service/ReservationService.java`, `src/main/java/ticketing/reservation/controller/ReservationController.java` (결제 대기 조회)
- `src/main/resources/static/seats.html`, `js/seats.js`, `css/seats.css`
- `src/main/resources/static/reservation.html`, `js/reservation.js`, `css/reservation.css`, `js/api.js`
- `src/test/java/ticketing/reservation/controller/SeatHoldControllerTest.java`, `ReservationControllerTest.java`, `src/test/java/ticketing/reservation/service/ReservationExpiryServiceTest.java`
- `docs/project_report.md`
