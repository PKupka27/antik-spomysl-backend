package cz.antik.newsletter.controller.artregional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.ArrayList;
import java.util.List;

import cz.antik.newsletter.model.artregional.ARProductFilterInput;
import cz.antik.newsletter.model.artregional.dto.ARProductDTO;
import cz.antik.newsletter.model.artregional.dto.ARProductPageDTO;
import cz.antik.newsletter.service.artregional.ARProductService;

@Controller
public class ARProductResolver {

    private final ARProductService productService;

    public ARProductResolver(ARProductService productService) {
        this.productService = productService;
    }

    @QueryMapping
    public ARProductPageDTO filterProducts(@Argument ARProductFilterInput filterInput) {
        int page = filterInput.getPage() != null ? filterInput.getPage() : 0;
        int size = filterInput.getSize() != null ? filterInput.getSize() : 12;

        List<Sort.Order> orders = new ArrayList<>();
        if (filterInput.getSortFields() != null && filterInput.getSortDirections() != null) {
            for (int i = 0; i < Math.min(filterInput.getSortFields().size(), filterInput.getSortDirections().size()); i++) {
                String field = filterInput.getSortFields().get(i);
                String direction = filterInput.getSortDirections().get(i);
                orders.add(new Sort.Order(Sort.Direction.fromString(direction), field));
            }
        }

        Sort sort = orders.isEmpty() ? Sort.unsorted() : Sort.by(orders);
        Pageable pageable = PageRequest.of(page, size);

        Page<ARProductDTO> resultPage = productService.search(filterInput, pageable, sort);

        return ARProductPageDTO.builder()
                .products(resultPage.getContent())
                .totalPages(resultPage.getTotalPages())
                .currentPage(resultPage.getNumber())
                .totalElements(resultPage.getTotalElements())
                .build();
    }
}