package cersei.giftservice.repository;

import cersei.giftservice.model.GiftWish;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.UUID;
import java.util.Optional;
import java.util.List;
import java.util.Collection;

public interface GiftWishRepository extends JpaRepository<GiftWish, UUID> {
    List<GiftWish> findByEventIdOrderByCreatedAtAscIdAsc(UUID eventId);
    @Query("select e.groupId from GiftWish w, GiftEvent e where w.id = :id and e.id = w.eventId")
    Optional<UUID> findGroupId(UUID id);
    @Query("select w from GiftWish w, GiftEvent e where e.id = w.eventId and e.groupId = :group and e.status <> cersei.giftservice.model.GiftEventStatus.ARCHIVED and w.recipientId = :user and w.received = false")
    List<GiftWish> findUnreceivedForDepartingMember(UUID group, UUID user);
}
