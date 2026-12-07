package cersei.giftservice.service;

import cersei.giftservice.dto.*;
import cersei.giftservice.model.GroupRole;
import java.util.List;
import java.util.UUID;

public interface GiftGroupService {
    GiftGroupDto createGroup(UUID userId, GiftGroupCreateDto dto);
    GiftGroupDto updateGroup(UUID groupId, UUID userId, GiftGroupUpdateDto dto);
    void deleteGroup(UUID groupId, UUID userId);
    List<GiftGroupDto> getGroups(UUID userId);
    GiftGroupDto getGroup(UUID groupId, UUID userId);
    List<GroupMemberDto> getMembers(UUID groupId, UUID userId);
    GroupInviteDto createInvite(UUID groupId, UUID userId, GroupInviteCreateDto dto);
    void revokeInvite(UUID groupId, UUID inviteId, UUID userId);
    GiftGroupDto acceptInvite(String token, UUID userId);
    void changeRole(UUID groupId, UUID targetId, UUID userId, GroupRole role);
    void transferOwnership(UUID groupId, UUID userId, UUID targetId);
    void removeMember(UUID groupId, UUID targetId, UUID userId);
}
