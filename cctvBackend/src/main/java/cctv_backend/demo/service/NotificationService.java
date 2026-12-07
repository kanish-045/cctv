package cctv_backend.demo.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;

/**
 * Paper section 3.4: when suspicious behaviour is confirmed
 *   - an e-mail with the screenshot is sent through SMTP
 *   - an SMS is sent through the Twilio API
 * Each channel is independent, so if one fails the other still goes out.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss");

    private final ObjectProvider<JavaMailSender> mailSender;
    private final RestTemplate restTemplate = new RestTemplate();

    private final String mailFrom;
    private final String twilioSid;
    private final String twilioToken;
    private final String twilioFrom;
    private final String defaultCountryCode;

    public NotificationService(ObjectProvider<JavaMailSender> mailSender,
                               @Value("${spring.mail.username:}") String mailFrom,
                               @Value("${app.twilio.account-sid:}") String twilioSid,
                               @Value("${app.twilio.auth-token:}") String twilioToken,
                               @Value("${app.twilio.from-number:}") String twilioFrom,
                               @Value("${app.twilio.default-country-code:+91}") String defaultCountryCode) {
        this.mailSender = mailSender;
        this.mailFrom = mailFrom;
        this.twilioSid = twilioSid;
        this.twilioToken = twilioToken;
        this.twilioFrom = twilioFrom;
        this.defaultCountryCode = defaultCountryCode;
    }

    public void notifyIntrusion(String email, String phone, String cameraName,
                                String message, LocalDateTime time, byte[] jpeg) {
        CompletableFuture.runAsync(() -> {
            try {
                sendEmail(email, cameraName, message, time, jpeg);
            } catch (Exception e) {
                log.error("E-mail alert failed: {}", e.getMessage());
            }
            try {
                sendSms(phone, cameraName, time);
            } catch (Exception e) {
                log.error("SMS alert failed: {}", e.getMessage());
            }
        });
    }

    private void sendEmail(String to, String cameraName, String message, LocalDateTime time, byte[] jpeg)
            throws Exception {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null || to == null || to.isBlank()) {
            log.info("SMTP not configured - skipping e-mail alert (see secrets.properties.example)");
            return;
        }
        MimeMessage mime = sender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
        if (!mailFrom.isBlank()) {
            helper.setFrom(mailFrom);
        }
        helper.setTo(to);
        helper.setSubject("INTRUDER ALERT - " + cameraName);
        helper.setText("Suspicious activity by an unauthorised person was detected.\n\n"
                + "Camera : " + cameraName + "\n"
                + "Time   : " + time.format(FMT) + "\n"
                + "Details: " + message + "\n\n"
                + "A screenshot is attached. Open your dashboard for more details.");
        if (jpeg != null && jpeg.length > 0) {
            helper.addAttachment("intruder.jpg", new ByteArrayResource(jpeg), "image/jpeg");
        }
        sender.send(mime);
        log.info("E-mail alert sent to {}", to);
    }

    private void sendSms(String phone, String cameraName, LocalDateTime time) {
        if (twilioSid.isBlank() || twilioToken.isBlank() || twilioFrom.isBlank() || phone == null || phone.isBlank()) {
            log.info("Twilio not configured - skipping SMS alert (see secrets.properties.example)");
            return;
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setBasicAuth(twilioSid, twilioToken);
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", normalizePhone(phone));
        form.add("From", twilioFrom);
        form.add("Body", "INTRUDER ALERT: suspicious unauthorised person on " + cameraName
                + " at " + time.format(DateTimeFormatter.ofPattern("HH:mm:ss")) + ". Check your dashboard.");

        restTemplate.postForEntity("https://api.twilio.com/2010-04-01/Accounts/" + twilioSid + "/Messages.json",
                new HttpEntity<>(form, headers), String.class);
        log.info("SMS alert sent to {}", normalizePhone(phone));
    }

    /** Converts "98765 43210" -> "+919876543210" (country code from app.twilio.default-country-code). */
    String normalizePhone(String raw) {
        String p = raw.replaceAll("[\\s\\-()]", "");
        if (p.startsWith("+")) return p;
        if (p.startsWith("00")) return "+" + p.substring(2);
        if (p.length() == 10) return defaultCountryCode + p;
        return "+" + p;
    }
}
