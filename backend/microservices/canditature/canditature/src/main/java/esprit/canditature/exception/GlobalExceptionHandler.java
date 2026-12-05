package esprit.canditature.exception;

import feign.FeignException;
import feign.codec.DecodeException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One place for all the errors of the API (RFC 7807 "problem+json" bodies).
 * Spring picks the most specific handler: NotFound and DecodeException before FeignException.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    // ---------------------------------------------------------------- our own errors (400, 404, 409)

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail handleStatus(ResponseStatusException e) {
        return ProblemDetail.forStatusAndDetail(e.getStatusCode(), e.getReason());
    }

    // ---------------------------------------------------------------- invalid requests (400)

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Un ou plusieurs champs sont invalides");
        pd.setProperty("errors", errors);
        return pd;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadableBody(HttpMessageNotReadableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Corps de requête absent ou JSON invalide (ex. date au format yyyy-MM-dd)");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Paramètre '" + e.getName() + "' invalide : " + e.getValue());
    }

    // ---------------------------------------------------------------- errors of the OpenFeign calls

    // CANDIDAT or JOB answered 404 -> 404 (instead of a 500)
    @ExceptionHandler(FeignException.NotFound.class)
    public ProblemDetail handleRemoteNotFound(FeignException.NotFound e) {
        String url = e.request() != null ? e.request().url() : "";
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                "Ressource introuvable dans un microservice distant : " + url);
    }

    // the remote service answered, but its JSON cannot be converted into our DTO -> 502 Bad Gateway
    @ExceptionHandler(DecodeException.class)
    public ProblemDetail handleDecode(DecodeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
                "Réponse illisible d'un microservice distant : " + e.getMessage());
    }

    // CANDIDAT or JOB stopped or not registered in Eureka (RetryableException, 503 of the load balancer...)
    @ExceptionHandler(FeignException.class)
    public ProblemDetail handleRemoteUnavailable(FeignException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Microservice distant indisponible : " + e.getMessage());
    }

    // ---------------------------------------------------------------- database

    // safety net: the unique constraint (candidate_id, job_id) if two requests arrive at the same time
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleIntegrity(DataIntegrityViolationException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "L'opération viole une contrainte de la base de données");
    }
}
