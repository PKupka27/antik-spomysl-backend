package cz.antik.newsletter.controller.pofil;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryCreateRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryListDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRecountRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRecountResult;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryUpdateRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryUpdateResult;
import cz.antik.newsletter.service.pofil.PFLAdminCategoryService;
import lombok.RequiredArgsConstructor;

/**
 * ADMIN: správa pofil kategorií (výpis, detail, založení, úprava/přesun, smazání, přepočet itemCount).
 * Zabezpečení: {@code /pofil/admin/**} → ADMIN ve {@code WebSecurityConfig}. Veřejné {@code /pofil/categories/**}
 * zůstává beze změny. Všechny odpovědi mají {@code Cache-Control: no-store} (CloudFront jinak cachuje /pofil/* GET).
 */
@RestController
@RequestMapping("/pofil/admin/categories")
@RequiredArgsConstructor
public class PFLAdminCategoryController {

    static final String BASE = "/pofil/admin/categories";

    private final PFLAdminCategoryService adminCategoryService;

    private static <T> ResponseEntity<T> ok(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    @GetMapping
    public ResponseEntity<PFLAdminCategoryListDTO> list() {
        return ok(adminCategoryService.list());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PFLAdminCategoryDTO> detail(@PathVariable Integer id) {
        return ok(adminCategoryService.get(id));
    }

    @PostMapping
    public ResponseEntity<PFLAdminCategoryDTO> create(@Valid @RequestBody PFLAdminCategoryCreateRequest request) {
        PFLAdminCategoryDTO created = adminCategoryService.create(request);
        return ResponseEntity.created(URI.create(BASE + "/" + created.getId()))
            .cacheControl(CacheControl.noStore())
            .body(created);
    }

    @PatchMapping("/{id}")
    public ResponseEntity<PFLAdminCategoryUpdateResult> update(
        @PathVariable Integer id,
        @RequestParam(defaultValue = "false") boolean dryRun,
        @Valid @RequestBody PFLAdminCategoryUpdateRequest request
    ) {
        return ok(adminCategoryService.update(id, request, dryRun));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        adminCategoryService.delete(id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @PostMapping("/{id}/recount")
    public ResponseEntity<PFLAdminCategoryRecountResult> recount(
        @PathVariable Integer id,
        @RequestBody(required = false) PFLAdminCategoryRecountRequest request
    ) {
        return ok(adminCategoryService.recount(id, request));
    }
}
