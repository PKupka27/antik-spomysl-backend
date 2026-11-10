package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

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
import static org.mockito.ArgumentMatchers.anyString;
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

    /** Real encoder — tests the hash/verify round-trip. */
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(10);

    private PFLAuthServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PFLAuthServiceImpl(
            userRepository, passwordEncoder, jwtUtils,
            authProps, mailProps, pofilProps, mailService
        );
        when(authProps.cookieName()).thenReturn("pofil_auth");
        when(authProps.cookieMaxAgeSeconds()).thenReturn(2592000);
        when(authProps.cookieSecure()).thenReturn(false);
        when(jwtUtils.generatePflUserToken(anyString(), any(long.class))).thenReturn("mock.jwt.token");
    }

    // ─── login: successful after migration from plaintext ────────────────────

    @Test
    void login_successAfterMigrationFromPlaintext() {
        // Simulate a user whose password was migrated from plaintext to BCrypt
        String plaintext = "original-password";
        String hashed    = passwordEncoder.encode(plaintext);

        PFLUserDAO user = PFLUserDAO.builder()
            .id(1)
            .email("test@example.com")
            .name("Jan Novák")
            .password(hashed)
            .build();

        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(any())).thenReturn(user);

        HttpServletResponse response = mock(HttpServletResponse.class);
        PFLMeResponse result = service.login("test@example.com", plaintext, response);

        assertThat(result.getEmail()).isEqualTo("test@example.com");
        assertThat(result.getName()).isEqualTo("Jan Novák");
        verify(response).addHeader(org.mockito.ArgumentMatchers.eq("Set-Cookie"),
                                   org.mockito.ArgumentMatchers.contains("pofil_auth"));
    }

    // ─── login: wrong password ────────────────────────────────────────────────

    @Test
    void login_wrongPassword_throwsAuthException() {
        String hashed = passwordEncoder.encode("correct-password");

        PFLUserDAO user = PFLUserDAO.builder()
            .id(2).email("user@example.com").password(hashed).build();

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));

        HttpServletResponse response = mock(HttpServletResponse.class);
        assertThatThrownBy(() -> service.login("user@example.com", "wrong-password", response))
            .isInstanceOf(PFLAuthException.class)
            .hasMessageContaining("Nesprávný");

        verify(response, never()).addHeader(anyString(), anyString());
    }

    // ─── login: missing password ──────────────────────────────────────────────

    @Test
    void login_missingPassword_throwsAuthException() {
        PFLUserDAO user = PFLUserDAO.builder()
            .id(3).email("nopw@example.com").password(null).build();

        when(userRepository.findByEmail("nopw@example.com")).thenReturn(Optional.of(user));

        HttpServletResponse response = mock(HttpServletResponse.class);
        assertThatThrownBy(() -> service.login("nopw@example.com", "anything", response))
            .isInstanceOf(PFLAuthException.class)
            .hasMessageContaining("nema nastavene heslo");
    }

    // ─── login: unknown email ─────────────────────────────────────────────────

    @Test
    void login_unknownEmail_throwsAuthException() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        HttpServletResponse response = mock(HttpServletResponse.class);
        assertThatThrownBy(() -> service.login("nobody@example.com", "pw", response))
            .isInstanceOf(PFLAuthException.class);
    }

    // ─── me: password never returned ─────────────────────────────────────────

    @Test
    void me_doesNotReturnPassword() {
        PFLUserDAO user = PFLUserDAO.builder()
            .id(4).email("me@example.com").name("Petr")
            .password("$2a$10$someHashValue").build();

        when(userRepository.findByEmail("me@example.com")).thenReturn(Optional.of(user));

        PFLMeResponse result = service.me("me@example.com");

        assertThat(result.getEmail()).isEqualTo("me@example.com");
        // PFLMeResponse has no password field — this test confirms the type itself
        // has no such accessor. If the method were added the compilation would fail here.
        assertThat(result).isNotNull();

        // Verify via reflection that the response object doesn't expose a 'password' getter
        boolean hasPasswordField = java.util.Arrays.stream(result.getClass().getDeclaredFields())
            .anyMatch(f -> f.getName().equalsIgnoreCase("password"));
        assertThat(hasPasswordField).isFalse();
    }

    // ─── resetPassword: expired token ────────────────────────────────────────

    @Test
    void resetPassword_expiredToken_throwsAuthException() {
        PFLUserDAO user = PFLUserDAO.builder()
            .id(5).email("reset@example.com")
            .passwordResetToken("expired-token")
            .passwordResetExpiresAt(Instant.now().getEpochSecond() - 1) // already expired
            .build();

        when(userRepository.findByPasswordResetToken("expired-token")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.resetPassword("expired-token", "newPass1!"))
            .isInstanceOf(PFLAuthException.class)
            .hasMessageContaining("vypršel");
    }

    // ─── resetPassword: success ───────────────────────────────────────────────

    @Test
    void resetPassword_validToken_hashesAndClearsToken() {
        PFLUserDAO user = PFLUserDAO.builder()
            .id(6).email("reset2@example.com")
            .passwordResetToken("valid-token")
            .passwordResetExpiresAt(Instant.now().getEpochSecond() + 3600)
            .build();

        when(userRepository.findByPasswordResetToken("valid-token")).thenReturn(Optional.of(user));

        ArgumentCaptor<PFLUserDAO> captor = ArgumentCaptor.forClass(PFLUserDAO.class);
        when(userRepository.save(captor.capture())).thenReturn(user);

        service.resetPassword("valid-token", "myNewPassword1!");

        PFLUserDAO saved = captor.getValue();
        assertThat(saved.getPasswordResetToken()).isNull();
        assertThat(saved.getPasswordResetExpiresAt()).isNull();
        // Password must be a BCrypt hash, not the plaintext
        assertThat(saved.getPassword()).startsWith("$2");
        assertThat(passwordEncoder.matches("myNewPassword1!", saved.getPassword())).isTrue();
    }

    // ─── confirm /pofil/users/confirm/{token} still works (regression) ───────

    @Test
    void confirmUser_via_userService_stillWorks() {
        // PFLUserServiceImpl.confirmUser is not affected by auth changes
        PFLUserServiceImpl userService = new PFLUserServiceImpl(userRepository, null);
        when(userRepository.findByConfirmationToken("tok")).thenReturn(Optional.empty());
        assertThat(userService.confirmUser("tok")).isFalse();
    }
}
