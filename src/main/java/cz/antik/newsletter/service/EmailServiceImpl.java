package cz.antik.newsletter.service;


import cz.antik.newsletter.configuration.Constants;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;

import static cz.antik.newsletter.configuration.Constants.styleProduct;

/**
 * Created by Olga on 7/15/2016.
 */
@Service("EmailService")
public class EmailServiceImpl implements EmailService {

    private static final String NOREPLY_ADDRESS = "noreply@baeldung.com";

    private static final String IMG_URL = "https://www.antik-spomysl.cz/wp-content/uploads/2023/03/IMG_4108-353x470.jpg";

    @Autowired
    private JavaMailSender emailSender;

    @Autowired
    private ProductService productService;

    @Autowired
    private SubscriberRepository subscriberRepository;

    public void sendSimpleMessage(String to, String subject, String text) throws MessagingException {
        try {
            String adresses = subscriberRepository.findAll().stream().map(s -> s.getEmail()).collect(Collectors.joining(","));

            MimeMessage message = emailSender.createMimeMessage();

            message.setFrom(new InternetAddress("sender@example.com"));
            message.setRecipients(MimeMessage.RecipientType.TO, adresses);

            message.setSubject("Antik Spomyšl Novinky");

            String htmlContent = Constants.STYLE +
                    "<h1>Nové produkty na prodejně</h1>" +

                    "<p>Testovací text</p>"
                    + "<div style=\"padding: 20px 20px 20px 20px\">";

            htmlContent = htmlContent + productService.getNewProducts().stream()
                    .map(product -> getHtmlVisualization(product))
                    .collect(Collectors.joining());

            htmlContent = htmlContent + "</div>";
            message.setContent(htmlContent, "text/html; charset=utf-8");

//            message.setTo(new String[] {to, to, to});


            emailSender.send(message);
        } catch (MailException exception) {
            exception.printStackTrace();
        }
    }

    @Override
    public SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO) {
        SubscriberDAO subscriberDAO = new SubscriberDAO();
        subscriberDAO.setEmail(subscriberDTO.getEmail());
        subscriberDAO = subscriberRepository.save(subscriberDAO);
        subscriberDTO.setEmail(subscriberDAO.getEmail());
        return subscriberDTO;
    }

    private String getHtmlVisualization(Product product) {
        return
                styleProduct +
                        "\t\t<a href=\"" + product.getLinkToProduct() + "\">\n" +
                        "\t<img src=\"" + product.getProductImageUrl() + "\" alt=\"alternatetext\" width = \"200\" height = \"200\" >\n" +
                        "\t<h2>" + product.getTitle() + "</h2>\n" +
                        "</a>\n" +
                        "<h3>" + product.getPrice().toString() + " Kč</h3>\n" +
                        "</div>";
    }

}
