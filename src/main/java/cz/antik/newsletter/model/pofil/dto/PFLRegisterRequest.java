package cz.antik.newsletter.model.pofil.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PFLRegisterRequest {

    @NotBlank
    @Email
    private String email;

    // Trim + lowercase before @Email validation — same pattern as PFLLoginRequest
    public void setEmail(String email) {
        this.email = email != null ? email.trim().toLowerCase() : null;
    }

    /** Raw password — BCrypt-hashed in service. Never logged or stored in plain text. */
    @NotBlank
    @Size(min = 8, max = 128, message = "Heslo musí mít alespoň 8 znaků.")
    private String password;

    @NotBlank
    @Size(max = 100)
    private String firstName;

    @NotBlank
    @Size(max = 100)
    private String lastName;

    /**
     * Honeypot field — must remain blank for real users. Bots that fill in every visible
     * field will populate this hidden input, revealing themselves. If non-blank, the
     * registration is silently discarded (no error shown — the bot should not know it failed).
     */
    private String website;
}
