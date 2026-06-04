package ma.supmti.ids.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.supmti.ids.domain.enums.DeviceHealth;

import java.time.Instant;

/** A single raw sensor sample. The immutable history used as context for the AI. */
@Entity
@Table(name = "sensor_readings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SensorReading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @Column(nullable = false)
    private double temperature;

    private Double humidity;

    @Column(nullable = false)
    private boolean motion;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_health", nullable = false, length = 16)
    private DeviceHealth deviceHealth;

    /** When the detector captured the sample (may differ from server receipt). */
    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (recordedAt == null) {
            recordedAt = createdAt;
        }
        if (deviceHealth == null) {
            deviceHealth = DeviceHealth.OK;
        }
    }
}
