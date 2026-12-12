package pulsekit;

import android.app.AlertDialog;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Background editor and Action editor (the Avatar editor's File menu): the database's Background or Action
 * table (SogniChat's Process backgrounds only, Process actions). A search, the rows (a tap edits one, its
 * box selects it), Select all, Extract (the selected rows, or all found, into a zip in Download) and Delete.
 */
final class PartTableScreen {
    private PartTableScreen() {}

    static AlertDialog last, editWin;
    /** What it said last (the tests). */
    static volatile String said = "";
    /** The rows ticked, by id. */
    static final java.util.Set<Long> PICKED = new java.util.HashSet<Long>();

    static void say(MainActivity app, String s) {
        said = s;
        app.setNow(s);
        android.widget.Toast.makeText(app, s, 0).show();
    }

    /** The table's editor (PromptVault.BACKGROUND_PART or ACTION_PART); the database read off the main thread. */
    static void show(final MainActivity app, final int kind) {
        show(app, kind, "");
    }

    static void show(final MainActivity app, final int kind, final String term) {
        new Thread(() -> {
            java.util.List<PromptVault.PartRow> all;
            String err = null;
            try {
                all = PromptVault.open(app.getFilesDir()).parts(kind);
            } catch (Exception ex) {
                all = new java.util.ArrayList<PromptVault.PartRow>();
                err = ex.getMessage();
            }
            final java.util.List<PromptVault.PartRow> rows = all;
            final java.util.List<PromptVault.PartRow> found = PartTables.search(all, term);
            final String e = err;
            app.runOnUiThread(() -> {
                if (e != null) say(app, "Could not open the database: " + e);
                build(app, kind, rows, found, term);
            });
        }, "pulsekit-part-table").start();
    }

    static void build(final MainActivity app, final int kind, final java.util.List<PromptVault.PartRow> all, final java.util.List<PromptVault.PartRow> found, String term) {
        if (last != null && last.isShowing()) last.dismiss();
        // (Ticks of rows gone, a delete's: forgotten.)
        java.util.Set<Long> ids = new java.util.HashSet<Long>();
        for (PromptVault.PartRow r : all) ids.add(r.id);
        PICKED.retainAll(ids);
        LinearLayout col = app.col();
        col.setPadding(app.dp(12), app.dp(6), app.dp(12), app.dp(6));
        LinearLayout top = app.row();
        final EditText t = new EditText(app);
        t.setHint("Words in a text or an answer's name (* and ? as wildcards)");
        t.setSingleLine(true);
        t.setText(term);
        t.setTag("part-table-term");
        top.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView go = app.outline("🔍", false, v -> show(app, kind, t.getText().toString()));
        go.setTag("part-table-search");
        top.addView(go);
        col.addView(top);
        final TextView count = app.text("", 13, false);
        count.setTag("part-table-count");
        col.addView(count);
        final java.util.List<CheckBox> boxes = new java.util.ArrayList<CheckBox>();
        final Runnable counted = () -> count.setText(found.size() + " of " + all.size() + (found.size() > PartTables.SHOWN ? " (the first " + PartTables.SHOWN + " shown; search to narrow)" : "")
            + (PICKED.isEmpty() ? "" : " · " + PICKED.size() + " selected"));
        if (all.isEmpty()) col.addView(app.text("Nothing here yet. SogniChat's " + (kind == PromptVault.ACTION_PART ? "Process actions (Avatar tab)" : "Process backgrounds only (bg tab)") + " fills it.", 14, false));
        for (int i = 0; i < found.size() && i < PartTables.SHOWN; i++) {
            final PromptVault.PartRow r = found.get(i);
            LinearLayout row = app.row();
            final CheckBox box = new CheckBox(app);
            box.setTag("part-table-pick:" + i);
            box.setChecked(PICKED.contains(r.id));
            box.setOnCheckedChangeListener((b, on) -> {
                if (on) PICKED.add(r.id);
                else PICKED.remove(r.id);
                counted.run();
            });
            boxes.add(box);
            row.addView(box);
            TextView n = app.text(PartTables.said(r), 13, false);
            n.setTag("part-table-row:" + i);
            n.setPadding(app.dp(4), 0, 0, 0);
            n.setOnClickListener(v -> edit(app, kind, r, t.getText().toString()));
            row.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = app.dp(4);
            col.addView(row, lp);
        }
        counted.run();
        // Select all (the rows found), Extract, Delete.
        LinearLayout tools = app.row();
        TextView selectAll = app.outline("Select all", false, v -> {
            boolean on = false;
            for (CheckBox b : boxes) if (!b.isChecked()) on = true;
            for (PromptVault.PartRow r : found) {
                if (on) PICKED.add(r.id);
                else PICKED.remove(r.id);
            }
            for (CheckBox b : boxes) b.setChecked(on);
            counted.run();
        });
        selectAll.setTag("part-table-select-all");
        TextView extract = app.outline("Extract", false, v -> extract(app, kind, found));
        extract.setTag("part-table-extract");
        TextView delete = app.outline("Delete", false, v -> delete(app, kind, t.getText().toString()));
        delete.setTag("part-table-delete");
        for (TextView b : new TextView[] {selectAll, extract, delete}) {
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2);
            bl.rightMargin = app.dp(6);
            tools.addView(b, bl);
        }
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = app.dp(8);
        col.addView(tools, tl);
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        last = new AlertDialog.Builder(app).setTitle(PartTables.title(kind) + " · " + all.size()).setView(sv).setNegativeButton("Close", null).show();
    }

    /** A row in an editor of its own: Save keeps the text, Delete takes the row out. */
    static void edit(final MainActivity app, final int kind, final PromptVault.PartRow r, final String term) {
        final EditText e = new EditText(app);
        e.setText(r.text);
        e.setTag("part-table-text");
        e.setMinLines(6);
        e.setGravity(android.view.Gravity.TOP);
        ScrollView sv = new ScrollView(app);
        LinearLayout col = app.col();
        col.setPadding(app.dp(12), app.dp(6), app.dp(12), app.dp(6));
        if (r.source != null && !r.source.isEmpty()) col.addView(app.text("From " + r.source, 13, false));
        col.addView(e);
        sv.addView(col);
        editWin = new AlertDialog.Builder(app).setTitle(PartTables.word(kind) + " " + r.id).setView(sv)
            .setPositiveButton("Save", (d, w) -> {
                final String text = e.getText().toString();
                new Thread(() -> {
                    String s;
                    try {
                        s = PromptVault.open(app.getFilesDir()).updatePart(r.id, text) ? "Saved" : "It is not in the table any more";
                    } catch (Exception ex) {
                        s = "Could not save: " + ex.getMessage();
                    }
                    final String m = s;
                    app.runOnUiThread(() -> {
                        say(app, m);
                        show(app, kind, term);
                    });
                }, "pulsekit-part-save").start();
            })
            .setNeutralButton("Delete", (d, w) -> {
                PICKED.clear();
                PICKED.add(r.id);
                delete(app, kind, term);
            })
            .setNegativeButton("Close", null).show();
    }

    /** The rows ticked deleted (asked first). */
    static void delete(final MainActivity app, final int kind, final String term) {
        if (PICKED.isEmpty()) {
            say(app, "Select the rows to delete first");
            return;
        }
        final java.util.Set<Long> ids = new java.util.HashSet<Long>(PICKED);
        new AlertDialog.Builder(app).setTitle("Delete " + ids.size() + (ids.size() == 1 ? " row" : " rows") + "?")
            .setMessage("From the " + PartTables.word(kind) + " table. This can't be undone.")
            .setPositiveButton("Delete", (d, w) -> new Thread(() -> {
                String s;
                try {
                    int n = PromptVault.open(app.getFilesDir()).removeParts(ids);
                    s = "Deleted " + n + (n == 1 ? " row" : " rows");
                    PICKED.removeAll(ids);
                } catch (Exception ex) {
                    s = "Could not delete: " + ex.getMessage();
                }
                final String m = s;
                app.runOnUiThread(() -> {
                    say(app, m);
                    show(app, kind, term);
                });
            }, "pulsekit-part-delete").start())
            .setNegativeButton("Cancel", null).show();
    }

    /** Extract: the selected rows (none selected: all the search found) into background-table.zip / action-table.zip in Download. */
    static void extract(final MainActivity app, final int kind, final java.util.List<PromptVault.PartRow> all) {
        final java.util.List<PromptVault.PartRow> rows = new java.util.ArrayList<PromptVault.PartRow>();
        for (PromptVault.PartRow r : all) if (PICKED.isEmpty() || PICKED.contains(r.id)) rows.add(r);
        // (Rows ticked under another search: the ticked ones from the whole table.)
        if (!PICKED.isEmpty() && rows.size() < PICKED.size()) {
            try {
                rows.clear();
                for (PromptVault.PartRow r : PromptVault.open(app.getFilesDir()).parts(kind)) if (PICKED.contains(r.id)) rows.add(r);
            } catch (Exception ignored) {
                // the ones found
            }
        }
        if (rows.isEmpty()) {
            say(app, "The " + PartTables.word(kind) + " table is empty");
            return;
        }
        final boolean picked = !PICKED.isEmpty();
        new Thread(() -> {
            String s;
            try {
                final byte[] zip = PartTables.zip(rows);
                final String[] at = {null};
                final java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
                app.runOnUiThread(() -> {
                    try {
                        at[0] = ArtJava.publish(app, PartTables.zipName(kind), zip, null);
                    } catch (Exception ignored) {
                        // said below
                    }
                    done.countDown();
                });
                done.await(30, java.util.concurrent.TimeUnit.SECONDS);
                s = at[0] == null ? "Could not save " + PartTables.zipName(kind) : "Extracted " + rows.size() + (picked ? " selected" : "") + (rows.size() == 1 ? " row: " : " rows: ") + at[0];
            } catch (Exception ex) {
                s = "Could not extract: " + ex.getMessage();
            }
            final String m = s;
            app.runOnUiThread(() -> say(app, m));
        }, "pulsekit-part-extract").start();
    }
}
