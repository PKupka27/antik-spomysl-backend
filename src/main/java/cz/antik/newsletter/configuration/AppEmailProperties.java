package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.email")
public record AppEmailProperties(
        String sendTo,
        String marie,
        String sendRegistrationFrom,
        String sendRegistrationForAdminTo,
        String sendReservationsFrom,
        String sendNewsletterFrom,
        String suskaEmail,
        String rentalEmail,
        String accountingEmail,
        String domain
) {}
