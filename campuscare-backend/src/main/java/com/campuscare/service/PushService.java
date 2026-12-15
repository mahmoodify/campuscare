package com.campuscare.service;

import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * FR-07: sends a push message to a phone through the Expo push service.
 * Off by default (campuscare.push.enabled=false). A failure is only logged, it never breaks the request.
 */
@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);

    private final boolean enabled;
    private final String url;
    private final RestClient client;

    public PushService(@Value("${campuscare.push.enabled:false}") boolean enabled,
                       @Value("${campuscare.push.url:https://exp.host/--/api/v2/push/send}") String url) {
        this.enabled = enabled;
        this.url = url;
        this.client = RestClient.create();
    }

    @Async
    public void send(String pushToken, String title, String body, String reportId) {
        if (!enabled || pushToken == null || pushToken.isBlank()) return;
        try {
            Map<String, Object> data = new HashMap<>();
            if (reportId != null) data.put("reportId", reportId);
            Map<String, Object> message = new HashMap<>();
            message.put("to", pushToken);
            message.put("title", title);
            message.put("body", body);
            message.put("sound", "default");
            message.put("data", data);
            client.post().uri(url).contentType(MediaType.APPLICATION_JSON).body(message).retrieve().toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Push notification could not be sent: {}", e.getMessage());
        }
    }
}
