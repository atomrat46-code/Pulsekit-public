package pulsekit;

import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/**
 * File > Logs: the log entries (Logs) of the type picked (chips, each with its count), the newest
 * first. A tap opens the entry: its text can be selected and copied (a long press selects; Copy
 * takes the whole entry), saved (Export), deleted or closed; Export all saves every entry of the
 * list into one text file. A long press on an entry: Open or Delete; on a type: Clear all its logs (asked first).
 */
final class LogsScreen {
    private LogsScreen() {}

    /** The type shown last. */
    static String type = Logs.ALL;
    static AlertDialog last;
    static AlertDialog entry;

    static void show(final MainActivity app) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(12), app.dp(8), app.dp(12), app.dp(8));
        ScrollView scroll = new ScrollView(app);
        scroll.addView(col);
        if (last != null && last.isShowing()) last.dismiss();
        last = new AlertDialog.Builder(app).setTitle("Logs").setView(scroll).setPositiveButton("Close", null).create();
        fill(app, col);
        last.show();
    }

    static void fill(final MainActivity app, final LinearLayout col) {
        col.removeAllViews();
        LinearLayout chips = app.row();
        String[] types = new String[Logs.TYPES.length + 1];
        types[0] = Logs.ALL;
        System.arraycopy(Logs.TYPES, 0, types, 1, Logs.TYPES.length);
        for (final String t : types) {
            // Each type with how many entries it has: "Program runs (12)".
            TextView chip = app.pill(t + " (" + Logs.entries(t).size() + ")", t.equals(type), v -> {
                type = t;
                fill(app, col);
            });
            chip.setTag("logs-type:" + t);
            // A long press: Clear all of the type's logs, asked first.
            chip.setOnLongClickListener(v -> {
                clearAll(app, col, t);
                return true;
            });
            chips.addView(chip);
        }
        col.addView(app.chipStrip(chips));
        final List<Logs.Entry> entries = Logs.entries(type);
        TextView state = app.text(entries.size() + " entries" + (Logs.on() ? "" : " \u2014 Logging is off (General settings > Logging on): only failed runs are written"), 12, false);
        state.setTag("logs-state");
        state.setPadding(0, app.dp(6), 0, app.dp(6));
        col.addView(state);
        LinearLayout buttons = app.row();
        TextView all = app.outline("Export all", false, v -> {
            if (entries.isEmpty()) app.setNow("No log entries to export");
            else SaveText.save(app, Logs.exportName(type), Logs.joined(entries));
        });
        all.setTag("logs-export-all");
        buttons.addView(all);
        TextView refresh = app.outline("Refresh", false, v -> fill(app, col));
        refresh.setTag("logs-refresh");
        buttons.addView(refresh);
        col.addView(buttons);
        if (entries.isEmpty()) col.addView(app.hint(Logs.EMPTY));
        for (final Logs.Entry e : entries) {
            TextView line = app.text(e.label(), 13, false);
            line.setTag("logs-entry:" + e.file.getName());
            line.setPadding(0, app.dp(8), 0, app.dp(8));
            line.setOnClickListener(v -> open(app, e, () -> fill(app, col)));
            // A long press: Open or Delete.
            line.setOnLongClickListener(v -> {
                menu = new AlertDialog.Builder(app).setTitle(e.label()).setItems(Logs.ENTRY_MENU, (d, which) -> {
                    if (which == 0) open(app, e, () -> fill(app, col));
                    else {
                        app.setNow(Logs.deleted(Logs.delete(java.util.Collections.singletonList(e))));
                        fill(app, col);
                    }
                }).setNegativeButton("Cancel", null).show();
                return true;
            });
            col.addView(line);
        }
    }

    static AlertDialog menu;

    /** A type tab's long press: every entry of the type deleted, once the confirmation says so. */
    static void clearAll(final MainActivity app, final LinearLayout col, final String t) {
        final List<Logs.Entry> all = Logs.entries(t);
        if (all.isEmpty()) {
            app.setNow("No " + (Logs.ALL.equals(t) ? "" : t + " ") + "log entries to clear");
            return;
        }
        menu = new AlertDialog.Builder(app).setTitle(Logs.clearAll(t)).setMessage(Logs.clearAllAsk(t, all.size()))
            .setPositiveButton("Delete", (d, w) -> {
                app.setNow(Logs.deleted(Logs.delete(all)));
                fill(app, col);
            }).setNegativeButton("Cancel", null).show();
    }

    /** The preview last opened from a batch log (the tests): its name. */
    static String previewed;

    /**
     * A file a batch log names: its preview (Image preview, Video preview, Text preview), read where it is
     * (a picked folder's document, Download, a path) off the screen's thread.
     */
    static void preview(final MainActivity app, final String name, final String where) {
        previewed = name;
        app.setNow("Opening " + name + "\u2026");
        new Thread(() -> {
            byte[] data = null;
            String why = null;
            try {
                String saved = ArtJava.SAVED.get(where);
                String at = saved != null ? saved : where;
                android.net.Uri uri = at.startsWith("content:") ? android.net.Uri.parse(at) : at.startsWith("Download/") ? DownloadsScreen.uriFor(app, at) : null;
                java.io.InputStream in = uri != null ? app.getContentResolver().openInputStream(uri)
                    : new java.io.FileInputStream(at.startsWith("Download/") ? new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), at.substring(9)) : new java.io.File(at));
                try {
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                    data = bos.toByteArray();
                } finally {
                    in.close();
                }
            } catch (Exception ex) {
                why = ex.getMessage();
            }
            final byte[] got = data;
            final String failed = why;
            app.runOnUiThread(() -> {
                if (got == null) {
                    app.setNow("Could not open " + name + " (" + (failed == null ? "it is gone from " + where : failed) + ")");
                    return;
                }
                show(app, name, got);
            });
        }, "pulsekit-log-preview").start();
    }

    static void show(MainActivity app, String name, byte[] data) {
        java.util.List<JavaRun.FileOut> one = new java.util.ArrayList<JavaRun.FileOut>();
        one.add(new JavaRun.FileOut(name, data));
        JavaRun.Result r = new JavaRun.Result("", one, 0);
        int kind = MediaDir.kind(name);
        if (kind == MediaDir.PICTURE) {
            PictureOffer.titleNext = "Image preview";
            if (!PictureOffer.offer(app, r)) app.setNow("No preview for " + name);
            PictureOffer.titleNext = null;
        } else if (kind == MediaDir.VIDEO) {
            PictureOffer.titleNext = "Video preview";
            if (!VideoOffer.offer(app, r)) app.setNow("No preview for " + name);
            PictureOffer.titleNext = null;
        } else {
            TextView t = app.text(new String(data, java.nio.charset.StandardCharsets.UTF_8), 13, false);
            t.setTag("logs-text-preview");
            t.setTextIsSelectable(true);
            t.setPadding(app.dp(16), app.dp(8), app.dp(16), app.dp(8));
            ScrollView s = new ScrollView(app);
            s.addView(t);
            new AlertDialog.Builder(app).setTitle("Text preview: " + name).setView(s).setPositiveButton("Close", null).show();
        }
    }

    /** One entry: its text (selectable), Copy, Export, Close; Delete above the text. */
    static void open(final MainActivity app, final Logs.Entry e, final Runnable deleted) {
        final String text = Logs.text(e);
        // Batches: the hidden lines (where its files are) left out, and the files' names open their previews.
        final boolean batch = BatchLog.TYPE.equals(e.type);
        final String shown = batch ? BatchLog.shown(text) : text;
        TextView body = app.text(shown, 11, false);
        body.setTag("logs-text");
        body.setTypeface(android.graphics.Typeface.MONOSPACE);
        java.util.Map<String, String> files = batch ? BatchLog.files(text) : java.util.Collections.<String, String>emptyMap();
        if (!files.isEmpty()) {
            android.text.SpannableString s = new android.text.SpannableString(shown);
            for (final java.util.Map.Entry<String, String> f : files.entrySet()) {
                for (int at = BatchLog.nameAt(shown, f.getKey(), 0); at >= 0; at = BatchLog.nameAt(shown, f.getKey(), at + f.getKey().length())) {
                    s.setSpan(new android.text.style.ClickableSpan() {
                        @Override
                        public void onClick(android.view.View v) {
                            preview(app, f.getKey(), f.getValue());
                        }
                    }, at, at + f.getKey().length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            body.setText(s);
            body.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        } else body.setTextIsSelectable(true);
        body.setPadding(app.dp(14), app.dp(8), app.dp(14), app.dp(8));
        LinearLayout col = app.col();
        // A dialog has three buttons: Copy, Export and Close; Delete sits above the text.
        LinearLayout top = app.row();
        top.setPadding(app.dp(14), app.dp(4), app.dp(14), 0);
        TextView delete = app.outline("Delete", false, v -> {
            if (entry != null) entry.dismiss();
            app.setNow("Deleted " + Logs.delete(java.util.Collections.singletonList(e)) + " log entry");
            deleted.run();
        });
        delete.setTag("logs-delete");
        top.addView(delete);
        col.addView(top);
        col.addView(body);
        ScrollView scroll = new ScrollView(app);
        scroll.addView(col);
        if (entry != null && entry.isShowing()) entry.dismiss();
        entry = new AlertDialog.Builder(app).setTitle(e.type + ": " + e.title).setView(scroll)
            .setPositiveButton("Copy", (d, w) -> {
                android.content.ClipboardManager clips = (android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                clips.setPrimaryClip(android.content.ClipData.newPlainText("Pulsekit log", shown));
                app.setNow("Copied the log entry (" + shown.length() + " characters)");
            })
            .setNeutralButton("Export", (d, w) -> SaveText.save(app, Logs.exportName(e.type), shown))
            .setNegativeButton("Close", null)
            .create();
        entry.show();
    }
}
