package ticketing.reservation;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import ticketing.common.exception.BusinessException;
import ticketing.common.exception.ErrorCode;
import ticketing.reservation.service.SeatHoldService;
import ticketing.support.HoldDataCleaner;

import java.util.Collections;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 같은 좌석에 동시 선점 요청을 보내 동시성 제어 방식의 결과를 확인한다.
 *
 * 현재 방식: none (제어 없음, 기준선) → 성공이 2건 이상(중복 선점)인지 확인
 * 방식 1~4를 추가하면 성공이 정확히 1건인지 확인하는 테스트를 같은 형태로 추가한다.
 *
 * NOTE: 테스트에 @Transactional을 붙이지 않는다. 트랜잭션은 스레드별로 따로 열리므로
 *       테스트 트랜잭션 롤백으로는 작업 스레드가 커밋한 데이터가 지워지지 않는다. 대신 HoldDataCleaner로 정리한다.
 */
@Slf4j
@SpringBootTest
@ActiveProfiles("test")
class SeatHoldConcurrencyTest {

    /** HikariCP 기본 최대 커넥션(10)을 넘지 않게 설정 */
    private static final int THREADS = 10;
    private static final long SEAT_ID = 1L;

    @Autowired
    private SeatHoldService seatHoldService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    @AfterEach
    void reset() {
        HoldDataCleaner.reset(jdbcTemplate);
    }

    @Test
    @DisplayName("[none] 같은 좌석에 동시 요청 10건 → 중복 선점이 발생한다")
    void noControl_doubleBooking() throws Exception {
        AtomicInteger success = new AtomicInteger();
        AtomicInteger notAvailable = new AtomicInteger();
        ConcurrentLinkedQueue<Throwable> unexpected = new ConcurrentLinkedQueue<>();

        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(THREADS);

        for (int i = 0; i < THREADS; i++) {
            long userId = i + 1;
            executor.submit(() -> {
                ready.countDown();
                try {
                    start.await();   // 모든 스레드가 준비된 뒤 동시에 출발
                    seatHoldService.hold(1L, userId, Collections.singletonList(SEAT_ID));
                    success.incrementAndGet();
                } catch (BusinessException e) {
                    if (e.getErrorCode() == ErrorCode.SEAT_NOT_AVAILABLE) {
                        notAvailable.incrementAndGet();
                    } else {
                        unexpected.add(e);
                    }
                } catch (Throwable t) {
                    unexpected.add(t);   // 교착(deadlock) 등 예상하지 못한 오류
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();
        start.countDown();
        assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        Integer heldRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM reservation_seat WHERE seat_id = ?", Integer.class, SEAT_ID);
        log.info("[none] success={}, notAvailable={}, unexpected={}, reservation_seat rows={}",
                success.get(), notAvailable.get(), unexpected.size(), heldRows);
        unexpected.forEach(t -> log.warn("unexpected", t));

        assertThat(unexpected).as("교착 등 예상하지 못한 오류").isEmpty();
        assertThat(success.get() + notAvailable.get()).isEqualTo(THREADS);
        assertThat(heldRows).isEqualTo(success.get());
        // 기준선: 좌석 1개에 예매가 2건 이상 생긴다 (제어가 있는 방식에서는 정확히 1이어야 함)
        assertThat(success.get()).as("중복 선점 발생").isGreaterThan(1);
    }
}
