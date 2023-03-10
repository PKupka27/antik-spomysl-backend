package cz.antik.newsletter;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.service.EmailService;
import cz.antik.newsletter.service.ProductService;
import jakarta.mail.MessagingException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class EmailController {


    @Autowired
    EmailService emailService;

    @Autowired
    ProductService productService;

    @Autowired
    ProductRepository productRepository;
    @GetMapping("/email")
    public String sendEmail() throws MessagingException {
//        productService.getNewProducts();
        emailService.sendSimpleMessage("pkupka27@gmail.com", "subject", "Ahoj" );

//        productRepository.deleteAll();
        return "Hello";
    }

    @PostMapping("/subscriber")
    public SubscriberDTO addEmail(@RequestBody SubscriberDTO subscriberDTO) throws MessagingException {
        return emailService.addNewEmail(subscriberDTO);
    }

    @PostMapping("/products")
    public List<Product> addNewProducts(@RequestBody List<Product> products) throws MessagingException {
        return productService.addNewProducts(products);
    }

}
