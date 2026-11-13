package cz.antik.newsletter.service.pofil;

import cz.antik.newsletter.model.pofil.PFLProductFilterInput;
import cz.antik.newsletter.model.pofil.dto.PFLProductDTO;
import cz.antik.newsletter.model.pofil.dto.PFLProductPageDTO;

import java.util.Optional;

public interface PFLProductService {

    PFLProductPageDTO search(PFLProductFilterInput filter);

    Optional<PFLProductDTO> findByPofilId(Integer pofilId);

    PFLProductDTO patchVatIncluded(Integer pofilId, Boolean vatIncluded);
}
