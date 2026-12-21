package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Výsledek přepočtu itemCount (každá kategorie svůj počet, ne součet). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminCategoryRecountResult {

    private boolean applied;
    private List<Item> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Item {
        private Integer id;
        private String nameCs;
        private Integer oldItemCount;
        private Long newItemCount;
    }
}
