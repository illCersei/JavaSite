package cersei.giftservice.service;

import cersei.giftservice.model.GroupMember;
import java.util.UUID;

public interface GiftAccess {
    void lockGroup(UUID groupId);
    GroupMember requireMember(UUID groupId, UUID userId);
    void requireAdmin(UUID groupId, UUID userId);
    void requireOwner(UUID groupId, UUID userId);
}
