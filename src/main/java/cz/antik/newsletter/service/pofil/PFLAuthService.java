package cz.antik.newsletter.service.pofil;

import cz.antik.newsletter.model.pofil.dto.PFLMeResponse;
import cz.antik.newsletter.model.pofil.dto.PFLRegisterRequest;

import jakarta.servlet.http.HttpServletResponse;

public interface PFLAuthService {

    /**
     * Validates credentials and, on success, sets an httpOnly {@code pofil_auth} cookie on the
     * response. Returns the user profile that should be sent back to the caller.
     *
     * @throws PFLAuthException on wrong email/password, missing password, or inactive account
     */
    PFLMeResponse login(String email, String rawPassword, HttpServletResponse response);

    /**
     * Clears the {@code pofil_auth} cookie by setting Max-Age=0 and, when {@code email} is
     * non-null (authenticated logout), increments {@code tokenVersion} to invalidate
     * any other active sessions for this account.
     *
     * @param email authenticated user's email, or {@code null} for unauthenticated calls
     */
    void logout(String email, HttpServletResponse response);

    /**
     * Returns the authenticated customer's profile.
     *
     * @param email email extracted from the validated pofil_auth cookie
     */
    PFLMeResponse me(String email);

    /**
     * Generates a password-reset token and — if reset mail is enabled in config — sends the
     * reset link to the given address. Always responds with the same neutral message regardless of
     * whether the email exists, to avoid leaking account information.
     *
     * @param email address submitted by the user
     */
    void forgotPassword(String email);

    /**
     * Validates the reset token (existence, expiry) and stores the new BCrypt-hashed password.
     * The token is deleted after a successful reset (single-use).
     *
     * @throws PFLAuthException if the token is invalid or expired
     */
    void resetPassword(String token, String newRawPassword);

    /**
     * Registers a new customer. On success: saves the user, sets an httpOnly auth cookie
     * (auto-login), and optionally sends a welcome email.
     *
     * <p>When the email already exists the same neutral response is returned (no cookie is set)
     * and a password-reset email is sent to the existing account — this prevents leaking whether
     * the address is registered (account enumeration).
     *
     * <p>Honeypot: if {@code req.getWebsite()} is non-blank the request is silently discarded.
     */
    void register(PFLRegisterRequest req, HttpServletResponse response);
}
