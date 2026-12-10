package id.ayunwall.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;

/** Alat tongkat: memilih area berwarna mirip dari titik sentuh (flood fill). */
final class Wand {
    private Wand() {}

    /** photo dan mask harus berukuran sama. tolerance 5..90. */
    static void fill(Bitmap mask, Bitmap photo, int sx, int sy, float tolerance, boolean add) {
        int w = mask.getWidth(), h = mask.getHeight();
        if (sx < 0 || sy < 0 || sx >= w || sy >= h) return;
        int[] photoPx = new int[w * h];
        int[] maskPx = new int[w * h];
        photo.getPixels(photoPx, 0, w, 0, 0, w, h);
        mask.getPixels(maskPx, 0, w, 0, 0, w, h);
        int seed = photoPx[sy * w + sx];
        int sr = Color.red(seed), sg = Color.green(seed), sb = Color.blue(seed);
        double limit = tolerance * 2.4;
        boolean[] seen = new boolean[w * h];
        int[] stack = new int[w * h];
        int sp = 0;
        stack[sp++] = sy * w + sx;
        seen[sy * w + sx] = true;
        while (sp > 0) {
            int p = stack[--sp];
            int px = photoPx[p];
            double dr = Color.red(px) - sr, dg = Color.green(px) - sg, db = Color.blue(px) - sb;
            if (Math.sqrt(dr * dr + dg * dg + db * db) > limit) continue;
            maskPx[p] = add ? 0xFFFFFFFF : 0x00000000;
            int x = p % w, y = p / w;
            if (x > 0 && !seen[p - 1]) { seen[p - 1] = true; stack[sp++] = p - 1; }
            if (x < w - 1 && !seen[p + 1]) { seen[p + 1] = true; stack[sp++] = p + 1; }
            if (y > 0 && !seen[p - w]) { seen[p - w] = true; stack[sp++] = p - w; }
            if (y < h - 1 && !seen[p + w]) { seen[p + w] = true; stack[sp++] = p + w; }
        }
        mask.setPixels(maskPx, 0, w, 0, 0, w, h);
    }

    static void invert(Bitmap mask) {
        Bitmap inv = Bitmap.createBitmap(mask.getWidth(), mask.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(inv);
        c.drawColor(Color.WHITE);
        Paint p = new Paint();
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        c.drawBitmap(mask, 0, 0, p);
        Canvas mc = new Canvas(mask);
        mc.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
        mc.drawBitmap(inv, 0, 0, null);
        inv.recycle();
    }
}
