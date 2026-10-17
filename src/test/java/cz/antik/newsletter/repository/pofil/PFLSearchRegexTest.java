package cz.antik.newsletter.repository.pofil;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class PFLSearchRegexTest {

    private static boolean matches(String query, String title) {
        return Pattern.compile(PFLSearchRegex.build(query), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
            .matcher(title).find();
    }

    @Test
    void withoutDiacritics_matchesDiacritics() {
        assertThat(matches("zelezny brod", "Železný Brod")).isTrue();
        assertThat(matches("hradec kralove", "Hradec Králové - náměstí")).isTrue();
        assertThat(matches("cesky krumlov", "Český Krumlov")).isTrue();
    }

    @Test
    void withDiacritics_matchesPlain() {
        assertThat(matches("Železný", "Zelezny Brod")).isTrue();
        assertThat(matches("Praha", "PRAHA - Hradčany")).isTrue();
    }

    @Test
    void partialAndNegative() {
        assertThat(matches("Prah", "Praha")).isTrue();
        assertThat(matches("Brno", "Praha")).isFalse();
    }

    @Test
    void specialCharsAreLiteral() {
        assertThat(matches(".*", "Praha")).isFalse();
        assertThat(matches("100%", "Gear 100% Lube")).isTrue();
        assertThat(matches("(", "Praha (Prag)")).isTrue();
        assertThat(matches("<script>", "Praha")).isFalse();
    }
}
