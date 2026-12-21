package cersei.giftservice.service;

import cersei.giftservice.dto.GiftWishDto;
import cersei.giftservice.dto.GiftWishSaveDto;
import cersei.giftservice.dto.GiftReservationDto;
import java.util.List;
import java.util.UUID;

public interface GiftWishService {
    List<GiftReservationDto> getMyReservations(UUID userId);
    List<GiftWishDto> getWishes(UUID eventId, UUID userId);
    GiftWishDto createWish(UUID eventId, UUID userId, GiftWishSaveDto dto);
    GiftWishDto updateWish(UUID wishId, UUID userId, GiftWishSaveDto dto);
    void deleteWish(UUID wishId, UUID userId);
    void reserveWish(UUID wishId, UUID userId);
    void cancelReservation(UUID wishId, UUID userId);
}
