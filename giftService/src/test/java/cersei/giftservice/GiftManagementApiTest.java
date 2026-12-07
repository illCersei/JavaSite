package cersei.giftservice;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;

class GiftManagementApiTest extends GiftApiTestSupport {
    @Autowired JdbcTemplate jdbc;

    UUID event(UUID group, UUID owner, UUID... recipients) {
        var response = call(HttpMethod.POST, "/groups/" + group + "/events", owner,
                Map.of("title", "Праздник", "eventDate", "2027-01-01", "recipientIds", List.of(recipients)));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(response.getBody().get("id").asText());
    }

    UUID wish(UUID event, UUID recipient) {
        var response = call(HttpMethod.POST, "/events/" + event + "/wishes", recipient,
                Map.of("title", "Книга", "url", "https://example.com/book"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(response.getBody().get("id").asText());
    }

    void promote(UUID group, UUID owner, UUID admin) {
        assertThat(call(HttpMethod.PATCH, "/groups/" + group + "/members/" + admin + "/role", owner,
                Map.of("role", "ADMIN")).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test void adminsCanEditGroupAndEventWithoutChangingWishesOrReservations() {
        UUID owner = UUID.randomUUID(), admin = UUID.randomUUID(), member = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, admin);
        join(group, owner, member);
        promote(group, owner, admin);
        UUID event = event(group, owner, owner, member);
        UUID wish = wish(event, member);
        assertThat(call(HttpMethod.PUT, "/wishes/" + wish + "/reservation", owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        String groupPath = "/groups/" + group, eventPath = "/events/" + event;
        Map<String, Object> metadata = Map.of("title", "  Новый повод  ", "eventDate", "2027-02-02", "description", "Детали");
        assertThat(call(HttpMethod.PUT, groupPath, member, Map.of("name", "Другое")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.PUT, eventPath, member, metadata).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.PUT, groupPath, UUID.randomUUID(), Map.of("name", "Другое")).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PUT, eventPath, UUID.randomUUID(), metadata).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PUT, groupPath, admin, Map.of("name", "  Близкие  ")).getBody().get("name").asText()).isEqualTo("Близкие");
        var edited = call(HttpMethod.PUT, eventPath, admin, metadata);
        assertThat(edited.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(edited.getBody().get("title").asText()).isEqualTo("Новый повод");
        JsonNode detail = call(HttpMethod.GET, eventPath, owner, null).getBody();
        assertThat(detail.get("event").get("eventDate").asText()).isEqualTo("2027-02-02");
        assertThat(detail.get("recipientIds").size()).isEqualTo(2);
        assertThat(detail.get("wishes").get(0).get("reservationStatus").asText()).isEqualTo("RESERVED_BY_ME");
        assertThat(call(HttpMethod.PUT, groupPath, admin, Map.of("name", " ")).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(call(HttpMethod.PUT, eventPath, admin, Map.of("title", " ", "eventDate", "2027-02-02")).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(call(HttpMethod.PUT, eventPath, admin, Map.of("title", "x")).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test void deletingEventCascadesOnlyThatEventAndHonorsRoles() {
        UUID owner = UUID.randomUUID(), admin = UUID.randomUUID(), member = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, admin);
        join(group, owner, member);
        promote(group, owner, admin);
        UUID deleted = event(group, owner, member), kept = event(group, owner, member);
        UUID deletedWish = wish(deleted, member), keptWish = wish(kept, member);
        call(HttpMethod.PUT, "/wishes/" + deletedWish + "/reservation", owner, null);
        call(HttpMethod.PUT, "/wishes/" + keptWish + "/reservation", owner, null);
        assertThat(call(HttpMethod.DELETE, "/events/" + deleted, member, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.DELETE, "/events/" + deleted, UUID.randomUUID(), null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.DELETE, "/events/" + deleted, admin, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.GET, "/events/" + deleted, owner, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(jdbc.queryForObject("select count(*) from event_recipient where event_id=?", Integer.class, deleted)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from gift_wish where id=?", Integer.class, deletedWish)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from gift_reservation where wish_id=?", Integer.class, deletedWish)).isZero();
        assertThat(call(HttpMethod.GET, "/events/" + kept, owner, null).getBody().get("wishes").get(0).get("reservationStatus").asText()).isEqualTo("RESERVED_BY_ME");
        assertThat(call(HttpMethod.GET, "/groups/" + group, member, null).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test void onlyOwnerDeletesGroupIncludingAllDependentsAndOldInvitesStopWorking() {
        UUID owner = UUID.randomUUID(), admin = UUID.randomUUID(), member = UUID.randomUUID();
        UUID deleted = group(owner), kept = group(owner);
        join(deleted, owner, admin);
        join(deleted, owner, member);
        promote(deleted, owner, admin);
        String invite = invite(deleted, owner, 2);
        UUID event = event(deleted, owner, member), wish = wish(event, member);
        call(HttpMethod.PUT, "/wishes/" + wish + "/reservation", owner, null);
        String path = "/groups/" + deleted;
        assertThat(call(HttpMethod.DELETE, path, admin, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.DELETE, path, member, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.DELETE, path, UUID.randomUUID(), null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.DELETE, path, owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.GET, path, owner, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/groups/" + kept, owner, null).getStatusCode()).isEqualTo(HttpStatus.OK);
        for (String table : List.of("group_member", "group_invite", "gift_event"))
            assertThat(jdbc.queryForObject("select count(*) from " + table + " where group_id=?", Integer.class, deleted)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from gift_reservation where wish_id=?", Integer.class, wish)).isZero();
        assertThat(call(HttpMethod.POST, "/invites/" + invite + "/accept", UUID.randomUUID(), null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test void joiningAutomaticallyAddsToEveryExistingEventAndRetryDoesNotRestoreExclusions() {
        UUID owner = UUID.randomUUID(), member = UUID.randomUUID();
        UUID group = group(owner);
        UUID first = event(group, owner, owner), second = event(group, owner, owner);
        String invite = invite(group, owner, 1);
        String accept = "/invites/" + invite + "/accept";
        assertThat(call(HttpMethod.POST, accept, member, null).getStatusCode()).isEqualTo(HttpStatus.OK);
        for (UUID event : List.of(first, second)) {
            assertThat(call(HttpMethod.GET, "/events/" + event, member, null).getBody().get("recipientIds").toString()).contains(member.toString());
            wish(event, member);
        }
        assertThat(call(HttpMethod.DELETE, "/events/" + first + "/recipients/" + member, owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.POST, accept, member, null).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(call(HttpMethod.GET, "/events/" + first, owner, null).getBody().get("recipientIds").toString()).doesNotContain(member.toString());
        assertThat(call(HttpMethod.GET, "/events/" + second, owner, null).getBody().get("wishes").size()).isEqualTo(1);
    }

    @Test void recipientSelectionIsAtomicAllowsRemovalAndReaddingWithoutRevivingWishes() {
        UUID owner = UUID.randomUUID(), admin = UUID.randomUUID(), member = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, admin);
        join(group, owner, member);
        promote(group, owner, admin);
        UUID event = event(group, owner, owner, member), otherEvent = event(group, owner, member);
        UUID removedWish = wish(event, member), keptWish = wish(event, owner);
        wish(otherEvent, member);
        call(HttpMethod.PUT, "/wishes/" + removedWish + "/reservation", owner, null);
        call(HttpMethod.PUT, "/wishes/" + keptWish + "/reservation", member, null);
        String path = "/events/" + event + "/recipients";
        assertThat(call(HttpMethod.PUT, path, member, Map.of("recipientIds", List.of())).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.PUT, path, UUID.randomUUID(), Map.of("recipientIds", List.of())).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PUT, path, admin, Map.of("recipientIds", List.of(UUID.randomUUID()))).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/events/" + event, owner, null).getBody().get("wishes").size()).isEqualTo(2);
        var response = call(HttpMethod.PUT, path, admin, Map.of("recipientIds", List.of(owner, admin)));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("recipientIds").size()).isEqualTo(2);
        assertThat(response.getBody().get("wishes").size()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from gift_reservation where wish_id=?", Integer.class, removedWish)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from gift_reservation where wish_id=?", Integer.class, keptWish)).isEqualTo(1);
        assertThat(call(HttpMethod.GET, "/events/" + otherEvent, member, null).getBody().get("wishes").size()).isEqualTo(1);
        assertThat(call(HttpMethod.GET, "/groups/" + group, member, null).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(call(HttpMethod.POST, "/events/" + event + "/wishes", member, Map.of("title", "x", "url", "https://example.com")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.POST, path, admin, Map.of("recipientIds", List.of(member))).getBody().get("wishes").size()).isEqualTo(1);
        for (int retry = 0; retry < 2; retry++)
            assertThat(call(HttpMethod.DELETE, path + "/" + member, admin, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.PUT, path, admin, Map.of("recipientIds", List.of())).getBody().get("recipientIds").size()).isZero();
    }

    @Test void leavingGroupRemovesEventRecipientsAndRejoiningAddsThemBack() {
        UUID owner = UUID.randomUUID(), member = UUID.randomUUID();
        UUID group = group(owner), event = event(group, owner, owner);
        join(group, owner, member);
        wish(event, member);
        assertThat(call(HttpMethod.DELETE, "/groups/" + group + "/members/" + member, member, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.GET, "/events/" + event, owner, null).getBody().get("recipientIds").toString()).doesNotContain(member.toString());
        join(group, owner, member);
        assertThat(call(HttpMethod.GET, "/events/" + event, owner, null).getBody().get("recipientIds").toString()).contains(member.toString());
        assertThat(call(HttpMethod.GET, "/events/" + event, owner, null).getBody().get("wishes").size()).isZero();
    }

    @Test void fullEventRollsBackJoiningAndInviteUsage() {
        UUID owner = UUID.randomUUID(), newcomer = UUID.randomUUID();
        UUID group = group(owner), first = event(group, owner, owner), full = event(group, owner, owner);
        for (int i = 0; i < 199; i++) {
            UUID user = UUID.randomUUID();
            jdbc.update("insert into group_member(id,group_id,user_id,role) values(?,?,?,'MEMBER')", UUID.randomUUID(), group, user);
            jdbc.update("insert into event_recipient(id,event_id,user_id) values(?,?,?)", UUID.randomUUID(), full, user);
        }
        String invite = invite(group, owner, 1);
        assertThat(call(HttpMethod.POST, "/invites/" + invite + "/accept", newcomer, null).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(jdbc.queryForObject("select count(*) from group_member where group_id=? and user_id=?", Integer.class, group, newcomer)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from event_recipient where event_id=? and user_id=?", Integer.class, first, newcomer)).isZero();
        assertThat(jdbc.queryForObject("select sum(uses) from group_invite where group_id=?", Integer.class, group)).isZero();
        assertThat(call(HttpMethod.DELETE, "/events/" + full + "/recipients/" + owner, owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.POST, "/invites/" + invite + "/accept", newcomer, null).getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
