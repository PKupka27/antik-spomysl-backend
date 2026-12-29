package cz.antik.newsletter.service.vykup;

/**
 * Formátování čísel výkupu.
 * <ul>
 *   <li>Číslo příjemky: {@code "P" + 2místný rok + 3místné pořadí}, např. {@code P27001}; pořadí 1–999 v roce.
 *   <li>Kód položky: {@code String.format("%05d", itemId)}, např. {@code 66574}; itemId 1–99999.
 * </ul>
 */
public final class VykupNumbers {

    public static final int MAX_DOCUMENT_SEQ = 999;
    public static final long MAX_ITEM_ID = 99_999;

    private VykupNumbers() {}

    public static String documentNumber(int year, long seq) {
        if (seq > MAX_DOCUMENT_SEQ) {
            throw new VykupValidationException(
                "Číselná řada příjemek pro rok " + year + " je vyčerpaná (max. " + MAX_DOCUMENT_SEQ + ")");
        }
        if (seq < 1) {
            throw new IllegalArgumentException("Pořadí příjemky musí být ≥ 1: " + seq);
        }
        return String.format("P%02d%03d", Math.floorMod(year, 100), seq);
    }

    public static String itemCode(long itemId) {
        if (itemId > MAX_ITEM_ID) {
            throw new VykupValidationException(
                "Číselná řada ID položek je vyčerpaná (max. " + MAX_ITEM_ID + ")");
        }
        if (itemId < 1) {
            throw new IllegalArgumentException("ID položky musí být ≥ 1: " + itemId);
        }
        return String.format("%05d", itemId);
    }
}
