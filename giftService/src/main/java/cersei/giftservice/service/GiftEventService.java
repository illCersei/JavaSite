package cersei.giftservice.service;

import cersei.giftservice.dto.*;
import java.util.List;
import java.util.UUID;

public interface GiftEventService {
    GiftEventDto createEvent(UUID groupId, UUID userId, GiftEventCreateDto dto);
    List<GiftEventDto> getEvents(UUID groupId, UUID userId);
    GiftEventDto getEvent(UUID eventId, UUID userId);
    GiftEventDetailDto getEventDetail(UUID eventId, UUID userId);
    GiftEventDetailDto addRecipients(UUID eventId, UUID userId, EventRecipientsAddDto dto);
    List<UUID> getRecipients(UUID eventId, UUID userId);
}
