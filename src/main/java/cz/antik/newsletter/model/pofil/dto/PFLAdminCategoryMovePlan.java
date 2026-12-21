package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Plán (a u dryRun náhled) přesunu kategorie ve stromu. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminCategoryMovePlan {

    private boolean dryRun;
    private Integer fromParentId;
    private Integer toParentId;
    private Integer oldLevel;
    private Integer newLevel;
    /** Počet kategorií v přesouvaném podstromu včetně přesouvané. */
    private int subtreeSize;
    private long affectedProducts;
    private long affectedArchivedProducts;
    private boolean requiresConfirmation;
    private List<String> warnings;
}
