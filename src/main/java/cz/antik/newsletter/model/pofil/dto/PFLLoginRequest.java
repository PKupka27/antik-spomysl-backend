package cz.antik.newsletter.model.pofil.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PFLLoginRequest {

    @NotBlank
    @Email
    private String email;

    /** Raw password — validated in service, never logged or stored in plain text. */
    @NotBlank
    @Size(max = 128)
    private String password;
}
