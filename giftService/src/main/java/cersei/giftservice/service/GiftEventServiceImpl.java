package cersei.giftservice.service;

import cersei.giftservice.dto.*;
import cersei.giftservice.exception.GiftException;
import cersei.giftservice.model.*;
import cersei.giftservice.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class GiftEventServiceImpl implements GiftEventService {
    private final GiftEventRepository eventRepository;
    private final EventRecipientRepository recipientRepository;
    private final GiftAccess access;
    private final GiftWishService wishService;

    @Override
    public GiftEventDto createEvent(UUID groupId, UUID userId, GiftEventCreateDto dto) {
        access.lockGroup(groupId);
        access.requireAdmin(groupId, userId);
        dto.getRecipientIds().forEach(id -> access.requireMember(groupId, id));
        GiftEvent event = new GiftEvent();
        event.setGroupId(groupId);
        event.setTitle(dto.getTitle().trim());
        event.setDescription(dto.getDescription());
        event.setEventDate(dto.getEventDate());
        eventRepository.saveAndFlush(event);
        for (UUID id : dto.getRecipientIds()) {
            EventRecipient recipient = new EventRecipient();
            recipient.setEventId(event.getId());
            recipient.setUserId(id);
            recipientRepository.save(recipient);
        }
        return toDto(event);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GiftEventDto> getEvents(UUID groupId, UUID userId) {
        access.requireMember(groupId, userId);
        return eventRepository.findByGroupIdOrderByCreatedAtAscIdAsc(groupId).stream().map(this::toDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public GiftEventDto getEvent(UUID eventId, UUID userId) {
        GiftEvent event = eventRepository.findById(eventId).orElseThrow(GiftException::missing);
        access.requireMember(event.getGroupId(), userId);
        return toDto(event);
    }

    @Override
    @Transactional(readOnly = true)
    public GiftEventDetailDto getEventDetail(UUID eventId, UUID userId) {
        return new GiftEventDetailDto(getEvent(eventId, userId), getRecipients(eventId, userId),
                wishService.getWishes(eventId, userId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> getRecipients(UUID eventId, UUID userId) {
        getEvent(eventId, userId);
        return recipientRepository.findByEventIdOrderByUserIdAsc(eventId).stream().map(EventRecipient::getUserId).toList();
    }

    @Override
    public GiftEventDetailDto addRecipients(UUID eventId, UUID userId, EventRecipientsAddDto dto) {
        UUID groupId = eventRepository.findGroupId(eventId).orElseThrow(GiftException::missing);
        access.lockGroup(groupId);
        access.requireAdmin(groupId, userId);
        dto.getRecipientIds().forEach(id -> access.requireMember(groupId, id));
        var existing = recipientRepository.findByEventIdOrderByUserIdAsc(eventId).stream()
                .map(EventRecipient::getUserId).collect(java.util.stream.Collectors.toSet());
        var added = dto.getRecipientIds().stream().filter(id -> !existing.contains(id)).toList();
        if (existing.size() + added.size() > 200)
            throw GiftException.conflict("В событии может быть до 200 получателей");
        for (UUID id : added) {
            EventRecipient recipient = new EventRecipient();
            recipient.setEventId(eventId);
            recipient.setUserId(id);
            recipientRepository.save(recipient);
        }
        return getEventDetail(eventId, userId);
    }

    private GiftEventDto toDto(GiftEvent event) {
        return new GiftEventDto(event.getId(), event.getGroupId(), event.getTitle(), event.getDescription(),
                event.getEventDate(), event.getCreatedAt());
    }
}
