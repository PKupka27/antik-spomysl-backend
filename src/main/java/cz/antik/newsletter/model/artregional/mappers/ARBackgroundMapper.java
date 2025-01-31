package cz.antik.newsletter.model.artregional.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.artregional.dao.ARBackgroundDAO;
import cz.antik.newsletter.model.artregional.dto.ARBackgroundDTO;

@Mapper(componentModel = "spring")
public interface ARBackgroundMapper {

    ARBackgroundDTO toDTO(ARBackgroundDAO arBackgroundDAO);
    ARBackgroundDAO toDAO(ARBackgroundDTO arBackgroundDTO);
}