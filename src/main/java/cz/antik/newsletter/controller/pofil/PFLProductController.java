package cz.antik.newsletter.controller.pofil;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

import java.time.Duration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.model.pofil.PFLProductFilterInput;
import cz.antik.newsletter.model.pofil.dto.PFLProductDTO;
import cz.antik.newsletter.model.pofil.dto.PFLProductPageDTO;
import cz.antik.newsletter.service.pofil.PFLProductService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/products")
@RequiredArgsConstructor
public class PFLProductController {

    private final PFLProductService productService;

    @GetMapping
    public ResponseEntity<PFLProductPageDTO> getProducts(
        @RequestParam(required = false) Integer categoryId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "30") int size,
        @RequestParam(required = false) String sort,
        @RequestParam(required = false) String query,
        @RequestParam(required = false) Boolean isAuction,
        @RequestParam(required = false) Double priceMin,
        @RequestParam(required = false) Double priceMax,
        @RequestParam(required = false) Long priceMinCzk,
        @RequestParam(required = false) Long priceMaxCzk,
        @RequestParam(required = false) String condition,
        @RequestParam(required = false) String era,
        HttpServletRequest request
    ) {
        PFLPageParams.validate(page, size);
        PFLPageParams.validateQuery(query);

        PFLProductFilterInput filter = new PFLProductFilterInput();
        filter.setCategoryId(categoryId);
        filter.setPage(page);
        filter.setPageSize(size);
        filter.setSort(sort);
        filter.setQuery(query);
        filter.setIsAuction(isAuction);
        filter.setPriceMin(priceMin);
        filter.setPriceMax(priceMax);
        filter.setPriceMinCzk(priceMinCzk);
        filter.setPriceMaxCzk(priceMaxCzk);
        filter.setCondition(condition);
        filter.setEra(era);

        // Výpisy: novinky a prodané kusy → krátká cache.
        return ResponseEntity.ok()
            .cacheControl(PFLCacheHeaders.publicCache(request, Duration.ofMinutes(1), Duration.ofMinutes(5)))
            .body(productService.search(filter));
    }

    @GetMapping("/{pofilId}")
    public ResponseEntity<PFLProductDTO> getProduct(@PathVariable Integer pofilId, HttpServletRequest request) {
        // Detail: prohlížeč necachuje, CDN max. 60 s (AddToCartButton si živý stav ověřuje zvlášť).
        return productService.findByPofilId(pofilId)
            .map(dto -> ResponseEntity.ok()
                .cacheControl(PFLCacheHeaders.publicCache(request, Duration.ZERO, Duration.ofSeconds(60)))
                .body(dto))
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * @deprecated legacy úprava jen {@code vatIncluded} pro starší admin (tělo bez {@code vatIncluded} = beze změny).
     *     Nová editace: {@code PATCH /pofil/admin/products/{pofilId}} ({@link PFLAdminProductController}).
     */
    @Deprecated
    @PatchMapping("/{pofilId}")
    public ResponseEntity<PFLProductDTO> patchProduct(
        @PathVariable Integer pofilId,
        @RequestBody PFLProductDTO patch
    ) {
        return ResponseEntity.ok(productService.patchVatIncluded(pofilId, patch.getVatIncluded()));
    }
}
