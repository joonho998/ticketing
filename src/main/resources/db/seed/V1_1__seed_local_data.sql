-- 로컬 개발/테스트용 데이터. WARNING: 운영 환경에서는 실행하지 않는다 (flyway.locations에서 db/seed 제외)
-- 공연 1개, 회차 1개, 좌석 100개 (A~J열 x 1~10번)

INSERT INTO concert (id, title, venue, created_at, updated_at)
VALUES (1, '2027 신년 콘서트', '올림픽공원 KSPO DOME', NOW(6), NOW(6));

INSERT INTO performance (id, concert_id, start_at, open_at, created_at, updated_at)
VALUES (1, 1, '2027-01-15 19:00:00', '2026-12-01 20:00:00', NOW(6), NOW(6));

-- A~B열: VIP, C~E열: R, F~J열: S
INSERT INTO seat (performance_id, seat_no, grade, price, status, version, created_at, updated_at)
WITH RECURSIVE n AS (
    SELECT 0 AS i
    UNION ALL
    SELECT i + 1 FROM n WHERE i < 99
)
SELECT 1,
       CONCAT(CHAR(65 + FLOOR(i / 10) USING utf8mb4), '-', (i MOD 10) + 1),
       CASE WHEN i < 20 THEN 'VIP' WHEN i < 50 THEN 'R' ELSE 'S' END,
       CASE WHEN i < 20 THEN 150000 WHEN i < 50 THEN 120000 ELSE 90000 END,
       'AVAILABLE',
       0,
       NOW(6),
       NOW(6)
FROM n;
