package com.campuscare.monitoring;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs before everything else (also before Spring Security) and does three things for every request:
 * <ul>
 *   <li>gives it a request id (the client's X-Request-Id if it is a safe value, otherwise a new one), puts it in the log
 *       context so that every log line of the request shows it, and returns it in the X-Request-Id response header;</li>
 *   <li>writes one access-log line: method, path, status and duration;</li>
 *   <li>reports the duration to the response-time rule.</li>
 * </ul>
 * The query string, headers and body are never logged (they can hold tokens or personal data).
 * Health checks and other /actuator calls are logged at DEBUG and do not count for the response-time rule.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger("campuscare.access");
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    static final String HEADER = "X-Request-Id";
    static final String MDC_KEY = "requestId";

    private final Monitor monitor;

    public RequestLoggingFilter(Monitor monitor) {
        this.monitor = monitor;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String id = request.getHeader(HEADER);
        if (id == null || !SAFE_ID.matcher(id).matches()) id = UUID.randomUUID().toString().substring(0, 8);
        MDC.put(MDC_KEY, id);
        response.setHeader(HEADER, id);

        long started = System.nanoTime();
        boolean failed = false;
        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException e) {
            failed = true;
            throw e;
        } finally {
            long millis = (System.nanoTime() - started) / 1_000_000;
            int status = failed ? 500 : response.getStatus();
            String path = request.getRequestURI();
            boolean actuator = path.startsWith("/actuator");
            if (!actuator) monitor.onRequest(millis);
            if (actuator) {
                log.debug("{} {} -> {} in {} ms", request.getMethod(), path, status, millis);
            } else if (status >= 500) {
                log.warn("{} {} -> {} in {} ms", request.getMethod(), path, status, millis);
            } else {
                log.info("{} {} -> {} in {} ms", request.getMethod(), path, status, millis);
            }
            MDC.remove(MDC_KEY);
        }
    }
}
