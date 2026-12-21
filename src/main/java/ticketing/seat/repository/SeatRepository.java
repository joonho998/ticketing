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
}
