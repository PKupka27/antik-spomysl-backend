package cz.antik.newsletter.controller.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.model.antik.Registration;
import cz.antik.newsletter.model.antik.RegistrationStatus;
import cz.antik.newsletter.service.antik.RegistrationService;
import cz.antik.newsletter.service.artregional.ARAuthorServiceImpl;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/registrations")
@RequiredArgsConstructor
public class RegistrationController {

    Logger logger = LoggerFactory.getLogger(RegistrationController.class);

    private final RegistrationService registrationService;

    @PostMapping
    public ResponseEntity<?> sendRegistration(@RequestBody Registration registration) {
        return ResponseEntity.ok(registrationService.createRegistration(registration));
    }

    @PostMapping("/confirm")
    public ResponseEntity<?> confirmRegistration(@RequestBody Registration registration) {
        logger.info("Confirm registration for : {}", registration.getContactPerson().getEmail());
        registrationService.confirmRegistration(registration);
        return ResponseEntity.ok().build();
    }

    @GetMapping
    public List<Registration> getAllRegistrations() {
        return registrationService.getAllRegistrations();
    }

    @PatchMapping("/{id}/{status}")
    public ResponseEntity<?> updateRegistration(@PathVariable String id, @PathVariable RegistrationStatus status) {
        return ResponseEntity.ok(registrationService.changeStatus(id,status));
    }

    @DeleteMapping("/{id}")
    public void deleteRegistration(@PathVariable String id) {
        registrationService.deleteRegistrationById(id);
    }
}