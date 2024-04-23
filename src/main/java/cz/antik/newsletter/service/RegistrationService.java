package cz.antik.newsletter.service;

import java.util.List;

import cz.antik.newsletter.model.Registration;

public interface RegistrationService {

    void createRegistration(Registration registration);

    List<Registration> getAllRegistrations();

    Registration confirmRegistration(Registration registration);
}
