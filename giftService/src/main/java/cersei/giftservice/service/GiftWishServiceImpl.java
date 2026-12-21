package cersei.giftservice.service;

import cersei.giftservice.dto.GiftWishDto;
import cersei.giftservice.dto.GiftWishSaveDto;
import cersei.giftservice.dto.GiftReservationDto;
import cersei.giftservice.dto.GiftEventDto;
import cersei.giftservice.dto.GiftGroupDto;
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
    public List<GiftReservationDto> getMyReservations(UUID userId) {
        return reservationRepository.findAllForGiver(userId).stream().map(row -> {
            GiftEvent event = row.getEvent();
            GiftGroup group = row.getGiftGroup();
            return new GiftReservationDto(toDto(row.getWish(), "RESERVED_BY_ME"),
                    new GiftEventDto(event.getId(), event.getGroupId(), event.getTitle(), event.getDescription(),
                            event.getEventDate(), event.getCreatedAt()),
                    new GiftGroupDto(group.getId(), group.getName(), group.getCreatedBy(), group.getCreatedAt()),
                    row.getReservedAt());
        }).toList();
    }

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
        apply(wish, dto);
        // Editing changes the promised gift, so release any existing reservation.
        reservationRepository.findById(wishId).ifPresent(reservationRepository::delete);
        return toDto(wish, userId, null);
    }

    @Override
    public void deleteWish(UUID wishId, UUID userId) {
        GiftWish wish = lockWish(wishId, userId);
        requireRecipient(wish, userId);
        wishRepository.delete(wish);
    }

    @Override
    public void reserveWish(UUID wishId, UUID userId) {
        GiftWish wish = lockWish(wishId, userId);
        if (wish.getRecipientId().equals(userId)) throw GiftException.forbidden();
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
        // Recipient must get the same answer whether or not a booking exists.
        if (wish.getRecipientId().equals(userId)) throw GiftException.forbidden();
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
        String status = reservation == null ? "AVAILABLE"
                : !wish.getRecipientId().equals(userId) && reservation.getGiverId().equals(userId)
                    ? "RESERVED_BY_ME" : "RESERVED";
        return toDto(wish, status);
    }

    private GiftWishDto toDto(GiftWish wish, String status) {
        return new GiftWishDto(wish.getId(), wish.getEventId(), wish.getRecipientId(), wish.getTitle(), wish.getUrl(),
                wish.getPrice(), wish.getCurrency(), wish.getComment(), status);
    }
}
