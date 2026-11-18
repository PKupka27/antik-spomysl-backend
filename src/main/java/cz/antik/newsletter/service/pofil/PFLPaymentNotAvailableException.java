package cz.antik.newsletter.service.pofil;

public class PFLPaymentNotAvailableException extends RuntimeException {
    public PFLPaymentNotAvailableException(String message) {
        super(message);
    }
}
