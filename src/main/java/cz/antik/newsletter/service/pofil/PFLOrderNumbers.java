package cz.antik.newsletter.service.pofil;

/**
 * Formats Pofil order numbers.
 *
 * <p>Format rules:
 * <ul>
 *   <li>year &lt; newFormatFromYear → {@code YYYYNNNNN} (4-digit year + 5-digit seq), e.g. {@code 202600038}
 *   <li>year &ge; newFormatFromYear → {@code 1027NNNNN} (rok − 1000 + pořadí),
 *       e.g. 2027 → {@code 102700001}, 2028 → {@code 102812345} — total length ≤ 10 digits;
 *       throws if seq would exceed that limit.
 * </ul>
 *
 * <p>The new format starts with {@code 10}, so it never collides with:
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
     * @param newFormatFromYear  first year that uses the new format
     * @return formatted order number, all digits, length ≤ 10
     * @throws IllegalArgumentException if the resulting number would exceed 10 digits
     * @throws IllegalStateException    if the new-format result would start with "20" or "0"
     *                                  (collision guard — should never happen for years ≥ 2027)
     */
    public static String format(int year, long seq, int newFormatFromYear) {
        if (year < newFormatFromYear) {
            // Old format: YYYYNNNNN (always 9 chars for year 2026 + seq ≤ 99999)
            return String.format("%d%05d", year, seq);
        }
        // New format: (year − 1000) + at least 5-digit seq, e.g. 2027 → "1027" + "00001" = "102700001"
        String result = String.format("%d%05d", year - 1000, seq);
        if (result.length() > 10) {
            throw new IllegalArgumentException(
                "Order number exceeds 10 digits: year=" + year + " seq=" + seq
                + " → '" + result + "'");
        }
        if (result.startsWith("20") || result.startsWith("0")) {
            throw new IllegalStateException(
                "Order number collision guard: result starts with '20' or '0': '" + result + "'");
        }
        return result;
    }
}
