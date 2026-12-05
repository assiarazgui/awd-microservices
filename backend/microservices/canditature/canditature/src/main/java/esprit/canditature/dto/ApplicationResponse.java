package esprit.canditature.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import esprit.canditature.entity.Application;

import java.time.LocalDate;

/**
 * Application returned by the API. "candidate" and "job" are filled only when
 * they were fetched through OpenFeign (null fields are not written in the JSON).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApplicationResponse(
        Long id,
        Long candidateId,
        Long jobId,
        String motivation,
        LocalDate applicationDate,
        Candidate candidate,
        JobDto job
) {

    /** Enriched version: application + candidate + job. */
    public static ApplicationResponse of(Application a, Candidate candidate, JobDto job) {
        return new ApplicationResponse(a.getId(), a.getCandidateId(), a.getJobId(),
                a.getMotivation(), a.getApplicationDate(), candidate, job);
    }

    /** Simple version: no remote call. */
    public static ApplicationResponse of(Application a) {
        return of(a, null, null);
    }
}
