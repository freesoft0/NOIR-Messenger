package it.octogram.android.noir.bridge;

import android.text.TextUtils;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.ChatActivityEnterView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import it.octogram.android.noir.api.NoirAiModels;
import it.octogram.android.noir.config.NoirConfig;

/**
 * Thin adapter bridging Telegram/OctoGram runtime objects and the pure noir.api DTO layer.
 * This is the only class in the noir package (outside UI) that touches TLRPC/MessageObject.
 */
public final class TelegramContextBridge {

    private static final int MAX_MESSAGE_CHARS = 500;

    private TelegramContextBridge() {
    }

    public static NoirAiModels.ChatContextSnapshot buildContextSnapshot(
            int account,
            long dialogId,
            TLRPC.Chat chat,
            TLRPC.User user,
            List<MessageObject> recentMessages,
            int maxMessages
    ) {
        if (dialogId == 0 && chat == null && user == null) {
            return null;
        }

        String chatType;
        String title;
        if (chat != null) {
            title = chat.title == null ? "" : chat.title;
            if (ChatObject.isChannel(chat)) {
                chatType = chat.megagroup ? "supergroup" : "channel";
            } else {
                chatType = "group";
            }
        } else if (user != null) {
            title = UserObject.getUserName(user);
            chatType = user.bot ? "bot" : "private";
        } else {
            title = "";
            chatType = "unknown";
        }

        List<NoirAiModels.ChatMessageSnippet> snippets = new ArrayList<>();
        if (recentMessages != null && maxMessages > 0) {
            MessagesController messagesController = MessagesController.getInstance(account);
            int limit = Math.min(maxMessages, recentMessages.size());
            for (int i = 0; i < recentMessages.size() && snippets.size() < limit; i++) {
                MessageObject msg = recentMessages.get(i);
                if (msg == null || msg.messageOwner == null) {
                    continue;
                }
                CharSequence rawText = msg.messageText;
                if (TextUtils.isEmpty(rawText) && msg.caption != null) {
                    rawText = msg.caption;
                }
                if (TextUtils.isEmpty(rawText)) {
                    continue;
                }
                String text = rawText.toString().trim();
                if (text.isEmpty()) {
                    continue;
                }
                if (text.length() > MAX_MESSAGE_CHARS) {
                    text = text.substring(0, MAX_MESSAGE_CHARS) + "…";
                }
                boolean out = msg.isOutOwner();
                String senderLabel = out ? "You" : resolveSenderLabel(messagesController, msg);
                snippets.add(new NoirAiModels.ChatMessageSnippet(
                        msg.getId(),
                        senderLabel,
                        out,
                        text,
                        msg.messageOwner.date
                ));
            }
            Collections.reverse(snippets);
        }

        return new NoirAiModels.ChatContextSnapshot(dialogId, chatType, title, snippets);
    }

    private static String resolveSenderLabel(MessagesController mc, MessageObject msg) {
        long fromId = msg.getFromChatId();
        if (fromId > 0) {
            TLRPC.User sender = mc.getUser(fromId);
            if (sender != null) {
                return UserObject.getFirstName(sender);
            }
        } else if (fromId < 0) {
            TLRPC.Chat senderChat = mc.getChat(-fromId);
            if (senderChat != null && !TextUtils.isEmpty(senderChat.title)) {
                return senderChat.title;
            }
        }
        return "Member";
    }

    /**
     * Executes only explicitly approved client-side actions permitted by NoirConfig.
     * Returns a user-visible result message or null if the action is handled server-side.
     */
    public static String applyApprovedClientAction(ChatActivity chatActivity, NoirAiModels.ProposedAction action) {
        if (action == null) {
            return "Некорректное действие.";
        }
        if (action.type == NoirAiModels.ActionType.INSERT_DRAFT) {
            if (!NoirConfig.isAllowInsertDraftAction()) {
                return "Политика безопасности блокирует вставку черновиков.";
            }
            if (chatActivity == null || chatActivity.getChatActivityEnterView() == null) {
                return "Откройте чат, чтобы вставить черновик в поле ввода.";
            }
            String text = action.getTextPayload();
            if (TextUtils.isEmpty(text)) {
                return "Пустой текст черновика.";
            }
            ChatActivityEnterView enterView = chatActivity.getChatActivityEnterView();
            enterView.setFieldText(text);
            enterView.openKeyboard();
            return "Черновик вставлен в поле ввода (не отправлен).";
        }

        if (action.type == NoirAiModels.ActionType.SEND_MESSAGE) {
            if (!NoirConfig.isAllowSendMessageAction()) {
                return "Политика безопасности блокирует отправку сообщений агентом.";
            }
            String text = action.getTextPayload();
            if (TextUtils.isEmpty(text)) {
                return "Пустой текст сообщения.";
            }
            long targetDialogId = action.targetChatId != 0
                    ? action.targetChatId
                    : (chatActivity != null ? chatActivity.getDialogId() : 0L);
            if (targetDialogId == 0L || chatActivity == null) {
                return "Нет целевого чата для отправки.";
            }
            SendMessagesHelper.prepareSendingText(
                    AccountInstance.getInstance(chatActivity.getCurrentAccount()),
                    text,
                    targetDialogId,
                    true,
                    0,
                    0,
                    0
            );
            return "Сообщение отправлено после вашего подтверждения.";
        }

        return null;
    }
}
