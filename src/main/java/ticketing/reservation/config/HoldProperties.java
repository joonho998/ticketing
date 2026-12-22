package ticketing.reservation.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * application.yml의 ticketing.hold.* 설정.
 * strategy 값은 여기서 읽지 않고 각 SeatHoldStrategy 구현체의 @ConditionalOnProperty가 판단한다.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "ticketing.hold")
public class HoldProperties {

    /** 선점 유지 시간. "5m", "30s" 형식 */
    private Duration ttl = Duration.ofMinutes(5);
}
