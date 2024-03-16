package cz.antik.newsletter.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.mail.MessagingException;

@Component
public class ScheduledJob {
    @Autowired
    EmailService emailService;

    @Scheduled(cron = "0 0 7 * * FRI")
    public void scheduleTaskUsingCronExpression() throws MessagingException {
        emailService.sendEmails();
    }

    @Scheduled(cron = "0 0 8 * * FRI")
    public void scheduleSendSoldProducts() {
        emailService.sendSoldProductsEmail();
    }
}
