package it.octogram.android.noir.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

import java.util.UUID;

import it.octogram.android.app.fragment.PreferencesFragment;
import it.octogram.android.noir.api.NoirAiException;
import it.octogram.android.noir.api.NoirAiModels;
import it.octogram.android.noir.bridge.TelegramContextBridge;
import it.octogram.android.noir.config.NoirConfig;
import it.octogram.android.noir.network.NoirAiService;
import it.octogram.android.noir.theme.NoirThemeDefaults;

/**
 * AMOLED Black + Telegram iOS Blue modal sheet for invoking NOIR AI.
 * Supports optional chat context attachment, live mode badge (STUB / HTTP / NO ENDPOINT),
 * message timeline, and explicit user Approve/Reject cards for proposed actions.
 */
public class NoirAiBottomSheet extends BottomSheet {

    private final BaseFragment parentFragment;
    @Nullable
    private final ChatActivity chatActivity;
    @Nullable
    private final NoirAiModels.ChatContextSnapshot chatContextSnapshot;

    private boolean attachContext;
    private String conversationId = "";
    private NoirAiService.RequestHandle activeRequest;

    private LinearLayout timelineLayout;
    private ScrollView scrollView;
    private EditTextBoldCursor inputField;
    private ImageView sendButton;
    private ProgressBar loadingSpinner;
    private TextView contextToggleView;
    private View emptyWelcomeCard;

    public static void show(@NonNull BaseFragment fragment, @Nullable NoirAiModels.ChatContextSnapshot contextSnapshot) {
        if (fragment.getParentActivity() == null) {
            return;
        }
        NoirAiBottomSheet sheet = new NoirAiBottomSheet(fragment.getParentActivity(), fragment, contextSnapshot);
        fragment.showDialog(sheet);
    }

    public NoirAiBottomSheet(@NonNull Context context, @NonNull BaseFragment parentFragment, @Nullable NoirAiModels.ChatContextSnapshot contextSnapshot) {
        super(context, true);
        this.parentFragment = parentFragment;
        this.chatActivity = parentFragment instanceof ChatActivity ? (ChatActivity) parentFragment : null;
        this.chatContextSnapshot = contextSnapshot;
        this.attachContext = contextSnapshot != null && NoirConfig.isIncludeChatContextByDefault();

        setApplyTopPadding(false);
        setApplyBottomPadding(false);
        setBackgroundColor(NoirThemeDefaults.AMOLED_BLACK);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(NoirThemeDefaults.createRoundedSurface(
                0xFF0A0A0C,
                NoirThemeDefaults.GLASS_BORDER,
                0.75f,
                24
        ));
        root.setPadding(0, dp(8), 0, dp(12));

        // iOS grabber handle
        View grabber = new View(context);
        grabber.setBackground(NoirThemeDefaults.createRoundedSurface(0xFF48484A, 0, 0, 3));
        root.addView(grabber, LayoutHelper.createLinear(38, 4, Gravity.CENTER_HORIZONTAL, 0, 2, 0, 10));

        // Header
        root.addView(buildHeader(context), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 16, 0, 16, 8));

        // Optional chat context pill
        if (chatContextSnapshot != null) {
            root.addView(buildContextBar(context), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 16, 0, 16, 8));
        }

        // Scrollable conversation timeline
        scrollView = new ScrollView(context);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setFillViewport(true);
        timelineLayout = new LinearLayout(context);
        timelineLayout.setOrientation(LinearLayout.VERTICAL);
        timelineLayout.setPadding(dp(16), dp(6), dp(16), dp(10));
        emptyWelcomeCard = buildWelcomeCard(context);
        timelineLayout.addView(emptyWelcomeCard, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 12));
        scrollView.addView(timelineLayout, LayoutHelper.createScroll(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP));
        int maxSheetHeight = Math.max(dp(260), Math.min(dp(420), (int) (AndroidUtilities.displaySize.y * 0.50f)));
        root.addView(scrollView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, maxSheetHeight));

        // Quick prompt chips
        root.addView(buildQuickChips(context), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 8));

        // Composer row
        root.addView(buildComposer(context), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 14, 0, 14, 6));

        setCustomView(root);
        setOnDismissListener(dialog -> {
            if (activeRequest != null) {
                activeRequest.cancel();
                activeRequest = null;
            }
        });
    }

    private View buildHeader(Context context) {
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout iconWrap = new FrameLayout(context);
        iconWrap.setBackground(NoirThemeDefaults.createRoundedSurface(
                NoirThemeDefaults.IOS_BLUE_SOFT,
                NoirThemeDefaults.IOS_BLUE_DARK,
                0.75f,
                12
        ));
        ImageView spark = new ImageView(context);
        spark.setImageResource(R.drawable.aifeatures_solar);
        spark.setColorFilter(new PorterDuffColorFilter(NoirThemeDefaults.IOS_BLUE_DARK, PorterDuff.Mode.SRC_IN));
        iconWrap.addView(spark, LayoutHelper.createFrame(20, 20, Gravity.CENTER));
        header.addView(iconWrap, LayoutHelper.createLinear(36, 36, 0, 0, 10, 0));

        LinearLayout titleCol = new LinearLayout(context);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleLine = new LinearLayout(context);
        titleLine.setOrientation(LinearLayout.HORIZONTAL);
        titleLine.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(context);
        title.setText("NOIR AI");
        title.setTextColor(NoirThemeDefaults.IOS_TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleLine.addView(title, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 0, 8, 0));

        String badgeLabel = NoirAiService.getInstance().getStatusBadgeLabel();
        TextView badge = new TextView(context);
        badge.setText(badgeLabel);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 10);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        int badgeColor = "STUB".equals(badgeLabel)
                ? NoirThemeDefaults.IOS_ORANGE
                : ("NO ENDPOINT".equals(badgeLabel) ? NoirThemeDefaults.IOS_RED : NoirThemeDefaults.IOS_GREEN);
        badge.setTextColor(badgeColor);
        badge.setPadding(dp(7), dp(2), dp(7), dp(2));
        badge.setBackground(NoirThemeDefaults.createRoundedSurface(Color.argb(36, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor)), badgeColor, 0.5f, 8));
        titleLine.addView(badge, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        titleCol.addView(titleLine);

        TextView subtitle = new TextView(context);
        subtitle.setText(NoirAiService.getInstance().isUsingStubMode()
                ? "Заглушка API • MCP остаётся на стороне сервера"
                : "HTTP API • NOIR AI Backend");
        subtitle.setTextColor(NoirThemeDefaults.IOS_TEXT_SECONDARY);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        titleCol.addView(subtitle);

        header.addView(titleCol, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));

        ImageView settingsBtn = createHeaderIconButton(context, R.drawable.msg_settings, () -> {
            dismiss();
            parentFragment.presentFragment(new PreferencesFragment(new NoirAiSettingsUI()));
        });
        header.addView(settingsBtn, LayoutHelper.createLinear(34, 34, 0, 0, 6, 0));

        ImageView closeBtn = createHeaderIconButton(context, R.drawable.ic_close_white, this::dismiss);
        header.addView(closeBtn, LayoutHelper.createLinear(34, 34));
        return header;
    }

    private ImageView createHeaderIconButton(Context context, int iconRes, Runnable onClick) {
        ImageView button = new ImageView(context);
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setImageResource(iconRes);
        button.setColorFilter(new PorterDuffColorFilter(NoirThemeDefaults.IOS_TEXT_SECONDARY, PorterDuff.Mode.SRC_IN));
        button.setBackground(NoirThemeDefaults.createRoundedSurface(NoirThemeDefaults.IOS_SURFACE_1, NoirThemeDefaults.GLASS_CARD_BORDER, 0.5f, 17));
        button.setOnClickListener(v -> onClick.run());
        return button;
    }

    private View buildContextBar(Context context) {
        contextToggleView = new TextView(context);
        contextToggleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        contextToggleView.setPadding(dp(12), dp(7), dp(12), dp(7));
        contextToggleView.setSingleLine(true);
        contextToggleView.setEllipsize(TextUtils.TruncateAt.END);
        updateContextToggleUi();
        contextToggleView.setOnClickListener(v -> {
            attachContext = !attachContext;
            updateContextToggleUi();
        });
        return contextToggleView;
    }

    private void updateContextToggleUi() {
        if (contextToggleView == null || chatContextSnapshot == null) {
            return;
        }
        String label = TextUtils.isEmpty(chatContextSnapshot.title) ? ("Чат #" + chatContextSnapshot.chatId) : chatContextSnapshot.title;
        int msgCount = chatContextSnapshot.messages.size();
        if (attachContext) {
            contextToggleView.setText("● Контекст прикреплён: " + label + " (" + msgCount + " сообщ.) — нажмите, чтобы отключить");
            contextToggleView.setTextColor(NoirThemeDefaults.IOS_BLUE_DARK);
            contextToggleView.setBackground(NoirThemeDefaults.createRoundedSurface(NoirThemeDefaults.IOS_BLUE_SOFT, NoirThemeDefaults.IOS_BLUE_DARK, 0.5f, 12));
        } else {
            contextToggleView.setText("○ Контекст выключен — нажмите, чтобы передать сообщения из «" + label + "»");
            contextToggleView.setTextColor(NoirThemeDefaults.IOS_TEXT_SECONDARY);
            contextToggleView.setBackground(NoirThemeDefaults.createRoundedSurface(NoirThemeDefaults.IOS_SURFACE_1, NoirThemeDefaults.GLASS_CARD_BORDER, 0.5f, 12));
        }
    }

    private View buildWelcomeCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(NoirThemeDefaults.createRoundedSurface(
                NoirThemeDefaults.IOS_SURFACE_1,
                NoirThemeDefaults.GLASS_CARD_BORDER,
                0.75f,
                16
        ));

        TextView heading = new TextView(context);
        heading.setText("Готов к интеграции с NOIR AI Backend");
        heading.setTextColor(NoirThemeDefaults.IOS_TEXT_PRIMARY);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        card.addView(heading, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 4));

        TextView body = new TextView(context);
        body.setText(NoirAiService.getInstance().isUsingStubMode()
                ? "Сейчас активна локальная заглушка API (Stub Mode). Все предложенные действия (черновик, отправка, действие бэкенда) требуют явного ручного подтверждения."
                : "Подключение настроено через HTTP API к NOIR AI Backend. Секреты и Telegram MCP Server хранятся только на серверной стороне.");
        body.setTextColor(NoirThemeDefaults.IOS_TEXT_SECONDARY);
        body.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        body.setLineSpacing(dp(2), 1f);
        card.addView(body);
        return card;
    }

    private View buildQuickChips(Context context) {
        HorizontalScrollView hsv = new HorizontalScrollView(context);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(14), 0, dp(14), 0);

        String[] prompts = chatContextSnapshot != null
                ? new String[]{"Сводка чата", "Предложить черновик ответа", "Тест подтверждения отправки", "Запрос действия backend"}
                : new String[]{"Проверить статус агента", "Список разрешённых действий", "Запрос действия backend"};

        for (String chipText : prompts) {
            TextView chip = new TextView(context);
            chip.setText(chipText);
            chip.setTextColor(NoirThemeDefaults.IOS_TEXT_PRIMARY);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            chip.setPadding(dp(12), dp(7), dp(12), dp(7));
            chip.setBackground(NoirThemeDefaults.createRoundedSurface(
                    NoirThemeDefaults.IOS_SURFACE_1,
                    NoirThemeDefaults.GLASS_BORDER,
                    0.5f,
                    16
            ));
            chip.setOnClickListener(v -> sendPrompt(chipText));
            row.addView(chip, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 0, 8, 0));
        }
        hsv.addView(row);
        return hsv;
    }

    private View buildComposer(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(6), dp(6), dp(6));
        row.setBackground(NoirThemeDefaults.createRoundedSurface(
                NoirThemeDefaults.IOS_SURFACE_1,
                NoirThemeDefaults.GLASS_BORDER,
                0.75f,
                24
        ));

        inputField = new EditTextBoldCursor(context);
        inputField.setBackground(null);
        inputField.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        inputField.setTextColor(NoirThemeDefaults.IOS_TEXT_PRIMARY);
        inputField.setHintTextColor(NoirThemeDefaults.IOS_TEXT_SECONDARY);
        inputField.setCursorColor(NoirThemeDefaults.IOS_BLUE_DARK);
        inputField.setHint("Спросить NOIR AI…");
        inputField.setMaxLines(4);
        inputField.setImeOptions(EditorInfo.IME_ACTION_SEND);
        inputField.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendFromInput();
                return true;
            }
            return false;
        });
        row.addView(inputField, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL, 4, 2, 8, 2));

        FrameLayout sendWrap = new FrameLayout(context);
        sendWrap.setBackground(NoirThemeDefaults.createRoundedSurface(NoirThemeDefaults.IOS_BLUE, 0, 0, 19));
        sendWrap.setOnClickListener(v -> {
            if (activeRequest != null) {
                activeRequest.cancel();
                activeRequest = null;
                setLoading(false);
                addStatusNote("Запрос отменён.");
            } else {
                sendFromInput();
            }
        });

        sendButton = new ImageView(context);
        sendButton.setImageResource(R.drawable.ic_send);
        sendButton.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN));
        sendButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        sendWrap.addView(sendButton, LayoutHelper.createFrame(20, 20, Gravity.CENTER));

        loadingSpinner = new ProgressBar(context);
        loadingSpinner.setIndeterminate(true);
        loadingSpinner.setVisibility(View.GONE);
        sendWrap.addView(loadingSpinner, LayoutHelper.createFrame(22, 22, Gravity.CENTER));

        row.addView(sendWrap, LayoutHelper.createLinear(38, 38));
        return row;
    }

    private void sendFromInput() {
        String prompt = inputField.getText().toString().trim();
        if (prompt.isEmpty()) {
            return;
        }
        inputField.setText("");
        sendPrompt(prompt);
    }

    private void sendPrompt(String prompt) {
        if (!NoirConfig.isAiEnabled()) {
            addErrorCard("NOIR AI отключён в настройках. Включите его в разделе «NOIR AI & Design».");
            return;
        }
        if (activeRequest != null) {
            return;
        }
        if (emptyWelcomeCard != null) {
            emptyWelcomeCard.setVisibility(View.GONE);
        }

        addUserBubble(prompt);
        setLoading(true);

        String requestId = UUID.randomUUID().toString();
        NoirAiModels.ChatContextSnapshot ctx = attachContext ? chatContextSnapshot : null;
        NoirAiModels.AiAgentRequest request = new NoirAiModels.AiAgentRequest(
                requestId,
                conversationId,
                prompt,
                ctx,
                NoirConfig.getAllowedClientActionNames(),
                BuildConfig.BUILD_VERSION_STRING
        );

        activeRequest = NoirAiService.getInstance().sendMessage(request, new NoirAiService.Callback<>() {
            @Override
            public void onSuccess(NoirAiModels.AiAgentResponse response) {
                activeRequest = null;
                setLoading(false);
                if (!TextUtils.isEmpty(response.conversationId)) {
                    conversationId = response.conversationId;
                }
                addAssistantBubble(response);
                for (NoirAiModels.ProposedAction action : response.proposedActions) {
                    addActionCard(request.requestId, response.conversationId, action);
                }
                scrollToBottom();
            }

            @Override
            public void onError(NoirAiException error) {
                activeRequest = null;
                setLoading(false);
                addErrorCard(error.getCode().name() + ": " + error.getMessage());
                scrollToBottom();
            }
        });
        scrollToBottom();
    }

    private void setLoading(boolean loading) {
        sendButton.setVisibility(loading ? View.GONE : View.VISIBLE);
        loadingSpinner.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void addUserBubble(String text) {
        LinearLayout wrap = new LinearLayout(getContext());
        wrap.setGravity(Gravity.END);

        TextView bubble = new TextView(getContext());
        bubble.setText(text);
        bubble.setTextColor(Color.WHITE);
        bubble.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        bubble.setPadding(dp(13), dp(9), dp(13), dp(9));
        bubble.setMaxWidth(dp(260));
        bubble.setBackground(NoirThemeDefaults.createRoundedSurface(NoirThemeDefaults.IOS_BLUE, 0, 0, 16));
        wrap.addView(bubble, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        timelineLayout.addView(wrap, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));
    }

    private void addAssistantBubble(NoirAiModels.AiAgentResponse response) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(13), dp(10), dp(13), dp(10));
        card.setBackground(NoirThemeDefaults.createRoundedSurface(
                NoirThemeDefaults.IOS_SURFACE_1,
                NoirThemeDefaults.GLASS_CARD_BORDER,
                0.75f,
                16
        ));

        TextView meta = new TextView(getContext());
        meta.setText(response.stub ? "NOIR AI • STUB" : "NOIR AI");
        meta.setTextColor(response.stub ? NoirThemeDefaults.IOS_ORANGE : NoirThemeDefaults.IOS_BLUE_DARK);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        meta.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(meta, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 4));

        TextView text = new TextView(getContext());
        text.setText(response.replyText);
        text.setTextColor(NoirThemeDefaults.IOS_TEXT_PRIMARY);
        text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        text.setLineSpacing(dp(2), 1f);
        card.addView(text);

        timelineLayout.addView(card, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));
    }

    private void addActionCard(String requestId, String convId, NoirAiModels.ProposedAction action) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(13), dp(11), dp(13), dp(11));
        card.setBackground(NoirThemeDefaults.createRoundedSurface(
                0xFF141820,
                NoirThemeDefaults.IOS_BLUE_DARK,
                0.75f,
                16
        ));

        TextView title = new TextView(getContext());
        title.setText(action.title);
        title.setTextColor(NoirThemeDefaults.IOS_TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        card.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 3));

        if (!TextUtils.isEmpty(action.description)) {
            TextView desc = new TextView(getContext());
            desc.setText(action.description);
            desc.setTextColor(NoirThemeDefaults.IOS_TEXT_SECONDARY);
            desc.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            card.addView(desc, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 6));
        }

        String previewText = action.getTextPayload();
        if (!TextUtils.isEmpty(previewText)) {
            TextView preview = new TextView(getContext());
            preview.setText(previewText);
            preview.setTextColor(NoirThemeDefaults.IOS_TEXT_PRIMARY);
            preview.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            preview.setPadding(dp(10), dp(7), dp(10), dp(7));
            preview.setBackground(NoirThemeDefaults.createRoundedSurface(NoirThemeDefaults.AMOLED_BLACK, NoirThemeDefaults.IOS_SEPARATOR, 0.5f, 10));
            card.addView(preview, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));
        }

        TextView resultLabel = new TextView(getContext());
        resultLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        resultLabel.setVisibility(View.GONE);

        LinearLayout buttons = new LinearLayout(getContext());
        buttons.setOrientation(LinearLayout.HORIZONTAL);

        TextView approveBtn = createActionPill("Подтвердить", NoirThemeDefaults.IOS_BLUE, Color.WHITE);
        TextView rejectBtn = createActionPill("Отклонить", NoirThemeDefaults.IOS_SURFACE_2, NoirThemeDefaults.IOS_TEXT_PRIMARY);

        approveBtn.setOnClickListener(v -> handleActionDecision(requestId, convId, action, NoirAiModels.ActionDecision.APPROVE, buttons, resultLabel));
        rejectBtn.setOnClickListener(v -> handleActionDecision(requestId, convId, action, NoirAiModels.ActionDecision.REJECT, buttons, resultLabel));

        buttons.addView(approveBtn, LayoutHelper.createLinear(0, 36, 1f, 0, 0, 8, 0));
        buttons.addView(rejectBtn, LayoutHelper.createLinear(0, 36, 1f));
        card.addView(buttons);
        card.addView(resultLabel, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 6, 0, 0));

        timelineLayout.addView(card, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));
    }

    private void handleActionDecision(
            String requestId,
            String convId,
            NoirAiModels.ProposedAction action,
            NoirAiModels.ActionDecision decision,
            View buttonsContainer,
            TextView resultLabel
    ) {
        buttonsContainer.setEnabled(false);
        buttonsContainer.setAlpha(0.5f);
        resultLabel.setVisibility(View.VISIBLE);
        resultLabel.setTextColor(NoirThemeDefaults.IOS_TEXT_SECONDARY);
        resultLabel.setText("Обработка…");

        String localNote = null;
        boolean executedLocally = false;
        if (decision == NoirAiModels.ActionDecision.APPROVE) {
            localNote = TelegramContextBridge.applyApprovedClientAction(chatActivity, action);
            executedLocally = localNote != null && action.type != NoirAiModels.ActionType.BACKEND_ACTION;
        }

        String finalLocalNote = localNote;
        NoirAiModels.ActionDecisionRequest req = new NoirAiModels.ActionDecisionRequest(
                requestId,
                convId,
                action.actionId,
                decision,
                executedLocally
        );

        NoirAiService.getInstance().submitActionDecision(req, new NoirAiService.Callback<>() {
            @Override
            public void onSuccess(NoirAiModels.ActionDecisionResponse resp) {
                buttonsContainer.setVisibility(View.GONE);
                resultLabel.setTextColor(decision == NoirAiModels.ActionDecision.APPROVE ? NoirThemeDefaults.IOS_GREEN : NoirThemeDefaults.IOS_TEXT_SECONDARY);
                String text = finalLocalNote != null ? (finalLocalNote + "\n" + resp.message) : resp.message;
                resultLabel.setText(text);
                scrollToBottom();
            }

            @Override
            public void onError(NoirAiException error) {
                buttonsContainer.setVisibility(View.GONE);
                resultLabel.setTextColor(NoirThemeDefaults.IOS_ORANGE);
                String text = finalLocalNote != null
                        ? (finalLocalNote + "\nНе удалось уведомить backend: " + error.getMessage())
                        : ("Ошибка backend: " + error.getMessage());
                resultLabel.setText(text);
                scrollToBottom();
            }
        });
    }

    private TextView createActionPill(String label, int bgColor, int textColor) {
        TextView btn = new TextView(getContext());
        btn.setText(label);
        btn.setGravity(Gravity.CENTER);
        btn.setTextColor(textColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setBackground(NoirThemeDefaults.createRoundedSurface(bgColor, 0, 0, 18));
        return btn;
    }

    private void addErrorCard(String message) {
        TextView error = new TextView(getContext());
        error.setText(message);
        error.setTextColor(NoirThemeDefaults.IOS_RED);
        error.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        error.setPadding(dp(12), dp(10), dp(12), dp(10));
        error.setBackground(NoirThemeDefaults.createRoundedSurface(0xFF1F1111, NoirThemeDefaults.IOS_RED, 0.75f, 14));
        timelineLayout.addView(error, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));
    }

    private void addStatusNote(String note) {
        TextView tv = new TextView(getContext());
        tv.setText(note);
        tv.setTextColor(NoirThemeDefaults.IOS_TEXT_SECONDARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        tv.setGravity(Gravity.CENTER);
        timelineLayout.addView(tv, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 6));
    }

    private void scrollToBottom() {
        scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
    }
}
