package cz.antik.newsletter.wp;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AdminScrapeRequest(
    @NotBlank String baseUrl,
    @NotBlank String username,
    @NotBlank String password,
    @NotNull List<String> urls
) { }