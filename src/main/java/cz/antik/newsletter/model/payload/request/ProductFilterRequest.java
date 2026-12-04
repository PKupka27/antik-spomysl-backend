package cz.antik.newsletter.model.payload.request;

import java.util.List;

import cz.antik.newsletter.model.ProductPlacement;
import cz.antik.newsletter.model.antik.ProductStatus;

import lombok.Data;

@Data
public class ProductFilterRequest {
    // fulltext query (case-insensitive contains)
    private String q;

    // filters (all optional)
    private List<ProductPlacement> placements;      // if null/empty -> no filter
    private List<ProductStatus> statuses;           // if null/empty -> no filter
    private Double priceFrom;                       // inclusive
    private Double priceTo;                         // inclusive
    private List<String> categories;                // match ANY of provided categories
    private List<String> subcategories;             // match ANY of provided subcategories
    private String usernameCreation;
    private String usernameUpdate;
    private String rentalSection;
    private String rentalPlacement;
    private String category;
    private String excludedCustomId;
    private String keyword;                         // exact, case-insensitive match of one element of keywords
    private Integer limit;

    // sorting
    // e.g. ["publicated","price"] + ["desc","asc"]
    private List<String> sortFields;
    private List<String> sortDirections;

    // caller context flags
    private boolean fromAdmin;                      // true = admin (see everything)
    private boolean loggedIn;                       // non-admin but logged-in
}