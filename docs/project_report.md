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
- 화면 확인은 애플리케이션 재기동 후 진행 필요

**반영 파일**
- `src/main/resources/static/css/main.css` (신규)
- `src/main/resources/static/index.html` (인라인 CSS 제거)
- `docs/project_report.md`
