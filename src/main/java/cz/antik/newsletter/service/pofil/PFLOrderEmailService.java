package cz.antik.newsletter.service.pofil;

import cz.antik.newsletter.model.pofil.dto.PFLOrderEmailRequest;

public interface PFLOrderEmailService {

    void sendOrderEmail(String orderNumber, PFLOrderEmailRequest request);
}
