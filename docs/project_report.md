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
- 커밋: 없음 (요청 시 진행)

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
- 커밋: 없음 (요청 시 진행)

**반영 파일**
- `.gitattributes` (신규)
- `CLAUDE.md` (신규)
- `src/main/resources/application.yml` (DB 포트 `${DB_PORT:3307}`)
- `docker-compose.yml` (호스트 포트 `${MYSQL_HOST_PORT:-3307}`, healthcheck TCP 변경)
- `docs/troubleshooting/001-mysql-healthcheck-false-positive.md` (신규)
- `docs/project_report.md`
