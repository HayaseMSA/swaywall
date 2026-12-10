package id.ayunwall.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;

/** Penyimpanan lokal: SharedPreferences + file foto/penanda per mode. Tanpa izin apa pun. */
final class WallStore {
    static final String MODE_ORIGIN = "origin";
    static final String MODE_PIXEL = "pixel";

    private WallStore() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("ayunwall", Context.MODE_PRIVATE);
    }

    static String activeMode(Context c) {
        return prefs(c).getString("mode", MODE_ORIGIN);
    }

    static File photoFile(Context c, String mode) {
        return new File(c.getFilesDir(), "photo_" + mode + ".jpg");
    }

    static File maskFile(Context c) {
        return new File(c.getFilesDir(), "mask_origin.png");
    }

    static void bumpRev(Context c) {
        SharedPreferences p = prefs(c);
        p.edit().putLong("rev", p.getLong("rev", 0) + 1).apply();
    }

    static boolean saveBitmap(File f, Bitmap b, Bitmap.CompressFormat fmt, int quality) {
        try (FileOutputStream out = new FileOutputStream(f)) {
            return b.compress(fmt, quality, out);
        } catch (Exception e) {
            return false;
        }
    }

    /** Dekode file gambar dengan downsampling agar hemat RAM. */
    static Bitmap decodeFile(File f, int maxDim) {
        if (f == null || !f.exists()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        if (o.outWidth <= 0) return null;
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= maxDim) sample *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = sample;
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
    }

    static Bitmap loadPhoto(Context c, String mode, int maxDim) {
        return decodeFile(photoFile(c, mode), maxDim);
    }

    static Bitmap loadMask(Context c, int maxDim) {
        return decodeFile(maskFile(c), maxDim);
    }

    static float strength(Context c) { return prefs(c).getFloat("strength", 45f); }
    static float elasticity(Context c) { return prefs(c).getFloat("elasticity", 55f); }
    static boolean touchShake(Context c) { return prefs(c).getBoolean("touch", true); }

    static void saveOriginSettings(Context c, float strength, float elasticity, boolean touch) {
        prefs(c).edit()
                .putString("mode", MODE_ORIGIN)
                .putFloat("strength", strength)
                .putFloat("elasticity", elasticity)
                .putBoolean("touch", touch)
                .apply();
        bumpRev(c);
    }

    static PixelScene.PixelParams pixelParams(Context c) {
        SharedPreferences p = prefs(c);
        PixelScene.PixelParams pp = new PixelScene.PixelParams();
        pp.shape = p.getInt("p_shape", 0);
        pp.bg = p.getInt("p_bg", 0);
        pp.cx = p.getFloat("p_cx", 0.5f);
        pp.cy = p.getFloat("p_cy", 0.42f);
        pp.size = p.getFloat("p_size", 0.68f);
        pp.zoom = p.getFloat("p_zoom", 1.15f);
        return pp;
    }

    static void savePixelParams(Context c, PixelScene.PixelParams pp) {
        prefs(c).edit()
                .putString("mode", MODE_PIXEL)
                .putInt("p_shape", pp.shape)
                .putInt("p_bg", pp.bg)
                .putFloat("p_cx", pp.cx)
                .putFloat("p_cy", pp.cy)
                .putFloat("p_size", pp.size)
                .putFloat("p_zoom", pp.zoom)
                .apply();
        bumpRev(c);
    }
}
