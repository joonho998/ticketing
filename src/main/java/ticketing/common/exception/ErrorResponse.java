package ticketing.common.exception;

import lombok.Getter;

/**
 * 오류 응답 형식: { "code": "PERFORMANCE_NOT_FOUND", "message": "회차를 찾을 수 없습니다." }
 */
@Getter
public class ErrorResponse {

    private final String code;
    private final String message;

    private ErrorResponse(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public static ErrorResponse of(ErrorCode errorCode) {
        return new ErrorResponse(errorCode.name(), errorCode.getMessage());
    }
}
