package cz.antik.newsletter.model.pofil.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PFLResetPasswordRequest {

    @NotBlank
    private String token;

    /** New password in plain text — validated and hashed in service, never logged. */
    @NotBlank
    @Size(min = 6, max = 128)
    private String newPassword;
}
