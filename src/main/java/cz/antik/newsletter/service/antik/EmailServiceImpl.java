package cz.antik.newsletter.service.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import cz.antik.newsletter.configuration.AppEmailProperties;
import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.Question;
import cz.antik.newsletter.model.antik.Product;
import cz.antik.newsletter.model.antik.Registration;
import cz.antik.newsletter.model.antik.Reservation;
import cz.antik.newsletter.model.antik.ReservationStatus;
import cz.antik.newsletter.model.antik.SubscriberDAO;
import cz.antik.newsletter.model.antik.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import static cz.antik.newsletter.configuration.Constants.BOTTOM_EMAIL;
import static cz.antik.newsletter.configuration.Constants.BOTTOM_EMAIL_RENTAL;
import static cz.antik.newsletter.configuration.Constants.TOP_EMAIL;
import static cz.antik.newsletter.configuration.Constants.TOP_EMAIL_RENTAL;
import static cz.antik.newsletter.configuration.Constants.cancelReservationEmail;
import static cz.antik.newsletter.configuration.Constants.cancelReservationEmailClosing;
import static cz.antik.newsletter.configuration.Constants.email;
import static cz.antik.newsletter.configuration.Constants.email2;
import static cz.antik.newsletter.configuration.Constants.emailWithoutButtons;
import static cz.antik.newsletter.configuration.Constants.noNewProducts;
import static cz.antik.newsletter.configuration.Constants.paymentInfoEmail1;
import static cz.antik.newsletter.configuration.Constants.paymentInfoEmail2;
import static cz.antik.newsletter.configuration.Constants.paymentInfoEmail3;
import static cz.antik.newsletter.configuration.Constants.paymentInfoEmail4;
import static cz.antik.newsletter.configuration.Constants.paymentInfoEmail5;
import static cz.antik.newsletter.configuration.Constants.productNotAvailableEMail1;
import static cz.antik.newsletter.configuration.Constants.productNotAvailableEMail3;
import static cz.antik.newsletter.configuration.Constants.rentalRegistrationConfirmationEmailContent;
import static cz.antik.newsletter.configuration.Constants.rentalRegistrationEmailContent;
import static cz.antik.newsletter.configuration.Constants.reservationConfirmationEmail1;
import static cz.antik.newsletter.configuration.Constants.reservationConfirmationEmail2;
import static cz.antik.newsletter.configuration.Constants.reservationConfirmationEmail3;
import static cz.antik.newsletter.configuration.Constants.reservationConfirmationEmail4;
import static cz.antik.newsletter.configuration.Constants.reservationConfirmationEmailCustomerNote;
import static cz.antik.newsletter.configuration.Constants.reservationCreationConfirmationEmail;
import static cz.antik.newsletter.configuration.Constants.reservationCreationConfirmationEmail1;
import static cz.antik.newsletter.configuration.Constants.reservationEndsReminderEmail;
import static cz.antik.newsletter.configuration.Constants.reservationEndsReminderEmailClosing;
import static cz.antik.newsletter.configuration.Constants.simpleProduct;
import static cz.antik.newsletter.configuration.Constants.simpleProductWithPrice;
import static cz.antik.newsletter.configuration.Constants.subscriptionAfterConfirmationEmail;
import static cz.antik.newsletter.configuration.Constants.subscriptionConfirmationEmail;
import static cz.antik.newsletter.configuration.Constants.subscriptionConfirmationEmail2;
import static cz.antik.newsletter.service.GoogleDocsService.formatPriceDrop00;

@Service
public class EmailServiceImpl implements EmailService {

    private static String NEWSLETTER_TITLE = "Antik Spomyšl Novinky";
    private static String CONTENT_TYPE = "text/html; charset=utf-8";
    private static String RESERVATION_SUBJECT = "ANTIK - SPOMYŠL - rezervace";
    private static String MESSAGE_SUBJECT = "ANTIK - SPOMYŠL - vzkaz";
    private static String RESERVATION_CREATION_CONFIRMATION_SUBJECT = "Potvrzení o vytvořené rezervaci";
    private static String RESERVATION_EXPIRATION_REMINDER_SUBJECT = "Upozornění na brzy končící platnost Vaší rezervace - Nábytek Spomyšl s.r.o.";
    private static String PAYMENT_INFO_SUBJECT = "Platební informace (Payment information) - Nábytek Spomyšl s.r.o.";
    private static String CANCELLED_RESERVATION_SUBJECT = "Zrušení rezervace - Nábytek Spomyšl s.r.o.";
    private static String SUBSCRIPTION_CONFIRMATION_SUBJECT = "Děkujeme za registraci k odběru novinek!";
    private static String RESERVATION_CONFIRMATION_SUBJECT = "Potvrzení rezervace";
    private static String SOLD_PROUCTS_EMAIL_SUBJECT = "Prodané produkty za minulý týden";
    private static String SUBSCRIPTION_CONFIRMATION_EMAIL_SUBJECT = "Potvrzení odběru novinek";
    private static String RENTAL_REGISTRATION_CREATION = "Registrace přijata ke schválení Nábytek Spomyšl – půjčovna rekvizit";
    private static String RENTAL_REGISTRATION_CONFIRMATION = "Registrace schválena Nábytek Spomyšl – půjčovna rekvizit";

    private static final String PATTERN_FORMAT = "dd.MM.yyyy";

    Logger logger = LoggerFactory.getLogger(EmailServiceImpl.class);

    private JavaMailSender emailSender;

    private ProductService productService;

    private SubscriberRepository subscriberRepository;

    private ReservationService reservationService;

    private final AppEmailProperties appEmailProperties;

    public EmailServiceImpl(JavaMailSender emailSender, ProductService productService, SubscriberRepository subscriberRepository,
                            @Lazy ReservationService reservationService, AppEmailProperties appEmailProperties) {
        this.emailSender = emailSender;
        this.productService = productService;
        this.subscriberRepository = subscriberRepository;
        this.reservationService = reservationService;
        this.appEmailProperties = appEmailProperties;
    }

    public void sendQuestionEmail(Question question) {
        logger.info(String.format("Question sent for product %s from %s", question.getProduct().getCustomId(), question.getEmail()));

        String htmlContent = "Jméno: " + question.getName()
                + "<br>Email: " + question.getEmail()
                + "<br>Telefon: " + question.getPhone()
                + "<br>Zpráva: " + question.getMessage()
                + "<br>Produkt: "
                + "<br><a href=\"" + appEmailProperties.domain()
                + question.getProduct().getCustomId() + "\" >"
                + question.getProduct().getTitle() + " "
                + question.getProduct().getCustomId() + "</a>";

        var cc =  question.getProduct().getPlacement() == ProductPlacement.OLD_STORE ? appEmailProperties.marie() : appEmailProperties.suskaEmail();
        sendEmail(appEmailProperties.sendTo(), htmlContent, MESSAGE_SUBJECT, cc, appEmailProperties.sendReservationsFrom(), false);
    }

    @Override
    public Reservation sendReservationEmail(Reservation reservation) {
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
                    .map(product -> "<br><a href=\"" + appEmailProperties.domain() + product.getCustomId() + "\" >" + product.getTitle() + " "
                            + product.getCustomId() + "</a>")
                    .collect(Collectors.joining(","));

            message.setContent(htmlContent, CONTENT_TYPE);

            message.setSubject(RESERVATION_SUBJECT);

            message.setFrom(appEmailProperties.sendReservationsFrom());

            var anyProductFromOldStore = reservation.getProducts().stream().filter(product -> product.getPlacement() == ProductPlacement.OLD_STORE).findAny();

            var cc =  anyProductFromOldStore.isPresent() ? appEmailProperties.suskaEmail() + "," + appEmailProperties.marie() : appEmailProperties.suskaEmail();

            message.setRecipients(MimeMessage.RecipientType.TO, appEmailProperties.sendRegistrationForAdminTo());
            message.setRecipients(MimeMessage.RecipientType.CC, cc);

            reservation.setStatus(ReservationStatus.NEW);
            Reservation result = reservationService.createNewReservation(reservation, false);

            emailSender.send(message);

            this.sendReservationCreationConfirmationEmail(reservation.getEmail(), reservation.getProducts());
            return result;

        } catch (MessagingException e) {
            logger.info("Error when sending reservation for products to admin");
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    @Override
    public void sendRegistrationEmail(Registration registration) {
        StringBuilder htmlContent = new StringBuilder(TOP_EMAIL_RENTAL);
        htmlContent.append(rentalRegistrationEmailContent);
        htmlContent.append(BOTTOM_EMAIL_RENTAL);
        sendEmail(registration.getContactPerson().getEmail(), htmlContent.toString(), RENTAL_REGISTRATION_CREATION, null, appEmailProperties.sendReservationsFrom(), false);
    }

    @Override
    public void sendSoldProductsEmail() {
        MimeMessage nonFilteredMessage = createMessage(productService.getSoldProductsForLastWeek(), SOLD_PROUCTS_EMAIL_SUBJECT, false, true);
        try {
            nonFilteredMessage.setRecipients(MimeMessage.RecipientType.TO, appEmailProperties.sendTo());
            nonFilteredMessage.setFrom(appEmailProperties.sendReservationsFrom());
        } catch (MessagingException e) {
            logger.info("Error when sending sold products email");
            logger.info(e.getMessage());
        }
        logger.info("Sending sold products email");
        emailSender.send(nonFilteredMessage);
    }

    @Override
    public void sendReservationCreationConfirmationEmail(String email, List<Product> products) {
        StringBuilder result = new StringBuilder(reservationCreationConfirmationEmail);
        result.append(createProductListToEmail(products, null, false));
        result.append(reservationCreationConfirmationEmail1);
        sendEmail(email, result.toString(), RESERVATION_CREATION_CONFIRMATION_SUBJECT, null, appEmailProperties.sendReservationsFrom(), true);
    }

    @Override
    public void sendSubscriptionConfirmationEmail(String email) {
        sendEmail(email, subscriptionAfterConfirmationEmail, SUBSCRIPTION_CONFIRMATION_SUBJECT, null, appEmailProperties.sendReservationsFrom(), true);
    }

    @Override
    public void sendReservationConfirmationEmail(Reservation reservation) {
        String htmlContent = createHtmlContentForReservationConfirmation(reservation.getProducts(), reservation.getEndOfReservation(),  reservation.getUnavailableProducts(), reservation.getCustomerNote());
        sendEmail(reservation.getEmail(), htmlContent, RESERVATION_CONFIRMATION_SUBJECT, appEmailProperties.suskaEmail() + "," + appEmailProperties.sendRegistrationForAdminTo(), appEmailProperties.sendReservationsFrom(), true);
    }

    @Override
    public void sendReservationExpirationReminderEmail(String email, List<Product> products) {
        logger.info("Sending reservation expiration to: {}", email);
        StringBuilder result = new StringBuilder(reservationEndsReminderEmail);
        result.append(createProductListToEmail(products, null, true));
        result.append(reservationEndsReminderEmailClosing);
        sendEmail(email, result.toString(), RESERVATION_EXPIRATION_REMINDER_SUBJECT, appEmailProperties.suskaEmail() + "," + appEmailProperties.sendRegistrationForAdminTo(), appEmailProperties.sendReservationsFrom(), true);
    }

    @Override
    public void sendPaymentInfoEmail(Reservation reservation) {
        sendEmail(reservation.getEmail(),
                  createPaymentInfoHtmlContent(reservation), PAYMENT_INFO_SUBJECT, appEmailProperties.suskaEmail() + "," + appEmailProperties.sendRegistrationForAdminTo()
                                                                                   + "," + appEmailProperties.accountingEmail(), appEmailProperties.sendReservationsFrom(), true);
    }

    @Override
    public void sendReservationCancelledEmail(String email, List<Product> products) {
        StringBuilder result = new StringBuilder(cancelReservationEmail);
        result.append(createProductListToEmail(products, null, true));
        result.append(cancelReservationEmailClosing);
        sendEmail(email, result.toString(), CANCELLED_RESERVATION_SUBJECT, appEmailProperties.suskaEmail() + "," + appEmailProperties.sendRegistrationForAdminTo(), appEmailProperties.sendReservationsFrom(), true);
    }

    @Override
    public void sendProductsNotAvailableEmail(Reservation reservation) {
        sendEmail(reservation.getEmail(), createProductNotAvailableEmailContent(reservation), CANCELLED_RESERVATION_SUBJECT, appEmailProperties.suskaEmail() + "," + appEmailProperties.sendRegistrationForAdminTo(), appEmailProperties.sendReservationsFrom(), true);
    }

    @Override
    public void sendRentalReservationConfirmed(String email) {
        StringBuilder htmlContent = new StringBuilder(TOP_EMAIL_RENTAL);
        htmlContent.append(rentalRegistrationConfirmationEmailContent);
        htmlContent.append(BOTTOM_EMAIL_RENTAL);
        sendEmail(email, htmlContent.toString(), RENTAL_REGISTRATION_CONFIRMATION, appEmailProperties.rentalEmail() + "," + appEmailProperties.sendTo(), appEmailProperties.sendRegistrationFrom(), false);
//        sendEmail(email, htmlContent.toString(), RENTAL_REGISTRATION_CONFIRMATION, appEmailProperties.rentalEmail(), null, false);
    }

    private void sendEmail(String email, String content, String subject, String cc, String from, boolean forCustomer) {
        try {
            MimeMessage message = emailSender.createMimeMessage();

            if(forCustomer) {
                StringBuilder htmlContent = new StringBuilder(TOP_EMAIL);
                htmlContent.append(content);
                htmlContent.append(BOTTOM_EMAIL);
                content = htmlContent.toString();
            }

            message.setContent(content, CONTENT_TYPE);

            message.setSubject(subject);

            message.setRecipients(MimeMessage.RecipientType.TO, email);

            if (cc != null) {
                message.setRecipients(MimeMessage.RecipientType.CC, cc);
            }
            if (from != null) {
                message.setFrom(from);
            }

            emailSender.send(message);
        } catch (MessagingException e) {
            logger.error(e.getMessage());
            logger.info("Error sending email to {}", email);
        }
    }

    private String createProductNotAvailableEmailContent(Reservation reservation) {
        StringBuilder result = new StringBuilder(productNotAvailableEMail1);

        result.append(createProductListToEmail(reservation.getProducts(), null, false));

        result.append(productNotAvailableEMail3);

        return result.toString();
    }

    private String createPaymentInfoHtmlContent(Reservation reservation) {
        StringBuilder result = new StringBuilder(paymentInfoEmail1);

        Double totalAmount = reservation.getProducts().stream()
            .filter(Objects::nonNull)
            .map(product -> {
                Double price = product.getDiscountedPrice() != null ? product.getDiscountedPrice() : product.getPrice();
                if (price == null) return 0.0;

                int qty = product.getBookedQuantity() > 1
                          ? product.getBookedQuantity()
                          : 1;

                return price * qty;
            })
            .reduce(0.0, Double::sum);

        if (reservation.getTransportPrice() != null && reservation.getTransportPrice() != 0) {
            totalAmount += reservation.getTransportPrice();
        }

        result.append(String.format(paymentInfoEmail2, formatPriceDrop00(totalAmount), reservation.getProducts().get(0).getCustomId().replace("s", "")));

        result.append(paymentInfoEmail3);

        result.append(createProductListToEmail(reservation.getProducts(), reservation.getTransportPrice(), true));

        result.append(paymentInfoEmail4);
        result.append(String.format(paymentInfoEmail5, formatPriceDrop00(totalAmount)));
        return result.toString();
    }

    private String createHtmlContentForReservationConfirmation(List<Product> products, Instant date, List<Product> unavailableProducts, String customerNote) {
        StringBuilder result = new StringBuilder(reservationConfirmationEmail1);
        result.append(createProductListByPlacementToEmail(products));
        ZoneId pragueZI = ZoneId.of("Europe/Prague");
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(PATTERN_FORMAT)
                .withZone(pragueZI);
        String formattedInstant = date == null ? formatter.format(Instant.now()) : formatter.format(date);

        result.append(String.format(reservationConfirmationEmail2, formattedInstant));
        if (unavailableProducts != null && !unavailableProducts.isEmpty()) {
            result.append(String.format(reservationConfirmationEmail3, unavailableProducts
                    .stream()
                    .map(product -> product.getTitle() + " - " + product.getCustomId())
                    .collect(Collectors.joining(","))
            ));
        }
        if (customerNote != null && !customerNote.isEmpty()) {
            result.append(String.format(reservationConfirmationEmailCustomerNote, customerNote));
        }
        result.append(reservationConfirmationEmail4);
        return result.toString();
    }

    private String createProductListByPlacementToEmail(List<Product> products) {
        // Group products by placement, preserving a fixed display order
        List<ProductPlacement> placementOrder = Arrays.asList(
            ProductPlacement.OLD_STORE,
            ProductPlacement.NEW_STORE,
            ProductPlacement.RENTAL,
            ProductPlacement.ANTIK_PARTS
        );

        Map<ProductPlacement, List<Product>> byPlacement = products.stream()
            .collect(Collectors.groupingBy(
                p -> p.getPlacement() != null ? p.getPlacement() : ProductPlacement.NEW_STORE,
                LinkedHashMap::new,
                Collectors.toList()
            ));

        StringBuilder result = new StringBuilder();
        for (ProductPlacement placement : placementOrder) {
            List<Product> group = byPlacement.get(placement);
            if (group == null || group.isEmpty()) continue;
            result.append("<p><strong>").append(getPlacementLabel(placement)).append("</strong></p>");
            result.append("<ul>");
            group.forEach(p -> result.append("<li><a href=\"")
                .append(appEmailProperties.domain())
                .append(p.getCustomId())
                .append("\">")
                .append(p.getTitle())
                .append(" (").append(p.getCustomId()).append(")")
                .append("</a></li>"));
            result.append("</ul>");
        }
        return result.toString();
    }

    private String getPlacementLabel(ProductPlacement placement) {
        return switch (placement) {
            case OLD_STORE -> "Stará prodejna (Spomyšl čp. 147)";
            case NEW_STORE -> "Nová prodejna (Spomyšl čp. 146)";
            case RENTAL -> "Půjčovna (Spomyšl čp. 146)";
            case ANTIK_PARTS -> "Antik díly";
        };
    }

    private String createProductListToEmail(List<Product> products, Double transportPrice, boolean alreadyBooked) {
        StringBuilder productList = new StringBuilder("<ul>");

        products.forEach(product -> {
            productList.append("<li><a href=\"")
                .append(appEmailProperties.domain())
                .append(product.getCustomId())
                .append("\" >")
                .append(product.getTitle())
                .append(" - ")
                .append(product.getCustomId())
                .append("</a> - ");

            int quantityValue = alreadyBooked ? product.getBookedQuantity() : product.getQuantityToBook();

            // Pick discounted or regular price
            Double unitPrice = product.getDiscountedPrice() != null ? product.getDiscountedPrice() : product.getPrice();
            if (unitPrice == null) unitPrice = 0.0;

            // Determine quantity
            int qty = quantityValue > 0
                      ? quantityValue
                      : 1;

            // Compute total for this product
            double totalPrice = unitPrice * qty;

            // Append info depending on pieces
            if (quantityValue > 1) {
                // Show both unit price and quantity
                productList.append(String.format("%s Kč × %d ks = %s Kč",
                                                 formatPriceDrop00(unitPrice),
                                                 qty,
                                                 formatPriceDrop00(totalPrice)
                ));
            } else {
                // Just show single price
                productList.append(formatPriceDrop00(totalPrice)).append(" Kč");
            }

            productList.append("</li>");
        });

        if (transportPrice != null) {
            productList.append("<li>Doprava - ")
                .append(formatPriceDrop00(transportPrice))
                .append(" Kč</li>");
        }

        return productList.append("</ul>").toString();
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
                    nonFilteredMessage.setRecipients(MimeMessage.RecipientType.TO, appEmailProperties.sendNewsletterFrom());
                    nonFilteredMessage.setRecipients(MimeMessage.RecipientType.BCC, nonFilteredAdresses);
                    nonFilteredMessage.setFrom(appEmailProperties.sendNewsletterFrom());
                    nonFilteredMessage.addHeader("List-Unsubscribe",
                            "<mailto:" + appEmailProperties.sendNewsletterFrom() + "?subject=unsubscribe>");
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
                .toList();

        MimeMessage filteredMessage = createMessage(products, NEWSLETTER_TITLE, true, false);

        filteredMessage.setRecipients(MimeMessage.RecipientType.TO, subscriberDAO.getEmail());
        filteredMessage.setFrom(appEmailProperties.sendReservationsFrom());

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
        return String.format(withPrice ? simpleProductWithPrice : simpleProduct, appEmailProperties.domain(), p.getCustomId(), p.getProductImageUrl(), p.getTitle(), withPrice ? formatPriceDrop00(p.getPrice()) : null);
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
    public SubscriberDTO newSubscriberRequest(SubscriberDTO subscriberDTO) {
        if (subscriberRepository.findByEmail(subscriberDTO.email().toLowerCase()).isEmpty()) {
            String htmlContent = subscriptionConfirmationEmail + subscriberDTO.email() + subscriptionConfirmationEmail2;
            sendEmail(subscriberDTO.email(), htmlContent, SUBSCRIPTION_CONFIRMATION_EMAIL_SUBJECT, null, appEmailProperties.sendRegistrationFrom(), false);
            return subscriberDTO;
        } else {
            throw new ApiException(HttpStatus.CONFLICT, "Na tento email již jsou novinky zasílány");
        }
    }

}