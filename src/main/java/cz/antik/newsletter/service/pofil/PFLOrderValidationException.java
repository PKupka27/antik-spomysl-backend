package cz.antik.newsletter.service.pofil;

import java.util.List;

public class PFLOrderValidationException extends RuntimeException {

    private final List<Integer> unavailablePofilIds;

    public PFLOrderValidationException(List<Integer> unavailablePofilIds) {
        super("Products unavailable: " + unavailablePofilIds);
        this.unavailablePofilIds = unavailablePofilIds;
    }

    public List<Integer> getUnavailablePofilIds() {
        return unavailablePofilIds;
    }
}
