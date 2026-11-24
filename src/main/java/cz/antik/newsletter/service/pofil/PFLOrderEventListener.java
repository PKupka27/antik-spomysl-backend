package cz.antik.newsletter.service.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

import cz.antik.newsletter.configuration.AppEmailProperties;
import cz.antik.newsletter.configuration.AppPofilMailProperties;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.service.pofil.event.PFLOrderCreatedEvent;
import cz.antik.newsletter.service.pofil.event.PFLOrderStatusChangedEvent;
import lombok.RequiredArgsConstructor;

/**
 * Listens for pofil order events and sends emails asynchronously on the "pflMailExecutor" thread pool.
 *
 * <h3>Template selection rules (createOrder)</h3>
 * <pre>
 *   paymentOptionId == 1               → "default_bank_transfer_fio"  (+ "default_iban" appended)
 *   paymentOptionId != 1 AND shippingOptionId == 1 → "default_personal_pickup"  (extraHtml = "")
 *   else                               → "default_unknown_shipping"
 *   shop always                        → "shop_new_order"
 * </pre>
 *
 * <h3>Template selection rules (updateStatus)</h3>
 * <pre>
 *   SHIPPED + shippingOptionId==1  → "manual_ready_for_pickup"
 *   SHIPPED + trackingNumber       → "manual_parcel_tracking"
 *   SHIPPED else (2/3/5 bez tracking) → "manual_shipped_cp"
 *   ("manual_registered_mail_note" se automaticky nevybírá, zůstává jen pro ruční odeslání)
 *   CANCELLED                      → "manual_order_cancelled" (customer + cc shop)
 *   all other statuses             → no email
 * </pre>
 */
@Component
@RequiredArgsConstructor
public class PFLOrderEventListener {

    private static final Logger log = LoggerFactory.getLogger(PFLOrderEventListener.class);

    // ── template keys ─────────────────────────────────────────────────────────
    // Centralised here so the mapping is easy to change.

    /** Customer template key → paymentOptionId=1 (bank transfer). */
    public static final String TMPL_BANK_TRANSFER   = "default_bank_transfer_fio";
    /** IBAN block appended to bank-transfer customer emails. */
    public static final String TMPL_IBAN            = "default_iban";
    /** Customer template key → shippingOptionId=1 (personal pickup). */
    public static final String TMPL_PERSONAL_PICKUP = "default_personal_pickup";
    /** Customer template key → fallback. */
    public static final String TMPL_UNKNOWN_SHIPPING = "default_unknown_shipping";
    /** Shop notification template (always sent on createOrder). */
    public static final String TMPL_SHOP_NEW_ORDER  = "shop_new_order";

    /** SHIPPED + trackingNumber present. */
    public static final String TMPL_PARCEL_TRACKING = "manual_parcel_tracking";
    /** SHIPPED by post (2/3/5) without tracking — generic „objednávka byla dnes odeslána“. */
    public static final String TMPL_SHIPPED_CP      = "manual_shipped_cp";
    /**
     * Legacy note „pohlednice byly odeslané jako cenné psaní“. No longer selected automatically;
     * kept for compatibility / manual sending only.
     */
    public static final String TMPL_REGISTERED_MAIL = "manual_registered_mail_note";
    /** SHIPPED + shippingOptionId=1 (osobní odběr) → „připraveno k vyzvednutí“. */
    public static final String TMPL_READY_FOR_PICKUP = "manual_ready_for_pickup";
    /** CANCELLED. */
    public static final String TMPL_ORDER_CANCELLED = "manual_order_cancelled";

    private final PFLMailService mailService;
    private final AppPofilMailProperties mailProps;
    private final AppEmailProperties emailProps;

    @Async("pflMailExecutor")
    @EventListener
    public void onOrderCreated(PFLOrderCreatedEvent event) {
        PFLOrderDAO order = event.getOrder();
        try {
            // ── customer email ────────────────────────────────────────────────
            String customerKey = selectCreateCustomerTemplate(order);
            String extraHtml = buildIbanExtra(order, customerKey);
            mailService.sendForOrder(order, customerKey, extraHtml, order.getCustomerEmail(), null);

            // ── shop notification ─────────────────────────────────────────────
            String shopTo = mailProps.shopTo() != null ? mailProps.shopTo() : emailProps.sendTo();
            mailService.sendForOrder(order, TMPL_SHOP_NEW_ORDER, "", shopTo, null);

        } catch (Exception e) {
            log.error("PFL mail: unexpected error for order {}: {}", order.getOrderNumber(), e.getMessage(), e);
        }
    }

    @Async("pflMailExecutor")
    @EventListener
    public void onStatusChanged(PFLOrderStatusChangedEvent event) {
        if (!event.isSendEmail()) return;
        PFLOrderDAO order = event.getOrder();
        try {
            Optional<String> keyOpt = selectStatusTemplate(order, event.getNewStatus());
            if (keyOpt.isEmpty()) return;

            String key = keyOpt.get();
            String shopTo = mailProps.shopTo() != null ? mailProps.shopTo() : emailProps.sendTo();
            // CANCELLED: send to customer and CC the shop
            String cc = "CANCELLED".equals(event.getNewStatus()) ? shopTo : null;
            String customText = "CANCELLED".equals(event.getNewStatus()) ? event.getEmailText() : null;
            mailService.sendForOrder(order, key, "", order.getCustomerEmail(), cc, false, customText);

        } catch (Exception e) {
            log.error("PFL mail: unexpected error for order {} status {}: {}",
                order.getOrderNumber(), event.getNewStatus(), e.getMessage(), e);
        }
    }

    // ─── template selection ───────────────────────────────────────────────────

    static String selectCreateCustomerTemplate(PFLOrderDAO order) {
        if (order.getPaymentOptionId() != null && order.getPaymentOptionId() == 1) {
            return TMPL_BANK_TRANSFER;
        }
        if (order.getShippingOptionId() != null && order.getShippingOptionId() == 1) {
            return TMPL_PERSONAL_PICKUP;
        }
        return TMPL_UNKNOWN_SHIPPING;
    }

    static Optional<String> selectStatusTemplate(PFLOrderDAO order, String newStatus) {
        return switch (newStatus) {
            case "SHIPPED" -> {
                // Osobní odběr se neposílá poštou → nesmí dostat šablonu „doporučené psaní“
                if (order.getShippingOptionId() != null && order.getShippingOptionId() == 1) {
                    yield Optional.of(TMPL_READY_FOR_PICKUP);
                }
                boolean hasTracking = order.getTrackingNumber() != null && !order.getTrackingNumber().isBlank();
                if (hasTracking) yield Optional.of(TMPL_PARCEL_TRACKING);
                // Postal methods (2/3/5) without tracking → generic "shipped today" text
                yield Optional.of(TMPL_SHIPPED_CP);
            }
            case "CANCELLED" -> Optional.of(TMPL_ORDER_CANCELLED);
            default -> Optional.empty();
        };
    }

    /** For bank-transfer orders, renders the IBAN template and returns its HTML body as extra content. */
    private String buildIbanExtra(PFLOrderDAO order, String customerKey) {
        if (!TMPL_BANK_TRANSFER.equals(customerKey)) return "";
        Map<String, String> vars = mailService.buildOrderVars(order);
        PFLMailService.RenderedEmail iban = mailService.render(TMPL_IBAN, vars);
        if (iban == null || iban.html() == null || iban.html().isBlank()) return "";
        // The bank-transfer body ends with "pofil.cz" (no break) → separate the IBAN block visibly.
        return "<br><br>" + iban.html();
    }
}
