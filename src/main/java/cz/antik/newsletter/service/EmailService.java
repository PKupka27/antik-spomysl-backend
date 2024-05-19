package cz.antik.newsletter.service;

import cz.antik.newsletter.model.Question;
import cz.antik.newsletter.model.Registration;
import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.model.SubscriberDTO;

import jakarta.mail.MessagingException;

public interface EmailService {
    void sendEmails() throws MessagingException;

    void sendQuestionEmail(Question question);

    void sendReservationEmail(Reservation reservation);

    void sendRegistrationEmail(Registration registration);

    void sendSoldProductsEmail();

    void sendReservationCreationConfirmationEmail(String email);

    void sendSubscriptionConfirmationEmail(String email);

    void sendReservationConfirmationEmail(Reservation reservation);

    void sendReservationExpirationReminderEmail(String email);
    void sendPaymentInfoEmail(Reservation reservation);
    void sendReservationCancelledEmail(String email);
    void sendProductsNotAvailableEmail(Reservation reservation);

    SubscriberDTO newSubscriberRequest(SubscriberDTO subscriberDTO) throws MessagingException;

    void sendRentalReservationConfirmed(String email);


}
