package ma.supmti.ids.web.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ma.supmti.ids.domain.entity.SensorReading;
import ma.supmti.ids.dto.ReadingAck;
import ma.supmti.ids.dto.ReadingRequest;
import ma.supmti.ids.service.ingestion.IngestionService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Ingestion endpoint — detectors/simulator POST readings here. */
@Tag(name = "Readings", description = "Sensor data ingestion")
@RestController
@RequestMapping("/api/v1/readings")
@RequiredArgsConstructor
public class ReadingController {

    private final IngestionService ingestionService;

    @Operation(summary = "Submit a sensor reading",
            description = "Stores the raw reading and queues it for asynchronous AI analysis.")
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ReadingAck submit(@Valid @RequestBody ReadingRequest request) {
        SensorReading reading = ingestionService.ingest(request);
        return ReadingAck.received(reading.getId(), reading.getRoom().getCode());
    }
}
