package ma.supmti.ids.repository;

import ma.supmti.ids.domain.entity.SensorReading;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SensorReadingRepository extends JpaRepository<SensorReading, Long> {

    /**
     * Most-recent readings for a room, newest first. Use a {@link Pageable} of
     * size N to fetch the last N samples that the AI engine uses as context.
     */
    List<SensorReading> findByRoomIdOrderByRecordedAtDesc(Long roomId, Pageable pageable);
}
