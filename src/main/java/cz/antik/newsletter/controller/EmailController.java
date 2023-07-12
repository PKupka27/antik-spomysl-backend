package cz.antik.newsletter.controller;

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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@CrossOrigin(origins = {"http://antik-spomysl-newsletter.s3-website.eu-north-1.amazonaws.com/", "http://localhost:4200"})
public class EmailController {

    @Autowired
    EmailService emailService;

    @Autowired
    ProductService productService;

    @GetMapping("/email")
    public String sendEmail() throws MessagingException {
        emailService.sendEmails();

//        productRepository.deleteAll();
        return LocalDateTime.now().toString();
    }

}
