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
    private Double priceMin;
    private Double priceMax;
    private String condition;
    private String era;
}
