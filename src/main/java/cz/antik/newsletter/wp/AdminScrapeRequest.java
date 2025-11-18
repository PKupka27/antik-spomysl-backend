package cz.antik.newsletter.wp;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AdminScrapeRequest(
    @NotBlank String baseUrl,
    @NotBlank String username,
    @NotBlank String password,
    @NotNull List<String> urls
) { }