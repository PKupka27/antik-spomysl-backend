package cz.antik.newsletter;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.repository.SubscriberRepository;
import cz.antik.newsletter.service.EmailService;
import cz.antik.newsletter.service.ProductService;
import jakarta.mail.MessagingException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@RestController
public class EmailController {

    @Autowired
    EmailService emailService;

    @Autowired
    ProductService productService;

//    @Autowired
//    ProductRepository productRepository;

    @Autowired
    SubscriberRepository subscriberRepository;

    @GetMapping("/email")
    public String sendEmail() throws MessagingException {
//        emailService.sendSimpleMessage();

//        productRepository.deleteAll();
        return LocalDateTime.now().toString();
    }

    @PostMapping("/subscribers")
    public SubscriberDTO addEmail(@RequestBody SubscriberDTO subscriberDTO) {
        return emailService.addNewEmail(subscriberDTO);
    }

//    @DeleteMapping("/subscribers")
//    public void deleteAllSubscribers() {
//        subscriberRepository.deleteAll();
//    }

    @GetMapping("/subscribers")
    public List<SubscriberDAO> getAllSubscribers() {
        return subscriberRepository.findAll();
    }

    @PostMapping("/products")
    public List<Product> addNewProducts(@RequestBody List<Product> products) {
        return productService.addNewProducts(products);
    }

//    @DeleteMapping("/products")
//    public void deleteAllProducts() {
//        productRepository.deleteAll();
//    }

//    @GetMapping("/products")
//    public List<ProductDAO> getAllProducts() {
//        return productRepository.findAll();
//    }

    @GetMapping
    public String awsGetDefaultEndpoint() {
        return "Newsletter";
    }

}
