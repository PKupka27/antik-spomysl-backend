package cz.antik.newsletter;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integration tests using a real MongoDB via Testcontainers.
 * Requires Docker to be running. Run with: mvn test -Dgroups=integration
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
@Tag("integration")
class NewsletterIntegrationTests {

    @Container
    @ServiceConnection
    static MongoDBContainer mongoDBContainer = new MongoDBContainer("mongo:7");

    @Test
    void contextLoadsWithRealMongoDB() {
    }

}
