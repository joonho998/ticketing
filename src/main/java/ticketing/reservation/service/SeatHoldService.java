package ticketing.reservation.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ticketing.common.exception.BusinessException;
import ticketing.common.exception.ErrorCode;
import ticketing.concert.repository.PerformanceRepository;
import ticketing.reservation.config.HoldProperties;
import ticketing.reservation.domain.Reservation;
import ticketing.reservation.domain.ReservationStatus;
import ticketing.reservation.dto.ReservationResponse;
import ticketing.reservation.repository.ReservationRepository;
import ticketing.reservation.strategy.SeatHoldStrategy;
import ticketing.seat.domain.Seat;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 좌석 선점 (예매하기 버튼).
 * 입력 검증과 예매 생성은 여기서, 좌석 상태 변경(동시성 제어)은 SeatHoldStrategy가 맡는다.
 */
@Service
@RequiredArgsConstructor
public class SeatHoldService {

    public static final int MAX_SEATS_PER_HOLD = 4;

    private final PerformanceRepository performanceRepository;
    private final ReservationRepository reservationRepository;
    private final SeatHoldStrategy seatHoldStrategy;
    private final HoldProperties holdProperties;

    /**
     * 트랜잭션 하나에서 좌석 상태 변경과 예매 생성을 함께 처리한다.
     * 어느 단계에서든 예외가 나면 전체 롤백 (좌석 일부만 HELD로 남지 않음).
     */
    @Transactional
    public ReservationResponse hold(Long performanceId, Long userId, List<Long> seatIds) {
        List<Long> sortedIds = validateAndSort(userId, seatIds);

        if (!performanceRepository.existsById(performanceId)) {
            throw new BusinessException(ErrorCode.PERFORMANCE_NOT_FOUND, "id=" + performanceId);
        }

        LocalDateTime now = LocalDateTime.now();
        // 기존 선점을 먼저 풀어야, 방금까지 내가 잡고 있던 좌석을 다시 고른 경우에도 선점에 성공한다
        releasePreviousHolds(performanceId, userId, now);

        List<Seat> heldSeats = seatHoldStrategy.hold(performanceId, sortedIds);

        Reservation reservation = reservationRepository.save(
                Reservation.hold(userId, heldSeats, now.plus(holdProperties.getTtl())));
        return ReservationResponse.of(reservation, now);
    }

    /**
     * 한 회차에 선점은 사용자당 1건: 같은 회차의 기존 HELD 예매를 취소(시간이 지났으면 만료)하고 좌석을 반환한다.
     * 결제 화면에서 취소하지 않고 나간 뒤 다시 예매하는 경우, 이전 좌석이 5분 동안 묶이지 않게 한다.
     *
     * 이 트랜잭션(새 선점)과 함께 커밋/롤백된다. 새 좌석 선점이 실패하면 기존 선점 취소도 롤백되어 그대로 남는다.
     * 예매 행을 잠근 뒤 상태를 다시 확인하므로, 그 사이 확정/만료된 예매는 건드리지 않는다.
     */
    private void releasePreviousHolds(Long performanceId, Long userId, LocalDateTime now) {
        List<Long> ids = reservationRepository.findIdsByUserAndPerformance(
                userId, performanceId, ReservationStatus.HELD);
        if (ids.isEmpty()) {
            return;
        }
        for (Long id : ids) {
            reservationRepository.findByIdForUpdate(id)
                    .filter(r -> r.getStatus() == ReservationStatus.HELD)
                    .ifPresent(r -> {
                        if (!r.expire(now)) {
                            r.cancel();
                        }
                    });
        }
        // 좌석 반환 UPDATE를 새 좌석 조회/선점보다 먼저 DB에 반영 (교착 회피 규칙과 같은 이유)
        reservationRepository.flush();
    }

    /** 좌석 1~4개, null/중복 없음. 잠금 순서를 고정하기 위해 오름차순으로 정렬해 반환 */
    private List<Long> validateAndSort(Long userId, List<Long> seatIds) {
        if (userId == null || userId <= 0) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "userId=" + userId);
        }
        if (seatIds == null || seatIds.isEmpty() || seatIds.size() > MAX_SEATS_PER_HOLD
                || seatIds.contains(null)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "seatIds=" + seatIds);
        }
        if (new HashSet<>(seatIds).size() != seatIds.size()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "duplicate seatIds=" + seatIds);
        }
        return seatIds.stream().sorted().collect(Collectors.toList());
    }
}
