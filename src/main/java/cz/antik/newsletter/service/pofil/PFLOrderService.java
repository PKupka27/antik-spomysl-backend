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

    PFLOrderPageDTO getOrders(int page, int size, String status, String q);

    /** Convenience overload — no text search. */
    default PFLOrderPageDTO getOrders(int page, int size, String status) {
        return getOrders(page, size, status, null);
    }

    Optional<PFLOrderDTO> getOrderByNumber(String orderNumber);

    /**
     * @param emailText optional admin-edited plain-text body for the status email (e.g. cancellation);
     *                  {@code null}/blank → the template's default text is used.
     */
    PFLOrderDTO updateStatus(String orderNumber, String status, String note, String trackingNumber,
                             boolean sendEmail, String emailText);

    default PFLOrderDTO updateStatus(String orderNumber, String status, String note, String trackingNumber, boolean sendEmail) {
        return updateStatus(orderNumber, status, note, trackingNumber, sendEmail, null);
    }

    /** Convenience overload: no trackingNumber, email always sent. */
    default PFLOrderDTO updateStatus(String orderNumber, String status, String note) {
        return updateStatus(orderNumber, status, note, null, true);
    }

    PFLOrderDTO completeOrder(String orderNumber);

    /**
     * Returns available shipping options for the given ISO country code.
     * Always includes personal pickup (id=1, cost=0).
     * Falls back to CZ rates when country is null, blank, or not found in config.
     */
    List<PFLShippingOptionDTO> getShippingOptions(String country);

    /** Convenience overload — equivalent to getShippingOptions("CZ"). */
    default List<PFLShippingOptionDTO> getShippingOptions() {
        return getShippingOptions("CZ");
    }

    /**
     * Returns all payment options. When {@code shippingOptionId} is provided, only options
     * compatible with that shipping method are returned (backward-compatible: null = return all).
     */
    List<PFLPaymentOptionDTO> getPaymentOptions(Integer shippingOptionId);

    /** Convenience overload — returns all payment options regardless of shipping. */
    default List<PFLPaymentOptionDTO> getPaymentOptions() {
        return getPaymentOptions(null);
    }
}
