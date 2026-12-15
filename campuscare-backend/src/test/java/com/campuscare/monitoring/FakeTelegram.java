package com.campuscare.monitoring;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * A tiny local stand-in for the Telegram Bot API. It records every request. Queue answers with reply(...);
 * when the queue is empty it answers {"ok":true,"result":{}} like Telegram does for a delivered message.
 */
public class FakeTelegram implements AutoCloseable {

    public record Received(String path, String contentType, String body) {}

    private record Canned(int status, String body, long delayMillis) {}

    private final HttpServer server;
    private final Deque<Canned> queue = new ArrayDeque<>();
    private final List<Received> received = Collections.synchronizedList(new ArrayList<>());

    public FakeTelegram() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(new Received(exchange.getRequestURI().getPath(), exchange.getRequestHeaders().getFirst("Content-Type"), body));
            Canned canned;
            synchronized (queue) {
                canned = queue.pollFirst();
            }
            if (canned == null) canned = new Canned(200, "{\"ok\":true,\"result\":{}}", 0);
            if (canned.delayMillis() > 0) {
                try {
                    Thread.sleep(canned.delayMillis());
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] bytes = canned.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            try {
                exchange.sendResponseHeaders(canned.status(), bytes.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(bytes);
                }
            } catch (IOException ignored) {
                // the client gave up (timeout test)
            }
        });
        server.start();
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public FakeTelegram reply(int status, String body) {
        synchronized (queue) {
            queue.addLast(new Canned(status, body, 0));
        }
        return this;
    }

    public FakeTelegram replyAfter(long delayMillis, int status, String body) {
        synchronized (queue) {
            queue.addLast(new Canned(status, body, delayMillis));
        }
        return this;
    }

    public List<Received> received() {
        synchronized (received) {
            return new ArrayList<>(received);
        }
    }

    public int calls() {
        return received.size();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
