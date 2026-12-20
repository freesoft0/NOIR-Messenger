package it.octogram.android.noir.network;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import it.octogram.android.noir.api.NoirAiBackendApi;
import it.octogram.android.noir.api.NoirAiException;
import it.octogram.android.noir.api.NoirAiModels;

/**
 * Local API stub used before a real NOIR AI Backend endpoint is connected.
 * <p>
 * Clearly marks all responses as STUB MODE and never pretends to execute real
 * MCP server tools or reach an external service.
 */
public class StubNoirAiBackendClient implements NoirAiBackendApi {

    private static final long SIMULATED_DELAY_MS = 420L;

    @Override
    public NoirAiModels.BackendHealthStatus checkHealth() throws NoirAiException {
        simulateLatency();
        return new NoirAiModels.BackendHealthStatus(
                true,
                true,
                "STUB MODE",
                "Local stub active. Real NOIR AI Backend & Telegram MCP Server are not connected yet.",
                200
        );
    }

    @Override
    public NoirAiModels.AiAgentResponse sendMessage(NoirAiModels.AiAgentRequest request) throws NoirAiException {
        simulateLatency();

        String conversationId = request.conversationId.isEmpty()
                ? "stub-conv-" + UUID.randomUUID().toString().substring(0, 8)
                : request.conversationId;

        NoirAiModels.ChatContextSnapshot ctx = request.chatContext;
        StringBuilder reply = new StringBuilder();
        reply.append("[STUB MODE — реальный NOIR AI Backend ещё не подключён]\n\n");
        reply.append("Запрос принят: «").append(request.prompt).append("»\n");

        if (ctx != null) {
            reply.append("Контекст чата: ").append(ctx.title.isEmpty() ? ("#" + ctx.chatId) : ctx.title)
                    .append(" (").append(ctx.chatType).append(", сообщений: ").append(ctx.messages.size()).append(")\n");
        } else {
            reply.append("Контекст чата: не прикреплён\n");
        }

        reply.append("Разрешённые политики клиента: ").append(request.allowedClientActions.isEmpty() ? "нет" : String.join(", ", request.allowedClientActions));

        List<NoirAiModels.ProposedAction> actions = new ArrayList<>();
        String lower = request.prompt.toLowerCase(Locale.ROOT);

        if (ctx != null && request.allowedClientActions.contains("insert_draft")
                && (lower.contains("черновик") || lower.contains("ответ") || lower.contains("напиш") || lower.contains("draft") || lower.contains("reply"))) {
            JSONObject payload = new JSONObject();
            try {
                payload.put("text", "[Черновик от NOIR AI Stub] Привет! Получил твоё сообщение, вернусь с ответом чуть позже.");
            } catch (JSONException ignored) {
            }
            actions.add(new NoirAiModels.ProposedAction(
                    "stub-draft-" + UUID.randomUUID().toString().substring(0, 6),
                    NoirAiModels.ActionType.INSERT_DRAFT,
                    "Вставить черновик в поле ввода",
                    "Тестовое действие клиента: текст попадёт только в поле ввода и НЕ будет отправлен автоматически.",
                    true,
                    ctx.chatId,
                    payload
            ));
        } else if (ctx != null && request.allowedClientActions.contains("send_message")
                && (lower.contains("отправ") || lower.contains("send"))) {
            JSONObject payload = new JSONObject();
            try {
                payload.put("text", "[Тест NOIR AI Stub] Проверка подтверждения отправки.");
            } catch (JSONException ignored) {
            }
            actions.add(new NoirAiModels.ProposedAction(
                    "stub-send-" + UUID.randomUUID().toString().substring(0, 6),
                    NoirAiModels.ActionType.SEND_MESSAGE,
                    "Отправить сообщение (подтверждение)",
                    "Пример действия с обязательным ручным подтверждением пользователя перед отправкой в чат.",
                    true,
                    ctx.chatId,
                    payload
            ));
        } else if (request.allowedClientActions.contains("backend_action")) {
            JSONObject payload = new JSONObject();
            try {
                payload.put("note", "Заглушка серверного действия. Реальный вызов MCP выполнит NOIR AI Backend после подключения endpoint.");
            } catch (JSONException ignored) {
            }
            actions.add(new NoirAiModels.ProposedAction(
                    "stub-backend-" + UUID.randomUUID().toString().substring(0, 6),
                    NoirAiModels.ActionType.BACKEND_ACTION,
                    "Запросить действие на NOIR AI Backend",
                    "Демонстрация подтверждения серверного действия. Сейчас ни один реальный MCP-инструмент не вызывается.",
                    true,
                    ctx != null ? ctx.chatId : 0L,
                    payload
            ));
        }

        return new NoirAiModels.AiAgentResponse(
                request.requestId,
                conversationId,
                reply.toString(),
                actions,
                true,
                "Локальная заглушка API"
        );
    }

    @Override
    public NoirAiModels.ActionDecisionResponse submitActionDecision(NoirAiModels.ActionDecisionRequest request) throws NoirAiException {
        simulateLatency();
        boolean approved = request.decision == NoirAiModels.ActionDecision.APPROVE;
        String msg = approved
                ? "[STUB] Подтверждение зафиксировано локально. Реальный NOIR AI Backend не подключён."
                : "[STUB] Действие отклонено пользователем.";
        return new NoirAiModels.ActionDecisionResponse(
                request.actionId,
                approved,
                approved ? "stub_approved" : "stub_rejected",
                msg,
                true
        );
    }

    private void simulateLatency() throws NoirAiException {
        try {
            Thread.sleep(SIMULATED_DELAY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new NoirAiException(NoirAiException.ErrorCode.CANCELLED, "Request cancelled", e);
        }
    }
}
