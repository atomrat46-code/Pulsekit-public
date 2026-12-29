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
    /** Selected → Actions' group question and what it said (the tests). */
    static android.app.AlertDialog actionsAsk;
    static volatile String actionsSaid;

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
        // ▲ and ▼ on the list too (Program runs' hundreds of runs): a page up or down.
        last = new AlertDialog.Builder(app).setTitle("Logs").setView(withPages(app, scroll, "logs-list-page")).setPositiveButton("Close", null)
            .setNeutralButton("\uD83D\uDD0D Search", (d, w) -> {
                // The type on the page: its own logs' text (Words and groups, Errors...); the batch logs' files for Batches and All.
                if (type == null || Logs.ALL.equals(type) || BatchLog.TYPE.equals(type)) searchWindow(app);
                else textSearch(app, type);
            }).create();
        fill(app, col);
        // Kept while it shows: Pulsekit closed on it opens it again (its type, and the entry open there).
        remember(app, SCREEN, "logs");
        final AlertDialog shown = last;
        last.setOnDismissListener(d -> {
            if (last == shown && !app.isFinishing()) remember(app, SCREEN, null);
        });
        last.show();
    }

    /** The scroll with ▲ and ▼ at its bottom right: a page up or down (`tag` + "-up", "-down"). */
    static android.widget.FrameLayout withPages(final MainActivity app, final ScrollView scroll, String tag) {
        android.widget.FrameLayout frame = new android.widget.FrameLayout(app);
        frame.addView(scroll, new android.widget.FrameLayout.LayoutParams(-1, -2));
        LinearLayout pages = app.col();
        TextView up = app.outline("\u25b2", false, v -> scroll.smoothScrollBy(0, -Math.max(app.dp(100), scroll.getHeight() - app.dp(40))));
        up.setTag(tag + "-up");
        TextView down = app.outline("\u25bc", false, v -> scroll.smoothScrollBy(0, Math.max(app.dp(100), scroll.getHeight() - app.dp(40))));
        down.setTag(tag + "-down");
        for (TextView b : new TextView[] {up, down}) {
            b.setAlpha(0.85f);
            b.setGravity(android.view.Gravity.CENTER);
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(app.dp(44), app.dp(44));
            pl.topMargin = app.dp(6);
            pages.addView(b, pl);
        }
        android.widget.FrameLayout.LayoutParams fl = new android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.BOTTOM | android.view.Gravity.END);
        fl.rightMargin = app.dp(10);
        fl.bottomMargin = app.dp(8);
        frame.addView(pages, fl);
        return frame;
    }

    static final String RECOVER = "Recover answers";
    /** Recover answers' question shown last, and what it said (the tests). */
    static AlertDialog recoverAsk;
    static String recoverSaid;

    /**
     * Recover answers: a SogniChat run's answers read from its log (each answer, the file it was written as), saved as
     * the run would have saved them (Output folder, Send to group, word lists: Save the answers again, with SogniChat's
     * Params as they are). The folder's files the run answered whose answers the log left out (a long log is cut in its
     * middle) are marked unprocessed, so Skip already processed asks about them again.
     */
    static void recoverAnswers(final MainActivity app, final String log) {
        recoverAnswers(app, log, null);
    }

    /** As above; `from` (its log entry) marked recovered once they are saved: no Recover answers on it again. */
    static void recoverAnswers(final MainActivity app, final String log, final Logs.Entry from) {
        // (A long run's whole output when it was kept beside its entry: the entry is cut in its middle.)
        final ChatRecover.Found f = ChatRecover.read(from != null ? Logs.fullText(from) : log);
        if (f.answers.isEmpty()) {
            recoverSaid = "No answers in this log to recover";
            android.widget.Toast.makeText(app, recoverSaid, android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        final String key = ChatFolder.key(f.argv);
        java.util.Set<String> got = new java.util.HashSet<String>(f.sources);
        final java.util.List<String> missing = new java.util.ArrayList<String>();
        for (String n : ChatRecover.answeredInBatch(ChatRecover.started(log))) if (!got.contains(n)) missing.add(n);
        String msg = f.answers.size() + (f.answers.size() == 1 ? " answer" : " answers") + " found in this log. They are saved as the run would have saved them "
            + "(Output folder, Send to group, word lists), with SogniChat's Params as they are now."
            + (missing.isEmpty() ? "" : "\n\n" + missing.size() + (missing.size() == 1 ? " file" : " files") + " the run answered" + (missing.size() == 1 ? " is" : " are")
                + " not in the log (a long log is cut in its middle): marked unprocessed again, so the next run with Skip already processed asks about " + (missing.size() == 1 ? "it" : "them") + ".");
        recoverAsk = new AlertDialog.Builder(app).setTitle(RECOVER).setMessage(msg)
            .setPositiveButton("Recover", (d, w) -> {
                int unmarked = key == null ? 0 : ChatFolder.unmark(key, missing);
                PendingAnswers.keep(app.getFilesDir(), "SogniChat.java", f.argv, PyJavParams.load(app, "SogniChat.java"), f.answers);
                if (from != null) ChatRecover.markRecovered(from.file, f.answers.size(), unmarked);
                recoverSaid = RECOVER + ": " + f.answers.size() + " answers being saved" + (unmarked > 0 ? "; " + unmarked + " files to ask about again" : "");
                app.setNow(recoverSaid);
                if (entry != null) entry.dismiss();
                if (last != null) last.dismiss();
                app.pyJav.pkSaveAnswersAgain(PendingAnswers.read(app.getFilesDir(), "SogniChat.java"));
            })
            .setNegativeButton("Cancel", null).show();
    }

    /** Search's window and what it found last (the tests). */
    static AlertDialog searchDialog;
    static java.util.List<String[]> searchFound;

    /**
     * Search (the Logs page): the batch logs' files by batch type (all or one), batch numbers, file numbers, file type (all,
     * texts, images), a name with wildcards (330: Testi_330.png), at most N; each found opens in its preview (pictures with
     * thumbnails), with its batch log as when it is opened there.
     */
    static void searchWindow(final MainActivity app) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        final java.util.List<String> kinds = new java.util.ArrayList<String>();
        kinds.add("All batches");
        kinds.addAll(LogTools.batchKinds());
        final android.widget.Spinner kind = spinnerOf(app, kinds, "search-kind");
        col.addView(app.text("Batch type", 12, false));
        col.addView(kind);
        final android.widget.EditText bFrom = number(app, "from", "search-batch-from"), bTo = number(app, "to", "search-batch-to");
        col.addView(app.text("Batch numbers", 12, false));
        col.addView(pair(app, bFrom, bTo));
        final android.widget.EditText fFrom = number(app, "from", "search-file-from"), fTo = number(app, "to", "search-file-to");
        col.addView(app.text("File numbers (Testi_330: 330)", 12, false));
        col.addView(pair(app, fFrom, fTo));
        final java.util.List<String> types = java.util.Arrays.asList("All files", "Text files", "Images");
        final android.widget.Spinner type = spinnerOf(app, types, "search-type");
        col.addView(app.text("File type", 12, false));
        col.addView(type);
        final android.widget.EditText term = new android.widget.EditText(app);
        term.setSingleLine(true);
        term.setHint("Name: 330, Testi_3*, *_Avatar?.txt");
        term.setTag("search-term");
        col.addView(term);
        LinearLayout lim = app.row();
        final android.widget.CheckBox limit = new android.widget.CheckBox(app);
        limit.setText("Limit results to");
        limit.setChecked(true);
        limit.setTag("search-limit");
        final android.widget.EditText limitN = number(app, "50", "search-limit-n");
        limitN.setText("50");
        lim.addView(limit);
        lim.addView(limitN, new LinearLayout.LayoutParams(app.dp(80), -2));
        col.addView(lim);
        final LinearLayout results = app.col();
        results.setTag("search-results");
        col.addView(results);
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        searchDialog = new AlertDialog.Builder(app).setTitle("Search the batch logs").setView(sv)
            .setPositiveButton("Search", null).setNegativeButton("Close", null).create();
        searchDialog.setOnShowListener(d -> searchDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            final LogTools.Search c = new LogTools.Search();
            c.kind = kind.getSelectedItemPosition() > 0 ? kinds.get(kind.getSelectedItemPosition()) : null;
            c.batchFrom = intOf(bFrom);
            c.batchTo = intOf(bTo);
            c.fileFrom = intOf(fFrom);
            c.fileTo = intOf(fTo);
            c.type = type.getSelectedItemPosition() == 1 ? "text" : type.getSelectedItemPosition() == 2 ? "images" : "all";
            c.term = term.getText().toString();
            c.limit = limit.isChecked() ? Math.max(1, intOf(limitN)) : 0;
            results.removeAllViews();
            results.addView(app.text("Searching\u2026", 12, false));
            new Thread(() -> {
                final java.util.List<String[]> got = LogTools.search(c);
                app.runOnUiThread(() -> {
                    searchFound = got;
                    showResults(app, results, got);
                });
            }, "pulsekit-log-search").start();
        }));
        searchDialog.show();
    }

    /** The text search's window and what it found last (the tests): {title, the line found}. */
    static AlertDialog textSearchDialog;
    static java.util.List<String[]> textFound;

    /** Search for a type's logs (not Batches): the entries whose text has the words (case left aside), each with its line; a tap opens it. */
    static void textSearch(final MainActivity app, final String kind) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        final android.widget.EditText term = new android.widget.EditText(app);
        term.setSingleLine(true);
        term.setHint("Words to find (all of them, in one line)");
        term.setTag("textsearch-term");
        col.addView(term);
        final LinearLayout results = app.col();
        results.setTag("textsearch-results");
        col.addView(results);
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        textSearchDialog = new AlertDialog.Builder(app).setTitle("Search the " + kind + " logs").setView(sv)
            .setPositiveButton("Search", null).setNegativeButton("Close", null).create();
        textSearchDialog.setOnShowListener(d -> textSearchDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            final String[] words = term.getText().toString().trim().toLowerCase(java.util.Locale.ROOT).split("\\s+");
            results.removeAllViews();
            results.addView(app.text("Searching\u2026", 12, false));
            new Thread(() -> {
                final java.util.List<Logs.Entry> entries = new java.util.ArrayList<Logs.Entry>();
                final java.util.List<String[]> got = new java.util.ArrayList<String[]>();
                for (Logs.Entry e : Logs.entries(kind)) {
                    String hit = null;
                    for (String line : Logs.text(e).split("\n")) {
                        String low = line.toLowerCase(java.util.Locale.ROOT);
                        boolean all = true;
                        for (String w : words) if (!w.isEmpty() && !low.contains(w)) all = false;
                        if (all && line.trim().length() > 0 && !line.startsWith(BatchLog.FILE_MARK)) {
                            hit = line.trim();
                            break;
                        }
                    }
                    if (hit == null) continue;
                    entries.add(e);
                    got.add(new String[] {e.title, hit.length() > 160 ? hit.substring(0, 160) + "\u2026" : hit});
                    if (got.size() >= 200) break;
                }
                app.runOnUiThread(() -> {
                    textFound = got;
                    results.removeAllViews();
                    results.addView(app.text(got.isEmpty() ? "Nothing found" : got.size() + (got.size() == 1 ? " log" : " logs") + (got.size() >= 200 ? " (the first 200)" : ""), 12, false));
                    for (int i = 0; i < got.size(); i++) {
                        final Logs.Entry e = entries.get(i);
                        TextView t = app.text(got.get(i)[0] + "\n" + got.get(i)[1], 13, false);
                        t.setPadding(0, app.dp(6), 0, app.dp(6));
                        t.setTag("textsearch-found:" + i);
                        t.setOnClickListener(x -> open(app, e, null));
                        results.addView(t);
                    }
                });
            }, "pulsekit-log-text-search").start();
        }));
        textSearchDialog.show();
    }

    static void showResults(final MainActivity app, LinearLayout results, java.util.List<String[]> got) {
        results.removeAllViews();
        results.addView(app.text(got.isEmpty() ? "Nothing found" : got.size() + (got.size() == 1 ? " file" : " files"), 12, false));
        final int px = app.dp(48);
        final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        for (final String[] f : got) {
            LinearLayout row = app.row();
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, app.dp(4), 0, app.dp(4));
            row.setTag("search-found:" + f[0]);
            final android.widget.ImageView thumb = new android.widget.ImageView(app);
            thumb.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            row.addView(thumb, new LinearLayout.LayoutParams(px, px));
            TextView t = app.text(f[0] + "\n" + f[2], 13, false);
            t.setPadding(app.dp(8), 0, 0, 0);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setOnClickListener(v -> openFound(app, f));
            results.addView(row);
            // A picture's thumbnail, read off the screen's thread (where the log says it is).
            if (MediaDir.kind(f[0]) == MediaDir.PICTURE) new Thread(() -> {
                byte[] data = BatchZip.read(app, f[0], f[1]);
                if (data == null) return;
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length, o);
                int sample = 1;
                while (o.outWidth / (sample * 2) >= px && o.outHeight / (sample * 2) >= px) sample *= 2;
                o = new android.graphics.BitmapFactory.Options();
                o.inSampleSize = sample;
                final android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length, o);
                if (b != null) main.post(() -> thumb.setImageBitmap(b));
            }, "pulsekit-search-thumb").start();
        }
    }

    /** A file found: its preview, with its batch log as the open one (◀ ▶, Text, Input image work as from the log). */
    static void openFound(MainActivity app, String[] f) {
        for (Logs.Entry e : Logs.entries(BatchLog.TYPE)) {
            if (!e.file.getAbsolutePath().equals(f[3])) continue;
            String shown = Logs.text(e);
            java.util.Map<String, String> files = BatchLog.files(shown);
            openEntry = e;
            entryFiles = files;
            media = mediaOf(files);
            mates = matesOf(shown, files);
            inputs = inputsOf(shown, files);
            entryShown = shown;
            break;
        }
        preview(app, f[0], f[1]);
    }

    static android.widget.Spinner spinnerOf(MainActivity app, java.util.List<String> items, String tag) {
        android.widget.Spinner s = new android.widget.Spinner(app);
        s.setTag(tag);
        android.widget.ArrayAdapter<String> a = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        return s;
    }

    static android.widget.EditText number(MainActivity app, String hint, String tag) {
        android.widget.EditText e = new android.widget.EditText(app);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setTag(tag);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        return e;
    }

    static LinearLayout pair(MainActivity app, android.view.View a, android.view.View b) {
        LinearLayout r = app.row();
        r.addView(a, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        return r;
    }

    static int intOf(android.widget.EditText e) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (Exception ex) {
            return 0;
        }
    }

    /** Where Pulsekit was over its tab (in the UI preferences): the Logs screen, and the entry open there. */
    static final String SCREEN = "screen", ENTRY = "logs-entry", TYPE = "logs-type";

    static void remember(MainActivity app, String key, String value) {
        android.content.SharedPreferences.Editor e = app.getSharedPreferences(MainActivity.UI_PREFS, 0).edit();
        if (value == null) e.remove(key);
        else e.putString(key, value);
        e.apply();
    }

    /** At start: the Logs screen again when Pulsekit closed on it, on its type, with the entry that was open. */
    static void reopen(MainActivity app) {
        android.content.SharedPreferences p = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        if (!"logs".equals(p.getString(SCREEN, null))) return;
        String t = p.getString(TYPE, null);
        if (t != null) type = t;
        show(app);
        String file = p.getString(ENTRY, null);
        if (file == null) return;
        for (Logs.Entry e : Logs.entries(type)) if (e.file.getAbsolutePath().equals(file)) {
            open(app, e, () -> {});
            return;
        }
    }

    /** The last read of the log files (the tests wait for it). */
    static volatile Thread lastRead;

    /**
     * The list: the log files read off the screen's thread ("Reading the logs..." meanwhile), then shown. (Read on it, hundreds
     * of files while SogniChat saved its answers held the screen until Android closed Pulsekit.)
     */
    static void fill(final MainActivity app, final LinearLayout col) {
        col.removeAllViews();
        TextView reading = app.text("Reading the logs\u2026", 12, false);
        reading.setTag("logs-reading");
        col.addView(reading);
        Thread t = new Thread(() -> {
            List<Logs.Entry> got;
            try {
                // (The newest Logs.KEEP of each type kept.)
                Logs.pruneAll();
                got = Logs.entries(Logs.ALL);
            } catch (Throwable ex) {
                got = new java.util.ArrayList<Logs.Entry>();
            }
            final List<Logs.Entry> every = got;
            app.runOnUiThread(() -> {
                if (!app.isFinishing()) fillWith(app, col, every);
            });
        }, "pulsekit-logs-read");
        t.setDaemon(true);
        t.start();
        lastRead = t;
    }

    static void fillWith(final MainActivity app, final LinearLayout col, final List<Logs.Entry> every) {
        col.removeAllViews();
        LinearLayout chips = app.row();
        String[] types = new String[Logs.TYPES.length + 1];
        types[0] = Logs.ALL;
        System.arraycopy(Logs.TYPES, 0, types, 1, Logs.TYPES.length);
        // (Every entry read once, counted by type: each type's chip read them all again, hundreds of files, the screen waiting.)
        final java.util.Map<String, Integer> counts = new java.util.HashMap<String, Integer>();
        for (Logs.Entry e : every) counts.merge(e.type, 1, Integer::sum);
        for (final String t : types) {
            // Each type with how many entries it has: "Program runs (12)".
            int count = Logs.ALL.equals(t) ? every.size() : counts.containsKey(t) ? counts.get(t) : 0;
            TextView chip = app.pill(t + " (" + count + ")", t.equals(type), v -> {
                type = t;
                remember(app, TYPE, t);
                fillWith(app, col, every);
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
        final List<Logs.Entry> entries = new java.util.ArrayList<Logs.Entry>();
        for (Logs.Entry e : every) if (Logs.ALL.equals(type) || type == null || type.equals(e.type)) entries.add(e);
        TextView state = app.text(entries.size() + " entries" + (Logs.on() ? "" : " \u2014 Logging is off (General settings > Logging on): only failed runs are written"), 12, false);
        state.setTag("logs-state");
        state.setPadding(0, app.dp(6), 0, app.dp(6));
        col.addView(state);
        LinearLayout buttons = app.row();
        TextView all = app.outline("Export all", false, v -> {
            if (entries.isEmpty()) app.setNow("No log entries to export");
            // (Written an entry at a time into the file picked: hundreds held as one text ran the phone out of memory.)
            else SaveText.saveStream(app, Logs.exportName(type), out -> Logs.write(entries, out));
        });
        all.setTag("logs-export-all");
        buttons.addView(all);
        // Zip all (Batches): every batch's log and files in one zip, a folder each.
        if (BatchLog.TYPE.equals(type)) {
            TextView zipAll = app.outline(BatchZip.ZIP_ALL, false, v -> BatchZip.ask(app, entries, "Batches.zip"));
            zipAll.setTag("logs-zip-all");
            buttons.addView(zipAll);
        }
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
    /** The entry's pictures and videos, in its order (name, where): Previous and Next of their previews. */
    static java.util.List<String[]> media = new java.util.ArrayList<String[]>();

    static java.util.List<String[]> mediaOf(java.util.Map<String, String> files) {
        java.util.List<String[]> out = new java.util.ArrayList<String[]>();
        for (java.util.Map.Entry<String, String> f : files.entrySet()) {
            int k = MediaDir.kind(f.getKey());
            if (k == MediaDir.PICTURE || k == MediaDir.VIDEO) out.add(new String[] {f.getKey(), f.getValue()});
        }
        return out;
    }

    /** The entry's files (name, where), and each file's mates: the files named on the same run line (its answer, its pictures). */
    static java.util.Map<String, String> entryFiles = new java.util.HashMap<String, String>();
    static java.util.Map<String, java.util.List<String>> mates = new java.util.HashMap<String, java.util.List<String>>();

    static java.util.Map<String, java.util.List<String>> matesOf(String shown, java.util.Map<String, String> files) {
        return LogTools.matesOf(shown, files);
    }

    /** The first mate of `name` of this kind (a text: MediaDir.TEXT or not a picture/video; else pictures and videos), after it on its line when there is one. */
    static String mate(String name, boolean text) {
        return LogTools.mate(name, text, mates, inputs);
    }

    /** The entry's input pictures and videos (a run line's sources: before its first " --> ", or alone on the line); the rest are outputs. */
    static java.util.Set<String> inputs = new java.util.HashSet<String>();
    /** The open batch log's text (Input image and Input text read its lines). */
    static String entryShown;

    static java.util.Set<String> inputsOf(String shown, java.util.Map<String, String> files) {
        return LogTools.inputsOf(shown, files);
    }

    /** Previous and Next for the preview of `name` among the entry's pictures and videos of its own side (inputs or outputs; null at the ends), and Text: its answer. */
    static Runnable[] nav(final MainActivity app, String name) {
        final boolean input = inputs.contains(name);
        java.util.List<String[]> side = new java.util.ArrayList<String[]>();
        for (String[] m : media) if (inputs.contains(m[0]) == input) side.add(m);
        int at = -1;
        for (int i = 0; i < side.size(); i++) if (side.get(i)[0].equals(name)) at = i;
        final String[] prev = at > 0 ? side.get(at - 1) : null, next = at >= 0 && at + 1 < side.size() ? side.get(at + 1) : null;
        final String text = mate(name, true);
        final String textAt = text == null ? null : entryFiles.get(text);
        // Input image: the picture this one was made from (this log, else another batch's); Input text: that picture's own text.
        // Input image and Input text: an autosend picture's only (made from another picture: SogniPedit's edit of it).
        final String source = name != null && name.toLowerCase(java.util.Locale.ROOT).contains("_autosend") ? LogTools.inputOf(entryShown, entryFiles, name) : null;
        Runnable inImage = null, inText = null;
        if (source != null) {
            inImage = () -> new Thread(() -> {
                String[] found = LogTools.findAnywhere(source, entryFiles, entryShown);
                app.runOnUiThread(() -> {
                    if (found == null) app.setNow(source + ": not found in the batch logs");
                    else preview(app, source, found[0]);
                });
            }, "pulsekit-input-image").start();
            inText = () -> new Thread(() -> {
                String[] t = LogTools.textOf(source, entryFiles, entryShown);
                app.runOnUiThread(() -> {
                    if (t == null || t[1] == null) app.setNow(source + ": its text not found in the batch logs");
                    else preview(app, t[0], t[1]);
                });
            }, "pulsekit-input-text").start();
        }
        if (prev == null && next == null && textAt == null && inImage == null) return null;
        // Img and Txt to Avatar editor: a picture and the text it was made from, as one profile (its thumbnail linked to the picture).
        final String picName = name;
        Runnable toEditor = textAt == null || MediaDir.kind(name) != MediaDir.PICTURE ? null : () -> imgTxtToEditor(app, picName, text, textAt);
        return new Runnable[] {prev == null ? null : () -> preview(app, prev[0], prev[1]), next == null ? null : () -> preview(app, next[0], next[1]),
            textAt == null ? null : () -> preview(app, text, textAt), inImage, inText, toEditor};
    }

    /**
     * Img and Txt to Avatar editor: the picture (where it is; not readable there: the shown one kept in the Avatar editor's folder)
     * and its text (read where the log has it) as a profile in the Avatar editor: the text's avatar and background parts, the
     * picture's thumbnail linked to it.
     */
    static void imgTxtToEditor(final MainActivity app, final String picName, final String textName, final String textAt) {
        final String picAt = picName.equals(previewed) ? previewedAt : entryFiles.get(picName);
        final byte[] shown = PictureOffer.shownBytes;
        app.setNow("Avatar editor: reading " + textName + "\u2026");
        new Thread(() -> {
            String text = null;
            for (int k = 0; k < 4 && text == null; k++) {
                try {
                    java.io.InputStream in = open(app, textName, textAt, k);
                    if (in != null) text = new String(readAll(in), java.nio.charset.StandardCharsets.UTF_8);
                } catch (Exception ex) {
                    // the next place
                }
            }
            String orig = picAt;
            boolean readable = orig != null && (orig.startsWith("content://") || new java.io.File(orig).isFile());
            if (!readable && shown != null) {
                try {
                    java.io.File keep = new java.io.File(new java.io.File(new java.io.File(app.getFilesDir(), "sogni"), "avatar-db"), "originals");
                    keep.mkdirs();
                    java.io.File to = new java.io.File(keep, picName.replaceAll("[\\\\/:*?\"<>|]", "_"));
                    java.nio.file.Files.write(to.toPath(), shown);
                    orig = to.getAbsolutePath();
                } catch (Exception ex) {
                    orig = null;
                }
            }
            final String t = text, o = orig;
            app.runOnUiThread(() -> {
                if (t == null) {
                    app.setNow(textName + ": not read (" + textAt + ")");
                    return;
                }
                AvatarEditorScreen.init(app);
                AvatarEditorScreen.show(app, imgTxtEntry(textName, t, o));
            });
        }, "pulsekit-img-txt").start();
    }

    /** The profile Img and Txt to Avatar editor makes: named by the text, its avatar and background parts, the picture its avatar's. */
    static AvatarDb.Entry imgTxtEntry(String textName, String text, String picture) {
        AvatarDb.Entry e = new AvatarDb.Entry();
        e.name = textName.replaceAll("(?i)\\.txt$", "").replaceFirst("^answer_", "");
        String av = AnswerParts.part(text, true);
        e.text.put("avatar", av.trim().isEmpty() ? text.trim() : av);
        String bg = AnswerParts.part(text, false);
        if (!bg.trim().isEmpty()) e.text.put("background", bg);
        if (picture != null) e.orig.put("avatar", picture);
        return e;
    }

    /**
     * A file a batch log names: its preview (Image preview, Video preview, Text preview), read where it is
     * (a picked folder's document, Download, a path) off the screen's thread.
     */
    static void preview(final MainActivity app, final String name, final String where) {
        previewed = name;
        previewedAt = where;
        app.setNow("Opening " + name + "\u2026");
        new Thread(() -> {
            byte[] data = null;
            String why = null;
            // What each try found (said when none opens it).
            final java.util.List<String> tried = new java.util.ArrayList<String>();
            // Tried in turn: its address, the address this run kept for it, Download's file of that name, the path,
            // Download's newest file of that name, then the phone's pictures and videos of that name (moved out of Download).
            // The folder this log's last file was found in, first (its other places only when it is not there).
            final Logs.Entry log = openEntry;
            near.set(log == null ? 0L : log.when);
            // Where it was opened from when not its own address (said: it may be another file of that name).
            String from = null;
            String addr = null;
            // An input picture is where the run read it: its own addresses only, no search.
            final boolean input = inputs.contains(name);
            for (int k = 0; k < TRIES.length && data == null; k++) {
                if (input && k >= 4) break;
                foundAddr.remove();
                // After its own addresses: the folder this log's last file of the same kind was found in (its other places only when it is not there).
                String[] h = hint;
                if (k == 2 && !input && h != null && hintFor == log && hintKind == MediaDir.kind(name)) {
                    try {
                        java.io.InputStream in = openHinted(app, name, h);
                        if (in != null) {
                            data = readAll(in);
                            addr = foundAddr.get();
                            from = "the folder its log's last file was found in";
                            break;
                        }
                    } catch (Exception ex) {
                        // (Not there now: the other places.)
                    }
                }
                found.remove();
                // A text (an answer, its avatar and background) is where Output folder and Output name put it (Move does not move
                // texts): its own address, the kept one and its path only, not looked for by its name (another batch's file).
                boolean media = MediaDir.kind(name) == MediaDir.PICTURE || MediaDir.kind(name) == MediaDir.VIDEO || MediaDir.kind(name) == MediaDir.SOUND;
                // (A name with its date and time in it, Random_Avatar_261227_202237_1.txt, is no other batch's: found by its name in
                // Download and its subfolders too, SogniChat's Output folder Download/Testit/Tekstit/27122026 among them.)
                if (!media && k >= 4 && k < 10 && !(k == 8 && stampedName(name))) continue;
                try {
                    java.io.InputStream in = open(app, name, where, k);
                    if (in == null) {
                        tried.add(TRIES[k] + ": not there");
                        continue;
                    }
                    data = readAll(in);
                    if (k > 0) addr = foundAddr.get();
                    if (k >= 4) from = TRIES[k].toLowerCase(java.util.Locale.ROOT);
                    // Found by a folder search: that folder first for the log's next files of its kind.
                    String[] at = found.get();
                    if (at != null) {
                        hint = at;
                        hintFor = log;
                        hintKind = MediaDir.kind(name);
                    }
                } catch (Exception ex) {
                    if (why == null) why = ex.getMessage();
                    // ("Failed to determine if ... is child of ...: java.io.FileNotFoundException: Missing file": the file is gone from its
                    // folder, said as not found; it was said "there but could not be read".)
                    String m = String.valueOf(ex.getMessage());
                    boolean gone = ex instanceof java.io.FileNotFoundException || m.contains("FileNotFoundException") || m.contains("Missing file")
                        || ex.getCause() instanceof java.io.FileNotFoundException;
                    tried.add(TRIES[k] + ": " + (ex instanceof SecurityException ? "no permission (" + ex.getMessage() + ")" : gone ? "not found (" + ex.getMessage() + ")" : ex.toString()));
                }
            }
            // Its address a picked folder's document that cannot be opened (a malformed or old address: "Missing file" while the
            // file is there): looked for by its name in that picked folder and its subfolders, and the log's address rewritten.
            if (data == null && !input && where != null && where.startsWith("content:") && where.contains("/tree/")) {
                try {
                    int d = where.indexOf("/document/");
                    String treeOnly = d > 0 ? where.substring(0, d) : where;
                    foundAddr.remove();
                    found.remove();
                    java.io.InputStream in = openIn(app, treeOnly, name);
                    if (in != null) {
                        data = readAll(in);
                        addr = foundAddr.get();
                        String[] at = found.get();
                        if (at != null) {
                            hint = at;
                            hintFor = log;
                            hintKind = MediaDir.kind(name);
                        }
                    } else tried.add("Its folder, by its name: not there");
                } catch (Exception ex) {
                    tried.add("Its folder, by its name: " + ex);
                }
            }
            final byte[] got = data;
            final String failed = why;
            final String foundBy = from;
            // Found somewhere else than its own address: the batch log's line for it says where now (opened there at once next time).
            if (data != null && addr != null && !addr.equals(where) && log != null) relocate(log, name, addr);
            final String now = addr != null ? addr : where;
            app.runOnUiThread(() -> {
                if (got != null && name.equals(previewed)) previewedAt = now;
                if (got == null) {
                    // A video's picture (its batch log's input, a copy gone after the run): the film entry's picture it was made from.
                    final Logs.Entry fe = MediaDir.kind(name) == MediaDir.PICTURE ? Logs.filmOfPicture(name) : null;
                    if (fe != null) {
                        filmPicture(app, fe);
                        return;
                    }
                    app.setNow("Could not open " + name + " (" + (failed == null ? "it is gone from " + where : failed) + ")");
                    cannotOpen(app, name, where, tried);
                    return;
                }
                show(app, name, got);
                if (foundBy != null) app.setNow("Its own address is gone: " + name + " opened from " + foundBy + " (by its name: if it does not match, it is another file of that name)");
            });
        }, "pulsekit-log-preview").start();
    }

    /**
     * The folder the batch log's last file was found in by a folder search (Pick folder, the Move folders,
     * Download's subfolders): the next file of that log (Next, Previous) looked for there first, the other places
     * only when it is not there. {"tree", the picked folder, the folder's document} or {"dir", its path}.
     */
    static volatile String[] hint;
    /** The log the hint is for, and the kind of file found there (a picture's folder not searched for a text). */
    static volatile Object hintFor;
    static volatile int hintKind;
    /** Where this thread's search found its file (the hint after it opens). */
    static final ThreadLocal<String[]> found = new ThreadLocal<String[]>();

    /** Where this thread's lookup opened its file (an address or a path): the batch log's line for it updated, no search next time. */
    static final ThreadLocal<String> foundAddr = new ThreadLocal<String>();

    static java.io.InputStream in(MainActivity app, android.net.Uri u) throws Exception {
        java.io.InputStream s = app.getContentResolver().openInputStream(u);
        if (s != null) foundAddr.set(u.toString());
        return s;
    }

    static java.io.InputStream in(java.io.File f) throws Exception {
        java.io.InputStream s = new java.io.FileInputStream(f);
        foundAddr.set(f.getAbsolutePath());
        return s;
    }

    static java.io.InputStream fromTree(MainActivity app, android.net.Uri tree, String doc) throws Exception {
        int slash = doc.lastIndexOf('/');
        found.set(new String[] {"tree", tree.toString(), slash > 0 ? doc.substring(0, slash) : android.provider.DocumentsContract.getTreeDocumentId(tree)});
        return in(app, android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, doc));
    }

    static java.io.InputStream fromFile(java.io.File f) throws Exception {
        found.set(new String[] {"dir", f.getParent()});
        return in(f);
    }

    /** The file (or a copy of its name) in the hint's folder only (not its subfolders: fast), or null. */
    static java.io.InputStream openHinted(MainActivity app, String name, String[] h) throws Exception {
        for (int pass = 0; pass < 2; pass++) {
            java.util.function.Predicate<String> takes = named(name, pass == 1);
            if ("tree".equals(h[0])) {
                android.net.Uri tree = android.net.Uri.parse(h[1]);
                java.util.List<String[]> kids = new java.util.ArrayList<String[]>();
                MidiFolder.listKids(app, takes, tree, h[2], "", false, kids, 0);
                if (!kids.isEmpty()) return fromTree(app, tree, kids.get(kids.size() - 1)[0]);
            } else {
                java.io.File[] all = new java.io.File(h[1]).listFiles();
                java.io.File best = null;
                if (all != null) for (java.io.File f : all) if (f.isFile() && takes.test(f.getName()) && (best == null || closer(f.lastModified(), best.lastModified()))) best = f;
                if (best != null) return fromFile(best);
            }
        }
        return null;
    }

    static byte[] readAll(java.io.InputStream in) throws java.io.IOException {
        try {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        } finally {
            in.close();
        }
    }

    /** The batch log `e`'s file `name` is at `addr` now: its hidden line rewritten, and the open log's lists (Next, Previous) too. */
    static void relocate(Logs.Entry e, String name, String addr) {
        synchronized (LogsScreen.class) {
            try {
                String text = new String(java.nio.file.Files.readAllBytes(e.file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
                String mark = BatchLog.FILE_MARK + name + "\t";
                StringBuilder out = new StringBuilder();
                boolean changed = false;
                for (String line : text.split("\n", -1)) {
                    if (line.startsWith(mark)) {
                        line = mark + addr;
                        changed = true;
                    }
                    out.append(line).append('\n');
                }
                String t = out.substring(0, out.length() - 1);
                if (changed) java.nio.file.Files.write(e.file.toPath(), t.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (Exception ignored) {
                // (searched again next time)
            }
            if (e == openEntry) {
                if (openFiles != null) openFiles.put(name, addr);
                if (entryFiles != null && entryFiles != openFiles) try {
                    entryFiles.put(name, addr);
                } catch (Exception ignored) {
                    // (a fixed map)
                }
                for (String[] m : media) if (m[0].equals(name)) m[1] = addr;
            }
        }
    }

    /** An action text's name ("Testi_76_Action12.txt") and its colour in the batch log. */
    static final String ACTION_NAME = "(?i).*_Action\\d*\\.txt$";
    static final int ACTION_AMBER = 0xFFFFB74D;

    /** The open batch log's files (name -> where): its names' taps read it, so an address found is used at once. */
    static java.util.Map<String, String> openFiles;

    /** The open batch log's texts before and after `name` ({previous, next}; null at the ends), or null when it has no other text. */
    static String[] textsAround(String name) {
        java.util.Map<String, String> files = openFiles != null && !openFiles.isEmpty() ? openFiles : entryFiles;
        if (files == null || name == null) return null;
        java.util.List<String> texts = new java.util.ArrayList<String>();
        for (String n : files.keySet()) if (n.toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) texts.add(n);
        int at = texts.indexOf(name);
        if (at < 0 || texts.size() < 2) return null;
        return new String[] {at > 0 ? texts.get(at - 1) : null, at + 1 < texts.size() ? texts.get(at + 1) : null};
    }

    /** Entity selector: an avatar text's sections and fields, each with a checkbox (unticked: out of the text). */
    static final String ENTITY_SELECTOR = LogTools.ENTITY_SELECTOR, RENDER = LogTools.RENDER;
    /** A batch log entry's and a group section's button: its avatar data in the Avatar editor. */
    static final String AVATAR_EDITOR = "Avatar editor";
    /** The batch log's Randomize button (shorter: the buttons fit a row). */
    static final String RANDOM = "Random";
    static AlertDialog entityDialog;

    /** A text's entities: {first line, line after its last, 1 for a heading (its whole section) else 0}, and their names. */
    static java.util.List<int[]> entities(String[] lines, java.util.List<String> names) {
        return LogTools.entities(lines, names);
    }

    /** `text` without the entities whose numbers are in `off`. */
    static String withoutEntities(String text, java.util.Set<Integer> off) {
        return LogTools.withoutEntities(text, off);
    }

    /** The Entity selector window: each section and field with a checkbox; a change puts the text in `t` at once. */
    static void entitySelector(final MainActivity app, final String base, final java.util.Set<Integer> off, final android.widget.EditText t) {
        java.util.List<String> names = new java.util.ArrayList<String>();
        java.util.List<int[]> es = entities(base.split("\n", -1), names);
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        if (es.isEmpty()) col.addView(app.text("No sections or fields in this text.", 13, false));
        for (int k = 0; k < es.size(); k++) {
            final int n = k;
            android.widget.CheckBox c = new android.widget.CheckBox(app);
            c.setText(names.get(k));
            c.setTag("entity:" + names.get(k));
            c.setChecked(!off.contains(k));
            c.setTypeface(null, es.get(k)[2] == 1 ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            c.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = es.get(k)[2] == 1 ? 0 : app.dp(20);
            c.setOnCheckedChangeListener((b, on) -> {
                if (on) off.remove(n);
                else off.add(n);
                t.setText(withoutEntities(base, off));
            });
            col.addView(c, lp);
        }
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        entityDialog = new AlertDialog.Builder(app).setTitle(ENTITY_SELECTOR).setView(sv).setPositiveButton("Close", null).show();
    }

    /** Render: a test render of the avatar text by SogniPadd with its Params as they are (off the screen; Picture ready when it is made). */
    /** Copy and Export's question shown last (the tests). */
    static AlertDialog filmTakeAsk;

    /** Copy or Export: a film script entry with both versions asks which (the script, with her appearance, or both); else the entry. */
    static void filmChoice(final MainActivity app, final Logs.Entry e, final String text, final String shown, String what, final java.util.function.Consumer<String> take) {
        if (!Logs.FILMS.equals(e.type) || !Logs.bothVersions(text)) {
            take.accept(shown);
            return;
        }
        filmTakeAsk = new AlertDialog.Builder(app).setTitle(what + ": which version?")
            .setItems(Logs.filmTakes(text), (d, which) -> take.accept(Logs.filmTake(text, which)))
            .setNegativeButton("Cancel", null).show();
    }

    /** A film script's Render: the program it runs. */
    static final String FILM_RENDERER = "SogniTextVideo.java";
    /** Render's question shown last (the tests). */
    static AlertDialog filmAsk;

    /** A film script's Render: asked how long the video is (SogniTextVideo: 5 to 15 s) and which version, then run. */
    static void filmRender(final MainActivity app, final Logs.Entry e, final String text) {
        final boolean both = !Logs.scriptWithLookOf(text).isEmpty();
        final int y = entryScroll == null ? 0 : entryScroll.getScrollY();
        final Runnable gone = openDeleted == null ? () -> {} : openDeleted;
        // Video ready closed: this entry opened again, scrolled where it was.
        askRender(app, e, "Film_script_" + e.file.getName().replaceAll("\\.[^.]*$", ""), both ? null : Logs.scriptOf(text), both ? text : null, () -> {
            refreshY = y;
            open(app, e, gone);
        });
    }

    /**
     * Render's question: the video's length and, for an entry with both versions (`entryText`), which one; `script` the text
     * otherwise. Then SogniTextVideo runs; `reopen` when its Video ready closes.
     */
    static void askRender(final MainActivity app, final Logs.Entry e, final String label, final String script, final String entryText, final Runnable reopen) {
        LinearLayout in = app.col();
        in.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        in.addView(app.text("Length of the video (seconds)", 13, false));
        final android.widget.Spinner secs = new android.widget.Spinner(app);
        secs.setTag("film-render-seconds");
        secs.setAdapter(new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_dropdown_item, ProgramParams.FILM_RENDER_SECONDS));
        secs.setSelection(5);
        in.addView(secs);
        final android.widget.Spinner version = new android.widget.Spinner(app);
        version.setTag("film-render-version");
        version.setAdapter(new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_dropdown_item, ProgramParams.FILM_VERSIONS));
        if (entryText != null) {
            in.addView(app.text("Version", 13, false));
            in.addView(version);
        }
        filmAsk = new AlertDialog.Builder(app).setTitle("Render with SogniTextVideo").setView(in)
            .setPositiveButton("Render", (d, w) -> {
                final String sec = ProgramParams.FILM_RENDER_SECONDS[Math.max(0, secs.getSelectedItemPosition())];
                final Runnable go = () -> {
                    ReadyBack.afterVideoClose = reopen;
                    if (entry != null) entry.dismiss();
                    if (filmEditor != null) filmEditor.dismiss();
                };
                if (entryText != null && version.getSelectedItemPosition() == 2) {
                    // With her appearance + custom prompt: the prompt asked (the one used last in it).
                    askFilmPrompt(app, custom -> {
                        go.run();
                        renderFilm(app, e, label, Logs.filmVersion(entryText, 2, custom), sec);
                    });
                    return;
                }
                go.run();
                renderFilm(app, e, label, entryText == null ? script : Logs.filmVersion(entryText, version.getSelectedItemPosition(), null), sec);
            })
            .setNegativeButton("Cancel", null).show();
    }

    /** SogniTextVideo on `t`, the video made linked to the entry (its name and where it is) and the table's row. */
    static void renderFilm(MainActivity app, Logs.Entry e, String label, final String t, String secs) {
        ReadyBack.onVideoMade = (name, where) -> new Thread(() -> Logs.linkVideo(e, t, name, where, FILM_RENDERER), "pulsekit-film-video").start();
        if (app.pyJav != null) app.pyJav.pkTestRender(label, t, FILM_RENDERER, "--duration", secs);
    }

    /** The custom prompt's question shown last (the tests). */
    static AlertDialog filmPromptAsk;

    /** Her appearance + custom prompt: the prompt asked (the one used last in it), kept for next time, then `then`. */
    static void askFilmPrompt(final MainActivity app, final java.util.function.Consumer<String> then) {
        final android.widget.EditText area = new android.widget.EditText(app);
        area.setTag("film-custom-prompt");
        area.setText(Logs.filmPrompt());
        area.setHint("The prompt after her appearance, e.g. she turns slowly to the camera and smiles");
        area.setMinLines(4);
        area.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        area.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        LinearLayout in = app.col();
        in.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        in.addView(app.text("Her appearance comes first, then this prompt.", 12, false));
        in.addView(area);
        filmPromptAsk = new AlertDialog.Builder(app).setTitle("Custom prompt").setView(in)
            .setPositiveButton("OK", (d, w) -> {
                String p = area.getText().toString().trim();
                new Thread(() -> Logs.keepFilmPrompt(p), "pulsekit-film-prompt").start();
                then.accept(p);
            })
            .setNegativeButton("Cancel", null).show();
    }

    /** Reference's version question shown last (the tests). */
    static AlertDialog filmRefAsk;

    /**
     * Reference: the entry's picture (the avatar rendered from the same answer) and a version of its text (with her appearance +
     * a custom prompt asked) to a program that takes pictures, as Process as a reference does: its Params open with them in.
     */
    static void filmReference(final MainActivity app, final Logs.Entry e, final String text) {
        final String[] pic = Logs.pictureOf(text);
        if (pic == null) {
            app.setNow("Reference: this entry has no picture (its avatar was not rendered with Auto render)");
            return;
        }
        final String[] versions = Logs.bothVersions(text) ? ProgramParams.FILM_VERSIONS : new String[] {ProgramParams.FILM_VERSIONS[0]};
        filmRefAsk = new AlertDialog.Builder(app).setTitle("Reference: which prompt?").setItems(versions, (d, which) -> {
            java.util.function.Consumer<String> send = prompt -> {
                app.setNow("Reading " + pic[0] + "\u2026");
                new Thread(() -> {
                    byte[] b = BatchZip.read(app, pic[0], pic[1]);
                    if (b == null) try {
                        java.io.InputStream in = open(app, pic[0], pic[1], 7);
                        if (in != null) b = readAll(in);
                    } catch (Exception ignored) {
                        // said below
                    }
                    final byte[] got = b;
                    app.runOnUiThread(() -> {
                        if (got == null) {
                            app.setNow("Reference: " + pic[0] + " was not found (tap its name in the entry to look for it)");
                            return;
                        }
                        ProcessRefDialog.openWithPrompt(app, pic[0], got, prompt, entry, () -> open(app, e, openDeleted == null ? () -> {} : openDeleted), "Return to the film script");
                    });
                }, "pulsekit-film-reference").start();
            };
            if (which == 2) askFilmPrompt(app, custom -> send.accept(Logs.filmVersion(text, 2, custom)));
            else send.accept(Logs.filmVersion(text, which, null));
        }).setNegativeButton("Cancel", null).show();
    }

    /** The film script editor shown last, and Edit's question (the tests). */
    static AlertDialog filmEditor, filmEditAsk;

    /** Edit: which version first (an entry with both), then the editor. */
    static void filmEditAsk(final MainActivity app, final Logs.Entry e, final String text) {
        if (!Logs.bothVersions(text)) {
            filmEdit(app, e, 0, Logs.scriptOf(text));
            return;
        }
        filmEditAsk = new AlertDialog.Builder(app).setTitle("Edit: which version?")
            .setItems(Logs.filmEdits(text), (d, which) -> filmEdit(app, e, which, which == 2 ? Logs.appearanceOf(text) : which == 1 ? Logs.scriptWithLookOf(text) : Logs.scriptOf(text)))
            .setNegativeButton("Cancel", null).show();
    }

    /** The film script editor: the script editable; Save (this entry and the table), Save as (a new entry), Render (SogniTextVideo). */
    static void filmEdit(final MainActivity app, final Logs.Entry e, final int which, String script) {
        LinearLayout in = app.col();
        in.setPadding(app.dp(12), app.dp(4), app.dp(12), 0);
        final android.widget.EditText area = new android.widget.EditText(app);
        area.setTag("film-edit-text");
        area.setText(script);
        area.setMinLines(10);
        area.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        area.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        LinearLayout buttons = app.row();
        final java.util.function.Consumer<java.util.function.Supplier<String>> saveWith = work -> new Thread(() -> {
            String said;
            try {
                said = work.get();
            } catch (Throwable ex) {
                said = "Could not save: " + ex.getMessage();
            }
            filmEditSaid = said;
            final String s2 = said;
            app.runOnUiThread(() -> app.setNow(s2));
        }, "pulsekit-film-save").start();
        TextView save = app.outline("Save", false, v -> saveWith.accept(() -> {
            try {
                return Logs.saveFilm(e, which, area.getText().toString());
            } catch (Exception ex) {
                return "Could not save: " + ex.getMessage();
            }
        }));
        save.setTag("film-edit-save");
        // Save as: into which group (the Film script table's, or New group…: its name asked, then made).
        TextView saveAs = app.outline("Save as", false, v -> {
            final java.util.List<String> groups = Logs.filmGroups();
            final java.util.List<String> items = new java.util.ArrayList<String>(groups);
            items.add(Logs.NEW_GROUP);
            filmGroupAsk = new AlertDialog.Builder(app).setTitle("Save as: into which group?").setItems(items.toArray(new String[0]), (d, w) -> {
                final String text = area.getText().toString();
                if (w < groups.size()) {
                    final String g = groups.get(w);
                    saveWith.accept(() -> Logs.saveFilmAs(e, which, text, g));
                    return;
                }
                final android.widget.EditText name = new android.widget.EditText(app);
                name.setTag("film-new-group");
                name.setHint("The new group's name");
                name.setSingleLine(true);
                filmNewGroup = new AlertDialog.Builder(app).setTitle(Logs.NEW_GROUP).setView(name)
                    .setPositiveButton("Make and save", (d2, w2) -> {
                        final String g = name.getText().toString().trim();
                        if (g.isEmpty()) {
                            app.setNow("Save as: the group needs a name");
                            return;
                        }
                        saveWith.accept(() -> Logs.saveFilmAs(e, which, text, g));
                    })
                    .setNegativeButton("Cancel", null).show();
            }).setNegativeButton("Cancel", null).show();
        });
        saveAs.setTag("film-edit-save-as");
        // Copy: the text as it is in the editor.
        TextView copy = app.outline("Copy", false, v -> {
            android.content.ClipboardManager clips = (android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            clips.setPrimaryClip(android.content.ClipData.newPlainText("Pulsekit film script", area.getText().toString()));
            app.setNow("Copied " + area.getText().length() + " characters");
        });
        copy.setTag("film-edit-copy");
        TextView render = app.outline("Render", false, v -> {
            final String now = area.getText().toString();
            askRender(app, e, "Film_script_" + e.file.getName().replaceAll("\\.[^.]*$", "") + "_edited", now, null, () -> filmEdit(app, e, which, now));
        });
        render.setTag("film-edit-render");
        for (TextView b : new TextView[] {save, saveAs, copy, render}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = app.dp(8);
            buttons.addView(b, lp);
        }
        in.addView(buttons);
        in.addView(area, new LinearLayout.LayoutParams(-1, -2));
        ScrollView sv = new ScrollView(app);
        sv.addView(in);
        if (filmEditor != null && filmEditor.isShowing()) filmEditor.dismiss();
        filmEditor = new AlertDialog.Builder(app).setTitle(which == 2 ? "Edit her appearance" : "Edit film script" + (which == 1 ? " (with her appearance)" : "")).setView(sv)
            .setNegativeButton("Close", null).show();
    }

    /** Save as's group question and New group's name, shown last (the tests). */
    static AlertDialog filmGroupAsk, filmNewGroup;

    /** What Save or Save as said last (the tests). */
    static volatile String filmEditSaid;

    static void testRender(MainActivity app, String name, String text) {
        if (text == null || text.trim().isEmpty()) {
            app.setNow("Nothing to render: the text is empty");
            return;
        }
        if (app.pyJav == null) return;
        app.pyJav.pkTestRender(name == null ? "Avatar" : name, text);
    }

    /** Randomize's window shown last, the texts it drew from, and what Create made (the tests). */
    static AlertDialog randomDialog;
    static java.util.List<java.util.Map<String, String>> randomTexts;
    static String randomMade;

    /**
     * Randomize: random texts of the batch (its avatar files, else its answers' avatar parts) read off the screen's thread; a window
     * of their properties (Skin, Eyes, Hair...) with checkboxes; Create: a character of the ticked ones, each from a random text,
     * saved as Random_Avatar<n>.txt and opened in Text preview.
     */
    static void randomize(final MainActivity app, final java.util.Map<String, String> files) {
        final java.util.List<String> avatars = new java.util.ArrayList<String>(), answers = new java.util.ArrayList<String>();
        for (String n : files.keySet()) {
            if (!n.toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) continue;
            if (n.matches("(?i).*_Avatar\\d*\\.txt$")) avatars.add(n);
            else if (!n.matches("(?i).*_(Background|Action)\\d*\\.txt$")) answers.add(n);
        }
        final boolean fromAvatars = !avatars.isEmpty();
        final java.util.List<String> pool = fromAvatars ? avatars : answers;
        if (pool.isEmpty()) {
            app.setNow("Randomize: no texts in this batch");
            return;
        }
        java.util.Collections.shuffle(pool);
        app.setNow("Randomize: reading " + Math.min(RandomTraits.DRAWN, pool.size()) + " random texts\u2026");
        new Thread(() -> {
            final java.util.List<java.util.Map<String, String>> texts = new java.util.ArrayList<java.util.Map<String, String>>();
            for (String n : pool) {
                if (texts.size() >= RandomTraits.DRAWN) break;
                byte[] b = BatchZip.read(app, n, files.get(n));
                if (b == null) continue;
                String t = new String(b, java.nio.charset.StandardCharsets.UTF_8);
                java.util.Map<String, String> props = RandomTraits.properties(fromAvatars ? t : AnswerParts.part(t, true));
                if (!props.isEmpty()) texts.add(props);
            }
            app.runOnUiThread(() -> randomWindow(app, texts));
        }, "pulsekit-randomize").start();
    }

    /** Randomize's window: each property (how many texts have it) with a checkbox; Create makes the character. */
    static void randomWindow(final MainActivity app, final java.util.List<java.util.Map<String, String>> texts) {
        randomTexts = texts;
        if (texts.isEmpty()) {
            app.setNow("Randomize: none of the batch's texts could be read");
            return;
        }
        final java.util.List<Object[]> choices = RandomTraits.choices(texts);
        loadRandomOff(app);
        java.util.List<String> names = new java.util.ArrayList<String>();
        java.util.List<String> labels = new java.util.ArrayList<String>();
        for (Object[] c : choices) {
            names.add((String) c[0]);
            labels.add(c[0] + "  (" + c[1] + ")");
        }
        seenRandom(app, names);
        final java.util.List<android.widget.CheckBox> boxes = new java.util.ArrayList<android.widget.CheckBox>();
        ScrollView sv = randomList(app, "From " + texts.size() + " random text" + (texts.size() == 1 ? "" : "s") + " of this batch: each ticked property from one of them, picked at random.", names, labels, boxes);
        randomDialog = new AlertDialog.Builder(app).setTitle(RandomTraits.BUTTON).setView(sv).setNegativeButton("Close", (d, w) -> keepRandomOff(app, names, boxes))
            .setPositiveButton(RandomTraits.CREATE, (d, w) -> {
                keepRandomOff(app, names, boxes);
                java.util.List<String> chosen = new java.util.ArrayList<String>();
                for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isChecked()) chosen.add(names.get(i));
                randomCreate(app, texts, chosen);
            }).show();
    }

    /** The properties left out (unticked), and the ones seen in Randomize: kept for the next Randomize and Random avatar's Configure. */
    static final String RANDOM_OFF_KEY = "pk-random-off", RANDOM_SEEN_KEY = "pk-random-seen";

    static void loadRandomOff(MainActivity app) {
        String off = app.getSharedPreferences(MainActivity.UI_PREFS, 0).getString(RANDOM_OFF_KEY, "");
        RandomTraits.OFF.clear();
        for (String n : off.split("\n")) if (!n.isEmpty()) RandomTraits.OFF.add(n);
    }

    static void keepRandomOff(MainActivity app, java.util.List<String> names, java.util.List<android.widget.CheckBox> boxes) {
        loadRandomOff(app);
        for (int i = 0; i < names.size() && i < boxes.size(); i++) {
            if (boxes.get(i).isChecked()) RandomTraits.OFF.remove(names.get(i));
            else RandomTraits.OFF.add(names.get(i));
        }
        StringBuilder sb = new StringBuilder();
        for (String n : new java.util.TreeSet<String>(RandomTraits.OFF)) sb.append(n).append('\n');
        app.getSharedPreferences(MainActivity.UI_PREFS, 0).edit().putString(RANDOM_OFF_KEY, sb.toString()).apply();
    }

    static void seenRandom(MainActivity app, java.util.List<String> names) {
        android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<String>();
        for (String n : prefs.getString(RANDOM_SEEN_KEY, "").split("\n")) if (!n.isEmpty()) seen.add(n);
        seen.addAll(names);
        StringBuilder sb = new StringBuilder();
        for (String n : seen) sb.append(n).append('\n');
        prefs.edit().putString(RANDOM_SEEN_KEY, sb.toString()).apply();
    }

    /** The checkbox list (each ticked unless left out before) under a line, with Uncheck all / Check all at its top. */
    static ScrollView randomList(MainActivity app, String about, java.util.List<String> names, java.util.List<String> labels, final java.util.List<android.widget.CheckBox> boxes) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        col.addView(app.text(about, 12, false));
        final TextView all = app.outline("Uncheck all", false, null);
        all.setTag("random:all");
        col.addView(all);
        for (int i = 0; i < names.size(); i++) {
            android.widget.CheckBox box = new android.widget.CheckBox(app);
            box.setText(labels.get(i));
            box.setTag("random:" + names.get(i));
            box.setChecked(!RandomTraits.OFF.contains(names.get(i)));
            boxes.add(box);
            col.addView(box);
        }
        all.setOnClickListener(v -> {
            boolean any = false;
            for (android.widget.CheckBox b : boxes) any |= b.isChecked();
            for (android.widget.CheckBox b : boxes) b.setChecked(!any);
            all.setText(any ? "Check all" : "Uncheck all");
        });
        boolean any = false;
        for (android.widget.CheckBox b : boxes) any |= b.isChecked();
        all.setText(any ? "Uncheck all" : "Check all");
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        return sv;
    }

    /** Random avatar's Configure (SogniChat's Avatar tab): the properties (common ones and those Randomize found), ticks kept. */
    static AlertDialog randomConfigure;

    static void configureRandom(MainActivity app) {
        loadRandomOff(app);
        java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<String>(java.util.Arrays.asList(RandomTraits.COMMON));
        for (String n : app.getSharedPreferences(MainActivity.UI_PREFS, 0).getString(RANDOM_SEEN_KEY, "").split("\n")) if (!n.isEmpty()) seen.add(n);
        final java.util.List<String> names = new java.util.ArrayList<String>(seen);
        final java.util.List<android.widget.CheckBox> boxes = new java.util.ArrayList<android.widget.CheckBox>();
        ScrollView sv = randomList(app, "Random avatar: after every " + RandomTraits.EVERY + " avatar texts, a character with each ticked property from one of them.", names, names, boxes);
        randomConfigure = new AlertDialog.Builder(app).setTitle("Random avatar \u00b7 Configure").setView(sv)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("OK", (d, w) -> keepRandomOff(app, names, boxes)).show();
    }

    /** Create: the character saved (Random_Avatar<n>.txt in Download) and opened in Text preview, as an avatar file is. */
    static void randomCreate(MainActivity app, java.util.List<java.util.Map<String, String>> texts, java.util.List<String> chosen) {
        if (chosen.isEmpty()) {
            app.setNow("Randomize: no property ticked");
            return;
        }
        String made = RandomTraits.create(texts, chosen, new java.util.Random());
        randomMade = made;
        String name = AnswerParts.fileName("Random", "Avatar");
        String got = ArtJava.publish(app, name, made.getBytes(java.nio.charset.StandardCharsets.UTF_8), null);
        String where = got == null ? null : ArtJava.SAVED.get(got) != null ? ArtJava.SAVED.get(got) : got;
        app.setNow(got == null ? "Randomize: made, but could not be saved (Save as)" : "Randomize: " + name + " saved in " + (got.contains("/") ? got.substring(0, got.lastIndexOf('/')) : "Download"));
        previewed = name;
        previewedAt = where;
        textEditor(app, "Text preview: " + name, name, made, where, true);
    }

    /** Text preview's 🔍 window and its Add to word list shown last (the tests). */
    static AlertDialog textFind, wordListPick;
    static volatile String textFindSaid;

    /** 🔍 in a Text preview: the word typed found (case aside), the find selected and scrolled to; Next the next one; Add to word list. */
    static void findInText(final MainActivity app, final android.widget.EditText t) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        final android.widget.EditText what = new android.widget.EditText(app);
        what.setSingleLine(true);
        what.setHint("Word to find");
        what.setTag("text-find-field");
        // (A word selected in the text is looked for first.)
        int a = t.getSelectionStart(), b = t.getSelectionEnd();
        if (a >= 0 && b > a) what.setText(t.getText().subSequence(a, b));
        col.addView(what, new LinearLayout.LayoutParams(-1, -2));
        final TextView said = app.text("", 12, false);
        said.setTag("text-find-said");
        col.addView(said);
        final TextView add = app.outline("Add to word list", false, null);
        add.setTag("text-find-add");
        add.setVisibility(android.view.View.GONE);
        col.addView(add);
        final int[] from = {0};
        final Runnable next = () -> {
            String w = what.getText().toString().trim();
            String text = t.getText().toString();
            if (w.isEmpty()) return;
            String low = text.toLowerCase(java.util.Locale.ROOT), lw = w.toLowerCase(java.util.Locale.ROOT);
            int at = low.indexOf(lw, from[0]);
            if (at < 0 && from[0] > 0) at = low.indexOf(lw);
            int count = 0;
            for (int k = low.indexOf(lw); k >= 0; k = low.indexOf(lw, k + lw.length())) count++;
            if (at < 0) {
                textFindSaid = "\"" + w + "\" not found";
                add.setVisibility(android.view.View.GONE);
            } else {
                t.requestFocus();
                t.setSelection(at, at + w.length());
                from[0] = at + w.length();
                textFindSaid = "\"" + w + "\": " + count + (count == 1 ? " find" : " finds");
                add.setVisibility(android.view.View.VISIBLE);
            }
            said.setText(textFindSaid);
        };
        add.setOnClickListener(v -> addToWordList(app, what.getText().toString().trim()));
        textFind = new AlertDialog.Builder(app).setTitle("Find").setView(col)
            .setPositiveButton("Find / Next", null)
            .setNegativeButton("Close", null).create();
        textFind.setOnShowListener(d -> textFind.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> next.run()));
        // (At the top: the text and its find stay in view under it.)
        if (textFind.getWindow() != null) textFind.getWindow().setGravity(android.view.Gravity.TOP);
        textFind.show();
    }

    /** Add to word list: the word into a list picked (File > Word lists'), or a new list named here. */
    /** Text preview's buttons: the part editors' short names, Excl and 📖. */
    static final String SHORT_AVATAR = "Avatar", SHORT_BACKGROUND = "Background", SHORT_ACTION = "Action", EXCL = "Excl", BOOK = "\uD83D\uDCD6";
    static final String EXCL_SENTENCE = "Remove the whole sentence", EXCL_END = "Remove it and the rest of its sentence";
    /** Excl's and 📖's questions shown last, and what they said (the tests). */
    static AlertDialog exclAsk, bookAsk, bookGroupAsk;
    static volatile String exclSaid = "";

    /** The text selected in `t` (trimmed), or "". */
    static String selected(android.widget.EditText t) {
        int a = Math.max(0, Math.min(t.getSelectionStart(), t.getSelectionEnd())), b = Math.max(t.getSelectionStart(), t.getSelectionEnd());
        if (b <= a || b > t.length()) return "";
        return t.getText().subSequence(a, b).toString().replaceAll("\\s+", " ").trim();
    }

    /** Excl: the selected text into Auto-exclude's list, asked first: the whole sentence left out, or from there to its end. */
    static void excludeSelected(final MainActivity app, final String text) {
        if (text.isEmpty()) {
            exclSaid = "Select the text to exclude first";
            android.widget.Toast.makeText(app, exclSaid, 0).show();
            return;
        }
        exclAsk = new AlertDialog.Builder(app).setTitle("Exclude \"" + (text.length() > 60 ? text.substring(0, 60) + "\u2026" : text) + "\"")
            .setItems(new String[] {EXCL_SENTENCE, EXCL_END}, (d, w) -> {
                String item = w == 0 ? text : text + "=";
                boolean there = false;
                for (String x : TextReady.ADDED_WORDS) there |= x.equalsIgnoreCase(item);
                if (!there) {
                    TextReady.ADDED_WORDS.add(item);
                    PyJavParams.saveWordEdits(app);
                }
                exclSaid = there ? "\"" + text + "\" is in the excluded list already"
                    : "Excluded: \"" + text + "\" (" + (w == 0 ? "its whole sentence" : "it and the rest of its sentence") + " left out from now on)";
                app.setNow(exclSaid);
                android.widget.Toast.makeText(app, exclSaid, 0).show();
            }).setNegativeButton("Cancel", null).show();
    }

    /** 📖: the selected text into a word list: the list, then its synonym group (or a new one, or a word of its own). */
    static void toWordList(final MainActivity app, final String text) {
        toWordList(app, text, -1);
    }

    /** As toWordList(app, text), only the lists of Word lists' tab `tab` (-1: every list); a new list made in that tab. */
    static void toWordList(final MainActivity app, final String text, final int tab) {
        if (text.isEmpty()) {
            exclSaid = "Select the text to add first";
            android.widget.Toast.makeText(app, exclSaid, 0).show();
            return;
        }
        final java.util.List<String> names = tab < 0 ? WordLists.names() : WordLists.namesIn(tab);
        final java.util.List<String> items = new java.util.ArrayList<String>(names);
        items.add("New list\u2026");
        bookAsk = new AlertDialog.Builder(app).setTitle("Add \"" + text + "\" to which " + (tab < 0 ? "" : WordLists.TABS[tab] + " ") + "word list?").setItems(items.toArray(new String[0]), (d, w) -> {
            if (w >= names.size()) {
                final android.widget.EditText n = new android.widget.EditText(app);
                n.setHint("List name, e.g. Hair colours");
                n.setSingleLine(true);
                new AlertDialog.Builder(app).setTitle("New word list").setView(n).setPositiveButton("Save", (d2, w2) -> {
                    String list = n.getText().toString().trim();
                    if (list.isEmpty()) return;
                    WordLists.save(list, tab == 1 ? WordLists.withPart(text + "\n", WordLists.ACTION) : tab == 2 ? WordLists.withPart(text + "\n", WordLists.BACKGROUND) : text + "\n");
                    exclSaid = text + " added to the new word list " + list;
                    app.setNow(exclSaid);
                }).setNegativeButton("Cancel", null).show();
                return;
            }
            final String list = names.get(w);
            final java.util.List<String> groups = WordLists.groups(list);
            final java.util.List<String> rows = new java.util.ArrayList<String>(groups);
            rows.add("A word of its own");
            rows.add("New synonym group\u2026");
            bookGroupAsk = new AlertDialog.Builder(app).setTitle(list + ": which synonym group?").setItems(rows.toArray(new String[0]), (d2, w2) -> {
                if (w2 < groups.size()) wordAdded(app, list, groups.get(w2), text);
                else if (w2 == groups.size()) wordAdded(app, list, null, text);
                else {
                    final android.widget.EditText g = new android.widget.EditText(app);
                    g.setHint("Group name, e.g. Red hair");
                    g.setSingleLine(true);
                    new AlertDialog.Builder(app).setTitle("New synonym group in " + list).setView(g).setPositiveButton("OK", (d3, w3) -> {
                        String group = g.getText().toString().trim();
                        if (!group.isEmpty()) wordAdded(app, list, group, text);
                    }).setNegativeButton("Cancel", null).show();
                }
            }).setNegativeButton("Cancel", null).show();
        }).setNegativeButton("Cancel", null).show();
    }

    static void wordAdded(MainActivity app, String list, String group, String text) {
        String s = WordLists.add(list, group, text);
        exclSaid = s == null ? text + " is in " + list + " already" : s;
        app.setNow(exclSaid);
        android.widget.Toast.makeText(app, exclSaid, 0).show();
    }

    static void addToWordList(final MainActivity app, final String word) {
        if (word.isEmpty()) return;
        final java.util.List<String> names = WordLists.names();
        final java.util.List<String> items = new java.util.ArrayList<String>(names);
        items.add("New list\u2026");
        wordListPick = new AlertDialog.Builder(app).setTitle("Add \"" + word + "\" to").setItems(items.toArray(new String[0]), (d, w) -> {
            if (w < names.size()) {
                String list = names.get(w);
                java.util.List<String> have = WordLists.words(list);
                boolean there = false;
                for (String x : have) there |= x.equalsIgnoreCase(word);
                if (!there) WordLists.save(list, WordLists.text(list) + word + "\n");
                textFindSaid = there ? word + " is in " + list + " already" : word + " added to the word list " + list;
                app.setNow(textFindSaid);
                android.widget.Toast.makeText(app, textFindSaid, 0).show();
                return;
            }
            final android.widget.EditText n = new android.widget.EditText(app);
            n.setHint("List name, e.g. Hair colours");
            n.setSingleLine(true);
            new AlertDialog.Builder(app).setTitle("New word list").setView(n)
                .setPositiveButton("Save", (d2, w2) -> {
                    String list = n.getText().toString().trim();
                    if (list.isEmpty()) return;
                    WordLists.save(list, word + "\n");
                    textFindSaid = word + " added to the new word list " + list;
                    app.setNow(textFindSaid);
                })
                .setNegativeButton("Cancel", null).show();
        }).setNegativeButton("Cancel", null).show();
    }

    /** 🔍's window shown last, and what it found (the tests). */
    static AlertDialog findDialog;
    static String findSaid;
    static final String FIND_NEXT = LogTools.FIND_NEXT;

    /**
     * 🔍: a text looked for in the entry (case aside): each find marked, the first (then Next: the next one) scrolled to,
     * how many there are said.
     */
    static void findIn(final MainActivity app, final TextView body, final ScrollView scroll) {
        final android.widget.EditText field = new android.widget.EditText(app);
        field.setSingleLine(true);
        field.setHint("Text to find (e.g. Testi_76, Avatar, failed)");
        field.setTag("logs-find-field");
        if (lastFind != null) field.setText(lastFind);
        LinearLayout box = app.col();
        box.setPadding(app.dp(20), app.dp(8), app.dp(20), 0);
        box.addView(field);
        final int[] at = {-1};
        findDialog = new AlertDialog.Builder(app).setTitle("Find").setView(box).setNegativeButton("Close", null)
            .setPositiveButton(FIND_NEXT, null).create();
        findDialog.show();
        // Next: the next find, the window kept open.
        findDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String want = field.getText().toString().trim();
            lastFind = want;
            at[0] = mark(body, want, at[0]);
            if (at[0] < 0) {
                findSaid = want.isEmpty() ? "Type the text to find" : "No \"" + want + "\" in this entry";
                app.setNow(findSaid);
                return;
            }
            int count = count(body.getText().toString(), want);
            findSaid = "\"" + want + "\": " + (index(body.getText().toString(), want, at[0]) + 1) + " of " + count;
            app.setNow(findSaid);
            if (scroll != null && body.getLayout() != null) {
                int line = body.getLayout().getLineForOffset(at[0]);
                final int y = body.getTop() + body.getLayout().getLineTop(line) - app.dp(40);
                scroll.post(() -> scroll.smoothScrollTo(0, Math.max(0, y)));
            }
        });
    }

    static String lastFind;

    /** The finds of `want` in `body` marked (the one after `after` marked brighter); where that one starts, or -1 when there is none. */
    static int mark(TextView body, String want, int after) {
        CharSequence cs = body.getText();
        if (!(cs instanceof android.text.Spannable)) {
            body.setText(cs, TextView.BufferType.SPANNABLE);
            cs = body.getText();
        }
        android.text.Spannable sp = (android.text.Spannable) cs;
        for (android.text.style.BackgroundColorSpan old : sp.getSpans(0, sp.length(), android.text.style.BackgroundColorSpan.class)) sp.removeSpan(old);
        if (want == null || want.isEmpty()) return -1;
        String low = sp.toString().toLowerCase(java.util.Locale.ROOT), w = want.toLowerCase(java.util.Locale.ROOT);
        int next = low.indexOf(w, after + 1);
        if (next < 0) next = low.indexOf(w);
        for (int i = low.indexOf(w); i >= 0; i = low.indexOf(w, i + 1))
            sp.setSpan(new android.text.style.BackgroundColorSpan(i == next ? 0xFFB8860B : 0x66B8860B), i, i + w.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return next;
    }

    static int count(String text, String want) {
        return LogTools.count(text, want);
    }

    static int index(String text, String want, int at) {
        return LogTools.index(text, want, at);
    }

    /** Where Refresh found the entry scrolled to (opened there again). */
    static int refreshY;
    /** The open entry's scroll (a film script's Render: opened again where it was left). */
    static ScrollView entryScroll;

    /** Image preview's and Text preview's Go to: a file of the open batch log by its number. */
    static final String GO_TO = LogTools.GO_TO;
    static AlertDialog goAsk;

    /**
     * The prefix of a program's Output name ("Testi_%n%": "Testi_"): what a number typed in Go to is put after.
     * Pictures: SogniPadd's; texts: SogniChat's.
     */
    static String goPrefix(MainActivity app, boolean text) {
        return LogTools.prefixOf(PyJavParams.load(app, (text ? "SogniChat.java" : "SogniPadd.java") + ProgramParams.OUTPUT_KEY));
    }

    /**
     * The open log's file `typed` names (`text`: a text, else a picture or video): "76" is prefix + 76 ("Testi_76.png"), else
     * a name of its own ("Testi_76"); a name whose last number is 76 when no name fits better. Null when there is none.
     */
    static String goFind(java.util.Collection<String> names, String typed, String prefix, boolean text) {
        return LogTools.goFind(names, typed, prefix, text);
    }

    /** Go to's question: a number (or a name); OK opens that file of the batch log in its preview (`close`: the preview open now). */
    static void askGoTo(final MainActivity app, final boolean text, final android.app.Dialog close) {
        final String prefix = goPrefix(app, text);
        final android.widget.EditText field = new android.widget.EditText(app);
        field.setSingleLine(true);
        field.setHint("e.g. 76 (" + (prefix.isEmpty() ? "" : prefix) + "76)");
        field.setTag("go-to:field");
        LinearLayout box = app.col();
        box.setPadding(app.dp(20), app.dp(8), app.dp(20), 0);
        box.addView(field);
        goAsk = new AlertDialog.Builder(app).setTitle(GO_TO).setView(box).setNegativeButton("Cancel", null)
            .setPositiveButton("OK", (d, w) -> goTo(app, text, field.getText().toString(), prefix, close)).show();
    }

    /** What Go to found and opened (the tests), or why not. */
    static String goSaid;

    static void goTo(MainActivity app, boolean text, String typed, String prefix, android.app.Dialog close) {
        java.util.Map<String, String> files = openFiles != null && !openFiles.isEmpty() ? openFiles : entryFiles;
        String name = files == null ? null : goFind(files.keySet(), typed, prefix, text);
        if (name == null) {
            goSaid = "No " + (typed.trim().matches("\\d+") ? prefix + typed.trim() : typed.trim()) + " in this batch log";
            app.setNow(goSaid);
            return;
        }
        goSaid = "Go to " + name;
        if (close != null) close.dismiss();
        if (media == null || media.isEmpty()) media = mediaOf(files);
        if (entryFiles == null || entryFiles.isEmpty()) entryFiles = files;
        preview(app, name, files.get(name));
    }

    /** The Text preview shown last. */
    static AlertDialog textPreview;
    /** Where the preview shown last was read from (Save writes the text back there). */
    static String previewedAt;

    /** Save: the edited text written back where it was read (its address, Download, a path), off the screen's thread. */
    static void saveBack(final MainActivity app, final String name, final String where, final String text) {
        writeBack(app, name, where, text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /** The bytes written back where the file was read (a text's Save, an edited picture's Replace). */
    static void writeBack(final MainActivity app, final String name, final String where, final byte[] bytes) {
        if (where == null) {
            app.setNow("Not saved: where " + name + " is is not known (use Save as)");
            return;
        }
        new Thread(() -> {
            String said;
            try {
                String saved = ArtJava.SAVED.get(where);
                String at = where.startsWith("content:") ? where : saved != null ? saved : where;
                android.net.Uri uri = at.startsWith("content:") ? android.net.Uri.parse(at) : at.startsWith("Download/") ? DownloadsScreen.uriFor(app, at) : null;
                if (uri != null) {
                    java.io.OutputStream out = app.getContentResolver().openOutputStream(uri, "wt");
                    if (out == null) throw new java.io.IOException("it cannot be written");
                    try {
                        out.write(bytes);
                    } finally {
                        out.close();
                    }
                } else {
                    java.io.File f = at.startsWith("Download/") ? new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), at.substring(9)) : new java.io.File(at);
                    java.nio.file.Files.write(f.toPath(), bytes);
                }
                said = "Saved " + name;
            } catch (Exception ex) {
                said = "Could not save " + name + ": " + ex.getMessage() + " (use Save as)";
            }
            final String line = said;
            app.runOnUiThread(() -> {
                app.setNow(line);
                android.widget.Toast.makeText(app, line.startsWith("Saved") ? "Saved" : line, android.widget.Toast.LENGTH_SHORT).show();
            });
        }, "pulsekit-log-save").start();
    }

    /** The `k`th place to read a logged file from (null when that one does not apply). */
    /** The places a preview looks for its file, in turn (named in the popup when none opens it). */
    static final String[] TRIES = {"Its address", "The address this run kept for it", "Download, by its place", "Its path", "Download, by its name", "The phone's pictures and videos, by its name",
        "File > Downloads (where Move put it)", "The Default move folders (General settings: Images, Videos, Music), Avatar_Randomizer's Output folders, and their subfolders, by its name",
        "Download and its subfolders (a program's destination subfolder), by its name",
        "Copies of its name (\"Testi_59 (1).png\": renamed when moved beside one of the same name), in all those places",
        "The folders you picked for previews (Pick folder) and their subfolders, by its name or a copy's"};
    /** The popup's button: Android's folder picker, the file looked for in the folder picked (kept for the next previews too). */
    static final String PICK_FOLDER = "Browse";

    /** Pick folder's request (MainActivity.onActivityResult hands the folder to folderPicked). */
    static final int PICK_PREVIEW_FOLDER = 163;

    /**
     * Browse for a file a preview could not find: Pulsekit's Media browser (Choose file; the Recent MB folder left as it is,
     * so Params that use it are not changed). The file tapped there (it, or a copy of its name) is where the log says it is
     * from now on; another file tapped: its folder is searched for it, and kept for the next previews.
     */
    static void pickFolder(final MainActivity app, final String name, final String where) {
        final Logs.Entry log = openEntry;
        app.setNow("Open the folder " + name + " is in and tap it");
        MediaBrowser.quiet = true;
        // Other…: a folder the Media browser has no tab for, picked with the system's picker (kept for the next previews).
        // Use this folder: the folder open searched for it (and its subfolders), kept for the next previews.
        MediaBrowser.chooseFileOrFolder(app, (tapped, copy) -> browsed(app, log, name, where, tapped, MediaBrowser.chosenFrom, MediaBrowser.chosenDir),
            folder -> folderUsed(app, log, name, where, folder), () -> pickSystemFolder(app, name, where));
    }

    /** Browse's Use this folder: the folder kept for the previews (searched with its subfolders), the file looked for again. What was said. */
    static String folderUsed(MainActivity app, Logs.Entry log, String name, String where, String folder) {
        MediaBrowser.quiet = false;
        if (folder == null || folder.isEmpty()) return null;
        keepFolder(app, folder);
        String said = "Looking for " + name + " in " + PluginBrowser.shown(folder) + " and its subfolders\u2026";
        app.setNow(said);
        openEntry = log;
        preview(app, name, where);
        return said;
    }

    /** Other…: the system's folder picker (its folder searched for the file, and kept). */
    static void pickSystemFolder(MainActivity app, String name, String where) {
        MediaBrowser.quiet = false;
        try {
            java.nio.file.Files.write(new java.io.File(app.getFilesDir(), "preview-pick.txt").toPath(), (name + "\n" + (where == null ? "" : where)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // (the folder is still kept; the file not opened after)
        }
        android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION | android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            app.startActivityForResult(intent, PICK_PREVIEW_FOLDER);
        } catch (Exception ex) {
            app.setNow("No folder picker on this phone: " + ex.getMessage());
        }
    }

    /** What Browse's Media browser gave: `tapped` at `from`, in the folder `dir`. What was said. */
    static String browsed(MainActivity app, Logs.Entry log, String name, String where, String tapped, String from, String[] dir) {
        MediaBrowser.quiet = false;
        String said;
        if (from != null && (tapped.equals(name) || ChatFolder.copyOf(name, tapped))) {
            if (log != null) relocate(log, name, from);
            said = name + " is at " + from + " now (the log keeps it)";
            if (dir != null) {
                hint = dir;
                hintFor = log;
                hintKind = MediaDir.kind(name);
            }
            app.setNow(said);
            preview(app, name, from);
            return said;
        }
        // Another file of the folder: the folder searched for it (and kept for the next previews).
        if (dir != null) {
            keepFolder(app, "tree".equals(dir[0]) ? dir[1] : dir[1]);
            hint = dir;
            hintFor = log;
            hintKind = MediaDir.kind(name);
        }
        said = "Looking for " + name + " in the folder of " + tapped + "\u2026";
        app.setNow(said);
        preview(app, name, where);
        return said;
    }

    /** The folder picked: kept for good (with Android's lasting permission to read it), and the file looked for in it. What was said. */
    static String folderPicked(MainActivity app, android.net.Uri tree, int flags) {
        java.io.File pick = new java.io.File(app.getFilesDir(), "preview-pick.txt");
        String name = null, where = null;
        try {
            if (pick.isFile()) {
                java.util.List<String> l = java.nio.file.Files.readAllLines(pick.toPath(), java.nio.charset.StandardCharsets.UTF_8);
                name = l.isEmpty() || l.get(0).isEmpty() ? null : l.get(0);
                where = l.size() > 1 && !l.get(1).isEmpty() ? l.get(1) : "";
            }
        } catch (Exception ignored) {
            // (no file to open after)
        }
        pick.delete();
        if (tree == null) return null;
        String permission = "";
        try {
            app.getContentResolver().takePersistableUriPermission(tree, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ex) {
            permission = " (Android gave no lasting permission to read it: " + ex.getMessage() + ")";
        }
        keepFolder(app, tree.toString());
        String said = "Kept " + PluginBrowser.shown(tree.toString()) + ": searched in every preview from now on" + permission;
        app.setNow(said);
        if (name != null) preview(app, name, where);
        return said;
    }

    /** The folders picked with Pick folder (a tree's address each), kept in the app's files. */
    static java.util.List<String> pickedFolders(MainActivity app) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        try {
            java.io.File f = new java.io.File(app.getFilesDir(), "preview-folders.txt");
            if (f.isFile()) for (String l : java.nio.file.Files.readAllLines(f.toPath(), java.nio.charset.StandardCharsets.UTF_8)) if (!l.trim().isEmpty()) out.add(l.trim());
        } catch (Exception ignored) {
            // (none kept)
        }
        return out;
    }

    /** A folder picked kept first (the newest searched first; at most 10). */
    static void keepFolder(MainActivity app, String folder) {
        java.util.List<String> all = pickedFolders(app);
        all.remove(folder);
        all.add(0, folder);
        while (all.size() > 10) all.remove(all.size() - 1);
        try {
            java.nio.file.Files.write(new java.io.File(app.getFilesDir(), "preview-folders.txt").toPath(), String.join("\n", all).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // (searched this time only)
        }
    }

    /** The folder `folder` (a tree's address or a path) and its subfolders searched for `name` or a copy of it. */
    static java.io.InputStream openIn(MainActivity app, String folder, String name) throws Exception {
        for (int pass = 0; pass < 2; pass++) {
            java.util.function.Predicate<String> takes = named(name, pass == 1);
            if (folder.startsWith("content:")) {
                android.net.Uri tree = android.net.Uri.parse(folder);
                // (A folder inside a picked one, Use this folder's: looked in from there.)
                String start = android.provider.DocumentsContract.isDocumentUri(app, tree) ? android.provider.DocumentsContract.getDocumentId(tree)
                    : android.provider.DocumentsContract.getTreeDocumentId(tree);
                java.util.List<String[]> kids = new java.util.ArrayList<String[]>();
                MidiFolder.listKids(app, takes, tree, start, "", true, kids, 0);
                if (!kids.isEmpty()) return fromTree(app, tree, kids.get(kids.size() - 1)[0]);
            } else {
                java.io.File hit = findUnder(new java.io.File(folder), takes, 0);
                if (hit != null) return fromFile(hit);
            }
        }
        return null;
    }
    /** The popup shown last when a file could not be opened, and its text (the tests). */
    static AlertDialog cannotDialog;
    static String cannotSaid;

    /** What the places that have the file said when it was read (not those it is not in), one line each. */
    static String readFailures(java.util.List<String> tried) {
        StringBuilder sb = new StringBuilder();
        for (String t : tried) {
            if (t.endsWith("not there") || t.contains("not found")) continue;
            sb.append("\n\u2022 ").append(t.length() > 300 ? t.substring(0, 300) + "\u2026" : t);
        }
        return sb.length() == 0 ? "(no reason given)" : sb.toString();
    }

    /** A file name with a date and time in it (yymmdd_hhmmss): no other run's. */
    static boolean stampedName(String name) {
        return name != null && name.matches(".*(?<![0-9])[0-9]{6}_[0-9]{6}(?![0-9]).*");
    }

    /** Each place tried and what it said, one line each. */
    static String triedSaid(java.util.List<String> tried) {
        StringBuilder sb = new StringBuilder();
        for (String t : tried) sb.append("\n\u2022 ").append(t.length() > 200 ? t.substring(0, 200) + "\u2026" : t);
        return sb.toString();
    }

    /** A preview that could not open its file: a popup saying where it was looked for, what each place said, and what may be wrong. */
    static void cannotOpen(MainActivity app, String name, String where, java.util.List<String> tried) {
        boolean permission = false, missing = true;
        for (String t : tried) {
            permission |= t.contains("no permission");
            missing &= t.endsWith("not there") || t.contains("not found");
        }
        // Short: what to do, not where it was looked for.
        cannotSaid = permission ? name + " cannot be read: Pulsekit lost its permission to read its folder. Browse for the folder it is in to give it again."
            : missing ? name + " is not where the log says. Browse for the folder it is in (or one above it): it is looked for there and in its subfolders, and the log keeps where it is."
                + "\n\nLooked for in:" + triedSaid(tried)
            : name + " is there but could not be read: " + readFailures(tried);
        // Next: the batch log's next file of the same kind (the next picture, the next text), when there is one.
        Runnable next = null;
        try {
            if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) {
                String[] around = openEntry == null ? null : textsAround(name);
                final String n = around == null ? null : around[1];
                if (n != null) next = () -> preview(app, n, entryFiles.get(n));
            } else {
                Runnable[] nv = media == null ? null : nav(app, name);
                if (nv != null) next = nv[1];
            }
        } catch (Exception ignored) {
            // no next
        }
        final Runnable goNext = next;
        AlertDialog.Builder b = new AlertDialog.Builder(app).setTitle("Cannot find " + name).setMessage(cannotSaid).setNegativeButton("Cancel", null)
            .setPositiveButton(PICK_FOLDER, (d, w) -> pickFolder(app, name, where));
        if (goNext != null) b.setNeutralButton("Next", (d, w) -> goNext.run());
        cannotDialog = b.show();
    }

    /** A file named `name` in `dir` or its subfolders (at most 6 deep), or null. */
    static java.io.File findUnder(java.io.File dir, String name, int depth) {
        return findUnder(dir, n -> n.equals(name), depth);
    }

    /** The batch log's time (ms; 0: none): a lookup by name takes the file of that name nearest to it, not the newest (another batch's file of the same name). */
    static final ThreadLocal<Long> near = new ThreadLocal<Long>();

    /** Whether a file of time `t` (ms) is a better pick than one of time `best`: nearer the log's time, else newer. */
    static boolean closer(long t, long best) {
        Long n = near.get();
        if (n == null || n <= 0) return t > best;
        return Math.abs(t - n) < Math.abs(best - n);
    }

    /** Of a MediaStore query's rows (_ID, DATE_MODIFIED in seconds, DISPLAY_NAME), the id of the one `takes` nearest the log's time; -1: none. */
    static long nearest(android.database.Cursor c, java.util.function.Predicate<String> takes) {
        long id = -1, at = 0;
        while (c != null && c.moveToNext()) {
            if (takes != null && !takes.test(c.getString(2))) continue;
            long t = c.getLong(1) * 1000L;
            if (id < 0 || closer(t, at)) {
                id = c.getLong(0);
                at = t;
            }
        }
        return id;
    }

    static final String[] ID_DATE_NAME = {android.provider.MediaStore.MediaColumns._ID, android.provider.MediaStore.MediaColumns.DATE_MODIFIED, android.provider.MediaStore.MediaColumns.DISPLAY_NAME};

    /** A file whose name `takes` in `dir` or its subfolders (at most 6 deep; the nearest the log's time when several), or null. */
    static java.io.File findUnder(java.io.File dir, java.util.function.Predicate<String> takes, int depth) {
        java.io.File[] all = dir == null || depth > 6 ? null : dir.listFiles();
        if (all == null) return null;
        java.io.File best = null;
        for (java.io.File f : all) if (f.isFile() && takes.test(f.getName()) && (best == null || closer(f.lastModified(), best.lastModified()))) best = f;
        for (java.io.File f : all) if (f.isDirectory()) {
            java.io.File hit = findUnder(f, takes, depth + 1);
            if (hit != null && (best == null || closer(hit.lastModified(), best.lastModified()))) best = hit;
        }
        return best;
    }

    /** The name a lookup takes: the file's own (copies: false) or its copies too ("Testi_59 (1).png"). */
    static java.util.function.Predicate<String> named(String name, boolean copies) {
        return copies ? n -> ChatFolder.copyOf(name, n) : n -> n.equals(name);
    }

    /** The Move folders of the file's kind and Download, searched by name (copies too when `copies`). */
    /** The Output folders a logged file may have been written to: Avatar_Randomizer's (its texts and Auto render's pictures). */
    static java.util.List<String> outputFolders(MainActivity app) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        try {
            java.util.List<String> argv = JavaRun.split(PyJavParams.load(app, "Avatar_Randomizer.java"));
            for (String t : new String[] {"--image_outdir", "--outdir"}) {
                String v = ChatFolder.arg(argv, t);
                if (v != null && !v.trim().isEmpty() && !out.contains(v.trim())) out.add(v.trim());
            }
        } catch (Exception ignored) {
            // none
        }
        return out;
    }

    /** A file of the name in a folder (a picked folder's address, with what is written after it; a path) or its subfolders, null when none. */
    static java.io.InputStream findIn(MainActivity app, String folder, java.util.function.Predicate<String> takes) {
        if (folder == null || folder.isEmpty()) return null;
        try {
            if (folder.startsWith("content:")) {
                String f = folder.contains("|") ? folder.substring(0, folder.indexOf('|')) : folder;
                // (The picked folder itself: a subfolder written after it is looked in as one of its subfolders.)
                int t = f.indexOf("/tree/");
                int end = t < 0 ? -1 : f.indexOf('/', t + "/tree/".length());
                if (end > 0) f = f.substring(0, end);
                android.net.Uri tree = android.net.Uri.parse(f);
                java.util.List<String[]> kids = new java.util.ArrayList<String[]>();
                MidiFolder.listKids(app, takes, tree, android.provider.DocumentsContract.getTreeDocumentId(tree), "", true, kids, 0);
                if (!kids.isEmpty()) return fromTree(app, tree, kids.get(kids.size() - 1)[0]);
            } else {
                java.io.File base = folder.startsWith("Download/") ? new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), folder.substring(9))
                    : new java.io.File(folder.replaceAll("%.*$", ""));
                java.io.File hit = findUnder(base, takes, 0);
                if (hit != null) return fromFile(hit);
            }
        } catch (Exception ex) {
            // (A folder no longer allowed: the next.)
        }
        return null;
    }

    static java.io.InputStream openByName(MainActivity app, String name, boolean copies) throws Exception {
        java.util.function.Predicate<String> takes = named(name, copies);
        int kind = MediaDir.kind(name);
        String k = kind == MediaDir.PICTURE ? "picture" : kind == MediaDir.VIDEO ? "video" : kind == MediaDir.SOUND ? "audio" : "";
        // (General settings' Default move folders: read when Downloads and the Media browser were not opened yet.)
        if (!k.isEmpty() && DownloadMove.folderOf(k).isEmpty()) {
            SogniDownloads.init(app.getFilesDir());
            DownloadMove.load();
        }
        // The Default move folder of its kind, then the Output folders of the programs that made it (Avatar_Randomizer's
        // pictures and texts), each with its subfolders.
        java.util.List<String> folders = new java.util.ArrayList<String>();
        folders.add(DownloadMove.folderOf(k));
        folders.addAll(outputFolders(app));
        for (String folder : folders) {
            java.io.InputStream in = findIn(app, folder, takes);
            if (in != null) return in;
        }
        if (!copies) return null;
        // The phone's pictures and videos, and Download, by a copy's name (newest first).
        int k2 = MediaDir.kind(name);
        java.util.List<android.net.Uri> colls = new java.util.ArrayList<android.net.Uri>();
        if (k2 == MediaDir.PICTURE) colls.add(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        if (k2 == MediaDir.VIDEO) colls.add(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI);
        if (android.os.Build.VERSION.SDK_INT >= 29) colls.add(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI);
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        for (android.net.Uri coll : colls) {
            try (android.database.Cursor c = app.getContentResolver().query(coll, ID_DATE_NAME,
                android.provider.MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?" /* (its _ and % match more: the names are checked here) */, new String[] {stem + "%"}, null)) {
                long id = nearest(c, takes);
                if (id >= 0) return in(app, android.content.ContentUris.withAppendedId(coll, id));
            } catch (Exception ex) {
                // (Not readable: the next.)
            }
        }
        java.io.File hit = findUnder(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), takes, 0);
        return hit == null ? null : fromFile(hit);
    }

    /** A text a log names, read from its own addresses and path only (no search by name: another batch's file); null when not there. */
    static byte[] readLogged(MainActivity app, String name, String where) {
        for (int k = 0; k < 4; k++) {
            try {
                java.io.InputStream in = open(app, name, where, k);
                if (in != null) return readAll(in);
            } catch (Exception ignored) {
                // the next place
            }
        }
        return null;
    }

    static java.io.InputStream open(MainActivity app, String name, String where, int k) throws Exception {
        if (k == 0) return where.startsWith("content:") ? in(app, android.net.Uri.parse(where)) : null;
        if (k == 1) {
            String saved = ArtJava.SAVED.get(where);
            if (saved == null) return null;
            return saved.startsWith("content:") ? in(app, android.net.Uri.parse(saved)) : in(new java.io.File(saved));
        }
        if (k == 2) {
            if (!where.startsWith("Download/")) return null;
            android.net.Uri uri = DownloadsScreen.uriFor(app, where);
            return uri == null ? null : in(app, uri);
        }
        if (k == 3) {
            java.io.File f = where.startsWith("Download/") ? new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), where.substring(9)) : new java.io.File(where);
            return f.isFile() ? in(f) : null;
        }
        if (k == 6) {
            // Where File > Downloads says it is now (Move downloaded media files to, a rename).
            SogniDownloads.init(app.getFilesDir());
            String now = SogniDownloads.whereNow(name);
            if (now == null || now.equals(where)) return null;
            if (now.startsWith("content:")) return in(app, android.net.Uri.parse(now));
            if (now.startsWith("Download/")) {
                android.net.Uri u = DownloadsScreen.uriFor(app, now);
                if (u != null) return in(app, u);
            }
            java.io.File f = new java.io.File(now);
            return f.isFile() ? in(f) : null;
        }
        if (k == 7) return openByName(app, name, false);
        if (k == 8) {
            // Download's folder and its subfolders read as files (Download/Testit/%g/...: a program's destination subfolder).
            java.io.File hit = findUnder(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), name, 0);
            return hit == null ? null : fromFile(hit);
        }
        if (k == 9) return openByName(app, name, true);
        if (k == 10) {
            for (String folder : pickedFolders(app)) {
                try {
                    java.io.InputStream in = openIn(app, folder, name);
                    if (in != null) return in;
                } catch (Exception ex) {
                    // (That folder not readable now: the next.)
                }
            }
            return null;
        }
        if (k == 5) {
            // The phone's pictures (or videos) of that name: one moved out of Download (to Pictures, a folder Move put it in).
            int kind = MediaDir.kind(name);
            android.net.Uri coll = kind == MediaDir.PICTURE ? android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                : kind == MediaDir.VIDEO ? android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI : null;
            if (coll == null) return null;
            try (android.database.Cursor c = app.getContentResolver().query(coll, ID_DATE_NAME,
                android.provider.MediaStore.MediaColumns.DISPLAY_NAME + "=?", new String[] {name}, null)) {
                long id = nearest(c, null);
                return id < 0 ? null : in(app, android.content.ContentUris.withAppendedId(coll, id));
            }
        }
        // Download's file of that name nearest the log's time, wherever in Download it is.
        if (android.os.Build.VERSION.SDK_INT < 29) return null;
        try (android.database.Cursor c = app.getContentResolver().query(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            ID_DATE_NAME, android.provider.MediaStore.MediaColumns.DISPLAY_NAME + "=?", new String[] {name}, null)) {
            long id = nearest(c, null);
            return id < 0 ? null : in(app, android.content.ContentUris.withAppendedId(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, id));
        }
    }

    static void show(final MainActivity app, final String name, byte[] data) {
        java.util.List<JavaRun.FileOut> one = new java.util.ArrayList<JavaRun.FileOut>();
        one.add(new JavaRun.FileOut(name, data));
        JavaRun.Result r = new JavaRun.Result("", one, 0);
        int kind = MediaDir.kind(name);
        if (kind == MediaDir.PICTURE) {
            PictureOffer.titleNext = "Image preview";
            PictureOffer.navNext = nav(app, name);
            final String at = name.equals(previewed) ? previewedAt : null;
            // Its path before its name.
            PictureOffer.pathNext = at == null ? null : LogTools.shownPath(name, at);
            PictureOffer.deleteNext = openEntry == null ? null : () -> askDelete(app, name, at);
            PictureOffer.goNext = openEntry == null ? null : close -> askGoTo(app, false, close);
            if (!PictureOffer.offer(app, r)) app.setNow("No preview for " + name);
            PictureOffer.titleNext = null;
            PictureOffer.pathNext = null;
            PictureOffer.navNext = null;
            PictureOffer.deleteNext = null;
            PictureOffer.goNext = null;
        } else if (kind == MediaDir.VIDEO) {
            PictureOffer.titleNext = "Video preview";
            PictureOffer.navNext = nav(app, name);
            // A film script's video: ReRender (the same picture and script again: a faulty clip is often right the next time).
            // (Opened from its film entry, or from a batch log: the film entry it is linked in.)
            Logs.Entry f0 = openEntry != null && Logs.FILMS.equals(openEntry.type) && Logs.videosOf(Logs.text(openEntry)).contains(name) ? openEntry : Logs.filmOfVideo(name);
            final Logs.Entry film = f0;
            if (film != null) VideoOffer.rerenderNext = () -> filmRerender(app, film, name);
            // Script and Picture: the film script's text and the picture the video was made from.
            if (film != null && !Logs.scriptOf(Logs.text(film)).isEmpty()) VideoOffer.scriptNext = () -> filmScriptShow(app, film);
            if (film != null && Logs.pictureOf(Logs.text(film)) != null) VideoOffer.pictureNext = () -> filmPicture(app, film);
            // ◀ Prev and Next ▶: the Film scripts log's videos, one after another (its entries newest first).
            if (film != null) {
                Runnable[] fn = filmNav(app, film, name);
                if (fn != null) PictureOffer.navNext = fn;
            }
            if (!VideoOffer.offer(app, r)) app.setNow("No preview for " + name);
            PictureOffer.titleNext = null;
            PictureOffer.navNext = null;
        } else if (kind == MediaDir.SOUND) {
            // A sound (SogniMusic's MP3): its player.
            if (!AudioOffer.offer(app, name, data)) app.setNow("No player for " + name);
        } else {
            textEditor(app, "Text preview: " + name, name, new String(data, java.nio.charset.StandardCharsets.UTF_8), previewedAt, true);
        }
    }

    /**
     * A text to edit, as tall as the screen allows: Picture (what was made from it), Copy, Send to program and Send to program's
     * group above it (they take it as edited), Avatar editor and Background editor under them (its person's or its
     * background's fields, in an editor of their own), Save (back where it was read) and Save as (a place picked) under it.
     */
    /** Where a file name's last number is ({start, end}; "Testi_79.png": 79), before its extension; null when it has none. */
    static int[] numberIn(String name) {
        return LogTools.numberIn(name);
    }

    static AlertDialog textEditor(final MainActivity app, String title, final String name, String content, final String where, boolean parts) {
        final android.widget.EditText t = new android.widget.EditText(app);
        t.setText(content);
        t.setTextSize(13);
        t.setTextColor(0xFFEDEDE8);
        t.setTag("logs-text-preview");
        t.setPadding(app.dp(14), app.dp(6), app.dp(14), app.dp(6));
        t.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        t.setVerticalScrollBarEnabled(true);
        final AlertDialog[] self = {null};
        LinearLayout col = app.col();
        // A batch log's text: "Text preview" as the title; its kind (Answer file, Avatar, Background, Action) and where it is in small type under it.
        if (title != null && title.startsWith("Text preview: ") && name != null) {
            title = "Text preview";
            TextView about = app.text(LogTools.typeLabel(name) + " \u00b7 " + LogTools.shownPath(name, where), 12, false);
            about.setTag("text-preview:about");
            about.setPadding(app.dp(14), 0, app.dp(14), app.dp(2));
            col.addView(about);
        }
        LinearLayout row = app.row();
        row.setPadding(app.dp(12), app.dp(4), app.dp(12), 0);
        TextView copy = app.outline("Copy", false, v -> {
            android.content.ClipboardManager clips = (android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            String now = t.getText().toString();
            clips.setPrimaryClip(android.content.ClipData.newPlainText(name, now));
            app.setNow("Copied " + name + " (" + now.length() + " characters)");
        });
        copy.setTag("text-preview:copy");
        TextView send = app.outline("Send to program", false, v -> {
            String now = t.getText().toString();
            if (self[0] != null) self[0].dismiss();
            TextOffer.send(app, now);
        });
        send.setTag("text-preview:send");
        TextView group = app.outline("Send to program's group", false, v -> TextOffer.customToGroup(app, t.getText().toString()));
        group.setTag("text-preview:group");
        // Picture (or Video): the output made from this text (on its run line in the batch log).
        String pic0 = parts ? mate(name, false) : null;
        String picAt0 = pic0 == null ? null : entryFiles.get(pic0);
        // (An avatar's, background's or action text's picture made in another batch, the avatar round's: found in the batch logs.)
        if (pic0 == null && parts) {
            String[] far = LogTools.pictureAnywhere(name, openFiles != null && !openFiles.isEmpty() ? openFiles : entryFiles);
            if (far != null) {
                pic0 = far[0];
                picAt0 = far[1];
            }
        }
        final String pic = pic0, picAt = picAt0;
        TextView picture = app.outline(pic != null && MediaDir.kind(pic) == MediaDir.VIDEO ? "Video" : "Picture", false, v -> {
            if (self[0] != null) self[0].dismiss();
            preview(app, pic, picAt);
        });
        picture.setTag("text-preview:picture");
        java.util.List<TextView> buttons = new java.util.ArrayList<TextView>(java.util.Arrays.asList(copy, send, group));
        if (picAt != null) buttons.add(0, picture);
        // Entity selector and Render (an avatar file's Text preview, the Avatar editor): its sections and fields ticked on and off; a test render of the text as it is now.
        {
            final String[] base = {null};
            final java.util.Set<Integer> off = new java.util.HashSet<Integer>();
            TextView entities = app.outline(ENTITY_SELECTOR, false, v -> {
                if (base[0] == null) base[0] = t.getText().toString();
                entitySelector(app, base[0], off, t);
            });
            entities.setTag("text-preview:entities");
            buttons.add(entities);
        }
        // ☆ / ★: the text a favourite file (or not).
        {
            final long size = content == null ? 0 : content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            final TextView star = app.outline(PictureOffer.isFavourite(app, name, size) ? "\u2605" : "\u2606", false, null);
            star.setTag("text-preview:favourite");
            star.setOnClickListener(v -> {
                PictureOffer.toggleFavourite(app, name, size);
                star.setText(PictureOffer.isFavourite(app, name, size) ? "\u2605" : "\u2606");
            });
            buttons.add(0, star);
        }
        // 🔍: a word looked for in the text (each find selected in turn); found, Add to word list.
        {
            TextView find = app.outline("\uD83D\uDD0D", false, v -> findInText(app, t));
            find.setTag("text-preview:find");
            buttons.add(0, find);
        }
        // Cut into model (Avatar editor, an avatar file's Text preview): a section's text into the Model collection.
        {
            TextView cut = app.outline(AnswerParts.CUT_INTO_MODEL, false, v -> cutIntoModel(app, name, t.getText().toString()));
            cut.setTag("text-preview:cut-model");
            buttons.add(cut);
        }
        // ◀ ▶: the batch log's text before and after this one (in the log's order).
        final String[] around = openEntry == null ? null : textsAround(name);
        if (around != null) {
            for (int k = 0; k < 2; k++) {
                final String to = around[k];
                TextView arrow = app.outline(k == 0 ? "\u25c0" : "\u25b6", false, v -> {
                    if (to == null) return;
                    if (self[0] != null) self[0].dismiss();
                    java.util.Map<String, String> files = openFiles != null && !openFiles.isEmpty() ? openFiles : entryFiles;
                    preview(app, to, files.get(to));
                });
                arrow.setTag(k == 0 ? "text-preview:previous" : "text-preview:next");
                if (to == null) arrow.setAlpha(0.4f);
                buttons.add(k, arrow);
            }
        }
        // Go to: another text of the open batch log, by its number (76: Testi_76.txt).
        if (openEntry != null) {
            TextView go = app.outline(GO_TO, false, v -> askGoTo(app, true, self[0]));
            go.setTag("text-preview:go");
            buttons.add(go);
        }
        // Add to Avatars: the text (an avatar file's, say) into the Avatars collection: a Persona's text.
        if (where != null && name != null && name.toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) {
            TextView avatars = app.outline("Add to Avatars", false, v -> CollectionsScreen.addToAvatars(app, MediaCollections.KIND_FILE, where, name, t.getText().length()));
            avatars.setTag("text-preview:avatars");
            buttons.add(avatars);
        }
        for (TextView b : buttons) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = app.dp(6);
            row.addView(b, lp);
        }
        android.widget.HorizontalScrollView rowScroll = new android.widget.HorizontalScrollView(app);
        rowScroll.addView(row);
        col.addView(rowScroll);
        // (An avatar file has no Avatar editor, a background file no Background editor: they are that part already.)
        boolean isAction = name != null && name.matches("(?i).*_Action\\d*\\.txt$");
        boolean isAvatar = name != null && name.matches("(?i).*_Avatar\\d*\\.txt$") || isAction, isBackground = name != null && name.matches("(?i).*_Background\\d*\\.txt$") || isAction;
        // Action editor: the answer's action text (Create actions was on for it), as written; an action text's Avatar editor and
        // Background editor: its answer's avatar and background texts, as written (each only when there is one).
        final java.util.Map<String, String> here = openFiles != null && !openFiles.isEmpty() ? openFiles : entryFiles;
        final String[] actionFile = parts && !isAction ? LogTools.siblingAnywhere(name, "Action", here) : null;
        final String[] avatarFile = isAction ? LogTools.siblingAnywhere(name, "Avatar", here) : null;
        final String[] backgroundFile = isAction ? LogTools.siblingAnywhere(name, "Background", here) : null;
        {
            // Avatar editor and Background editor: the person's fields, or the background's, in an editor of their own.
            LinearLayout row2 = app.row();
            row2.setPadding(app.dp(12), app.dp(6), app.dp(12), 0);
            java.util.List<TextView> eds = new java.util.ArrayList<TextView>();
            if (parts && !(isAvatar && isBackground)) {
                TextView avatar = app.outline(SHORT_AVATAR, false, v -> partEditor(app, name, t.getText().toString(), true));
                avatar.setTag("text-preview:avatar");
                TextView background = app.outline(SHORT_BACKGROUND, false, v -> partEditor(app, name, t.getText().toString(), false));
                background.setTag("text-preview:background");
                if (!isAvatar) eds.add(avatar);
                if (!isBackground) eds.add(background);
            }
            if (actionFile != null) {
                TextView action = app.outline(SHORT_ACTION, false, v -> preview(app, actionFile[0], actionFile[1]));
                action.setTag("text-preview:action");
                eds.add(action);
            }
            if (avatarFile != null) {
                TextView av = app.outline(SHORT_AVATAR, false, v -> preview(app, avatarFile[0], avatarFile[1]));
                av.setTag("text-preview:avatar");
                eds.add(av);
            }
            if (backgroundFile != null) {
                TextView bg = app.outline(SHORT_BACKGROUND, false, v -> preview(app, backgroundFile[0], backgroundFile[1]));
                bg.setTag("text-preview:background");
                eds.add(bg);
            }
            // Render: the text as it is now, rendered by SogniPadd with its Params (off the screen; Picture ready when it is made).
            TextView render = app.outline(RENDER, false, v -> testRender(app, name, t.getText().toString()));
            render.setTag("text-preview:render");
            eds.add(render);
            // Excl: the text selected into Auto-exclude's list (its whole sentence left out, or from there to the sentence's end).
            TextView excl = app.outline(EXCL, false, v -> excludeSelected(app, selected(t)));
            excl.setTag("text-preview:exclude");
            eds.add(excl);
            // 📖: the text selected into a word list (a synonym group of it, or a word of its own).
            TextView book = app.outline(BOOK, false, v -> toWordList(app, selected(t)));
            book.setTag("text-preview:wordlist");
            eds.add(book);
            for (TextView b : eds) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                lp.rightMargin = app.dp(6);
                row2.addView(b, lp);
            }
            android.widget.HorizontalScrollView row2Scroll = new android.widget.HorizontalScrollView(app);
            row2Scroll.addView(row2);
            col.addView(row2Scroll);
        }
        // The text takes the room left (it scrolls inside).
        col.addView(t, new LinearLayout.LayoutParams(-1, 0, 1f));
        // Save and Save as side by side, under the text on the left.
        LinearLayout bottom = app.row();
        bottom.setPadding(app.dp(12), app.dp(4), app.dp(12), 0);
        TextView save = app.outline("Save", false, v -> {
            if (where == null) SaveText.save(app, name, t.getText().toString());
            else saveBack(app, name, where, t.getText().toString());
        });
        save.setTag("text-preview:save");
        TextView saveAs = app.outline("Save as", false, v -> SaveText.save(app, name, t.getText().toString()));
        saveAs.setTag("text-preview:save-as");
        for (TextView b : new TextView[] {save, saveAs}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = app.dp(8);
            bottom.addView(b, lp);
        }
        col.addView(bottom);
        AlertDialog d = new AlertDialog.Builder(app).setTitle(title).setView(col).setPositiveButton("Close", null).create();
        self[0] = d;
        textPreview = d;
        d.show();
        // As tall as the screen allows.
        if (d.getWindow() != null) {
            int h = app.getResources().getDisplayMetrics().heightPixels;
            d.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, h * 92 / 100);
        }
        return d;
    }

    /** Avatar editor (`avatar`) or Background editor: that part of the text, in an editor of its own (Save asks where). */
    /** Cut into model's dialog, shown last (the tests). */
    static AlertDialog cutDialog;
    static String cutSaid;

    /**
     * Cut into model: the avatar text's main sections in a list; the one picked (Hair, say) goes into the Model
     * collection (made when missing), into its subcollection of that name (made when missing), as a text file.
     */
    static void cutIntoModel(final MainActivity app, final String name, final String text) {
        final java.util.List<String[]> secs = AnswerParts.sections(text);
        if (secs.isEmpty()) {
            app.setNow("No sections (bold headings) in this text to cut");
            return;
        }
        final android.widget.Spinner pick = new android.widget.Spinner(app);
        pick.setTag("cut-model-section");
        java.util.List<String> names = new java.util.ArrayList<String>();
        for (String[] s : secs) names.add(s[0]);
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, names);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        pick.setAdapter(ad);
        LinearLayout box = app.col();
        box.setPadding(app.dp(20), app.dp(8), app.dp(20), 0);
        box.addView(app.text("The section goes into the " + AnswerParts.MODEL + " collection, into a subcollection of its name.", 13, false));
        box.addView(pick);
        cutDialog = new AlertDialog.Builder(app).setTitle(AnswerParts.CUT_INTO_MODEL).setView(box)
            .setPositiveButton("OK", (d, w) -> {
                int at = pick.getSelectedItemPosition();
                if (at < 0 || at >= secs.size()) return;
                cutSaid = cutSection(app, name, secs.get(at)[0], secs.get(at)[1]);
                app.setNow(cutSaid);
                android.widget.Toast.makeText(app, cutSaid, android.widget.Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null).show();
    }

    /** The section's text kept as a file (the app's model folder) and linked into Model › <section>; what was done. */
    static String cutSection(MainActivity app, String name, String section, String body) {
        if (!CollectionsScreen.load(app)) return "Could not open the DB";
        MediaCollections.Collection model = MediaCollections.named(AnswerParts.MODEL);
        if (model == null) model = MediaCollections.add(AnswerParts.MODEL);
        MediaCollections.Container k = MediaCollections.kid(model.top, section);
        String stem = (name == null ? "avatar" : name).replaceAll("\\.[A-Za-z0-9]{1,5}$", "").replaceAll("-avatar$", "");
        String fileName = (stem + " - " + k.name + ".txt").replaceAll("[\\\\/:*?\"<>|]", "_");
        java.io.File dir = new java.io.File(new java.io.File(app.getFilesDir(), "model"), k.name.replaceAll("[\\\\/:*?\"<>|]", "_"));
        dir.mkdirs();
        java.io.File f = new java.io.File(dir, fileName);
        try {
            java.nio.file.Files.write(f.toPath(), body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ex) {
            return "Could not write " + fileName + ": " + ex.getMessage();
        }
        boolean added = MediaCollections.addEntry(k, MediaCollections.KIND_FILE, f.getAbsolutePath(), fileName, f.length());
        CollectionsScreen.save(app);
        return fileName + (added ? " added to " : " updated in ") + MediaCollections.path(model, k);
    }

    static void partEditor(MainActivity app, String name, String text, boolean avatar) {
        String part = AnswerParts.part(text, avatar);
        if (part.isEmpty()) {
            app.setNow("No " + (avatar ? "person (face, hair, clothing...)" : "background (background, lighting, scenery...)") + " fields in " + name);
            return;
        }
        String stem = name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
        textEditor(app, (avatar ? AnswerParts.AVATAR : AnswerParts.BACKGROUND) + ": " + name, stem + (avatar ? "-avatar.txt" : "-background.txt"), part, null, false);
    }

    /** One entry: its text (selectable), Copy, Export, Close; Delete above the text. */
    /** The log entry open (Image preview's Delete writes it again), and what its own Delete does after. */
    static Logs.Entry openEntry;
    static Runnable openDeleted;
    static AlertDialog deleteAsk;
    public static final String IMG_REMOVED = "Img removed";
    /** An empty answer's name (a refusal) in a batch log. */
    static final int EMPTY_RED = 0xFFFF5252;

    /** Image preview's Delete: asked; yes: the preview closed, the picture's file deleted, its name in the log made "Img removed". */
    static void askDelete(final MainActivity app, final String name, final String where) {
        deleteAsk = new AlertDialog.Builder(app).setTitle("Delete " + name + "?")
            .setMessage("The picture's file is deleted, and its name in this batch log becomes \"" + IMG_REMOVED + "\".")
            .setPositiveButton("Delete", (d, w) -> {
                if (PictureOffer.last != null) PictureOffer.last.dismiss();
                boolean gone = deleteFile(app, name, where);
                Logs.Entry e = openEntry;
                if (e != null) {
                    removeFromLog(e, name);
                    if (entry != null && entry.isShowing()) {
                        entry.dismiss();
                        open(app, e, openDeleted);
                    }
                }
                app.setNow((gone ? "Deleted " : "Could not delete the file of ") + name + "; the log says " + IMG_REMOVED);
            })
            .setNegativeButton("Cancel", null).show();
    }

    /** The file at `where` (a content:// address, Download/..., a path) deleted; whether it went. */
    static boolean deleteFile(MainActivity app, String name, String where) {
        if (where == null) return false;
        try {
            if (where.startsWith("content:")) {
                android.net.Uri u = android.net.Uri.parse(where);
                if (android.provider.DocumentsContract.isDocumentUri(app, u)) return android.provider.DocumentsContract.deleteDocument(app.getContentResolver(), u);
                return app.getContentResolver().delete(u, null, null) > 0;
            }
            if (where.startsWith("Download/")) {
                java.io.File f = new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), where.substring(9));
                if (f.isFile()) return f.delete();
                android.net.Uri u = DownloadsScreen.uriFor(app, where);
                return u != null && app.getContentResolver().delete(u, null, null) > 0;
            }
            java.io.File f = new java.io.File(where);
            return f.isFile() && f.delete();
        } catch (Exception ex) {
            return false;
        }
    }

    /** The entry's text with `name` (as a whole name) made "Img removed" and its hidden where-line left out. */
    static void removeFromLog(Logs.Entry e, String name) {
        try {
            String text = new String(java.nio.file.Files.readAllBytes(e.file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
            StringBuilder out = new StringBuilder();
            for (String line : text.split("\n", -1)) {
                if (line.startsWith(BatchLog.FILE_MARK + name + "\t")) continue;
                if (!line.startsWith(BatchLog.FILE_MARK)) {
                    for (int at = BatchLog.nameAt(line, name, 0); at >= 0; at = BatchLog.nameAt(line, name, 0)) line = line.substring(0, at) + IMG_REMOVED + line.substring(at + name.length());
                }
                out.append(line).append('\n');
            }
            String t = out.toString();
            if (!text.endsWith("\n") && t.endsWith("\n")) t = t.substring(0, t.length() - 1);
            java.nio.file.Files.write(e.file.toPath(), t.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // left as it was
        }
    }

    static AlertDialog extractDialog;
    /** What Extract said last (the tests). */
    static volatile String extractSaid = "";

    /** Extract: which sections (All, Avatar, Action, Background), then one file or a file each; written into Download. */
    static void extractAsk(final MainActivity app, final String text, final Logs.Entry e) {
        LinearLayout box = app.col();
        box.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        box.addView(app.text("The answers' sections to extract (the rest of the log is left out):", 13, false));
        final android.widget.CheckBox[] kinds = new android.widget.CheckBox[LogExtract.KINDS.length];
        for (int i = 0; i < kinds.length; i++) {
            kinds[i] = new android.widget.CheckBox(app);
            kinds[i].setText(LogExtract.KINDS[i]);
            kinds[i].setTag("extract-kind:" + LogExtract.KINDS[i]);
            box.addView(kinds[i]);
        }
        kinds[0].setChecked(true);
        for (int i = 1; i < kinds.length; i++) kinds[i].setChecked(true);
        // All: the three on or off together; one of them off: All off.
        kinds[0].setOnClickListener(v -> {
            for (int i = 1; i < kinds.length; i++) kinds[i].setChecked(kinds[0].isChecked());
        });
        for (int i = 1; i < kinds.length; i++) kinds[i].setOnCheckedChangeListener((b, on) -> kinds[0].setChecked(kinds[1].isChecked() && kinds[2].isChecked() && kinds[3].isChecked()));
        final android.widget.RadioGroup how = new android.widget.RadioGroup(app);
        android.widget.RadioButton one = new android.widget.RadioButton(app);
        one.setText("Into one file");
        one.setId(1);
        one.setTag("extract-one-file");
        android.widget.RadioButton each = new android.widget.RadioButton(app);
        each.setText("Into separate files (a folder in Download)");
        each.setId(2);
        each.setTag("extract-separate");
        how.addView(one);
        how.addView(each);
        how.check(1);
        box.addView(how);
        extractDialog = new AlertDialog.Builder(app).setTitle(LogExtract.EXTRACT + ": " + e.title).setView(box)
            .setPositiveButton(LogExtract.EXTRACT, (d, w) -> extract(app, text, e, kinds[1].isChecked(), kinds[2].isChecked(), kinds[3].isChecked(), how.getCheckedRadioButtonId() == 1))
            .setNegativeButton("Cancel", null).show();
    }

    static void extract(final MainActivity app, final String text, final Logs.Entry e, final boolean avatar, final boolean action, final boolean background, final boolean oneFile) {
        if (!avatar && !action && !background) {
            extractSaid = "Nothing to extract: tick a kind of section";
            app.setNow(extractSaid);
            return;
        }
        new Thread(() -> {
            String s;
            try {
                java.util.List<String[]> pieces = LogExtract.pieces(text, avatar, action, background, TextReady.setting(app.getFilesDir(), "SogniChat.java"));
                String base = ("log-" + e.title).replaceAll("[\\\\/:*?\"<>|]+", "_").replaceAll("\\s+", "_");
                if (base.length() > 60) base = base.substring(0, 60);
                base += "-" + LogExtract.said(avatar, action, background);
                if (pieces.isEmpty()) s = "No such sections in the log's answers";
                else {
                    final String b = base;
                    final java.util.List<String> at = new java.util.ArrayList<String>();
                    final java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
                    app.runOnUiThread(() -> {
                        try {
                            if (oneFile) at.add(ArtJava.publish(app, b + ".txt", LogExtract.bytes(LogExtract.oneFile(pieces)), null));
                            else for (String[] p : pieces) at.add(ArtJava.publish(app, p[0], LogExtract.bytes(p[1]), b));
                        } catch (Exception ignored) {
                            // said below
                        }
                        done.countDown();
                    });
                    done.await(60, java.util.concurrent.TimeUnit.SECONDS);
                    int ok = 0;
                    for (String a : at) if (a != null) ok++;
                    s = ok == 0 ? "Could not write the sections" : oneFile ? "Extracted " + pieces.size() + " sections into one file: " + at.get(0)
                        : "Extracted " + ok + " sections into separate files: Download/" + b;
                }
            } catch (Exception ex) {
                s = "Could not extract: " + ex.getMessage();
            }
            extractSaid = s;
            final String m = s;
            app.runOnUiThread(() -> {
                app.setNow(m);
                android.widget.Toast.makeText(app, m, 1).show();
            });
        }, "pulsekit-log-extract").start();
    }

    /** A film script entry's picture thumbnail (null: none kept); a tap: the picture full screen (its thumbnail when the picture is gone). */
    /** The Film scripts log's videos in order: {entry, video, where}, its entries newest first, each entry's videos as written. */
    static java.util.List<Object[]> filmVideos() {
        java.util.List<Object[]> out = new java.util.ArrayList<Object[]>();
        for (Logs.Entry e : Logs.entries(Logs.FILMS)) {
            String t = Logs.text(e);
            java.util.Map<String, String> files = BatchLog.files(t);
            for (String v : Logs.videosOf(t)) out.add(new Object[] {e, v, files.containsKey(v) ? files.get(v) : v});
        }
        return out;
    }

    /** ◀ Prev and Next ▶ for a film video: the videos before and after it in the Film scripts log; null when it is the only one. */
    static Runnable[] filmNav(final MainActivity app, Logs.Entry film, String name) {
        java.util.List<Object[]> all = filmVideos();
        int at = -1;
        for (int i = 0; i < all.size(); i++) if (((Logs.Entry) all.get(i)[0]).file.equals(film.file) && name.equals(all.get(i)[1])) at = i;
        if (at < 0 || all.size() < 2) return null;
        final Object[] prev = at > 0 ? all.get(at - 1) : null, next = at + 1 < all.size() ? all.get(at + 1) : null;
        return new Runnable[] {prev == null ? null : () -> filmVideoOpen(app, prev), next == null ? null : () -> filmVideoOpen(app, next), null};
    }

    /** A film video opened from the arrows: its entry the one open, as a tap on its name there. */
    static void filmVideoOpen(MainActivity app, Object[] v) {
        Logs.Entry e = (Logs.Entry) v[0];
        openEntry = e;
        entryFiles = BatchLog.files(Logs.text(e));
        inputs = new java.util.HashSet<String>();
        preview(app, (String) v[1], (String) v[2]);
    }

    /** What ReRender did last (the tests). */
    static volatile String rerenderSaid;

    /**
     * ReRender a film video: made by SogniVideo or Sogni_RTV (Auto render the video), its picture and the script sent there again;
     * else (Render: SogniTextVideo) Render's question again. The new video is linked to the entry too.
     */
    static void filmRerender(final MainActivity app, final Logs.Entry e, String video) {
        final String text = Logs.text(e);
        String by = Logs.videoProgramOf(text, video);
        // (A video Auto render the video made before its program was written down: "<picture>_video", SogniVideo's.)
        if (by.isEmpty() && video.replaceAll("\\.[A-Za-z0-9]{1,5}$", "").matches(".*_video(\\s*\\(\\d+\\))?")) by = ProgramParams.FILM_VIDEO_PROGRAMS[0];
        final String program = by;
        final String script = Logs.scriptOf(text);
        if (!java.util.Arrays.asList(ProgramParams.FILM_VIDEO_PROGRAMS).contains(program)) {
            askRender(app, e, "Film_script_" + e.file.getName().replaceAll("\\.[^.]*$", ""), script, text, () -> open(app, e, openDeleted == null ? () -> {} : openDeleted));
            return;
        }
        final String[] pic = Logs.pictureOf(text);
        if (pic == null) {
            rerenderSaid = "ReRender: this entry has no picture to send";
            app.setNow(rerenderSaid);
            return;
        }
        app.setNow("ReRender: reading " + pic[0] + "\u2026");
        new Thread(() -> {
            byte[] b = BatchZip.read(app, pic[0], pic[1]);
            if (b == null) try {
                java.io.InputStream in = open(app, pic[0], pic[1], 7);
                if (in != null) b = readAll(in);
            } catch (Exception ignored) {
                // said below
            }
            java.io.File kept = null;
            if (b != null) try {
                java.io.File dir = new java.io.File(app.getCacheDir(), "film-rerender");
                dir.mkdirs();
                kept = new java.io.File(dir, pic[0]);
                java.nio.file.Files.write(kept.toPath(), b);
            } catch (Exception ex) {
                kept = null;
            }
            final java.io.File local = kept;
            app.runOnUiThread(() -> {
                if (local == null) {
                    rerenderSaid = "ReRender: " + pic[0] + " was not found (tap its name in the entry to look for it)";
                    app.setNow(rerenderSaid);
                    return;
                }
                if (VideoOffer.last != null && VideoOffer.last.dialog != null && VideoOffer.last.dialog.isShowing()) VideoOffer.last.dialog.dismiss();
                Logs.filmSendAgain(program, pic[0], local.getPath(), script, e.file);
                rerenderSaid = "ReRender: " + pic[0] + " and its script to " + SogniSections.app(program) + " again (the new video linked to the script)";
                app.setNow(rerenderSaid);
                if (app.pyJav != null) app.pyJav.pkStartFilmVideos();
            });
        }, "pulsekit-film-rerender").start();
    }

    /** A film entry's videos' thumbnails in a row (null: none kept); a tap opens the video as its name in the entry does. */
    static android.view.View filmVideoThumbs(final MainActivity app, final Logs.Entry e, String text) {
        final java.util.Map<String, String> files = BatchLog.files(text);
        LinearLayout row = app.row();
        int n = 0;
        for (final String v : Logs.videosOf(text)) {
            java.io.File t = Logs.videoThumbOf(e.file, v);
            android.graphics.Bitmap bm = t.isFile() ? android.graphics.BitmapFactory.decodeFile(t.getPath()) : null;
            if (bm == null) continue;
            android.widget.ImageView iv = new android.widget.ImageView(app);
            iv.setTag("logs-film-video-thumb:" + v);
            iv.setImageBitmap(bm);
            iv.setAdjustViewBounds(true);
            iv.setMaxHeight(app.dp(120));
            iv.setContentDescription(v);
            iv.setOnClickListener(x -> {
                openEntry = e;
                entryFiles = files;
                inputs = new java.util.HashSet<String>();
                preview(app, v, files.containsKey(v) ? files.get(v) : v);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = app.dp(8);
            row.addView(iv, lp);
            n++;
        }
        if (n == 0) return null;
        android.widget.HorizontalScrollView strip = new android.widget.HorizontalScrollView(app);
        strip.setTag("logs-film-video-thumbs");
        strip.addView(row);
        strip.setPadding(app.dp(14), app.dp(8), app.dp(14), 0);
        return strip;
    }

    static android.view.View filmThumb(final MainActivity app, final Logs.Entry e, String text) {
        final java.io.File f = Logs.thumbOf(e.file);
        final String[] pic = Logs.pictureOf(text);
        if (!f.isFile() || pic == null) return null;
        android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeFile(f.getPath());
        if (bm == null) return null;
        android.widget.ImageView iv = new android.widget.ImageView(app);
        iv.setTag("logs-film-thumb");
        iv.setImageBitmap(bm);
        iv.setAdjustViewBounds(true);
        iv.setMaxHeight(app.dp(160));
        iv.setScaleType(android.widget.ImageView.ScaleType.FIT_START);
        iv.setContentDescription(pic[0]);
        iv.setOnClickListener(v -> filmPicture(app, e));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(app.dp(14), app.dp(8), app.dp(14), 0);
        iv.setLayoutParams(lp);
        return iv;
    }

    /** A film script's text in a text preview (Copy, Save as...). */
    static void filmScriptShow(final MainActivity app, Logs.Entry e) {
        final String script = Logs.scriptOf(Logs.text(e));
        TextView t = app.text(script, 14, false);
        t.setTag("film-script-text");
        t.setTextIsSelectable(true);
        t.setPadding(app.dp(18), app.dp(8), app.dp(18), app.dp(8));
        ScrollView sv = new ScrollView(app);
        sv.addView(t);
        // Back to video: the video's preview is under it.
        lastFilmScript = new AlertDialog.Builder(app).setTitle("Film script").setView(sv).setPositiveButton("Back to video", null)
            .setNeutralButton("Copy", (d, w) -> {
                android.content.ClipboardManager clips = (android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                if (clips != null) clips.setPrimaryClip(android.content.ClipData.newPlainText("Film script", script));
                app.setNow("Film script copied");
            }).show();
    }

    /** The film script window shown last (the tests). */
    static AlertDialog lastFilmScript;

    /** What the last film picture shown was (the tests). */
    static volatile String filmPictureSaid;

    /** A film script's picture full screen: found where it was kept or moved to, else its thumbnail (said so); a word when neither. */
    static void filmPicture(final MainActivity app, final Logs.Entry e) {
        final String[] pic = Logs.pictureOf(Logs.text(e));
        if (pic == null) return;
        final java.io.File f = Logs.thumbOf(e.file);
        {
            app.setNow("Opening " + pic[0] + "\u2026");
            new Thread(() -> {
                byte[] b = BatchZip.read(app, pic[0], pic[1]);
                // (Moved: the Default move folders and Avatar_Randomizer's Output folders looked in too.)
                if (b == null) try {
                    java.io.InputStream in = open(app, pic[0], pic[1], 7);
                    if (in != null) b = readAll(in);
                } catch (Exception ignored) {
                    // its thumbnail
                }
                boolean small = b == null;
                if (small) try {
                    b = java.nio.file.Files.readAllBytes(f.toPath());
                } catch (Exception ex) {
                    b = null;
                }
                final byte[] got = b;
                app.runOnUiThread(() -> {
                    if (got == null) {
                        filmPictureSaid = pic[0] + " was not found, nor its thumbnail";
                        app.setNow(filmPictureSaid);
                        android.widget.Toast.makeText(app, filmPictureSaid, android.widget.Toast.LENGTH_LONG).show();
                        return;
                    }
                    filmPictureSaid = pic[0] + (small ? " (thumbnail)" : "");
                    PictureOffer.fullScreen(app, pic[0] + (small ? " (its thumbnail: the picture was not found)" : ""), got);
                });
            }, "pulsekit-film-picture").start();
        }
    }

    static void open(final MainActivity app, final Logs.Entry e, final Runnable deleted) {
        openEntry = e;
        openDeleted = deleted;
        final String text = Logs.text(e);
        // Batches: the hidden lines (where its files are) left out, and the files' names open their previews.
        final boolean batch = BatchLog.TYPE.equals(e.type);
        // (Another log with files named, Words and groups: its names open their previews too.)
        final boolean named = batch || text.startsWith(BatchLog.FILE_MARK) || text.contains("\n" + BatchLog.FILE_MARK) || text.contains("\n" + BatchLog.TEXT_MARK);
        final String shown = named ? BatchLog.shown(text) : text;
        TextView body = app.text(shown, 11, false);
        body.setTag("logs-text");
        body.setTypeface(android.graphics.Typeface.MONOSPACE);
        final java.util.Map<String, String> files = named ? BatchLog.files(text) : new java.util.HashMap<String, String>();
        openFiles = files;
        // Texts with no file (an unmatched answer not written): their names show the text kept in the log.
        final java.util.Map<String, String> kept = named ? BatchLog.texts(text) : new java.util.HashMap<String, String>();
        if (!files.isEmpty() || !kept.isEmpty() || batch && shown.contains(ChatFolder.EMPTY_MARK)) {
            android.text.SpannableString s = new android.text.SpannableString(shown);
            for (final java.util.Map.Entry<String, String> k : kept.entrySet()) {
                if (files.containsKey(k.getKey())) continue;
                for (int at = BatchLog.nameAt(shown, k.getKey(), 0); at >= 0; at = BatchLog.nameAt(shown, k.getKey(), at + k.getKey().length())) {
                    s.setSpan(new android.text.style.ClickableSpan() {
                        @Override
                        public void onClick(android.view.View v) {
                            previewed = null;
                            previewedAt = null;
                            show(app, k.getKey(), k.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        }
                    }, at, at + k.getKey().length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            // An answer empty once processed (a refusal): its name in red.
            for (int at = shown.indexOf(ChatFolder.EMPTY_MARK); at >= 0; at = shown.indexOf(ChatFolder.EMPTY_MARK, at + 1)) {
                int from = at;
                while (from > 0 && !Character.isWhitespace(shown.charAt(from - 1))) from--;
                if (from < at) s.setSpan(new android.text.style.ForegroundColorSpan(EMPTY_RED), from, at, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            for (final java.util.Map.Entry<String, String> f : files.entrySet()) {
                for (int at = BatchLog.nameAt(shown, f.getKey(), 0); at >= 0; at = BatchLog.nameAt(shown, f.getKey(), at + f.getKey().length())) {
                    s.setSpan(new android.text.style.ClickableSpan() {
                        @Override
                        public void onClick(android.view.View v) {
                            media = mediaOf(files);
                            entryFiles = files;
                            mates = matesOf(shown, files);
                            inputs = inputsOf(shown, files);
                            entryShown = shown;
                            preview(app, f.getKey(), files.containsKey(f.getKey()) ? files.get(f.getKey()) : f.getValue());
                        }
                    }, at, at + f.getKey().length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    // An action text (Create actions): amber and italic, found at a glance among the many names.
                    if (f.getKey().matches(ACTION_NAME)) {
                        s.setSpan(new android.text.style.ForegroundColorSpan(ACTION_AMBER), at, at + f.getKey().length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        s.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.ITALIC), at, at + f.getKey().length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    // The name's number (Testi_79's 79) in white and bold: a file found at a glance.
                    int[] num = numberIn(f.getKey());
                    if (num != null) {
                        s.setSpan(new android.text.style.ForegroundColorSpan(0xFFFFFFFF), at + num[0], at + num[1], android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        s.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), at + num[0], at + num[1], android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }
            }
            // A video batch's pictures (each run's copy, not kept: no address in the log): their names open the film entry's picture.
            if (batch) {
                java.util.regex.Matcher pm = java.util.regex.Pattern.compile("(?<![\\w.-])[\\w.()-]+\\.(?:png|jpe?g|webp)(?![\\w.-])").matcher(shown);
                while (pm.find()) {
                    final String pn = pm.group();
                    if (files.containsKey(pn) || kept.containsKey(pn)) continue;
                    s.setSpan(new android.text.style.ClickableSpan() {
                        @Override
                        public void onClick(android.view.View v) {
                            app.setNow("Opening " + pn + "\u2026");
                            new Thread(() -> {
                                final Logs.Entry fe = Logs.filmOfPicture(pn);
                                app.runOnUiThread(() -> {
                                    if (fe != null) filmPicture(app, fe);
                                    else preview(app, pn, pn);
                                });
                            }, "pulsekit-video-picture").start();
                        }
                    }, pm.start(), pm.end(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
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

        // Previous and Next: the entry before and after this one in its type's list (Batches: the batch logs).
        final java.util.List<Logs.Entry> same = Logs.entries(e.type);
        int at = -1;
        for (int i = 0; i < same.size(); i++) if (same.get(i).file.equals(e.file)) at = i;
        // The list is newest first: Previous is the older one (below), Next the newer one (above).
        final Logs.Entry older = at >= 0 && at + 1 < same.size() ? same.get(at + 1) : null, newer = at > 0 ? same.get(at - 1) : null;
        TextView prevE = app.outline("\u25c0 Previous", false, v -> {
            if (older != null) open(app, older, deleted);
        });
        prevE.setTag("logs-previous");
        TextView nextE = app.outline("Next \u25b6", false, v -> {
            if (newer != null) open(app, newer, deleted);
        });
        nextE.setTag("logs-next");
        if (older == null) prevE.setAlpha(0.4f);
        if (newer == null) nextE.setAlpha(0.4f);
        // Refresh: the entry read again (a batch going on writes to it), where it was scrolled to.
        final ScrollView[] scrolled = {null};
        TextView refresh = app.outline("Refresh", false, v -> {
            refreshY = scrolled[0] == null ? 0 : scrolled[0].getScrollY();
            open(app, e, deleted);
        });
        refresh.setTag("logs-refresh");
        for (TextView b : new TextView[] {prevE, nextE}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = app.dp(8);
            top.addView(b, lp);
        }
        col.addView(top);
        // The second row: Refresh, a batch's Zip (its log and files, to send as samples) and Randomize (a character from its
        // texts' properties), and 🔍 (a text looked for in the entry).
        LinearLayout row2 = app.row();
        row2.setPadding(app.dp(14), app.dp(4), app.dp(14), 0);
        java.util.List<TextView> second = new java.util.ArrayList<TextView>();
        second.add(refresh);
        // A film script's entry: Render runs SogniTextVideo on its script (the results tried out).
        if (Logs.FILMS.equals(e.type) && !Logs.scriptOf(text).isEmpty()) {
            TextView render = app.outline("Render", false, v -> filmRender(app, e, text));
            render.setTag("logs-film-render");
            second.add(render);
            // Edit: which version (when both), then its own window: Save, Save as, Render.
            TextView edit = app.outline("Edit", false, v -> filmEditAsk(app, e, text));
            edit.setTag("logs-film-edit");
            second.add(edit);
            // Reference: its picture and a version of its text to a program that takes pictures (tried out there).
            if (Logs.pictureOf(text) != null) {
                TextView ref = app.outline("Reference", false, v -> filmReference(app, e, text));
                ref.setTag("logs-film-reference");
                second.add(ref);
            }
        }
        // A SogniChat run's log with answers (a folder run cut short: not saved): its answers made again and saved.
        // (On the second row: the first one is full with Delete, Previous and Next.)
        if (ChatRecover.has(text)) {
            TextView recover = app.outline(RECOVER, false, v -> recoverAnswers(app, text, e));
            recover.setTag("logs-recover-answers");
            second.add(recover);
        }
        // Extract: the answers' sections in the log (Avatar, Action, Background), the rest of the log left out.
        if (LogExtract.has(text)) {
            TextView ex = app.outline(LogExtract.EXTRACT, false, v -> extractAsk(app, text, e));
            ex.setTag("logs-extract");
            second.add(ex);
        }
        if (batch) {
            TextView zip = app.outline(BatchZip.ZIP, false, v -> BatchZip.ask(app, java.util.Collections.singletonList(e), BatchZip.nameOf(e)));
            zip.setTag("logs-zip");
            TextView random = app.outline(RANDOM, false, v -> randomize(app, BatchLog.files(text)));
            random.setTag("logs-randomize");
            // Open in Avatar editor: the entry's avatar and action texts with their pictures.
            TextView avatars = app.outline(AVATAR_EDITOR, false, v -> AvatarEditorScreen.openFiles(app, BatchLog.files(text), e.title));
            avatars.setTag("logs-avatar-editor");
            second.add(zip);
            second.add(random);
            second.add(avatars);
        }
        // Not sorted: the text selected in it into the Action table (what the parts did not take as her action, by hand).
        final boolean unsorted = Logs.UNSORTED.equals(e.type);
        final TextView picked = body;
        // (Nothing selected: the text copied, the selection's Copy; the floating button below works where the rows scrolled away.)
        final android.view.View.OnClickListener putActions = v -> {
            String clip = null;
            android.content.ClipboardManager clips = (android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            if (clips != null && clips.hasPrimaryClip() && clips.getPrimaryClip().getItemCount() > 0) {
                CharSequence c = clips.getPrimaryClip().getItemAt(0).getText();
                clip = c == null ? null : c.toString();
            }
            final String[] got = Logs.selectedForActions(shown, picked.getSelectionStart(), picked.getSelectionEnd(), clip);
            if (got == null) {
                app.setNow(Logs.TO_ACTIONS_NONE);
                android.widget.Toast.makeText(app, Logs.TO_ACTIONS_NONE, android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            // Into which group: by the Action tab's word lists, none, or one of the table's groups (Cancel: nothing added).
            final java.util.List<String> groups = Logs.actionGroupChoices();
            actionsAsk = new android.app.AlertDialog.Builder(app).setTitle(Logs.TO_ACTIONS + ": into which group?").setItems(groups.toArray(new String[0]), (d, w) -> {
                String said = Logs.addAction(got, groups.get(w));
                actionsSaid = said;
                app.setNow(said);
                android.widget.Toast.makeText(app, said, android.widget.Toast.LENGTH_LONG).show();
            }).setNegativeButton("Cancel", null).show();
        };
        // A long press: the selection (or the text copied) into one of the Action tab's word lists (its group asked).
        final android.view.View.OnLongClickListener wordActions = v -> {
            String clip = null;
            android.content.ClipboardManager clips = (android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            if (clips != null && clips.hasPrimaryClip() && clips.getPrimaryClip().getItemCount() > 0) {
                CharSequence c = clips.getPrimaryClip().getItemAt(0).getText();
                clip = c == null ? null : c.toString();
            }
            String[] got = Logs.selectedForActions(shown, picked.getSelectionStart(), picked.getSelectionEnd(), clip);
            toWordList(app, got == null ? "" : got[1].replaceAll("\\s+", " ").trim(), 1);
            return true;
        };
        if (unsorted) {
            TextView toActions = app.outline(Logs.TO_ACTIONS, false, putActions);
            toActions.setTag("logs-to-actions");
            toActions.setOnLongClickListener(wordActions);
            second.add(toActions);
        }
        final ScrollView[] scrolledFind = scrolled;
        TextView find = app.outline("\uD83D\uDD0D", false, v -> findIn(app, body, scrolledFind[0]));
        find.setTag("logs-find");
        find.setContentDescription("Find in this entry");
        second.add(find);
        for (TextView b : second) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = app.dp(8);
            row2.addView(b, lp);
        }
        col.addView(row2);
        // A film script's avatar picture (rendered from the same answer): its thumbnail, a tap opens it on the whole screen.
        android.view.View thumb = Logs.FILMS.equals(e.type) ? filmThumb(app, e, text) : null;
        if (thumb != null) col.addView(thumb);
        // Its videos' thumbnails (their first frames): a tap plays the video.
        android.view.View vthumbs = Logs.FILMS.equals(e.type) ? filmVideoThumbs(app, e, text) : null;
        if (vthumbs != null) col.addView(vthumbs);
        col.addView(body);
        final ScrollView scroll = new ScrollView(app);
        scroll.addView(col);
        scrolled[0] = scroll;
        entryScroll = scroll;
        // ▲ and ▼: the text moved a page up or down (a long log by hand took many swipes), at the window's bottom right.
        android.widget.FrameLayout frame = new android.widget.FrameLayout(app);
        frame.addView(scroll, new android.widget.FrameLayout.LayoutParams(-1, -2));
        LinearLayout pages = app.col();
        TextView up = app.outline("\u25b2", false, v -> scroll.smoothScrollBy(0, -Math.max(app.dp(100), scroll.getHeight() - app.dp(40))));
        up.setTag("logs-page-up");
        TextView down = app.outline("\u25bc", false, v -> scroll.smoothScrollBy(0, Math.max(app.dp(100), scroll.getHeight() - app.dp(40))));
        down.setTag("logs-page-down");
        java.util.List<TextView> floating = new java.util.ArrayList<TextView>(java.util.Arrays.asList(up, down));
        if (unsorted) {
            // \u2192A: Selected \u2192 Actions where the text is, the top rows scrolled away.
            TextView acts = app.outline("\u2192A", false, putActions);
            acts.setTag("logs-to-actions-float");
            acts.setContentDescription(Logs.TO_ACTIONS);
            acts.setOnLongClickListener(wordActions);
            floating.add(0, acts);
        }
        for (TextView b : floating) {
            b.setAlpha(0.85f);
            b.setGravity(android.view.Gravity.CENTER);
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(app.dp(44), app.dp(44));
            pl.topMargin = app.dp(6);
            pages.addView(b, pl);
        }
        android.widget.FrameLayout.LayoutParams fl = new android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.BOTTOM | android.view.Gravity.END);
        fl.rightMargin = app.dp(10);
        fl.bottomMargin = app.dp(8);
        frame.addView(pages, fl);
        if (refreshY > 0) {
            final int y = refreshY;
            scroll.post(() -> scroll.scrollTo(0, y));
        }
        refreshY = 0;
        if (entry != null && entry.isShowing()) entry.dismiss();
        entry = new AlertDialog.Builder(app).setTitle(e.type + ": " + e.title).setView(frame)
            // (A film script with both versions: which one is asked first; its version taken.)
            .setPositiveButton("Copy", (d, w) -> filmChoice(app, e, text, shown, "Copy", t -> {
                android.content.ClipboardManager clips = (android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                clips.setPrimaryClip(android.content.ClipData.newPlainText("Pulsekit log", t));
                app.setNow("Copied " + (t == shown ? "the log entry" : "the film script") + " (" + t.length() + " characters)");
            }))
            .setNeutralButton("Export", (d, w) -> filmChoice(app, e, text, shown, "Export", t -> SaveText.save(app, Logs.exportName(e.type), t)))
            .setNegativeButton("Close", null)
            .create();
        // Kept while it is open (Pulsekit closed on it opens it again); Close forgets it.
        remember(app, ENTRY, e.file.getAbsolutePath());
        final AlertDialog opened = entry;
        entry.setOnDismissListener(d -> {
            if (entry == opened && !app.isFinishing()) remember(app, ENTRY, null);
        });
        entry.show();
    }
}
