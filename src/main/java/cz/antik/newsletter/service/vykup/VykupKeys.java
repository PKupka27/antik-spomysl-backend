package cz.antik.newsletter.service.vykup;

import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import cz.antik.newsletter.model.vykup.dao.SignatureType;

/**
 * S3 klíče privátního archivu výkupů. Klíče generuje vždy server; klient je jen vrací při confirm.
 * <ul>
 *   <li>Fotka položky: {@code {docNumber}_{itemCode}_{n}.jpg}, např. {@code P27001_66574_1.jpg}
 *   <li>Podpis: {@code {docNumber}_signature_seller.png} / {@code {docNumber}_signature_cash.png}
 * </ul>
 */
public final class VykupKeys {

    public static final String JPEG = "image/jpeg";
    public static final String PNG = "image/png";

    public static final Pattern PHOTO_KEY = Pattern.compile("^P\\d{5}_\\d{5}_\\d+\\.jpg$");
    public static final Pattern SIGNATURE_KEY = Pattern.compile("^P\\d{5}_signature_(seller|cash)\\.png$");
    private static final Pattern DOC_NUMBER = Pattern.compile("^P\\d{5}$");
    private static final Pattern ITEM_CODE = Pattern.compile("^\\d{5}$");

    private VykupKeys() {}

    public static String photoKey(String docNumber, String itemCode, int n) {
        requireFormat(docNumber, itemCode);
        if (n < 1) {
            throw new IllegalArgumentException("Pořadí fotky musí být ≥ 1: " + n);
        }
        return docNumber + "_" + itemCode + "_" + n + ".jpg";
    }

    public static String signatureKey(String docNumber, SignatureType type) {
        if (docNumber == null || !DOC_NUMBER.matcher(docNumber).matches()) {
            throw new IllegalArgumentException("Neplatné číslo příjemky: " + docNumber);
        }
        if (type == null) {
            throw new VykupValidationException("Chybí typ podpisu");
        }
        return docNumber + "_signature_" + suffix(type) + ".png";
    }

    /**
     * Vrátí pořadí n, pokud klíč je fotka dané příjemky a položky; jinak prázdné.
     */
    public static OptionalInt photoOrderFor(String key, String docNumber, String itemCode) {
        if (key == null || docNumber == null || itemCode == null) {
            return OptionalInt.empty();
        }
        Pattern own = Pattern.compile("^" + Pattern.quote(docNumber) + "_" + Pattern.quote(itemCode) + "_(\\d{1,6})\\.jpg$");
        Matcher m = own.matcher(key);
        if (!m.matches()) {
            return OptionalInt.empty();
        }
        int n = Integer.parseInt(m.group(1));
        return n >= 1 ? OptionalInt.of(n) : OptionalInt.empty();
    }

    public static boolean isSignatureKeyFor(String key, String docNumber, SignatureType type) {
        return key != null && type != null && key.equals(signatureKey(docNumber, type));
    }

    public static boolean isPhotoKey(String key) {
        return key != null && PHOTO_KEY.matcher(key).matches();
    }

    /** Klíč odpovídá vzoru výkupu (fotka nebo podpis). */
    public static boolean isArchiveKey(String key) {
        return key != null && (PHOTO_KEY.matcher(key).matches() || SIGNATURE_KEY.matcher(key).matches());
    }

    private static String suffix(SignatureType type) {
        return switch (type) {
            case SELLER -> "seller";
            case CASH_RECEIPT -> "cash";
        };
    }

    private static void requireFormat(String docNumber, String itemCode) {
        if (docNumber == null || !DOC_NUMBER.matcher(docNumber).matches()) {
            throw new IllegalArgumentException("Neplatné číslo příjemky: " + docNumber);
        }
        if (itemCode == null || !ITEM_CODE.matcher(itemCode).matches()) {
            throw new IllegalArgumentException("Neplatný kód položky: " + itemCode);
        }
    }
}
