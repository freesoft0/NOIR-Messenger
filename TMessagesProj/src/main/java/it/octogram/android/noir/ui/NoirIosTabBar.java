package it.octogram.android.noir.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.R;
import org.telegram.ui.Components.LayoutHelper;

import it.octogram.android.noir.config.NoirConfig;
import it.octogram.android.noir.theme.NoirThemeDefaults;

/**
 * Floating frosted-glass iOS-style bottom Tab Bar for NOIR Messenger.
 * Provides quick top-level navigation: Contacts, Calls, Chats, NOIR AI, Settings.
 */
public class NoirIosTabBar extends FrameLayout {

    public enum Tab {
        CONTACTS,
        CALLS,
        CHATS,
        NOIR_AI,
        SETTINGS
    }

    public interface OnTabSelectedListener {
        void onTabSelected(Tab tab);
    }

    private final LinearLayout barContainer;
    private final Tab activeTab;
    private final OnTabSelectedListener listener;

    public NoirIosTabBar(@NonNull Context context, Tab activeTab, OnTabSelectedListener listener) {
        super(context);
        this.activeTab = activeTab;
        this.listener = listener;

        barContainer = new LinearLayout(context);
        barContainer.setOrientation(LinearLayout.HORIZONTAL);
        barContainer.setGravity(Gravity.CENTER_VERTICAL);
        barContainer.setPadding(dp(8), dp(6), dp(8), dp(6));
        barContainer.setBackground(NoirThemeDefaults.createGlassPill(NoirConfig.isIosGlassmorphismEnabled(), 29));
        NoirThemeDefaults.applyElevationIfSupported(barContainer, 12);

        barContainer.addView(createTabView(context, Tab.CONTACTS, R.drawable.msg_contacts, "Контакты"), LayoutHelper.createLinear(0, 48, 1f));
        barContainer.addView(createTabView(context, Tab.CALLS, R.drawable.msg_calls, "Звонки"), LayoutHelper.createLinear(0, 48, 1f));
        barContainer.addView(createTabView(context, Tab.CHATS, R.drawable.msg_discussion, "Чаты"), LayoutHelper.createLinear(0, 48, 1f));
        if (NoirConfig.isAiEnabled() && NoirConfig.isShowAiButtonInDialogs()) {
            barContainer.addView(createAiTabView(context), LayoutHelper.createLinear(0, 48, 1f));
        }
        barContainer.addView(createTabView(context, Tab.SETTINGS, R.drawable.msg_settings, "Настройки"), LayoutHelper.createLinear(0, 48, 1f));

        addView(barContainer, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 60, Gravity.CENTER));
    }

    private FrameLayout createTabView(Context context, Tab tab, int iconRes, String labelText) {
        boolean isActive = tab == activeTab;
        FrameLayout wrap = new FrameLayout(context);
        if (isActive) {
            wrap.setBackground(NoirThemeDefaults.createRoundedSurface(NoirThemeDefaults.IOS_BLUE_SOFT, 0, 0, 22));
        }

        LinearLayout inner = new LinearLayout(context);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setGravity(Gravity.CENTER);

        int tint = isActive ? NoirThemeDefaults.IOS_BLUE_DARK : NoirThemeDefaults.IOS_TEXT_SECONDARY;

        ImageView icon = new ImageView(context);
        icon.setImageResource(iconRes);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setColorFilter(new PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN));
        inner.addView(icon, LayoutHelper.createLinear(22, 22));

        TextView label = new TextView(context);
        label.setText(labelText);
        label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 10);
        label.setTextColor(tint);
        label.setSingleLine(true);
        label.setTypeface(isActive ? Typeface.create("sans-serif-medium", Typeface.NORMAL) : Typeface.DEFAULT);
        inner.addView(label, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));

        wrap.addView(inner, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.CENTER));
        wrap.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).withEndAction(() ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()).start();
            if (listener != null) {
                listener.onTabSelected(tab);
            }
        });
        return wrap;
    }

    private FrameLayout createAiTabView(Context context) {
        FrameLayout wrap = new FrameLayout(context);

        LinearLayout pill = new LinearLayout(context);
        pill.setOrientation(LinearLayout.VERTICAL);
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(NoirThemeDefaults.createRoundedSurface(
                NoirThemeDefaults.IOS_BLUE,
                NoirThemeDefaults.GLASS_BORDER,
                0.5f,
                22
        ));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.aifeatures_solar);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN));
        pill.addView(icon, LayoutHelper.createLinear(20, 20));

        TextView label = new TextView(context);
        label.setText("NOIR AI");
        label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 9);
        label.setTextColor(Color.WHITE);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setSingleLine(true);
        pill.addView(label, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 1, 0, 0));

        wrap.addView(pill, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 44, Gravity.CENTER, 2, 0, 2, 0));
        wrap.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).withEndAction(() ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()).start();
            if (listener != null) {
                listener.onTabSelected(Tab.NOIR_AI);
            }
        });
        return wrap;
    }
}
