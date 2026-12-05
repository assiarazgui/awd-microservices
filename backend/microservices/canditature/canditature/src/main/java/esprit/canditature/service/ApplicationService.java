package esprit.canditature.service;

import esprit.canditature.dto.*;
import esprit.canditature.entity.Application;
import esprit.canditature.feignClient.CandidatClient;
import esprit.canditature.feignClient.JobClient;
import esprit.canditature.repository.ApplicationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
public class ApplicationService {

    private final ApplicationRepository repository;
    private final CandidatClient candidatClient;
    private final JobClient jobClient;

    public ApplicationService(ApplicationRepository repository,
                              CandidatClient candidatClient,
                              JobClient jobClient) {
        this.repository = repository;
        this.candidatClient = candidatClient;
        this.jobClient = jobClient;
    }

    /** List without remote calls, with optional filters. */
    public List<ApplicationResponse> search(Long candidateId, Long jobId) {
        return repository.search(candidateId, jobId).stream()
                .map(ApplicationResponse::of)
                .toList();
    }

    /** One application enriched with its candidate and its job (2 OpenFeign calls). */
    public ApplicationResponse findById(Long id) {
        Application application = getOrThrow(id);
        Candidate candidate = candidatClient.findById(application.getCandidateId());
        JobDto job = jobClient.findById(application.getJobId());
        return ApplicationResponse.of(application, candidate, job);
    }

    /**
     * Apply to a job. The 5 business rules:
     *  1. the candidate must exist            -> CANDIDAT answers 404 -> 404
     *  2. the job must exist                  -> JOB answers 404 -> 404
     *  3. the job must be available           -> 409
     *  4. no second application to this job   -> 409
     *  5. the date cannot be in the future    -> 400
     */
    public ApplicationResponse create(ApplicationRequest request) {
        LocalDate date = request.applicationDate() != null ? request.applicationDate() : LocalDate.now();

        // Rule 5 first: it needs no remote call
        checkNotInTheFuture(date);

        // Rule 1: FeignException.NotFound if the candidate does not exist
        Candidate candidate = candidatClient.findById(request.candidateId());

        // Rule 2: FeignException.NotFound if the job does not exist
        JobDto job = jobClient.findById(request.jobId());

        // Rule 3
        if (!job.available()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce job n'est plus disponible");
        }

        // Rule 4
        if (repository.existsByCandidateIdAndJobId(request.candidateId(), request.jobId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce candidat a déjà postulé à ce job");
        }

        Application application = new Application();
        application.setCandidateId(request.candidateId());
        application.setJobId(request.jobId());
        application.setMotivation(request.motivation());
        application.setApplicationDate(date);

        return ApplicationResponse.of(repository.save(application), candidate, job);
    }

    /** Change the motivation and/or the date. No remote call. */
    public ApplicationResponse update(Long id, ApplicationUpdateRequest request) {
        Application application = getOrThrow(id);

        if (request.motivation() != null) {
            if (request.motivation().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La motivation ne peut pas être vide");
            }
            application.setMotivation(request.motivation());
        }
        if (request.applicationDate() != null) {
            checkNotInTheFuture(request.applicationDate());
            application.setApplicationDate(request.applicationDate());
        }
        return ApplicationResponse.of(repository.save(application));
    }

    public void delete(Long id) {
        repository.delete(getOrThrow(id));
    }

    private Application getOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidature introuvable : " + id));
    }

    private void checkNotInTheFuture(LocalDate date) {
        if (date.isAfter(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date de candidature ne peut pas être dans le futur");
        }
    }
}
