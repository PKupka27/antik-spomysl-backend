package cz.antik.newsletter.controller.pofil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLSoldProductDTO;
import cz.antik.newsletter.repository.pofil.PFLSoldProductRepository;
import cz.antik.newsletter.service.pofil.PFLExchangeRateService;
import cz.antik.newsletter.service.pofil.PFLPricing;
import lombok.RequiredArgsConstructor;

/**
 * ADMIN-only seznam nových prodejů (záložka „Prodané“ v adminu). Zdroj je {@code pflProducts},
 * ne legacy archiv. Zabezpečení: {@code /pofil/sold-products/**} → ADMIN ve {@code WebSecurityConfig}.
 */
@RestController
@RequestMapping("/pofil/sold-products")
@RequiredArgsConstructor
public class PFLSoldProductController {

    private final PFLSoldProductRepository repository;
    private final PFLExchangeRateService exchangeRateService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getSoldProducts(
        @RequestParam(required = false) String query,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "30") int size
    ) {
        PFLPageParams.validate(page, size);
        PFLPageParams.validateQuery(query);

        Page<PFLProductDAO> resultPage = repository.search(query, PageRequest.of(page, size));
        PFLExchangeRateService.Rates rates = exchangeRateService.current();

        List<PFLSoldProductDTO> dtos = resultPage.getContent().stream()
            .map(dao -> toDTO(dao, rates.eurCzkCustomer(), rates.eurCzk()))
            .toList();

        Map<String, Object> response = new HashMap<>();
        response.put("items", dtos);
        response.put("total", resultPage.getTotalElements());
        response.put("page", resultPage.getNumber());
        response.put("pageSize", size);
        response.put("totalPages", resultPage.getTotalPages());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
    }

    static PFLSoldProductDTO toDTO(PFLProductDAO dao, double customerRate, double internalRate) {
        long priceCzk = PFLPricing.effectiveCzk(dao.getPriceCzk(), dao.getPrice(), internalRate, dao.getPofilId());
        boolean hasOrderNumber = dao.getSoldOrderNumber() != null && !dao.getSoldOrderNumber().isBlank();
        List<String> reserved = dao.getReservedOrders();
        return PFLSoldProductDTO.builder()
            .pofilId(dao.getPofilId())
            .ident(dao.getIdent())
            .title(dao.getTitle())
            .priceCzk(priceCzk)
            .price(PFLPricing.eurFromCzkDouble(priceCzk, customerRate))
            .imageFrontUrl(dao.getImageFrontUrl())
            .soldAt(dao.getSoldAt() != null ? String.valueOf(dao.getSoldAt()) : null)
            .adminStatus(dao.getAdminStatus())
            .stock(dao.getStock())
            .soldOrderNumber(hasOrderNumber ? dao.getSoldOrderNumber() : null)
            .reservedOrders(!hasOrderNumber && reserved != null && !reserved.isEmpty() ? reserved : null)
            .build();
    }
}
