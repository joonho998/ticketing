package ticketing.reservation.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ticketing.common.domain.BaseTimeEntity;
import ticketing.common.exception.BusinessException;
import ticketing.common.exception.ErrorCode;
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
import java.time.Duration;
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

    public boolean isOwnedBy(Long userId) {
        return this.userId.equals(userId);
    }

    public boolean isExpired(LocalDateTime now) {
        return status == ReservationStatus.HELD && expiresAt != null && !now.isBefore(expiresAt);
    }

    /** 결제 대기 남은 시간(초). HELD가 아니거나 시간이 지났으면 0 */
    public long remainingSeconds(LocalDateTime now) {
        if (status != ReservationStatus.HELD || expiresAt == null) {
            return 0;
        }
        return Math.max(0, Duration.between(now, expiresAt).getSeconds());
    }

    /**
     * 확정 (가짜 결제): HELD → CONFIRMED, 좌석 HELD → RESERVED.
     * 호출 전에 예매 행을 잠가야 한다 (취소/만료와 동시에 실행되는 경우 대비).
     */
    public void confirm(LocalDateTime now) {
        requireHeld();
        if (isExpired(now)) {
            throw new BusinessException(ErrorCode.HOLD_EXPIRED, "reservationId=" + id + ", expiresAt=" + expiresAt);
        }
        this.status = ReservationStatus.CONFIRMED;
        seats.forEach(rs -> rs.getSeat().reserve());
    }

    /** 사용자 취소: HELD → CANCELLED, 좌석 반환. 호출 전에 예매 행을 잠가야 한다. */
    public void cancel() {
        requireHeld();
        this.status = ReservationStatus.CANCELLED;
        seats.forEach(rs -> rs.getSeat().release());
    }

    /**
     * 만료: HELD이고 만료 시각이 지났으면 EXPIRED, 좌석 반환. 호출 전에 예매 행을 잠가야 한다.
     * @return 만료 처리했으면 true. 그 사이 확정/취소되었거나 아직 시간이 남았으면 false (예외 없음)
     */
    public boolean expire(LocalDateTime now) {
        if (!isExpired(now)) {
            return false;
        }
        this.status = ReservationStatus.EXPIRED;
        seats.forEach(rs -> rs.getSeat().release());
        return true;
    }

    private void requireHeld() {
        if (status != ReservationStatus.HELD) {
            throw new BusinessException(ErrorCode.RESERVATION_NOT_HELD, "reservationId=" + id + ", status=" + status);
        }
    }
}
