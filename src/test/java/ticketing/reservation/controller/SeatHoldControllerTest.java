package ticketing.reservation.controller;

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
        return mockMvc.perform(post("/performances/1/holds")
                .header("X-User-Id", "1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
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
                .andExpect(jsonPath("$.seats.length()").value(2))
                .andExpect(jsonPath("$.seats[0].seatId").value(1))   // id 오름차순
                .andExpect(jsonPath("$.seats[1].seatId").value(21));

        mockMvc.perform(get("/performances/1/seats"))
                .andExpect(jsonPath("$.availableSeats").value(98))
                .andExpect(jsonPath("$.seats[0].status").value("HELD"))
                .andExpect(jsonPath("$.seats[20].status").value("HELD"));
    }

    @Test
    @DisplayName("이미 선점된 좌석을 선점하면 409를 반환한다")
    void hold_alreadyHeld() throws Exception {
        hold("{\"seatIds\":[1]}").andExpect(status().isCreated());

        hold("{\"seatIds\":[1]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SEAT_NOT_AVAILABLE"));
    }

    @Test
    @DisplayName("좌석 중 하나라도 선점할 수 없으면 전부 실패한다 (나머지 좌석도 AVAILABLE 유지)")
    void hold_allOrNothing() throws Exception {
        hold("{\"seatIds\":[3]}").andExpect(status().isCreated());

        hold("{\"seatIds\":[2,3,4]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SEAT_NOT_AVAILABLE"));

        mockMvc.perform(get("/performances/1/seats"))
                .andExpect(jsonPath("$.availableSeats").value(99))
                .andExpect(jsonPath("$.seats[1].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.seats[3].status").value("AVAILABLE"));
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
