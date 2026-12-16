package com.foodmanagement.ai;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;

import static com.foodmanagement.ai.AIClientException.Reason.*;

/** Wire format for the Interactions API, revision 2026-05-20. */
final class GeminiPayload {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();

    private GeminiPayload() { }

    static String encode(String model, AIClient.Request request) throws AIClientException {
        if (request == null || request.input() == null || request.input().isBlank()) {
            throw new AIClientException(INVALID_REQUEST);
        }
        JsonObject schema = request.schema();
        if (schema == null || !"object".equals(string(schema.get("type")))) {
            throw new AIClientException(INVALID_REQUEST);
        }
        JsonObject format = new JsonObject();
        format.addProperty("type", "text");
        format.addProperty("mime_type", "application/json");
        format.add("schema", schema);
        JsonObject generation = new JsonObject();
        generation.addProperty("max_output_tokens", 2048);
        generation.addProperty("thinking_level", "low");
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("input", request.input());
        if (request.systemInstruction() != null) body.addProperty("system_instruction", request.systemInstruction());
        body.addProperty("store", false);
        body.add("generation_config", generation);
        body.add("response_format", format);
        return JSON.toJson(body);
    }

    static AIClient.Response decode(byte[] bytes) throws AIClientException {
        try {
            String body = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            if (body.isBlank()) throw new AIClientException(EMPTY_RESPONSE);
            JsonObject interaction = JSON.fromJson(body, JsonObject.class);
            if (interaction == null) throw new AIClientException(INVALID_RESPONSE);
            String status = string(interaction.get("status"));
            if (status == null) throw new AIClientException(INVALID_RESPONSE);
            switch (status) {
                case "completed" -> { }
                case "cancelled" -> throw new AIClientException(CANCELLED);
                case "blocked", "failed", "incomplete", "requires_continuation" ->
                        throw new AIClientException(NO_CONTENT);
                default -> throw new AIClientException(INVALID_RESPONSE);
            }
            String text = modelText(interaction.get("steps"));
            JsonObject output = JSON.fromJson(text, JsonObject.class);
            if (output == null) throw new AIClientException(INVALID_RESPONSE);
            return new AIClient.Response(output);
        } catch (CharacterCodingException | JsonParseException | IllegalStateException exception) {
            throw new AIClientException(INVALID_RESPONSE);
        }
    }

    private static String modelText(JsonElement steps) throws AIClientException {
        if (steps == null || !steps.isJsonArray()) throw new AIClientException(INVALID_RESPONSE);
        JsonArray content = null;
        for (JsonElement element : steps.getAsJsonArray()) {
            if (!element.isJsonObject()) throw new AIClientException(INVALID_RESPONSE);
            JsonObject step = element.getAsJsonObject();
            String type = string(step.get("type"));
            if ("thought".equals(type) || "user_input".equals(type)) continue;
            if (!"model_output".equals(type) || content != null) throw new AIClientException(INVALID_RESPONSE);
            if (!step.has("content") || !step.get("content").isJsonArray()) {
                throw new AIClientException(INVALID_RESPONSE);
            }
            content = step.getAsJsonArray("content");
        }
        if (content == null) throw new AIClientException(NO_CONTENT);
        StringBuilder text = new StringBuilder();
        for (JsonElement part : content) {
            if (!part.isJsonObject()) throw new AIClientException(INVALID_RESPONSE);
            JsonObject block = part.getAsJsonObject();
            if (!"text".equals(string(block.get("type")))) throw new AIClientException(NO_CONTENT);
            String value = string(block.get("text"));
            if (value == null) throw new AIClientException(INVALID_RESPONSE);
            text.append(value);
        }
        if (text.toString().isBlank()) throw new AIClientException(NO_CONTENT);
        return text.toString();
    }

    private static String string(JsonElement value) {
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                ? value.getAsString() : null;
    }
}
