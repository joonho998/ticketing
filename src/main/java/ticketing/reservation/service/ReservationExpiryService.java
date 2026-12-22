package ticketing.reservation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import ticketing.reservation.domain.ReservationStatus;
import ticketing.reservation.repository.ReservationRepository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 결제 시간이 지난 선점(HELD)을 EXPIRED로 바꾸고 좌석을 반환한다.
 * 스케줄러(ReservationExpiryScheduler)가 주기적으로 호출하며, 테스트에서는 직접 호출한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationExpiryService {

    /** 한 번에 처리할 최대 건수. 밀린 건은 다음 주기에 이어서 처리 */
    static final int BATCH_SIZE = 100;

    private final ReservationRepository reservationRepository;

    /** 트랜잭션을 코드로 여닫는 도구. 1건마다 트랜잭션을 따로 열기 위해 사용 */
    private final TransactionTemplate transactionTemplate;

    /**
     * 만료 대상 id를 찾은 뒤 1건씩 별도 트랜잭션으로 처리한다.
     *
     * 전체를 하나의 @Transactional로 묶지 않는 이유:
     *  - 한 건이 실패하면 이미 처리한 건까지 모두 롤백된다.
     *  - 커밋할 때까지 처리한 모든 예매 행과 좌석 행의 잠금을 쥐고 있어, 그동안 사용자의 확정/취소가 대기한다.
     *
     * @return 만료 처리한 건수
     */
    public int expireOverdue(LocalDateTime now) {
        List<Long> ids = reservationRepository.findExpiredIds(
                ReservationStatus.HELD, now, PageRequest.of(0, BATCH_SIZE));
        int expired = 0;
        for (Long id : ids) {
            try {
                if (expireOne(id, now)) {
                    expired++;
                }
            } catch (RuntimeException e) {
                // 한 건 실패가 나머지 처리를 막지 않도록 기록만 하고 계속 진행 (다음 주기에 재시도됨)
                log.warn("Failed to expire reservation id={}", id, e);
            }
        }
        if (expired > 0) {
            log.info("Expired {} reservation(s)", expired);
        }
        return expired;
    }

    /**
     * 예매 1건 만료 (트랜잭션 1개). 예매 행을 잠근 뒤 상태를 다시 확인하므로,
     * id를 조회한 뒤 사용자가 확정/취소했다면 건너뛴다.
     */
    private boolean expireOne(Long reservationId, LocalDateTime now) {
        Boolean result = transactionTemplate.execute(status ->
                reservationRepository.findByIdForUpdate(reservationId)
                        .map(r -> r.expire(now))
                        .orElse(false));
        return Boolean.TRUE.equals(result);
    }
}
