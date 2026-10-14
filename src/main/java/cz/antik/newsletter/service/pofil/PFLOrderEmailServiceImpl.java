package cz.antik.newsletter.service.pofil;

import org.springframework.stereotype.Service;

import cz.antik.newsletter.configuration.AppEmailProperties;
import cz.antik.newsletter.configuration.AppPofilMailProperties;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import lombok.RequiredArgsConstructor;

/**
 * Handles manual (admin-triggered) email sends for pofil orders.
 * Delegates rendering, sending, and emailLog recording to {@link PFLMailService}.
 */
@Service
@RequiredArgsConstructor
public class PFLOrderEmailServiceImpl implements PFLOrderEmailService {

    private final PFLMailService mailService;
    private final PFLOrderRepository orderRepository;
    private final AppPofilMailProperties mailProps;
    private final AppEmailProperties emailProps;

    @Override
    public void sendOrderEmail(String orderNumber, String templateKey) {
        PFLOrderDAO order = orderRepository.findByOrderNumber(orderNumber)
            .orElseThrow(() -> new PFLNotFoundException("Order not found: " + orderNumber));

        String shopTo = mailProps.shopTo() != null ? mailProps.shopTo() : emailProps.sendTo();
        // CANCELLED template always CCs the shop; otherwise send to customer only
        String cc = PFLOrderEventListener.TMPL_ORDER_CANCELLED.equals(templateKey) ? shopTo : null;

        mailService.sendForOrder(order, templateKey, "", order.getCustomerEmail(), cc, true);
    }
}
