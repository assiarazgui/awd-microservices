package esprit.canditature.service;

import esprit.canditature.dto.*;
import esprit.canditature.entity.Application;
import esprit.canditature.feignClient.CandidatClient;
import esprit.canditature.feignClient.JobClient;
import esprit.canditature.repository.ApplicationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Unit tests of the business rules: the Feign clients and the repository are mocked (no Eureka needed). */
@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock
    private ApplicationRepository repository;
    @Mock
    private CandidatClient candidatClient;
    @Mock
    private JobClient jobClient;

    @InjectMocks
    private ApplicationService service;

    private final Candidate candidate = new Candidate(1L, "Badia", "Abouhdid", "badia@example.com", null);
    private final JobDto openJob = new JobDto(2L, "Java Developer", "desc", true, LocalDate.now());
    private final JobDto closedJob = new JobDto(2L, "Java Developer", "desc", false, LocalDate.now());

    private ApplicationRequest request(LocalDate date) {
        return new ApplicationRequest(1L, 2L, "Je souhaite rejoindre l'équipe", date);
    }

    @Test
    void createsTheApplicationWhenEverythingIsValid() {
        when(candidatClient.findById(1L)).thenReturn(candidate);
        when(jobClient.findById(2L)).thenReturn(openJob);
        when(repository.existsByCandidateIdAndJobId(1L, 2L)).thenReturn(false);
        when(repository.save(any(Application.class))).thenAnswer(invocation -> {
            Application a = invocation.getArgument(0);
            a.setId(10L);
            return a;
        });

        ApplicationResponse response = service.create(request(null));

        assertEquals(10L, response.id());
        assertEquals(LocalDate.now(), response.applicationDate()); // default date = today
        assertEquals("Badia", response.candidate().firstname());
        assertEquals("Java Developer", response.job().name());
    }

    @Test
    void rule1_and_2_remoteErrorsStopTheCreation() {
        // a FeignException.NotFound thrown by candidatClient/jobClient simply goes up (-> 404 in the handler)
        when(candidatClient.findById(1L)).thenThrow(new IllegalStateException("candidat introuvable"));

        assertThrows(IllegalStateException.class, () -> service.create(request(null)));
        verify(repository, never()).save(any());
    }

    @Test
    void rule3_closedJobGives409() {
        when(candidatClient.findById(1L)).thenReturn(candidate);
        when(jobClient.findById(2L)).thenReturn(closedJob);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(request(null)));

        assertEquals(409, e.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    @Test
    void rule4_secondApplicationToTheSameJobGives409() {
        when(candidatClient.findById(1L)).thenReturn(candidate);
        when(jobClient.findById(2L)).thenReturn(openJob);
        when(repository.existsByCandidateIdAndJobId(1L, 2L)).thenReturn(true);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(request(null)));

        assertEquals(409, e.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    @Test
    void rule5_futureDateGives400WithoutAnyRemoteCall() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(request(LocalDate.now().plusDays(1))));

        assertEquals(400, e.getStatusCode().value());
        verifyNoInteractions(candidatClient, jobClient, repository);
    }

    @Test
    void findByIdOfUnknownApplicationGives404() {
        when(repository.findById(99L)).thenReturn(java.util.Optional.empty());

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.findById(99L));

        assertEquals(404, e.getStatusCode().value());
    }

    @Test
    void updateChangesTheMotivationOnly() {
        Application existing = new Application();
        existing.setId(10L);
        existing.setCandidateId(1L);
        existing.setJobId(2L);
        existing.setMotivation("ancienne");
        existing.setApplicationDate(LocalDate.now().minusDays(3));
        when(repository.findById(10L)).thenReturn(java.util.Optional.of(existing));
        when(repository.save(any(Application.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationResponse response = service.update(10L, new ApplicationUpdateRequest("nouvelle", null));

        assertEquals("nouvelle", response.motivation());
        assertEquals(LocalDate.now().minusDays(3), response.applicationDate());
    }

    @Test
    void updateWithFutureDateGives400() {
        Application existing = new Application();
        existing.setId(10L);
        when(repository.findById(10L)).thenReturn(java.util.Optional.of(existing));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.update(10L, new ApplicationUpdateRequest(null, LocalDate.now().plusDays(5))));

        assertEquals(400, e.getStatusCode().value());
    }
}
