package cz.antik.newsletter.model.pofil.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PFLForgotPasswordRequest {

    @NotBlank
    @Email
    private String email;
}
