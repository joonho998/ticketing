package ticketing.support;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 선점 테스트가 바꾼 데이터를 시드 상태로 되돌린다.
 *
 * WARNING: 예매 데이터를 전부 지우고 모든 좌석을 AVAILABLE로 바꾼다.
 *          test 프로필(ticketing_test DB)에서만 호출할 것.
 */
public final class HoldDataCleaner {

    private HoldDataCleaner() {
    }

    public static void reset(JdbcTemplate jdbcTemplate) {
        jdbcTemplate.update("DELETE FROM reservation_seat");
        jdbcTemplate.update("DELETE FROM reservation");
        jdbcTemplate.update("UPDATE seat SET status = 'AVAILABLE' WHERE status <> 'AVAILABLE'");
    }
}
