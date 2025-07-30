package cz.antik.newsletter.service.antik;

import org.springframework.http.ResponseEntity;

import java.util.Map;

public interface SoldProductService {

    ResponseEntity<Map<String, Object>> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size);

}