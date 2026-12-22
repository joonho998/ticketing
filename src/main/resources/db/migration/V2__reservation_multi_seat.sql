-- 예매 1건에 좌석 1~4개를 담도록 변경: reservation.seat_id 제거, reservation_seat 추가
--
-- WARNING: MySQL DDL은 트랜잭션으로 묶이지 않는다. 중간 문장이 실패하면 앞 문장만 적용된 상태로 남고
--          Flyway 이력은 실패로 기록된다. 이 경우 수동으로 상태를 맞춘 뒤 flyway repair가 필요하다.
-- 잠금/성능: 작성 시점에 reservation은 빈 테이블(사용 코드 없음)이라 ALTER가 즉시 끝난다.
--            데이터가 있는 테이블이었다면 seat_id 삭제로 데이터가 사라지므로 이 방식은 쓸 수 없다.
-- 롤백: Flyway Community는 undo가 없다. 되돌리려면 반대 작업(V3)을 새로 작성한다.

-- FK를 먼저 지우고 컬럼을 지운다 (FK가 걸린 컬럼은 바로 삭제할 수 없음)
ALTER TABLE reservation DROP FOREIGN KEY fk_reservation_seat;

ALTER TABLE reservation
    DROP COLUMN seat_id,
    ADD COLUMN total_price INT NOT NULL COMMENT '선점 좌석 가격 합계' AFTER status;

-- 예매에 포함된 좌석. 선점 시점의 가격을 복사해 둔다 (이후 좌석 가격이 바뀌어도 예매 금액 유지)
-- seat_id에 UNIQUE를 걸지 않는 이유: 취소/만료된 예매의 행이 남아 있어도 같은 좌석을 다시 선점할 수 있어야 함
CREATE TABLE reservation_seat (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    reservation_id BIGINT      NOT NULL,
    seat_id        BIGINT      NOT NULL,
    price          INT         NOT NULL COMMENT '선점 시점 좌석 가격',
    created_at     DATETIME(6) NOT NULL,
    updated_at     DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_reservation_seat (reservation_id, seat_id),
    KEY idx_reservation_seat_seat (seat_id),
    CONSTRAINT fk_reservation_seat_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id),
    CONSTRAINT fk_reservation_seat_seat FOREIGN KEY (seat_id) REFERENCES seat (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
