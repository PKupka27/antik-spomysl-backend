package cz.antik.newsletter.service.antik;

import java.util.List;

import cz.antik.newsletter.model.Question;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.Registration;
import cz.antik.newsletter.model.antik.Reservation;
import cz.antik.newsletter.model.antik.SubscriberDTO;

import jakarta.mail.MessagingException;

public interface EmailService {
    void sendEmails() throws MessagingException;

    void sendQuestionEmail(Question question);

    Reservation sendReservationEmail(Reservation reservation);

    void sendRegistrationEmail(Registration registration);

    void sendSoldProductsEmail();

    void sendReservationCreationConfirmationEmail(String email, List<Product> products);

    void sendSubscriptionConfirmationEmail(String email);

    void sendReservationConfirmationEmail(Reservation reservation);
    void sendReservationExpirationReminderEmail(String email, List<Product> products);
    void sendPaymentInfoEmail(Reservation reservation);
    void sendReservationCancelledEmail(String email, List<Product> products);
    void sendProductsNotAvailableEmail(Reservation reservation);

    SubscriberDTO newSubscriberRequest(SubscriberDTO subscriberDTO) throws MessagingException;

    void sendRentalReservationConfirmed(String email);


}