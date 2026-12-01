package pulsekit;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Batch logs' Zip and Zip all: a zip (saved where it is asked) with each batch's log and the files it names, a folder
 * a batch; the files that could not be read listed in it. Read and written off the screen's thread.
 */
final class BatchZip {
    private BatchZip() {}

    static final String ZIP = LogTools.ZIP, ZIP_ALL = LogTools.ZIP_ALL;
    static final int SAVE_ZIP = 165;
    /** The entries the next save zips. */
    static List<Logs.Entry> pending;
    /** Whether the next zip takes the texts only (no pictures, videos or sounds: small enough to send). */
    static boolean textsOnly = true;
    static final String TEXTS_ONLY = LogTools.TEXTS_ONLY, ALL_FILES = LogTools.ALL_FILES;
    static AlertDialog kindAsk;
    /** What the last zip said (the tests). */
    static volatile String said;

    /** Where to save the zip of `entries` (Android's save dialog), named `name`. */
    static void ask(final MainActivity app, final List<Logs.Entry> entries, final String name) {
        if (entries == null || entries.isEmpty()) {
            app.setNow("No batches to zip");
            return;
        }
        // Texts only (the logs and the texts: small) or all files (the pictures too: hundreds of megabytes).
        kindAsk = new AlertDialog.Builder(app).setTitle(ZIP).setMessage(LogTools.ZIP_ASK)
            .setPositiveButton(TEXTS_ONLY, (d, w) -> {
                textsOnly = true;
                save(app, entries, name);
            })
            .setNeutralButton(ALL_FILES, (d, w) -> {
                textsOnly = false;
                save(app, entries, name);
            })
            .setNegativeButton("Cancel", null).show();
    }

    static void save(MainActivity app, List<Logs.Entry> entries, String name) {
        pending = new ArrayList<Logs.Entry>(entries);
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_TITLE, name);
        try {
            app.startActivityForResult(intent, SAVE_ZIP);
        } catch (Exception ex) {
            app.setNow("No save dialog on this phone: " + ex.getMessage());
        }
    }

    /** A batch's zip's name: "Batch 86 - SogniPadd Auto render of the backgrounds.zip". */
    static String nameOf(Logs.Entry e) {
        return LogTools.zipName(e);
    }

    static String safe(String s) {
        return LogTools.safe(s);
    }

    /** The place picked: the zip written there. */
    static void picked(final MainActivity app, final Uri uri) {
        final List<Logs.Entry> entries = pending;
        pending = null;
        if (entries == null || uri == null) return;
        app.setNow("Zipping " + entries.size() + " batch" + (entries.size() == 1 ? "" : "es") + "…");
        new Thread(() -> {
            String done;
            try {
                java.io.OutputStream out = app.getContentResolver().openOutputStream(uri);
                if (out == null) throw new java.io.IOException("it cannot be written");
                done = write(app, entries, out);
            } catch (Exception ex) {
                done = "Could not zip: " + ex.getMessage();
            }
            said = done;
            final String line = done;
            app.runOnUiThread(() -> app.setNow(line));
        }, "pulsekit-batch-zip").start();
    }

    /** The zip of `entries` into `out` (closed after). What it says. */
    static String write(MainActivity app, List<Logs.Entry> entries, java.io.OutputStream out) throws java.io.IOException {
        return write(app, entries, out, textsOnly);
    }

    static String write(final MainActivity app, final List<Logs.Entry> entries, java.io.OutputStream out, boolean texts) throws java.io.IOException {
        return LogTools.writeZip(entries, out, texts, (name, where) -> read(app, name, where), line -> app.runOnUiThread(() -> app.setNow(line)));
    }

    

    /** A logged file's bytes: where the log says, or where the preview finds it (not the slow folder searches); null when not found. */
    static byte[] read(MainActivity app, String name, String where) {
        for (int k = 0; k <= 8; k++) {
            if (k == 7) continue;
            boolean media = MediaDir.kind(name) == MediaDir.PICTURE || MediaDir.kind(name) == MediaDir.VIDEO || MediaDir.kind(name) == MediaDir.SOUND;
            if (!media && k >= 4) break;
            try {
                java.io.InputStream in = LogsScreen.open(app, name, where == null ? "" : where, k);
                if (in != null) return LogsScreen.readAll(in);
            } catch (Exception ignored) {
                // the next place
            }
        }
        return null;
    }
}
