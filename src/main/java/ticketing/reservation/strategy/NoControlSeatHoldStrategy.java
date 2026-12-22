package ticketing.reservation.strategy;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import ticketing.common.exception.BusinessException;
import ticketing.common.exception.ErrorCode;
import ticketing.seat.domain.Seat;
import ticketing.seat.repository.SeatRepository;

import java.util.List;

/**
 * 방식 0: 동시성 제어 없음 (기준선).
 *
 * WARNING: 의도적으로 중복 선점이 발생하는 구현이다. 비교 실험 전용이며 실제 서비스에 쓰면 안 된다.
 *
 * 중복 선점이 생기는 순서 (MySQL 기본 격리 수준 REPEATABLE READ):
 *  1) A, B가 잠금 없이 같은 좌석을 읽는다. 둘 다 AVAILABLE
 *  2) A가 UPDATE(HELD) → 좌석 행에 배타 잠금. B의 UPDATE는 A가 커밋할 때까지 대기
 *  3) A 커밋 → B의 UPDATE가 실행된다. B는 이미 읽은 AVAILABLE을 기준으로 검사를 통과했으므로 그대로 성공
 *  4) 결과: 같은 좌석에 HELD 예매가 2건 (갱신 손실, lost update)
 *
 * flush()를 여기서 하는 이유 (교착 회피):
 *  - 좌석 상태 변경은 원래 커밋 직전에 UPDATE로 나간다.
 *  - 그런데 Reservation은 IDENTITY 키라서 save() 즉시 INSERT되고, reservation_seat INSERT는
 *    FK 검사 때문에 부모인 좌석 행에 공유 잠금(S)을 건다.
 *  - A, B가 모두 S 잠금을 잡은 뒤 서로 UPDATE(배타 잠금 X)를 요청하면 교착이 생겨 MySQL이 한쪽을 실패시킨다.
 *  - 그러면 중복 선점 대신 교착 오류가 보여 기준선 실험이 흐려지므로, UPDATE를 INSERT보다 먼저 보낸다.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "ticketing.hold", name = "strategy", havingValue = "none", matchIfMissing = true)
public class NoControlSeatHoldStrategy implements SeatHoldStrategy {

    private final SeatRepository seatRepository;

    @Override
    public List<Seat> hold(Long performanceId, List<Long> seatIds) {
        List<Seat> seats = seatRepository.findByPerformanceIdAndIdInOrderByIdAsc(performanceId, seatIds);
        if (seats.size() != seatIds.size()) {
            throw new BusinessException(ErrorCode.SEAT_NOT_FOUND,
                    "performanceId=" + performanceId + ", requested=" + seatIds);
        }

        // 하나라도 AVAILABLE이 아니면 예외 → 트랜잭션 롤백으로 앞에서 바꾼 좌석도 원래대로 (전부 실패)
        for (Seat seat : seats) {
            seat.hold();
        }

        seatRepository.flush();
        return seats;
    }
}
