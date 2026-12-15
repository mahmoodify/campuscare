package com.campuscare.monitoring;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import org.springframework.boot.web.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

/**
 * The "health check endpoint" of the proposal: calls GET /actuator/health on the application's own port,
 * so the whole path (web server, security, database check) is tested, like a load balancer would.
 * UP and DEGRADED (for example: AI service down) answer 200 and count as healthy; DOWN answers 503 and counts as a failure.
 * Until the web server has started (and in tests without a real server) it reports healthy.
 */
@Component
public class HttpHealthProbe implements BooleanSupplier, ApplicationListener<WebServerInitializedEvent> {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private volatile int port = -1;

    @Override
    public void onApplicationEvent(WebServerInitializedEvent event) {
        this.port = event.getWebServer().getPort();
    }

    @Override
    public boolean getAsBoolean() {
        int current = port;
        if (current < 0) return true;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + current + "/actuator/health"))
                    .timeout(Duration.ofSeconds(3)).GET().build();
            return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            return false;
        }
    }
}
