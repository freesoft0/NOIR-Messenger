package it.octogram.android.noir.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;

import it.octogram.android.noir.config.NoirConfig;
import it.octogram.android.noir.theme.NoirThemeDefaults;

/**
 * Draws iOS-style rounded grouped cards (#1C1C1E) on pure AMOLED black (#000000)
 * around consecutive non-header/non-shadow rows in RecyclerView settings screens.
 */
public final class NoirRoundedCardHelper {

    public interface GroupClassifier {
        boolean isCardRow(int adapterPosition);
    }

    private NoirRoundedCardHelper() {
    }

    public static RecyclerView.ItemDecoration createCardDecoration(GroupClassifier classifier) {
        return new RecyclerView.ItemDecoration() {
            private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rect = new RectF();

            {
                fillPaint.setColor(NoirThemeDefaults.IOS_SURFACE_1);
                fillPaint.setStyle(Paint.Style.FILL);
                borderPaint.setColor(NoirThemeDefaults.GLASS_CARD_BORDER);
                borderPaint.setStyle(Paint.Style.STROKE);
                borderPaint.setStrokeWidth(Math.max(1f, AndroidUtilities.dpf2(0.5f)));
            }

            @Override
            public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                if (!NoirConfig.isIosRoundedSettingsEnabled()) {
                    return;
                }
                int childCount = parent.getChildCount();
                if (childCount == 0) {
                    return;
                }
                int horizontalInset = AndroidUtilities.dp(12);
                float radius = AndroidUtilities.dpf2(16);

                int i = 0;
                while (i < childCount) {
                    View first = parent.getChildAt(i);
                    int pos = parent.getChildAdapterPosition(first);
                    if (pos == RecyclerView.NO_POSITION || !classifier.isCardRow(pos)) {
                        i++;
                        continue;
                    }

                    int groupStart = i;
                    int groupEnd = i;
                    while (groupEnd + 1 < childCount) {
                        View next = parent.getChildAt(groupEnd + 1);
                        int nextPos = parent.getChildAdapterPosition(next);
                        if (nextPos != RecyclerView.NO_POSITION && classifier.isCardRow(nextPos)) {
                            groupEnd++;
                        } else {
                            break;
                        }
                    }

                    View last = parent.getChildAt(groupEnd);
                    float top = first.getTop() + first.getTranslationY();
                    float bottom = last.getBottom() + last.getTranslationY();
                    if (bottom > top) {
                        rect.set(horizontalInset, top, parent.getWidth() - horizontalInset, bottom);
                        canvas.drawRoundRect(rect, radius, radius, fillPaint);
                        canvas.drawRoundRect(rect, radius, radius, borderPaint);
                    }
                    i = groupEnd + 1;
                }
            }
        };
    }
}
