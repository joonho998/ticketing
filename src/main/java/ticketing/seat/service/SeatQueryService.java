package ticketing.seat.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ticketing.common.exception.BusinessException;
import ticketing.common.exception.ErrorCode;
import ticketing.concert.domain.Performance;
import ticketing.concert.repository.PerformanceRepository;
import ticketing.seat.domain.Seat;
import ticketing.seat.dto.PerformanceSeatsResponse;
import ticketing.seat.repository.SeatRepository;

import java.util.List;

/**
 * 좌석 조회 전용 서비스.
 * readOnly = true: 변경 감지(dirty checking)용 스냅샷을 만들지 않아 조회 비용이 줄고,
 * 실수로 엔티티를 수정해도 DB에 반영되지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SeatQueryService {

    private final PerformanceRepository performanceRepository;
    private final SeatRepository seatRepository;

    /**
     * 실행 쿼리 2개: (1) 회차 + 공연 fetch join, (2) 회차의 좌석 목록
     */
    public PerformanceSeatsResponse getSeats(Long performanceId) {
        Performance performance = performanceRepository.findWithConcertById(performanceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PERFORMANCE_NOT_FOUND, "id=" + performanceId));
        List<Seat> seats = seatRepository.findByPerformanceIdOrderByIdAsc(performanceId);
        return PerformanceSeatsResponse.of(performance, seats);
    }
}
