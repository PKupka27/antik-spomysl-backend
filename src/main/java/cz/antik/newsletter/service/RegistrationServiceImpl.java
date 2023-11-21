package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import cz.antik.newsletter.model.Product;
import cz.antik.newsletter.model.ProductDAO;
import cz.antik.newsletter.model.Registration;
import cz.antik.newsletter.model.RegistrationDAO;
import cz.antik.newsletter.repository.RegistrationRepository;

@Service
public class RegistrationServiceImpl implements RegistrationService {

    private RegistrationRepository registrationRepository;

    private EmailService emailService;

    private ModelMapper modelMapper;

    public RegistrationServiceImpl(RegistrationRepository registrationRepository, EmailService emailService, ModelMapper modelMapper) {
        this.registrationRepository = registrationRepository;
        this.emailService = emailService;
        this.modelMapper = modelMapper;
    }

    @Override
    public void createRegistration(Registration registration) {
        registrationRepository.save(convertDTOtoEntity(registration));
        emailService.sendRegistrationEmail(registration);
    }

    private Registration convertEntityToDTO(RegistrationDAO productDAO) {
        return modelMapper.map(productDAO, Registration.class);
    }

    private RegistrationDAO convertDTOtoEntity(Registration registration) {
        return modelMapper.map(registration, RegistrationDAO.class);
    }
}
