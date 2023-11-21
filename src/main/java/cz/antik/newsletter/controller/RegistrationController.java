package cz.antik.newsletter.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.model.Registration;
import cz.antik.newsletter.model.Reservation;
import cz.antik.newsletter.service.RegistrationService;

@RestController
@RequestMapping("/registration")
public class RegistrationController extends BaseController{

    private RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping()
    public ResponseEntity<Void> sendRegistration(@RequestBody Registration registration) {
        this.registrationService.createRegistration(registration);
        return ResponseEntity.ok().build();
    }
}
