package cz.antik.newsletter.controller.pofil;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import cz.antik.newsletter.model.pofil.PFLProductFilterInput;
import cz.antik.newsletter.model.pofil.dto.PFLProductDTO;
import cz.antik.newsletter.model.pofil.dto.PFLProductPageDTO;
import cz.antik.newsletter.service.pofil.PFLProductService;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class PFLProductResolver {

    private final PFLProductService productService;

    @QueryMapping
    public PFLProductPageDTO pflProducts(
        @Argument Integer categoryId,
        @Argument Integer page,
        @Argument Integer pageSize,
        @Argument String sort,
        @Argument Boolean isAuction,
        @Argument String query
    ) {
        PFLProductFilterInput filter = new PFLProductFilterInput();
        filter.setCategoryId(categoryId);
        filter.setPage(page);
        filter.setPageSize(pageSize);
        filter.setSort(sort);
        filter.setIsAuction(isAuction);
        filter.setQuery(query);
        return productService.search(filter);
    }

    @QueryMapping
    public PFLProductDTO pflProduct(@Argument Integer id) {
        return productService.findByPofilId(id).orElse(null);
    }
}
