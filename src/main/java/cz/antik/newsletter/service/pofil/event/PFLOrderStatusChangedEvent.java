package cz.antik.newsletter.service.pofil.event;

import org.springframework.context.ApplicationEvent;

import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;

public class PFLOrderStatusChangedEvent extends ApplicationEvent {

    private final PFLOrderDAO order;
    private final String newStatus;
    private final boolean sendEmail;
    private final String emailText;

    public PFLOrderStatusChangedEvent(Object source, PFLOrderDAO order, String newStatus, boolean sendEmail) {
        this(source, order, newStatus, sendEmail, null);
    }

    public PFLOrderStatusChangedEvent(Object source, PFLOrderDAO order, String newStatus, boolean sendEmail, String emailText) {
        super(source);
        this.emailText = emailText;
        this.order = order;
        this.newStatus = newStatus;
        this.sendEmail = sendEmail;
    }

    public PFLOrderDAO getOrder() { return order; }
    public String getNewStatus() { return newStatus; }
    public boolean isSendEmail() { return sendEmail; }
    /** Optional admin-edited email body (plain text); null → template default. */
    public String getEmailText() { return emailText; }
}
