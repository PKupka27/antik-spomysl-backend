package cz.antik.newsletter.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.common.ERole;
import cz.antik.newsletter.model.common.Role;
import cz.antik.newsletter.model.common.User;
import cz.antik.newsletter.model.payload.request.CreateUserRequest;
import cz.antik.newsletter.model.payload.response.UserDTO;
import cz.antik.newsletter.repository.RoleRepository;
import cz.antik.newsletter.repository.UserRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserManagementServiceImpl implements UserManagementService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder encoder;

    @Override
    public List<UserDTO> getAllUsers() {
        return userRepository.findAll().stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    @Override
    public UserDTO createUser(CreateUserRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uživatelské jméno je již obsazeno.");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email je již použit.");
        }

        User user = new User(
            request.username(),
            request.email(),
            encoder.encode(request.password())
        );
        user.setRoles(resolveRoles(request.roles()));
        return toDTO(userRepository.save(user));
    }

    @Override
    public UserDTO updateUserRoles(String userId, Set<String> roleNames) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Uživatel nenalezen."));
        user.setRoles(resolveRoles(roleNames));
        return toDTO(userRepository.save(user));
    }

    @Override
    public void resetPassword(String userId, String newPassword) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Uživatel nenalezen."));
        user.setPassword(encoder.encode(newPassword));
        userRepository.save(user);
    }

    @Override
    public void deleteUser(String userId) {
        if (!userRepository.existsById(userId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Uživatel nenalezen.");
        }
        userRepository.deleteById(userId);
    }

    private Set<Role> resolveRoles(Set<String> roleNames) {
        Set<Role> roles = new HashSet<>();
        if (roleNames == null || roleNames.isEmpty()) {
            roles.add(findRole(ERole.ROLE_USER));
            return roles;
        }
        for (String name : roleNames) {
            try {
                roles.add(findRole(ERole.valueOf(name)));
            } catch (IllegalArgumentException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Neznámá role: " + name);
            }
        }
        return roles;
    }

    private Role findRole(ERole eRole) {
        return roleRepository.findByName(eRole)
            .orElseThrow(() -> new RuntimeException("Role nenalezena: " + eRole));
    }

    private UserDTO toDTO(User user) {
        List<String> roles = user.getRoles().stream()
            .map(r -> r.getName().name())
            .sorted()
            .collect(Collectors.toList());
        return new UserDTO(user.getId(), user.getUsername(), user.getEmail(), roles);
    }
}
