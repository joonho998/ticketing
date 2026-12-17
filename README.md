# Ticketing

공연 티켓 예매 플랫폼 사이드 프로젝트.
트래픽 집중 상황의 동시성 제어, 결제 정합성, 메시지 큐 비교, 운영 분석까지 단계적으로 구현한다.

## 로드맵

| 단계 | 내용 | 상태 |
|------|------|------|
| 1 | 예매 + 동시성 제어 (비관적 락 / 낙관적 락 / Redis 분산락 비교) | 진행 중 |
| 2 | 결제/정산 (멱등성, 보상 트랜잭션, 정산 배치) | 예정 |
| 3 | API Gateway / Rate Limiter | 예정 |
| 4 | 로그/이벤트 파이프라인 (Kafka / RabbitMQ / Redis Streams 전환 비교) | 예정 |
| 5 | 슬로우 쿼리 분석기 | 예정 |
| 6 | LLM 운영 어시스턴트 | 예정 |
| - | Java 8 → 17, Spring Boot 2.7 → 3.x 마이그레이션 | 예정 |

## 기술 스택

- Java 8, Spring Boot 2.7.18, Maven
- Spring Data JPA, MySQL 8.0, Redis 7
- Lombok
- Docker Compose (로컬 인프라)

## 로컬 실행

사전 조건: JDK 8, Docker Desktop

```bash
# 1. 인프라 실행 (MySQL: localhost:3307, Redis: localhost:6379)
docker compose up -d

# 2. 애플리케이션 실행
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

## 문서

- `docs/adr/` : 기술 결정 기록
- `docs/troubleshooting/` : 문제 해결 기록
- `docs/benchmark/` : 성능 측정 결과
- `docs/project_report.md` : 작업 이력
