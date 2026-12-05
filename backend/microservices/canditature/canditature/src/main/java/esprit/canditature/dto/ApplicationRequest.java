package esprit.canditature.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Body of POST /applications. applicationDate is optional (today by default). */
public record ApplicationRequest(
        @NotNull(message = "candidateId est obligatoire") Long candidateId,
        @NotNull(message = "jobId est obligatoire") Long jobId,
        @NotBlank(message = "motivation est obligatoire") String motivation,
        LocalDate applicationDate
) {
}
