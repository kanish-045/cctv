package cctv_backend.demo.service;

import cctv_backend.demo.dto.CameraRequest;
import cctv_backend.demo.entity.Camera;
import cctv_backend.demo.entity.User;
import cctv_backend.demo.repository.CameraRepository;
import cctv_backend.demo.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CameraService {

    private static final Logger log = LoggerFactory.getLogger(CameraService.class);
    private static final Pattern MESSAGE = Pattern.compile("\"message\"\\s*:\\s*\"([^\"]*)\"");

    private final CameraRepository repository;
    private final UserRepository userRepository;
    private final AIService aiService;
    private final AlertService alertService;

    public CameraService(CameraRepository repository,
                         UserRepository userRepository,
                         AIService aiService,
                         AlertService alertService) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.aiService = aiService;
        this.alertService = alertService;
    }

    public Camera addCamera(CameraRequest req, Long userId) {
        if (req == null || req.cameraName() == null || req.cameraName().isBlank()
                || req.streamUrl() == null || req.streamUrl().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Camera name and stream URL are required.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        Camera camera = new Camera();
        camera.setCameraName(req.cameraName().trim());
        camera.setStreamUrl(req.streamUrl().trim());
        camera.setStatus("CONNECTING");
        camera.setUser(user);
        Camera saved = repository.save(camera);

        try {
            aiService.registerCamera(saved, userId);
        } catch (HttpClientErrorException e) {                 // AI service rejected the stream URL
            repository.delete(saved);
            Matcher m = MESSAGE.matcher(e.getResponseBodyAsString());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    m.find() ? m.group(1) : "The AI service rejected this stream.");
        } catch (Exception e) {                                // AI service is down -> keep camera, mark offline
            log.warn("AI service unreachable while registering camera {}: {}", saved.getId(), e.getMessage());
            saved.setStatus("OFFLINE");
            saved = repository.save(saved);
        }
        return saved;
    }

    @Transactional
    public void deleteCamera(Long id, Long userId) {
        Camera camera = repository.findById(id)
                .filter(c -> c.getUser() != null && c.getUser().getId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Camera not found"));

        alertService.deleteForCamera(id);
        repository.delete(camera);

        try {
            aiService.deleteCamera(id);
        } catch (Exception e) {
            log.warn("AI service delete failed for camera {}: {}", id, e.getMessage());
        }
    }

    /** Heartbeat sent by the AI service every ~10 seconds while the stream is being read. */
    public void updateHeartbeat(Long cameraId, String status) {
        repository.findById(cameraId).ifPresent(camera -> {
            camera.setStatus(status == null ? "ONLINE" : status.trim().toUpperCase());
            camera.setLastHeartbeat(LocalDateTime.now());
            repository.save(camera);
        });
    }

    /** If no heartbeat arrives for 40 s (AI service crashed, camera unplugged...) mark the camera offline. */
    @Scheduled(fixedDelay = 15000)
    public void markStaleCamerasOffline() {
        LocalDateTime limit = LocalDateTime.now().minusSeconds(40);
        for (Camera c : repository.findAll()) {
            if ("ONLINE".equalsIgnoreCase(c.getStatus())
                    && c.getLastHeartbeat() != null && c.getLastHeartbeat().isBefore(limit)) {
                c.setStatus("OFFLINE");
                repository.save(c);
            }
        }
    }

    public List<Camera> getCamerasForUser(Long userId) {
        return repository.findByUserId(userId);
    }

    /** Used by the AI service at start-up to restore its camera workers. */
    public List<Map<String, Object>> getAllForAiService() {
        return repository.findAll().stream()
                .filter(c -> c.getUser() != null)
                .map(c -> Map.<String, Object>of(
                        "cameraId", c.getId(),
                        "cameraName", c.getCameraName(),
                        "streamUrl", c.getStreamUrl(),
                        "ownerId", c.getUser().getId()))
                .toList();
    }
}
