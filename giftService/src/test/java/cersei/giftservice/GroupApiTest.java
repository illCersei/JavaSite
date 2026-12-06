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

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"jwt.secret=gift-integration-test-secret-32-bytes-minimum",
                "metrics.username=test", "metrics.password=test", "management.server.port=0"})
class GroupApiTest {
    @Container static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
    @DynamicPropertySource static void database(DynamicPropertyRegistry props) {
        props.add("spring.datasource.url", postgres::getJdbcUrl);
        props.add("spring.datasource.username", postgres::getUsername);
        props.add("spring.datasource.password", postgres::getPassword);
    }
    @Autowired TestRestTemplate http;
    @Autowired ObjectMapper json;
    @org.springframework.boot.test.web.server.LocalServerPort int port;

    ResponseEntity<JsonNode> call(HttpMethod method, String path, UUID user, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (user != null) headers.setBearerAuth(token(user.toString()));
        return http.exchange(java.net.URI.create("http://localhost:" + port + "/api/v1/gifts" + path), method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    String token(String uuid) {
        try {
            Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
            String header = encoder.encodeToString("{\"alg\":\"HS256\"}".getBytes(StandardCharsets.UTF_8));
            String payload = encoder.encodeToString(json.writeValueAsBytes(Map.of("uuid", uuid, "sub", "test",
                    "role", "USER", "exp", Instant.now().plusSeconds(600).getEpochSecond())));
            String unsigned = header + "." + payload;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec("gift-integration-test-secret-32-bytes-minimum".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return unsigned + "." + encoder.encodeToString(mac.doFinal(unsigned.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException(ex); }
    }

    UUID group(UUID owner) {
        var result = call(HttpMethod.POST, "/groups", owner, Map.of("name", "Друзья"));
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(result.getBody().get("id").asText());
    }

    String invite(UUID group, UUID owner, int maxUses) {
        var result = call(HttpMethod.POST, "/groups/" + group + "/invites", owner, Map.of("validHours", 24, "maxUses", maxUses));
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return result.getBody().get("token").asText();
    }

    void join(UUID group, UUID owner, UUID member) {
        assertThat(call(HttpMethod.POST, "/invites/" + invite(group, owner, 1) + "/accept", member, null).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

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
}
