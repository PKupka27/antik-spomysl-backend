package cz.antik.newsletter.service.antik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.antik.Registration;
import cz.antik.newsletter.model.antik.RegistrationDAO;
import cz.antik.newsletter.model.antik.RegistrationStatus;
import cz.antik.newsletter.model.mappers.RegistrationMapper;
import cz.antik.newsletter.model.payload.request.SignupRequest;
import cz.antik.newsletter.repository.RegistrationRepository;
import cz.antik.newsletter.service.AuthService;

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
    public Registration createRegistration(Registration registration) {
        if (registrationRepository.existsByContactPersonEmail(registration.getContactPerson().getEmail())) {
            logger.info("Error: Email is already registered!: {}", registration.getContactPerson().getEmail());
            throw new ApiException(HttpStatus.BAD_REQUEST, "Error: Email is already registered!");
        }
        RegistrationDAO dao = registrationRepository.save(convertToDAO(registration));
        emailService.sendRegistrationEmail(registration);
        return convertToDTO(dao);
    }

    @Override
    public List<Registration> getAllRegistrations() {
        return registrationRepository.findAll().stream().map(this::convertToDTO).toList();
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
        RegistrationDAO registration = registrationRepository.findById(registrationId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Registrace nenalezena: " + registrationId));
        registration.setStatus(status);
        return convertToDTO(registrationRepository.save(registration));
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