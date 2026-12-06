package cersei.giftservice.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import cersei.giftservice.exception.GiftException;
import java.util.UUID;

final class GiftPrincipal {
    private GiftPrincipal() {}
    static UUID user(Jwt jwt) {
        try { return UUID.fromString(jwt.getClaimAsString("uuid")); }
        catch (IllegalArgumentException | NullPointerException ex) {
            throw new GiftException(HttpStatus.UNAUTHORIZED, "INVALID_IDENTITY", "JWT не содержит корректный UUID");
        }
    }
}
