package cz.antik.newsletter.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AppPofilMailPropertiesTest {

    @Test
    void blankRedirect_isDisabled() {
        assertThat(new AppPofilMailProperties(true, null, "pofil.cz", null, null, "", 7).redirectAllTo()).isNull();
        assertThat(new AppPofilMailProperties(true, null, "pofil.cz", null, null, "  ", 7).redirectAllTo()).isNull();
    }

    @Test
    void setRedirect_isKept() {
        assertThat(new AppPofilMailProperties(true, null, "pofil.cz", null, null, "test@example.com", 7).redirectAllTo())
            .isEqualTo("test@example.com");
    }

    @Test
    void applicationYml_hasNoDefaultRedirectAddress() throws Exception {
        String yml = new String(getClass().getResourceAsStream("/application.yml").readAllBytes());
        assertThat(yml).contains("redirect-all-to: ${POFIL_MAIL_REDIRECT_ALL_TO:}");
    }
}
