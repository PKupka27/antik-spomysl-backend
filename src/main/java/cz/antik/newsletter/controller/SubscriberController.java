package cz.antik.newsletter.controller;

import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;
import cz.antik.newsletter.service.EmailService;
import cz.antik.newsletter.service.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/subscribers")
public class SubscriberController {

    EmailService emailService;

    ProductService productService;

    SubscriberRepository subscriberRepository;

    public SubscriberController(EmailService emailService, ProductService productService, SubscriberRepository subscriberRepository) {
        this.emailService = emailService;
        this.productService = productService;
        this.subscriberRepository = subscriberRepository;
    }

    @PostMapping
    public SubscriberDTO addEmail(@RequestBody SubscriberDTO subscriberDTO) {
        return emailService.addNewEmail(subscriberDTO);
    }

    @DeleteMapping
    public void deleteAllSubscribers() {
        subscriberRepository.deleteAll();
    }

    @GetMapping
    public List<SubscriberDAO> getAllSubscribers() {
        return subscriberRepository.findAll();
    }
}
