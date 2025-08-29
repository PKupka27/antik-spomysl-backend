package cz.antik.newsletter.wp;

import java.util.List;

public record ProductDetail(
    String url,
    String title,        // NEW: <h1>…</h1>
    String id,
    String rozmery,
    String popis,
    String kauce,
    String pocetKusu,
    String mainImage,
    List<String> otherImages,
    String error
) {
    public static ProductDetail error(String url, String message) {
        return new ProductDetail(url, null, null, null, null, null, null, null, List.of(), message);
    }
}