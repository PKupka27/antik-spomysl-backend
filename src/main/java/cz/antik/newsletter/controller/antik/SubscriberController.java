package cz.antik.newsletter.controller.antik;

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
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.SubscriberDAO;
import cz.antik.newsletter.model.antik.SubscriberDTO;
import cz.antik.newsletter.service.antik.EmailService;
import cz.antik.newsletter.service.antik.ProductService;
import cz.antik.newsletter.service.antik.SubscriberService;

import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/subscribers")
@RequiredArgsConstructor
public class SubscriberController extends BaseController {

    private final ProductService productService;
    private final EmailService emailService;
    private final SubscriberService subscriberService;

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