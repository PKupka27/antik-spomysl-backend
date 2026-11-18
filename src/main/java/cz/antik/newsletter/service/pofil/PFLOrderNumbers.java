package cz.antik.newsletter.service.pofil;

/**
 * Formats Pofil order numbers.
 *
 * <p>Format rules:
 * <ul>
 *   <li>year &lt; newFormatFromYear → {@code YYYYNNNNN} (4-digit year + 5-digit seq), e.g. {@code 202600038}
 *   <li>year &ge; newFormatFromYear → {@code PYYNNNNN…} (1 prefix digit + 2-digit year + at least 5-digit seq),
 *       e.g. {@code 92700001} — total length ≤ 10 digits; throws if seq would exceed that limit.
 * </ul>
 *
 * <p>The new format starts with the prefix digit (1–9, ≠ 2), so it never collides with:
 * <ul>
 *   <li>Shoptet orders (always start with {@code 20})
 *   <li>Legacy orders (always start with {@code 0000})
 *   <li>Old Pofil orders (start with {@code 2026})
 * </ul>
 */
public final class PFLOrderNumbers {

    private PFLOrderNumbers() {}

    /**
     * Formats an order number.
     *
     * @param year               calendar year (from Europe/Prague clock)
     * @param seq                sequential counter value within the year (1-based)
     * @param prefixDigit        prefix digit for the new format (1–9, ≠ 2)
     * @param newFormatFromYear  first year that uses the new format
     * @return formatted order number, all digits, length ≤ 10
     * @throws IllegalArgumentException if the resulting number would exceed 10 digits
     */
    public static String format(int year, long seq, int prefixDigit, int newFormatFromYear) {
        if (year < newFormatFromYear) {
            // Old format: YYYYNNNNN (always 9 chars for year 2026 + seq ≤ 99999)
            return String.format("%d%05d", year, seq);
        }
        // New format: P + YY + NNNNN… (min 8 chars, max 10)
        int yy = year % 100;
        String result = String.valueOf(prefixDigit)
            + String.format("%02d", yy)
            + String.format("%05d", seq);
        if (result.length() > 10) {
            throw new IllegalArgumentException(
                "Order number exceeds 10 digits: year=" + year + " seq=" + seq
                + " prefix=" + prefixDigit + " → '" + result + "'");
        }
        return result;
    }
}
