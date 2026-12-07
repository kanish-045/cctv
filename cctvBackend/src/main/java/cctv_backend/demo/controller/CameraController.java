package cctv_backend.demo.controller;

import cctv_backend.demo.dto.CameraRequest;
import cctv_backend.demo.dto.HeartbeatRequest;
import cctv_backend.demo.entity.Camera;
import cctv_backend.demo.service.CameraService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cameras")
public class CameraController {

    private final CameraService service;

    public CameraController(CameraService service) {
        this.service = service;
    }

    @GetMapping
    public List<Camera> getAll(Authentication auth) {
        return service.getCamerasForUser((Long) auth.getPrincipal());
    }

    @PostMapping
    public Camera addCamera(@RequestBody CameraRequest request, Authentication auth) {
        return service.addCamera(request, (Long) auth.getPrincipal());
    }

    @DeleteMapping("/{id}")
    public Map<String, String> deleteCamera(@PathVariable Long id, Authentication auth) {
        service.deleteCamera(id, (Long) auth.getPrincipal());
        return Map.of("message", "Camera deleted successfully");
    }

    /** AI service only (X-API-Key). */
    @PostMapping("/heartbeat")
    public Map<String, String> heartbeat(@RequestBody HeartbeatRequest request) {
        service.updateHeartbeat(request.getCameraId(), request.getStatus());
        return Map.of("status", "received");
    }

    /** AI service only (X-API-Key). */
    @GetMapping("/internal")
    public List<Map<String, Object>> internal() {
        return service.getAllForAiService();
    }
}
