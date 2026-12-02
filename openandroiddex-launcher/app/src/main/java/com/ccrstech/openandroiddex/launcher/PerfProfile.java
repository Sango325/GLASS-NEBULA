package com.ccrstech.openandroiddex.launcher;

import android.view.Display;
import android.view.WindowManager;

/**
 * Glass Nebula performance profiles: Eco, Balanced, Performance, Gaming.
 *
 * A profile is a preset over the parameters the shell REALLY owns — no more,
 * and deliberately no less:
 *
 *  - the "Reduce quality" switch ({@link DexPrefs#KEY_PERF}), which
 *    {@link DexTheme} answers by dropping blur, transparency and paper grain,
 *    and which the PC side answers by zeroing the platform's animation scales
 *    and capping the stream's bitrate;
 *  - the blur dial itself ({@link DexPrefs#KEY_BLUR}) for Gaming, where even
 *    the dialled-in glass should sit still while a game is streaming;
 *  - the phone panel's refresh mode, requested the one way an ordinary app
 *    may: {@link WindowManager.LayoutParams#preferredDisplayModeId} on the
 *    desktop's own window. While the desktop is the window in front, the
 *    panel is held at the profile's rate; an app window in front decides for
 *    itself, as it always has.
 *
 * What a profile does NOT do is the honest part: no clock, governor or
 * thermal changes (no public API and no ordinary-app permission for any of
 * them), no charging bypass, no "boost" that would be a fiction. Applying
 * Eco/Performance/Gaming writes the dials named above the same way a finger
 * in the Settings window would — the user can re-dial everything afterwards,
 * and the values are ordinary prefs that survive as they are.
 *
 * The chosen profile is stored in {@link DexPrefs#KEY_PERF_PROFILE} (a plain
 * string key, after the pattern of {@link DexPrefs#KEY_PAPER_TEXTURE}). CHOOSING
 * a profile writes the dials it covers at once, via {@link #choose}; a FRESH
 * SESSION re-asks only the panel-rate half ({@link #applyPanelMode}, through
 * {@link LauncherActivity#reapplyPerfProfile}, for the same reason
 * reapplyPerfMode() re-asks for the animation scales — a panel mode is window
 * state and does not survive). The dial prefs are ordinary prefs that survive
 * as they are: a "Reduce quality" the user switched back off by hand after
 * choosing Eco STAYS off, which is what "the user can re-dial everything
 * afterwards" means. Only an explicit new choice rewrites them.
 */
final class PerfProfile {

    static final String ECO = "eco";
    static final String BALANCED = "balanced";
    static final String PERFORMANCE = "performance";
    static final String GAMING = "gaming";

    /** The four profiles, in the order the Settings window offers them. */
    static final String[] ALL = {ECO, BALANCED, PERFORMANCE, GAMING};

    private PerfProfile() {
    }

    /** The stored profile, or the default when nothing valid is stored. */
    static String stored(android.content.Context ctx) {
        String v = DexPrefs.getString(ctx, DexPrefs.KEY_PERF_PROFILE,
                DexPrefs.DEF_PERF_PROFILE);
        for (String p : ALL) {
            if (p.equals(v)) return v;
        }
        return DexPrefs.DEF_PERF_PROFILE;
    }

    /** Keep a profile. The write broadcasts, and the launcher applies it. */
    static void store(android.content.Context ctx, String profile) {
        DexPrefs.put(ctx, DexPrefs.KEY_PERF_PROFILE, known(profile) ? profile
                : DexPrefs.DEF_PERF_PROFILE);
    }

    private static boolean known(String profile) {
        for (String p : ALL) {
            if (p.equals(profile)) return true;
        }
        return false;
    }

    /** Settings-window name for a profile. */
    static int nameRes(String profile) {
        switch (profile) {
            case ECO: return R.string.st_perf_profile_eco;
            case PERFORMANCE: return R.string.st_perf_profile_performance;
            case GAMING: return R.string.st_perf_profile_gaming;
            default: return R.string.st_perf_profile_balanced;
        }
    }

    /** Settings-window one-liner for a profile. */
    static int subRes(String profile) {
        switch (profile) {
            case ECO: return R.string.st_perf_profile_eco_sub;
            case PERFORMANCE: return R.string.st_perf_profile_performance_sub;
            case GAMING: return R.string.st_perf_profile_gaming_sub;
            default: return R.string.st_perf_profile_balanced_sub;
        }
    }

    /**
     * Re-ask the stored profile's panel rate — the half that is window state
     * and does not survive a fresh session. This is the whole of what a fresh
     * session re-applies: the dial prefs already survived, and re-writing them
     * here would silently undo whatever the user re-dialled by hand since the
     * last choice.
     */
    static void applyPanelMode(LauncherActivity act) {
        applyPanelMode(act, stored(act));
    }

    /**
     * Apply one profile as an explicit choice — the Settings finish switches
     * through {@link #choose}, and the broadcast of a changed
     * {@link DexPrefs#KEY_PERF_PROFILE} lands here: the finish switches write
     * the dials they cover through {@link DexPrefs#put} — whose broadcasts
     * rebuild the shell against the new values — and the panel mode directly.
     */
    static void apply(LauncherActivity act, String profile) {
        if (!known(profile)) profile = DexPrefs.DEF_PERF_PROFILE;
        // Eco drives the existing Reduce-quality switch: DexTheme drops blur,
        // transparency and grain, and the PC halves (animation scales, bitrate
        // cap) answer through the request queue exactly as the toggle does —
        // so the switch's own request goes out here too, and only when the
        // switch actually moves (reapplyPerfMode() has already asked "on" for
        // a fresh session; a re-ask per apply would be a duplicate).
        // The other three all leave Reduce quality off; Gaming additionally
        // stills the blur itself.
        boolean perf = ECO.equals(profile);
        if (perf != DexPrefs.getBool(act, DexPrefs.KEY_PERF, DexPrefs.DEF_PERF)) {
            DexPrefs.put(act, DexPrefs.KEY_PERF, perf);
            RequestProvider.enqueue("perf", perf ? "on" : "off");
        }
        if (GAMING.equals(profile)
                && DexPrefs.getInt(act, DexPrefs.KEY_BLUR, DexPrefs.DEF_BLUR) != 0) {
            DexPrefs.put(act, DexPrefs.KEY_BLUR, 0);
        }
        applyPanelMode(act, profile);
    }

    /**
     * Keep a choice and apply it, even when the stored value did not change:
     * {@link DexPrefs#put} is a no-op for a value already stored (no
     * broadcast, so no receiver apply), and re-picking the profile already
     * selected is still a request to put its dials back — the user may have
     * re-dialled any of them by hand in between.
     */
    static void choose(android.content.Context ctx, String profile) {
        profile = known(profile) ? profile : DexPrefs.DEF_PERF_PROFILE;
        DexPrefs.put(ctx, DexPrefs.KEY_PERF_PROFILE, profile);
        LauncherActivity act = LauncherActivity.liveLauncher();
        if (act != null && !act.isFinishing() && !act.isDestroyed()) {
            apply(act, profile);
        }
    }

    /**
     * The panel-rate half of a profile, on the display the desktop is on.
     *
     * Eco asks for the SLOWEST mode of the panel's current resolution;
     * Performance and Gaming ask for the FASTEST. Balanced touches nothing —
     * the phone keeps whatever rate it was on. Only modes of the resolution
     * the panel is running now are considered: switching resolution to reach
     * a rate is not what a profile is for.
     */
    static void applyPanelMode(LauncherActivity act, String profile) {
        if (BALANCED.equals(profile)) return;
        try {
            Display display = act.getWindowManager().getDefaultDisplay();
            if (display == null) return;
            Display.Mode current = display.getMode();
            Display.Mode[] modes = display.getSupportedModes();
            if (modes == null || modes.length == 0) return;
            Display.Mode target = null;
            for (Display.Mode mode : modes) {
                if (mode.getPhysicalWidth() != current.getPhysicalWidth()
                        || mode.getPhysicalHeight() != current.getPhysicalHeight()) continue;
                if (target == null
                        || (ECO.equals(profile)
                            ? mode.getRefreshRate() < target.getRefreshRate()
                            : mode.getRefreshRate() > target.getRefreshRate())) {
                    target = mode;
                }
            }
            if (target == null) return;
            WindowManager.LayoutParams lp = act.getWindow().getAttributes();
            if (lp.preferredDisplayModeId == target.getModeId()) return;
            lp.preferredDisplayModeId = target.getModeId();
            act.getWindow().setAttributes(lp);
        } catch (Throwable t) {
            // A panel that refuses the request keeps its own rate; nothing
            // here is allowed to take the shell down over a preference.
            DexLog.warn("perf", "panel rate request refused", t);
        }
    }
}
