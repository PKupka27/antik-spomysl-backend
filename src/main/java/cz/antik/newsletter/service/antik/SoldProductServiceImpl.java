package cz.antik.newsletter.service.antik;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.antik.SoldProduct;
import cz.antik.newsletter.model.antik.SoldProductDTO;
import cz.antik.newsletter.model.mappers.SoldProductMapper;
import cz.antik.newsletter.repository.SoldProductRepository;

import lombok.RequiredArgsConstructor;

import static cz.antik.newsletter.service.antik.ProductServiceImpl.diacriticSensitiveRegex;

@Service
@RequiredArgsConstructor
public class SoldProductServiceImpl implements SoldProductService {

    private final SoldProductRepository repository;

    private final SoldProductMapper mapper;

    @Override
    public ResponseEntity<Map<String, Object>> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size) {
        try {
            List<SoldProductDTO> products = new ArrayList<SoldProductDTO>();
            Pageable paging = PageRequest.of(page, size);

            Page<SoldProduct> pageTuts;
            if (searchedValue == null) {
                pageTuts = repository.findByOrderByDateCreatedDesc(paging);
            } else {
                pageTuts = getData(searchType, searchedValue, paging);
            }
            products = pageTuts.getContent().stream().map(soldProduct -> convertEntityToDTO(soldProduct)).collect(Collectors.toList());

            Map<String, Object> response = new HashMap<>();
            response.put("products", products);
            response.put("currentPage", pageTuts.getNumber());
            response.put("totalItems", pageTuts.getTotalElements());
            response.put("totalPages", pageTuts.getTotalPages());

            return new ResponseEntity<>(response, HttpStatus.OK);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    private SoldProductDTO convertEntityToDTO(SoldProduct soldProduct) {
        SoldProductDTO dto = mapper.toDTO(soldProduct);
//        if (dto.getPrice() != null) {
//            dto.setPriceEur(dto.getPrice() / currencyRatesRepository.findByCurrencyName("CZK_EUR").getValue());
//        }
        return dto;
    }

    private Page<SoldProduct> getData(String searchType, String searchedValue, Pageable paging) {
        return repository.findByNameOrId(diacriticSensitiveRegex(searchedValue), searchedValue, paging);
    }
}