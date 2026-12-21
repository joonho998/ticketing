package ticketing.seat.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import ticketing.seat.dto.PerformanceSeatsResponse;
import ticketing.seat.service.SeatQueryService;

@RestController
@RequiredArgsConstructor
public class SeatController {

    private final SeatQueryService seatQueryService;

    /** 회차의 좌석 목록과 상태 */
    @GetMapping("/performances/{performanceId}/seats")
    public PerformanceSeatsResponse getSeats(@PathVariable Long performanceId) {
        return seatQueryService.getSeats(performanceId);
    }
}
