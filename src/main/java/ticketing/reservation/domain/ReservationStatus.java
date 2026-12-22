package ticketing.reservation.domain;

public enum ReservationStatus {
    /** 좌석 선점, 결제 대기 (expiresAt까지 유효) */
    HELD,
    /** 결제 완료, 예매 확정 */
    CONFIRMED,
    /** 사용자 취소 */
    CANCELLED,
    /** 결제 시간 초과 */
    EXPIRED
}
