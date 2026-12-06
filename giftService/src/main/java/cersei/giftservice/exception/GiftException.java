package cersei.giftservice.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class GiftException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public GiftException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
    public static GiftException missing() {
        return new GiftException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Объект не найден или недоступен");
    }
    public static GiftException forbidden() {
        return new GiftException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Недостаточно прав");
    }
    public static GiftException conflict(String message) {
        return new GiftException(HttpStatus.CONFLICT, "CONFLICT", message);
    }
}
