package tn.esprit.eventgo.customer;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ProfileRequest(
        @Pattern(regexp = "^$|\\+?[0-9 ]{8,20}", message = "Numéro de téléphone invalide") String phone,
        @Size(max = 100) String city,
        @NotNull @Size(max = 20) List<@Size(max = 100) String> categories) {
}
