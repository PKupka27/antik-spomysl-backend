package cz.antik.newsletter.wp;

import jakarta.validation.constraints.NotBlank;

public record AdminListRequest(
    @NotBlank String baseUrl,   // http://pujcovna-spomysl.cz
    @NotBlank String username,
    @NotBlank String password,
    @NotBlank String postType,  // approduct
    Integer maxPages            // optional
) { }