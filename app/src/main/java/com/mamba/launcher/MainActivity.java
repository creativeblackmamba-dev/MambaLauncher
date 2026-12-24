package com.mamba.launcher;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    static class App { String label, pkg, cls; Drawable icon; boolean game; String key() { return pkg + "/" + cls; } }

    // name, then choices. Every setting is free.
    static final String[][] OPTS = {
        {"Theme", "Venom green", "Cyber blue", "Blood red", "Royal purple", "Gold", "Hot pink", "Ice white", "Orange"},
        {"Background", "Particles", "Neon grid", "Waves", "Plain black", "Carbon fibre", "Brushed metal", "Hex rings", "Warp stars (live)", "Matrix (live)", "Gradient", "My photo"},
        {"Columns", "4", "5", "6", "3"},
        {"Icon size", "Medium", "Large", "Small"},
        {"Icon shape", "Rounded", "Circle", "Hexagon", "Square", "Diamond"},
        {"Labels", "On", "Off"},
        {"Card glow", "Off", "On"},
        {"Entry animation", "Zoom", "Slide up", "Flip", "Spin", "Fade", "Bounce", "Slide side", "None", "Drop", "Elastic", "Swing", "Roll", "Wave", "Flip X", "Pop", "Rise"},
        {"Animation speed", "Normal", "Fast", "Slow"},
        {"Tap effect", "Pulse", "Spin", "Flip", "Shake", "None", "Shrink", "Jump", "Flip X", "Wobble"},
        {"Launch splash", "On", "Off"},
        {"Sort", "A to Z", "Z to A", "Most played"},
        {"Orientation", "Auto", "Portrait", "Landscape"},
        {"HUD", "On", "Off"},
        {"Glass UI", "On", "Off"},
        {"Wallpaper dim", "None", "Light", "Dark"}
    };
    static final int[] COLORS = {0xFF39FF14, 0xFF00D4FF, 0xFFFF2D3D, 0xFFA855F7, 0xFFFFC400, 0xFFFF3EA5, 0xFFE6F7FF, 0xFFFF7A00};
    static final String[] TABS = {"GAMES", "FAVS", "ALL"};

    SharedPreferences sp;
    final List<App> apps = new ArrayList<>(), shown = new ArrayList<>();
    BgView bg;
    GridView grid;
    TextView hud, empty;
    EditText search;
    LinearLayout tabs;
    int tab = 0;
    final Handler ui = new Handler(Looper.getMainLooper());
    final Runnable tick = new Runnable() { public void run() { updateHud(); ui.postDelayed(this, 5000); } };

    int opt(int i) { return sp.getInt("o" + i, 0); }
    int accent() { return COLORS[opt(0)]; }
    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density); }
    Set<String> set(String n) { return new HashSet<>(sp.getStringSet(n, new HashSet<>())); }
    void toggle(String n, String k) {
        Set<String> s = set(n);
        if (!s.remove(k)) s.add(k);
        sp.edit().putStringSet(n, s).apply();
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("p", 0);
        FrameLayout root = new FrameLayout(this);
        bg = new BgView(this);
        root.addView(bg);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setFitsSystemWindows(true);
        col.setPadding(dp(12), dp(8), dp(12), 0);
        hud = text("", 15);
        hud.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        col.addView(hud);
        gauge = new Gauge(this);
        col.addView(gauge, new LinearLayout.LayoutParams(-1, sp.getBoolean("g", true) ? dp(130) : 0));
        hud.setOnClickListener(v -> {
            boolean open = !sp.getBoolean("g", true);
            sp.edit().putBoolean("g", open).apply();
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofInt(gauge.getHeight(), open ? dp(130) : 0);
            a.addUpdateListener(x -> { gauge.getLayoutParams().height = (int) x.getAnimatedValue(); gauge.requestLayout(); });
            a.setInterpolator(new android.view.animation.OvershootInterpolator());
            a.setDuration(450).start();
        });
        search = new EditText(this);
        GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent e) { unlock(); return true; }
        });
        search.setOnTouchListener((v, e) -> { gd.onTouchEvent(e); return false; });
        search.setHint("Search");
        search.setSingleLine();
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            public void onTextChanged(CharSequence s, int a, int c, int d) { refresh(); }
            public void afterTextChanged(Editable e) {}
        });
        col.addView(search);
        tabs = new LinearLayout(this);
        col.addView(tabs);
        empty = text("Nothing here yet. Long-press an app in ALL to add it.", 14);
        col.addView(empty);
        grid = new GridView(this);
        grid.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        grid.setVerticalSpacing(dp(12));
        grid.setHorizontalSpacing(dp(8));
        grid.setSelector(new ColorDrawable(0));
        grid.setOnItemClickListener((a, v, i, id) -> launch(shown.get(i), v));
        grid.setOnItemLongClickListener((a, v, i, id) -> { menu(shown.get(i)); return true; });
        col.addView(grid, new LinearLayout.LayoutParams(-1, -1));
        root.addView(col);
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume(); apply(); ui.post(tick);
        new Thread(() -> { List<App> l = load(); ui.post(() -> { apps.clear(); apps.addAll(l); icons.evictAll(); refresh(); }); }).start();
    }
    @Override protected void onPause() { super.onPause(); ui.removeCallbacks(tick); if (tab == 3) tab = 0; }
    @Override public void onBackPressed() { search.setText(""); }

    TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(Color.WHITE);
        t.setPadding(dp(4), dp(6), dp(4), dp(6));
        return t;
    }

    final android.util.LruCache<String, Bitmap> icons = new android.util.LruCache<String, Bitmap>(12 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    Gauge gauge;
    String picking;

    String name(App a) { return sp.getString("l" + a.key(), a.label); }

    Bitmap read(Uri u, int max) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(getContentResolver().openInputStream(u), null, o);
            o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / max);
            o.inJustDecodeBounds = false;
            return BitmapFactory.decodeStream(getContentResolver().openInputStream(u), null, o);
        } catch (Exception e) { return null; }
    }

    void pick(String what) {
        picking = what;
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 5);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req != 5 || res != RESULT_OK || data == null) return;
        Uri u = data.getData();
        getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        sp.edit().putString(picking, u.toString()).apply();
        if (picking.equals("wall")) { bg.photo = null; sp.edit().putInt("o1", 10).apply(); }
        icons.evictAll(); apply();
    }

    GradientDrawable panel() {
        boolean glass = opt(14) == 0;
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            glass ? new int[]{0x55FFFFFF, 0x18FFFFFF, 0x30FFFFFF} : new int[]{0xEE15171F, 0xEE15171F});
        g.setCornerRadius(dp(24));
        if (glass) g.setStroke(dp(1), 0x66FFFFFF);
        return g;
    }

    void ask(String title, boolean secret, java.util.function.Consumer<String> done) {
        EditText e = new EditText(this);
        if (secret) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this).setTitle(title).setView(e)
            .setPositiveButton("OK", (d, i) -> done.accept(e.getText().toString())).show();
    }

    static String hash(String s) {
        try { return Arrays.toString(java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes())); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    void unlock() {
        String saved = sp.getString("pw", null);
        ask(saved == null ? "Create a password" : "Password", true, s -> {
            if (s.isEmpty()) return;
            if (saved == null) sp.edit().putString("pw", hash(s)).apply();
            else if (!saved.equals(hash(s))) { Toast.makeText(this, "Wrong password", Toast.LENGTH_SHORT).show(); return; }
            search.setText(""); tab = 3; apply();
        });
    }

    List<App> load() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<App> list = new ArrayList<>();
        for (ResolveInfo r : pm.queryIntentActivities(q, 0)) {
            if (r.activityInfo.packageName.equals(getPackageName())) continue;
            App a = new App();
            a.label = r.loadLabel(pm).toString();
            a.pkg = r.activityInfo.packageName;
            a.cls = r.activityInfo.name;
            a.icon = r.loadIcon(pm);
            ApplicationInfo ai = r.activityInfo.applicationInfo;
            a.game = ai.category == ApplicationInfo.CATEGORY_GAME || (ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
            list.add(a);
        }
        return list;
    }

    void apply() {
        bg.style = opt(1); bg.color = accent(); bg.dim = new int[]{0, 90, 170}[opt(15)];
        if (opt(1) == 10 && bg.photo == null && sp.contains("wall")) bg.photo = read(Uri.parse(sp.getString("wall", "")), 1600);
        if (opt(1) != 10) bg.photo = null;
        bg.invalidate(); icons.evictAll();
        search.setBackground(panel()); search.setPadding(dp(18), dp(10), dp(18), dp(10));
        tabs.setBackground(panel());
        hud.setTextColor(accent());
        hud.setVisibility(opt(13) == 0 ? View.VISIBLE : View.GONE);
        grid.setNumColumns(new int[]{4, 5, 6, 3}[opt(2)]);
        setRequestedOrientation(new int[]{ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT, ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE}[opt(12)]);
        tabs.removeAllViews();
        for (int i = 0; i <= TABS.length; i++) {
            final int n = i;
            TextView t = text(i < TABS.length ? TABS[i] : "SETTINGS", 13);
            t.setGravity(Gravity.CENTER);
            t.setTextColor(i == tab ? accent() : Color.LTGRAY);
            t.setOnClickListener(v -> { if (n == TABS.length) settings(0); else { tab = n; apply(); } });
            tabs.addView(t, new LinearLayout.LayoutParams(0, dp(42), 1));
        }
        refresh();
    }

    void refresh() {
        String s = search.getText().toString().toLowerCase();
        Set<String> fav = set("fav"), hid = set("hid"), add = set("game"), not = set("notgame");
        shown.clear();
        for (App a : apps) {
            String k = a.key();
            boolean game = add.contains(k) || (a.game && !not.contains(k));
            boolean ok = tab == 3 ? hid.contains(k)
                : !hid.contains(k) && (tab == 2 || (tab == 1 ? fav.contains(k) : game));
            if (!s.isEmpty()) ok = !hid.contains(k) && name(a).toLowerCase().contains(s);
            if (ok) shown.add(a);
        }
        shown.sort((x, y) -> {
            if (opt(11) == 2) {
                int d = sp.getInt("n" + y.key(), 0) - sp.getInt("n" + x.key(), 0);
                if (d != 0) return d;
            }
            int d = name(x).compareToIgnoreCase(name(y));
            return opt(11) == 1 ? -d : d;
        });
        empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        grid.setAdapter(new Cards());
        grid.post(this::animateIn);
    }

    class Cards extends BaseAdapter {
        public int getCount() { return shown.size(); }
        public Object getItem(int i) { return shown.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int i, View old, ViewGroup parent) {
            App a = shown.get(i);
            LinearLayout box = (LinearLayout) old;
            if (box == null) {
                box = new LinearLayout(MainActivity.this);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setGravity(Gravity.CENTER_HORIZONTAL);
                box.setPadding(0, dp(8), 0, dp(4));
                if (opt(6) == 1) box.setBackground(panel());
                int size = dp(new int[]{56, 66, 44}[opt(3)]);
                box.addView(new ImageView(MainActivity.this), new LinearLayout.LayoutParams(size, size));
                TextView t = text("", 11);
                t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER);
                t.setVisibility(opt(5) == 0 ? View.VISIBLE : View.GONE);
                box.addView(t);
            }
            box.setAlpha(1); box.setTranslationX(0); box.setTranslationY(0); box.setScaleX(1); box.setScaleY(1);
            box.setRotation(0); box.setRotationX(0); box.setRotationY(0);
            Bitmap bm = icons.get(a.key());
            if (bm == null) {
                Drawable d = a.icon;
                String u = sp.getString("i" + a.key(), null);
                if (u != null) { Bitmap c = read(Uri.parse(u), 256); if (c != null) d = new BitmapDrawable(getResources(), c); }
                icons.put(a.key(), bm = shape(d));
            }
            ((ImageView) box.getChildAt(0)).setImageBitmap(bm);
            ((TextView) box.getChildAt(1)).setText(name(a));
            return box;
        }
    }

    Bitmap shape(Drawable d) {
        int s = dp(72), kind = opt(4);
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Path p = new Path();
        if (kind == 0) p.addRoundRect(0, 0, s, s, s * .25f, s * .25f, Path.Direction.CW);
        else if (kind == 1) p.addCircle(s / 2f, s / 2f, s / 2f, Path.Direction.CW);
        else if (kind == 3) p.addRect(0, 0, s, s, Path.Direction.CW);
        else {
            int n = kind == 2 ? 6 : 4;
            for (int i = 0; i < n; i++) {
                double an = 2 * Math.PI * i / n - Math.PI / 2;
                float x = s / 2f + (float) Math.cos(an) * s / 2f, y = s / 2f + (float) Math.sin(an) * s / 2f;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            p.close();
        }
        c.clipPath(p);
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            int e = s / 4;
            for (Drawable layer : new Drawable[]{a.getBackground(), a.getForeground()}) {
                if (layer == null) continue;
                layer.setBounds(-e, -e, s + e, s + e);
                layer.draw(c);
            }
        } else { d.setBounds(0, 0, s, s); d.draw(c); }
        return b;
    }

    void animateIn() {
        int style = opt(7);
        if (style == 7) return;
        long dur = new long[]{350, 180, 650}[opt(8)];
        for (int i = 0; i < grid.getChildCount(); i++) {
            View v = grid.getChildAt(i);
            v.setAlpha(0);
            if (style == 0) { v.setScaleX(.3f); v.setScaleY(.3f); }
            if (style == 1 || style == 5) v.setTranslationY(dp(120));
            if (style == 2) v.setRotationY(90);
            if (style == 3) v.setRotation(-180);
            if (style == 6) v.setTranslationX(dp(i % 2 == 0 ? -150 : 150));
            if (style == 8) v.setTranslationY(dp(-200));
            if (style == 9 || style == 14) { v.setScaleX(0); v.setScaleY(0); }
            if (style == 10) v.setRotation(35);
            if (style == 11) { v.setRotation(-360); v.setTranslationX(dp(-200)); }
            if (style == 12 || style == 15) v.setTranslationY(dp(60));
            if (style == 13) v.setRotationX(90);
            v.animate().rotationX(0).alpha(1).scaleX(1).scaleY(1).translationX(0).translationY(0).rotation(0).rotationY(0)
                .setStartDelay(style == 12 ? i * dur / 6 : i * dur / 14).setDuration(dur)
                .setInterpolator(style == 9 || style == 10 || style == 14 ? new android.view.animation.OvershootInterpolator(3)
                    : style == 5 || style == 8 ? new android.view.animation.BounceInterpolator()
                    : new android.view.animation.DecelerateInterpolator());
        }
    }

    void launch(App a, View v) {
        int fx = opt(9);
        ViewPropertyAnimator an = v.animate().setStartDelay(0).setDuration(new long[]{220, 120, 400}[opt(8)]);
        if (fx == 0) an.scaleX(1.25f).scaleY(1.25f);
        if (fx == 1) an.rotationBy(360);
        if (fx == 2) an.rotationYBy(360);
        if (fx == 3) an.translationX(dp(14)).setInterpolator(new android.view.animation.CycleInterpolator(3));
        if (fx == 5) an.scaleX(.7f).scaleY(.7f);
        if (fx == 6) an.translationY(dp(-30));
        if (fx == 7) an.rotationXBy(360);
        if (fx == 8) an.rotation(18).setInterpolator(new android.view.animation.CycleInterpolator(2));
        an.withEndAction(() -> {
            v.setScaleX(1); v.setScaleY(1); v.setTranslationX(0); v.setTranslationY(0); v.setRotation(0);
            sp.edit().putInt("n" + a.key(), sp.getInt("n" + a.key(), 0) + 1).apply();
            if (opt(10) == 0) splash(a); else start(a);
        });
    }

    void splash(App a) {
        FrameLayout root = (FrameLayout) findViewById(android.R.id.content);
        TextView t = text("▶ " + a.label.toUpperCase(), 28);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(accent());
        t.setBackgroundColor(0xF2000000);
        t.setClickable(true);
        root.addView(t);
        t.setAlpha(0); t.setScaleX(1.4f); t.setScaleY(1.4f);
        t.animate().alpha(1).scaleX(1).scaleY(1).setDuration(350).withEndAction(() -> {
            start(a);
            ui.postDelayed(() -> root.removeView(t), 500);
        });
    }

    void start(App a) {
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(a.pkg, a.cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) { Toast.makeText(this, "Can't open " + a.label, Toast.LENGTH_SHORT).show(); }
    }

    void menu(App a) {
        String k = a.key();
        boolean game = set("game").contains(k) || (a.game && !set("notgame").contains(k));
        String[] items = {set("fav").contains(k) ? "Remove favourite" : "Add favourite",
            game ? "Remove from games" : "Add to games",
            set("hid").contains(k) ? "Unhide" : "Hide", "App info", "Uninstall", "Rename", "Change icon", "Reset name and icon"};
        new AlertDialog.Builder(this).setTitle(a.label).setItems(items, (d, i) -> {
            if (i == 0) toggle("fav", k);
            if (i == 1) {
                Set<String> add = set("game"), not = set("notgame");
                if (game) { add.remove(k); not.add(k); } else { not.remove(k); add.add(k); }
                sp.edit().putStringSet("game", add).putStringSet("notgame", not).apply();
            }
            if (i == 2) { toggle("hid", k); if (!sp.contains("pw")) ask("Set hidden-space password", true, s -> { if (!s.isEmpty()) sp.edit().putString("pw", hash(s)).apply(); }); }
            if (i == 5) ask("New name", false, s -> { if (!s.isEmpty()) sp.edit().putString("l" + k, s).apply(); refresh(); });
            if (i == 6) pick("i" + k);
            if (i == 7) { sp.edit().remove("l" + k).remove("i" + k).apply(); icons.evictAll(); }
            Uri u = Uri.parse("package:" + a.pkg);
            if (i == 3) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, u));
            if (i == 4) startActivity(new Intent(Intent.ACTION_DELETE, u));
            refresh();
        }).show();
    }

    void settings(int scroll) {
        String[] rows = new String[OPTS.length + 3];
        for (int i = 0; i < OPTS.length; i++) rows[i] = OPTS[i][0] + ":  " + OPTS[i][opt(i) + 1];
        rows[OPTS.length] = "Set as default launcher";
        rows[OPTS.length + 1] = "Choose wallpaper photo";
        rows[OPTS.length + 2] = "Performance booster (Shizuku)";
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Customise (tap to change)").setItems(rows, (x, i) -> {
            if (i == OPTS.length + 1) { pick("wall"); return; }
            if (i == OPTS.length + 2) { Booster.show(this); return; }
            if (i == OPTS.length) { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); return; }
            sp.edit().putInt("o" + i, (opt(i) + 1) % (OPTS[i].length - 1)).apply();
            int pos = ((AlertDialog) x).getListView().getFirstVisiblePosition();
            apply();
            settings(pos);
        }).show();
        d.getListView().setSelection(scroll);
    }

    void updateHud() {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(m);
        int bat = ((BatteryManager) getSystemService(BATTERY_SERVICE)).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        gauge.set(1f - m.availMem / (float) m.totalMem);
        hud.setText(String.format("%tR   BAT %d%%   RAM %.1f GB free", new Date(), bat, m.availMem / 1073741824f));
    }
}
