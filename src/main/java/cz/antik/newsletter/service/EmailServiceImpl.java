package cz.antik.newsletter.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;
import cz.antik.newsletter.repository.SubscriberRepository;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import static cz.antik.newsletter.configuration.Constants.buttonStyling;
import static cz.antik.newsletter.configuration.Constants.endOfButton;
import static cz.antik.newsletter.configuration.Constants.footer;
import static cz.antik.newsletter.configuration.Constants.header;
import static cz.antik.newsletter.configuration.Constants.middleButton;
import static cz.antik.newsletter.configuration.Constants.startButtons;
import static cz.antik.newsletter.configuration.Constants.styleProduct;

@Service("EmailService")
public class EmailServiceImpl implements EmailService {

    Logger logger = LoggerFactory.getLogger(EmailServiceImpl.class);

    @Autowired
    private JavaMailSender emailSender;

    @Autowired
    private ProductService productService;

    @Autowired
    private SubscriberRepository subscriberRepository;

    public void sendCategorizedEmail(SubscriberDAO subscriberDAO) throws MessagingException {
        List<Product> categorizedProducts = subscriberDAO.getSubscribedCategories().stream()
            .flatMap(cat -> productService.findProductByCategory(cat).stream()).collect(Collectors.toList());

        String htmlContent = categorizedProducts.isEmpty()
                             ? getMessageForEmptyProducts()
                             : categorizedProducts.stream()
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

    public void sendEmails() {

        sendEmailsToReducedCategories();

        List<SubscriberDAO> allSubscribers = subscriberRepository.findAll();

        List<List<SubscriberDAO>> dividedLists = new ArrayList<>();

        for (int i = 0; i < allSubscribers.size(); i = i + 100) {
            if (i + 99 < allSubscribers.size()) {
                dividedLists.add(allSubscribers.subList(i, i + 99));
            } else {
                dividedLists.add(allSubscribers.subList(i, allSubscribers.size() - 1));
            }
        }

        dividedLists.forEach(subscriberDAOS -> {
            String nonFilteredAdresses = subscriberDAOS.stream()
                .filter(subscriberDAO -> Objects.isNull(subscriberDAO.getSubscribedCategories()) || subscriberDAO.getSubscribedCategories().isEmpty())
                .map(s -> s.getEmail()).collect(Collectors.joining(","));

            MimeMessage nonFilteredMessage = createMessage(productService.getNewProducts().stream()
                                                               .map(product -> getHtmlVisualization(product))
                                                               .collect(Collectors.joining()), null);

            if (!nonFilteredAdresses.isEmpty()) {
                try {
                    nonFilteredMessage.setRecipients(MimeMessage.RecipientType.BCC, nonFilteredAdresses);
                    emailSender.send(nonFilteredMessage);
                } catch (MessagingException exception) {
                    exception.printStackTrace();
                }
            }
        });
    }

    @Override
    public SubscriberDTO addNewEmail(SubscriberDTO subscriberDTO) {
        SubscriberDAO subscriberDAO = new SubscriberDAO();
        subscriberDAO.setEmail(subscriberDTO.getEmail().toLowerCase());
        subscriberDAO.setSubscribedCategories(subscriberDTO.getSubscribedCategories());
        subscriberDAO = subscriberRepository.save(subscriberDAO);
        subscriberDTO.setEmail(subscriberDAO.getEmail());
        return subscriberDTO;
    }

    @Override
    public SubscriberDTO newSubscriberRequest(SubscriberDTO subscriberDTO) throws MessagingException {
        if (subscriberRepository.findByEmail(subscriberDTO.getEmail().toLowerCase()).isEmpty()) {

            String htmlContent = "<p> Prosíme potvrďte odběr kliknutím na tlačítko níže </p>";
            htmlContent =
                htmlContent + buildButton("Potvrdit odběr", "http://antik-spomysl-newsletter.s3-website.eu-north-1.amazonaws.com/subscription-confirm",
                                          subscriberDTO.getEmail());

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
        if (Objects.nonNull(email)) {
            button.append("/");
            button.append(email);
        }
        button.append(middleButton);
        button.append(title);
        button.append(endOfButton);
        return button.toString();
    }

    private String getMessageForEmptyProducts() {
        return "<p>Tento týden ve vámi vybraných kategoriích nejsou žádné nové produkty</p>\n"
               + "<p>Navštivte naši stránku <a href=\"http://www.antik-spomysl.cz\">antik-spomysl.cz</a> pro zobrazení nových produktů v jiných kategoriích</p>";
    }

}
