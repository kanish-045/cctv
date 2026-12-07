package cctv_backend.demo;

import cctv_backend.demo.entity.Camera;
import cctv_backend.demo.service.AIService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.mail.username=test@example.com",
        "spring.mail.password=test"
})
class CameraDisconnectTest {

    @TempDir
    static Path tempUploadDir;

    @DynamicPropertySource
    static void overrideUploadDir(DynamicPropertyRegistry registry) {
        registry.add("app.upload-dir", () -> tempUploadDir.toAbsolutePath().toString());
    }

    @TestConfiguration
    static class FakeAiConfig {
        @Bean
        @Primary
        AIService fakeAiService() {
            return new AIService("http://localhost:5000", "dev-ai-key-change-me") {
                @Override
                public void registerCamera(Camera camera, Long ownerId) {}
                @Override
                public void deleteCamera(Long cameraId) {}
            };
        }
    }

    @Autowired
    WebApplicationContext wac;

    @Test
    void testLoginAddAndDisconnectCamera() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        MvcResult reg = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"User\",\"email\":\"u@example.com\",\"phone\":\"1234567890\",\"password\":\"secret123\"}"))
                .andReturn();
        assertEquals(200, reg.getResponse().getStatus());

        MvcResult login = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"u@example.com\",\"password\":\"secret123\"}"))
                .andReturn();
        assertEquals(200, login.getResponse().getStatus());
        String token = login.getResponse().getContentAsString().split("\"token\":\"")[1].split("\"")[0];

        MvcResult add1 = mvc.perform(post("/api/cameras")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cameraName\":\"Cam1\",\"streamUrl\":\"0\"}"))
                .andReturn();
        assertEquals(200, add1.getResponse().getStatus());
        String camId1 = add1.getResponse().getContentAsString().split("\"id\":")[1].split("[,}]")[0];

        MvcResult add2 = mvc.perform(post("/api/cameras")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cameraName\":\"Cam2\",\"streamUrl\":\"1\"}"))
                .andReturn();
        assertEquals(200, add2.getResponse().getStatus());
        String camId2 = add2.getResponse().getContentAsString().split("\"id\":")[1].split("[,}]")[0];

        MockMultipartFile img = new MockMultipartFile("image", "snap.jpg", "image/jpeg", new byte[]{1, 2, 3});
        MvcResult alert = mvc.perform(multipart("/api/alerts")
                        .file(img)
                        .param("cameraId", camId1)
                        .param("alertType", "Intruder")
                        .param("severity", "warning")
                        .param("message", "test")
                        .header("X-API-Key", "dev-ai-key-change-me"))
                .andReturn();
        assertEquals(200, alert.getResponse().getStatus());

        MvcResult listAlertsBefore = mvc.perform(get("/api/alerts")
                        .header("Authorization", "Bearer " + token))
                .andReturn();
        assertEquals(200, listAlertsBefore.getResponse().getStatus());
        assertTrue(listAlertsBefore.getResponse().getContentAsString().contains("Intruder"));

        MvcResult del1 = mvc.perform(delete("/api/cameras/" + camId1)
                        .header("Authorization", "Bearer " + token))
                .andReturn();
        assertEquals(200, del1.getResponse().getStatus());

        MvcResult del2 = mvc.perform(delete("/api/cameras/" + camId2)
                        .header("Authorization", "Bearer " + token))
                .andReturn();
        assertEquals(200, del2.getResponse().getStatus());

        MvcResult listCamsAfter = mvc.perform(get("/api/cameras")
                        .header("Authorization", "Bearer " + token))
                .andReturn();
        assertEquals(200, listCamsAfter.getResponse().getStatus());
        assertEquals("[]", listCamsAfter.getResponse().getContentAsString());

        MvcResult listAlertsAfter = mvc.perform(get("/api/alerts")
                        .header("Authorization", "Bearer " + token))
                .andReturn();
        assertEquals(200, listAlertsAfter.getResponse().getStatus());
        assertEquals("[]", listAlertsAfter.getResponse().getContentAsString());

        MvcResult delMissing = mvc.perform(delete("/api/cameras/999999")
                        .header("Authorization", "Bearer " + token))
                .andReturn();
        assertEquals(404, delMissing.getResponse().getStatus());

        MvcResult delUnauth = mvc.perform(delete("/api/cameras/1"))
                .andReturn();
        assertEquals(401, delUnauth.getResponse().getStatus());

        MvcResult directErrorUnauth = mvc.perform(get("/error"))
                .andReturn();
        assertEquals(401, directErrorUnauth.getResponse().getStatus());
    }
}
