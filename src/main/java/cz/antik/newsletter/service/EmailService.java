package cz.antik.newsletter.service;

import cz.antik.newsletter.model.SubscriberDTO;
import jakarta.mail.MessagingException;

public interface EmailService {
    void sendSimpleMessage() throws MessagingException;

    SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO);
}
