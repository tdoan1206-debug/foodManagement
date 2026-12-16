package com.foodmanagement.ai;

import com.google.gson.JsonObject;

import java.util.concurrent.CompletableFuture;
import java.util.Optional;

/** A single stateless request for a JSON object. Callers can cancel the returned future. */
@FunctionalInterface
public interface AIClient {
    CompletableFuture<Response> generate(Request request);

    /** Allows a configured transport to fail before menu data is read. */
    default Optional<AIClientException.Reason> configurationFailure() { return Optional.empty(); }

    record Request(String input, JsonObject schema, String systemInstruction) {
        public Request(String input, JsonObject schema) { this(input, schema, null); }

        public Request {
            schema = schema == null ? null : schema.deepCopy();
            if (systemInstruction != null && systemInstruction.isBlank()) systemInstruction = null;
        }

        @Override public JsonObject schema() { return schema == null ? null : schema.deepCopy(); }
        @Override public String toString() { return "AIClient.Request[redacted]"; }
    }

    /** The caller must still validate the output against its domain rules. */
    record Response(JsonObject output) {
        public Response {
            output = output.deepCopy();
        }

        @Override public JsonObject output() { return output.deepCopy(); }
        @Override public String toString() { return "AIClient.Response[redacted]"; }
    }
}
