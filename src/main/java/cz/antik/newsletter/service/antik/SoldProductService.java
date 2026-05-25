package cz.antik.newsletter.service.antik;

import java.util.Map;

public interface SoldProductService {

    Map<String, Object> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size);

}