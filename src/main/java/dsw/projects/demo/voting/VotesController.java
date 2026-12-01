package dsw.projects.demo.voting;

import dsw.projects.demo.ErrorResponse;
import dsw.projects.demo.movies.MovieReadModelRepository;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/votes")
@RequiredArgsConstructor
@Transactional
public class VotesController {

    private final VoteRepository voteRepository;
    private final MovieReadModelRepository movieReadModelRepository;

    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @RateLimiter(name = "rateMovie")
    @Operation(summary = "Rate a movie", description = "Registers a vote (1-10) of the given email for the given movie. One email can vote for a movie only once.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Vote registered"),
            @ApiResponse(responseCode = "400", description = "Invalid request body (blank email, missing movieId/value, value outside 1-10)",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "This email already voted for the movie",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Movie does not exist",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded (3 requests per 10 seconds)",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ErrorResponse.class)))
    })
    ResponseEntity<Void> rateMovie(
            @Valid @RequestBody VoteRequest request) throws VoteAlreadyExists, VoteForNonExistingMovieException {

        if (!movieReadModelRepository.existsByMovieId(request.movieId())) {
            throw new VoteForNonExistingMovieException("Movie %s not exists".formatted(request.movieId()));
        }

        if (voteRepository.existsByMovieIdAndEmail(request.movieId(), request.email())) {
            throw new VoteAlreadyExists("Email %s already voted for movie %s".formatted(request.email(), request.movieId()));
        }

        voteRepository.save(new Vote(request.movieId(), request.value(), request.email()));
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
