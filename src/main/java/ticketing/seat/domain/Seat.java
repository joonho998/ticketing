package ticketing.seat.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ticketing.common.domain.BaseTimeEntity;
import ticketing.common.exception.BusinessException;
import ticketing.common.exception.ErrorCode;
import ticketing.concert.domain.Performance;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;

/**
 * 회차별 좌석. 동시성 제어의 경쟁 대상.
 *
 * NOTE: 테이블에는 version 컬럼이 있지만 여기서는 @Version으로 매핑하지 않는다.
 * @Version을 매핑하면 엔티티를 수정하는 모든 경로에 낙관적 락이 자동 적용되어,
 * "제어 없음(기준선)" 방식에서도 중복 판매가 막혀 비교 실험이 성립하지 않는다.
 * 낙관적 락 단계(PR 4)에서 적용 방식을 따로 설계한다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Seat extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "performance_id", nullable = false)
    private Performance performance;

    @Column(nullable = false, length = 10)
    private String seatNo;

    /** EnumType.STRING: 이름("VIP")으로 저장. ORDINAL(순서 번호)은 enum 순서가 바뀌면 데이터가 깨진다. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SeatGrade grade;

    @Column(nullable = false)
    private Integer price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SeatStatus status;

    /**
     * 선점: AVAILABLE → HELD.
     * 필드만 바꾸며 UPDATE는 flush/커밋 시점에 나간다 (변경 감지, dirty checking).
     *
     * WARNING: 이 검사는 "이 트랜잭션이 읽은 값" 기준이다. 잠금 없이 읽었다면
     * 다른 트랜잭션이 그 사이에 선점해도 여기서는 AVAILABLE로 보여 통과한다 (방식 0의 중복 선점 원인).
     */
    public void hold() {
        if (status != SeatStatus.AVAILABLE) {
            throw new BusinessException(ErrorCode.SEAT_NOT_AVAILABLE, "seatId=" + id + ", status=" + status);
        }
        this.status = SeatStatus.HELD;
    }
}
