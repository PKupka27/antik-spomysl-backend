package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.Registration;
import cz.antik.newsletter.model.RegistrationDAO;
import cz.antik.newsletter.model.RegistrationStatus;
import cz.antik.newsletter.payload.request.SignupRequest;
import cz.antik.newsletter.repository.RegistrationRepository;

@Service
public class RegistrationServiceImpl implements RegistrationService {

    private RegistrationRepository registrationRepository;

    private AuthService authService;

    private EmailService emailService;

    private ModelMapper modelMapper;

    public RegistrationServiceImpl(RegistrationRepository registrationRepository,
                                   AuthService authService,
                                   EmailService emailService, ModelMapper modelMapper) {
        this.registrationRepository = registrationRepository;
        this.emailService = emailService;
        this.authService = authService;
        this.modelMapper = modelMapper;
    }

    @Override
    public void createRegistration(Registration registration) {
        registrationRepository.save(convertDTOtoEntity(registration));
        emailService.sendRegistrationEmail(registration);
    }

    @Override
    public List<Registration> getAllRegistrations() {
        return registrationRepository.findAll().stream().map(this::convertEntityToDTO).collect(Collectors.toList());
    }

    @Override
    public Registration confirmRegistration(Registration registration) {
        registration.setStatus(RegistrationStatus.CONFIRMED);

        SignupRequest signupRequest = new SignupRequest();
        signupRequest.setEmail(registration.getContactPerson().getEmail());
        signupRequest.setUsername(registration.getContactPerson().getEmail());
        signupRequest.setPassword(registration.getPassword());
        signupRequest.setRole(Set.of("rental"));
        this.authService.registerUser(signupRequest);

        // email o registraci s loginem a heslem přes které se dá přihlásit
        emailService.sendRentalReservationConfirmed(registration.getContactPerson().getEmail());

        return convertEntityToDTO(registrationRepository.save(convertDTOtoEntity(registration)));
    }

    private Registration convertEntityToDTO(RegistrationDAO productDAO) {
        return modelMapper.map(productDAO, Registration.class);
    }

    private RegistrationDAO convertDTOtoEntity(Registration registration) {
        return modelMapper.map(registration, RegistrationDAO.class);
    }
}
