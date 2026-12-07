package cctv_backend.demo.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "alerts")
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String alertType;

    private String severity;

    @Column(length = 500)
    private String message;

    private LocalDateTime timestamp;

    /** File name of the screenshot inside the upload directory (never exposed directly). */
    @JsonIgnore
    private String imagePath;

    /** LRCN probability of "suspicious" behaviour (0..1). */
    private Double confidence;

    @ManyToOne
    @JoinColumn(name = "camera_id")
    @JsonIgnore
    private Camera camera;

    public Alert() {
    }

    public Long getId() {
        return id;
    }

    public String getAlertType() {
        return alertType;
    }

    public void setAlertType(String alertType) {
        this.alertType = alertType;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public Double getConfidence() {
        return confidence;
    }

    public void setConfidence(Double confidence) {
        this.confidence = confidence;
    }

    public Camera getCamera() {
        return camera;
    }

    public void setCamera(Camera camera) {
        this.camera = camera;
    }

    // ---- extra JSON fields for the dashboard ----

    public Long getCameraId() {
        return camera != null ? camera.getId() : null;
    }

    public String getCameraName() {
        return camera != null ? camera.getCameraName() : null;
    }

    public boolean isHasImage() {
        return imagePath != null;
    }
}
