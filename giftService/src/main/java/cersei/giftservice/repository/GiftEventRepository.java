package cersei.giftservice.repository;

import cersei.giftservice.model.GiftEvent;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.UUID;
import java.util.Optional;
import java.util.List;
import java.util.Collection;

public interface GiftEventRepository extends JpaRepository<GiftEvent, UUID> {
    List<GiftEvent> findByGroupIdOrderByCreatedAtAscIdAsc(UUID groupId);
    @Query("select e.groupId from GiftEvent e where e.id = :id")
    Optional<UUID> findGroupId(UUID id);
}
