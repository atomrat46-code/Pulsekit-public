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

    static final String ZIP = "Zip", ZIP_ALL = "Zip all";
    static final int SAVE_ZIP = 165;
    /** The entries the next save zips. */
    static List<Logs.Entry> pending;
    /** Whether the next zip takes the texts only (no pictures, videos or sounds: small enough to send). */
    static boolean textsOnly = true;
    static final String TEXTS_ONLY = "Texts only", ALL_FILES = "All files";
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
        kindAsk = new AlertDialog.Builder(app).setTitle(ZIP).setMessage("Texts only: the batch logs and their text files (small, easy to send). All files: the pictures and videos too (can be hundreds of megabytes).")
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
        return safe(e.title).replaceAll("\\s*\\(\\d+ (?:runs?|files?)\\)\\s*$", "") + ".zip";
    }

    static String safe(String s) {
        String t = (s == null ? "batch" : s).replace(": ", " - ").replaceAll("[\\\\/:*?\"<>|]", "_").replaceAll("\\s+", " ").trim();
        return t.length() > 80 ? t.substring(0, 80).trim() : t;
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

    static String write(MainActivity app, List<Logs.Entry> entries, java.io.OutputStream out, boolean texts) throws java.io.IOException {
        int files = 0, missed = 0;
        java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(out);
        try {
            java.util.Set<String> used = new java.util.HashSet<String>();
            for (int i = 0; i < entries.size(); i++) {
                Logs.Entry e = entries.get(i);
                String text = Logs.text(e);
                // One batch: its files at the zip's top; several: a folder each.
                String dir = entries.size() == 1 ? "" : safe(e.title) + "/";
                put(zip, used, dir + "batch-log.txt", BatchLog.shown(text).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                StringBuilder missing = new StringBuilder();
                for (Map.Entry<String, String> f : BatchLog.files(text).entrySet()) {
                    if (texts && !f.getKey().toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) continue;
                    final int at = i, n = files;
                    app.runOnUiThread(() -> app.setNow("Zipping batch " + (at + 1) + " of " + entries.size() + ": " + n + " files…"));
                    byte[] data = read(app, f.getKey(), f.getValue());
                    if (data == null) {
                        missing.append(f.getKey()).append('\n');
                        missed++;
                        continue;
                    }
                    put(zip, used, dir + f.getKey(), data);
                    files++;
                }
                if (missing.length() > 0) put(zip, used, dir + "missing.txt", ("Not found when zipped:\n" + missing).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
        } finally {
            zip.close();
        }
        return "Zipped " + entries.size() + " batch" + (entries.size() == 1 ? "" : "es") + ": " + files + " file" + (files == 1 ? "" : "s") + (missed > 0 ? ", " + missed + " not found (listed in missing.txt)" : "");
    }

    static void put(java.util.zip.ZipOutputStream zip, java.util.Set<String> used, String name, byte[] data) throws java.io.IOException {
        String n = name;
        for (int k = 2; !used.add(n); k++) n = name.replaceAll("(\\.[^./]+)?$", " (" + k + ")$1");
        zip.putNextEntry(new java.util.zip.ZipEntry(n));
        zip.write(data);
        zip.closeEntry();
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
