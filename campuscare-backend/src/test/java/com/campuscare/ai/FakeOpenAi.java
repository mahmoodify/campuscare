package com.campuscare.ai;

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
 * A tiny local stand-in for the OpenAI API, used by the tests so that no real key, network or money is needed.
 * Queue the answers you want with reply(...); when the queue is empty the server answers 500.
 */
public class FakeOpenAi implements AutoCloseable {

    public record Received(String path, String authorization, String body) {}

    private record Canned(int status, String body, long delayMillis) {}

    private final HttpServer server;
    private final Deque<Canned> queue = new ArrayDeque<>();
    private final List<Received> received = Collections.synchronizedList(new ArrayList<>());

    public FakeOpenAi() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(new Received(exchange.getRequestURI().getPath(), exchange.getRequestHeaders().getFirst("Authorization"), body));
            Canned canned;
            synchronized (queue) {
                canned = queue.pollFirst();
            }
            if (canned == null) canned = new Canned(500, "{\"error\":{\"message\":\"nothing queued\"}}", 0);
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
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    /** Queues a successful chat completion whose message content is the given JSON text. */
    public FakeOpenAi replyContent(String contentJson) {
        return reply(200, completion(contentJson, "stop", null));
    }

    public FakeOpenAi reply(int status, String body) {
        synchronized (queue) {
            queue.addLast(new Canned(status, body, 0));
        }
        return this;
    }

    public FakeOpenAi replyAfter(long delayMillis, String contentJson) {
        synchronized (queue) {
            queue.addLast(new Canned(200, completion(contentJson, "stop", null), delayMillis));
        }
        return this;
    }

    public static String completion(String content, String finishReason, String refusal) {
        String c = content == null ? "null" : "\"" + content.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        String r = refusal == null ? "null" : "\"" + refusal + "\"";
        return "{\"id\":\"chatcmpl-test\",\"object\":\"chat.completion\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\","
                + "\"content\":" + c + ",\"refusal\":" + r + "},\"finish_reason\":\"" + finishReason + "\"}]}";
    }

    public List<Received> received() {
        synchronized (received) {
            return new ArrayList<>(received);
        }
    }

    /** Forgets queued answers and received requests (call it before each test). */
    public void reset() {
        synchronized (queue) {
            queue.clear();
        }
        received.clear();
    }

    public int calls() {
        return received.size();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
