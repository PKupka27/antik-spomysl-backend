package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLArchivedProductDTO {

    private String id;

    private Integer pofilId;
    private Integer ident;

    private String title;
    private String description;

    /** Archivní EUR cena (beze změny). */
    private Double price;
    /** Cena v celých Kč (z archivního dokumentu). */
    private Long priceCzk;
    private Integer categoryId;
    private List<Integer> categoryIds;
    private String categoryName;

    private String era;
    private String condition;

    private String imageFrontUrl;
    private String imageBackUrl;

    private String publisher;
    private String photographer;
    private String technique;

    private Boolean isAuction;

    private Integer stock;
    private Integer discount;

    private String adminStatus;
    private String insertedAt;
    private String soldAt;
}
