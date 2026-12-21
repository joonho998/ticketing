package ticketing.concert.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ticketing.concert.domain.Performance;

import java.util.Optional;

public interface PerformanceRepository extends JpaRepository<Performance, Long> {

    /**
     * 회차와 공연을 한 번의 쿼리로 조회 (fetch join).
     * Concert가 LAZY라서 그냥 findById 후 concert.getTitle()을 부르면 쿼리가 한 번 더 나간다.
     */
    @Query("select p from Performance p join fetch p.concert where p.id = :id")
    Optional<Performance> findWithConcertById(@Param("id") Long id);
}
