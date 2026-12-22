package ticketing.reservation.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import ticketing.reservation.service.SeatHoldService;
import ticketing.support.HoldDataCleaner;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 예매 조회 / 확정 / 취소 API 통합 테스트 (ticketing_test DB).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReservationControllerTest {

    private static final long OWNER = 1L;
    private static final long OTHER = 2L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SeatHoldService seatHoldService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    @AfterEach
    void reset() {
        HoldDataCleaner.reset(jdbcTemplate);
    }

    /** 좌석 1, 2를 OWNER로 선점하고 예매 id 반환 */
    private long holdSeats() {
        return seatHoldService.hold(1L, OWNER, Arrays.asList(1L, 2L)).getReservationId();
    }

    private String seatStatus(long seatId) {
        return jdbcTemplate.queryForObject("SELECT status FROM seat WHERE id = ?", String.class, seatId);
    }

    @Test
    @DisplayName("본인 예매를 조회하면 좌석, 총액, 남은 시간을 반환한다")
    void get_own() throws Exception {
        long id = holdSeats();

        mockMvc.perform(get("/reservations/" + id).header("X-User-Id", OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HELD"))
                .andExpect(jsonPath("$.totalPrice").value(300000))
                .andExpect(jsonPath("$.seats.length()").value(2))
                .andExpect(jsonPath("$.seats[0].seatNo").value("A-1"));
    }

    @Test
    @DisplayName("다른 사용자의 예매는 조회/확정/취소 모두 404를 반환한다")
    void otherUser_notFound() throws Exception {
        long id = holdSeats();

        mockMvc.perform(get("/reservations/" + id).header("X-User-Id", OTHER))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESERVATION_NOT_FOUND"));
        mockMvc.perform(post("/reservations/" + id + "/confirm").header("X-User-Id", OTHER))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/reservations/" + id + "/cancel").header("X-User-Id", OTHER))
                .andExpect(status().isNotFound());

        assertThat(seatStatus(1)).isEqualTo("HELD");
    }

    @Test
    @DisplayName("결제하면 예매는 CONFIRMED, 좌석은 RESERVED가 되고 다시 결제하면 409")
    void confirm() throws Exception {
        long id = holdSeats();

        mockMvc.perform(post("/reservations/" + id + "/confirm").header("X-User-Id", OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.remainingSeconds").value(0));

        assertThat(seatStatus(1)).isEqualTo("RESERVED");
        assertThat(seatStatus(2)).isEqualTo("RESERVED");

        mockMvc.perform(post("/reservations/" + id + "/confirm").header("X-User-Id", OWNER))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RESERVATION_NOT_HELD"));
    }

    @Test
    @DisplayName("취소하면 예매는 CANCELLED, 좌석은 AVAILABLE이 되고 이후 결제하면 409")
    void cancel() throws Exception {
        long id = holdSeats();

        mockMvc.perform(post("/reservations/" + id + "/cancel").header("X-User-Id", OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(seatStatus(1)).isEqualTo("AVAILABLE");
        assertThat(seatStatus(2)).isEqualTo("AVAILABLE");

        mockMvc.perform(post("/reservations/" + id + "/confirm").header("X-User-Id", OWNER))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RESERVATION_NOT_HELD"));
    }

    @Test
    @DisplayName("결제 시간이 지난 예매를 결제하면 409 HOLD_EXPIRED, 좌석은 HELD 유지 (스케줄러가 정리)")
    void confirm_afterExpiry() throws Exception {
        long id = holdSeats();
        jdbcTemplate.update("UPDATE reservation SET expires_at = NOW(6) - INTERVAL 1 SECOND WHERE id = ?", id);

        mockMvc.perform(post("/reservations/" + id + "/confirm").header("X-User-Id", OWNER))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("HOLD_EXPIRED"));

        assertThat(seatStatus(1)).isEqualTo("HELD");
    }

    @Test
    @DisplayName("결제 대기 중인 내 예매를 회차 기준으로 조회한다. 없거나 시간이 지났으면 204")
    void getActive() throws Exception {
        mockMvc.perform(get("/performances/1/reservations/active").header("X-User-Id", OWNER))
                .andExpect(status().isNoContent());

        long id = holdSeats();

        mockMvc.perform(get("/performances/1/reservations/active").header("X-User-Id", OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservationId").value(id))
                .andExpect(jsonPath("$.seats.length()").value(2));
        mockMvc.perform(get("/performances/1/reservations/active").header("X-User-Id", OTHER))
                .andExpect(status().isNoContent());

        jdbcTemplate.update("UPDATE reservation SET expires_at = NOW(6) - INTERVAL 1 SECOND WHERE id = ?", id);
        mockMvc.perform(get("/performances/1/reservations/active").header("X-User-Id", OWNER))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("없는 예매는 404")
    void notFound() throws Exception {
        mockMvc.perform(get("/reservations/999999").header("X-User-Id", OWNER))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESERVATION_NOT_FOUND"));
    }
}
