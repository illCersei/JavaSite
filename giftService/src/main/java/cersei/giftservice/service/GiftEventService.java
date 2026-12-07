package cersei.giftservice.service;

import cersei.giftservice.dto.*;
import java.util.List;
import java.util.UUID;

public interface GiftEventService {
    GiftEventDto createEvent(UUID groupId, UUID userId, GiftEventCreateDto dto);
    GiftEventDto updateEvent(UUID eventId, UUID userId, GiftEventUpdateDto dto);
    void deleteEvent(UUID eventId, UUID userId);
    List<GiftEventDto> getEvents(UUID groupId, UUID userId);
    GiftEventDto getEvent(UUID eventId, UUID userId);
    GiftEventDetailDto getEventDetail(UUID eventId, UUID userId);
    GiftEventDetailDto addRecipients(UUID eventId, UUID userId, EventRecipientsAddDto dto);
    GiftEventDetailDto updateRecipients(UUID eventId, UUID userId, EventRecipientsUpdateDto dto);
    void removeRecipient(UUID eventId, UUID targetId, UUID userId);
    List<UUID> getRecipients(UUID eventId, UUID userId);
}
