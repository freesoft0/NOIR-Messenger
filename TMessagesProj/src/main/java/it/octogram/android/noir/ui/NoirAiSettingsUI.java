package it.octogram.android.noir.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

import it.octogram.android.ConfigProperty;
import it.octogram.android.app.OctoPreferences;
import it.octogram.android.app.PreferencesEntry;
import it.octogram.android.app.fragment.PreferencesFragment;
import it.octogram.android.app.rows.impl.FooterInformativeRow;
import it.octogram.android.app.rows.impl.SliderRow;
import it.octogram.android.app.rows.impl.SwitchRow;
import it.octogram.android.app.rows.impl.TextDetailRow;
import it.octogram.android.app.rows.impl.TextIconRow;
import it.octogram.android.noir.api.NoirAiException;
import it.octogram.android.noir.api.NoirAiModels;
import it.octogram.android.noir.config.NoirConfig;
import it.octogram.android.noir.network.NoirAiService;
import it.octogram.android.noir.theme.NoirThemeDefaults;

/**
 * Modular NOIR Messenger settings screen for NOIR AI Backend integration,
 * action approval policies, and iOS/AMOLED visual options.
 * Preserves OctoGram's own AI settings separately without interference.
 */
public class NoirAiSettingsUI implements PreferencesEntry {

    @NonNull
    @Override
    public OctoPreferences getPreferences(@NonNull PreferencesFragment fragment, @NonNull Context context) {
        ConfigProperty<Boolean> aiEnabled = new ConfigProperty<>("noir_ai_enabled", NoirConfig.isAiEnabled());
        ConfigProperty<Boolean> stubMode = new ConfigProperty<>("noir_ai_stub_mode", NoirConfig.isStubModeEnabled());
        ConfigProperty<Boolean> requireHttps = new ConfigProperty<>("noir_ai_require_https", NoirConfig.isRequireHttps());
        ConfigProperty<Boolean> includeContext = new ConfigProperty<>("noir_ai_include_chat_context", NoirConfig.isIncludeChatContextByDefault());
        ConfigProperty<Integer> contextLimit = new ConfigProperty<>("noir_ai_context_message_limit", NoirConfig.getContextMessageLimit());
        ConfigProperty<Boolean> allowDraft = new ConfigProperty<>("noir_ai_allow_insert_draft", NoirConfig.isAllowInsertDraftAction());
        ConfigProperty<Boolean> allowSend = new ConfigProperty<>("noir_ai_allow_send_message", NoirConfig.isAllowSendMessageAction());
        ConfigProperty<Boolean> allowBackend = new ConfigProperty<>("noir_ai_allow_backend_action", NoirConfig.isAllowBackendAction());
        ConfigProperty<Boolean> showDialogsBtn = new ConfigProperty<>("noir_ai_show_in_dialogs", NoirConfig.isShowAiButtonInDialogs());
        ConfigProperty<Boolean> showChatBtn = new ConfigProperty<>("noir_ai_show_in_chat", NoirConfig.isShowAiButtonInChat());
        ConfigProperty<Boolean> iosTabBar = new ConfigProperty<>("noir_ios_tab_bar", NoirConfig.isIosBottomTabBarEnabled());
        ConfigProperty<Boolean> iosGlass = new ConfigProperty<>("noir_ios_glassmorphism", NoirConfig.isIosGlassmorphismEnabled());
        ConfigProperty<Boolean> iosCards = new ConfigProperty<>("noir_ios_rounded_settings", NoirConfig.isIosRoundedSettingsEnabled());

        String currentUrl = NoirConfig.getBackendBaseUrl();
        String urlDisplay = currentUrl.isEmpty()
                ? "Не задан (включите Endpoint после готовности NOIR AI Backend)"
                : currentUrl;

        String credsStatus = BuildVars.hasTelegramApiCredentials()
                ? "Заданы через local.properties / BuildConfig (значения скрыты)"
                : "Не заданы (укажите свои TELEGRAM_APP_ID / TELEGRAM_APP_HASH в local.properties)";

        return OctoPreferences.builder("NOIR AI & Design")
                .category("NOIR AI Backend", category -> {
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> NoirConfig.setAiEnabled(aiEnabled.getValue()))
                            .preferenceValue(aiEnabled)
                            .title("Включить NOIR AI")
                            .description("Кнопка и шторка взаимодействия с будущим NOIR AI Backend")
                            .build());
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> {
                                NoirConfig.setStubModeEnabled(stubMode.getValue());
                                fragment.reloadUIAfterValueUpdate();
                            })
                            .preferenceValue(stubMode)
                            .title("Режим заглушки (Stub Mode)")
                            .description("Локальная симуляция ответов до подключения реального NOIR AI Backend")
                            .build());
                    category.row(new TextDetailRow.TextDetailRowBuilder()
                            .onClick(() -> showBackendUrlDialog(fragment, context))
                            .icon(R.drawable.msg_link)
                            .title("NOIR AI Backend Base URL")
                            .description(urlDisplay)
                            .build());
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> NoirConfig.setRequireHttps(requireHttps.getValue()))
                            .preferenceValue(requireHttps)
                            .title("Требовать HTTPS")
                            .description("Рекомендуется для безопасной связи с NOIR AI Backend")
                            .build());
                    category.row(new TextIconRow.TextIconRowBuilder()
                            .onClick(() -> testBackendHealth(fragment, context))
                            .isBlue(true)
                            .icon(R.drawable.msg_info)
                            .title("Проверить статус (" + NoirAiService.getInstance().getStatusBadgeLabel() + ")")
                            .build());
                    category.row(new TextIconRow.TextIconRowBuilder()
                            .onClick(() -> NoirAiBottomSheet.show(fragment, null))
                            .icon(R.drawable.aifeatures_solar)
                            .title("Открыть окно NOIR AI")
                            .build());
                })
                .row(new FooterInformativeRow.FooterInformativeRowBuilder()
                        .title("MCP Server остаётся строго на стороне инфраструктуры NOIR AI. Не вводите в клиент секреты, токены MCP или ключи LLM.")
                        .build())
                .category("Контекст и кнопки", category -> {
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> NoirConfig.setIncludeChatContextByDefault(includeContext.getValue()))
                            .preferenceValue(includeContext)
                            .title("Прикреплять контекст чата по умолчанию")
                            .description("Передавать последние текстовые сообщения текущего чата при вызове из чата")
                            .build());
                    category.row(new SliderRow.SliderRowBuilder()
                            .min(NoirConfig.MIN_CONTEXT_LIMIT)
                            .max(NoirConfig.MAX_CONTEXT_LIMIT)
                            .onSelected(() -> NoirConfig.setContextMessageLimit(contextLimit.getValue()))
                            .preferenceValue(contextLimit)
                            .build());
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> NoirConfig.setShowAiButtonInDialogs(showDialogsBtn.getValue()))
                            .preferenceValue(showDialogsBtn)
                            .title("Кнопка NOIR AI в списке чатов")
                            .build());
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> NoirConfig.setShowAiButtonInChat(showChatBtn.getValue()))
                            .preferenceValue(showChatBtn)
                            .title("Кнопка NOIR AI в чате")
                            .build());
                })
                .category("Политика действий (с подтверждением)", category -> {
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> NoirConfig.setAllowInsertDraftAction(allowDraft.getValue()))
                            .preferenceValue(allowDraft)
                            .title("Разрешить вставку черновиков")
                            .description("Текст вставляется в поле ввода только после нажатия «Подтвердить»")
                            .build());
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> NoirConfig.setAllowSendMessageAction(allowSend.getValue()))
                            .preferenceValue(allowSend)
                            .title("Разрешить отправку сообщений")
                            .description("Никогда не отправляется скрытно — требуется ручное подтверждение")
                            .build());
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> NoirConfig.setAllowBackendAction(allowBackend.getValue()))
                            .preferenceValue(allowBackend)
                            .title("Разрешить серверные действия")
                            .description("Отправка подтверждения на NOIR AI Backend после одобрения пользователем")
                            .build());
                })
                .category("NOIR AMOLED & iOS дизайн", category -> {
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> {
                                NoirConfig.setIosBottomTabBarEnabled(iosTabBar.getValue());
                                fragment.showRestartTooltip();
                            })
                            .preferenceValue(iosTabBar)
                            .title("Нижний iOS Tab Bar")
                            .description("Плавающая стеклянная панель: Контакты, Звонки, Чаты, AI, Настройки")
                            .build());
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> {
                                NoirConfig.setIosGlassmorphismEnabled(iosGlass.getValue());
                                fragment.showRestartTooltip();
                            })
                            .preferenceValue(iosGlass)
                            .title("Эффект стекла / Glassmorphism")
                            .description("Полупрозрачные панели и границы поверх AMOLED #000000")
                            .build());
                    category.row(new SwitchRow.SwitchRowBuilder()
                            .onPostUpdate(() -> {
                                NoirConfig.setIosRoundedSettingsEnabled(iosCards.getValue());
                                fragment.reloadUIAfterValueUpdate();
                            })
                            .preferenceValue(iosCards)
                            .title("Скруглённые секции настроек (iOS)")
                            .description("Группировка строк в карточки #1C1C1E на чёрном фоне")
                            .build());
                })
                .category("Сборка NOIR Messenger", category -> {
                    category.row(new TextDetailRow.TextDetailRowBuilder()
                            .icon(R.drawable.msg_secret)
                            .title("Telegram API Credentials")
                            .description(credsStatus)
                            .build());
                    category.row(new TextDetailRow.TextDetailRowBuilder()
                            .icon(R.drawable.msg_info)
                            .title("Application ID")
                            .description("com.noir.messenger • AMOLED #000000 • iOS Blue")
                            .build());
                })
                .build();
    }

    private void showBackendUrlDialog(PreferencesFragment fragment, Context context) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("NOIR AI Backend Base URL");
        builder.setMessage("Введите базовый HTTPS URL существующего NOIR AI Backend (без пути /v1/...). Оставьте пустым, пока endpoint не готов. Секреты MCP сюда вводить нельзя.");

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(8), AndroidUtilities.dp(24), AndroidUtilities.dp(4));

        EditTextBoldCursor editText = new EditTextBoldCursor(context);
        editText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        editText.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        editText.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        editText.setHint("https://your-backend-host");
        editText.setSingleLine(true);
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        editText.setBackground(NoirThemeDefaults.createRoundedSurface(
                NoirThemeDefaults.IOS_SURFACE_2,
                NoirThemeDefaults.GLASS_CARD_BORDER,
                0.75f,
                12
        ));
        editText.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(10), AndroidUtilities.dp(12), AndroidUtilities.dp(10));
        editText.setText(NoirConfig.getBackendBaseUrl());
        editText.setSelection(editText.getText().length());
        container.addView(editText, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL));

        builder.setView(container);
        builder.setPositiveButton(getString(R.string.Save), (dialog, which) -> {
            String entered = editText.getText().toString().trim();
            if (!entered.isEmpty() && !NoirConfig.isValidBackendUrl(entered, NoirConfig.isRequireHttps())) {
                BulletinFactory.of(fragment).createErrorBulletin(
                        NoirConfig.isRequireHttps() ? "Нужен корректный HTTPS URL" : "Нужен корректный HTTP(S) URL"
                ).show();
                return;
            }
            NoirConfig.setBackendBaseUrl(entered);
            fragment.reloadUIAfterValueUpdate();
            BulletinFactory.of(fragment).createSimpleBulletin(R.drawable.msg_info,
                    entered.isEmpty() ? "URL очищен" : "Backend URL сохранён").show();
        });
        builder.setNeutralButton("Очистить", (dialog, which) -> {
            NoirConfig.setBackendBaseUrl("");
            fragment.reloadUIAfterValueUpdate();
        });
        builder.setNegativeButton(getString(R.string.Cancel), null);
        fragment.showDialog(builder.create());
    }

    private void testBackendHealth(PreferencesFragment fragment, Context context) {
        AlertDialog progress = new AlertDialog(context, AlertDialog.ALERT_TYPE_SPINNER);
        progress.setCanCancel(true);
        NoirAiService.RequestHandle handle = NoirAiService.getInstance().checkHealth(new NoirAiService.Callback<>() {
            @Override
            public void onSuccess(NoirAiModels.BackendHealthStatus result) {
                progress.dismiss();
                AlertDialog.Builder ok = new AlertDialog.Builder(context);
                ok.setTitle("Статус: " + result.statusLabel);
                ok.setMessage(result.message);
                ok.setPositiveButton("OK", null);
                fragment.showDialog(ok.create());
            }

            @Override
            public void onError(NoirAiException error) {
                progress.dismiss();
                AlertDialog.Builder err = new AlertDialog.Builder(context);
                err.setTitle("Ошибка (" + error.getCode().name() + ")");
                err.setMessage(error.getMessage());
                err.setPositiveButton("OK", null);
                fragment.showDialog(err.create());
            }
        });
        progress.setOnCancelListener(d -> handle.cancel());
        progress.show();
    }
}
