package id.ayunwall.app;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayDeque;

/** Satu activity: beranda + editor Bentuk + editor Ayun. UI programatis, tanpa AndroidX. */
public class MainActivity extends Activity {
    private static final int REQ_PHOTO = 42;
    private static final int BG = 0xFF0E1319;
    private static final int SURFACE = 0xFF171F29;
    private static final int SURFACE2 = 0xFF1F2A38;
    private static final int TEXT = 0xFFF2F6FA;
    private static final int MUTED = 0xFF9FB0C1;
    private static final int ACCENT = 0xFF63B8E6;

    private String pendingMode = WallStore.MODE_ORIGIN;
    private boolean inEditor = false;
    private String lang = "id";
    private String currentScreen = "home";

    private String tr(String key) { return Lang.tr(lang, key); }

    // state editor Ayun
    private Bitmap photoBmp, maskBmp, maskPhotoBmp, tintBmp;
    private int tool = 0; // 0 kuas, 1 penghapus, 2 tongkat+, 3 tongkat-
    private float brushSize = 56f, tolerance = 36f;
    private float strength = 45f, elasticity = 55f;
    private boolean touchShake = true;
    private MaskView maskView;
    private int maskColor = ACCENT;
    private final ArrayDeque<byte[]> undoStack = new ArrayDeque<>();
    private IconButton brushBtn, eraserBtn, panBtn, wandPlusBtn, wandMinusBtn;
    private TextView toolSliderLabel;
    private SeekBar toolSlider;

    // state editor Bentuk
    private Bitmap pixelPhoto;
    private PixelScene.PixelParams pp;
    private PixelView pixelView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String saved = WallStore.prefs(this).getString("lang", null);
        if (saved != null) {
            lang = saved;
        } else {
            String sys = java.util.Locale.getDefault().getLanguage();
            for (String c : Lang.CODES) if (c.equals(sys)) lang = sys;
        }
        showHome();
    }

    @Override
    public void onBackPressed() {
        if (inEditor) showHome();
        else super.onBackPressed();
    }

    // ---------- helper UI ----------
    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private LinearLayout column(int pad) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        l.setBackgroundColor(BG);
        return l;
    }

    private ScrollView scroll(View content) {
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(BG);
        s.addView(content);
        return s;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(tr(s));
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private Button button(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(tr(label));
        b.setAllCaps(false);
        b.setTextColor(primary ? 0xFF0B2233 : TEXT);
        b.setBackground(rounded(primary ? ACCENT : SURFACE2, 999));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), dp(8), dp(4));
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout chipRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(row);
        hs.setTag(row);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(hs);
        wrap.setTag(row);
        return wrap;
    }

    private interface SliderListener { void onValue(float v); }

    private void addSlider(LinearLayout parent, String label, int min, int max, float value,
                           final SliderListener listener) {
        final TextView tv = text(tr(label) + "  " + Math.round(value), 14, TEXT, false);
        parent.addView(tv);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.round(value) - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                float v = progress + min;
                tv.setText(tr(label) + "  " + Math.round(v));
                listener.onValue(v);
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        parent.addView(sb);
    }

    private void toast(String s) { Toast.makeText(this, tr(s), Toast.LENGTH_LONG).show(); }


    /** Animasi masuk standar Android: mengikuti pengaturan animasi sistem. */
    private void animateIn(View v, float dy, long delay) {
        v.setAlpha(0f);
        v.setTranslationY(dp(dy));
        v.animate().alpha(1f).translationY(0f)
                .setDuration(380)
                .setStartDelay(delay)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    // ---------- beranda ----------
    private void showHome() {
        inEditor = false;
        currentScreen = "home";
        LinearLayout root = column(18);
        LinearLayout homeHead = new LinearLayout(this);
        homeHead.setOrientation(LinearLayout.HORIZONTAL);
        homeHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView appTitle = text("SwayWall", 26, TEXT, true);
        homeHead.addView(appTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        homeHead.addView(flagButton());
        root.addView(homeHead);
        TextView sub = text("Mau bikin wallpaper yang mana? Pilih gaya, lalu pilih foto dari galeri.", 15, MUTED, false);
        sub.setPadding(0, dp(6), 0, dp(18));
        root.addView(sub);
        View bentukCard = modeCard("Bentuk",
                "Foto tampil di dalam bentuk di atas latar warna senada. Saat kunci dibuka, foto mengembang memenuhi layar.",
                WallStore.MODE_PIXEL);
        root.addView(bentukCard);
        View ayunCard = modeCard("Ayun",
                "Tandai area foto yang akan meregang dan bergoyang mengikuti kemiringan ponsel, jadi ada efek kedalaman.",
                WallStore.MODE_ORIGIN);
        root.addView(ayunCard);
        animateIn(homeHead, 14, 0);
        animateIn(sub, 14, 60);
        animateIn(bentukCard, 22, 120);
        animateIn(ayunCard, 22, 200);
        setContentView(scroll(root));
    }

    private View modeCard(String title, String desc, final String mode) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setBackground(rounded(SURFACE, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(14));
        card.setLayoutParams(lp);
        PreviewView preview = new PreviewView(mode);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(150));
        plp.setMargins(0, 0, 0, dp(14));
        preview.setLayoutParams(plp);
        card.addView(preview);
        card.addView(text(title, 21, TEXT, true));
        TextView d = text(desc, 14, MUTED, false);
        d.setPadding(0, dp(6), 0, 0);
        card.addView(d);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pendingMode = mode;
                if (WallStore.photoFile(MainActivity.this, mode).exists()) openEditor(mode);
                else pickPhoto();
            }
        });
        return card;
    }

    /** Gambar petunjuk kecil di kartu beranda, digambar sendiri. */
    private class PreviewView extends View {
        private final String mode;
        private ValueAnimator swayAnimator;
        private float phase = 0f;
        PreviewView(String mode) { super(MainActivity.this); this.mode = mode; }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            swayAnimator = ValueAnimator.ofFloat(-1f, 1f);
            swayAnimator.setDuration(1400);
            swayAnimator.setRepeatMode(ValueAnimator.REVERSE);
            swayAnimator.setRepeatCount(ValueAnimator.INFINITE);
            swayAnimator.setInterpolator(new LinearInterpolator());
            swayAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator animation) {
                    phase = (Float) animation.getAnimatedValue();
                    invalidate();
                }
            });
            swayAnimator.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (swayAnimator != null) swayAnimator.cancel();
            super.onDetachedFromWindow();
        }

        private float swayPhase() {
            return (float) Math.sin(phase * Math.PI / 2);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            Path clip = new Path();
            clip.addRoundRect(new RectF(0, 0, w, h), dp(14), dp(14), Path.Direction.CW);
            canvas.clipPath(clip);
            p.setShader(new LinearGradient(0, 0, w, h, 0xFF274B73, 0xFF101C2B, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, p);
            p.setShader(null);
            if (WallStore.MODE_PIXEL.equals(mode)) {
                p.setColor(Color.WHITE);
                p.setAlpha(220);
                p.setTextAlign(Paint.Align.CENTER);
                p.setFakeBoldText(true);
                p.setTextSize(dp(26));
                canvas.drawText("12.30", w / 2, dp(40), p);
                p.setAlpha(255);
                p.setShader(new LinearGradient(0, h * 0.35f, 0, h,
                        0xFFF6C9D8, 0xFF33475F, Shader.TileMode.CLAMP));
                float pulse = dp(92) + swayPhase() * dp(4);
                canvas.drawPath(PixelScene.shapePath(3, w / 2, h * 0.68f, pulse, pulse), p);
                p.setShader(null);
            } else {
                // dua lapisan bergeser: gambaran area yang meregang
                p.setColor(0x669FB0C1);
                canvas.save();
                canvas.rotate(-5 + swayPhase() * 3, w / 2, h / 2);
                canvas.drawRoundRect(new RectF(w / 2 - dp(58), h / 2 - dp(58),
                        w / 2 + dp(18), h / 2 + dp(58)), dp(16), dp(16), p);
                canvas.restore();
                p.setShader(new LinearGradient(0, 0, 0, h,
                        0xFFF6C9D8, 0xFF33475F, Shader.TileMode.CLAMP));
                canvas.save();
                canvas.rotate(4 - swayPhase() * 3, w / 2, h / 2);
                canvas.drawRoundRect(new RectF(w / 2 - dp(18), h / 2 - dp(58),
                        w / 2 + dp(58), h / 2 + dp(58)), dp(16), dp(16), p);
                canvas.restore();
                p.setShader(null);
                p.setColor(0x9963B8E6);
                canvas.drawCircle(w / 2 + dp(20), h / 2 - dp(6), dp(24), p);
                p.setColor(0xCC63B8E6);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2));
                for (int i = 0; i < 3; i++) {
                    float y = h / 2 - dp(34) + i * dp(30);
                    Path wave = new Path();
                    wave.moveTo(w / 2 - dp(6), y);
                    wave.quadTo(w / 2 + dp(20), y - dp(12), w / 2 + dp(46), y);
                    canvas.drawPath(wave, p);
                }
                p.setStyle(Paint.Style.FILL);
            }
        }
    }


    // ---------- bahasa: tombol bendera + pilihan ----------
    private View flagButton() {
        FlagButton b = new FlagButton(lang);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), dp(40));
        lp.setMargins(dp(8), 0, 0, 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showLanguageDialog(); }
        });
        return b;
    }

    private void showLanguageDialog() {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(12), dp(16), dp(12));
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("Bahasa"))
                .setView(list)
                .create();
        for (int i = 0; i < Lang.CODES.length; i++) {
            final String code = Lang.CODES[i];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8), dp(8), dp(8), dp(8));
            if (code.equals(lang)) row.setBackground(rounded(SURFACE2, 12));
            FlagButton flag = new FlagButton(code);
            flag.setLayoutParams(new LinearLayout.LayoutParams(dp(64), dp(40)));
            row.addView(flag);
            TextView name = text(Lang.NAMES[i], 16, TEXT, code.equals(lang));
            name.setPadding(dp(14), 0, 0, 0);
            row.addView(name);
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    lang = code;
                    WallStore.prefs(MainActivity.this).edit().putString("lang", lang).apply();
                    dialog.dismiss();
                    if ("origin".equals(currentScreen)) showOriginEditor();
                    else if ("pixel".equals(currentScreen)) showPixelEditor();
                    else showHome();
                }
            });
            list.addView(row);
        }
        dialog.show();
    }

    /** Tombol kecil bergambar bendera + kode bahasa. */
    private class FlagButton extends View {
        private final String code;
        FlagButton(String code) {
            super(MainActivity.this);
            this.code = code;
            setContentDescription(tr("Bahasa") + ": " + code.toUpperCase(java.util.Locale.US));
            setClickable(true);
        }
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(SURFACE2);
            canvas.drawRoundRect(new RectF(0, 0, w, h), dp(10), dp(10), p);
            drawFlag(canvas, code, new RectF(dp(6), dp(7), dp(34), h - dp(7)));
            p.setColor(TEXT);
            p.setFakeBoldText(true);
            p.setTextSize(dp(12));
            p.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(code.toUpperCase(java.util.Locale.US), dp(49), h / 2 + dp(4.5f), p);
        }
    }

    private void drawFlag(Canvas canvas, String code, RectF r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        canvas.save();
        Path clip = new Path();
        clip.addRoundRect(r, dp(3), dp(3), Path.Direction.CW);
        canvas.clipPath(clip);
        float w = r.width(), h = r.height();
        if ("id".equals(code)) {
            p.setColor(0xFFE70011); canvas.drawRect(r.left, r.top, r.right, r.top + h / 2, p);
            p.setColor(Color.WHITE); canvas.drawRect(r.left, r.top + h / 2, r.right, r.bottom, p);
        } else if ("en".equals(code)) {
            p.setColor(0xFF012169); canvas.drawRect(r, p);
            p.setColor(Color.WHITE); p.setStrokeWidth(h * 0.22f);
            canvas.drawLine(r.left, r.top, r.right, r.bottom, p);
            canvas.drawLine(r.left, r.bottom, r.right, r.top, p);
            p.setColor(0xFFC8102E); p.setStrokeWidth(h * 0.10f);
            canvas.drawLine(r.left, r.top, r.right, r.bottom, p);
            canvas.drawLine(r.left, r.bottom, r.right, r.top, p);
            p.setColor(Color.WHITE);
            canvas.drawRect(r.centerX() - w * 0.17f, r.top, r.centerX() + w * 0.17f, r.bottom, p);
            canvas.drawRect(r.left, r.centerY() - h * 0.17f, r.right, r.centerY() + h * 0.17f, p);
            p.setColor(0xFFC8102E);
            canvas.drawRect(r.centerX() - w * 0.10f, r.top, r.centerX() + w * 0.10f, r.bottom, p);
            canvas.drawRect(r.left, r.centerY() - h * 0.10f, r.right, r.centerY() + h * 0.10f, p);
        } else if ("ja".equals(code)) {
            p.setColor(Color.WHITE); canvas.drawRect(r, p);
            p.setColor(0xFFBC002D);
            canvas.drawCircle(r.centerX(), r.centerY(), h * 0.30f, p);
        } else if ("ru".equals(code)) {
            p.setColor(Color.WHITE); canvas.drawRect(r.left, r.top, r.right, r.top + h / 3, p);
            p.setColor(0xFF0039A6); canvas.drawRect(r.left, r.top + h / 3, r.right, r.top + 2 * h / 3, p);
            p.setColor(0xFFD52B1E); canvas.drawRect(r.left, r.top + 2 * h / 3, r.right, r.bottom, p);
        } else if ("es".equals(code)) {
            p.setColor(0xFFAA151B); canvas.drawRect(r, p);
            p.setColor(0xFFF1BF00);
            canvas.drawRect(r.left, r.top + h / 4, r.right, r.bottom - h / 4, p);
        }
        canvas.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1));
        p.setColor(0x55000000);
        canvas.drawRoundRect(r, dp(3), dp(3), p);
    }

    private void pickPhoto() {
        // Langsung tampilkan isi galeri, bukan pemilih aplikasi File/ZArchiver
        // (ACTION_OPEN_DOCUMENT memunculkan chooser itu di ColorOS).
        // Android 13+: photo picker sistem. Di bawahnya: ACTION_PICK ke
        // MediaStore gambar agar aplikasi Galeri yang terbuka.
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                Intent i = new Intent(MediaStore.ACTION_PICK_IMAGES);
                i.setType("image/*");
                startActivityForResult(i, REQ_PHOTO);
                return;
            } catch (Exception e) {
                // photo picker tidak tersedia, lanjut ke cara berikutnya
            }
        }
        try {
            Intent i = new Intent(Intent.ACTION_PICK);
            i.setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
            startActivityForResult(i, REQ_PHOTO);
            return;
        } catch (Exception e) {
            // tidak ada aplikasi galeri yang menangani, lanjut ke fallback
        }
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, REQ_PHOTO);
        } catch (Exception e) {
            toast("Tidak ada aplikasi pemilih foto di ponsel ini.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PHOTO || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            Bitmap bmp = decodeUri(uri, 1440);
            if (bmp == null) { toast("Foto itu tidak bisa dibuka. Coba foto lain ya."); return; }
            boolean ok = WallStore.saveBitmap(WallStore.photoFile(this, pendingMode), bmp,
                    Bitmap.CompressFormat.JPEG, 92);
            if (!ok) { toast("Tidak berhasil menyimpan foto."); return; }
            if (WallStore.MODE_ORIGIN.equals(pendingMode)) {
                // foto baru: penanda lama tidak relevan lagi
                WallStore.maskFile(this).delete();
            }
            WallStore.bumpRev(this);
            openEditor(pendingMode);
        } catch (Exception e) {
            toast("Foto itu tidak bisa dibuka. Coba foto lain ya.");
        }
    }

    private Bitmap decodeUri(Uri uri, int maxDim) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, o);
        }
        if (o.outWidth <= 0) return null;
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= maxDim) sample *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = sample;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(in, null, o);
        }
    }

    private void openEditor(String mode) {
        inEditor = true;
        if (WallStore.MODE_PIXEL.equals(mode)) showPixelEditor();
        else showOriginEditor();
    }

    private LinearLayout editorRoot(String title) {
        LinearLayout root = column(16);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        Button back = button("‹ Kembali", false);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showHome(); }
        });
        head.addView(back);
        head.addView(text(title, 21, TEXT, true));
        root.addView(head);
        TextView steps = text("1 Pilih gaya  ·  2 Atur  ·  3 Pasang", 13, MUTED, false);
        steps.setPadding(0, dp(4), 0, dp(12));
        root.addView(steps);
        return root;
    }

    private void launchWallpaperChooser(String hint) {
        toast(hint);
        Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
        i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                new ComponentName(this, AyunWallpaperService.class));
        try {
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
            } catch (Exception e2) {
                toast("Buka Pengaturan > Wallpaper > Wallpaper hidup, lalu pilih SwayWall.");
            }
        }
    }

    // ---------- editor Ayun (model ibisPaint: halaman terkunci, toolbar melayang) ----------
    private void showOriginEditor() {
        currentScreen = "origin";
        photoBmp = WallStore.loadPhoto(this, WallStore.MODE_ORIGIN, 1080);
        if (photoBmp == null) { pickPhoto(); return; }
        int mw = Math.min(720, photoBmp.getWidth());
        int mh = Math.max(1, Math.round(mw * photoBmp.getHeight() / (float) photoBmp.getWidth()));
        Bitmap savedMask = WallStore.loadMask(this, 1440);
        if (savedMask != null) {
            maskBmp = Bitmap.createScaledBitmap(savedMask, mw, mh, true).copy(Bitmap.Config.ARGB_8888, true);
        } else {
            maskBmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888);
        }
        maskPhotoBmp = Bitmap.createScaledBitmap(photoBmp, mw, mh, true);
        tintBmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888);
        strength = WallStore.strength(this);
        elasticity = WallStore.elasticity(this);
        touchShake = WallStore.touchShake(this);
        maskColor = WallStore.prefs(this).getInt("mask_color", ACCENT);
        tool = 0;
        undoStack.clear();
        updateTint();

        // halaman TIDAK bisa di-scroll: pratinjau fleksibel + panel bawah tetap
        LinearLayout root = column(10);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        Button back = button("‹ Kembali", false);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showHome(); }
        });
        head.addView(back);
        head.addView(text("Ayun", 21, TEXT, true));
        root.addView(head);

        FrameLayout stage = new FrameLayout(this);
        LinearLayout.LayoutParams stageLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        stageLp.setMargins(0, dp(6), 0, dp(8));
        stage.setLayoutParams(stageLp);
        maskView = new MaskView();
        stage.addView(maskView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(stage);

        // panel bawah: aksi berikon
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(8), dp(6), dp(8), dp(8));
        panel.setBackground(rounded(SURFACE, 18));

        // baris alat bisa digeser menyamping seperti DropWall; lima terdepan:
        // Kuas, Penghapus, Geser, Undo, Zoom
        HorizontalScrollView toolScroll = new HorizontalScrollView(this);
        toolScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout toolRow = new LinearLayout(this);
        toolRow.setOrientation(LinearLayout.HORIZONTAL);
        brushBtn = iconButton(IconButton.BRUSH, "Kuas");
        brushBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tool = 0; refreshToolButtons(); }
        });
        eraserBtn = iconButton(IconButton.ERASER, "Penghapus");
        eraserBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tool = 1; refreshToolButtons(); }
        });
        panBtn = iconButton(IconButton.PAN, "Geser");
        panBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tool = 4; refreshToolButtons(); }
        });
        IconButton undoBtn = iconButton(IconButton.UNDO, "Undo");
        undoBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doUndo(); }
        });
        IconButton zoomBtn = iconButton(IconButton.ZOOM, "Zoom");
        zoomBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { maskView.zoomCycle(); }
        });
        wandPlusBtn = iconButton(IconButton.WAND_PLUS, "Tongkat +");
        wandPlusBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tool = 2; refreshToolButtons(); }
        });
        wandMinusBtn = iconButton(IconButton.WAND_MINUS, "Tongkat −");
        wandMinusBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tool = 3; refreshToolButtons(); }
        });
        IconButton invertBtn = iconButton(IconButton.INVERT, "Balik");
        invertBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pushUndo(); Wand.invert(maskBmp); updateTint(); maskView.invalidate(); }
        });
        IconButton clearBtn = iconButton(IconButton.CLEAR, "Bersihkan");
        clearBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pushUndo(); maskBmp.eraseColor(Color.TRANSPARENT); updateTint(); maskView.invalidate();
            }
        });
        IconButton photoBtn = iconButton(IconButton.PHOTO, "Foto");
        photoBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pendingMode = WallStore.MODE_ORIGIN; pickPhoto(); }
        });
        IconButton colorBtn = iconButton(IconButton.COLOR, "Warna");
        colorBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showColorDialog(); }
        });
        toolRow.addView(brushBtn);
        toolRow.addView(eraserBtn);
        toolRow.addView(panBtn);
        toolRow.addView(undoBtn);
        toolRow.addView(zoomBtn);
        toolRow.addView(wandPlusBtn);
        toolRow.addView(wandMinusBtn);
        toolRow.addView(invertBtn);
        toolRow.addView(clearBtn);
        toolRow.addView(photoBtn);
        toolRow.addView(colorBtn);
        toolScroll.addView(toolRow);
        panel.addView(toolScroll);

        // slider ringkas: satu slider kontekstual (kuas/toleransi) + kekuatan + elastisitas
        toolSliderLabel = text("Ukuran kuas", 13, TEXT, false);
        toolSlider = new SeekBar(this);
        toolSlider.setMax(132);
        toolSlider.setProgress(Math.round(brushSize) - 8);
        toolSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (tool == 2 || tool == 3) {
                    tolerance = progress + 5;
                    toolSliderLabel.setText(tr("Toleransi tongkat") + "  " + Math.round(tolerance));
                } else {
                    brushSize = progress + 8;
                    toolSliderLabel.setText(tr("Ukuran kuas") + "  " + Math.round(brushSize));
                }
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {}
        });
        panel.addView(sliderRow(toolSliderLabel, toolSlider));
        panel.addView(compactSlider("Kekuatan goyangan", strength, new SliderListener() {
            public void onValue(float v) { strength = v; }
        }));
        panel.addView(compactSlider("Elastisitas", elasticity, new SliderListener() {
            public void onValue(float v) { elasticity = v; }
        }));

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);
        Switch sw = new Switch(this);
        sw.setText(tr("Goyangan sentuhan"));
        sw.setTextColor(TEXT);
        sw.setTextSize(13);
        sw.setChecked(touchShake);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean checked) { touchShake = checked; }
        });
        bottomRow.addView(sw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button install = button("Pasang wallpaper", true);
        install.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean ok = WallStore.saveBitmap(WallStore.maskFile(MainActivity.this), maskBmp,
                        Bitmap.CompressFormat.PNG, 100);
                if (!ok) { toast("Tidak berhasil menyimpan penanda."); return; }
                WallStore.saveOriginSettings(MainActivity.this, strength, elasticity, touchShake);
                launchWallpaperChooser("Di jendela pemasangan, pilih \"Layar kunci\".");
            }
        });
        bottomRow.addView(install);
        panel.addView(bottomRow);
        root.addView(panel);
        animateIn(stage, 12, 0);
        animateIn(panel, 26, 90);

        refreshToolButtons();
        setContentView(root);
    }

    private LinearLayout sliderRow(TextView label, SeekBar sb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        label.setLayoutParams(new LinearLayout.LayoutParams(dp(150), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(label);
        sb.setPadding(0, dp(2), 0, dp(2));
        row.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private LinearLayout compactSlider(final String label, float value, final SliderListener listener) {
        final TextView tv = text(tr(label) + "  " + Math.round(value), 13, TEXT, false);
        SeekBar sb = new SeekBar(this);
        sb.setMax(100);
        sb.setProgress(Math.round(value));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                tv.setText(tr(label) + "  " + progress);
                listener.onValue(progress);
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        return sliderRow(tv, sb);
    }

    private void refreshToolButtons() {
        if (brushBtn != null) brushBtn.setSelectedState(tool == 0);
        if (eraserBtn != null) eraserBtn.setSelectedState(tool == 1);
        if (panBtn != null) panBtn.setSelectedState(tool == 4);
        if (wandPlusBtn != null) wandPlusBtn.setSelectedState(tool == 2);
        if (wandMinusBtn != null) wandMinusBtn.setSelectedState(tool == 3);
        if (toolSlider != null && toolSliderLabel != null) {
            if (tool == 2 || tool == 3) {
                toolSlider.setMax(85);
                toolSlider.setProgress(Math.round(tolerance) - 5);
                toolSliderLabel.setText(tr("Toleransi tongkat") + "  " + Math.round(tolerance));
            } else {
                toolSlider.setMax(132);
                toolSlider.setProgress(Math.round(brushSize) - 8);
                toolSliderLabel.setText(tr("Ukuran kuas") + "  " + Math.round(brushSize));
            }
        }
    }

    private void pushUndo() {
        if (maskBmp == null) return;
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            maskBmp.compress(Bitmap.CompressFormat.PNG, 100, out);
            undoStack.push(out.toByteArray());
            while (undoStack.size() > 15) undoStack.removeLast();
        } catch (Exception ignored) {}
    }

    private void doUndo() {
        if (undoStack.isEmpty() || maskBmp == null) { toast("Tidak ada yang bisa di-undo."); return; }
        byte[] data = undoStack.pop();
        Bitmap prev = BitmapFactory.decodeByteArray(data, 0, data.length);
        if (prev == null) return;
        Canvas c = new Canvas(maskBmp);
        c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
        c.drawBitmap(prev, null, new RectF(0, 0, maskBmp.getWidth(), maskBmp.getHeight()), null);
        updateTint();
        if (maskView != null) maskView.invalidate();
    }

    private void showColorDialog() {
        final int[] colors = {0xFF63B8E6, 0xFFEF5350, 0xFF66BB6A, 0xFFFFCA28,
                0xFFAB7BE8, 0xFFF48FB1, 0xFFFF9800, 0xFFF4F1EA};
        final String[] names = {"Biru", "Merah", "Hijau", "Kuning", "Ungu", "Pink", "Oranye", "Putih"};
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(16), dp(16), dp(16), dp(16));
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("Warna penanda"))
                .setView(grid)
                .create();
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 4; col++) {
                final int idx = r * 4 + col;
                Button sw = new Button(this);
                sw.setText(tr(names[idx]));
                sw.setTextSize(11);
                sw.setAllCaps(false);
                sw.setTextColor(0xFF0B2233);
                sw.setBackground(rounded(colors[idx], 14));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(72), dp(56));
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                sw.setLayoutParams(lp);
                sw.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        maskColor = colors[idx];
                        WallStore.prefs(MainActivity.this).edit().putInt("mask_color", maskColor).apply();
                        updateTint();
                        if (maskView != null) maskView.invalidate();
                        dialog.dismiss();
                    }
                });
                row.addView(sw);
            }
            grid.addView(row);
        }
        dialog.show();
    }

    private IconButton iconButton(int icon, String label) {
        IconButton b = new IconButton(icon, label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(56), dp(56));
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        b.setLayoutParams(lp);
        return b;
    }

    /** Tombol berikon garis (digambar sendiri) + label kecil di bawahnya. */
    private class IconButton extends View {
        static final int BRUSH = 0, ERASER = 1, WAND_PLUS = 2, WAND_MINUS = 3, PAN = 4,
                UNDO = 5, ZOOM = 6, INVERT = 7, CLEAR = 8, PHOTO = 9, COLOR = 10;
        private int icon;
        private String label;
        private boolean selected;

        IconButton(int icon, String label) {
            super(MainActivity.this);
            this.icon = icon;
            this.label = tr(label);
            setContentDescription(this.label);
            setClickable(true);
        }

        void setIcon(int icon, String label) {
            this.icon = icon;
            this.label = tr(label);
            setContentDescription(this.label);
            invalidate();
        }

        void setSelectedState(boolean sel) {
            selected = sel;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(selected ? ACCENT : SURFACE2);
            canvas.drawRoundRect(new RectF(1, 1, w - 1, h - 1), dp(14), dp(14), p);
            int ink = selected ? 0xFF0B2233 : TEXT;
            p.setColor(ink);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2.2f));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            float cx = w / 2, cy = h / 2 - dp(7), r = dp(11);
            if (icon >= 100) {
                p.setStyle(Paint.Style.FILL);
                canvas.drawPath(PixelScene.shapePath(icon - 100, cx, cy, dp(30), dp(30)), p);
            }
            switch (icon) {
                case BRUSH: {
                    p.setStrokeWidth(dp(3.4f));
                    canvas.drawLine(cx + r * 0.95f, cy - r * 0.95f, cx - r * 0.05f, cy + r * 0.05f, p);
                    p.setStrokeWidth(dp(2.2f));
                    p.setStyle(Paint.Style.FILL);
                    Path tip = new Path();
                    tip.moveTo(cx - r * 0.02f, cy + r * 0.02f);
                    tip.lineTo(cx - r * 0.95f, cy + r * 0.95f);
                    tip.lineTo(cx + r * 0.42f, cy + r * 0.55f);
                    tip.close();
                    canvas.drawPath(tip, p);
                    break;
                }
                case ERASER:
                    canvas.save();
                    canvas.rotate(-25, cx, cy);
                    canvas.drawRoundRect(new RectF(cx - r, cy - r * 0.55f, cx + r, cy + r * 0.55f),
                            dp(3), dp(3), p);
                    canvas.drawLine(cx - r * 0.1f, cy - r * 0.55f, cx - r * 0.1f, cy + r * 0.55f, p);
                    canvas.restore();
                    break;
                case WAND_PLUS:
                case WAND_MINUS:
                    canvas.drawLine(cx - r, cy + r, cx + r * 0.35f, cy - r * 0.35f, p);
                    canvas.drawLine(cx + r * 0.28f, cy - r * 0.72f, cx + r * 0.98f, cy - r * 0.72f, p);
                    if (icon == WAND_PLUS) {
                        canvas.drawLine(cx + r * 0.63f, cy - r * 1.05f, cx + r * 0.63f, cy - r * 0.38f, p);
                    }
                    p.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx - r * 0.72f, cy - r * 0.72f, dp(1.8f), p);
                    canvas.drawCircle(cx - r * 0.15f, cy - r * 0.95f, dp(1.4f), p);
                    break;
                case PAN: {
                    float a = r * 0.72f, ah = r * 0.30f;
                    canvas.drawLine(cx - a, cy, cx + a, cy, p);
                    canvas.drawLine(cx, cy - a, cx, cy + a, p);
                    canvas.drawLine(cx - a, cy, cx - a + ah, cy - ah * 0.8f, p);
                    canvas.drawLine(cx - a, cy, cx - a + ah, cy + ah * 0.8f, p);
                    canvas.drawLine(cx + a, cy, cx + a - ah, cy - ah * 0.8f, p);
                    canvas.drawLine(cx + a, cy, cx + a - ah, cy + ah * 0.8f, p);
                    canvas.drawLine(cx, cy - a, cx - ah * 0.8f, cy - a + ah, p);
                    canvas.drawLine(cx, cy - a, cx + ah * 0.8f, cy - a + ah, p);
                    canvas.drawLine(cx, cy + a, cx - ah * 0.8f, cy + a - ah, p);
                    canvas.drawLine(cx, cy + a, cx + ah * 0.8f, cy + a - ah, p);
                    break;
                }
                case UNDO: {
                    Path arc = new Path();
                    arc.moveTo(cx - r, cy - r * 0.5f);
                    arc.lineTo(cx + r * 0.25f, cy - r * 0.5f);
                    arc.arcTo(new RectF(cx - r * 0.35f, cy - r * 0.5f,
                            cx + r * 0.85f, cy + r * 0.7f), -90, 270);
                    canvas.drawPath(arc, p);
                    canvas.drawLine(cx - r, cy - r * 0.5f, cx - r * 0.55f, cy - r * 0.95f, p);
                    canvas.drawLine(cx - r, cy - r * 0.5f, cx - r * 0.55f, cy - r * 0.05f, p);
                    break;
                }
                case ZOOM:
                    canvas.drawCircle(cx - r * 0.2f, cy - r * 0.2f, r * 0.72f, p);
                    canvas.drawLine(cx + r * 0.35f, cy + r * 0.35f, cx + r, cy + r, p);
                    canvas.drawLine(cx - r * 0.55f, cy - r * 0.2f, cx + r * 0.15f, cy - r * 0.2f, p);
                    canvas.drawLine(cx - r * 0.2f, cy - r * 0.55f, cx - r * 0.2f, cy + r * 0.15f, p);
                    break;
                case INVERT:
                    canvas.drawCircle(cx, cy, r, p);
                    p.setStyle(Paint.Style.FILL);
                    canvas.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), 90, 180, true, p);
                    break;
                case CLEAR:
                    canvas.drawRect(cx - r * 0.75f, cy - r * 0.55f, cx + r * 0.75f, cy + r, p);
                    canvas.drawLine(cx - r, cy - r * 0.55f, cx + r, cy - r * 0.55f, p);
                    canvas.drawLine(cx - r * 0.35f, cy - r, cx + r * 0.35f, cy - r, p);
                    canvas.drawLine(cx - r * 0.35f, cy - r * 0.2f, cx - r * 0.35f, cy + r * 0.65f, p);
                    canvas.drawLine(cx + r * 0.35f, cy - r * 0.2f, cx + r * 0.35f, cy + r * 0.65f, p);
                    break;
                case PHOTO:
                    canvas.drawRoundRect(new RectF(cx - r, cy - r * 0.8f, cx + r, cy + r * 0.8f),
                            dp(3), dp(3), p);
                    canvas.drawCircle(cx - r * 0.45f, cy - r * 0.35f, dp(2.4f), p);
                    Path m = new Path();
                    m.moveTo(cx - r, cy + r * 0.8f);
                    m.lineTo(cx - r * 0.25f, cy);
                    m.lineTo(cx + r * 0.2f, cy + r * 0.45f);
                    m.lineTo(cx + r * 0.5f, cy + r * 0.1f);
                    m.lineTo(cx + r, cy + r * 0.8f);
                    canvas.drawPath(m, p);
                    break;
                case COLOR:
                    canvas.drawCircle(cx, cy, r, p);
                    p.setStyle(Paint.Style.FILL);
                    int[] dots = {0xFFEF5350, 0xFFFFCA28, 0xFF66BB6A, 0xFF63B8E6};
                    float[][] pos = {{-0.45f, -0.4f}, {0.4f, -0.45f}, {-0.5f, 0.35f}, {0.45f, 0.4f}};
                    for (int i = 0; i < dots.length; i++) {
                        p.setColor(dots[i]);
                        canvas.drawCircle(cx + pos[i][0] * r, cy + pos[i][1] * r, dp(3), p);
                    }
                    break;
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(ink);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(dp(9.5f));
            canvas.drawText(label, cx, h - dp(6), p);
        }
    }

    private void updateTint() {
        if (tintBmp == null || maskBmp == null) return;
        Canvas c = new Canvas(tintBmp);
        c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
        c.drawColor(maskColor);
        Paint p = new Paint();
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        c.drawBitmap(maskBmp, 0, 0, p);
    }

    private class MaskView extends View {
        private float lastX, lastY;
        private final RectF dst = new RectF();
        private float zoom = 1f, panX = 0f, panY = 0f;
        private float lastFocusX, lastFocusY;
        private final ScaleGestureDetector scaleDetector;

        MaskView() {
            super(MainActivity.this);
            setBackgroundColor(Color.BLACK);
            scaleDetector = new ScaleGestureDetector(MainActivity.this,
                    new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        @Override
                        public boolean onScaleBegin(ScaleGestureDetector d) {
                            lastFocusX = d.getFocusX();
                            lastFocusY = d.getFocusY();
                            return true;
                        }
                        @Override
                        public boolean onScale(ScaleGestureDetector d) {
                            float fx = d.getFocusX(), fy = d.getFocusY();
                            float factor = d.getScaleFactor();
                            float newZoom = Math.max(1f, Math.min(4f, zoom * factor));
                            float applied = newZoom / zoom;
                            // jaga titik fokus tetap di tempat, lalu ikuti geseran dua jari
                            panX = fx - getWidth() / 2f - (fx - getWidth() / 2f - panX) * applied
                                    + (fx - lastFocusX);
                            panY = fy - getHeight() / 2f - (fy - getHeight() / 2f - panY) * applied
                                    + (fy - lastFocusY);
                            zoom = newZoom;
                            lastFocusX = fx;
                            lastFocusY = fy;
                            clampPan();
                            invalidate();
                            return true;
                        }
                    });
        }

        void zoomBy(float factor) {
            zoom = Math.max(1f, Math.min(4f, zoom * factor));
            clampPan();
            invalidate();
        }

        void resetZoom() {
            zoom = 1f; panX = 0f; panY = 0f;
            invalidate();
        }

        void zoomCycle() {
            float[] levels = {1f, 1.8f, 2.6f, 3.6f};
            float next = 1f;
            for (float lv : levels) {
                if (zoom < lv - 0.05f) { next = lv; break; }
            }
            zoom = next;
            if (zoom <= 1f) { panX = 0f; panY = 0f; }
            clampPan();
            invalidate();
        }

        private void clampPan() {
            computeDst();
            float maxPanX = Math.max(0, (dst.width() - getWidth()) / 2 + dp(40));
            float maxPanY = Math.max(0, (dst.height() - getHeight()) / 2 + dp(40));
            panX = Math.max(-maxPanX, Math.min(maxPanX, panX));
            panY = Math.max(-maxPanY, Math.min(maxPanY, panY));
        }

        private void computeDst() {
            float scale = Math.min(getWidth() / (float) photoBmp.getWidth(),
                    getHeight() / (float) photoBmp.getHeight()) * zoom;
            float w = photoBmp.getWidth() * scale, h = photoBmp.getHeight() * scale;
            dst.set((getWidth() - w) / 2 + panX, (getHeight() - h) / 2 + panY,
                    (getWidth() + w) / 2 + panX, (getHeight() + h) / 2 + panY);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (photoBmp == null) return;
            computeDst();
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(photoBmp, null, dst, p);
            p.setAlpha(140);
            canvas.drawBitmap(tintBmp, null, dst, p);
        }

        private float[] toMask(float x, float y) {
            computeDst();
            float mx = (x - dst.left) / dst.width() * maskBmp.getWidth();
            float my = (y - dst.top) / dst.height() * maskBmp.getHeight();
            return new float[]{mx, my};
        }

        private void paintAt(float x0, float y0, float x1, float y1) {
            Canvas c = new Canvas(maskBmp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Color.WHITE);
            float width = brushSize * maskBmp.getWidth() / 540f;
            p.setStrokeWidth(width);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            if (tool == 1) p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            // cap rapat sepanjang garis supaya sapuan tidak putus jadi bulatan terpisah
            float dist = (float) Math.hypot(x1 - x0, y1 - y0);
            int steps = Math.max(1, (int) Math.ceil(dist / Math.max(1f, width * 0.2f)));
            for (int i = 0; i <= steps; i++) {
                float t = i / (float) steps;
                float x = x0 + (x1 - x0) * t, y = y0 + (y1 - y0) * t;
                c.drawCircle(x, y, width / 2, p);
            }
            c.drawLine(x0, y0, x1, y1, p);
            updateTint();
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (photoBmp == null) return false;
            // jangan biarkan halaman ikut bergeser saat menguas/mengatur pratinjau
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            scaleDetector.onTouchEvent(e);
            if (e.getPointerCount() >= 2) return true;
            if (tool == 4) { // geser layar: satu jari menggeser foto, tidak menguas
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    lastX = e.getX(); lastY = e.getY();
                } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    panX += e.getX() - lastX;
                    panY += e.getY() - lastY;
                    lastX = e.getX(); lastY = e.getY();
                    clampPan();
                    invalidate();
                }
                return true;
            }
            float[] m = toMask(e.getX(), e.getY());
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pushUndo();
                    lastX = m[0]; lastY = m[1];
                    if (tool == 2 || tool == 3) {
                        Wand.fill(maskBmp, maskPhotoBmp, Math.round(m[0]), Math.round(m[1]),
                                tolerance, tool == 2);
                        updateTint(); invalidate();
                    } else {
                        paintAt(m[0], m[1], m[0], m[1]);
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (tool == 0 || tool == 1) paintAt(lastX, lastY, m[0], m[1]);
                    lastX = m[0]; lastY = m[1];
                    return true;
                default:
                    return true;
            }
        }
    }

    // ---------- editor Bentuk (gaya sama dengan editor Ayun) ----------
    private void showPixelEditor() {
        currentScreen = "pixel";
        pixelPhoto = WallStore.loadPhoto(this, WallStore.MODE_PIXEL, 1080);
        if (pixelPhoto == null) { pickPhoto(); return; }
        pp = WallStore.pixelParams(this);

        // halaman terkunci, tidak bisa di-scroll
        LinearLayout root = column(10);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        Button back = button("‹ Kembali", false);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showHome(); }
        });
        head.addView(back);
        head.addView(text("Bentuk", 21, TEXT, true));
        root.addView(head);

        pixelView = new PixelView();
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        vlp.setMargins(0, dp(6), 0, dp(8));
        pixelView.setLayoutParams(vlp);
        root.addView(pixelView);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(8), dp(6), dp(8), dp(8));
        panel.setBackground(rounded(SURFACE, 18));

        // baris bentuk berikon, bisa digeser menyamping
        HorizontalScrollView toolScroll = new HorizontalScrollView(this);
        toolScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout toolRow = new LinearLayout(this);
        toolRow.setOrientation(LinearLayout.HORIZONTAL);
        final IconButton[] shapeBtns = new IconButton[PixelScene.SHAPE_NAMES.length];
        for (int i = 0; i < shapeBtns.length; i++) {
            final int idx = i;
            shapeBtns[i] = iconButton(100 + i, PixelScene.SHAPE_NAMES[i]);
            shapeBtns[i].setSelectedState(pp.shape == i);
            shapeBtns[i].setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    pp.shape = idx;
                    for (int j = 0; j < shapeBtns.length; j++) {
                        shapeBtns[j].setSelectedState(j == idx);
                    }
                    pixelView.invalidate();
                }
            });
            toolRow.addView(shapeBtns[i]);
        }
        IconButton colorBtn = iconButton(IconButton.COLOR, "Warna latar");
        colorBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showBgDialog(); }
        });
        toolRow.addView(colorBtn);
        IconButton centerBtn = iconButton(IconButton.PAN, "Tengahkan");
        centerBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pp.cx = 0.5f; pp.cy = 0.42f;
                pixelView.invalidate();
            }
        });
        toolRow.addView(centerBtn);
        IconButton photoBtn = iconButton(IconButton.PHOTO, "Foto");
        photoBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pendingMode = WallStore.MODE_PIXEL; pickPhoto(); }
        });
        toolRow.addView(photoBtn);
        toolScroll.addView(toolRow);
        panel.addView(toolScroll);

        panel.addView(rangeSlider("Ukuran bentuk", 35, 95, pp.size * 100, new SliderListener() {
            public void onValue(float v) { pp.size = v / 100f; pixelView.invalidate(); }
        }));
        panel.addView(rangeSlider("Zoom foto", 100, 260, pp.zoom * 100, new SliderListener() {
            public void onValue(float v) { pp.zoom = v / 100f; pixelView.invalidate(); }
        }));

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView hint = text("Geser bentuknya untuk memindah posisi.", 12, MUTED, false);
        bottomRow.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button install = button("Pasang wallpaper", true);
        install.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                WallStore.savePixelParams(MainActivity.this, pp);
                launchWallpaperChooser("Di jendela pemasangan pilih \"Layar utama dan layar kunci\". Tekan pratinjau untuk melihat pengembangannya.");
            }
        });
        bottomRow.addView(install);
        panel.addView(bottomRow);
        root.addView(panel);
        animateIn(pixelView, 12, 0);
        animateIn(panel, 26, 90);
        setContentView(root);
    }

    private LinearLayout rangeSlider(final String label, final int min, int max, float value,
                                     final SliderListener listener) {
        final TextView tv = text(tr(label) + "  " + Math.round(value), 13, TEXT, false);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, Math.round(value) - min)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                tv.setText(tr(label) + "  " + (progress + min));
                listener.onValue(progress + min);
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        return sliderRow(tv, sb);
    }

    private void showBgDialog() {
        final int[] palette = {0, 0xFF3D5A80, 0xFF7FB6DD, 0xFFF2C14E,
                0xFFEF7D9B, 0xFF8E7CC3, 0xFFF4F1EA, 0xFF23272E};
        final String[] names = {"Otomatis", "Biru tua", "Biru muda", "Kuning",
                "Pink", "Ungu", "Putih", "Gelap"};
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(16), dp(16), dp(16), dp(16));
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("Warna latar"))
                .setView(grid)
                .create();
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 4; col++) {
                final int idx = r * 4 + col;
                final int c = palette[idx];
                Button sw = new Button(this);
                sw.setText(tr(names[idx]));
                sw.setTextSize(10);
                sw.setAllCaps(false);
                int bg = c == 0 ? PixelScene.autoColor(pixelPhoto) : c;
                sw.setTextColor(bg == 0xFFF4F1EA || bg == 0xFFF2C14E ? 0xFF0B2233 : TEXT);
                sw.setBackground(rounded(bg, 14));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(72), dp(56));
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                sw.setLayoutParams(lp);
                sw.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        pp.bg = c;
                        pixelView.invalidate();
                        dialog.dismiss();
                    }
                });
                row.addView(sw);
            }
            grid.addView(row);
        }
        dialog.show();
    }

    private class PixelView extends View {
        PixelView() { super(MainActivity.this); }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (pixelPhoto != null && pp != null) {
                PixelScene.draw(canvas, getWidth(), getHeight(), pixelPhoto, pp, 0f, true);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (pp == null) return false;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN
                    || e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                pp.cx = Math.max(0.08f, Math.min(0.92f, e.getX() / getWidth()));
                pp.cy = Math.max(0.08f, Math.min(0.92f, e.getY() / getHeight()));
                invalidate();
                return true;
            }
            return true;
        }
    }
}
