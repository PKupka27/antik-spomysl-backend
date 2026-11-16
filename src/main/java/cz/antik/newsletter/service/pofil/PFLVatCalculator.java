package cz.antik.newsletter.service.pofil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;

/**
 * Pure-static utility for computing the VAT breakdown of order items whose
 * {@code vatIncluded=true} (e.g. packaging/covers sold with 21 % VAT while
 * the rest of the assortment is under the used-goods margin scheme).
 *
 * <p>Algorithm (all amounts in EUR, BigDecimal HALF_UP):
 * <pre>
 *   grossEur = Σ(price × qty)  for vatIncluded items
 *   vatEur   = grossEur × rate / (1 + rate)   scale 2
 *   baseEur  = grossEur − vatEur
 *   grossCzk = round(grossEur × exchangeRate)
 *   vatCzk   = round(grossCzk × rate / (1 + rate))
 *   baseCzk  = grossCzk − vatCzk
 * </pre>
 *
 * <p>When there are no vatIncluded items, all amounts are 0 / 0L.
 */
public final class PFLVatCalculator {

    private PFLVatCalculator() {}

    public record Result(
        double rate,
        double grossEur, double vatEur, double baseEur,
        long grossCzk, long vatCzk, long baseCzk
    ) {}

    public static Result compute(List<PFLOrderItemDAO> items, double vatRate, double exchangeRate) {
        if (items == null || items.isEmpty() || exchangeRate <= 0) {
            return zeros(vatRate);
        }

        BigDecimal grossEur = items.stream()
            .filter(i -> Boolean.TRUE.equals(i.getVatIncluded()))
            .map(i -> BigDecimal.valueOf(i.getPrice() != null ? i.getPrice() : 0.0)
                .multiply(BigDecimal.valueOf(i.getQuantity() != null ? i.getQuantity() : 1)))
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        if (grossEur.compareTo(BigDecimal.ZERO) == 0) {
            return zeros(vatRate);
        }

        BigDecimal rate      = BigDecimal.valueOf(vatRate);
        BigDecimal onePlusR  = BigDecimal.ONE.add(rate);

        BigDecimal vatEur  = grossEur.multiply(rate).divide(onePlusR, 2, RoundingMode.HALF_UP);
        BigDecimal baseEur = grossEur.subtract(vatEur);

        long grossCzk = Math.round(grossEur.doubleValue() * exchangeRate);
        long vatCzk   = BigDecimal.valueOf(grossCzk).multiply(rate)
                            .divide(onePlusR, 0, RoundingMode.HALF_UP).longValue();
        long baseCzk  = grossCzk - vatCzk;

        return new Result(vatRate,
            grossEur.doubleValue(), vatEur.doubleValue(), baseEur.doubleValue(),
            grossCzk, vatCzk, baseCzk);
    }

    private static Result zeros(double rate) {
        return new Result(rate, 0.0, 0.0, 0.0, 0L, 0L, 0L);
    }
}
