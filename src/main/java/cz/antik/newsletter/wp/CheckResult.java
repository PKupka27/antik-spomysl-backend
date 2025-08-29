package cz.antik.newsletter.wp;

import java.util.List;

public record CheckResult(
    String requestedUrl,
    String finalUrl,
    int httpStatus,
    boolean ok,
    String reason,
    String title,
    String id,
    String rozmery,
    String kauce,
    List<String> imageLinks
) {}