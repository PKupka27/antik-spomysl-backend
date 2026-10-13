package cz.antik.newsletter.controller.pofil;

/**
 * Validates pagination parameters for pofil REST endpoints.
 *
 * <p>Chosen behaviour (documented per task requirement): invalid values return HTTP 400
 * rather than being silently clamped. This is more explicit and easier to debug for API callers.
 *
 * <p>Rules:
 * <ul>
 *   <li>{@code size} must be 1–100 inclusive — values outside this range → 400</li>
 *   <li>{@code page} must be ≥ 0 — negative values → 400</li>
 *   <li>{@code page × size} must not exceed 100 000 — prevents deep-scan queries → 400</li>
 *   <li>{@code query} length must not exceed 100 characters — prevents regex DoS → 400</li>
 * </ul>
 *
 * <p>Throws {@link IllegalArgumentException}, which {@link PFLRestControllerAdvice} maps to 400.
 */
public final class PFLPageParams {

    public static final int  MAX_SIZE   = 100;
    public static final long MAX_OFFSET = 100_000L;
    public static final int  MAX_QUERY  = 100;

    private PFLPageParams() {}

    public static void validate(int page, int size) {
        if (size < 1 || size > MAX_SIZE) {
            throw new IllegalArgumentException(
                "size must be between 1 and " + MAX_SIZE + ", got: " + size);
        }
        if (page < 0) {
            throw new IllegalArgumentException("page must be ≥ 0, got: " + page);
        }
        if ((long) page * size > MAX_OFFSET) {
            throw new IllegalArgumentException(
                "page × size exceeds the limit of " + MAX_OFFSET
                + " (page=" + page + ", size=" + size + ")");
        }
    }

    public static void validateQuery(String query) {
        if (query != null && query.length() > MAX_QUERY) {
            throw new IllegalArgumentException(
                "query length must not exceed " + MAX_QUERY + " characters");
        }
    }
}
