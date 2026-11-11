package cz.antik.newsletter.controller.pofil;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import cz.antik.newsletter.model.pofil.dto.PFLForgotPasswordRequest;
import cz.antik.newsletter.model.pofil.dto.PFLLoginRequest;
import cz.antik.newsletter.model.pofil.dto.PFLMeResponse;
import cz.antik.newsletter.model.pofil.dto.PFLRegisterRequest;
import cz.antik.newsletter.model.pofil.dto.PFLResetPasswordRequest;
import cz.antik.newsletter.service.pofil.PFLAuthService;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/auth")
@RequiredArgsConstructor
public class PFLAuthController {

    private final PFLAuthService authService;

    /**
     * Registration: creates a new customer account, sets an httpOnly {@code pofil_auth} cookie
     * (auto-login), and optionally sends a welcome email.
     *
     * <p>Always returns the same neutral 200 response regardless of whether the email already
     * exists. When it does exist, a password-reset email is sent to that address instead —
     * this prevents account enumeration. Rate-limited: 5 attempts per minute per IP.
     */
    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register(
        @Valid @RequestBody PFLRegisterRequest req,
        HttpServletResponse response
    ) {
        authService.register(req, response);
        return ResponseEntity.ok(Map.of(
            "message", "Pokud je zadaný e-mail dostupný, brzy obdržíte potvrzení."
        ));
    }

    /**
     * Login: validates credentials and sets an httpOnly {@code pofil_auth} cookie.
     * Rate-limited: 5 attempts per minute per IP (PFLAuthRateLimitFilter).
     */
    @PostMapping("/login")
    public ResponseEntity<PFLMeResponse> login(
        @Valid @RequestBody PFLLoginRequest req,
        HttpServletResponse response
    ) {
        PFLMeResponse user = authService.login(req.getEmail(), req.getPassword(), response);
        return ResponseEntity.ok(user);
    }

    /**
     * Logout: clears the {@code pofil_auth} cookie and invalidates the session token.
     * When called by an authenticated user their {@code tokenVersion} is incremented,
     * which invalidates any other active sessions for the same account.
     */
    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(
        @AuthenticationPrincipal String email,
        HttpServletResponse response
    ) {
        authService.logout(email, response);
        return ResponseEntity.ok(Map.of("message", "Odhlášení proběhlo úspěšně."));
    }

    /**
     * Returns the authenticated customer's profile (name, email, address).
     * Password and tokens are never included. Requires ROLE_POFIL_USER.
     */
    @GetMapping("/me")
    public ResponseEntity<PFLMeResponse> me(@AuthenticationPrincipal String email) {
        return ResponseEntity.ok(authService.me(email));
    }

    /**
     * Initiates password reset. Always returns the same neutral response to avoid leaking
     * whether the email exists. Rate-limited: 3 attempts per 10 minutes per IP.
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(
        @Valid @RequestBody PFLForgotPasswordRequest req
    ) {
        authService.forgotPassword(req.getEmail());
        return ResponseEntity.ok(Map.of(
            "message", "Pokud je e-mail registrován, obdržíte odkaz pro resetování hesla."
        ));
    }

    /**
     * Resets the password using the token from the forgot-password email.
     * Token is single-use and expires after 2 hours.
     */
    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(
        @Valid @RequestBody PFLResetPasswordRequest req
    ) {
        authService.resetPassword(req.getToken(), req.getNewPassword());
        return ResponseEntity.ok(Map.of("message", "Heslo bylo úspěšně změněno. Nyní se můžete přihlásit."));
    }
}
