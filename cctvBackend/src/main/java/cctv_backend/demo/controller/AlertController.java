package cctv_backend.demo.controller;

import cctv_backend.demo.entity.Alert;
import cctv_backend.demo.service.AlertService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService service;

    public AlertController(AlertService service) {
        this.service = service;
    }

    /** AI service only (X-API-Key). Multipart form: cameraId, alertType, severity, message, confidence, image. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Alert receiveAlert(@RequestParam Long cameraId,
                              @RequestParam String alertType,
                              @RequestParam(defaultValue = "critical") String severity,
                              @RequestParam(defaultValue = "") String message,
                              @RequestParam(required = false) Double confidence,
                              @RequestParam(value = "image", required = false) MultipartFile image) {
        return service.saveAlert(cameraId, alertType, severity, message, confidence, image);
    }

    @GetMapping
    public List<Alert> getAlerts(Authentication auth) {
        return service.getAlertsForUser((Long) auth.getPrincipal());
    }

    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable Long id, Authentication auth) {
        byte[] bytes = service.getImage(id, (Long) auth.getPrincipal());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.noStore())
                .body(bytes);
    }
}
