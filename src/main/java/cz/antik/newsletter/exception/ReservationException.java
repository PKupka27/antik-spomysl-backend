package cz.antik.newsletter.exception;

import org.springframework.http.HttpStatus;

import lombok.Data;

@Data
public class ReservationException extends RuntimeException {
    private final HttpStatus status;
    private final String message;

    public ReservationException(HttpStatus status, String message) {
        super();
        this.message = message;
        this.status = status;
    }
}