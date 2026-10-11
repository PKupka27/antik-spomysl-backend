package cz.antik.newsletter.controller.pofil;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import cz.antik.newsletter.model.pofil.dto.PFLUserDTO;
import cz.antik.newsletter.model.pofil.dto.PFLUserPageDTO;
import cz.antik.newsletter.service.pofil.PFLUserService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/users")
@RequiredArgsConstructor
public class PFLUserController {

    private final PFLUserService userService;

    @GetMapping
    public ResponseEntity<PFLUserPageDTO> getUsers(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "30") int size,
        @RequestParam(required = false) String query
    ) {
        return ResponseEntity.ok(userService.getUsers(page, size, query));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<PFLUserDTO> getById(@PathVariable int userId) {
        return userService.getById(userId)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/deactivate-all")
    public ResponseEntity<Map<String, Integer>> deactivateAll() {
        int count = userService.deactivateAllUsers();
        return ResponseEntity.ok(Map.of("deactivated", count));
    }

    @PostMapping("/send-confirmation-emails")
    public ResponseEntity<Map<String, Integer>> sendConfirmationEmails() {
        int count = userService.sendConfirmationEmails();
        return ResponseEntity.ok(Map.of("sent", count));
    }

    @GetMapping("/confirm/{token}")
    public ResponseEntity<Map<String, Object>> confirmUser(@PathVariable String token) {
        boolean success = userService.confirmUser(token);
        if (success) {
            return ResponseEntity.ok(Map.of("success", true, "message", "Váš účet byl úspěšně aktivován."));
        }
        return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Neplatný nebo již použitý odkaz."));
    }
}
