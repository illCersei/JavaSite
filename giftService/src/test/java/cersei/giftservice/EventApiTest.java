package cersei.giftservice;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;

class EventApiTest extends GiftApiTestSupport {
    @Test void onlyAdminsCreateEventsAndRecipientsMustBelongToGroup() {
        UUID owner = UUID.randomUUID(), member = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, member);
        String path = "/groups/" + group + "/events";
        Map<String, Object> body = Map.of("title", "Новый год", "eventDate", "2027-01-01", "recipientIds", List.of(owner));
        assertThat(call(HttpMethod.POST, path, member, body).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.POST, path, owner, Map.of("title", "День рождения", "eventDate", "2027-01-01", "recipientIds", List.of(UUID.randomUUID()))).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.POST, path, owner, body).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(call(HttpMethod.GET, path, UUID.randomUUID(), null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, path, member, null).getBody().size()).isEqualTo(1);
    }

    @Test void recipientsCanBeAddedAtAnyTimeAndRetriesAreIdempotent() {
        UUID owner = UUID.randomUUID(), member = UUID.randomUUID(), later = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, member);
        var event = call(HttpMethod.POST, "/groups/" + group + "/events", owner,
                Map.of("title", "Праздник", "eventDate", "2027-01-01", "recipientIds", List.of(owner))).getBody();
        assertThat(event.has("status")).isFalse();
        String path = "/events/" + event.get("id").asText() + "/recipients";
        assertThat(call(HttpMethod.POST, path, member, Map.of("recipientIds", List.of(member))).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.POST, path, owner, Map.of("recipientIds", List.of(UUID.randomUUID()))).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        for (int retry = 0; retry < 2; retry++) {
            var response = call(HttpMethod.POST, path, owner, Map.of("recipientIds", List.of(owner, member)));
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().get("recipientIds").size()).isEqualTo(2);
        }
        join(group, owner, later);
        assertThat(call(HttpMethod.POST, path, owner, Map.of("recipientIds", List.of(later))).getBody().get("recipientIds").size()).isEqualTo(3);
        assertThat(call(HttpMethod.POST, "/events/" + event.get("id").asText() + "/wishes", later,
                Map.of("title", "Книга", "url", "https://example.com/book")).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @org.springframework.beans.factory.annotation.Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test void oldEventPhasesDoNotRestrictExistingEvents() {
        UUID owner = UUID.randomUUID();
        UUID group = group(owner);
        var event = call(HttpMethod.POST, "/groups/" + group + "/events", owner,
                Map.of("title", "Старое событие", "eventDate", "2027-01-01", "recipientIds", List.of(owner))).getBody();
        UUID eventId = UUID.fromString(event.get("id").asText());
        jdbc.update("update gift_event set status='ARCHIVED' where id=?", eventId);
        assertThat(call(HttpMethod.GET, "/events/" + eventId, owner, null).getBody().get("event").has("status")).isFalse();
        assertThat(call(HttpMethod.POST, "/events/" + eventId + "/wishes", owner,
                Map.of("title", "Книга", "url", "https://example.com/book")).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }
}
