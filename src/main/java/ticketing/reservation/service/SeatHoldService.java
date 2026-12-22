package ticketing.reservation.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ticketing.common.exception.BusinessException;
import ticketing.common.exception.ErrorCode;
import ticketing.concert.repository.PerformanceRepository;
import ticketing.reservation.config.HoldProperties;
import ticketing.reservation.domain.Reservation;
import ticketing.reservation.dto.HoldResponse;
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
    public HoldResponse hold(Long performanceId, Long userId, List<Long> seatIds) {
        List<Long> sortedIds = validateAndSort(userId, seatIds);

        if (!performanceRepository.existsById(performanceId)) {
            throw new BusinessException(ErrorCode.PERFORMANCE_NOT_FOUND, "id=" + performanceId);
        }

        List<Seat> heldSeats = seatHoldStrategy.hold(performanceId, sortedIds);

        LocalDateTime expiresAt = LocalDateTime.now().plus(holdProperties.getTtl());
        Reservation reservation = reservationRepository.save(Reservation.hold(userId, heldSeats, expiresAt));
        return HoldResponse.of(reservation, heldSeats);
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
