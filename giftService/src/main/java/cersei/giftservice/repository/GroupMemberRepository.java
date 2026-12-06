package cersei.giftservice.repository;

import cersei.giftservice.model.GroupMember;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
import java.util.Optional;
import java.util.List;

public interface GroupMemberRepository extends JpaRepository<GroupMember, UUID> {
    Optional<GroupMember> findByGroupIdAndUserId(UUID groupId, UUID userId);
    List<GroupMember> findByGroupIdOrderByJoinedAtAscIdAsc(UUID groupId);
    boolean existsByGroupIdAndUserId(UUID groupId, UUID userId);
}
