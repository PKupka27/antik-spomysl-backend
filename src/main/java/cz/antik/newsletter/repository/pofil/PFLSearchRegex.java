package cz.antik.newsletter.repository.pofil;

import java.text.Normalizer;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Builds a diacritics-insensitive regex for MongoDB: "zelezny brod" also matches "Železný Brod",
 * and "Železný" also matches "Zelezny". Use with the "i" option (case-insensitive).
 */
public final class PFLSearchRegex {

    private static final Map<Character, String> VARIANTS = Map.ofEntries(
        Map.entry('a', "aáäą"), Map.entry('c', "cčć"), Map.entry('d', "dď"),
        Map.entry('e', "eéěëę"), Map.entry('i', "ií"), Map.entry('l', "lĺľł"),
        Map.entry('n', "nňń"), Map.entry('o', "oóöôő"), Map.entry('r', "rřŕ"),
        Map.entry('s', "sšś"), Map.entry('t', "tť"), Map.entry('u', "uúůüű"),
        Map.entry('y', "yý"), Map.entry('z', "zžźż")
    );

    private PFLSearchRegex() {}

    /** Lowercase and strip combining diacritical marks. */
    public static String fold(String s) {
        String n = Normalizer.normalize(s.toLowerCase(java.util.Locale.ROOT), Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}", "").replace('ł', 'l');
    }

    /** Regex fragment (no anchors) that matches the query regardless of diacritics; other chars are quoted. */
    public static String build(String query) {
        String folded = fold(query.trim());
        StringBuilder sb = new StringBuilder();
        for (char ch : folded.toCharArray()) {
            String v = VARIANTS.get(ch);
            if (v != null) {
                sb.append('[').append(v).append(v.toUpperCase(java.util.Locale.ROOT)).append(']');
            } else if (Character.isWhitespace(ch)) {
                sb.append("\\s+");
            } else {
                sb.append(Pattern.quote(String.valueOf(ch)));
            }
        }
        return sb.toString();
    }
}
