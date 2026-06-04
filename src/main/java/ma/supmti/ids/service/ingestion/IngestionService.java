package ma.supmti.ids.service.ingestion;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.supmti.ids.domain.entity.Room;
import ma.supmti.ids.domain.entity.SensorReading;
import ma.supmti.ids.domain.enums.DeviceHealth;
import ma.supmti.ids.dto.ReadingRequest;
import ma.supmti.ids.repository.SensorReadingRepository;
import ma.supmti.ids.service.room.RoomService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Step 2 of the flow: receive a reading, register the room if new, persist the
 * raw sample, and (after commit) hand it to the processing queue.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IngestionService {

    private final RoomService roomService;
    private final SensorReadingRepository readingRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public SensorReading ingest(ReadingRequest request) {
        Room room = roomService.getOrCreate(request.roomId());

        SensorReading reading = SensorReading.builder()
                .room(room)
                .temperature(request.temperature())
                .humidity(request.humidity())
                .motion(Boolean.TRUE.equals(request.motion()))
                .deviceHealth(request.deviceHealth() == null ? DeviceHealth.OK : request.deviceHealth())
                .recordedAt(request.recordedAt() != null ? request.recordedAt() : Instant.now())
                .build();

        reading = readingRepository.save(reading);
        log.debug("Stored reading {} for room {} ({}C)",
                reading.getId(), room.getCode(), reading.getTemperature());

        // Dispatched to RabbitMQ only after the transaction commits (see ReadingDispatchListener).
        eventPublisher.publishEvent(new ReadingPersistedEvent(reading.getId()));
        return reading;
    }
}
