package ticketing.seat.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 좌석 조회 API 통합 테스트 (실제 MySQL ticketing_test + Flyway 시드 데이터 사용).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SeatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("회차의 좌석 목록을 조회한다")
    void getSeats() throws Exception {
        mockMvc.perform(get("/performances/1/seats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.performanceId").value(1))
                .andExpect(jsonPath("$.concertTitle").value("2027 신년 콘서트"))
                .andExpect(jsonPath("$.totalSeats").value(100))
                .andExpect(jsonPath("$.seats.length()").value(100))
                .andExpect(jsonPath("$.seats[0].seatNo").value("A-1"))
                .andExpect(jsonPath("$.seats[0].grade").value("VIP"))
                .andExpect(jsonPath("$.seats[0].price").value(150000))
                .andExpect(jsonPath("$.seats[99].seatNo").value("J-10"))
                .andExpect(jsonPath("$.seats[99].grade").value("S"));
    }

    @Test
    @DisplayName("없는 회차를 조회하면 404와 오류 코드를 반환한다")
    void getSeats_notFound() throws Exception {
        mockMvc.perform(get("/performances/999/seats"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PERFORMANCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("회차 ID가 숫자가 아니면 400을 반환한다")
    void getSeats_invalidId() throws Exception {
        mockMvc.perform(get("/performances/abc/seats"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }
}
