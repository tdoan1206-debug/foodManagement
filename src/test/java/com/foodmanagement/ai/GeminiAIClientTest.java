package com.foodmanagement.ai;

import com.foodmanagement.config.GeminiConfig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static com.foodmanagement.ai.AIClientException.Reason.*;
import static org.junit.jupiter.api.Assertions.*;

class GeminiAIClientTest {
    private static final String FAKE = UUID.randomUUID().toString();
    private static final String INPUT = "Kiểm tra JSON \"thử nghiệm\".\nDòng thứ hai.";
    private static final String VALID = """
            {"status":"completed","steps":[
              {"type":"user_input","content":[{"type":"text","text":"ignore"}]},
              {"type":"thought","summary":[]},
              {"type":"model_output","content":[{"type":"text","text":"{\\"ok\\":true}"}]}]}
            """;
    private final AIClient.Request request = new AIClient.Request(INPUT, JsonParser.parseString("""
            {"type":"object","properties":{"ok":{"type":"boolean"}},"required":["ok"]}
            """).getAsJsonObject());
    private final AtomicInteger calls = new AtomicInteger();
    private final CountDownLatch started = new CountDownLatch(1);
    private final CountDownLatch release = new CountDownLatch(1);
    private volatile HttpHandler handler = exchange -> reply(exchange, 200, VALID);
    private volatile Captured captured;
    private HttpServer server;
    private GeminiAIClient client;

    private record Captured(String method, URI uri, boolean authenticated, String revision,
                            String contentType, String body) { }

    @BeforeEach
    void startLoopbackServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                calls.incrementAndGet();
                var headers = exchange.getRequestHeaders();
                captured = new Captured(exchange.getRequestMethod(), exchange.getRequestURI(),
                        FAKE.equals(headers.getFirst("x-goog-api-key")), headers.getFirst("Api-Revision"),
                        headers.getFirst("Content-Type"),
                        new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                handler.handle(exchange);
            }
        });
        server.start();
        client = localClient(FAKE, Duration.ofSeconds(5));
    }

    private GeminiAIClient localClient(String key, Duration timeout) {
        return new GeminiAIClient(new GeminiConfig(key, "gemini-3.6-flash", Duration.ofSeconds(2), timeout),
                server.getAddress().getPort());
    }

    @AfterEach
    void stopServer() {
        release.countDown();
        if (client != null) client.close();
        if (server != null) server.stop(0);
    }

    @Test
    void sendsStatelessStructuredPostAndReturnsOnlyModelJson() throws Exception {
        assertEquals(0, calls.get());
        var result = client.generate(request).get(6, TimeUnit.SECONDS);
        assertTrue(result.output().get("ok").getAsBoolean());
        assertEquals(1, calls.get());
        assertEquals("POST", captured.method());
        assertEquals("/v1beta/interactions", captured.uri().toString());
        assertEquals("application/json", captured.contentType());
        assertEquals("2026-05-20", captured.revision());
        assertTrue(captured.authenticated());
        assertFalse(captured.body().contains(FAKE));
        var json = JsonParser.parseString(captured.body()).getAsJsonObject();
        assertEquals(Set.of("input", "model", "store", "generation_config", "response_format"), json.keySet());
        assertEquals(INPUT, json.get("input").getAsString());
        assertEquals("gemini-3.6-flash", json.get("model").getAsString());
        assertFalse(json.get("store").getAsBoolean());
        assertEquals(2048, json.getAsJsonObject("generation_config").get("max_output_tokens").getAsInt());
        assertEquals("low", json.getAsJsonObject("generation_config").get("thinking_level").getAsString());
        JsonObject format = json.getAsJsonObject("response_format");
        assertEquals("text", format.get("type").getAsString());
        assertEquals("application/json", format.get("mime_type").getAsString());
        assertEquals(request.schema(), format.get("schema"));
    }

    @Test
    void generatedRequestUsesTheConfiguredModelAndSeparateSystemInstruction() throws Exception {
        var configured = new GeminiAIClient(new GeminiConfig(FAKE, GeminiConfig.DEFAULT_MODEL,
                Duration.ofSeconds(2), Duration.ofSeconds(5)), server.getAddress().getPort());
        try (configured) {
            configured.generate(new AIClient.Request("{\"user_message\":\"Gợi ý\"}", request.schema(),
                    "Chỉ trả lời dựa trên menu đã xác thực.")).get(6, TimeUnit.SECONDS);
            var json = JsonParser.parseString(captured.body()).getAsJsonObject();
            assertEquals("gemini-3.1-flash-lite", json.get("model").getAsString());
            assertEquals("Chỉ trả lời dựa trên menu đã xác thực.", json.get("system_instruction").getAsString());
            assertEquals("{\"user_message\":\"Gợi ý\"}", json.get("input").getAsString());
        }
    }

    @Test
    void badConfigurationAndRequestsNeverReachTransport() throws Exception {
        try (var missing = localClient(null, Duration.ofSeconds(1));
             var invalid = localClient(FAKE, Duration.ZERO)) {
            failure(missing.generate(request), MISSING_API_KEY);
            failure(invalid.generate(request), INVALID_CONFIG);
        }
        failure(client.generate(null), INVALID_REQUEST);
        failure(client.generate(new AIClient.Request("", request.schema())), INVALID_REQUEST);
        failure(client.generate(new AIClient.Request(INPUT, null)), INVALID_REQUEST);
        failure(client.generate(new AIClient.Request(INPUT, new JsonObject())), INVALID_REQUEST);
        assertEquals(0, calls.get());
    }

    @ParameterizedTest
    @CsvSource({"400,INVALID_REQUEST", "401,AUTHENTICATION", "403,AUTHENTICATION", "404,NOT_FOUND",
            "408,TIMEOUT", "429,RATE_LIMITED", "500,SERVICE_UNAVAILABLE", "503,SERVICE_UNAVAILABLE",
            "504,SERVICE_UNAVAILABLE", "204,EMPTY_RESPONSE", "307,HTTP_ERROR"})
    void classifiesHttpErrorsWithoutRetriesOrRedirects(int status, AIClientException.Reason reason) throws Exception {
        handler = exchange -> {
            exchange.getResponseHeaders().set("Location", "/unexpected");
            exchange.getResponseHeaders().set("Retry-After", "12");
            reply(exchange, status, "Private diagnostic " + FAKE);
        };
        AIClientException error = failure(client.generate(request), reason);
        assertEquals(Duration.ofSeconds(12), error.retryAfter().orElseThrow());
        assertEquals(1, calls.get());
    }

    @Test
    void acceptsHttpDateAndIgnoresMalformedRetryAfter() throws Exception {
        String date = ZonedDateTime.now(ZoneOffset.UTC).plusMinutes(2).format(DateTimeFormatter.RFC_1123_DATE_TIME);
        handler = exchange -> {
            exchange.getResponseHeaders().set("Retry-After", calls.get() == 1 ? date : "invalid");
            reply(exchange, 429, "limited");
        };
        long delay = failure(client.generate(request), RATE_LIMITED).retryAfter().orElseThrow().toSeconds();
        assertTrue(delay > 100 && delay <= 120);
        assertTrue(failure(client.generate(request), RATE_LIMITED).retryAfter().isEmpty());
        assertEquals(2, calls.get());
    }

    @Test
    void noSecretOrRawDiagnosticInLogsExceptionsOrStringRepresentations() throws Exception {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        var log = new ByteArrayOutputStream();
        try (var capture = new PrintStream(log, true, StandardCharsets.UTF_8)) {
            System.setOut(capture);
            System.setErr(capture);
            handler = exchange -> reply(exchange, 403, "x-goog-api-key: " + FAKE + INPUT);
            var error = failure(client.generate(request), AUTHENTICATION);
            error.printStackTrace(capture);
            handler = exchange -> reply(exchange, 200, FAKE + INPUT);
            failure(client.generate(request), INVALID_RESPONSE).printStackTrace(capture);
            var data = new JsonObject();
            data.addProperty("private", FAKE);
            capture.println(new AIClient.Request(FAKE, data));
            capture.println(new AIClient.Response(data));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        String messages = log.toString(StandardCharsets.UTF_8);
        assertFalse(messages.contains(FAKE));
        assertFalse(messages.contains(INPUT));
        assertFalse(messages.contains("x-goog-api-key"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-json", "null", "{}", "[]", "{\"status\":\"completed\",\"steps\":{}}",
            "{\"status\":\"completed\",\"steps\":[{\"type\":\"function_call\"}]}",
            "{\"status\":\"completed\",\"steps\":[{\"type\":\"model_output\",\"content\":false}]}"})
    void rejectsMalformedOrUnexpectedEnvelope(String body) throws Exception {
        handler = exchange -> reply(exchange, 200, body);
        failure(client.generate(request), INVALID_RESPONSE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "[]", "{bad}", "{'ok':true}", "{}{}", "true"})
    void rejectsInvalidStructuredText(String text) throws Exception {
        handler = exchange -> reply(exchange, 200, VALID.replace("{\\\"ok\\\":true}", text));
        failure(client.generate(request), INVALID_RESPONSE);
    }

    @Test
    void distinguishesEmptyBlockedIncompleteAndCancelledResponses() throws Exception {
        handler = exchange -> reply(exchange, 200, "  ");
        failure(client.generate(request), EMPTY_RESPONSE);
        for (String body : new String[]{"{\"status\":\"blocked\"}", "{\"status\":\"failed\"}",
                "{\"status\":\"completed\",\"steps\":[]}", VALID.replace("completed", "incomplete"),
                VALID.replace("{\\\"ok\\\":true}", " ")}) {
            handler = exchange -> reply(exchange, 200, body);
            failure(client.generate(request), NO_CONTENT);
        }
        handler = exchange -> reply(exchange, 200, "{\"status\":\"cancelled\"}");
        failure(client.generate(request), CANCELLED);
    }

    @Test
    void acceptsExactly64KiB() throws Exception {
        String boundary = VALID + " ".repeat(65536 - VALID.getBytes(StandardCharsets.UTF_8).length);
        handler = exchange -> reply(exchange, 200, boundary);
        assertTrue(client.generate(request).get(6, TimeUnit.SECONDS).output().has("ok"));
    }

    @Test
    void rejectsOversizedDeclaredLengthBeforeWaitingForBytes() throws Exception {
        handler = exchange -> {
            exchange.sendResponseHeaders(200, 65537);
            holdConnection();
        };
        failure(client.generate(request), RESPONSE_TOO_LARGE);
        assertEquals(1, calls.get());
    }

    @Test
    void rejectsMalformedUtf8EvenWhenItOccursInAnIgnoredField() throws Exception {
        byte[] body = VALID.getBytes(StandardCharsets.UTF_8);
        body[VALID.indexOf("ignore")] = (byte) 0xff;
        handler = exchange -> {
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        };
        failure(client.generate(request), INVALID_RESPONSE);
    }

    @Test
    void stopsDuringOversizedChunkedBodyWithoutWaitingForEndOfStream() throws Exception {
        handler = exchange -> {
            exchange.sendResponseHeaders(200, 0);
            var out = exchange.getResponseBody();
            out.write(new byte[65536]);
            out.flush();
            out.write(1);
            out.flush();
            holdConnection();
        };
        failure(client.generate(request), RESPONSE_TOO_LARGE);
        assertEquals(1, calls.get());
    }

    @Test
    void boundsTimeWaitingForBodyAfterHeaders() throws Exception {
        handler = exchange -> {
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().write('{');
            exchange.getResponseBody().flush();
            holdConnection();
        };
        try (var shortTimeout = localClient(FAKE, Duration.ofSeconds(1))) {
            var future = shortTimeout.generate(request);
            assertTrue(started.await(3, TimeUnit.SECONDS));
            failure(future, TIMEOUT);
        }
        assertEquals(1, calls.get());
    }

    @Test
    void callerCanCancelInFlightRequest() throws Exception {
        handler = exchange -> holdConnection();
        var future = client.generate(request);
        assertTrue(started.await(3, TimeUnit.SECONDS));
        assertTrue(future.cancel(true));
        assertThrows(CancellationException.class, future::join);
        assertEquals(1, calls.get());
    }

    @Test
    void classifiesLostConnection() throws Exception {
        handler = HttpExchange::close;
        failure(client.generate(request), NETWORK);
        assertEquals(1, calls.get());
    }

    private void holdConnection() {
        started.countDown();
        try {
            release.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static void reply(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, status == 204 ? -1 : bytes.length);
        if (status != 204) exchange.getResponseBody().write(bytes);
    }

    private static AIClientException failure(CompletableFuture<AIClient.Response> future,
                                             AIClientException.Reason expected) {
        var thrown = assertThrows(ExecutionException.class, () -> future.get(6, TimeUnit.SECONDS));
        var error = assertInstanceOf(AIClientException.class, thrown.getCause());
        assertEquals(expected, error.reason());
        assertNull(error.getCause());
        assertFalse(error.toString().contains(FAKE));
        return error;
    }
}
