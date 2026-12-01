package dsw.projects.demo.voting;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "resilience4j.ratelimiter.instances.rateMovie.limit-for-period=1000")
class VotesE2ETest {

    private static final long MOVIE_ID = 1000L;

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15.2");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management");

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void seedMovie() {
        jdbc.update("delete from votes");
        jdbc.update("delete from movies_read_model");
        jdbc.update("insert into movies_read_model (id, movie_id) values (?, ?)", 1L, MOVIE_ID);
    }

    @Test
    void rateMovie_createsVote() {
        assertThat(vote("alice@example.com", 8)).isEqualTo(HttpStatus.CREATED);

        assertThat(votesBy("alice@example.com")).isEqualTo(1);
    }

    @Test
    void rateMovie_sameEmailTwice_isRejectedWithConflict() {
        assertThat(vote("bob@example.com", 5)).isEqualTo(HttpStatus.CREATED);

        assertThat(vote("bob@example.com", 9)).isEqualTo(HttpStatus.CONFLICT);
        assertThat(votesBy("bob@example.com")).isEqualTo(1);
    }

    @Test
    void rateMovie_invalidBody_returnsBadRequestWithErrorResponse() {
        RestClient.create("http://localhost:" + port).post()
                .uri("/votes")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", " ", "movieId", MOVIE_ID, "value", 11))
                .exchange((req, res) -> {
                    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(res.bodyTo(String.class)).contains("\"message\"").contains("email").contains("value");
                    return null;
                });
    }

    private HttpStatusCode vote(String email, int value) {
        return RestClient.create("http://localhost:" + port).post()
                .uri("/votes")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "movieId", MOVIE_ID, "value", value))
                .exchange((req, res) -> res.getStatusCode());
    }

    private int votesBy(String email) {
        return jdbc.queryForObject("select count(*) from votes where email = ? and movie_id = ?",
                Integer.class, email, MOVIE_ID);
    }
}
