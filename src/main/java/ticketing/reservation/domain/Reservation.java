package ticketing.reservation.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ticketing.common.domain.BaseTimeEntity;
import ticketing.seat.domain.Seat;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.OneToMany;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 예매 1건 (좌석 1~4개).
 *
 * seats는 양방향 연관관계의 "반대편"(mappedBy): 조회용이며 FK는 ReservationSeat.reservation이 관리한다.
 * cascade = PERSIST: Reservation을 저장하면 seats에 담긴 ReservationSeat도 함께 저장된다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reservation extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @Column(nullable = false)
    private Integer totalPrice;

    /** 선점 만료 시각 (HELD 상태에서만 의미) */
    private LocalDateTime expiresAt;

    @OneToMany(mappedBy = "reservation", cascade = CascadeType.PERSIST)
    private List<ReservationSeat> seats = new ArrayList<>();

    /**
     * 이미 HELD로 바뀐 좌석들로 선점 예매를 만든다.
     * 좌석 상태 변경(동시성 제어)은 호출 전에 SeatHoldStrategy가 끝내 둔다.
     */
    public static Reservation hold(Long userId, List<Seat> heldSeats, LocalDateTime expiresAt) {
        Reservation reservation = new Reservation();
        reservation.userId = userId;
        reservation.status = ReservationStatus.HELD;
        reservation.expiresAt = expiresAt;
        int total = 0;
        for (Seat seat : heldSeats) {
            reservation.seats.add(new ReservationSeat(reservation, seat));
            total += seat.getPrice();
        }
        reservation.totalPrice = total;
        return reservation;
    }

    public List<ReservationSeat> getSeats() {
        return Collections.unmodifiableList(seats);
    }
}
