package cz.antik.newsletter.service.vykup;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Neplatný vstup nebo stav příjemky → HTTP 400. */
public class VykupValidationException extends ResponseStatusException {

    public VykupValidationException(String reason) {
        super(HttpStatus.BAD_REQUEST, reason);
    }
}
