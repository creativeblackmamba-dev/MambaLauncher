package com.mamba.launcher;

import android.app.*;
import android.content.pm.PackageManager;
import android.widget.Toast;
import rikka.shizuku.Shizuku;

class Booster {
    static final String SCALES = "for k in window_animation_scale transition_animation_scale animator_duration_scale; do settings put global $k ";
    static void show(Activity a) {
        try {
            if (!Shizuku.pingBinder()) { toast(a, "Start the Shizuku app first"); return; }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) { Shizuku.requestPermission(1); return; }
        } catch (Exception e) { toast(a, "Shizuku unavailable"); return; }
        String[] names = {"Close background apps", "Trim app caches", "Faster system animations", "Fixed performance mode ON", "Restore defaults"};
        String[] cmds = {"am kill-all", "pm trim-caches 999999M", SCALES + "0.5; done",
            "cmd power set-fixed-performance-mode-enabled true",
            "cmd power set-fixed-performance-mode-enabled false; " + SCALES + "1; done"};
        new AlertDialog.Builder(a).setTitle("Performance booster").setItems(names, (d, i) -> new Thread(() -> {
            String msg;
            try {
                java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
                m.setAccessible(true);
                java.lang.Process p = (java.lang.Process) m.invoke(null, new String[]{"sh", "-c", cmds[i]}, null, null);
                msg = p.waitFor() == 0 ? "Done: " + names[i] : "Not supported on this phone";
            } catch (Exception e) { msg = "Failed: " + e.getMessage(); }
            String out = msg;
            a.runOnUiThread(() -> toast(a, out));
        }).start()).show();
    }
    static void toast(Activity a, String s) { Toast.makeText(a, s, Toast.LENGTH_LONG).show(); }
}
