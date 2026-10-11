package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.pofil")
public record AppPofilProperties(
    String webUrl,
    @DefaultValue("0") int orderSeqStart,
    /**
     * VAT rate as a fraction (e.g. 0.21 for 21 %). Used only when vatPayer=true.
     * For used/collectible goods the special margin scheme (§ 90 ZDPH) may apply —
     * set according to your accountant's advice.
     */
    @DefaultValue("0.21") double vatRate,
    /** Whether the seller is registered as a VAT payer. Default: false → no VAT. */
    @DefaultValue("false") boolean vatPayer
) {}
