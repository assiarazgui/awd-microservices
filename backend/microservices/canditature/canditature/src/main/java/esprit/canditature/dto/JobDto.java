package esprit.canditature.dto;

import java.time.LocalDate;

/**
 * Copy of the JSON returned by the job microservice.
 * The extra "category" field sent by JOB is ignored (Spring Boot does not fail on unknown JSON properties).
 */
public record JobDto(
        Long id,
        String name,
        String description,
        boolean available,
        LocalDate date
) {
}
