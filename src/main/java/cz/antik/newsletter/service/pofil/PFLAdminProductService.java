package cz.antik.newsletter.service.pofil;

import cz.antik.newsletter.model.pofil.dto.PFLAdminProductDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminProductPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminProductUpdateRequest;

/** Admin výpis všech stavů a editace pofil produktů (bez fotek). */
public interface PFLAdminProductService {

    /**
     * @param status ALL | FOR_SALE | SOLD | HIDDEN | RESERVED (null = ALL)
     * @param sort   "" | price_asc | price_desc | title_asc | title_desc | id_asc | id_desc
     */
    PFLAdminProductPageDTO search(String status, String query, Integer categoryId, String sort, int page, int size);

    PFLAdminProductDTO get(Integer pofilId);

    PFLAdminProductDTO update(Integer pofilId, PFLAdminProductUpdateRequest request);
}
