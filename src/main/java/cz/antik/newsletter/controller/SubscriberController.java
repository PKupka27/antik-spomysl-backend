package cz.antik.newsletter.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.service.EmailService;
import cz.antik.newsletter.service.ProductService;
import cz.antik.newsletter.service.SubscriberService;

import jakarta.mail.MessagingException;

@RestController
@RequestMapping("/subscribers")
public class SubscriberController extends BaseController {

    ProductService productService;
    EmailService emailService;
    SubscriberService subscriberService;

    public SubscriberController(ProductService productService, EmailService emailService, SubscriberService subscriberService) {
        this.productService = productService;
        this.emailService = emailService;
        this.subscriberService = subscriberService;
    }

    @PostMapping
    public SubscriberDTO addEmail(@RequestBody SubscriberDTO subscriberDTO) throws MessagingException {
        return emailService.newSubscriberRequest(subscriberDTO);
    }

    @PatchMapping("/{email}")
    public SubscriberDTO patchSubscriber(@PathVariable String email, @RequestBody List<String> categories) {
        return subscriberService.setCategories(email, categories);
    }

    @DeleteMapping("/{email}")
    public void deleteSubscriptionByEmail(@PathVariable String email) {
        subscriberService.deleteSubscriberByEmail(email);
    }

    @GetMapping
    public List<SubscriberDAO> getAllSubscribers() {
        return subscriberService.findAll();
    }

    @PostMapping("/category")
    public List<Product> getProductsOfSubscriber(@RequestBody SubscriberDTO subscriberDTO) {
        return subscriberService.getProductsOfSubscriber(subscriberDTO);
    }

    @PostMapping("/confirmation")
    public SubscriberDTO confirmEmail(@RequestBody SubscriberDTO subscriberDTO) {
        return subscriberService.addNewEmail(subscriberDTO);
    }
}
