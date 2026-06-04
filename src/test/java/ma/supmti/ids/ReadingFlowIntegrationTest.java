package ma.supmti.ids;

import ma.supmti.ids.domain.enums.RoomStatus;
import ma.supmti.ids.dto.AnalysisResponse;
import ma.supmti.ids.dto.ReadingAck;
import ma.supmti.ids.repository.TemperatureAnalysisRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Exercises the whole pipeline end-to-end against real Postgres + RabbitMQ
 * containers: HTTP ingest -> queue -> worker -> AI -> stored analysis.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ReadingFlowIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private TemperatureAnalysisRepository analysisRepository;

    @Test
    void readingIsIngestedQueuedAndAnalysed() {
        long before = analysisRepository.count();

        Map<String, Object> payload = Map.of(
                "room_id", "Room_IT",
                "temperature", 72.0,   // critical -> expect DANGER
                "humidity", 60.0,
                "motion", true,
                "device_health", "OK");

        ReadingAck ack = rest.postForObject("/api/v1/readings", payload, ReadingAck.class);
        assertThat(ack).isNotNull();
        assertThat(ack.status()).isEqualTo("received");
        assertThat(ack.readingId()).isNotNull();

        // The worker processes asynchronously; wait for the analysis to land.
        await().atMost(Duration.ofSeconds(20))
                .pollInterval(Duration.ofMillis(250))
                .untilAsserted(() -> assertThat(analysisRepository.count()).isGreaterThan(before));

        AnalysisResponse latest = rest.getForObject(
                "/api/v1/analyses/latest?limit=1", AnalysisResponse[].class)[0];
        assertThat(latest.roomCode()).isEqualTo("Room_IT");
        assertThat(latest.status()).isEqualTo(RoomStatus.DANGER);
        assertThat(latest.report()).isNotBlank();
    }

    @Test
    void dashboardSnapshotIsServed() {
        // Seeded rooms (V2 migration) should be present even before any reading.
        Object[] rooms = rest.getForObject("/api/v1/dashboard/rooms", Object[].class);
        assertThat(rooms).isNotNull();
        assertThat(rooms.length).isGreaterThanOrEqualTo(4);
    }
}
