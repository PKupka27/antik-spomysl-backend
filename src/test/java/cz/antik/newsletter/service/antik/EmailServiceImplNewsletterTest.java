package cz.antik.newsletter.service.antik;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.List;

import cz.antik.newsletter.configuration.AppEmailProperties;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.SubscriberDAO;
import cz.antik.newsletter.repository.SubscriberRepository;

import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EmailServiceImplNewsletterTest {

    @Mock JavaMailSender emailSender;
    @Mock ProductService productService;
    @Mock SubscriberRepository subscriberRepository;
    @Mock ReservationService reservationService;
    @Mock AppEmailProperties appEmailProperties;

    @InjectMocks EmailServiceImpl service;

    @Test
    void sendEmails_bccBatch_hasToBccAndListUnsubscribeHeader() throws Exception {
        // Arrange
        String newsletterFrom = "noreply@antik-be.cz";
        when(appEmailProperties.sendNewsletterFrom()).thenReturn(newsletterFrom);
        when(appEmailProperties.sendReservationsFrom()).thenReturn(newsletterFrom);
        when(appEmailProperties.domain()).thenReturn("https://www.antik-spomysl.cz/products/");

        SubscriberDAO sub1 = new SubscriberDAO("id1", "alice@example.com", null);
        SubscriberDAO sub2 = new SubscriberDAO("id2", "bob@example.com", List.of());
        when(subscriberRepository.findAll()).thenReturn(List.of(sub1, sub2));
        when(productService.getProductForNews()).thenReturn(List.of());

        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(emailSender.createMimeMessage()).thenReturn(mimeMessage);

        // Act
        service.sendEmails();

        // Assert: To: set to sendNewsletterFrom
        ArgumentCaptor<String> toCaptor = ArgumentCaptor.forClass(String.class);
        verify(mimeMessage).setRecipients(
                org.mockito.ArgumentMatchers.eq(Message.RecipientType.TO),
                toCaptor.capture());
        assertThat(toCaptor.getValue()).isEqualTo(newsletterFrom);

        // Assert: BCC set (contains subscriber addresses)
        ArgumentCaptor<String> bccCaptor = ArgumentCaptor.forClass(String.class);
        verify(mimeMessage).setRecipients(
                org.mockito.ArgumentMatchers.eq(Message.RecipientType.BCC),
                bccCaptor.capture());
        assertThat(bccCaptor.getValue()).contains("alice@example.com");
        assertThat(bccCaptor.getValue()).contains("bob@example.com");

        // Assert: List-Unsubscribe header added
        ArgumentCaptor<String> headerNameCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> headerValueCaptor = ArgumentCaptor.forClass(String.class);
        verify(mimeMessage).addHeader(headerNameCaptor.capture(), headerValueCaptor.capture());
        assertThat(headerNameCaptor.getValue()).isEqualTo("List-Unsubscribe");
        assertThat(headerValueCaptor.getValue()).contains(newsletterFrom);
        assertThat(headerValueCaptor.getValue()).contains("unsubscribe");
    }
}
