package cz.antik.newsletter.service.pofil;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLPaymentOptionDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;

public interface PFLOrderService {

    PFLOrderDTO createOrder(PFLCreateOrderRequest request);

    PFLOrderPageDTO getOrders(int page, int size, String status);

    Optional<PFLOrderDTO> getOrderByNumber(String orderNumber);

    PFLOrderDTO updateStatus(String orderNumber, String status, String note, String trackingNumber, boolean sendEmail);

    /** Convenience overload: no trackingNumber, email always sent. */
    default PFLOrderDTO updateStatus(String orderNumber, String status, String note) {
        return updateStatus(orderNumber, status, note, null, true);
    }

    PFLOrderDTO completeOrder(String orderNumber);

    List<PFLShippingOptionDTO> getShippingOptions();

    List<PFLPaymentOptionDTO> getPaymentOptions();
}
