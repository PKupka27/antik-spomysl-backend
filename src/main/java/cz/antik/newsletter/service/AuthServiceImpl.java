package cz.antik.newsletter.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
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
import java.util.stream.Collectors;

import cz.antik.newsletter.configuration.JwtUtils;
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
import cz.antik.newsletter.repository.RoleRepository;
import cz.antik.newsletter.repository.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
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


    @Override
    public ResponseEntity<?> registerUser(SignupRequest signupRequest) {
        logger.info("User registration started");
        if (userRepository.existsByUsername(signupRequest.getUsername())) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Username is already taken!"));
        }
        if (userRepository.existsByEmail(signupRequest.getEmail())) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Email is already in use!"));
        }

        User user = new User(
            signupRequest.getUsername(),
            signupRequest.getEmail(),
            encoder.encode(signupRequest.getPassword())
        );

        Set<String> strRoles = signupRequest.getRoles();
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
                    default -> roles.add(roleRepository.findByName(ERole.ROLE_USER)
                                             .orElseThrow(() -> new RuntimeException("Error: Role is not found.")));
                }
            });
        }

        user.setRoles(roles);
        userRepository.save(user);

        return ResponseEntity.ok(new MessageResponse("User registered successfully!"));
    }

    @Override
    public ResponseEntity<?> refreshtoken(TokenRefreshRequest request) {
        String requestRefreshToken = request.getRefreshToken();

        return refreshTokenService.findByToken(requestRefreshToken)
            .map(refreshTokenService::verifyExpiration)
            .map(RefreshToken::getUser)
            .map(user -> {
                String token = jwtUtils.generateTokenFromUsername(user.getUsername());
                // We do NOT rotate the jwt cookie here; the UI should call /signin or have a separate endpoint if needed.
                return ResponseEntity.ok(new TokenRefreshResponse(token, requestRefreshToken, "Bearer"));
            })
            .orElseThrow(() -> new TokenRefreshException(requestRefreshToken, "Refresh token is not in database!"));
    }

    @Override
    public ResponseEntity<?> authenticateUser(LoginRequest loginRequest) {
        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(loginRequest.getUsername(), loginRequest.getPassword())
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();

        String jwt = jwtUtils.generateJwtToken(userDetails);

        List<String> roles = userDetails.getAuthorities()
            .stream()
            .map(item -> item.getAuthority())
            .collect(Collectors.toList());

        RefreshToken refreshToken = refreshTokenService.createRefreshToken(userDetails.getId());

        ResponseCookie jwtCookie = buildJwtCookie(jwt, 60L * 60L * 12L); // 12 hours

        JwtResponse body = new JwtResponse(
            jwt,
            "Bearer",
            refreshToken.getToken(),
            userDetails.getId(),
            userDetails.getUsername(),
            userDetails.getEmail(),
            roles
        );

        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, jwtCookie.toString())
            .body(body);
    }

    private ResponseCookie buildJwtCookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from("jwt", value)
            .httpOnly(true)
            .secure(true)       // ⚠️ must use HTTPS for SameSite=None
            .sameSite("None")   // needed if frontend runs on a different domain/port
            .path("/")
            .maxAge(maxAgeSeconds)
            .build();
    }

    @Override
    public ResponseEntity<?> logoutUser(HttpServletResponse response) {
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

        return ResponseEntity.ok(new MessageResponse("You've been signed out!"));
    }


    @Override
    public ResponseEntity<?> addRoleToUser(String username, ERole role) {
        User user = userRepository.findByUsername(username).orElseThrow();
        Set<Role> roles = user.getRoles();

        Role artregional = roleRepository.findByName(ERole.ROLE_ARTREGIONAL)
            .orElseThrow(() -> new RuntimeException("Error: Role is not found."));
        roles.add(artregional);

        user.setRoles(roles);
        return ResponseEntity.ok(userRepository.save(user));
    }

}