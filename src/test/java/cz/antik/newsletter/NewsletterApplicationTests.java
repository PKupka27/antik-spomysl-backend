package cz.antik.newsletter;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class NewsletterApplicationTests {

    @Test
    @Disabled("Requires live MongoDB — not available in CI")
    void contextLoads() {
    }

}
