package cz.antik.newsletter.service;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;

import static cz.antik.newsletter.configuration.Constants.*;
@Service("EmailService")
public class EmailServiceImpl implements EmailService {

    @Autowired
    private JavaMailSender emailSender;

    @Autowired
    private ProductService productService;

    @Autowired
    private SubscriberRepository subscriberRepository;

    public void sendCategorizedEmail(SubscriberDAO subscriberDAO) {
        String htmlContent = subscriberDAO.getSubscribedCategories().stream()
                .flatMap(cat -> productService.findProductByCategory(cat).stream())
                .map(product -> getHtmlVisualization(product))
                .collect(Collectors.joining());
    }

    public void sendSimpleMessage() throws MessagingException {
        try {
            String adresses = subscriberRepository.findAll().stream()
                    .filter(subscriberDAO -> subscriberDAO.getSubscribedCategories().isEmpty())
                    .map(s -> s.getEmail()).collect(Collectors.joining(","));

            MimeMessage message = createMessage(productService.getNewProducts().stream()
                    .map(product -> getHtmlVisualization(product))
                    .collect(Collectors.joining()));
            message.setRecipients(MimeMessage.RecipientType.BCC, adresses);

            emailSender.send(message);
        } catch (MailException exception) {
            exception.printStackTrace();
        }
    }

    @Override
    public SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO) {
        if(subscriberRepository.findByEmail(subscriberDTO.getEmail().toLowerCase()).isEmpty()) {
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
        return
                styleProduct +
                        "\t\t<a href=\"" + product.getLinkToProduct() + "\">\n" +
                        "\t<img src=\"" + product.getProductImageUrl() + "\" alt=\"alternatetext\" width = \"150\" height = \"150\" >\n" +
                        "\t<h3 style=\"max-width: 150px;height: 40px;\">" + product.getTitle() + "</h3>\n" +
                        "</a>\n" +
                        "</div>";
    }

    private MimeMessage createMessage(String specificContent) {
        try {
            MimeMessage message = emailSender.createMimeMessage();
            message.setFrom(new InternetAddress("obchod@antik-spomysl.cz"));

            message.setSubject("Antik Spomyšl Novinky");

            String htmlContent =
                    "<div>" +

                            "<h1>Novinky na prodejně</h1>" +
                            "</div>" +
                            "<div style=\"display: flex;\">" +
                            "<div><div style=\"padding: 20px 20px 20px 20px\">";

            htmlContent = htmlContent + specificContent;

            htmlContent = htmlContent + "</div></div></div>" + footer;

            message.setContent(htmlContent, "text/html; charset=utf-8");
        } catch (Exception e) {
            return null;
        }
        return null;
    }

}
