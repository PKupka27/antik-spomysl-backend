package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

import cz.antik.newsletter.configuration.AppPofilAuthProperties;
import cz.antik.newsletter.configuration.AppPofilMailProperties;
import cz.antik.newsletter.configuration.AppPofilProperties;
import cz.antik.newsletter.configuration.JwtUtils;
import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;
import cz.antik.newsletter.model.pofil.dto.PFLMeResponse;
import cz.antik.newsletter.repository.pofil.PFLUserRepository;

import jakarta.servlet.http.HttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for PFLAuthServiceImpl.
 *
 * <p>Uses BCryptPasswordEncoder directly (no mocking) so that the hash/matches
 * round-trip correctly simulates the migration scenario.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PFLAuthServiceImplTest {

    @Mock private PFLUserRepository userRepository;
    @Mock private JwtUtils jwtUtils;
    @Mock private AppPofilAuthProperties authProps;
    @Mock private AppPofilMailProperties mailProps;
    @Mock private AppPofilProperties pofilProps;
    @Mock private PFLMailService mailService;
    @Mock private MongoTemplate mongoTemplate;

    /** Real encoder — tests the hash/verify round-trip. */
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(10);

    private PFLAuthServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PFLAuthServiceImpl(
            userRepository, passwordEncoder, jwtUtils,
            authProps, mailProps, pofilProps, mailService, mongoTemplate
        );
        when(authProps.cookieName()).thenReturn("pofil_auth");
        when(authProps.cookieMaxAgeSeconds()).thenReturn(2592000);
        when(authProps.cookieSecure()).thenReturn(false);
        when(jwtUtils.generatePflUserToken(anyString(), anyLong(), anyLong())).thenReturn("mock.jwt.token");
    }

    // ─── login: successful after migration from plaintext ────────────────────

    @Test
    void login_successAfterMigrationFromPlaintext() {
        String plaintext = "original-password";
        String hashed    = passwordEncoder.encode(plaintext);

        PFLUserDAO user = PFLUserDAO.builder()
            .id(1)
            .email("test@example.com")
            .name("Jan Novák")
            .password(hashed)
            .build();

        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));

        HttpServletResponse response = mock(HttpServletResponse.class);
        PFLMeResponse result = service.login("test@example.com", plaintext, response);

        assertThat(result.getEmail()).isEqualTo("test@example.com");
        assertThat(result.getName()).isEqualTo("Jan Novák");
        verify(response).addHeader(eq("Set-Cookie"), anyString());
        // save() must never be called — only targeted mongoTemplate updates
        verify(userRepository, never()).save(any());
    }

    // ─── login: email is normalized (trim + lowercase) ───────────────────────

    @Test
    void login_emailIsTrimmedAndLowercased() {
        String hashed = passwordEncoder.encode("pass");
        PFLUserDAO user = PFLUserDAO.builder().id(2).email("user@example.com").password(hashed).build();

        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        HttpServletResponse response = mock(HttpServletResponse.class);
        // Extra spaces and uppercase — must still resolve to the same user
        PFLMeResponse result = service.login("  USER@EXAMPLE.COM  ", "pass", response);
        assertThat(result.getEmail()).isEqualTo("user@example.com");
    }

    // ─── login: wrong password ────────────────────────────────────────────────

    @Test
    void login_wrongPassword_throwsAuthException() {
        String hashed = passwordEncoder.encode("correct-password");
        PFLUserDAO user = PFLUserDAO.builder().id(3).email("user@example.com").password(hashed).build();

        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        HttpServletResponse response = mock(HttpServletResponse.class);
        assertThatThrownBy(() -> service.login("user@example.com", "wrong-password", response))
            .isInstanceOf(PFLAuthException.class)
            .hasMessageContaining("Nesprávný");

        verify(response, never()).addHeader(anyString(), anyString());
    }

    // ─── login: missing password → same error as wrong password ─────────────

    @Test
    void login_missingPassword_sameErrorAsWrongPassword() {
        PFLUserDAO user = PFLUserDAO.builder().id(4).email("nopw@example.com").password(null).build();

        when(userRepository.findByEmailIgnoreCase("nopw@example.com")).thenReturn(Optional.of(user));

        HttpServletResponse response = mock(HttpServletResponse.class);
        assertThatThrownBy(() -> service.login("nopw@example.com", "anything", response))
            .isInstanceOf(PFLAuthException.class)
            // Must say "Nesprávný e-mail nebo heslo" — same as wrong password (no account enumeration)
            .hasMessageContaining("Nesprávný");
    }

    // ─── login: password > 72 UTF-8 bytes → 400 ─────────────────────────────

    @Test
    void login_passwordExceeds72Bytes_throwsIllegalArgumentException() {
        String over72 = "a".repeat(73); // 73 ASCII bytes = 73 UTF-8 bytes
        // Also try multi-byte chars: 37 × "č" = 74 bytes in UTF-8
        String over72Utf8 = "\u010d".repeat(37); // č = 2 bytes → 74 bytes
        assertThat(over72.getBytes(StandardCharsets.UTF_8)).hasSizeGreaterThan(72);
        assertThat(over72Utf8.getBytes(StandardCharsets.UTF_8)).hasSizeGreaterThan(72);

        HttpServletResponse response = mock(HttpServletResponse.class);
        assertThatThrownBy(() -> service.login("x@x.com", over72, response))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("72");
        assertThatThrownBy(() -> service.login("x@x.com", over72Utf8, response))
            .isInstanceOf(IllegalArgumentException.class);
    }

    // ─── login: unknown email ─────────────────────────────────────────────────

    @Test
    void login_unknownEmail_throwsAuthException() {
        when(userRepository.findByEmailIgnoreCase("nobody@example.com")).thenReturn(Optional.empty());

        HttpServletResponse response = mock(HttpServletResponse.class);
        assertThatThrownBy(() -> service.login("nobody@example.com", "pw", response))
            .isInstanceOf(PFLAuthException.class);
    }

    // ─── me: password never returned ─────────────────────────────────────────

    @Test
    void me_doesNotReturnPassword() {
        PFLUserDAO user = PFLUserDAO.builder()
            .id(5).email("me@example.com").name("Petr")
            .password("$2a$10$someHashValue").build();

        when(userRepository.findByEmailIgnoreCase("me@example.com")).thenReturn(Optional.of(user));

        PFLMeResponse result = service.me("me@example.com");
        assertThat(result.getEmail()).isEqualTo("me@example.com");
        boolean hasPasswordField = java.util.Arrays.stream(result.getClass().getDeclaredFields())
            .anyMatch(f -> f.getName().equalsIgnoreCase("password"));
        assertThat(hasPasswordField).isFalse();
    }

    // ─── resetPassword: expired token ────────────────────────────────────────

    @Test
    void resetPassword_expiredToken_throwsAuthException() {
        PFLUserDAO user = PFLUserDAO.builder()
            .id(6).email("reset@example.com")
            .passwordResetToken("expired-token")
            .passwordResetExpiresAt(Instant.now().getEpochSecond() - 1)
            .build();

        when(userRepository.findByPasswordResetToken("expired-token")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.resetPassword("expired-token", "newPass1!"))
            .isInstanceOf(PFLAuthException.class)
            .hasMessageContaining("vypršel");
    }

    // ─── resetPassword: success — targeted update, tokenVersion incremented ──

    @Test
    void resetPassword_validToken_usesTargetedUpdateAndDoesNotCallSave() {
        PFLUserDAO user = PFLUserDAO.builder()
            .id(7).email("reset2@example.com")
            .passwordResetToken("valid-token")
            .passwordResetExpiresAt(Instant.now().getEpochSecond() + 3600)
            .build();

        when(userRepository.findByPasswordResetToken("valid-token")).thenReturn(Optional.of(user));

        service.resetPassword("valid-token", "myNewPassword1!");

        // Key assertion: targeted update must be used — save() must NEVER be called
        verify(userRepository, never()).save(any());
        // mongoTemplate must have been called (tokenVersion increment + field update)
        assertThat(org.mockito.Mockito.mockingDetails(mongoTemplate).getInvocations()).isNotEmpty();
    }

    // ─── resetPassword: password > 72 UTF-8 bytes → 400 ─────────────────────

    @Test
    void resetPassword_passwordExceeds72Bytes_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> service.resetPassword("any-token", "b".repeat(73)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("72");
    }

    // ─── logout: increments tokenVersion for authenticated user ──────────────

    @Test
    void logout_authenticatedEmail_clearsCookieAndTouchesDatabase() {
        HttpServletResponse response = mock(HttpServletResponse.class);
        service.logout("user@example.com", response);

        verify(response).addHeader(eq("Set-Cookie"), anyString());
        // mongoTemplate must have been called to increment tokenVersion
        assertThat(org.mockito.Mockito.mockingDetails(mongoTemplate).getInvocations()).isNotEmpty();
    }

    @Test
    void logout_nullEmail_clearsCookieWithoutTouchingDatabase() {
        HttpServletResponse response = mock(HttpServletResponse.class);
        service.logout(null, response);

        verify(response).addHeader(eq("Set-Cookie"), anyString());
        // No DB interactions for unauthenticated logout
        assertThat(org.mockito.Mockito.mockingDetails(mongoTemplate).getInvocations()).isEmpty();
    }

    // ─── forgotPassword — emailBounced guard ─────────────────────────────────

    @Test
    void forgotPassword_bouncedHard_doesNotSendMailAndDoesNotStoreToken() {
        PFLUserDAO user = PFLUserDAO.builder()
            .id(20).email("bounced@example.com")
            .emailBounced(true).emailBounceType("hard").build();
        when(userRepository.findByEmailIgnoreCase("bounced@example.com")).thenReturn(Optional.of(user));

        service.forgotPassword("bounced@example.com");

        verify(mailService, never()).send(anyString(), any(), anyString(), anyString());
        verify(mongoTemplate, never()).updateFirst(any(), any(), any(Class.class));
    }

    @Test
    void forgotPassword_bouncedComplaint_doesNotSendMail() {
        PFLUserDAO user = PFLUserDAO.builder()
            .id(21).email("complaint@example.com")
            .emailBounced(true).emailBounceType("complaint").build();
        when(userRepository.findByEmailIgnoreCase("complaint@example.com")).thenReturn(Optional.of(user));

        service.forgotPassword("complaint@example.com");

        verify(mailService, never()).send(anyString(), any(), anyString(), anyString());
    }

    @Test
    void forgotPassword_notBounced_sendsResetMail() {
        PFLUserDAO user = PFLUserDAO.builder()
            .id(22).email("ok@example.com")
            .emailBounced(false).build();
        when(userRepository.findByEmailIgnoreCase("ok@example.com")).thenReturn(Optional.of(user));
        when(authProps.resetPasswordMailEnabled()).thenReturn(true);
        when(mailProps.enabled()).thenReturn(true);
        when(authProps.resetTokenTtlSeconds()).thenReturn(7200);
        when(pofilProps.webUrl()).thenReturn("https://pofil.cz");

        service.forgotPassword("ok@example.com");

        verify(mailService).send(eq("ok@example.com"), any(), anyString(), anyString());
    }

    @Test
    void forgotPassword_emailBouncedNull_sendsResetMail() {
        // Legacy document without emailBounced field — must NOT be treated as bounced
        PFLUserDAO user = PFLUserDAO.builder()
            .id(23).email("legacy@example.com")
            .emailBounced(null).build();
        when(userRepository.findByEmailIgnoreCase("legacy@example.com")).thenReturn(Optional.of(user));
        when(authProps.resetPasswordMailEnabled()).thenReturn(true);
        when(mailProps.enabled()).thenReturn(true);
        when(authProps.resetTokenTtlSeconds()).thenReturn(7200);
        when(pofilProps.webUrl()).thenReturn("https://pofil.cz");

        service.forgotPassword("legacy@example.com");

        verify(mailService).send(eq("legacy@example.com"), any(), anyString(), anyString());
    }

    // ─── confirmUser regression ───────────────────────────────────────────────

    @Test
    void confirmUser_via_userService_stillWorks() {
        PFLUserServiceImpl userService = new PFLUserServiceImpl(userRepository, mongoTemplate);
        when(userRepository.findByConfirmationToken("tok")).thenReturn(Optional.empty());
        assertThat(userService.confirmUser("tok")).isFalse();
    }
}
