package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.antik.ProductListDAO;
import cz.antik.newsletter.model.antik.ProductListDTO;

@Mapper(componentModel = "spring")
public interface ProductListMapper {

    ProductListDTO toDTO(ProductListDAO productListDAO);
    ProductListDAO toDAO(ProductListDTO productListDTO);
}