package cz.antik.newsletter.service.pofil.event;

import org.springframework.context.ApplicationEvent;

import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;

public class PFLOrderCreatedEvent extends ApplicationEvent {

    private final PFLOrderDAO order;

    public PFLOrderCreatedEvent(Object source, PFLOrderDAO order) {
        super(source);
        this.order = order;
    }

    public PFLOrderDAO getOrder() {
        return order;
    }
}
