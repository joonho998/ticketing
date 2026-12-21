package ticketing.seat.domain;

public enum SeatStatus {
    /** 예매 가능 */
    AVAILABLE,
    /** 선점됨 (결제 대기, 만료 시 AVAILABLE로 복귀) */
    HELD,
    /** 예매 확정 */
    RESERVED
}
