package com.ccrstech.openandroiddex.launcher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * One game's control profile, as a file — the shared Glass Nebula format both
 * this editor and the Windows mapper read and write.
 *
 * <p>The format ("glass-nebula.game-controls", v=1) is the same on both
 * platforms, and it keeps the Windows engine's vocabulary so a profile moves
 * between them unchanged:
 *
 * <ul>
 * <li><b>Input names</b> are exactly what the Windows engine's
 * {@code Input::named} accepts (open-android-dex-tauri
 * {@code src/apps/game/engine.rs}): the W3C {@code KeyboardEvent.code} names
 * ({@code KeyW}, {@code Space}, {@code ShiftLeft}, …) plus
 * {@code MouseLeft} … {@code MouseForward} and {@code WheelUp}/{@code
 * WheelDown}. A name that is not one is unbound, not refused, so a file
 * written on a newer build still loads.</li>
 * <li><b>Places</b> are one of nine anchors of the picture plus an offset in
 * units of the picture's <b>shorter side</b> — {@code At::point} in the
 * engine's {@code layout.rs}. A profile follows the screen's size, so the
 * same file serves a phone's tall screen and a monitor's wide one; which set
 * of controls applies is chosen by the picture's shape ({@code wide} when
 * width ≥ height, else {@code tall}).</li>
 * <li><b>Limits</b> are the engine's: a file at most 64 KB, at most 32
 * controls per shape, unknown control kinds skipped on import.</li>
 * <li><b>Panic</b> is the emergency off: a combination of Input names that
 * stops the controls, and {@code releaseHeld} — when true, every input the
 * controls hold down is let go, as the engine's window-blur path does
 * ("everything let go", {@code Session::blur}).</li>
 * </ul>
 *
 * <p>The phone's own screen never enters the numbers: controls live on the
 * display the game is played on, whatever its size — the same reason the
 * Windows file carries fractions of the window rather than pixels.
 *
 * <p>Nothing here touches a device: this class is pure model and JSON, so
 * tests can run against it without a phone.
 */
public final class GameProfile {

    /** What a file says it is. */
    public static final String FORMAT = "glass-nebula.game-controls";
    /** The only version this build reads; a newer one is refused, not guessed at. */
    public static final int VERSION = 1;
    /** The Windows engine's layout format this contract was derived from. */
    public static final String BASED_ON = "open-android-dex.game-controls@1";
    /** A file larger than this is no profile (layout.rs, MAX_BYTES). */
    public static final int MAX_BYTES = 64 * 1024;
    /** Controls in one shape, at most (layout.rs, MAX_CONTROLS). */
    public static final int MAX_CONTROLS = 32;
    /** Offsets beyond this many shorter sides are clamped (layout.rs, MAX_OFFSET). */
    public static final float MAX_OFFSET = 8.0f;

    // ── the engine's ranges, mirrored so an editor cannot write a file the engine would clamp away ──
    /** A stick's radius, in shorter sides (layout.rs, STICK_SIZE). */
    public static final float STICK_MIN = 0.04f, STICK_MAX = 0.5f, STICK_DEFAULT = 0.14f;
    /** A look area's width and height, in shorter sides (layout.rs, LOOK_SIZE). */
    public static final float LOOK_MIN = 0.05f, LOOK_MAX = 8.0f;
    public static final float LOOK_W_DEFAULT = 0.7f, LOOK_H_DEFAULT = 0.8f;
    /** A look's sensitivity (layout.rs, SPEED). */
    public static final float SPEED_MIN = 0.1f, SPEED_MAX = 10.0f, SPEED_DEFAULT = 1.0f;
    /** A dead zone, as the fraction of the travel ignored at the centre. */
    public static final float DEADZONE_MAX = 0.9f;
    /** A button held for longer than this many ms would be a stuck key — clamped. */
    public static final int HOLD_MS_MAX = 60_000;
    /** Keys pressed together with a button's own, at most (layout.rs, CHORD_MAX). */
    public static final int CHORD_MAX = 4;
    /** The panic combination's keys, at most (layout.rs, PANIC_MAX). */
    public static final int PANIC_MAX = 4;

    // ── the Windows engine's input vocabulary (engine.rs MOUSE, keys.rs KEYS) ──

    /** Mouse names the engine understands (engine.rs, MOUSE). */
    private static final String[] MOUSE = {
            "MouseLeft", "MouseRight", "MouseMiddle", "MouseBack", "MouseForward",
            "WheelUp", "WheelDown",
    };

    /** Key names the engine understands — the W3C KeyboardEvent.code ones (keys.rs, KEYS). */
    private static final String[] KEYS = {
            "KeyA", "KeyB", "KeyC", "KeyD", "KeyE", "KeyF", "KeyG", "KeyH", "KeyI", "KeyJ",
            "KeyK", "KeyL", "KeyM", "KeyN", "KeyO", "KeyP", "KeyQ", "KeyR", "KeyS", "KeyT",
            "KeyU", "KeyV", "KeyW", "KeyX", "KeyY", "KeyZ",
            "Digit1", "Digit2", "Digit3", "Digit4", "Digit5", "Digit6", "Digit7", "Digit8",
            "Digit9", "Digit0",
            "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12",
            "Space", "Tab", "Enter", "Backspace", "Escape",
            "Minus", "Equal", "BracketLeft", "BracketRight", "Backslash", "Semicolon",
            "Quote", "Comma", "Period", "Slash", "IntlBackslash", "Backquote",
            "ArrowUp", "ArrowDown", "ArrowLeft", "ArrowRight",
            "ShiftLeft", "ShiftRight", "ControlLeft", "ControlRight", "AltLeft", "AltRight",
            "MetaLeft", "MetaRight", "CapsLock",
            "Insert", "Delete", "Home", "End", "PageUp", "PageDown",
            "Numpad0", "Numpad1", "Numpad2", "Numpad3", "Numpad4", "Numpad5",
            "Numpad6", "Numpad7", "Numpad8", "Numpad9",
            "NumpadDecimal", "NumpadAdd", "NumpadSubtract", "NumpadMultiply",
            "NumpadDivide", "NumpadEnter", "NumpadEqual",
    };

    /**
     * Keys the engine keeps for itself and refuses as a control's key
     * (keys.rs, KEPT): Esc gives the mouse back, the key under Esc takes it,
     * F8 turns the controls on and off, F11 is full screen, and the
     * ⌘ / Windows keys belong to the computer.
     */
    private static final List<String> KEPT = Collections.unmodifiableList(Arrays.asList(
            "Escape", "F8", "F11", "Backquote", "MetaLeft", "MetaRight"));

    /**
     * Whether {@code name} is an Input name the engine understands
     * (engine.rs, {@code Input::named}).
     */
    public static boolean knownInput(String name) {
        if (name == null) return false;
        for (String m : MOUSE) if (m.equals(name)) return true;
        for (String k : KEYS) if (k.equals(name)) return true;
        return false;
    }

    /**
     * Whether the engine would accept it as a control's key at all
     * (engine.rs, {@code Input::bindable}).
     */
    public static boolean bindableInput(String name) {
        return knownInput(name) && !KEPT.contains(name);
    }

    /**
     * Whether a key is held for a while — a stick's or a look's direction:
     * not the left button, which is the game's own finger with the mouse
     * free, and not the wheel, whose notch is let go as it comes
     * (layout.rs, {@code held_input}).
     */
    public static boolean heldInput(String name) {
        return bindableInput(name)
                && !"MouseLeft".equals(name)
                && !"WheelUp".equals(name)
                && !"WheelDown".equals(name);
    }

    /**
     * Whether a panic key is one the engine would keep: a KEY the engine
     * knows and a control may have — not a mouse button or a wheel notch,
     * which the held set never sees (layout.rs, {@code panic_from}: only
     * {@code Input::Key}), and not what the engine keeps (keys.rs, KEPT).
     */
    public static boolean panicKey(String name) {
        return bindableInput(name) && !isMouseName(name);
    }

    /** Whether the name is one of the engine's mouse/wheel names (engine.rs, MOUSE). */
    public static boolean isMouseName(String name) {
        if (name == null) return false;
        for (String m : MOUSE) if (m.equals(name)) return true;
        return false;
    }

    /** Every Input name the engine understands, in file order — a picker's options. */
    public static List<String> knownInputNames() {
        List<String> out = new ArrayList<>(Arrays.asList(KEYS));
        out.addAll(Arrays.asList(MOUSE));
        return out;
    }

    /** Every Input name a control may be bound to — the known ones, minus what the engine keeps. */
    public static List<String> bindableInputNames() {
        List<String> out = knownInputNames();
        out.removeIf(name -> !bindableInput(name));
        return out;
    }

    // ── the shape of the picture the controls were laid out for ──

    /** Wide when the picture's width ≥ its height, else tall (layout.rs, Shape). */
    public enum Shape {
        WIDE("wide"), TALL("tall");

        public final String name;

        Shape(String name) {
            this.name = name;
        }

        public static Shape of(int w, int h) {
            return w >= h ? WIDE : TALL;
        }

        public static Shape named(String s) {
            return TALL.name.equals(s) ? TALL : WIDE;
        }
    }

    /** One of the nine points of the picture a control's place is counted from (layout.rs, Anchor). */
    public enum Anchor {
        TOP_LEFT("top-left"), TOP("top"), TOP_RIGHT("top-right"),
        LEFT("left"), CENTER("center"), RIGHT("right"),
        BOTTOM_LEFT("bottom-left"), BOTTOM("bottom"), BOTTOM_RIGHT("bottom-right");

        public final String name;

        Anchor(String name) {
            this.name = name;
        }

        public static Anchor named(String s) {
            for (Anchor a : values()) if (a.name.equals(s)) return a;
            return CENTER;
        }

        /** The anchor the file names, or null when the name is none of the nine —
         *  a control at an unknown anchor is refused, the engine's way
         *  (layout.rs, {@code Anchor::named(..)?}). */
        public static Anchor namedStrict(String s) {
            for (Anchor a : values()) if (a.name.equals(s)) return a;
            return null;
        }

        /** Where the anchor sits, as fractions of the picture's width and height. */
        public float fx(int w) {
            return this == TOP || this == CENTER || this == BOTTOM ? w / 2f
                    : this == TOP_LEFT || this == LEFT || this == BOTTOM_LEFT ? 0f : w;
        }

        public float fy(int h) {
            return this == LEFT || this == CENTER || this == RIGHT ? h / 2f
                    : this == TOP_LEFT || this == TOP || this == TOP_RIGHT ? 0f : h;
        }
    }

    /** A control's place: an anchor and an offset in units of the shorter side (layout.rs, At). */
    public static final class At {
        public Anchor from = Anchor.CENTER;
        public float dx, dy;

        public At() {
        }

        public At(Anchor from, float dx, float dy) {
            this.from = from;
            this.dx = dx;
            this.dy = dy;
        }

        /** The point in a picture w × h, clamped inside it (layout.rs, {@code At::point}). */
        public float x(int w, int h) {
            return Math.max(0f, Math.min(w, from.fx(w) + dx * Math.min(w, h)));
        }

        public float y(int w, int h) {
            return Math.max(0f, Math.min(h, from.fy(h) + dy * Math.min(w, h)));
        }

        /** The place of a point in a picture w × h, counted from the anchor nearest it
         *  (layout.rs, {@code At::nearest}) — what the editor does as a control is dropped. */
        public static At nearest(float x, float y, int w, int h) {
            Anchor best = Anchor.CENTER;
            float bestD = Float.MAX_VALUE;
            for (Anchor a : Anchor.values()) {
                float d = (x - a.fx(w)) * (x - a.fx(w)) + (y - a.fy(h)) * (y - a.fy(h));
                if (d < bestD) {
                    bestD = d;
                    best = a;
                }
            }
            float s = Math.max(1f, Math.min(w, h));
            return new At(best, (x - best.fx(w)) / s, (y - best.fy(h)) / s);
        }
    }

    // ── controls ──

    /** Everything a shape may hold (layout.rs, Control: stick, look, button). */
    public static abstract class Control {
        public String id = "";
        public final At at = new At();

        /** The file's "type" word for this control. */
        public abstract String kind();

        /** A deep copy, for the editor's undo-free edit dialogs. */
        public abstract Control copy();
    }

    /** Four keys moving one finger about a centre; {@code size} is its radius, in shorter sides. */
    public static final class Stick extends Control {
        public float size = STICK_DEFAULT;
        public float deadzone = 0f;
        public String up, left, down, right;

        @Override
        public String kind() {
            return "stick";
        }

        @Override
        public Control copy() {
            Stick s = new Stick();
            s.id = id;
            s.at.from = at.from;
            s.at.dx = at.dx;
            s.at.dy = at.dy;
            s.size = size;
            s.deadzone = deadzone;
            s.up = up;
            s.left = left;
            s.down = down;
            s.right = right;
            return s;
        }
    }

    /**
     * An area the pointer drags a finger across; {@code w} and {@code h} in
     * shorter sides, {@code at} its centre. {@code always} is the "mouse
     * always captured" sort — on the phone, where a mouse is not assumed,
     * the hold sort is what a profile normally carries.
     */
    public static final class Look extends Control {
        public float w = LOOK_W_DEFAULT;
        public float h = LOOK_H_DEFAULT;
        /** true: the mouse is always captured; false: only while {@code key} is held. */
        public boolean always;
        public String key;
        public float speed = SPEED_DEFAULT;
        public float deadzone = 0f;

        @Override
        public String kind() {
            return "look";
        }

        @Override
        public Control copy() {
            Look l = new Look();
            l.id = id;
            l.at.from = at.from;
            l.at.dx = at.dx;
            l.at.dy = at.dy;
            l.w = w;
            l.h = h;
            l.always = always;
            l.key = key;
            l.speed = speed;
            l.deadzone = deadzone;
            return l;
        }
    }

    /** One spot. {@code holdMs} is the minimum hold when it presses as hold; 0 = while held. */
    public static final class Button extends Control {
        public String key;
        /** true: one quick tap for each press; false: held for as long as the key is. */
        public boolean tap;
        public int holdMs = 0;
        /** Input names pressed together with {@code key}. */
        public List<String> chord = new ArrayList<>();

        @Override
        public String kind() {
            return "button";
        }

        @Override
        public Control copy() {
            Button b = new Button();
            b.id = id;
            b.at.from = at.from;
            b.at.dx = at.dx;
            b.at.dy = at.dy;
            b.key = key;
            b.tap = tap;
            b.holdMs = holdMs;
            b.chord = new ArrayList<>(chord);
            return b;
        }
    }

    /** The emergency off. */
    public static final class Panic {
        /** Input names, pressed together, that stop the controls. */
        public List<String> keys = new ArrayList<>();
        /** When the combination fires, also let go of every input the controls hold down. */
        public boolean releaseHeld = true;
    }

    /** Who the profile is for. */
    public static final class Meta {
        /** The name shown in the editor and the mapper. */
        public String name = "";
        /** The game's package id (com.miHoYo.GenshinImpact), or "" for "any game". */
        public String game = "";
        /** The editor's reference snapshot: controls were laid out against this size. */
        public int refW = 0, refH = 0;
    }

    public final Meta meta = new Meta();
    public final Panic panic = new Panic();
    /** The controls for each shape; a shape may hold none. */
    public final List<Control> wide = new ArrayList<>();
    public final List<Control> tall = new ArrayList<>();

    /** The controls for a shape, never null. */
    public List<Control> controls(Shape shape) {
        return shape == Shape.WIDE ? wide : tall;
    }

    /** A fresh, unique control id: "stick-2", "look-1", "button-3". */
    public String nextId(String kind) {
        int n = 1;
        outer:
        while (true) {
            String candidate = kind + "-" + n;
            for (Shape s : Shape.values()) {
                for (Control c : controls(s)) if (candidate.equals(c.id)) {
                    n++;
                    continue outer;
                }
            }
            return candidate;
        }
    }

    // ── the file ──

    /** Why a file is not a profile (layout.rs, Refused). */
    public enum Refused {
        NOT_CONTROLS, NEWER
    }

    /** A file refused, carrying why. */
    public static final class RefusedException extends Exception {
        public final Refused reason;

        public RefusedException(Refused reason) {
            super(reason.name());
            this.reason = reason;
        }
    }

    /**
     * A file's text, read as a profile: refused if it is not one, or is of a
     * newer format; within it an unknown control is skipped, an unknown or
     * kept-back key is unbound, and numbers are clamped — the engine's own
     * rules (layout.rs, {@code Layout::parse}), so nothing a profile says can
     * put a control somewhere the engine would not place it.
     */
    public static GameProfile parse(String text) throws RefusedException {
        if (text == null || text.length() > MAX_BYTES) throw new RefusedException(Refused.NOT_CONTROLS);
        JSONObject o;
        try {
            o = new JSONObject(text);
        } catch (Exception e) {
            throw new RefusedException(Refused.NOT_CONTROLS);
        }
        if (!FORMAT.equals(o.optString("format", null))) throw new RefusedException(Refused.NOT_CONTROLS);
        int v = o.optInt("v", -1);
        if (v == VERSION) {
            // this build's format
        } else if (v > VERSION) {
            throw new RefusedException(Refused.NEWER);
        } else {
            throw new RefusedException(Refused.NOT_CONTROLS);
        }
        GameProfile p = new GameProfile();
        JSONObject meta = o.optJSONObject("meta");
        if (meta != null) {
            p.meta.name = meta.optString("name", "");
            p.meta.game = meta.optString("game", "");
            JSONObject ref = meta.optJSONObject("screen") == null
                    ? null : meta.optJSONObject("screen").optJSONObject("reference");
            if (ref != null) {
                p.meta.refW = ref.optInt("w", 0);
                p.meta.refH = ref.optInt("h", 0);
            }
        }
        JSONObject panic = o.optJSONObject("panic");
        if (panic != null) {
            JSONArray keys = panic.optJSONArray("keys");
            if (keys != null) {
                // Only keys a control may have, at most PANIC_MAX — the
                // engine's own rule (layout.rs, panic_from), so a panic the
                // editor builds here still fires there.
                for (int i = 0; i < keys.length() && p.panic.keys.size() < PANIC_MAX; i++) {
                    String k = keys.optString(i, null);
                    if (panicKey(k)) p.panic.keys.add(k);
                }
            }
            p.panic.releaseHeld = panic.optBoolean("releaseHeld", true);
        }
        JSONObject shapes = o.optJSONObject("shapes");
        if (shapes != null) {
            p.wide.addAll(controlsFrom(shapes, Shape.WIDE.name));
            p.tall.addAll(controlsFrom(shapes, Shape.TALL.name));
        }
        return p;
    }

    /** One shape's controls, from a "shapes" object; unknown controls are skipped. */
    private static List<Control> controlsFrom(JSONObject shapes, String shape) {
        List<Control> out = new ArrayList<>();
        JSONObject s = shapes.optJSONObject(shape);
        if (s == null) return out;
        for (String kind : new String[]{"stick", "look", "button"}) {
            JSONArray list = s.optJSONArray(kind);
            if (list == null) continue;
            for (int i = 0; i < list.length(); i++) {
                if (out.size() >= MAX_CONTROLS) break;
                Control c = controlFrom(list.optJSONObject(i), kind);
                if (c != null) out.add(c);
            }
        }
        unbindMouseTakers(out);
        return out;
    }

    /**
     * A key that takes the mouse for an "all the time" look is that look's
     * alone: on any other control the engine would never feel it, so there
     * it is unbound — the engine's own rule (layout.rs,
     * {@code unbind_mouse_takers}, engine.rs {@code mouse_keys}; a look with
     * no key takes the key under Esc, keys.rs UNDER_ESCAPE).
     */
    private static void unbindMouseTakers(List<Control> list) {
        List<String> takers = new ArrayList<>();
        for (Control c : list) {
            if (c instanceof Look && ((Look) c).always) {
                String k = ((Look) c).key == null ? "Backquote" : ((Look) c).key;
                if (!takers.contains(k)) takers.add(k);
            }
        }
        if (takers.isEmpty()) return;
        for (Control c : list) {
            if (c instanceof Stick) {
                Stick s = (Stick) c;
                s.up = dropTaker(s.up, takers);
                s.left = dropTaker(s.left, takers);
                s.down = dropTaker(s.down, takers);
                s.right = dropTaker(s.right, takers);
            } else if (c instanceof Button) {
                Button b = (Button) c;
                b.key = dropTaker(b.key, takers);
                b.chord.removeIf(takers::contains);
            } else if (c instanceof Look && !((Look) c).always) {
                ((Look) c).key = dropTaker(((Look) c).key, takers);
            }
        }
    }

    private static String dropTaker(String key, List<String> takers) {
        return takers.contains(key) ? null : key;
    }

    /** A finite number clamped to lo..=hi; def when it is missing or not finite. */
    private static float num(JSONObject o, String k, float lo, float hi, float def) {
        if (!o.has(k)) return def;
        double n = o.optDouble(k, Double.NaN);
        if (Double.isNaN(n) || Double.isInfinite(n)) return def;
        return (float) Math.max(lo, Math.min(hi, n));
    }

    /**
     * A finite number clamped to lo..=hi; null when it is missing or not
     * finite — a place without one is refused whole (layout.rs, {@code num}:
     * {@code None} fails {@code control_from}).
     */
    private static Float numRequired(JSONObject o, String k, float lo, float hi) {
        if (!o.has(k)) return null;
        double n = o.optDouble(k, Double.NaN);
        if (Double.isNaN(n) || Double.isInfinite(n)) return null;
        return (float) Math.max(lo, Math.min(hi, n));
    }

    /** An Input name that is a known one a control may have; null (unbound) otherwise. */
    private static String input(JSONObject o, String k) {
        String s = o.optString(k, null);
        return bindableInput(s) ? s : null;
    }

    /** … and one a key is held for (a stick's or a look's): not the left button, not the wheel. */
    private static String heldInput(JSONObject o, String k) {
        String s = o.optString(k, null);
        return heldInputName(s) ? s : null;
    }

    private static boolean heldInputName(String s) {
        return bindableInput(s) && !"MouseLeft".equals(s)
                && !"WheelUp".equals(s) && !"WheelDown".equals(s);
    }

    private static Control controlFrom(JSONObject o, String kind) {
        if (o == null) return null;
        // The contract files each control into its typed array (stick[] /
        // look[] / button[]), but a "type" word is honoured when present, so
        // an entry that is not what its array says is skipped, the engine's
        // way (layout.rs: unknown controls are skipped, never guessed at).
        String typed = o.optString("type", null);
        if (typed != null && !typed.equals(kind)) return null;
        JSONObject at = o.optJSONObject("at");
        // A place the file cannot say — no anchor of the nine, no dx, no dy,
        // a non-finite one — refuses the control, the engine's way
        // (layout.rs, control_from: Anchor::named(..)? and num(..)?).
        if (at == null) return null;
        Anchor from = Anchor.namedStrict(at.optString("from", null));
        Float dx = numRequired(at, "dx", -MAX_OFFSET, MAX_OFFSET);
        Float dy = numRequired(at, "dy", -MAX_OFFSET, MAX_OFFSET);
        if (from == null || dx == null || dy == null) return null;
        Control c;
        switch (kind) {
            case "stick": {
                Stick s = new Stick();
                s.size = num(o, "size", STICK_MIN, STICK_MAX, STICK_DEFAULT);
                s.deadzone = num(o, "deadzone", 0f, DEADZONE_MAX, 0f);
                // The contract carries a stick's directions in "keys"{}; the
                // engine's own file lays them flat — read either.
                JSONObject keys = o.optJSONObject("keys");
                JSONObject k = keys == null ? o : keys;
                s.up = heldInput(k, "up");
                s.left = heldInput(k, "left");
                s.down = heldInput(k, "down");
                s.right = heldInput(k, "right");
                c = s;
                break;
            }
            case "look": {
                Look l = new Look();
                l.w = num(o, "w", LOOK_MIN, LOOK_MAX, LOOK_W_DEFAULT);
                l.h = num(o, "h", LOOK_MIN, LOOK_MAX, LOOK_H_DEFAULT);
                l.always = "always".equals(o.optString("by", null));
                l.key = heldInput(o, "key");
                l.speed = num(o, "speed", SPEED_MIN, SPEED_MAX, SPEED_DEFAULT);
                l.deadzone = num(o, "deadzone", 0f, DEADZONE_MAX, 0f);
                c = l;
                break;
            }
            case "button": {
                Button b = new Button();
                b.key = input(o, "key");
                b.tap = "tap".equals(o.optString("press", null));
                b.holdMs = Math.max(0, Math.min(HOLD_MS_MAX, o.optInt("holdMs", 0)));
                b.chord = chordFrom(o, b.key);
                c = b;
                break;
            }
            default:
                return null;
        }
        c.id = o.optString("id", "");
        c.at.from = from;
        c.at.dx = dx;
        c.at.dy = dy;
        return c;
    }

    /**
     * A button's chord: keys pressed together with its own — each one a
     * control may have and a key may be held for, never the button's own key
     * twice, at most CHORD_MAX (layout.rs, {@code chord_from}).
     */
    private static List<String> chordFrom(JSONObject o, String key) {
        List<String> chord = new ArrayList<>();
        JSONArray arr = o.optJSONArray("chord");
        if (arr == null) return chord;
        for (int i = 0; i < arr.length() && chord.size() < CHORD_MAX; i++) {
            String k = arr.optString(i, null);
            if (k == null || k.equals(key) || chord.contains(k) || !heldInputName(k)) continue;
            chord.add(k);
        }
        return chord;
    }

    /** Four decimals: a file a person may read, and nothing a pixel would notice. */
    private static double round(float n) {
        return Math.round(n * 10_000.0) / 10_000.0;
    }

    private static void putKey(JSONObject o, String k, String v) throws Exception {
        o.put(k, v == null ? JSONObject.NULL : v);
    }

    /** The file, as JSON — the shape of the contract at the head of this class. */
    public JSONObject toJson() {
        try {
            JSONObject screen = new JSONObject();
            screen.put("bind", "shape");
            JSONObject ref = new JSONObject();
            ref.put("w", meta.refW);
            ref.put("h", meta.refH);
            screen.put("reference", ref);
            JSONObject meta = new JSONObject();
            meta.put("name", this.meta.name);
            meta.put("game", this.meta.game);
            meta.put("screen", screen);

            JSONArray panicKeys = new JSONArray();
            for (String k : panic.keys) panicKeys.put(k);
            JSONObject panic = new JSONObject();
            panic.put("keys", panicKeys);
            panic.put("releaseHeld", this.panic.releaseHeld);

            JSONObject shapes = new JSONObject();
            shapes.put(Shape.WIDE.name, shapeJson(wide));
            shapes.put(Shape.TALL.name, shapeJson(tall));

            JSONObject o = new JSONObject();
            o.put("format", FORMAT);
            o.put("v", VERSION);
            o.put("basedOn", BASED_ON);
            o.put("meta", meta);
            o.put("panic", panic);
            o.put("shapes", shapes);
            return o;
        } catch (Exception e) {
            // org.json puts only fail on null keys, which nothing here is;
            // an assertion-failure build would want the crash, not a lie.
            throw new IllegalStateException("a profile cannot be written", e);
        }
    }

    private static JSONObject shapeJson(List<Control> list) throws Exception {
        JSONArray sticks = new JSONArray();
        JSONArray looks = new JSONArray();
        JSONArray buttons = new JSONArray();
        for (Control c : list) {
            JSONObject at = new JSONObject();
            at.put("from", c.at.from.name);
            at.put("dx", round(c.at.dx));
            at.put("dy", round(c.at.dy));
            JSONObject o = new JSONObject();
            o.put("id", c.id);
            o.put("at", at);
            if (c instanceof Stick) {
                Stick s = (Stick) c;
                o.put("size", round(s.size));
                o.put("deadzone", round(s.deadzone));
                JSONObject keys = new JSONObject();
                putKey(keys, "up", s.up);
                putKey(keys, "left", s.left);
                putKey(keys, "down", s.down);
                putKey(keys, "right", s.right);
                o.put("keys", keys);
                sticks.put(o);
            } else if (c instanceof Look) {
                Look l = (Look) c;
                o.put("w", round(l.w));
                o.put("h", round(l.h));
                o.put("by", l.always ? "always" : "hold");
                putKey(o, "key", l.key);
                o.put("speed", round(l.speed));
                o.put("deadzone", round(l.deadzone));
                looks.put(o);
            } else {
                Button b = (Button) c;
                putKey(o, "key", b.key);
                o.put("press", b.tap ? "tap" : "hold");
                o.put("holdMs", b.holdMs);
                JSONArray chord = new JSONArray();
                for (String k : b.chord) chord.put(k);
                o.put("chord", chord);
                buttons.put(o);
            }
        }
        JSONObject shape = new JSONObject();
        shape.put("stick", sticks);
        shape.put("look", looks);
        shape.put("button", buttons);
        return shape;
    }

    /** The file's text, pretty the way a person edits it. */
    public String toText() {
        try {
            return toJson().toString(2) + "\n";
        } catch (org.json.JSONException e) {
            throw new IllegalStateException("a profile cannot be written", e);
        }
    }

    // ── a profile to start from ──

    /**
     * The controls a game starts with when it has none for this shape: a
     * stick on W A S D, and on a wide picture a camera zone on the right
     * while the right button is held, with Space and E beside it; on a tall
     * one the stick and Space — the engine's own starter
     * (layout.rs, {@code starter}), so both platforms hand out the same
     * first layout.
     */
    public static GameProfile starter(Shape shape, int w, int h) {
        GameProfile p = new GameProfile();
        List<Control> list = p.controls(shape);
        Stick stick = new Stick();
        stick.id = p.nextId("stick");
        stick.at.from = Anchor.BOTTOM_LEFT;
        stick.at.dx = shape == Shape.WIDE ? 0.30f : 0.25f;
        stick.at.dy = shape == Shape.WIDE ? -0.32f : -0.30f;
        stick.up = "KeyW";
        stick.left = "KeyA";
        stick.down = "KeyS";
        stick.right = "KeyD";
        list.add(stick);
        if (shape == Shape.WIDE) {
            float s = Math.max(1f, Math.min(w, h));
            float area = 0.45f * w / s;
            Look look = new Look();
            look.id = p.nextId("look");
            look.at.from = Anchor.RIGHT;
            look.at.dx = -area / 2.0f;
            look.at.dy = -0.12f;
            look.w = area - 0.04f;
            look.h = 0.6f * h / s;
            look.key = "MouseRight";
            list.add(look);
            Button space = new Button();
            space.id = p.nextId("button");
            space.at.from = Anchor.BOTTOM_RIGHT;
            space.at.dx = -0.18f;
            space.at.dy = -0.22f;
            space.key = "Space";
            list.add(space);
            Button e = new Button();
            e.id = p.nextId("button");
            e.at.from = Anchor.BOTTOM_RIGHT;
            e.at.dx = -0.36f;
            e.at.dy = -0.34f;
            e.key = "KeyE";
            e.tap = true;
            list.add(e);
        } else {
            Button space = new Button();
            space.id = p.nextId("button");
            space.at.from = Anchor.BOTTOM_RIGHT;
            space.at.dx = -0.20f;
            space.at.dy = -0.25f;
            space.key = "Space";
            list.add(space);
        }
        return p;
    }
}
