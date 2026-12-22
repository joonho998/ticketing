package ticketing.reservation.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ticketing.reservation.domain.Reservation;
import ticketing.reservation.domain.ReservationStatus;

import javax.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    /**
     * 예매 행을 잠그고 조회 → select ... from reservation where id = ? for update
     * 확정/취소/만료가 같은 예매를 동시에 처리하지 않도록, 먼저 잠근 트랜잭션이 커밋할 때까지 나머지는 대기한다.
     * 대기 후에는 바뀐 상태를 읽으므로 상태 검사(HELD 여부)가 정확하다.
     *
     * 예매 행만 잠근다 (좌석 행은 이후 UPDATE 시점에 잠김).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.id = :id")
    Optional<Reservation> findByIdForUpdate(@Param("id") Long id);

    /**
     * 만료 대상 id (잠금 없음). 인덱스 idx_reservation_status_expires(status, expires_at)를 사용:
     * status 동등 조건 + expires_at 범위 조건이고, 정렬도 인덱스 순서와 같아 별도 정렬이 필요 없다.
     * 실제 만료 처리 시 findByIdForUpdate로 잠근 뒤 상태를 다시 확인한다.
     */
    @Query("select r.id from Reservation r where r.status = :status and r.expiresAt <= :now order by r.expiresAt")
    List<Long> findExpiredIds(@Param("status") ReservationStatus status,
                              @Param("now") LocalDateTime now,
                              Pageable pageable);

    /**
     * 사용자가 해당 회차에 가진 특정 상태의 예매 id (잠금 없음, 최신순).
     * reservation에는 회차 컬럼이 없어 reservation_seat → seat.performance_id로 찾는다.
     * (rs.seat.performance.id는 seat의 FK 컬럼을 바로 비교하므로 performance 테이블은 조인하지 않음)
     * 인덱스: reservation.idx_reservation_user(user_id)로 사용자 예매를 먼저 좁힌다.
     */
    @Query("select distinct r.id from Reservation r join r.seats rs " +
            "where r.userId = :userId and r.status = :status and rs.seat.performance.id = :performanceId " +
            "order by r.id desc")
    List<Long> findIdsByUserAndPerformance(@Param("userId") Long userId,
                                           @Param("performanceId") Long performanceId,
                                           @Param("status") ReservationStatus status);
}
