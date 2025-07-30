package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.antik.Registration;
import cz.antik.newsletter.model.antik.RegistrationDAO;

@Mapper(componentModel = "spring")
public interface RegistrationMapper {

    Registration toDTO(RegistrationDAO registrationDAO);
    RegistrationDAO toDAO(Registration registration);
}