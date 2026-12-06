package cersei.giftservice.service;

import cersei.giftservice.exception.GiftException;
import cersei.giftservice.model.GroupMember;
import cersei.giftservice.model.GroupRole;
import cersei.giftservice.repository.GiftGroupRepository;
import cersei.giftservice.repository.GroupMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GiftAccessImpl implements GiftAccess {
    private final GiftGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;

    // Every write takes this lock first, including membership and event phase
    // changes. Permission checks and changes therefore share one transaction.
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockGroup(UUID groupId) {
        groupRepository.findByIdForUpdate(groupId).orElseThrow(GiftException::missing);
    }

    @Override
    public GroupMember requireMember(UUID groupId, UUID userId) {
        return memberRepository.findByGroupIdAndUserId(groupId, userId).orElseThrow(GiftException::missing);
    }

    @Override
    public void requireAdmin(UUID groupId, UUID userId) {
        if (requireMember(groupId, userId).getRole() == GroupRole.MEMBER) throw GiftException.forbidden();
    }

    @Override
    public void requireOwner(UUID groupId, UUID userId) {
        if (requireMember(groupId, userId).getRole() != GroupRole.OWNER) throw GiftException.forbidden();
    }
}
