package cz.antik.newsletter.model.artregional.dto;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import cz.antik.newsletter.model.artregional.ARProductStatus;
import cz.antik.newsletter.model.artregional.ARSignature;
import cz.antik.newsletter.model.common.Dimension;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ARProductDTO {

    private String id;

    private String title;

    private Double price;

    private String productImageUrl;

    private List<String> otherImagesUrl;

    private String customId;

    private String description;

    private Instant dateCreated;

    private Instant lastUpdated;

    private Instant publicated;

    private String usernameCreation;

    private String usernameUpdate;

    private String additionalInfo;

    private String placement;

    private List<ARCategoryDTO> categories = new ArrayList<>();

    private List<ARCategoryDTO> subcategories = new ArrayList<>();

    private ARProductStatus status;
    private List<ARProductStatus> statuses;

    private ARSignature signature;
    private List<ARSignature> signatures = new ArrayList<>();

    private List<ARMotiveDTO> motives = new ArrayList<>();

    private List<ARTechniqueDTO> techniques = new ArrayList<>();

    private ARBackgroundDTO background;
    private ARAuthorDTO author;

    private Dimension dimensionWithFrame;
    private Dimension dimensionWithoutFrame;
    // bez pasaparty
    private Dimension dimensionWithMount;
    // rozmery tiskové plochy
    private Dimension dimensionOfPrintingArea;

    private boolean dated;

    private Long datedYear;

    private String adjustment;

    private String shortDescription;

    private boolean numbered;

    private String numberedValue;

}