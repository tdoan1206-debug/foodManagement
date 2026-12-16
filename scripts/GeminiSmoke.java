import com.foodmanagement.ai.AIClient;
import com.foodmanagement.ai.AIClientException;
import com.foodmanagement.ai.GeminiAIClient;
import com.foodmanagement.config.GeminiConfig;
import com.google.gson.JsonParser;

import java.util.concurrent.CompletionException;

/** Manual, single-request connectivity check. Outside both Maven source trees. */
public final class GeminiSmoke {
    public static void main(String[] args) {
        if (args.length != 1 || !"--live".equals(args[0])) {
            System.out.println("SKIPPED (use --live to send one synthetic request)");
            return;
        }

        GeminiConfig config = GeminiConfig.fromEnvironment();
        if (config.status() != GeminiConfig.Status.READY) {
            System.err.println("FAIL: " + config.status());
            System.exit(1);
        }
        var schema = JsonParser.parseString("""
                {"type":"object","properties":{"ok":{"type":"boolean"}},"required":["ok"]}
                """).getAsJsonObject();
        var request = new AIClient.Request("Return a JSON object with ok set to true.", schema);
        try (var client = new GeminiAIClient(config)) {
            var output = client.generate(request).join().output();
            if (JsonParser.parseString("{\"ok\":true}").equals(output)) {
                System.out.println("PASS");
                return;
            }
            System.err.println("FAIL: unexpected JSON");
        } catch (CompletionException failure) {
            System.err.println(failure.getCause() instanceof AIClientException error
                    ? "FAIL: " + error.reason() : "FAIL: request failed");
        }
        System.exit(1);
    }
}
