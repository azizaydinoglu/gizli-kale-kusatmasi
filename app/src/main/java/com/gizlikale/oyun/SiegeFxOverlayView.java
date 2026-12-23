package com.gizlikale.oyun;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Carpisan kart simsekleri, altin yagmuru, mor lanet sisleri,
 * konfeti ve ucan tezahurat emojileri icin hafif parcacik katmani.
 */
public class SiegeFxOverlayView extends View {

    private static class Particle {
        float x, y, vx, vy, gravity, size, alpha, decay;
        int color;
        String text;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();
    private boolean running = false;

    private final Runnable loopRunnable = new Runnable() {
        @Override
        public void run() {
            if (particles.isEmpty()) {
                running = false;
                invalidate();
                return;
            }
            Iterator<Particle> it = particles.iterator();
            while (it.hasNext()) {
                Particle p = it.next();
                p.x += p.vx;
                p.y += p.vy;
                p.vy += p.gravity;
                p.alpha -= p.decay;
                if (p.alpha <= 0f || p.y > getHeight() + 140f || p.y < -180f) {
                    it.remove();
                }
            }
            invalidate();
            if (!particles.isEmpty()) {
                postDelayed(this, 25);
            } else {
                running = false;
            }
        }
    };

    public SiegeFxOverlayView(Context context) {
        super(context);
        init();
    }

    public SiegeFxOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SiegeFxOverlayView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
    }

    public void burstClash() {
        burstIcons(new String[]{"\u26A1", "\uD83D\uDCA5", "\uD83D\uDD25"}, 18);
    }

    public void burstGold() {
        burstIcons(new String[]{"\uD83D\uDC51", "\u2B50", "\uD83D\uDC8E"}, 20);
    }

    public void burstCurse() {
        burstIcons(new String[]{"\uD83D\uDC7B", "\u26A1"}, 14);
    }

    private void burstIcons(String[] icons, int count) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        for (int i = 0; i < count; i++) {
            Particle p = new Particle();
            p.x = w * (0.20f + rnd.nextFloat() * 0.60f);
            p.y = h * (0.35f + rnd.nextFloat() * 0.30f);
            p.vx = (rnd.nextFloat() - 0.5f) * 16f;
            p.vy = -8f - rnd.nextFloat() * 12f;
            p.gravity = 0.45f;
            p.size = 42f + rnd.nextFloat() * 24f;
            p.alpha = 255f;
            p.decay = 3.8f;
            p.color = Color.WHITE;
            p.text = icons[i % icons.length];
            particles.add(p);
        }
        startLoop();
    }

    public void floatReaction(String emoji) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || emoji == null) return;

        for (int i = 0; i < 6; i++) {
            Particle p = new Particle();
            p.x = w * (0.14f + rnd.nextFloat() * 0.72f);
            p.y = h * (0.80f + rnd.nextFloat() * 0.14f);
            p.vx = (rnd.nextFloat() - 0.5f) * 3f;
            p.vy = -8f - rnd.nextFloat() * 4.5f;
            p.gravity = -0.04f;
            p.size = 56f + rnd.nextFloat() * 22f;
            p.alpha = 255f;
            p.decay = 3.2f;
            p.color = Color.WHITE;
            p.text = emoji;
            particles.add(p);
        }
        startLoop();
    }

    public void burstConfetti() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        int[] colors = new int[]{
                Color.rgb(255, 201, 60), Color.rgb(199, 125, 255),
                Color.rgb(90, 242, 155), Color.rgb(255, 107, 129), Color.rgb(56, 217, 255)
        };
        for (int i = 0; i < 48; i++) {
            Particle p = new Particle();
            p.x = rnd.nextFloat() * w;
            p.y = -20f - rnd.nextFloat() * 200f;
            p.vx = (rnd.nextFloat() - 0.5f) * 5.5f;
            p.vy = 4.5f + rnd.nextFloat() * 7.5f;
            p.gravity = 0.14f;
            p.size = 11f + rnd.nextFloat() * 12f;
            p.alpha = 255f;
            p.decay = 1.9f;
            p.color = colors[i % colors.length];
            p.text = (i % 7 == 0) ? "\uD83D\uDC51" : null;
            particles.add(p);
        }
        startLoop();
    }

    private void startLoop() {
        if (!running) {
            running = true;
            removeCallbacks(loopRunnable);
            post(loopRunnable);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for (Particle p : particles) {
            int a = Math.max(0, Math.min(255, (int) p.alpha));
            if (p.text != null) {
                textPaint.setColor(p.color);
                textPaint.setAlpha(a);
                textPaint.setTextSize(p.size);
                canvas.drawText(p.text, p.x, p.y, textPaint);
            } else {
                paint.setColor(p.color);
                paint.setAlpha(a);
                canvas.drawRect(p.x - p.size / 2f, p.y - p.size / 2f,
                        p.x + p.size / 2f, p.y + p.size / 2f, paint);
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        removeCallbacks(loopRunnable);
        particles.clear();
        super.onDetachedFromWindow();
    }
}
