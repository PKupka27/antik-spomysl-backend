package cz.antik.newsletter.service.pofil;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dto.PFLEmailTemplateDTO;

public interface PFLEmailTemplateService {

    List<PFLEmailTemplateDTO> getAll();

    Optional<PFLEmailTemplateDTO> getById(String id);

    PFLEmailTemplateDTO update(String id, PFLEmailTemplateDTO dto);

    void delete(String id);
}
