package cz.antik.newsletter.wp;


import jakarta.validation.constraints.NotBlank;

public record FullRunRequest(
    @NotBlank String baseUrl,
    @NotBlank String username,
    @NotBlank String password,
    @NotBlank String postType,   // approduct
    Integer maxPages             // optional
) { }