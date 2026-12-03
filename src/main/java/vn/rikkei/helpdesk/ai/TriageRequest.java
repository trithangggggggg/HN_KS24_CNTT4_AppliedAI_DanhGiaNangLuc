package vn.rikkei.helpdesk.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TriageRequest(@NotBlank @Size(max = 200) String subject,
                            @NotBlank @Size(max = 4000) String body) {
}
