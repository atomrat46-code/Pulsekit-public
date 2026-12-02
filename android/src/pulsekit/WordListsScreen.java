package pulsekit;

import android.app.AlertDialog;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** File > Word lists: the lists (a tap opens one), New list; each list's name and words (one per line), Save, Save as, Delete. */
final class WordListsScreen {
    private WordListsScreen() {
    }

    /** The list window and the editor shown last (the tests). */
    static AlertDialog last, editor;

    static void show(final MainActivity app) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        TextView about = app.text("Words a text is looked through for, one per line. SogniChat's Group by word list (its Batch tab) puts each avatar text with one of them into the group named after the word.", 12, false);
        col.addView(about);
        java.util.List<String> names = WordLists.names();
        if (names.isEmpty()) col.addView(app.text("No word lists yet.", 14, false));
        for (final String n : names) {
            TextView b = app.outline(n + "  (" + WordLists.words(n).size() + ")", false, v -> {
                if (last != null) last.dismiss();
                edit(app, n);
            });
            b.setTag("wordlist:" + n);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.topMargin = app.dp(6);
            col.addView(b, lp);
        }
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        last = new AlertDialog.Builder(app).setTitle(WordLists.TITLE).setView(sv)
            .setPositiveButton("New list", (d, w) -> edit(app, null))
            .setNegativeButton("Close", null).show();
    }

    /** The editor: the list's name and words; Save keeps it (by the name given), Save as writes it to a file, Delete removes it. */
    static void edit(final MainActivity app, final String name) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        final EditText title = new EditText(app);
        title.setHint("List name, e.g. Hair colours");
        title.setSingleLine(true);
        title.setTag("wordlist-name");
        title.setText(name == null ? "" : name);
        col.addView(title, new LinearLayout.LayoutParams(-1, -2));
        final EditText words = new EditText(app);
        words.setHint("One word per line:\nblond\nbrunette\nredhead");
        words.setMinLines(8);
        words.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        words.setTag("wordlist-words");
        words.setText(name == null ? "" : WordLists.text(name));
        col.addView(words, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout row = app.row();
        TextView saveAs = app.outline("Save as", false, v -> SaveText.save(app, WordLists.fileName(title.getText().toString().isEmpty() ? "wordlist" : title.getText().toString()), words.getText().toString()));
        saveAs.setTag("wordlist-save-as");
        row.addView(saveAs);
        if (name != null) {
            TextView del = app.outline("Delete", false, v -> new AlertDialog.Builder(app).setTitle("Delete " + name + "?")
                .setPositiveButton("Delete", (d, w) -> {
                    WordLists.delete(name);
                    if (editor != null) editor.dismiss();
                    app.setNow("Word list " + name + " deleted");
                    show(app);
                }).setNegativeButton("Cancel", null).show());
            del.setTag("wordlist-delete");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = app.dp(6);
            row.addView(del, lp);
        }
        row.setPadding(0, app.dp(6), 0, 0);
        col.addView(row);
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        editor = new AlertDialog.Builder(app).setTitle(name == null ? "New word list" : name).setView(sv)
            .setPositiveButton("Save", null)
            .setNegativeButton("Close", (d, w) -> show(app)).create();
        editor.setOnShowListener(d -> editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = title.getText().toString().trim();
            if (n.isEmpty()) {
                app.setNow("Word list: give it a name first");
                android.widget.Toast.makeText(app, "Give the list a name first", 0).show();
                return;
            }
            // Renamed: the old name's file goes.
            if (name != null && !name.equals(n)) WordLists.delete(name);
            boolean ok = WordLists.save(n, words.getText().toString());
            app.setNow(ok ? "Word list " + n + " saved (" + WordLists.words(n).size() + " words)" : "Word list " + n + " could not be saved");
            android.widget.Toast.makeText(app, ok ? "Saved" : "Could not be saved", 0).show();
            if (ok) {
                editor.dismiss();
                show(app);
            }
        }));
        editor.show();
    }
}
