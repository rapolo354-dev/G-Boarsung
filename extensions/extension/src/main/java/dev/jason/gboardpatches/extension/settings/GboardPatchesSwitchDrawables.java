package dev.jason.gboardpatches.extension.settings;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Material 3 Expressive switch drawables shared by the GboardSamsung settings screens. */
public final class GboardPatchesSwitchDrawables {
    public static final int TRACK_WIDTH_DP = 52;
    public static final int TRACK_HEIGHT_DP = 32;
    public static final int THUMB_BOX_DP = 24;
    public static final int HORIZONTAL_PADDING_DP = 0;
    public static final float THUMB_RADIUS_OFF_DP = 8f;
    public static final float THUMB_RADIUS_ON_DP = 12f;
    public static final float THUMB_INSET_DP = 4f;

    // Backward-compatible constants used by the fast-access-bar settings feature.
    // Keep these aliases so the switch redesign does not break existing screens.
    public static final float THUMB_RADIUS_DP = THUMB_RADIUS_OFF_DP;
    public static final int ONE_UI_BLUE_LIGHT = 0xFF0381FE;
    public static final int ONE_UI_BLUE_DARK = 0xFF3E91FF;
    public static final int OFF_TRACK_LIGHT = 0xFF9A999E;
    public static final int OFF_TRACK_DARK = 0xFF646368;

    private static final float TRACK_STROKE_DP = 2f;
    private static final long ANIMATION_DURATION_MS = 220L;

    private GboardPatchesSwitchDrawables() {
    }

    public static final class Colors {
        public final int checkedTrack;
        public final int uncheckedTrack;
        public final int uncheckedOutline;
        public final int checkedThumb;
        public final int uncheckedThumb;
        public final int checkMark;

        public Colors(int checkedTrack, int uncheckedTrack, int uncheckedOutline,
                int checkedThumb, int uncheckedThumb, int checkMark) {
            this.checkedTrack = checkedTrack;
            this.uncheckedTrack = uncheckedTrack;
            this.uncheckedOutline = uncheckedOutline;
            this.checkedThumb = checkedThumb;
            this.uncheckedThumb = uncheckedThumb;
            this.checkMark = checkMark;
        }
    }

    abstract static class AnimatedStateDrawable extends Drawable {
        final float density;
        final Colors colors;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float checkedProgress;
        float pressedProgress;
        private boolean checked;
        private boolean pressed;
        private ValueAnimator checkedAnimator;
        private ValueAnimator pressedAnimator;

        AnimatedStateDrawable(float density, Colors colors) {
            this.density = density;
            this.colors = colors;
        }

        @Override
        public boolean isStateful() {
            return true;
        }

        @Override
        protected boolean onStateChange(int[] state) {
            boolean nextChecked = false;
            boolean nextPressed = false;
            boolean enabled = false;
            if (state != null) {
                for (int value : state) {
                    if (value == android.R.attr.state_checked) {
                        nextChecked = true;
                    } else if (value == android.R.attr.state_pressed) {
                        nextPressed = true;
                    } else if (value == android.R.attr.state_enabled) {
                        enabled = true;
                    }
                }
            }
            nextPressed = nextPressed && enabled;
            boolean changed = false;
            if (nextChecked != checked) {
                checked = nextChecked;
                checkedAnimator = animate(checkedAnimator, checkedProgress,
                        checked ? 1f : 0f, true);
                changed = true;
            }
            if (nextPressed != pressed) {
                pressed = nextPressed;
                pressedAnimator = animate(pressedAnimator, pressedProgress,
                        pressed ? 1f : 0f, false);
                changed = true;
            }
            return changed;
        }

        private ValueAnimator animate(ValueAnimator running, float from, float to,
                boolean checkedChannel) {
            if (running != null) {
                running.cancel();
            }
            if (!canAnimate()) {
                setProgress(checkedChannel, to);
                return null;
            }
            ValueAnimator animator = ValueAnimator.ofFloat(from, to);
            animator.setDuration(ANIMATION_DURATION_MS);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(animation ->
                    setProgress(checkedChannel, (float) animation.getAnimatedValue()));
            animator.start();
            return animator;
        }

        private void setProgress(boolean checkedChannel, float value) {
            if (checkedChannel) {
                checkedProgress = value;
            } else {
                pressedProgress = value;
            }
            invalidateSelf();
        }

        private boolean canAnimate() {
            Callback callback = getCallback();
            return callback instanceof View && ((View) callback).isAttachedToWindow();
        }

        int px(float valueDp) {
            return Math.round(valueDp * density);
        }

        @Override
        public boolean getPadding(Rect padding) {
            int horizontal = px(HORIZONTAL_PADDING_DP);
            padding.set(horizontal, 0, horizontal, 0);
            return true;
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        @SuppressWarnings("deprecation")
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    public static final class TrackDrawable extends AnimatedStateDrawable {
        private final RectF rect = new RectF();

        public TrackDrawable(float density, Colors colors) {
            super(density, colors);
        }

        @Override
        public int getIntrinsicWidth() {
            return px(TRACK_WIDTH_DP);
        }

        @Override
        public int getIntrinsicHeight() {
            return px(TRACK_HEIGHT_DP);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) {
                return;
            }
            float height = Math.min(bounds.height(), px(TRACK_HEIGHT_DP));
            float top = bounds.centerY() - (height / 2f);
            float half = px(TRACK_STROKE_DP) / 2f;
            rect.set(bounds.left + half, top + half, bounds.right - half, top + height - half);
            float radius = rect.height() / 2f;

            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(255);
            paint.setColor(blend(colors.uncheckedTrack, colors.checkedTrack, checkedProgress));
            canvas.drawRoundRect(rect, radius, radius, paint);

            if (checkedProgress < 0.98f) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(px(TRACK_STROKE_DP));
                paint.setColor(colors.uncheckedOutline);
                paint.setAlpha(Math.round(255f * (1f - checkedProgress)));
                canvas.drawRoundRect(rect, radius, radius, paint);
            }
        }
    }

    public static final class ThumbDrawable extends AnimatedStateDrawable {
        private final Path checkPath = new Path();

        public ThumbDrawable(float density, Colors colors) {
            super(density, colors);
        }

        @Override
        public int getIntrinsicWidth() {
            return px(THUMB_BOX_DP);
        }

        @Override
        public int getIntrinsicHeight() {
            return px(THUMB_BOX_DP);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) {
                return;
            }
            float insetPx = THUMB_INSET_DP * density;
            float radiusOff = THUMB_RADIUS_OFF_DP * density;
            float radiusOn = THUMB_RADIUS_ON_DP * density;
            float halfBox = bounds.width() / 2f;
            float desiredOffset = (insetPx + radiusOn) - halfBox;
            float shiftX = desiredOffset * (1f - (2f * checkedProgress));
            float centerX = bounds.exactCenterX() + shiftX;
            float centerY = bounds.exactCenterY();
            float radius = radiusOff + ((radiusOn - radiusOff) * checkedProgress)
                    + (0.5f * density * pressedProgress);

            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(255);
            paint.setColor(blend(colors.uncheckedThumb, colors.checkedThumb, checkedProgress));
            canvas.drawCircle(centerX, centerY, radius, paint);

            if (checkedProgress > 0.12f) {
                float scale = Math.min(1f, checkedProgress / 0.72f);
                float markSize = 7f * density * scale;
                checkPath.reset();
                checkPath.moveTo(centerX - (markSize * 0.48f), centerY);
                checkPath.lineTo(centerX - (markSize * 0.10f), centerY + (markSize * 0.34f));
                checkPath.lineTo(centerX + (markSize * 0.52f), centerY - (markSize * 0.34f));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.8f * density);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setColor(colors.checkMark);
                paint.setAlpha(Math.round(255f * Math.min(1f, checkedProgress / 0.55f)));
                canvas.drawPath(checkPath, paint);
            }
        }
    }

    static int blend(int from, int to, float fraction) {
        float clamped = Math.max(0f, Math.min(1f, fraction));
        float inverse = 1f - clamped;
        return Color.argb(
                Math.round((Color.alpha(from) * inverse) + (Color.alpha(to) * clamped)),
                Math.round((Color.red(from) * inverse) + (Color.red(to) * clamped)),
                Math.round((Color.green(from) * inverse) + (Color.green(to) * clamped)),
                Math.round((Color.blue(from) * inverse) + (Color.blue(to) * clamped)));
    }
}
