package ma.supmti.ids.service.room;

import lombok.RequiredArgsConstructor;
import ma.supmti.ids.domain.entity.Room;
import ma.supmti.ids.domain.entity.TemperatureAnalysis;
import ma.supmti.ids.dto.RoomHeatDto;
import ma.supmti.ids.repository.RoomRepository;
import ma.supmti.ids.repository.TemperatureAnalysisRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Room registry + heat-map snapshot assembly. */
@Service
@RequiredArgsConstructor
public class RoomService {

    private final RoomRepository roomRepository;
    private final TemperatureAnalysisRepository analysisRepository;

    /**
     * Returns the room with the given code, creating it on first sight.
     * Tolerant of the race where two readings register the same room at once.
     */
    @Transactional
    public Room getOrCreate(String code) {
        return roomRepository.findByCode(code).orElseGet(() -> {
            try {
                return roomRepository.save(Room.builder()
                        .code(code)
                        .name(prettify(code))
                        .build());
            } catch (DataIntegrityViolationException race) {
                return roomRepository.findByCode(code)
                        .orElseThrow(() -> race);
            }
        });
    }

    /**
     * Current heat-map: every known room with its latest analysis (or empty
     * fields if it has no readings yet).
     */
    @Transactional(readOnly = true)
    public List<RoomHeatDto> heatSnapshot() {
        Map<Long, TemperatureAnalysis> latestByRoom = new LinkedHashMap<>();
        for (TemperatureAnalysis a : analysisRepository.findLatestPerRoom()) {
            latestByRoom.put(a.getRoom().getId(), a);
        }
        return roomRepository.findAll(Sort.by("code")).stream()
                .map(room -> toHeatDto(room, latestByRoom.get(room.getId())))
                .toList();
    }

    private RoomHeatDto toHeatDto(Room room, TemperatureAnalysis a) {
        if (a == null) {
            return new RoomHeatDto(room.getCode(), room.getName(), room.getFloor(),
                    null, null, null, null, null, null);
        }
        return new RoomHeatDto(room.getCode(), room.getName(), room.getFloor(),
                a.getCurrentTemp(), a.getPredictedTemp(), a.getStatus(),
                a.getCause(), a.getConfidence(), a.getCreatedAt());
    }

    private static String prettify(String code) {
        return code == null ? null : code.replace('_', ' ');
    }
}
