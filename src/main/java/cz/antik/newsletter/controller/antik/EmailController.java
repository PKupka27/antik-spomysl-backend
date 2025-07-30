package cz.antik.newsletter.controller.antik;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.Question;
import cz.antik.newsletter.model.antik.Reservation;
import cz.antik.newsletter.service.antik.EmailService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class EmailController extends BaseController {

    private final EmailService emailService;

    @GetMapping("/email")
    public String sendEmail() {
        emailService.sendSoldProductsEmail();
        return LocalDateTime.now().toString();
    }

    @PostMapping("/question")
    public ResponseEntity<Void> sendQuestion(@RequestBody Question question) {
        emailService.sendQuestionEmail(question);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/reservation")
    public ResponseEntity<Void> sendReservation(@RequestBody Reservation reservation) {
        emailService.sendReservationEmail(reservation);
        return ResponseEntity.ok().build();
    }

}