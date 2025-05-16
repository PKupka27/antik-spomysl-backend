package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.ProductListDAO;
import cz.antik.newsletter.model.ProductListDTO;

@Mapper(componentModel = "spring")
public interface ProductListMapper {

    ProductListDTO toDTO(ProductListDAO productListDAO);
    ProductListDAO toDAO(ProductListDTO productListDTO);
}