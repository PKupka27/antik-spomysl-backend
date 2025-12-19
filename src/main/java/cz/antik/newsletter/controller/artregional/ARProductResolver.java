package cz.antik.newsletter.controller.artregional;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import cz.antik.newsletter.model.artregional.ARProductFilterInput;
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
        return productService.filterProducts(filterInput);
    }
}