package esprit.canditature.dto;

import java.time.LocalDate;

/** Body of PUT /applications/{id}: only the motivation and the date can change. Null = unchanged. */
public record ApplicationUpdateRequest(
        String motivation,
        LocalDate applicationDate
) {
}
