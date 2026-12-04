package cz.antik.newsletter.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import cz.antik.newsletter.service.antik.EmailService;
import cz.antik.newsletter.service.antik.ProductService;
import cz.antik.newsletter.service.antik.ReservationService;

import jakarta.annotation.PostConstruct;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;

@Component
@Profile("admin")
@RequiredArgsConstructor
public class ScheduledJob {

    Logger logger = LoggerFactory.getLogger(ScheduledJob.class);

    private final EmailService emailService;

    private final ProductService productService;

    private final ReservationService reservationService;

    private final TranslationService translationService;

    @PostConstruct
    public void init() {
        logger.info("ScheduledJob initialized with profile: prod");
    }

//    @Scheduled(fixedRate = 300000)
//    public void performScheduledTask() {
//        logger.info("Test job");
//        System.out.println("Test job");
//    }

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

//    @Scheduled(cron = "0 0 2 * * SUN")
//    public void scheduledDeleteOldReservations() {
//        reservationService.deleteOldReservations();
//    }

    @Scheduled(cron = "0 0 * * * *")
    public void scheduleTranslations() {
        // každý krok zvlášť – chyba jednoho nesmí shodit druhý
        try {
            int count = translationService.translatePendingProducts();
            if (count > 0) {
                logger.info("Scheduled translation: translated {} product(s).", count);
            }
        } catch (Exception e) {
            logger.error("Scheduled product translation failed: {}", e.getClass().getSimpleName());
        }
        try {
            TranslationService.SeoTranslationRun run = translationService.translatePendingSeo();
            if (run.candidates() > 0) {
                logger.info("Scheduled SEO translation: {}", run);
            }
        } catch (Exception e) {
            logger.error("Scheduled SEO translation failed: {}", e.getClass().getSimpleName());
        }
    }

}