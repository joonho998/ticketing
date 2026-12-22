package ticketing.reservation.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ticketing.support.HoldDataCleaner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.both;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 좌석 선점 API 통합 테스트 (ticketing_test DB, 시드 좌석 1~100 사용).
 * 시드: id 1~20 VIP 150000, 21~50 R 120000, 51~100 S 90000
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SeatHoldControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    @AfterEach
    void reset() {
        HoldDataCleaner.reset(jdbcTemplate);
    }

    private ResultActions hold(String body) throws Exception {
        return holdAs(1L, body);
    }

    private ResultActions holdAs(long userId, String body) throws Exception {
        return mockMvc.perform(post("/performances/1/holds")
                .header("X-User-Id", String.valueOf(userId))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String seatStatus(long seatId) {
        return jdbcTemplate.queryForObject("SELECT status FROM seat WHERE id = ?", String.class, seatId);
    }

    private String reservationStatus(long id) {
        return jdbcTemplate.queryForObject("SELECT status FROM reservation WHERE id = ?", String.class, id);
    }

    @Test
    @DisplayName("좌석 2개를 선점하면 201과 예매 정보를 반환하고 좌석이 HELD가 된다")
    void hold_success() throws Exception {
        hold("{\"seatIds\":[21,1]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reservationId").value(notNullValue()))
                .andExpect(jsonPath("$.status").value("HELD"))
                .andExpect(jsonPath("$.totalPrice").value(270000))
                .andExpect(jsonPath("$.expiresAt").value(notNullValue()))
                .andExpect(jsonPath("$.performanceId").value(1))
                .andExpect(jsonPath("$.remainingSeconds").value(both(greaterThan(290)).and(lessThanOrEqualTo(300))))
                .andExpect(jsonPath("$.seats.length()").value(2))
                .andExpect(jsonPath("$.seats[0].seatId").value(1))   // id 오름차순
                .andExpect(jsonPath("$.seats[1].seatId").value(21));

        mockMvc.perform(get("/performances/1/seats"))
                .andExpect(jsonPath("$.availableSeats").value(98))
                .andExpect(jsonPath("$.seats[0].status").value("HELD"))
                .andExpect(jsonPath("$.seats[20].status").value("HELD"));
    }

    @Test
    @DisplayName("다른 사용자가 선점한 좌석을 선점하면 409를 반환한다")
    void hold_alreadyHeld() throws Exception {
        holdAs(1L, "{\"seatIds\":[1]}").andExpect(status().isCreated());

        holdAs(2L, "{\"seatIds\":[1]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SEAT_NOT_AVAILABLE"));
    }

    @Test
    @DisplayName("좌석 중 하나라도 선점할 수 없으면 전부 실패한다 (나머지 좌석도 AVAILABLE 유지)")
    void hold_allOrNothing() throws Exception {
        holdAs(1L, "{\"seatIds\":[3]}").andExpect(status().isCreated());

        holdAs(2L, "{\"seatIds\":[2,3,4]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SEAT_NOT_AVAILABLE"));

        mockMvc.perform(get("/performances/1/seats"))
                .andExpect(jsonPath("$.availableSeats").value(99))
                .andExpect(jsonPath("$.seats[1].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.seats[3].status").value("AVAILABLE"));
    }

    @Test
    @DisplayName("같은 사용자가 다시 선점하면 기존 선점은 취소되고, 잡고 있던 좌석도 다시 고를 수 있다")
    void hold_againReleasesPrevious() throws Exception {
        String first = holdAs(1L, "{\"seatIds\":[1,2]}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long firstId = JsonPath.parse(first).read("$.reservationId", Long.class);

        // 좌석 2는 방금까지 내가 잡고 있던 좌석
        holdAs(1L, "{\"seatIds\":[2,3]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.seats[0].seatId").value(2))
                .andExpect(jsonPath("$.seats[1].seatId").value(3));

        assertThat(reservationStatus(firstId)).isEqualTo("CANCELLED");
        assertThat(seatStatus(1)).isEqualTo("AVAILABLE");
        assertThat(seatStatus(2)).isEqualTo("HELD");
        assertThat(seatStatus(3)).isEqualTo("HELD");
    }

    @Test
    @DisplayName("새 선점이 실패하면 기존 선점 취소도 롤백되어 그대로 남는다")
    void hold_failureKeepsPrevious() throws Exception {
        String first = holdAs(1L, "{\"seatIds\":[1]}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long firstId = JsonPath.parse(first).read("$.reservationId", Long.class);
        holdAs(2L, "{\"seatIds\":[5]}").andExpect(status().isCreated());

        // 좌석 5는 다른 사용자가 선점 중 → 실패
        holdAs(1L, "{\"seatIds\":[4,5]}").andExpect(status().isConflict());

        assertThat(reservationStatus(firstId)).isEqualTo("HELD");
        assertThat(seatStatus(1)).isEqualTo("HELD");
        assertThat(seatStatus(4)).isEqualTo("AVAILABLE");
    }

    @Test
    @DisplayName("좌석 수가 0개 또는 5개 이상이거나 중복이면 400을 반환한다")
    void hold_invalidSeatIds() throws Exception {
        hold("{\"seatIds\":[]}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        hold("{\"seatIds\":[1,2,3,4,5]}").andExpect(status().isBadRequest());
        hold("{\"seatIds\":[1,1]}").andExpect(status().isBadRequest());
        hold("{}").andExpect(status().isBadRequest());
        hold("not json").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("X-User-Id 헤더가 없으면 400을 반환한다")
    void hold_missingUser() throws Exception {
        mockMvc.perform(post("/performances/1/holds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seatIds\":[1]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    @DisplayName("없는 회차는 404 PERFORMANCE_NOT_FOUND, 회차에 없는 좌석은 404 SEAT_NOT_FOUND")
    void hold_notFound() throws Exception {
        mockMvc.perform(post("/performances/999/holds")
                        .header("X-User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seatIds\":[1]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PERFORMANCE_NOT_FOUND"));

        hold("{\"seatIds\":[1,9999]}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SEAT_NOT_FOUND"));
    }
}
