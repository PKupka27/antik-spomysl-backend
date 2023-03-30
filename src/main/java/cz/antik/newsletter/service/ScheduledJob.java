package cz.antik.newsletter.service;

import jakarta.mail.MessagingException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ScheduledJob {
    @Autowired
    EmailService emailService;

    @Scheduled(cron = "0 0 8 * * FRI")
    public void scheduleTaskUsingCronExpression() throws MessagingException {
        emailService.sendSimpleMessage();
    }
}
