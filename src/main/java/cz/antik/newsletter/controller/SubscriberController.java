package cz.antik.newsletter.controller;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;
import cz.antik.newsletter.service.EmailService;
import cz.antik.newsletter.service.ProductService;
import cz.antik.newsletter.service.SubscriberService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/subscribers")
@CrossOrigin(origins = {"http://antik-spomysl-newsletter.s3-website.eu-north-1.amazonaws.com/", "http://localhost:4200/"})
public class SubscriberController {

    EmailService emailService;

    ProductService productService;

    SubscriberRepository subscriberRepository;

    SubscriberService subscriberService;

    public SubscriberController(EmailService emailService, ProductService productService, SubscriberRepository subscriberRepository,SubscriberService subscriberService) {
        this.emailService = emailService;
        this.productService = productService;
        this.subscriberRepository = subscriberRepository;
        this.subscriberService = subscriberService;
    }

    @PostMapping
    public SubscriberDTO addEmail(@RequestBody SubscriberDTO subscriberDTO) {
        return emailService.addNewEmail(subscriberDTO);
    }

    @PatchMapping("/{email}")
    public SubscriberDTO patchSubscriber(@PathVariable String email, @RequestBody List<String> categories) {
        return subscriberService.setCategories(email, categories);
    }

    @DeleteMapping
    public void deleteAllSubscribers() {
        subscriberRepository.deleteAll();
    }

    @DeleteMapping("/{email}")
    public void deleteSubscriptionByEmail(@PathVariable String email) {
        subscriberService.deleteSubscriberByEmail(email);
    }

    @GetMapping
    @CrossOrigin(origins = "http://localhost:4200")
    public List<SubscriberDAO> getAllSubscribers() {
        return subscriberRepository.findAll();
    }

    @PostMapping ("/category")
    public List<Product> getProcutsOfSubscriber(@RequestBody SubscriberDTO subscriberDTO) {
        return subscriberRepository.findByEmail(subscriberDTO.getEmail()).get().getSubscribedCategories().stream()
            .flatMap(c -> productService.findProductByCategory(c).stream())
            .collect(Collectors.toList());
    }
}
