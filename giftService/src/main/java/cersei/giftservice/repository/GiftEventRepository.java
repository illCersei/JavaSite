package cersei.giftservice.repository;

import cersei.giftservice.model.GiftEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.UUID;
import java.util.Optional;
import java.util.List;

public interface GiftEventRepository extends JpaRepository<GiftEvent, UUID> {
    List<GiftEvent> findByGroupIdOrderByCreatedAtAscIdAsc(UUID groupId);
    @Query("select e.groupId from GiftEvent e where e.id = :id")
    Optional<UUID> findGroupId(UUID id);
}
