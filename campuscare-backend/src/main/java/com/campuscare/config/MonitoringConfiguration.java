package com.campuscare.config;

import com.campuscare.monitoring.AlertCenter;
import com.campuscare.monitoring.AlertSender;
import com.campuscare.monitoring.HttpHealthProbe;
import com.campuscare.monitoring.LogAlertSender;
import com.campuscare.monitoring.Metrics;
import com.campuscare.monitoring.Monitor;
import com.campuscare.monitoring.PacedSender;
import com.campuscare.monitoring.PoolState;
import com.campuscare.monitoring.TelegramSender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import io.micrometer.core.instrument.MeterRegistry;
import java.sql.Connection;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Wires the monitoring layer: Telegram (or log-only) alert delivery, the alert center and the monitor with the
 * thresholds of the proposal. Everything can be changed with environment variables (see application.yml, docs/MONITORING.md).
 */
@Configuration
@EnableScheduling
public class MonitoringConfiguration {

    private static final Logger log = LoggerFactory.getLogger(MonitoringConfiguration.class);

    @Bean
    Metrics monitoringMetrics(ObjectProvider<MeterRegistry> registries) {
        MeterRegistry registry = registries.getIfAvailable();
        if (registry == null) return Metrics.NONE;
        return (name, tags) -> registry.counter(name, tags).increment();
    }

    /** Telegram when TELEGRAM_ENABLED=true (the application refuses to start if token or chat id are wrong), otherwise log only. */
    @Bean
    AlertSender alertSender(ObjectMapper mapper,
                            @Value("${campuscare.alerts.telegram.enabled:false}") boolean telegram,
                            @Value("${campuscare.alerts.telegram.bot-token:}") String token,
                            @Value("${campuscare.alerts.telegram.chat-id:}") String chatId,
                            @Value("${campuscare.alerts.telegram.api-base-url:https://api.telegram.org}") String apiBaseUrl) {
        if (!telegram) {
            log.info("Alerts are written to the log only (set TELEGRAM_ENABLED=true to send them to Telegram).");
            return new LogAlertSender();
        }
        TelegramSender.Settings settings;
        try {
            settings = new TelegramSender.Settings(apiBaseUrl, token, chatId, Duration.ofSeconds(5));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Telegram alerts are enabled (TELEGRAM_ENABLED=true) but: " + e.getMessage()
                    + " Set TELEGRAM_BOT_TOKEN and TELEGRAM_CHAT_ID, or set TELEGRAM_ENABLED=false.");
        }
        log.info("Alerts are sent to Telegram chat {} (the bot token is not logged).", settings.chatId());
        return new PacedSender(new TelegramSender(settings, mapper), Duration.ofMillis(1100));
    }

    @Bean
    AlertCenter alertCenter(AlertSender sender, Clock clock, Metrics metrics,
                            @Value("${campuscare.alerts.zone:Asia/Baku}") String zone,
                            @Value("${campuscare.alerts.renotify-minutes:30}") int renotifyMinutes) {
        return AlertCenter.queued(sender, clock, Duration.ofMinutes(renotifyMinutes), metrics, ZoneId.of(zone));
    }

    @Bean
    Monitor monitor(AlertCenter center, Clock clock, HttpHealthProbe healthProbe, DataSource dataSource, Metrics metrics,
                    @Value("${campuscare.monitoring.exceptions.threshold:5}") int exceptionThreshold,
                    @Value("${campuscare.monitoring.exceptions.window-seconds:60}") int exceptionWindowSeconds,
                    @Value("${campuscare.monitoring.health.failures:3}") int healthFailures,
                    @Value("${campuscare.monitoring.slow.limit-ms:3000}") double slowLimitMillis,
                    @Value("${campuscare.monitoring.slow.window-seconds:300}") int slowWindowSeconds,
                    @Value("${campuscare.monitoring.slow.min-requests:5}") int slowMinRequests,
                    @Value("${campuscare.monitoring.database.failures:3}") int databaseFailures,
                    @Value("${campuscare.monitoring.database.pool-exhausted-seconds:30}") int poolExhaustedSeconds,
                    @Value("${campuscare.monitoring.ai.max-error-rate:0.10}") double aiMaxErrorRate,
                    @Value("${campuscare.monitoring.ai.window-seconds:600}") int aiWindowSeconds,
                    @Value("${campuscare.monitoring.ai.min-calls:3}") int aiMinCalls,
                    @Value("${campuscare.monitoring.ai.min-failures:2}") int aiMinFailures) {
        Monitor.Settings settings = new Monitor.Settings(
                exceptionThreshold, Duration.ofSeconds(exceptionWindowSeconds),
                healthFailures,
                slowLimitMillis, Duration.ofSeconds(slowWindowSeconds), slowMinRequests,
                databaseFailures, Duration.ofSeconds(poolExhaustedSeconds),
                aiMaxErrorRate, Duration.ofSeconds(aiWindowSeconds), aiMinCalls, aiMinFailures);
        return new Monitor(center, clock, settings, healthProbe, () -> databaseIsReachable(dataSource), poolOf(dataSource), metrics);
    }

    /** A real round trip to the database, with a 2 second limit for the check itself. */
    private static boolean databaseIsReachable(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(2);
        } catch (Exception e) {
            return false;
        }
    }

    /** The connection pool numbers, read from HikariCP (null when the data source is not a Hikari pool). */
    private static Supplier<PoolState> poolOf(DataSource dataSource) {
        HikariDataSource hikari = null;
        try {
            if (dataSource.isWrapperFor(HikariDataSource.class)) hikari = dataSource.unwrap(HikariDataSource.class);
        } catch (Exception e) {
            // not a Hikari pool: the pool rule is simply skipped
        }
        if (hikari == null) return () -> null;
        HikariDataSource pool = hikari;
        return () -> {
            HikariPoolMXBean bean = pool.getHikariPoolMXBean();
            if (bean == null) return null;
            return new PoolState(bean.getActiveConnections(), pool.getMaximumPoolSize(), bean.getIdleConnections(),
                    bean.getThreadsAwaitingConnection());
        };
    }
}
