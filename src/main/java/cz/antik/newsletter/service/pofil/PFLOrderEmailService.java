package cz.antik.newsletter.service.pofil;

public interface PFLOrderEmailService {

    /**
     * Sends an order-related email to the customer using a stored template identified by templateKey.
     * Placeholders in the template (##VARSYMBOL##, ##CASTKA##, etc.) are replaced with HTML-escaped
     * values from the order.
     *
     * @param orderNumber order to send the email for
     * @param templateKey key of the PFLEmailTemplateDAO to use
     * @throws PFLNotFoundException     if the order does not exist
     * @throws IllegalArgumentException if the templateKey is not found or inactive
     */
    void sendOrderEmail(String orderNumber, String templateKey);
}
