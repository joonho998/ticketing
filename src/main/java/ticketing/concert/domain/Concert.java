package ticketing.concert.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ticketing.common.domain.BaseTimeEntity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;

/**
 * 공연.
 * - @NoArgsConstructor(PROTECTED): JPA는 기본 생성자로 객체를 만든 뒤 값을 채운다. 외부에서 빈 객체를
 *   만들지 못하도록 protected로 막는다.
 * - @Setter/@Data를 쓰지 않는 이유: 아무 곳에서나 값을 바꿀 수 있으면 상태 변경 지점을 추적하기 어렵다.
 *   변경은 의도가 드러나는 메서드로만 한다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Concert extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // MySQL AUTO_INCREMENT 사용
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 200)
    private String venue;
}
