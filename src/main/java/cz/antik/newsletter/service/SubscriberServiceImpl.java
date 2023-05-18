package cz.antik.newsletter.service;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class SubscriberServiceImpl implements SubscriberService {

    private SubscriberRepository subscriberRepository;

    public SubscriberServiceImpl(SubscriberRepository subscriberRepository) {
        this.subscriberRepository = subscriberRepository;
    }

    @Override
    public SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO) {
        if(subscriberRepository.findByEmail(subscriberDTO.getEmail().toLowerCase()).isEmpty()) {
            SubscriberDAO subscriberDAO = new SubscriberDAO();
            subscriberDAO.setEmail(subscriberDTO.getEmail().toLowerCase());
            subscriberDAO.setSubscribedCategories(subscriberDTO.getSubscribedCategories());
            subscriberDAO = subscriberRepository.save(subscriberDAO);
            subscriberDTO.setEmail(subscriberDAO.getEmail());
            return subscriberDTO;
        } else {
            throw new ApiException(HttpStatus.CONFLICT, "Na tento email již jsou novinky zasílány");
        }
    }
}
