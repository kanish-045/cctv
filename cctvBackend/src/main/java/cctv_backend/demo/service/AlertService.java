package cctv_backend.demo.service;

import cctv_backend.demo.entity.Alert;
import cctv_backend.demo.entity.Camera;
import cctv_backend.demo.entity.User;
import cctv_backend.demo.repository.AlertRepository;
import cctv_backend.demo.repository.CameraRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AlertService {

    private static final Set<String> SEVERITIES = Set.of("critical", "warning", "info");

    private final AlertRepository alertRepository;
    private final CameraRepository cameraRepository;
    private final NotificationService notificationService;
    private final Path uploadDir;

    public AlertService(AlertRepository alertRepository,
                        CameraRepository cameraRepository,
                        NotificationService notificationService,
                        @Value("${app.upload-dir}") String uploadDir) {
        this.alertRepository = alertRepository;
        this.cameraRepository = cameraRepository;
        this.notificationService = notificationService;
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.uploadDir);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create upload directory " + this.uploadDir, e);
        }
    }

    /** Called by the AI service. Stores the alert + screenshot and (for critical alerts) notifies the owner. */
    public Alert saveAlert(Long cameraId, String alertType, String severity, String message,
                           Double confidence, MultipartFile image) {

        Camera camera = cameraRepository.findById(cameraId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown camera"));

        String sev = severity == null ? "info" : severity.trim().toLowerCase();
        if (!SEVERITIES.contains(sev)) {
            sev = "info";
        }

        Alert alert = new Alert();
        alert.setCamera(camera);
        alert.setAlertType(trim(alertType, 100));
        alert.setSeverity(sev);
        alert.setMessage(trim(message, 500));
        alert.setConfidence(confidence);
        alert.setTimestamp(LocalDateTime.now());

        byte[] bytes = null;
        if (image != null && !image.isEmpty()) {
            try {
                bytes = image.getBytes();
                String fileName = UUID.randomUUID() + ".jpg";
                Files.write(uploadDir.resolve(fileName), bytes);
                alert.setImagePath(fileName);
            } catch (IOException e) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store screenshot");
            }
        }

        Alert saved = alertRepository.save(alert);

        User owner = camera.getUser();
        if ("critical".equals(sev) && owner != null) {
            notificationService.notifyIntrusion(owner.getEmail(), owner.getPhone(), camera.getCameraName(),
                    saved.getMessage(), saved.getTimestamp(), bytes);
        }
        return saved;
    }

    public List<Alert> getAlertsForUser(Long userId) {
        return alertRepository.findByCameraUserIdOrderByTimestampDesc(userId);
    }

    /** Returns the screenshot bytes if the alert belongs to the user. */
    public byte[] getImage(Long alertId, Long userId) {
        Alert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Camera camera = alert.getCamera();
        if (camera == null || camera.getUser() == null || !camera.getUser().getId().equals(userId)
                || alert.getImagePath() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        try {
            return Files.readAllBytes(uploadDir.resolve(alert.getImagePath()).normalize());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    /** Removes all alerts (and screenshots) of a camera that is being deleted. */
    public void deleteForCamera(Long cameraId) {
        List<Alert> alerts = alertRepository.findByCameraId(cameraId);
        for (Alert a : alerts) {
            if (a.getImagePath() != null) {
                try {
                    Files.deleteIfExists(uploadDir.resolve(a.getImagePath()).normalize());
                } catch (IOException ignored) {
                    // not critical
                }
            }
        }
        alertRepository.deleteAll(alerts);
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) : s;
    }
}
