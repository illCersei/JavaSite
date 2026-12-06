package cersei.giftservice.jwt;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import cersei.giftservice.exception.GiftException;
import java.util.UUID;

public final class JwtUserExtractor {
    private JwtUserExtractor() {}
    public static UUID user(Jwt jwt) {
        try { return UUID.fromString(jwt.getClaimAsString("uuid")); }
        catch (IllegalArgumentException | NullPointerException ex) {
            throw new GiftException(HttpStatus.UNAUTHORIZED, "INVALID_IDENTITY", "JWT не содержит корректный UUID");
        }
    }
}
