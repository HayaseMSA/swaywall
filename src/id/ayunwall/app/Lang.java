package id.ayunwall.app;

import java.util.HashMap;
import java.util.Map;

/** Kamus UI. Kunci = teks Bahasa Indonesia; bahasa lain diterjemahkan dari kunci itu. */
final class Lang {
    static final String[] CODES = {"id", "en", "ja", "ru", "es"};
    static final String[] NAMES = {"Bahasa Indonesia", "English", "日本語", "Русский", "Español"};

    private static final Map<String, Map<String, String>> DICT = new HashMap<>();

    static String tr(String lang, String key) {
        if (key == null || "id".equals(lang)) return key;
        Map<String, String> m = DICT.get(lang);
        if (m == null) return key;
        String v = m.get(key);
        if (v != null) return v;
        Map<String, String> en = DICT.get("en");
        if (en != null && en.get(key) != null) return en.get(key);
        return key;
    }

    private static void put(String lang, String... pairs) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
        DICT.put(lang, m);
    }

    static {
        put("en",
            "Mau bikin wallpaper yang mana? Pilih gaya, lalu pilih foto dari galeri.",
            "Which wallpaper do you want to make? Pick a style, then choose a photo.",
            "Bentuk", "Shape",
            "Foto tampil di dalam bentuk di atas latar warna senada. Saat kunci dibuka, foto mengembang memenuhi layar.",
            "Your photo sits inside a shape over a matching background. When you unlock, it expands to fill the screen.",
            "Ayun", "Sway",
            "Tandai area foto yang akan meregang dan bergoyang mengikuti kemiringan ponsel, jadi ada efek kedalaman.",
            "Mark the part of the photo that stretches and sways as you tilt your phone, for a depth effect.",
            "Aplikasi ini offline dan tidak meminta izin internet atau galeri. Foto diambil lewat pemilih foto sistem.",
            "This app is offline and asks for no internet or gallery permission. Photos come from the system picker.",
            "‹ Kembali", "‹ Back",
            "1 Pilih gaya  ·  2 Atur  ·  3 Pasang", "1 Pick a style  ·  2 Adjust  ·  3 Set",
            "Tidak ada aplikasi pemilih foto di ponsel ini.", "No photo picker app on this phone.",
            "Foto itu tidak bisa dibuka. Coba foto lain ya.", "That photo could not be opened. Try another one.",
            "Tidak berhasil menyimpan foto.", "Could not save the photo.",
            "Tidak berhasil menyimpan penanda.", "Could not save the marking.",
            "Buka Pengaturan > Wallpaper > Wallpaper hidup, lalu pilih SwayWall.",
            "Open Settings > Wallpaper > Live wallpapers, then pick SwayWall.",
            "Di jendela pemasangan, pilih \"Layar kunci\".",
            "In the setup window, choose \"Lock screen\".",
            "Di jendela pemasangan pilih \"Layar utama dan layar kunci\". Tekan pratinjau untuk melihat pengembangannya.",
            "In the setup window choose \"Home screen and lock screen\". Tap the preview to see it expand.",
            "Kuas", "Brush", "Penghapus", "Eraser", "Geser", "Move",
            "Undo", "Undo", "Zoom", "Zoom",
            "Tongkat +", "Wand +", "Tongkat −", "Wand −",
            "Balik", "Invert", "Bersihkan", "Clear", "Foto", "Photo", "Warna", "Color",
            "Ukuran kuas", "Brush size", "Toleransi tongkat", "Wand tolerance",
            "Kekuatan goyangan", "Sway strength", "Elastisitas", "Elasticity",
            "Goyangan sentuhan", "Touch sway", "Pasang wallpaper", "Set wallpaper",
            "Tidak ada yang bisa di-undo.", "Nothing to undo.",
            "Warna penanda", "Marking color", "Warna latar", "Background color",
            "Biru", "Blue", "Merah", "Red", "Hijau", "Green", "Kuning", "Yellow",
            "Ungu", "Purple", "Pink", "Pink", "Oranye", "Orange", "Putih", "White",
            "Otomatis", "Auto", "Biru tua", "Dark blue", "Biru muda", "Light blue",
            "Gelap", "Dark", "Tengahkan", "Center",
            "Ukuran bentuk", "Shape size", "Zoom foto", "Photo zoom",
            "Geser bentuknya untuk memindah posisi.", "Drag the shape to move it.",
            "Lingkaran", "Circle", "Membulat", "Rounded", "Kukis", "Cookie",
            "Bunga", "Flower", "Lengkung", "Arch", "Kapsul", "Capsule",
            "Bahasa", "Language");

        put("ja",
            "Mau bikin wallpaper yang mana? Pilih gaya, lalu pilih foto dari galeri.",
            "どの壁紙を作りますか？スタイルを選んで写真を選んでください。",
            "Bentuk", "シェイプ",
            "Foto tampil di dalam bentuk di atas latar warna senada. Saat kunci dibuka, foto mengembang memenuhi layar.",
            "写真がシェイプの中に表示され、ロック解除で画面いっぱいに広がります。",
            "Ayun", "ゆらぎ",
            "Tandai area foto yang akan meregang dan bergoyang mengikuti kemiringan ponsel, jadi ada efek kedalaman.",
            "スマホの傾きで伸びて揺れる部分を塗って、奥行き効果を作ります。",
            "Aplikasi ini offline dan tidak meminta izin internet atau galeri. Foto diambil lewat pemilih foto sistem.",
            "オフラインで、インターネットやギャラリーの権限は不要です。",
            "‹ Kembali", "‹ 戻る",
            "Tidak ada aplikasi pemilih foto di ponsel ini.", "写真ピッカーがありません。",
            "Foto itu tidak bisa dibuka. Coba foto lain ya.", "その写真を開けませんでした。",
            "Tidak berhasil menyimpan foto.", "写真を保存できませんでした。",
            "Tidak berhasil menyimpan penanda.", "マークを保存できませんでした。",
            "Buka Pengaturan > Wallpaper > Wallpaper hidup, lalu pilih SwayWall.",
            "設定 > 壁紙 > ライブ壁紙 で SwayWall を選んでください。",
            "Di jendela pemasangan, pilih \"Layar kunci\".", "設定画面で「ロック画面」を選んでください。",
            "Di jendela pemasangan pilih \"Layar utama dan layar kunci\". Tekan pratinjau untuk melihat pengembangannya.",
            "設定画面で「ホーム画面とロック画面」を選んでください。",
            "Kuas", "ブラシ", "Penghapus", "消しゴム", "Geser", "移動",
            "Tongkat +", "ワンド +", "Tongkat −", "ワンド −",
            "Balik", "反転", "Bersihkan", "クリア", "Foto", "写真", "Warna", "色",
            "Ukuran kuas", "ブラシサイズ", "Toleransi tongkat", "ワンド許容値",
            "Kekuatan goyangan", "揺れの強さ", "Elastisitas", "弾力",
            "Goyangan sentuhan", "タッチで揺らす", "Pasang wallpaper", "壁紙に設定",
            "Tidak ada yang bisa di-undo.", "元に戻すものがありません。",
            "Warna penanda", "マークの色", "Warna latar", "背景色",
            "Biru", "青", "Merah", "赤", "Hijau", "緑", "Kuning", "黄",
            "Ungu", "紫", "Pink", "ピンク", "Oranye", "オレンジ", "Putih", "白",
            "Otomatis", "自動", "Biru tua", "濃い青", "Biru muda", "水色",
            "Gelap", "ダーク", "Tengahkan", "中央",
            "Ukuran bentuk", "シェイプサイズ", "Zoom foto", "写真ズーム",
            "Geser bentuknya untuk memindah posisi.", "ドラッグして位置を動かせます。",
            "Lingkaran", "円", "Membulat", "丸み", "Kukis", "クッキー",
            "Bunga", "花", "Lengkung", "アーチ", "Kapsul", "カプセル",
            "Bahasa", "言語");

        put("ru",
            "Mau bikin wallpaper yang mana? Pilih gaya, lalu pilih foto dari galeri.",
            "Какие обои хотите сделать? Выберите стиль и фото.",
            "Bentuk", "Форма",
            "Foto tampil di dalam bentuk di atas latar warna senada. Saat kunci dibuka, foto mengembang memenuhi layar.",
            "Фото внутри формы на подходящем фоне. При разблокировке оно расширяется на весь экран.",
            "Ayun", "Качание",
            "Tandai area foto yang akan meregang dan bergoyang mengikuti kemiringan ponsel, jadi ada efek kedalaman.",
            "Отметьте часть фото, которая будет растягиваться и качаться при наклоне телефона.",
            "Aplikasi ini offline dan tidak meminta izin internet atau galeri. Foto diambil lewat pemilih foto sistem.",
            "Приложение работает офлайн и не просит разрешений на интернет или галерею.",
            "‹ Kembali", "‹ Назад",
            "Tidak ada aplikasi pemilih foto di ponsel ini.", "Нет приложения для выбора фото.",
            "Foto itu tidak bisa dibuka. Coba foto lain ya.", "Не удалось открыть фото.",
            "Tidak berhasil menyimpan foto.", "Не удалось сохранить фото.",
            "Tidak berhasil menyimpan penanda.", "Не удалось сохранить отметку.",
            "Buka Pengaturan > Wallpaper > Wallpaper hidup, lalu pilih SwayWall.",
            "Откройте Настройки > Обои > Живые обои и выберите SwayWall.",
            "Di jendela pemasangan, pilih \"Layar kunci\".",
            "В окне установки выберите «Экран блокировки».",
            "Di jendela pemasangan pilih \"Layar utama dan layar kunci\". Tekan pratinjau untuk melihat pengembangannya.",
            "В окне установки выберите «Главный экран и экран блокировки».",
            "Kuas", "Кисть", "Penghapus", "Ластик", "Geser", "Сдвиг",
            "Tongkat +", "Палочка +", "Tongkat −", "Палочка −",
            "Balik", "Инверсия", "Bersihkan", "Очистить", "Foto", "Фото", "Warna", "Цвет",
            "Ukuran kuas", "Размер кисти", "Toleransi tongkat", "Допуск палочки",
            "Kekuatan goyangan", "Сила качания", "Elastisitas", "Эластичность",
            "Goyangan sentuhan", "Качание от касания", "Pasang wallpaper", "Установить обои",
            "Tidak ada yang bisa di-undo.", "Нечего отменять.",
            "Warna penanda", "Цвет отметки", "Warna latar", "Цвет фона",
            "Biru", "Синий", "Merah", "Красный", "Hijau", "Зелёный", "Kuning", "Жёлтый",
            "Ungu", "Фиолетовый", "Pink", "Розовый", "Oranye", "Оранжевый", "Putih", "Белый",
            "Otomatis", "Авто", "Biru tua", "Тёмно-синий", "Biru muda", "Голубой",
            "Gelap", "Тёмный", "Tengahkan", "По центру",
            "Ukuran bentuk", "Размер формы", "Zoom foto", "Масштаб фото",
            "Geser bentuknya untuk memindah posisi.", "Перетащите форму, чтобы переместить её.",
            "Lingkaran", "Круг", "Membulat", "Скруглённая", "Kukis", "Печенье",
            "Bunga", "Цветок", "Lengkung", "Арка", "Kapsul", "Капсула",
            "Bahasa", "Язык");

        put("es",
            "Mau bikin wallpaper yang mana? Pilih gaya, lalu pilih foto dari galeri.",
            "¿Qué fondo quieres crear? Elige un estilo y una foto.",
            "Bentuk", "Forma",
            "Foto tampil di dalam bentuk di atas latar warna senada. Saat kunci dibuka, foto mengembang memenuhi layar.",
            "Tu foto dentro de una forma sobre un fondo a juego. Al desbloquear, se expande a pantalla completa.",
            "Ayun", "Balanceo",
            "Tandai area foto yang akan meregang dan bergoyang mengikuti kemiringan ponsel, jadi ada efek kedalaman.",
            "Marca la parte de la foto que se estira y se balancea al inclinar el teléfono.",
            "Aplikasi ini offline dan tidak meminta izin internet atau galeri. Foto diambil lewat pemilih foto sistem.",
            "Esta app es sin conexión y no pide permisos de internet ni galería.",
            "‹ Kembali", "‹ Atrás",
            "Tidak ada aplikasi pemilih foto di ponsel ini.", "No hay selector de fotos.",
            "Foto itu tidak bisa dibuka. Coba foto lain ya.", "No se pudo abrir esa foto.",
            "Tidak berhasil menyimpan foto.", "No se pudo guardar la foto.",
            "Tidak berhasil menyimpan penanda.", "No se pudo guardar la marca.",
            "Buka Pengaturan > Wallpaper > Wallpaper hidup, lalu pilih SwayWall.",
            "Abre Ajustes > Fondo de pantalla > Fondos animados y elige SwayWall.",
            "Di jendela pemasangan, pilih \"Layar kunci\".",
            "En la ventana de instalación, elige \"Pantalla de bloqueo\".",
            "Di jendela pemasangan pilih \"Layar utama dan layar kunci\". Tekan pratinjau untuk melihat pengembangannya.",
            "En la ventana de instalación elige \"Pantalla de inicio y bloqueo\".",
            "Kuas", "Pincel", "Penghapus", "Borrador", "Geser", "Mover",
            "Tongkat +", "Varita +", "Tongkat −", "Varita −",
            "Balik", "Invertir", "Bersihkan", "Limpiar", "Foto", "Foto", "Warna", "Color",
            "Ukuran kuas", "Tamaño del pincel", "Toleransi tongkat", "Tolerancia de varita",
            "Kekuatan goyangan", "Fuerza del balanceo", "Elastisitas", "Elasticidad",
            "Goyangan sentuhan", "Balanceo táctil", "Pasang wallpaper", "Establecer fondo",
            "Tidak ada yang bisa di-undo.", "Nada que deshacer.",
            "Warna penanda", "Color de marca", "Warna latar", "Color de fondo",
            "Biru", "Azul", "Merah", "Rojo", "Hijau", "Verde", "Kuning", "Amarillo",
            "Ungu", "Morado", "Pink", "Rosa", "Oranye", "Naranja", "Putih", "Blanco",
            "Otomatis", "Auto", "Biru tua", "Azul oscuro", "Biru muda", "Celeste",
            "Gelap", "Oscuro", "Tengahkan", "Centrar",
            "Ukuran bentuk", "Tamaño de forma", "Zoom foto", "Zoom de foto",
            "Geser bentuknya untuk memindah posisi.", "Arrastra la forma para moverla.",
            "Lingkaran", "Círculo", "Membulat", "Redondeada", "Kukis", "Galleta",
            "Bunga", "Flor", "Lengkung", "Arco", "Kapsul", "Cápsula",
            "Bahasa", "Idioma");
    }
}
