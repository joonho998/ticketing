package ticketing.reservation.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 선점 요청 본문: { "seatIds": [1, 2] }
 * 좌석 수(1~4), 중복 여부는 SeatHoldService에서 검증한다 (서비스를 직접 호출하는 경로도 같은 규칙 적용).
 */
@Getter
@NoArgsConstructor
public class HoldRequest {

    @NotNull
    private List<Long> seatIds;

    public HoldRequest(List<Long> seatIds) {
        this.seatIds = seatIds;
    }
}
