package cersei.giftservice.repository;

import cersei.giftservice.model.GiftReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.UUID;
import java.util.Optional;
import java.util.List;
import java.util.Collection;

public interface GiftReservationRepository extends JpaRepository<GiftReservation, UUID> {
    @Query("select r from GiftReservation r, GiftWish w, GiftEvent e where r.wishId = w.id and e.id = w.eventId and e.groupId = :group and e.status <> cersei.giftservice.model.GiftEventStatus.ARCHIVED and r.giverId = :user and w.received = false")
    List<GiftReservation> findActiveForDepartingMember(UUID group, UUID user);
    List<GiftReservation> findByWishIdIn(Collection<UUID> wishIds);
}
