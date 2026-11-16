package cz.antik.newsletter.service.pofil;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public class PFLOrderValidationException extends RuntimeException {

    private final List<Integer> unavailablePofilIds;
    /** Current stock per unavailable pofilId, fetched after the failed reservation attempt. */
    private final Map<Integer, Integer> availableStock;

    public PFLOrderValidationException(List<Integer> unavailablePofilIds, Map<Integer, Integer> availableStock) {
        super("Products unavailable: " + unavailablePofilIds);
        this.unavailablePofilIds = unavailablePofilIds;
        this.availableStock = availableStock != null ? availableStock : Collections.emptyMap();
    }

    public PFLOrderValidationException(List<Integer> unavailablePofilIds) {
        this(unavailablePofilIds, Collections.emptyMap());
    }

    public List<Integer> getUnavailablePofilIds() {
        return unavailablePofilIds;
    }

    public Map<Integer, Integer> getAvailableStock() {
        return availableStock;
    }
}
