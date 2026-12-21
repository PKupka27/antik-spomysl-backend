package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Admin pohled na pofil kategorii ({@code /pofil/admin/categories}). Ve výpisu jsou {@code path},
 * počty produktů, {@code deleteBlockers} a {@code canDelete} null – plní je jen detail.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminCategoryDTO {

    private Integer id;

    private String nameCs;
    private String nameEn;
    private String nameDe;
    private String nameFr;

    private String slug;
    private Integer level;
    private Integer parentId;
    /** Legacy počet (web skrývá kategorie s itemCount ≤ 0); přepočet jen přes /recount. */
    private Integer itemCount;
    private Integer childCount;

    // ─── jen detail ─────────────────────────────────────────────────────────
    /** Předci od kořene po rodiče. */
    private List<PFLAdminCategoryRefDTO> path;
    /** pflProducts s categoryIds ∋ id (všechny stavy); null = nepodařilo se spočítat. */
    private Long productCount;
    /** pflArchivedProducts s categoryIds ∋ id nebo categoryId == id; null = nepodařilo se spočítat. */
    private Long archivedProductCount;
    /** Důvody, proč kategorii nelze smazat (česky); prázdné = lze smazat. */
    private List<String> deleteBlockers;
    private Boolean canDelete;
}
