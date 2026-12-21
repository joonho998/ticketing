package ticketing.common.domain;

import lombok.Getter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import javax.persistence.Column;
import javax.persistence.EntityListeners;
import javax.persistence.MappedSuperclass;
import java.time.LocalDateTime;

/**
 * 생성/수정 시각 공통 매핑.
 * - @MappedSuperclass: 테이블이 아니라, 상속받는 엔티티에 컬럼 정의만 물려준다.
 * - 주의: JPQL/네이티브 벌크 UPDATE는 엔티티를 거치지 않으므로 updatedAt이 자동 갱신되지 않는다.
 *   (조건부 UPDATE 방식을 구현할 때 쿼리에서 직접 갱신해야 함)
 */
@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseTimeEntity {

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
