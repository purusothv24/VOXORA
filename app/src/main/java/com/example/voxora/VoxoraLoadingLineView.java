package com.example.voxora;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.core.content.ContextCompat;

public class VoxoraLoadingLineView extends View {

    private static final long ANIMATION_DURATION_MS = 1900L;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator animator;
    private float progress;

    public VoxoraLoadingLineView(Context context) {
        this(context, null);
    }

    public VoxoraLoadingLineView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public VoxoraLoadingLineView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setColor(ContextCompat.getColor(context, R.color.app_outline));

        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);
        headPaint.setStyle(Paint.Style.FILL);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void start() {
        cancel();
        progress = 0f;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(ANIMATION_DURATION_MS);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(valueAnimator -> {
            progress = (float) valueAnimator.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    public void cancel() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float startX = 2f * density;
        float endX = getWidth() - startX;
        float centerY = getHeight() / 2f;
        float headX = startX + (endX - startX) * progress;

        trackPaint.setStrokeWidth(3f * density);
        canvas.drawLine(startX, centerY, endX, centerY, trackPaint);

        if (progress <= 0f) {
            return;
        }

        glowPaint.setStrokeWidth(3f * density);
        glowPaint.setShader(new LinearGradient(
                startX,
                centerY,
                endX,
                centerY,
                new int[]{
                        Color.rgb(27, 220, 255),
                        Color.rgb(56, 144, 255),
                        Color.rgb(205, 112, 255)
                },
                null,
                Shader.TileMode.CLAMP
        ));
        glowPaint.setShadowLayer(10f * density, 0f, 0f, Color.rgb(74, 173, 255));
        canvas.drawLine(startX, centerY, headX, centerY, glowPaint);
        glowPaint.clearShadowLayer();
        glowPaint.setShader(null);

        headPaint.setShader(new RadialGradient(
                headX,
                centerY,
                14f * density,
                new int[]{
                        Color.argb(235, 206, 244, 255),
                        Color.argb(140, 103, 167, 255),
                        Color.argb(0, 193, 104, 255)
                },
                null,
                Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(headX, centerY, 14f * density, headPaint);
        headPaint.setShader(null);
    }
}
