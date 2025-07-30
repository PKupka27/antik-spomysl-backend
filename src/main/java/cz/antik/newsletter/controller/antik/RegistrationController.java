package cz.antik.newsletter.controller.antik;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.antik.Registration;
import cz.antik.newsletter.service.antik.RegistrationService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/registrations")
@RequiredArgsConstructor
public class RegistrationController extends BaseController {

    private final RegistrationService registrationService;

    @PostMapping
    public ResponseEntity<Void> sendRegistration(@RequestBody Registration registration) {
        this.registrationService.createRegistration(registration);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/confirm")
    public ResponseEntity<Registration> confirmRegistration(@RequestBody Registration registration) {
        return ResponseEntity.ok(registrationService.confirmRegistration(registration));
    }

    @GetMapping
    public List<Registration> getAllRegistrations() {
        return registrationService.getAllRegistrations();
    }
}