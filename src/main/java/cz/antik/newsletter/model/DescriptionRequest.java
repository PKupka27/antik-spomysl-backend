package cz.antik.newsletter.model;

import java.util.List;

public record DescriptionRequest(
    String imageUrl,
    List<String> otherImages,
    String keywords,
    String additionalQuery,
    String productPlacement
) {}