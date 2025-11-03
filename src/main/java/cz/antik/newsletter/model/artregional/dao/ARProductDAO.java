package cz.antik.newsletter.model.artregional.dao;

import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

import cz.antik.newsletter.model.artregional.ARProductStatus;
import cz.antik.newsletter.model.artregional.ARSignature;
import cz.antik.newsletter.model.common.BaseProduct;
import cz.antik.newsletter.model.common.Dimension;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@EqualsAndHashCode(callSuper = true) // Ensures equals and hashCode consider parent fields
@AllArgsConstructor
@SuperBuilder
@NoArgsConstructor
@Document(collection = "arproducts")
public class ARProductDAO extends BaseProduct {

    private String placement;

    private Long legacyId;

    @DBRef
    private List<ARCategoryDAO> categories = new ArrayList<>();

    @DBRef
    private List<ARCategoryDAO> subcategories = new ArrayList<>();

    private ARProductStatus status;

    private List<ARProductStatus> statuses = new ArrayList<>();

    private ARSignature signature;

    private List<ARSignature> signatures = new ArrayList<>();

    @DBRef
    private List<ARMotiveDAO> motives = new ArrayList<>();

    @DBRef
    private List<ARTechniqueDAO> techniques = new ArrayList<>();

    @DBRef
    private ARBackgroundDAO background;

    @DBRef
    private ARAuthorDAO author;

    private Dimension dimensionWithFrame;
    private Dimension dimensionWithoutFrame;
    // bez pasaparty
    private Dimension dimensionWithMount;
    // rozmery tiskové plochy
    private Dimension dimensionOfPrintingArea;

    private boolean dated;

    private Long datedYear;

    private boolean numbered;

    private String numberedValue;

    private String adjustment;

    private String shortDescription;

}