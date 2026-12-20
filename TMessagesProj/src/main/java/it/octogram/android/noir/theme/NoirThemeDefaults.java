package it.octogram.android.noir.theme;

import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;

/**
 * Centralized AMOLED Black & Telegram iOS Blue visual constants and surface helpers
 * for NOIR Messenger UI components.
 */
public final class NoirThemeDefaults {

    // Pure AMOLED Black & iOS Dark Elevated Surfaces
    public static final int AMOLED_BLACK = 0xFF000000;
    public static final int IOS_SURFACE_1 = 0xFF1C1C1E;
    public static final int IOS_SURFACE_2 = 0xFF2C2C2E;
    public static final int IOS_SURFACE_3 = 0xFF3A3A3C;

    // Telegram iOS Blue Accents
    public static final int IOS_BLUE = 0xFF007AFF;
    public static final int IOS_BLUE_DARK = 0xFF2990FF;
    public static final int IOS_BLUE_SOFT = 0x262990FF;

    // Semantic iOS Colors
    public static final int IOS_GREEN = 0xFF34C759;
    public static final int IOS_RED = 0xFFFF453A;
    public static final int IOS_ORANGE = 0xFFFF9F0A;
    public static final int IOS_TEXT_PRIMARY = 0xFFFFFFFF;
    public static final int IOS_TEXT_SECONDARY = 0xFF8E8E93;
    public static final int IOS_SEPARATOR = 0xFF2C2C2E;

    // Frosted Glass Tokens (for OLED dark glassmorphism)
    public static final int GLASS_BAR_BG = 0xCC121214;
    public static final int GLASS_BAR_SOLID = 0xF20A0A0C;
    public static final int GLASS_PILL_BG = 0x332990FF;
    public static final int GLASS_BORDER = 0x2BFFFFFF;
    public static final int GLASS_CARD_BORDER = 0x1AFFFFFF;

    private NoirThemeDefaults() {
    }

    public static GradientDrawable createRoundedSurface(int fillColor, int strokeColor, float strokeDp, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fillColor);
        drawable.setCornerRadius(AndroidUtilities.dpf2(radiusDp));
        if (strokeDp > 0 && strokeColor != 0) {
            drawable.setStroke(Math.max(1, AndroidUtilities.dp(strokeDp)), strokeColor);
        }
        return drawable;
    }

    public static GradientDrawable createGlassPill(boolean glassEnabled, float radiusDp) {
        int bg = glassEnabled ? GLASS_BAR_BG : GLASS_BAR_SOLID;
        int stroke = glassEnabled ? GLASS_BORDER : IOS_SEPARATOR;
        return createRoundedSurface(bg, stroke, 0.75f, radiusDp);
    }

    public static void applyElevationIfSupported(View view, float elevationDp) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            view.setElevation(AndroidUtilities.dpf2(elevationDp));
        }
    }
}
