package cersei.giftservice.service;

import cersei.giftservice.dto.*;
import cersei.giftservice.model.GiftEventStatus;
import java.util.List;
import java.util.UUID;

public interface GiftEventService {
    GiftEventDto createEvent(UUID groupId, UUID userId, GiftEventCreateDto dto);
    List<GiftEventDto> getEvents(UUID groupId, UUID userId);
    GiftEventDto getEvent(UUID eventId, UUID userId);
    GiftEventDetailDto getEventDetail(UUID eventId, UUID userId);
    GiftEventDto changeStatus(UUID eventId, UUID userId, GiftEventStatus status);
    List<UUID> getRecipients(UUID eventId, UUID userId);
}
