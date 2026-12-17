package cz.antik.newsletter.service.pofil;

import java.time.Clock;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Service;

import cz.antik.newsletter.model.antik.ConfigurationDTO;
import cz.antik.newsletter.service.antik.ConfigurationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Single source of the Pofil exchange rates (configurationDAO keys {@code EUR_CZK}, {@code EUR_CZK_CUSTOMER},
 * {@code EUR_USD}, value = CZK resp. USD per 1 EUR). Missing or invalid values fall back to defaults with a throttled WARN.
 * <p>Not to be confused with the Antik rate (currencyRatesDAO / CZK_EUR), which is unrelated.
 * <ul>
 *   <li>{@code EUR_CZK_CUSTOMER} (kurz pro zákazníky) – vše, co se v EUR zobrazuje nebo ukládá
 *       (priceCzk / kurz, nahoru na celé centy; exchangeRateEurCzk nové objednávky).</li>
 *   <li>{@code EUR_CZK} (interní) – jen převody EUR → Kč (fallback produktu bez priceCzk, doprava bez ratesCzk,
 *       deprecated EUR filtry).</li>
 * </ul>
 * <p>Načtené kurzy se cachují {@link #CACHE_TTL_MS} ms; {@link #save} a {@link #invalidate} cache zahodí.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PFLExchangeRateService {

    public record Rates(double eurCzk, double eurUsd, double eurCzkCustomer,
                        boolean eurCzkDefault, boolean eurUsdDefault, boolean eurCzkCustomerDefault) {}

    public static final String EUR_CZK_KEY = "EUR_CZK";
    public static final String EUR_CZK_CUSTOMER_KEY = "EUR_CZK_CUSTOMER";
    public static final String EUR_USD_KEY = "EUR_USD";
    public static final double EUR_CZK_DEFAULT = 27.0, EUR_USD_DEFAULT = 1.30, EUR_CZK_CUSTOMER_DEFAULT = 24.0;
    static final double EUR_CZK_MIN = 15, EUR_CZK_MAX = 40;
    static final double EUR_USD_MIN = 0.5, EUR_USD_MAX = 2;
    private static final long WARN_INTERVAL_MS = TimeUnit.MINUTES.toMillis(10);
    static final long CACHE_TTL_MS = 60_000;

    private record Cached(Rates rates, long loadedAtMs) {}

    private final ConfigurationService configurationService;
    private final Clock clock;

    private final AtomicReference<Cached> cache = new AtomicReference<>();

    private final AtomicLong lastWarnCzk = new AtomicLong(0);
    private final AtomicLong lastWarnUsd = new AtomicLong(0);
    private final AtomicLong lastWarnCzkCustomer = new AtomicLong(0);

    public Rates current() {
        long now = clock.millis();
        Cached c = cache.get();
        if (c != null && now - c.loadedAtMs() < CACHE_TTL_MS && now >= c.loadedAtMs()) {
            return c.rates();
        }
        Rates rates = load();
        cache.set(new Cached(rates, now));
        return rates;
    }

    /** Zahodí cache, další {@link #current()} čte z DB. */
    public void invalidate() {
        cache.set(null);
    }

    private Rates load() {
        String rawCzk = raw(EUR_CZK_KEY);
        String rawUsd = raw(EUR_USD_KEY);
        String rawCzkCustomer = raw(EUR_CZK_CUSTOMER_KEY);
        Double czk = parse(rawCzk, EUR_CZK_MIN, EUR_CZK_MAX);
        Double usd = parse(rawUsd, EUR_USD_MIN, EUR_USD_MAX);
        Double czkCustomer = parse(rawCzkCustomer, EUR_CZK_MIN, EUR_CZK_MAX);
        if (czk == null) warn(lastWarnCzk, EUR_CZK_KEY, rawCzk, EUR_CZK_DEFAULT);
        if (usd == null) warn(lastWarnUsd, EUR_USD_KEY, rawUsd, EUR_USD_DEFAULT);
        if (czkCustomer == null) warn(lastWarnCzkCustomer, EUR_CZK_CUSTOMER_KEY, rawCzkCustomer, EUR_CZK_CUSTOMER_DEFAULT);
        return new Rates(
            czk != null ? czk : EUR_CZK_DEFAULT,
            usd != null ? usd : EUR_USD_DEFAULT,
            czkCustomer != null ? czkCustomer : EUR_CZK_CUSTOMER_DEFAULT,
            czk == null,
            usd == null,
            czkCustomer == null);
    }

    /** Interní kurz – jen pro převody EUR → Kč. */
    public double eurCzk() {
        return current().eurCzk();
    }

    /** Kurz pro zákazníky – pro vše, co se v EUR zobrazuje nebo ukládá. */
    public double eurCzkCustomer() {
        return current().eurCzkCustomer();
    }

    /**
     * Validates and stores the rates (a {@code null} argument leaves that rate unchanged).
     * All values are validated before anything is written; CZK is saved first, then USD, then CZK for customers.
     */
    public Rates save(Double eurCzk, Double eurUsd, Double eurCzkCustomer) {
        if (eurCzk != null && !inRange(eurCzk, EUR_CZK_MIN, EUR_CZK_MAX)) {
            throw new IllegalArgumentException("Kurz EUR→CZK musí být v rozmezí 15–40");
        }
        if (eurUsd != null && !inRange(eurUsd, EUR_USD_MIN, EUR_USD_MAX)) {
            throw new IllegalArgumentException("Kurz EUR→USD musí být v rozmezí 0,5–2");
        }
        if (eurCzkCustomer != null && !inRange(eurCzkCustomer, EUR_CZK_MIN, EUR_CZK_MAX)) {
            throw new IllegalArgumentException("Kurz EUR→CZK pro zákazníky musí být v rozmezí 15–40");
        }
        if (eurCzk != null) {
            configurationService.saveConfiguration(new ConfigurationDTO(null, EUR_CZK_KEY, String.valueOf(eurCzk)));
        }
        if (eurUsd != null) {
            configurationService.saveConfiguration(new ConfigurationDTO(null, EUR_USD_KEY, String.valueOf(eurUsd)));
        }
        if (eurCzkCustomer != null) {
            configurationService.saveConfiguration(
                new ConfigurationDTO(null, EUR_CZK_CUSTOMER_KEY, String.valueOf(eurCzkCustomer)));
        }
        cache.set(null);
        return current();
    }

    private String raw(String key) {
        ConfigurationDTO dto = configurationService.findByKey(key);
        return dto != null ? dto.getValue() : null;
    }

    /** @return parsed value, or {@code null} when missing / not a number / out of range. */
    static Double parse(String raw, double min, double max) {
        if (raw == null || raw.isBlank()) return null;
        try {
            double v = Double.parseDouble(raw.trim().replace(',', '.'));
            return inRange(v, min, max) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean inRange(double v, double min, double max) {
        return !Double.isNaN(v) && v >= min && v <= max;
    }

    private void warn(AtomicLong lastWarn, String key, String raw, double def) {
        long now = System.currentTimeMillis();
        long prev = lastWarn.get();
        if (now - prev >= WARN_INTERVAL_MS && lastWarn.compareAndSet(prev, now)) {
            log.warn("PFL kurz {} chybí nebo je neplatný ('{}'), používám výchozí {}", key, raw, def);
        }
    }
}
