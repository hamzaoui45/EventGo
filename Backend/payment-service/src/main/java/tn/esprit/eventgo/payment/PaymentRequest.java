package tn.esprit.eventgo.payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

public record PaymentRequest(
        @NotBlank String reservationId,
        @NotNull @PositiveOrZero @Digits(integer = 9, fraction = 3) BigDecimal amount,
        @NotNull @Pattern(regexp = "[A-Z]{3}") String currency,
        @NotNull @Valid Customer customer) {

    public record Customer(@NotBlank String customerId, @NotBlank String name, @NotBlank @Email String email) {
    }
}
