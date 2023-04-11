package cz.antik.newsletter.service;

import cz.antik.newsletter.repository.ProductRepository;
import jakarta.mail.MessagingException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ScheduledJob {
    @Autowired
    EmailService emailService;

    @Autowired
    ProductRepository productRepository;

    @Scheduled(cron = "0 0 8 * * FRI")
    public void scheduleTaskUsingCronExpression() throws MessagingException {
        emailService.sendSimpleMessage();
    }

    @Scheduled(cron = "0 0 8 * * SUN")
    public void deleteProductsUsingCronExpression() throws MessagingException {
        productRepository.deleteAll();
    }

    @Scheduled(cron = "0 0 5 * * FRI")
    public void getnewProducts() throws MessagingException {
        // TODO call skript
        // https://www.antik-spomysl.cz/kt-send-products.php
    }
}
