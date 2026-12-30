package dev.custom.gboardpatches.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** A drawn QWERTY keyboard showing the current colours, corners, border and font. */
final class KeyboardPreviewView extends View {
    int board, key, keyText, mod, modText, enter, enterText, space, border, toolbar;
    float radius, borderWidth;
    Typeface typeface;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    KeyboardPreviewView(Context context) {
        super(context);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(width, Math.round(width * 0.62f));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float unit = w / 10f;
        float row = h / 5.1f;
        float density = getResources().getDisplayMetrics().density;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(board);
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, 24 * density, 24 * density, paint);

        paint.setColor(toolbar);
        for (int i = 0; i < 7; i++) {
            canvas.drawCircle(w * (i + 0.5f) / 7f, row * 0.5f, row * 0.28f, paint);
        }

        String top = "qwertyuiop";
        for (int i = 0; i < 10; i++) {
            drawKey(canvas, i * unit, row, unit, row, top.substring(i, i + 1),
                    String.valueOf((i + 1) % 10), key, keyText);
        }
        String middle = "asdfghjklñ";
        for (int i = 0; i < 10; i++) {
            drawKey(canvas, i * unit, row * 2, unit, row, middle.substring(i, i + 1), null,
                    key, keyText);
        }
        drawKey(canvas, 0, row * 3, unit * 1.5f, row, "⇧", null, mod, modText);
        String bottom = "zxcvbnm";
        for (int i = 0; i < 7; i++) {
            drawKey(canvas, unit * (1.5f + i), row * 3, unit, row, bottom.substring(i, i + 1),
                    null, key, keyText);
        }
        drawKey(canvas, unit * 8.5f, row * 3, unit * 1.5f, row, "⌫", null, mod, modText);
        drawKey(canvas, 0, row * 4, unit * 1.5f, row, "?123", null, mod, modText);
        drawKey(canvas, unit * 1.5f, row * 4, unit, row, ",", null, key, keyText);
        drawKey(canvas, unit * 2.5f, row * 4, unit, row, "☺", null, mod, modText);
        drawKey(canvas, unit * 3.5f, row * 4, unit * 4f, row, "Español", null, space, keyText);
        drawKey(canvas, unit * 7.5f, row * 4, unit, row, ".", null, key, keyText);
        drawKey(canvas, unit * 8.5f, row * 4, unit * 1.5f, row, "↵", null, enter, enterText);
    }

    private void drawKey(Canvas canvas, float x, float y, float width, float height,
            String label, String hint, int face, int text) {
        float density = getResources().getDisplayMetrics().density;
        float gap = 2 * density;
        rect.set(x + gap, y + gap, x + width - gap, y + height - gap);
        float corner = Math.min(radius * density, rect.height() / 2f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(face);
        canvas.drawRoundRect(rect, corner, corner, paint);
        if (borderWidth > 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(borderWidth * density);
            paint.setColor(border);
            canvas.drawRoundRect(rect, corner, corner, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setColor(text);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(typeface);
        paint.setTextSize(height * (label.length() > 2 ? 0.26f : 0.38f));
        canvas.drawText(label, rect.centerX(), rect.centerY() + height * (hint == null ? 0.13f : 0.2f),
                paint);
        if (hint != null) {
            paint.setTextSize(height * 0.2f);
            canvas.drawText(hint, rect.centerX(), rect.top + height * 0.22f, paint);
        }
    }
}
