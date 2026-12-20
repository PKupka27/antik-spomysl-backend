package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Stránka admin výpisu pofil produktů ({@code GET /pofil/admin/products}). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminProductPageDTO {

    private List<PFLAdminProductDTO> items;
    private long total;
    private int page;
    private int pageSize;
    private int totalPages;
}
