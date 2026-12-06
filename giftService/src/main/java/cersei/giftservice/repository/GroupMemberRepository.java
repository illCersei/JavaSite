package cersei.giftservice.repository;

import cersei.giftservice.model.GroupMember;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.UUID;
import java.util.Optional;
import java.util.List;
import java.util.Collection;

public interface GroupMemberRepository extends JpaRepository<GroupMember, UUID> {
    Optional<GroupMember> findByGroupIdAndUserId(UUID groupId, UUID userId);
    List<GroupMember> findByGroupIdOrderByJoinedAtAscIdAsc(UUID groupId);
    boolean existsByGroupIdAndUserId(UUID groupId, UUID userId);
}
