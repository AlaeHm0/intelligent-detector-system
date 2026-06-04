package ma.supmti.ids.service.ai;

import ma.supmti.ids.config.AppProperties;
import ma.supmti.ids.domain.entity.Room;
import ma.supmti.ids.domain.entity.SensorReading;
import ma.supmti.ids.domain.enums.DeviceHealth;
import ma.supmti.ids.domain.enums.RoomStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Pure unit tests for the offline prediction/diagnosis math (no Spring context). */
class LocalStatisticalEngineTest {

    private final AppProperties props = new AppProperties(
            new AppProperties.Ai("local", 5, new AppProperties.Ai.OpenAi("", "gpt", "url", 20)),
            new AppProperties.Thresholds(50.0, 65.0, 8.0),
            new AppProperties.Messaging("ex", "q", "rk"));

    private final LocalStatisticalEngine engine = new LocalStatisticalEngine(props);

    private final Room room = Room.builder().id(1L).code("Room_A").name("Server Room A").build();

    private SensorReading reading(double temp, boolean motion, DeviceHealth health) {
        return SensorReading.builder()
                .id(99L).room(room).temperature(temp).humidity(50.0)
                .motion(motion).deviceHealth(health).recordedAt(Instant.now()).build();
    }

    private List<SensorReading> history(double... temps) {
        // newest-first, as the repository returns
        List<SensorReading> list = new ArrayList<>();
        for (double t : temps) {
            list.add(reading(t, false, DeviceHealth.OK));
        }
        return list;
    }

    @Test
    void predictsUpwardForRisingTrend() {
        SensorReading current = reading(40, false, DeviceHealth.OK);
        // history newest-first: 38, 36, 34, 32 -> chronological 32,34,36,38,40 (rising)
        AiResult r = engine.analyze(current, history(38, 36, 34, 32));
        assertThat(r.predictedTemp()).isGreaterThan(40.0);
        assertThat(r.confidence()).isBetween(0.40, 0.97);
    }

    @Test
    void flagsDangerAtCriticalTemperature() {
        AiResult r = engine.analyze(reading(70, false, DeviceHealth.OK), history(60, 55));
        assertThat(r.status()).isEqualTo(RoomStatus.DANGER);
    }

    @Test
    void detectsRapidRiseWithMotion() {
        // previous 30 -> current 42 is a +12 jump (>= rapidRiseDelta 8) with motion
        AiResult r = engine.analyze(reading(42, true, DeviceHealth.OK), history(30, 29, 28));
        assertThat(r.status()).isIn(RoomStatus.WARNING, RoomStatus.DANGER);
        assertThat(r.cause().toLowerCase()).contains("rapid").contains("motion");
    }

    @Test
    void deviceFaultRaisesAtLeastWarning() {
        AiResult r = engine.analyze(reading(24, false, DeviceHealth.FAULT), history(24, 23, 24));
        assertThat(r.status()).isNotEqualTo(RoomStatus.NORMAL);
        assertThat(r.cause().toLowerCase()).contains("fault");
    }

    @Test
    void stableConditionsAreNormal() {
        AiResult r = engine.analyze(reading(24, false, DeviceHealth.OK), history(24, 23, 24, 23));
        assertThat(r.status()).isEqualTo(RoomStatus.NORMAL);
        assertThat(r.report()).isNotBlank();
    }

    @Test
    void absoluteHighTempReportsMeaningfulCause() {
        // No history (no delta) but critically hot -> cause must reflect the heat, not "stable".
        AiResult r = engine.analyze(reading(72, false, DeviceHealth.OK), List.of());
        assertThat(r.status()).isEqualTo(RoomStatus.DANGER);
        assertThat(r.cause().toLowerCase()).contains("critically high");
    }

    @Test
    void handlesEmptyHistoryGracefully() {
        AiResult r = engine.analyze(reading(25, false, DeviceHealth.OK), List.of());
        assertThat(r.predictedTemp()).isEqualTo(25.0); // no trend -> current value
        assertThat(r.status()).isEqualTo(RoomStatus.NORMAL);
    }
}
