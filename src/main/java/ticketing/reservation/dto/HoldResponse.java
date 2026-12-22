package ticketing.reservation.dto;

import lombok.Getter;
import ticketing.reservation.domain.Reservation;
import ticketing.seat.domain.Seat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 선점 결과. 결제 대기 화면에서 좌석 목록, 총액, 남은 시간을 표시하는 데 쓴다.
 */
@Getter
public class HoldResponse {

    private final Long reservationId;
    private final String status;
    private final int totalPrice;
    private final LocalDateTime expiresAt;
    private final List<HeldSeat> seats;

    private HoldResponse(Reservation reservation, List<Seat> heldSeats) {
        this.reservationId = reservation.getId();
        this.status = reservation.getStatus().name();
        this.totalPrice = reservation.getTotalPrice();
        this.expiresAt = reservation.getExpiresAt();
        this.seats = heldSeats.stream().map(HeldSeat::new).collect(Collectors.toList());
    }

    public static HoldResponse of(Reservation reservation, List<Seat> heldSeats) {
        return new HoldResponse(reservation, heldSeats);
    }

    @Getter
    public static class HeldSeat {
        private final Long seatId;
        private final String seatNo;
        private final String grade;
        private final int price;

        private HeldSeat(Seat seat) {
            this.seatId = seat.getId();
            this.seatNo = seat.getSeatNo();
            this.grade = seat.getGrade().name();
            this.price = seat.getPrice();
        }
    }
}
