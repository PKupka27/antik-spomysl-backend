package cz.antik.newsletter.service;

import cz.antik.newsletter.model.Question;
import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.model.SubscriberDTO;
import jakarta.mail.MessagingException;

public interface EmailService {
    void sendEmails() throws MessagingException;

    SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO);

    void sendQuestionEmail(Question question);

    void sendReservationEmail(Reservation reservation);
}
