package cz.antik.newsletter.configuration;

import com.mongodb.MongoClientSettings;
import com.mongodb.connection.ServerMonitoringMode;
import org.springframework.boot.mongodb.autoconfigure.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
}
