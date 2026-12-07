package cersei.giftservice;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "GIFTS_POSTMAN_TESTS", matches = "true")
class PostmanApiTest extends GiftApiTestSupport {
    @TempDir Path temp;

    @Test void savedCollectionRunsAgainstRealService() throws Exception {
        UUID owner = UUID.randomUUID(), giver = UUID.randomUUID();
        Path environment = temp.resolve("smoke.environment.yaml");
        Files.writeString(environment, json.writeValueAsString(Map.of("name", "Ephemeral Gifts Test", "values", List.of(
                Map.of("key", "baseUrl", "value", "http://localhost:" + port + "/api/v1/gifts"),
                Map.of("key", "ownerId", "value", owner.toString()),
                Map.of("key", "giverId", "value", giver.toString()),
                Map.of("key", "ownerToken", "value", token(owner.toString())),
                Map.of("key", "giverToken", "value", token(giver.toString()))))));
        Path repository = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        if (!Files.isDirectory(repository.resolve("postman"))) repository = repository.getParent();
        Path output = Path.of("target", "postman-reports").toAbsolutePath();
        Files.createDirectories(output);
        Path log = output.resolve("smoke.log");
        Process process = new ProcessBuilder("postman", "collection", "run", "postman/collections/Gifts Smoke",
                "-e", environment.toString(), "--no-report-events", "--bail")
                .directory(repository.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertThat(process.waitFor(60, TimeUnit.SECONDS)).as("Postman completes within 60 seconds").isTrue();
            assertThat(process.exitValue()).withFailMessage(Files.readString(log)).isZero();
        } finally { if (process.isAlive()) process.destroyForcibly(); }
    }
}
