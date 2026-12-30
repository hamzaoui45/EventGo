package tn.esprit.eventgo.payment;

import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService payments;

    /** Réservé à ticket-service. */
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Payment start(@Valid @RequestBody PaymentRequest request) {
        return payments.start(request);
    }

    @GetMapping("/{id}")
    public Payment get(@PathVariable String id, Principal user) {
        return payments.get(id, user.getName());
    }

    /** Simule la réponse positive de la banque. */
    @PatchMapping("/{id}/confirm")
    public Payment confirm(@PathVariable String id, Principal user) {
        return payments.finish(id, PaymentStatus.SUCCESS, user.getName());
    }

    /** Simule un refus de la banque. */
    @PatchMapping("/{id}/fail")
    public Payment fail(@PathVariable String id, Principal user) {
        return payments.finish(id, PaymentStatus.FAILED, user.getName());
    }

    @ExceptionHandler(EventPublisher.PublishException.class)
    public ProblemDetail rabbitDown() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Résultat non enregistré, réessayez dans un instant");
    }
}
