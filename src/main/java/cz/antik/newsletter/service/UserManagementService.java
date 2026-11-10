package cz.antik.newsletter.service;

import java.util.List;
import java.util.Set;

import cz.antik.newsletter.model.payload.request.CreateUserRequest;
import cz.antik.newsletter.model.payload.response.UserDTO;

public interface UserManagementService {

    List<UserDTO> getAllUsers();

    UserDTO createUser(CreateUserRequest request);

    UserDTO updateUserRoles(String userId, Set<String> roles);

    void resetPassword(String userId, String newPassword);

    void deleteUser(String userId);
}
