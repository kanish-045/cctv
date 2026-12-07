package cctv_backend.demo.service;

import cctv_backend.demo.entity.Camera;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/** Talks to the Python AI service (python/app.py). */
@Service
public class AIService {

    private final RestTemplate restTemplate = new RestTemplate();
    private final String aiUrl;
    private final String apiKey;

    public AIService(@Value("${app.ai.url}") String aiUrl,
                     @Value("${app.ai.api-key}") String apiKey) {
        this.aiUrl = aiUrl;
        this.apiKey = apiKey;
    }

    private HttpHeaders headers() {
        HttpHeaders h = new HttpHeaders();
        h.set("X-API-Key", apiKey);
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    public void registerCamera(Camera camera, Long ownerId) {
        Map<String, Object> body = Map.of(
                "cameraId", camera.getId(),
                "cameraName", camera.getCameraName(),
                "streamUrl", camera.getStreamUrl(),
                "ownerId", ownerId);
        restTemplate.postForObject(aiUrl + "/register-camera", new HttpEntity<>(body, headers()), String.class);
    }

    public void deleteCamera(Long cameraId) {
        restTemplate.exchange(aiUrl + "/remove-camera/" + cameraId, HttpMethod.DELETE,
                new HttpEntity<>(headers()), String.class);
    }
}
