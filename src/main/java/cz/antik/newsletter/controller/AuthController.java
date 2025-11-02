package cz.antik.newsletter.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.stream.Collectors;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.common.UserDetailsImpl;
import cz.antik.newsletter.model.payload.request.LoginRequest;
import cz.antik.newsletter.model.payload.request.SignupRequest;
import cz.antik.newsletter.model.payload.request.TokenRefreshRequest;
import cz.antik.newsletter.service.AuthService;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController extends BaseController {

    private final AuthService authService;

    @PostMapping("/signin")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginRequest loginRequest) {
        return authService.authenticateUser(loginRequest);
    }

    @PostMapping("/refreshtoken")
    public ResponseEntity<?> refreshtoken(@Valid @RequestBody TokenRefreshRequest request) {
        return authService.refreshtoken(request);
    }

    @PostMapping("/signup")
    public ResponseEntity<?> registerUser(@Valid @RequestBody SignupRequest signUpRequest) {
        return authService.registerUser(signUpRequest);
    }

    @PutMapping("/role/{username}")
    public ResponseEntity<?> addRoleToUser(@PathVariable String username) {
        return authService.addRoleToUser(username, null);
    }

    @PostMapping("/signout")
    public ResponseEntity<?> logoutUser(HttpServletResponse response) {
        return authService.logoutUser(response);
    }


    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "User is not authenticated"));
        }

        UserDetailsImpl user = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(Map.of(
            "username", user.getUsername(),
            "roles", user.getAuthorities()
                .stream()
                .map(item -> item.getAuthority())
                .collect(Collectors.toList())
        ));
    }
}