package cz.antik.newsletter.service;

import cz.antik.newsletter.model.SubscriberDTO;
import jakarta.mail.MessagingException;

public interface EmailService {
    void sendEmails() throws MessagingException;

    SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO);

    SubscriberDTO newSubscriberRequest(SubscriberDTO subscriberDTO) throws MessagingException;
}
