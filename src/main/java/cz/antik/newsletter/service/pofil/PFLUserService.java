package cz.antik.newsletter.service.pofil;

import java.util.Optional;

import cz.antik.newsletter.model.pofil.dto.PFLUserDTO;
import cz.antik.newsletter.model.pofil.dto.PFLUserPageDTO;

public interface PFLUserService {

    PFLUserPageDTO getUsers(int page, int size, String query);

    Optional<PFLUserDTO> getById(int userId);

    int deactivateAllUsers();

    int sendConfirmationEmails();

    boolean confirmUser(String token);
}
