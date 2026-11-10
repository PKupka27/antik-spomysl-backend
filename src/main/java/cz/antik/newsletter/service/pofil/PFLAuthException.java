package cz.antik.newsletter.service.pofil;

/** Thrown when pofil customer authentication fails (wrong credentials, missing password, etc.). */
public class PFLAuthException extends RuntimeException {

    public PFLAuthException(String message) {
        super(message);
    }
}
