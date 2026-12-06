package cersei.giftservice.repository;

import cersei.giftservice.model.EventRecipient;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.UUID;
import java.util.Optional;
import java.util.List;
import java.util.Collection;

public interface EventRecipientRepository extends JpaRepository<EventRecipient, UUID> {
    boolean existsByEventIdAndUserId(UUID eventId, UUID userId);
    List<EventRecipient> findByEventIdOrderByUserIdAsc(UUID eventId);
}
