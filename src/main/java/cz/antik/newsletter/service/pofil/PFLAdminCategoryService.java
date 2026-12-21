package cz.antik.newsletter.service.pofil;

import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryCreateRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryListDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRecountRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRecountResult;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryUpdateRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryUpdateResult;

/** Admin správa pofil kategorií (kolekce {@code pflCategories}). */
public interface PFLAdminCategoryService {

    PFLAdminCategoryListDTO list();

    PFLAdminCategoryDTO get(Integer id);

    PFLAdminCategoryDTO create(PFLAdminCategoryCreateRequest request);

    PFLAdminCategoryUpdateResult update(Integer id, PFLAdminCategoryUpdateRequest request, boolean dryRun);

    void delete(Integer id);

    PFLAdminCategoryRecountResult recount(Integer id, PFLAdminCategoryRecountRequest request);
}
