package ticketing.seat.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ticketing.seat.domain.Seat;

import java.util.List;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    /**
     * 메서드 이름으로 쿼리 생성 (Spring Data JPA 쿼리 메서드).
     * → select ... from seat where performance_id = ? order by id asc
     * performance.id 조건은 FK 컬럼으로 바로 비교하므로 performance 테이블과 조인하지 않는다.
     */
    List<Seat> findByPerformanceIdOrderByIdAsc(Long performanceId);

    /**
     * 회차에 속한 좌석 중 요청한 id만 조회 (잠금 없음).
     * → select ... from seat where performance_id = ? and id in (?, ?) order by id asc
     * 다른 회차의 좌석이나 없는 id는 결과에서 빠지므로, 호출 측에서 건수를 비교해 검증한다.
     */
    List<Seat> findByPerformanceIdAndIdInOrderByIdAsc(Long performanceId, List<Long> ids);
}
