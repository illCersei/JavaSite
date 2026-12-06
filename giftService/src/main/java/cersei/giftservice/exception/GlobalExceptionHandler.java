package cersei.giftservice.exception;

import cersei.common.error.errors.ApiError;
import cersei.common.error.errors.ApiErrorResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(GiftException.class)
    public ResponseEntity<ApiErrorResponse> domain(GiftException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ApiErrorResponse(
                List.of(new ApiError(ex.getCode(), ex.getMessage(), null))));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiErrorResponse> invalid(Exception ex) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                List.of(new ApiError("INVALID_REQUEST", "Проверьте поля запроса", null))));
    }
}
