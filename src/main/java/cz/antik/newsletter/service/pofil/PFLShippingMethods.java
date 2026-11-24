package cz.antik.newsletter.service.pofil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cz.antik.newsletter.model.pofil.dao.PFLShippingCountryEntry;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;

/**
 * Single source of truth for pofil shipping methods.
 * <p>
 * Prices live in Mongo {@code pflShippingConfig} (per country {@code rates}, EUR); a missing key means
 * the method is not offered in that country. Personal pickup (1) is always available and free and is
 * never stored in {@code rates}.
 */
public final class PFLShippingMethods {

    public static final int PERSONAL_PICKUP = 1;
    public static final int LETTER = 2;
    public static final int VALUABLE_LETTER = 3;
    // 4 = Balíkovna (rezervováno, zatím neimplementováno)
    public static final int REGISTERED_LETTER = 5;

    /** Unmodifiable; iteration order is undefined, callers sort by id. */
    public static final Map<Integer, String> NAMES = Map.of(
        PERSONAL_PICKUP, "Osobní odběr",
        LETTER, "Obyčejné psaní bez pojištění",
        VALUABLE_LETTER, "Cenné psaní",
        REGISTERED_LETTER, "Doporučené psaní"
    );

    /** Methods delivered by post (priced per country in config). Add 4 once Balíkovna exists. */
    public static final Set<Integer> POSTAL = Set.of(LETTER, VALUABLE_LETTER, REGISTERED_LETTER);

    public static final String DOMESTIC_COUNTRY = "CZ";

    /** Methods offered only within the Czech Republic (cenné psaní). */
    public static final Set<Integer> DOMESTIC_ONLY = Set.of(VALUABLE_LETTER);

    private PFLShippingMethods() {
    }

    public static boolean isKnown(Integer id) {
        return id != null && NAMES.containsKey(id);
    }

    /** false pro DOMESTIC_ONLY způsob v jiné zemi než CZ; osobní odběr (1) vždy true. */
    public static boolean isAllowedForCountry(int id, String countryCode) {
        if (!DOMESTIC_ONLY.contains(id)) {
            return true;
        }
        return countryCode != null && DOMESTIC_COUNTRY.equals(countryCode.trim().toUpperCase());
    }

    /**
     * Builds the methods offered in a country: personal pickup (free) plus every known postal method
     * that has a rate and is allowed for the country. Sorted by id.
     */
    public static List<PFLShippingOptionDTO> buildMethods(PFLShippingCountryEntry country) {
        List<PFLShippingOptionDTO> methods = new ArrayList<>();
        methods.add(PFLShippingOptionDTO.builder()
            .id(PERSONAL_PICKUP).name(NAMES.get(PERSONAL_PICKUP)).cost(0.0).build());
        if (country != null && country.getRates() != null) {
            country.getRates().forEach((idStr, cost) -> {
                int id;
                try {
                    id = Integer.parseInt(idStr);
                } catch (NumberFormatException e) {
                    return; // skip invalid method id keys
                }
                if (POSTAL.contains(id) && cost != null && isAllowedForCountry(id, country.getCode())) {
                    methods.add(PFLShippingOptionDTO.builder().id(id).name(NAMES.get(id)).cost(cost).build());
                }
            });
        }
        methods.sort(Comparator.comparingInt(PFLShippingOptionDTO::getId));
        return methods;
    }
}
