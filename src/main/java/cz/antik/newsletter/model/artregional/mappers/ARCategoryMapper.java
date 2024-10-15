package cz.antik.newsletter.model.artregional.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.artregional.dao.ARCategoryDAO;
import cz.antik.newsletter.model.artregional.dto.ARCategoryDTO;

@Mapper(componentModel = "spring")
public interface ARCategoryMapper {

    ARCategoryDTO toDTO(ARCategoryDAO arCategoryDAO);
    ARCategoryDAO toDAO(ARCategoryDTO arCategoryDTO);
}
