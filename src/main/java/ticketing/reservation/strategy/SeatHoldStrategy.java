package ticketing.reservation.strategy;

import ticketing.seat.domain.Seat;

import java.util.List;

/**
 * 좌석 선점의 동시성 제어 방식. 1단계에서 아래 방식을 이 인터페이스로 바꿔 끼우며 비교한다.
 *  - none        : 제어 없음 (기준선, 중복 선점 재현)
 *  - pessimistic : 비관적 락 (SELECT ... FOR UPDATE)
 *  - optimistic  : 낙관적 락 (@Version)
 *  - conditional : 조건부 UPDATE (영향받은 행 수 확인)
 *  - redis       : Redis 분산 락
 * 선택: application.yml의 ticketing.hold.strategy
 *
 * 구현 규칙
 *  - 호출자(SeatHoldService)의 트랜잭션 안에서 실행된다.
 *  - seatIds는 중복 없이 오름차순으로 정렬되어 들어온다 (여러 좌석을 같은 순서로 잠가 교착 방지).
 *  - 전부 성공 또는 전부 실패. 하나라도 선점할 수 없으면 BusinessException을 던져 트랜잭션 전체를 롤백한다.
 *  - 반환 시점에 좌석 상태 변경이 DB에 반영(flush)되어 있어야 한다. 이유는 NoControlSeatHoldStrategy 주석 참고.
 */
public interface SeatHoldStrategy {

    /**
     * @return HELD로 바뀐 좌석 (id 오름차순)
     * @throws ticketing.common.exception.BusinessException SEAT_NOT_FOUND, SEAT_NOT_AVAILABLE
     */
    List<Seat> hold(Long performanceId, List<Long> seatIds);
}
