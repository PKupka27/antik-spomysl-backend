package cz.antik.newsletter.service;

import cz.antik.newsletter.model.SubscriberDTO;

import java.util.List;

public interface SubscriberService {

    SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO);

    SubscriberDTO setCategories(String email, List<String> subscriberDTO);

    void deleteSubscriberByEmail(String email);

}
