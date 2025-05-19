package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;
import cz.antik.newsletter.model.Registration;
import cz.antik.newsletter.model.RegistrationDAO;

@Mapper(componentModel = "spring")
public interface RegistrationMapper {

    Registration toDTO(RegistrationDAO registrationDAO);
    RegistrationDAO toDAO(Registration registration);
}