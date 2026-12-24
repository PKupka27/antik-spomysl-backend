package cz.antik.newsletter.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import cz.antik.newsletter.configuration.JwtUtils;
import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.exception.TokenRefreshException;
import cz.antik.newsletter.model.common.ERole;
import cz.antik.newsletter.model.common.RefreshToken;
import cz.antik.newsletter.model.common.Role;
import cz.antik.newsletter.model.common.User;
import cz.antik.newsletter.model.common.UserDetailsImpl;
import cz.antik.newsletter.model.payload.request.LoginRequest;
import cz.antik.newsletter.model.payload.request.SignupRequest;
import cz.antik.newsletter.model.payload.request.TokenRefreshRequest;
import cz.antik.newsletter.model.payload.response.JwtResponse;
import cz.antik.newsletter.model.payload.response.MessageResponse;
import cz.antik.newsletter.model.payload.response.TokenRefreshResponse;
import cz.antik.newsletter.repository.RegistrationRepository;
import cz.antik.newsletter.repository.RoleRepository;
import cz.antik.newsletter.repository.UserRepository;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder encoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;
    private final RefreshTokenService refreshTokenService;
    private final RegistrationRepository registrationRepository;


    @Override
    public MessageResponse registerUser(SignupRequest signupRequest) {
        logger.info("User registration started");
        if (userRepository.existsByUsername(signupRequest.getUsername())) {
            logger.info("Error: Username is already taken!: {}", signupRequest.getUsername());
            throw new ApiException(HttpStatus.BAD_REQUEST, "Error: Username is already taken!");
        }
        if (userRepository.existsByEmail(signupRequest.getEmail())) {
            logger.info("Error: Email is already in use!: {}", signupRequest.getEmail());
            throw new ApiException(HttpStatus.BAD_REQUEST, "Error: Email is already in use!");
        }

        User user = new User(
            signupRequest.getUsername(),
            signupRequest.getEmail(),
            encoder.encode(signupRequest.getPassword())
        );

        Set<String> strRoles = signupRequest.getRoles();
        if (strRoles != null && strRoles.contains("admin") && !currentUserIsAdmin()) {
            logger.warn("Refused to assign admin role during signup without admin privileges");
            throw new ApiException(HttpStatus.FORBIDDEN, "Error: Admin role can be assigned only by an administrator.");
        }
        Set<Role> roles = new HashSet<>();

        if (strRoles == null) {
            Role userRole = roleRepository.findByName(ERole.ROLE_USER)
                .orElseThrow(() -> new RuntimeException("Error: Role is not found."));
            roles.add(userRole);
        } else {
            strRoles.forEach(role -> {
                switch (role) {
                    case "admin" -> roles.add(roleRepository.findByName(ERole.ROLE_ADMIN)
                                                  .orElseThrow(() -> new RuntimeException("Error: Role is not found.")));
                    case "rental" -> roles.add(roleRepository.findByName(ERole.ROLE_RENTAL)
                                                   .orElseThrow(() -> new RuntimeException("Error: Role is not found.")));
                    case "mod" -> roles.add(roleRepository.findByName(ERole.ROLE_MODERATOR)
                                                .orElseThrow(() -> new RuntimeException("Error: Role is not found.")));
                    case "artregional" -> roles.add(roleRepository.findByName(ERole.ROLE_ARTREGIONAL)
                                                .orElseThrow(() -> new RuntimeException("Error: Role is not found.")));
                    default -> roles.add(roleRepository.findByName(ERole.ROLE_USER)
                                             .orElseThrow(() -> new RuntimeException("Error: Role is not found.")));
                }
            });
        }

        user.setRoles(roles);
        userRepository.save(user);

        logger.info("User registered successfully!");
        return new MessageResponse("User registered successfully!");
    }

    private static boolean currentUserIsAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null
            && authentication.isAuthenticated()
            && authentication.getAuthorities().stream()
                .anyMatch(a -> ERole.ROLE_ADMIN.name().equals(a.getAuthority()));
    }

    @Override
    public TokenRefreshResponse refreshtoken(TokenRefreshRequest request) {
        String requestRefreshToken = request.getRefreshToken();

        return refreshTokenService.findByToken(requestRefreshToken)
            .map(refreshTokenService::verifyExpiration)
            .map(RefreshToken::getUser)
            .map(user -> {
                String token = jwtUtils.generateTokenFromUsername(user.getUsername());
                return new TokenRefreshResponse(token, requestRefreshToken, "Bearer");
            })
            .orElseThrow(() -> new TokenRefreshException(requestRefreshToken, "Refresh token is not in database!"));
    }

    @Override
    public JwtResponse authenticateUser(LoginRequest loginRequest) {
        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(loginRequest.username(), loginRequest.password())
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();

        String jwt = jwtUtils.generateJwtToken(userDetails);

        List<String> roles = userDetails.getAuthorities()
            .stream()
            .map(item -> item.getAuthority())
            .toList();

        RefreshToken refreshToken = refreshTokenService.createRefreshToken(userDetails.getId());

        JwtResponse jwtResponse = new JwtResponse(jwt, "Bearer", refreshToken.getToken(), userDetails.getId(),
                                                   userDetails.getUsername(), userDetails.getEmail(), roles, null, null, null);
        registrationRepository.findByContactPersonEmail(userDetails.getEmail()).ifPresent(reg -> {
            if (reg.getContactPerson() != null) {
                jwtResponse.setName(reg.getContactPerson().getName());
                jwtResponse.setSurname(reg.getContactPerson().getSurname());
                jwtResponse.setPhone(reg.getContactPerson().getPhone());
            }
        });
        return jwtResponse;
    }

    @Override
    public MessageResponse logoutUser(HttpServletResponse response) {
        ResponseCookie expiredCookie = ResponseCookie.from("jwt", "")
            .httpOnly(true)
            .secure(true)
            .sameSite("None")
            .path("/")
            .maxAge(0)
            .build();

        response.addHeader(HttpHeaders.SET_COOKIE, expiredCookie.toString());
        SecurityContextHolder.clearContext();
        SecurityContextHolder.getContext().setAuthentication(null);

        return new MessageResponse("You've been signed out!");
    }


    @Override
    public User addRoleToUser(String username, ERole role) {
        User user = userRepository.findByUsername(username).orElseThrow();
        Set<Role> roles = user.getRoles();

        Role artregional = roleRepository.findByName(ERole.ROLE_ARTREGIONAL)
            .orElseThrow(() -> new RuntimeException("Error: Role is not found."));
        roles.add(artregional);

        user.setRoles(roles);
        return userRepository.save(user);
    }

}