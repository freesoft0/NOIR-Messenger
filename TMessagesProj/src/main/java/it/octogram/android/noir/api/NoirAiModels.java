package it.octogram.android.noir.api;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Pure DTO layer for the proposed HTTP/JSON contract between NOIR Messenger
 * and NOIR AI Backend. Contains zero Telegram/Android UI dependencies so it can
 * be extracted into a standalone module independently of the Telegram client.
 */
public final class NoirAiModels {

    private NoirAiModels() {
    }

    public enum ActionType {
        INSERT_DRAFT,
        SEND_MESSAGE,
        BACKEND_ACTION,
        UNKNOWN;

        public static ActionType fromWire(String raw) {
            if (raw == null) {
                return UNKNOWN;
            }
            switch (raw.trim().toUpperCase(Locale.US)) {
                case "INSERT_DRAFT":
                    return INSERT_DRAFT;
                case "SEND_MESSAGE":
                    return SEND_MESSAGE;
                case "BACKEND_ACTION":
                    return BACKEND_ACTION;
                default:
                    return UNKNOWN;
            }
        }
    }

    public enum ActionDecision {
        APPROVE,
        REJECT
    }

    public static final class ChatMessageSnippet {
        public final int messageId;
        public final String senderLabel;
        public final boolean outgoing;
        public final String text;
        public final long timestampSec;

        public ChatMessageSnippet(int messageId, String senderLabel, boolean outgoing, String text, long timestampSec) {
            this.messageId = messageId;
            this.senderLabel = senderLabel == null ? "" : senderLabel;
            this.outgoing = outgoing;
            this.text = text == null ? "" : text;
            this.timestampSec = timestampSec;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("messageId", messageId);
            obj.put("senderLabel", senderLabel);
            obj.put("outgoing", outgoing);
            obj.put("text", text);
            obj.put("timestampSec", timestampSec);
            return obj;
        }
    }

    public static final class ChatContextSnapshot {
        public final long chatId;
        public final String chatType;
        public final String title;
        public final List<ChatMessageSnippet> messages;

        public ChatContextSnapshot(long chatId, String chatType, String title, List<ChatMessageSnippet> messages) {
            this.chatId = chatId;
            this.chatType = chatType == null ? "unknown" : chatType;
            this.title = title == null ? "" : title;
            this.messages = messages == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(messages));
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("chatId", chatId);
            obj.put("chatType", chatType);
            obj.put("title", title);
            JSONArray array = new JSONArray();
            for (ChatMessageSnippet snippet : messages) {
                array.put(snippet.toJson());
            }
            obj.put("messages", array);
            return obj;
        }
    }

    public static final class ProposedAction {
        public final String actionId;
        public final ActionType type;
        public final String title;
        public final String description;
        public final boolean requiresConfirmation;
        public final long targetChatId;
        public final JSONObject payload;

        public ProposedAction(String actionId, ActionType type, String title, String description, boolean requiresConfirmation, long targetChatId, JSONObject payload) {
            this.actionId = actionId == null ? "" : actionId;
            this.type = type == null ? ActionType.UNKNOWN : type;
            this.title = title == null ? "" : title;
            this.description = description == null ? "" : description;
            this.requiresConfirmation = requiresConfirmation;
            this.targetChatId = targetChatId;
            this.payload = payload == null ? new JSONObject() : payload;
        }

        public String getTextPayload() {
            return payload.optString("text", "");
        }

        public static ProposedAction fromJson(JSONObject obj) {
            return new ProposedAction(
                    obj.optString("actionId", ""),
                    ActionType.fromWire(obj.optString("type", "UNKNOWN")),
                    obj.optString("title", "Action"),
                    obj.optString("description", ""),
                    obj.optBoolean("requiresConfirmation", true),
                    obj.optLong("targetChatId", 0L),
                    obj.optJSONObject("payload")
            );
        }
    }

    public static final class AiAgentRequest {
        public final String requestId;
        public final String conversationId;
        public final String prompt;
        public final ChatContextSnapshot chatContext;
        public final List<String> allowedClientActions;
        public final String appVersion;

        public AiAgentRequest(String requestId, String conversationId, String prompt, ChatContextSnapshot chatContext, List<String> allowedClientActions, String appVersion) {
            this.requestId = requestId;
            this.conversationId = conversationId == null ? "" : conversationId;
            this.prompt = prompt == null ? "" : prompt;
            this.chatContext = chatContext;
            this.allowedClientActions = allowedClientActions == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(allowedClientActions));
            this.appVersion = appVersion == null ? "" : appVersion;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("requestId", requestId);
            if (!conversationId.isEmpty()) {
                obj.put("conversationId", conversationId);
            }
            obj.put("prompt", prompt);
            if (chatContext != null) {
                obj.put("chatContext", chatContext.toJson());
            }
            JSONArray allowed = new JSONArray();
            for (String action : allowedClientActions) {
                allowed.put(action);
            }
            obj.put("allowedClientActions", allowed);

            JSONObject meta = new JSONObject();
            meta.put("app", "NOIR Messenger");
            meta.put("appId", "com.noir.messenger");
            meta.put("version", appVersion);
            meta.put("platform", "android");
            obj.put("clientMeta", meta);
            return obj;
        }
    }

    public static final class AiAgentResponse {
        public final String requestId;
        public final String conversationId;
        public final String replyText;
        public final List<ProposedAction> proposedActions;
        public final boolean stub;
        public final String statusMessage;

        public AiAgentResponse(String requestId, String conversationId, String replyText, List<ProposedAction> proposedActions, boolean stub, String statusMessage) {
            this.requestId = requestId == null ? "" : requestId;
            this.conversationId = conversationId == null ? "" : conversationId;
            this.replyText = replyText == null ? "" : replyText;
            this.proposedActions = proposedActions == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(proposedActions));
            this.stub = stub;
            this.statusMessage = statusMessage == null ? "" : statusMessage;
        }

        public static AiAgentResponse fromJson(JSONObject obj) {
            List<ProposedAction> actions = new ArrayList<>();
            JSONArray arr = obj.optJSONArray("proposedActions");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject item = arr.optJSONObject(i);
                    if (item != null) {
                        actions.add(ProposedAction.fromJson(item));
                    }
                }
            }
            return new AiAgentResponse(
                    obj.optString("requestId", ""),
                    obj.optString("conversationId", ""),
                    obj.optString("replyText", ""),
                    actions,
                    obj.optBoolean("stub", false),
                    obj.optString("statusMessage", "")
            );
        }
    }

    public static final class ActionDecisionRequest {
        public final String requestId;
        public final String conversationId;
        public final String actionId;
        public final ActionDecision decision;
        public final boolean executedLocally;

        public ActionDecisionRequest(String requestId, String conversationId, String actionId, ActionDecision decision, boolean executedLocally) {
            this.requestId = requestId == null ? "" : requestId;
            this.conversationId = conversationId == null ? "" : conversationId;
            this.actionId = actionId == null ? "" : actionId;
            this.decision = decision == null ? ActionDecision.REJECT : decision;
            this.executedLocally = executedLocally;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("requestId", requestId);
            obj.put("conversationId", conversationId);
            obj.put("actionId", actionId);
            obj.put("decision", decision.name());
            obj.put("executedLocally", executedLocally);
            return obj;
        }
    }

    public static final class ActionDecisionResponse {
        public final String actionId;
        public final boolean accepted;
        public final String status;
        public final String message;
        public final boolean stub;

        public ActionDecisionResponse(String actionId, boolean accepted, String status, String message, boolean stub) {
            this.actionId = actionId == null ? "" : actionId;
            this.accepted = accepted;
            this.status = status == null ? "" : status;
            this.message = message == null ? "" : message;
            this.stub = stub;
        }

        public static ActionDecisionResponse fromJson(JSONObject obj) {
            return new ActionDecisionResponse(
                    obj.optString("actionId", ""),
                    obj.optBoolean("accepted", false),
                    obj.optString("status", ""),
                    obj.optString("message", ""),
                    obj.optBoolean("stub", false)
            );
        }
    }

    public static final class BackendHealthStatus {
        public final boolean healthy;
        public final boolean stub;
        public final String statusLabel;
        public final String message;
        public final int httpCode;

        public BackendHealthStatus(boolean healthy, boolean stub, String statusLabel, String message, int httpCode) {
            this.healthy = healthy;
            this.stub = stub;
            this.statusLabel = statusLabel == null ? "" : statusLabel;
            this.message = message == null ? "" : message;
            this.httpCode = httpCode;
        }
    }
}
