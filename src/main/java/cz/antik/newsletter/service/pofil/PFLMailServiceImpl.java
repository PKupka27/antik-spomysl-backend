package cz.antik.newsletter.service.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import cz.antik.newsletter.configuration.AppEmailProperties;
import cz.antik.newsletter.configuration.AppPofilMailProperties;
import cz.antik.newsletter.model.pofil.dao.PFLEmailLogEntry;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;
import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;
import cz.antik.newsletter.repository.pofil.PFLEmailTemplateRepository;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

@Service
@RequiredArgsConstructor
public class PFLMailServiceImpl implements PFLMailService {

    private static final Logger log = LoggerFactory.getLogger(PFLMailServiceImpl.class);
    private static final String CONTENT_TYPE = "text/html; charset=utf-8";
    private static final Pattern PLACEHOLDER = Pattern.compile("##([A-Z0-9_]+)##");
    private static final DateTimeFormatter DUE_DATE_FMT = DateTimeFormatter.ofPattern("d. M. yyyy");
    private static final ZoneId PRAGUE = ZoneId.of("Europe/Prague");

    private final PFLEmailTemplateRepository templateRepository;
    private final JavaMailSender mailSender;
    private final AppPofilMailProperties mailProps;
    private final AppEmailProperties emailProps;
    private final MongoTemplate mongoTemplate;

    // ─── PFLMailService ───────────────────────────────────────────────────────

    @Override
    public RenderedEmail render(String templateKey, Map<String, String> vars) {
        var opt = templateRepository.findByKey(templateKey);
        if (opt.isEmpty()) {
            log.warn("PFL mail: template not found: {}", templateKey);
            return null;
        }
        var tpl = opt.get();
        if (!tpl.isActive()) {
            log.warn("PFL mail: template inactive: {}", templateKey);
            return null;
        }

        String subject = replacePlaceholders(tpl.getSubject(), vars, templateKey);
        String rawBody = tpl.getBody();
        boolean plain = isPlainText(rawBody);
        String html = plain ? plainToHtml(rawBody) : rawBody;
        html = replacePlaceholders(html, vars, templateKey);
        if (plain) html = linkify(html);

        return new RenderedEmail(subject, html);
    }

    @Override
    public Map<String, String> buildOrderVars(PFLOrderDAO order) {
        String currency = order.getCurrency() != null ? order.getCurrency() : "EUR";
        Map<String, String> vars = new HashMap<>();
        vars.put("VARSYMBOL",       esc(order.getVariableSymbol() != null ? order.getVariableSymbol() : order.getOrderNumber()));
        vars.put("CISLOOBJEDNAVKY", esc(order.getOrderNumber()));
        vars.put("JMENO",           esc(order.getCustomerName()));
        double total = order.getTotal() != null ? order.getTotal() : 0.0;
        double shipping = order.getShippingCost() != null ? order.getShippingCost() : 0.0;
        if (isCzkOrder(order)) {
            // CZK objednávka: Kč hlavní, EUR (nahoru na celé centy) v závorce; *_EUR = uložené odvozené EUR.
            long totalCzk = order.getTotalCzk() != null ? order.getTotalCzk() : 0L;
            long shippingCzk = order.getShippingCostCzk() != null ? order.getShippingCostCzk() : 0L;
            vars.put("CASTKA",       fmtCzkWithEur(totalCzk, eurStored(total)));
            vars.put("CASTKA_CZK",   fmtCzk(totalCzk));
            vars.put("CASTKA_EUR",   fmtEur(eurStored(total)));
            vars.put("POSTOVNE",     fmtCzkWithEur(shippingCzk, eurStored(shipping)));
            vars.put("POSTOVNE_EUR", fmtEur(eurStored(shipping)));
        } else {
            vars.put("CASTKA",          fmtTotal(order));
            vars.put("CASTKA_CZK",      czkRate(order) != null ? fmtCzk(totalCzk(order)) : "");
            vars.put("CASTKA_EUR",      fmtOrig(total, currency));
            vars.put("POSTOVNE",        fmtAmount(shipping, order));
            vars.put("POSTOVNE_EUR",    fmtOrig(shipping, currency));
        }
        vars.put("DATUMSPLATNOSTI", fmtDueDate(order));
        vars.put("SPLATNOST",       fmtDueDate(order));
        vars.put("KODBALIKU",       esc(order.getTrackingNumber()));
        vars.put("DOPRAVA",         esc(order.getShippingName()));
        vars.put("PLATBA",          esc(order.getPaymentName()));
        return vars;
    }

    @Override
    public String buildOrderSummaryBlock(PFLOrderDAO order) {
        StringBuilder sb = new StringBuilder();
        sb.append("<hr style='margin:24px 0;border:none;border-top:1px solid #e0d8cc;'>");
        sb.append("<h3 style='color:#2c2416;font-size:16px;margin:0 0 12px;'>Přehled objednávky č.\u00a0")
          .append(esc(order.getOrderNumber())).append("</h3>");

        // Items table
        sb.append("<table style='width:100%;border-collapse:collapse;font-size:13px;margin-bottom:8px;'>");
        sb.append("<tr style='background:#f5f0eb;'>")
          .append("<th style='text-align:left;padding:6px 8px;border:1px solid #e0d8cc;'>Ident</th>")
          .append("<th style='text-align:left;padding:6px 8px;border:1px solid #e0d8cc;'>Název</th>")
          .append("<th style='text-align:right;padding:6px 8px;border:1px solid #e0d8cc;'>Ks</th>")
          .append("<th style='text-align:right;padding:6px 8px;border:1px solid #e0d8cc;'>Cena</th>")
          .append("</tr>");
        int totalQty = 0;
        boolean czkOrder = isCzkOrder(order);
        if (order.getItems() != null) {
            for (PFLOrderItemDAO item : order.getItems()) {
                int qty = item.getQuantity() != null ? item.getQuantity() : 1;
                totalQty += qty;
                double lineTotal = (item.getPrice() != null ? item.getPrice() : 0.0) * qty;
                sb.append("<tr>")
                  .append("<td style='padding:6px 8px;border:1px solid #e0d8cc;'>").append(item.getIdent()).append("</td>")
                  .append("<td style='padding:6px 8px;border:1px solid #e0d8cc;'>").append(esc(item.getTitle())).append("</td>")
                  .append("<td style='text-align:right;padding:6px 8px;border:1px solid #e0d8cc;'>").append(qty).append("</td>")
                  .append("<td style='text-align:right;padding:6px 8px;border:1px solid #e0d8cc;'>")
                  .append(czkOrder ? fmtItemLineCzk(item, qty, order) : fmtAmount(lineTotal, order)).append("</td>")
                  .append("</tr>");
            }
        }
        sb.append("</table>");
        sb.append("<p style='font-size:13px;margin:4px 0 12px;'>Celkem kusů:\u00a0").append(totalQty).append("</p>");

        // Shipping and total
        sb.append("<table style='font-size:13px;'>")
          .append("<tr><td style='padding:2px 12px 2px 0;'>Poštovné:</td>")
          .append("<td style='text-align:right;'>")
          .append(czkOrder
              ? fmtCzkWithEur(nz(order.getShippingCostCzk()), eurStored(order.getShippingCost()))
              : fmtAmount(order.getShippingCost() != null ? order.getShippingCost() : 0.0, order))
          .append("</td></tr>")
          .append("<tr><td style='padding:2px 12px 2px 0;'><strong>Celkem:</strong></td>")
          .append("<td style='text-align:right;'><strong>")
          .append(czkOrder ? fmtCzkWithEur(nz(order.getTotalCzk()), eurStored(order.getTotal())) : fmtTotal(order))
          .append("</strong></td></tr>");
        // VAT-included items line (shown only when there are vatIncluded products in the order)
        if (order.getVatItemsVat() != null && order.getVatItemsVat() > 0) {
            sb.append("<tr><td colspan='2' style='padding:4px 0 2px;font-size:12px;color:#666;'>")
              .append("z toho zboží s DPH\u00a021\u00a0%: ")
              .append(czkOrder ? fmtCzkWithEur(nz(order.getVatItemsGrossCzk()), eurStored(order.getVatItemsGross()))
                               : fmtAmount(order.getVatItemsGross(), order))
              .append(" (základ\u00a0")
              .append(czkOrder ? fmtCzkWithEur(nz(order.getVatItemsBaseCzk()), eurStored(order.getVatItemsBase()))
                               : fmtAmount(order.getVatItemsBase(), order))
              .append(", DPH\u00a0")
              .append(czkOrder ? fmtCzkWithEur(nz(order.getVatItemsVatCzk()), eurStored(order.getVatItemsVat()))
                               : fmtAmount(order.getVatItemsVat(), order))
              .append(")</td></tr>");
        }
        sb.append("</table>");

        // Billing address
        sb.append("<p style='margin:16px 0 4px;font-size:13px;'><strong>Fakturační adresa:</strong><br>")
          .append(esc(order.getCustomerName())).append("<br>");
        if (order.getBillingStreet() != null)  sb.append(esc(order.getBillingStreet())).append("<br>");
        if (order.getBillingCity()   != null) {
            sb.append(esc(order.getBillingZip())).append(" ").append(esc(order.getBillingCity())).append("<br>");
        }
        if (order.getBillingCountry() != null) sb.append(esc(order.getBillingCountry()));
        sb.append("</p>");

        // Delivery address (only when different)
        if (order.getDeliveryStreet() != null) {
            sb.append("<p style='margin:12px 0 4px;font-size:13px;'><strong>Doručovací adresa:</strong><br>");
            if (order.getDeliveryName() != null) sb.append(esc(order.getDeliveryName())).append("<br>");
            sb.append(esc(order.getDeliveryStreet())).append("<br>");
            if (order.getDeliveryCity() != null) {
                sb.append(esc(order.getDeliveryZip())).append(" ").append(esc(order.getDeliveryCity())).append("<br>");
            }
            if (order.getDeliveryCountry() != null) sb.append(esc(order.getDeliveryCountry()));
            sb.append("</p>");
        }

        return sb.toString();
    }

    @Override
    public void sendForOrder(PFLOrderDAO order, String templateKey, String extraBodyHtml, String to, String cc) {
        sendForOrder(order, templateKey, extraBodyHtml, to, cc, false);
    }

    @Override
    public void sendForOrder(PFLOrderDAO order, String templateKey, String extraBodyHtml, String to, String cc, boolean throwOnMissingTemplate) {
        sendForOrder(order, templateKey, extraBodyHtml, to, cc, throwOnMissingTemplate, null);
    }

    @Override
    public void sendForOrder(PFLOrderDAO order, String templateKey, String extraBodyHtml, String to, String cc,
                             boolean throwOnMissingTemplate, String customBodyText) {
        Map<String, String> vars = buildOrderVars(order);
        RenderedEmail rendered = render(templateKey, vars);
        if (rendered != null && customBodyText != null && !customBodyText.isBlank()) {
            String html = linkify(replacePlaceholders(plainToHtml(customBodyText), vars, templateKey));
            rendered = new RenderedEmail(rendered.subject(), html);
        }
        if (rendered != null) {
            rendered = new RenderedEmail(withOrderNumberInSubject(rendered.subject(), templateKey, order), rendered.html());
        }
        if (rendered == null) {
            if (throwOnMissingTemplate) {
                throw new IllegalArgumentException("Email template not found or inactive: " + templateKey);
            }
            return;
        }

        if (!mailProps.enabled()) {
            log.info("PFL mail disabled — subject='{}', to={}, template={}", rendered.subject(), to, templateKey);
            return;
        }

        // Bounce guard: skip and log to emailLog when the recipient's address is bounced
        PFLUserDAO bouncedUser = findBouncedUser(to);
        if (bouncedUser != null) {
            log.info("PFL mail skipped (emailBounced={}) — userId={}, template={}",
                bouncedUser.getEmailBounceType(), bouncedUser.getId(), templateKey);
            PFLEmailLogEntry bounceEntry = PFLEmailLogEntry.builder()
                .templateKey(templateKey)
                .to(to)
                .sentAt(Instant.now().getEpochSecond())
                .success(false)
                .error("emailBounced")
                .build();
            mongoTemplate.updateFirst(
                query(where("orderNumber").is(order.getOrderNumber())),
                new Update().push("emailLog", bounceEntry),
                PFLOrderDAO.class);
            return;
        }

        String body = rendered.html()
            + (extraBodyHtml != null && !extraBodyHtml.isBlank() ? extraBodyHtml : "")
            + buildOrderSummaryBlock(order);

        boolean success = false;
        String errorMsg = null;
        try {
            sendInternal(to, cc, rendered.subject(), body);
            success = true;
        } catch (Exception e) {
            errorMsg = e.getMessage();
            log.error("PFL mail error — order={}, template={}: {}", order.getOrderNumber(), templateKey, e.getMessage());
        }

        PFLEmailLogEntry entry = PFLEmailLogEntry.builder()
            .templateKey(templateKey)
            .to(mailProps.redirectAllTo() != null ? mailProps.redirectAllTo() : to)
            .sentAt(Instant.now().getEpochSecond())
            .success(success)
            .error(errorMsg)
            .build();
        mongoTemplate.updateFirst(
            query(where("orderNumber").is(order.getOrderNumber())),
            new Update().push("emailLog", entry),
            PFLOrderDAO.class);
    }

    @Override
    public void send(String to, String cc, String subject, String html) {
        if (!mailProps.enabled()) {
            log.info("PFL mail disabled — subject='{}', to={}", subject, to);
            return;
        }
        // Bounce guard: skip non-order sends to bounced addresses
        PFLUserDAO bouncedUser = findBouncedUser(to);
        if (bouncedUser != null) {
            log.info("PFL mail skipped (emailBounced={}) — userId={}, subject={}",
                bouncedUser.getEmailBounceType(), bouncedUser.getId(), subject);
            return;
        }
        try {
            sendInternal(to, cc, subject, html);
        } catch (Exception e) {
            log.error("PFL mail send failed to {}: {}", to, e.getMessage());
        }
    }

    // ─── internals ────────────────────────────────────────────────────────────

    /**
     * Returns the {@link PFLUserDAO} whose address is {@code email} and who has
     * {@code emailBounced=true}, or {@code null} when the address is deliverable
     * (user not found, or found but not bounced).
     */
    private PFLUserDAO findBouncedUser(String email) {
        if (email == null || email.isBlank()) return null;
        return mongoTemplate.findOne(
            query(where("email").regex("^" + Pattern.quote(email.trim()) + "$", "i")
                                .and("emailBounced").is(true)),
            PFLUserDAO.class);
    }

    private void sendInternal(String to, String cc, String subject, String html) throws Exception {
        String effectiveTo = mailProps.redirectAllTo() != null ? mailProps.redirectAllTo() : to;
        String from = mailProps.from() != null ? mailProps.from() : emailProps.sendReservationsFrom();

        MimeMessage message = mailSender.createMimeMessage();
        message.setFrom(new InternetAddress(from, mailProps.fromName(), "UTF-8"));
        message.setRecipients(MimeMessage.RecipientType.TO, effectiveTo);
        if (cc != null && mailProps.redirectAllTo() == null) {
            message.setRecipients(MimeMessage.RecipientType.CC, cc);
        }
        if (mailProps.replyTo() != null) {
            message.setReplyTo(InternetAddress.parse(mailProps.replyTo()));
        }
        message.setSubject(subject, "UTF-8");
        message.setContent(html, CONTENT_TYPE);
        mailSender.send(message);
    }

    private String replacePlaceholders(String text, Map<String, String> vars, String templateKey) {
        if (text == null) return "";
        Matcher m = PLACEHOLDER.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String key = m.group(1);
            String val = vars.get(key);
            if (val == null) {
                log.warn("PFL mail: unknown placeholder ##{}## in template '{}'", key, templateKey);
                val = "";
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(val));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"']+");
    static final String TMPL_CANCELLED = "manual_order_cancelled";
    static final String TMPL_TRACKING  = "manual_parcel_tracking";
    private static final String SUBJECT_SUFFIX = " – pofil.cz";
    /** Zákaznické e-maily k objednávce: předmět musí vždy obsahovat číslo objednávky. */
    static final java.util.Set<String> ORDER_CUSTOMER_TEMPLATES = java.util.Set.of(
        "default_bank_transfer_fio", "default_personal_pickup", "default_unknown_shipping",
        "manual_shipped_cp", "manual_registered_mail_note", "manual_ready_for_pickup");

    /** Turns bare URLs in (already escaped) plain-text-derived HTML into clickable links. */
    static String linkify(String html) {
        if (html == null) return "";
        Matcher m = URL.matcher(html);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String url = m.group();
            m.appendReplacement(sb, Matcher.quoteReplacement("<a href=\"" + url + "\">" + url + "</a>"));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** Cancellation and tracking subjects must contain the order number (added if the template lacks it). */
    static String withOrderNumberInSubject(String subject, String templateKey, PFLOrderDAO order) {
        String no = order.getOrderNumber();
        if (subject == null || no == null || subject.contains(no)) return subject;
        String insert;
        if (TMPL_CANCELLED.equals(templateKey))      insert = " " + no;
        else if (TMPL_TRACKING.equals(templateKey) || ORDER_CUSTOMER_TEMPLATES.contains(templateKey))
                                                     insert = " – objednávka " + no;
        else return subject;
        int i = subject.lastIndexOf(SUBJECT_SUFFIX);
        return i >= 0 ? subject.substring(0, i) + insert + subject.substring(i) : subject + insert;
    }

    private boolean isPlainText(String body) {
        return body != null && !body.contains("<");
    }

    private String plainToHtml(String text) {
        if (text == null) return "";
        return HtmlUtils.htmlEscape(text, "UTF-8")
            .replace("\r\n", "<br>")
            .replace("\n", "<br>");
    }

    /** HTML-escape a string (UTF-8 safe — preserves non-ASCII); returns empty string for null. */
    private String esc(String s) {
        if (s == null) return "";
        return HtmlUtils.htmlEscape(s, "UTF-8");
    }

    // ─── CZK conversion (mirrors pofil-fe: Math.round(eur * eurCzk), whole Kč) ───────────────

    /** EUR→CZK rate frozen on the order at creation; null when the order is not in EUR or has no rate. */
    private Double czkRate(PFLOrderDAO order) {
        String cur = order.getCurrency() != null ? order.getCurrency() : "EUR";
        if (!"EUR".equalsIgnoreCase(cur)) return null;
        Double r = order.getExchangeRateEurCzk();
        return (r != null && r > 0) ? r : null;
    }

    /** Stored totalCzk (the amount the customer pays) or, for legacy orders, total * rate rounded. */
    private long totalCzk(PFLOrderDAO order) {
        if (order.getTotalCzk() != null) return order.getTotalCzk();
        double total = order.getTotal() != null ? order.getTotal() : 0.0;
        return Math.round(total * czkRate(order));
    }

    // ─── CZK objednávky (currency "CZK"): Kč hlavní, zobrazené EUR (nahoru na celé centy) v závorce ───

    static boolean isCzkOrder(PFLOrderDAO order) {
        return "CZK".equalsIgnoreCase(order.getCurrency());
    }

    private static long nz(Long v) {
        return v != null ? v : 0L;
    }

    /** Uložená odvozená EUR částka zaokrouhlená na {@link PFLPricing#EUR_ROUNDING_SCALE} míst. */
    private static BigDecimal eurStored(Double eur) {
        return BigDecimal.valueOf(eur != null ? eur : 0.0)
            .setScale(PFLPricing.EUR_ROUNDING_SCALE, RoundingMode.CEILING);
    }

    /** Česky se 2 desetinnými místy: "2,04 €", "1 234,50 €" (oddělovač tisíců = nbsp). */
    static String fmtEur(BigDecimal eur) {
        String s = String.format(java.util.Locale.ROOT, "%,.2f",
                eur.setScale(PFLPricing.EUR_ROUNDING_SCALE, RoundingMode.CEILING))
            .replace(',', '\u00a0').replace('.', ',');
        return s + "\u00a0€";
    }

    /** "55 Kč (2,30 €)" – EUR dopočtené z Kč kurzem objednávky (u nových objednávek kurz pro zákazníky). */
    String fmtCzkWithEur(long czk, PFLOrderDAO order) {
        double rate = order.getExchangeRateEurCzk() != null ? order.getExchangeRateEurCzk() : 0.0;
        return fmtCzkWithEur(czk, PFLPricing.eurFromCzk(czk, rate));
    }

    static String fmtCzkWithEur(long czk, BigDecimal eur) {
        return fmtCzk(czk) + " (" + fmtEur(eur) + ")";
    }

    /** Řádek položky: priceCzk × qty (priceCzk null → fallback z item.price), EUR = EUR položky × qty. */
    private String fmtItemLineCzk(PFLOrderItemDAO item, int qty, PFLOrderDAO order) {
        double rate = order.getExchangeRateEurCzk() != null ? order.getExchangeRateEurCzk() : 0.0;
        long unitCzk = item.getPriceCzk() != null
            ? item.getPriceCzk()
            : PFLPricing.czkFromEur(item.getPrice() != null ? item.getPrice() : 0.0, rate);
        BigDecimal unitEur = PFLPricing.eurFromCzk(unitCzk, rate);
        return fmtCzkWithEur(unitCzk * qty, unitEur.multiply(BigDecimal.valueOf(qty)));
    }

    static String fmtCzk(long kc) {
        String digits = String.format(java.util.Locale.ROOT, "%,d", kc).replace(',', '\u00a0');
        return digits + "\u00a0Kč";
    }

    private String fmtOrig(double value, String currency) {
        return "EUR".equalsIgnoreCase(currency) ? fmtDecimal(value) + "\u00a0€" : fmtDecimal(value) + "\u00a0" + currency;
    }

    /** "16 Kč (0,60 €)" — CZK primary, EUR secondary; falls back to the original currency. */
    String fmtAmount(double eur, PFLOrderDAO order) {
        String cur = order.getCurrency() != null ? order.getCurrency() : "EUR";
        Double rate = czkRate(order);
        if (rate == null) return fmtOrig(eur, cur);
        return fmtCzk(Math.round(eur * rate)) + " (" + fmtOrig(eur, cur) + ")";
    }

    private String fmtTotal(PFLOrderDAO order) {
        String cur = order.getCurrency() != null ? order.getCurrency() : "EUR";
        double total = order.getTotal() != null ? order.getTotal() : 0.0;
        if (czkRate(order) == null) return fmtOrig(total, cur);
        return fmtCzk(totalCzk(order)) + " (" + fmtOrig(total, cur) + ")";
    }

    /** Format double with two decimal places using comma as decimal separator. */
    private String fmtDecimal(double value) {
        return String.format("%.2f", value).replace('.', ',');
    }

    private String fmtDueDate(PFLOrderDAO order) {
        if (order.getCreatedAt() == null) return "";
        LocalDateTime due = LocalDateTime
            .ofInstant(Instant.ofEpochSecond(order.getCreatedAt()), PRAGUE)
            .plusDays(mailProps.paymentDueDays());
        return due.format(DUE_DATE_FMT);
    }
}
