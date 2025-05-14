package cz.antik.newsletter.model.artregional.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.artregional.dao.ARTechniqueDAO;
import cz.antik.newsletter.model.artregional.dto.ARTechniqueDTO;

@Mapper(componentModel = "spring")
public interface ARTechniqueMapper {

    ARTechniqueDTO toDTO(ARTechniqueDAO arTechniqueDAO);
    ARTechniqueDAO toDAO(ARTechniqueDTO arTechniqueDTO);
}