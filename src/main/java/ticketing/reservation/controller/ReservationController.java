package ticketing.reservation.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import ticketing.reservation.dto.ReservationResponse;
import ticketing.reservation.service.ReservationService;

/**
 * 예매 조회 / 확정(가짜 결제) / 취소. 본인 예매만 다룰 수 있다.
 *
 * WARNING: X-User-Id는 클라이언트가 임의로 보낼 수 있는 값이다 (1단계 임시 식별자, 3단계에서 인증으로 대체).
 */
@RestController
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    /** 이 회차에서 내가 결제 대기 중인 예매. 없으면 204 No Content */
    @GetMapping("/performances/{performanceId}/reservations/active")
    public ResponseEntity<ReservationResponse> getActive(@PathVariable Long performanceId,
                                                         @RequestHeader("X-User-Id") Long userId) {
        return reservationService.findActive(performanceId, userId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/reservations/{reservationId}")
    public ReservationResponse get(@PathVariable Long reservationId,
                                   @RequestHeader("X-User-Id") Long userId) {
        return reservationService.get(reservationId, userId);
    }

    @PostMapping("/reservations/{reservationId}/confirm")
    public ReservationResponse confirm(@PathVariable Long reservationId,
                                       @RequestHeader("X-User-Id") Long userId) {
        return reservationService.confirm(reservationId, userId);
    }

    @PostMapping("/reservations/{reservationId}/cancel")
    public ReservationResponse cancel(@PathVariable Long reservationId,
                                      @RequestHeader("X-User-Id") Long userId) {
        return reservationService.cancel(reservationId, userId);
    }
}
