package cz.antik.newsletter.model.artregional;

import java.util.List;

import lombok.Data;

@Data
public class ARProductFilterInput {
    private String q;
    private List<String> authorIds;
    private List<String> categoryIds;
    private List<String> subcategoryIds;
    private List<String> techniqueIds;
    private List<ARProductStatus> statuses;
    private Double priceFrom;
    private Double priceTo;
    private String usernameCreation;
    private String usernameUpdate;
    private String excludedCustomId;

    // paging and sorting
    private Integer page;
    private Integer size;
    private List<String> sortFields;
    private List<String> sortDirections;

    // caller context flags
    private boolean fromAdmin;
    private boolean loggedIn;
}