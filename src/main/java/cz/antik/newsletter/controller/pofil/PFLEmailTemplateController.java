package cz.antik.newsletter.controller.pofil;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dto.PFLEmailTemplateDTO;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import cz.antik.newsletter.service.pofil.PFLEmailTemplateService;
import cz.antik.newsletter.service.pofil.PFLMailService;
import cz.antik.newsletter.service.pofil.PFLNotFoundException;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/email-templates")
@RequiredArgsConstructor
public class PFLEmailTemplateController {

    private final PFLEmailTemplateService service;
    private final PFLMailService mailService;
    private final PFLOrderRepository orderRepository;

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

    /**
     * Renders a template with values from a real order (for admin preview).
     * Returns {@code {"subject": "...", "html": "..."}} without sending anything.
     *
     * @param key         template key (path variable)
     * @param orderNumber order to use for variable substitution (query param)
     */
    @GetMapping("/{key}/preview")
    public ResponseEntity<Map<String, String>> preview(
        @PathVariable String key,
        @RequestParam String orderNumber
    ) {
        PFLOrderDAO order = orderRepository.findByOrderNumber(orderNumber)
            .orElseThrow(() -> new PFLNotFoundException("Order not found: " + orderNumber));

        PFLMailService.RenderedEmail rendered = mailService.render(key, mailService.buildOrderVars(order));
        if (rendered == null) {
            return ResponseEntity.notFound().build();
        }
        String fullHtml = rendered.html() + mailService.buildOrderSummaryBlock(order);
        return ResponseEntity.ok(Map.of("subject", rendered.subject(), "html", fullHtml));
    }
}
