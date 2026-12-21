package cz.antik.newsletter.service.pofil;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Slugy pofil kategorií. Legacy slugy v DB nevznikly tímto algoritmem a nejsou unikátní – web proto
 * používá kanonickou URL {@code /gallery/{id}-{slug}} a při neshodě slugu přesměruje podle ID.
 */
public final class PFLCategorySlugs {

    public static final int AUTO_MAX_LENGTH = 80;
    public static final int MAX_LENGTH = 100;
    public static final String FALLBACK = "kategorie";
    private static final Pattern VALID = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    private PFLCategorySlugs() {
    }

    /** NFD → bez diakritiky → malá písmena → [^a-z0-9]+ na „-“, bez okrajových pomlček, max 80 znaků. */
    public static String slugify(String text) {
        if (text == null) {
            return FALLBACK;
        }
        String s = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("^-+|-+$", "");
        if (s.length() > AUTO_MAX_LENGTH) {
            s = s.substring(0, AUTO_MAX_LENGTH).replaceAll("-+$", "");
        }
        return s.isEmpty() ? FALLBACK : s;
    }

    /** Ručně zadaný slug: {@code ^[a-z0-9]+(-[a-z0-9]+)*$}, nejvýše 100 znaků. */
    public static boolean isValidSlug(String slug) {
        return slug != null && slug.length() <= MAX_LENGTH && VALID.matcher(slug).matches();
    }
}
