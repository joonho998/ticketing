package ticketing.reservation.dto;

import lombok.Getter;
import ticketing.reservation.domain.Reservation;
import ticketing.reservation.domain.ReservationSeat;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 예매 정보 (선점, 조회, 확정, 취소 응답 공통).
 * remainingSeconds: 서버 시각 기준 남은 결제 시간. 화면은 이 값으로 카운트다운한다
 * (브라우저 시계로 expiresAt을 계산하면 PC 시계가 틀렸을 때 남은 시간이 어긋남).
 */
@Getter
public class ReservationResponse {

    private final Long reservationId;
    private final Long performanceId;
    private final String status;
    private final int totalPrice;
    private final LocalDateTime expiresAt;
    private final long remainingSeconds;
    private final List<SeatItem> seats;

    private ReservationResponse(Reservation reservation, LocalDateTime now) {
        List<ReservationSeat> reservationSeats = reservation.getSeats().stream()
                .sorted(Comparator.comparing(rs -> rs.getSeat().getId()))
                .collect(Collectors.toList());

        this.reservationId = reservation.getId();
        // 예매 좌석은 모두 같은 회차 (선점 시 회차 조건으로 조회해 보장)
        this.performanceId = reservationSeats.isEmpty() ? null
                : reservationSeats.get(0).getSeat().getPerformance().getId();
        this.status = reservation.getStatus().name();
        this.totalPrice = reservation.getTotalPrice();
        this.expiresAt = reservation.getExpiresAt();
        this.remainingSeconds = reservation.remainingSeconds(now);
        this.seats = reservationSeats.stream().map(SeatItem::new).collect(Collectors.toList());
    }

    public static ReservationResponse of(Reservation reservation, LocalDateTime now) {
        return new ReservationResponse(reservation, now);
    }

    @Getter
    public static class SeatItem {
        private final Long seatId;
        private final String seatNo;
        private final String grade;
        /** 선점 시점 가격 */
        private final int price;

        private SeatItem(ReservationSeat reservationSeat) {
            this.seatId = reservationSeat.getSeat().getId();
            this.seatNo = reservationSeat.getSeat().getSeatNo();
            this.grade = reservationSeat.getSeat().getGrade().name();
            this.price = reservationSeat.getPrice();
        }
    }
}
