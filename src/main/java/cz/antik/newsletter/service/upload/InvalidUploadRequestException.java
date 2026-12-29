package cz.antik.newsletter.service.upload;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Neplatný požadavek na presigned upload → HTTP 400. */
public class InvalidUploadRequestException extends ResponseStatusException {

    public InvalidUploadRequestException(String reason) {
        super(HttpStatus.BAD_REQUEST, reason);
    }
}
