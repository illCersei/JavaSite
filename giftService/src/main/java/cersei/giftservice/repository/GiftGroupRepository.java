package cersei.giftservice.repository;

import cersei.giftservice.model.GiftGroup;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.UUID;
import java.util.Optional;
import java.util.List;
import java.util.Collection;

public interface GiftGroupRepository extends JpaRepository<GiftGroup, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from GiftGroup g where g.id = :id")
    Optional<GiftGroup> findByIdForUpdate(UUID id);

    @Query("select g from GiftGroup g where g.id in (select m.groupId from GroupMember m where m.userId = :user) order by g.createdAt, g.id")
    List<GiftGroup> findAllForUser(UUID user);
}
