package cz.antik.newsletter.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class PFLClockConfig {

    /**
     * Application clock anchored to Europe/Prague.
     * Injecting {@link Clock} instead of calling {@link java.time.ZonedDateTime#now()} directly
     * lets tests supply a fixed clock to verify year-boundary behaviour.
     */
    @Bean
    public Clock pflClock() {
        return Clock.system(ZoneId.of("Europe/Prague"));
    }
}
