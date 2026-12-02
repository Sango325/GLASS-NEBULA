package com.ccrstech.openandroiddex.launcher;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Where profiles live on the phone, and how they arrive and leave through
 * the system's own file picker (SAF).
 *
 * <p>On this phone a profile is {@code <filesDir>/game-controls/<game>.json}
 * — the same folder-name discipline as the Windows engine's
 * {@code <config>/game-controls/<package>.json} (layout.rs, {@code path}),
 * keyed by the game's package. Import and export go through
 * {@code ACTION_OPEN_DOCUMENT} / {@code ACTION_CREATE_DOCUMENT}, so nothing
 * here needs a storage permission and nothing reads outside what the user
 * themselves picked. Import runs the file through {@link GameProfile#parse},
 * which refuses anything that is not a glass-nebula.game-controls file —
 * no format is guessed at, and nothing is written back into the document the
 * user picked unless they chose "export" for it.
 */
final class GameProfileStore {

    /** Request codes for the SAF picker, as the editor sends them. */
    static final int REQUEST_IMPORT = 71_001;
    static final int REQUEST_EXPORT = 71_002;

    private static final String MIME_JSON = "application/json";

    private GameProfileStore() {
    }

    /** The folder the profiles live in, under this app's own storage. */
    static File dir(Context ctx) {
        return new File(ctx.getFilesDir(), "game-controls");
    }

    /**
     * Whether {@code game} can be a file name — the engine's own rule
     * (layout.rs, {@code safe_pkg}): Android's package characters only, and
     * never a name Windows keeps for a device ({@code con.x.json} is no file
     * there, and a profile exported to a Windows machine would meet it).
     */
    static boolean safeGame(String game) {
        String first = game.isEmpty() ? "" : game.split("\\.", 2)[0].toLowerCase();
        switch (first) {
            case "con": case "prn": case "aux": case "nul":
            case "com1": case "com2": case "com3": case "com4": case "com5": case "com6":
            case "com7": case "com8": case "com9":
            case "lpt1": case "lpt2": case "lpt3": case "lpt4": case "lpt5":
            case "lpt6": case "lpt7": case "lpt8": case "lpt9":
                return false;
            default:
                break;
        }
        return !game.isEmpty()
                && game.length() <= 255
                && game.matches("[A-Za-z0-9._]+")
                && !game.startsWith(".");
    }

    /** The game's file in {@link #dir}; null when the package is no file name. */
    static File path(Context ctx, String game) {
        return safeGame(game) ? new File(dir(ctx), game + ".json") : null;
    }

    /**
     * The game's stored profile, or null when there is none, or the one
     * there does not read — a broken file is reported as absent rather than
     * crashing the editor; writing replaces it.
     */
    static GameProfile load(Context ctx, String game) {
        File f = path(ctx, game);
        if (f == null || !f.isFile()) return null;
        try {
            return GameProfile.parse(readAll(new FileInputStream(f), GameProfile.MAX_BYTES));
        } catch (Exception e) {
            DexLog.step("gameprofile", game + ": the stored profile does not read");
            return null;
        }
    }

    /**
     * The profile written: first to a sibling temp file, then moved over —
     * so a crash never leaves half a file. One there that does not read is
     * kept aside first, under a name of its own, never written over: it may
     * be a newer version's, or hand-made (layout.rs, {@code store}).
     *
     * @throws IOException     the file could not be written
     * @throws GameProfile.Refused the file there does not read (as a profile)
     */
    static void store(Context ctx, GameProfile p) throws IOException, GameProfile.RefusedException {
        if (!safeGame(p.meta.game)) throw new IOException("not a package name: " + p.meta.game);
        File dir = dir(ctx);
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        File path = new File(dir, p.meta.game + ".json");
        if (path.isFile()) {
            // The one there: does it read? Broken, too large, or a newer
            // format's — it is kept aside under a name of its own and never
            // written over: it may be hand-made, or this phone's file for a
            // newer build.
            boolean unreadable = false;
            try {
                GameProfile.parse(readAll(new FileInputStream(path), GameProfile.MAX_BYTES));
            } catch (Exception e) {
                unreadable = true;
            }
            if (unreadable) {
                File aside = setAsideName(dir, p.meta.game);
                if (!path.renameTo(aside)) throw new IOException("cannot keep the old profile aside");
                DexLog.step("gameprofile", p.meta.game
                        + ": the profile there did not read; it is kept as " + aside.getName());
            }
        }
        File tmp = new File(dir, p.meta.game + ".json.tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(p.toText().getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        if (!tmp.renameTo(path)) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new IOException("could not move the profile into place");
        }
    }

    /** `<game>.unreadable.json`, then `<game>.unreadable-2.json`, … — never written over. */
    private static File setAsideName(File dir, String game) {
        for (int n = 1; n < 1000; n++) {
            File aside = new File(dir, n == 1
                    ? game + ".unreadable.json"
                    : game + ".unreadable-" + n + ".json");
            if (!aside.exists()) return aside;
        }
        return new File(dir, game + ".unreadable.json");
    }

    // ── SAF: the picker's two ends ──

    /** The intent a user answers with a place to write the profile to. */
    static Intent exportIntent(GameProfile p) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(MIME_JSON);
        String name = safeGame(p.meta.game) ? p.meta.game + ".json" : "game-controls.json";
        i.putExtra(Intent.EXTRA_TITLE, name);
        return i;
    }

    /** The intent a user answers with a profile file to open. */
    static Intent importIntent() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        // Some providers label a .json "text/plain" — the content decides,
        // not the label: read() parses whatever arrives and refuses honestly.
        i.setType("*/*");
        return i;
    }

    /**
     * The file the user picked, read and parsed. Larger than a profile may
     * be, not JSON, or not a glass-nebula.game-controls file: refused —
     * {@link GameProfile.Refused#NOT_CONTROLS} for any of those, or
     * {@link GameProfile.Refused#NEWER} for a newer format's.
     *
     * @throws IOException          the stream could not be read
     * @throws GameProfile.Refused  it is not a profile this build reads
     */
    static GameProfile read(Context ctx, Uri uri) throws IOException, GameProfile.RefusedException {
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("no stream for " + uri);
            return GameProfile.parse(readAll(in, GameProfile.MAX_BYTES));
        }
    }

    /**
     * The profile written to the place the user picked — and nothing else:
     * export writes the shared-format file only, without this phone's own
     * paths, the same as the Windows mapper's export.
     */
    static void write(Context ctx, Uri uri, GameProfile p) throws IOException {
        // No cast to FileOutputStream: a provider may hand back any
        // OutputStream, and a cast that assumed otherwise would crash, not
        // fail, on the one that does not.
        try (OutputStream out = ctx.getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("no stream for " + uri);
            out.write(p.toText().getBytes(StandardCharsets.UTF_8));
            if (out instanceof FileOutputStream) ((FileOutputStream) out).getFD().sync();
        }
    }

    /** Up to limit bytes, then UTF-8 — a byte more and the file is no profile (parse refuses it). */
    private static String readAll(InputStream in, int limit) throws IOException {
        byte[] buf = new byte[Math.min(limit + 1, 1 << 20)];
        int n = 0, r;
        while (n < buf.length && (r = in.read(buf, n, buf.length - n)) > 0) n += r;
        if (n > limit) throw new IOException("more than a profile");
        return new String(buf, 0, n, StandardCharsets.UTF_8);
    }
}
