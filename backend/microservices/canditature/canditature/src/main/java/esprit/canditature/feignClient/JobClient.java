package esprit.canditature.feignClient;

import esprit.canditature.dto.JobDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Declarative HTTP client to the JOB microservice (found by its Eureka name). */
@FeignClient(name = "JOB")
public interface JobClient {

    // Must be the exact path exposed by the job controller
    @GetMapping("/mic2/jobs/{id}")
    JobDto findById(@PathVariable("id") Long id);
}
