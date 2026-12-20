package it.octogram.android.noir.network;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import it.octogram.android.noir.api.NoirAiBackendApi;
import it.octogram.android.noir.api.NoirAiException;
import it.octogram.android.noir.api.NoirAiModels;
import it.octogram.android.noir.config.NoirConfig;

/**
 * HTTP/JSON client for the proposed NOIR AI Backend contract.
 * <p>
 * Important:
 * - No hardcoded backend URLs are embedded here.
 * - Routes below (/v1/health, /v1/agent/messages, /v1/agent/actions/{id}/decision)
 *   are a proposed client-side draft contract and should be adapted once the real
 *   NOIR AI Backend endpoint specification is supplied.
 * - Secrets (MCP credentials, Telegram tokens, LLM keys) must stay server-side.
 */
public class HttpNoirAiBackendClient implements NoirAiBackendApi {

    public static final String DRAFT_HEALTH_PATH = "/v1/health";
    public static final String DRAFT_MESSAGES_PATH = "/v1/agent/messages";
    public static final String DRAFT_ACTION_DECISION_PREFIX = "/v1/agent/actions/";
    public static final String DRAFT_ACTION_DECISION_SUFFIX = "/decision";

    /**
     * Optional hook for attaching server-issued client session headers later
     * (never store MCP or upstream LLM secrets in the Android client).
     */
    public interface AuthHeaderProvider {
        Map<String, String> getHeaders();
    }

    private final AuthHeaderProvider authHeaderProvider;

    public HttpNoirAiBackendClient() {
        this(null);
    }

    public HttpNoirAiBackendClient(AuthHeaderProvider authHeaderProvider) {
        this.authHeaderProvider = authHeaderProvider;
    }

    @Override
    public NoirAiModels.BackendHealthStatus checkHealth() throws NoirAiException {
        String baseUrl = requireConfiguredBaseUrl();
        HttpResult result = execute("GET", baseUrl + DRAFT_HEALTH_PATH, null);
        if (result.code >= 200 && result.code < 300) {
            String message = "Endpoint reachable (HTTP " + result.code + ")";
            try {
                if (!result.body.isEmpty()) {
                    JSONObject json = new JSONObject(result.body);
                    message = json.optString("message", json.optString("status", message));
                }
            } catch (JSONException ignored) {
                // Keep generic HTTP success message if backend returns plain text.
            }
            return new NoirAiModels.BackendHealthStatus(true, false, "ONLINE", message, result.code);
        }
        throw mapHttpError(result);
    }

    @Override
    public NoirAiModels.AiAgentResponse sendMessage(NoirAiModels.AiAgentRequest request) throws NoirAiException {
        String baseUrl = requireConfiguredBaseUrl();
        String payload;
        try {
            payload = request.toJson().toString();
        } catch (JSONException e) {
            throw new NoirAiException(NoirAiException.ErrorCode.PARSE, "Failed to serialize AI request", e);
        }

        HttpResult result = execute("POST", baseUrl + DRAFT_MESSAGES_PATH, payload);
        if (result.code < 200 || result.code >= 300) {
            throw mapHttpError(result);
        }

        try {
            JSONObject json = new JSONObject(result.body);
            return NoirAiModels.AiAgentResponse.fromJson(json);
        } catch (JSONException e) {
            throw new NoirAiException(NoirAiException.ErrorCode.PARSE, result.code, "Invalid JSON response from NOIR AI Backend", e);
        }
    }

    @Override
    public NoirAiModels.ActionDecisionResponse submitActionDecision(NoirAiModels.ActionDecisionRequest request) throws NoirAiException {
        String baseUrl = requireConfiguredBaseUrl();
        String encodedActionId;
        String payload;
        try {
            encodedActionId = URLEncoder.encode(request.actionId, "UTF-8");
            payload = request.toJson().toString();
        } catch (Exception e) {
            throw new NoirAiException(NoirAiException.ErrorCode.PARSE, "Failed to build action decision request", e);
        }

        String url = baseUrl + DRAFT_ACTION_DECISION_PREFIX + encodedActionId + DRAFT_ACTION_DECISION_SUFFIX;
        HttpResult result = execute("POST", url, payload);
        if (result.code < 200 || result.code >= 300) {
            throw mapHttpError(result);
        }

        try {
            JSONObject json = new JSONObject(result.body);
            return NoirAiModels.ActionDecisionResponse.fromJson(json);
        } catch (JSONException e) {
            throw new NoirAiException(NoirAiException.ErrorCode.PARSE, result.code, "Invalid action decision response", e);
        }
    }

    private String requireConfiguredBaseUrl() throws NoirAiException {
        String baseUrl = NoirConfig.getBackendBaseUrl();
        if (baseUrl.isEmpty()) {
            throw new NoirAiException(
                    NoirAiException.ErrorCode.UNCONFIGURED,
                    "NOIR AI Backend endpoint is not configured yet. Enable Stub Mode or enter your backend URL in NOIR Settings."
            );
        }
        if (!NoirConfig.isValidBackendUrl(baseUrl, NoirConfig.isRequireHttps())) {
            String msg = NoirConfig.isRequireHttps()
                    ? "Invalid backend URL. HTTPS is required by policy."
                    : "Invalid backend URL. Expected http(s)://host[:port].";
            throw new NoirAiException(NoirAiException.ErrorCode.INVALID_URL, msg);
        }
        return baseUrl;
    }

    private HttpResult execute(String method, String targetUrl, String jsonBody) throws NoirAiException {
        HttpURLConnection conn = null;
        int timeoutMs = NoirConfig.getRequestTimeoutMs();
        try {
            URL url = new URL(targetUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setUseCaches(false);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("X-NOIR-Client", "NOIR-Messenger-Android");

            if (authHeaderProvider != null) {
                Map<String, String> extraHeaders = authHeaderProvider.getHeaders();
                if (extraHeaders != null) {
                    for (Map.Entry<String, String> entry : extraHeaders.entrySet()) {
                        if (entry.getKey() != null && entry.getValue() != null && !entry.getValue().isEmpty()) {
                            conn.setRequestProperty(entry.getKey(), entry.getValue());
                        }
                    }
                }
            }

            if (jsonBody != null) {
                byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(bytes);
                }
            }

            int code = conn.getResponseCode();
            InputStream stream = code < HttpURLConnection.HTTP_BAD_REQUEST ? conn.getInputStream() : conn.getErrorStream();
            String body = readAll(stream);
            return new HttpResult(code, body);
        } catch (SocketTimeoutException e) {
            throw new NoirAiException(NoirAiException.ErrorCode.TIMEOUT, "Request to NOIR AI Backend timed out", e);
        } catch (IOException e) {
            throw new NoirAiException(NoirAiException.ErrorCode.NETWORK, "Network error reaching NOIR AI Backend: " + e.getMessage(), e);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readAll(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString().trim();
    }

    private static NoirAiException mapHttpError(HttpResult result) {
        if (result.code == 401 || result.code == 403) {
            return new NoirAiException(NoirAiException.ErrorCode.UNAUTHORIZED, result.code, "Authorization rejected by NOIR AI Backend (HTTP " + result.code + ").");
        }
        if (result.code == 408 || result.code == 504) {
            return new NoirAiException(NoirAiException.ErrorCode.TIMEOUT, result.code, "NOIR AI Backend timed out (HTTP " + result.code + ").");
        }
        return new NoirAiException(NoirAiException.ErrorCode.HTTP, result.code, "NOIR AI Backend returned HTTP " + result.code + (result.body.isEmpty() ? "" : ": " + truncate(result.body, 220)));
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    private static final class HttpResult {
        final int code;
        final String body;

        HttpResult(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }
}
