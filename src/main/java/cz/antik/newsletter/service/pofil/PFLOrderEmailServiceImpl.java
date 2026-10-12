package cz.antik.newsletter.service.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import cz.antik.newsletter.configuration.AppEmailProperties;
import cz.antik.newsletter.model.pofil.dao.PFLEmailTemplateDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.repository.pofil.PFLEmailTemplateRepository;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PFLOrderEmailServiceImpl implements PFLOrderEmailService {

    private static final String CONTENT_TYPE = "text/html; charset=utf-8";
    private static final Logger logger = LoggerFactory.getLogger(PFLOrderEmailServiceImpl.class);

    private final JavaMailSender emailSender;
    private final AppEmailProperties appEmailProperties;
    private final PFLOrderRepository orderRepository;
    private final PFLEmailTemplateRepository templateRepository;

    @Override
    public void sendOrderEmail(String orderNumber, String templateKey) {
        PFLOrderDAO order = orderRepository.findByOrderNumber(orderNumber)
            .orElseThrow(() -> new PFLNotFoundException("Order not found: " + orderNumber));

        PFLEmailTemplateDAO template = templateRepository.findByKey(templateKey)
            .orElseThrow(() -> new IllegalArgumentException("Email template not found: " + templateKey));

        String subject = renderPlaceholders(template.getSubject(), order);
        String body    = renderPlaceholders(template.getBody(), order);

        try {
            MimeMessage message = emailSender.createMimeMessage();
            message.setFrom(appEmailProperties.sendReservationsFrom());
            message.setRecipients(MimeMessage.RecipientType.TO, order.getCustomerEmail());
            message.setSubject(subject);
            message.setContent(body, CONTENT_TYPE);
            emailSender.send(message);
            logger.info("Order email '{}' sent to {} for order {}", templateKey, order.getCustomerEmail(), orderNumber);
        } catch (MessagingException e) {
            logger.error("Error sending order email '{}' for {}: {}", templateKey, orderNumber, e.getMessage());
            throw new RuntimeException("Failed to send email: " + e.getMessage());
        }
    }

    /**
     * Replaces template placeholders with HTML-escaped values from the order.
     * Placeholders: ##VARSYMBOL##, ##CASTKA##, ##POSTOVNE##,
     *               ##DATUMSPLATNOSTI##, ##KODBALIKU##, ##SPLATNOST##
     */
    private String renderPlaceholders(String template, PFLOrderDAO order) {
        if (template == null) return "";
        return template
            .replace("##VARSYMBOL##",       he(order.getVariableSymbol()))
            .replace("##CASTKA##",          he(formatAmount(order.getTotalCzk())))
            .replace("##POSTOVNE##",        he(formatAmount(order.getShippingCost())))
            .replace("##DATUMSPLATNOSTI##", "")   // not yet in order model
            .replace("##KODBALIKU##",       "")   // not yet in order model
            .replace("##SPLATNOST##",       "");  // not yet in order model
    }

    /** HTML-escapes a value; returns empty string for null. */
    private static String he(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value);
    }

    private static String formatAmount(Long czk) {
        return czk == null ? "" : czk + " Kč";
    }

    private static String formatAmount(Double eur) {
        if (eur == null) return "";
        return String.format("%.2f EUR", eur);
    }
}
