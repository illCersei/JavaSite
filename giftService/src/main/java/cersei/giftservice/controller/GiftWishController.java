package cersei.giftservice.controller;

import cersei.giftservice.dto.*;
import cersei.giftservice.service.GiftWishService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
import java.util.List;
import static cersei.giftservice.jwt.JwtUserExtractor.user;

@RestController
@RequiredArgsConstructor
public class GiftWishController {
    private final GiftWishService wishService;

    @GetMapping("/reservations")
    public List<GiftReservationDto> reservations(@AuthenticationPrincipal Jwt jwt) {
        return wishService.getMyReservations(user(jwt));
    }

    @PostMapping("/events/{id}/wishes")
    @ResponseStatus(HttpStatus.CREATED)
    public GiftWishDto create(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                              @Valid @RequestBody GiftWishSaveDto dto) {
        return wishService.createWish(id, user(jwt), dto);
    }

    @PutMapping("/wishes/{id}")
    public GiftWishDto update(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                              @Valid @RequestBody GiftWishSaveDto dto) {
        return wishService.updateWish(id, user(jwt), dto);
    }

    @DeleteMapping("/wishes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        wishService.deleteWish(id, user(jwt));
    }

    @PutMapping("/wishes/{id}/reservation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reserve(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        wishService.reserveWish(id, user(jwt));
    }

    @DeleteMapping("/wishes/{id}/reservation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        wishService.cancelReservation(id, user(jwt));
    }

}
