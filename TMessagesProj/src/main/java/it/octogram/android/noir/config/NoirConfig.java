package it.octogram.android.noir.config;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * Isolated NOIR Messenger configuration store.
 * <p>
 * Security rule: do NOT store MCP credentials, Telegram session tokens, or upstream LLM API keys here.
 * Those secrets belong exclusively on the NOIR AI Backend server side.
 */
public final class NoirConfig {

    private static final String PREFS_NAME = "noir_messenger_config";

    private static final String KEY_AI_ENABLED = "noir_ai_enabled";
    private static final String KEY_STUB_MODE = "noir_ai_stub_mode";
    private static final String KEY_BACKEND_BASE_URL = "noir_ai_backend_base_url";
    private static final String KEY_REQUIRE_HTTPS = "noir_ai_require_https";
    private static final String KEY_REQUEST_TIMEOUT_MS = "noir_ai_request_timeout_ms";
    private static final String KEY_INCLUDE_CHAT_CONTEXT = "noir_ai_include_chat_context";
    private static final String KEY_CONTEXT_MESSAGE_LIMIT = "noir_ai_context_message_limit";
    private static final String KEY_ALLOW_INSERT_DRAFT = "noir_ai_allow_insert_draft";
    private static final String KEY_ALLOW_SEND_MESSAGE = "noir_ai_allow_send_message";
    private static final String KEY_ALLOW_BACKEND_ACTION = "noir_ai_allow_backend_action";
    private static final String KEY_SHOW_AI_IN_DIALOGS = "noir_ai_show_in_dialogs";
    private static final String KEY_SHOW_AI_IN_CHAT = "noir_ai_show_in_chat";

    private static final String KEY_IOS_TAB_BAR = "noir_ios_tab_bar";
    private static final String KEY_IOS_GLASSMORPHISM = "noir_ios_glassmorphism";
    private static final String KEY_IOS_ROUNDED_SETTINGS = "noir_ios_rounded_settings";
    private static final String KEY_AMOLED_DEFAULT_APPLIED = "noir_amoled_default_applied_v1";

    public static final int DEFAULT_TIMEOUT_MS = 15_000;
    public static final int MIN_TIMEOUT_MS = 3_000;
    public static final int MAX_TIMEOUT_MS = 60_000;

    public static final int DEFAULT_CONTEXT_LIMIT = 15;
    public static final int MIN_CONTEXT_LIMIT = 1;
    public static final int MAX_CONTEXT_LIMIT = 50;

    private static volatile SharedPreferences prefs;

    private NoirConfig() {
    }

    public static void init(Context context) {
        if (prefs == null && context != null) {
            synchronized (NoirConfig.class) {
                if (prefs == null) {
                    prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                }
            }
        }
    }

    private static SharedPreferences getPrefs() {
        SharedPreferences current = prefs;
        if (current != null) {
            return current;
        }
        try {
            Class<?> loader = Class.forName("org.telegram.messenger.ApplicationLoader");
            Context appContext = (Context) loader.getField("applicationContext").get(null);
            if (appContext != null) {
                init(appContext);
                return prefs;
            }
        } catch (Throwable ignored) {
            // Keeps noir.config decoupled when used in pure JVM unit tests or pre-init contexts.
        }
        return null;
    }

    public static boolean isAiEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_AI_ENABLED, true);
    }

    public static void setAiEnabled(boolean value) {
        putBoolean(KEY_AI_ENABLED, value);
    }

    public static boolean isStubModeEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_STUB_MODE, true);
    }

    public static void setStubModeEnabled(boolean value) {
        putBoolean(KEY_STUB_MODE, value);
    }

    /**
     * Returns the user-configured NOIR AI Backend base URL.
     * Intentionally defaults to empty string — never invent a real endpoint URL.
     */
    public static String getBackendBaseUrl() {
        SharedPreferences p = getPrefs();
        return p == null ? "" : p.getString(KEY_BACKEND_BASE_URL, "").trim();
    }

    public static void setBackendBaseUrl(String url) {
        String normalized = url == null ? "" : url.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        putString(KEY_BACKEND_BASE_URL, normalized);
    }

    public static boolean isRequireHttps() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_REQUIRE_HTTPS, true);
    }

    public static void setRequireHttps(boolean value) {
        putBoolean(KEY_REQUIRE_HTTPS, value);
    }

    public static int getRequestTimeoutMs() {
        SharedPreferences p = getPrefs();
        int value = p == null ? DEFAULT_TIMEOUT_MS : p.getInt(KEY_REQUEST_TIMEOUT_MS, DEFAULT_TIMEOUT_MS);
        return clamp(value, MIN_TIMEOUT_MS, MAX_TIMEOUT_MS);
    }

    public static void setRequestTimeoutMs(int value) {
        putInt(KEY_REQUEST_TIMEOUT_MS, clamp(value, MIN_TIMEOUT_MS, MAX_TIMEOUT_MS));
    }

    public static boolean isIncludeChatContextByDefault() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_INCLUDE_CHAT_CONTEXT, true);
    }

    public static void setIncludeChatContextByDefault(boolean value) {
        putBoolean(KEY_INCLUDE_CHAT_CONTEXT, value);
    }

    public static int getContextMessageLimit() {
        SharedPreferences p = getPrefs();
        int value = p == null ? DEFAULT_CONTEXT_LIMIT : p.getInt(KEY_CONTEXT_MESSAGE_LIMIT, DEFAULT_CONTEXT_LIMIT);
        return clamp(value, MIN_CONTEXT_LIMIT, MAX_CONTEXT_LIMIT);
    }

    public static void setContextMessageLimit(int value) {
        putInt(KEY_CONTEXT_MESSAGE_LIMIT, clamp(value, MIN_CONTEXT_LIMIT, MAX_CONTEXT_LIMIT));
    }

    public static boolean isAllowInsertDraftAction() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_ALLOW_INSERT_DRAFT, true);
    }

    public static void setAllowInsertDraftAction(boolean value) {
        putBoolean(KEY_ALLOW_INSERT_DRAFT, value);
    }

    public static boolean isAllowSendMessageAction() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_ALLOW_SEND_MESSAGE, true);
    }

    public static void setAllowSendMessageAction(boolean value) {
        putBoolean(KEY_ALLOW_SEND_MESSAGE, value);
    }

    public static boolean isAllowBackendAction() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_ALLOW_BACKEND_ACTION, true);
    }

    public static void setAllowBackendAction(boolean value) {
        putBoolean(KEY_ALLOW_BACKEND_ACTION, value);
    }

    public static boolean isShowAiButtonInDialogs() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_SHOW_AI_IN_DIALOGS, true);
    }

    public static void setShowAiButtonInDialogs(boolean value) {
        putBoolean(KEY_SHOW_AI_IN_DIALOGS, value);
    }

    public static boolean isShowAiButtonInChat() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_SHOW_AI_IN_CHAT, true);
    }

    public static void setShowAiButtonInChat(boolean value) {
        putBoolean(KEY_SHOW_AI_IN_CHAT, value);
    }

    public static boolean isIosBottomTabBarEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_IOS_TAB_BAR, true);
    }

    public static void setIosBottomTabBarEnabled(boolean value) {
        putBoolean(KEY_IOS_TAB_BAR, value);
    }

    public static boolean isIosGlassmorphismEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_IOS_GLASSMORPHISM, true);
    }

    public static void setIosGlassmorphismEnabled(boolean value) {
        putBoolean(KEY_IOS_GLASSMORPHISM, value);
    }

    public static boolean isIosRoundedSettingsEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_IOS_ROUNDED_SETTINGS, true);
    }

    public static void setIosRoundedSettingsEnabled(boolean value) {
        putBoolean(KEY_IOS_ROUNDED_SETTINGS, value);
    }

    public static boolean isAmoledDefaultApplied() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_AMOLED_DEFAULT_APPLIED, false);
    }

    public static void setAmoledDefaultApplied(boolean value) {
        putBoolean(KEY_AMOLED_DEFAULT_APPLIED, value);
    }

    public static List<String> getAllowedClientActionNames() {
        List<String> allowed = new ArrayList<>();
        if (isAllowInsertDraftAction()) {
            allowed.add("insert_draft");
        }
        if (isAllowSendMessageAction()) {
            allowed.add("send_message");
        }
        if (isAllowBackendAction()) {
            allowed.add("backend_action");
        }
        return allowed;
    }

    public static boolean isValidBackendUrl(String rawUrl, boolean requireHttps) {
        if (TextUtils.isEmpty(rawUrl)) {
            return false;
        }
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || host.trim().isEmpty()) {
                return false;
            }
            String lower = scheme.toLowerCase();
            if (requireHttps) {
                return "https".equals(lower);
            }
            return "https".equals(lower) || "http".equals(lower);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static void putBoolean(String key, boolean value) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(key, value).apply();
        }
    }

    private static void putInt(String key, int value) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putInt(key, value).apply();
        }
    }

    private static void putString(String key, String value) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putString(key, value).apply();
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
