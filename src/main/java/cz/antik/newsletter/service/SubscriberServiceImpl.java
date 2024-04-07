package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;

@Service
public class SubscriberServiceImpl implements SubscriberService {

    private SubscriberRepository subscriberRepository;

    private ProductService productService;

    private ModelMapper modelMapper;

    private EmailService emailService;

    public SubscriberServiceImpl(SubscriberRepository subscriberRepository, ProductService productService, ModelMapper modelMapper, EmailService emailService) {
        this.subscriberRepository = subscriberRepository;
        this.productService = productService;
        this.modelMapper = modelMapper;
        this.emailService = emailService;
    }

    @Override
    public SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO) {
        if (subscriberRepository.findByEmail(subscriberDTO.getEmail().toLowerCase()).isEmpty()) {
            SubscriberDAO subscriberDAO = new SubscriberDAO();
            subscriberDAO.setEmail(subscriberDTO.getEmail().toLowerCase());
            subscriberDAO.setSubscribedCategories(subscriberDTO.getSubscribedCategories());
            subscriberDAO = subscriberRepository.save(subscriberDAO);
            emailService.sendSubscriptionConfirmationEmail(subscriberDAO.getEmail());
            subscriberDTO.setEmail(subscriberDAO.getEmail());
            return subscriberDTO;
        } else {
            throw new ApiException(HttpStatus.CONFLICT, "Na tento email již jsou novinky zasílány");
        }
    }

    @Override
    public SubscriberDTO setCategories(String email, List<String> categories) {
        Optional<SubscriberDAO> subscriberDAO = subscriberRepository.findByEmail(email);
        if (subscriberDAO.isPresent()) {
            subscriberDAO.get().setSubscribedCategories(categories);
            subscriberRepository.save(subscriberDAO.get());
        } else {
            throw new ApiException(HttpStatus.NOT_FOUND, "Odběratel s tímto emailem ještě neexistuje, zaregistrujte se na stánkách antik-spomysl.cz");
        }
        return convertEntityToDTO(subscriberDAO.get());
    }

    @Override
    public void deleteSubscriberByEmail(String email) {
        Optional<SubscriberDAO> subscriberDAO = subscriberRepository.findByEmail(email);
        if (subscriberDAO.isPresent()) {
            subscriberRepository.delete(subscriberDAO.get());
        } else {
            throw new ApiException(HttpStatus.NOT_FOUND, "Subscriber with this email not found");
        }
    }

    @Override
    public void deleteAll() {
        subscriberRepository.deleteAll();
    }

    @Override
    public List<SubscriberDAO> findAll() {
        return subscriberRepository.findAll();
    }

    @Override
    public List<Product> getProductsOfSubscriber(SubscriberDTO subscriberDTO) {
        return subscriberRepository.findByEmail(subscriberDTO.getEmail()).get().getSubscribedCategories()
            .stream()
            .flatMap(c -> productService.findProductByCategory(c).stream())
            .collect(Collectors.toList());
    }

    private SubscriberDTO convertEntityToDTO(SubscriberDAO subscriberDAO) {
        SubscriberDTO dto = modelMapper.map(subscriberDAO, SubscriberDTO.class);
        return dto;
    }

}
