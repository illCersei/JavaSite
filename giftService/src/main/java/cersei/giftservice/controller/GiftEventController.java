package cersei.giftservice.controller;

import cersei.giftservice.dto.*;
import cersei.giftservice.service.GiftEventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;
import static cersei.giftservice.jwt.JwtUserExtractor.user;

@RestController
@RequiredArgsConstructor
public class GiftEventController {
    private final GiftEventService eventService;

    @GetMapping("/events/{id}")
    public GiftEventDetailDto get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return eventService.getEventDetail(id, user(jwt));
    }

    @PostMapping("/groups/{id}/events")
    @ResponseStatus(HttpStatus.CREATED)
    public GiftEventDto create(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                               @Valid @RequestBody GiftEventCreateDto dto) {
        return eventService.createEvent(id, user(jwt), dto);
    }

    @GetMapping("/groups/{id}/events")
    public List<GiftEventDto> list(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return eventService.getEvents(id, user(jwt));
    }

    @PutMapping("/events/{id}")
    public GiftEventDto update(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                               @Valid @RequestBody GiftEventUpdateDto dto) {
        return eventService.updateEvent(id, user(jwt), dto);
    }

    @DeleteMapping("/events/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        eventService.deleteEvent(id, user(jwt));
    }

    @PostMapping("/events/{id}/recipients")
    public GiftEventDetailDto addRecipients(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                           @Valid @RequestBody EventRecipientsAddDto dto) {
        return eventService.addRecipients(id, user(jwt), dto);
    }

    @PutMapping("/events/{id}/recipients")
    public GiftEventDetailDto updateRecipients(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                               @Valid @RequestBody EventRecipientsUpdateDto dto) {
        return eventService.updateRecipients(id, user(jwt), dto);
    }

    @DeleteMapping("/events/{id}/recipients/{target}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeRecipient(@PathVariable UUID id, @PathVariable UUID target, @AuthenticationPrincipal Jwt jwt) {
        eventService.removeRecipient(id, target, user(jwt));
    }
}
