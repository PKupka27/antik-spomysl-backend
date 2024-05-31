package cz.antik.newsletter.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.Question;
import cz.antik.newsletter.model.Registration;
import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.model.ReservationStatus;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import static cz.antik.newsletter.configuration.Constants.*;

@Service
public class EmailServiceImpl implements EmailService {

    private static String NEWSLETTER_TITLE = "Antik Spomyšl Novinky";
    private static String CONTENT_TYPE = "text/html; charset=utf-8";
    private static String RESERVATION_SUBJECT = "ANTIK - SPOMYŠL - rezervace";
    private static String RESERVATION_CREATION_CONFIRMATION_SUBJECT = "Potvrzení o vytvořené rezervaci";
    private static String RENATL_REGISTRATINO_CONFIRMATION_SUBJECT = "Potvrzení o schválené registraci do půjčovny";
    private static String RESERVATION_EXPIRATION_REMINDER_SUBJECT = "Upozornění na brzy končící platnost Vaší rezervace - Nábytek Spomyšl s.r.o.";
    private static String PAYMENT_INFO_SUBJECT = "Platební informace (Payment information) - Nábytek Spomyšl s.r.o.";
    private static String CANCELLED_RESERVATION_SUBJECT = "Zrušení rezervace - Nábytek Spomyšl s.r.o.";
    private static String SUBSCRIPTION_CONFIRMATION_SUBJECT = "Děkujeme za registraci k odběru novinek!";
    private static String RESERVATION_CONFIRMATION_SUBJECT = "Potvrzení rezervace";
    private static String SOLD_PROUCTS_EMAIL_SUBJECT = "Prodané produkty za minulý týden";
    private static String SUBSCRIPTION_CONFIRMATION_EMAIL_SUBJECT = "Potvrzení odběru novinek";

    private static final String PATTERN_FORMAT = "dd.MM.yyyy";


    Logger logger = LoggerFactory.getLogger(EmailServiceImpl.class);

    private JavaMailSender emailSender;

    private ProductService productService;

    private SubscriberRepository subscriberRepository;

    private ReservationService reservationService;

    @Value("${app.email.sendTo}")
    public String emailToSend;

    @Value("${app.email.sendRegistrationFrom}")
    public String sendRegistrationFrom;

    @Value("${app.email.sendReservationsFrom}")
    public String sendReservationsFrom;

    @Value("${app.email.sendNewsletterFrom}")
    public String sendNewsletterFrom;

    @Value("${app.email.suskaEmail}")
    public String suskaEmail;

    @Value("${app.email.sendRegistrationForAdminTo}")
    public String sendRegistrationForAdminTo;

    @Value("${app.email.domain}")
    public String domain;

    public EmailServiceImpl(JavaMailSender emailSender, ProductService productService, SubscriberRepository subscriberRepository,
                            @Lazy ReservationService reservationService) {
        this.emailSender = emailSender;
        this.productService = productService;
        this.subscriberRepository = subscriberRepository;
        this.reservationService = reservationService;
    }

    public void sendQuestionEmail(Question question) {
        try {
            logger.info(String.format("Question sent for product %s from %s", question.getProduct().getCustomId(), question.getEmail()));

            MimeMessage message = emailSender.createMimeMessage();

            String htmlContent = "Jméno: " + question.getName()
                                 + "<br>Email: " + question.getEmail()
                                 + "<br>Telefon: " + question.getPhone()
                                 + "<br>Zpráva: " + question.getMessage()
                                 + "<br>Produkt: "
                                 + "<br><a href=\"" + this.domain
                                 + question.getProduct().getCustomId() + "\" >"
                                 + question.getProduct().getTitle() + " "
                                 + question.getProduct().getCustomId() + "</a>";

            message.setContent(htmlContent, CONTENT_TYPE);

            message.setSubject("ANTIK - SPOMYŠL - vzkaz");

            message.setRecipients(MimeMessage.RecipientType.TO, emailToSend);
            message.setRecipients(MimeMessage.RecipientType.CC, suskaEmail);
            emailSender.send(message);

        } catch (MessagingException e) {
            logger.info("Error when sending reservation for products to admin");
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    @Override
    public void sendReservationEmail(Reservation reservation) {
        logger.info(String.format("Reservation sent for products %s from %s",
                                  reservation.getProducts().stream().map(product -> product.getCustomId()).collect(Collectors.joining(",")),
                                  reservation.getEmail()));

        try {
            MimeMessage message = emailSender.createMimeMessage();

            String htmlContent = "Jméno: " + reservation.getName()
                                 + "<br>Příjmení: " + reservation.getSurname()
                                 + "<br>Email: " + reservation.getEmail()
                                 + "<br>Telefon: " + reservation.getPhone()
                                 + "<br>Zpráva: " + reservation.getMessage()
                                 + "<br>Produkt: " + reservation.getProducts()
                                     .stream()
                                     .map(product -> "<br><a href=\"" + this.domain + product.getCustomId() + "\" >" + product.getTitle() + " "
                                                     + product.getCustomId() + "</a>")
                                     .collect(Collectors.joining(","));

            message.setContent(htmlContent, CONTENT_TYPE);

            message.setSubject(RESERVATION_SUBJECT);

            message.setFrom(sendReservationsFrom);

            message.setRecipients(MimeMessage.RecipientType.TO, sendRegistrationFrom);
            message.setRecipients(MimeMessage.RecipientType.CC, suskaEmail);

            emailSender.send(message);

            this.sendReservationCreationConfirmationEmail(reservation.getEmail());

            reservation.setStatus(ReservationStatus.NEW);
            reservationService.createNewReservation(reservation);

        } catch (MessagingException e) {
            logger.info("Error when sending reservation for products to admin");
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    @Override
    public void sendRegistrationEmail(Registration registration) {
        // prepare email for admin
        SimpleMailMessage registrationForAdmin = new SimpleMailMessage();
        registrationForAdmin.setFrom(sendRegistrationFrom);
        registrationForAdmin.setTo(sendRegistrationForAdminTo);
        registrationForAdmin.setSubject("ANTIK - Půjčovna - Registrace");

        StringBuilder textBuilder = new StringBuilder();
        textBuilder.append("Jméno: ").append(registration.getContactPerson().getName())
            .append("\nPříjmení: ").append(registration.getContactPerson().getSurname())
            .append("\nEmail: ").append(registration.getContactPerson().getEmail())
            .append("\nTelefon: ").append(registration.getContactPerson().getPhone())
            .append("\nZpráva: ").append(registration.getMessage());

        registrationForAdmin.setText(textBuilder.toString());

        // prepare email for customer
        SimpleMailMessage registrationForCustomer = new SimpleMailMessage();
        registrationForCustomer.setFrom(sendRegistrationFrom);
        registrationForCustomer.setTo(registration.getContactPerson().getEmail());
        registrationForCustomer.setSubject("ANTIK - Půjčovna - Registrace");
        registrationForCustomer.setText("""
                                            Registrace byla úspěšně zaslána administrátorovi na schválení.
                                            Jakmile bude registracce schválena budeme vás informovat emailem
                                            """);

        emailSender.send(registrationForAdmin);
        emailSender.send(registrationForCustomer);
    }

    @Override
    public void sendSoldProductsEmail() {
        MimeMessage nonFilteredMessage = createMessage(productService.getSoldProductsForLastWeek(), SOLD_PROUCTS_EMAIL_SUBJECT, false, true);
        try {
            nonFilteredMessage.setRecipients(MimeMessage.RecipientType.TO, emailToSend);
        } catch (MessagingException e) {
            logger.info("Error when sending sold products email");
            logger.info(e.getMessage());
        }
        logger.info("Sending sold products email");
        emailSender.send(nonFilteredMessage);

    }

    @Override
    public void sendReservationCreationConfirmationEmail(String email) {
        try {
            MimeMessage message = emailSender.createMimeMessage();

            String htmlContent = reservationCreationConfirmationEmail;

            message.setContent(htmlContent, CONTENT_TYPE);

            message.setSubject(RESERVATION_CREATION_CONFIRMATION_SUBJECT);

            message.setFrom(sendReservationsFrom);

            message.setRecipients(MimeMessage.RecipientType.TO, email);

            emailSender.send(message);
        } catch (MessagingException e) {
            logger.info("Error when sending confirmation email to client");
        }
    }

    @Override
    public void sendSubscriptionConfirmationEmail(String email) {
        try {
            MimeMessage message = emailSender.createMimeMessage();

            String htmlContent = subscriptionAfterConfirmationEmail;

            message.setContent(htmlContent, CONTENT_TYPE);

            message.setSubject(SUBSCRIPTION_CONFIRMATION_SUBJECT);

            message.setFrom(sendReservationsFrom);

            message.setRecipients(MimeMessage.RecipientType.TO, email);

            emailSender.send(message);
        } catch (MessagingException e) {
            logger.info("Error when sending confirmation email to client");
        }
    }

    @Override
    public void sendReservationConfirmationEmail(Reservation reservation) {
        try {
            MimeMessage message = emailSender.createMimeMessage();

            List<Product> newStoreProducts = reservation.getProducts().stream()
                .filter(product -> product.getPlacement() == ProductPlacement.NEW_STORE).collect(Collectors.toList());
            List<Product> oldStoreProducts = reservation.getProducts().stream()
                .filter(product -> product.getPlacement() == ProductPlacement.OLD_STORE).collect(Collectors.toList());

            message.setSubject(RESERVATION_CONFIRMATION_SUBJECT);

            message.setFrom(sendReservationsFrom);
            message.setRecipients(MimeMessage.RecipientType.TO, reservation.getEmail());
            message.setRecipients(MimeMessage.RecipientType.CC, suskaEmail + "," + sendRegistrationForAdminTo);

            if(!newStoreProducts.isEmpty()) {
                String htmlContent = createHtmlContentForReservationConfirmation(newStoreProducts, reservation.getEndOfReservation(), false, reservation.getUnavailableProducts());

                message.setContent(htmlContent, CONTENT_TYPE);

                emailSender.send(message);
            }

            if(!oldStoreProducts.isEmpty()) {
                String htmlContent = createHtmlContentForReservationConfirmation(oldStoreProducts, reservation.getEndOfReservation(), true, reservation.getUnavailableProducts());

                message.setContent(htmlContent, CONTENT_TYPE);

                emailSender.send(message);
            }

        } catch (MessagingException e) {
            logger.info("Error when sending confirmation email to client");
        }
    }

    @Override
    public void sendReservationExpirationReminderEmail(String email) {
        logger.info("Sending reservation expirtaion to: {}" + email);
        try {
            MimeMessage message = emailSender.createMimeMessage();

            String htmlContent = reservationEndsReminderEmail;

            message.setContent(htmlContent, CONTENT_TYPE);

            message.setSubject(RESERVATION_EXPIRATION_REMINDER_SUBJECT);

            message.setFrom(sendReservationsFrom);

            message.setRecipients(MimeMessage.RecipientType.TO, email);
            message.setRecipients(MimeMessage.RecipientType.CC, suskaEmail + "," + sendRegistrationForAdminTo);

            emailSender.send(message);
        } catch (MessagingException e) {
            logger.info("Error when sending expiration reminder email to client");
        }
    }

    @Override
    public void sendPaymentInfoEmail(Reservation reservation) {
        try {
            MimeMessage message = emailSender.createMimeMessage();

            String htmlContent = createPaymentInfoHtmlContent(reservation);

            message.setContent(htmlContent, CONTENT_TYPE);

            message.setSubject(PAYMENT_INFO_SUBJECT);
            message.setFrom(sendReservationsFrom);

            message.setRecipients(MimeMessage.RecipientType.TO, reservation.getEmail());
            message.setRecipients(MimeMessage.RecipientType.CC, suskaEmail + "," + sendRegistrationForAdminTo);

            emailSender.send(message);
        } catch (MessagingException e) {
            logger.info("Error when sending payment info email to client");
        }

    }

    @Override
    public void sendReservationCancelledEmail(String email) {
        try {
            MimeMessage message = emailSender.createMimeMessage();

            String htmlContent = cancelReservationEmail;

            message.setContent(htmlContent, CONTENT_TYPE);

            message.setSubject(CANCELLED_RESERVATION_SUBJECT);

            message.setFrom(sendReservationsFrom);

            message.setRecipients(MimeMessage.RecipientType.TO, email);
            message.setRecipients(MimeMessage.RecipientType.CC, suskaEmail + "," + sendRegistrationForAdminTo);

            emailSender.send(message);
        } catch (MessagingException e) {
            logger.info("Error when sending cancelled reservation email to client");
        }
    }

    @Override
    public void sendProductsNotAvailableEmail(Reservation reservation) {
        try {
            MimeMessage message = emailSender.createMimeMessage();

            String htmlContent = createProductNotAvailableEmailContent(reservation);

            message.setContent(htmlContent, CONTENT_TYPE);

            message.setSubject(CANCELLED_RESERVATION_SUBJECT);

            message.setFrom(sendReservationsFrom);

            message.setRecipients(MimeMessage.RecipientType.TO, email);
            message.setRecipients(MimeMessage.RecipientType.CC, suskaEmail + "," + sendRegistrationForAdminTo);

            emailSender.send(message);
        } catch (MessagingException e) {
            logger.info("Error when sending products not available email to client");
        }
    }

    @Override
    public void sendRentalReservationConfirmed(String email) {
        sendEmail(email, rentalRegistrationEmailContent, RENATL_REGISTRATINO_CONFIRMATION_SUBJECT);
    }

    private void sendEmail(String email, String content, String subject) {
        try {
            MimeMessage message = emailSender.createMimeMessage();

            String htmlContent = content;

            message.setContent(htmlContent, CONTENT_TYPE);

            message.setSubject(subject);

            message.setRecipients(MimeMessage.RecipientType.TO, email);

            emailSender.send(message);
        } catch (MessagingException e) {
            logger.info("Error sending email to " + email);
        }
    }

    private String createProductNotAvailableEmailContent(Reservation reservation) {
        StringBuilder result = new StringBuilder(productNotAvailableEMail1);

        result.append(String.format(productNotAvailableEMail2, reservation.getProducts().stream()
            .map(product -> product.getCustomId() + "-" + product.getTitle())
            .collect(Collectors.joining(","))));

        result.append(productNotAvailableEMail3);

        return result.toString();
    }

    private String createPaymentInfoHtmlContent(Reservation reservation) {
        StringBuilder result = new StringBuilder(paymentInfoEmail1);

        String totalAmount = reservation.getProducts().stream()
            .filter(Objects::nonNull) // filtering null products if any
            .map(Product::getPrice)  // or use mapToDouble(Product::getPrice)
            .filter(Objects::nonNull) // ensuring that prices are not null
            .reduce(0.0, Double::sum).toString();

        result.append(String.format(paymentInfoEmail2, totalAmount, reservation.getProducts().get(0).getCustomId().replace("s", "")));

        result.append(paymentInfoEmail3);

        result.append(IntStream.range(0, reservation.getProducts().size())
                          .mapToObj(i -> (i + 1) + ") " + reservation.getProducts().get(i).getTitle())
                          .collect(Collectors.joining("<br>")));

        result.append(paymentInfoEmail4);
        result.append(String.format(paymentInfoEmail5,totalAmount));
        result.append(paymentInfoEmail6);
        return result.toString();
    }

    private String createHtmlContentForReservationConfirmation(List<Product> products, Instant date, boolean forOldStore, List<Product> unavailableProducts) {
        StringBuilder result = new StringBuilder(reservationConfirmationEmail1);
        result.append(products
                          .stream()
                          .map(product -> "<br><a href=\"" + this.domain + product.getCustomId() + "\" >" + product.getTitle() + " - "
                                          + product.getCustomId() + "</a>").collect(Collectors.joining()));
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(PATTERN_FORMAT)
            .withZone(ZoneId.systemDefault());
        String formattedInstant = formatter.format(date);

        result.append(String.format(reservationConfirmationEmail2, formattedInstant));
        if(unavailableProducts != null && !unavailableProducts.isEmpty()) {
            result.append(String.format(reservationConfirmationEmail3, unavailableProducts
                .stream()
                .map(product -> product.getTitle() + " - " + product.getCustomId())
                .collect(Collectors.joining(","))
            ));
        }
        result.append(reservationConfirmationEmail4);
        result.append(forOldStore ? reservationConfirmationEmail5OldStore : reservationConfirmationEmail5NewStore);

        return result.toString();
    }

    public void sendEmails() {
        logger.info("Newsletter started");
        sendEmailsToReducedCategories();

        List<SubscriberDAO> allSubscribers = subscriberRepository.findAll();
        List<List<SubscriberDAO>> dividedLists = new ArrayList<>();

        for (int i = 0; i < allSubscribers.size(); i = i + 30) {
            if (i + 29 < allSubscribers.size()) {
                dividedLists.add(allSubscribers.subList(i, i + 29));
            } else {
                dividedLists.add(allSubscribers.subList(i, allSubscribers.size()));
            }
        }

        dividedLists.forEach(subscriberDAOS -> {
            String nonFilteredAdresses = subscriberDAOS.stream()
                .filter(subscriberDAO -> Objects.isNull(subscriberDAO.getSubscribedCategories()) || subscriberDAO.getSubscribedCategories().isEmpty())
                .map(s -> s.getEmail()).collect(Collectors.joining(","));

            MimeMessage nonFilteredMessage = createMessage(productService.getProductForNews(), NEWSLETTER_TITLE, true, false);

            if (!nonFilteredAdresses.isEmpty()) {
                try {
                    nonFilteredMessage.setRecipients(MimeMessage.RecipientType.BCC, nonFilteredAdresses);
                    nonFilteredMessage.setFrom(sendNewsletterFrom);
                    logger.info("Sending newsletter for " + nonFilteredAdresses);
                    emailSender.send(nonFilteredMessage);
                } catch (MessagingException exception) {
                    exception.printStackTrace();
                }
            } else {
                logger.info("Addresses are empty");
            }
        });
    }

    private void sendCategorizedEmail(SubscriberDAO subscriberDAO) throws MessagingException {
        List<Product> products = subscriberDAO.getSubscribedCategories().stream()
            .flatMap(cat -> productService.getProductForNewsByCategory(cat).stream())
            .collect(Collectors.toList());

        MimeMessage filteredMessage = createMessage(products, NEWSLETTER_TITLE, true, false);

        filteredMessage.setRecipients(MimeMessage.RecipientType.TO, subscriberDAO.getEmail());

        emailSender.send(filteredMessage);
    }

    private void sendEmailsToReducedCategories() {
        subscriberRepository.findAll().stream()
            .filter(subscriberDAO -> Objects.nonNull(subscriberDAO.getSubscribedCategories()) && !subscriberDAO.getSubscribedCategories().isEmpty())
            .forEach(subscriberDAO -> {
                try {
                    sendCategorizedEmail(subscriberDAO);
                } catch (MessagingException e) {
                    throw new RuntimeException(e);
                }
            });
    }

    private MimeMessage createMessage(List<Product> products, String subject, boolean withButtons, boolean withPrice) {
        try {
            MimeMessage message = emailSender.createMimeMessage();

            message.setSubject(subject);

            String htmlContent = getProductsEmail(products, withButtons, withPrice);

            message.setContent(htmlContent, CONTENT_TYPE);
            return message;
        } catch (Exception e) {
            logger.error(e.getMessage());
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    private String getProduct(Product p, boolean withPrice) {
        return String.format(withPrice ? simpleProductWithPrice : simpleProduct, domain, p.getCustomId(), p.getProductImageUrl(), p.getTitle(), withPrice ? p.getPrice() : null);
    }

    private String getProducts(List<Product> products, boolean withPrice) {
        return products.stream().map(product -> getProduct(product, withPrice)).collect(Collectors.joining(""));
    }

    private String getProductsEmail(List<Product> products, boolean withButtons, boolean withPrice) {
        StringBuilder emailContent = new StringBuilder(withButtons ? email : emailWithoutButtons);
        emailContent.append(!products.isEmpty() ? getProducts(products, withPrice) : noNewProducts);
        emailContent.append(email2);

        return emailContent.toString();
    }

    @Override
    public SubscriberDTO newSubscriberRequest(SubscriberDTO subscriberDTO) throws MessagingException {
        if (subscriberRepository.findByEmail(subscriberDTO.getEmail().toLowerCase()).isEmpty()) {

            String email = subscriptionConfirmationEmail + subscriberDTO.getEmail() + subscriptionConfirmationEmail2;

            String htmlContent = email;

            MimeMessage message = emailSender.createMimeMessage();
            message.setFrom(new InternetAddress(emailToSend));

            message.setSubject(SUBSCRIPTION_CONFIRMATION_EMAIL_SUBJECT);

            message.setContent(htmlContent, CONTENT_TYPE);

            message.setRecipients(MimeMessage.RecipientType.TO, subscriberDTO.getEmail());

            emailSender.send(message);
            return subscriberDTO;
        } else {
            throw new ApiException(HttpStatus.CONFLICT, "Na tento email již jsou novinky zasílány");
        }
    }

}
