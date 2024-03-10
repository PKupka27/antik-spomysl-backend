package cz.antik.newsletter.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.Question;
import cz.antik.newsletter.model.Registration;
import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import static cz.antik.newsletter.configuration.Constants.email;
import static cz.antik.newsletter.configuration.Constants.email2;
import static cz.antik.newsletter.configuration.Constants.noNewProducts;
import static cz.antik.newsletter.configuration.Constants.simpleProduct;
import static cz.antik.newsletter.configuration.Constants.subscriptionConfirmationEmail;

@Service
public class EmailServiceImpl implements EmailService {

    Logger logger = LoggerFactory.getLogger(EmailServiceImpl.class);

    private JavaMailSender emailSender;

    private ProductService productService;

    private SubscriberRepository subscriberRepository;

    private ReservationService reservationService;

    @Value("${app.email.sendTo}")
    public String emailToSend;

    @Value("${app.email.sendRegistrationFrom}")
    public String sendRegistrationFrom;

    @Value("${app.email.sendRegistrationForAdminTo}")
    public String sendRegistrationForAdminTo;

    @Value("${app.email.domain}")
    public String domain;

    public EmailServiceImpl(JavaMailSender emailSender, ProductService productService, SubscriberRepository subscriberRepository,
                            ReservationService reservationService) {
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

            message.setContent(htmlContent, "text/html; charset=utf-8");

            message.setSubject("ANTIK - SPOMYŠL - vzkaz");

            message.setRecipients(MimeMessage.RecipientType.TO, emailToSend);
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

            message.setContent(htmlContent, "text/html; charset=utf-8");

            message.setSubject("ANTIK - SPOMYŠL - rezervace");

            message.setRecipients(MimeMessage.RecipientType.TO, sendRegistrationFrom);
            emailSender.send(message);

            reservationService.saveReservation(reservation);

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
        textBuilder.append("Jméno: ").append(registration.getName())
            .append("\nPříjmení: ").append(registration.getSurname())
            .append("\nEmail: ").append(registration.getEmail())
            .append("\nTelefon: ").append(registration.getPhone())
            .append("\nZpráva: ").append(registration.getMessage());

        registrationForAdmin.setText(textBuilder.toString());

        // prepare email for customer
        SimpleMailMessage registrationForCustomer = new SimpleMailMessage();
        registrationForCustomer.setFrom(sendRegistrationFrom);
        registrationForCustomer.setTo(registration.getEmail());
        registrationForCustomer.setSubject("ANTIK - Půjčovna - Registrace");
        registrationForCustomer.setText("""
                                            Registrace byla úspěšně zaslána administrátorovi na schválení.
                                            Jakmile bude registracce schválena budeme vás informovat emailem
                                            """);

        emailSender.send(registrationForAdmin);
        emailSender.send(registrationForCustomer);
    }

    public void sendEmails() {
        logger.info("Newsletter started");
        sendEmailsToReducedCategories();

        List<SubscriberDAO> allSubscribers = subscriberRepository.findAll();
        List<List<SubscriberDAO>> dividedLists = new ArrayList<>();

        for (int i = 0; i < allSubscribers.size(); i = i + 100) {
            if (i + 99 < allSubscribers.size()) {
                dividedLists.add(allSubscribers.subList(i, i + 99));
            } else {
                dividedLists.add(allSubscribers.subList(i, allSubscribers.size()));
            }
        }

        dividedLists.forEach(subscriberDAOS -> {
            String nonFilteredAdresses = subscriberDAOS.stream()
                .filter(subscriberDAO -> Objects.isNull(subscriberDAO.getSubscribedCategories()) || subscriberDAO.getSubscribedCategories().isEmpty())
                .map(s -> s.getEmail()).collect(Collectors.joining(","));

            MimeMessage nonFilteredMessage = createMessage(productService.getProductForNews());

            if (!nonFilteredAdresses.isEmpty()) {
                try {
                    nonFilteredMessage.setRecipients(MimeMessage.RecipientType.BCC, nonFilteredAdresses);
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

        MimeMessage filteredMessage = createMessage(products);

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

    private MimeMessage createMessage(List<Product> products) {
        try {
            MimeMessage message = emailSender.createMimeMessage();

            message.setSubject("Antik Spomyšl Novinky");

            String htmlContent = getEmail(products);

            message.setContent(htmlContent, "text/html; charset=utf-8");
            return message;
        } catch (Exception e) {
            logger.error(e.getMessage());
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    private String getProduct(Product p) {
        return String.format(simpleProduct, domain, p.getCustomId(), p.getProductImageUrl(), p.getTitle());
    }

    private String getProducts(List<Product> products) {
        return products.stream().map(product -> getProduct(product)).collect(Collectors.joining(""));
    }

    private String getEmail(List<Product> products) {
        StringBuilder emailContent = new StringBuilder(email);
        emailContent.append(!products.isEmpty() ? getProducts(products) : noNewProducts);
        emailContent.append(email2);

        return emailContent.toString();
    }

    @Override
    public SubscriberDTO newSubscriberRequest(SubscriberDTO subscriberDTO) throws MessagingException {
        if (subscriberRepository.findByEmail(subscriberDTO.getEmail().toLowerCase()).isEmpty()) {

            String htmlContent = String.format(subscriptionConfirmationEmail, subscriberDTO.getEmail());

            MimeMessage message = emailSender.createMimeMessage();
            message.setFrom(new InternetAddress("obchod@antik-spomysl.cz"));

            message.setSubject("Potvrzení odběru novinek");

            message.setContent(htmlContent.toString(), "text/html; charset=utf-8");

            message.setRecipients(MimeMessage.RecipientType.TO, subscriberDTO.getEmail());

            emailSender.send(message);
            return subscriberDTO;
        } else {
            throw new ApiException(HttpStatus.CONFLICT, "Na tento email již jsou novinky zasílány");
        }
    }

}
