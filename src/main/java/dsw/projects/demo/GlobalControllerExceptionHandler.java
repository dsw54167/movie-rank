package dsw.projects.demo;

import dsw.projects.demo.movies.MovieNotFoundException;
import dsw.projects.demo.voting.VoteAlreadyExists;
import dsw.projects.demo.voting.VoteForNonExistingMovieException;
import dsw.projects.demo.voting.VotesController;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;


@Slf4j
@RestControllerAdvice(assignableTypes = {VotesController.class})
public class GlobalControllerExceptionHandler {

    @ExceptionHandler(MovieNotFoundException.class)
    public ResponseEntity<Void> handleMovieNotFound(MovieNotFoundException exception) {
        log.warn(exception.getMessage());
        return ResponseEntity
                .notFound()
                .build();
    }

    @ExceptionHandler(VoteForNonExistingMovieException.class)
    public ResponseEntity<ErrorResponse> handleMovieNotFound(VoteForNonExistingMovieException exception) {
        log.warn(exception.getMessage());
        return ResponseEntity
                .unprocessableContent()
                .body(new ErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> "%s %s".formatted(error.getField(), error.getDefaultMessage()))
                .sorted()
                .collect(Collectors.joining("; "));
        log.warn(message);
        return ResponseEntity
                .badRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ErrorResponse(message));
    }

    @ExceptionHandler(RequestNotPermitted.class)
    public ResponseEntity<ErrorResponse> handleRateLimit(RequestNotPermitted exception) {
        log.warn(exception.getMessage());
        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ErrorResponse("Too many requests, try again later"));
    }

    @ExceptionHandler(VoteAlreadyExists.class)
    public ResponseEntity<ErrorResponse> handleVoteAlreadyExists(VoteAlreadyExists exception) {
        log.warn(exception.getMessage());
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ErrorResponse(exception.getMessage()));
    }

}
