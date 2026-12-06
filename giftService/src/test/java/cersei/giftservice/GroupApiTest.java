package cersei.giftservice;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class GroupApiTest extends GiftApiTestSupport {
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test void groupsArePrivateAndRequireAuthentication() {
        UUID owner = UUID.randomUUID();
        UUID id = group(owner);
        assertThat(call(HttpMethod.GET, "/groups", null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(call(HttpMethod.GET, "/groups/" + id, UUID.randomUUID(), null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/groups/" + id, owner, null).getBody().get("name").asText()).isEqualTo("Друзья");
        assertThat(call(HttpMethod.POST, "/groups", owner, Map.of("name", "  ")).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test void invitationIsLimitedAndAcceptanceIsIdempotent() {
        UUID owner = UUID.randomUUID(), member = UUID.randomUUID();
        UUID id = group(owner);
        String path = "/invites/" + invite(id, owner, 1) + "/accept";
        assertThat(call(HttpMethod.POST, path, member, null).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(call(HttpMethod.POST, path, member, null).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(call(HttpMethod.POST, path, UUID.randomUUID(), null).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(call(HttpMethod.POST, "/groups/" + id + "/invites", member, Map.of("validHours", 24, "maxUses", 1)).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test void onlyOwnerMayPromoteAndTransferOwnership() {
        UUID owner = UUID.randomUUID(), member = UUID.randomUUID();
        UUID id = group(owner);
        join(id, owner, member);
        String role = "/groups/" + id + "/members/" + member + "/role";
        assertThat(call(HttpMethod.PATCH, role, owner, Map.of("role", "OWNER")).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(call(HttpMethod.POST, "/groups/" + id + "/owner", owner, Map.of("userId", member)).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.PATCH, role, owner, Map.of("role", "MEMBER")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test void expiredAndRevokedInvitesCannotBeUsed() {
        UUID owner = UUID.randomUUID();
        UUID id = group(owner);
        String expired = invite(id, owner, 1);
        jdbc.update("update group_invite set expires_at=now()-interval '1 hour' where group_id=?", id);
        assertThat(call(HttpMethod.POST, "/invites/" + expired + "/accept", UUID.randomUUID(), null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        var result = call(HttpMethod.POST, "/groups/" + id + "/invites", owner, Map.of("validHours", 24, "maxUses", 1)).getBody();
        assertThat(call(HttpMethod.DELETE, "/groups/" + id + "/invites/" + result.get("id").asText(), owner, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.POST, "/invites/" + result.get("token").asText() + "/accept", UUID.randomUUID(), null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test void memberRemovalRespectsRolesAndOwnerMustTransferFirst() {
        UUID owner = UUID.randomUUID(), member = UUID.randomUUID(), admin = UUID.randomUUID();
        UUID id = group(owner);
        join(id, owner, member);
        join(id, owner, admin);
        assertThat(call(HttpMethod.PATCH, "/groups/" + id + "/members/" + admin + "/role", owner, Map.of("role", "ADMIN")).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.DELETE, "/groups/" + id + "/members/" + admin, member, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.DELETE, "/groups/" + id + "/members/" + owner, owner, null).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(call(HttpMethod.DELETE, "/groups/" + id + "/members/" + member, admin, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.GET, "/groups/" + id, member, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
