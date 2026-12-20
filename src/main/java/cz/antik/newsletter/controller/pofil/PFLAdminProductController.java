package cz.antik.newsletter.controller.pofil;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.model.pofil.dto.PFLAdminProductDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminProductPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminProductUpdateRequest;
import cz.antik.newsletter.service.pofil.PFLAdminProductService;
import lombok.RequiredArgsConstructor;

/**
 * ADMIN: výpis pofil produktů ve všech stavech, detail a editace (bez fotek).
 * Zabezpečení: {@code /pofil/admin/**} → ADMIN ve {@code WebSecurityConfig}.
 * GET odpovědi mají {@code Cache-Control: no-store} (CloudFront jinak cachuje /pofil/* GET bez query stringu).
 */
@RestController
@RequestMapping("/pofil/admin/products")
@RequiredArgsConstructor
public class PFLAdminProductController {

    private final PFLAdminProductService adminProductService;

    @GetMapping
    public ResponseEntity<PFLAdminProductPageDTO> list(
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String query,
        @RequestParam(required = false) Integer categoryId,
        @RequestParam(required = false) String sort,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "30") int size
    ) {
        PFLPageParams.validate(page, size);
        PFLPageParams.validateQuery(query);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(adminProductService.search(status, query, categoryId, sort, page, size));
    }

    @GetMapping("/{pofilId}")
    public ResponseEntity<PFLAdminProductDTO> detail(@PathVariable Integer pofilId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(adminProductService.get(pofilId));
    }

    @PatchMapping("/{pofilId}")
    public ResponseEntity<PFLAdminProductDTO> update(
        @PathVariable Integer pofilId,
        @Valid @RequestBody PFLAdminProductUpdateRequest request
    ) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(adminProductService.update(pofilId, request));
    }
}
