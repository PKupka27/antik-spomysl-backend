package cz.antik.newsletter.service.pofil;

import java.util.Map;

import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;

public interface PFLMailService {

    record RenderedEmail(String subject, String html) {}

    /**
     * Renders a template by key, replacing all {@code ##KEY##} placeholders with values from vars.
     * Returns {@code null} if the template is not found or inactive (WARN logged in both cases).
     * Unknown placeholders are replaced with an empty string and logged at WARN.
     */
    RenderedEmail render(String templateKey, Map<String, String> vars);

    /**
     * Builds a variable map from an order.
     * Values that originate from user input (name, address, note) are HTML-escaped.
     * Keys: VARSYMBOL, CISLOOBJEDNAVKY, JMENO, CASTKA, POSTOVNE, DATUMSPLATNOSTI,
     * SPLATNOST, KODBALIKU, DOPRAVA, PLATBA.
     */
    Map<String, String> buildOrderVars(PFLOrderDAO order);

    /**
     * Builds an HTML order summary block: items table, shipping, total, billing/delivery addresses.
     */
    String buildOrderSummaryBlock(PFLOrderDAO order);

    /**
     * Renders the given template, appends {@code extraBodyHtml} (may be empty) and the order
     * summary block, then sends to the given recipient(s). Any {@link org.springframework.mail.MailException}
     * is caught and logged; the result (success/failure) is pushed to the order's {@code emailLog}
     * in MongoDB. When {@code pofil.mail.enabled=false} the email is only logged at INFO.
     * <p>Missing or inactive templates are silently ignored (WARN logged). Use the
     * {@code throwOnMissingTemplate=true} overload for admin-triggered sends that must fail visibly.
     *
     * @param order         order to send the email for (used for vars and summary block)
     * @param templateKey   key of the template in the {@code pflEmailTemplates} collection
     * @param extraBodyHtml additional HTML appended after the template body and before the summary block
     * @param to            recipient address
     * @param cc            CC address; {@code null} for no CC
     */
    void sendForOrder(PFLOrderDAO order, String templateKey, String extraBodyHtml, String to, String cc);

    /**
     * Same as {@link #sendForOrder(PFLOrderDAO, String, String, String, String)} but throws
     * {@link IllegalArgumentException} when the template is not found or inactive.
     * Use this for admin-triggered sends so the error is surfaced as HTTP 400.
     */
    void sendForOrder(PFLOrderDAO order, String templateKey, String extraBodyHtml, String to, String cc, boolean throwOnMissingTemplate);

    /**
     * Like above, but when {@code customBodyText} is non-blank it replaces the template body
     * (plain text, HTML-escaped, newlines → &lt;br&gt;, ##PLACEHOLDERS## resolved). Subject still comes from the template.
     */
    void sendForOrder(PFLOrderDAO order, String templateKey, String extraBodyHtml, String to, String cc,
                      boolean throwOnMissingTemplate, String customBodyText);

    /**
     * Low-level send that respects {@code pofil.mail.enabled} and {@code pofil.mail.redirect-all-to}.
     * Does NOT write to the order's emailLog. Exceptions are caught and logged.
     */
    void send(String to, String cc, String subject, String html);
}
