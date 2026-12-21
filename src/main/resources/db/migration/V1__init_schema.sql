-- 1단계 스키마: 공연(concert) - 회차(performance) - 좌석(seat) - 예매(reservation)

CREATE TABLE concert (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    title      VARCHAR(200) NOT NULL,
    venue      VARCHAR(200) NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE performance (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    concert_id BIGINT      NOT NULL,
    start_at   DATETIME(6) NOT NULL COMMENT '공연 시작 시각',
    open_at    DATETIME(6) NOT NULL COMMENT '예매 오픈 시각',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_performance_concert FOREIGN KEY (concert_id) REFERENCES concert (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 동시성 경쟁 대상 테이블. 좌석 상태를 이 행에 두어 락 대상을 좌석 1행으로 한정한다.
CREATE TABLE seat (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    performance_id BIGINT      NOT NULL,
    seat_no        VARCHAR(10) NOT NULL COMMENT '좌석 번호 (예: A-1)',
    grade          VARCHAR(10) NOT NULL COMMENT 'VIP / R / S',
    price          INT         NOT NULL,
    status         VARCHAR(20) NOT NULL COMMENT 'AVAILABLE / HELD / RESERVED',
    version        BIGINT      NOT NULL DEFAULT 0 COMMENT '낙관적 락용 (엔티티 매핑은 낙관적 락 단계에서 추가)',
    created_at     DATETIME(6) NOT NULL,
    updated_at     DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_seat_performance_seat_no (performance_id, seat_no),
    CONSTRAINT fk_seat_performance FOREIGN KEY (performance_id) REFERENCES performance (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE reservation (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    seat_id    BIGINT      NOT NULL,
    user_id    BIGINT      NOT NULL COMMENT '3단계 인증 전까지 X-User-Id 헤더 값',
    status     VARCHAR(20) NOT NULL COMMENT 'HELD / CONFIRMED / CANCELLED / EXPIRED',
    expires_at DATETIME(6) NULL COMMENT '선점 만료 시각 (HELD 상태에서만 의미)',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_reservation_user (user_id),
    KEY idx_reservation_status_expires (status, expires_at),
    CONSTRAINT fk_reservation_seat FOREIGN KEY (seat_id) REFERENCES seat (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
