package ma.supmti.ids.service.analysis;

import ma.supmti.ids.dto.AnalysisResponse;

/**
 * Raised after an analysis is stored. Broadcasting (WebSocket) and alerting are
 * performed by an after-commit listener so the dashboard only ever sees
 * committed data.
 */
public record AnalysisStoredEvent(AnalysisResponse analysis) {
}
