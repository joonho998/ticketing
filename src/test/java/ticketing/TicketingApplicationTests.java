package ticketing;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 애플리케이션 컨텍스트 로딩 확인.
 * 주의: docker compose로 MySQL/Redis가 떠 있어야 통과한다.
 */
@SpringBootTest
@ActiveProfiles("test")
class TicketingApplicationTests {

    @Test
    void contextLoads() {
    }
}
