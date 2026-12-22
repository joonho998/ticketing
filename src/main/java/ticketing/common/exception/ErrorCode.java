package ticketing.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * 비즈니스 오류 코드. 클라이언트는 message가 아니라 code로 분기한다.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 값이 올바르지 않습니다."),
    PERFORMANCE_NOT_FOUND(HttpStatus.NOT_FOUND, "회차를 찾을 수 없습니다."),
    SEAT_NOT_FOUND(HttpStatus.NOT_FOUND, "좌석을 찾을 수 없습니다."),
    SEAT_NOT_AVAILABLE(HttpStatus.CONFLICT, "이미 선택된 좌석이 포함되어 있습니다."),
    RESERVATION_NOT_FOUND(HttpStatus.NOT_FOUND, "예매를 찾을 수 없습니다."),
    RESERVATION_NOT_HELD(HttpStatus.CONFLICT, "결제 대기 중인 예매가 아닙니다."),
    HOLD_EXPIRED(HttpStatus.CONFLICT, "결제 가능 시간이 지났습니다.");

    private final HttpStatus status;
    private final String message;
}
