package ticketing.reservation.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ticketing.common.exception.BusinessException;
import ticketing.common.exception.ErrorCode;
import ticketing.reservation.domain.Reservation;
import ticketing.reservation.domain.ReservationStatus;
import ticketing.reservation.dto.ReservationResponse;
import ticketing.reservation.repository.ReservationRepository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 예매 조회, 확정(가짜 결제), 취소.
 * 다른 사용자의 예매는 존재 여부를 드러내지 않도록 RESERVATION_NOT_FOUND(404)로 응답한다.
 */
@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository reservationRepository;

    @Transactional(readOnly = true)
    public ReservationResponse get(Long reservationId, Long userId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .filter(r -> r.isOwnedBy(userId))
                .orElseThrow(() -> notFound(reservationId, userId));
        return ReservationResponse.of(reservation, LocalDateTime.now());
    }

    /**
     * 사용자가 이 회차에 가진 결제 대기(HELD, 시간 남음) 예매. 좌석 화면의 "결제 대기 중" 안내에 쓴다.
     * 정상이라면 최대 1건 (새로 선점하면 기존 선점은 취소됨). 혹시 여러 건이면 최신 것을 반환한다.
     */
    @Transactional(readOnly = true)
    public Optional<ReservationResponse> findActive(Long performanceId, Long userId) {
        LocalDateTime now = LocalDateTime.now();
        return reservationRepository.findIdsByUserAndPerformance(userId, performanceId, ReservationStatus.HELD)
                .stream()
                .map(reservationRepository::findById)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .filter(r -> !r.isExpired(now))
                .findFirst()
                .map(r -> ReservationResponse.of(r, now));
    }

    /**
     * 가짜 결제: 누르면 바로 확정. 2단계에서 실제 결제(멱등성, 보상 트랜잭션)로 교체한다.
     */
    @Transactional
    public ReservationResponse confirm(Long reservationId, Long userId) {
        Reservation reservation = lockOwned(reservationId, userId);
        LocalDateTime now = LocalDateTime.now();
        reservation.confirm(now);
        return ReservationResponse.of(reservation, now);
    }

    @Transactional
    public ReservationResponse cancel(Long reservationId, Long userId) {
        Reservation reservation = lockOwned(reservationId, userId);
        reservation.cancel();
        return ReservationResponse.of(reservation, LocalDateTime.now());
    }

    /** 예매 행을 잠그고(FOR UPDATE) 소유자를 확인한다 */
    private Reservation lockOwned(Long reservationId, Long userId) {
        return reservationRepository.findByIdForUpdate(reservationId)
                .filter(r -> r.isOwnedBy(userId))
                .orElseThrow(() -> notFound(reservationId, userId));
    }

    private BusinessException notFound(Long reservationId, Long userId) {
        return new BusinessException(ErrorCode.RESERVATION_NOT_FOUND,
                "reservationId=" + reservationId + ", userId=" + userId);
    }
}
