# 001. MySQL 컨테이너가 healthy인데 애플리케이션 접속 실패

- 날짜: 2026-12-17
- 영역: 로컬 인프라 (Docker Compose, MySQL 8.0)

## 현상

- `docker compose up -d` 후 MySQL 컨테이너 상태가 `healthy`로 표시됨
- 그런데 테스트(`@SpringBootTest`) 실행 시 HikariCP 초기화 실패
  ```
  com.mysql.cj.jdbc.exceptions.CommunicationsException: Communications link failure
  ```
- 같은 시점에 컨테이너 안에서 앱 계정으로 접속해도 실패
  ```
  ERROR 1045 (28000): Access denied for user 'ticketing'@'localhost'
  ```

## 원인 분석

컨테이너 로그로 초기화 단계를 확인함.

```
10:58:10 Initializing database files
11:04:55 Database files initialized          <- 데이터 파일 초기화에 약 7분 소요
11:05:19 Temporary server started            <- 임시 서버: port 0 (소켓만 열림)
11:05:30 Creating user ticketing             <- 이 시점 전에는 앱 계정이 없음
11:06:05 MySQL init process done
11:06:16 ready for connections ... port: 3306 <- 실제 서버
```

1. 공식 MySQL 이미지는 첫 기동 시 **임시 서버**를 띄워 DB와 사용자를 만든 뒤 재시작한다. 임시 서버는 TCP 포트를 열지 않고(port 0) 유닉스 소켓만 연다.
2. healthcheck가 `mysqladmin ping -h localhost`였다. MySQL 클라이언트는 `localhost`를 **유닉스 소켓 접속**으로 해석하므로 임시 서버에도 응답이 와서 `healthy`로 오판했다.
3. 그 시점에는 앱 계정이 아직 없었고(1045), 호스트에서 3307 TCP로 붙는 애플리케이션은 접속할 서버 자체가 없었다(Communications link failure).
4. 초기화가 7분 가까이 걸려 오판 구간이 길어졌다. 느린 원인은 확인하지 못했다 (추정: Windows의 Docker Desktop 볼륨 I/O 또는 보안 소프트웨어 검사).

## 해결

healthcheck를 TCP 접속으로 강제했다.

```yaml
healthcheck:
  test: ["CMD", "mysqladmin", "ping", "-h", "127.0.0.1", "-uroot", "-proot"]
```

`127.0.0.1`은 TCP로 접속하므로 port 0인 임시 서버에는 응답하지 않고, 실제 서버가 3306을 연 뒤에만 `healthy`가 된다.

## 검증

- 수정 후 `docker compose up -d` → `healthy` 확인 → `mvnw.cmd test` 성공 (`HikariPool-1 - Start completed`, Tests run: 1, Failures: 0)
- 한계: 이미 초기화된 볼륨에서 다시 띄운 것이라 "초기화 중 오판"이 재현되지 않는 것까지는 확인하지 못했다. 볼륨을 지우고(`docker compose down -v`) 다시 띄우면 재현 여부를 확인할 수 있다.

## 배운 점

- `localhost`와 `127.0.0.1`은 MySQL 클라이언트에서 접속 방식(소켓 / TCP)이 다르다.
- healthcheck는 "실제 클라이언트가 붙는 방식"과 같은 경로로 확인해야 의미가 있다.
- `depends_on: condition: service_healthy`로 앱 컨테이너를 붙일 때 이 문제가 그대로 장애로 이어지므로, 앱을 컨테이너화하기 전에 잡아 둔 것이 유효하다.
