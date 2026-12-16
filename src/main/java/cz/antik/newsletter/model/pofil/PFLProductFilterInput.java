package cz.antik.newsletter.model.pofil;

import lombok.Data;

@Data
public class PFLProductFilterInput {

    private Integer categoryId;
    private Integer page;
    private Integer pageSize;
    private String sort;
    private Boolean isAuction;
    private String query;
    /** @deprecated EUR alias – přepočte se na priceMinCzk = ceil(priceMin × kurz). */
    @Deprecated
    private Double priceMin;
    /** @deprecated EUR alias – přepočte se na priceMaxCzk = floor(priceMax × kurz). */
    @Deprecated
    private Double priceMax;
    /** Minimální cena v celých Kč (má přednost před priceMin). */
    private Long priceMinCzk;
    /** Maximální cena v celých Kč (má přednost před priceMax). */
    private Long priceMaxCzk;
    private String condition;
    private String era;
}
