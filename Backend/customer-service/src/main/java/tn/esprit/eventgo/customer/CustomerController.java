package tn.esprit.eventgo.customer;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customers;

    /** Nom et email viennent du token, jamais du corps de la requête. */
    @PostMapping
    public Customer signIn(@AuthenticationPrincipal Jwt user) {
        String name = user.getClaimAsString("name");
        return customers.signIn(user.getSubject(), name != null ? name : user.getClaimAsString("preferred_username"),
                user.getClaimAsString("email"));
    }

    /** ADMIN. */
    @GetMapping
    public List<Customer> all() {
        return customers.all();
    }

    @GetMapping("/{id}")
    public Customer get(@PathVariable String id, Authentication user) {
        requireSelfOrAdmin(id, user);
        return customers.get(id);
    }

    @PutMapping("/{id}")
    public Customer update(@PathVariable String id, @Valid @RequestBody ProfileRequest request, Authentication user) {
        requireSelfOrAdmin(id, user);
        return customers.update(id, request);
    }

    @GetMapping("/{id}/reservations")
    public List<Map<String, Object>> reservations(@PathVariable String id, Authentication user) {
        requireSelfOrAdmin(id, user);
        return customers.reservations(id);
    }

    /** ADMIN. Un client bloqué garde ses billets mais ne peut plus réserver. */
    @PatchMapping("/{id}/block")
    public Customer block(@PathVariable String id) {
        return customers.setStatus(id, CustomerStatus.BLOCKED);
    }

    /** ADMIN. */
    @PatchMapping("/{id}/unblock")
    public Customer unblock(@PathVariable String id) {
        return customers.setStatus(id, CustomerStatus.ACTIVE);
    }

    private static void requireSelfOrAdmin(String id, Authentication user) {
        boolean admin = user.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (!admin && !user.getName().equals(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Client introuvable");
        }
    }
}
