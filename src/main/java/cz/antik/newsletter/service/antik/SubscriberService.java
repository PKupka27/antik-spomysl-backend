package cz.antik.newsletter.service.antik;

import java.util.List;

import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.SubscriberDAO;
import cz.antik.newsletter.model.antik.SubscriberDTO;


public interface SubscriberService {

    SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO);

    SubscriberDTO setCategories(String email, List<String> subscriberDTO);

    void deleteSubscriberByEmail(String email);

    void deleteAll();

    List<SubscriberDAO> findAll();

    List<Product> getProductsOfSubscriber(SubscriberDTO subscriberDTO);


}