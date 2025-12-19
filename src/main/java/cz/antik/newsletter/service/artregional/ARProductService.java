package cz.antik.newsletter.service.artregional;

import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.artregional.ARProductFilterInput;
import cz.antik.newsletter.model.artregional.dto.ARProductDTO;
import cz.antik.newsletter.model.artregional.dto.ARProductPageDTO;

public interface ARProductService {

    List<ARProductDTO> findARProductByCategory(String category);

    ARProductDTO findByCustomId(String customId);

    ARProductDTO findById(String id);

    ResponseEntity<Map<String, Object>> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size, boolean fromAdmin);

    ARProductDTO saveProduct(ARProductDTO product);

    ARProductDTO updateProduct(String id, ARProductDTO product);

    void deleteProducts(List<ARProductDTO> products);

    ARProductPageDTO filterProducts(ARProductFilterInput input);
}