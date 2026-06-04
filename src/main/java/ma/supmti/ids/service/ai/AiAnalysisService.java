package ma.supmti.ids.service.ai;

import ma.supmti.ids.domain.entity.SensorReading;

import java.util.List;

/**
 * The "brain" abstraction. Implementations analyse the current reading against
 * recent history and return a prediction + diagnosis.
 *
 * <p>Two implementations exist:
 * <ul>
 *   <li>{@code LocalStatisticalEngine} — offline, deterministic, always available (default).</li>
 *   <li>{@code OpenAiEngine} — LLM-backed, enabled via {@code app.ai.provider=openai}.</li>
 * </ul>
 */
public interface AiAnalysisService {

    /**
     * @param current the just-received reading
     * @param history recent prior readings for the same room, newest first
     *                (may be empty for a brand-new room)
     * @return the analysis result; implementations must never throw — degrade gracefully
     */
    AiResult analyze(SensorReading current, List<SensorReading> history);
}
