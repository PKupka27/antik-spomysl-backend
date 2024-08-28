package cz.antik.newsletter.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.mail.MessagingException;

@Component
@Profile("admin")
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

    @PostConstruct
    public void init() {
        logger.info("ScheduledJob initialized with profile: prod");
    }

    @Scheduled(fixedRate = 300000)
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
