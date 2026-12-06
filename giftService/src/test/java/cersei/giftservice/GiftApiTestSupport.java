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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"jwt.secret=gift-integration-test-secret-32-bytes-minimum",
                "metrics.username=test", "metrics.password=test", "management.server.port=0"})
abstract class GiftApiTestSupport {
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
    static { postgres.start(); }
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

}
