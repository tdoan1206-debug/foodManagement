package com.foodmanagement.ai;

import com.foodmanagement.config.GeminiConfig;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static com.foodmanagement.ai.AIClientException.Reason.*;

/** Stateless, single-attempt Gemini client. Reuse one client across requests. */
public final class GeminiAIClient implements AIClient, AutoCloseable {
    private static final URI ENDPOINT = URI.create("https://generativelanguage.googleapis.com/v1beta/interactions");
    private final GeminiConfig config;
    private final URI endpoint;
    private final HttpClient http;

    public GeminiAIClient(GeminiConfig config) {
        this(config, ENDPOINT);
    }

    /** Local test server only. Neither configuration nor prompt can choose a host. */
    GeminiAIClient(GeminiConfig config, int testPort) {
        this(config, URI.create("http://127.0.0.1:" + testPort + ENDPOINT.getPath()));
    }

    private GeminiAIClient(GeminiConfig config, URI endpoint) {
        this.config = Objects.requireNonNull(config);
        this.endpoint = endpoint;
        this.http = config.status() == GeminiConfig.Status.READY
                ? HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                        .connectTimeout(config.connectTimeout()).build()
                : null;
    }

    @Override
    public CompletableFuture<Response> generate(Request request) {
        if (http == null) {
            return CompletableFuture.failedFuture(new AIClientException(
                    config.status() == GeminiConfig.Status.MISSING_API_KEY ? MISSING_API_KEY : INVALID_CONFIG));
        }
        CompletableFuture<Response> result = new CompletableFuture<>();
        Thread worker = Thread.startVirtualThread(() -> {
            try {
                result.complete(execute(request));
            } catch (AIClientException failure) {
                result.completeExceptionally(failure);
            } catch (RuntimeException failure) {
                // JDK transport errors may include headers. Never propagate raw diagnostics.
                result.completeExceptionally(new AIClientException(NETWORK));
            }
        });
        result.whenComplete((response, failure) -> {
            if (result.isCancelled()) worker.interrupt();
        });
        return result;
    }

    @Override
    public Optional<AIClientException.Reason> configurationFailure() {
        return switch (config.status()) {
            case READY -> Optional.empty();
            case MISSING_API_KEY -> Optional.of(MISSING_API_KEY);
            case INVALID -> Optional.of(INVALID_CONFIG);
        };
    }

    private Response execute(Request request) throws AIClientException {
        String body = GeminiPayload.encode(config.model(), request);
        HttpRequest post = HttpRequest.newBuilder(endpoint)
                .timeout(config.requestTimeout())
                .header("Content-Type", "application/json")
                .header("Api-Revision", "2026-05-20")
                .header("x-goog-api-key", config.apiKey())
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        if (Thread.currentThread().isInterrupted()) throw new AIClientException(CANCELLED);
        var exchange = http.sendAsync(post, GeminiAIClient::subscriber);
        try {
            // Bound the entire exchange, including a body that stalls after its headers.
            var response = exchange.get(config.requestTimeout().toNanos(), TimeUnit.NANOSECONDS);
            return GeminiPayload.decode(response.body());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AIClientException(CANCELLED);
        } catch (CancellationException cancelled) {
            throw new AIClientException(CANCELLED);
        } catch (TimeoutException timeout) {
            throw new AIClientException(TIMEOUT);
        } catch (ExecutionException failure) {
            if (failure.getCause() instanceof AIClientException known) throw known;
            if (failure.getCause() instanceof HttpTimeoutException) throw new AIClientException(TIMEOUT);
            throw new AIClientException(NETWORK);
        } finally {
            if (!exchange.isDone()) exchange.cancel(true);
        }
    }

    private static HttpResponse.BodySubscriber<byte[]> subscriber(HttpResponse.ResponseInfo info) {
        AIClientException.Reason reason = switch (info.statusCode()) {
            case 200 -> null;
            case 204 -> EMPTY_RESPONSE;
            case 400 -> INVALID_REQUEST;
            case 401, 403 -> AUTHENTICATION;
            case 404 -> NOT_FOUND;
            case 408 -> TIMEOUT;
            case 429 -> RATE_LIMITED;
            default -> info.statusCode() / 100 == 5 ? SERVICE_UNAVAILABLE : HTTP_ERROR;
        };
        if (reason == null && info.headers().firstValueAsLong("Content-Length").orElse(0)
                > LimitedBodySubscriber.MAX_BYTES) {
            reason = RESPONSE_TOO_LARGE;
        }
        if (reason != null) {
            Duration retry = info.headers().firstValue("Retry-After").map(GeminiAIClient::retryAfter).orElse(null);
            return new LimitedBodySubscriber(new AIClientException(reason, retry));
        }
        return new LimitedBodySubscriber(null);
    }

    private static Duration retryAfter(String header) {
        try {
            if (header.matches("[0-9]+")) return Duration.ofSeconds(Long.parseLong(header));
            Instant date = ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
            Duration delay = Duration.between(Instant.now(), date);
            return delay.isNegative() ? Duration.ZERO : delay;
        } catch (NumberFormatException | DateTimeParseException ignored) {
            return null;
        }
    }

    @Override
    public void close() {
        if (http != null) http.shutdownNow();
    }
}
