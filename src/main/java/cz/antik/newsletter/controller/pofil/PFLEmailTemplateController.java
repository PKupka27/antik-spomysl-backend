package cz.antik.newsletter.controller.pofil;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.model.pofil.dto.PFLEmailTemplateDTO;
import cz.antik.newsletter.service.pofil.PFLEmailTemplateService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/email-templates")
@RequiredArgsConstructor
public class PFLEmailTemplateController {

    private final PFLEmailTemplateService service;

    @GetMapping
    public ResponseEntity<List<PFLEmailTemplateDTO>> getAll() {
        return ResponseEntity.ok(service.getAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PFLEmailTemplateDTO> getById(@PathVariable String id) {
        return service.getById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<PFLEmailTemplateDTO> update(
        @PathVariable String id,
        @RequestBody PFLEmailTemplateDTO dto
    ) {
        return ResponseEntity.ok(service.update(id, dto));
    }
}
