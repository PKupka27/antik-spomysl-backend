package cz.antik.newsletter.service.pofil;

import java.math.BigDecimal;
import java.math.RoundingMode;

import lombok.extern.slf4j.Slf4j;

/**
 * Cenová pravidla Pofilu. Hlavní cena je vždy {@code priceCzk} (celé Kč); EUR se do DB u produktů
 * neukládá a počítá se jen pro zobrazení jako {@code priceCzk / EUR_CZK}, zaokrouhleno NAHORU
 * na {@link #EUR_ROUNDING_SCALE} desetinných míst (dnes celé centy).
 * <p>Bezstavová utilita, jen statické metody. Ceny jsou vždy ≥ 0.
 */
@Slf4j
public final class PFLPricing {

    /** Počet desetinných míst zobrazeného EUR: 2 = nahoru na celé centy. */
    public static final int EUR_ROUNDING_SCALE = 2;

    private PFLPricing() {
    }

    private static double safeRate(double rate) {
        return rate > 0 ? rate : PFLExchangeRateService.EUR_CZK_DEFAULT;
    }

    /** Zobrazené EUR = czk / kurz, nahoru na {@link #EUR_ROUNDING_SCALE} míst (54/27 → 2.00, 55/27 → 2.04, 1/27 → 0.04). */
    public static BigDecimal eurFromCzk(long czk, double rate) {
        return new BigDecimal(czk)
            .divide(BigDecimal.valueOf(safeRate(rate)), 6, RoundingMode.HALF_UP)
            .setScale(EUR_ROUNDING_SCALE, RoundingMode.CEILING);
    }

    public static double eurFromCzkDouble(long czk, double rate) {
        return eurFromCzk(czk, rate).doubleValue();
    }

    /** round(eur × kurz) HALF_UP – jen pro fallbacky a převod deprecated EUR filtrů/sazeb. */
    public static long czkFromEur(double eur, double rate) {
        return BigDecimal.valueOf(eur)
            .multiply(BigDecimal.valueOf(safeRate(rate)))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact();
    }

    /** priceCzk, nebo (chybí-li) fallback round(price × kurz) s WARN. */
    public static long effectiveCzk(Long priceCzk, Double priceEur, double rate, Object logId) {
        if (priceCzk != null) {
            return priceCzk;
        }
        log.warn("pofil produkt {} nemá priceCzk, použit fallback round(price × kurz)", logId);
        return czkFromEur(priceEur != null ? priceEur : 0.0, rate);
    }

    /** Sleva v procentech, výsledek na celé Kč HALF_UP (50 % z 55 = 28). */
    public static long discountedCzk(long czk, Integer discountPct, boolean enabled) {
        if (enabled && discountPct != null && discountPct > 0) {
            return BigDecimal.valueOf(czk)
                .multiply(BigDecimal.valueOf(100L - discountPct))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                .longValueExact();
        }
        return czk;
    }
}
