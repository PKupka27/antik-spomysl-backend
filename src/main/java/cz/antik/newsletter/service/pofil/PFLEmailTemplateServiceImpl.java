package cz.antik.newsletter.service.pofil;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.dao.PFLEmailTemplateDAO;
import cz.antik.newsletter.model.pofil.dto.PFLEmailTemplateDTO;
import cz.antik.newsletter.repository.pofil.PFLEmailTemplateRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PFLEmailTemplateServiceImpl implements PFLEmailTemplateService {

    private final PFLEmailTemplateRepository repository;

    @Override
    public List<PFLEmailTemplateDTO> getAll() {
        return repository.findAllByOrderByTypeAscLabelAsc().stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    @Override
    public Optional<PFLEmailTemplateDTO> getById(String id) {
        return repository.findById(id).map(this::toDTO);
    }

    @Override
    public PFLEmailTemplateDTO update(String id, PFLEmailTemplateDTO dto) {
        PFLEmailTemplateDAO dao = repository.findById(id)
            .orElseThrow(() -> new RuntimeException("Email template not found: " + id));
        dao.setSubject(dto.getSubject());
        dao.setBody(dto.getBody());
        dao.setLabel(dto.getLabel());
        dao.setActive(dto.isActive());
        dao.setUpdatedAt(Instant.now().getEpochSecond());
        return toDTO(repository.save(dao));
    }

    @Override
    public void delete(String id) {
        repository.deleteById(id);
    }

    private PFLEmailTemplateDTO toDTO(PFLEmailTemplateDAO dao) {
        return PFLEmailTemplateDTO.builder()
            .id(dao.getId())
            .key(dao.getKey())
            .label(dao.getLabel())
            .subject(dao.getSubject())
            .body(dao.getBody())
            .variables(dao.getVariables())
            .type(dao.getType())
            .active(dao.isActive())
            .createdAt(dao.getCreatedAt())
            .updatedAt(dao.getUpdatedAt())
            .build();
    }
}
