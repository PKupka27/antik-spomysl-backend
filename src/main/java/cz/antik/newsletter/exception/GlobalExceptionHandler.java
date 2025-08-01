package cz.antik.newsletter.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
class GlobalExceptionHandler {

    Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(value = {ApiException.class})
    public ResponseEntity<ApiException> customException(ApiException ex) {
        logger.error(ex.getMessage());
        return new ResponseEntity<ApiException>(ex, ex.getStatus());
    }

    @ExceptionHandler(value = {ReservationException.class})
    public ReservationException customException(ReservationException ex) {
        logger.error(ex.getMessage());

        return ex;
    }

    @ExceptionHandler(value = {Exception.class})
    public ResponseEntity<String> generalException(Exception ex) {
        logger.error(ex.getMessage());
        return new ResponseEntity<String>(ex.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
    }
}