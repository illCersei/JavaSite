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

    @Test void phasesOnlyMoveForwardAndArchivedEventCannotReopen() {
        UUID owner = UUID.randomUUID();
        UUID group = group(owner);
        var event = call(HttpMethod.POST, "/groups/" + group + "/events", owner,
                Map.of("title", "Праздник", "eventDate", "2027-01-01", "recipientIds", List.of(owner))).getBody();
        String path = "/events/" + event.get("id").asText() + "/status";
        assertThat(event.get("status").asText()).isEqualTo("DRAFT");
        assertThat(call(HttpMethod.PATCH, path, owner, Map.of("status", "GIFTING")).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        for (String phase : List.of("WISHES_OPEN", "GIFTING", "ARCHIVED")) {
            assertThat(call(HttpMethod.PATCH, path, owner, Map.of("status", phase)).getBody().get("status").asText()).isEqualTo(phase);
            assertThat(call(HttpMethod.PATCH, path, owner, Map.of("status", phase)).getStatusCode()).isEqualTo(HttpStatus.OK);
        }
        assertThat(call(HttpMethod.PATCH, path, owner, Map.of("status", "WISHES_OPEN")).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }
}
