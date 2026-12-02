package com.ccrstech.openandroiddex.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * The desktop's control-layout editor: the window that edits one game's
 * control profile in the shared glass-nebula.game-controls format — the same
 * file the Windows mapper reads, the same Input names the Windows engine's
 * {@code Input::named} understands ({@code KeyW}, {@code Space},
 * {@code MouseLeft}, …), places counted the same way ({@code At::point}: an
 * anchor plus an offset in units of the shorter side). A profile laid out
 * here follows the screen's size, so it can be exported to the mapper and
 * back without re-typing anything.
 *
 * <p>What this window does and does not do, honestly:
 *
 * <ul>
 * <li>It edits, imports and exports profiles — coordinate and joystick and
 * camera-zone layout over a preview of the shape the game is played in
 * (wide / tall), keys, chords, sensitivity, dead zones, the emergency-off
 * (panic) combination.</li>
 * <li>It does NOT apply a profile to another app by itself. Touch into
 * another app's window needs the accessibility service's
 * {@code dispatchGesture} — the only way an app on this phone can put a
 * touch into another app's window. When that service is off, applying is
 * honestly disabled below with a note; the profiles stay editable and
 * portable either way.</li>
 * <li>Whether profile input actually works in a given game is a question
 * only a phone answers. The window says so, every time it is open.</li>
 * </ul>
 *
 * <p>Built like the other desktop windows (WebActivity, DockerActivity): its
 * own task, styled against {@link DexTheme} so the Glass Nebula palette is
 * one switch, inflated from {@code game_profile_editor.xml} for structure and
 * painted in code. Registered in the manifest by the gaming package's wiring.
 */
public class GameProfileEditorActivity extends Activity {

    /** The game whose profile this window edits; "" edits a nameless one. */
    static final String EXTRA_GAME = "game";

    private static final float WIDE_RATIO = 16f / 9f;
    private static final float TALL_RATIO = 9f / 19.5f;

    /** Where a tap landed in the preview, in its pixels. */
    interface TapListener {
        void onPreviewTap(float x, float y);
    }

    private DexTheme theme;
    private GameProfile profile;
    private GameProfile.Shape shape = GameProfile.Shape.WIDE;
    /** True while a TextWatcher is putting programmatic text into a field. */
    private boolean quiet;

    private EditText nameField;
    private EditText gameField;
    private PreviewView preview;
    private LinearLayout controlsList;
    private EditText panicKeysField;
    private Switch panicRelease;
    private TextView a11yNote;
    private Button shapeWide;
    private Button shapeTall;

    /** The preview's pixel size, once it has been laid out — the profile's reference. */
    private int previewW, previewH;

    // ── the window ──

    /** The desktop carries its own language — see {@link DexLocale}. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(DexLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Our own package has no taskbar icon, so this window's only presence
        // there is the tile OwnWindows drives — and the bar CaptionService
        // draws over this window is what gives it its Back and ✕.
        OwnWindows.opened(this);
        theme = DexTheme.of(this);
        // The WINDOW's own background as well as the content view's: a window
        // whose only opaque surface is a child view shows black for any frame
        // where that child has not drawn yet (WebActivity's note).
        if (getWindow() != null) {
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                    theme.windowBg()));
        }
        String game = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_GAME);
        profile = GameProfileStore.load(this, game == null ? "" : game);
        if (profile == null) {
            profile = freshProfile(game == null ? "" : game);
        }
        shape = GameProfile.Shape.of(
                profile.meta.refW > 0 ? profile.meta.refW : 1280,
                profile.meta.refH > 0 ? profile.meta.refH : 720);

        setContentView(R.layout.game_profile_editor);
        paint();
        wire();
        rebuild();
        persist();
    }

    @Override
    protected void onResume() {
        super.onResume();
        noteAccessibility();
    }

    /** The name and package fields write the profile here, once — see the fields' watchers. */
    @Override
    protected void onPause() {
        super.onPause();
        persist();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        OwnWindows.closed(this);
    }

    /**
     * Genshin Impact's starting profile, in the shared glass-nebula.game-controls
     * text the Windows mapper ships as its own preset (apps/game/presets.rs,
     * GENSHIN) — the same WASD, camera, attack, sprint, jump, skill, burst,
     * interact, party and map bindings, adapted to the screen as the shapes say.
     */
    private static final String GENSHIN = """
            {
              "format": "glass-nebula.game-controls",
              "v": 1,
              "basedOn": "open-android-dex.game-controls@1",
              "meta": {
                "name": "Genshin Impact",
                "game": "com.miHoYo.GenshinImpact",
                "screen": { "bind": "shape", "reference": { "w": 1600, "h": 900 } }
              },
              "panic": { "keys": ["ControlRight", "Digit5"], "releaseHeld": true },
              "shapes": {
                "wide": {
                  "stick": [
                    { "id": "move", "at": { "from": "bottom-left", "dx": 0.30, "dy": -0.32 }, "size": 0.14,
                      "keys": { "up": "KeyW", "left": "KeyA", "down": "KeyS", "right": "KeyD" } }
                  ],
                  "look": [
                    { "id": "camera", "at": { "from": "right", "dx": -0.40, "dy": -0.12 }, "w": 0.76, "h": 0.60,
                      "by": "always", "key": "MouseRight", "speed": 1.0, "deadzone": 0.05 }
                  ],
                  "button": [
                    { "id": "attack", "at": { "from": "bottom-right", "dx": -0.22, "dy": -0.30 }, "key": "MouseLeft", "press": "hold" },
                    { "id": "sprint", "at": { "from": "bottom-right", "dx": -0.10, "dy": -0.44 }, "key": "ShiftLeft", "press": "hold" },
                    { "id": "jump", "at": { "from": "bottom-right", "dx": -0.34, "dy": -0.18 }, "key": "Space", "press": "hold" },
                    { "id": "skill", "at": { "from": "bottom-right", "dx": -0.36, "dy": -0.38 }, "key": "KeyE", "press": "tap" },
                    { "id": "burst", "at": { "from": "bottom-right", "dx": -0.48, "dy": -0.30 }, "key": "KeyQ", "press": "tap" },
                    { "id": "interact", "at": { "from": "bottom-right", "dx": -0.22, "dy": -0.46 }, "key": "KeyF", "press": "tap" },
                    { "id": "party-1", "at": { "from": "right", "dx": -0.07, "dy": -0.10 }, "key": "Digit1", "press": "tap" },
                    { "id": "party-2", "at": { "from": "right", "dx": -0.07, "dy": -0.20 }, "key": "Digit2", "press": "tap" },
                    { "id": "party-3", "at": { "from": "right", "dx": -0.07, "dy": -0.30 }, "key": "Digit3", "press": "tap" },
                    { "id": "party-4", "at": { "from": "right", "dx": -0.07, "dy": -0.40 }, "key": "Digit4", "press": "tap" },
                    { "id": "map", "at": { "from": "top-left", "dx": 0.08, "dy": 0.08 }, "key": "KeyM", "press": "tap" }
                  ]
                },
                "tall": {
                  "stick": [
                    { "id": "move", "at": { "from": "bottom-left", "dx": 0.25, "dy": -0.30 }, "size": 0.14,
                      "keys": { "up": "KeyW", "left": "KeyA", "down": "KeyS", "right": "KeyD" } }
                  ],
                  "look": [
                    { "id": "camera", "at": { "from": "right", "dx": -0.35, "dy": -0.10 }, "w": 0.70, "h": 0.50,
                      "by": "always", "key": "MouseRight", "speed": 1.0, "deadzone": 0.05 }
                  ],
                  "button": [
                    { "id": "attack", "at": { "from": "bottom-right", "dx": -0.20, "dy": -0.26 }, "key": "MouseLeft", "press": "hold" },
                    { "id": "sprint", "at": { "from": "bottom-right", "dx": -0.10, "dy": -0.40 }, "key": "ShiftLeft", "press": "hold" },
                    { "id": "jump", "at": { "from": "bottom-right", "dx": -0.32, "dy": -0.16 }, "key": "Space", "press": "hold" },
                    { "id": "skill", "at": { "from": "bottom-right", "dx": -0.34, "dy": -0.34 }, "key": "KeyE", "press": "tap" },
                    { "id": "burst", "at": { "from": "bottom-right", "dx": -0.44, "dy": -0.26 }, "key": "KeyQ", "press": "tap" },
                    { "id": "interact", "at": { "from": "bottom-right", "dx": -0.20, "dy": -0.42 }, "key": "KeyF", "press": "tap" }
                  ]
                }
              }
            }""";

    /** A profile to start from when this game has none yet: Genshin's own preset, else the engine's starter. */
    private GameProfile freshProfile(String game) {
        if ("com.miHoYo.GenshinImpact".equals(game)) {
            try {
                return GameProfile.parse(GENSHIN);
            } catch (GameProfile.RefusedException e) {
                // not expected of a constant we ship; the starter below still gives a sane layout
            }
        }
        GameProfile p = GameProfile.starter(GameProfile.Shape.WIDE, 1280, 720);
        GameProfile tall = GameProfile.starter(GameProfile.Shape.TALL, 720, 1600);
        p.tall.clear();
        p.tall.addAll(tall.tall);
        p.meta.game = game;
        p.meta.name = game.isEmpty() ? getString(R.string.gn_layout_edit) : game;
        return p;
    }

    // ── palette, applied once the views exist ──

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    /**
     * A rounded surface at this radius in dp, through the theme's rounding
     * slider — the way FileTransferActivity composes {@code theme.surface}
     * and {@code theme.radius}.
     */
    private android.graphics.drawable.Drawable surface(int color, float dpRadius) {
        return theme.surface(color, dp(theme.radius(dpRadius)));
    }

    private void paint() {
        ScrollView scroll = findViewById(R.id.gn_scroll);
        scroll.setBackground(theme.surface(theme.windowBg(), 0f));
        LinearLayout column = findViewById(R.id.gn_column);
        int pad = dp(22);
        column.setPadding(pad, dp(20), pad, dp(24));

        TextView heading = findViewById(R.id.gn_layout_heading);
        heading.setText(R.string.gn_layout_title);
        heading.setTextColor(theme.text);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(16f));
        heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                android.graphics.Typeface.NORMAL));

        shapeWide = findViewById(R.id.gn_shape_wide);
        shapeTall = findViewById(R.id.gn_shape_tall);
        button(shapeWide, R.string.gn_layout_wide);
        button(shapeTall, R.string.gn_layout_tall);

        nameField = findViewById(R.id.gn_name);
        field(nameField, R.string.gn_layout_profile_name);
        gameField = findViewById(R.id.gn_game);
        field(gameField, R.string.gn_layout_game);

        FrameLayout frame = findViewById(R.id.gn_preview_frame);
        frame.setPadding(0, dp(10), 0, dp(10));

        button(findViewById(R.id.gn_add_stick), R.string.gn_layout_add_stick);
        button(findViewById(R.id.gn_add_look), R.string.gn_layout_add_look);
        button(findViewById(R.id.gn_add_button), R.string.gn_layout_add_button);
        button(findViewById(R.id.gn_import), R.string.gn_layout_import);
        button(findViewById(R.id.gn_export), R.string.gn_layout_export);
        button(findViewById(R.id.gn_reset), R.string.gn_layout_reset);

        TextView panicHead = findViewById(R.id.gn_panic_heading);
        panicHead.setText(R.string.gn_panic_title);
        panicHead.setTextColor(theme.text);
        panicHead.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f));
        TextView panicSub = findViewById(R.id.gn_panic_sub);
        panicSub.setText(R.string.gn_panic_sub);
        panicSub.setTextColor(theme.textDim);
        panicSub.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(11.5f));

        TextView panicKeysLabel = findViewById(R.id.gn_panic_keys_label);
        panicKeysLabel.setText(R.string.gn_panic_keys);
        panicKeysLabel.setTextColor(theme.textDim);
        panicKeysLabel.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(11.5f));
        panicKeysField = findViewById(R.id.gn_panic_keys);
        field(panicKeysField, R.string.gn_panic_keys_sub);

        panicRelease = findViewById(R.id.gn_panic_release);
        panicRelease.setText(R.string.gn_panic_release_held);
        panicRelease.setTextColor(theme.text);
        panicRelease.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f));
        TextView panicReleaseSub = findViewById(R.id.gn_panic_release_sub);
        panicReleaseSub.setText(R.string.gn_panic_release_held_sub);
        panicReleaseSub.setTextColor(theme.textFaint);
        panicReleaseSub.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(11f));

        a11yNote = findViewById(R.id.gn_a11y_note);
        a11yNote.setTextColor(theme.textDim);
        a11yNote.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(11.5f));
        TextView deviceNote = findViewById(R.id.gn_device_note);
        deviceNote.setText(R.string.gn_status_device_test_required);
        deviceNote.setTextColor(theme.textFaint);
        deviceNote.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(11f));
        TextView deviceNoteSub = findViewById(R.id.gn_device_note_sub);
        deviceNoteSub.setText(R.string.gn_status_device_test_sub);
        deviceNoteSub.setTextColor(theme.textFaint);
        deviceNoteSub.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(11f));

        controlsList = findViewById(R.id.gn_controls);
        preview = findViewById(R.id.gn_preview);
        preview.activity = this;
    }

    /** A button: the shell's card as its background, the accent as its ink. */
    private void button(Button b, int label) {
        b.setText(label);
        b.setTextColor(theme.accent);
        b.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f));
        b.setAllCaps(false);
        b.setBackground(surface(theme.card(), 10));
        b.setPadding(dp(10), dp(8), dp(10), dp(8));
    }

    /** A one-line field: the shell's field colour, the theme's ink. */
    private void field(EditText f, int hint) {
        f.setHint(hint);
        f.setTextColor(theme.text);
        f.setHintTextColor(theme.textFaint);
        f.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f));
        f.setBackground(surface(theme.field, 8));
        f.setPadding(dp(10), dp(8), dp(10), dp(8));
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }

    // ── the editor's wiring ──

    private void wire() {
        shapeWide.setOnClickListener(v -> setShape(GameProfile.Shape.WIDE));
        shapeTall.setOnClickListener(v -> setShape(GameProfile.Shape.TALL));

        nameField.addTextChangedListener(new DexTextWatcher() {
            @Override
            public void onTextChanged(CharSequence s) {
                if (quiet) return;
                // Written with the window's persist() in onPause, not here:
                // the profile's file is named after the game's package, and
                // persisting per keystroke would leave a file behind every
                // intermediate name.
                profile.meta.name = s.toString();
            }
        });
        gameField.addTextChangedListener(new DexTextWatcher() {
            @Override
            public void onTextChanged(CharSequence s) {
                if (quiet) return;
                profile.meta.game = s.toString().trim();
            }
        });
        panicKeysField.addTextChangedListener(new DexTextWatcher() {
            @Override
            public void onTextChanged(CharSequence s) {
                if (quiet) return;
                // Only keys the engine's panic keeps — keys alone, nothing it
                // holds for itself, at most PANIC_MAX (layout.rs, panic_from);
                // the same file must fire there.
                profile.panic.keys.clear();
                for (String k : s.toString().split("[,\\s]+")) {
                    if (!GameProfile.panicKey(k)) continue;
                    if (profile.panic.keys.size() >= GameProfile.PANIC_MAX) break;
                    if (!profile.panic.keys.contains(k)) profile.panic.keys.add(k);
                }
                persist();
            }
        });
        panicRelease.setOnCheckedChangeListener((v, on) -> {
            if (quiet) return;
            profile.panic.releaseHeld = on;
            persist();
        });

        findViewById(R.id.gn_add_stick).setOnClickListener(v -> add(new GameProfile.Stick()));
        findViewById(R.id.gn_add_look).setOnClickListener(v -> add(new GameProfile.Look()));
        findViewById(R.id.gn_add_button).setOnClickListener(v -> add(new GameProfile.Button()));
        findViewById(R.id.gn_reset).setOnClickListener(v -> reset());
        findViewById(R.id.gn_import).setOnClickListener(v -> importProfile());
        findViewById(R.id.gn_export).setOnClickListener(v -> exportProfile());

        preview.tapListener = (x, y) -> {
            GameProfile.Button b = new GameProfile.Button();
            GameProfile.At at = GameProfile.At.nearest(x, y, previewW, previewH);
            b.at.from = at.from;
            b.at.dx = at.dx;
            b.at.dy = at.dy;
            add(b);
        };
    }

    private void setShape(GameProfile.Shape s) {
        shape = s;
        rebuild();
    }

    /** A control with nothing bound, its place the preview's centre — the editor fills the rest. */
    private void add(GameProfile.Control c) {
        List<GameProfile.Control> list = profile.controls(shape);
        if (list.size() >= GameProfile.MAX_CONTROLS) return;
        c.id = profile.nextId(c.kind());
        if (c.at.from == null) c.at.from = GameProfile.Anchor.CENTER;
        list.add(c);
        rebuild();
        persist();
        if (c instanceof GameProfile.Stick) {
            editStick((GameProfile.Stick) c);
        } else if (c instanceof GameProfile.Look) {
            editLook((GameProfile.Look) c);
        } else {
            editButton((GameProfile.Button) c);
        }
    }

    private void reset() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.gn_layout_reset)
                .setMessage(R.string.gn_layout_reset_confirm)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    profile.controls(shape).clear();
                    rebuild();
                    persist();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    // ── the list of controls for this shape ──

    /** The whole window below the preview, rebuilt whenever a control changes. */
    private void rebuild() {
        quiet = true;
        nameField.setText(profile.meta.name);
        gameField.setText(profile.meta.game);
        panicKeysField.setText(TextUtils.join(", ", profile.panic.keys));
        panicRelease.setChecked(profile.panic.releaseHeld);
        quiet = false;

        shapeWide.setTextColor(shape == GameProfile.Shape.WIDE ? theme.accent : theme.textDim);
        shapeTall.setTextColor(shape == GameProfile.Shape.TALL ? theme.accent : theme.textDim);

        controlsList.removeAllViews();
        List<GameProfile.Control> list = profile.controls(shape);
        for (GameProfile.Control c : list) {
            controlsList.addView(row(c));
        }
        preview.setProfile(profile, shape);
    }

    /** One control's row: its kind, its id, what it is bound to, and a Remove button. */
    private View row(GameProfile.Control c) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));

        TextView label = new TextView(this);
        label.setText(summary(c));
        label.setTextColor(theme.text);
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12f));
        label.setBackground(surface(theme.card(), 8));
        label.setPadding(dp(10), dp(8), dp(10), dp(8));
        row.addView(label, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button remove = new Button(this);
        remove.setText(R.string.gn_layout_delete);
        remove.setTextColor(theme.danger);
        remove.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12f));
        remove.setAllCaps(false);
        remove.setBackground(surface(theme.card(), 8));
        remove.setPadding(dp(10), dp(8), dp(10), dp(8));
        remove.setOnClickListener(v -> {
            profile.controls(shape).remove(c);
            rebuild();
            persist();
        });
        row.addView(remove, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        label.setOnClickListener(v -> {
            if (c instanceof GameProfile.Stick) editStick((GameProfile.Stick) c);
            else if (c instanceof GameProfile.Look) editLook((GameProfile.Look) c);
            else editButton((GameProfile.Button) c);
        });
        return row;
    }

    /** What a row says: the file's kind word, the id, and the bindings. */
    private String summary(GameProfile.Control c) {
        StringBuilder s = new StringBuilder(c.kind()).append(" · ").append(c.id).append(" · ");
        if (c instanceof GameProfile.Stick) {
            GameProfile.Stick st = (GameProfile.Stick) c;
            s.append(join(st.up, st.left, st.down, st.right));
        } else if (c instanceof GameProfile.Look) {
            GameProfile.Look l = (GameProfile.Look) c;
            s.append(l.always ? "always" : "hold");
            if (l.key != null) s.append(" · ").append(l.key);
        } else {
            GameProfile.Button b = (GameProfile.Button) c;
            s.append(b.key == null ? getString(R.string.gn_layout_key_none) : b.key);
            if (!b.chord.isEmpty()) s.append(" + ").append(TextUtils.join("+", b.chord));
        }
        return s.toString();
    }

    private String join(String... keys) {
        List<String> out = new ArrayList<>();
        for (String k : keys) out.add(k == null ? getString(R.string.gn_layout_key_none) : k);
        return TextUtils.join("/", out);
    }

    // ── the per-control editor, a glass sheet like the tray's flyouts ──

    private PopupWindow popup;

    private void closePopup() {
        if (popup != null && popup.isShowing()) popup.dismiss();
        popup = null;
    }

    private void showSheet(View form) {
        closePopup();
        ScrollView scroller = new ScrollView(this);
        scroller.addView(form);
        popup = new PopupWindow(scroller,
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        popup.setBackgroundDrawable(surface(theme.card(), 14));
        popup.setOutsideTouchable(true);
        popup.setFocusable(true);
        popup.setElevation(dp(12));
        popup.showAtLocation(getWindow().getDecorView(), Gravity.CENTER, 0, 0);
        // The same blur-behind every tray flyout gets, applied after the fact
        // because a PopupWindow only owns real window params once it is up
        // (LauncherActivity, showTrayPopup).
        Glass.apply(this, popup, getResources().getDisplayMetrics().densityDpi);
    }

    /** The rows every control's sheet carries: its place, then whatever its kind adds. */
    private LinearLayout baseForm(GameProfile.Control c) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(14);
        form.setPadding(pad, pad, pad, pad);

        form.addView(labelledRaw("at", anchorRow(c)));
        form.addView(labelledRaw("dx", numericField(c.at.dx, v -> c.at.dx = v)));
        form.addView(labelledRaw("dy", numericField(c.at.dy, v -> c.at.dy = v)));
        return form;
    }

    private void editStick(final GameProfile.Stick c) {
        LinearLayout form = baseForm(c);
        form.addView(labelled(R.string.gn_layout_size, numericField(c.size, v -> c.size = v)));
        form.addView(labelled(R.string.gn_layout_deadzone, numericField(c.deadzone, v -> c.deadzone = v)));
        form.addView(labelledRaw("up", keySpinner(c.up, v -> c.up = v, true)));
        form.addView(labelledRaw("left", keySpinner(c.left, v -> c.left = v, true)));
        form.addView(labelledRaw("down", keySpinner(c.down, v -> c.down = v, true)));
        form.addView(labelledRaw("right", keySpinner(c.right, v -> c.right = v, true)));
        form.addView(saveRow(() -> {
            rebuild();
            persist();
        }));
        showSheet(form);
    }

    private void editLook(final GameProfile.Look c) {
        LinearLayout form = baseForm(c);
        form.addView(labelled(R.string.gn_layout_size, sizeRow(c)));
        form.addView(labelledRaw("by", enumSpinner(new String[]{"hold", "always"},
                c.always ? 1 : 0, i -> c.always = i == 1)));
        form.addView(labelled(R.string.gn_layout_key, keySpinner(c.key, v -> c.key = v, true)));
        form.addView(labelled(R.string.gn_layout_sensitivity, numericField(c.speed, v -> c.speed = v)));
        form.addView(labelled(R.string.gn_layout_deadzone, numericField(c.deadzone, v -> c.deadzone = v)));
        form.addView(saveRow(() -> {
            rebuild();
            persist();
        }));
        showSheet(form);
    }

    private void editButton(final GameProfile.Button c) {
        LinearLayout form = baseForm(c);
        form.addView(labelled(R.string.gn_layout_key, keySpinner(c.key, v -> c.key = v, false)));
        form.addView(labelledRaw("press", enumSpinner(
                new String[]{getString(R.string.gn_layout_hold), getString(R.string.gn_layout_tap)},
                c.tap ? 1 : 0, i -> c.tap = i == 1)));
        form.addView(labelledRaw("holdMs", numericField(c.holdMs, v -> c.holdMs = Math.round(v))));
        form.addView(labelledRaw("chord", chordField(c)));
        form.addView(saveRow(() -> {
            rebuild();
            persist();
        }));
        showSheet(form);
    }

    private View saveRow(Runnable save) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button ok = new Button(this);
        ok.setText(android.R.string.ok);
        ok.setTextColor(theme.accent);
        ok.setAllCaps(false);
        ok.setBackground(surface(theme.accentSoft, 8));
        ok.setOnClickListener(v -> {
            save.run();
            closePopup();
        });
        row.addView(ok, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View sizeRow(GameProfile.Look c) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(numericField(c.w, v -> c.w = v),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(numericField(c.h, v -> c.h = v),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View anchorRow(GameProfile.Control c) {
        List<String> names = new ArrayList<>();
        for (GameProfile.Anchor a : GameProfile.Anchor.values()) names.add(a.name);
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                names.toArray(new String[0])));
        int sel = 0;
        for (int i = 0; i < names.size(); i++) {
            if (names.get(i).equals(c.at.from.name)) sel = i;
        }
        s.setSelection(sel);
        s.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View v,
                                       int position, long id) {
                c.at.from = GameProfile.Anchor.named(names.get(position));
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        return s;
    }

    /**
     * A key picker: "(none)" plus every Input name the engine may bind.
     * {@code held} narrows it to the names a key is held for — a stick's or a
     * look's directions are not the left button (the game's own finger with
     * the mouse free) and not the wheel (layout.rs, held_input).
     */
    private View keySpinner(String current, java.util.function.Consumer<String> set,
                            boolean held) {
        List<String> options = new ArrayList<>();
        options.add(getString(R.string.gn_layout_key_none));
        for (String n : GameProfile.bindableInputNames()) {
            if (held && !GameProfile.heldInput(n)) continue;
            options.add(n);
        }
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                options.toArray(new String[0])));
        int sel = 0;
        if (current != null) {
            for (int i = 1; i < options.size(); i++) {
                if (options.get(i).equals(current)) sel = i;
            }
        }
        s.setSelection(sel);
        s.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View v,
                                       int position, long id) {
                set.accept(position == 0 ? null : options.get(position));
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        return s;
    }

    private View enumSpinner(String[] options, int selected,
                             java.util.function.Consumer<Integer> set) {
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options));
        s.setSelection(selected);
        s.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View v,
                                       int position, long id) {
                set.accept(position);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        return s;
    }

    /** A number field: the file's clamps apply when the profile is written, not here. */
    private View numericField(float value, java.util.function.Consumer<Float> set) {
        EditText f = new EditText(this);
        f.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        f.setText(String.valueOf(value));
        f.setTextColor(theme.text);
        f.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f));
        f.setBackground(surface(theme.field, 8));
        f.setPadding(dp(8), dp(6), dp(8), dp(6));
        f.addTextChangedListener(new DexTextWatcher() {
            @Override
            public void onTextChanged(CharSequence s) {
                try {
                    set.accept(Float.parseFloat(s.toString()));
                } catch (NumberFormatException ignored) {
                    // half-typed numbers are simply not applied yet
                }
            }
        });
        return f;
    }

    /** A chord: Input names together with the button's key, as a comma list —
     *  the file's rules apply as they are typed: held keys alone, never the
     *  button's own key twice, at most CHORD_MAX (layout.rs, chord_from). */
    private View chordField(GameProfile.Button c) {
        EditText f = new EditText(this);
        f.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        f.setText(TextUtils.join(", ", c.chord));
        f.setTextColor(theme.text);
        f.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f));
        f.setBackground(surface(theme.field, 8));
        f.setPadding(dp(8), dp(6), dp(8), dp(6));
        f.addTextChangedListener(new DexTextWatcher() {
            @Override
            public void onTextChanged(CharSequence s) {
                c.chord.clear();
                for (String k : s.toString().split("[,\\s]+")) {
                    if (k.equals(c.key) || c.chord.contains(k)) continue;
                    if (!GameProfile.heldInput(k)) continue;
                    if (c.chord.size() >= GameProfile.CHORD_MAX) break;
                    c.chord.add(k);
                }
            }
        });
        return f;
    }

    /** A sheet row: a caption in the file's own word (dx, by, up…) and the control for it. */
    private View labelled(int caption, View control) {
        return labelledRaw(getString(caption), control);
    }

    private View labelledRaw(String caption, View control) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(caption);
        t.setTextColor(theme.textDim);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(11f));
        row.addView(t);
        row.addView(control);
        return row;
    }

    // ── import / export, through SAF ──

    private void importProfile() {
        try {
            startActivityForResult(GameProfileStore.importIntent(), GameProfileStore.REQUEST_IMPORT);
        } catch (Exception e) {
            Toast.makeText(this, R.string.gn_layout_import_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void exportProfile() {
        try {
            startActivityForResult(GameProfileStore.exportIntent(profile),
                    GameProfileStore.REQUEST_EXPORT);
        } catch (Exception e) {
            Toast.makeText(this, R.string.gn_layout_export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == GameProfileStore.REQUEST_IMPORT) {
            try {
                GameProfile p = GameProfileStore.read(this, uri);
                if (p != null) {
                    profile = p;
                    shape = GameProfile.Shape.of(
                            p.meta.refW > 0 ? p.meta.refW : 1280,
                            p.meta.refH > 0 ? p.meta.refH : 720);
                    rebuild();
                    persist();
                }
            } catch (GameProfile.RefusedException | java.io.IOException e) {
                Toast.makeText(this, R.string.gn_layout_import_failed, Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == GameProfileStore.REQUEST_EXPORT) {
            try {
                GameProfileStore.write(this, uri, profile);
                Toast.makeText(this, R.string.gn_layout_export_done, Toast.LENGTH_SHORT).show();
            } catch (java.io.IOException e) {
                Toast.makeText(this, R.string.gn_layout_export_failed, Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ── storage and honesty ──

    /** The profile written under this app's own storage; a failure is logged, never thrown. */
    private void persist() {
        try {
            GameProfileStore.store(this, profile);
        } catch (GameProfile.RefusedException | java.io.IOException e) {
            DexLog.step("gameprofile", "could not store the profile: " + e.getMessage());
        }
    }

    /**
     * The honest word about applying: into another app's window there is no
     * touch without the accessibility service, so with it off this window
     * says so instead of leaving an Apply button that would do nothing.
     */
    private void noteAccessibility() {
        boolean service = CaptionService.live() != null;
        a11yNote.setText(service ? "" : getString(R.string.wb_control_needs_service));
        a11yNote.setVisibility(service ? View.GONE : View.VISIBLE);
    }

    // ── the preview ──

    /**
     * The picture the controls are laid out over: the shape's aspect (wide
     * 16:9, tall 9:19.5), each control drawn at its anchor+offset place, a
     * tap dropping a new button there ({@code At::nearest}). Painted from the
     * theme, so the palette is one switch.
     */
    static final class PreviewView extends View {

        GameProfileEditorActivity activity;
        GameProfile profile;
        GameProfile.Shape shape = GameProfile.Shape.WIDE;
        GameProfileEditorActivity.TapListener tapListener;

        PreviewView(Context ctx) {
            super(ctx);
        }

        public PreviewView(Context ctx, android.util.AttributeSet attrs) {
            super(ctx, attrs);
        }

        void setProfile(GameProfile p, GameProfile.Shape s) {
            profile = p;
            shape = s;
            invalidate();
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int w = MeasureSpec.getSize(widthSpec);
            if (w <= 0 || activity == null) {
                setMeasuredDimension(View.getDefaultSize(getSuggestedMinimumWidth(), widthSpec),
                        activity == null ? 200 : activity.dp(120));
                return;
            }
            float ratio = shape == GameProfile.Shape.WIDE ? WIDE_RATIO : 1f / TALL_RATIO;
            int h = Math.max(activity.dp(120), Math.round(w / ratio));
            setMeasuredDimension(w, h);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            super.onSizeChanged(w, h, oldW, oldH);
            if (activity != null && w > 0 && h > 0) {
                activity.previewW = w;
                activity.previewH = h;
                if (activity.profile != null && (activity.profile.meta.refW != w
                        || activity.profile.meta.refH != h)) {
                    activity.profile.meta.refW = w;
                    activity.profile.meta.refH = h;
                    activity.persist();
                }
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            DexTheme t = activity != null ? activity.theme : null;
            if (t == null || profile == null) return;
            int w = getWidth(), h = getHeight();
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setColor(t.panel());
            canvas.drawRect(0, 0, w, h, fill);
            Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(Math.max(1f, activity.dp(1f)));
            line.setColor(t.divider);
            canvas.drawRect(0, 0, w, h, line);

            float s = Math.min(w, h);
            Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
            ink.setColor(t.accent);
            ink.setTextSize(activity.sp(11f));
            for (GameProfile.Control c : profile.controls(shape)) {
                float x = c.at.x(w, h), y = c.at.y(w, h);
                if (c instanceof GameProfile.Stick) {
                    GameProfile.Stick st = (GameProfile.Stick) c;
                    line.setColor(t.accent);
                    canvas.drawCircle(x, y, st.size * s, line);
                    canvas.drawCircle(x, y, activity.dp(3), ink);
                } else if (c instanceof GameProfile.Look) {
                    GameProfile.Look l = (GameProfile.Look) c;
                    line.setColor(t.accentViolet);
                    canvas.drawRect(new RectF(x - l.w * s / 2, y - l.h * s / 2,
                            x + l.w * s / 2, y + l.h * s / 2), line);
                } else {
                    line.setColor(t.accent);
                    canvas.drawCircle(x, y, activity.dp(12), line);
                }
                String label = c.id == null ? "" : c.id;
                canvas.drawText(label, x + activity.dp(14), y + activity.dp(3), ink);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_UP && tapListener != null) {
                tapListener.onPreviewTap(event.getX(), event.getY());
                return true;
            }
            return super.onTouchEvent(event);
        }
    }

    /** The one-line TextWatcher the fields above share. */
    private abstract static class DexTextWatcher implements android.text.TextWatcher {
        abstract void onTextChanged(CharSequence s);

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
            onTextChanged(s);
        }

        @Override
        public void afterTextChanged(android.text.Editable s) {
        }
    }

    // ── how the window is opened ──

    /**
     * Open the editor as a desktop window, centred and freeform — the
     * launcher's own launch path (LauncherActivity.shapeForDesktop), so the
     * window lands on the desktop's display with its bar.
     */
    static void open(LauncherActivity launcher, String game) {
        int w = launcher.dp(760);
        int h = launcher.dp(620);
        Intent intent = new Intent(launcher, GameProfileEditorActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_GAME, game == null ? "" : game);
        ActivityOptions opts = launcher.shapeForDesktop(
                ActivityOptions.makeBasic(), launcher.desktopWindowRect(w, h),
                launcher.displayId());
        try {
            launcher.startActivity(intent, opts.toBundle());
        } catch (Exception e) {
            Toast.makeText(launcher, R.string.gn_layout_edit, Toast.LENGTH_SHORT).show();
        }
    }
}
