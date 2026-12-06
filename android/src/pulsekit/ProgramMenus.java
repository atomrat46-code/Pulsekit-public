package pulsekit;

import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static pulsekit.MainActivity.*;

/**
 * The Java, Python and Code menus on the PyJav page. They list the bundled
 * Programs/Java, Programs/Python and Programs/Code folders (APK assets).
 *
 * Java and Python pick the program Run executes and show its source in the editor; edits there run.
 * A listed .jar (DrumMidi_CRT.jar, which reads MP3 too) runs as it is.
 * Code opens a file in the editor for editing and never changes what Run executes.
 * Scripts lists the repo's Prompts folder (.prompt files); one opens like any .prompt, so Run uses
 * the prompt run modes (bash, cmd, AI).
 */
final class ProgramMenus {
    static final String[] KINDS = {"Java", "Python", "Code", "Scripts"};

    final MainActivity app;
    final TextView[] buttons = new TextView[KINDS.length];

    /** The listed program Run executes, while it is still the current program. */
    String runName;
    String runSource;
    String runKind;
    /** The Scripts file open in PyJav, while it is still the current program. */
    String scriptName;
    /** True while the editor shows the listed program (a Code file was not opened over it). */
    boolean editorShowsRun;
    /** A listed .jar or .class: the bytes Run executes (null for source). */
    byte[] runBytes;

    ProgramMenus(MainActivity app) {
        this.app = app;
    }

    /** A row with the three menu buttons. */
    LinearLayout buildRow() {
        LinearLayout row = app.row();
        row.setTag("program-menus");
        for (int i = 0; i < KINDS.length; i++) {
            final String kind = KINDS[i];
            TextView b = app.action(kind + " ▾", ELEV, FG, v -> this.showMenu(kind));
            b.setSingleLine(true);
            b.setTextSize(13);
            b.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, app.dp(40), 1.0f);
            lp.setMargins(i == 0 ? 0 : app.dp(3), 0, i == KINDS.length - 1 ? 0 : app.dp(3), 0);
            row.addView(b, lp);
            this.buttons[i] = b;
        }
        // The Plugin Browser: the kits Android plays, and which plugin types each app uses.
        TextView plugins = app.action("Plugins", ELEV, FG, v -> PluginBrowser.show(app));
        plugins.setTag("program-plugins");
        plugins.setSingleLine(true);
        plugins.setTextSize(13);
        plugins.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, app.dp(40), 1.0f);
        lp.setMargins(app.dp(6), 0, 0, 0);
        row.addView(plugins, lp);
        return row;
    }

    /** The current source of a bundled Java or Python program with this name, or null. */
    String bundledSource(String name) {
        if (name == null) return null;
        for (String kind : new String[] {"Java", "Python"}) {
            for (String n : this.list(kind)) {
                if (!n.equals(name) || n.toLowerCase().endsWith(".jar") || n.toLowerCase().endsWith(".class")) continue;
                try {
                    return new String(this.read(kind, n), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    return null;
                }
            }
        }
        return null;
    }

    /** File names in Programs/KIND, sorted. */
    String[] list(String kind) {
        try {
            String[] names = app.getAssets().list("Programs/" + kind);
            if (names == null) return new String[0];
            List<String> files = new ArrayList<>();
            for (String n : names) {
                if (n.indexOf('.') > 0) files.add(n);
            }
            String[] out = files.toArray(new String[0]);
            Arrays.sort(out, String.CASE_INSENSITIVE_ORDER);
            return out;
        } catch (Exception e) {
            return new String[0];
        }
    }

    /** A bundled binary program's bytes as the app ships them now (Programs/Java/<name>), or null. */
    byte[] bundledBytes(String name) {
        if (name == null || !(name.endsWith(".jar") || name.endsWith(".class"))) return null;
        try {
            return read("Java", name);
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * A silent run's program (Render, Edit, Autosend): set to run without being shown (the editor, the title and
     * the page left as they are); what was set before, for quietBack.
     */
    Object[] quietSelect(String kind, String name) throws Exception {
        return this.quietSelect(kind, name, null);
    }

    /** As above; `kept`: the program's source when it is not one of Pulsekit's own (kept with its recent runs). */
    Object[] quietSelect(String kind, String name, String kept) throws Exception {
        Object[] was = {app.pyName, app.pkPyBytes, this.runName, this.runSource, this.runKind, this.runBytes, this.editorShowsRun};
        byte[] data;
        try {
            data = this.read(kind, name);
        } catch (Exception ex) {
            if (kept == null || kept.isEmpty()) throw ex;
            data = kept.getBytes(StandardCharsets.UTF_8);
        }
        String low = name.toLowerCase();
        boolean binary = low.endsWith(".jar") || low.endsWith(".class");
        app.pyName = name;
        app.pkPyBytes = binary ? data : null;
        this.runName = name;
        this.runSource = binary ? "" : new String(data, StandardCharsets.UTF_8);
        this.runKind = kind;
        this.runBytes = app.pkPyBytes;
        this.editorShowsRun = false;
        return was;
    }

    /** The program shown before a silent run, set again. */
    void quietBack(Object[] was) {
        if (was == null) return;
        app.pyName = (String) was[0];
        app.pkPyBytes = (byte[]) was[1];
        this.runName = (String) was[2];
        this.runSource = (String) was[3];
        this.runKind = (String) was[4];
        this.runBytes = (byte[]) was[5];
        this.editorShowsRun = (Boolean) was[6];
    }

    byte[] read(String kind, String name) throws Exception {
        InputStream in = app.getAssets().open("Programs/" + kind + "/" + name);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    void showMenu(final String kind) {
        // Without the Sogni tools General settings leaves out.
        AppSettings.load(app.getFilesDir());
        final String[] names = AppSettings.programs(java.util.Arrays.asList(this.list(kind))).toArray(new String[0]);
        if (names.length == 0) {
            app.setNow("No " + kind + " programs in Programs/" + kind);
            return;
        }
        // A starred program (a long press in Select program) shows "★ ".
        ProgramStars.load(app.getFilesDir());
        String[] shown = new String[names.length];
        for (int i = 0; i < names.length; i++) shown[i] = ProgramStars.label(names[i]);
        lastMenu = new AlertDialog.Builder(app)
            .setTitle(kind)
            .setItems(shown, (dialog, which) -> this.pick(kind, names[which]))
            .setNegativeButton("Cancel", null)
            .show();
        // A long press: Add to favourites (a ★ before its name, here and in Select program), or Remove.
        if (("Java".equals(kind) || "Python".equals(kind)) && lastMenu.getListView() != null) {
            final AlertDialog menu = lastMenu;
            lastMenu.getListView().setOnItemLongClickListener((parent, view, which, id) -> {
                final String name = names[which];
                final String item = ProgramStars.is(name) ? FAV_REMOVE : FAV_ADD;
                lastFavAsk = new AlertDialog.Builder(app).setTitle(name).setItems(new String[] {item}, (d, w) -> {
                    boolean now = ProgramStars.toggle(name);
                    app.setNow(name + (now ? " added to favourites" : " removed from favourites"));
                    menu.dismiss();
                    this.showMenu(kind);
                }).setNegativeButton("Cancel", null).show();
                return true;
            });
        }
    }

    /** The Java (or Python) menu and a long press's question, shown last (the tests). */
    static AlertDialog lastMenu, lastFavAsk;
    static final String FAV_ADD = "Add to favourites", FAV_REMOVE = "Remove from favourites";

    void pick(String kind, String name) {
        if ("Code".equals(kind)) {
            this.openCode(name);
        } else if ("Scripts".equals(kind)) {
            this.openScript(name);
        } else {
            this.selectProgram(kind, name);
        }
    }

    /** Java or Python: this file becomes the program Run executes. */
    void selectProgram(String kind, String name) {
        // AudioMixer in the Java list: Pulsekit's own screen, not a program run.
        if (AudioMix.PROGRAM.equals(name)) {
            AudioMixerScreen.show(app);
            return;
        }
        // Another program: Return (back to the Media browser after ImageUpscaler) goes.
        app.pyJav.pkSetReturn(null);
        PyJavParams.closeOthers(name);
        try {
            byte[] data = this.read(kind, name);
            String low = name.toLowerCase();
            boolean binary = low.endsWith(".jar") || low.endsWith(".class");
            // A .jar or .class runs as it is; the editor only names it.
            String src = binary ? "" : new String(data, StandardCharsets.UTF_8);
            app.pyName = name;
            app.pkPyBytes = binary ? data : null;
            app.pyJav.pkPyInputPath = null;
            this.runName = name;
            this.runSource = src;
            this.runKind = kind;
            this.runBytes = app.pkPyBytes;
            if (app.pyEditor != null) {
                app.pyEditor.setText(binary ? "// " + name + "\n// Binary. Run uses this file.\n" : src);
                app.pyEditor.setSelection(0);
                app.pyEditor.scrollTo(0, 0);
            }
            this.editorShowsRun = app.pyEditor != null && !binary;
            app.pyJav.pkShowPromptModes();
            app.pyJav.pkApplyHint(PyJavHints.status(name, src, data));
            this.paint();
            app.setNow("Run · " + name);
            // Its run still going (another program looked at meanwhile): shown again.
            app.pyJav.pkShowRunning(name);
            // A run or batch going: the page from its buttons and status down, the output from its start (not the code window).
            app.pyJav.pkScrollToRun();
            // (Picked while a silent batch runs: the one put back when it is over.)
            app.pyJav.pkShownChanged();
        } catch (Exception e) {
            app.setNow("Could not open " + name);
        }
    }

    /** Scripts: open a .prompt from the Prompts folder, as a picked .prompt file opens. */
    void openScript(String name) {
        try {
            String text = new String(this.read("Scripts", name), StandardCharsets.UTF_8);
            app.pyJav.pkOpenPromptText(name, text);
            this.scriptName = app.pyName;
            this.paint();
            app.setNow("Script · " + name);
        } catch (Exception e) {
            app.setNow("Could not open " + name);
        }
    }

    /** Code: show the file in the editor for editing. What Run executes does not change. */
    void openCode(String name) {
        try {
            String text = new String(this.read("Code", name), StandardCharsets.UTF_8);
            if (app.pyEditor != null) {
                app.pyEditor.setText(text);
                app.pyEditor.setSelection(0);
                app.pyEditor.scrollTo(0, 0);
            }
            this.editorShowsRun = false;
            app.codeSave.openedCode(name);
            this.buttons[2].setText("Code · " + name);
            app.setNow("Editing · " + name);
        } catch (Exception e) {
            app.setNow("Could not open " + name);
        }
    }

    /** Source Run should execute: the listed program while it is still current (as edited in the editor), else null. */
    String sourceToRun() {
        if (!this.current()) return null;
        if (this.editorShowsRun && app.pyEditor != null) return app.pyEditor.getText().toString();
        return this.runSource;
    }

    /** True while the listed program is still the current program (nothing else was opened since). */
    boolean current() {
        return this.runName != null && this.runName.equals(app.pyName) && app.pkPyBytes == this.runBytes;
    }

    /** Button labels: the selected Java/Python program, or the plain menu name. */
    void paint() {
        if (this.runName != null && !this.current()) {
            this.runName = null;
            this.runSource = null;
            this.runKind = null;
            this.runBytes = null;
        }
        for (int i = 0; i < 2; i++) {
            if (this.buttons[i] == null) continue;
            boolean on = KINDS[i].equals(this.runKind);
            this.buttons[i].setText(on ? KINDS[i] + " · " + this.runName : KINDS[i] + " ▾");
            this.buttons[i].setBackground(app.round(on ? HIT : ELEV, 8));
            this.buttons[i].setTextColor(on ? BG : FG);
        }
        boolean script = this.scriptName != null && this.scriptName.equals(app.pyName);
        if (!script) this.scriptName = null;
        TextView s = this.buttons[3];
        if (s != null) {
            s.setText(script ? "Scripts · " + this.scriptName : "Scripts ▾");
            s.setBackground(app.round(script ? HIT : ELEV, 8));
            s.setTextColor(script ? BG : FG);
        }
    }
}
