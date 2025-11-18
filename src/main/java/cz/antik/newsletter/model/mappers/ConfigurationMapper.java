package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.antik.ConfigurationDAO;
import cz.antik.newsletter.model.antik.ConfigurationDTO;

@Mapper(componentModel = "spring")
public interface ConfigurationMapper {

    ConfigurationDTO toDTO(ConfigurationDAO dao);
    ConfigurationDAO toDAO(ConfigurationDTO dto);
}