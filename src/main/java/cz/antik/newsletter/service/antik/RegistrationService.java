package cz.antik.newsletter.service.antik;

import org.springframework.http.ResponseEntity;

import java.util.List;

import cz.antik.newsletter.model.antik.Registration;
import cz.antik.newsletter.model.antik.RegistrationStatus;


public interface RegistrationService {

    ResponseEntity<?> createRegistration(Registration registration);

    List<Registration> getAllRegistrations();

    Registration confirmRegistration(Registration registration);

    Registration changeStatus(String registrationId, RegistrationStatus status);

    void deleteRegistrationById(String id);
}