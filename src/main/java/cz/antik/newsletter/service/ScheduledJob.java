package cz.antik.newsletter.service;

import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.ProductRepository;
import jakarta.mail.MessagingException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class ScheduledJob {
    @Autowired
    EmailService emailService;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    RestTemplate restTemplate;

    @Scheduled(cron = "0 0 7 * * FRI")
    public void scheduleTaskUsingCronExpression() throws MessagingException {
        emailService.sendSimpleMessage();
    }

    @Scheduled(cron = "0 0 1 * * FRI")
    public void deleteProductsUsingCronExpression() {
        productRepository.deleteAll();
    }

    @Scheduled(cron = "0 0 5 * * FRI")
//    @Scheduled(cron = "0 58 10 * * FRI")
    public void getNewProducts() {
        String fooResourceUrl
                = "https://www.antik-spomysl.cz/kt-send-products.php";
        HttpHeaders headers = new HttpHeaders();
        headers.add("user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/54.0.2840.99 Safari/537.36");
        HttpEntity<String> entity = new HttpEntity<String>("parameters", headers);
        if (productRepository.findAll().size() == 0) {
            ResponseEntity<String> rateResponse =
                    restTemplate.exchange(fooResourceUrl,
                            HttpMethod.GET, entity, new ParameterizedTypeReference<String>() {
                            });
        }

    }
}
