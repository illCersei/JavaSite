package cersei.giftservice.controller;

import cersei.giftservice.dto.*;
import cersei.giftservice.service.GiftGroupService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;
import static cersei.giftservice.jwt.JwtUserExtractor.user;

@RestController
@RequiredArgsConstructor
public class GiftGroupController {
    private final GiftGroupService groups;

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    public GiftGroupDto create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GiftGroupCreateDto body) {
        return groups.createGroup(user(jwt), body);
    }

    @GetMapping("/groups")
    public List<GiftGroupDto> list(@AuthenticationPrincipal Jwt jwt) {
        return groups.getGroups(user(jwt));
    }

    @GetMapping("/groups/{id}")
    public GiftGroupDto get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return groups.getGroup(id, user(jwt));
    }

    @GetMapping("/groups/{id}/members")
    public List<GroupMemberDto> members(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return groups.getMembers(id, user(jwt));
    }

    @PutMapping("/groups/{id}")
    public GiftGroupDto update(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                               @Valid @RequestBody GiftGroupUpdateDto body) {
        return groups.updateGroup(id, user(jwt), body);
    }

    @DeleteMapping("/groups/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        groups.deleteGroup(id, user(jwt));
    }

    @PostMapping("/groups/{id}/invites")
    @ResponseStatus(HttpStatus.CREATED)
    public GroupInviteDto invite(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GroupInviteCreateDto body) {
        return groups.createInvite(id, user(jwt), body);
    }

    @DeleteMapping("/groups/{id}/invites/{invite}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable UUID id, @PathVariable UUID invite, @AuthenticationPrincipal Jwt jwt) {
        groups.revokeInvite(id, invite, user(jwt));
    }

    @PostMapping("/invites/{token}/accept")
    public GiftGroupDto accept(@PathVariable String token, @AuthenticationPrincipal Jwt jwt) {
        return groups.acceptInvite(token, user(jwt));
    }

    @PatchMapping("/groups/{id}/members/{target}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void role(@PathVariable UUID id, @PathVariable UUID target, @AuthenticationPrincipal Jwt jwt,
                     @Valid @RequestBody GroupRoleChangeDto body) {
        groups.changeRole(id, target, user(jwt), body.getRole());
    }

    @PostMapping("/groups/{id}/owner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transfer(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GroupOwnerChangeDto body) {
        groups.transferOwnership(id, user(jwt), body.getUserId());
    }

    @DeleteMapping("/groups/{id}/members/{target}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable UUID id, @PathVariable UUID target, @AuthenticationPrincipal Jwt jwt) {
        groups.removeMember(id, target, user(jwt));
    }
}
