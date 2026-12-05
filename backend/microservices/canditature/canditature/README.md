# Microservice candidature (Atelier 3 : communication synchrone avec OpenFeign)

`candidature` (port **8085**) permet à un candidat de postuler à un job. Les candidats et les jobs
appartiennent à d'autres microservices : candidature ne stocke que `candidateId` et `jobId`, et
récupère le reste par HTTP avec **OpenFeign**, en trouvant les services **par leur nom dans Eureka**
(aucune URL ni aucun port écrit en dur).

```
Client ──> candidature :8085 ──(Feign, nom Eureka CANDIDAT)──> candidat :8081   GET /mic1/candidates/{id}
                          └───(Feign, nom Eureka JOB)────────> job      :8082   GET /mic2/jobs/{id}
Tous les services s'enregistrent dans Eureka (discovery :8761).
```

Eureka est un annuaire, pas un proxy : candidature demande où se trouve `CANDIDAT` ou `JOB`,
puis Feign appelle directement l'instance.

## Démarrage

1. `discovery` (8761), puis `candidat` (8081), puis `job` (8082, MySQL requis), puis `canditature` (8085).
2. Vérifier sur http://localhost:8761 que `CANDIDAT`, `JOB` et `CANDITATURE` sont enregistrés
   (compter jusqu'à 30 s).
3. Créer un candidat et un job via leur Swagger (http://localhost:8081/swagger-ui.html,
   http://localhost:8082/swagger-ui.html). Attention : `candidat` utilise H2 avec `ddl-auto=create`,
   ses données disparaissent à chaque redémarrage.
4. Rejouer les scénarios de `tests.http`.

Base de candidature : H2 en mémoire (console : http://localhost:8085/h2), table `application`.

## Structure

| Élément | Rôle |
|---|---|
| `feignClient/CandidatClient`, `JobClient` | Clients OpenFeign (`@FeignClient(name = "CANDIDAT")` / `"JOB"`) |
| `dto/Candidate`, `Address`, `JobDto` | Copies du JSON reçu des autres services |
| `entity/Application` | Candidature : `candidateId`, `jobId`, `motivation`, `applicationDate` + contrainte unique `(candidate_id, job_id)` |
| `repository/ApplicationRepository` | Spring Data JPA (existence, filtres) |
| `service/ApplicationService` | Règles métier |
| `CandidatureRestApi` | Endpoints REST |
| `exception/GlobalExceptionHandler` | Traduction des erreurs en codes HTTP |

## API (`/mic3/candidature`)

| Méthode | URL | Rôle |
|---|---|---|
| GET | `/applications?candidateId=&jobId=` | Liste, filtres facultatifs |
| GET | `/applications/{id}` | Candidature + candidat + job (2 appels Feign) |
| POST | `/applications` | Postuler (règles ci-dessous) |
| PUT | `/applications/{id}` | Modifier la motivation et/ou la date |
| DELETE | `/applications/{id}` | Supprimer (204) |
| GET | `/candidat/{id}`, `/job/{id}` | Démonstration : appel Feign direct |

Corps du POST : `{"candidateId": 1, "jobId": 1, "motivation": "...", "applicationDate": "2026-09-01"}`
(`applicationDate` est facultative : date du jour par défaut).

## Règles métier du POST

| # | Règle | Code |
|---|---|---|
| 1 | Le candidat doit exister | 404 |
| 2 | Le job doit exister | 404 |
| 3 | Le job doit être disponible | 409 |
| 4 | Pas deux candidatures du même candidat au même job | 409 |
| 5 | La date ne peut pas être dans le futur | 400 |

## Erreurs des appels distants

| Situation | Exception Feign | Code |
|---|---|---|
| CANDIDAT ou JOB répond 404 | `FeignException.NotFound` | 404 |
| Service arrêté ou absent d'Eureka | `RetryableException` / `FeignException` | 503 |
| JSON distant illisible pour le DTO | `DecodeException` | 502 |

## Tests

* Unitaires (règles 3, 4, 5, propagation des erreurs distantes, mise à jour) : `mvn test` (ou clic droit sur la classe de test dans IntelliJ)
  (clients Feign et repository simulés avec Mockito, ni Eureka ni autre service nécessaires).
* Scénarios manuels de bout en bout : `tests.http`.
