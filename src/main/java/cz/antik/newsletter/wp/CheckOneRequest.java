package cz.antik.newsletter.wp;

import jakarta.validation.constraints.NotBlank;

public record CheckOneRequest(
    @NotBlank String baseUrl,   // https://pujcovna-spomysl.cz
    @NotBlank String username,
    @NotBlank String password,
    @NotBlank String detailUrl  // e.g. https://pujcovna-spomysl.cz/produkt/kavomlynek/
) {}