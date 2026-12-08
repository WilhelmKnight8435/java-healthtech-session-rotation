package example.healthtech;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class InfraiSessionClient implements AppointmentSessionService.SessionGateway {
    private final HttpClient http;
    private final String apiKey;
    private final String baseUrl;

    public InfraiSessionClient(String baseUrl) {
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        this.apiKey = requireApiKey();
        this.baseUrl = baseUrl;
    }

    @Override
    public String createSession(String userId, String idempotencyKey) {
        String body = "{\"user_id\":\"" + quote(userId) + "\",\"method\":\"password\",\"require_mfa\":false}";
        return post("/v1/auth/session/create", body).dataString("session_id");
    }

    @Override
    public String refreshSession(String refreshToken) {
        return post("/v1/auth/session/refresh", "{\"refresh_token\":\"" + quote(refreshToken) + "\"}").dataString("session_id");
    }

    @Override
    public void revokeSession(String sessionId) {
        post("/v1/auth/session/revoke/" + encode(sessionId), "{\"session_id\":\"" + quote(sessionId) + "\"}");
    }

    private Envelope post(String path, String body) {
        for (int attempt = 0; attempt < 4; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .method("POST", HttpRequest.BodyPublishers.ofString(body))
                    .build();
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
                Envelope envelope = Envelope.decode(response.body());
                if (!envelope.ok) throw new BusinessException(envelope.error);
                if (response.statusCode() == 429 && attempt < 3) {
                    pause(response, attempt);
                    continue;
                }
                if (response.statusCode() >= 500) throw new TransportException("server status " + response.statusCode());
                return envelope;
            } catch (BusinessException e) {
                throw e;
            } catch (java.io.IOException | InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new TransportException("session request failed");
            }
        }
        throw new TransportException("session request failed after retries");
    }

    private static void pause(HttpResponse<String> response, int attempt) throws InterruptedException {
        long seconds = response.headers().firstValue("Retry-After").map(Long::parseLong).orElse(1L << attempt);
        Thread.sleep(Math.min(seconds, 8L) * 1000L);
    }

    private static String requireApiKey() {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) throw new IllegalStateException("INFRAI_API_KEY is required");
        return key;
    }

    private static String quote(String value) { return value.replace("\\", "\\\\").replace("\"", "\\\""); }
    private static String encode(String value) { return value.replace("/", "%2F"); }

    static final class Envelope {
        final boolean ok; final String error; final String data;
        private Envelope(boolean ok, String error, String data) { this.ok = ok; this.error = error; this.data = data; }
        static Envelope decode(String json) {
            boolean ok = json.contains("\"ok\":true") || json.contains("\"ok\": true");
            String error = value(json, "code");
            return new Envelope(ok, error, json);
        }
        String dataString(String key) { return value(data, key); }
        private static String value(String json, String key) {
            String marker = "\"" + key + "\":"; int start = json.indexOf(marker);
            if (start < 0) return "";
            start += marker.length(); while (start < json.length() && (json.charAt(start) == ' ' || json.charAt(start) == '"')) start++;
            int end = start; while (end < json.length() && json.charAt(end) != '"' && json.charAt(end) != ',' && json.charAt(end) != '}') end++;
            return json.substring(start, end);
        }
    }
    static final class BusinessException extends RuntimeException { BusinessException(String message) { super(message); } }
    static final class TransportException extends RuntimeException { TransportException(String message) { super(message); } }
}
