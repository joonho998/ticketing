package ticketing.reservation.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import ticketing.reservation.dto.HoldRequest;
import ticketing.reservation.dto.ReservationResponse;
import ticketing.reservation.service.SeatHoldService;

import javax.validation.Valid;

@RestController
@RequiredArgsConstructor
public class SeatHoldController {

    private final SeatHoldService seatHoldService;

    /**
     * 좌석 선점 (1~4석). 성공 시 201과 예매(HELD) 정보.
     *
     * WARNING: X-User-Id는 클라이언트가 임의로 보낼 수 있는 값이다. 로그인이 없는 1단계의 임시 식별자이며
     *          3단계(Gateway/인증)에서 인증 정보로 대체해야 한다.
     */
    @PostMapping("/performances/{performanceId}/holds")
    public ResponseEntity<ReservationResponse> hold(@PathVariable Long performanceId,
                                                    @RequestHeader("X-User-Id") Long userId,
                                                    @Valid @RequestBody HoldRequest request) {
        ReservationResponse response = seatHoldService.hold(performanceId, userId, request.getSeatIds());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
