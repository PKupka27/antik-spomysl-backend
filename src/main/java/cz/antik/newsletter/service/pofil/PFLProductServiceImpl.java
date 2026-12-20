package cz.antik.newsletter.service.pofil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.PFLProductFilterInput;
import cz.antik.newsletter.model.pofil.dao.PFLCategoryDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLProductDTO;
import cz.antik.newsletter.model.pofil.dto.PFLProductPageDTO;
import cz.antik.newsletter.model.pofil.mappers.PFLProductMapper;
import cz.antik.newsletter.repository.pofil.PFLCategoryRepository;
import cz.antik.newsletter.repository.pofil.PFLProductRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PFLProductServiceImpl implements PFLProductService {

    private final PFLProductRepository productRepository;
    private final PFLCategoryRepository categoryRepository;
    private final PFLProductMapper productMapper;
    private final PFLExchangeRateService exchangeRateService;

    @Override
    public PFLProductPageDTO search(PFLProductFilterInput filter) {
        int page     = filter.getPage()     != null ? filter.getPage()     : 0;
        int pageSize = filter.getPageSize() != null ? filter.getPageSize() : 24;

        // Products store categoryIds array with all ancestor IDs — pass as singleton set
        Set<Integer> categoryIds = filter.getCategoryId() != null
            ? Set.of(filter.getCategoryId())
            : null;

        PFLExchangeRateService.Rates rates = exchangeRateService.current();
        applyEurPriceAlias(filter, rates.eurCzk());

        Page<PFLProductDAO> resultPage = productRepository.search(filter, categoryIds, PageRequest.of(page, pageSize));

        // Enrich with category names
        Set<Integer> productCategoryIds = resultPage.getContent().stream()
            .filter(p -> p.getCategoryId() != null)
            .map(PFLProductDAO::getCategoryId)
            .collect(Collectors.toSet());

        Map<Integer, String> categoryNames = categoryRepository.findAllById(productCategoryIds).stream()
            .collect(Collectors.toMap(PFLCategoryDAO::getId, PFLCategoryDAO::getNameCs));

        List<PFLProductDTO> dtos = resultPage.getContent().stream()
            .map(dao -> {
                PFLProductDTO dto = productMapper.toDTO(dao);
                applyPrices(dto, dao, rates);
                if (dao.getCategoryId() != null) {
                    dto.setCategoryName(categoryNames.get(dao.getCategoryId()));
                }
                return dto;
            })
            .collect(Collectors.toList());

        return PFLProductPageDTO.builder()
            .items(dtos)
            .total(resultPage.getTotalElements())
            .page(resultPage.getNumber())
            .pageSize(pageSize)
            .totalPages(resultPage.getTotalPages())
            .build();
    }

    @Override
    public Optional<PFLProductDTO> findByPofilId(Integer pofilId) {
        PFLExchangeRateService.Rates rates = exchangeRateService.current();
        return productRepository.findByPofilId(pofilId).map(dao -> {
            PFLProductDTO dto = productMapper.toDTO(dao);
            applyPrices(dto, dao, rates);
            if (dao.getCategoryId() != null) {
                categoryRepository.findById(dao.getCategoryId())
                    .ifPresent(cat -> dto.setCategoryName(cat.getNameCs()));
            }
            return dto;
        });
    }

    /**
     * Mění jen vatIncluded na načteném dokumentu – ostatní pole (vč. priceCzk) se při save() zachovají.
     * DAO nestavět z DTO klienta (toDAO), jinak by se nevyplněná pole přepsala na null.
     * {@code vatIncluded == null} (tělo bez pole) = beze změny, nic se nezapisuje.
     *
     * @deprecated legacy endpoint pro starší admin; vědomá výjimka z pravidla „bez save()“.
     *     Nová editace jde přes {@code PATCH /pofil/admin/products/{pofilId}} ({@link PFLAdminProductService}).
     */
    @Deprecated
    @Override
    public PFLProductDTO patchVatIncluded(Integer pofilId, Boolean vatIncluded) {
        PFLProductDAO dao = productRepository.findByPofilId(pofilId)
            .orElseThrow(() -> new PFLNotFoundException("Product not found: " + pofilId));
        if (vatIncluded == null) {
            PFLProductDTO unchanged = productMapper.toDTO(dao);
            applyPrices(unchanged, dao, exchangeRateService.current());
            return unchanged;
        }
        dao.setVatIncluded(vatIncluded);
        productRepository.save(dao);
        PFLProductDTO dto = productMapper.toDTO(dao);
        applyPrices(dto, dao, exchangeRateService.current());
        return dto;
    }

    static void applyPrices(PFLProductDTO dto, PFLProductDAO dao, PFLExchangeRateService.Rates rates) {
        applyPrices(dto, dao, rates.eurCzkCustomer(), rates.eurCzk());
    }

    /**
     * priceCzk = hlavní cena (fallback z legacy EUR × interní kurz),
     * price = priceEur = zobrazené EUR (kurz pro zákazníky) nahoru na celé centy.
     */
    static void applyPrices(PFLProductDTO dto, PFLProductDAO dao, double customerRate, double internalRate) {
        long czk = PFLPricing.effectiveCzk(dao.getPriceCzk(), dao.getPrice(), internalRate, dao.getPofilId());
        double eur = PFLPricing.eurFromCzkDouble(czk, customerRate);
        dto.setPriceCzk(czk);
        dto.setPrice(eur);
        dto.setPriceEur(eur);
    }

    /**
     * Deprecated EUR filtr → Kč (interní kurz): priceMinCzk = ceil(priceMin × kurz), priceMaxCzk = floor(priceMax × kurz).
     * Zadané parametry v Kč mají přednost.
     */
    @SuppressWarnings("deprecation")
    static void applyEurPriceAlias(PFLProductFilterInput filter, double rate) {
        if (filter.getPriceMinCzk() == null && filter.getPriceMin() != null) {
            filter.setPriceMinCzk(BigDecimal.valueOf(filter.getPriceMin())
                .multiply(BigDecimal.valueOf(rate)).setScale(0, RoundingMode.CEILING).longValue());
        }
        if (filter.getPriceMaxCzk() == null && filter.getPriceMax() != null) {
            filter.setPriceMaxCzk(BigDecimal.valueOf(filter.getPriceMax())
                .multiply(BigDecimal.valueOf(rate)).setScale(0, RoundingMode.FLOOR).longValue());
        }
    }
}
