package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.Registration;
import cz.antik.newsletter.model.RegistrationDAO;
import cz.antik.newsletter.model.RegistrationStatus;
import cz.antik.newsletter.model.payload.request.SignupRequest;
import cz.antik.newsletter.repository.RegistrationRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RegistrationServiceImpl implements RegistrationService {

    private final RegistrationRepository registrationRepository;

    private final AuthService authService;

    private final EmailService emailService;

    private final ModelMapper modelMapper;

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
        signupRequest.setRoles(Set.of("rental"));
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