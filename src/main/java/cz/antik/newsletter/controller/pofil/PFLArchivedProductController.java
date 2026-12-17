package cz.antik.newsletter.controller.pofil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

import java.time.Duration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.dao.PFLArchivedProductDAO;
import cz.antik.newsletter.model.pofil.dao.PFLCategoryDAO;
import cz.antik.newsletter.model.pofil.dto.PFLArchivedProductDTO;
import cz.antik.newsletter.model.pofil.mappers.PFLArchivedProductMapper;
import cz.antik.newsletter.repository.pofil.PFLArchivedProductRepository;
import cz.antik.newsletter.repository.pofil.PFLCategoryRepository;
import cz.antik.newsletter.service.pofil.PFLExchangeRateService;
import cz.antik.newsletter.service.pofil.PFLPricing;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/archived-products")
@RequiredArgsConstructor
public class PFLArchivedProductController {

    private final PFLArchivedProductRepository repository;
    private final PFLCategoryRepository categoryRepository;
    private final PFLArchivedProductMapper mapper;
    private final PFLExchangeRateService exchangeRateService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getProducts(
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String query,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "30") int size
    ) {
        PFLPageParams.validate(page, size);
        PFLPageParams.validateQuery(query);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "insertedAt"));

        Page<PFLArchivedProductDAO> resultPage;
        if (status != null && query != null && !query.isBlank()) {
            resultPage = repository.findByAdminStatusAndTitleContainingIgnoreCase(status, query.trim(), pageable);
        } else if (status != null) {
            resultPage = repository.findByAdminStatus(status, pageable);
        } else if (query != null && !query.isBlank()) {
            resultPage = repository.findByTitleContainingIgnoreCase(query.trim(), pageable);
        } else {
            resultPage = repository.findAll(pageable);
        }

        Set<Integer> catIds = resultPage.getContent().stream()
            .filter(p -> p.getCategoryId() != null)
            .map(PFLArchivedProductDAO::getCategoryId)
            .collect(Collectors.toSet());

        Map<Integer, String> categoryNames = categoryRepository.findAllById(catIds).stream()
            .collect(Collectors.toMap(PFLCategoryDAO::getId, PFLCategoryDAO::getNameCs));

        double customerRate = exchangeRateService.eurCzkCustomer();
        List<PFLArchivedProductDTO> dtos = resultPage.getContent().stream()
            .map(dao -> {
                PFLArchivedProductDTO dto = mapper.toDTO(dao);
                applyCustomerEur(dto, customerRate);
                if (dao.getCategoryId() != null) {
                    dto.setCategoryName(categoryNames.get(dao.getCategoryId()));
                }
                return dto;
            })
            .collect(Collectors.toList());

        Map<String, Object> response = new HashMap<>();
        response.put("items", dtos);
        response.put("total", resultPage.getTotalElements());
        response.put("page", resultPage.getNumber());
        response.put("pageSize", size);
        response.put("totalPages", resultPage.getTotalPages());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{pofilId}")
    public ResponseEntity<PFLArchivedProductDTO> getProduct(@PathVariable Integer pofilId, HttpServletRequest request) {
        // Prodané kusy se nemění → dlouhá cache.
        return repository.findByPofilId(pofilId)
            .map(dao -> {
                PFLArchivedProductDTO dto = mapper.toDTO(dao);
                applyCustomerEur(dto, exchangeRateService.eurCzkCustomer());
                if (dao.getCategoryId() != null) {
                    categoryRepository.findById(dao.getCategoryId())
                        .ifPresent(cat -> dto.setCategoryName(cat.getNameCs()));
                }
                return ResponseEntity.ok()
                    .cacheControl(PFLCacheHeaders.publicCache(request, Duration.ofHours(1), Duration.ofDays(1)))
                    .body(dto);
            })
            .orElse(ResponseEntity.notFound().build());
    }

    /** S priceCzk se EUR dopočítá kurzem pro zákazníky (nahoru na celé centy); bez priceCzk zůstává uložené EUR. */
    static void applyCustomerEur(PFLArchivedProductDTO dto, double customerRate) {
        if (dto.getPriceCzk() != null) {
            dto.setPrice(PFLPricing.eurFromCzkDouble(dto.getPriceCzk(), customerRate));
        }
    }
}
