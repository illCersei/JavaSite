package cersei.giftservice.repository;

import cersei.giftservice.model.EventRecipient;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
import java.util.List;

public interface EventRecipientRepository extends JpaRepository<EventRecipient, UUID> {
    boolean existsByEventIdAndUserId(UUID eventId, UUID userId);
    List<EventRecipient> findByEventIdOrderByUserIdAsc(UUID eventId);
}
