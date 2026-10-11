package cz.antik.newsletter.service.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import cz.antik.newsletter.configuration.AppEmailProperties;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderEmailRequest;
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

    @Override
    public void sendOrderEmail(String orderNumber, PFLOrderEmailRequest request) {
        PFLOrderDAO order = orderRepository.findByOrderNumber(orderNumber)
            .orElseThrow(() -> new RuntimeException("Order not found: " + orderNumber));

        try {
            MimeMessage message = emailSender.createMimeMessage();
            message.setFrom(appEmailProperties.sendReservationsFrom());
            message.setRecipients(MimeMessage.RecipientType.TO, order.getCustomerEmail());
            message.setSubject(request.getSubject());
            message.setContent(request.getBody(), CONTENT_TYPE);
            emailSender.send(message);
            logger.info("Order email sent to {} for order {}", order.getCustomerEmail(), orderNumber);
        } catch (MessagingException e) {
            logger.error("Error sending order email for {}: {}", orderNumber, e.getMessage());
            throw new RuntimeException("Failed to send email: " + e.getMessage());
        }
    }
}
