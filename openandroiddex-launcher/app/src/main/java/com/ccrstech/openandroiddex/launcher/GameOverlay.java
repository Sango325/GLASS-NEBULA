package com.ccrstech.openandroiddex.launcher;

import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * The Glass Nebula game overlay: a small card that floats over the desktop
 * and reads what the phone is actually doing — the streamed frame rate, the
 * panel's own top rate, processor and memory load, and the temperature if the
 * device will say so.
 *
 * <p>An overlay WINDOW, on the pattern of {@link ShotHud} and
 * {@link TransferHud}: the point is to stay visible while something else — a
 * game, most of all — covers the desktop, and views inside the activity's own
 * tree cannot do that. Not focusable, so it never takes the keyboard away
 * from the game; taps still reach it, which is how the ✕ turns it off.
 *
 * <p><b>What is real and what is N/A.</b> Every figure here comes from the
 * shared sampler ({@link SysStats}) or from the panel itself:
 * <ul>
 * <li>FPS — the desktop's streamed frame rate, counted from the scrcpy
 * server through the window daemon ({@code WmClient.desktopFps}). It exists
 * only while a display is being streamed; standalone, on the phone's own
 * screen, it is N/A. It is NOT the panel's refresh rate, which is its own
 * row.</li>
 * <li>Hz — {@link LauncherActivity#panelTopRate}: the fastest mode of the
 * phone's panel. A capacity of the hardware, not a measurement of frames.</li>
 * <li>CPU — {@link SysStats#cpuPercent}; -1, the real answer on devices
 * whose uid cannot read /proc/stat and where the daemon did not answer,
 * shows as N/A rather than as a confident 0%.</li>
 * <li>GPU — there is no public Android API for GPU load on a phone; this row
 * is always N/A. It is shown anyway, clearly labelled, so nobody mistakes
 * the CPU line for the GPU.</li>
 * <li>RAM — {@link ActivityManager.MemoryInfo} through the sampler.</li>
 * <li>Temperature — best-effort read of {@code /sys/class/thermal} CPU
 * zones, which many devices refuse an ordinary app. Anything unreadable is
 * N/A, latched after the first failure so the card does not keep knocking on
 * a door that will not open.</li>
 * </ul>
 */
final class GameOverlay {

    /** How often the figures refresh. */
    private static final int TICK_MS = 1000;

    /** The honest answer for anything the device will not report. */
    private static final String NA = "N/A";

    private final LauncherActivity act;
    private final DexTheme theme;

    private View card;
    private boolean overlayWindow;

    private TextView fpsValue;
    private TextView hzValue;
    private TextView cpuValue;
    private TextView gpuValue;
    private TextView ramValue;
    private TextView tempValue;

    /** Latest temperature reading; the sampler thread writes, the tick reads. */
    private volatile String tempText = NA;
    /** Latched once /sys/class/thermal proves unreadable — see the class doc. */
    private volatile boolean tempUnavailable;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            update();
        }
    };

    private GameOverlay(LauncherActivity act) {
        this.act = act;
        this.theme = DexTheme.of(act);
    }

    /**
     * Build, attach and start the card. Null when there is nowhere to put it
     * — the overlay permission is the gate, and without it there is no
     * in-activity fallback worth having: a monitor that hides behind the very
     * windows it is meant to watch is not a monitor.
     */
    static GameOverlay show(LauncherActivity act) {
        if (!act.overlaysUsable()) return null;
        GameOverlay o = new GameOverlay(act);
        o.build();
        if (o.card == null) return null;
        o.attach();
        if (o.card == null) return null;
        o.update();
        return o;
    }

    // ── the card ────────────────────────────────────────────────────────

    private void build() {
        try {
            card = LayoutInflater.from(act).inflate(R.layout.game_overlay, null);
        } catch (Exception e) {
            DexLog.warn("overlay", "cannot inflate the game overlay", e);
            card = null;
            return;
        }
        LinearLayout root = card.findViewById(R.id.game_overlay_card);
        root.setBackground(act.roundedFill(theme.card(), 16));
        root.setPadding(act.dp(12), act.dp(10), act.dp(12), act.dp(10));
        root.setElevation(act.dp(10));

        TextView title = card.findViewById(R.id.game_overlay_title);
        title.setText(R.string.st_game_overlay);
        title.setTextColor(theme.text);
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, act.sp(12.5f));
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                android.graphics.Typeface.NORMAL));

        TextView close = card.findViewById(R.id.game_overlay_close);
        close.setText("✕");
        close.setTextColor(theme.textFaint);
        close.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, act.sp(12.5f));
        close.setGravity(Gravity.CENTER);
        close.setPadding(act.dp(8), 0, 0, 0);
        close.setContentDescription(act.getString(R.string.st_off));
        // Turning it off is a settings write like any other: the broadcast
        // reaches the launcher, which takes the window down — one code path
        // for the toggle, the ✕ and a shell rebuild.
        close.setOnClickListener(v ->
                DexPrefs.put(act, DexPrefs.KEY_GAME_OVERLAY, DexPrefs.DEF_GAME_OVERLAY));

        fpsValue = styleRow(R.id.game_overlay_row_fps, R.id.game_overlay_fps_label,
                R.id.game_overlay_fps_value, R.string.tm_fps_short);
        hzValue = styleRow(R.id.game_overlay_row_hz, R.id.game_overlay_hz_label,
                R.id.game_overlay_hz_value, R.string.ov_hz_short);
        cpuValue = styleRow(R.id.game_overlay_row_cpu, R.id.game_overlay_cpu_label,
                R.id.game_overlay_cpu_value, R.string.tm_cpu_short);
        gpuValue = styleRow(R.id.game_overlay_row_gpu, R.id.game_overlay_gpu_label,
                R.id.game_overlay_gpu_value, R.string.ov_gpu_short);
        ramValue = styleRow(R.id.game_overlay_row_ram, R.id.game_overlay_ram_label,
                R.id.game_overlay_ram_value, R.string.tm_mem_short);
        tempValue = styleRow(R.id.game_overlay_row_temp, R.id.game_overlay_temp_label,
                R.id.game_overlay_temp_value, R.string.ov_temp_short);

        DexFonts.applyTo(act, root);
        DexCursors.decorate(root);
    }

    /** Style one label/value row; returns the value view. */
    private TextView styleRow(int rowId, int labelId, int valueId, int labelRes) {
        LinearLayout row = card.findViewById(rowId);
        row.setPadding(0, act.dp(4), 0, act.dp(2));
        TextView label = card.findViewById(labelId);
        label.setText(labelRes);
        label.setTextColor(theme.textDim);
        label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, act.sp(11.5f));
        TextView value = card.findViewById(valueId);
        value.setTextColor(theme.accent);
        value.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, act.sp(11.5f));
        value.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                android.graphics.Typeface.NORMAL));
        return value;
    }

    /** The overlay window, in the corner above the taskbar — see ShotHud. */
    private void attach() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                // Not focusable: the game keeps the keyboard. Taps still
                // reach the card, which is all the ✕ needs.
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.END;
        lp.x = act.dp(16);
        lp.y = act.dp(LauncherActivity.TASKBAR_DP + 14);
        Glass.apply(act, lp, act.uiDensity());
        try {
            act.getWindowManager().addView(card, lp);
            overlayWindow = true;
        } catch (Exception e) {
            DexLog.warn("overlay", "game overlay window rejected", e);
            card = null;
        }
    }

    // ── the figures ─────────────────────────────────────────────────────

    private void update() {
        if (card == null) return;
        SysStats stats = act.sysStats;
        // One sampler for the whole shell (see SysStats): the CPU figure is a
        // difference between two readings, and a second sampler here would
        // disagree with the taskbar's on screen.
        if (stats != null) stats.sample();
        sampleTempAsync();

        // The streamed frame rate, or N/A where nothing is being streamed.
        int fps = stats == null ? -1 : stats.fps;
        fpsValue.setText(fps < 0 ? NA : String.valueOf(fps));
        // The panel's top refresh rate — a DIFFERENT quantity from the FPS
        // above, which is why it has its own row and its own unit.
        hzValue.setText(act.panelTopRate() + " Hz");
        int cpu = stats == null ? -1 : stats.cpuPercent;
        cpuValue.setText(cpu < 0 ? NA : cpu + "%");
        // No public Android API for phone GPU load: N/A is the honest answer,
        // and it is kept as a row so the CPU line is never mistaken for one.
        gpuValue.setText(NA);
        if (stats != null) {
            ramValue.setText(stats.memPercent + "% · "
                    + SysStats.bytes(stats.memUsedBytes));
        } else {
            ramValue.setText(NA);
        }
        tempValue.setText(tempText);

        act.handler().postDelayed(tick, TICK_MS);
    }

    /**
     * The temperature is file I/O — read it off the main thread, on one
     * long-lived worker rather than a fresh thread a second: the card ticks
     * for as long as it is up, and a thread per tick would spend its whole
     * life starting threads.
     */
    private final java.util.concurrent.ExecutorService tempExecutor =
            java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "gameoverlay-temp");
                t.setDaemon(true);
                return t;
            });

    /** The temperature is file I/O — read it off the main thread. */
    private void sampleTempAsync() {
        if (tempUnavailable || tempExecutor.isShutdown()) return;
        if (!tempBusy.compareAndSet(false, true)) return;
        try {
            tempExecutor.execute(() -> {
                try {
                    tempText = readCpuTemp();
                } finally {
                    tempBusy.set(false);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            tempBusy.set(false);
        }
    }

    private final java.util.concurrent.atomic.AtomicBoolean tempBusy =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    /**
     * The hottest CPU zone the device will let us read, as "42°C", or N/A.
     * Zone types are vendor strings; "cpu" anywhere in the type is the best
     * filter there is, and a device that exposes nothing matching — or
     * refuses the read, which is common — gets the latched N/A.
     */
    private String readCpuTemp() {
        File[] zones;
        try {
            zones = new File("/sys/class/thermal").listFiles();
        } catch (Throwable t) {
            tempUnavailable = true;
            return NA;
        }
        if (zones == null) {
            tempUnavailable = true;
            return NA;
        }
        float hottest = Float.NaN;
        for (File zone : zones) {
            String type = readText(new File(zone, "type"));
            if (type == null || !type.toLowerCase(Locale.US).contains("cpu")) continue;
            float t = parseTemp(readText(new File(zone, "temp")));
            if (!Float.isNaN(t) && (Float.isNaN(hottest) || t > hottest)) hottest = t;
        }
        if (Float.isNaN(hottest)) {
            tempUnavailable = true;
            return NA;
        }
        return String.format(Locale.US, "%.0f°C", hottest);
    }

    /** Millidegrees from a zone's temp file, sanity-checked, or NaN. */
    private static float parseTemp(String raw) {
        if (raw == null) return Float.NaN;
        try {
            float c = Long.parseLong(raw.trim()) / 1000f;
            // Anything outside this was not degrees Celsius
            return c > -40f && c < 150f ? c : Float.NaN;
        } catch (NumberFormatException e) {
            return Float.NaN;
        }
    }

    private static String readText(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[64];
            int n = in.read(buf);
            return n <= 0 ? null : new String(buf, 0, n, StandardCharsets.US_ASCII).trim();
        } catch (IOException e) {
            return null;
        }
    }

    // ── teardown ────────────────────────────────────────────────────────

    /**
     * Take the card down — a toggle, the ✕ (through the broadcast above), a
     * shell rebuild, or the activity going away. A detached overlay window
     * left standing is a card nobody can dismiss.
     */
    void detach() {
        act.handler().removeCallbacks(tick);
        tempExecutor.shutdownNow();
        View v = card;
        card = null;
        if (v != null) {
            try {
                if (overlayWindow) {
                    act.getWindowManager().removeViewImmediate(v);
                }
            } catch (Exception ignored) {
            }
        }
        overlayWindow = false;
    }
}
