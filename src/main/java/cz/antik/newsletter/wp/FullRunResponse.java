package cz.antik.newsletter.wp;


import java.util.List;

public record FullRunResponse(
    List<String> links,
    List<ProductDetail> details
) { }