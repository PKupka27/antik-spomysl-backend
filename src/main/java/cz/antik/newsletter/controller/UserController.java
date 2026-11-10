package cz.antik.newsletter.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.model.payload.request.CreateUserRequest;
import cz.antik.newsletter.model.payload.request.ResetPasswordRequest;
import cz.antik.newsletter.model.payload.request.UpdateRolesRequest;
import cz.antik.newsletter.model.payload.response.UserDTO;
import cz.antik.newsletter.service.UserManagementService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserManagementService userManagementService;

    @GetMapping
    public ResponseEntity<List<UserDTO>> getAllUsers() {
        return ResponseEntity.ok(userManagementService.getAllUsers());
    }

    @PostMapping
    public ResponseEntity<UserDTO> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.ok(userManagementService.createUser(request));
    }

    @PutMapping("/{id}/roles")
    public ResponseEntity<UserDTO> updateRoles(
        @PathVariable String id,
        @RequestBody UpdateRolesRequest request
    ) {
        return ResponseEntity.ok(userManagementService.updateUserRoles(id, request.roles()));
    }

    @PutMapping("/{id}/password")
    public ResponseEntity<Void> resetPassword(
        @PathVariable String id,
        @Valid @RequestBody ResetPasswordRequest request
    ) {
        userManagementService.resetPassword(id, request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable String id) {
        userManagementService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}
