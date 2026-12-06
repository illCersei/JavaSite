package cersei.giftservice.service;

import cersei.giftservice.dto.GiftWishDto;
import cersei.giftservice.dto.GiftWishSaveDto;
import cersei.giftservice.exception.GiftException;
import cersei.giftservice.model.*;
import cersei.giftservice.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class GiftWishServiceImpl implements GiftWishService {
    private final GiftWishRepository wishRepository;
    private final GiftEventRepository eventRepository;
    private final EventRecipientRepository recipientRepository;
    private final GiftReservationRepository reservationRepository;
    private final GiftAccess access;

    @Override
    @Transactional(readOnly = true)
    public List<GiftWishDto> getWishes(UUID eventId, UUID userId) {
        GiftEvent event = eventRepository.findById(eventId).orElseThrow(GiftException::missing);
        access.requireMember(event.getGroupId(), userId);
        List<GiftWish> wishes = wishRepository.findByEventIdOrderByCreatedAtAscIdAsc(eventId);
        if (wishes.isEmpty()) return List.of();
        Map<UUID, GiftReservation> reservations = reservationRepository.findByWishIdIn(
                wishes.stream().map(GiftWish::getId).toList()).stream()
                .collect(Collectors.toMap(GiftReservation::getWishId, Function.identity()));
        return wishes.stream().map(w -> toDto(w, userId, reservations.get(w.getId()))).toList();
    }

    @Override
    public GiftWishDto createWish(UUID eventId, UUID userId, GiftWishSaveDto dto) {
        UUID groupId = eventRepository.findGroupId(eventId).orElseThrow(GiftException::missing);
        access.lockGroup(groupId);
        access.requireMember(groupId, userId);
        GiftEvent event = eventRepository.findById(eventId).orElseThrow(GiftException::missing);
        requirePhase(event, GiftEventStatus.WISHES_OPEN);
        if (!recipientRepository.existsByEventIdAndUserId(eventId, userId)) throw GiftException.forbidden();
        GiftWish wish = new GiftWish();
        wish.setEventId(eventId);
        wish.setRecipientId(userId);
        apply(wish, dto);
        wishRepository.save(wish);
        return toDto(wish, userId, null);
    }

    @Override
    public GiftWishDto updateWish(UUID wishId, UUID userId, GiftWishSaveDto dto) {
        GiftWish wish = lockWish(wishId, userId);
        requireRecipient(wish, userId);
        requirePhase(event(wish), GiftEventStatus.WISHES_OPEN);
        apply(wish, dto);
        return toDto(wish, userId, null);
    }

    @Override
    public void deleteWish(UUID wishId, UUID userId) {
        GiftWish wish = lockWish(wishId, userId);
        requireRecipient(wish, userId);
        requirePhase(event(wish), GiftEventStatus.WISHES_OPEN);
        wishRepository.delete(wish);
    }

    @Override
    public GiftWishDto markReceived(UUID wishId, UUID userId) {
        GiftWish wish = lockWish(wishId, userId);
        requireRecipient(wish, userId);
        requirePhase(event(wish), GiftEventStatus.GIFTING);
        // A gift may arrive without a reservation; do not reveal its existence.
        wish.setReceived(true);
        return toDto(wish, userId, null);
    }

    @Override
    public void reserveWish(UUID wishId, UUID userId) {
        GiftWish wish = lockWish(wishId, userId);
        requirePhase(event(wish), GiftEventStatus.GIFTING);
        if (wish.getRecipientId().equals(userId)) throw GiftException.forbidden();
        if (wish.isReceived()) throw GiftException.conflict("Подарок уже получен");
        GiftReservation existing = reservationRepository.findById(wishId).orElse(null);
        if (existing != null) {
            if (existing.getGiverId().equals(userId)) return;
            throw GiftException.conflict("Подарок уже занят");
        }
        GiftReservation reservation = new GiftReservation();
        reservation.setWishId(wishId);
        reservation.setGiverId(userId);
        reservationRepository.saveAndFlush(reservation);
    }

    @Override
    public void cancelReservation(UUID wishId, UUID userId) {
        GiftWish wish = lockWish(wishId, userId);
        requirePhase(event(wish), GiftEventStatus.GIFTING);
        // Recipient must get the same answer whether or not a booking exists.
        if (wish.getRecipientId().equals(userId)) throw GiftException.forbidden();
        if (wish.isReceived()) throw GiftException.conflict("Подарок уже получен");
        GiftReservation reservation = reservationRepository.findById(wishId).orElse(null);
        if (reservation == null) return;
        if (!reservation.getGiverId().equals(userId)) throw GiftException.forbidden();
        reservationRepository.delete(reservation);
    }

    private GiftWish lockWish(UUID wishId, UUID userId) {
        UUID groupId = wishRepository.findGroupId(wishId).orElseThrow(GiftException::missing);
        access.lockGroup(groupId);
        access.requireMember(groupId, userId);
        return wishRepository.findById(wishId).orElseThrow(GiftException::missing);
    }

    private GiftEvent event(GiftWish wish) {
        return eventRepository.findById(wish.getEventId()).orElseThrow(GiftException::missing);
    }

    private void requirePhase(GiftEvent event, GiftEventStatus expected) {
        if (event.getStatus() != expected) throw GiftException.conflict("Действие недоступно на этом этапе события");
    }

    private void requireRecipient(GiftWish wish, UUID userId) {
        if (!wish.getRecipientId().equals(userId)) throw GiftException.forbidden();
    }

    private void apply(GiftWish wish, GiftWishSaveDto dto) {
        if ((dto.getPrice() == null) != (dto.getCurrency() == null))
            throw new GiftException(org.springframework.http.HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Укажите цену и валюту вместе");
        wish.setTitle(dto.getTitle().trim());
        wish.setUrl(dto.getUrl());
        wish.setPrice(dto.getPrice());
        wish.setCurrency(dto.getCurrency());
        wish.setComment(dto.getComment());
    }

    private GiftWishDto toDto(GiftWish wish, UUID userId, GiftReservation reservation) {
        String status = null;
        if (!wish.getRecipientId().equals(userId)) {
            status = reservation == null ? "AVAILABLE"
                    : reservation.getGiverId().equals(userId) ? "RESERVED_BY_ME" : "RESERVED";
        }
        return new GiftWishDto(wish.getId(), wish.getEventId(), wish.getRecipientId(), wish.getTitle(), wish.getUrl(),
                wish.getPrice(), wish.getCurrency(), wish.getComment(), wish.isReceived(), status);
    }
}
