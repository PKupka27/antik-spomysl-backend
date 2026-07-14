package cz.antik.newsletter.model.pofil.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import cz.antik.newsletter.model.pofil.dao.PFLCategoryDAO;
import cz.antik.newsletter.model.pofil.dto.PFLCategoryDTO;

@Mapper(componentModel = "spring")
public interface PFLCategoryMapper {

    @Mapping(target = "children", ignore = true)
    PFLCategoryDTO toDTO(PFLCategoryDAO dao);

    PFLCategoryDAO toDAO(PFLCategoryDTO dto);
}
