package cz.antik.newsletter.service;

import cz.antik.newsletter.model.SubscriberDTO;

public interface SubscriberService {

    SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO);

    SubscriberDTO updateSubscriber(String id, SubscriberDTO subscriberDTO);
}
