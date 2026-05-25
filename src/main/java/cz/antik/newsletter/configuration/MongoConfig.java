package cz.antik.newsletter.configuration;

import com.mongodb.client.MongoClient;
import com.mongodb.connection.ServerMonitoringMode;
import org.bson.Document;
import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.mongodb.autoconfigure.MongoClientSettingsBuilderCustomizer;
import org.springframework.boot.mongodb.autoconfigure.MongoProperties;
import org.springframework.boot.mongodb.health.MongoHealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class MongoConfig {

    /**
     * MongoDB Java driver 5.6+ defaults to STREAM monitoring mode, which sends
     * { hello: 1, $db: "local" } commands requiring access to the internal "local"
     * database. Atlas users don't have that permission by default, causing an
     * Unauthorized (AtlasError 8000) exception at runtime.
     *
     * Switching to POLL mode uses periodic hello polling against the normal
     * authenticated database, matching the behaviour of driver 5.0.x.
     */
    @Bean
    MongoClientSettingsBuilderCustomizer mongoMonitoringMode() {
        return builder -> builder.applyToServerSettings(
                s -> s.serverMonitoringMode(ServerMonitoringMode.POLL)
        );
    }

    /**
     * Replace the default MongoHealthIndicator which calls listDatabaseNames() and
     * then runs { hello: 1 } on EVERY database including "local", "admin", "config".
     * Atlas users without clusterMonitor role cannot access "local", causing AtlasError 8000.
     *
     * This implementation only checks the configured application database.
     */
    @Bean
    @Primary
    MongoHealthIndicator mongoHealthIndicator(MongoClient mongoClient, MongoProperties mongoProperties) {
        String database = mongoProperties.getDatabase();
        return new MongoHealthIndicator(mongoClient) {
            @Override
            protected void doHealthCheck(Health.Builder builder) {
                Document result = mongoClient.getDatabase(database)
                        .runCommand(Document.parse("{ hello: 1 }"));
                builder.up().withDetail("maxWireVersion", result.getInteger("maxWireVersion"));
            }
        };
    }
}
