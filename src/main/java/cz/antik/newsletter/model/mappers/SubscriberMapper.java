package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.SubscriberDAO;
import cz.antik.newsletter.model.SubscriberDTO;

@Mapper(componentModel = "spring")
public interface SubscriberMapper {
    SubscriberDTO toDTO(SubscriberDAO dao);

    SubscriberDAO toDAO(SubscriberDTO dto);
}