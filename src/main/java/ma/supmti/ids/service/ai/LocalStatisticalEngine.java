package ma.supmti.ids.service.ai;

import lombok.RequiredArgsConstructor;
import ma.supmti.ids.config.AppProperties;
import ma.supmti.ids.domain.entity.SensorReading;
import ma.supmti.ids.domain.enums.DeviceHealth;
import ma.supmti.ids.domain.enums.RoomStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Offline, deterministic "AI" engine. Predicts the next temperature with a
 * least-squares linear trend over recent history, classifies a status against
 * configured thresholds, and derives a cause/diagnosis from simple physical
 * heuristics (rapid change, motion, humidity, device health).
 *
 * <p>It is the default provider: no network, no key, always available — so the
 * demo never depends on an external service. It is also the fallback used by
 * {@link OpenAiEngine} when the LLM call fails.
 */
@Component
@RequiredArgsConstructor
public class LocalStatisticalEngine implements AiAnalysisService {

    private final AppProperties appProperties;

    @Override
    public AiResult analyze(SensorReading current, List<SensorReading> history) {
        AppProperties.Thresholds t = appProperties.thresholds();

        // Build a chronological temperature series: oldest history -> ... -> current.
        List<Double> series = chronologicalSeries(current, history);
        double currentTemp = current.getTemperature();

        double predicted = predictNext(series, currentTemp);
        double previousTemp = series.size() >= 2 ? series.get(series.size() - 2) : currentTemp;
        double delta = currentTemp - previousTemp;

        RoomStatus status = classify(currentTemp, predicted, delta, current.getDeviceHealth(), t);
        String cause = deriveCause(delta, predicted, current, t);
        String diagnosis = deriveDiagnosis(delta, current, status, t);
        double confidence = confidence(series);
        String report = buildReport(current, currentTemp, predicted, status, cause, diagnosis, confidence);

        return new AiResult(round(predicted, 1), status, cause, diagnosis, round(confidence, 2), report);
    }

    // ── Prediction ──────────────────────────────────────────────────────────

    private List<Double> chronologicalSeries(SensorReading current, List<SensorReading> history) {
        List<Double> series = new ArrayList<>();
        // history is newest-first; iterate in reverse to get oldest-first
        for (int i = history.size() - 1; i >= 0; i--) {
            series.add(history.get(i).getTemperature());
        }
        series.add(current.getTemperature());
        return series;
    }

    /**
     * Predict the next value via least-squares linear regression on the series,
     * extrapolated one step ahead. Falls back to the current value when there is
     * not enough data, and clamps to a sane physical range.
     */
    private double predictNext(List<Double> series, double currentTemp) {
        int n = series.size();
        if (n < 2) {
            return currentTemp;
        }
        double sumX = 0, sumY = 0, sumXY = 0, sumXX = 0;
        for (int i = 0; i < n; i++) {
            double x = i;
            double y = series.get(i);
            sumX += x;
            sumY += y;
            sumXY += x * y;
            sumXX += x * x;
        }
        double denom = n * sumXX - sumX * sumX;
        if (denom == 0) {
            return currentTemp;
        }
        double slope = (n * sumXY - sumX * sumY) / denom;
        double intercept = (sumY - slope * sumX) / n;
        double predicted = intercept + slope * n; // value at the next index

        // Blend with the latest value to dampen overshoot from a noisy trend.
        predicted = 0.7 * predicted + 0.3 * currentTemp;
        return clamp(predicted, -50.0, 150.0);
    }

    // ── Classification ──────────────────────────────────────────────────────

    private RoomStatus classify(double current, double predicted, double delta,
                                DeviceHealth health, AppProperties.Thresholds t) {
        if (current >= t.dangerTemp() || predicted >= t.dangerTemp()) {
            return RoomStatus.DANGER;
        }
        boolean rapidRise = delta >= t.rapidRiseDelta();
        if (current >= t.warningTemp() || predicted >= t.warningTemp()
                || rapidRise || health == DeviceHealth.FAULT) {
            return RoomStatus.WARNING;
        }
        return RoomStatus.NORMAL;
    }

    // ── Cause / diagnosis heuristics ─────────────────────────────────────────

    private String deriveCause(double delta, double predicted, SensorReading r, AppProperties.Thresholds t) {
        if (r.getDeviceHealth() == DeviceHealth.FAULT) {
            return "Detector reporting a fault";
        }
        boolean rapidRise = delta >= t.rapidRiseDelta();
        boolean rapidDrop = delta <= -t.rapidRiseDelta();
        boolean highHumidity = r.getHumidity() != null && r.getHumidity() >= 70.0;
        double temp = r.getTemperature();

        if (rapidRise && r.isMotion()) {
            return "Rapid temperature rise with motion detected";
        }
        if (rapidRise) {
            return "Rapid temperature rise";
        }
        if (temp >= t.dangerTemp()) {
            return "Critically high temperature";
        }
        if (temp >= t.warningTemp() && highHumidity) {
            return "Sustained high heat and humidity";
        }
        if (temp >= t.warningTemp()) {
            return "Elevated temperature";
        }
        // Status may be elevated purely by the forecast crossing a threshold.
        if (predicted >= t.dangerTemp()) {
            return "Warming trend predicted to reach a critical level";
        }
        if (predicted >= t.warningTemp()) {
            return "Warming trend approaching the warning threshold";
        }
        if (rapidDrop) {
            return "Rapid temperature drop";
        }
        if (r.getDeviceHealth() == DeviceHealth.DEGRADED) {
            return "Stable, but detector signal degraded";
        }
        return "Stable conditions";
    }

    private String deriveDiagnosis(double delta, SensorReading r, RoomStatus status,
                                   AppProperties.Thresholds t) {
        if (r.getDeviceHealth() == DeviceHealth.FAULT) {
            return "The detector reports a FAULT. Treat readings as unreliable and inspect the "
                    + "device power/wiring before acting on the values.";
        }
        boolean rapidRise = delta >= t.rapidRiseDelta();
        boolean rapidDrop = delta <= -t.rapidRiseDelta();

        if (status == RoomStatus.DANGER) {
            return "Temperature is at or trending toward a critical level. Check active heat "
                    + "sources and HVAC/cooling immediately; verify ventilation is running.";
        }
        if (rapidRise && r.isMotion()) {
            return "Heat is rising quickly while motion is present — likely occupancy or "
                    + "equipment load. Verify cooling capacity and airflow for the room.";
        }
        if (rapidRise) {
            return "An unexpected warming trend may indicate a cooling/HVAC fault or a new heat "
                    + "source. Inspect the cooling unit and nearby equipment.";
        }
        if (rapidDrop) {
            return "A sharp drop often means an open door/window or a cooling surge. Confirm the "
                    + "enclosure is sealed and the reading is genuine.";
        }
        return "No anomaly detected. Continue routine monitoring.";
    }

    // ── Confidence ───────────────────────────────────────────────────────────

    /**
     * Confidence grows with (a) how much history we have and (b) how well a line
     * fits it (R²). Bounded to [0.40, 0.97] so we never claim certainty.
     */
    private double confidence(List<Double> series) {
        int n = series.size();
        double dataScore = Math.min(1.0, n / (double) Math.max(2, appProperties.ai().historySize() + 1));
        double fitScore = n >= 3 ? rSquared(series) : 0.5;
        double confidence = 0.40 + 0.30 * dataScore + 0.27 * fitScore;
        return clamp(confidence, 0.40, 0.97);
    }

    private double rSquared(List<Double> series) {
        int n = series.size();
        double meanY = series.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double sumX = 0, sumY = 0, sumXY = 0, sumXX = 0;
        for (int i = 0; i < n; i++) {
            sumX += i;
            sumY += series.get(i);
            sumXY += i * series.get(i);
            sumXX += (double) i * i;
        }
        double denom = n * sumXX - sumX * sumX;
        if (denom == 0) {
            return 0.5;
        }
        double slope = (n * sumXY - sumX * sumY) / denom;
        double intercept = (sumY - slope * sumX) / n;

        double ssTot = 0, ssRes = 0;
        for (int i = 0; i < n; i++) {
            double y = series.get(i);
            double fit = intercept + slope * i;
            ssTot += Math.pow(y - meanY, 2);
            ssRes += Math.pow(y - fit, 2);
        }
        if (ssTot == 0) {
            return 1.0; // perfectly flat series fits a line exactly
        }
        return clamp(1.0 - ssRes / ssTot, 0.0, 1.0);
    }

    // ── Report ───────────────────────────────────────────────────────────────

    private String buildReport(SensorReading r, double current, double predicted,
                               RoomStatus status, String cause, String diagnosis, double confidence) {
        String trend = predicted > current + 0.5 ? "rising"
                : predicted < current - 0.5 ? "falling" : "steady";
        return String.format(Locale.US,
                "Room %s is %s at %.1f°C (humidity %s, motion %s, device %s). "
                        + "Trend is %s; next reading is predicted around %.1f°C. "
                        + "Cause: %s. Recommendation: %s (confidence %.0f%%).",
                r.getRoom().getCode(),
                status.name().toLowerCase(Locale.US),
                current,
                r.getHumidity() == null ? "n/a" : String.format(Locale.US, "%.0f%%", r.getHumidity()),
                r.isMotion() ? "yes" : "no",
                r.getDeviceHealth(),
                trend,
                predicted,
                cause,
                diagnosis,
                confidence * 100);
    }

    // ── Math helpers ─────────────────────────────────────────────────────────

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double round(double v, int decimals) {
        double factor = Math.pow(10, decimals);
        return Math.round(v * factor) / factor;
    }
}
