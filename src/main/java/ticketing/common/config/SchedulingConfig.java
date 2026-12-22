package ticketing.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * @Scheduled 메서드 실행 활성화.
 * 기본 스케줄러는 스레드 1개라 작업이 늘면 서로 기다린다. 작업이 여러 개가 되면 풀 크기
 * (spring.task.scheduling.pool.size)를 검토할 것.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
