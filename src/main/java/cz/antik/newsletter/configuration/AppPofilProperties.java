package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.pofil")
public record AppPofilProperties(
    String webUrl,
    @DefaultValue("0") int orderSeqStart,
    /**
     * The calendar year for which orderSeqStart applies.
     * Orders in any other year always start their counter from 1.
     * Example: orderSeqStartYear=2026, orderSeqStart=1000 → first order of 2026 = 202601001.
     */
    @DefaultValue("0") int orderSeqStartYear,
    /**
     * VAT rate as a fraction (e.g. 0.21 for 21 %). Used only when vatPayer=true.
     * For used/collectible goods the special margin scheme (§ 90 ZDPH) may apply —
     * set according to your accountant's advice.
     */
    @DefaultValue("0.21") double vatRate,
    /** Whether the seller is registered as a VAT payer. Default: false → no VAT. */
    @DefaultValue("false") boolean vatPayer,
    /**
     * When false (default), product discounts are ignored and items are priced at their
     * base price. Set to true only after the discount system is fully implemented.
     */
    @DefaultValue("false") boolean discountsEnabled,
    /**
     * First calendar year that uses the new order-number format {@code 1027NNNNN} (rok − 1000 + pořadí).
     * Orders created before this year continue to use the old {@code YYYYNNNNN} format.
     * Default: 2027 → first order of 2027 = 102700001.
     */
    @DefaultValue("2027") int orderNumberNewFormatFromYear
) {}
