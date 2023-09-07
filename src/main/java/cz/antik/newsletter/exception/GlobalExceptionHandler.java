package cz.antik.newsletter.exception;


import org.modelmapper.spi.ErrorMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;

import java.util.Date;

@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(value = {ApiException.class})
    public ResponseEntity<ApiException> customException(ApiException ex) {
        return new ResponseEntity<ApiException>(ex, ex.getStatus());
    }

    @ExceptionHandler(value = {Exception.class})
    public ResponseEntity<String> generalException(Exception ex) {
        return new ResponseEntity<String>(ex.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
    }

//    @ExceptionHandler(value = TokenRefreshException.class)
//    @ResponseStatus(HttpStatus.FORBIDDEN)
//    public ResponseEntity<ApiException> handleTokenRefreshException(TokenRefreshException ex, WebRequest request) {
//        return new ResponseEntity<ApiException>(ex, (HttpStatusCode) HttpStatus.INTERNAL_SERVER_ERROR);
//    }
}
