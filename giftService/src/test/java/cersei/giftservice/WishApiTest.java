package cersei.giftservice;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.assertThat;

class WishApiTest extends GiftApiTestSupport {
    private UUID event(UUID group, UUID owner, UUID recipient) {
        var result = call(HttpMethod.POST, "/groups/" + group + "/events", owner,
                Map.of("title", "День рождения", "eventDate", "2027-01-01", "recipientIds", List.of(recipient)));
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(result.getBody().get("id").asText());
    }

    private JsonNode detail(UUID event, UUID user) {
        var result = call(HttpMethod.GET, "/events/" + event, user, null);
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        return result.getBody();
    }

    private UUID wish(UUID event, UUID user) {
        var result = call(HttpMethod.POST, "/events/" + event + "/wishes", user,
                Map.of("title", "Книга", "url", "https://example.com/book", "price", 1500, "currency", "RUB"));
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody().get("reservationStatus").asText()).isEqualTo("AVAILABLE");
        return UUID.fromString(result.getBody().get("id").asText());
    }

    @Test void recipientSeesReservationStatusWithoutGiverIdentityAndRepeatBookingIsSafe() {
        UUID owner = UUID.randomUUID(), giver = UUID.randomUUID(), observer = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, giver);
        join(group, owner, observer);
        UUID event = event(group, owner, owner);
        UUID wish = wish(event, owner);
        JsonNode before = detail(event, owner);
        String path = "/wishes/" + wish + "/reservation";
        assertThat(call(HttpMethod.DELETE, path, owner, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.PUT, path, giver, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.PUT, path, giver, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        JsonNode booked = before.deepCopy();
        ((com.fasterxml.jackson.databind.node.ObjectNode) booked.at("/wishes/0")).put("reservationStatus", "RESERVED");
        assertThat(detail(event, owner)).isEqualTo(booked);
        assertThat(detail(event, owner).toString()).doesNotContain(giver.toString(), "giverId");
        assertThat(call(HttpMethod.DELETE, path, owner, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(detail(event, giver).at("/wishes/0/reservationStatus").asText()).isEqualTo("RESERVED_BY_ME");
        assertThat(detail(event, observer).at("/wishes/0/reservationStatus").asText()).isEqualTo("RESERVED");
        assertThat(detail(event, observer).toString()).doesNotContain(giver.toString());
        assertThat(call(HttpMethod.DELETE, path, observer, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.DELETE, path, giver, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.DELETE, path, giver, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(detail(event, owner)).isEqualTo(before);
        assertThat(detail(event, observer).at("/wishes/0/reservationStatus").asText()).isEqualTo("AVAILABLE");
    }

    @Test void simultaneousGiversGetExactlyOneReservation() throws Exception {
        UUID owner = UUID.randomUUID(), first = UUID.randomUUID(), second = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, first);
        join(group, owner, second);
        UUID event = event(group, owner, owner);
        UUID wish = wish(event, owner);
        CountDownLatch ready = new CountDownLatch(2), start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var results = List.of(first, second).stream().map(user -> pool.submit(() -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out waiting for start");
                return call(HttpMethod.PUT, "/wishes/" + wish + "/reservation", user, null).getStatusCode().value();
            })).toList();
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(List.of(results.get(0).get(15, TimeUnit.SECONDS), results.get(1).get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(204, 409);
        } finally { pool.shutdownNow(); }
    }

    @Test void writesCheckMembershipAndRecipient() {
        UUID owner = UUID.randomUUID(), member = UUID.randomUUID(), stranger = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, member);
        UUID event = event(group, owner, owner);
        String wishes = "/events/" + event + "/wishes";
        assertThat(call(HttpMethod.POST, wishes, member, Map.of("title", "Книга", "url", "https://example.com/book")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        UUID wish = wish(event, owner);
        String path = "/wishes/" + wish;
        assertThat(call(HttpMethod.GET, "/events/" + event, stranger, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PUT, path, member, Map.of("title", "Другое", "url", "https://example.com/book")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.PUT, path, owner, Map.of("title", "Настолка", "url", "https://example.com/book")).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(call(HttpMethod.PUT, path + "/reservation", owner, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.PUT, path + "/reservation", stranger, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(detail(event, owner).at("/wishes/0").has("received")).isFalse();
        assertThat(detail(event, member).at("/wishes/0").has("received")).isFalse();
        assertThat(call(HttpMethod.POST, path + "/received", owner, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test void linkIsRequiredForCreateAndUpdate() {
        UUID owner = UUID.randomUUID();
        UUID group = group(owner), event = event(group, owner, owner);
        UUID wish = wish(event, owner);
        var missing = Map.<String, Object>of("title", "Книга");
        var nullLink = new java.util.HashMap<String, Object>(missing);
        nullLink.put("url", null);
        for (var body : List.of(missing, nullLink,
                Map.of("title", "Книга", "url", ""),
                Map.of("title", "Книга", "url", "   "),
                Map.of("title", "Книга", "url", "http://example.com/book"))) {
            assertThat(call(HttpMethod.POST, "/events/" + event + "/wishes", owner, body).getStatusCode())
                    .isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(call(HttpMethod.PUT, "/wishes/" + wish, owner, body).getStatusCode())
                    .isEqualTo(HttpStatus.BAD_REQUEST);
        }
        assertThat(detail(event, owner).get("wishes").size()).isEqualTo(1);
        assertThat(detail(event, owner).at("/wishes/0/url").asText()).isEqualTo("https://example.com/book");
    }

    @Test void wishInputIsValidatedAndOwnerCannotBeSpoofed() {
        UUID owner = UUID.randomUUID();
        UUID group = group(owner), event = event(group, owner, owner);
        String path = "/events/" + event + "/wishes";
        for (var body : List.of(Map.of("title", " ", "url", "https://example.com/book"), Map.of("title", "Книга", "url", "javascript:alert(1)"),
                Map.of("title", "Книга", "url", "https://example.com/book", "price", -1, "currency", "RUB"), Map.of("title", "Книга", "url", "https://example.com/book", "price", 100),
                Map.of("title", "Книга", "url", "https://example.com/book", "recipientId", UUID.randomUUID()))) {
            assertThat(call(HttpMethod.POST, path, owner, body).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
        UUID wish = wish(event, owner);
        assertThat(call(HttpMethod.DELETE, "/wishes/" + wish, owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(detail(event, owner).get("wishes").isEmpty()).isTrue();
    }

    @Test void leavingFreesActiveReservationsAndRevokesAccessAndOldInvites() {
        UUID owner = UUID.randomUUID(), giver = UUID.randomUUID(), replacement = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, giver);
        join(group, owner, replacement);
        String oldInvite = invite(group, owner, 10);
        UUID event = event(group, owner, owner);
        UUID wish = wish(event, owner);
        String path = "/wishes/" + wish + "/reservation";
        assertThat(call(HttpMethod.PUT, path, giver, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.DELETE, "/groups/" + group + "/members/" + giver, giver, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.GET, "/events/" + event, giver, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PUT, path, giver, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.POST, "/invites/" + oldInvite + "/accept", giver, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PUT, path, replacement, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test void removingRecipientRemovesWishesAndBookingsInAllEvents() {
        UUID owner = UUID.randomUUID(), recipient = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, recipient);
        UUID first = event(group, owner, recipient), second = event(group, owner, recipient);
        for (UUID id : List.of(first, second)) {
            UUID wish = wish(id, recipient);
            assertThat(call(HttpMethod.PUT, "/wishes/" + wish + "/reservation", owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }
        assertThat(call(HttpMethod.DELETE, "/groups/" + group + "/members/" + recipient, owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(detail(first, owner).get("wishes").isEmpty()).isTrue();
        assertThat(detail(second, owner).get("wishes").isEmpty()).isTrue();
    }

    @org.springframework.beans.factory.annotation.Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test void legacyReceivedFlagDoesNotRestrictExistingWishes() {
        UUID owner = UUID.randomUUID(), giver = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, giver);
        UUID event = event(group, owner, owner), wish = wish(event, owner);
        jdbc.update("update gift_wish set received=true where id=?", wish);
        assertThat(detail(event, owner).at("/wishes/0").has("received")).isFalse();
        assertThat(call(HttpMethod.PUT, "/wishes/" + wish + "/reservation", giver, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.PUT, "/wishes/" + wish, owner,
                Map.of("title", "Другая книга", "url", "https://example.com/new")).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(call(HttpMethod.DELETE, "/wishes/" + wish, owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test void editingReservedWishReleasesItAndReturnsAvailableStatus() {
        UUID owner = UUID.randomUUID(), giver = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, giver);
        UUID event = event(group, owner, owner);
        UUID wish = wish(event, owner);
        String path = "/wishes/" + wish;
        assertThat(call(HttpMethod.PUT, path + "/reservation", giver, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        var updated = call(HttpMethod.PUT, path, owner, Map.of("title", "Другая книга", "url", "https://example.com/new"));
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updated.getBody().get("reservationStatus").asText()).isEqualTo("AVAILABLE");
        assertThat(detail(event, giver).at("/wishes/0/reservationStatus").asText()).isEqualTo("AVAILABLE");
        // New wishes can be added while another gift is reserved.
        assertThat(call(HttpMethod.PUT, path + "/reservation", giver, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        wish(event, owner);
        assertThat(detail(event, owner).get("wishes").size()).isEqualTo(2);
        assertThat(call(HttpMethod.DELETE, path, owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(detail(event, giver).get("wishes").size()).isEqualTo(1);
    }
}
