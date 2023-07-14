package cz.antik.newsletter.service;

import org.springframework.web.bind.annotation.RequestBody;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;

import java.util.List;

public interface SubscriberService {

    SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO);

    SubscriberDTO setCategories(String email, List<String> subscriberDTO);

    void deleteSubscriberByEmail(String email);

    void deleteAll();

    List<SubscriberDAO> findAll();

    List<Product> getProductsOfSubscriber(SubscriberDTO subscriberDTO);



}
