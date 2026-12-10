package id.ayunwall.app;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.service.wallpaper.WallpaperService;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.SurfaceHolder;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Live wallpaper AyunWall.
 * Mode Ayun: foto digambar sebagai mesh 54 kolom; titik mesh berbobot penanda
 * meregang mengikuti sensor gerak + riak sentuhan, fisika pegas.
 * Mode Bentuk: foto dalam bentuk saat terkunci, mengembang saat kunci dibuka.
 */
public class AyunWallpaperService extends WallpaperService {
    @Override
    public Engine onCreateEngine() {
        return new AyunEngine();
    }

    private static final class Ripple {
        final float x, y;
        final long t0;
        Ripple(float x, float y, long t0) { this.x = x; this.y = y; this.t0 = t0; }
    }

    private class AyunEngine extends Engine implements SensorEventListener,
            SharedPreferences.OnSharedPreferenceChangeListener {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private SensorManager sensorManager;
        private KeyguardManager keyguard;
        private PowerManager power;
        private BroadcastReceiver receiver;

        private int width, height;
        private boolean visible, destroyed, loaded;
        private String mode = WallStore.MODE_ORIGIN;
        private Bitmap photo;        // foto seukuran permukaan (mode Ayun) / foto asli (Bentuk)
        private PixelScene.PixelParams pp;
        private float strength = 45f, elasticity = 55f;
        private boolean touchShake = true;

        // mesh mode Ayun
        private static final int GRID_COLS = 54;
        private int gridRows;
        private float[] baseVerts, verts, weights;
        private float springX, springY, velX, velY, targetX, targetY;
        private float baseAx, baseAy;
        private boolean sensorBaseSet;
        private long lastFrameNs, lastRippleMs;
        private final List<Ripple> ripples = new ArrayList<>();
        private float touchTargetX, touchTargetY;
        private boolean touching;

        // mode Bentuk
        private float expand, expandTarget;
        private boolean previewExpanded;
        private Boolean lastLocked;

        private final Choreographer.FrameCallback frameCb = new Choreographer.FrameCallback() {
            @Override
            public void doFrame(long frameTimeNs) {
                if (destroyed || !visible) return;
                step(frameTimeNs);
                drawFrame();
                if (needsFrames()) Choreographer.getInstance().postFrameCallback(this);
            }
        };

        private final Runnable pollRun = new Runnable() {
            @Override
            public void run() {
                if (destroyed || !visible) return;
                pollKeyguard();
                handler.postDelayed(this, 300);
            }
        };

        @Override
        public void onCreate(SurfaceHolder surfaceHolder) {
            super.onCreate(surfaceHolder);
            setTouchEventsEnabled(true);
            sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
            keyguard = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            power = (PowerManager) getSystemService(Context.POWER_SERVICE);
            WallStore.prefs(AyunWallpaperService.this).registerOnSharedPreferenceChangeListener(this);
            receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    String a = intent.getAction();
                    if (Intent.ACTION_USER_PRESENT.equals(a)) {
                        animateExpand(1f);
                    } else if (Intent.ACTION_SCREEN_OFF.equals(a)) {
                        expand = 0f; expandTarget = 0f; previewExpanded = false;
                        stopSensing();
                    } else if (Intent.ACTION_SCREEN_ON.equals(a)) {
                        refresh();
                    } else if (PowerManager.ACTION_POWER_SAVE_MODE_CHANGED.equals(a)) {
                        refresh();
                    }
                }
            };
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_SCREEN_OFF);
            f.addAction(Intent.ACTION_USER_PRESENT);
            f.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
            registerReceiver(receiver, f);
        }

        @Override
        public void onDestroy() {
            destroyed = true;
            stopSensing();
            handler.removeCallbacks(pollRun);
            Choreographer.getInstance().removeFrameCallback(frameCb);
            WallStore.prefs(AyunWallpaperService.this).unregisterOnSharedPreferenceChangeListener(this);
            if (receiver != null) {
                try { unregisterReceiver(receiver); } catch (Exception ignored) {}
            }
            super.onDestroy();
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
            loadAssetsAsync();
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int w, int h) {
            super.onSurfaceChanged(holder, format, w, h);
            width = w; height = h;
            loadAssetsAsync();
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            visible = false;
            stopSensing();
            handler.removeCallbacks(pollRun);
            super.onSurfaceDestroyed(holder);
        }

        @Override
        public void onVisibilityChanged(boolean visible) {
            this.visible = visible;
            if (visible) {
                refresh();
                handler.removeCallbacks(pollRun);
                handler.post(pollRun);
            } else {
                stopSensing();
                handler.removeCallbacks(pollRun);
            }
        }

        private boolean allowed() {
            if (power == null) return true;
            return power.isInteractive() && !power.isPowerSaveMode();
        }

        private void refresh() {
            if (!visible) return;
            if (WallStore.MODE_ORIGIN.equals(mode) && allowed()) startSensing();
            else stopSensing();
            pollKeyguard();
            drawFrame();
            if (needsFrames()) {
                Choreographer.getInstance().removeFrameCallback(frameCb);
                Choreographer.getInstance().postFrameCallback(frameCb);
            }
        }

        private boolean needsFrames() {
            if (!visible || !loaded) return false;
            if (WallStore.MODE_ORIGIN.equals(mode)) return allowed();
            return Math.abs(expand - expandTarget) > 0.001f;
        }

        private void loadAssetsAsync() {
            final int w = width, h = height;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    Context ctx = AyunWallpaperService.this;
                    String m = WallStore.activeMode(ctx);
                    float str = WallStore.strength(ctx);
                    float ela = WallStore.elasticity(ctx);
                    boolean tch = WallStore.touchShake(ctx);
                    PixelScene.PixelParams params = WallStore.pixelParams(ctx);
                    Bitmap raw = WallStore.loadPhoto(ctx, m, 1440);
                    Bitmap bmp = null;
                    float[] wts = null;
                    int rows = 0;
                    if (raw != null && w > 0 && h > 0) {
                        if (WallStore.MODE_ORIGIN.equals(m)) {
                            bmp = PixelScene.coverBitmap(raw, w, h);
                            Bitmap mask = WallStore.loadMask(ctx, 1440);
                            rows = Math.max(24, Math.min(120, Math.round(GRID_COLS * h / (float) w)));
                            wts = buildWeights(mask, w, h, rows);
                        } else {
                            bmp = raw;
                        }
                    }
                    final Bitmap fBmp = bmp;
                    final float[] fWts = wts;
                    final int fRows = rows;
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (destroyed) return;
                            mode = m;
                            strength = str;
                            elasticity = ela;
                            touchShake = tch;
                            pp = params;
                            photo = fBmp;
                            weights = fWts;
                            gridRows = fRows;
                            buildGrid();
                            loaded = photo != null;
                            springX = springY = velX = velY = targetX = targetY = 0;
                            ripples.clear();
                            lastLocked = null;
                            refresh();
                        }
                    });
                }
            }).start();
        }

        /** Bobot per titik mesh dari penanda, dihaluskan agar peregangan lembut. */
        private float[] buildWeights(Bitmap mask, int w, int h, int rows) {
            float[] wts = new float[(GRID_COLS + 1) * (rows + 1)];
            if (mask == null) return wts;
            for (int j = 0; j <= rows; j++) {
                for (int i = 0; i <= GRID_COLS; i++) {
                    int mx = Math.min(mask.getWidth() - 1, Math.round(i / (float) GRID_COLS * mask.getWidth()));
                    int my = Math.min(mask.getHeight() - 1, Math.round(j / (float) rows * mask.getHeight()));
                    wts[j * (GRID_COLS + 1) + i] = android.graphics.Color.alpha(mask.getPixel(mx, my)) / 255f;
                }
            }
            for (int pass = 0; pass < 3; pass++) {
                float[] copy = wts.clone();
                for (int j = 0; j <= rows; j++) {
                    for (int i = 0; i <= GRID_COLS; i++) {
                        float sum = copy[j * (GRID_COLS + 1) + i] * 2;
                        int n = 2;
                        if (i > 0) { sum += copy[j * (GRID_COLS + 1) + i - 1]; n++; }
                        if (i < GRID_COLS) { sum += copy[j * (GRID_COLS + 1) + i + 1]; n++; }
                        if (j > 0) { sum += copy[(j - 1) * (GRID_COLS + 1) + i]; n++; }
                        if (j < rows) { sum += copy[(j + 1) * (GRID_COLS + 1) + i]; n++; }
                        wts[j * (GRID_COLS + 1) + i] = sum / n;
                    }
                }
            }
            return wts;
        }

        private void buildGrid() {
            if (width <= 0 || height <= 0 || gridRows <= 0) { baseVerts = verts = null; return; }
            int count = (GRID_COLS + 1) * (gridRows + 1);
            baseVerts = new float[count * 2];
            verts = new float[count * 2];
            for (int j = 0; j <= gridRows; j++) {
                for (int i = 0; i <= GRID_COLS; i++) {
                    int idx = (j * (GRID_COLS + 1) + i) * 2;
                    baseVerts[idx] = i / (float) GRID_COLS * width;
                    baseVerts[idx + 1] = j / (float) gridRows * height;
                }
            }
            System.arraycopy(baseVerts, 0, verts, 0, baseVerts.length);
        }

        private void startSensing() {
            if (sensorManager == null) return;
            Sensor accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (accel != null) {
                sensorBaseSet = false;
                sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME);
            }
        }

        private void stopSensing() {
            if (sensorManager != null) sensorManager.unregisterListener(this);
        }

        @Override
        public void onSensorChanged(SensorEvent event) {
            if (event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) return;
            float ax = event.values[0], ay = event.values[1];
            if (!sensorBaseSet) {
                baseAx = ax; baseAy = ay; sensorBaseSet = true;
                return;
            }
            // garis dasar mengikuti perlahan agar kemiringan sesaat yang terasa
            baseAx += (ax - baseAx) * 0.005f;
            baseAy += (ay - baseAy) * 0.005f;
            float amp = strength * 0.9f;
            targetX = clamp(-(ax - baseAx) * amp * 0.45f, -amp, amp);
            targetY = clamp((ay - baseAy) * amp * 0.28f, -amp, amp);
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {}

        private float clamp(float v, float lo, float hi) {
            return Math.max(lo, Math.min(hi, v));
        }

        private void step(long frameTimeNs) {
            float dt = lastFrameNs == 0 ? 1f / 60f : (frameTimeNs - lastFrameNs) / 1e9f;
            lastFrameNs = frameTimeNs;
            dt = clamp(dt, 0.001f, 0.05f);

            if (WallStore.MODE_ORIGIN.equals(mode)) {
                float tx = touching && touchShake ? touchTargetX : targetX;
                float ty = touching && touchShake ? touchTargetY : targetY;
                float stiffness = 50f + elasticity * 2f; // 150 pada elastisitas 50
                float damping = 5f;
                velX += (stiffness * (tx - springX) - damping * velX) * dt;
                velY += (stiffness * (ty - springY) - damping * velY) * dt;
                springX += velX * dt;
                springY += velY * dt;
                updateVerts();
            } else {
                float diff = expandTarget - expand;
                expand += diff * Math.min(1f, dt * 5.5f);
                if (Math.abs(diff) < 0.002f) expand = expandTarget;
            }
        }

        private void updateVerts() {
            if (baseVerts == null || weights == null) return;
            long now = System.currentTimeMillis();
            Iterator<Ripple> it = ripples.iterator();
            while (it.hasNext()) {
                if (now - it.next().t0 > 1600) it.remove();
            }
            for (int j = 0; j <= gridRows; j++) {
                for (int i = 0; i <= GRID_COLS; i++) {
                    int vi = j * (GRID_COLS + 1) + i;
                    float wgt = weights[vi];
                    float bx = baseVerts[vi * 2], by = baseVerts[vi * 2 + 1];
                    float dx = springX * wgt;
                    float dy = springY * wgt;
                    for (Ripple r : ripples) {
                        float age = (now - r.t0) / 1000f;
                        float rx = bx - r.x, ry = by - r.y;
                        float dist = (float) Math.sqrt(rx * rx + ry * ry);
                        if (dist < 1f) continue;
                        float amp = (float) (Math.sin(dist * 0.07 - age * 16) *
                                Math.exp(-age * 2.4) * Math.exp(-dist / 300f) * 16f) * wgt;
                        dx += rx / dist * amp;
                        dy += ry / dist * amp;
                    }
                    verts[vi * 2] = bx + dx;
                    verts[vi * 2 + 1] = by + dy;
                }
            }
        }

        private void drawFrame() {
            SurfaceHolder holder = getSurfaceHolder();
            Canvas canvas = null;
            try {
                canvas = holder.lockHardwareCanvas();
            } catch (Exception e) {
                try { canvas = holder.lockCanvas(); } catch (Exception ignored) {}
            }
            if (canvas == null) return;
            try {
                canvas.drawColor(Color.BLACK);
                if (photo == null) {
                    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                    p.setColor(Color.WHITE);
                    p.setTextAlign(Paint.Align.CENTER);
                    p.setTextSize(42f);
                    canvas.drawText("SwayWall: pick a photo in the app first", width / 2f, height / 2f, p);
                } else if (WallStore.MODE_ORIGIN.equals(mode)) {
                    if (verts != null) {
                        canvas.drawBitmapMesh(photo, GRID_COLS, gridRows, verts, 0, null, 0, null);
                    } else {
                        canvas.drawBitmap(photo, 0, 0, null);
                    }
                } else if (pp != null) {
                    PixelScene.draw(canvas, width, height, photo, pp, expand, false);
                }
            } finally {
                try { holder.unlockCanvasAndPost(canvas); } catch (Exception ignored) {}
            }
        }

        private void pollKeyguard() {
            if (!WallStore.MODE_PIXEL.equals(mode) || keyguard == null) return;
            boolean locked = keyguard.isKeyguardLocked();
            if (lastLocked == null || lastLocked != locked) {
                lastLocked = locked;
                if (!isPreview()) animateExpand(locked ? 0f : 1f);
            }
        }

        private void animateExpand(float target) {
            expandTarget = target;
            if (visible) {
                Choreographer.getInstance().removeFrameCallback(frameCb);
                Choreographer.getInstance().postFrameCallback(frameCb);
            }
        }

        @Override
        public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean resultRequested) {
            if ("android.wallpaper.keyguardgoingaway".equals(action)) {
                animateExpand(1f);
            } else if ("android.wallpaper.goingtosleep".equals(action)) {
                expand = 0f; expandTarget = 0f; previewExpanded = false;
            } else if ("android.wallpaper.tap".equals(action)) {
                handleTap(x, y);
            }
            return super.onCommand(action, x, y, z, extras, resultRequested);
        }

        private void handleTap(float x, float y) {
            if (WallStore.MODE_ORIGIN.equals(mode)) {
                long now = System.currentTimeMillis();
                if (now - lastRippleMs > 90) {
                    lastRippleMs = now;
                    ripples.add(new Ripple(x, y, now));
                }
            } else if (isPreview()) {
                previewExpanded = !previewExpanded;
                animateExpand(previewExpanded ? 1f : 0f);
            }
        }

        @Override
        public void onTouchEvent(MotionEvent event) {
            super.onTouchEvent(event);
            float x = event.getX(), y = event.getY();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    handleTap(x, y);
                    touching = true;
                    updateTouchTarget(x, y);
                    break;
                case MotionEvent.ACTION_MOVE:
                    updateTouchTarget(x, y);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    touching = false;
                    break;
            }
        }

        private void updateTouchTarget(float x, float y) {
            float amp = 30f + strength * 1.15f;
            touchTargetX = clamp((x - width / 2f) * 0.35f, -amp, amp);
            touchTargetY = clamp((y - height / 2f) * 0.2f, -amp, amp);
        }
    }
}
