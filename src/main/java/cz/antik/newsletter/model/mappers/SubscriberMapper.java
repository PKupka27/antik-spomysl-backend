package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.antik.SubscriberDTO;
import cz.antik.newsletter.model.antik.SubscriberDAO;

@Mapper(componentModel = "spring")
public interface SubscriberMapper {
    SubscriberDTO toDTO(SubscriberDAO dao);

    SubscriberDAO toDAO(SubscriberDTO dto);
}