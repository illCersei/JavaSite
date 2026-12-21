package cersei.giftservice.repository;

import cersei.giftservice.model.GiftReservation;
import cersei.giftservice.model.GiftWish;
import cersei.giftservice.model.GiftEvent;
import cersei.giftservice.model.GiftGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.UUID;
import java.util.List;
import java.util.Collection;
import java.time.OffsetDateTime;

public interface GiftReservationRepository extends JpaRepository<GiftReservation, UUID> {
    interface Details {
        GiftWish getWish();
        GiftEvent getEvent();
        GiftGroup getGiftGroup();
        OffsetDateTime getReservedAt();
    }

    @Query("""
            select w as wish, e as event, g as giftGroup, r.createdAt as reservedAt
            from GiftReservation r, GiftWish w, GiftEvent e, GiftGroup g
            where r.wishId = w.id and w.eventId = e.id and e.groupId = g.id
                and r.giverId = :user
                and exists (select m.id from GroupMember m where m.groupId = g.id and m.userId = :user)
            order by e.eventDate asc, r.createdAt desc, r.wishId asc
            """)
    List<Details> findAllForGiver(UUID user);

    @Query("select r from GiftReservation r, GiftWish w, GiftEvent e where r.wishId = w.id and e.id = w.eventId and e.groupId = :group and r.giverId = :user")
    List<GiftReservation> findActiveForDepartingMember(UUID group, UUID user);
    List<GiftReservation> findByWishIdIn(Collection<UUID> wishIds);
}
