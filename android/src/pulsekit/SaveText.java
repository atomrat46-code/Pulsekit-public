package pulsekit;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.TextView;

/** Long press on a results text: save it as a .txt file, such as CompareHits_test_results.txt. */
final class SaveText {
    static final int SAVE = 31;

    /** The file name to offer; null when there is nothing to save. */
    interface Name {
        String get();
    }

    /** Text waiting for the save dialog to return a place. */
    private static String pending;

    /** Something written straight into the place picked (Export all: too big to hold as one text). */
    interface Stream {
        void write(java.io.OutputStream out) throws Exception;
    }

    private static Stream pendingStream;

    /** As save, the content written by `stream` into the file picked, off the screen's thread. */
    static void saveStream(MainActivity app, String file, Stream stream) {
        pending = null;
        pendingStream = stream;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(file.toLowerCase().endsWith(".txt") ? "text/plain" : "application/octet-stream");
        intent.putExtra(Intent.EXTRA_TITLE, file);
        app.startActivityForResult(intent, SAVE);
    }

    /** The tests: the last streamed save's thread. */
    static volatile Thread streamThread;

    private SaveText() {}

    static void attach(final MainActivity app, final TextView view, final Name name) {
        view.setLongClickable(true);
        view.setOnLongClickListener(v -> {
            final String text = view.getText() == null ? "" : view.getText().toString();
            if (text.trim().length() == 0) return false;
            final String file = name.get();
            if (file == null) return false;
            new AlertDialog.Builder(app)
                .setItems(new String[] {"Save as " + file}, (d, which) -> save(app, file, text))
                .setNegativeButton("Cancel", null).show();
            return true;
        });
    }

    /** Lines of a results table: the header and the Kick/Snare/Cymbals/Toms rows. */
    private static final java.util.regex.Pattern TABLE =
        java.util.regex.Pattern.compile("^(\\s+ref\\s|Kick\\s|Snare\\s|Cymbals\\s|Toms\\s).*");

    /**
     * Picks a text size (11 down to 8 sp) at which the widest table line fits in `widthPx`, so the
     * tables read across without scrolling; other lines wrap.
     */
    static void fitTables(TextView view, String text, int widthPx) {
        String widest = "";
        for (String line : (text == null ? "" : text).split("\n")) {
            if (TABLE.matcher(line).matches() && line.length() > widest.length()) widest = line;
        }
        float density = view.getResources().getDisplayMetrics().scaledDensity;
        float sp = 11f;
        android.graphics.Paint paint = new android.graphics.Paint(view.getPaint());
        while (sp > 8f) {
            paint.setTextSize(sp * density);
            if (paint.measureText(widest) <= widthPx) break;
            sp -= 0.5f;
        }
        view.setTextSize(sp);
        view.setHorizontallyScrolling(false);
    }

    static void save(MainActivity app, String file, String text) {
        pending = text;
        pendingStream = null;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        // Not text/plain for code (vst_render.py): the picker would add .txt to its name.
        intent.setType(file.toLowerCase().endsWith(".txt") ? "text/plain" : "application/octet-stream");
        intent.putExtra(Intent.EXTRA_TITLE, file);
        app.startActivityForResult(intent, SAVE);
    }

    /** The place the save dialog returned. */
    static void write(final MainActivity app, final Uri uri) {
        final Stream stream = pendingStream;
        pendingStream = null;
        if (stream != null) {
            app.setNow("Saving\u2026");
            Thread t = new Thread(() -> {
                String said;
                try {
                    java.io.OutputStream out = app.getContentResolver().openOutputStream(uri);
                    if (out == null) throw new java.io.IOException("no output");
                    try {
                        stream.write(out);
                    } finally {
                        out.close();
                    }
                    said = "Saved";
                } catch (Throwable ex) {
                    said = "Could not save: " + ex.getMessage();
                }
                final String line = said;
                app.runOnUiThread(() -> {
                    app.setNow(line);
                    android.widget.Toast.makeText(app, line, android.widget.Toast.LENGTH_SHORT).show();
                });
            }, "pulsekit-save-stream");
            streamThread = t;
            t.start();
            return;
        }
        String text = pending;
        pending = null;
        if (text == null) return;
        try {
            java.io.OutputStream out = app.getContentResolver().openOutputStream(uri);
            if (out == null) throw new java.io.IOException("no output");
            try {
                out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } finally {
                out.close();
            }
            app.setNow("Saved results");
            android.widget.Toast.makeText(app, "Saved", android.widget.Toast.LENGTH_SHORT).show();
        } catch (Exception ex) {
            app.setNow("Could not save the results");
            android.widget.Toast.makeText(app, "Could not save", android.widget.Toast.LENGTH_SHORT).show();
        }
    }
}
