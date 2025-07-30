package cz.antik.newsletter.service.antik;

import java.util.List;

import cz.antik.newsletter.model.antik.Registration;


public interface RegistrationService {

    void createRegistration(Registration registration);

    List<Registration> getAllRegistrations();

    Registration confirmRegistration(Registration registration);
}