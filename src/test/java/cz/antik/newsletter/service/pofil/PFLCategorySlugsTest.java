package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PFLCategorySlugsTest {

    @Test
    void slugify_removesDiacriticsAndPunctuation() {
        assertThat(PFLCategorySlugs.slugify("Litoměřice okolí")).isEqualTo("litomerice-okoli");
        assertThat(PFLCategorySlugs.slugify("2- Ostatní")).isEqualTo("2-ostatni");
        assertThat(PFLCategorySlugs.slugify("Řeky / Jezera")).isEqualTo("reky-jezera");
    }

    @Test
    void slugify_blank_fallsBackToKategorie() {
        assertThat(PFLCategorySlugs.slugify("   ")).isEqualTo("kategorie");
        assertThat(PFLCategorySlugs.slugify("–/–")).isEqualTo("kategorie");
        assertThat(PFLCategorySlugs.slugify(null)).isEqualTo("kategorie");
    }

    @Test
    void slugify_long_isCutTo80WithoutTrailingDash() {
        String text = "ab ".repeat(70); // 210 znaků
        String slug = PFLCategorySlugs.slugify(text);
        assertThat(slug.length()).isLessThanOrEqualTo(80);
        assertThat(slug).doesNotEndWith("-").doesNotStartWith("-");
        assertThat(PFLCategorySlugs.isValidSlug(slug)).isTrue();
    }

    @Test
    void isValidSlug() {
        assertThat(PFLCategorySlugs.isValidSlug("abc-1")).isTrue();
        assertThat(PFLCategorySlugs.isValidSlug("pohlednice")).isTrue();
        assertThat(PFLCategorySlugs.isValidSlug("Abc")).isFalse();
        assertThat(PFLCategorySlugs.isValidSlug("a--b")).isFalse();
        assertThat(PFLCategorySlugs.isValidSlug("-a")).isFalse();
        assertThat(PFLCategorySlugs.isValidSlug("a-")).isFalse();
        assertThat(PFLCategorySlugs.isValidSlug("")).isFalse();
        assertThat(PFLCategorySlugs.isValidSlug(null)).isFalse();
        assertThat(PFLCategorySlugs.isValidSlug("a".repeat(101))).isFalse();
    }
}
