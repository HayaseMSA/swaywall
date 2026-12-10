package id.ayunwall.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Menggambar gaya Bentuk: foto di dalam bentuk di atas latar warna senada. */
final class PixelScene {
    static final String[] SHAPE_NAMES = {"Lingkaran", "Membulat", "Kukis", "Bunga", "Lengkung", "Kapsul"};

    static final class PixelParams {
        int shape = 0;
        int bg = 0; // 0 = otomatis dari foto
        float cx = 0.5f, cy = 0.42f, size = 0.68f, zoom = 1.15f;
    }

    private static Bitmap autoCacheBmp;
    private static int autoCacheColor;

    private PixelScene() {}

    static int autoColor(Bitmap bmp) {
        if (bmp == null) return Color.rgb(61, 90, 128);
        if (bmp == autoCacheBmp) return autoCacheColor;
        long r = 0, g = 0, b = 0;
        int n = 0;
        int stepX = Math.max(1, bmp.getWidth() / 24);
        int stepY = Math.max(1, bmp.getHeight() / 24);
        for (int y = 0; y < bmp.getHeight(); y += stepY) {
            for (int x = 0; x < bmp.getWidth(); x += stepX) {
                int px = bmp.getPixel(x, y);
                r += Color.red(px); g += Color.green(px); b += Color.blue(px); n++;
            }
        }
        if (n == 0) return Color.rgb(61, 90, 128);
        float[] hsv = new float[3];
        Color.colorToHSV(Color.rgb((int) (r / n), (int) (g / n), (int) (b / n)), hsv);
        hsv[1] = Math.min(0.75f, Math.max(0.25f, hsv[1]));
        hsv[2] = Math.min(0.72f, Math.max(0.30f, hsv[2]));
        autoCacheBmp = bmp;
        autoCacheColor = Color.HSVToColor(hsv);
        return autoCacheColor;
    }

    static Path shapePath(int shape, float cx, float cy, float w, float h) {
        Path p = new Path();
        RectF box = new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        switch (shape) {
            case 1:
                p.addRoundRect(box, w * 0.22f, w * 0.22f, Path.Direction.CW);
                break;
            case 5:
                p.addRoundRect(box, w / 2, w / 2, Path.Direction.CW);
                break;
            case 4: // lengkung
                p.moveTo(cx - w / 2, cy + h / 2);
                p.lineTo(cx - w / 2, cy - h / 2 + w / 2);
                p.arcTo(new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy - h / 2 + w), 180, 180);
                p.lineTo(cx + w / 2, cy + h / 2);
                p.close();
                break;
            case 2:
            case 3: { // kukis & bunga: tepi bergelombang (polar)
                int lobes = shape == 2 ? 12 : 8;
                double amp = shape == 2 ? 0.045 : 0.11;
                int steps = lobes * 10;
                for (int i = 0; i <= steps; i++) {
                    double a = i / (double) steps * Math.PI * 2;
                    double rr = 1 + Math.sin(a * lobes) * amp;
                    float px = (float) (cx + Math.cos(a) * w / 2 * rr);
                    float py = (float) (cy + Math.sin(a) * h / 2 * rr);
                    if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
                }
                p.close();
                break;
            }
            default:
                p.addOval(box, Path.Direction.CW);
        }
        return p;
    }

    /** expand 0 = bentuk di latar, 1 = foto memenuhi layar. */
    static void draw(Canvas canvas, int w, int h, Bitmap photo, PixelParams pp, float expand, boolean clock) {
        int bg = pp.bg == 0 ? autoColor(photo) : pp.bg;
        canvas.drawColor(bg);
        if (photo == null) return;

        float sw = pp.size * w;
        float sh = pp.shape == 4 ? sw * 1.3f : pp.shape == 5 ? sw * 1.45f : sw;
        float cx = pp.cx * w, cy = pp.cy * h;
        float e = Math.max(0, Math.min(1, expand));
        if (e > 0) {
            cx += (w / 2f - cx) * e;
            cy += (h / 2f - cy) * e;
            sw += (w - sw) * e;
            sh += (h - sh) * e;
        }
        canvas.save();
        if (e > 0.01f) {
            Path p = new Path();
            float radius = (1 - e) * sw * 0.3f;
            p.addRoundRect(new RectF(cx - sw / 2, cy - sh / 2, cx + sw / 2, cy + sh / 2),
                    radius, radius, Path.Direction.CW);
            canvas.clipPath(p);
        } else {
            canvas.clipPath(shapePath(pp.shape, cx, cy, sw, sh));
        }
        drawCover(canvas, photo, cx - sw / 2, cy - sh / 2, sw, sh, pp.zoom);
        canvas.restore();

        if (clock && e < 0.6f) {
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(Color.WHITE);
            paint.setAlpha((int) (235 * (1 - e * 1.6f)));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setFakeBoldText(true);
            paint.setTextSize(w * 0.13f);
            String time = new SimpleDateFormat("HH.mm", Locale.US).format(new Date());
            canvas.drawText(time, w / 2f, h * 0.14f, paint);
            paint.setFakeBoldText(false);
            paint.setTextSize(w * 0.038f);
            String date = new SimpleDateFormat("EEEE, d MMMM", new Locale("id", "ID")).format(new Date());
            canvas.drawText(date, w / 2f, h * 0.175f, paint);
        }
    }

    static void drawCover(Canvas canvas, Bitmap bmp, float x, float y, float w, float h, float zoom) {
        float scale = Math.max(w / bmp.getWidth(), h / bmp.getHeight()) * zoom;
        float dw = bmp.getWidth() * scale, dh = bmp.getHeight() * scale;
        RectF dst = new RectF(x + (w - dw) / 2, y + (h - dh) / 2, x + (w + dw) / 2, y + (h + dh) / 2);
        canvas.drawBitmap(bmp, null, dst, new Paint(Paint.FILTER_BITMAP_FLAG));
    }

    /** Bitmap seukuran layar dengan foto center-crop, untuk mesh wallpaper. */
    static Bitmap coverBitmap(Bitmap src, int w, int h) {
        if (src == null || w <= 0 || h <= 0) return src;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        drawCover(c, src, 0, 0, w, h, 1f);
        return out;
    }
}
