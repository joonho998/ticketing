package ticketing.reservation.scheduler;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ticketing.reservation.service.ReservationExpiryService;

import java.time.LocalDateTime;

/**
 * 만료된 선점을 주기적으로 정리한다.
 * fixedDelay: 이전 실행이 끝난 뒤 interval만큼 쉬고 다시 실행 (실행이 길어져도 겹치지 않음).
 *
 * 앱을 여러 대 띄우면 각 인스턴스에서 동시에 돈다. 예매 행 잠금 + 상태 재확인으로 중복 처리는 되지 않지만
 * 같은 일을 여러 번 시도하게 된다. 현재는 로컬 1대라 해당 없음 (필요하면 ShedLock 등 검토).
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "ticketing.hold.expiry", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ReservationExpiryScheduler {

    private final ReservationExpiryService reservationExpiryService;

    @Scheduled(fixedDelayString = "${ticketing.hold.expiry.interval-ms:30000}",
            initialDelayString = "${ticketing.hold.expiry.interval-ms:30000}")
    public void expireOverdueHolds() {
        reservationExpiryService.expireOverdue(LocalDateTime.now());
    }
}
