package pulsekit;

import android.app.AlertDialog;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Utils > Chaining: the chains (a list; "None, add new" when there is none), the one picked with its description and
 * programs in order (✕ takes one out, ↑ moves it up), Add new chain (a name and a description), Add chain programs
 * (PyJav's quick menu, then the rest of the Java menu; Add to chain, as often as wanted; Close saves them in order),
 * Delete chain. A Sogni program's Batch tab uses one with Chaining list.
 */
final class ChainingScreen {
    private ChainingScreen() {
    }

    /** Params' New chain: told the chain shown when the Chaining window closes (then cleared). */
    static java.util.function.Consumer<String> onClose;

    /** The windows shown last and what was said (the tests). */
    static AlertDialog last, addAsk, programsWin;
    static volatile String said = "";

    static void show(final MainActivity app, String pick) {
        if (last != null && last.isShowing()) last.dismiss();
        final java.util.List<String> names = Chains.names();
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), app.dp(8));
        final android.widget.Spinner spin = new android.widget.Spinner(app);
        spin.setTag("chaining-list");
        java.util.List<String> rows = new java.util.ArrayList<String>(names);
        if (rows.isEmpty()) rows.add("None, add new");
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, rows);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spin.setAdapter(ad);
        int at = pick == null ? 0 : Math.max(0, names.indexOf(pick));
        spin.setSelection(at);
        col.addView(spin, new LinearLayout.LayoutParams(-1, -2));
        final LinearLayout detail = app.col();
        col.addView(detail);
        final String[] current = {names.isEmpty() ? null : names.get(at)};
        detail(app, detail, current[0]);
        spin.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                if (names.isEmpty()) return;
                current[0] = names.get(position);
                detail(app, detail, current[0]);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        LinearLayout buttons = app.row();
        TextView add = app.outline("Add new chain", false, v -> askNew(app));
        add.setTag("chaining-add");
        buttons.addView(add);
        TextView progs = app.outline("Add chain programs", false, v -> {
            if (current[0] == null) {
                said = "Add a chain first";
                android.widget.Toast.makeText(app, said, 0).show();
                return;
            }
            programs(app, current[0]);
        });
        progs.setTag("chaining-programs");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = app.dp(8);
        buttons.addView(progs, lp);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = app.dp(12);
        col.addView(buttons, blp);
        if (current[0] != null) {
            TextView del = app.outline("Delete chain", false, v -> new AlertDialog.Builder(app).setTitle("Delete chain?").setMessage("Delete the chain \"" + current[0] + "\"?")
                .setPositiveButton("Delete", (d, w) -> {
                    Chains.delete(current[0]);
                    said = "Deleted the chain " + current[0];
                    show(app, null);
                }).setNegativeButton("Cancel", null).show());
            del.setTag("chaining-delete");
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-2, -2);
            dl.topMargin = app.dp(8);
            col.addView(del, dl);
        }
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        last = new AlertDialog.Builder(app).setTitle(Chains.TITLE).setView(sv).setNegativeButton("Close", (d, w) -> {
            // (Opened by a Params' New chain: the chain shown picked there.)
            java.util.function.Consumer<String> back = onClose;
            onClose = null;
            if (back != null) back.accept(current[0]);
        }).show();
    }

    /** The chain's description and programs (✕ out, ↑ up). */
    static void detail(final MainActivity app, final LinearLayout box, final String name) {
        box.removeAllViews();
        Chains.Chain c = Chains.get(name);
        if (c == null) {
            box.addView(app.text("No chains yet. Add new chain, then Add chain programs.", 13, false));
            return;
        }
        if (c.about.length() > 0) box.addView(app.text(c.about, 13, false));
        TextView order = app.text(c.steps.isEmpty() ? "No programs yet: Add chain programs." : "Order: " + c.said(), 13, true);
        order.setTag("chaining-order");
        box.addView(order);
        for (int i = 0; i < c.steps.size(); i++) {
            final int at = i;
            LinearLayout r = app.row();
            r.addView(app.text((i + 1) + ". " + SogniSections.app(c.steps.get(i)) + (configured(app, name, i) ? " ⚙" : ""), 14, false), new LinearLayout.LayoutParams(0, -2, 1f));
            // Configure: this step's own program, prompt, extra reference (Randomize), Variate and Output folder, as Autosend has them.
            TextView conf = app.outline("Configure", false, v -> configureStep(app, box, name, at));
            conf.setTag("chaining-configure:" + i);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
            cl.rightMargin = app.dp(6);
            r.addView(conf, cl);
            if (i > 0) {
                TextView up = app.outline("↑", false, v -> {
                    java.util.List<String> s = new java.util.ArrayList<String>(Chains.get(name).steps);
                    java.util.Collections.swap(s, at, at - 1);
                    Chains.setSteps(name, s);
                    // (Each step's settings go with it.)
                    String tmp = stepKey(name, -1);
                    moveSettings(app, stepKey(name, at), tmp);
                    moveSettings(app, stepKey(name, at - 1), stepKey(name, at));
                    moveSettings(app, tmp, stepKey(name, at - 1));
                    detail(app, box, name);
                });
                up.setTag("chaining-up:" + i);
                r.addView(up);
            }
            TextView x = app.outline("✕", false, v -> {
                java.util.List<String> s = new java.util.ArrayList<String>(Chains.get(name).steps);
                s.remove(at);
                Chains.setSteps(name, s);
                // (The steps after it keep their settings, one place up.)
                clearSettings(app, stepKey(name, at));
                for (int k = at; k < s.size(); k++) moveSettings(app, stepKey(name, k + 1), stepKey(name, k));
                detail(app, box, name);
            });
            x.setTag("chaining-remove:" + i);
            LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(-2, -2);
            xl.leftMargin = app.dp(6);
            r.addView(x, xl);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
            rl.topMargin = app.dp(4);
            box.addView(r, rl);
        }
    }

    /** A chain's step's settings (Configure): kept under this key, as an Autosend's are. */
    static String stepKey(String chain, int step) {
        return "pk-chainstep-" + chain.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "_") + "-" + step;
    }

    /** Whether the step has its own settings (Configure's OK). */
    static boolean configured(MainActivity app, String chain, int step) {
        return app.getSharedPreferences(MainActivity.UI_PREFS, 0).contains(stepKey(chain, step) + "-prompt");
    }

    /** A step's settings moved to another key (whatever was there before gone). */
    static void moveSettings(MainActivity app, String from, String to) {
        android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        java.util.Map<String, ?> all = new java.util.HashMap<String, Object>(prefs.getAll());
        android.content.SharedPreferences.Editor e = prefs.edit();
        for (String k : all.keySet()) if (k.equals(to) || k.startsWith(to + "-")) e.remove(k);
        for (java.util.Map.Entry<String, ?> en : all.entrySet()) {
            String k = en.getKey();
            if (!k.equals(from) && !k.startsWith(from + "-")) continue;
            String nk = to + k.substring(from.length());
            Object val = en.getValue();
            e.remove(k);
            if (val instanceof Boolean) e.putBoolean(nk, (Boolean) val);
            else if (val instanceof String) e.putString(nk, (String) val);
            else if (val instanceof Integer) e.putInt(nk, (Integer) val);
            else if (val instanceof Long) e.putLong(nk, (Long) val);
        }
        e.commit();
    }

    static void clearSettings(MainActivity app, String key) {
        android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        android.content.SharedPreferences.Editor e = prefs.edit();
        for (String k : new java.util.ArrayList<String>(prefs.getAll().keySet())) if (k.equals(key) || k.startsWith(key + "-")) e.remove(k);
        e.commit();
    }

    /** Configure a step: Autosend's window (program, prompt, extra reference, Randomize, Variate, Output folder); a program picked there is the step's. */
    static void configureStep(final MainActivity app, final LinearLayout box, final String chain, final int step) {
        Chains.Chain c = Chains.get(chain);
        if (c == null || step >= c.steps.size()) return;
        final String key = stepKey(chain, step);
        app.getSharedPreferences(MainActivity.UI_PREFS, 0).edit().putString(key, c.steps.get(step)).commit();
        PictureOffer.autosendDialog(app, Chains.TITLE + " · " + chain + " · step " + (step + 1) + " · Configure", key, key + "-prompt", (program, prompt) -> {
            Chains.Chain now = Chains.get(chain);
            if (now != null && step < now.steps.size() && !now.steps.get(step).equals(program)) {
                java.util.List<String> s = new java.util.ArrayList<String>(now.steps);
                s.set(step, program);
                Chains.setSteps(chain, s);
            }
            said = "Chain " + chain + ", step " + (step + 1) + ": " + SogniSections.app(program) + (prompt.isEmpty() ? " (its own prompt)" : ", with the prompt set");
            app.setNow(said);
            detail(app, box, chain);
        });
    }

    /** Add new chain: its name and description; OK makes it (picked in the list). */
    static void askNew(final MainActivity app) {
        LinearLayout box = app.col();
        box.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        final EditText name = new EditText(app);
        name.setHint("Chain name");
        name.setSingleLine(true);
        name.setTag("chaining-new-name");
        final EditText about = new EditText(app);
        about.setHint("Description (optional)");
        about.setTag("chaining-new-about");
        box.addView(name);
        box.addView(about);
        addAsk = new AlertDialog.Builder(app).setTitle("Add new chain").setView(box).setPositiveButton("OK", (d, w) -> {
            String n = name.getText().toString().trim();
            if (!Chains.add(n, about.getText().toString())) {
                said = n.isEmpty() ? "A chain needs a name" : "There is a chain named " + n + " already";
                android.widget.Toast.makeText(app, said, 0).show();
                return;
            }
            said = "Added the chain " + n;
            show(app, n);
        }).setNegativeButton("Cancel", (d, w) -> onClose = null).show();
    }

    /** The programs a chain can have: PyJav's quick menu (Select program) first, then the rest of the Java menu. */
    static java.util.List<String> choices(MainActivity app) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        for (String p : PyJavRecent.programs(PyJavRecent.load(app.getFilesDir()))) if (!out.contains(p)) out.add(p);
        if (app.programMenus != null) for (String p : app.programMenus.list("Java")) if (p.endsWith(".java") && !out.contains(p)) out.add(p);
        // SogniChat_Chain: SogniChat as a chain step (its answer the next step's prompt), after SogniChat.
        int at = out.indexOf("SogniChat.java");
        if (!out.contains(Chains.CHAT_STEP)) out.add(at < 0 ? out.size() : at + 1, Chains.CHAT_STEP);
        // SogniPedit_Random_Chain: SogniPedit with a random outfit for each picture, after SogniPedit.
        int pe = out.indexOf("SogniPedit.java");
        if (!out.contains(RandomOutfit.STEP)) out.add(pe < 0 ? out.size() : pe + 1, RandomOutfit.STEP);
        return out;
    }

    /** Add chain programs: a list, Add to chain (as often as wanted); Close saves them after the chain's programs, in order. */
    static void programs(final MainActivity app, final String chain) {
        final java.util.List<String> list = choices(app);
        final java.util.List<String> added = new java.util.ArrayList<String>();
        LinearLayout box = app.col();
        box.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        final android.widget.Spinner spin = new android.widget.Spinner(app);
        spin.setTag("chaining-program-pick");
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, list);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spin.setAdapter(ad);
        box.addView(spin, new LinearLayout.LayoutParams(-1, -2));
        final TextView sofar = app.text("Added: none yet", 13, false);
        sofar.setTag("chaining-added");
        TextView add = app.outline("Add to chain", false, v -> {
            if (list.isEmpty()) return;
            String p = list.get(Math.max(0, spin.getSelectedItemPosition()));
            added.add(p);
            StringBuilder sb = new StringBuilder("Added: ");
            for (int i = 0; i < added.size(); i++) sb.append(i == 0 ? "" : " → ").append(SogniSections.app(added.get(i)));
            sofar.setText(sb.toString());
        });
        add.setTag("chaining-add-to-chain");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = app.dp(8);
        box.addView(add, lp);
        box.addView(sofar);
        programsWin = new AlertDialog.Builder(app).setTitle("Add chain programs · " + chain).setView(box).setNegativeButton("Close", (d, w) -> {
            Chains.Chain c = Chains.get(chain);
            if (c != null && !added.isEmpty()) {
                java.util.List<String> s = new java.util.ArrayList<String>(c.steps);
                s.addAll(added);
                Chains.setSteps(chain, s);
                said = "Chain " + chain + ": " + Chains.get(chain).said();
            }
            show(app, chain);
        }).show();
    }
}
