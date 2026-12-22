package ticketing.reservation.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import ticketing.support.HoldDataCleaner;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 만료 처리 테스트. 테스트 프로필에서는 스케줄러가 꺼져 있어 서비스를 직접 호출한다.
 */
@SpringBootTest
@ActiveProfiles("test")
class ReservationExpiryServiceTest {

    @Autowired
    private ReservationExpiryService reservationExpiryService;

    @Autowired
    private SeatHoldService seatHoldService;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    @AfterEach
    void reset() {
        HoldDataCleaner.reset(jdbcTemplate);
    }

    private void makeOverdue(long reservationId) {
        jdbcTemplate.update("UPDATE reservation SET expires_at = NOW(6) - INTERVAL 1 SECOND WHERE id = ?", reservationId);
    }

    private String reservationStatus(long id) {
        return jdbcTemplate.queryForObject("SELECT status FROM reservation WHERE id = ?", String.class, id);
    }

    private String seatStatus(long seatId) {
        return jdbcTemplate.queryForObject("SELECT status FROM seat WHERE id = ?", String.class, seatId);
    }

    @Test
    @DisplayName("시간이 지난 선점만 EXPIRED로 바뀌고 좌석이 반환된다")
    void expireOverdue() {
        long overdue = seatHoldService.hold(1L, 1L, Arrays.asList(1L, 2L)).getReservationId();
        long active = seatHoldService.hold(1L, 2L, Collections.singletonList(3L)).getReservationId();
        makeOverdue(overdue);

        int expired = reservationExpiryService.expireOverdue(LocalDateTime.now());

        assertThat(expired).isEqualTo(1);
        assertThat(reservationStatus(overdue)).isEqualTo("EXPIRED");
        assertThat(seatStatus(1)).isEqualTo("AVAILABLE");
        assertThat(seatStatus(2)).isEqualTo("AVAILABLE");
        assertThat(reservationStatus(active)).isEqualTo("HELD");
        assertThat(seatStatus(3)).isEqualTo("HELD");
    }

    @Test
    @DisplayName("이미 확정/취소된 예매는 시간이 지나도 만료 처리하지 않는다")
    void skipFinished() {
        long confirmed = seatHoldService.hold(1L, 1L, Collections.singletonList(1L)).getReservationId();
        // 같은 사용자가 다시 선점하면 기존 선점이 취소되므로 사용자를 나눈다
        long cancelled = seatHoldService.hold(1L, 2L, Collections.singletonList(2L)).getReservationId();
        reservationService.confirm(confirmed, 1L);
        reservationService.cancel(cancelled, 2L);
        makeOverdue(confirmed);
        makeOverdue(cancelled);

        int expired = reservationExpiryService.expireOverdue(LocalDateTime.now());

        assertThat(expired).isZero();
        assertThat(reservationStatus(confirmed)).isEqualTo("CONFIRMED");
        assertThat(seatStatus(1)).isEqualTo("RESERVED");
        assertThat(reservationStatus(cancelled)).isEqualTo("CANCELLED");
    }
}
