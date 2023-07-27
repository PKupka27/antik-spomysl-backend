package cz.antik.newsletter.service;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.Question;
import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.stream.Collectors;

import static cz.antik.newsletter.configuration.Constants.*;

@Service("EmailService")
public class EmailServiceImpl implements EmailService {

    Logger logger = LoggerFactory.getLogger(EmailServiceImpl.class);

    @Autowired
    private JavaMailSender emailSender;

    @Autowired
    private ProductService productService;

    @Autowired
    private SubscriberRepository subscriberRepository;

    public void sendQuestionEmail(Question question) {
        SimpleMailMessage questionMessage = new SimpleMailMessage();
        questionMessage.setFrom("noreply@baeldung.com");
        questionMessage.setTo("pkupka27@gmail.com");
        questionMessage.setSubject("ANTIK - SPOMYŠL - vzkaz");
        questionMessage.setText("Jméno: " + question.getName()
                                + "\nEmail: " + question.getEmail()
                                + "\nTelefon: " + question.getPhone()
                                + "\nZpráva: " + question.getMessage()
                                + "\nProdukt: " + question.getProduct()
                                + "\nOdkaz: " + question.getProduct().getLinkToProduct());
        emailSender.send(questionMessage);
    }

    @Override
    public void sendReservationEmail(Reservation reservation) {
        SimpleMailMessage questionMessage = new SimpleMailMessage();
        questionMessage.setFrom("noreply@baeldung.com");
        questionMessage.setTo("pkupka27@gmail.com");
        questionMessage.setSubject("ANTIK - SPOMYŠL - vzkaz");
        questionMessage.setText("Jméno: " + reservation.getName()
                                + "\nEmail: " + reservation.getEmail()
                                + "\nTelefon: " + reservation.getPhone()
                                + "\nZpráva: " + reservation.getMessage()
                                + "\nProdukt: " + reservation.getProducts());
        emailSender.send(questionMessage);
    }

    public void sendCategorizedEmail(SubscriberDAO subscriberDAO) throws MessagingException {
        String htmlContent = subscriberDAO.getSubscribedCategories().stream()
                .flatMap(cat -> productService.findProductByCategory(cat).stream())
                .map(product -> getHtmlVisualization(product))
                .collect(Collectors.joining());

        MimeMessage filteredMessage = createMessage(htmlContent, subscriberDAO.getEmail());

        filteredMessage.setRecipients(MimeMessage.RecipientType.TO, subscriberDAO.getEmail());

        emailSender.send(filteredMessage);
    }

    public void sendEmailsToReducedCategories() {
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

    public void sendEmails() throws MessagingException {
        try {
            sendEmailsToReducedCategories();
            String nonFilteredAdresses = subscriberRepository.findAll().stream()
                    .filter(subscriberDAO -> Objects.isNull(subscriberDAO.getSubscribedCategories()) || subscriberDAO.getSubscribedCategories().isEmpty())
                    .map(s -> s.getEmail()).collect(Collectors.joining(","));

            MimeMessage nonFilteredMessage = createMessage(productService.getNewProducts().stream()
                    .map(product -> getHtmlVisualization(product))
                    .collect(Collectors.joining()), null);

            if (!nonFilteredAdresses.isEmpty()) {
                nonFilteredMessage.setRecipients(MimeMessage.RecipientType.BCC, nonFilteredAdresses);
                emailSender.send(nonFilteredMessage);
            }
        } catch (MailException exception) {
            exception.printStackTrace();
        }
    }

    @Override
    public SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO) {
        if (subscriberRepository.findByEmail(subscriberDTO.getEmail().toLowerCase()).isEmpty()) {
            SubscriberDAO subscriberDAO = new SubscriberDAO();
            subscriberDAO.setEmail(subscriberDTO.getEmail().toLowerCase());
            subscriberDAO.setSubscribedCategories(subscriberDTO.getSubscribedCategories());
            subscriberDAO = subscriberRepository.save(subscriberDAO);
            subscriberDTO.setEmail(subscriberDAO.getEmail());
            return subscriberDTO;
        } else {
            throw new ApiException(HttpStatus.CONFLICT, "Na tento email již jsou novinky zasílány");
        }
    }

    private String getHtmlVisualization(Product product) {
        StringBuilder productHtmlVizualization = new StringBuilder(styleProduct);
        productHtmlVizualization.append("\t\t<a href=\"");
        productHtmlVizualization.append(product.getLinkToProduct());
        productHtmlVizualization.append("\">\n\t<img src=\"");
        productHtmlVizualization.append(product.getProductImageUrl());
        productHtmlVizualization.append("\" alt=\"alternatetext\" width = \"150\" height = \"150\" >\n\t<h3 style=\"max-width: 150px;height: 40px;\">");
        productHtmlVizualization.append(product.getTitle());
        productHtmlVizualization.append("</h3>\n</a>\n</div>");
        return productHtmlVizualization.toString();
    }

    private MimeMessage createMessage(String specificContent, String email) {
        try {
            MimeMessage message = emailSender.createMimeMessage();
            message.setFrom(new InternetAddress("obchod@antik-spomysl.cz"));

            message.setSubject("Antik Spomyšl Novinky");

            StringBuilder htmlContent = new StringBuilder(header);
            htmlContent.append(getButtons(email));
            htmlContent.append(specificContent);
            htmlContent.append(footer);

            message.setContent(htmlContent.toString(), "text/html; charset=utf-8");
            return message;
        } catch (Exception e) {
            logger.error(e.getMessage());
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    private String getButtons(String email) {
        StringBuilder buttons = new StringBuilder(startButtons);
        buttons.append(buildButton("Odebírat pouze určité kategorie", "http://antik-spomysl-newsletter.s3-website.eu-north-1.amazonaws.com/categories", email));
        buttons.append(buildButton("Zrušit odběr", "http://antik-spomysl-newsletter.s3-website.eu-north-1.amazonaws.com/subscription", email));
        buttons.append("</div><div style=\"display: flex;\"><div><div style=\"padding: 20px 20px 20px 20px\">");
        return buttons.toString();
    }

    private String buildButton(String title, String url, String email) {
        StringBuilder button = new StringBuilder(buttonStyling);
        button.append(url);
        if(Objects.nonNull(email)){
            button.append("/");
            button.append(email);
        }
        button.append(middleButton);
        button.append(title);
        button.append(endOfButton);
        return button.toString();
    }

}
