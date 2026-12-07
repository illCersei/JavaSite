package cersei.giftservice.service;

import cersei.giftservice.dto.*;
import cersei.giftservice.exception.GiftException;
import cersei.giftservice.model.*;
import cersei.giftservice.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class GiftGroupServiceImpl implements GiftGroupService {
    private final GiftGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupInviteRepository inviteRepository;
    private final GiftWishRepository wishRepository;
    private final GiftReservationRepository reservationRepository;
    private final GiftEventRepository eventRepository;
    private final EventRecipientRepository recipientRepository;
    private final GiftAccess access;
    private final SecureRandom random = new SecureRandom();

    @Override
    public GiftGroupDto createGroup(UUID userId, GiftGroupCreateDto dto) {
        GiftGroup group = new GiftGroup();
        group.setName(dto.getName().trim());
        group.setCreatedBy(userId);
        groupRepository.saveAndFlush(group);
        GroupMember owner = new GroupMember();
        owner.setGroupId(group.getId());
        owner.setUserId(userId);
        owner.setRole(GroupRole.OWNER);
        memberRepository.save(owner);
        return toDto(group);
    }

    @Override
    public GiftGroupDto updateGroup(UUID groupId, UUID userId, GiftGroupUpdateDto dto) {
        access.lockGroup(groupId);
        access.requireAdmin(groupId, userId);
        GiftGroup group = groupRepository.findById(groupId).orElseThrow(GiftException::missing);
        group.setName(dto.getName().trim());
        return toDto(group);
    }

    @Override
    public void deleteGroup(UUID groupId, UUID userId) {
        access.lockGroup(groupId);
        access.requireOwner(groupId, userId);
        // Database foreign keys cascade to all records belonging to the group.
        groupRepository.deleteById(groupId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GiftGroupDto> getGroups(UUID userId) {
        return groupRepository.findAllForUser(userId).stream().map(this::toDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public GiftGroupDto getGroup(UUID groupId, UUID userId) {
        access.requireMember(groupId, userId);
        return toDto(groupRepository.findById(groupId).orElseThrow(GiftException::missing));
    }

    @Override
    @Transactional(readOnly = true)
    public List<GroupMemberDto> getMembers(UUID groupId, UUID userId) {
        access.requireMember(groupId, userId);
        return memberRepository.findByGroupIdOrderByJoinedAtAscIdAsc(groupId).stream()
                .map(m -> new GroupMemberDto(m.getGroupId(), m.getUserId(), m.getRole(), m.getJoinedAt())).toList();
    }

    @Override
    public GroupInviteDto createInvite(UUID groupId, UUID userId, GroupInviteCreateDto dto) {
        access.lockGroup(groupId);
        access.requireAdmin(groupId, userId);
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        GroupInvite invite = new GroupInvite();
        invite.setGroupId(groupId);
        invite.setTokenHash(hash(token));
        invite.setExpiresAt(OffsetDateTime.now().plusHours(dto.getValidHours()));
        invite.setMaxUses(dto.getMaxUses());
        inviteRepository.save(invite);
        return new GroupInviteDto(invite.getId(), token, invite.getExpiresAt(), invite.getMaxUses());
    }

    @Override
    public void revokeInvite(UUID groupId, UUID inviteId, UUID userId) {
        access.lockGroup(groupId);
        access.requireAdmin(groupId, userId);
        inviteRepository.findByIdAndGroupId(inviteId, groupId).orElseThrow(GiftException::missing).setRevoked(true);
    }

    @Override
    public GiftGroupDto acceptInvite(String token, UUID userId) {
        if (token.length() != 43) throw GiftException.missing();
        String hash = hash(token);
        // Read only the group identifier before locking; do not cache a stale
        // invitation in the persistence context while another request consumes it.
        UUID groupId = inviteRepository.findGroupIdByTokenHash(hash).orElseThrow(GiftException::missing);
        access.lockGroup(groupId);
        GroupInvite invite = inviteRepository.findByTokenHash(hash).orElseThrow(GiftException::missing);
        if (invite.isRevoked() || !invite.getExpiresAt().isAfter(OffsetDateTime.now())) throw GiftException.missing();
        if (memberRepository.existsByGroupIdAndUserId(groupId, userId)) return getGroup(groupId, userId);
        if (invite.getUses() >= invite.getMaxUses()) throw GiftException.conflict("Приглашение исчерпано");
        invite.setUses(invite.getUses() + 1);
        GroupMember member = new GroupMember();
        member.setGroupId(groupId);
        member.setUserId(userId);
        memberRepository.save(member);
        for (GiftEvent event : eventRepository.findByGroupIdOrderByCreatedAtAscIdAsc(groupId)) {
            if (recipientRepository.countByEventId(event.getId()) >= 200)
                throw GiftException.conflict("В одном из событий уже 200 получателей. Обратитесь к администратору группы");
            EventRecipient recipient = new EventRecipient();
            recipient.setEventId(event.getId());
            recipient.setUserId(userId);
            recipientRepository.save(recipient);
        }
        return toDto(groupRepository.findById(groupId).orElseThrow(GiftException::missing));
    }

    @Override
    public void changeRole(UUID groupId, UUID targetId, UUID userId, GroupRole role) {
        access.lockGroup(groupId);
        access.requireOwner(groupId, userId);
        GroupMember target = access.requireMember(groupId, targetId);
        if (role == GroupRole.OWNER || target.getRole() == GroupRole.OWNER)
            throw GiftException.conflict("Используйте передачу владения группой");
        target.setRole(role);
    }

    @Override
    public void transferOwnership(UUID groupId, UUID userId, UUID targetId) {
        access.lockGroup(groupId);
        access.requireOwner(groupId, userId);
        GroupMember target = access.requireMember(groupId, targetId);
        if (userId.equals(targetId)) return;
        access.requireMember(groupId, userId).setRole(GroupRole.ADMIN);
        memberRepository.flush();
        target.setRole(GroupRole.OWNER);
    }

    @Override
    public void removeMember(UUID groupId, UUID targetId, UUID userId) {
        access.lockGroup(groupId);
        GroupMember actor = access.requireMember(groupId, userId);
        GroupMember target = access.requireMember(groupId, targetId);
        if (target.getRole() == GroupRole.OWNER)
            throw GiftException.conflict("Сначала передайте владение группой");
        if (!userId.equals(targetId) && (actor.getRole() == GroupRole.MEMBER
                || actor.getRole() == GroupRole.ADMIN && target.getRole() == GroupRole.ADMIN))
            throw GiftException.forbidden();
        reservationRepository.deleteAll(reservationRepository.findActiveForDepartingMember(groupId, targetId));
        // Remove wishes and their bookings when the recipient leaves.
        for (GiftWish wish : wishRepository.findForDepartingMember(groupId, targetId)) {
            reservationRepository.findById(wish.getId()).ifPresent(reservationRepository::delete);
            wishRepository.delete(wish);
        }
        wishRepository.flush();
        for (GiftEvent event : eventRepository.findByGroupIdOrderByCreatedAtAscIdAsc(groupId)) {
            recipientRepository.findByEventIdAndUserId(event.getId(), targetId).ifPresent(recipientRepository::delete);
        }
        memberRepository.delete(target);
        // Otherwise an expelled member could immediately use an old shared link.
        inviteRepository.findByGroupId(groupId).forEach(invite -> invite.setRevoked(true));
    }

    private GiftGroupDto toDto(GiftGroup group) {
        return new GiftGroupDto(group.getId(), group.getName(), group.getCreatedBy(), group.getCreatedAt());
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
}
