package tn.esprit.eventgo.organizer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrganizerRequest(@NotBlank @Size(max = 100) String displayName, @Size(max = 1000) String description) {
}
