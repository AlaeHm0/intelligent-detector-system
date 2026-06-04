package ma.supmti.ids.service.analysis;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.supmti.ids.config.AppProperties;
import ma.supmti.ids.domain.entity.SensorReading;
import ma.supmti.ids.domain.entity.TemperatureAnalysis;
import ma.supmti.ids.dto.AnalysisResponse;
import ma.supmti.ids.mapper.AnalysisMapper;
import ma.supmti.ids.repository.SensorReadingRepository;
import ma.supmti.ids.repository.TemperatureAnalysisRepository;
import ma.supmti.ids.service.ai.AiAnalysisService;
import ma.supmti.ids.service.ai.AiResult;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * The processing core invoked by the queue worker: load the reading and its
 * history, run the AI engine, and persist the report. Broadcasting + alerting
 * happen in an after-commit listener (see {@link AnalysisBroadcastListener}).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnalysisService {

    private final SensorReadingRepository readingRepository;
    private final TemperatureAnalysisRepository analysisRepository;
    private final AiAnalysisService aiAnalysisService;
    private final AnalysisMapper analysisMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final AppProperties appProperties;

    /**
     * Entry point from {@code ReadingConsumer}. Transactional so lazy room/reading
     * associations resolve while mapping, and so the after-commit broadcast only
     * fires on a durable write.
     *
     * @return the stored analysis, or {@code null} if the reading was missing
     */
    @Transactional
    public AnalysisResponse processReading(Long readingId) {
        SensorReading reading = readingRepository.findById(readingId).orElse(null);
        if (reading == null) {
            log.warn("Reading {} not found; skipping analysis", readingId);
            return null;
        }

        List<SensorReading> history = recentHistory(reading);
        AiResult ai = aiAnalysisService.analyze(reading, history);

        TemperatureAnalysis analysis = TemperatureAnalysis.builder()
                .room(reading.getRoom())
                .reading(reading)
                .currentTemp(reading.getTemperature())
                .predictedTemp(ai.predictedTemp())
                .status(ai.status())
                .cause(ai.cause())
                .diagnosis(ai.diagnosis())
                .confidence(ai.confidence())
                .report(ai.report())
                .build();

        analysis = analysisRepository.save(analysis);
        log.debug("Stored analysis {} for room {} -> {} (predicted {}C)",
                analysis.getId(), reading.getRoom().getCode(), ai.status(), ai.predictedTemp());

        AnalysisResponse response = analysisMapper.toResponse(analysis);
        eventPublisher.publishEvent(new AnalysisStoredEvent(response));
        return response;
    }

    /** The last N readings for the room, excluding the current one, newest first. */
    private List<SensorReading> recentHistory(SensorReading current) {
        int n = appProperties.ai().historySize();
        return readingRepository
                .findByRoomIdOrderByRecordedAtDesc(current.getRoom().getId(), PageRequest.of(0, n + 1))
                .stream()
                .filter(r -> !r.getId().equals(current.getId()))
                .limit(n)
                .toList();
    }
}
