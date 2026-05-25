package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

@ConfigurationProperties("app.email")
@Validated
public record AppEmailProperties(
        @NotBlank String sendTo,
        @NotBlank String marie,
        @NotBlank String sendRegistrationFrom,
        @NotBlank String sendRegistrationForAdminTo,
        @NotBlank String sendReservationsFrom,
        @NotBlank String sendNewsletterFrom,
        @NotBlank String suskaEmail,
        @NotBlank String rentalEmail,
        @NotBlank String accountingEmail,
        @NotBlank String domain
) {}
