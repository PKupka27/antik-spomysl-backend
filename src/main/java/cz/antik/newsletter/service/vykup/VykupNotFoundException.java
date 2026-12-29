package cz.antik.newsletter.service.vykup;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Příjemka / položka neexistuje → HTTP 404. */
public class VykupNotFoundException extends ResponseStatusException {

    public VykupNotFoundException(String reason) {
        super(HttpStatus.NOT_FOUND, reason);
    }
}
