package cersei.giftservice.repository;

import cersei.giftservice.model.GroupInvite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.UUID;
import java.util.Optional;
import java.util.List;

public interface GroupInviteRepository extends JpaRepository<GroupInvite, UUID> {
    @Query("select i.groupId from GroupInvite i where i.tokenHash = :hash")
    Optional<UUID> findGroupIdByTokenHash(String hash);
    Optional<GroupInvite> findByTokenHash(String tokenHash);
    Optional<GroupInvite> findByIdAndGroupId(UUID id, UUID groupId);
    List<GroupInvite> findByGroupId(UUID groupId);
}
