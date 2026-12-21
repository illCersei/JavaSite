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

class ReservationApiTest extends GiftApiTestSupport {
    @Autowired JdbcTemplate jdbc;

    private UUID event(UUID group, UUID owner, String date) {
        var response = call(HttpMethod.POST, "/groups/" + group + "/events", owner,
                Map.of("title", "Праздник", "eventDate", date, "recipientIds", List.of(owner)));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(response.getBody().get("id").asText());
    }

    private UUID wish(UUID event, UUID owner) {
        var response = call(HttpMethod.POST, "/events/" + event + "/wishes", owner,
                Map.of("title", "Книга", "url", "https://example.com/book", "price", 1500, "currency", "RUB"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(response.getBody().get("id").asText());
    }

    private void reserve(UUID wish, UUID giver) {
        assertThat(call(HttpMethod.PUT, "/wishes/" + wish + "/reservation", giver, null).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
    }

    private JsonNode reservations(UUID user) {
        var response = call(HttpMethod.GET, "/reservations", user, null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().isArray()).isTrue();
        return response.getBody();
    }

    @Test void onlyCallersReservationsAreReturnedAcrossGroupsWithRecipientAndEventContext() {
        UUID owner = UUID.randomUUID(), secondOwner = UUID.randomUUID(), giver = UUID.randomUUID(), other = UUID.randomUUID();
        UUID group = group(owner), secondGroup = group(secondOwner);
        join(group, owner, giver);
        join(group, owner, other);
        join(secondGroup, secondOwner, giver);
        UUID laterEvent = event(group, owner, "2027-03-08"), earlierEvent = event(secondGroup, secondOwner, "2027-01-01");
        UUID laterWish = wish(laterEvent, owner), earlierWish = wish(earlierEvent, secondOwner), othersWish = wish(laterEvent, owner);
        reserve(laterWish, giver);
        reserve(earlierWish, giver);
        reserve(laterWish, giver);
        reserve(othersWish, other);
        assertThat(call(HttpMethod.GET, "/reservations", null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        JsonNode result = reservations(giver);
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.at("/0/wish/id").asText()).isEqualTo(earlierWish.toString());
        assertThat(result.at("/1/wish/id").asText()).isEqualTo(laterWish.toString());
        assertThat(result.at("/0/wish/recipientId").asText()).isEqualTo(secondOwner.toString());
        assertThat(result.at("/0/wish/reservationStatus").asText()).isEqualTo("RESERVED_BY_ME");
        assertThat(result.at("/0/wish/price").asInt()).isEqualTo(1500);
        assertThat(result.at("/0/event/id").asText()).isEqualTo(earlierEvent.toString());
        assertThat(result.at("/0/event/title").asText()).isEqualTo("Праздник");
        assertThat(result.at("/0/event/eventDate").asText()).isEqualTo("2027-01-01");
        assertThat(result.at("/0/group/id").asText()).isEqualTo(secondGroup.toString());
        assertThat(result.at("/0/group/name").asText()).isEqualTo("Друзья");
        assertThat(result.at("/0/reservedAt").asText()).isNotBlank();
        assertThat(result.toString()).doesNotContain(othersWish.toString(), "giverId");
        assertThat(reservations(other).size()).isEqualTo(1);
        assertThat(reservations(owner).isEmpty()).isTrue();
        assertThat(reservations(UUID.randomUUID()).isEmpty()).isTrue();
        assertThat(call(HttpMethod.GET, "/reservations?userId=" + other, giver, null).getBody()).isEqualTo(result);
    }

    @Test void cancellationEditsAndDeletionsImmediatelyRemoveBookingsFromTheList() {
        UUID owner = UUID.randomUUID(), giver = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, giver);
        UUID event = event(group, owner, "2027-01-01"), wish = wish(event, owner);
        reserve(wish, giver);
        assertThat(reservations(giver).size()).isEqualTo(1);
        assertThat(call(HttpMethod.DELETE, "/wishes/" + wish + "/reservation", giver, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(reservations(giver).isEmpty()).isTrue();
        reserve(wish, giver);
        var edited = call(HttpMethod.PUT, "/wishes/" + wish, owner, Map.of("title", "Другая книга", "url", "https://example.com/new"));
        assertThat(edited.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(edited.getBody().get("reservationStatus").asText()).isEqualTo("AVAILABLE");
        assertThat(reservations(giver).isEmpty()).isTrue();
        reserve(wish, giver);
        assertThat(call(HttpMethod.DELETE, "/wishes/" + wish, owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(reservations(giver).isEmpty()).isTrue();
        reserve(wish(event, owner), giver);
        assertThat(call(HttpMethod.DELETE, "/events/" + event + "/recipients/" + owner, owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(reservations(giver).isEmpty()).isTrue();
        UUID another = event(group, owner, "2027-02-01");
        reserve(wish(another, owner), giver);
        assertThat(call(HttpMethod.DELETE, "/events/" + another, owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(reservations(giver).isEmpty()).isTrue();
        UUID last = event(group, owner, "2027-03-01");
        reserve(wish(last, owner), giver);
        assertThat(call(HttpMethod.DELETE, "/groups/" + group, owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(reservations(giver).isEmpty()).isTrue();
    }

    @Test void noAccessToFormerGroupsEvenIfAStaleReservationExists() {
        UUID owner = UUID.randomUUID(), giver = UUID.randomUUID();
        UUID group = group(owner);
        join(group, owner, giver);
        UUID event = event(group, owner, "2027-01-01"), wish = wish(event, owner);
        reserve(wish, giver);
        assertThat(reservations(giver).size()).isEqualTo(1);
        // Simulate inconsistent legacy data without invoking the normal cleanup.
        jdbc.update("delete from group_member where group_id=? and user_id=?", group, giver);
        assertThat(jdbc.queryForObject("select count(*) from gift_reservation where wish_id=?", Integer.class, wish)).isEqualTo(1);
        assertThat(reservations(giver).isEmpty()).isTrue();
        assertThat(call(HttpMethod.GET, "/events/" + event, giver, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test void leavingGroupRemovesOnlyBookingsInThatGroup() {
        UUID owner = UUID.randomUUID(), giver = UUID.randomUUID();
        UUID first = group(owner), second = group(owner);
        join(first, owner, giver);
        join(second, owner, giver);
        UUID firstWish = wish(event(first, owner, "2027-01-01"), owner);
        UUID secondWish = wish(event(second, owner, "2027-02-01"), owner);
        reserve(firstWish, giver);
        reserve(secondWish, giver);
        assertThat(call(HttpMethod.DELETE, "/groups/" + first + "/members/" + giver, giver, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        JsonNode remaining = reservations(giver);
        assertThat(remaining.size()).isEqualTo(1);
        assertThat(remaining.at("/0/wish/id").asText()).isEqualTo(secondWish.toString());
    }
}
