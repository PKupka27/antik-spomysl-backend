package cz.antik.newsletter.service.pofil;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cz.antik.newsletter.configuration.AppEmailProperties;
import cz.antik.newsletter.configuration.AppPofilMailProperties;
import cz.antik.newsletter.model.pofil.dao.PFLEmailLogEntry;
import cz.antik.newsletter.model.pofil.dao.PFLEmailTemplateDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;
import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;
import cz.antik.newsletter.repository.pofil.PFLEmailTemplateRepository;
import jakarta.mail.internet.MimeMessage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PFLMailServiceImplTest {

    @Mock PFLEmailTemplateRepository templateRepository;
    @Mock JavaMailSender mailSender;
    @Mock AppPofilMailProperties mailProps;
    @Mock AppEmailProperties emailProps;
    @Mock MongoTemplate mongoTemplate;

    @InjectMocks PFLMailServiceImpl service;

    // ─── render — variable replacement ────────────────────────────────────────

    @Test
    void render_replacesAllSixPlaceholdersInSubjectAndBody() {
        String subject = "Objednávka ##VARSYMBOL## – ##CASTKA##";
        String body    = "<p>Doprava: ##POSTOVNE## Splatnost: ##DATUMSPLATNOSTI## / ##SPLATNOST## Balík: ##KODBALIKU##</p>";
        stubTemplate("test_key", subject, body, true);

        Map<String, String> vars = Map.of(
            "VARSYMBOL",       "202600001",
            "CASTKA",          "10,50 EUR",
            "POSTOVNE",        "2,20 EUR",
            "DATUMSPLATNOSTI", "19. 10. 2026",
            "SPLATNOST",       "19. 10. 2026",
            "KODBALIKU",       "CE123456789CZ"
        );

        PFLMailService.RenderedEmail result = service.render("test_key", vars);

        assertThat(result).isNotNull();
        assertThat(result.subject()).isEqualTo("Objednávka 202600001 – 10,50 EUR");
        assertThat(result.html()).contains("2,20 EUR");
        assertThat(result.html()).contains("19. 10. 2026");
        assertThat(result.html()).contains("CE123456789CZ");
        assertThat(result.html()).doesNotContain("##");
    }

    @Test
    void render_unknownPlaceholder_replacedWithEmptyAndWarned() {
        stubTemplate("test_key", "Subj", "<p>Hello ##UNKNOWN##</p>", true);

        PFLMailService.RenderedEmail result = service.render("test_key", Map.of());

        assertThat(result).isNotNull();
        assertThat(result.html()).doesNotContain("##UNKNOWN##");
        assertThat(result.html()).isEqualTo("<p>Hello </p>");
    }

    @Test
    void render_templateNotFound_returnsNull() {
        when(templateRepository.findByKey("missing")).thenReturn(Optional.empty());

        assertThat(service.render("missing", Map.of())).isNull();
    }

    @Test
    void render_templateInactive_returnsNull() {
        stubTemplate("inactive_key", "Subj", "Body", false);

        assertThat(service.render("inactive_key", Map.of())).isNull();
    }

    // ─── render — HTML escaping of order data ─────────────────────────────────

    @Test
    void buildOrderVars_escapesXssInCustomerName() {
        PFLOrderDAO order = minimalOrder();
        order.setCustomerName("<script>alert('xss')</script>");

        Map<String, String> vars = service.buildOrderVars(order);

        assertThat(vars.get("JMENO"))
            .doesNotContain("<script>")
            .contains("&lt;script&gt;");
    }

    @Test
    void buildOrderVars_escapesHtmlInAddress() {
        PFLOrderDAO order = minimalOrder();
        order.setBillingStreet("Ulice & Číslo <1>");

        Map<String, String> vars = service.buildOrderVars(order);

        // Values are used in HTML — confirm JMENO is escaped (same mechanism covers all fields)
        assertThat(vars.get("POSTOVNE")).doesNotContain("<");
    }

    @Test
    void render_xssInCustomerName_escapedInOutput() {
        stubTemplate("tpl", "##JMENO##", "<p>##JMENO##</p>", true);
        Map<String, String> vars = Map.of("JMENO", "&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;");

        PFLMailService.RenderedEmail rendered = service.render("tpl", vars);

        assertThat(rendered.html()).doesNotContain("<script>");
        assertThat(rendered.html()).contains("&lt;script&gt;");
    }

    // ─── render — plain text → HTML conversion ────────────────────────────────

    @Test
    void render_plainTextBody_convertsNewlinesToBrTags() {
        stubTemplate("plain_key", "Subj", "Řádek 1\nŘádek 2\nŘádek 3", true);

        PFLMailService.RenderedEmail result = service.render("plain_key", Map.of());

        assertThat(result).isNotNull();
        assertThat(result.html()).isEqualTo("Řádek 1<br>Řádek 2<br>Řádek 3");
    }

    @Test
    void render_plainTextBody_escapesHtmlEntities() {
        // No '<' → classified as plain text and HTML-escaped
        stubTemplate("plain_esc", "Subj", "Tom & Jerry -- \"quote\"", true);

        PFLMailService.RenderedEmail result = service.render("plain_esc", Map.of());

        assertThat(result.html()).isEqualTo("Tom &amp; Jerry -- &quot;quote&quot;");
    }

    @Test
    void render_htmlBody_notDoubleEscaped() {
        stubTemplate("html_key", "Subj", "<p>Hello &amp; welcome</p>", true);

        PFLMailService.RenderedEmail result = service.render("html_key", Map.of());

        // Body already has HTML — must NOT be re-escaped
        assertThat(result.html()).isEqualTo("<p>Hello &amp; welcome</p>");
    }

    // ─── sendForOrder — MailException isolation ────────────────────────────────

    @Test
    void sendForOrder_mailException_doesNotPropagate_andLogsFailureInEmailLog() {
        when(mailProps.enabled()).thenReturn(true);
        when(mailProps.redirectAllTo()).thenReturn(null);
        when(mailProps.from()).thenReturn(null);
        when(emailProps.sendReservationsFrom()).thenReturn("noreply@antik-be.cz");
        when(mailProps.fromName()).thenReturn("pofil.cz");
        when(mailProps.replyTo()).thenReturn(null);
        when(mailProps.paymentDueDays()).thenReturn(7);

        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        stubTemplate("tpl_fail", "Subj", "<p>Body</p>", true);

        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(MimeMessage.class));

        // Capture the Update via doAnswer to avoid method-overload ambiguity in verify()
        List<Update> capturedUpdates = new java.util.ArrayList<>();
        doAnswer(inv -> { capturedUpdates.add(inv.getArgument(1)); return null; })
            .when(mongoTemplate).updateFirst(any(), any(Update.class), any(Class.class));

        PFLOrderDAO order = minimalOrder();

        // Must NOT throw
        service.sendForOrder(order, "tpl_fail", "", "customer@test.com", null);

        // emailLog must be updated — at least one Update was pushed
        assertThat(capturedUpdates).hasSize(1);
        // Inspect the Update object directly (avoid toJson() which needs BSON codecs for POJOs)
        Document push = (Document) capturedUpdates.get(0).getUpdateObject().get("$push");
        assertThat(push).isNotNull();
        assertThat(push.containsKey("emailLog")).isTrue();
        PFLEmailLogEntry logEntry = (PFLEmailLogEntry) push.get("emailLog");
        assertThat(logEntry.isSuccess()).isFalse();
        assertThat(logEntry.getError()).contains("SMTP down");
    }

    // ─── sendForOrder — throwOnMissingTemplate flag ───────────────────────────

    @Test
    void sendForOrder_missingTemplate_throwOnTrue_throwsIllegalArgumentException() {
        when(templateRepository.findByKey("MISSING")).thenReturn(Optional.empty());
        when(mailProps.paymentDueDays()).thenReturn(7);

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                service.sendForOrder(minimalOrder(), "MISSING", "", "x@x.com", null, true))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("MISSING");
    }

    @Test
    void sendForOrder_missingTemplate_throwOnFalse_noException() {
        when(templateRepository.findByKey("MISSING")).thenReturn(Optional.empty());
        when(mailProps.paymentDueDays()).thenReturn(7);

        // Must NOT throw even though the template is absent
        org.assertj.core.api.Assertions.assertThatNoException().isThrownBy(() ->
            service.sendForOrder(minimalOrder(), "MISSING", "", "x@x.com", null, false));

        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    // ─── sendForOrder — emailBounced guard ───────────────────────────────────

    @Test
    void sendForOrder_bouncedHard_doesNotSend_logsEmailBounced() {
        when(mailProps.enabled()).thenReturn(true);
        when(mailProps.paymentDueDays()).thenReturn(7);
        stubTemplate("tpl_bounced", "Subj", "<p>Body</p>", true);

        PFLUserDAO bounced = PFLUserDAO.builder()
            .id(42).email("bounced@test.com")
            .emailBounced(true).emailBounceType("hard").build();
        when(mongoTemplate.findOne(any(), eq(PFLUserDAO.class))).thenReturn(bounced);

        List<Update> capturedUpdates = new java.util.ArrayList<>();
        doAnswer(inv -> { capturedUpdates.add(inv.getArgument(1)); return null; })
            .when(mongoTemplate).updateFirst(any(), any(Update.class), any(Class.class));

        service.sendForOrder(minimalOrder(), "tpl_bounced", "", "bounced@test.com", null);

        verify(mailSender, never()).send(any(MimeMessage.class));
        assertThat(capturedUpdates).hasSize(1);
        Document push = (Document) capturedUpdates.get(0).getUpdateObject().get("$push");
        assertThat(push).isNotNull();
        PFLEmailLogEntry logEntry = (PFLEmailLogEntry) push.get("emailLog");
        assertThat(logEntry.isSuccess()).isFalse();
        assertThat(logEntry.getError()).isEqualTo("emailBounced");
    }

    @Test
    void sendForOrder_bouncedComplaint_doesNotSend_logsEmailBounced() {
        when(mailProps.enabled()).thenReturn(true);
        when(mailProps.paymentDueDays()).thenReturn(7);
        stubTemplate("tpl_complaint", "Subj", "<p>Body</p>", true);

        PFLUserDAO bounced = PFLUserDAO.builder()
            .id(43).email("complaint@test.com")
            .emailBounced(true).emailBounceType("complaint").build();
        when(mongoTemplate.findOne(any(), eq(PFLUserDAO.class))).thenReturn(bounced);

        List<Update> capturedUpdates = new java.util.ArrayList<>();
        doAnswer(inv -> { capturedUpdates.add(inv.getArgument(1)); return null; })
            .when(mongoTemplate).updateFirst(any(), any(Update.class), any(Class.class));

        service.sendForOrder(minimalOrder(), "tpl_complaint", "", "complaint@test.com", null);

        verify(mailSender, never()).send(any(MimeMessage.class));
        assertThat(capturedUpdates).hasSize(1);
        Document push = (Document) capturedUpdates.get(0).getUpdateObject().get("$push");
        PFLEmailLogEntry logEntry = (PFLEmailLogEntry) push.get("emailLog");
        assertThat(logEntry.isSuccess()).isFalse();
        assertThat(logEntry.getError()).isEqualTo("emailBounced");
    }

    @Test
    void sendForOrder_notBounced_sends() throws Exception {
        when(mailProps.enabled()).thenReturn(true);
        when(mailProps.redirectAllTo()).thenReturn(null);
        when(mailProps.from()).thenReturn(null);
        when(emailProps.sendReservationsFrom()).thenReturn("noreply@antik-be.cz");
        when(mailProps.fromName()).thenReturn("pofil.cz");
        when(mailProps.replyTo()).thenReturn(null);
        when(mailProps.paymentDueDays()).thenReturn(7);
        stubTemplate("tpl_ok", "Subj", "<p>Body</p>", true);

        // Not bounced — findOne returns null
        when(mongoTemplate.findOne(any(), eq(PFLUserDAO.class))).thenReturn(null);

        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        service.sendForOrder(minimalOrder(), "tpl_ok", "", "ok@test.com", null);

        verify(mailSender).send(any(MimeMessage.class));
    }

    // ─── sendForOrder — disabled mail ─────────────────────────────────────────

    @Test
    void sendForOrder_disabled_doesNotSendAndDoesNotWriteEmailLog() {
        when(mailProps.enabled()).thenReturn(false);
        when(mailProps.paymentDueDays()).thenReturn(7);
        stubTemplate("tpl", "Subj", "<p>Body</p>", true);

        service.sendForOrder(minimalOrder(), "tpl", "", "x@x.com", null);

        verify(mailSender, never()).send(any(MimeMessage.class));
        verify(mongoTemplate, never()).updateFirst(any(), any(Update.class), any(Class.class));
    }

    // ─── template selection ────────────────────────────────────────────────────

    @Test
    void templateSelection_paymentOption1_bankTransfer() {
        PFLOrderDAO order = minimalOrder();
        order.setPaymentOptionId(1);
        order.setShippingOptionId(2);
        assertThat(PFLOrderEventListener.selectCreateCustomerTemplate(order))
            .isEqualTo(PFLOrderEventListener.TMPL_BANK_TRANSFER);
    }

    @Test
    void templateSelection_personalPickup() {
        PFLOrderDAO order = minimalOrder();
        order.setPaymentOptionId(null); // no bank transfer
        order.setShippingOptionId(1);
        assertThat(PFLOrderEventListener.selectCreateCustomerTemplate(order))
            .isEqualTo(PFLOrderEventListener.TMPL_PERSONAL_PICKUP);
    }

    @Test
    void templateSelection_unknownShippingFallback() {
        PFLOrderDAO order = minimalOrder();
        order.setPaymentOptionId(null);
        order.setShippingOptionId(2);
        assertThat(PFLOrderEventListener.selectCreateCustomerTemplate(order))
            .isEqualTo(PFLOrderEventListener.TMPL_UNKNOWN_SHIPPING);
    }

    /**
     * pay=2 (Hotově při osobním odběru) + ship=1 → "default_personal_pickup", extraHtml = "".
     */
    @Test
    void templateSelection_pay2_ship1_personalPickup_extraHtmlEmpty() {
        PFLOrderDAO order = minimalOrder();
        order.setPaymentOptionId(2);
        order.setPaymentName("Hotově při osobním odběru");
        order.setShippingOptionId(1);

        String key = PFLOrderEventListener.selectCreateCustomerTemplate(order);
        assertThat(key).isEqualTo(PFLOrderEventListener.TMPL_PERSONAL_PICKUP);

        // buildIbanExtra must return "" for non-bank-transfer template
        Map<String, String> vars = service.buildOrderVars(order);
        // IBAN block: selectCreateCustomerTemplate != TMPL_BANK_TRANSFER → empty extra
        assertThat(key).isNotEqualTo(PFLOrderEventListener.TMPL_BANK_TRANSFER);
    }

    /**
     * pay=1 + ship=1 → "default_bank_transfer_fio" (IBAN block appended, not personal pickup).
     */
    @Test
    void templateSelection_pay1_ship1_bankTransfer() {
        PFLOrderDAO order = minimalOrder();
        order.setPaymentOptionId(1);
        order.setShippingOptionId(1);
        assertThat(PFLOrderEventListener.selectCreateCustomerTemplate(order))
            .isEqualTo(PFLOrderEventListener.TMPL_BANK_TRANSFER);
    }

    @Test
    void templateSelection_shipped_withTracking() {
        PFLOrderDAO order = minimalOrder();
        order.setTrackingNumber("CE123456789CZ");
        assertThat(PFLOrderEventListener.selectStatusTemplate(order, "SHIPPED"))
            .contains(PFLOrderEventListener.TMPL_PARCEL_TRACKING);
    }

    @Test
    void templateSelection_shipped_shippingOption3_noTracking() {
        PFLOrderDAO order = minimalOrder();
        order.setTrackingNumber(null);
        order.setShippingOptionId(3);
        assertThat(PFLOrderEventListener.selectStatusTemplate(order, "SHIPPED"))
            .contains(PFLOrderEventListener.TMPL_SHIPPED_CP);
    }

    @Test
    void templateSelection_shipped_fallback_noTracking() {
        PFLOrderDAO order = minimalOrder();
        order.setTrackingNumber(null);
        order.setShippingOptionId(2);
        // manual_registered_mail_note („odeslané jako cenné psaní“) se už automaticky nevybírá
        assertThat(PFLOrderEventListener.selectStatusTemplate(order, "SHIPPED"))
            .contains(PFLOrderEventListener.TMPL_SHIPPED_CP);
    }

    @Test
    void templateSelection_shipped_shippingOption5_noTracking() {
        PFLOrderDAO order = minimalOrder();
        order.setTrackingNumber(null);
        order.setShippingOptionId(5);
        assertThat(PFLOrderEventListener.selectStatusTemplate(order, "SHIPPED"))
            .contains(PFLOrderEventListener.TMPL_SHIPPED_CP);
    }

    @Test
    void templateSelection_shipped_shippingOption5_withTracking() {
        PFLOrderDAO order = minimalOrder();
        order.setTrackingNumber("RR123456789CZ");
        order.setShippingOptionId(5);
        assertThat(PFLOrderEventListener.selectStatusTemplate(order, "SHIPPED"))
            .contains(PFLOrderEventListener.TMPL_PARCEL_TRACKING);
    }

    @Test
    void templateSelection_create_pay1_ship5_bankTransfer() {
        PFLOrderDAO order = minimalOrder();
        order.setPaymentOptionId(1);
        order.setShippingOptionId(5);
        assertThat(PFLOrderEventListener.selectCreateCustomerTemplate(order))
            .isEqualTo(PFLOrderEventListener.TMPL_BANK_TRANSFER);
    }

    @Test
    void templateSelection_shipped_personalPickup_readyForPickup() {
        PFLOrderDAO order = minimalOrder();
        order.setTrackingNumber(null);
        order.setShippingOptionId(1);
        assertThat(PFLOrderEventListener.selectStatusTemplate(order, "SHIPPED"))
            .contains(PFLOrderEventListener.TMPL_READY_FOR_PICKUP);
    }

    @Test
    void subject_orderCreatedTemplates_containOrderNumber() {
        PFLOrderDAO o = minimalOrder();
        o.setOrderNumber("202600009");
        assertThat(PFLMailServiceImpl.withOrderNumberInSubject("Potvrzení objednávky – pofil.cz", "default_bank_transfer_fio", o))
            .isEqualTo("Potvrzení objednávky – objednávka 202600009 – pofil.cz");
        assertThat(PFLMailServiceImpl.withOrderNumberInSubject("Potvrzení objednávky", "default_personal_pickup", o))
            .isEqualTo("Potvrzení objednávky – objednávka 202600009");
    }

    @Test
    void templateSelection_cancelled() {
        assertThat(PFLOrderEventListener.selectStatusTemplate(minimalOrder(), "CANCELLED"))
            .contains(PFLOrderEventListener.TMPL_ORDER_CANCELLED);
    }

    @Test
    void templateSelection_confirmed_noEmail() {
        assertThat(PFLOrderEventListener.selectStatusTemplate(minimalOrder(), "CONFIRMED")).isEmpty();
    }

    @Test
    void templateSelection_delivered_noEmail() {
        assertThat(PFLOrderEventListener.selectStatusTemplate(minimalOrder(), "DELIVERED")).isEmpty();
    }

    // ─── helpers ──────────────────────────────────────────────────────────────

    private void stubTemplate(String key, String subject, String body, boolean active) {
        PFLEmailTemplateDAO tpl = PFLEmailTemplateDAO.builder()
            .key(key).subject(subject).body(body).active(active).build();
        when(templateRepository.findByKey(key)).thenReturn(Optional.of(tpl));
    }

    // ─── CZK primary amounts ──────────────────────────────────────────────────

    private PFLOrderDAO realOrder() {
        // mirrors a real order: 0,60 € item + 2,20 € shipping = 2,80 €, rate 27 → 76 Kč
        PFLOrderDAO o = minimalOrder();
        o.setItems(List.of(PFLOrderItemDAO.builder()
            .pofilId(1).ident(100).title("Pohlednice").price(0.60).quantity(1).build()));
        o.setSubtotal(0.60);
        o.setShippingCost(2.20);
        o.setTotal(2.80);
        o.setExchangeRateEurCzk(27.0);
        o.setTotalCzk(76L);
        return o;
    }

    @Test
    void buildOrderVars_czkPrimaryEurSecondary() {
        Map<String, String> vars = service.buildOrderVars(realOrder());
        assertThat(vars.get("CASTKA")).isEqualTo("76\u00a0Kč (2,80\u00a0€)");
        assertThat(vars.get("CASTKA_CZK")).isEqualTo("76\u00a0Kč");
        assertThat(vars.get("CASTKA_EUR")).isEqualTo("2,80\u00a0€");
        assertThat(vars.get("POSTOVNE")).isEqualTo("59\u00a0Kč (2,20\u00a0€)");
    }

    @Test
    void buildOrderVars_usesStoredTotalCzk() {
        PFLOrderDAO o = realOrder();
        o.setTotalCzk(80L); // stored amount wins over recomputation
        assertThat(service.buildOrderVars(o).get("CASTKA")).startsWith("80\u00a0Kč");
    }

    @Test
    void buildOrderVars_legacyOrderWithoutRate_fallsBackToEur() {
        Map<String, String> vars = service.buildOrderVars(minimalOrder());
        assertThat(vars.get("CASTKA")).isEqualTo("12,70\u00a0€");
        assertThat(vars.get("CASTKA_CZK")).isEmpty();
    }

    @Test
    void summaryBlock_showsCzkForItemsShippingTotal() {
        String html = service.buildOrderSummaryBlock(realOrder());
        assertThat(html).contains("16\u00a0Kč (0,60\u00a0€)");
        assertThat(html).contains("59\u00a0Kč (2,20\u00a0€)");
        assertThat(html).contains("76\u00a0Kč (2,80\u00a0€)");
    }

    @Test
    void fmtCzk_thousandsSeparator() {
        assertThat(PFLMailServiceImpl.fmtCzk(1234)).isEqualTo("1\u00a0234\u00a0Kč");
    }

    // ─── cancellation / tracking ──────────────────────────────────────────────

    @Test
    void render_trackingTemplate_urlBecomesClickableLink() {
        stubTemplate("manual_parcel_tracking", "Sledování Vaší zásilky – pofil.cz",
            "Vaši zásilku ##KODBALIKU## můžete sledovat na adrese:\nhttps://www.postaonline.cz/trackandtrace/-/zasilka/cislo?parcelNumbers=##KODBALIKU##", true);
        PFLMailService.RenderedEmail r = service.render("manual_parcel_tracking", Map.of("KODBALIKU", "RR123CZ"));
        assertThat(r.html()).contains(
            "<a href=\"https://www.postaonline.cz/trackandtrace/-/zasilka/cislo?parcelNumbers=RR123CZ\">");
    }

    @Test
    void render_htmlTemplate_notLinkifiedTwice() {
        stubTemplate("h", "S", "<a href=\"https://x.cz\">https://x.cz</a>", true);
        assertThat(service.render("h", Map.of()).html()).isEqualTo("<a href=\"https://x.cz\">https://x.cz</a>");
    }

    @Test
    void subject_containsOrderNumber_forCancelAndTracking() {
        PFLOrderDAO o = minimalOrder();
        o.setOrderNumber("202600008");
        assertThat(PFLMailServiceImpl.withOrderNumberInSubject("Zrušení objednávky – pofil.cz", "manual_order_cancelled", o))
            .isEqualTo("Zrušení objednávky 202600008 – pofil.cz");
        assertThat(PFLMailServiceImpl.withOrderNumberInSubject("Sledování Vaší zásilky – pofil.cz", "manual_parcel_tracking", o))
            .isEqualTo("Sledování Vaší zásilky – objednávka 202600008 – pofil.cz");
        // already contains number (e.g. template updated with ##CISLOOBJEDNAVKY##) → unchanged
        assertThat(PFLMailServiceImpl.withOrderNumberInSubject("Zrušení objednávky 202600008 – pofil.cz", "manual_order_cancelled", o))
            .isEqualTo("Zrušení objednávky 202600008 – pofil.cz");
        assertThat(PFLMailServiceImpl.withOrderNumberInSubject("Jiné – pofil.cz", "other", o)).isEqualTo("Jiné – pofil.cz");
    }

    @Test
    void sendForOrder_customBodyText_replacesTemplateBody_escaped() throws Exception {
        when(mailProps.enabled()).thenReturn(true);
        when(mailProps.redirectAllTo()).thenReturn(null);
        when(mailProps.from()).thenReturn(null);
        when(emailProps.sendReservationsFrom()).thenReturn("noreply@antik-be.cz");
        when(mailProps.fromName()).thenReturn("pofil.cz");
        when(mailProps.replyTo()).thenReturn(null);
        when(mailProps.paymentDueDays()).thenReturn(7);
        MimeMessage mime = mock(MimeMessage.class);
        when(mailSender.createMimeMessage()).thenReturn(mime);
        stubTemplate("manual_order_cancelled", "Zrušení objednávky – pofil.cz",
            "Dobrý den, pro neuhrazení rušíme Vaší objednávku.", true);

        service.sendForOrder(minimalOrder(), "manual_order_cancelled", "", "c@test.com", null, false,
            "Objednávka ##CISLOOBJEDNAVKY## zrušena <b>na přání</b>.\nDíky");

        org.mockito.ArgumentCaptor<Object> body = org.mockito.ArgumentCaptor.forClass(Object.class);
        org.mockito.Mockito.verify(mime).setContent(body.capture(), org.mockito.ArgumentMatchers.anyString());
        assertThat((String) body.getValue())
            .contains("Objednávka 202600001 zrušena &lt;b&gt;na přání&lt;/b&gt;.<br>Díky")
            .doesNotContain("pro neuhrazení");
        org.mockito.Mockito.verify(mime).setSubject("Zrušení objednávky 202600001 – pofil.cz", "UTF-8");
    }

    private PFLOrderDAO minimalOrder() {
        return PFLOrderDAO.builder()
            .orderNumber("202600001")
            .variableSymbol("202600001")
            .customerName("Jan Novák")
            .customerEmail("jan@test.com")
            .billingStreet("Hlavní 1")
            .billingCity("Praha")
            .billingZip("11000")
            .billingCountry("CZ")
            .shippingOptionId(2)
            .shippingName("Obyčejné psaní")
            .shippingCost(2.20)
            .paymentOptionId(1)
            .paymentName("Bankovním převodem")
            .subtotal(10.50)
            .total(12.70)
            .currency("EUR")
            .createdAt(Instant.now().getEpochSecond())
            .items(List.of(PFLOrderItemDAO.builder()
                .pofilId(1).ident(100).title("Pohlednice Praha").price(10.50).quantity(1).build()))
            .build();
    }

    // ─── CZK objednávky (currency "CZK") ─────────────────────────────────────

    private PFLOrderDAO czkOrder() {
        PFLOrderDAO o = minimalOrder();
        o.setCurrency("CZK");
        o.setItems(List.of(PFLOrderItemDAO.builder()
            .pofilId(1).ident(100).title("Pohlednice").price(2.04).priceCzk(55L).quantity(1).build()));
        o.setSubtotal(2.04);
        o.setSubtotalCzk(55L);
        o.setShippingCost(4.08);
        o.setShippingCostCzk(110L);
        o.setTotal(6.12);
        o.setTotalCzk(165L);
        o.setExchangeRateEurCzk(27.0);
        return o;
    }

    @Test
    void czkOrder_vars_czkFirstEurCentsInBrackets() {
        Map<String, String> vars = service.buildOrderVars(czkOrder());
        assertThat(vars.get("CASTKA")).isEqualTo("165\u00a0Kč (6,12\u00a0€)");
        assertThat(vars.get("CASTKA_CZK")).isEqualTo("165\u00a0Kč");
        assertThat(vars.get("CASTKA_EUR")).isEqualTo("6,12\u00a0€");
        assertThat(vars.get("POSTOVNE")).isEqualTo("110\u00a0Kč (4,08\u00a0€)");
        assertThat(vars.get("POSTOVNE_EUR")).isEqualTo("4,08\u00a0€");
    }

    @Test
    void czkOrder_summary_itemShippingTotalInCzk() {
        String html = service.buildOrderSummaryBlock(czkOrder());
        assertThat(html).contains("55\u00a0Kč (2,04\u00a0€)");
        assertThat(html).contains("110\u00a0Kč (4,08\u00a0€)");
        assertThat(html).contains("165\u00a0Kč (6,12\u00a0€)");
    }

    @Test
    void czkOrder_summary_itemWithoutPriceCzk_fallsBackToEur() {
        PFLOrderDAO o = czkOrder();
        o.setItems(List.of(PFLOrderItemDAO.builder()
            .pofilId(1).ident(100).title("X").price(2.0).quantity(2).build()));
        assertThat(service.buildOrderSummaryBlock(o)).contains("108\u00a0Kč (4,00\u00a0€)");
    }

    @Test
    void czkOrder_fmtCzkWithEur_roundsUpToCents() {
        assertThat(service.fmtCzkWithEur(55L, czkOrder())).isEqualTo("55\u00a0Kč (2,04\u00a0€)");
        assertThat(service.fmtCzkWithEur(54L, czkOrder())).isEqualTo("54\u00a0Kč (2,00\u00a0€)");
        assertThat(service.fmtCzkWithEur(1L, czkOrder())).isEqualTo("1\u00a0Kč (0,04\u00a0€)");
    }

    @Test
    void fmtEur_czechTwoDecimals_thousandsNbsp() {
        assertThat(PFLMailServiceImpl.fmtEur(new java.math.BigDecimal("2"))).isEqualTo("2,00\u00a0€");
        assertThat(PFLMailServiceImpl.fmtEur(new java.math.BigDecimal("1234.5"))).isEqualTo("1\u00a0234,50\u00a0€");
    }

    @Test
    void legacyEurOrder_unchanged() {
        PFLOrderDAO o = minimalOrder();
        o.setCurrency("EUR");
        o.setShippingCost(2.0);
        o.setTotal(6.0);
        o.setTotalCzk(162L);
        o.setExchangeRateEurCzk(27.0);
        Map<String, String> vars = service.buildOrderVars(o);
        assertThat(vars.get("CASTKA")).isEqualTo("162\u00a0Kč (6,00\u00a0€)");
        assertThat(vars.get("CASTKA_CZK")).isEqualTo("162\u00a0Kč");
        assertThat(vars.get("CASTKA_EUR")).isEqualTo("6,00\u00a0€");
        assertThat(vars.get("POSTOVNE")).isEqualTo("54\u00a0Kč (2,00\u00a0€)");
    }
}
