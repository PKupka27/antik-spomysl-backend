package cz.antik.newsletter.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.mail.MessagingException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Component
@ConditionalOnProperty(name = "application.environment", havingValue = "prod")
public class ScheduledJob {

    Logger logger = LoggerFactory.getLogger(ScheduledJob.class);

    private final EmailService emailService;

    private final ProductService productService;

    private final ReservationService reservationService;

    @Autowired
    public ScheduledJob(EmailService emailService, ProductService productService, ReservationService reservationService) {
        this.emailService = emailService;
        this.productService = productService;
        this.reservationService = reservationService;
    }

    @Scheduled(fixedRate = 30000)
    public void performScheduledTask() {
        logger.info("Test job");
        System.out.println("Test job");
    }

    @Scheduled(cron = "0 0 8 * * FRI")
    public void scheduleTaskUsingCronExpression() throws MessagingException {
        emailService.sendEmails();
    }

    @Scheduled(cron = "0 0 8 * * FRI")
    public void scheduleSendSoldProducts() {
        emailService.sendSoldProductsEmail();
    }

    @Scheduled(cron = "0 0 8 * * SUN")
    public void scheduleConvertingSoldProducts() {
        productService.convertSoldProducts();
    }

    @Scheduled(cron = "0 0 8 * * *")
    public void remindReservationExpiration() {
        reservationService.checkExpirationComingReservations();
    }

}
