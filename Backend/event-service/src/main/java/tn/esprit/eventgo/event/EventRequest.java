package tn.esprit.eventgo.event;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record EventRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) String description,
        @Size(max = 100) String category,
        @NotBlank @Size(max = 200) String location,
        @NotNull @Future LocalDateTime dateTime,
        @NotNull @PositiveOrZero @Digits(integer = 9, fraction = 3) BigDecimal price,
        @Min(1) int capacity) {
}
