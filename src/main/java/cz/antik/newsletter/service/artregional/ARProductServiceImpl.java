package cz.antik.newsletter.service.artregional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.artregional.ARProductFilterInput;
import cz.antik.newsletter.model.artregional.dao.ARProductDAO;
import cz.antik.newsletter.model.artregional.dto.ARProductDTO;
import cz.antik.newsletter.model.artregional.dto.ARProductPageDTO;
import cz.antik.newsletter.model.artregional.mappers.ARProductMapper;
import cz.antik.newsletter.repository.artregional.ARProductRepository;

import lombok.RequiredArgsConstructor;

import static cz.antik.newsletter.service.antik.ProductServiceImpl.diacriticSensitiveRegex;

@RequiredArgsConstructor
@Service
public class ARProductServiceImpl implements ARProductService {

    private final ARProductRepository arProductRepository;
    private final ARProductMapper arProductMapper;


    @Override
    public List<ARProductDTO> findARProductByCategory(String category) {
        return List.of();
    }

    @Override
    public ARProductDTO findByCustomId(String customId) {
        return null;
    }

    @Override
    public ARProductDTO findById(String id) {
        return convertToDTO(arProductRepository.findById(id).get());
    }

    @Override
    public ResponseEntity<Map<String, Object>> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size, boolean fromAdmin) {
        try {
            List<ARProductDTO> products = new ArrayList<ARProductDTO>();
            Pageable paging = PageRequest.of(page, size);

            Page<ARProductDAO> pageTuts = null;
            if (searchedValue == null) {
                pageTuts = fromAdmin ? arProductRepository.findByOrderByPriceDesc(paging)
                                     : arProductRepository.findByStatusNotInOrderByPublicatedDesc(Collections.emptyList(), paging);
            } else {
                pageTuts = getData(searchType, searchedValue, paging, fromAdmin);
            }
            products = pageTuts.getContent().stream().map(productDAO -> convertToDTO(productDAO)).collect(Collectors.toList());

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

    @Override
    public ARProductDTO saveProduct(ARProductDTO product) {
        return convertToDTO(arProductRepository.save(convertToDAO(product)));
    }

    @Override
    public ARProductDTO updateProduct(String id, ARProductDTO product) {
        var prod = arProductRepository.findById(id);

        if (prod.isPresent()) {
            return convertToDTO(arProductRepository.save(convertToDAO(product)));
        } else {
            throw new ApiException(HttpStatus.NOT_FOUND, "Product not found");
        }

    }

    @Override
    public void deleteProducts(List<ARProductDTO> products) {
        this.arProductRepository.deleteAll(products.stream().map(this::convertToDAO).collect(Collectors.toList()));
    }

    private Page<ARProductDAO> getData(String searchType, String searchedValue, Pageable paging, boolean fromAdmin) {
        switch (searchType) {
            case "fulltext":
                return arProductRepository.findByNameOrId(diacriticSensitiveRegex(searchedValue), searchedValue, paging);
//            case "category":
//                return fromAdmin ? arProductRepository.findByCategory(searchedValue, paging)
//                                 : arProductRepository.findByCategoryAndStatusNotAndPlacementNotOrderByPublicatedDesc(searchedValue, ProductStatus.DRAFT,
//                                                                                                                    ProductPlacement.RENTAL, paging);
//            case "subcategory":
//                return fromAdmin ? arProductRepository.findBySubCategory(searchedValue, paging)
//                                 : arProductRepository.findBySubCategoryAndStatusNotAndPlacementNot(searchedValue, ProductStatus.DRAFT,
//                                                                                                  ProductPlacement.RENTAL, paging);
//
//            case "status":
//                return fromAdmin ? arProductRepository.findByStatusOrderByPublicatedDesc(ProductStatus.valueOf(searchedValue), paging)
//                                 : arProductRepository.findByStatusAndPlacementNotInOrderByPublicatedDesc(ProductStatus.valueOf(searchedValue),
//                                                                                                        List.of(ProductPlacement.RENTAL),
//                                                                                                        paging);
//            case "person":
//                return arProductRepository.findByUsernameCreationOrUsernameUpdateOrderByPublicatedDesc(searchedValue, searchedValue, paging);
            default:
                return arProductRepository.findByOrderByPublicatedDesc(paging);
        }
    }

    @Override
    public Page<ARProductDTO> search(ARProductFilterInput filter, Pageable pageable, Sort sort) {
        Page<ARProductDAO> page = arProductRepository.search(filter, pageable, sort);
        return page.map(this::convertToDTO);
    }

    public ARProductDTO convertToDTO(ARProductDAO arProductDAO) {
        return arProductMapper.toDTO(arProductDAO);
    }

    public ARProductDAO convertToDAO(ARProductDTO arProductDTO) {
        return arProductMapper.toDAO(arProductDTO);
    }
}