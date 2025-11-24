package cz.antik.newsletter.service;

import org.springframework.http.ResponseEntity;

import cz.antik.newsletter.model.common.ERole;
import cz.antik.newsletter.model.payload.request.LoginRequest;
import cz.antik.newsletter.model.payload.request.SignupRequest;
import cz.antik.newsletter.model.payload.request.TokenRefreshRequest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface AuthService {

    ResponseEntity registerUser(SignupRequest signupRequest);

    ResponseEntity<?> refreshtoken(TokenRefreshRequest request);

    ResponseEntity<?> authenticateUser(LoginRequest loginRequest, HttpServletRequest request);
    ResponseEntity<?> addRoleToUser(String username, ERole role);
    ResponseEntity<?> logoutUser(HttpServletResponse response);

}