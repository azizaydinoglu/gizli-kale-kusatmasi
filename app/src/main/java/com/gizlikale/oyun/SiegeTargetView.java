package com.gizlikale.oyun;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * Canli 2D Kale & Lanetli Kule sahnesi (Android 5.1 Lollipop'ta 60 FPS akici).
 * Altin kale turunda dalgalanan bayraklar ve isik huzmeleri,
 * lanetli turda mor sis, simsek ve suzulen hayalet cizer.
 */
public class SiegeTargetView extends View {

    private int potValue = 500;
    private boolean rolloverBonus = false;
    private float animPhase = 0f;
    private boolean animating = false;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!animating) return;
            animPhase += 0.08f;
            if (animPhase > 628f) animPhase = 0f;
            invalidate();
            postDelayed(this, 33);
        }
    };

    public SiegeTargetView(Context context) {
        super(context);
        init();
    }

    public SiegeTargetView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SiegeTargetView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
    }

    public void setTarget(int totalPot, boolean hasRollover) {
        this.potValue = totalPot;
        this.rolloverBonus = hasRollover;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animating = true;
        removeCallbacks(tickRunnable);
        post(tickRunnable);
    }

    @Override
    protected void onDetachedFromWindow() {
        animating = false;
        removeCallbacks(tickRunnable);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) * 0.44f;

        if (potValue < 0) {
            drawHauntedTower(canvas, cx, cy, r);
        } else {
            drawGoldenCastle(canvas, cx, cy, r);
        }
    }

    private void drawGoldenCastle(Canvas canvas, float cx, float cy, float r) {
        // Donen altin isik huzmeleri
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(rolloverBonus ? 95 : 60, 255, 201, 60));
        canvas.save();
        canvas.rotate((animPhase * 12f) % 360f, cx, cy);
        for (int i = 0; i < 10; i++) {
            canvas.save();
            canvas.rotate(i * 36f, cx, cy);
            path.reset();
            path.moveTo(cx, cy);
            path.lineTo(cx - r * 0.16f, cy - r * 1.15f);
            path.lineTo(cx + r * 0.16f, cy - r * 1.15f);
            path.close();
            canvas.drawPath(path, paint);
            canvas.restore();
        }
        canvas.restore();

        float bob = (float) Math.sin(animPhase * 1.5f) * r * 0.04f;
        cy += bob;

        // Orta kale govdesi
        paint.setColor(Color.rgb(198, 146, 20));
        rect.set(cx - r * 0.62f, cy - r * 0.15f, cx + r * 0.62f, cy + r * 0.65f);
        canvas.drawRoundRect(rect, r * 0.10f, r * 0.10f, paint);

        // Sol ve sag kuleler
        paint.setColor(Color.rgb(225, 172, 34));
        rect.set(cx - r * 0.78f, cy - r * 0.48f, cx - r * 0.36f, cy + r * 0.65f);
        canvas.drawRoundRect(rect, r * 0.08f, r * 0.08f, paint);

        rect.set(cx + r * 0.36f, cy - r * 0.48f, cx + r * 0.78f, cy + r * 0.65f);
        canvas.drawRoundRect(rect, r * 0.08f, r * 0.08f, paint);

        // Kirmizi sivri catilar
        paint.setColor(Color.rgb(235, 64, 78));
        drawRoof(canvas, cx - r * 0.57f, cy - r * 0.48f, r * 0.26f, r * 0.36f);
        drawRoof(canvas, cx + r * 0.57f, cy - r * 0.48f, r * 0.26f, r * 0.36f);

        // Dalgalanan kucuk bayraklar
        float flagWave = (float) Math.sin(animPhase * 3.0f) * r * 0.06f;
        paint.setColor(Color.rgb(255, 224, 90));
        drawFlag(canvas, cx - r * 0.57f, cy - r * 0.84f, r * 0.26f, flagWave);
        drawFlag(canvas, cx + r * 0.57f, cy - r * 0.84f, r * 0.26f, -flagWave);

        // Kale kapisi
        paint.setColor(Color.rgb(42, 28, 62));
        rect.set(cx - r * 0.20f, cy + r * 0.15f, cx + r * 0.20f, cy + r * 0.65f);
        canvas.drawRoundRect(rect, r * 0.18f, r * 0.18f, paint);

        // Parlayan altin tac
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(r * 0.52f);
        canvas.drawText("\uD83D\uDC51", cx, cy + r * 0.02f, textPaint);

        // Alt deger rozeti
        drawBadge(canvas, cx, cy + r * 0.80f, "+" + potValue + " ALTIN",
                Color.rgb(255, 201, 60), Color.rgb(34, 20, 0));
    }

    private void drawHauntedTower(Canvas canvas, float cx, float cy, float r) {
        // Mor sis halkalari
        paint.setStyle(Paint.Style.FILL);
        float pulse = 1f + 0.08f * (float) Math.sin(animPhase * 2.2f);
        paint.setColor(Color.argb(80, 178, 92, 255));
        canvas.drawCircle(cx, cy, r * 0.96f * pulse, paint);
        paint.setColor(Color.argb(120, 92, 26, 138));
        canvas.drawCircle(cx, cy, r * 0.72f, paint);

        // Koyu lanetli kule silueti
        paint.setColor(Color.rgb(55, 22, 84));
        rect.set(cx - r * 0.36f, cy - r * 0.45f, cx + r * 0.36f, cy + r * 0.62f);
        canvas.drawRoundRect(rect, r * 0.12f, r * 0.12f, paint);

        // Suzulen hayalet
        float bob = (float) Math.sin(animPhase * 2.4f) * r * 0.10f;
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(r * 0.88f);
        canvas.drawText("\uD83D\uDC7B", cx, cy + r * 0.22f + bob, textPaint);

        // Alt ceza rozeti
        drawBadge(canvas, cx, cy + r * 0.80f, potValue + " LANET",
                Color.rgb(255, 71, 87), Color.WHITE);
    }

    private void drawRoof(Canvas canvas, float cx, float baseY, float halfW, float h) {
        path.reset();
        path.moveTo(cx - halfW, baseY);
        path.lineTo(cx, baseY - h);
        path.lineTo(cx + halfW, baseY);
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawFlag(Canvas canvas, float x, float y, float len, float wave) {
        path.reset();
        path.moveTo(x, y);
        path.lineTo(x + len, y + wave);
        path.lineTo(x, y + len * 0.55f);
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawBadge(Canvas canvas, float cx, float cy, String label, int bg, int fg) {
        textPaint.setTextSize(Math.max(20f, getHeight() * 0.135f));
        float tw = textPaint.measureText(label);
        float px = 22f;
        float py = 10f;
        rect.set(cx - tw / 2f - px, cy - textPaint.getTextSize() * 0.72f - py,
                cx + tw / 2f + px, cy + py * 1.1f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(bg);
        canvas.drawRoundRect(rect, 20f, 20f, paint);
        textPaint.setColor(fg);
        canvas.drawText(label, cx, cy, textPaint);
    }
}
