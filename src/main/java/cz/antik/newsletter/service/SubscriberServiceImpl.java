package cz.antik.newsletter.service;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class SubscriberServiceImpl implements SubscriberService {

    private SubscriberRepository subscriberRepository;

    private ModelMapper modelMapper;

    public SubscriberServiceImpl(SubscriberRepository subscriberRepository, ModelMapper modelMapper) {
        this.subscriberRepository = subscriberRepository;
        this.modelMapper = modelMapper;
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

    @Override
    public SubscriberDTO updateSubscriber(String id, SubscriberDTO subscriberDTO) {
        Optional<SubscriberDAO> subscriberDAO = subscriberRepository.findById(id);
        if(subscriberDAO.isPresent()) {
            subscriberDAO.get().setSubscribedCategories(subscriberDTO.getSubscribedCategories());
            subscriberRepository.save(subscriberDAO.get());
        } else {
            throw new ApiException(HttpStatus.NOT_FOUND, "Subscriber with this id not found");
        }
        return convertEntityToDTO(subscriberDAO.get());
    }

    private SubscriberDTO convertEntityToDTO(SubscriberDAO subscriberDAO) {
        SubscriberDTO dto = modelMapper.map(subscriberDAO, SubscriberDTO.class);
        return dto;
    }

}
