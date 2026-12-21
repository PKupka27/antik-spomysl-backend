package cz.antik.newsletter.service.pofil;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import lombok.Getter;

/**
 * Konflikt při admin správě pofil kategorií → HTTP 409 (viz {@code PFLRestControllerAdvice}).
 * {@code code} jde do pole „error“, česká zpráva do „detail“, {@code extra} (pořadí zachováno) jako další pole.
 */
@Getter
public class PFLCategoryConflictException extends RuntimeException {

    public static final String CATEGORY_IN_USE = "CATEGORY_IN_USE";
    public static final String CATEGORY_PROTECTED = "CATEGORY_PROTECTED";
    public static final String CATEGORY_MOVE_NEEDS_CONFIRMATION = "CATEGORY_MOVE_NEEDS_CONFIRMATION";
    public static final String CATEGORY_MOVE_TOO_LARGE = "CATEGORY_MOVE_TOO_LARGE";
    public static final String CATEGORY_CHANGED = "CATEGORY_CHANGED";
    public static final String CATEGORY_CHECK_FAILED = "CATEGORY_CHECK_FAILED";

    private final String code;
    private final String detail;
    private final Map<String, Object> extra;

    public PFLCategoryConflictException(String code, String detail, Map<String, Object> extra) {
        super(code + ": " + detail);
        this.code = code;
        this.detail = detail;
        this.extra = extra != null ? Collections.unmodifiableMap(new LinkedHashMap<>(extra)) : Map.of();
    }

    public PFLCategoryConflictException(String code, String detail) {
        this(code, detail, null);
    }
}
