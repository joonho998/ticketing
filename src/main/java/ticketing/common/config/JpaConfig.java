package ticketing.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * JPA Auditing 활성화: 엔티티 저장/수정 시 createdAt, updatedAt을 자동으로 채운다.
 * Application 클래스가 아닌 별도 설정 클래스에 두는 이유: @WebMvcTest 같은 슬라이스 테스트에서
 * JPA 빈 없이 Auditing만 활성화되어 기동이 실패하는 문제를 피하기 위함.
 */
@Configuration
@EnableJpaAuditing
public class JpaConfig {
}
