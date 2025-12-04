package cz.antik.newsletter.service.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.antik.Registration;
import cz.antik.newsletter.model.antik.RegistrationDAO;
import cz.antik.newsletter.model.antik.RegistrationStatus;
import cz.antik.newsletter.model.mappers.RegistrationMapper;
import cz.antik.newsletter.model.payload.request.SignupRequest;
import cz.antik.newsletter.model.payload.response.MessageResponse;
import cz.antik.newsletter.repository.RegistrationRepository;
import cz.antik.newsletter.service.AuthService;
import cz.antik.newsletter.service.AuthServiceImpl;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RegistrationServiceImpl implements RegistrationService {

    private static final Logger logger = LoggerFactory.getLogger(RegistrationServiceImpl.class);

    private final RegistrationRepository registrationRepository;

    private final AuthService authService;

    private final EmailService emailService;

    private final RegistrationMapper registrationMapper;

    @Override
    public ResponseEntity<?> createRegistration(Registration registration) {
        if (registrationRepository.existsByContactPersonEmail(registration.getContactPerson().getEmail())) {
            logger.info("Error: Username is already taken!: {}", registration.getContactPerson().getEmail());
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Username is already taken! : {}"));
        }
        RegistrationDAO dao = registrationRepository.save(convertToDAO(registration));
        emailService.sendRegistrationEmail(registration);
        return ResponseEntity.ok(convertToDTO(dao));
    }

    @Override
    public List<Registration> getAllRegistrations() {
        return registrationRepository.findAll().stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    @Override
    public Registration confirmRegistration(Registration registration) {
        registration.setStatus(RegistrationStatus.CONFIRMED);

        SignupRequest signupRequest = new SignupRequest();
        signupRequest.setEmail(registration.getContactPerson().getEmail());
        signupRequest.setUsername(registration.getContactPerson().getEmail());
        signupRequest.setPassword(registration.getPassword());
        signupRequest.setRoles(Set.of("rental"));
        this.authService.registerUser(signupRequest);

        // email o registraci s loginem a heslem přes které se dá přihlásit
        emailService.sendRentalReservationConfirmed(registration.getContactPerson().getEmail());

        return convertToDTO(registrationRepository.save(convertToDAO(registration)));
    }

    @Override
    public Registration changeStatus(String registrationId, RegistrationStatus status) {
        registrationRepository.findById(registrationId).ifPresent(registration -> {
            registration.setStatus(status);
            registrationRepository.save(registration);
        });
        return convertToDTO(registrationRepository.findById(registrationId).get());
    }

    @Override
    public void deleteRegistrationById(String id) {
        registrationRepository.findById(id).ifPresent(registration -> {
            registrationRepository.delete(registration);
        });
    }

    private Registration convertToDTO(RegistrationDAO registrationDAO) {
        return registrationMapper.toDTO(registrationDAO);
    }

    private RegistrationDAO convertToDAO(Registration registration) {
        return registrationMapper.toDAO(registration);
    }
}