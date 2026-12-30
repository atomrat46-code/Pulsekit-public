package pulsekit;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static pulsekit.MainActivity.*;

/** The PyJav page: programs, prompts, run modes, input/output files and results. */
final class PyJav {
    final MainActivity app;

    PyJav(MainActivity app) {
        this.app = app;
    }

    /** Builds the PyJav page and its editor. pkWirePyJav adds the run controls later. */
    void buildPyPane(FrameLayout frameLayout) {
        // The page scrolls, so a long argument line or output never pushes Params and Run off screen.
        // The pane shows and hides its scroll view with it.
        final android.widget.ScrollView scroll = new android.widget.ScrollView((Context)app);
        scroll.setFillViewport(true);
        scroll.setTag("py-scroll");
        app.pyPane = new android.widget.LinearLayout((Context)app) {
            @Override
            public void setVisibility(int visibility) {
                super.setVisibility(visibility);
                scroll.setVisibility(visibility);
            }
        };
        app.pyPane.setOrientation(1);
        app.pyPane.setVisibility(8);
        app.pyPane.addView((View)app.text("PyJav", 18, true));
        // The editor's caption: Code, or Prompt for a prompt sheet (pkShowPromptModes).
        this.pkEditorCaption = app.text("Code", 13, true);
        this.pkEditorCaption.setTag("pyjav-editor-caption");
        this.pkEditorCaption.setPadding(0, app.dp(14), 0, app.dp(4));
        app.pyEditor = new EditText((Context)app);
        app.codeSave.watch(app.pyEditor);
        app.pyEditor.setText((CharSequence)"#!/usr/bin/env python3\n\"\"\"Pulsekit drum script.\"\"\"\nprint(\"edit me\")\n");
        app.pyEditor.setTypeface(Typeface.MONOSPACE);
        app.pyEditor.setTextColor(FG);
        app.pyEditor.setTextSize(2, 12.0f);
        // An outline sets the editor apart from the rows around it.
        android.graphics.drawable.GradientDrawable frame = new android.graphics.drawable.GradientDrawable();
        frame.setColor(ELEV);
        frame.setCornerRadius(app.dp(10));
        frame.setStroke(app.dp(1), MUTED);
        app.pyEditor.setBackground((Drawable)frame);
        app.pyEditor.setPadding(app.dp(10), app.dp(10), app.dp(10), app.dp(10));
        app.pyEditor.setGravity(0x800033);
        app.pyEditor.setMinLines(8);
        // A long press's menu: Open in editor window and Save text as, beside Copy and Paste.
        this.pkCodeMenus();
        // A fixed height that scrolls inside, so a long program does not make the page long.
        app.pyEditor.setVerticalScrollBarEnabled(true);
        // A drag in the editor scrolls it while it can go that way; at its top or end the page takes
        // the drag, so the page above stays reachable with a finger.
        final float[] lastY = new float[1];
        app.pyEditor.setOnTouchListener((v, ev) -> {
            int action = ev.getActionMasked();
            if (action == android.view.MotionEvent.ACTION_DOWN) {
                lastY[0] = ev.getY();
                v.getParent().requestDisallowInterceptTouchEvent(v.canScrollVertically(1) || v.canScrollVertically(-1));
            } else if (action == android.view.MotionEvent.ACTION_MOVE) {
                float dy = ev.getY() - lastY[0];
                lastY[0] = ev.getY();
                if (dy != 0) v.getParent().requestDisallowInterceptTouchEvent(v.canScrollVertically(dy > 0 ? -1 : 1));
            } else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
                v.getParent().requestDisallowInterceptTouchEvent(false);
            }
            return false;
        });
        app.pyPane.addView((View)this.pkEditorCaption);
        app.pyPane.addView((View)app.pyEditor, new android.widget.LinearLayout.LayoutParams(-1, app.dp(360)));
        // With the keyboard up the page is short: the editor is made lower so the rows above it
        // stay on screen to tap and to drag the page by.
        scroll.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int want = Math.min(app.dp(360), Math.max(app.dp(140), (b - t) - app.dp(120)));
            android.view.ViewGroup.LayoutParams lp = app.pyEditor.getLayoutParams();
            if (b - t > 0 && lp != null && lp.height != want) {
                lp.height = want;
                app.pyEditor.post(() -> app.pyEditor.setLayoutParams(lp));
            }
        });
        scroll.addView((View)app.pyPane, new android.widget.FrameLayout.LayoutParams(-1, -2));
        frameLayout.addView((View)scroll);
    }

    boolean pkPyWired;

    /** "Code" above the editor ("Prompt" while a prompt sheet is loaded). */
    android.widget.TextView pkEditorCaption;

    boolean pkPyRecentMute;

    android.widget.TextView pkPyLog;
    /** What the last run wrote below Run; only that text can be saved as results. */
    String pkRunLog;

    android.widget.TextView pkPyHint;

    /** The hint's full text (the shown one leaves out its "Extra args:" line). */
    String pkHintFull = "";

    android.widget.EditText pkPyArgs;

    android.widget.TextView pkPyInput;

    String pkPyInputToken;

    String pkPyInputPath;

    String pkPyOutputPath;

    android.widget.Spinner pkPyRecent;

    java.util.List pkPyRecentItems;
    /** The arguments of the last run started: its input files, for the prompt library (PromptKeep). */
    java.util.List pkLastArgv;

    String pkPromptRun;

    String pkPromptReport;

    String pkPromptDescription;

    String pkRef1Path;

    String pkRef2Path;

    String pkDefinedResult;

    String pkOutputName;

    boolean pkOutputInvented;

    boolean pkOutputSaved;

    boolean pkOutputResume;

    android.widget.LinearLayout pkPromptModes;

    android.widget.TextView pkRunBash;

    android.widget.TextView pkRunCmd;

    android.widget.TextView pkRunAi;



    String displayName(Uri uri, String fallback) {
        String name = null;
        android.database.Cursor cursor = app.getContentResolver().query(uri, null, null, null, null);
        if (cursor != null) {
            try {
                if (cursor.moveToFirst()) {
                    int col = cursor.getColumnIndex("_display_name");
                    if (col >= 0) {
                        name = cursor.getString(col);
                    }
                }
            }
            finally {
                cursor.close();
            }
        }
        if (name == null) {
            name = uri.getLastPathSegment();
        }
        if (name == null) {
            name = fallback;
        }
        int slash = Math.max(name.lastIndexOf(47), name.lastIndexOf(58));
        return slash >= 0 ? name.substring(slash + 1) : name;
    }

    void pkWirePyJav() {
        this.pkWirePyJavCore();
        if (this.pkPyRecent != null && app.pyPane != null && this.pkPyRecent.getParent() == app.pyPane) {
            app.pyPane.removeView(this.pkPyRecent);
            int at = app.pyPane.getChildCount() > 0 ? 1 : 0;
            app.pyPane.addView(this.pkPyRecent, at);
            this.pkPyRecent.setBackgroundColor(0xFF1B1D1F);
        }
        this.addProgramMenus();
        app.programMenus.paint();
    }

    public void openPrompts() { app.show("prompts"); }

    public void takePromptRef(android.net.Uri uri) { pulsekit.PromptSheet.take(app, uri); }

    void wirePrompts() {
        app.promptsPane = pulsekit.PromptSheet.create(app);
        app.promptsPane.setVisibility(8);
        android.view.ViewGroup host = null;
        if (app.importPane != null && app.importPane.getParent() instanceof android.view.ViewGroup) {
            host = (android.view.ViewGroup) app.importPane.getParent();
        }
        if (host != null) {
            android.widget.FrameLayout.LayoutParams flp = new android.widget.FrameLayout.LayoutParams(-1, -1);
            host.addView((android.view.View) app.promptsPane, (android.view.ViewGroup.LayoutParams) flp);
        }
        android.widget.TextView tab = app.text("DB/Prompts", 13, true);
        tab.setGravity(17);
        tab.setTag("prompts");
        tab.setOnClickListener(pulsekit.FileSetClicks.prompts(app));
        tab.setPadding(0, app.dp(8), 0, app.dp(8));
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(0, app.dp(36), 1.0f);
        lp.setMargins(app.dp(2), 0, app.dp(2), 0);
        tab.setLayoutParams(lp);
        android.view.View py = null;
        java.util.Iterator it = app.tabs.iterator();
        while (it.hasNext()) {
            android.widget.TextView t = (android.widget.TextView) it.next();
            if ("py".equals(t.getTag())) { py = t; break; }
        }
        if (py != null && py.getParent() instanceof android.view.ViewGroup) {
            android.view.ViewGroup row = (android.view.ViewGroup) py.getParent();
            row.addView(tab, row.indexOfChild(py) + 1);
        }
        app.tabs.add(tab);
    }

    public void takePromptExport(android.net.Uri uri) { pulsekit.PromptSheet.writeExport(app, uri); }

    void pkPaintRun(android.widget.TextView button, String mode) {
        if (button == null) return;
        boolean on = mode.equals(this.pkPromptRun);
        button.setBackgroundColor(on ? HIT : ELEV);
        button.setTextColor(on ? BG : FG);
    }

    public void pkSetPromptRun(String mode) {
        String m = mode == null ? "" : pulsekit.PromptRun.normalizeType(mode);
        if (m.length() == 0 && mode != null && "ai".equals(mode.toLowerCase())) m = "ai";
        if (m.length() == 0) m = "bash";
        this.pkPromptRun = m;
        this.pkPaintRun(this.pkRunBash, "bash");
        this.pkPaintRun(this.pkRunCmd, "cmd");
        this.pkPaintRun(this.pkRunAi, "ai");
        if (app.pyName == null || !app.pyName.toLowerCase().endsWith(".prompt")) return;
        String report = pulsekit.PromptRun.report(app.pkPromptCategory, m, pulsekit.Subsystem.grok(app), pulsekit.Subsystem.sogni(app), pulsekit.Subsystem.claude(app));
        this.pkPromptReport = report;
        if (this.pkPyHint != null) this.pkPyHint.setText(report);
        if (this.pkPyLog != null) this.pkPyLog.setText(report);
        app.setNow(report.replace('\n', ' '));
    }

    void pkShowPromptModes() {
        boolean prompt = app.pyName != null && app.pyName.toLowerCase().endsWith(".prompt");
        // Another program loaded: Return (to the Media browser or the Prompts page) was for the one before.
        if (this.pkReturn != null && !String.valueOf(app.pyName).equals(this.pkReturnFor)) this.pkSetReturn(null);
        // So is Process as a reference's Back.
        if (pulsekit.PyJavParams.back != null && !String.valueOf(app.pyName).equals(pulsekit.PyJavParams.backFor)) pulsekit.PyJavParams.setBack(null, null);
        this.pkShowBack();
        // Another program: the prompt sheet's report, reference files and invented output name go.
        if (!prompt) {
            this.pkPromptReport = null;
            this.pkRef1Path = null;
            this.pkRef2Path = null;
            this.pkOutputInvented = false;
            this.pkPromptDescription = "";
        }
        if (this.pkPromptModes == null) return;
        this.pkPromptModes.setVisibility(prompt ? 0 : 8);
        if (this.pkEditorCaption != null) this.pkEditorCaption.setText(prompt ? "Prompt" : "Code");
    }

    public void pkLoadRefs(String full) {
        try {
            String text = full == null ? app.pkPromptSource : full;
            if (text == null) text = "";
            pulsekit.PromptRun.Sheet sheet = pulsekit.PromptRun.parse(text);
            String title = sheet != null && sheet.name != null ? sheet.name : "";
            if (title.length() == 0 && app.pyName != null) {
                title = app.pyName;
                if (title.toLowerCase().endsWith(".prompt")) title = title.substring(0, title.length() - 7);
            }
            String category = sheet != null && sheet.category != null && sheet.category.length() > 0 ? sheet.category : app.pkPromptCategory;
            String n1 = sheet != null && sheet.ref1 != null ? sheet.ref1 : "";
            String n2 = sheet != null && sheet.ref2 != null ? sheet.ref2 : "";
            pulsekit.PromptFiles.Saved saved = pulsekit.PromptFiles.write(app, title, category, n1, n2);
            this.pkRef1Path = saved.ref1Path;
            this.pkRef2Path = saved.ref2Path;
            this.pkPromptDescription = saved.description == null ? "" : saved.description;
            this.pkDefinedResult = saved.resultName == null ? "" : saved.resultName;
            if (this.pkPromptDescription.length() == 0 && sheet != null && sheet.description != null) this.pkPromptDescription = sheet.description;
            if (app.pyEditor != null) {
                String now = app.pyEditor.getText().toString();
                String next = pulsekit.PromptRun.withoutDescription(this.pkPromptDescription, now);
                if (!now.equals(next)) app.pyEditor.setText(next);
            }
            if (saved.ref1Path != null && saved.ref1Path.length() > 0 && (this.pkPyInputPath == null || this.pkPyInputPath.length() == 0)) this.pkPyInputPath = saved.ref1Path;
            String note = saved.note == null ? "" : saved.note;
            String report = this.pkPromptReport == null ? "" : this.pkPromptReport;
            int cut = report.indexOf("\nReference file 1:");
            if (cut >= 0) report = report.substring(0, cut);
            String shown = report.length() == 0 ? note : report + "\n" + note;
            this.pkPromptReport = shown;
            if (this.pkPyLog != null) this.pkPyLog.setText(shown);
            if (this.pkPyHint != null) this.pkPyHint.setText(shown);
        } catch (Exception ex) {
            if (this.pkPyLog != null) this.pkPyLog.setText("Could not read reference files.");
        }
    }

    void pkApplyHint(String hint) {
        if (hint == null) hint = "";
        // The audio input carries over to a program that takes a sound (not to SogniPedit, which
        // would name its picture after it).
        if (this.pkPyInputPath == null && this.pkAudioInputPath != null && new java.io.File(this.pkAudioInputPath).isFile() && pulsekit.PyJavHints.takesAudio(app.pyName, hint)) {
            this.pkPyInputPath = this.pkAudioInputPath;
        }
        if (this.pkPyHint != null) this.pkPyHint.setText(hint);
        // The hint shows above; below Run is only for what a run writes.
        if (this.pkPyLog != null) this.pkPyLog.setText("Output appears here.");
        this.pkPyInputToken = pulsekit.PyJavHints.firstInput(hint);
        java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
        if (!dir.isDirectory()) dir.mkdirs();
        String out = pulsekit.PyJavHints.outputFile(this.pkPyInputPath, hint, dir.getAbsolutePath());
        // A new program starts from its own usage, not the last program's args (DrumMidi's output.mid).
        String filled = pulsekit.PyJavHints.fillArgs("", hint, this.pkPyInputToken, this.pkPyInputPath, dir.getAbsolutePath());
        // The Output name given in its Params last, back in (the usage alone had lost it).
        String keptOut = PyJavParams.load(app, app.pyName + pulsekit.ProgramParams.OUTPUT_KEY);
        if (keptOut != null && !keptOut.isEmpty() && app.pyName != null && app.pyName.endsWith(".java")) {
            String text = PyJavParams.programTextOf(app, app.pyName);
            if (text != null) filled = pulsekit.ProgramParams.withOutput(pulsekit.ProgramParams.parse(text), filled, keptOut);
        }
        if (this.pkPyArgs != null) this.pkPyArgs.setText(filled);
        if (out.length() > 0) {
            this.pkPyOutputPath = out;
            String note = hint + "\nOutput file: " + out + "\nExtra args: " + filled;
            if (this.pkPyHint != null) this.pkPyHint.setText(note);
        }
        if (this.pkPyInput == null) return;
        if (this.pkPyInputToken == null) {
            this.pkPyInput.setVisibility(8);
        } else {
            this.pkPyInput.setVisibility(0);
            this.pkPyInput.setText("Browse " + this.pkPyInputToken);
        }
    }

    void pkRefreshRecent(int select) {
        if (this.pkPyRecent == null) return;
        this.pkPyRecentItems = pulsekit.PyJavRecent.load(app.getFilesDir());
        pulsekit.PyJavUi.fillRecent(app, this.pkPyRecent, this.pkPyRecentItems);
    }

    /** The next pkApplyRecent is one of the program's runs, chosen by a long press: its arguments as they were. */
    boolean pkRecentAsRun;

    public void pkApplyRecent(int index) {
        if (this.pkPyRecentMute || this.pkPyRecentItems == null || index <= 0 || index > this.pkPyRecentItems.size()) return;
        pulsekit.PyJavRecent.Item item = (pulsekit.PyJavRecent.Item) this.pkPyRecentItems.get(index - 1);
        // A bundled program (Programs/Java or Python) runs as the app ships it now, not the copy
        // saved when it last ran, so fixes reach programs picked from Recent.
        String bundled = item.bytes == null || item.bytes.length == 0 ? app.programMenus.bundledSource(item.name) : null;
        String source = bundled != null ? bundled : item.source;
        app.pyName = item.name;
        this.pkPyInputPath = null;
        boolean binary = item.bytes != null && item.bytes.length > 0;
        // A bundled binary (DrumMidi_CRT.jar) likewise: the app's own, not the copy kept with Recent.
        byte[] shipped = binary ? app.programMenus.bundledBytes(item.name) : null;
        if (binary) app.pkPyBytes = shipped != null ? shipped : item.bytes;
        else app.pkPyBytes = null;
        String args = item.extra == null ? "" : item.extra;
        // Picked again (not one of its runs chosen by a long press): the saved Params' switches, not the last run's.
        if (!this.pkRecentAsRun) {
            String saved = pulsekit.PyJavParams.load(app, item.name);
            if (saved != null) args = pulsekit.ProgramParams.withSaved(pulsekit.ProgramParams.parse(pulsekit.PyJavHints.programText(item.name, source, binary ? app.pkPyBytes : null)), args, saved);
            // The Output name as its Params have it now (the last run's line may have had none, or another).
            String keptOut = pulsekit.PyJavParams.load(app, item.name + pulsekit.ProgramParams.OUTPUT_KEY);
            if (keptOut != null) args = pulsekit.ProgramParams.withOutput(pulsekit.ProgramParams.parse(pulsekit.PyJavHints.programText(item.name, source, binary ? app.pkPyBytes : null)), args, keptOut, true);
        }
        this.pkRecentAsRun = false;
        if (this.pkPyArgs != null) this.pkPyArgs.setText(args);
        if (app.pyEditor != null) {
            if (binary) app.pyEditor.setText("// " + item.name + "\n// Binary. Run uses this file.\n");
            else {
                String text = source == null ? "" : source;
                if (item.name != null && item.name.toLowerCase().endsWith(".prompt")) {
                    pulsekit.PromptRun.Sheet sheet = pulsekit.PromptRun.parse(text);
                    app.pkPromptSource = text;
                    app.pkPromptCategory = sheet == null || sheet.category == null ? "" : sheet.category;
                    this.pkSetPromptRun(pulsekit.PromptRun.runMode(text, sheet));
                    this.pkLoadRefs(app.pkPromptSource);
                    if (sheet != null && sheet.body != null) text = sheet.body;
                }
                app.pyEditor.setText(text);
            }
        }
        this.pkShowPromptModes();
        app.setNow("PyJav · " + item.label());
        String hint = pulsekit.PyJavHints.status(item.name, source, item.bytes);
        this.pkApplyHint(hint);
        // The hint fills args from the program's usage; the recent item's own args win.
        if (this.pkPyArgs != null) this.pkPyArgs.setText(args);
        // Its run still going (another program looked at meanwhile): shown again.
        this.pkShowRunning(item.name);
    }

    /** The program shown when PyJav starts: the one run last, with its parameters (not run). */
    String pkLastOpened;

    /**
     * PyJav starts with the program run last (Recent's first) and its parameters, not run, unless a
     * program was opened already (a file given to the app).
     */
    /** The file PyJav's last Output, hint and status line are kept in (pkSaveOutput). */
    static final String LAST_OUTPUT = "pyjav-last-output.txt";
    static final String SEP = "\n\u0000\n";
    /** What was put back last (the tests). */
    static volatile String restoredSaid;

    /** PyJav's Output (its last 100000 characters), the hint below the program buttons and the top status line, kept with the program and the time. */
    void pkSaveOutput() {
        if (this.pkPyLog == null || app.pyName == null) return;
        String out = String.valueOf(this.pkPyLog.getText());
        if (out.isEmpty() || out.equals("Output appears here.")) return;
        if (out.length() > 100000) out = out.substring(out.length() - 100000);
        String top = app.now == null ? "" : String.valueOf(app.now.getText());
        String body = app.pyName + "\n" + System.currentTimeMillis() + SEP + (this.pkHintFull == null ? "" : this.pkHintFull) + SEP + top + SEP + out;
        try {
            java.nio.file.Files.write(new java.io.File(app.getFilesDir(), LAST_OUTPUT).toPath(), body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // not kept
        }
    }

    /** What pkNoisePicture found last (the tests). */
    static volatile String noiseSaid;

    /** A Sogni render's picture that is pure noise (NoiseCheck), read small. */
    static boolean pkNoisePicture(String program, java.util.List<pulsekit.JavaRun.FileOut> files) {
        if (program == null || files == null || !(program.startsWith("SogniPadd") || program.startsWith("SogniPedit") || program.startsWith("Sogni_RTV"))) return false;
        for (pulsekit.JavaRun.FileOut f : files) {
            if (f == null || f.bytes == null || f.name == null || !f.name.toLowerCase(java.util.Locale.ROOT).matches(".*\\.(png|jpe?g|webp)$")) continue;
            try {
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeByteArray(f.bytes, 0, f.bytes.length, o);
                int sample = 1;
                while (o.outWidth / (sample * 2) >= 256) sample *= 2;
                o = new android.graphics.BitmapFactory.Options();
                o.inSampleSize = sample;
                android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(f.bytes, 0, f.bytes.length, o);
                if (bm == null) continue;
                int w = bm.getWidth(), h = bm.getHeight();
                int[] px = new int[w * h];
                bm.getPixels(px, 0, w, 0, 0, w, h);
                bm.recycle();
                for (int i = 0; i < px.length; i++) px[i] = (((px[i] >> 16) & 255) * 3 + ((px[i] >> 8) & 255) * 6 + (px[i] & 255)) / 10;
                if (pulsekit.NoiseCheck.isNoise(px, w, h)) {
                    noiseSaid = f.name;
                    return true;
                }
            } catch (Throwable ignored) {
                // not read: taken as it is
            }
        }
        return false;
    }

    /** Work going on now (a run, a batch, answers being saved or sorted). */
    static boolean pkWorkGoing() {
        Thread a = pkAnswersThread, b = pkSaveAgainThread;
        return RUNS.get() > 0 || runGoingAnywhere() || pulsekit.BatchQueue.current() != null || a != null && a.isAlive() || b != null && b.isAlive();
    }

    /**
     * A run going in any window (PK_RUNNING's finished ones taken off: they stayed until their program was shown again, and Pulsekit
     * counted itself busy all along, its watchers never resting in the background: Android closed it for their CPU).
     */
    static boolean runGoingAnywhere() {
        boolean going = false;
        for (java.util.Map.Entry<String, Object[]> e : PK_RUNNING.entrySet()) {
            pulsekit.JavaRun.Live live = e.getValue() == null || e.getValue().length == 0 ? null : (pulsekit.JavaRun.Live) e.getValue()[0];
            if (live == null || live.done || live.aborted()) PK_RUNNING.remove(e.getKey(), e.getValue());
            else going = true;
        }
        return going;
    }

    /** What pkMirrorEarlier did last (the tests). */
    static volatile String mirrorSaid;
    /** How often the following has looked (the tests). */
    static volatile int mirrorTicks;

    /**
     * The window made again while a run, batch or save went on (Pulsekit left): that work goes on in the earlier window, writing to
     * its views. Its Output (the last MIRROR_MAX characters), the line under Run and the top line are shown here each second while
     * it goes on. Output only while this window writes none of its own (both writing, each put back the other's: to and fro, then
     * out of memory); this window's own timer line does not stop it (it did: Output froze). (The earlier window's views given to
     * this one instead kept every window made since in memory.)
     */
    void pkMirrorEarlier() {
        MainActivity was = MainActivity.previous;
        MainActivity.previous = null;
        // The earlier window was itself following one (Pulsekit left twice during the run): that one is where the work writes;
        // the one between stopped when it went (this Output showed its last, frozen).
        // (Only while it still follows it, and that one is not gone: a link left from an ended following led to a long finished window.)
        MainActivity hop = was != null && was.pyJav != null && was.pyJav.pkMirrorFrom != null ? was.pyJav.pkMirrorFrom.get() : null;
        if (hop != null && !hop.isFinishing() && !hop.isDestroyed()) was = hop;
        final MainActivity old = was;
        if (old == null || old == app || old.pyJav == null || old.pyJav == this || !pkWorkGoing()) return;
        final java.lang.ref.WeakReference<MainActivity> oldRef = new java.lang.ref.WeakReference<MainActivity>(old);
        pkMirrorFrom = oldRef;
        mirrorSaid = "Output followed from the earlier window";
        final CharSequence[] put = {null};
        final long[] lastGoing = {System.currentTimeMillis()};
        final PyJav[] stick = {null};
        app.handler.post(new Runnable() {
            @Override
            public void run() {
                mirrorTicks++;
                MainActivity o = oldRef.get();
                if (o == null || o.pyJav == null || app.isFinishing() || pkPyLog == null) {
                    pkMirrorFrom = null;
                    return;
                }
                PyJav from = o.pyJav;
                // The window the latest run started in: followed (a batch's later runs went on in another window than
                // the one followed, and this Output went back to the run that one had stopped at). This window itself: its
                // own Output, nothing put over it.
                // (Taken once a run is seen going there, and kept between its runs; a run of long ago was no lead.)
                PyJav runner = pkRunner == null ? null : pkRunner.get();
                if (runner != null && runner.pkLive != null && !runner.pkLive.done && !runner.pkLive.aborted()) stick[0] = runner;
                if (stick[0] == PyJav.this) {
                    if (pkWorkGoing() || mirrorWaiting()) app.handler.postDelayed(this, 1000);
                    else pkMirrorFrom = null;
                    return;
                }
                if (stick[0] != null && stick[0].app != null && stick[0].app != app) {
                    from = stick[0];
                    o = stick[0].app;
                }
                // (Between one batch and what comes after it (a film video batch, an autosend, a chain's step) nothing runs for a
                // few seconds: followed on through that, not let go there. It was: the Output stayed on the batch before.)
                boolean now = pkWorkGoing() || mirrorWaiting();
                if (now) lastGoing[0] = System.currentTimeMillis();
                boolean going = now || System.currentTimeMillis() - lastGoing[0] < MIRROR_GRACE_MS;
                // (Another window on top now: it follows the window the work writes to through this link; kept, and looked at
                // again in a second: it ended here for good before, and this window's Output froze when it was back on top.)
                if (MainActivity.current != app) {
                    // (This window closed by Android, another made: followed no more, so it is let go. Kept looking, each
                    // window made again during a long batch stayed in memory, the whole session with it, until it ran out.)
                    if (going && !app.isFinishing() && !app.isDestroyed()) app.handler.postDelayed(this, 1000);
                    else pkMirrorFrom = null;
                    return;
                }
                // The run going (not a silent batch's): this window shows it itself, its program picked here and its own live view
                // kept up (the earlier window's Output copied over it was stale: Output and timer froze until the program was
                // picked again by hand, and Params opened the program this window had before).
                Object[] runNow = runningEntry(runner);
                pulsekit.BatchQueue bqNow = pulsekit.BatchQueue.current();
                if (runNow != null && (bqNow == null || !bqNow.silent)) {
                    String rn = (String) runNow[0];
                    pulsekit.JavaRun.Live rl = (pulsekit.JavaRun.Live) runNow[1];
                    try {
                        if (pkLive != rl) {
                            if (!rn.equals(app.pyName) && app.programMenus != null) app.programMenus.selectProgram(rn.toLowerCase(java.util.Locale.ROOT).endsWith(".py") ? "Python" : "Java", rn);
                            // (Its program not loaded here: its run's view at least.)
                            if (pkLive != rl) pkShowRunning(rn);
                            followedRun = rn;
                        }
                    } catch (Throwable ignored) {
                        // copied as before
                    }
                    if (pkLive == rl) {
                        app.handler.postDelayed(this, 1000);
                        return;
                    }
                }
                try {
                    // This window shows its own (its own live view of the run, a run or sort of its own): followed no more, its
                    // status lines too (each second the other's put back: the two programs' lines flashed in turn).
                    // Followed no more once this window has a run of its own going (a stray line written here, such as the
                    // program opened last, stopped it before: the run's Output froze).
                    pulsekit.JavaRun.Live own = pkLive;
                    // (Its own view of the run going, the same run as the earlier window's too: not copied over.)
                    boolean mine = own != null && !own.done && !own.aborted();
                    // (The link kept: the earlier window is still where the work writes, for a window made later; looked at again
                    // in a second, and followed once this window's own run is over.)
                    if (mine) {
                        if (going) app.handler.postDelayed(this, 1000);
                        else pkMirrorFrom = null;
                        return;
                    }
                    // The earlier window's program: Params opens it while this window has none of its own picked (it opened drum_midi.py once
                    // the run was over).
                    if (o.pyName != null && !"drum_midi.py".equals(o.pyName)) pkFollowedProgram = o.pyName;
                    if (from.pkPyLog != null) {
                        CharSequence t = from.pkPyLog.getText();
                        if (t.length() > MIRROR_MAX) t = t.subSequence(t.length() - MIRROR_MAX, t.length()).toString();
                        if (!android.text.TextUtils.equals(t, pkPyLog.getText())) {
                            pkPyLog.setText(t);
                            pkRunLog = t.toString();
                            pkLogShownRef = null;
                        }
                        put[0] = pkPyLog.getText();
                    }
                    if (from.pkHintFull != null && pkPyHint != null && !from.pkHintFull.equals(pkHintFull)) pkPyHint.setText(from.pkHintFull);
                    if (o.now != null && app.now != null && !android.text.TextUtils.equals(o.now.getText(), app.now.getText())) app.setNow(String.valueOf(o.now.getText()));
                } catch (Throwable ignored) {
                    return;
                }
                if (going) app.handler.postDelayed(this, 1000);
                // The work over: followed no more, the link forgotten (a window made later never led to this finished one).
                else pkMirrorFrom = null;
            }
        });
    }

    static final int MIRROR_MAX = 20000;

    /**
     * A run started in this window while another is on top (a batch's next run, in the window it began in): the window on top
     * takes it up at once, its program picked and its own live view of the run shown. (Left to the following loop, which ends a
     * while after the work stops: a batch's next file went on unseen, Output and timer frozen until the program was picked again.)
     */
    void pkTellShown(final String name, final pulsekit.JavaRun.Live live) {
        try {
            final MainActivity top = MainActivity.current;
            if (top == null || top == app || top.pyJav == null || top.isFinishing() || top.handler == null) return;
            top.handler.post(new Runnable() {
                @Override
                public void run() {
                    top.pyJav.pkTakeUpRun(name, live);
                }
            });
        } catch (Throwable ignored) {
            // shown when picked
        }
    }

    void pkTakeUpRun(String name, pulsekit.JavaRun.Live live) {
        if (live == null || live.done || live.aborted() || app.isFinishing() || MainActivity.current != app) return;
        pulsekit.BatchQueue bq = pulsekit.BatchQueue.current();
        if (bq != null && bq.silent) return;
        pulsekit.JavaRun.Live own = pkLive;
        // (A run of its own going here: left as it is.)
        if (own == live || (own != null && !own.done && !own.aborted())) return;
        try {
            if (!name.equals(app.pyName) && app.programMenus != null) app.programMenus.selectProgram(name.toLowerCase(java.util.Locale.ROOT).endsWith(".py") ? "Python" : "Java", name);
            if (pkLive != live) pkShowRunning(name);
            followedRun = name;
        } catch (Throwable ignored) {
            // shown when picked
        }
    }
    /** The program of the earlier window this one's Output followed (Params opens it, see pkOpenParams). */
    String pkFollowedProgram;
    /** The program the window made again took up to show its run (the tests). */
    static volatile String followedRun;

    /** The run going ({program, its Live}), the one of `prefer`'s window first; null when none. */
    static Object[] runningEntry(PyJav prefer) {
        Object[] any = null;
        for (java.util.Map.Entry<String, Object[]> e : PK_RUNNING.entrySet()) {
            Object[] v = e.getValue();
            if (v == null || v.length == 0 || !(v[0] instanceof pulsekit.JavaRun.Live)) continue;
            pulsekit.JavaRun.Live l = (pulsekit.JavaRun.Live) v[0];
            if (l.done || l.aborted()) continue;
            if (prefer != null && prefer.pkLive == l) return new Object[] {e.getKey(), l};
            if (any == null) any = new Object[] {e.getKey(), l};
        }
        return any;
    }
    /** The window the latest run started in (where its Output is written). */
    static volatile java.lang.ref.WeakReference<PyJav> pkRunner;
    /** How long the Output is followed on with no work going (the gap before what comes after a batch). */
    static long MIRROR_GRACE_MS = 90000;

    /** Work about to start: film videos, pictures to send on, an avatar round waiting. */
    static boolean mirrorWaiting() {
        return !pulsekit.Logs.FILM_SEND.isEmpty() || !pulsekit.AutoRender.SEND_WAITING.isEmpty() || pulsekit.AnswerParts.roundWaiting();
    }
    /** The last film scripts' keeping (the tests). */
    static volatile Thread pkFilmThread;
    /** The window this one's Output follows (pkMirrorEarlier), for a window made after this one. */
    java.lang.ref.WeakReference<MainActivity> pkMirrorFrom;

    /** Kept Output put back when PyJav shows that program again with an empty Output (and no run of it going). */
    void pkRestoreOutput() {
        if (this.pkPyLog == null || app.pyName == null || PK_RUNNING.containsKey(app.pyName)) return;
        // Work still going (in the earlier window): shown as it goes by pkMirrorEarlier, not as "closed before the run ended".
        if (pkWorkGoing() && MainActivity.previous != null) return;
        // A run going still: not said closed before it ended (it was not; its window shows it).
        if (runningEntry(null) != null) return;
        String shown = String.valueOf(this.pkPyLog.getText());
        if (!shown.isEmpty() && !shown.equals("Output appears here.")) return;
        java.io.File f = new java.io.File(app.getFilesDir(), LAST_OUTPUT);
        if (!f.isFile()) return;
        try {
            String[] part = new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8).split(SEP, 4);
            if (part.length < 4) return;
            String[] head = part[0].split("\n");
            if (head.length < 2 || !head[0].equals(app.pyName)) return;
            String when = new java.text.SimpleDateFormat("d.M. HH:mm", java.util.Locale.ROOT).format(new java.util.Date(Long.parseLong(head[1].trim())));
            // (A run going then: Pulsekit was closed before it ended; that was where it was at that time.)
            boolean wasRunning = part[2].contains("Running\u2026") || part[2].contains("Please wait");
            restoredSaid = wasRunning ? "(As it was at " + when + ": Pulsekit was closed before the run ended)" : "(Kept from " + when + ", when Pulsekit was left)";
            if (this.pkPyHint != null && !part[1].isEmpty()) this.pkPyHint.setText(part[1]);
            // (Its "Running… 0:07" line was kept as it was: the timer looked stalled. The run went with Pulsekit.)
            if (!part[2].isEmpty()) app.setNow(wasRunning ? stoppedLine(part[2]) : part[2]);
            this.pkPyLog.setText(part[3] + "\n" + restoredSaid);
        } catch (Exception ignored) {
            // nothing put back
        }
    }

    /** A kept "Running… 0:07 · Batch 9/9" line of a run Pulsekit was closed in: said stopped. */
    static String stoppedLine(String line) {
        return line.replaceFirst("Running\u2026\\s*[0-9:]*", "Stopped (Pulsekit was closed)").replace("Please wait", "Stopped (Pulsekit was closed)").replace("Status: running", "Status: stopped");
    }

    void pkOpenLastProgram() {
        if (!"drum_midi.py".equals(app.pyName)) return;
        // The window made again while a run or batch goes on in the earlier one: not opened (its "Selected input" lines in Output
        // were taken for this window's own, and the run's Output was followed no more).
        if (MainActivity.previous != null && MainActivity.previous != app && pkWorkGoing()) return;
        this.pkPyRecentItems = pulsekit.PyJavRecent.load(app.getFilesDir());
        if (this.pkPyRecentItems == null || this.pkPyRecentItems.isEmpty()) return;
        this.pkApplyRecent(1);
        this.pkLastOpened = app.pyName;
    }

    /** Recent: the run picked (a tap on a program, or one of its runs) is loaded and run. */
    /** Select program: the program and its parameters are loaded; Run starts it. */
    public void pkLoadRecent(int index) {
        if (this.pkPyRecentItems == null || index <= 0 || index > this.pkPyRecentItems.size()) return;
        this.pkApplyRecent(index);
    }

    void pkWirePyJavCore() {
        if (app.tabs != null) {
            for (int i = 0; i < app.tabs.size(); i++) {
                android.widget.TextView tv = (android.widget.TextView) app.tabs.get(i);
                if ("py".equals(tv.getTag())) tv.setText("PyJav");
            }
        }
        if (app.pyPane == null) return;
        if (app.pyPane.getChildCount() > 0 && app.pyPane.getChildAt(0) instanceof android.widget.TextView) {
            ((android.widget.TextView) app.pyPane.getChildAt(0)).setText("PyJav");
        }
        if (this.pkPyWired) return;
        this.pkPyWired = true;
        int slot = 1;
        if (slot > app.pyPane.getChildCount()) slot = app.pyPane.getChildCount();
        this.pkPyRecent = new android.widget.Spinner(app, 1);
        this.pkPyRecent.setLayoutParams(new android.widget.LinearLayout.LayoutParams(-1, -2));
        this.pkPyRecent.setMinimumHeight(app.dp(40));
        app.pyPane.addView(this.pkPyRecent, slot);
        slot = slot + 1;
        this.pkPyRecent.setOnItemSelectedListener(pulsekit.PyJavUi.recent(app));
        this.pkRefreshRecent(0);
        // The program run last (Recent's first) is open when PyJav starts, once the pane is built.
        app.pyPane.post(() -> {
            this.pkOpenLastProgram();
            // What Output and the status lines said when Pulsekit was left (Android made the window again meanwhile).
            this.pkRestoreOutput();
            // A SogniChat folder run Pulsekit was closed in the middle of: offered to go on with.
            this.pkOfferFolderResume();
            // The window made again while a run, batch or save went on (Pulsekit left): that work still writes to the earlier
            // window's Output, so it is shown here as it goes (the Output stopped while the renders went on).
            this.pkMirrorEarlier();
            // Back while the program runs (Pulsekit left and come back): its code stays hidden until the run is over.
            if (app.pyName != null && PK_RUNNING.containsKey(app.pyName)) this.pkCodeShown(false);
        });
        // The hint keeps its full text for filling in a program's args (pkHintText); it shows it
        // without the "Extra args:" line, which the Arguments box below shows itself.
        this.pkPyHint = new android.widget.TextView(app) {
            @Override
            public void setText(CharSequence text, android.widget.TextView.BufferType type) {
                pkHintFull = text == null ? "" : text.toString();
                super.setText(pulsekit.PyJavHints.shown(pkHintFull), type);
            }
        };
        this.pkPyHint.setTextSize(2, 12.0f);
        this.pkPyHint.setTypeface(Typeface.SANS_SERIF, 0);
        this.pkPyHint.setIncludeFontPadding(false);
        this.pkPyHint.setText("Possible extra args appear after you browse a file.");
        this.pkPyHint.setTextColor(FG);
        app.pyPane.addView(this.pkPyHint, slot);
        slot = slot + 1;
        // Arguments: a tap shows or hides the args box. Hidden at first, as Params sets the args.
        final android.widget.TextView argsHead = app.text("Arguments \u25b8", 13, true);
        argsHead.setTag("pyjav-args-head");
        argsHead.setPadding(0, app.dp(10), 0, app.dp(2));
        argsHead.setClickable(true);
        argsHead.setOnClickListener(v -> {
            boolean open = this.pkPyArgs.getVisibility() != 0;
            this.pkPyArgs.setVisibility(open ? 0 : 8);
            argsHead.setText(open ? "Arguments \u25be" : "Arguments \u25b8");
        });
        app.pyPane.addView(argsHead, slot);
        slot = slot + 1;
        this.pkPyArgs = new android.widget.EditText(app);
        this.pkPyArgs.setHint("Extra args");
        this.pkPyArgs.setSingleLine(false);
        // One line at least, its text at the top (two lines centred left a gap under Arguments), a size smaller.
        this.pkPyArgs.setMinLines(1);
        this.pkPyArgs.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        this.pkPyArgs.setTextSize(14);
        this.pkPyArgs.setPadding(this.pkPyArgs.getPaddingLeft(), app.dp(2), this.pkPyArgs.getPaddingRight(), this.pkPyArgs.getPaddingBottom());
        this.pkPyArgs.setTextColor(FG);
        this.pkPyArgs.setHintTextColor(MUTED);
        this.pkPyArgs.setLayoutParams(new android.widget.LinearLayout.LayoutParams(-1, -2));
        this.pkPyArgs.setVisibility(8);
        app.pyPane.addView(this.pkPyArgs, slot);
        slot = slot + 1;
        this.pkPyInput = app.action("Browse input", ELEV, FG, pulsekit.PyJavUi.browseInput(app));
        this.pkPyInput.setVisibility(8);
        app.pyPane.addView(this.pkPyInput, slot);
        slot = slot + 1;
        this.pkPromptModes = new android.widget.LinearLayout(app);
        this.pkPromptModes.setOrientation(0);
        this.pkRunBash = app.action("bash", ELEV, FG, pulsekit.PyJavUi.mode(app, "bash"));
        this.pkRunCmd = app.action("cmd", ELEV, FG, pulsekit.PyJavUi.mode(app, "cmd"));
        this.pkRunAi = app.action("AI", ELEV, FG, pulsekit.PyJavUi.mode(app, "ai"));
        this.pkPromptModes.addView(this.pkRunBash, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        this.pkPromptModes.addView(this.pkRunCmd, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        this.pkPromptModes.addView(this.pkRunAi, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        app.pyPane.addView(this.pkPromptModes, slot);
        this.pkPromptModes.setVisibility(8);
        this.pkSetPromptRun(this.pkPromptRun == null ? "bash" : this.pkPromptRun);
        slot = slot + 1;
        // Browse file and Params side by side (a gap between them).
        android.widget.LinearLayout fileRow = new android.widget.LinearLayout(app);
        fileRow.setOrientation(0);
        android.widget.TextView browseBtn = app.action("Browse file", ELEV, FG, pulsekit.PyJavUi.browse(app));
        browseBtn.setTag("pyjav-browse");
        // Params and Run apart, and in different colours: a tap meant for Params no longer starts a run.
        android.widget.TextView paramsBtn = app.action("Params", ELEV, FG, pulsekit.PyJavUi.params(app));
        paramsBtn.setTag("pyjav-params");
        fileRow.addView(browseBtn, pkHalf(false));
        fileRow.addView(paramsBtn, pkHalf(true));
        app.pyPane.addView(fileRow, slot);
        slot = slot + 1;
        android.widget.TextView runBtn = app.action("Run", FG, BG, pulsekit.PyJavUi.click(app));
        runBtn.setTag("pyjav-run");
        android.widget.LinearLayout.LayoutParams runAt = new android.widget.LinearLayout.LayoutParams(-1, -2);
        runAt.topMargin = app.dp(28);
        app.pyPane.addView(runBtn, slot, runAt);
        slot = slot + 1;
        // Stop: shown while a program runs (SogniMusic started with the wrong Params): it is stopped.
        this.pkStopBtn = app.action("Stop", ELEV, FG, v -> this.pkStopRun());
        this.pkStopBtn.setTag("pyjav-stop");
        this.pkStopBtn.setVisibility(this.pkLive != null && !this.pkLive.done && !this.pkLive.aborted() ? 0 : 8);
        // Stop batch beside it (BatchRun's runs end after the one in progress); either alone takes the row.
        this.pkBatchStopBtn = app.action("Stop batch", ELEV, FG, v -> this.pkAskStopBatch());
        this.pkBatchStopBtn.setTag("pyjav-batch-stop");
        this.pkBatchStopBtn.setVisibility(pulsekit.BatchQueue.current() == null ? 8 : 0);
        // A batch kept from before (no connection, Android stopped Pulsekit): offered to go on with, once a start.
        if (!pkResumeOffered) {
            pkResumeOffered = true;
            app.handler.postDelayed(this::pkOfferResume, 1500);
            // Creations stopped runs left on Sogni (Delete from Sogni): deleted now Sogni has had time to finish them.
            if (!pulsekit.SogniLeftovers.read(app.getFilesDir()).isEmpty()) this.pkSweepSogni(5000);
        }
        android.widget.LinearLayout stopRow = new android.widget.LinearLayout(app);
        stopRow.setOrientation(0);
        stopRow.addView(this.pkStopBtn, pkHalf(false));
        stopRow.addView(this.pkBatchStopBtn, pkHalf(true));
        app.pyPane.addView(stopRow, slot);
        slot = slot + 1;
        // Show the run: another program looked at (SogniChat's Params) while a run or a batch goes; a tap shows it again.
        this.pkShowRunBtn = app.action("Show the run", ELEV, FG, v -> this.pkShowTheRun());
        this.pkShowRunBtn.setTag("pyjav-show-run");
        this.pkShowRunBtn.setVisibility(8);
        app.pyPane.addView(this.pkShowRunBtn, slot);
        slot = slot + 1;
        // Return: back to what opened this program (the Media browser, for Upscale/resize image).
        this.pkReturnBtn = app.action("Return to Media browser", ELEV, FG, v -> this.pkDoReturn());
        this.pkReturnBtn.setTag("pyjav-return");
        this.pkReturnBtn.setVisibility(this.pkReturn == null ? 8 : 0);
        app.pyPane.addView(this.pkReturnBtn, slot);
        slot = slot + 1;
        // Back (Process as a reference): the program picked was not the one: its Params as before, the program asked again.
        this.pkBackBtn = app.action("Back: pick another program", ELEV, FG, v -> pulsekit.PyJavParams.runBack(app));
        this.pkBackBtn.setTag("pyjav-back");
        app.pyPane.addView(this.pkBackBtn, slot);
        slot = slot + 1;
        this.pkShowBack();
        // The run's output, set apart under its own headline.
        android.widget.TextView outHead = app.text("Output", 13, true);
        outHead.setTag("pyjav-output-head");
        android.widget.LinearLayout.LayoutParams outAt = new android.widget.LinearLayout.LayoutParams(-1, -2);
        outAt.topMargin = app.dp(18);
        app.pyPane.addView(outHead, slot, outAt);
        slot = slot + 1;
        // A Sogni run's workflow id, copied with one tap as soon as the run prints it.
        this.pkCopyWorkflowBtn = app.action("Copy workflow id", ELEV, FG, v -> this.pkCopyWorkflow());
        this.pkCopyWorkflowBtn.setTag("pyjav-copy-workflow");
        this.pkCopyWorkflowBtn.setVisibility(this.pkWorkflowId == null ? 8 : 0);
        app.pyPane.addView(this.pkCopyWorkflowBtn, slot);
        slot = slot + 1;
        // The newest lines first (LogView: its text stays in the order written).
        LogView.load(app);
        LogView out = new LogView(app);
        out.setText("Output appears here.");
        out.setTextSize(2, 12f);
        out.setTypeface(android.graphics.Typeface.SANS_SERIF, 0);
        out.setIncludeFontPadding(false);
        this.pkPyLog = out;
        this.pkPyLog.setTextColor(FG);
        this.pkPyLog.setMinLines(4);
        // Long press: Open in editor window, Save text as, and a run's results file.
        this.pkPyLog.setTag("pyjav-output");
        this.pkPyLog.setLongClickable(true);
        this.pkPyLog.setOnLongClickListener(v -> {
            this.pkOutputMenu();
            return true;
        });
        app.pyPane.addView(this.pkPyLog, slot);
    }

    /**
     * Back on a program while a run or batch goes: the code window gives up the cursor (it is not needed
     * meanwhile) and the page shows the run's buttons, status and the output from its start.
     */
    void pkScrollToRun() {
        if (!this.pkRunGoing() && pulsekit.BatchQueue.current() == null) return;
        if (app.pyEditor != null && app.pyEditor.hasFocus()) app.pyEditor.clearFocus();
        final android.view.View anchor = this.pkPyHint != null ? this.pkPyHint : this.pkPyLog;
        if (anchor == null) return;
        anchor.post(() -> {
            android.view.ViewParent up = anchor.getParent();
            android.view.View child = anchor;
            int y = anchor.getTop();
            while (up != null && !(up instanceof android.widget.ScrollView)) {
                if (up instanceof android.view.View) {
                    child = (android.view.View) up;
                    y += child.getTop();
                }
                up = up.getParent();
            }
            if (up instanceof android.widget.ScrollView) ((android.widget.ScrollView) up).scrollTo(0, Math.max(0, y - app.dp(8)));
        });
    }

    /** The Output menu shown last (for the tests). */
    static android.app.AlertDialog lastOutputMenu;

    /** Output's long-press menu: Open in editor window, Save as the results file (after a run), Save text as. */
    /** The Code area (its caption and the editor): hidden while a program runs, back when the run is over. */
    void pkCodeShown(boolean on) {
        int v = on ? 0 : 8;
        if (this.pkEditorCaption != null) this.pkEditorCaption.setVisibility(v);
        if (app.pyEditor != null) app.pyEditor.setVisibility(v);
    }

    static final String OLDEST_FIRST = "Show the oldest lines first", NEWEST_FIRST = "Show the newest lines first";

    void pkOutputMenu() {
        final String text = this.pkPyLog.getText() == null ? "" : this.pkPyLog.getText().toString();
        final String results = this.pkLogIsRun() ? pulsekit.PyJavHints.resultsFileName(app.pyName) : null;
        final java.util.List<String> rows = new java.util.ArrayList<String>();
        rows.add("Open in editor window");
        if (results != null && text.trim().length() > 0) rows.add("Save as " + results);
        rows.add("Save text as\u2026");
        rows.add(LogView.newestFirst ? OLDEST_FIRST : NEWEST_FIRST);
        lastOutputMenu = new android.app.AlertDialog.Builder(app).setItems(rows.toArray(new String[0]), (d, w) -> {
            String row = rows.get(w);
            if (row.equals(OLDEST_FIRST) || row.equals(NEWEST_FIRST)) {
                LogView.set(app, row.equals(NEWEST_FIRST));
                if (this.pkPyLog instanceof LogView) ((LogView) this.pkPyLog).repaint();
            } else if (row.startsWith("Open")) this.pkOpenInEditor(false);
            else if (row.startsWith("Save as ")) pulsekit.SaveText.save(app, results, text);
            else pulsekit.SaveText.save(app, this.pkOutputFileName(), text);
        }).setNegativeButton("Cancel", null).show();
    }

    /** The Code area's file name (the program's, or script.py). */
    String pkCodeName() {
        return app.pyName == null || app.pyName.length() == 0 ? "script.py" : app.pyName;
    }

    /** The Output's file name to offer: "SogniVideo-output.txt". */
    String pkOutputFileName() {
        return this.pkCodeName().replaceAll("\\.[A-Za-z0-9]+$", "") + "-output.txt";
    }

    /** Open in editor window: the Output's text, or the Code's (which Back to Code puts back). */
    void pkOpenInEditor(boolean code) {
        if (code) {
            pulsekit.TextEditorScreen.open(app, this.pkCodeName(), this.pkCodeName(), app.pyEditor.getText().toString(), edited -> app.pyEditor.setText(edited));
        } else {
            pulsekit.TextEditorScreen.open(app, "Output", this.pkOutputFileName(), this.pkPyLog.getText().toString(), null);
        }
    }

    /** Code's selection menus (a long press) get Open in editor window and Save text as. */
    void pkCodeMenus() {
        android.view.ActionMode.Callback extra = new android.view.ActionMode.Callback() {
            @Override
            public boolean onCreateActionMode(android.view.ActionMode mode, android.view.Menu menu) {
                menu.add(0, 0x7f0e0001, 100, "Open in editor window");
                menu.add(0, 0x7f0e0002, 101, "Save text as\u2026");
                return true;
            }

            @Override
            public boolean onPrepareActionMode(android.view.ActionMode mode, android.view.Menu menu) {
                return false;
            }

            @Override
            public boolean onActionItemClicked(android.view.ActionMode mode, android.view.MenuItem item) {
                if (item.getItemId() == 0x7f0e0001) {
                    mode.finish();
                    PyJav.this.pkOpenInEditor(true);
                    return true;
                }
                if (item.getItemId() == 0x7f0e0002) {
                    mode.finish();
                    pulsekit.SaveText.save(app, PyJav.this.pkCodeName(), app.pyEditor.getText().toString());
                    return true;
                }
                return false;
            }

            @Override
            public void onDestroyActionMode(android.view.ActionMode mode) {}
        };
        app.pyEditor.setCustomSelectionActionModeCallback(extra);
        if (android.os.Build.VERSION.SDK_INT >= 23) app.pyEditor.setCustomInsertionActionModeCallback(extra);
    }

    public void pkPrepareOutput() {
        pulsekit.PromptRun.Sheet sheet = pulsekit.PromptRun.parse(app.pkPromptSource);
        String defined = this.pkDefinedResult == null ? "" : this.pkDefinedResult;
        if (defined.length() == 0 && sheet != null && sheet.result != null) defined = sheet.result;
        String title = sheet != null && sheet.name != null && sheet.name.length() > 0 ? sheet.name : app.pyName;
        String category = sheet != null && sheet.category != null && sheet.category.length() > 0 ? sheet.category : app.pkPromptCategory;
        String model = sheet != null && sheet.model != null ? sheet.model : "";
        String body = app.pyEditor != null ? app.pyEditor.getText().toString() : "";
        String fileName = pulsekit.PromptRun.chooseOutputName(title, category, this.pkPromptRun, model, body, defined);
        this.pkOutputInvented = defined == null || defined.trim().length() == 0;
        this.pkOutputSaved = !this.pkOutputInvented;
        this.pkOutputName = fileName;
        java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
        if (!dir.isDirectory()) dir.mkdirs();
        this.pkPyOutputPath = new java.io.File(dir, fileName).getAbsolutePath();
        String note = "Output file: " + fileName;
        String report = this.pkPromptReport == null ? "" : this.pkPromptReport;
        int cut = report.indexOf("\nOutput file:");
        if (cut >= 0) report = report.substring(0, cut);
        this.pkPromptReport = report.length() == 0 ? note : report + "\n" + note;
    }

    public void pkSaveInventedOutput(String text) {
        if (!this.pkOutputInvented || this.pkOutputSaved || this.pkPyOutputPath == null || this.pkOutputName == null) return;
        try {
            java.io.File file = new java.io.File(this.pkPyOutputPath);
            byte[] data = null;
            if (file.isFile() && file.length() > 0) {
                java.io.FileInputStream in = new java.io.FileInputStream(file);
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                in.close();
                data = bos.toByteArray();
            } else if (pulsekit.PromptRun.logOutput(this.pkOutputName)) {
                String body = text == null ? "" : text;
                data = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                java.io.FileOutputStream out = new java.io.FileOutputStream(file);
                out.write(data);
                out.close();
            }
            if (data == null) return;
            pulsekit.PromptRun.Sheet sheet = pulsekit.PromptRun.parse(app.pkPromptSource);
            String title = sheet != null && sheet.name != null ? sheet.name : "";
            String category = sheet != null && sheet.category != null ? sheet.category : app.pkPromptCategory;
            String n1 = sheet != null && sheet.ref1 != null ? sheet.ref1 : "";
            String n2 = sheet != null && sheet.ref2 != null ? sheet.ref2 : "";
            pulsekit.PromptFiles.storeResult(app, title, category, n1, n2, this.pkOutputName, data);
            this.pkOutputSaved = true;
            this.pkDefinedResult = this.pkOutputName;
        } catch (Exception ignored) {}
    }

    public void pkShowAiResult(String line) {
        if (line == null) line = "";
        String report = this.pkPromptReport == null ? "" : this.pkPromptReport;
        String shown = report.length() == 0 ? line : report + "\n" + line;
        if (this.pkPyLog != null) this.pkPyLog.setText(shown);
        this.pkRunLog = shown;
        if (this.pkPyHint != null) this.pkPyHint.setText(shown);
        app.setNow(line);
        this.pkSaveInventedOutput(shown);
    }

    /** This run's "Save this run into DB" (Params). */
    boolean pkSaveRun;

    /** What Return opens (the Media browser that started ImageUpscaler), or null: the button is hidden. */
    Runnable pkReturn;
    android.view.View pkReturnBtn;
    android.view.View pkBackBtn;

    /** The program page's Back: shown while Process as a reference's Back is for the program loaded. */
    void pkShowBack() {
        if (this.pkBackBtn == null) return;
        boolean on = pulsekit.PyJavParams.back != null && String.valueOf(app.pyName).equals(pulsekit.PyJavParams.backFor);
        this.pkBackBtn.setVisibility(on ? 0 : 8);
    }
    String pkReturnFor;

    public void pkSetReturn(Runnable back) {
        this.pkSetReturn("Return to Media browser", back);
    }

    /** Return: back to what opened this program, the button saying where ("Return to Prompts"). */
    public void pkSetReturn(String label, Runnable back) {
        this.pkReturn = back;
        // It belongs to the program loaded now: another one loaded (from Recent, a script) drops it.
        this.pkReturnFor = back == null ? null : app.pyName;
        if (this.pkReturnBtn != null) {
            this.pkReturnBtn.setVisibility(back == null ? 8 : 0);
            if (label != null && this.pkReturnBtn instanceof android.widget.TextView) ((android.widget.TextView) this.pkReturnBtn).setText(label);
        }
    }

    void pkDoReturn() {
        Runnable back = this.pkReturn;
        this.pkSetReturn(null);
        if (back != null) back.run();
    }

    /**
     * ImageUpscaler with --output_dir original: a copy of the picture it made in the input picture's
     * own folder (the Media browser folder it was picked from, or the folder of a file given by
     * path), written off the main thread; the line it adds to the log says where.
     */
    void pkCopyToOriginal(final pulsekit.JavaRun.Result result, final java.util.List argv) {
        if (!"ImageUpscaler.java".equals(app.pyName) || argv == null) return;
        // Its size: Add to DB asks about smaller pictures.
        if (result != null && result.code == 0) pulsekit.UpscaleCheck.remember(app.getFilesDir(), result);
        int at = argv.indexOf("--output_dir");
        if (at < 0 || at + 1 >= argv.size() || !"original".equals(String.valueOf(argv.get(at + 1)).trim().toLowerCase())) return;
        final pulsekit.JavaRun.FileOut made = pulsekit.PromptKeep.made(result);
        if (made == null) return;
        String input = this.pkPyInputPath;
        String[] origin = input == null ? null : pulsekit.MediaBrowser.ORIGIN.get(input);
        if (origin == null && input != null) {
            java.io.File in = new java.io.File(input);
            // A file the app copied in (Browse DB, the system picker): its own folder is not known.
            if (in.getParentFile() != null && !in.getAbsolutePath().startsWith(app.getCacheDir().getAbsolutePath())) origin = new String[] {"", in.getParentFile().getAbsolutePath()};
        }
        if (origin == null) {
            this.pkAddLogLine("Output folder: the input picture's own folder is not known (it came from the DB or the system picker); " + made.name + " is in Download");
            return;
        }
        final String[] where = origin;
        final String mime = made.name.toLowerCase().endsWith(".png") ? "image/png" : made.name.toLowerCase().endsWith(".webp") ? "image/webp" : "image/jpeg";
        new Thread(() -> {
            String line;
            try {
                line = "Output folder: copy saved as " + pulsekit.MediaBrowser.saveInto(app, where, null, made.name, mime, made.bytes);
            } catch (Throwable ex) {
                line = "Output folder: could not save a copy beside the picture (" + (ex.getMessage() == null ? ex.toString() : ex.getMessage()) + ")";
            }
            final String shown = line;
            app.runOnUiThread(() -> this.pkAddLogLine(shown));
        }, "pulsekit-output-dir").start();
    }

    /** SogniMusic --compare_models: each model's track measured in the background, then the ranking under the log. */
    void pkCompareModels(final java.util.List<String> argv, final pulsekit.JavaRun.Result result, final String log) {
        final boolean measure = !argv.contains(pulsekit.MusicCompare.NO_COMPARE);
        this.pkAddLogLine(measure ? "Measuring the models' tracks…" : "Not compared (--no_compare)" + (argv.contains(pulsekit.MusicCompare.TO_FILE_SETS) ? ": the tracks into file sets" : ""));
        new Thread(() -> {
            String report;
            try {
                report = !measure ? null : pulsekit.MusicCompare.of(argv, log, name -> {
                    if (result == null || result.files == null) return null;
                    for (int i = 0; i < result.files.size(); i++) {
                        pulsekit.JavaRun.FileOut f = (pulsekit.JavaRun.FileOut) result.files.get(i);
                        if (name.equals(f.name)) return pkSound(f.bytes);
                    }
                    return null;
                });
            } catch (Throwable ex) {
                report = "Could not compare the models' tracks: " + ex;
            }
            final String shown = !measure ? "" : report == null ? "Fewer than two tracks to compare" : report;
            final boolean ranked = report != null;
            // Kept beside the tracks (Download): the log under the run is gone after the next run.
            final String kept = report == null ? null : ArtJava.publish(app, pulsekit.MusicCompare.reportName(log), report.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            app.runOnUiThread(() -> {
                if (kept != null) this.pkAddLogLine("saved " + kept);
                if (shown.length() > 0) for (String line : shown.split("\n")) this.pkAddLogLine(line);
                if (ranked && pulsekit.RunZip.current() != null) {
                    pulsekit.RunZip.current().add(pulsekit.MusicCompare.reportName(log), shown.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    // Its copy in Download is the zip's: --zip_delete deletes it too.
                    if (kept != null) pulsekit.RunZip.current().addCopy(ArtJava.SAVED.containsKey(kept) ? ArtJava.SAVED.get(kept) : kept);
                }
                if (!argv.contains(pulsekit.MusicCompare.TO_FILE_SETS)) this.pkZipFinish();
                // --compare_to_file_sets: each track as a WAV, then DrumMidi_CRT on each into a file set of its own.
                if (argv.contains(pulsekit.MusicCompare.TO_FILE_SETS)) {
                    this.pkCompareReport = shown;
                    this.pkCompareWavs(argv, result, pulsekit.MusicCompare.tracks(log), 0, new java.util.ArrayList<String[]>());
                }
            });
        }, "pulsekit-compare-models").start();
    }

    /** --zip: a run's files and its log into the zip being gathered (`about`: what the run made, for its log's name). */
    void pkZipAdd(pulsekit.RunZip z, String program, String about, pulsekit.JavaRun.Result result, String log) {
        if (z == null) return;
        if (result != null && result.files != null) {
            for (int i = 0; i < result.files.size(); i++) {
                pulsekit.JavaRun.FileOut f = (pulsekit.JavaRun.FileOut) result.files.get(i);
                z.add(f.name, f.bytes);
            }
        }
        z.addLog(program, about, log);
        // What the run saved in Download (or the chosen folder) of these files: --zip_delete deletes those copies too.
        if (log != null) {
            for (String line : log.split("\n")) {
                String t = line.trim();
                if (!t.startsWith("saved ")) continue;
                String where = t.substring(6).trim();
                String uri = ArtJava.SAVED.get(where);
                z.addCopy(uri != null ? uri : where);
            }
        }
    }

    /** --zip: the files gathered written into one zip in Download (off the screen's thread). */
    void pkZipFinish() {
        final pulsekit.RunZip z = pulsekit.RunZip.finish();
        if (z == null) return;
        this.pkAddLogLine("Zipping " + z.size() + " files into " + z.name + "…");
        pulsekit.DownloadMove.zipping.incrementAndGet();
        new Thread(() -> {
            StringBuilder text = new StringBuilder();
            java.io.File tmp = new java.io.File(app.getCacheDir(), "run-zip.zip");
            try {
                // Parts of at most 25 MB each (sending often stops at 30 MB), each a zip of its own.
                java.util.List<java.util.List<pulsekit.ZipPack.Source>> parts = z.parts(pulsekit.RunZip.PART);
                for (int i = 0; i < parts.size(); i++) {
                    pulsekit.ZipPack.write(tmp, parts.get(i), null);
                    String name = z.partName(i, parts.size());
                    String where = ArtJava.publish(app, name, java.nio.file.Files.readAllBytes(tmp.toPath()), z.sub);
                    text.append(text.length() == 0 ? "" : "\n").append(where == null ? "Could not save " + name
                        : "Zipped " + parts.get(i).size() + " files (" + (tmp.length() / (1024 * 1024)) + " MB): saved " + where);
                }
                // --zip_delete: only when every part is saved.
                if (z.deleteAfter && !text.toString().contains("Could not save")) {
                    pulsekit.RunZip.contentDeleter = uri -> {
                        try {
                            android.net.Uri u = android.net.Uri.parse(uri);
                            long size = 0;
                            try (android.os.ParcelFileDescriptor fd = app.getContentResolver().openFileDescriptor(u, "r")) {
                                if (fd != null) size = fd.getStatSize();
                            }
                            boolean gone = android.provider.DocumentsContract.isDocumentUri(app, u)
                                ? android.provider.DocumentsContract.deleteDocument(app.getContentResolver(), u)
                                : app.getContentResolver().delete(u, null, null) > 0;
                            return gone ? Math.max(0, size) : -1;
                        } catch (Throwable ex) {
                            return -1;
                        }
                    };
                    text.append("\n").append(z.deleteZipped());
                }
            } catch (Throwable ex) {
                text.append(text.length() == 0 ? "" : "\n").append("Could not zip the run's files: " + (ex.getMessage() == null ? ex.toString() : ex.getMessage()));
            } finally {
                tmp.delete();
            }
            final String shown = text.toString();
            app.runOnUiThread(() -> {
                for (String line : shown.split("\n")) this.pkAddLogLine(line);
            });
            // Move automatically, held up until the zip was saved.
            pulsekit.DownloadMove.zipping.decrementAndGet();
            DownloadsScreen.zipSaved(app);
        }, "pulsekit-run-zip").start();
    }

    /** The comparison's ranking, kept for the end of its file sets' chain. */
    String pkCompareReport;

    /** --compare_to_file_sets: the compared tracks made WAVs one by one (`i` on), then the DrumMidi chain starts. */
    void pkCompareWavs(final java.util.List<String> argv, final pulsekit.JavaRun.Result result, final java.util.List<String[]> tracks, final int i, final java.util.List<String[]> wavs) {
        if (i >= tracks.size()) {
            pulsekit.MusicCompare.Chain c = pulsekit.MusicCompare.startChain(argv, pulsekit.Engine.fileSetSources(app.learned, app.learnedFills), wavs, pulsekit.PyJavParams.load(app, "DrumMidi_CRT.jar"), result == null ? null : result.log);
            if (c == null) {
                this.pkAddLogLine("No tracks with drums for DrumMidi (Piano only, Synth only have none): no file sets made");
                this.pkZipFinish();
            } else {
                c.report = this.pkCompareReport == null ? "" : this.pkCompareReport;
                this.pkAddLogLine("File sets: DrumMidi_CRT on each track, into " + c.run + " <model>");
                this.pkChainNext();
            }
            return;
        }
        final String[] t = tracks.get(i);
        byte[] mp3 = null;
        if (result != null && result.files != null) {
            for (int k = 0; k < result.files.size(); k++) {
                pulsekit.JavaRun.FileOut f = (pulsekit.JavaRun.FileOut) result.files.get(k);
                if (t[1].equals(f.name)) mp3 = f.bytes;
            }
        }
        String path = mp3 == null ? null : AudioOffer.useAsInput(app, t[1], mp3);
        // The copy given to DrumMidi is the zip's track too: --zip_delete deletes it.
        if (path != null && pulsekit.RunZip.current() != null) pulsekit.RunZip.current().addCopy(path);
        if (path == null) {
            this.pkAddLogLine("Could not use " + t[1] + " for its file set");
            this.pkCompareWavs(argv, result, tracks, i + 1, wavs);
            return;
        }
        this.pkAddLogLine("Making a WAV of " + t[1] + "…");
        AudioOffer.toWav(app, new java.io.File(path), (wav, why) -> {
            if (wav == null) this.pkAddLogLine("Could not make a WAV of " + t[1] + (why == null ? "" : ": " + why));
            else {
                wavs.add(new String[] {t[0], wav.getAbsolutePath()});
                if (pulsekit.RunZip.current() != null) pulsekit.RunZip.current().add(wav.getName(), wav);
            }
            this.pkCompareWavs(argv, result, tracks, i + 1, wavs);
        });
    }

    /** The comparison's next DrumMidi_CRT run (its MIDI named for the file set it makes), or the chain's end. */
    void pkChainNext() {
        pulsekit.MusicCompare.Chain c = pulsekit.MusicCompare.chain();
        if (c == null) return;
        final java.util.List<String> drumArgs = c.next();
        if (drumArgs == null) {
            this.pkImportHeld(c);
            this.pkAddLogLine("File sets made: " + (c.made.isEmpty() ? "none" : String.join(", ", c.made)));
            for (String line : c.report.split("\n")) if (line.length() > 0) this.pkAddLogLine(line);
            this.pkZipFinish();
            final String summary = c.summary();
            app.handler.post(() -> {
                this.pkChainDone = new android.app.AlertDialog.Builder(app).setTitle("Succeeded").setMessage(summary)
                    .setPositiveButton("Close", null).create();
                // --to_mixer: once the message is closed, which tracks go into the mixer is asked.
                this.pkChainDone.setOnDismissListener(d -> AudioMixerScreen.offer(app));
                this.pkChainDone.show();
            });
            return;
        }
        Double asked = c.askedBpm();
        this.pkAddLogLine("DrumMidi_CRT " + c.index() + " of " + c.size() + ": " + c.model() + " into the file set " + c.setNow()
            + (asked == null ? "" : " at the tempo asked, " + (asked.doubleValue() == Math.rint(asked.doubleValue()) ? Long.toString(asked.longValue()) : asked.toString()) + " BPM"));
        app.handler.post(() -> {
            this.pkPyInputPath = null;
            app.programMenus.selectProgram("Java", "DrumMidi_CRT.jar");
            this.pkForcedArgs = drumArgs;
            this.pkRunPyJav();
        });
    }

    /** The dialog at a chain's end (what it made), for the tests. */
    android.app.AlertDialog pkChainDone;

    /** The Stop button (shown while a program runs). */
    android.widget.TextView pkStopBtn;

    /** Stop: the program running is stopped (its thread interrupted; a Sogni job already sent goes on there, Downloads keeps it). */
    void pkStopRun() {
        pulsekit.JavaRun.Live live = this.pkLive;
        if (live == null || live.done || live.aborted()) {
            if (this.pkStopBtn != null) this.pkStopBtn.setVisibility(8);
            return;
        }
        live.abort();
        this.pkCodeShown(true);
        app.setNow("Stopping " + app.pyName + "\u2026");
        this.pkAddLogLine("Stopped by Stop.");
        if (this.pkStopBtn != null) this.pkStopBtn.setVisibility(8);
    }

    android.app.AlertDialog pkChainDoneDialog() {
        return this.pkChainDone;
    }

    /**
     * DrumMidi --dir's MIDIs as file sets (MusicCompare.folderSets). A run of 295 songs made 295 sets on the
     * main thread, each redrawing the Imported lists: Android said not responding. Now a slice of sets at a
     * time (about 0.1 s), the screen answering between them, the lists built and saved once at the end.
     */
    void pkImportFolderSets(java.io.File dir) {
        final java.util.List<Object[]> sets = pulsekit.MusicCompare.folderSets(dir, pulsekit.Engine.fileSetSources(app.learned, app.learnedFills));
        if (sets.isEmpty()) return;
        pulsekit.MusicCompare.heldImport = true;
        app.importLibrary.beginBulk();
        final java.util.Iterator<Object[]> it = sets.iterator();
        final int[] done = {0};
        final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable step = new Runnable() {
            public void run() {
                long start = android.os.SystemClock.uptimeMillis();
                try {
                    while (it.hasNext() && android.os.SystemClock.uptimeMillis() - start < 100) {
                        Object[] h = it.next();
                        @SuppressWarnings("unchecked") java.util.List<pulsekit.Engine.MidiBars> tracks = (java.util.List<pulsekit.Engine.MidiBars>) h[2];
                        @SuppressWarnings("unchecked") java.util.List<String> names = (java.util.List<String>) h[3];
                        @SuppressWarnings("unchecked") java.util.List<byte[]> midis = (java.util.List<byte[]>) h[4];
                        pulsekit.AudioIo.stageTracks(tracks, names, midis);
                        try {
                            String r = PyJav.this.pkImportProgramMidi((byte[]) h[1], (String) h[0]);
                            PyJav.this.pkAddLogLine(r + " (" + tracks.size() + (tracks.size() == 1 ? " track)" : " tracks)"));
                        } finally {
                            pulsekit.AudioIo.stageTracks(null, null, null);
                        }
                        done[0]++;
                    }
                } catch (Throwable t) {
                    PyJav.this.pkAddLogLine("File sets stopped: " + t);
                    while (it.hasNext()) it.next();
                }
                if (it.hasNext()) {
                    app.setNow("File sets: " + done[0] + " of " + sets.size());
                    main.post(this);
                    return;
                }
                pulsekit.MusicCompare.heldImport = false;
                app.importLibrary.endBulk();
                app.setNow("File sets: " + done[0] + " made");
            }
        };
        step.run();
    }

    /** A --random run's tracks: one file set a model ("SogniMusic run 4 sft"), all its tracks in it. */
    void pkImportHeld(pulsekit.MusicCompare.Chain c) {
        if (c == null) return;
        pulsekit.MusicCompare.heldImport = true;
        try {
            for (Object[] h : c.heldSets()) {
                @SuppressWarnings("unchecked") java.util.List<pulsekit.Engine.MidiBars> tracks = (java.util.List<pulsekit.Engine.MidiBars>) h[2];
                @SuppressWarnings("unchecked") java.util.List<String> names = (java.util.List<String>) h[3];
                @SuppressWarnings("unchecked") java.util.List<byte[]> midis = (java.util.List<byte[]>) h[4];
                pulsekit.AudioIo.stageTracks(tracks, names, midis);
                String r = this.pkImportProgramMidi((byte[]) h[1], (String) h[0]);
                pulsekit.AudioIo.stageTracks(null, null, null);
                this.pkAddLogLine(r + " (" + tracks.size() + (tracks.size() == 1 ? " track)" : " tracks)"));
            }
        } finally {
            pulsekit.MusicCompare.heldImport = false;
        }
    }

    /** A track's sound: a WAV read as it is, else decoded as Android plays it (MP3); null when it cannot be. */
    pulsekit.AudioIo.Pcm pkSound(byte[] data) {
        if (data == null) return null;
        if ("wav".equals(pulsekit.AudioIo.sniff(data))) return pulsekit.AudioIo.parseWav(data);
        java.io.File tmp = null;
        try {
            tmp = java.io.File.createTempFile("compare", ".mp3", app.getCacheDir());
            java.nio.file.Files.write(tmp.toPath(), data);
            try (java.io.FileInputStream in = new java.io.FileInputStream(tmp)) {
                ProjectIo.Decoded d = ProjectIo.decodeNative(in.getFD());
                float[] x = new float[d.mono.length];
                for (int i = 0; i < x.length; i++) x[i] = d.mono[i] / 32768f;
                return new pulsekit.AudioIo.Pcm(x, d.rate);
            }
        } catch (Exception ex) {
            return null;
        } finally {
            if (tmp != null) tmp.delete();
        }
    }

    /** A line under the run's log (kept when the log is still this run's). */
    /**
     * After SogniChat: what happens to its answers (saved, Auto render started or why not), said at the top of
     * Output and on the status line too, not only at the end of the long log; `live` the Please wait line (null: none).
     */
    final java.util.List<String> pkTopNotes = new java.util.ArrayList<String>();
    String pkTopShownNotes;

    void pkNoteTop(String line, String live) {
        // (A status that changes each second, Please wait: on its own line only, the output not made again each second.)
        if (line == null && live != null) {
            if (this.pkPyHint != null) this.pkPyHint.setText(live);
            return;
        }
        if (line != null) this.pkTopNotes.add(line);
        java.util.List<String> all = new java.util.ArrayList<String>(this.pkTopNotes);
        if (live != null) all.add(live);
        String top = String.join("\n", all);
        if (this.pkPyHint != null && !all.isEmpty()) this.pkPyHint.setText(all.get(all.size() - 1));
        String now = this.pkRunLog == null ? "" : this.pkRunLog;
        // The notes shown before taken off first, then the new ones put first.
        if (this.pkTopShownNotes != null && now.startsWith(this.pkTopShownNotes + "\n")) now = now.substring(this.pkTopShownNotes.length() + 1);
        String next = top.isEmpty() ? now : top + "\n" + now;
        this.pkShowLog(next);
        this.pkTopShownNotes = top.isEmpty() ? null : top;
    }

    void pkAddLogLine(String line) {
        String now = this.pkRunLog == null ? "" : this.pkRunLog;
        String next = now.length() == 0 ? line : now + "\n" + line;
        this.pkShowLog(next);
        app.setNow(line);
    }

    /** The run's log as set last (the Output shows it while it is this one) and whether its showing is posted. */
    String pkLogShownRef;
    boolean pkLogPosted;

    /**
     * The run's log now `next`, shown in Output once the lines queued now are in: a folder run's saving sent hundreds of lines,
     * each laying the whole Output out again (the CPU held for half a minute). Output showing something else keeps it.
     */
    void pkShowLog(String next) {
        boolean live = false;
        if (this.pkPyLog != null) {
            CharSequence t = this.pkPyLog.getText();
            live = this.pkRunLog == null || t == this.pkLogShownRef && this.pkLogShownRef != null || this.pkRunLog.equals(t.toString());
        }
        this.pkRunLog = next;
        if (!live) return;
        if (this.pkLogPosted) return;
        this.pkLogPosted = true;
        final android.widget.TextView view = this.pkPyLog;
        view.post(() -> {
            this.pkLogPosted = false;
            if (this.pkPyLog != view || this.pkRunLog == null) return;
            view.setText(this.pkRunLog);
            this.pkLogShownRef = String.valueOf(view.getText());
            // (LogView keeps the text given: the same one, so the next line knows Output still shows the run's log.)
            if (view.getText() instanceof String) this.pkLogShownRef = (String) view.getText();
        });
    }

    /** This run's entry in the pending database operations (PendingOps), until they are over. */
    String pkPending;

    /** SogniMusic's test without drums: Run anyway was pressed (the next run goes on), and the question, for the tests. */
    boolean pkDrumsWarned;
    /** The tests: the thread saving a folder run's answers (joined before looking). */
    static volatile Thread pkAnswersThread;
    /** Avatar_Randomizer's Sogni writes them: {its requests' folder, how many} for the SogniChat run started next. */
    Object[] pkSogniWrites;
    /** What Sogni writes them said last (the tests). */
    static volatile String sogniWritesSaid;
    /** The run's ticks (Output kept each minute). */
    int pkKeepTick;
    /** SogniChat's questions before a run (Auto render with no Send to program; Silent auto mode's empty fields), and their answers. */
    android.app.AlertDialog pkAskChat;
    boolean pkChatNoAuto, pkChatAsked;
    android.app.AlertDialog pkAskDrums;

    /** Run was answered Yes ("run a new session while the current task is incomplete"): the next check passes. */
    boolean pkRunConfirmed;
    /** The question asked last, for the tests. */
    android.app.AlertDialog pkAskRerun;

    /**
     * True when Run must not go on now: a run stores in the prompt library, so Run asks first
     * ("Are you sure…"; Yes runs). Params always open, and a run that stores nothing does not wait.
     */
    boolean pkMustWait(String program, boolean running) {
        boolean confirmed = this.pkRunConfirmed;
        this.pkRunConfirmed = false;
        if (!running || !pulsekit.PendingOps.mustAsk(program)) return false;
        if (confirmed) return false;
        // Nothing is going any more (no run, no storing, no Save prompt open): what is listed was
        // left behind by a run that is over, so it leaves the list and Run goes on.
        if (RUNS.get() == 0 && KEEPING.get() == 0 && ASKING.get() == 0) {
            pulsekit.PendingOps.clear();
            for (Long download : DOWNLOAD_OF.values()) pulsekit.SogniDownloads.done(download.longValue());
            DOWNLOAD_OF.clear();
            return false;
        }
        String text = pulsekit.PendingOps.askText(pulsekit.PendingOps.storingCount());
        app.setNow("Asking: the current task is not complete");
        this.pkAskRerun = new android.app.AlertDialog.Builder(app).setTitle("Run again?").setMessage(text)
            .setPositiveButton("Yes", (d, w) -> {
                this.pkRunConfirmed = true;
                this.pkRunPyJav();
            })
            .setNegativeButton("No", (d, w) -> app.setNow("Not run: the current task is not complete")).show();
        return true;
    }

    /** A reconnect (the run timed out while its workflow goes on on Sogni): its File > Downloads run, its note, and how many so far. */
    Long pkReconnectDownload;
    String pkReconnectNote;
    int pkReconnects;
    /** The run shown on the "Running…" line (its time and news), and that line as set last. */
    pulsekit.JavaRun.Live pkLive, pkTicking;
    String pkLiveShown;
    /** The top line and the hint as the "Running…" tick set them last (left alone once something else is shown). */
    String pkTopShown, pkHintShown;
    /** What the hint says below the running line (the run's input and output), or null. */
    String pkHintTail;
    /** DrumMidi's "no hits yet, abort?" question shown last, for the tests. */
    android.app.AlertDialog pkAskAbort;

    /** Copy workflow id: shown once the run going on (or the last one) has printed "Workflow: <id>". */
    android.widget.TextView pkCopyWorkflowBtn;
    String pkWorkflowId;

    /** The workflow id the run printed, shown on the button (null: hidden). */
    void pkShowWorkflow(String id) {
        this.pkWorkflowId = id;
        if (this.pkCopyWorkflowBtn == null) return;
        this.pkCopyWorkflowBtn.setVisibility(id == null ? 8 : 0);
        if (id != null) this.pkCopyWorkflowBtn.setText("Copy workflow id (" + (id.length() > 14 ? id.substring(0, 14) + "\u2026" : id) + ")");
    }

    /** The workflow id onto the clipboard. */
    void pkCopyWorkflow() {
        if (this.pkWorkflowId == null) return;
        try {
            android.content.ClipboardManager clips = (android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            clips.setPrimaryClip(android.content.ClipData.newPlainText("Sogni workflow", this.pkWorkflowId));
            // In Params' --workflow list too (when it is not there yet).
            pulsekit.SogniHistory.started(this.pkWorkflowId, app.pyName, System.currentTimeMillis());
            app.setNow("Copied workflow id " + this.pkWorkflowId);
        } catch (Throwable ex) {
            app.setNow("Workflow id: " + this.pkWorkflowId);
        }
    }

    /** When a run's tick (its timer and Output each second) ran last, and the run it was for. */
    static volatile long tickAt, paintAt;
    /** The tick's view of things last (in the watch's report). */
    static volatile String tickState;
    static volatile pulsekit.JavaRun.Live tickLive;
    static volatile String tickProgram;
    static Thread tickWatch;
    /** What the watch wrote last (the tests). */
    static volatile String stallSaid;

    /**
     * A watch while a run goes: its timer not moved for 10 s (the screen frozen with no "screen was busy" written) writes what
     * each thread was doing and how full memory was into Logs > Errors, once a run, so the cause can be found.
     */
    static synchronized void watchTicks(pulsekit.JavaRun.Live live, String program) {
        tickLive = live;
        tickProgram = program;
        tickAt = android.os.SystemClock.uptimeMillis();
        paintAt = tickAt;
        if (tickWatch != null && tickWatch.isAlive()) return;
        tickWatch = new Thread(() -> {
            pulsekit.JavaRun.Live told = null;
            long toldAt = 0;
            while (true) {
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException e) {
                    return;
                }
                pulsekit.JavaRun.Live l = tickLive;
                if (l == null || l.done || l.aborted()) continue;
                long now = android.os.SystemClock.uptimeMillis();
                long quiet = now - tickAt, unpainted = now - paintAt;
                // The timer not ticking, or ticking but not shown (something else's lines kept there): either written once a run.
                if (quiet < 10000 && unpainted < 15000 || told == l || toldAt != 0 && now - toldAt < 600000) continue;
                told = l;
                toldAt = now;
                stallSaid = (quiet >= 10000 ? "" : "The timer ticks (" + quiet / 1000 + " s ago) but has not been shown for " + unpainted / 1000 + " s: " + tickState + ".\n")
                    + stallReport(Math.max(quiet, unpainted), tickProgram);
                try {
                    pulsekit.Logs.write(pulsekit.Logs.ERRORS, "A run's screen stopped updating", stallSaid);
                } catch (Throwable ignored) {
                    // not written
                }
            }
        }, "pulsekit-tick-watch");
        tickWatch.setDaemon(true);
        tickWatch.start();
    }

    /** The stall's report: how long, memory, and each thread's state and where it was. */
    static String stallReport(long quietMs, String program) {
        Runtime rt = Runtime.getRuntime();
        long mb = 1024 * 1024;
        StringBuilder sb = new StringBuilder("The run's timer has not moved for " + quietMs / 1000 + " s (" + program + ", "
            + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).format(new java.util.Date()) + ").\n");
        sb.append("Memory: ").append((rt.totalMemory() - rt.freeMemory()) / mb).append(" MB used of ").append(rt.maxMemory() / mb).append(" MB\n");
        sb.append("Main thread state: ").append(android.os.Looper.getMainLooper().getThread().getState()).append("\n\n");
        java.util.Map<Thread, StackTraceElement[]> all = Thread.getAllStackTraces();
        java.util.List<Thread> threads = new java.util.ArrayList<Thread>(all.keySet());
        Thread main = android.os.Looper.getMainLooper().getThread();
        threads.remove(main);
        threads.add(0, main);
        for (Thread t : threads) {
            StackTraceElement[] st = all.get(t);
            if (st == null || st.length == 0) continue;
            // (The runtime's own idle threads left out.)
            String top = st[0].toString();
            if (t != main && (top.contains("Object.wait") || top.contains("nativePollOnce") || top.contains("Unsafe.park") || top.contains("Thread.sleep")) && !t.getName().startsWith("Thread-")) continue;
            sb.append(t.getName()).append(" (").append(t.getState()).append("):\n");
            for (int i = 0; i < st.length && i < 18; i++) sb.append("    at ").append(st[i]).append('\n');
            sb.append('\n');
        }
        return sb.toString();
    }

    /** Output, the top line or the line under Run written by something else this long while the running program is shown: taken back. */
    static final long RECLAIM_MS = 5000;
    long pkOutLost, pkTopLost, pkHintLost;

    /** Every second while the run goes: "Running… 2:05 · Status: processing", while the text below Run is still that line. */
    void pkTickLive(final pulsekit.JavaRun.Live live, final String head) {
        // One tick a run (shown again after another program: the one going on carries on).
        if (this.pkTicking == live) return;
        this.pkTicking = live;
        // Stop at once (not after the first tick), on the app's handler (not the log view's: a page built again
        // while the run starts, SogniPadd's with its Chain and Input rows, took the tick with it, and Stop never showed).
        if (this.pkStopBtn != null && !live.done && !live.aborted()) this.pkStopBtn.setVisibility(0);
        // The program this run is: its running line is kept up while it is the one shown (a batch's lines added meanwhile stopped the clock).
        final String prog = app.pyName;
        watchTicks(live, prog);
        app.handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                tickAt = android.os.SystemClock.uptimeMillis();
                tickState = "program " + prog + ", page " + app.pyName + ", this window's run " + (pkLive == live) + ", top line kept "
                    + (pkTopShown != null && app.now != null && pkTopShown.equals(app.now.getText().toString())) + ", line under Run kept "
                    + (pkHintShown != null && pkPyHint != null && pkHintShown.equals(pkPyHint.getText().toString())) + ", Output kept "
                    + (pkLiveShown != null && pkPyLog != null && pkPyLog.getText().toString().startsWith(pkLiveShown));
                if (pkLive != live || live.done || live.aborted()) {
                    if (pkTicking == live) pkTicking = null;
                    if (pkStopBtn != null && (pkLive == live || pkLive == null)) pkStopBtn.setVisibility(8);
                    PictureOffer.runOver(app);
                    return;
                }
                if (pkStopBtn != null && pkStopBtn.getVisibility() != 0) pkStopBtn.setVisibility(0);
                pkPaintShowRun();
                // Output and the status kept each minute while it runs: Pulsekit closed by Android shows where the run was, not
                // where it was when Pulsekit was last left.
                if (++pkKeepTick % 60 == 0) pkSaveOutput();
                // SogniChat on a folder: its batch log kept up, each file answered kept for Skip already processed as it comes.
                pulsekit.ChatFolder.runProgress(live.text());
                // Its workflow id, once printed: Copy workflow id.
                String wf = pulsekit.SogniDownloads.workflowIn(live.text());
                if (wf != null && !wf.equals(pkWorkflowId)) pkShowWorkflow(wf);
                // DrumMidi without a hit for a while: asked whether to abort.
                String noHits = pulsekit.JavaRun.noHitsQuestion(app.pyName, live, System.currentTimeMillis());
                if (noHits != null) {
                    live.askedAt = System.currentTimeMillis();
                    pkAskAbort = new android.app.AlertDialog.Builder(app).setTitle(app.pyName).setMessage(noHits)
                        .setPositiveButton("Abort", (d, w) -> {
                            live.abort();
                            app.setNow("Aborting " + app.pyName + "\u2026");
                        })
                        .setNegativeButton("Keep waiting", (d, w) -> live.askedAt = System.currentTimeMillis()).show();
                }
                if (pkPyLog != null) {
                    String shownNow = pkPyLog.getText().toString();
                    // Still the running line (lines added after it kept), or this program shown in a run of its own (not a silent one).
                    boolean mine = pkLiveShown != null && shownNow.startsWith(pkLiveShown);
                    pulsekit.BatchQueue bq = pulsekit.BatchQueue.current();
                    boolean ours = prog != null && prog.equals(app.pyName) && (bq == null || !bq.silent);
                    // Something else wrote Output while this program is the one shown (SogniChat's answers saved again ended
                    // there): the running line taken back after a while, not left frozen for the rest of the run.
                    long nowMs = android.os.SystemClock.uptimeMillis();
                    if (mine || ours) pkOutLost = 0;
                    else if (prog != null && (prog.equals(app.pyName) || pkLive == live)) {
                        // (Its own run, whichever program the page has: Auto render's SogniPadd ran while it had SogniChat.)
                        if (pkOutLost == 0) pkOutLost = nowMs;
                        else if (nowMs - pkOutLost >= RECLAIM_MS) {
                            ours = true;
                            pkOutLost = 0;
                        }
                    }
                    if (mine || ours) {
                        paintAt = android.os.SystemClock.uptimeMillis();
                        String line = head + pulsekit.JavaRun.runningLog(live, System.currentTimeMillis());
                        String rest = mine ? shownNow.substring(pkLiveShown.length()) : "";
                        pkPyLog.setText(line + rest);
                        pkLiveShown = line;
                    }
                }
                // The top line and the hint show the same time and news (while nothing else was put there).
                String top = pulsekit.JavaRun.runningTop(prog != null ? prog : app.pyName, live, System.currentTimeMillis());
                // (Something else put there: its line shown a while, then the running line again; the timer froze there before.)
                boolean showing = prog != null && (prog.equals(app.pyName) || pkLive == live);
                long t = android.os.SystemClock.uptimeMillis();
                if (app.now != null && pkTopShown != null && !pkTopShown.equals(app.now.getText().toString()) && showing) {
                    if (pkTopLost == 0) pkTopLost = t;
                    else if (t - pkTopLost >= RECLAIM_MS) pkTopShown = app.now.getText().toString();
                }
                if (app.now != null && pkTopShown != null && pkTopShown.equals(app.now.getText().toString())) {
                    app.setNow(top);
                    pkTopShown = top;
                    pkTopLost = 0;
                    paintAt = android.os.SystemClock.uptimeMillis();
                }
                if (pkPyHint != null && pkHintShown != null && !pkHintShown.equals(pkPyHint.getText().toString()) && showing) {
                    if (pkHintLost == 0) pkHintLost = t;
                    else if (t - pkHintLost >= RECLAIM_MS) {
                        pkHintShown = pkPyHint.getText().toString();
                        pkHintTail = null;
                    }
                }
                if (pkPyHint != null && pkHintShown != null && pkHintShown.equals(pkPyHint.getText().toString())) {
                    pkPyHint.setText(pkHintTail != null ? top + "\n" + pkHintTail : top);
                    pkHintShown = pkPyHint.getText().toString();
                    pkHintLost = 0;
                    paintAt = android.os.SystemClock.uptimeMillis();
                }
                app.handler.postDelayed(this, 1000);
            }
        }, 1000);
    }

    /** The runs going on, by program: {its Live, the head of its "Running…" line}. */
    static final java.util.Map<String, Object[]> PK_RUNNING = new java.util.concurrent.ConcurrentHashMap<String, Object[]>();
    /** Run's question while the same program runs already, for the tests. */
    android.app.AlertDialog pkAskRunning;

    /** The program picked again while its run goes on: its "Running…" line (time and news) shown again and kept up. */
    public boolean pkShowRunning(String name) {
        Object[] r = name == null ? null : PK_RUNNING.get(name);
        if (r == null) return false;
        pulsekit.JavaRun.Live live = (pulsekit.JavaRun.Live) r[0];
        if (live.done || live.aborted()) {
            PK_RUNNING.remove(name, r);
            return false;
        }
        String head = (String) r[1];
        long now = System.currentTimeMillis();
        this.pkLive = live;
        if (this.pkPyLog != null) {
            this.pkPyLog.setText(head + pulsekit.JavaRun.runningLog(live, now));
            this.pkLiveShown = this.pkPyLog.getText().toString();
        }
        String top = pulsekit.JavaRun.runningTop(name, live, now);
        app.setNow(top);
        this.pkTopShown = app.now == null ? null : app.now.getText().toString();
        if (this.pkPyHint != null) {
            this.pkPyHint.setText(top);
            this.pkHintShown = top;
        }
        this.pkTickLive(live, head);
        return true;
    }

    /** Why a run is joined again: "timed out after 1200 s", or its failure. */
    static String pkReconnectWhy(String log) {
        String why = "timed out";
        for (String line : (log == null ? "" : log).split("\n")) {
            String t = line.trim();
            if (t.startsWith("Timed out (")) why = "timed out after " + t.substring(11).replace(").", "").replace(")", "");
            else if (t.startsWith("Failed: ")) why = t.substring(8);
        }
        return why.length() > 100 ? why.substring(0, 100) + "\u2026" : why;
    }

    /** A playlist opened into the code area: Run plays it. */
    static final String PLS_HINT = "A playlist: Run plays it with PlayList.java (the Playlist window, Editor and Viewer).";

    /**
     * A .pls in the code area run: the text (as edited) handed to PlayList.java; what it wrote kept
     * with the playlists and opened in the Playlist window.
     */
    void pkRunPls(final String name, final String text) {
        if (this.pkPyLog != null) this.pkPyLog.setText("Running\u2026");
        app.setNow("PlayList.java: Running\u2026");
        final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        new Thread(() -> {
            pulsekit.JavaRun.Result r;
            try {
                java.io.File in = new java.io.File(new java.io.File(app.getCacheDir(), "pyjav-pls"), new java.io.File(name).getName());
                in.getParentFile().mkdirs();
                java.nio.file.Files.write(in.toPath(), text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                java.util.List<String> argv = new java.util.ArrayList<String>();
                argv.add(in.getAbsolutePath());
                String src = app.programMenus.bundledSource("PlayList.java");
                if (src == null) throw new IllegalStateException("PlayList.java is not among the programs");
                r = pulsekit.JavaRun.run("PlayList.java", src, null, argv);
            } catch (Exception ex) {
                r = new pulsekit.JavaRun.Result("Failed: " + ex.getMessage(), new java.util.ArrayList<pulsekit.JavaRun.FileOut>(), 1);
            }
            final pulsekit.JavaRun.Result done = r;
            main.post(() -> {
                lastPlsRun = done;
                if (this.pkPyLog != null) this.pkPyLog.setText(done.log);
                if (!PlaylistScreen.afterRun(app, done)) app.setNow("PlayList.java made no playlist");
            });
        }, "pulsekit-pls").start();
    }

    /** The last playlist Run handed to PlayList.java, for the tests. */
    static pulsekit.JavaRun.Result lastPlsRun;

    /** Batch log's run: SogniChat's arguments with the copied texts' folder as its Input folder (taken by the next run). */

    public void pkRunPyJav() {
        // A run started here (not by a batch) while a batch has no run going: that batch was left behind
        // (its run never came back: Android stopped Pulsekit, or the run did not start); it is ended.
        boolean byBatch = this.pkFromBatch;
        this.pkFromBatch = false;
        if (pulsekit.Chains.chainOnly(app.pyName)) {
            android.widget.Toast.makeText(app, app.pyName.replace(".java", "") + " " + pulsekit.Chains.CHAIN_ONLY, 1).show();
            return;
        }
        // The same program running already (a folder run going for an hour): Run asks first, never starts a second one over it.
        // (A second SogniChat run copied the folder again over the first one's files and took its place to go on from: the
        // first one's answers were neither saved nor left to go on with.)
        Object[] going = app.pyName == null ? null : PK_RUNNING.get(app.pyName);
        if (going != null) {
            final pulsekit.JavaRun.Live other = (pulsekit.JavaRun.Live) going[0];
            if (!other.done && !other.aborted()) {
                String prog = app.pyName.replaceAll("\\.(java|jar|py)$", "");
                this.pkAskRunning = new android.app.AlertDialog.Builder(app).setTitle(prog + " is running")
                    .setMessage(prog + " is running already (" + pulsekit.JavaRun.runningLine(other, System.currentTimeMillis()) + "). A new run is not started over it.\n\n"
                        + "Stop it: its answers so far are saved as Stop saves them; then Run again.")
                    .setPositiveButton("Keep it running", null)
                    .setNegativeButton("Stop it", (d, w) -> {
                        this.pkLive = other;
                        this.pkStopRun();
                    }).show();
                app.setNow(prog + " is running already: not started again");
                return;
            }
        }
        if (!byBatch) this.pkEndStaleBatch(null);
        if (this.pkMustWait(app.pyName, true)) return;
        // Params' Usage warning (Avatar_Randomizer's Stop at usage) near, reached or over: asked before the run.
        if (!byBatch && this.pkAskUsageFirst(app.pyName)) return;
        // A playlist: PlayList.java plays it.
        if (app.pyName != null && app.pyName.toLowerCase().endsWith(".pls")) {
            this.pkRunPls(app.pyName, app.pyEditor != null ? app.pyEditor.getText().toString() : "");
            return;
        }
        if (app.pyName != null && app.pyName.toLowerCase().endsWith(".prompt")) {
            if (!this.pkOutputResume) {
                this.pkLoadRefs(app.pkPromptSource);
                this.pkPrepareOutput();
                if (this.pkOutputInvented && pulsekit.PromptRun.logOutput(this.pkOutputName)) {
                    pulsekit.PyJavUi.askOutput(app);
                    return;
                }
            }
            this.pkOutputResume = false;
        }
        if (app.pyName != null && app.pyName.toLowerCase().endsWith(".prompt") && "ai".equals(this.pkPromptRun)) {
            String body = app.pyEditor != null ? app.pyEditor.getText().toString() : "";
            body = pulsekit.PromptRun.withoutDescription(this.pkPromptDescription, body);
            pulsekit.PyJavRecent.remember(app.getFilesDir(), app.pyName, "", app.pkPromptSource == null ? body : app.pkPromptSource, null);
            this.pkRefreshRecent(0);
            pulsekit.PyJavUi.chooseAi(app, body, this.pkRef1Path, this.pkRef2Path);
            return;
        }
        String extra = this.pkPyArgs != null ? this.pkPyArgs.getText().toString() : "";
        String hint = this.pkPyHint != null ? this.pkHintFull : "";
        this.pkTopNotes.clear();
        this.pkTopShownNotes = null;
        if (this.pkPyLog != null) this.pkPyLog.setText(this.pkPromptReport != null && this.pkPromptReport.length() > 0 ? this.pkPromptReport + "\nRunning…" : "Running…");
        boolean report = this.pkPromptReport != null && this.pkPromptReport.length() > 0;
        String top = (app.pyName == null ? "script.py" : app.pyName) + ": Running\u2026";
        if (this.pkPyHint != null) this.pkPyHint.setText(report ? this.pkPromptReport : top);
        this.pkHintShown = report ? null : top;
        this.pkHintTail = null;
        app.setNow(top);
        this.pkTopShown = top;
        String name = app.pyName == null ? "script.py" : app.pyName;
        String listed = app.programMenus.sourceToRun();
        String src = listed != null ? listed : (app.pyEditor != null ? app.pyEditor.getText().toString() : "");
        java.util.List<pulsekit.ProgramParams.Param> runParams = pulsekit.ProgramParams.parse(pulsekit.PyJavHints.programText(name, src, app.pkPyBytes));
        String savedNow = pulsekit.PyJavParams.load(app, name);
        String field = extra;
        extra = pulsekit.PyJavParams.merge(pulsekit.PyJavHints.programText(name, src, app.pkPyBytes), extra, savedNow);
        // Avatar_Randomizer's Sogni writes them: SogniChat's Params with its requests' folder as the Input folder.
        if (this.pkSogniWrites != null && "SogniChat.java".equals(name)) {
            @SuppressWarnings("unchecked")
            java.util.List<String> raNow = this.pkSogniWrites.length > 2 ? (java.util.List<String>) this.pkSogniWrites[2] : null;
            // Blend with other: its picture (a video's first frame) sent with each request.
            java.io.File blend = pulsekit.SogniWrites.blendPicture(raNow);
            if (raNow != null && raNow.contains("--blend_other")) this.pkAddLogLine(pulsekit.SogniWrites.blendSaid(raNow, blend));
            java.util.List<String> chat = pulsekit.SogniWrites.chatArgs(pulsekit.JavaRun.split(extra), (java.io.File) this.pkSogniWrites[0], ((Integer) this.pkSogniWrites[1]).intValue(), blend);
            StringBuilder sb = new StringBuilder();
            for (String a : chat) sb.append(sb.length() == 0 ? "" : " ").append(pulsekit.JavaRun.quoteArg(a));
            extra = sb.toString();
        }
        // (Kept through SogniChat's questions before its run, which run it again; gone with its result or another program's run.)
        if (!"SogniChat.java".equals(name)) this.pkSogniWrites = null;
        // SogniPedit's and SogniPadd's Input folder: a batch, the program run once for each file (FolderRuns);
        // its Input group: each section of the group (Run sections); both set: asked which (not within a batch's run).
        final java.util.List<String> given = pulsekit.JavaRun.split(extra);
        boolean ownRun = pulsekit.BatchQueue.runOf(name) == null;
        // SogniChat's Batch log: the picked logs' text files copied into a folder of their own (off the screen's thread),
        // that folder then run as the Input folder (Include subfolders not used).
        final String fromBatch = ownRun && "SogniChat.java".equals(name) ? pulsekit.BatchInput.of(given) : null;
        if (fromBatch != null) {
            final java.util.List<pulsekit.ProgramParams.Param> rp = runParams;
            final String program = name;
            // (Output shows this sort's lines from the start: left showing Running…, they were kept but not shown.)
            this.pkRunLog = "";
            if (this.pkPyLog != null) this.pkPyLog.setText("");
            this.pkAddLogLine("SogniChat: copying the batch logs' texts\u2026");
            app.setNow("Batch log: copying the texts\u2026");
            new Thread(() -> {
                java.io.File base = new java.io.File(app.getFilesDir(), "sogni");
                // What it is doing, on the top line and under Run (thousands of texts take a while).
                java.util.function.Consumer<String> progress = line -> app.runOnUiThread(() -> {
                    app.setNow(line);
                    if (this.pkPyHint != null) this.pkPyHint.setText(line);
                });
                String said = pulsekit.BatchInput.copy(base, fromBatch, (n, where) -> LogsScreen.readLogged(app, n, where), progress);
                java.util.List<Object[]> logs = pulsekit.BatchInput.logs(fromBatch);
                final java.io.File dir = pulsekit.BatchInput.folder(base, fromBatch, logs);
                final java.util.List<String> args = pulsekit.BatchInput.argsFor(given, dir);
                final String line = said;
                // Not sent to Sogni: the texts not processed yet (at most Max files) sorted as SogniChat's answers are
                // (word lists, groups, avatar and background files as its Params say).
                final java.util.List<String> notes = new java.util.ArrayList<String>();
                final java.util.List<pulsekit.JavaRun.FileOut> texts = logs.isEmpty() ? new java.util.ArrayList<pulsekit.JavaRun.FileOut>() : pulsekit.BatchInput.texts(args, notes);
                app.runOnUiThread(() -> {
                    this.pkAddLogLine("SogniChat: " + line);
                    if (logs.isEmpty()) {
                        app.setNow("SogniChat: " + line);
                        return;
                    }
                    this.pkSortBatch(program, args, texts, notes);
                });
            }, "pulsekit-batch-input").start();
            return;
        }
        final String inGroup = ownRun && pulsekit.FolderRuns.wanted(name) ? pulsekit.InputGroup.of(given) : null;
        final boolean inFolder = ownRun && pulsekit.FolderRuns.folderRun(name, given);
        if (inGroup != null || inFolder) {
            String choice = this.pkInputChoice;
            this.pkInputChoice = null;
            if (inGroup != null && inFolder && choice == null) {
                final String[] picks = {pulsekit.InputGroup.BOTH, pulsekit.InputGroup.FOLDER, pulsekit.InputGroup.GROUP};
                pkInputAsk = new android.app.AlertDialog.Builder(app).setTitle(pulsekit.InputGroup.ASK).setItems(picks, (d, w) -> {
                    this.pkInputChoice = picks[w];
                    this.pkRunPyJav();
                }).setNegativeButton("Cancel", (d, w) -> app.setNow("Not run")).show();
                return;
            }
            boolean doGroup = inGroup != null && !pulsekit.InputGroup.FOLDER.equals(choice);
            boolean doFolder = inFolder && !pulsekit.InputGroup.GROUP.equals(choice);
            if (doGroup) {
                java.util.List<pulsekit.PromptVault.SogniSection> secs;
                try {
                    secs = pulsekit.InputGroup.sections(pulsekit.PromptVault.open(app.getFilesDir()), name, inGroup);
                } catch (Exception ex) {
                    secs = new java.util.ArrayList<pulsekit.PromptVault.SogniSection>();
                }
                if (secs.isEmpty()) {
                    this.pkAddLogLine(pulsekit.SogniSections.app(name) + ": no sections in group " + inGroup);
                    if (!doFolder) return;
                } else {
                    final java.util.List<pulsekit.ProgramParams.Param> rp = runParams;
                    final String folderProgram = name;
                    // Both: the folder's runs after the group's (when it was not stopped).
                    if (doFolder) this.pkAfterBatch = () -> this.pkStartFolderRun(folderProgram, rp, given);
                    this.pkAddLogLine("Group " + inGroup + ": " + secs.size() + " section" + (secs.size() == 1 ? "" : "s") + " of " + pulsekit.SogniSections.app(name));
                    this.pkRunSections(name, runParams, secs);
                    return;
                }
            }
            this.pkStartFolderRun(name, runParams, given);
            return;
        }
        // Switches typed in the field (a --plugin by hand) go into the Params too: they stay for the next run.
        if (savedNow != null && pulsekit.ProgramParams.typed(runParams, field).length() > 0)
            pulsekit.PyJavParams.store(app, name, pulsekit.ProgramParams.build(runParams, pulsekit.ProgramParams.values(runParams, pulsekit.ProgramParams.typed(runParams, extra), "")));
        src = pulsekit.PromptRun.withoutDescription(this.pkPromptDescription, src);
        java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
        if (!dir.isDirectory()) dir.mkdirs();
        String filled = pulsekit.PyJavHints.fillArgs(extra, hint, this.pkPyInputToken, this.pkPyInputPath, dir.getAbsolutePath());
        String out = pulsekit.PyJavHints.outputFile(this.pkPyInputPath, hint + "\n" + extra, dir.getAbsolutePath());
        if (out.length() > 0 && !this.pkOutputInvented) this.pkPyOutputPath = out;
        if (this.pkPyArgs != null && filled.length() > 0) this.pkPyArgs.setText(filled);
        // (Pulsekit's own programs' source is in the app, not kept with each run: sixty copies made the list megabytes.)
        pulsekit.PyJavRecent.remember(app.getFilesDir(), name, filled, app.programMenus.bundledSource(name) != null ? "" : src, app.pkPyBytes);
        this.pkRefreshRecent(0);
        java.util.List argv;
        if ((this.pkPyInputPath != null && this.pkPyInputPath.length() > 0) || out.length() > 0) {
            argv = pulsekit.PyJavHints.programArgs(filled, this.pkPyInputToken, this.pkPyInputPath, hint, dir.getAbsolutePath());
            if (this.pkPyHint != null) {
                // The input (and output) said below the running line, which the run's tick keeps up (a chain step's SogniJoin showed only "Selected input").
                String notice = pulsekit.PyJavHints.outputNotice(filled, hint, this.pkPyInputPath, dir.getAbsolutePath());
                boolean running = this.pkHintShown != null;
                this.pkHintTail = running && notice != null && notice.trim().length() > 0 ? notice.trim() : null;
                this.pkPyHint.setText(running && this.pkHintTail != null ? this.pkHintShown + "\n" + this.pkHintTail : notice);
                if (running) this.pkHintShown = this.pkPyHint.getText().toString();
            }
        } else {
            int swing = app.swingBar != null ? app.swingBar.getVal() : 0;
            argv = pulsekit.JavaRun.argvFor(src, app.bpm(), app.style, app.bars, swing, extra, app.tsNum, app.tsDen);
        }
        // A step of Midi2Wav's test (CompareHits on the test's files): exactly these arguments.
        final java.util.List<String> forcedWas = this.pkForcedArgs;
        if (this.pkForcedArgs != null) {
            argv = new java.util.ArrayList<String>(this.pkForcedArgs);
            this.pkForcedArgs = null;
        }
        // The key file from Drum Midi Settings for every program that takes one (ImageUpscaler's runs have an input file).
        argv = pulsekit.JavaRun.withKeyFile(this.pkProgramText(), new java.util.ArrayList<String>(argv));
        // Midi2Wav without a SoundFont: Pulsekit's kit (the active drum set) as one.
        if (pulsekit.JavaRun.needsKit(name, argv)) {
            try {
                java.io.File kit = new java.io.File(dir, "Pulsekit-kit.sf2");
                java.io.FileOutputStream fos = new java.io.FileOutputStream(kit);
                try {
                    fos.write(pulsekit.AudioIo.encodeSf2(app.playback.mixVoices(), "Pulsekit"));
                } finally {
                    fos.close();
                }
                argv = pulsekit.JavaRun.withKit(argv, kit.getAbsolutePath());
            } catch (Exception ex) {
                app.setNow("Could not write Pulsekit's kit as a SoundFont: " + ex.getMessage());
            }
        }
        // Hydrogen songs and patterns, and Reaper projects, given to a program: their MIDI.
        argv = pulsekit.DrumFiles.midiArgs(argv, dir);
        // A folder picked for Midi2HydroPattern (--dir): its MIDI files copied into the work folder.
        StringBuilder staged = new StringBuilder();
        // SogniChat's picked input folder: its files copied off the screen's thread (a big folder kept the screen busy),
        // then the run started again with what was copied.
        // (The run started again takes the copy once, as it is: its arguments made again need not be the same to the letter.)
        String stageKey = name;
        boolean stagedNow = this.pkStagedArgv != null && stageKey.equals(this.pkStagedKey);
        if (stageInBackground && !stagedNow && MidiFolder.copiesFolder(name, argv)) {
            final java.util.List<String> toCopy = new java.util.ArrayList<String>(argv);
            final java.io.File work = dir;
            final String key = stageKey;
            final boolean wasBatch = byBatch;
            // Pictures and videos are read where they are only with Photos and videos allowed: asked once, then the run goes on (copies without it).
            if (!pulsekit.MediaBrowser.askedForFolder && !pulsekit.MediaBrowser.mediaAllowed(app)) {
                pulsekit.MediaBrowser.askedForFolder = true;
                pulsekit.MediaBrowser.afterAnswer = () -> {
                    this.pkForcedArgs = forcedWas;
                    this.pkFromBatch = wasBatch;
                    this.pkRunConfirmed = true;
                    this.pkUsageRunOk = !wasBatch;
                    if (name.equals(app.pyName)) this.pkRunPyJav();
                };
                app.setNow(pulsekit.SogniSections.app(name) + ": allow Photos and videos, so the folder's pictures are read where they are (not copied)");
                this.pkAddLogLine("Asking for Photos and videos: with it the input folder's pictures and videos are read where they are, without it they are copied.");
                pulsekit.MediaBrowser.askMedia(app);
                return;
            }
            app.setNow(pulsekit.SogniSections.app(name) + ": getting the input folder's files ready\u2026");
            this.pkAddLogLine("Getting the input folder's files ready (read where they are, copied only when Pulsekit may not read them there)\u2026");
            new Thread(() -> {
                StringBuilder note = new StringBuilder();
                java.util.List<String> got;
                try {
                    got = MidiFolder.forProgram(app, name, toCopy, work, note);
                } catch (Throwable ex) {
                    got = null;
                    note.append("Could not copy the input folder: ").append(ex.getMessage());
                }
                final java.util.List<String> copied = got;
                app.runOnUiThread(() -> {
                    if (copied == null) {
                        app.setNow(pulsekit.SogniSections.app(name) + ": " + note);
                        this.pkAddLogLine(note.toString());
                        return;
                    }
                    this.pkStagedKey = key;
                    this.pkStagedArgv = copied;
                    this.pkStagedNote = note.toString();
                    // Started again as it was (its arguments, a batch's run, the usage already read).
                    this.pkForcedArgs = forcedWas;
                    this.pkFromBatch = wasBatch;
                    this.pkRunConfirmed = true;
                    this.pkUsageRunOk = !wasBatch;
                    if (name.equals(app.pyName)) this.pkRunPyJav();
                    else {
                        // Another program picked meanwhile: not run (the copy not kept for a later run).
                        this.pkStagedKey = null;
                        this.pkStagedArgv = null;
                        this.pkAddLogLine(pulsekit.SogniSections.app(name) + ": not run (another program was picked while its folder was copied)");
                    }
                });
            }, "pulsekit-folder-copy").start();
            return;
        }
        if (stagedNow) {
            argv = this.pkStagedArgv;
            staged.append(this.pkStagedNote == null ? "" : this.pkStagedNote);
            this.pkStagedKey = null;
            this.pkStagedArgv = null;
        } else argv = MidiFolder.forProgram(app, name, argv, dir, staged);
        if (staged.length() > 0) app.setNow(name.replace(".java", "") + " \u00b7 " + staged);
        // MediaBrowser without a folder: the one the Media browser opened last.
        if ("MediaBrowser.java".equals(name)) {
            pulsekit.MediaBrowser.load(app);
            argv = pulsekit.MediaDir.withLastRoot(argv);
        }
        // PlayList --nogui without a list writes the Default playlist: its file given.
        argv = pulsekit.Playlist.withDefault(name, argv, app.getFilesDir());
        // Params' Save this run into DB: taken off (the program never sees it), stored after the run.
        this.pkSaveRun = false;
        while (argv.remove(pulsekit.PromptKeep.SAVE_RUN)) this.pkSaveRun = true;
        // Params' Destination subfolder: taken off too, kept with the run's download (Downloads' Move uses it).
        final String subPattern = pulsekit.DownloadMove.takeSub(argv);
        // Params' Batch folder: taken off; a batch's run (Run sections, an input folder, Auto render) keeps its files
        // there instead of Download (the folder's % codes filled in once, at the batch's first run).
        String batchPattern = pulsekit.DownloadMove.takeBatch(argv);
        // SogniChat with Output name: its raw chat not written (the processed copy is saved under that name).
        ArtJava.rawTextOff = !pulsekit.ChatFolder.rawKept(name, "SogniChat.java".equals(name) ? PyJavParams.programTextOf(app, name) : null, argv);
        pulsekit.BatchQueue inBatchQ = pulsekit.BatchQueue.runOf(name);
        // A run of its own (not a batch's): its Picture ready or Video ready has no Back.
        if (inBatchQ == null && !name.equals(ReadyBack.forProgram)) ReadyBack.clear();
        // Params' Batch group: taken off; a batch's run gets %g in its output name filled in with it (its files go in it after).
        String groupPattern = pulsekit.DownloadMove.takeValue(argv, pulsekit.DownloadMove.BATCH_GROUP);
        // Params' Usage warning: read before a batch (pkBatchNext), not the program's.
        pulsekit.DownloadMove.takeValue(argv, pulsekit.SogniUsage.WARN_PARAM);
        // Chain and Batch prompt: Pulsekit's (the chain starts when the run or batch is over).
        // Go on with a folder run Pulsekit was closed in: the files answered left out (Skip already processed).
        if (this.pkForceSkipDone) {
            this.pkForceSkipDone = false;
            if ("SogniChat.java".equals(name) && argv.contains("--input_dir") && !argv.contains("--skip_done")) argv.add("--skip_done");
        }
        pulsekit.Chain.forChat(name, argv);
        pulsekit.Chain.strip(argv);
        pulsekit.Chains.strip(argv);
        pulsekit.InputGroup.strip(argv);
        pulsekit.BatchInput.strip(argv);
        // SogniChat's Auto-exclude words: kept with its Document ready setting (its answers processed so).
        pulsekit.TextReady.takeAutoExclude(app.getFilesDir(), name, argv);
        // Strict duplicate rule: Pulsekit's (SogniChat's folder listing reads it).
        pulsekit.ChatFolder.takeStrict(argv);
        // Persona (Sogni_RTV): the Avatars subcollection's pictures as references, its avatar text before the prompt.
        if (("Sogni_RTV.java".equals(name) || "SogniPedit.java".equals(name)) && argv.contains(pulsekit.Persona.TOKEN)) {
            CollectionsScreen.load(app);
            if ("SogniPedit.java".equals(name)) pulsekit.Persona.applyPedit(argv, e -> CollectionsScreen.fileFor(app, e));
            else pulsekit.Persona.apply(argv, 12, 9, e -> CollectionsScreen.fileFor(app, e));
            if (pulsekit.Persona.said != null) this.pkAddLogLine(pulsekit.Persona.said);
        }
        // SogniChat's Avatars tab: kept for its answers (Pulsekit's).
        pulsekit.AnswerParts.take(name, argv);
        // SogniPedit's Randomize outfit: a random outfit into its prompt, new for each run.
        String outfit = pulsekit.RandomOutfit.take(name, argv, g -> {
            try {
                return pulsekit.RandomOutfit.groupNames(pulsekit.PromptVault.open(app.getFilesDir()), g);
            } catch (Exception ex) {
                return new java.util.ArrayList<String>();
            }
        });
        if (outfit != null) this.pkAddLogLine(outfit);
        if (inBatchQ != null && groupPattern.length() > 0) {
            if (inBatchQ.group == null) inBatchQ.group = pulsekit.BatchGroup.resolve(app.getFilesDir(), groupPattern);
            java.util.List<String> groupFilled = pulsekit.BatchGroup.withGroup(pulsekit.ProgramParams.parse(PyJavParams.programTextOf(app, name)), argv, inBatchQ.group);
            if (groupFilled != argv) {
                argv.clear();
                argv.addAll(groupFilled);
            }
        }
        ArtJava.batchSub = null;
        if (inBatchQ != null && batchPattern.length() > 0) {
            // (%g, %g%: the batch's group, Batch group's name.)
            if (inBatchQ.outFolder == null) inBatchQ.outFolder = ArtJava.subOf(pulsekit.DownloadMove.sizeCodes(pulsekit.BatchGroup.fillGroup(batchPattern, inBatchQ.group), argv));
            ArtJava.batchSub = inBatchQ.outFolder;
        }
        // The batch run's own folder (the avatar round's Avatar folder, Background folder) before the batch's.
        if (inBatchQ != null && inBatchQ.runOutDir().length() > 0) ArtJava.batchSub = ArtJava.subOf(pulsekit.DownloadMove.sizeCodes(pulsekit.BatchGroup.fillGroup(inBatchQ.runOutDir(), inBatchQ.group), argv));
        // A prompt sheet's run: its mode, reference files and output name (as on the desktop, only for a
        // .prompt: ImageUpscaler opened after one was given the sheet's files too).
        if (name.toLowerCase().endsWith(".prompt")) {
            argv.add("--pk-run");
            argv.add(this.pkPromptRun == null ? "bash" : this.pkPromptRun);
            if (this.pkRef1Path != null && this.pkRef1Path.length() > 0 && !argv.contains(this.pkRef1Path)) argv.add(this.pkRef1Path);
            if (this.pkRef2Path != null && this.pkRef2Path.length() > 0 && !argv.contains(this.pkRef2Path)) argv.add(this.pkRef2Path);
            if (this.pkOutputInvented && this.pkPyOutputPath != null && this.pkPyOutputPath.length() > 0 && !argv.contains(this.pkPyOutputPath)) argv.add(this.pkPyOutputPath);
        }
        // A picture picked from the library and gone from the temp folder since (the phone emptied it): written again, or said.
        if (pulsekit.InputOrigins.anyGone(app.getFilesDir(), argv, app.getCacheDir())) try {
            java.util.List<String> gone = pulsekit.InputOrigins.missing(app.getFilesDir(), argv, app.getCacheDir(), pulsekit.PromptVault.open(app.getFilesDir()));
            if (!gone.isEmpty()) {
                String note = pulsekit.InputOrigins.missingNote(gone);
                if (this.pkPyLog != null) this.pkPyLog.setText(note);
                app.setNow(note);
                return;
            }
        } catch (Exception ignored) {
            // the program says what it misses
        }
        // SogniChat: Run without Auto render chosen (its Send to program empty): both auto rows left out of this run.
        if (this.pkChatNoAuto) pulsekit.ChatFolder.withoutAuto(argv);
        this.pkChatNoAuto = false;
        // Auto render with no Send to program: run without it, or choose the program (kept in the Params).
        if (pulsekit.ChatFolder.autoWithoutProgram(name, argv)) {
            final String chatName = name;
            this.pkAskChat = new android.app.AlertDialog.Builder(app).setTitle("Auto render").setMessage(pulsekit.ChatFolder.AUTO_NO_PROGRAM)
                .setPositiveButton(pulsekit.ChatFolder.RUN_WITHOUT_AUTO, (d, w) -> {
                    this.pkChatNoAuto = true;
                    this.pkRunPyJav();
                })
                .setNeutralButton(pulsekit.ChatFolder.CHOOSE_PROGRAM, (d, w) -> this.pkAskChat = new android.app.AlertDialog.Builder(app).setTitle("Render with")
                    .setItems(pulsekit.ChatFolder.RENDER_PROGRAMS, (d2, which) -> {
                        java.util.List<pulsekit.ProgramParams.Param> cps = pulsekit.ProgramParams.parse(PyJavParams.programTextOf(app, chatName));
                        PyJavParams.store(app, chatName, pulsekit.ProgramParams.withValue(cps, PyJavParams.load(app, chatName), "--send_program", pulsekit.ChatFolder.RENDER_PROGRAMS[which]));
                        this.pkRunPyJav();
                    }).setNegativeButton("Cancel", null).show())
                .setNegativeButton("Cancel", (d, w) -> app.setNow("Not run")).show();
            return;
        }
        // Silent auto mode with Output name, Output folder or Send to group empty: asked first.
        java.util.List<String> chatEmpty = this.pkChatAsked ? new java.util.ArrayList<String>()
            : pulsekit.ChatFolder.silentEmpty(name, "SogniChat.java".equals(name) ? pulsekit.ProgramParams.parse(PyJavParams.programTextOf(app, name)) : new java.util.ArrayList<pulsekit.ProgramParams.Param>(), argv);
        this.pkChatAsked = false;
        if (!chatEmpty.isEmpty()) {
            this.pkAskChat = new android.app.AlertDialog.Builder(app).setTitle("Silent auto mode").setMessage(pulsekit.ChatFolder.silentEmptyAsk(chatEmpty))
                .setPositiveButton(pulsekit.ChatFolder.RUN_ANYWAY, (d, w) -> {
                    this.pkChatAsked = true;
                    this.pkRunPyJav();
                })
                .setNegativeButton("Cancel", (d, w) -> app.setNow("Not run")).show();
            return;
        }
        // SogniMusic's test without drums asked for: said first (DrumMidi would find nothing to check).
        String drums = this.pkDrumsWarned ? null : pulsekit.Midi2WavTest.drumsWarning(name, argv);
        this.pkDrumsWarned = false;
        if (drums != null) {
            if (this.pkPyLog != null) this.pkPyLog.setText(drums);
            app.setNow("SogniMusic's test needs drums");
            this.pkAskDrums = new android.app.AlertDialog.Builder(app).setTitle("SogniMusic test").setMessage(drums)
                .setPositiveButton("Run anyway", (d, w) -> {
                    this.pkDrumsWarned = true;
                    this.pkRunPyJav();
                })
                .setNegativeButton("Cancel", (d, w) -> app.setNow("Not run: SogniMusic's test needs drums")).show();
            return;
        }
        this.pkLastArgv = argv;
        // Each run keeps its own pending entry and File > Downloads run (PyJavUi.Run): one started
        // while another goes no longer takes over the other's (which then stayed In progress).
        this.pkPending = pulsekit.PendingOps.guarded(name, false) ? pulsekit.PendingOps.add(name, pulsekit.PendingOps.files(argv), this.pkSaveRun || pulsekit.PendingOps.storesInDb(argv)) : null;
        // File > Downloads: the Sogni run is in progress until its result is in (a reconnect carries on its run).
        pulsekit.SogniDownloads.init(app.getFilesDir());
        Long reuse = this.pkReconnectDownload;
        this.pkReconnectDownload = null;
        String note = this.pkReconnectNote;
        this.pkReconnectNote = null;
        if (note == null) this.pkReconnects = 0;
        // Downloads > Also other programs' files: another program's run gets an entry of its own (not a pending DB operation).
        if (this.pkPending == null && pulsekit.SogniDownloads.other(name) && pulsekit.SogniDownloads.listed(name)) this.pkPending = OTHER_RUN + System.nanoTime();
        if (this.pkPending != null && pulsekit.SogniDownloads.listed(name)) DOWNLOAD_OF.put(this.pkPending, reuse != null ? reuse : Long.valueOf(pulsekit.SogniDownloads.started(name, System.currentTimeMillis())));
        // Create again (File > Downloads): the arguments this run had.
        if (this.pkPending != null && DOWNLOAD_OF.containsKey(this.pkPending)) pulsekit.SogniDownloads.args(DOWNLOAD_OF.get(this.pkPending).longValue(), this.pkPyArgs != null ? this.pkPyArgs.getText().toString() : "");
        RUNS.incrementAndGet();
        // Kept running (a notification) until the run is over: switching apps does not lose it.
        pulsekit.RunKeeper.start(app, name);
        this.pkShowWorkflow(null);
        // Where the run's files are kept (Download): an output name's %n counts the files there too.
        try {
            System.setProperty("pulsekit.outdir", android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS).getAbsolutePath());
        } catch (Throwable ignored) {
            // no shared storage
        }
        pulsekit.JavaRun.Live live = pulsekit.JavaRun.start(name, src, app.pkPyBytes, argv, pulsekit.PyJavUi.listener(app, this.pkPending, argv, this.pkSaveRun, src));
        this.pkLastLive = live;
        this.pkEndedAt = 0;
        // Its workflow id and exact arguments kept with its download: Resume download if the app is closed.
        Long downloadRun = this.pkPending == null ? null : DOWNLOAD_OF.get(this.pkPending);
        if (downloadRun != null) {
            pulsekit.SogniDownloads.argv(downloadRun.longValue(), argv);
            if (subPattern.length() > 0) pulsekit.SogniDownloads.subfolder(downloadRun.longValue(), subPattern);
            // Its files in the Batch folder: Move (automatically) leaves them there.
            if (ArtJava.batchSub != null) pulsekit.DownloadMove.keep(downloadRun.longValue());
            live.download(downloadRun.longValue());
        }
        if (note != null) live.add(note + "\n");
        // Where the work writes now (a window made again follows this one, not one the runs left behind).
        pkRunner = new java.lang.ref.WeakReference<PyJav>(this);
        String head = note == null ? (this.pkPromptReport != null && this.pkPromptReport.length() > 0 ? this.pkPromptReport + "\n" : "") : note + "\n";
        this.pkLive = live;
        // The code is not needed while it runs: the page is the run's (shown again when the run is over).
        this.pkCodeShown(false);
        // Kept by the program: shown again when it is picked after another (SogniPedit's Params looked at meanwhile).
        PK_RUNNING.put(name, new Object[] {live, head});
        pkTellShown(name, live);
        // The program this run is (the result is its own, whichever program is on the page when it ends).
        this.pkRunProgram = name;
        if (this.pkPyLog != null) {
            this.pkPyLog.setText(head + "Running\u2026");
            this.pkLiveShown = this.pkPyLog.getText().toString();
        }
        this.pkTickLive(live, head);
    }

    /** The run's own pending entry, arguments and Save this run into DB, before its result is shown (PyJavUi.Run). */
    public void pkShowPyResult(pulsekit.JavaRun.Result result, String pending, java.util.List<String> argv, boolean saveRun, String src) {
        this.pkPending = pending;
        this.pkLastArgv = argv;
        this.pkSaveRun = saveRun;
        // The run's Destination subfolder (kept with its download), given again to a reconnect or resume.
        Long subRun = pending == null ? null : DOWNLOAD_OF.get(pending);
        pulsekit.SogniDownloads.Run subOf = subRun == null ? null : pulsekit.SogniDownloads.run(subRun.longValue());
        final String subPattern = subOf == null ? "" : subOf.subfolder;
        // Timed out (or the network went away) while the workflow goes on on Sogni: joined again.
        String log = result == null ? null : result.log;
        // --to_mixer: the AudioMixer opens with the tracks the run added.
        if (result != null && pulsekit.MixerOut.opensAfter(app.pyName, argv, result.code, result.log)) app.handler.post(() -> AudioMixerScreen.offer(app));
        java.util.List<String> again = this.pkReconnects < pulsekit.JavaRun.RECONNECTS ? pulsekit.JavaRun.reconnectArgs(app.pyName, src, log, argv) : null;
        if (again != null && result != null && result.files != null && !result.files.isEmpty()) {
            boolean media = false;
            for (int i = 0; i < result.files.size(); i++) if (((pulsekit.JavaRun.FileOut) result.files.get(i)).name.toLowerCase().matches(".*\\.(mp4|webm|mov|mp3|wav|png|jpe?g|webp)$")) media = true;
            if (media) again = null;
        }
        if (again != null) {
            this.pkReconnects++;
            if (saveRun) again.add(pulsekit.PromptKeep.SAVE_RUN);
            pulsekit.DownloadMove.giveSub(again, subPattern);
            String note = "Reconnecting to workflow " + pulsekit.JavaRun.workflowOf(again) + " (" + pkReconnectWhy(log) + "; try " + this.pkReconnects + " of " + pulsekit.JavaRun.RECONNECTS + ")\u2026";
            pulsekit.PendingOps.done(pending);
            Long download = pending == null ? null : DOWNLOAD_OF.remove(pending);
            if (download != null) pulsekit.SogniDownloads.reconnecting(download.longValue(), note);
            this.pkReconnectDownload = download;
            this.pkReconnectNote = note;
            this.pkPending = null;
            this.pkForcedArgs = again;
            this.pkRunConfirmed = true;
            this.pkDrumsWarned = true;
            app.setNow(note);
            this.pkRunPyJav();
            return;
        }
        this.pkShowPyResult(result);
        // Any other failure with its workflow known: asked whether to resume it (no new run is paid for).
        final java.util.List<String> resume = pulsekit.JavaRun.resumeArgs(app.pyName, src, log, argv);
        if (resume != null && log != null && log.indexOf("Failed") >= 0) {
            if (saveRun) resume.add(pulsekit.PromptKeep.SAVE_RUN);
            pulsekit.DownloadMove.giveSub(resume, subPattern);
            // The run ended while Pulsekit's screen was closed (the phone locked, another app): no dialog on it.
            if (app.isFinishing() || (android.os.Build.VERSION.SDK_INT >= 17 && app.isDestroyed())) {
                app.setNow("Failed; its workflow " + pulsekit.JavaRun.workflowOf(resume) + " can be resumed from File > Downloads");
                return;
            }
            try {
            pkAskResume = new android.app.AlertDialog.Builder(app).setTitle("Resume " + app.pyName + "?")
                .setMessage(pulsekit.JavaRun.resumeQuestion(log, resume))
                .setPositiveButton("Resume", (d, w) -> {
                    this.pkReconnectNote = "Resuming workflow " + pulsekit.JavaRun.workflowOf(resume) + "\u2026";
                    this.pkForcedArgs = resume;
                    this.pkRunConfirmed = true;
                    this.pkDrumsWarned = true;
                    app.setNow(this.pkReconnectNote);
                    this.pkRunPyJav();
                })
                .setNegativeButton("No", null).show();
            } catch (RuntimeException closed) {
                // The window went away as it was shown (WindowManager.BadTokenException): said instead.
                pulsekit.Logs.error("Resume question not shown", closed);
                app.setNow("Failed; its workflow " + pulsekit.JavaRun.workflowOf(resume) + " can be resumed from File > Downloads");
            }
        }
    }

    /** The Resume question shown last (for the tests). */
    static android.app.AlertDialog pkAskResume;

    public void pkAcceptOutput(String answer) {
        String given = answer == null ? "" : answer.trim();
        if (given.length() > 0) {
            pulsekit.PromptRun.Sheet sheet = pulsekit.PromptRun.parse(app.pkPromptSource);
            String title = sheet != null && sheet.name != null && sheet.name.length() > 0 ? sheet.name : app.pyName;
            String category = sheet != null && sheet.category != null && sheet.category.length() > 0 ? sheet.category : app.pkPromptCategory;
            String model = sheet != null && sheet.model != null ? sheet.model : "";
            String body = app.pyEditor != null ? app.pyEditor.getText().toString() : "";
            String fileName = pulsekit.PromptRun.chooseOutputName(title, category, this.pkPromptRun, model, body, given);
            this.pkOutputName = fileName;
            this.pkOutputInvented = true;
            this.pkOutputSaved = false;
            java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
            if (!dir.isDirectory()) dir.mkdirs();
            this.pkPyOutputPath = new java.io.File(dir, fileName).getAbsolutePath();
            String note = "Output file: " + fileName;
            String report = this.pkPromptReport == null ? "" : this.pkPromptReport;
            int cut = report.indexOf("\nOutput file:");
            if (cut >= 0) report = report.substring(0, cut);
            this.pkPromptReport = report.length() == 0 ? note : report + "\n" + note;
        }
        this.pkOutputResume = true;
        this.pkRunPyJav();
    }

    public void pkCancelOutput() {
        this.pkOutputInvented = false;
        this.pkOutputResume = false;
        this.pkShowAiResult("Cancelled.");
    }

    public void pkSetPyArgs(java.lang.String args) {
        java.lang.String extra = this.pkPyArgs != null ? this.pkPyArgs.getText().toString() : "";
        java.lang.String merged = pulsekit.PyJavParams.merge(extra, args);
        if (this.pkPyArgs != null) this.pkPyArgs.setText(merged);
        app.setNow("Params saved");
    }

    public void pkOpenParams() {
        // This window never had a program picked, its Output a run's followed from the earlier window: that run's program.
        if ("drum_midi.py".equals(app.pyName) && pkFollowedProgram != null && app.programMenus != null && !pulsekit.AudioMix.PROGRAM.equals(pkFollowedProgram)) {
            String fp = pkFollowedProgram;
            pkFollowedProgram = null;
            try {
                app.programMenus.selectProgram(fp.toLowerCase(java.util.Locale.ROOT).endsWith(".py") ? "Python" : "Java", fp);
            } catch (Throwable ignored) {
                // its own Params
            }
        }
        // A silent run going (Render, Edit, Autosend): the program shown is not the one running; its Params open.
        Object[] shown = this.pkShownState();
        if (shown != null && shown[0] != null) {
            String sname = (String) shown[0];
            String ssrc = (String) shown[3];
            if (ssrc == null) ssrc = app.programMenus.bundledSource(sname);
            java.lang.String extra = this.pkPyArgs != null ? this.pkPyArgs.getText().toString() : "";
            pulsekit.PyJavParams.open(app, sname, extra, pulsekit.PyJavHints.programText(sname, ssrc == null ? "" : ssrc, (byte[]) shown[1]));
            return;
        }
        java.lang.String name = app.pyName == null ? "DrumMidi" : app.pyName;
        if (this.pkMustWait(name, false)) return;
        java.lang.String extra = this.pkPyArgs != null ? this.pkPyArgs.getText().toString() : "";
        pulsekit.PyJavParams.open(app, name, extra, this.pkProgramText());
    }

    /** The program on the screen while a silent batch runs another off it ({name, bytes, runName, source, kind, ...}), or null. */
    Object[] pkShownState() {
        pulsekit.BatchQueue q = pulsekit.BatchQueue.current();
        if (q == null || !q.silent || !(q.quietWas instanceof Object[]) || q.program.equals(((Object[]) ((Object[]) q.quietWas)[0])[0])) return null;
        if (!q.program.equals(app.pyName)) return null;
        return (Object[]) ((Object[]) q.quietWas)[0];
    }

    /** A program picked while a silent batch runs: it is the one put back when the batch is over (not the one before it). */
    void pkShownChanged() {
        this.pkPaintShowRun();
        pulsekit.BatchQueue q = pulsekit.BatchQueue.current();
        if (q == null || !q.silent || !(q.quietWas instanceof Object[])) return;
        Object[] was = (Object[]) q.quietWas;
        was[0] = new Object[] {app.pyName, app.pkPyBytes, app.programMenus.runName, app.programMenus.runSource, app.programMenus.runKind, app.programMenus.runBytes, app.programMenus.editorShowsRun};
        was[1] = this.pkHintFull;
        was[2] = this.pkPyInputToken;
        was[3] = this.pkPyInputPath;
        was[4] = this.pkPyOutputPath;
    }

    /** The loaded program's text, for its parameters: the listed program, the editor, or a .class/.jar's strings. */
    String pkProgramText() {
        String listed = app.programMenus.sourceToRun();
        String src = listed != null ? listed : (app.pyEditor != null ? app.pyEditor.getText().toString() : "");
        return pulsekit.PyJavHints.programText(app.pyName, src, app.pkPyBytes);
    }

    /** Params' argument line; a new input file also becomes PyJav's input, so the output is named after it. */
    public void pkSetPyLine(java.lang.String line, java.lang.String input) {
        if (input != null && input.length() > 0) this.pkUseInputPath(input);
        if (this.pkPyArgs != null) this.pkPyArgs.setText(line);
        app.setNow("Params saved");
    }

    /** A file picked on the Params screen, copied into PyJav's input folder. */
    public void pkTakeParamFile(android.net.Uri uri) {
        try {
            pulsekit.PyJavParams.filePicked(this.pkCopyInputFile(uri));
        } catch (Exception ex) {
            app.setNow("Could not open that file");
        }
    }

    public void pkSyncTransport() {
        try {
            if (app.playBtn == null || !(app.playBtn.getParent() instanceof android.view.View)) return;
            android.view.View row = (android.view.View) app.playBtn.getParent();
            row.setVisibility("py".equals(app.view) || MainActivity.drumView(app.view) ? 8 : 0);
        } catch (Throwable ignored) {}
    }

    public String pkImportProgramMidi(byte[] data, String name) {
        try {
            if (data == null || name == null) return "Import failed: no MIDI file";
            // A --random run's track: kept for its model's file set, made when the run's last track is done.
            pulsekit.MusicCompare.Chain held = pulsekit.MusicCompare.chain();
            if (pulsekit.MusicCompare.hold(data)) return "Succeeded: kept for " + held.setFor(held.model());
            pulsekit.Engine.stageSourceMidi(data, name);
            String stem = pulsekit.Engine.stemNameFromMidi(name);
            pulsekit.Engine.MidiBars bars = pulsekit.Engine.parseMidiBars(data);
            boolean ok = bars != null && app.importLibrary.learnFromSongImport(name, bars, true);
            pulsekit.Engine.clearStagedMidi();
            String source = stem;
            if (ok) {
                pulsekit.Engine.rememberFileSetMidi(source, data, name);
                for (int i = 0; i < app.learned.size(); i++) {
                    pulsekit.Engine.Learned item = (pulsekit.Engine.Learned) app.learned.get(i);
                    if (item == null) continue;
                    java.lang.String s = pulsekit.Engine.sourceOf(item);
                    if (s == null || s.length() == 0) continue;
                    if (s.equals(source) || s.startsWith(source + " ")) pulsekit.Engine.rememberFileSetMidi(s, data, name);
                }
                pulsekit.Engine.rememberFileSetOrigin(source, "program");
                pulsekit.Engine.storeFileSetAudioDir(new java.io.File(app.getFilesDir(), "fset-audio"));
                app.fileSets.persistFsetInfo();
                app.importLibrary.rebuildImported();
                app.importLibrary.rebuildImportedFills();
                app.setNow("Succeeded: " + source);
                // A run's chain of file sets (several tracks): the status line and the chain's end say it, no toast each
                // (queued, they went on long after the run).
                if (!pulsekit.MusicCompare.quietSongs()) android.widget.Toast.makeText(app, "Succeeded: " + source, 1).show();
                return "Succeeded: " + source;
            }
            int[][] cells = pulsekit.Engine.parseMidi(data);
            if (cells == null || pulsekit.Engine.hitCount(cells) < 1) return "Failed: no drum notes in " + name;
            int bpm = pulsekit.Engine.parseMidiBpm(data, app.bpm());
            app.importLibrary.learnFromImport(name, cells, bpm);
            source = pulsekit.Engine.importSource(name);
            if (source == null || source.length() == 0) source = stem;
            boolean found = false;
            for (int i = 0; i < app.learned.size(); i++) {
                pulsekit.Engine.Learned item = (pulsekit.Engine.Learned) app.learned.get(i);
                if (item != null && source.equals(item.source)) found = true;
            }
            if (!found) return "Failed: " + name + " did not become a file set";
            pulsekit.Engine.rememberFileSetMidi(source, data, name);
            pulsekit.Engine.rememberFileSetOrigin(source, "program");
            app.fileSets.persistFsetInfo();
            app.importLibrary.rebuildImported();
            app.setNow("Succeeded: " + source);
            android.widget.Toast.makeText(app, "Succeeded: " + source, 1).show();
            return "Succeeded: " + source;
        } catch (Throwable ex) {
            String m = ex.getMessage();
            return "Failed: " + (m == null ? ex.toString() : m);
        }
    }

    public String pkVerdict(String log, int code, int midis, String status) {
        String found = null;
        if (log != null) {
            int i = 0;
            while (i < log.length()) {
                int nl = log.indexOf(10, i);
                String line = (nl < 0 ? log.substring(i) : log.substring(i, nl)).trim();
                if (line.startsWith("Succeeded:") || line.startsWith("Failed:")) found = line;
                if (nl < 0) break;
                i = nl + 1;
            }
        }
        if (found != null) return found;
        if (status != null && (status.startsWith("Succeeded:") || status.startsWith("Failed:"))) return status;
        String why = status == null ? "" : status;
        if (why.startsWith("Import failed: ")) why = why.substring(15);
        if (why.startsWith("Import succeeded: ")) return "Succeeded: " + why.substring(18);
        if (log != null) {
            int cut = log.indexOf("ERROR");
            if (cut < 0) cut = log.indexOf("Exception");
            if (cut < 0) cut = log.indexOf("Timed out");
            if (cut >= 0) {
                int end = log.indexOf(10, cut);
                why = (end < 0 ? log.substring(cut) : log.substring(cut, end)).trim();
            }
        }
        if (midis > 0 && code == 0) return "Succeeded: " + (why.length() == 0 ? "MIDI" : why);
        if (why.length() == 0) why = "no MIDI file was written";
        return "Failed: " + why;
    }

    /** The last run's live output, and when it was over: Output shows its lines with the times they came. */
    pulsekit.JavaRun.Live pkLastLive;
    long pkEndedAt;

    /** The log as Output shows it: the run's lines with their times (the log itself stays as it is, for what reads it). */
    String pkShown(String log) {
        if (this.pkEndedAt == 0) this.pkEndedAt = System.currentTimeMillis();
        return pulsekit.JavaRun.stampedLog(this.pkLastLive, log, this.pkEndedAt);
    }

    public void pkShowPyResult(pulsekit.JavaRun.Result result) {
        this.pkCodeShown(true);
        String status = "Import failed: no result";
        String log = "";
        // The run's entry (PendingOps), for a failure below after the field is cleared; left alone
        // once its storing has started (that work ends it).
        final String runPending = this.pkPending;
        boolean storingStarted = false;
        try {
        log = result == null || result.log == null || result.log.length() == 0 ? "(no output)" : result.log;
        if (this.pkPromptReport != null && this.pkPromptReport.length() > 0 && app.pyName != null && app.pyName.toLowerCase().endsWith(".prompt") && log.indexOf("Category:") != 0) log = this.pkPromptReport + "\n" + log;
        int midis = 0;
        // (One builder for the files' lines: a folder run's hundreds of answers, the log copied again for each, held the screen.)
        StringBuilder logB = new StringBuilder(log);
        if (result != null && result.files != null) {
            for (int i = 0; i < result.files.size(); i++) {
                pulsekit.JavaRun.FileOut f = (pulsekit.JavaRun.FileOut) result.files.get(i);
                logB.append("\nfile ").append(f.name).append(" (").append(f.bytes.length).append(" bytes)");
                String low = f.name.toLowerCase();
                if ((low.endsWith(".mid") || low.endsWith(".midi")) && f.bytes.length >= 4 && f.bytes[0] == 'M' && f.bytes[1] == 'T' && f.bytes[2] == 'h' && f.bytes[3] == 'd') {
                    status = this.pkImportProgramMidi(f.bytes, f.name);
                    midis = midis + 1;
                }
            }
        }
        log = logB.toString();
        boolean prompt = app.pyName != null && app.pyName.toLowerCase().endsWith(".prompt");
        if (midis == 0 && !prompt && this.pkPyOutputPath != null && this.pkPyOutputPath.length() > 0 && (result == null || result.log == null || !result.log.startsWith("Executed"))) {
            try {
                java.io.File out = new java.io.File(this.pkPyOutputPath);
                if (out.isFile()) {
                    java.io.FileInputStream in = new java.io.FileInputStream(out);
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                    in.close();
                    log = log + "\nfile " + out.getName() + " (" + bos.size() + " bytes)";
                    status = this.pkImportProgramMidi(bos.toByteArray(), out.getName());
                    midis = midis + 1;
                }
            } catch (Throwable ex) {
                String m = ex.getMessage();
                status = "Import failed: " + (m == null ? ex.toString() : m);
            }
        }
        if (midis == 0 && (prompt || (result != null && result.log != null && (result.log.startsWith("Executed") || result.log.startsWith("AI prompt") || result.log.startsWith("$ ") || result.log.startsWith("The prompt is empty") || result.log.startsWith("bash is not") || result.log.startsWith("cmd is not"))))) {
            String raw = result == null || result.log == null ? "" : result.log;
            int nl = raw.indexOf(10);
            status = nl < 0 ? raw : raw.substring(0, nl);
            if (status.length() == 0) status = result != null && result.code != 0 ? "Prompt failed" : "Prompt finished";
        } else if (midis == 0) {
            String why = "Import failed: no MIDI file was written";
            int cut = log.indexOf("No output file:");
            if (cut < 0) cut = log.indexOf("could not read");
            if (cut < 0) cut = log.indexOf("OutOfMemoryError");
            if (cut < 0) cut = log.indexOf("Error processing audio");
            if (cut >= 0) {
                int end = log.indexOf('\n', cut);
                why = "Import failed: " + (end < 0 ? log.substring(cut) : log.substring(cut, end)).trim();
            }
            status = why;
        }
        status = this.pkVerdict(log, result == null ? 1 : result.code, midis, status);
        // A render that came out as pure noise: counted as failed (a batch's Retry failed renders it again).
        if (status.startsWith("Succeeded") && result != null && pkNoisePicture(this.pkRunProgram != null ? this.pkRunProgram : app.pyName, result.files)) status = pulsekit.NoiseCheck.SAID;
        log = status + "\n" + log;
        if (this.pkPyHint != null) this.pkPyHint.setText(status);
        app.setNow(status);
        // A comparison's or random run's DrumMidi runs: one dialog when the chain is over, not a toast a run.
        if (!pulsekit.MusicCompare.chainStep(app.pyName)) android.widget.Toast.makeText(app, status, 1).show();
        this.pkSaveInventedOutput(log);
        String seen = this.pkShown(log);
        if (this.pkPyLog != null) this.pkPyLog.setText(seen);
        this.pkRunLog = seen;
        pulsekit.SogniHistory.record(log, System.currentTimeMillis());
        if (pulsekit.SogniDownloads.workflowIn(log) != null) {
            this.pkShowWorkflow(pulsekit.SogniDownloads.workflowIn(log));
            // Params' --workflow list: completed when it downloaded, failed else.
            pulsekit.SogniHistory.finished(pulsekit.SogniDownloads.workflowIn(log), log.indexOf("Succeeded") >= 0);
            // The Sogni job ids its files carry, kept with the workflow (a file's menu: Sogni job id).
            pulsekit.SogniHistory.jobs(log, pulsekit.SogniDownloads.workflowIn(log));
        }
        // The prompt library work runs in the background: storing a large result (a 10 s video)
        // re-encrypts the whole library, which on the main thread froze the app ("not responding").
        final pulsekit.JavaRun.Result kept0 = result;
        final java.util.List<String> argv = this.pkLastArgv;
        // The program that ran (another may be on the page: SogniChat opened for its Params while SogniPadd's batch ran;
        // taken as SogniChat's, the batch never heard its run end and made no more pictures).
        final String program = this.pkRunProgram != null ? this.pkRunProgram : app.pyName;
        this.pkRunProgram = null;
        final boolean genToDb = DrumMidiSettingsPage.genToDb;
        final boolean musicToDb = DrumMidiSettingsPage.musicToDb;
        final String pending = this.pkPending;
        this.pkPending = null;
        final java.io.File filesDir = app.getFilesDir();
        if (program != null && program.equals("SogniVideo.java")) {
            // Join is unticked for the next run.
            if (this.pkPyArgs != null) {
                String now = this.pkPyArgs.getText().toString();
                if (now.indexOf("--join") >= 0) this.pkPyArgs.setText(ProgramParams.drop(now, "--join"));
            }
            PyJavParams.dropJoin(app, program);
        }
        final String shown = log;
        final boolean saveRun = this.pkSaveRun && status.startsWith("Succeeded");
        this.pkSaveRun = false;
        final boolean any = PromptKeep.hasWork(kept0, argv, program, genToDb, musicToDb) || saveRun;
        // The run's prompt sheets (--saveprompt): not saved again when unchanged; else PyJav asks where they go.
        final java.util.List<PromptSave.Pending> sheets = PromptSave.sheets(kept0);
        PromptSave.load(filesDir);
        // File > Downloads: what the run saved; pending until what it stores is stored.
        if (pending != null && DOWNLOAD_OF.containsKey(pending)) pulsekit.SogniDownloads.result(DOWNLOAD_OF.get(pending).longValue(), status, log, ArtJava.SAVED);
        if (!any) this.pkDone(pending);
        if (any) {
            storingStarted = true;
            log = log + "\nPrompt library: storing\u2026";
            String storing = this.pkShown(log);
            if (this.pkPyLog != null) this.pkPyLog.setText(storing);
            this.pkRunLog = storing;
            this.pkKeeping = true;
            KEEPING.incrementAndGet();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    String stored;
                    final java.util.List<PromptSave.Pending> asking = new java.util.ArrayList<PromptSave.Pending>();
                    try {
                        stored = PromptKeep.keepAll(filesDir, kept0, argv, program, genToDb, musicToDb, sheets.isEmpty());
                        if (saveRun) {
                            String run = PromptKeep.keepRun(filesDir, kept0, argv, program);
                            stored = stored.length() == 0 ? run : run.length() == 0 ? stored : stored + "\n" + run;
                        }
                        if (!sheets.isEmpty()) {
                            PromptVault vault = PromptVault.open(filesDir);
                            // Avatar_Randomizer's Auto render, its autosends and its film videos: stored without asking (Image or Video, Random Avatar).
                            pulsekit.BatchQueue ab = pulsekit.BatchQueue.current();
                            final boolean autoBatch = ab != null && ab.takes(program) && pkAutoSheets(ab.kind);
                            for (PromptSave.Pending p : sheets) {
                                String same = PromptSave.unchanged(vault, p.sheet, kept0, argv);
                                String line;
                                if (same != null) {
                                    line = PromptSave.unchangedNote(p.sheet, same);
                                } else if (autoBatch) {
                                    line = pkWriteSheet(PromptSave.storeAuto(filesDir, p, kept0, argv), pending);
                                } else if (PromptSave.ask()) {
                                    asking.add(p);
                                    continue;
                                } else {
                                    line = pkWriteSheet(PromptSave.storeAsIs(filesDir, p, kept0, argv), pending);
                                }
                                stored = stored.length() == 0 ? line : stored + "\n" + line;
                            }
                        }
                    } catch (Throwable ex) {
                        // Never left at "storing…": what went wrong is said instead.
                        String m = ex.getMessage();
                        stored = "Prompt library: could not store (" + ex.getClass().getSimpleName() + (m == null || m.length() == 0 ? "" : ": " + m) + ")";
                    }
                    final String kept = stored;
                    app.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            pkKeeping = false;
                            KEEPING.decrementAndGet();
                            // Sheets to ask about: the run stays pending until each is saved or cancelled.
                            if (asking.isEmpty()) pkDone(pending);
                            // The "storing" line becomes what was stored; notes added since stay.
                            String now = pkRunLog == null ? shown + "\nPrompt library: storing\u2026" : pkRunLog;
                            String done = now.replace("\nPrompt library: storing\u2026", kept.length() > 0 ? "\n" + kept : "");
                            // Only when the text below Run is still this run's (another run may have started).
                            if (pkPyLog != null && pkRunLog != null && pkRunLog.equals(pkPyLog.getText().toString())) pkPyLog.setText(done);
                            pkRunLog = done;
                            if (!asking.isEmpty()) {
                                ASKING.incrementAndGet();
                                pkAskSheets(asking, 0, kept0, argv, pending);
                            }
                        }
                    });
                }
            }, "pulsekit-prompt-keep").start();
        }
        // --output_dir original: a copy beside the input picture (ImageUpscaler).
        if (status.startsWith("Succeeded")) this.pkCopyToOriginal(result, argv);
        // What the run made is offered (played, shown, opened). A problem in one of these is a note
        // under the run's log: it never turns a run that succeeded into "Failed".
        final boolean ok = status.startsWith("Succeeded");
        final pulsekit.JavaRun.Result made = result;
        final String madeLog = log;
        // --delete_from_sogni and the run stopped (or failed) before it deleted: Sogni's creation deleted once Sogni has finished it.
        if (pulsekit.SogniLeftovers.check(app.getFilesDir(), argv, madeLog) > 0) {
            this.pkAddLogLine("Delete from Sogni: the run did not get to it; Pulsekit deletes its creation on Sogni once Sogni has finished it");
            this.pkSweepSogni(30000);
        }
        // SogniMusic --zip: what the run makes is gathered for one zip (written when its last step is over).
        if (ok && pulsekit.RunZip.wanted(program, argv)) {
            pulsekit.RunZip z = pulsekit.RunZip.start(madeLog, argv);
            // --outdir: the zip goes into the run's folder under Download too.
            z.sub = ArtJava.runSub(program, argv) != null ? ArtJava.lastSub : null;
            // --zip_outdir: the zip in a folder of its own under Download (or the folder picked).
            String zipArg = pulsekit.ProgramFolder.zipOutdirArg(program, argv);
            if (zipArg != null) z.sub = ArtJava.subOf(zipArg);
            this.pkZipAdd(z, program, "", made, madeLog);
        }
        // Midi2Wav's test goes on (DrumMidi, CompareHits) instead of offering the WAV.
        final boolean testing = this.pkTestStep(program, argv, status, made, madeLog);
        // One track kept as no WAV (--no_wav): its zip now.
        if (ok && pulsekit.RunZip.wanted(program, argv) && !pulsekit.MusicCompare.wanted(program, argv) && !pulsekit.Midi2WavTest.musicToWav(program, argv)) this.pkZipFinish();
        // A comparison's DrumMidi run ended: the next track's (one that failed is said and passed over), or the
        // chain stops when it was stopped (Stop).
        if (pulsekit.MusicCompare.chainStep(program)) {
            pulsekit.MusicCompare.Chain chain = pulsekit.MusicCompare.chain();
            if (pulsekit.RunZip.current() != null) this.pkZipAdd(pulsekit.RunZip.current(), program, chain == null ? "" : chain.logName(), made, madeLog);
            boolean stopped = made != null && made.code == 130;
            if (ok) this.pkChainNext();
            else if (!stopped) {
                this.pkAddLogLine("No file set for " + (chain == null ? "this track" : chain.model()) + ": " + status);
                this.pkChainNext();
            } else {
                pulsekit.MusicCompare.stopChain();
                this.pkImportHeld(chain);
                this.pkAddLogLine("File sets stopped: DrumMidi_CRT did not succeed");
                this.pkZipFinish();
            }
        }
        // DrumMidi on a folder: its MIDIs into file sets (a SogniMusic run's tracks a set a model and session).
        if (ok && pulsekit.ProgramFolder.isDrumMidi(program) && argv != null && argv.contains("--dir") && MidiFolder.lastDrumDir != null) this.pkImportFolderSets(MidiFolder.lastDrumDir);
        // SogniMusic --compare_models: its tracks measured and ranked, under the run's log.
        if (ok && pulsekit.MusicCompare.wanted(program, argv)) this.pkCompareModels(argv, made, madeLog);
        // A run of a batch (BatchRun): what it made is saved, not shown; the next run follows.
        final pulsekit.BatchQueue batch = pulsekit.BatchQueue.current();
        final boolean inBatch = batch != null && batch.takes(program) && !batch.joining;
        this.pkOffer("the sound", ok && !testing && !inBatch, () -> AudioOffer.offer(app, pulsekit.PyJavHints.madeAudio(madeLog), made));
        // VideoFrames --upscale: the first frame goes on to ImageUpscaler (its Params open) instead of being shown.
        final boolean upscaling = ok && "VideoFrames.java".equals(program) && argv != null && argv.contains("--upscale") && this.pkFrameToUpscaler(made);
        // Crop & Add to Avatars, Resize first: ImageUpscaler's picture on to Avatars (its Picture ready not shown: it ran silently).
        final boolean toAvatars = ok && CollectionsScreen.afterUpscale != null && "ImageUpscaler.java".equals(program);
        if (ok) CollectionsScreen.upscaled(app, program, made);
        // Pictures it made (SogniChat's tool results) are shown.
        final String replaces = inBatch && batch.silent ? batch.replaces : null, replacesName = inBatch && batch.silent ? batch.replacesName : null;
        // (A batch going: its own pictures only when it is a silent one asked for; another run's none, while the batch goes.)
        final boolean offerReady = batch == null || inBatch && batch.silent && !batch.noShow;
        this.pkOffer("the pictures", ok && !upscaling && offerReady && !toAvatars, () -> {
            PictureOffer.offer(app, made);
            // Edit: the picture edited replaced by the new one, if wanted.
            if (replaces != null) PictureOffer.askReplace(app, replacesName, replaces, made);
        });
        // A video it made (SogniVideo's clip, a SogniChat tool result) is played, with its controls.
        this.pkOffer("the video", ok && offerReady, () -> VideoOffer.offer(app, made));
        // SogniChat --input_dir / --output_dir: each answer cut at Document ready's delimiter (the one used last)
        // and saved, into the output folder when one is given (ChatFolder); a folder's run shows no Document ready.
        // (Silent auto mode too: no Document ready, the answer saved, sent and rendered by itself.)
        // A folder run cut short (timed out, a failure) after some of its files: the answers it made saved as they would have been.
        final boolean partialFolder = !ok && pulsekit.ChatFolder.folderRun(program, argv) && made != null && !pulsekit.ChatFolder.answers(made.files).isEmpty();
        if (partialFolder) this.pkAddLogLine(pulsekit.SogniSections.app(program) + " ended before the folder was done: the " + pulsekit.ChatFolder.answers(made.files).size() + " answers it made are saved");
        final boolean okChat = ok || partialFolder;
        // (Its Program runs entry, written as it ended: marked once its answers are saved, so it offers no Recover answers.)
        final java.io.File partialLog = partialFolder ? pulsekit.Logs.lastRun : null;
        final boolean chatFolder = okChat && pulsekit.ChatFolder.autoSaved(program, argv);
        // The folder's files answered kept (Skip already processed leaves them out next time), also after a run some failed in.
        // (Answers saved here: marked once they are saved, Pulsekit stopping before that leaving them unprocessed.)
        final boolean markLater = okChat && pulsekit.ChatFolder.autoSaved(program, argv);
        if (pulsekit.ChatFolder.folderRun(program, argv) && !markLater) pulsekit.ChatFolder.markDone(pulsekit.ChatFolder.key(argv), pulsekit.ChatFolder.answered(madeLog));
        // (One answer with Document ready: saved when it closes, as shown there, %g the group Send to group used.)
        final boolean readyShown = ok && !inBatch && !chatFolder && pulsekit.TextReady.wanted(program) && pulsekit.TextReady.textOf(made == null ? null : made.files) != null;
        // (Saved, sent as sections and then rendered off the screen's thread: a folder's answers took long enough
        // there that Android said not responding and closed the app before any was rendered.)
        final boolean saveHere = okChat && !readyShown && (chatFolder || PictureCopies.wants(program) && pulsekit.ChatFolder.arg(argv, "--output_dir") != null);
        final String autoTarget = chatFolder && !inBatch ? pulsekit.AutoRender.target(argv) : null;
        if (saveHere) {
            final java.util.List<String[]> rendered = new java.util.ArrayList<String[]>();
            app.setNow("Saving the answers\u2026");
            // Said in the log too: the run is over but the answers are still being saved (and sent) before Auto render.
            this.pkAddLogLine("Saving the answers" + (autoTarget != null ? " (into the database and folders); Auto render starts after" : "") + "\u2026");
            // The run's notification says so too (Pulsekit kept going while they are saved).
            RunKeeper.start(app, pulsekit.SogniSections.app(program) + ": saving the answers");
            TextOffer.stage = "preparing the answers";
            // The folder run's batch log entry (its lines after the runs say what happened after the run).
            final pulsekit.BatchLog.Entry runEntry = pulsekit.ChatFolder.lastLog;
            final java.util.function.Consumer<String> said = line -> {
                app.runOnUiThread(() -> {
                    this.pkAddLogLine(line);
                    // At the top too (the end of a folder run's log is far down): what was done, not each word list group's line
                    // (All word lists: hundreds, the whole output made again for each ran Pulsekit out of memory).
                    if (!line.startsWith("Skipped ") && !line.startsWith("Word list ")) this.pkNoteTop(line, null);
                });
                if (runEntry != null) runEntry.addAfter(line);
            };
            Thread saving = new Thread(() -> {
                try {
                    // The answers Auto render renders, processed here (not on the screen's thread: a big folder's took seconds).
                    if (autoTarget != null) {
                        TextOffer.stage = "processing the answers for Auto render";
                        String[] set = pulsekit.TextReady.setting(app.getFilesDir(), program);
                        for (pulsekit.JavaRun.FileOut f : pulsekit.ChatFolder.answers(made == null ? null : made.files)) {
                            String r = pulsekit.TextReady.result(pulsekit.TextReady.text(f.bytes), set);
                            // (Empty once processed: not rendered.)
                            if (!r.trim().isEmpty()) rendered.add(new String[] {f.name, r});
                        }
                    }
                    // Kept first: Pulsekit stopping before they are saved, they are saved again from SogniChat's Params.
                    boolean folderDone = markLater && pulsekit.ChatFolder.folderRun(program, argv);
                    pulsekit.PendingAnswers.keep(app.getFilesDir(), program, argv, PyJavParams.load(app, program), pulsekit.ChatFolder.answers(made == null ? null : made.files),
                        folderDone ? pulsekit.ChatFolder.key(argv) : null, folderDone ? pulsekit.ChatFolder.answered(madeLog) : null);
                    TextOffer.saveAnswers(app, program, argv, made, said);
                    pulsekit.PendingAnswers.clear(app.getFilesDir());
                    if (partialLog != null) pulsekit.ChatRecover.markSaved(partialLog, pulsekit.ChatFolder.answers(made.files).size());
                    if (markLater && pulsekit.ChatFolder.folderRun(program, argv)) pulsekit.ChatFolder.markDone(pulsekit.ChatFolder.key(argv), pulsekit.ChatFolder.answered(madeLog));
                } catch (Throwable ex) {
                    said.accept("Could not save the answers: " + ex.getClass().getSimpleName() + (ex.getMessage() == null ? "" : ": " + ex.getMessage())
                        + " (kept: " + pulsekit.PendingAnswers.RESUME + " in " + pulsekit.SogniSections.app(program) + "'s Params)");
                } finally {
                    TextOffer.stage = null;
                    app.runOnUiThread(this::pkSaveOutput);
                    try {
                        RunKeeper.stop(app);
                    } catch (Throwable ignored) {
                        // the notification goes with the app
                    }
                    // Auto render, an input folder (or Silent auto mode): each answer rendered by the Send to program (no Document ready).
                    if (autoTarget != null) {
                        said.accept("Answers saved: Auto render of " + rendered.size() + " answer" + (rendered.size() == 1 ? "" : "s") + " with " + pulsekit.SogniSections.app(autoTarget) + " starts");
                        app.runOnUiThread(() -> {
                            try {
                                this.pkStartAutoRender(autoTarget, rendered);
                            } catch (Throwable ex) {
                                said.accept("Auto render could not start: " + ex.getClass().getSimpleName() + (ex.getMessage() == null ? "" : ": " + ex.getMessage()));
                            }
                            if (autoRenderSaid != null && runEntry != null) runEntry.addAfter(autoRenderSaid);
                            if (autoRenderSaid != null) this.pkNoteTop(autoRenderSaid, null);
                        });
                    }
                }
            }, "pulsekit-answers");
            saving.start();
            pkAnswersThread = saving;
            // While they are saved: a status that changes each second (the screen and the run's notification stay busy, not left looking stuck).
            final long savingFrom = System.currentTimeMillis();
            app.handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (pkAnswersThread != saving) return;
                    if (!saving.isAlive()) {
                        // Saved: the Please wait line goes from the top (what was said there stays).
                        pkNoteTop(null, null);
                        return;
                    }
                    long s = (System.currentTimeMillis() - savingFrom) / 1000;
                    String stage = TextOffer.stage;
                    String wait = "Please wait: " + (stage == null ? "preparing the database" : stage) + "\u2026 " + s + " s";
                    app.setNow(wait);
                    // On the run's own status line too (the one under the program's buttons), and in the log each 15 s.
                    pkNoteTop(null, wait);
                    if (s > 0 && s % 15 == 0) pkAddLogLine("Still saving the answers: " + (stage == null ? "preparing the database" : stage) + " (" + s + " s)");
                    if (s > 0 && s % 60 == 0) pkSaveOutput();
                    app.handler.postDelayed(this, 1000);
                }
            }, 1000);
        }
        // SogniChat's reply (the text it wrote) in Document ready, cut at its delimiter, with Copy and Send as prompt.
        // (With Output name the raw chat was not written: the processed one is saved on closing, in Download when no Output folder.)
        final boolean rawKept = pulsekit.ChatFolder.rawKept(program, "SogniChat.java".equals(program) ? PyJavParams.programTextOf(app, program) : null, argv);
        this.pkOffer("the text", readyShown, () -> TextOffer.offer(app, program, made, pulsekit.ChatFolder.answerDir(argv, rawKept), pulsekit.TextReady.preset(argv), pulsekit.AutoRender.target(argv)));
        // (Auto render with the answers saved: above, after the saving thread. A folder run with nothing to save renders too.)
        if (!saveHere && autoTarget != null) {
            String[] set = pulsekit.TextReady.setting(app.getFilesDir(), program);
            java.util.List<String[]> answers = new java.util.ArrayList<String[]>();
            for (pulsekit.JavaRun.FileOut f : pulsekit.ChatFolder.answers(made == null ? null : made.files)) {
                String r = pulsekit.TextReady.result(pulsekit.TextReady.text(f.bytes), set);
                if (!r.trim().isEmpty()) answers.add(new String[] {f.name, r});
            }
            this.pkStartAutoRender(autoTarget, answers);
        }
        // MidiDrumGen's groove is played with the kit's sounds, with Play / Stop.
        // With --towav or --test it goes on to Midi2Wav (and its test) instead.
        final boolean toWav = ok && pulsekit.Midi2WavTest.fromGen(program, argv) && this.pkGenToWav(made, argv);
        // (Not after a batch, --count: its grooves go to the batch folder.)
        this.pkOffer("the groove", ok && !toWav && "MidiDrumGen.java".equals(app.pyName) && !(argv != null && argv.contains("--count")), () -> MidiOffer.offer(app, made));
        // WAV ready's Convert hits into MIDI: MIDI ready on what DrumMidi_CRT made.
        this.pkOffer("the MIDI", ok && "DrumMidi_CRT.jar".equals(program) && MidiOffer.hitsAsked, () -> MidiOffer.offerHits(app, made, this.pkPyOutputPath));
        MidiOffer.hitsAsked = false;
        // MediaBrowser: its folder in the Media browser.
        this.pkOffer("the Media browser", ok && "MediaBrowser.java".equals(app.pyName), () -> {
            String browse = MediaDir.opened(madeLog);
            if (browse != null) MediaBrowser.open(app, browse);
        });
        // PlayList: the playlist it wrote (or merged) kept with the playlists, and opened in the Playlist window.
        this.pkOffer("the playlist", ok && "PlayList.java".equals(app.pyName), () -> PlaylistScreen.afterRun(app, made));
        // Collections: the Collections viewer (on the collection it names).
        this.pkOffer("the collections", ok && "Collections.java".equals(app.pyName), () -> CollectionsScreen.show(app, MediaCollections.opened(madeLog)));
        // Sogni writes them: SogniChat's answers become Avatar_Randomizer's avatars (its files, Avatar db and Auto render as its Params say).
        final Object[] sogniWrote = "SogniChat.java".equals(program) ? this.pkSogniWrites : null;
        if ("SogniChat.java".equals(program)) this.pkSogniWrites = null;
        // (Answers of no use asked once more first: their requests in a SogniChat run of their own, the rest kept for after it.)
        if (sogniWrote != null && sogniWrote.length > 2 && okChat && made != null && !this.pkSogniAskAgain(sogniWrote, made, program)) {
            @SuppressWarnings("unchecked")
            final java.util.List<String> raArgv = (java.util.List<String>) sogniWrote[2];
            @SuppressWarnings("unchecked")
            java.util.Map<String, String[]> afters = sogniWrote.length > 3 ? (java.util.Map<String, String[]>) sogniWrote[3] : null;
            java.util.List<pulsekit.JavaRun.FileOut> chatAnswers = pulsekit.ChatFolder.answers(made.files);
            // (Asked again: the first run's good answers with these.)
            if (sogniWrote.length > 5 && sogniWrote[5] instanceof java.util.List) {
                @SuppressWarnings("unchecked")
                java.util.List<pulsekit.JavaRun.FileOut> kept = (java.util.List<pulsekit.JavaRun.FileOut>) sogniWrote[5];
                java.util.List<pulsekit.JavaRun.FileOut> all = new java.util.ArrayList<pulsekit.JavaRun.FileOut>(kept);
                all.addAll(chatAnswers);
                chatAnswers = all;
            }
            // Requests the run's own files hold no answer to: looked for in the requests' folder and the answers' folder.
            java.util.List<String> missing = pulsekit.SogniWrites.missing(chatAnswers, afters);
            int foundOnDisk = 0;
            if (!missing.isEmpty()) {
                String outDir = pulsekit.ChatFolder.arg(argv, "--output_dir");
                java.util.List<pulsekit.JavaRun.FileOut> found = pulsekit.SogniWrites.findAnswers(missing, sogniWrote[0] instanceof java.io.File ? (java.io.File) sogniWrote[0] : null,
                    outDir != null && !outDir.startsWith("content:") ? new java.io.File(outDir) : null);
                foundOnDisk = found.size();
                if (!found.isEmpty()) {
                    chatAnswers = new java.util.ArrayList<pulsekit.JavaRun.FileOut>(chatAnswers);
                    chatAnswers.addAll(found);
                    missing = pulsekit.SogniWrites.missing(chatAnswers, afters);
                    this.pkAddLogLine("Sogni writes them: " + found.size() + " answer" + (found.size() == 1 ? "" : "s") + " not in the run's own files found in their folder and used");
                }
            }
            // (How many times SogniChat asked each request: said with an answer left out.)
            pulsekit.SogniWrites.triesFrom(made.log);
            java.util.List<String[]> randoms = pulsekit.SogniWrites.avatars(chatAnswers, pulsekit.TextReady.setting(app.getFilesDir(), program), afters);
            // Answers that became no avatar: which, and why (in Output and File > Logs > Errors).
            // Blend with other: the avatars without a blended character, and why.
            String blendNotes = pulsekit.SogniWrites.blendNotesSaid();
            if (blendNotes != null) {
                this.pkAddLogLine(blendNotes);
                pulsekit.Logs.write(pulsekit.Logs.ERRORS, "Blend with other: avatars without a character", blendNotes);
            }
            String leftOut = pulsekit.SogniWrites.leftOutSaid(chatAnswers.size());
            if (leftOut != null) {
                this.pkAddLogLine(leftOut);
                pulsekit.Logs.write(pulsekit.Logs.ERRORS, "Sogni writes them: answers left out", leftOut);
            }
            int asked = sogniWrote.length > 6 && sogniWrote[6] instanceof Integer ? ((Integer) sogniWrote[6]).intValue() : sogniWrote[1] instanceof Integer ? ((Integer) sogniWrote[1]).intValue() : 0;
            if (asked > chatAnswers.size() || !missing.isEmpty()) {
                // (Which requests got no answer: written here too, the SogniChat log may be missing.)
                String fewer = "Sogni writes them: " + chatAnswers.size() + " answers for " + asked + " requests"
                    + (foundOnDisk > 0 ? " (" + foundOnDisk + " of them found in the folder, not in the run's own files)" : "")
                    + (missing.isEmpty() ? " (SogniChat's run made fewer: its Output says which failed)"
                        : "; no answer found to: " + String.join(", ", missing) + " (not in the run's files nor its folders: SogniChat's Output says why, or the run went on after Pulsekit was closed)");
                this.pkAddLogLine(fewer);
                pulsekit.Logs.write(pulsekit.Logs.ERRORS, "Sogni writes them: fewer answers", fewer);
            }
            // Film script: Sogni's scripts kept in the Film script table (a group by role), off the screen's thread (the database saved).
            if (raArgv.contains("--film_script")) {
                final java.util.List<pulsekit.JavaRun.FileOut> filmAnswers = pulsekit.ChatFolder.answers(made.files);
                final java.util.Map<String, String[]> filmAfters = afters;
                Thread ft = new Thread(() -> {
                    int kept = pulsekit.SogniWrites.keepFilmScripts(filmAnswers, filmAfters, pulsekit.ChatFolder.arg(raArgv, "--film_config"));
                    app.runOnUiThread(() -> this.pkAddLogLine(pulsekit.SogniWrites.filmSaid(kept)));
                }, "pulsekit-film-scripts");
                ft.setDaemon(true);
                ft.start();
                pkFilmThread = ft;
            }
            // Into groups by trait: each avatar into a group of each trait picked for it (off the screen's thread).
            // (Blend with other: its avatars into the Blended group too.)
            if (pulsekit.SogniWrites.groupsWanted(raArgv)) {
                final java.util.List<String[]> grouped = new java.util.ArrayList<String[]>(randoms);
                final String toProg = pulsekit.ChatFolder.arg(raArgv, "--to_program");
                Thread tg = new Thread(() -> {
                    int n = pulsekit.SogniWrites.traitGroups(grouped, toProg);
                    app.runOnUiThread(() -> this.pkAddLogLine(pulsekit.SogniWrites.groupsSaid(n, raArgv)));
                }, "pulsekit-trait-groups");
                tg.setDaemon(true);
                tg.start();
            }
            String outdir = pulsekit.ChatFolder.arg(raArgv, "--outdir");
            for (String[] r : randoms) ArtJava.publish(app, r[0], r[1].getBytes(java.nio.charset.StandardCharsets.UTF_8), outdir == null || outdir.trim().isEmpty() ? null : ArtJava.subOf(outdir));
            // Blend with other: each blended character's own text file beside its avatar (opened and rendered from the batch log).
            for (String[] r : randoms) {
                // (Auto render separate character: every avatar's character in a file of its own too.)
                String ch = pulsekit.SogniWrites.characterFor(r[0], raArgv);
                if (ch == null) continue;
                String cat = ArtJava.publish(app, pulsekit.SogniWrites.characterName(r[0]), pulsekit.SogniWrites.characterFile(ch).getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    outdir == null || outdir.trim().isEmpty() ? null : ArtJava.subOf(outdir));
                if (cat != null) pulsekit.SogniWrites.BLENDED_FILE.put(r[0], ArtJava.SAVED.get(cat) != null ? ArtJava.SAVED.get(cat) : cat);
            }
            this.pkAddLogLine(pulsekit.SogniWrites.madeSaid(randoms.size()));
            // (Rendered once SogniChat's answers are saved: both going, the save's timer and the render's wrote the status line and
            // Output in turn, the two programs flashing.)
            final java.util.List<String[]> toRender = pulsekit.SogniWrites.withCharacters(randoms, raArgv);
            final String st = status;
            app.handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    Thread saving = pkAnswersThread;
                    if (saving != null && saving.isAlive()) {
                        app.handler.postDelayed(this, 1000);
                        return;
                    }
                    pkAfterRandomizer(toRender, raArgv, true, st, null);
                }
            }, 300);
        }
        // Avatar_Randomizer's Sogni writes them: its requests asked by SogniChat in one run (its Params), the answers sorted as its are.
        if ("Avatar_Randomizer.java".equals(program) && ok && argv != null && argv.contains(pulsekit.SogniWrites.TOKEN) && batch == null) {
            java.util.List<pulsekit.JavaRun.FileOut> requests = pulsekit.SogniWrites.requests(made == null ? null : made.files);
            if (!requests.isEmpty()) {
                java.io.File dir = pulsekit.SogniWrites.folder(new java.io.File(app.getFilesDir(), "sogni"));
                int n = pulsekit.SogniWrites.write(requests, dir, pulsekit.SogniWrites.avoidLine(pulsekit.TextReady.setting(app.getFilesDir(), "SogniChat.java")));
                sogniWritesSaid = pulsekit.SogniWrites.said(n);
                this.pkAddLogLine(sogniWritesSaid);
                this.pkSogniWrites = new Object[] {dir, Integer.valueOf(n), new java.util.ArrayList<String>(argv), pulsekit.SogniWrites.afters(made.files)};
                app.handler.post(() -> {
                    app.programMenus.selectProgram("Java", "SogniChat.java");
                    this.pkRunPyJav();
                });
            }
        }
        // Avatar_Randomizer: the avatars it made (its files, else those it put in a group); --auto_render renders them.
        if ("Avatar_Randomizer.java".equals(program)) {
            java.util.List<String[]> randoms = pulsekit.AvatarGroups.takeMade();
            // Sogni writes them: its avatars come from SogniChat's answers (rendered then), none made by this run itself.
            if (argv != null && argv.contains(pulsekit.SogniWrites.TOKEN)) randoms = new java.util.ArrayList<String[]>();
            if (made != null && made.files != null) {
                java.util.List<String[]> files = new java.util.ArrayList<String[]>();
                for (pulsekit.JavaRun.FileOut f : made.files) if (f != null && f.name != null && f.name.startsWith("Random_Avatar") && f.name.endsWith(".txt")) files.add(new String[] {f.name, new String(f.bytes, java.nio.charset.StandardCharsets.UTF_8)});
                if (!files.isEmpty()) randoms = files;
            }
            this.pkAfterRandomizer(randoms, argv, ok, status, batch);
        }
        // BatchRun's plan starts the batch; each run of it (and JoinVideo at the end) leads to the next step.
        if (batch != null && batch.takes(program)) {
            pkLastStopped = status.startsWith("Stopped");
            // Its Batch group: the run's files put in it.
            if (ok && !batch.joining && batch.group != null && batch.group.length() > 0 && made != null && made.files != null) {
                java.util.List<Object[]> fs = new java.util.ArrayList<Object[]>();
                for (pulsekit.JavaRun.FileOut f : made.files) if (f != null && f.bytes != null) fs.add(new Object[] {f.name, Long.valueOf(f.bytes.length)});
                int put = pulsekit.BatchGroup.add(app.getFilesDir(), batch.group, fs);
                if (put > 0) this.pkAddLogLine(pulsekit.BatchGroup.said(batch.group, put));
            }
            // Chain (SogniPadd): what the run made kept for the chain, which starts when the batch is over.
            if (ok && !batch.joining && !batch.chained && pulsekit.Chain.target(program, PyJavParams.load(app, program)) != null) batch.chainItems.addAll(this.pkChainItems(made, argv));
            java.util.List<String> copies = this.pkBatchCopies(made);
            // The Avatar editor's Render: its picture's thumbnail into the profile.
            if (ok && batch.silent && "render".equals(batch.kind)) AvatarEditorScreen.rendered(app, copies);
            // Where each file was saved (Download/..., a picked folder): the batch log's previews open them there.
            if (made != null && made.files != null) for (pulsekit.JavaRun.FileOut f : made.files) {
                if (f == null || f.name == null) continue;
                // A sound it made (SogniMusic's MP3): named in the batch log, its name opening the player.
                if (MediaDir.kind(f.name) == MediaDir.SOUND) batch.sounds.add(f.name);
                for (String k : ArtJava.SAVED.keySet()) if (k.endsWith("/" + f.name)) {
                    batch.savedAs.put(f.name, k);
                    String uri = ArtJava.SAVED.get(k);
                    if (uri != null) batch.savedAt.put(f.name, uri);
                }
            }
            // Auto render of SogniChat's answers: the saved answer renamed with the pictures made from it.
            if (ok && !batch.joining && batch.next >= 1 && batch.next <= batch.labels.size()) TextOffer.renameWithPictures(app, batch.labels.get(batch.next - 1), copies, this::pkAddLogLine, batch);
            // Autosend: a picture that came back (nearly) as it was sent is said (a failure Sogni did not report).
            String sent = batch.sentNow();
            if (ok && sent != null) for (String c : copies) if (pkSamePicture(sent, c)) this.pkAddLogLine(pulsekit.AutoRender.AUTOSEND + ": " + new java.io.File(c).getName() + " came back unaltered (as " + new java.io.File(sent).getName() + " was sent)");
            // SogniChat_Chain: the run's answer (its chat file's, cleaned with Auto-exclude) kept for the next step.
            if (ok && batch.chatPics != null && made != null && made.files != null && batch.next >= 1)
                for (pulsekit.JavaRun.FileOut f : made.files) if (f != null && f.name != null && f.name.toLowerCase().endsWith(".txt")) {
                    String a = pulsekit.Chains.answerOf(f.bytes, batch.chatRaw);
                    if (!a.isEmpty()) {
                        batch.chatAnswers.put(batch.next - 1, a);
                        break;
                    }
                }
            batch.done(status, copies);
            // No connection to Sogni (the phone offline, its name not found): the batch pauses, kept from this run on.
            if (!ok && !batch.joining && pulsekit.BatchSave.offline(status + "\n" + (madeLog == null ? "" : madeLog))) {
                pulsekit.BatchSave.save(app.getFilesDir(), batch, Math.max(0, batch.next - 1));
                batch.kept = true;
                batch.stopping = true;
                batch.ended("paused: no connection to Sogni (kept: Pulsekit offers to go on when it starts next)");
                this.pkAddLogLine("Batch paused: no connection to Sogni. Kept: " + (batch.runs.size() - Math.max(0, batch.next - 1)) + " runs left; Pulsekit offers to go on when it starts next (or Run again now)");
                this.pkBatchOver(batch);
                return;
            }
            this.pkBatchNext(batch);
        } else if (pulsekit.BatchQueue.start(program, argv, status, madeLog) != null) {
            this.pkBatchNext(pulsekit.BatchQueue.current());
        } else if (ok && batch == null && pulsekit.Chain.target(program, PyJavParams.load(app, program)) != null) {
            // Chain after a single run: its pictures (or prompt) go on.
            this.pkStartChain(program, this.pkChainItems(made, argv));
        }
        } catch (Throwable ex) {
            String m = ex.getMessage();
            status = "Failed: " + (m == null || m.trim().length() == 0 ? ex.toString() : m);
            // File > Downloads says so too (it was left In progress before).
            Long download = this.pkPending == null ? null : DOWNLOAD_OF.get(this.pkPending);
            if (download != null) pulsekit.SogniDownloads.result(download.longValue(), status, log, ArtJava.SAVED);
            this.pkDone(this.pkPending);
            if (!storingStarted) this.pkDone(runPending);
            this.pkPending = null;
            if (this.pkPyHint != null) this.pkPyHint.setText(status);
            app.setNow(status);
            android.widget.Toast.makeText(app, status, 1).show();
            if (this.pkPyLog != null) this.pkPyLog.setText(status);
            this.pkRunLog = status;
        }
    }

    /** The next run's arguments as they are (a step of Midi2Wav's test), or null. */
    java.util.List<String> pkForcedArgs;
    /** The test's report shown last, for the tests. */
    static android.app.AlertDialog pkTestReport;

    /**
     * Midi2Wav's test (--test), one step a run: after Midi2Wav, DrumMidi_CRT on its WAV; after
     * DrumMidi, CompareHits on the WAV, DrumMidi's MIDI and the song; then CompareHits --truth on
     * DrumMidi's MIDI against the MIDI played; then the report. True when the test took this run.
     */
    boolean pkTestStep(String program, java.util.List<String> argv, String status, pulsekit.JavaRun.Result result, String log) {
        pulsekit.Midi2WavTest t = pulsekit.Midi2WavTest.current();
        // SogniMusic: the track is also kept as a WAV (unless --no_wav); with --test, the test follows.
        if (pulsekit.Midi2WavTest.musicToWav(program, argv) && status != null && status.startsWith("Succeeded")) {
            String mp3Name = pulsekit.PyJavHints.madeAudio(log);
            byte[] mp3 = null;
            if (mp3Name != null && mp3Name.toLowerCase().endsWith(".mp3") && result != null && result.files != null) {
                for (int i = 0; i < result.files.size(); i++) {
                    pulsekit.JavaRun.FileOut f = (pulsekit.JavaRun.FileOut) result.files.get(i);
                    if (mp3Name.equals(f.name)) mp3 = f.bytes;
                }
            }
            String path = mp3 == null ? null : AudioOffer.useAsInput(app, mp3Name, mp3);
            if (path == null) {
                if (!pulsekit.MusicCompare.wanted(program, argv)) this.pkZipFinish();
                return false;
            }
            // --test, or --batchdir (DrumMidi's MIDI of the track into the shared batch folder): DrumMidi follows.
            final boolean test = pulsekit.Midi2WavTest.musicSteps(program, argv, false);
            final java.util.List<String> musicArgv = argv;
            if (argv.contains(pulsekit.Midi2WavTest.VST)) this.pkAddLogLine(VST_HERE);
            this.pkAddLogLine("Making a WAV of " + mp3Name + "…");
            AudioOffer.toWav(app, new java.io.File(path), (wav, why) -> {
                if (wav == null) {
                    this.pkAddLogLine("Could not make a WAV of " + mp3Name + (why == null ? "" : ": " + why));
                    this.pkZipFinish();
                    return;
                }
                try {
                    // Beside the track (SogniMusic --outdir: in its folder).
                    String at = ArtJava.publish(app, wav.getName(), java.nio.file.Files.readAllBytes(wav.toPath()), ArtJava.runSub(program, musicArgv) != null ? ArtJava.lastSub : null);
                    this.pkAddLogLine(at == null ? "Could not save " + wav.getName() : "saved " + at);
                } catch (Exception ex) {
                    this.pkAddLogLine("Could not save " + wav.getName());
                }
                // --zip: the WAV joins the track; the zip is written now (a --test's own files are not in it).
                if (pulsekit.RunZip.current() != null) pulsekit.RunZip.current().add(wav.getName(), wav);
                this.pkZipFinish();
                if (test) this.pkStartMusicTest(musicArgv, wav);
            });
            // The track is offered as usual unless the test takes the run.
            return pulsekit.Midi2WavTest.musicWanted(program, argv);
        }
        // Midi2Wav --dir --test: DrumMidi_CRT --dir on the folder's WAVs, then CompareHits --batch.
        if (pulsekit.Midi2WavTest.batchWanted(program, argv)) {
            t = pulsekit.Midi2WavTest.startBatch(status, argv);
            if (t == null) return false;
            final java.util.List<String> drumArgs = t.batchDrumArgs();
            this.pkAddLogLine("Test: DrumMidi_CRT on every WAV in " + new java.io.File(t.batch).getName() + ", then CompareHits --batch");
            app.handler.post(() -> {
                this.pkPyInputPath = null;
                app.programMenus.selectProgram("Java", "DrumMidi_CRT.jar");
                this.pkForcedArgs = drumArgs;
                this.pkRunPyJav();
            });
            return true;
        }
        if (pulsekit.Midi2WavTest.wanted(program, argv)) {
            String wavName = pulsekit.PyJavHints.madeAudio(log);
            byte[] wav = null;
            if (wavName != null && result != null && result.files != null) {
                for (int i = 0; i < result.files.size(); i++) {
                    pulsekit.JavaRun.FileOut f = (pulsekit.JavaRun.FileOut) result.files.get(i);
                    if (wavName.equals(f.name)) wav = f.bytes;
                }
            }
            String path = wav == null ? null : AudioOffer.useAsInput(app, wavName, wav);
            t = pulsekit.Midi2WavTest.start(status, argv, path == null ? null : new java.io.File(path));
            if (t == null) return false;
            this.pkAddLogLine("Test: DrumMidi_CRT on " + wavName + ", then CompareHits");
            app.handler.post(() -> AudioOffer.makeDrumMidi(app, true));
            return true;
        }
        if (t == null) return false;
        final pulsekit.Midi2WavTest test = t;
        try {
            if (t.stage == pulsekit.Midi2WavTest.BATCH_DRUMS && "DrumMidi_CRT.jar".equals(program)) {
                if (!t.batchDrumsDone(status)) {
                    this.pkAddLogLine("Test stopped: DrumMidi_CRT made no MIDI (" + (status == null ? "no result" : status) + ")");
                    return true;
                }
                this.pkAddLogLine("Test: CompareHits --batch " + new java.io.File(t.batch).getName());
                app.handler.post(() -> this.pkRunTestCompare(test.batchCompareArgs()));
                return true;
            }
            if (t.stage == pulsekit.Midi2WavTest.BATCH_COMPARE && "CompareHits.java".equals(program)) {
                t.batchCompareDone(log);
                app.handler.post(() -> this.pkShowTestReport(test));
                return true;
            }
            if (t.stage == pulsekit.Midi2WavTest.DRUM_MIDI && "DrumMidi_CRT.jar".equals(program)) {
                byte[] drums = null;
                String drumsName = null;
                if (result != null && result.files != null) {
                    for (int i = 0; i < result.files.size() && drums == null; i++) {
                        pulsekit.JavaRun.FileOut f = (pulsekit.JavaRun.FileOut) result.files.get(i);
                        String low = f.name.toLowerCase();
                        if ((low.endsWith(".mid") || low.endsWith(".midi")) && f.bytes.length >= 4 && f.bytes[0] == 'M' && f.bytes[1] == 'T') {
                            drums = f.bytes;
                            drumsName = f.name;
                        }
                    }
                }
                if (drums == null && this.pkPyOutputPath != null && new java.io.File(this.pkPyOutputPath).isFile()) {
                    drums = java.nio.file.Files.readAllBytes(new java.io.File(this.pkPyOutputPath).toPath());
                    drumsName = new java.io.File(this.pkPyOutputPath).getName();
                }
                if (!t.drumMidiDone(drums, drumsName, app.learned, app.importedSongs)) {
                    this.pkAddLogLine("Test stopped: DrumMidi_CRT made no MIDI");
                    return true;
                }
                if (t.batchNote.length() > 0) this.pkAddLogLine(t.batchNote);
                // --batchdir without --test: putting the MIDI in the batch folder was all.
                if (!t.testing) return true;
                this.pkAddLogLine("Test: CompareHits on " + new java.io.File(t.wav).getName() + ", " + new java.io.File(t.drums).getName()
                    + (t.song.length() > 0 ? ", " + new java.io.File(t.song).getName() : " (no song was made)"));
                app.handler.post(() -> this.pkRunTestCompare(test.compareArgs()));
                return true;
            }
            if ((t.stage == pulsekit.Midi2WavTest.COMPARE || t.stage == pulsekit.Midi2WavTest.AGAINST_PLAYED) && "CompareHits.java".equals(program)
                    && (status == null || !status.startsWith("Succeeded"))) {
                pulsekit.Midi2WavTest.stop();
                this.pkAddLogLine("Test stopped: CompareHits did not run (" + (status == null ? "no result" : status) + ")");
                return true;
            }
            if (t.stage == pulsekit.Midi2WavTest.COMPARE && "CompareHits.java".equals(program)) {
                if (t.compareDone(log)) {
                    this.pkAddLogLine("Test: CompareHits --truth: " + new java.io.File(t.drums).getName() + (t.song.length() > 0 ? " and the song" : "") + " against the drums played (" + new java.io.File(t.played).getName() + ")");
                    app.handler.post(() -> this.pkRunTestCompare(test.againstPlayedArgs()));
                } else {
                    app.handler.post(() -> this.pkShowTestReport(test));
                }
                return true;
            }
            if (t.stage == pulsekit.Midi2WavTest.AGAINST_PLAYED && "CompareHits.java".equals(program)) {
                t.againstPlayedDone(log);
                app.handler.post(() -> this.pkShowTestReport(test));
                return true;
            }
        } catch (Exception ex) {
            this.pkAddLogLine("Test stopped: " + ex.getMessage());
        }
        // Another program ran in between: the test is over.
        pulsekit.Midi2WavTest.stop();
        return false;
    }

    /** VideoFrames --upscale: ImageUpscaler with the first picture the run made as its input, its Params open; false when it made none. */
    boolean pkFrameToUpscaler(pulsekit.JavaRun.Result made) {
        if (made == null || made.files == null) return false;
        for (Object o : made.files) {
            pulsekit.JavaRun.FileOut f = (pulsekit.JavaRun.FileOut) o;
            if (f.name == null || !f.name.toLowerCase().endsWith(".png") || f.bytes == null) continue;
            try {
                java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
                if (!dir.isDirectory()) dir.mkdirs();
                final java.io.File in = new java.io.File(dir, f.name);
                java.nio.file.Files.write(in.toPath(), f.bytes);
                app.runOnUiThread(() -> {
                    app.programMenus.selectProgram("Java", "ImageUpscaler.java");
                    this.pkUseInputPath(in.getAbsolutePath());
                    this.pkOpenParams();
                });
                return true;
            } catch (Exception ex) {
                return false;
            }
        }
        return false;
    }

    /** --vst on the phone: VST plugins run on a computer (vst_render.py in Pulsekit's desktop app). */
    static final String VST_HERE = "--vst: VST plugins play on a computer (vst_render.py in Pulsekit's desktop app)";

    /** MidiDrumGen --towav / --test: its MIDI played into a WAV by Midi2Wav (and tested). False when it made no MIDI. */
    boolean pkGenToWav(pulsekit.JavaRun.Result result, java.util.List<String> genArgv) {
        pulsekit.JavaRun.FileOut midi = null;
        if (result != null && result.files != null) {
            for (int i = 0; i < result.files.size() && midi == null; i++) {
                pulsekit.JavaRun.FileOut f = (pulsekit.JavaRun.FileOut) result.files.get(i);
                String low = f.name.toLowerCase();
                if ((low.endsWith(".mid") || low.endsWith(".midi")) && f.bytes.length >= 4 && f.bytes[0] == 'M' && f.bytes[1] == 'T') midi = f;
            }
        }
        if (midi == null) return false;
        try {
            java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
            if (!dir.isDirectory()) dir.mkdirs();
            java.io.File f = new java.io.File(dir, midi.name);
            java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
            try {
                fos.write(midi.bytes);
            } finally {
                fos.close();
            }
            final java.util.List<String> args = pulsekit.Midi2WavTest.genToWavArgs(f.getAbsolutePath(), genArgv,
                app.programMenus.bundledSource("Midi2Wav.java"), pulsekit.PyJavParams.load(app, "Midi2Wav.java"));
            if (pulsekit.Midi2WavTest.genToVst("MidiDrumGen.java", genArgv)) this.pkAddLogLine(VST_HERE + "; Midi2Wav plays it here");
            this.pkAddLogLine("Next: Midi2Wav on " + midi.name + (args.contains(pulsekit.Midi2WavTest.FLAG) ? ", then its test" : ""));
            app.handler.post(() -> {
                this.pkPyInputPath = null;
                app.programMenus.selectProgram("Java", "Midi2Wav.java");
                this.pkForcedArgs = args;
                this.pkRunPyJav();
            });
            return true;
        } catch (Exception ex) {
            this.pkAddLogLine("Could not hand " + midi.name + " to Midi2Wav: " + ex.getMessage());
            return false;
        }
    }

    /** SogniMusic's test: DrumMidi_CRT on the track's WAV, set from what the track was asked to be. */
    void pkStartMusicTest(java.util.List<String> argv, java.io.File wav) {
        pulsekit.Midi2WavTest t = pulsekit.Midi2WavTest.startMusic(argv, wav, pulsekit.PyJavParams.load(app, "DrumMidi_CRT.jar"));
        if (t == null) {
            this.pkAddLogLine("Test stopped: no WAV was made of the track");
            return;
        }
        this.pkAddLogLine("Test: " + t.expect.drumMidiWhy(t.drumSaved));
        this.pkAddLogLine((t.testing ? "Test: " : "Batch folder: ") + "DrumMidi_CRT on " + wav.getName() + ", then "
            + (t.testing ? "CompareHits" : "its MIDI into " + new java.io.File(t.batchDir).getName()));
        final java.util.List<String> drumArgs = t.drumMidiArgs();
        app.handler.post(() -> {
            this.pkPyInputPath = null;
            app.programMenus.selectProgram("Java", "DrumMidi_CRT.jar");
            this.pkForcedArgs = drumArgs;
            this.pkRunPyJav();
        });
    }

    /** One of two buttons sharing a row: half the width each, a gap between them (`second`: the gap before it). */
    android.widget.LinearLayout.LayoutParams pkHalf(boolean second) {
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(0, -2, 1f);
        if (second) lp.leftMargin = app.dp(10);
        return lp;
    }

    /** The tests: the Sogni usage question shown last. */
    static android.app.AlertDialog pkUsageAsk;

    /** The batch's Stop batch button (shown while a batch runs). */
    android.view.View pkBatchStopBtn;

    /** A batch run's clips and pictures, kept in the cache for JoinVideo (paths, in order). */
    java.util.List<String> pkBatchCopies(pulsekit.JavaRun.Result made) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        if (made == null || made.files == null) return out;
        java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-batch");
        if (!dir.isDirectory()) dir.mkdirs();
        for (int i = 0; i < made.files.size(); i++) {
            pulsekit.JavaRun.FileOut f = (pulsekit.JavaRun.FileOut) made.files.get(i);
            if (f.name == null || f.bytes == null || !f.name.toLowerCase().matches(".+\\.(mp4|m4v|mov|png|jpe?g|webp)")) continue;
            try {
                java.io.File copy = new java.io.File(dir, f.name);
                java.nio.file.Files.write(copy.toPath(), f.bytes);
                out.add(copy.getAbsolutePath());
            } catch (Exception ignored) {
                // left out of the join
            }
        }
        return out;
    }

    /**
     * The batch's next step: its next run, else JoinVideo on its clips (--join), else the summary.
     * Each run is the program's own, with the arguments BatchRun planned.
     */
    void pkBatchNext(final pulsekit.BatchQueue q) {
        // Another program's Params open (SogniChat's, looked at while the batch goes): its next run waits until they are
        // closed, so the page is not switched under them (and the batch is not lost).
        if (q != null && !q.silent && q.hasNext() && pulsekit.PyJavParams.shown != null && pulsekit.PyJavParams.shown.isShowing()
            && pulsekit.PyJavParams.shownFor != null && !pulsekit.PyJavParams.shownFor.equals(q.program)) {
            if (!this.pkParamsWaitSaid) this.pkAddLogLine("Batch: the next run of " + pulsekit.SogniSections.app(q.program) + " waits until the Params window is closed");
            this.pkParamsWaitSaid = true;
            q.touched = System.currentTimeMillis();
            app.handler.postDelayed(() -> this.pkBatchNext(q), 2000);
            return;
        }
        this.pkParamsWaitSaid = false;
        if (q == null) return;
        q.touched = System.currentTimeMillis();
        // SogniChat's own Stop at usage: its Auto render, avatar round and autosends too (its chain steps get it from them).
        if (q.usageStop == 0 && q.next == 0 && this.pkChatFlow(q)) q.usageStop = pulsekit.SogniUsage.stopLimit(" " + PyJavParams.load(app, "SogniChat.java"));
        // Stop at usage (Avatar_Randomizer's, SogniChat's): Sogni's usage read before each run; at the limit or over, the batch stops (and what comes after it).
        if (q.usageStop > 0 && q.hasNext() && q.usageReadFor != q.next) {
            q.usageReadFor = q.next;
            this.pkUsageStopCheck(q);
            return;
        }
        // A silent batch between its runs: the program on the screen is the current one again (Run, Params use it), set off it for the next run only.
        if (q.silent && q.quietWas != null && q.program.equals(app.pyName)) this.pkQuietBack(q.quietWas);
        // Params' Usage warning: Sogni's fair-use usage read before the first run (off the screen's thread); at it or over, asked.
        if (!q.usageChecked && q.next == 0) {
            q.usageChecked = true;
            final int warnAt = pulsekit.SogniUsage.threshold(PyJavParams.load(app, q.program));
            // (Read for every Sogni program's batch, chained ones and ImageUpscaler's too: its numbers in the log; asked only at the warning.)
            boolean usesSogni = pulsekit.SogniDownloads.sogni(q.program) || "ImageUpscaler.java".equals(q.program) || "Sogni_RTV.java".equals(q.program);
            if (warnAt > 0 || usesSogni) {
                this.pkAddLogLine("Reading Sogni usage\u2026");
                new Thread(() -> {
                    Object got;
                    try {
                        got = pulsekit.SogniUsage.fetch();
                    } catch (Throwable ex) {
                        got = ex;
                    }
                    final Object reply = got;
                    app.runOnUiThread(() -> {
                        if (reply instanceof Throwable && pulsekit.BatchSave.offline(String.valueOf(((Throwable) reply).toString()) + " " + ((Throwable) reply).getMessage())) {
                            // No connection before the first run: the batch is not started, kept to go on with later.
                            pulsekit.BatchSave.save(app.getFilesDir(), q, q.next);
                            q.kept = true;
                            q.stopping = true;
                            this.pkAddLogLine("Batch not started: no connection to Sogni (" + ((Throwable) reply).getMessage() + "). Kept; Pulsekit offers to go on when it starts next");
                            this.pkBatchOver(q);
                            return;
                        }
                        if (reply instanceof Throwable) {
                            q.usage = "Sogni usage: could not read it (" + ((Throwable) reply).getMessage() + ")";
                            q.usageShort = "Sogni usage: not read";
                            this.pkAddLogLine("Sogni usage: could not read it (" + ((Throwable) reply).getMessage() + "); the batch goes on");
                            this.pkBatchNext(q);
                            return;
                        }
                        q.usage = pulsekit.SogniUsage.line(reply);
                        q.usageShort = pulsekit.SogniUsage.brief(reply);
                        this.pkAddLogLine(q.usage);
                        // (Not asked again for a batch Run started a moment ago, when Run's own question was answered.)
                        String ask = System.currentTimeMillis() - this.pkUsageAcceptedAt < 120000 ? null : pulsekit.SogniUsage.ask(reply, warnAt);
                        if (ask == null) {
                            this.pkBatchNext(q);
                            return;
                        }
                        pkUsageAsk = new android.app.AlertDialog.Builder(app).setTitle("Sogni usage").setMessage(ask)
                            .setPositiveButton("Run anyway", (d, w) -> this.pkBatchNext(q))
                            .setNegativeButton("Stop batch", (d, w) -> {
                                q.stopping = true;
                                this.pkAddLogLine("Batch: not run (Sogni usage at or over the warning)");
                                this.pkBatchOver(q);
                            }).setCancelable(false).show();
                    });
                }, "pulsekit-usage").start();
                return;
            }
        }
        if (this.pkBatchStopBtn != null) this.pkBatchStopBtn.setVisibility(0);
        final String program;
        java.util.List<String> args;
        this.pkLastStopped = false;
        if (q.next == 0 && !q.collect) q.collect = this.pkCollects(q);
        int passed = q.passSkipped();
        if (passed > 0) this.pkAddLogLine("Batch: " + passed + (passed == 1 ? " run" : " runs") + " cancelled in Batch files passed over");
        if (q.hasNext()) {
            program = q.program;
            // Kept on disk from this run on: Android stopping Pulsekit (or no connection) loses nothing.
            // (Not while failed runs are retried: the runs after one of them succeeded already.)
            if (!q.retrying) pulsekit.BatchSave.save(app.getFilesDir(), q, q.next);
            args = q.nextArgs();
            this.pkAddLogLine(q.progress());
        } else if (q.joinNext()) {
            program = "JoinVideo.java";
            try {
                args = q.joinArgs(new java.io.File(app.getCacheDir(), "pyjav-in"));
            } catch (Exception ex) {
                this.pkAddLogLine("Batch: could not list the clips for JoinVideo (" + ex.getMessage() + ")");
                this.pkBatchOver(q);
                return;
            }
            this.pkAddLogLine("Batch: JoinVideo on the " + q.clips().size() + " clips, in order");
        } else {
            this.pkBatchOver(q);
            return;
        }
        final java.util.List<String> run = args;
        final String sectionParams = q.bySections() && program.equals(q.program) ? q.params.get(q.next - 1) : null;
        app.handler.post(() -> {
            if (sectionParams != null) {
                // Run sections: the run reads the Params with the section's entries; they are put back as they were at once.
                // (Render, Edit, Autosend: the program set without showing it; the argument line shown is another program's, so none.)
                boolean quiet = this.pkQuiet(q, program);
                if (!quiet) app.programMenus.selectProgram("Java", program);
                // (The batch's own program, or none: SogniPadd once ran with SogniPedit's arguments, "Unknown argument: --image".)
                if (!program.equals(app.pyName)) {
                    this.pkAddLogLine("Batch: " + program + " could not be loaded (" + app.pyName + " was): stopped, not run with the wrong program");
                    q.stopping = true;
                    this.pkBatchOver(q);
                    return;
                }
                String was = pulsekit.PyJavParams.load(app, program);
                // The argument line's own switches (the prompt the Params wrote there) would win over the section's: left out for the run.
                String line = this.pkPyArgs != null ? this.pkPyArgs.getText().toString() : null;
                if (line != null) this.pkPyArgs.setText(q.withFile(quiet ? "" : pulsekit.ProgramParams.strip(q.ps, line)));
                pulsekit.PyJavParams.store(app, program, sectionParams);
                this.pkRunConfirmed = true;
                this.pkFromBatch = true;
                try {
                    this.pkRunPyJav();
                } finally {
                    pulsekit.PyJavParams.store(app, program, was == null ? "" : was);
                    if (line != null) this.pkPyArgs.setText(line);
                }
                return;
            }
            this.pkPyInputPath = null;
            app.programMenus.selectProgram("Java", program);
            if (!program.equals(app.pyName)) {
                this.pkAddLogLine("Batch: " + program + " could not be loaded (" + app.pyName + " was): stopped, not run with the wrong program");
                q.stopping = true;
                this.pkBatchOver(q);
                return;
            }
            this.pkForcedArgs = run;
            // A batch's next run goes on without asking (the run before may still be storing).
            this.pkRunConfirmed = true;
            this.pkFromBatch = true;
            this.pkRunPyJav();
        });
    }

    void pkBatchOver(pulsekit.BatchQueue q) {
        pulsekit.BatchQueue.stop(q);
        // Runs failed (a lost connection, "Unexpected end of stream"): asked once whether to retry them before what comes after.
        if (this.pkAskRetry(q)) return;
        // Its batch log: finished or stopped (paused said so already).
        if (!q.kept) q.ended(q.stopping ? (q.stopWhy != null ? "stopped: " + q.stopWhy : "stopped (Stop batch)") : "finished: " + q.ok + " of " + q.runs.size() + " succeeded" + (q.failed > 0 ? ", " + q.failed + " failed" : ""));
        // Over (done or stopped): nothing to go on with, unless it was kept (paused, left behind).
        if (!q.kept) pulsekit.BatchSave.clear(app.getFilesDir(), q);
        // (Another batch going now, started after this one: its Stop batch stays.)
        if (this.pkBatchStopBtn != null && pulsekit.BatchQueue.current() == null) this.pkBatchStopBtn.setVisibility(8);
        app.handler.post(this::pkPaintShowRun);
        // Nothing left to stop: an open Picture ready's Stop run goes (unless the avatar round or a chain starts after this).
        app.handler.postDelayed(() -> PictureOffer.runOver(app), 1500);
        this.pkAddLogLine(q.summary());
        // What comes after (not after Stop batch): the second autosend, a Chaining list's next step.
        if (!q.stopping && !q.kept) this.pkAfterChain(q);
        // Auto render of SogniChat's answers over (not stopped): its avatars rendered last, in a round of their own.
        if (q.chatAuto && !q.avatarRound && !q.stopping && pulsekit.AnswerParts.roundWaiting()) {
            final String target = q.program;
            app.handler.post(() -> this.pkStartAvatarRound(target));
            return;
        }
        // SogniChat's Autosend image: its pictures (waiting since Auto render made them) sent on, once nothing else runs.
        if (!q.silent && !q.stopping && !pulsekit.AutoRender.SEND_WAITING.isEmpty()) app.handler.post(this::pkStartChatSend);
        // Stop batch (not a batch left behind): what would have come after it left out too (one Stop stops the chain).
        if (q.stopping && !q.kept) {
            int round = pulsekit.AnswerParts.dropRound();
            java.util.List<Object[]> waiting = pulsekit.AutoRender.takeWaiting();
            int pics = waiting.size();
            // Kept as a cancelled job (Batch files, Params' Resume): its runs left and the pictures waiting to be sent on.
            if (!q.discard && !q.silent && !q.joining && !q.retrying) {
                // A run Stop cut short goes again on Resume.
                int from = pkLastStopped ? Math.max(0, q.next - 1) : q.next;
                java.io.File job = pulsekit.BatchSave.stash(app.getFilesDir(), q, from, pulsekit.BatchSave.CANCELLED, waiting);
                if (job != null) this.pkAddLogLine("Stop batch: what was left kept in Batch files (File menu), to resume later");
            }
            if (round > 0) this.pkAddLogLine("Stop batch: the avatar round left out (" + round + " texts)");
            if (pics > 0) this.pkAddLogLine("Stop batch: Autosend image left out (" + pics + (pics == 1 ? " picture" : " pictures") + ")");
            this.pkAfterBatch = null;
        }
        // Input folder and group both: the folder's runs after the group's (not after Stop batch).
        Runnable after = this.pkAfterBatch;
        this.pkAfterBatch = null;
        if (after != null && !q.stopping) {
            app.handler.post(after);
            return;
        }
        // Chain: the batch's pictures (or prompts) go on to the program picked (not after Stop batch).
        if (!q.chained && !q.stopping && !q.chainItems.isEmpty()) {
            final java.util.List<pulsekit.Chain.Item> items = new java.util.ArrayList<pulsekit.Chain.Item>(q.chainItems);
            final String from = q.program;
            app.handler.post(() -> this.pkStartChain(from, items));
        }
        // Run sections: what each section's run made, in a window too.
        // Render, Clean up: the program open before back on the screen; Picture ready shows what it made (no summary window).
        if (q.silent) {
            if (q.quietWas != null && q.program.equals(app.pyName)) this.pkQuietBack(q.quietWas);
            // Render (Clean up, Upscale, Edit): stopped, or over with no picture: said where it is seen (a toast).
            String what = q.runs.isEmpty() || q.labels.isEmpty() ? "" : " " + q.labels.get(0);
            String kind = q.kind == null ? "Render" : Character.toUpperCase(q.kind.charAt(0)) + q.kind.substring(1);
            if (q.stopping) silentSaid = kind + what + ": stopped";
            else if (q.ok == 0 || q.pictures.isEmpty() && q.made.isEmpty() && q.failed > 0) silentSaid = kind + what + " failed: no picture made (" + pulsekit.SogniSections.app(q.program) + "; File > Logs has the run)";
            else silentSaid = null;
            if (silentSaid != null) {
                app.setNow(silentSaid);
                this.pkToast(silentSaid);
                this.pkAddLogLine(silentSaid);
            }
            return;
        }
        // (Not after SogniChat's Auto render or its avatar round: it went on by itself, and an OK waited for blocked what came next.)
        // (Nor after Avatar_Randomizer's render or its autosends: they go on by themselves too.)
        boolean randomizer = q.kind != null && q.kind.startsWith(pulsekit.AutoRender.RANDOM_KIND);
        if (q.bySections() && !q.chatAuto && !q.avatarRound && !randomizer) {
            runSectionsSaid = q.summary();
            try {
                lastRunSections = new android.app.AlertDialog.Builder(app).setTitle(pulsekit.SogniSections.RUN + " \u00b7 " + pulsekit.SogniSections.app(q.program))
                    .setMessage(q.summary()).setPositiveButton("OK", null).show();
            } catch (Exception ignored) {
                // the log has it
            }
        }
    }

    /** Input folders copied off the screen's thread (off in the tests); the copy waiting for the run started again. */
    static boolean stageInBackground = true;
    String pkStagedKey, pkStagedNote;
    java.util.List<String> pkStagedArgv;

    /** Run's usage question shown last (the tests); Run going on once it was read or answered; when Run anyway was said. */
    static android.app.AlertDialog pkUsageRunAsk;
    boolean pkUsageRunOk;
    long pkUsageAcceptedAt;

    /**
     * A run of a program whose Params set a Usage warning (Avatar_Randomizer: its Stop at usage, with Auto render): Sogni's
     * usage read first, off the screen's thread; near the warning (5 points under), at it or over, asked whether to run anyway.
     * True when the run waits for that (it is started again after).
     */
    boolean pkAskUsageFirst(final String name) {
        if (this.pkUsageRunOk) {
            this.pkUsageRunOk = false;
            return false;
        }
        if (name == null) return false;
        String saved = PyJavParams.load(app, name);
        int warn = pulsekit.SogniUsage.threshold(saved);
        if (("Avatar_Randomizer.java".equals(name) && saved != null && saved.contains("--auto_render") || "SogniChat.java".equals(name)) && saved != null) warn = Math.max(warn, pulsekit.SogniUsage.stopLimit(" " + saved));
        if (warn <= 0) return false;
        final int at = warn;
        app.setNow(pulsekit.SogniSections.app(name) + ": reading Sogni usage before the run\u2026");
        new Thread(() -> {
            Object got;
            try {
                got = usageReplyForTests != null ? usageReplyForTests : pulsekit.SogniUsage.fetch();
            } catch (Throwable ex) {
                got = ex;
            }
            final Object reply = got;
            app.runOnUiThread(() -> {
                if (!name.equals(app.pyName)) return;
                if (reply instanceof Throwable) {
                    this.pkAddLogLine("Sogni usage not read (" + ((Throwable) reply).getMessage() + "); run anyway");
                    this.pkUsageRunOk = true;
                    this.pkRunPyJav();
                    return;
                }
                String ask = pulsekit.SogniUsage.ask(reply, at, pulsekit.SogniSections.app(name));
                if (ask == null) {
                    this.pkUsageRunOk = true;
                    this.pkRunPyJav();
                    return;
                }
                pkUsageRunAsk = new android.app.AlertDialog.Builder(app).setTitle("Sogni usage").setMessage(ask)
                    .setPositiveButton("Run anyway", (d, w) -> {
                        this.pkUsageAcceptedAt = System.currentTimeMillis();
                        this.pkUsageRunOk = true;
                        this.pkRunPyJav();
                    })
                    .setNegativeButton("Cancel", (d, w) -> {
                        String said = pulsekit.SogniSections.app(name) + ": not run (" + pulsekit.SogniUsage.brief(reply) + ", your warning " + at + "%)";
                        app.setNow(said);
                        this.pkAddLogLine(said);
                    }).setCancelable(false).show();
            });
        }, "pulsekit-usage-run").start();
        return true;
    }

    /** A batch SogniChat's run started: its Auto render, its avatar round, its Autosend image and Secondary autosend. */
    boolean pkChatFlow(pulsekit.BatchQueue q) {
        return q.chatAuto || q.avatarRound || pulsekit.AutoRender.KIND1.equals(q.kind) || pulsekit.AutoRender.KIND2.equals(q.kind);
    }

    /** Stop at usage: what was said last (the tests); the usage reply used instead of Sogni's (the tests). */
    static volatile String usageStopSaid;
    static volatile Object usageReplyForTests;

    /** Sogni's usage read off the screen's thread; under the limit the batch goes on, at it or over it is stopped. */
    void pkUsageStopCheck(final pulsekit.BatchQueue q) {
        new Thread(() -> {
            Object got;
            try {
                got = usageReplyForTests != null ? usageReplyForTests : pulsekit.SogniUsage.fetch();
            } catch (Throwable ex) {
                got = ex;
            }
            final Object reply = got;
            app.runOnUiThread(() -> {
                if (reply instanceof Throwable) {
                    // Not read (no connection, no key): the run goes on (its own failure says the rest).
                    this.pkAddLogLine("Stop at usage: Sogni usage not read (" + ((Throwable) reply).getMessage() + "); the batch goes on");
                    this.pkBatchNext(q);
                    return;
                }
                String why = pulsekit.SogniUsage.over(reply, q.usageStop);
                if (why == null) {
                    q.usageShort = pulsekit.SogniUsage.brief(reply);
                    this.pkBatchNext(q);
                    return;
                }
                q.stopWhy = why;
                q.stopping = true;
                usageStopSaid = "Stopped: " + why + ". " + pulsekit.SogniSections.app(q.program) + "'s batch stopped before run " + (q.next + 1) + " of " + q.runs.size()
                    + " (what was to come after it left out too)";
                this.pkAddLogLine(usageStopSaid);
                this.pkNoteTop(usageStopSaid, null);
                this.pkToast(usageStopSaid);
                if (q.alsoLog != null) q.alsoLog.addAfter(usageStopSaid);
                q.notes.add(usageStopSaid);
                this.pkBatchOver(q);
            });
        }, "pulsekit-usage-stop").start();
    }

    /** Retry failed asked when a batch's runs failed (off in the tests but the ones about it). */
    static boolean askRetry = true;
    /** Retry failed's question shown last (the tests). */
    static android.app.AlertDialog lastRetryAsk;

    /**
     * A batch over with failed runs (not stopped, not kept): "Retry failed" runs them again, each in its own place,
     * then the batch is over as before (its autosends, chain step); "Go on" goes on without them. True when asked.
     */
    boolean pkAskRetry(pulsekit.BatchQueue q) {
        if (!askRetry || q.stopping || q.kept || q.retryAsked || q.joining || q.failedRuns().isEmpty()) return false;
        q.retryAsked = true;
        final String question = q.retryQuestion();
        this.pkAddLogLine(question.substring(0, question.indexOf('\n') < 0 ? question.length() : question.indexOf('\n')) + " (Retry failed?)");
        try {
            lastRetryAsk = new android.app.AlertDialog.Builder(app).setTitle("Retry failed runs?").setMessage(question)
                .setPositiveButton("Retry failed", (d, w) -> this.pkRetryFailed(q))
                .setNegativeButton("Go on", (d, w) -> this.pkBatchOver(q))
                .setCancelable(false).show();
        } catch (Exception ex) {
            // No window to ask in: goes on without them.
            return false;
        }
        this.pkToast(pulsekit.SogniSections.app(q.program) + ": " + q.failedRuns().size() + " failed: Retry failed?");
        return true;
    }

    /** Retry failed: the batch going again with its failed runs (another batch started meanwhile: it goes on without them). */
    void pkRetryFailed(pulsekit.BatchQueue q) {
        if (pulsekit.BatchQueue.current() != null) {
            this.pkAddLogLine("Retry failed: another batch is running; going on without the failed runs");
            this.pkBatchOver(q);
            return;
        }
        int n = q.retryFailed();
        this.pkAddLogLine("Retry failed: " + n + (n == 1 ? " run" : " runs") + " of " + pulsekit.SogniSections.app(q.program) + " again");
        if (q.log != null) q.log.state("retrying " + n + " failed", false);
        pulsekit.BatchQueue.again(q);
        if (this.pkBatchStopBtn != null) this.pkBatchStopBtn.setVisibility(0);
        this.pkBatchNext(q);
    }

    /** Run sections' summary shown last (the tests). */
    static String runSectionsSaid;
    static android.app.AlertDialog lastRunSections;

    /** Run sections: the program run with each picked section in turn (a batch: Stop batch ends it after the run in progress). */
    public void pkRunSections(String program, java.util.List<pulsekit.ProgramParams.Param> ps, java.util.List<pulsekit.PromptVault.SogniSection> picked) {
        if (pulsekit.BatchQueue.current() != null) {
            app.setNow("A batch is running: Run sections waits until it is over");
            return;
        }
        pulsekit.BatchQueue q = pulsekit.BatchQueue.sections(program, pulsekit.PyJavParams.load(app, program), ps, picked);
        if (q == null) return;
        this.pkAddLogLine("Sections: " + picked.size() + " run" + (picked.size() == 1 ? "" : "s") + " of " + pulsekit.SogniSections.app(program) + ", one after another");
        this.pkBatchNext(q);
    }

    /** What Auto render did last (the tests). */
    static volatile String autoRenderSaid = "";

    /** What Chain did last (the tests). */
    static volatile String chainSaid = "";

    /** A run's pictures for a chain: each copied into the cache (its own name, numbered), with the run's prompt; a run without one, its prompt alone. */
    java.util.List<pulsekit.Chain.Item> pkChainItems(pulsekit.JavaRun.Result made, java.util.List<String> argv) {
        java.util.List<pulsekit.Chain.Item> out = new java.util.ArrayList<pulsekit.Chain.Item>();
        String prompt = pulsekit.Chain.promptOf(argv);
        java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-chain");
        if (!dir.isDirectory()) dir.mkdirs();
        if (made != null && made.files != null) {
            for (pulsekit.JavaRun.FileOut f : made.files) {
                if (f == null || f.bytes == null || !pulsekit.Chain.picture(f.name)) continue;
                try {
                    java.io.File copy = new java.io.File(dir, System.nanoTime() + "-" + f.name);
                    java.nio.file.Files.write(copy.toPath(), f.bytes);
                    out.add(new pulsekit.Chain.Item(f.name, prompt, copy.getAbsolutePath()));
                } catch (Exception ignored) {
                    // left out of the chain
                }
            }
        }
        if (out.isEmpty() && prompt.length() > 0) out.add(new pulsekit.Chain.Item("prompt", prompt, null));
        return out;
    }

    /** Chain: `from`'s pictures (or prompts) run by the program its Params chain to, one run each as a batch. */
    void pkStartChain(String from, java.util.List<pulsekit.Chain.Item> items) {
        String fromSaved = PyJavParams.load(app, from);
        String target = pulsekit.Chain.target(from, fromSaved);
        if (target == null || items.isEmpty()) return;
        this.pkEndStaleBatch(from);
        if (pulsekit.BatchQueue.current() != null) {
            chainSaid = "A batch is running: Chain left out";
            this.pkAddLogLine(chainSaid);
            return;
        }
        String text = PyJavParams.programTextOf(app, target);
        if (text == null) {
            chainSaid = "Chain: " + target + " not found";
            this.pkAddLogLine(chainSaid);
            return;
        }
        pulsekit.BatchQueue q = pulsekit.Chain.start(from, target, pulsekit.ProgramParams.parse(text), PyJavParams.load(app, target), items, pulsekit.Chain.batchPrompt(fromSaved));
        if (q == null) {
            chainSaid = "Chain: nothing for " + pulsekit.SogniSections.app(target) + " (no " + (pulsekit.Chain.takesPicture(target) ? "pictures" : "prompt") + ")";
            this.pkAddLogLine(chainSaid);
            return;
        }
        chainSaid = "Chain: " + q.runs.size() + " run" + (q.runs.size() == 1 ? "" : "s") + " of " + pulsekit.SogniSections.app(target);
        this.pkAddLogLine(chainSaid);
        // Their Back: the program that chained them.
        ReadyBack.toProgram(app, target, from);
        this.pkBatchNext(q);
    }

    /** Auto render: the answers rendered by `target` with its Params (the answer its prompt), one run each as a batch. */
    /** Auto render avatars: each avatar text rendered by `target` in a round of its own (after everything else), its pictures <answer>_Avatar_img<the avatar's number>. */
    void pkStartAvatarRound(String target) {
        if (pulsekit.BatchQueue.current() != null) return;
        String text = pulsekit.PyJavParams.programTextOf(app, target);
        if (text == null) return;
        pulsekit.BatchQueue q = pulsekit.AutoRender.startAvatars(target, pulsekit.ProgramParams.parse(text), pulsekit.PyJavParams.load(app, target));
        if (q == null) return;
        ReadyBack.toProgram(app, target, "SogniChat.java");
        String said = "Auto render avatars: " + q.runs.size() + " run" + (q.runs.size() == 1 ? "" : "s") + " of " + pulsekit.SogniSections.app(target) + " (pictures named <answer>_Avatar_img<n> or <answer>_Background_img<n>, as their text)";
        this.pkAddLogLine(said);
        this.pkNoteTop(said, null);
        this.pkBatchNext(q);
    }

    /** What Avatar_Randomizer's Auto render said last (the tests). */
    static volatile String randomRenderSaid;

    /** Avatar_Randomizer's Auto render: each avatar it made rendered by `renderer` (SogniPadd), as the avatar round renders one. */
    /** What Avatar db did last (the tests). */
    static volatile String avatarDbSaid;

    void pkRenderRandoms(java.util.List<String[]> avatars, String renderer, String imageDir) {
        this.pkRenderRandoms(avatars, renderer, imageDir, null);
    }

    void pkRenderRandoms(java.util.List<String[]> avatars, String renderer, String imageDir, java.util.Map<String, String> where) {
        this.pkRenderRandoms(avatars, renderer, imageDir, where, false, false);
    }

    void pkRenderRandoms(java.util.List<String[]> avatars, String renderer, String imageDir, java.util.Map<String, String> where, boolean send, boolean send2) {
        String target = renderer == null || renderer.trim().isEmpty() ? "SogniPadd.java" : renderer.trim();
        if (!target.toLowerCase().matches(".+\\.(java|py|jar)$")) target = target + ".java";
        if (pulsekit.BatchQueue.current() != null) {
            randomRenderSaid = "Avatar_Randomizer: Auto render left out (a batch is running)";
            this.pkAddLogLine(randomRenderSaid);
            this.pkToast(randomRenderSaid);
            return;
        }
        String text = pulsekit.PyJavParams.programTextOf(app, target);
        if (text == null) {
            randomRenderSaid = "Avatar_Randomizer: Auto render left out (" + target + " not found)";
            this.pkAddLogLine(randomRenderSaid);
            this.pkToast(randomRenderSaid);
            return;
        }
        java.util.List<String[]> answers = new java.util.ArrayList<String[]>();
        for (String[] a : avatars) answers.add(new String[] {a[0], a[1], a[0].replaceAll("\\.txt$", "") + "_img", "avatar"});
        pulsekit.BatchQueue q = pulsekit.AutoRender.start(target, pulsekit.ProgramParams.parse(text), pulsekit.PyJavParams.load(app, target), answers, true);
        if (q == null) {
            randomRenderSaid = "Avatar_Randomizer: Auto render left out (" + pulsekit.SogniSections.app(target) + " has no prompt row)";
            this.pkAddLogLine(randomRenderSaid);
            this.pkToast(randomRenderSaid);
            return;
        }
        q.chatAuto = false;
        q.kind = pulsekit.AutoRender.RANDOM_KIND;
        q.usageStop = this.pkNextUsageStop;
        q.randomSend = send;
        q.randomSend2 = send && send2;
        if (where != null) for (java.util.Map.Entry<String, String> w : where.entrySet()) if (w.getValue() != null) q.labelFiles.put(w.getKey(), w.getValue());
        q.notes.clear();
        q.notes.add("Avatar_Randomizer's Auto render: each avatar as " + pulsekit.SogniSections.app(target) + "'s prompt (as the avatar round renders one); its Params put back after");
        // Its Output folder for pictures (else the render program's own).
        if (imageDir != null && !imageDir.trim().isEmpty()) {
            q.outDirs.clear();
            for (int i = 0; i < q.runs.size(); i++) q.outDirs.add(imageDir.trim());
        }
        ReadyBack.toProgram(app, target, "Avatar_Randomizer.java");
        randomRenderSaid = "Avatar_Randomizer: rendering " + q.runs.size() + " avatar" + (q.runs.size() == 1 ? "" : "s") + " with " + pulsekit.SogniSections.app(target) + " (pictures named Random_Avatar_<date>_<n>_img)";
        this.pkAddLogLine(randomRenderSaid);
        this.pkNoteTop(randomRenderSaid, null);
        this.pkToast(randomRenderSaid);
        this.pkBatchNext(q);
    }

    /** Render (an avatar text's Text preview): SogniPadd renders it once, in the background; Picture ready shows it. */
    void pkTestRender(String label, String text) {
        pkTestRender(label, text, "SogniPadd.java");
    }

    /** As above with another program: a film script's Render runs SogniTextVideo on it. */
    void pkTestRender(String label, String text, String target) {
        pkTestRender(label, text, target, null, null);
    }

    /** As above with one row set for this run (a film script's Render: SogniTextVideo's --duration). */
    void pkTestRender(String label, String text, String target, String token, String value) {
        // (A batch left with no run going, ended: it would keep Render waiting for nothing.)
        this.pkEndStaleBatch(null);
        if (pulsekit.BatchQueue.current() != null) {
            // (Not failed: kept, and started by itself once the batch going (SogniVideo's film videos) is over.)
            pkRendersWaiting.add(new String[] {label, text, target, token, value});
            testRenderSaid = "Render " + label + ": waits for the batch going (" + pulsekit.SogniSections.app(pulsekit.BatchQueue.current().program) + ") and starts when it is over";
            app.setNow(testRenderSaid);
            this.pkToast(testRenderSaid);
            this.pkAddLogLine(testRenderSaid);
            this.pkWatchRendersWaiting();
            return;
        }
        String program = pulsekit.PyJavParams.programTextOf(app, target);
        if (program == null) {
            this.pkSilentFailed(target, "render", label, target + " not found");
            return;
        }
        java.util.List<pulsekit.ProgramParams.Param> tps = pulsekit.ProgramParams.parse(program);
        String saved = pulsekit.PyJavParams.load(app, target);
        if (token != null && value != null) saved = pulsekit.AutoRender.withValue(tps, saved, token, value);
        pulsekit.BatchQueue q = pulsekit.AutoRender.startTest(target, tps, saved, label, text);
        if (q == null) {
            this.pkSilentFailed(target, "render", label, "nothing to render (" + pulsekit.SogniSections.app(target) + " has no prompt row, or the text is empty)");
            return;
        }
        this.pkSilent(q);
        testRenderSaid = "Rendering " + label + " with " + pulsekit.SogniSections.app(target) + "\u2026 (" + ("SogniPadd.java".equals(target) ? "Picture ready shows it when it is made" : "its Output says when it is made") + ")";
        app.setNow(testRenderSaid);
        this.pkToast(testRenderSaid);
        this.pkAddLogLine(testRenderSaid);
        this.pkBatchNext(q);
    }

    /** What asking again said last (the tests). */
    static volatile String askedAgainSaid;

    /**
     * Sogni writes them, its first SogniChat run back: the requests whose answer is of no use (none, no **Character** section, or
     * empty once cleaned) asked once more in a run of their own; the good answers kept for after it. True when asked again.
     */
    boolean pkSogniAskAgain(Object[] wrote, pulsekit.JavaRun.Result made, String program) {
        if (wrote.length > 4 && wrote[4] instanceof Integer && ((Integer) wrote[4]).intValue() >= 1) return false;
        if (!(wrote[0] instanceof java.io.File)) return false;
        @SuppressWarnings("unchecked")
        java.util.Map<String, String[]> afters = wrote.length > 3 ? (java.util.Map<String, String[]>) wrote[3] : null;
        java.util.List<pulsekit.JavaRun.FileOut> answers = pulsekit.ChatFolder.answers(made.files);
        java.util.List<String> again = pulsekit.SogniWrites.unusable(answers, pulsekit.TextReady.setting(app.getFilesDir(), program), afters);
        if (again.isEmpty()) return false;
        java.io.File dir2 = pulsekit.SogniWrites.folder(new java.io.File(app.getFilesDir(), "sogni"));
        int n2 = pulsekit.SogniWrites.copyRequests((java.io.File) wrote[0], dir2, again);
        if (n2 == 0) return false;
        this.pkSogniWrites = new Object[] {dir2, Integer.valueOf(n2), wrote[2], afters, Integer.valueOf(1), pulsekit.SogniWrites.without(answers, again), wrote[1]};
        askedAgainSaid = pulsekit.SogniWrites.askedAgainSaid(n2);
        this.pkAddLogLine(askedAgainSaid);
        app.handler.post(() -> {
            app.programMenus.selectProgram("Java", "SogniChat.java");
            this.pkRunPyJav();
        });
        return true;
    }

    /** Renders asked while a batch ran: {label, text, program, row, value}, started one at a time once no batch is going. */
    static final java.util.List<String[]> pkRendersWaiting = new java.util.concurrent.CopyOnWriteArrayList<String[]>();
    static boolean pkRendersWatched;

    /** Looks every few seconds: no batch going, the next Render waiting started (its own batch: the rest wait for it). */
    void pkWatchRendersWaiting() {
        if (pkRendersWatched) return;
        pkRendersWatched = true;
        app.handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (pkRendersWaiting.isEmpty()) {
                    pkRendersWatched = false;
                    return;
                }
                if (pulsekit.BatchQueue.current() == null && !pkMultiRunning()) {
                    String[] r = pkRendersWaiting.remove(0);
                    pkRendersWatched = false;
                    pkTestRender(r[0], r[1], r[2], r[3], r[4]);
                    if (!pkRendersWaiting.isEmpty()) pkWatchRendersWaiting();
                    return;
                }
                app.handler.postDelayed(this, 3000);
            }
        }, 3000);
    }

    /** Clean up skin: SogniPedit run once on the picture with the cleanup prompt, in the background; Picture ready shows it. */
    void pkCleanUp(String name, String path, boolean people) {
        String target = "SogniPedit.java";
        this.pkEndStaleBatch(null);
        if (pulsekit.BatchQueue.current() != null) {
            this.pkSilentFailed(target, people ? "remove people" : "clean up", name, "a batch is running (it waits until that is over)");
            return;
        }
        String program = pulsekit.PyJavParams.programTextOf(app, target);
        if (program == null) {
            app.setNow("Clean up: " + target + " not found");
            return;
        }
        pulsekit.BatchQueue q = pulsekit.AutoRender.startCleanUp(target, pulsekit.ProgramParams.parse(program), pulsekit.PyJavParams.load(app, target), path, name, people);
        if (q == null) {
            app.setNow("Clean up: SogniPedit takes no picture here");
            return;
        }
        this.pkSilent(q);
        testRenderSaid = (people ? "Removing people from " : "Cleaning up ") + name + " with SogniPedit\u2026 (Picture ready shows it when it is made)";
        app.setNow(testRenderSaid);
        this.pkToast(testRenderSaid);
        this.pkAddLogLine(testRenderSaid);
        this.pkBatchNext(q);
    }

    /** SogniChat's saved Params: its Chaining list's chain (null: none), and whether the second autosend is on. */
    pulsekit.Chains.Chain pkChatChain() {
        return pulsekit.Chains.picked(PyJavParams.load(app, "SogniChat.java"));
    }

    /** Avatar_Randomizer's saved Params: its Use chain's chain (null: none). */
    pulsekit.Chains.Chain pkRandomChain() {
        return pulsekit.Chains.picked(PyJavParams.load(app, "Avatar_Randomizer.java"));
    }

    boolean pkSecondSend() {
        String saved = PyJavParams.load(app, "SogniChat.java");
        if (saved == null) return false;
        java.util.List<String> a = pulsekit.JavaRun.split(saved);
        return a.contains(pulsekit.AutoRender.AUTOSEND2) && a.contains(pulsekit.AutoRender.AUTOSEND_IMAGE);
    }

    /** Whether the batch's pictures are kept for what comes after it (a chain step, the second autosend). */
    boolean pkCollects(pulsekit.BatchQueue q) {
        if (q.chainName != null) return true;
        // Avatar_Randomizer's: kept for its Autosend image, and that batch's for its Secondary autosend.
        if (pulsekit.AutoRender.RANDOM_KIND.equals(q.kind)) return q.randomSend || this.pkRandomChain() != null;
        if (pulsekit.AutoRender.RANDOM_KIND1.equals(q.kind)) return q.randomSend2 || this.pkRandomChain() != null;
        if (pulsekit.AutoRender.RANDOM_KIND2.equals(q.kind)) return this.pkRandomChain() != null;
        if (pulsekit.AutoRender.KIND1.equals(q.kind)) return this.pkSecondSend() || this.pkChatChain() != null;
        if (pulsekit.AutoRender.KIND2.equals(q.kind)) return this.pkChatChain() != null;
        if (q.chatAuto || q.avatarRound) return !pulsekit.AutoRender.autosendImage && this.pkChatChain() != null;
        return !q.silent && !q.chained && pulsekit.Chains.picked(PyJavParams.load(app, q.program)) != null;
    }

    /** SogniChat's pictures waiting for its chain (Auto render without Autosend image: until its avatar round is over too). */
    static final java.util.List<String> CHAT_CHAIN_WAITING = new java.util.ArrayList<String>();
    /** How many pictures each batch put into CHAT_CHAIN_WAITING. */
    static final java.util.List<Integer> CHAT_CHAIN_BATCHES = new java.util.ArrayList<Integer>();
    /** What Chaining did last (the tests). */
    static volatile String chainingSaid = "";

    /** A batch over (not stopped): autosend 1 → autosend 2 → the chain picked; a chain's step → its next step. */
    /** Stop at usage for the batch started next (Avatar_Randomizer's render, then its autosends and chain steps). */
    int pkNextUsageStop;

    void pkAfterChain(pulsekit.BatchQueue q) {
        // Film scripts' Auto render the video: their pictures and scripts sent on once the batches going are over.
        if (!pulsekit.Logs.FILM_SEND.isEmpty()) app.handler.postDelayed(this::pkStartFilmVideos, 1500);
        this.pkNextUsageStop = q.usageStop;
        final java.util.List<String> pics = new java.util.ArrayList<String>(q.pictures);
        final pulsekit.BatchLog.Entry log = q.alsoLog != null ? q.alsoLog : q.log;
        // Avatar_Randomizer's render → its Autosend image → its Secondary autosend.
        // (Then its Use chain: the last pictures through the chain picked.)
        final pulsekit.Chains.Chain randomChain = q.kind != null && q.kind.startsWith(pulsekit.AutoRender.RANDOM_KIND) ? this.pkRandomChain() : null;
        if (pulsekit.AutoRender.RANDOM_KIND.equals(q.kind)) {
            final boolean then2 = q.randomSend2;
            if (q.randomSend && !pics.isEmpty()) app.handler.post(() -> this.pkStartRandomSend(pics, log, false, then2));
            else if (randomChain != null && !pics.isEmpty()) app.handler.post(() -> this.pkStartChainStep(randomChain, 0, pics, log));
            return;
        }
        if (pulsekit.AutoRender.RANDOM_KIND1.equals(q.kind)) {
            if (q.randomSend2 && !pics.isEmpty()) app.handler.post(() -> this.pkStartRandomSend(pics, log, true, false));
            else if (randomChain != null && !pics.isEmpty()) app.handler.post(() -> this.pkStartChainStep(randomChain, 0, pics, log));
            return;
        }
        if (pulsekit.AutoRender.RANDOM_KIND2.equals(q.kind)) {
            if (randomChain != null && !pics.isEmpty()) app.handler.post(() -> this.pkStartChainStep(randomChain, 0, pics, log));
            return;
        }
        if (pulsekit.AutoRender.KIND1.equals(q.kind)) {
            final pulsekit.Chains.Chain chat = this.pkChatChain();
            if (this.pkSecondSend() && !pics.isEmpty()) app.handler.post(() -> this.pkStartChatSend2(pics, log));
            else if (chat != null && !pics.isEmpty()) app.handler.post(() -> this.pkStartChainStep(chat, 0, pics, log));
            return;
        }
        if (pulsekit.AutoRender.KIND2.equals(q.kind)) {
            final pulsekit.Chains.Chain chat = this.pkChatChain();
            if (chat != null && !pics.isEmpty()) app.handler.post(() -> this.pkStartChainStep(chat, 0, pics, log));
            return;
        }
        if (q.chainName != null && q.chatPics != null) {
            // SogniChat_Chain: its answers to the next step, each with its picture(s).
            final pulsekit.Chains.Chain c = pulsekit.Chains.get(q.chainName);
            final int next = q.chainStep + 1;
            final java.util.Map<String, String> answers = new java.util.LinkedHashMap<String, String>();
            final java.util.List<String> withAnswers = new java.util.ArrayList<String>();
            for (java.util.Map.Entry<Integer, String> a : q.chatAnswers.entrySet()) {
                if (a.getKey() >= q.chatPics.size()) continue;
                for (String p : q.chatPics.get(a.getKey())) {
                    answers.put(new java.io.File(p).getName(), a.getValue());
                    withAnswers.add(p);
                }
            }
            // Group by word list (SogniChat's): the answers into the Send to program's groups of their words, off the screen's thread.
            if (!q.chatRaw && q.chatWordList != null && !q.chatWordList.isEmpty() && !q.chatAnswers.isEmpty()) {
                final java.util.List<String[]> named = new java.util.ArrayList<String[]>();
                for (java.util.Map.Entry<Integer, String> a : q.chatAnswers.entrySet()) {
                    if (a.getKey() >= q.chatPics.size() || q.chatPics.get(a.getKey()).isEmpty()) continue;
                    named.add(new String[] {new java.io.File(q.chatPics.get(a.getKey()).get(0)).getName().replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + ".txt", a.getValue()});
                }
                final String list = q.chatWordList, to = pulsekit.SogniSections.app(q.chatSendTo == null || q.chatSendTo.isEmpty() ? "SogniPadd.java" : q.chatSendTo.endsWith(".java") ? q.chatSendTo : q.chatSendTo + ".java");
                new Thread(() -> {
                    String said;
                    try {
                        said = pulsekit.Chains.groupAnswers(pulsekit.PromptVault.open(app.getFilesDir()), to, list, named);
                    } catch (Exception ex) {
                        said = "SogniChat_Chain: could not put the answers into the groups (" + ex.getMessage() + ")";
                    }
                    chainGroupSaid = said;
                    final String m = said;
                    if (m != null) app.runOnUiThread(() -> {
                        this.pkAddLogLine(m);
                        if (log != null) log.addAfter(m);
                    });
                }, "pulsekit-chain-groups").start();
            }
            if (c != null && next < c.steps.size() && !withAnswers.isEmpty()) app.handler.post(() -> {
                this.pkStepAnswers = answers;
                this.pkStartChainStep(c, next, withAnswers, log);
            });
            else {
                chainingSaid = pulsekit.Chains.TITLE + " \"" + q.chainName + "\": done (" + (q.chainStep + 1) + " of " + (c == null ? "?" : String.valueOf(c.steps.size())) + " steps, "
                    + q.chatAnswers.size() + (q.chatAnswers.size() == 1 ? " answer" : " answers") + " made last)";
                this.pkAddLogLine(chainingSaid);
                if (log != null) log.addAfter(chainingSaid);
            }
            return;
        }
        if (q.chainName != null) {
            final pulsekit.Chains.Chain c = pulsekit.Chains.get(q.chainName);
            final int next = q.chainStep + 1;
            // (Avatar_Thumbs: the pictures it was given go on, not its thumbnails.)
            final java.util.List<String> onward = q.passPics != null ? q.passPics : pics;
            if (c != null && next < c.steps.size() && !onward.isEmpty()) app.handler.post(() -> this.pkStartChainStep(c, next, onward, log));
            else {
                chainingSaid = pulsekit.Chains.TITLE + " \"" + q.chainName + "\": done (" + (q.chainStep + 1) + " of " + (c == null ? "?" : String.valueOf(c.steps.size())) + " steps, " + onward.size() + (onward.size() == 1 ? " picture" : " pictures") + (q.passPics != null ? " passed on" : " made last") + ")";
                this.pkAddLogLine(chainingSaid);
                if (log != null) log.addAfter(chainingSaid);
            }
            return;
        }
        if (q.chatAuto || q.avatarRound) {
            final pulsekit.Chains.Chain chat = this.pkChatChain();
            if (chat == null || pulsekit.AutoRender.autosendImage) return;
            int added = 0;
            for (String p : pics) if (!CHAT_CHAIN_WAITING.contains(p)) {
                CHAT_CHAIN_WAITING.add(p);
                added++;
            }
            if (added > 0) CHAT_CHAIN_BATCHES.add(Integer.valueOf(added));
            // The avatar round comes after this one: the chain waits for its pictures too.
            if (q.chatAuto && !q.avatarRound && pulsekit.AnswerParts.roundWaiting()) return;
            final java.util.List<String> all = new java.util.ArrayList<String>(CHAT_CHAIN_WAITING);
            final java.util.List<Integer> sizes = new java.util.ArrayList<Integer>(CHAT_CHAIN_BATCHES);
            CHAT_CHAIN_WAITING.clear();
            CHAT_CHAIN_BATCHES.clear();
            if (all.isEmpty()) return;
            // Pictures of many batches piled up: asked, not sent through the chain all at once.
            if (sizes.size() > PILE_BATCHES) {
                int n = 0;
                for (int k = sizes.size() - PILE_BATCHES; k < sizes.size(); k++) n += sizes.get(k).intValue();
                final java.util.List<String> recent = new java.util.ArrayList<String>(all.subList(Math.max(0, all.size() - n), all.size()));
                this.pkAddLogLine(pulsekit.Chains.TITLE + " \"" + chat.name + "\": " + all.size() + " pictures of " + sizes.size() + " batches waiting: asked before starting");
                pkPileAsk = new android.app.AlertDialog.Builder(app).setTitle(pulsekit.Chains.TITLE + " \"" + chat.name + "\"")
                    .setMessage(all.size() + " pictures of " + sizes.size() + " batches are waiting for the chain. Start it with them all, only the newest " + recent.size() + ", or none?")
                    .setPositiveButton("Newest " + recent.size(), (d, w) -> this.pkStartChainStep(chat, 0, recent, log))
                    .setNeutralButton("All " + all.size(), (d, w) -> this.pkStartChainStep(chat, 0, all, log))
                    .setNegativeButton("None", (d, w) -> this.pkAddLogLine(pulsekit.Chains.TITLE + ": " + all.size() + " waiting pictures not sent"))
                    .setCancelable(false).show();
                return;
            }
            app.handler.post(() -> this.pkStartChainStep(chat, 0, all, log));
            return;
        }
        if (q.silent || q.chained || pics.isEmpty()) return;
        final pulsekit.Chains.Chain own = pulsekit.Chains.picked(PyJavParams.load(app, q.program));
        if (own != null) app.handler.post(() -> this.pkStartChainStep(own, 0, pics, log));
    }

    /** Kept copies' paths as pictures to send: {name (as made), path, the batch log entry}. */
    static java.util.List<Object[]> pkPictures(java.util.List<String> paths, pulsekit.BatchLog.Entry log) {
        java.util.List<Object[]> out = new java.util.ArrayList<Object[]>();
        for (String p : paths) {
            String n = new java.io.File(p).getName().replaceFirst("^\\d{6,}-", "");
            out.add(new Object[] {n, p, log});
        }
        return out;
    }

    /** A program's source for a silent run: Pulsekit's own, else the one kept with its recent runs; null: none. */
    String pkSourceOf(String target) {
        String program = pulsekit.PyJavParams.programTextOf(app, target);
        if (program == null) {
            String kept = pulsekit.ProcessAsRef.keptSource(target, pulsekit.PyJavRecent.load(app.getFilesDir()));
            if (kept != null && kept.length() > 0) program = pulsekit.PyJavHints.programText(target, kept, null);
        }
        return program == null || program.isEmpty() ? null : program;
    }

    /** Step `step` of chain `c` on the pictures (its program's Params as they are); a step that cannot run is passed over. */
    void pkStartChainStep(pulsekit.Chains.Chain c, int step, java.util.List<String> pics, pulsekit.BatchLog.Entry log) {
        int stopAt = this.pkNextUsageStop;
        this.pkNextUsageStop = 0;
        this.pkStartChainStep(c, step, pics, log, stopAt);
    }

    /** As above, with the Stop at usage of the flow it is part of (0: none). */
    void pkStartChainStep(pulsekit.Chains.Chain c, int step, java.util.List<String> given, pulsekit.BatchLog.Entry log, int stopAt) {
        // (Each picture once: the same one many times was a pile of identical runs.)
        final java.util.List<String> pics = new java.util.ArrayList<String>(new java.util.LinkedHashSet<String>(given));
        if (step >= c.steps.size() || pics.isEmpty()) return;
        if (pulsekit.BatchQueue.current() != null || this.pkRunGoing()) {
            app.handler.postDelayed(() -> this.pkStartChainStep(c, step, pics, log, stopAt), 10000);
            return;
        }
        // SogniChat_Chain before it: each picture's answer, its prompt here (taken once).
        java.util.Map<String, String> answerOf = this.pkStepAnswers;
        this.pkStepAnswers = null;
        String target = c.steps.get(step);
        if (pulsekit.Chains.CHAT_STEP.equals(target)) {
            this.pkStartChatChainStep(c, step, pics, log, stopAt);
            return;
        }
        // SogniPedit_Random_Chain: SogniPedit on each picture (and its _alt twin), each with a random outfit for its prompt.
        if (pulsekit.RandomOutfit.STEP.equals(target)) {
            java.util.Map<String, String> random = this.pkRandomPrompts;
            this.pkRandomPrompts = null;
            if (random == null) {
                // SogniPedit_Random_Chain's own Params: its prompt, outfit groups and colours.
                final String rText = PyJavParams.load(app, pulsekit.RandomOutfit.STEP);
                final java.util.List<String> rOwn = pulsekit.JavaRun.split(rText == null ? "" : rText);
                final String stepLead = ChainingScreen.configured(app, c.name, step) ? app.getSharedPreferences(MainActivity.UI_PREFS, 0).getString(ChainingScreen.stepKey(c.name, step) + "-prompt", "") : "";
                final String lead = stepLead != null && !stepLead.trim().isEmpty() ? stepLead : pulsekit.ChatFolder.arg(rOwn, "--prompt");
                final boolean colors = !rOwn.contains("--no_colors");
                final String ownGroups = pulsekit.ChatFolder.arg(rOwn, "--outfit_groups");
                final String groupsOf = ownGroups != null && !ownGroups.trim().isEmpty() ? ownGroups
                    : pulsekit.ChatFolder.arg(pulsekit.JavaRun.split(PyJavParams.load(app, "SogniPedit.java") == null ? "" : PyJavParams.load(app, "SogniPedit.java")), pulsekit.RandomOutfit.GROUPS);
                new Thread(() -> {
                    java.util.List<String> names;
                    try {
                        names = pulsekit.RandomOutfit.groupNames(pulsekit.PromptVault.open(app.getFilesDir()), groupsOf);
                    } catch (Exception ex) {
                        names = new java.util.ArrayList<String>();
                    }
                    java.util.Map<String, String> made = new java.util.LinkedHashMap<String, String>();
                    java.util.Random r = new java.util.Random();
                    // (A picture and its _alt twin: one outfit.)
                    for (java.util.List<String> g : pulsekit.Chains.pairs(pics)) {
                        String p = pulsekit.RandomOutfit.withLead(lead, pulsekit.RandomOutfit.prompt(names, r, colors));
                        for (String f : g) made.put(new java.io.File(f).getName(), p);
                    }
                    app.runOnUiThread(() -> {
                        this.pkRandomPrompts = made;
                        this.pkStartChainStep(c, step, pics, log, stopAt);
                    });
                }, "pulsekit-random-outfit").start();
                return;
            }
            answerOf = random;
            target = "SogniPedit.java";
            randomOutfitSaid = random.isEmpty() ? null : random.values().iterator().next();
        }
        String program = this.pkSourceOf(target);
        // Avatar_Thumbs: once on all the pictures, the same pictures to the next step.
        if (program != null && pulsekit.Chains.passesOn(target)) {
            this.pkStartPassStep(c, step, pics, log, stopAt, target, program);
            return;
        }
        // The step's own settings (its Configure on the Chaining page): prompt, extra reference (Randomize), Variate, Output folder.
        String key = ChainingScreen.stepKey(c.name, step);
        boolean own = ChainingScreen.configured(app, c.name, step);
        String stepPrompt = own ? app.getSharedPreferences(MainActivity.UI_PREFS, 0).getString(key + "-prompt", "") : "";
        String[] ref = own ? PictureOffer.extraRef(app, key) : null;
        pulsekit.BatchQueue q = program == null ? null
            : pulsekit.Chains.startStep(c, step, pulsekit.ProgramParams.parse(program), PyJavParams.load(app, target), pkPictures(pics, log), pulsekit.PyJavHints.status(target, program, null),
                stepPrompt, ref == null ? null : ref[0], ref != null && "swap".equals(ref[1]), ref == null ? null : PictureOffer.refEach(app, key), own ? PictureOffer.altPromptOf(app, key) : null,
                own && PictureOffer.altMultiple(app, key), own && PictureOffer.pairsTicked(app, key));
        if (q != null && answerOf != null) {
            // Each run's prompt: SogniChat_Chain's answer for its picture.
            java.util.List<pulsekit.ProgramParams.Param> tps = pulsekit.ProgramParams.parse(program);
            for (int i = 0; i < q.params.size() && i < q.sentPictures.size(); i++) {
                String a = answerOf.get(new java.io.File(q.sentPictures.get(i)).getName());
                if (a != null) q.params.set(i, pulsekit.Chains.withPrompt(tps, q.params.get(i), a));
            }
        }
        // A program of a prompt only (SogniPadd) after SogniChat_Chain: one run for each answer, the answer its prompt.
        if (q == null && answerOf != null && program != null) {
            java.util.List<pulsekit.ProgramParams.Param> tps = pulsekit.ProgramParams.parse(program);
            String saved = PyJavParams.load(app, target);
            java.util.List<String> params = new java.util.ArrayList<String>(), labels = new java.util.ArrayList<String>();
            java.util.Set<String> seen = new java.util.LinkedHashSet<String>();
            for (java.util.Map.Entry<String, String> e : answerOf.entrySet()) {
                if (!seen.add(e.getValue())) continue;
                params.add(pulsekit.Chains.withPrompt(tps, saved, e.getValue()));
                labels.add(e.getKey());
            }
            q = pulsekit.BatchQueue.files(target, tps, params, labels, labels, null);
            if (q != null) {
                q.kind = "chain: " + c.name;
                q.chainName = c.name;
                q.chainStep = step;
                q.noShow = true;
                String suffix = "_" + pulsekit.SogniSections.app(target).replaceAll("[^A-Za-z0-9]+", "");
                for (String l : labels) q.outNames.add(l.replaceFirst("^\\d{6,}-", "").replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + suffix);
            }
        }
        if (q != null && own) PictureOffer.outdirInto(app, key, q);
        if (q == null) {
            chainingSaid = pulsekit.Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " (" + pulsekit.SogniSections.app(target) + ") passed over: "
                + (program == null ? "its source was not found" : "it takes none of these files (a picture program takes pictures, a video program clips)");
            this.pkAddLogLine(chainingSaid);
            if (log != null) log.addAfter(chainingSaid);
            if (step + 1 < c.steps.size()) this.pkStartChainStep(c, step + 1, pics, log, stopAt);
            return;
        }
        q.usageStop = stopAt;
        q.alsoLog = log;
        q.collect = true;
        chainingSaid = pulsekit.Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " of " + c.steps.size() + ", " + pulsekit.SogniSections.app(target) + " on " + pics.size()
            + (pics.size() == 1 ? " picture" : " pictures");
        this.pkAddLogLine(chainingSaid);
        this.pkBatchNext(q);
    }

    /**
     * A step that passes its pictures on (Avatar_Thumbs): its program once, on a list of all the pictures (its own Params,
     * its Output folder when the step has one); the next step gets the same pictures (pkAfterChain).
     */
    void pkStartPassStep(pulsekit.Chains.Chain c, int step, java.util.List<String> pics, pulsekit.BatchLog.Entry log, int stopAt, String target, String program) {
        java.io.File list = new java.io.File(new java.io.File(app.getCacheDir(), "chain-lists"), "step-" + System.currentTimeMillis() + ".txt");
        try {
            list.getParentFile().mkdirs();
            java.nio.file.Files.write(list.toPath(), (String.join("\n", pics) + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ex) {
            chainingSaid = pulsekit.Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " (" + pulsekit.SogniSections.app(target) + ") passed over: its list could not be written";
            this.pkAddLogLine(chainingSaid);
            if (step + 1 < c.steps.size()) this.pkStartChainStep(c, step + 1, pics, log, stopAt);
            return;
        }
        java.util.List<pulsekit.ProgramParams.Param> ps = pulsekit.ProgramParams.parse(program);
        String label = pics.size() + (pics.size() == 1 ? " picture" : " pictures");
        pulsekit.BatchQueue q = pulsekit.BatchQueue.files(target, ps, java.util.Collections.singletonList(pulsekit.Chains.listParams(ps, PyJavParams.load(app, target), list.getAbsolutePath())),
            java.util.Collections.singletonList(label), java.util.Collections.singletonList(label), null);
        if (q == null) return;
        q.passPics = new java.util.ArrayList<String>(pics);
        q.kind = "chain: " + c.name;
        q.chainName = c.name;
        q.chainStep = step;
        q.silent = true;
        q.noShow = true;
        q.usageStop = stopAt;
        q.alsoLog = log;
        String key = ChainingScreen.stepKey(c.name, step);
        if (ChainingScreen.configured(app, c.name, step)) PictureOffer.outdirInto(app, key, q);
        chainingSaid = pulsekit.Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " of " + c.steps.size() + ", " + pulsekit.SogniSections.app(target) + " on " + label
            + " (the same pictures go on to the next step)";
        this.pkAddLogLine(chainingSaid);
        this.pkBatchNext(q);
    }

    /** SogniPedit_Random_Chain's first prompt last (the tests). */
    static volatile String randomOutfitSaid;
    /** What SogniChat_Chain's word list groups said last (the tests). */
    static volatile String chainGroupSaid;
    /** SogniPedit_Random_Chain's prompts, made off the screen's thread, by picture name (taken by pkStartChainStep). */
    java.util.Map<String, String> pkRandomPrompts;

    /** SogniChat_Chain's answers for the next step, by its pictures' names (taken by pkStartChainStep). */
    java.util.Map<String, String> pkStepAnswers;

    /**
     * SogniChat_Chain: SogniChat asked about the pictures (a picture and its "_alt" twin in one question), with the step's
     * prompt (else SogniChat's own) and SogniChat's model; each answer is kept for the next step (pkAfterChain).
     */
    void pkStartChatChainStep(pulsekit.Chains.Chain c, int step, java.util.List<String> pics, pulsekit.BatchLog.Entry log, int stopAt) {
        String chat = this.pkSourceOf("SogniChat.java");
        if (chat == null) {
            chainingSaid = pulsekit.Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " (SogniChat_Chain) passed over: SogniChat's source was not found";
            this.pkAddLogLine(chainingSaid);
            if (log != null) log.addAfter(chainingSaid);
            return;
        }
        String key = ChainingScreen.stepKey(c.name, step);
        String stepPrompt = ChainingScreen.configured(app, c.name, step) ? app.getSharedPreferences(MainActivity.UI_PREFS, 0).getString(key + "-prompt", "") : "";
        java.util.List<String> saved = pulsekit.JavaRun.split(PyJavParams.load(app, "SogniChat.java") == null ? "" : PyJavParams.load(app, "SogniChat.java"));
        // SogniChat_Chain's own Params (its prompt, model, Exclude words, groups); empty ones: SogniChat's.
        String ownText = PyJavParams.load(app, pulsekit.Chains.CHAT_STEP);
        java.util.List<String> own = pulsekit.JavaRun.split(ownText == null ? "" : ownText);
        String ownPrompt = pulsekit.ChatFolder.arg(own, "--prompt"), ownModel = pulsekit.ChatFolder.arg(own, "--model");
        String prompt = stepPrompt != null && !stepPrompt.trim().isEmpty() ? stepPrompt : ownPrompt != null && !ownPrompt.trim().isEmpty() ? ownPrompt : pulsekit.ChatFolder.arg(saved, "--prompt");
        String model = ownModel != null && !ownModel.trim().isEmpty() ? ownModel : pulsekit.ChatFolder.arg(saved, "--model");
        boolean noFilter = saved.contains("--no_filter");
        java.util.List<java.util.List<String>> groups = pulsekit.Chains.pairs(pics);
        java.util.List<String> params = new java.util.ArrayList<String>(), labels = new java.util.ArrayList<String>();
        for (java.util.List<String> g : groups) {
            params.add(pulsekit.Chains.chatParams(prompt, model, noFilter, g));
            StringBuilder l = new StringBuilder();
            for (String f : g) l.append(l.length() == 0 ? "" : " + ").append(new java.io.File(f).getName());
            labels.add(l.toString());
        }
        pulsekit.BatchQueue q = pulsekit.BatchQueue.files("SogniChat.java", pulsekit.ProgramParams.parse(chat), params, labels, labels, null);
        if (q == null) return;
        q.chatPics = groups;
        // SogniChat's Params: its answers as they are, or cleaned and into the Send to program's groups of the word list's words.
        // (Exclude words: ticked unless its Params were saved without it.)
        q.chatRaw = ownText != null && !own.contains("--exclude_words");
        q.chatWordList = own.contains("--to_groups") ? pulsekit.ChatFolder.arg(own, "--word_list") : null;
        q.chatSendTo = pulsekit.ChatFolder.arg(own, "--to_program");
        q.kind = "chain: " + c.name;
        q.chainName = c.name;
        q.chainStep = step;
        q.silent = true;
        q.noShow = true;
        q.usageStop = stopAt;
        q.alsoLog = log;
        chainingSaid = pulsekit.Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " of " + c.steps.size() + ", SogniChat_Chain on " + pics.size()
            + (pics.size() == 1 ? " file" : " files") + " (" + groups.size() + (groups.size() == 1 ? " question" : " questions") + ")";
        this.pkAddLogLine(chainingSaid);
        this.pkBatchNext(q);
    }

    /** What Avatar_Randomizer's autosend said last (the tests). */
    static volatile String randomSendSaid;

    /**
     * Avatar_Randomizer's Autosend image (second: its Secondary autosend): the pictures sent on to the program and prompt in its
     * own Configure, as SogniChat's are (results <picture>_autosend, <picture>_autosend2).
     */
    void pkStartRandomSend(java.util.List<String> pics, pulsekit.BatchLog.Entry log, boolean second, boolean then2) {
        if (pulsekit.BatchQueue.current() != null || this.pkRunGoing()) {
            app.handler.postDelayed(() -> this.pkStartRandomSend(pics, log, second, then2), 10000);
            return;
        }
        android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        String key = second ? PictureOffer.RANDOM_SEND2_KEY : PictureOffer.RANDOM_SEND_KEY;
        String target = prefs.getString(key, "");
        String prompt = prefs.getString(second ? PictureOffer.RANDOM_SEND2_PROMPT_KEY : PictureOffer.RANDOM_SEND_PROMPT_KEY, "");
        String kind = second ? "secondary autosend" : "autosend image";
        String what = pics.size() + (pics.size() == 1 ? " picture" : " pictures");
        if (target.isEmpty()) {
            randomSendSaid = "no program set";
            this.pkSilentFailed("Avatar_Randomizer.java", kind, what, "no program set (" + (second ? "Secondary autosend" : "Autosend image") + "'s Configure in Avatar_Randomizer's Params)");
            return;
        }
        String program = this.pkSourceOf(target);
        java.util.List<Object[]> list = pkPictures(pics, log);
        String[] ref = PictureOffer.extraRef(app, key);
        pulsekit.BatchQueue q = program == null ? null : pulsekit.AutoRender.startSendAll(target, pulsekit.ProgramParams.parse(program), pulsekit.PyJavParams.load(app, target), list, prompt,
            pulsekit.PyJavHints.status(target, program, null), ref == null ? null : ref[0], ref != null && "swap".equals(ref[1]), false, ref == null ? null : PictureOffer.refEach(app, key), PictureOffer.altPromptOf(app, key), null, PictureOffer.altMultiple(app, key),
            second && PictureOffer.pairsActive(app, key, PictureOffer.RANDOM_SEND_KEY));
        if (q == null) {
            randomSendSaid = "not started";
            this.pkSilentFailed(target, kind, what, program == null ? target + "'s source was not found" : target + " takes no picture");
            return;
        }
        q.kind = second ? pulsekit.AutoRender.RANDOM_KIND2 : pulsekit.AutoRender.RANDOM_KIND1;
        q.usageStop = this.pkNextUsageStop;
        q.randomSend2 = then2;
        q.collect = then2;
        if (second) {
            // (One for each run: with Multiple, a picture's second run "_alt", for a chain step's Process both output videos.)
            java.util.List<String> names = pulsekit.AutoRender.secondNames(q, new java.util.ArrayList<Integer>(pulsekit.AutoRender.ALT_RUNS));
            q.outNames.clear();
            q.outNames.addAll(names);
        }
        q.notes.add("Avatar_Randomizer's " + (second ? "Secondary autosend: the autosend's" : "Autosend image: the rendered") + " pictures sent on to " + target);
        PictureOffer.outdirInto(app, key, q);
        q.alsoLog = log;
        randomSendSaid = "Avatar_Randomizer's " + (second ? "Secondary autosend" : "Autosend image") + ": " + what + " to " + target;
        this.pkAddLogLine(randomSendSaid);
        this.pkBatchNext(q);
    }

    /** Secondary autosend: the first autosend's pictures sent on to the program set in its own Configure (results <picture>_autosend2). */
    void pkStartChatSend2(java.util.List<String> pics, pulsekit.BatchLog.Entry log) {
        if (pulsekit.BatchQueue.current() != null || this.pkRunGoing()) {
            app.handler.postDelayed(() -> this.pkStartChatSend2(pics, log), 10000);
            return;
        }
        android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        String target = prefs.getString(PictureOffer.CHAT_SEND2_KEY, "");
        String prompt = prefs.getString(PictureOffer.CHAT_SEND2_PROMPT_KEY, "");
        String what = pics.size() + (pics.size() == 1 ? " picture" : " pictures");
        final pulsekit.Chains.Chain chat = this.pkChatChain();
        if (target.isEmpty()) {
            this.pkSilentFailed("SogniChat.java", "secondary autosend", what, "no program set (Secondary autosend's Configure in SogniChat's Params)");
            if (chat != null) this.pkStartChainStep(chat, 0, pics, log);
            return;
        }
        String program = this.pkSourceOf(target);
        java.util.List<Object[]> list = pkPictures(pics, log);
        String[] ref = PictureOffer.extraRef(app, PictureOffer.CHAT_SEND2_KEY);
        pulsekit.BatchQueue q = program == null ? null : pulsekit.AutoRender.startSendAll(target, pulsekit.ProgramParams.parse(program), pulsekit.PyJavParams.load(app, target), list, prompt,
            pulsekit.PyJavHints.status(target, program, null), ref == null ? null : ref[0], ref != null && "swap".equals(ref[1]), false, ref == null ? null : PictureOffer.refEach(app, PictureOffer.CHAT_SEND2_KEY), PictureOffer.altPromptOf(app, PictureOffer.CHAT_SEND2_KEY), null, PictureOffer.altMultiple(app, PictureOffer.CHAT_SEND2_KEY),
            PictureOffer.pairsActive(app, PictureOffer.CHAT_SEND2_KEY, PictureOffer.CHAT_SEND_KEY));
        if (q == null) {
            this.pkSilentFailed(target, "secondary autosend", what, program == null ? target + "'s source was not found" : target + " takes no picture");
            if (chat != null) this.pkStartChainStep(chat, 0, pics, log);
            return;
        }
        q.kind = pulsekit.AutoRender.KIND2;
        java.util.List<String> names = pulsekit.AutoRender.secondNames(q, new java.util.ArrayList<Integer>(pulsekit.AutoRender.ALT_RUNS));
        q.outNames.clear();
        q.outNames.addAll(names);
        q.notes.add("Secondary autosend: the first autosend's pictures sent on to " + target);
        PictureOffer.outdirInto(app, PictureOffer.CHAT_SEND2_KEY, q);
        q.alsoLog = log;
        this.pkAddLogLine("Secondary autosend: " + what + " to " + target);
        this.pkBatchNext(q);
    }

    /** A crop's Upscale (Picture ready, Autosend's reference): ImageUpscaler once on it, off the screen; Picture ready shows what it made. */
    void pkUpscale(String name, String path) {
        String target = "ImageUpscaler.java";
        this.pkEndStaleBatch(null);
        if (pulsekit.BatchQueue.current() != null) {
            this.pkSilentFailed(target, "upscale", name, "a batch is running (Upscale waits until it is over)");
            return;
        }
        String program = pulsekit.PyJavParams.programTextOf(app, target);
        if (program == null) {
            this.pkSilentFailed(target, "upscale", name, target + " not found");
            return;
        }
        pulsekit.BatchQueue q = pulsekit.AutoRender.startSend(target, pulsekit.ProgramParams.parse(program), pulsekit.PyJavParams.load(app, target), path, name, "", pulsekit.PyJavHints.status(target, program, null));
        if (q == null) {
            this.pkSilentFailed(target, "upscale", name, "ImageUpscaler takes no picture here");
            return;
        }
        q.silent = true;
        q.kind = "upscale";
        q.outNames.clear();
        q.outNames.add(name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + "_upscaled");
        this.pkSilent(q);
        testRenderSaid = "Upscaling " + name + " with ImageUpscaler\u2026 (Picture ready shows it when it is made)";
        app.setNow(testRenderSaid);
        this.pkToast(testRenderSaid);
        this.pkAddLogLine(testRenderSaid);
        this.pkBatchNext(q);
    }

    /** Edit (Image preview): SogniPedit once on the picture with `prompt`, off the screen; Picture ready shows it and asks to replace the picture at `where`. */
    void pkEdit(String name, String path, String prompt, String where) {
        String target = "SogniPedit.java";
        this.pkEndStaleBatch(null);
        if (pulsekit.BatchQueue.current() != null) {
            this.pkSilentFailed(target, "edit", name, "a batch is running (Edit waits until it is over)");
            return;
        }
        String program = pulsekit.PyJavParams.programTextOf(app, target);
        if (program == null) {
            this.pkSilentFailed(target, "edit", name, target + " not found");
            return;
        }
        pulsekit.BatchQueue q = pulsekit.AutoRender.startEdit(target, pulsekit.ProgramParams.parse(program), pulsekit.PyJavParams.load(app, target), path, name, prompt);
        if (q == null) {
            this.pkSilentFailed(target, "edit", name, "no prompt, or SogniPedit takes no picture here");
            return;
        }
        q.replaces = where;
        q.replacesName = name;
        this.pkSilent(q);
        testRenderSaid = "Editing " + name + " with SogniPedit\u2026 (Picture ready shows it when it is made)";
        app.setNow(testRenderSaid);
        this.pkToast(testRenderSaid);
        this.pkAddLogLine(testRenderSaid);
        this.pkBatchNext(q);
    }

    /** A silent run (Render, Clean up): the program open now is put back on the screen when it is over. */
    void pkSilent(pulsekit.BatchQueue q) {
        // (The program is set quietly when its run starts: pkBatchNext.)
    }

    /** Autosend (Picture ready): `target` once on the picture with `prompt`, off the screen; Picture or Video ready shows what it made. */
    void pkAutosend(String target, String name, String path, String prompt) {
        this.pkEndStaleBatch(null);
        if (pulsekit.BatchQueue.current() != null) {
            this.pkSilentFailed(target, "autosend", name, "a batch is running (Autosend waits until it is over)");
            return;
        }
        String program = pulsekit.PyJavParams.programTextOf(app, target);
        // Not one of Pulsekit's own: the source kept with its recent runs.
        if (program == null) {
            String kept = pulsekit.ProcessAsRef.keptSource(target, pulsekit.PyJavRecent.load(app.getFilesDir()));
            if (kept != null && kept.length() > 0) program = pulsekit.PyJavHints.programText(target, kept, null);
        }
        if (program == null || program.isEmpty()) {
            this.pkSilentFailed(target, "autosend", name, target + "'s source was not found");
            return;
        }
        String usage = pulsekit.PyJavHints.status(target, program, null);
        String[] ref = PictureOffer.extraRef(app, PictureOffer.AUTOSEND_KEY);
        // Randomize: a random picture from where the file was picked, instead of it.
        java.util.function.Supplier<String> each = ref == null ? null : PictureOffer.refEach(app, PictureOffer.AUTOSEND_KEY);
        String own = each == null ? null : each.get();
        if (ref != null && own != null) ref[0] = own;
        // Variate: the alternative prompt at random, then without the extra reference.
        String alt = PictureOffer.altPromptOf(app, PictureOffer.AUTOSEND_KEY);
        final boolean both = alt != null && PictureOffer.altMultiple(app, PictureOffer.AUTOSEND_KEY);
        if (alt != null && !both && new java.util.Random().nextBoolean()) {
            prompt = alt;
            ref = null;
            this.pkAddLogLine("Variate: the alternative prompt (no extra reference)");
        }
        pulsekit.BatchQueue q = pulsekit.AutoRender.startSend(target, pulsekit.ProgramParams.parse(program), pulsekit.PyJavParams.load(app, target), path, name, prompt, usage,
            ref == null ? null : ref[0], ref != null && "swap".equals(ref[1]));
        if (q == null) {
            this.pkSilentFailed(target, "autosend", name, target + " takes no picture (no picture row, and its first argument is not a picture)");
            return;
        }
        // Variate's Multiple: then again with the alternative prompt.
        if (both && pulsekit.AutoRender.addAltRun(q, target, pulsekit.ProgramParams.parse(program), pulsekit.PyJavParams.load(app, target), path, name, alt)) this.pkAddLogLine("Variate (Multiple): " + name + " then with the alternative prompt");
        testRenderSaid = "Sending " + name + " to " + target + "\u2026 (it shows what it made when it is ready)";
        app.setNow(testRenderSaid);
        this.pkToast(testRenderSaid);
        this.pkAddLogLine(testRenderSaid);
        this.pkBatchNext(q);
    }

    /** A batch whose prompt sheets are stored without Save prompt's question: Avatar_Randomizer's Auto render, its autosends, its film videos. */
    static boolean pkAutoSheets(String kind) {
        return kind != null && (kind.startsWith(pulsekit.AutoRender.RANDOM_KIND) || pulsekit.AutoRender.FILM_KIND.equals(kind));
    }

    /** What Auto render the video did last (the tests). */
    static volatile String filmVideoSaid;
    boolean pkFilmVideoWaiting;

    /** Film scripts' Auto render the video: each picture and its script to the program picked (one batch for each program), off the screen. */
    void pkStartFilmVideos() {
        if (pulsekit.Logs.FILM_SEND.isEmpty()) return;
        // Another batch or run going (the avatars' autosends, a chain): tried again in a while.
        if (pulsekit.BatchQueue.current() != null || this.pkRunGoing()) {
            if (!pkFilmVideoWaiting) this.pkAddLogLine("Film scripts: their videos wait for the run going to finish (" + pulsekit.Logs.FILM_SEND.size() + ")");
            pkFilmVideoWaiting = true;
            app.handler.postDelayed(this::pkStartFilmVideos, 10000);
            return;
        }
        pkFilmVideoWaiting = false;
        // (The videos' first frames as their thumbnails in the film entries.)
        if (pulsekit.AvatarDb.thumbMaker == null) pulsekit.AvatarDb.thumbMaker = path -> Thumbs.thumb(path, 256);
        java.util.List<String[]> sends = pulsekit.Logs.takeFilmSends();
        if (sends.isEmpty()) return;
        String target = sends.get(0)[0];
        String what = sends.size() + (sends.size() == 1 ? " film script" : " film scripts");
        String program = pulsekit.PyJavParams.programTextOf(app, target);
        if (program == null) {
            String kept = pulsekit.ProcessAsRef.keptSource(target, pulsekit.PyJavRecent.load(app.getFilesDir()));
            if (kept != null && kept.length() > 0) program = pulsekit.PyJavHints.programText(target, kept, null);
        }
        if (program == null || program.isEmpty()) {
            filmVideoSaid = target + "'s source was not found";
            this.pkSilentFailed(target, "film video", what, filmVideoSaid);
            return;
        }
        java.util.List<String[]> runs = new java.util.ArrayList<String[]>();
        for (String[] s : sends) runs.add(new String[] {s[1], s[2], s[3]});
        pulsekit.BatchQueue q = pulsekit.AutoRender.startFilmSend(target, pulsekit.ProgramParams.parse(program), pulsekit.PyJavParams.load(app, target), runs, pulsekit.PyJavHints.status(target, program, null));
        if (q == null) {
            filmVideoSaid = target + " takes no picture";
            this.pkSilentFailed(target, "film video", what, filmVideoSaid);
            return;
        }
        filmVideoSaid = "Film scripts: " + what + " with their pictures to " + pulsekit.SogniSections.app(target) + " (each video linked to its script)";
        // The pictures that got no video, and why: at the top of the batch log (its run count is the videos made).
        java.util.List<String> missed = pulsekit.Logs.takeFilmMisses();
        if (!missed.isEmpty()) {
            String head = "Film scripts: " + sends.size() + (sends.size() == 1 ? " video" : " videos") + " for " + (sends.size() + missed.size()) + " pictures; "
                + missed.size() + " got no video:";
            q.notes.add(0, head + "\n  " + String.join("\n  ", missed));
            this.pkAddLogLine(head + " " + String.join("; ", missed));
            filmVideoSaid += "; " + missed.size() + " without a video";
        }
        this.pkAddLogLine(filmVideoSaid);
        this.pkToast(filmVideoSaid);
        this.pkBatchNext(q);
    }

    /** Autosend image: the pictures SogniChat's auto render made, one silent batch to the program and prompt in Configure. */
    void pkStartChatSend() {
        if (pulsekit.AutoRender.SEND_WAITING.isEmpty()) return;
        // Something still running (SogniChat, another batch): tried again in a while, not given up.
        if (pulsekit.BatchQueue.current() != null || this.pkRunGoing()) {
            if (!pkChatSendWaiting) this.pkAddLogLine("Autosend image: waiting for the run going to finish (" + pulsekit.AutoRender.SEND_WAITING.size() + " pictures)");
            pkChatSendWaiting = true;
            app.handler.postDelayed(this::pkStartChatSend, 10000);
            return;
        }
        pkChatSendWaiting = false;
        // Switched off in SogniChat's Params while the batch went on: not sent.
        String chatSaved = PyJavParams.load(app, "SogniChat.java");
        if (chatSaved != null && !pulsekit.JavaRun.split(chatSaved).contains(pulsekit.AutoRender.AUTOSEND_IMAGE)) {
            int n = pulsekit.AutoRender.takeWaiting().size();
            pulsekit.AutoRender.autosendImage = false;
            this.pkAddLogLine("Autosend image is off now (SogniChat's Params): " + n + (n == 1 ? " picture" : " pictures") + " not sent");
            return;
        }
        java.util.List<Object[]> pics = pulsekit.AutoRender.takeWaiting();
        // Pictures of many batches piled up (the send waited while batch after batch ran): asked, not sent all at once.
        java.util.LinkedHashSet<Object> from = new java.util.LinkedHashSet<Object>();
        for (Object[] p : pics) from.add(p.length > 2 && p[2] != null ? p[2] : "");
        if (from.size() > PILE_BATCHES) {
            java.util.List<Object> order = new java.util.ArrayList<Object>(from);
            final java.util.Set<Object> newest = new java.util.HashSet<Object>(order.subList(order.size() - PILE_BATCHES, order.size()));
            final java.util.List<Object[]> recent = new java.util.ArrayList<Object[]>();
            for (Object[] p : pics) if (newest.contains(p.length > 2 && p[2] != null ? p[2] : "")) recent.add(p);
            final java.util.List<Object[]> all = pics;
            String to = app.getSharedPreferences(MainActivity.UI_PREFS, 0).getString(PictureOffer.CHAT_SEND_KEY, "");
            this.pkAddLogLine("Autosend image: " + all.size() + " pictures of " + from.size() + " batches waiting: asked before sending");
            pkPileAsk = new android.app.AlertDialog.Builder(app).setTitle("Autosend image")
                .setMessage(all.size() + " pictures of " + from.size() + " batches are waiting to be sent to " + pulsekit.SogniSections.app(to)
                    + " (each send waited while another batch ran). Send them all, only the newest " + recent.size() + ", or none?")
                .setPositiveButton("Newest " + recent.size(), (d, w) -> this.pkSendChatPics(recent))
                .setNeutralButton("All " + all.size(), (d, w) -> this.pkSendChatPics(all))
                .setNegativeButton("None", (d, w) -> this.pkAddLogLine("Autosend image: " + all.size() + " waiting pictures not sent"))
                .setCancelable(false).show();
            return;
        }
        this.pkSendChatPics(pics);
    }

    /** More batches than this (a SogniChat batch and its avatar round) piled up for one send or chain: asked first. */
    static final int PILE_BATCHES = 2;
    /** The question shown last (the tests). */
    static android.app.AlertDialog pkPileAsk;

    void pkSendChatPics(java.util.List<Object[]> pics) {
        android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        String target = prefs.getString(PictureOffer.CHAT_SEND_KEY, "");
        String prompt = prefs.getString(PictureOffer.CHAT_SEND_PROMPT_KEY, "");
        String what = pics.size() + (pics.size() == 1 ? " picture" : " pictures");
        if (target.isEmpty()) {
            this.pkSilentFailed("SogniChat.java", "autosend image", what, "no program set (Autosend image's Configure in SogniChat's Params)");
            return;
        }
        String program = pulsekit.PyJavParams.programTextOf(app, target);
        if (program == null) {
            String kept = pulsekit.ProcessAsRef.keptSource(target, pulsekit.PyJavRecent.load(app.getFilesDir()));
            if (kept != null && kept.length() > 0) program = pulsekit.PyJavHints.programText(target, kept, null);
        }
        if (program == null || program.isEmpty()) {
            this.pkSilentFailed(target, "autosend image", what, target + "'s source was not found");
            return;
        }
        String[] ref = PictureOffer.extraRef(app, PictureOffer.CHAT_SEND_KEY);
        pulsekit.BatchQueue q = pulsekit.AutoRender.startSendAll(target, pulsekit.ProgramParams.parse(program), pulsekit.PyJavParams.load(app, target), pics, prompt, pulsekit.PyJavHints.status(target, program, null),
            ref == null ? null : ref[0], ref != null && "swap".equals(ref[1]), false, ref == null ? null : PictureOffer.refEach(app, PictureOffer.CHAT_SEND_KEY), PictureOffer.altPromptOf(app, PictureOffer.CHAT_SEND_KEY), null, PictureOffer.altMultiple(app, PictureOffer.CHAT_SEND_KEY));
        if (q == null) {
            this.pkSilentFailed(target, "autosend image", what, target + " takes no picture");
            return;
        }
        PictureOffer.outdirInto(app, PictureOffer.CHAT_SEND_KEY, q);
        this.pkAddLogLine("Autosend image: " + what + " to " + target);
        this.pkBatchNext(q);
    }

    /** Whether two pictures look the same (shrunk to 32 x 32: their pixels differ by under 3 in 255 on average). */
    static boolean pkSamePicture(String a, String b) {
        try {
            android.graphics.Bitmap x = pkTiny(a), y = pkTiny(b);
            if (x == null || y == null) return false;
            long diff = 0;
            for (int i = 0; i < 32; i++) for (int j = 0; j < 32; j++) {
                int p = x.getPixel(i, j), q = y.getPixel(i, j);
                diff += Math.abs(((p >> 16) & 255) - ((q >> 16) & 255)) + Math.abs(((p >> 8) & 255) - ((q >> 8) & 255)) + Math.abs((p & 255) - (q & 255));
            }
            return diff / (32.0 * 32 * 3) < 3;
        } catch (Throwable ex) {
            return false;
        }
    }

    static android.graphics.Bitmap pkTiny(String path) {
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeFile(path, o);
        if (o.outWidth <= 0) return null;
        int sample = 1;
        while (o.outWidth / (sample * 2) >= 64 && o.outHeight / (sample * 2) >= 64) sample *= 2;
        o = new android.graphics.BitmapFactory.Options();
        o.inSampleSize = sample;
        android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(path, o);
        return b == null ? null : android.graphics.Bitmap.createScaledBitmap(b, 32, 32, true);
    }

    /** Autosend image is waiting for a run to finish (said once). */
    boolean pkChatSendWaiting;

    /** What a silent run's end said last (stopped, failed), or null (the tests). */
    static volatile String silentSaid;

    /** A line said where it is seen (the status line is under the dialog the button was in). */
    void pkToast(String said) {
        try {
            android.widget.Toast.makeText(app, said, 1).show();
        } catch (Exception ignored) {
            // the status line and the log have it
        }
    }

    /** A silent run that could not start: said, and a batch log entry of its own (failed, and why). */
    void pkSilentFailed(String program, String kind, String name, String why) {
        // (No video coming: a film script's entry is not opened again when some later Video ready closes.)
        ReadyBack.afterVideoClose = null;
        ReadyBack.onVideoMade = null;
        String said = pulsekit.SogniSections.app(program) + " " + kind + ": " + name + " not run: " + why;
        app.setNow(said);
        // (Said where it is seen too: the status line is under the dialog the button was in.)
        try {
            android.widget.Toast.makeText(app, said, 1).show();
        } catch (Exception ignored) {
            // the log has it
        }
        this.pkAddLogLine(said);
        try {
            pulsekit.BatchLog.Entry e = pulsekit.BatchLog.begin(pulsekit.SogniSections.app(program) + ": " + kind + " (1 run)", java.util.Collections.singletonList(name), java.util.Collections.singletonList("Program: " + program));
            e.run(0, pulsekit.BatchLog.FAILED, why);
            e.state("failed: not started (" + why + ")", true);
        } catch (Exception ignored) {
            // the status line has it
        }
    }

    /** A silent run's program set without showing it (once; put back when the batch is over). */
    boolean pkQuiet(pulsekit.BatchQueue q, String program) {
        if (!q.silent || !program.equals(q.program)) return false;
        try {
            String kind = program.toLowerCase().endsWith(".py") ? "Python" : "Java";
            Object[] menus = app.programMenus.quietSelect(kind, program, pulsekit.ProcessAsRef.keptSource(program, pulsekit.PyJavRecent.load(app.getFilesDir())));
            if (q.quietWas == null) q.quietWas = new Object[] {menus, this.pkHintFull, this.pkPyInputToken, this.pkPyInputPath, this.pkPyOutputPath};
            // Its own usage (the input and output it takes), not the one of the program shown.
            String hint = pulsekit.PyJavHints.status(program, app.programMenus.runSource, app.pkPyBytes);
            this.pkHintFull = hint;
            this.pkPyInputToken = pulsekit.PyJavHints.firstInput(hint);
            this.pkPyInputPath = q.inputNow();
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    /** The program shown before a silent run, and its usage and input, set again. */
    void pkQuietBack(Object state) {
        if (!(state instanceof Object[])) return;
        Object[] was = (Object[]) state;
        app.programMenus.quietBack((Object[]) was[0]);
        this.pkHintFull = (String) was[1];
        this.pkPyInputToken = (String) was[2];
        this.pkPyInputPath = (String) was[3];
        this.pkPyOutputPath = (String) was[4];
    }

    /** What Render said last (the tests). */
    static volatile String testRenderSaid;

    void pkStartAutoRender(String target, java.util.List<String[]> answers) {
        pulsekit.AutoRender.sendDir = new java.io.File(app.getCacheDir(), "autosend");
        pulsekit.BatchQueue.keepDir = new java.io.File(app.getCacheDir(), "chain-pictures");
        autoRenderSaid = null;
        this.pkEndStaleBatch("SogniChat.java");
        if (pulsekit.BatchQueue.current() != null) {
            autoRenderSaid = "A batch is running: Auto render left out";
            this.pkAddLogLine(autoRenderSaid);
            return;
        }
        String text = pulsekit.PyJavParams.programTextOf(app, target);
        if (text == null) {
            autoRenderSaid = "Auto render: " + target + " not found";
            this.pkAddLogLine(autoRenderSaid);
            return;
        }
        pulsekit.BatchQueue q = pulsekit.AutoRender.start(target, pulsekit.ProgramParams.parse(text), pulsekit.PyJavParams.load(app, target), answers);
        if (q == null) {
            autoRenderSaid = "Auto render: nothing to render (" + answers.size() + " answer" + (answers.size() == 1 ? "" : "s") + " left once processed)";
            this.pkAddLogLine(autoRenderSaid);
            // Auto render avatars: their round all the same.
            if (pulsekit.AnswerParts.roundWaiting()) this.pkStartAvatarRound(target);
            return;
        }
        // Its pictures' Back: SogniChat's page (Document ready, when it chained them, sets itself after this).
        ReadyBack.toProgram(app, target, "SogniChat.java");
        autoRenderSaid = "Auto render: " + q.runs.size() + " run" + (q.runs.size() == 1 ? "" : "s") + " of " + pulsekit.SogniSections.app(target);
        this.pkAddLogLine(autoRenderSaid);
        this.pkBatchNext(q);
    }

    /** Input folder (SogniPedit, SogniPadd): the folder's files, one run each, as a batch (Stop batch ends it). */
    void pkStartFolderRun(String program, java.util.List<pulsekit.ProgramParams.Param> ps, java.util.List<String> argv) {
        if (this.pkPyLog != null) this.pkPyLog.setText("");
        if (pulsekit.BatchQueue.current() != null) {
            app.setNow("A batch is running: the folder's runs wait until it is over");
            return;
        }
        final String folder = pulsekit.ChatFolder.arg(argv, "--input_dir");
        final String app0 = pulsekit.SogniSections.app(program);
        if (folder.startsWith("content://")) {
            // A folder picked with the system's picker: its files copied in first (the program reads files),
            // off the screen's thread (a big folder took longer than Android waits: not responding).
            final java.io.File into = new java.io.File(new java.io.File(app.getCacheDir(), "folder-run"), app0);
            this.pkAddLogLine(app0 + ": reading the folder " + pulsekit.MediaDir.label(folder) + "\u2026");
            new Thread(() -> {
                // Only the files the run takes copied (Skip already processed, Max files): not the whole folder.
                StringBuilder about = new StringBuilder();
                int n = MidiFolder.copyFor(app, program, android.net.Uri.parse(folder), into, argv.contains("--subfolders"), argv, folder, about);
                app.runOnUiThread(() -> {
                    this.pkAddLogLine(app0 + ": " + n + " file" + (n == 1 ? "" : "s") + " copied from " + pulsekit.MediaDir.label(folder) + (about.length() > 0 ? " (" + about + ")" : ""));
                    this.pkFolderRunFrom(program, ps, argv, folder, app0, into);
                });
            }, "pulsekit-folder-copy").start();
            return;
        }
        this.pkFolderRunFrom(program, ps, argv, folder, app0, new java.io.File(folder));
    }

    /** The folder run once its files are where the program reads them. */
    void pkFolderRunFrom(String program, java.util.List<pulsekit.ProgramParams.Param> ps, java.util.List<String> argv, String folder, String app0, java.io.File dir) {
        if (pulsekit.BatchQueue.current() != null) {
            app.setNow("A batch is running: the folder's runs wait until it is over");
            return;
        }
        if (!dir.isDirectory()) {
            this.pkAddLogLine(app0 + ": the input folder is not there: " + folder);
            return;
        }
        // Videos in it: their first frames read first, off the screen's thread (then this again, the frames ready).
        final java.util.List<java.io.File> listed = pulsekit.FolderRuns.files(program, dir, argv.contains("--subfolders"));
        final int unread = pulsekit.FolderRuns.pictures(program) ? pulsekit.FirstFrames.unread(listed) : 0;
        if (unread > 0) {
            this.pkAddLogLine(app0 + ": reading the first frame of " + unread + " video" + (unread == 1 ? "" : "s") + "\u2026");
            new Thread(() -> {
                pulsekit.FirstFrames.prepare(listed);
                app.runOnUiThread(() -> this.pkFolderRunFrom(program, ps, argv, folder, app0, dir));
            }, "pulsekit-first-frames").start();
            return;
        }
        java.util.List<String> notes = new java.util.ArrayList<String>();
        try {
            pulsekit.BatchQueue q = pulsekit.FolderRuns.start(program, ps, pulsekit.PyJavParams.load(app, program), argv,
                listed, folder, pulsekit.PromptVault.open(app.getFilesDir()), notes, dir);
            for (String n : notes) this.pkAddLogLine(app0 + ": " + n);
            if (q == null) return;
            this.pkAddLogLine("Files: " + q.runs.size() + " run" + (q.runs.size() == 1 ? "" : "s") + " of " + app0 + " on " + dir.getName() + ", one after another");
            this.pkBatchNext(q);
        } catch (Exception ex) {
            this.pkAddLogLine("Could not start the folder's runs: " + ex.getMessage());
        }
    }

    /** Files made one after another: a batch going, or a folder run (SogniChat's input folder) in progress. */
    boolean pkMultiRunning() {
        if (pulsekit.BatchQueue.going()) return true;
        pulsekit.JavaRun.Live live = this.pkLive;
        @SuppressWarnings("unchecked")
        java.util.List<String> argv = (java.util.List<String>) this.pkLastArgv;
        return live != null && !live.done && !live.aborted() && argv != null
            && (pulsekit.ChatFolder.folderRun(app.pyName, argv) || pulsekit.FolderRuns.folderRun(app.pyName, argv));
    }

    /** Picture ready's and Video ready's Stop run: the batch stopped and the run in progress too. */
    void pkStopMulti() {
        this.pkStopBatch();
        this.pkStopRun();
    }

    /** Stop batch: no run after the one in progress (JoinVideo is left out too); with no run going, the batch ends now. */
    static final String CANCEL_JOB = "Cancel job", AFTER_RUN = "After this run";

    /** Stop batch's Cancel job: the batch stopped, and the run in progress with it (its result ends the batch). */
    void pkStopBatchNow() {
        pulsekit.BatchQueue q = pulsekit.BatchQueue.current();
        if (q == null) return;
        q.stopping = true;
        if (this.pkRunGoing()) {
            this.pkAddLogLine("Batch: cancelled; the run in progress is stopped now");
            this.pkStopRun();
            return;
        }
        this.pkAddLogLine("Batch: cancelled (no run of it was going)");
        this.pkBatchOver(q);
    }

    void pkStopBatch() {
        pulsekit.BatchQueue q = pulsekit.BatchQueue.current();
        if (this.pkBatchStopBtn != null && q == null) this.pkBatchStopBtn.setVisibility(8);
        if (q == null) return;
        q.stopping = true;
        if (!this.pkRunGoing()) {
            this.pkAddLogLine("Batch: stopped (no run of it was going)");
            this.pkBatchOver(q);
            return;
        }
        this.pkAddLogLine("Batch: stopping after the run in progress");
    }

    /** The batch's last run ended by Stop (it goes again when the batch is resumed). */
    boolean pkLastStopped;

    /** What the last Sogni clean-up said (the tests); the tests' Sogni (null: Sogni itself). */
    static volatile String sogniSweepSaid = "";
    static pulsekit.SogniLeftovers.Sogni sogniForSweep;
    static boolean pkSweeping;

    /** Creations left on Sogni by stopped runs deleted after `delayMs` (again every few minutes while some are still being made). */
    void pkSweepSogni(long delayMs) {
        if (pkSweeping) return;
        pkSweeping = true;
        app.handler.postDelayed(() -> new Thread(() -> {
            java.util.List<String> lines;
            try {
                lines = pulsekit.SogniLeftovers.sweep(app.getFilesDir(), sogniForSweep != null ? sogniForSweep : pulsekit.SogniLeftovers.sogni());
            } catch (Exception ex) {
                lines = new java.util.ArrayList<String>();
            }
            final java.util.List<String> said = lines;
            app.handler.post(() -> {
                pkSweeping = false;
                if (!said.isEmpty()) sogniSweepSaid = String.join("\n", said);
                for (String l : said) this.pkAddLogLine(l);
                if (!pulsekit.SogniLeftovers.read(app.getFilesDir()).isEmpty()) this.pkSweepSogni(180000);
            });
        }, "pulsekit-sogni-sweep").start(), delayMs);
    }

    /** A kept batch offered once a start; the tests: the question shown last. */
    static boolean pkResumeOffered;
    int pkResumeTries;
    static android.app.AlertDialog pkResumeAsk;

    /** A kept batch (BatchSave): Go on (from the run that did not finish), Later (asked next start), or Discard. */
    void pkOfferResume() {
        final pulsekit.BatchSave.Kept k = pulsekit.BatchSave.load(app.getFilesDir());
        if (k == null) return;
        // (Something going now, or another question open: asked a little later, not left out.)
        if (pulsekit.BatchQueue.current() != null || this.pkRunGoing() || app.lastStop != null && app.lastStop.isShowing()) {
            if (pkResumeTries++ < 60) app.handler.postDelayed(this::pkOfferResume, 5000);
            return;
        }
        String when = new java.text.SimpleDateFormat("d.M. HH:mm", java.util.Locale.ROOT).format(new java.util.Date(k.saved));
        pkResumeAsk = new android.app.AlertDialog.Builder(app).setTitle("Unfinished batch")
            .setMessage(k.said() + "\nKept " + when + ". Go on with it now?")
            .setPositiveButton("Go on", (d, w) -> this.pkResume(k))
            .setNeutralButton("Later", null)
            .setNegativeButton("Discard", (d, w) -> {
                pulsekit.BatchSave.clear(app.getFilesDir());
                app.setNow("The kept batch was discarded");
            }).show();
    }

    /** The tests: the last Save the answers again's thread. */
    static volatile Thread pkSaveAgainThread;

    /** Go on's next run: Skip already processed added (the files answered before Pulsekit was closed left out). */
    boolean pkForceSkipDone;
    /** The tests: the last Go on question shown. */
    static android.app.AlertDialog pkFolderResumeAsk;

    /** The answers a folder run wrote into its work folder before Pulsekit was closed (left in the cache, not saved). */
    java.util.List<pulsekit.JavaRun.FileOut> pkLeftAnswers(long since, java.util.List<java.io.File> dirs) {
        java.util.List<pulsekit.JavaRun.FileOut> out = new java.util.ArrayList<pulsekit.JavaRun.FileOut>();
        java.io.File[] kids = app.getCacheDir().listFiles();
        if (kids == null) return out;
        for (java.io.File d : kids) {
            if (!d.isDirectory() || !d.getName().startsWith("pyjav-") || d.lastModified() < since - 5000) continue;
            java.io.File[] fs = d.listFiles();
            if (fs == null) continue;
            boolean any = false;
            java.util.Arrays.sort(fs);
            for (java.io.File f : fs) {
                if (!f.isFile() || !f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) continue;
                try {
                    byte[] b = java.nio.file.Files.readAllBytes(f.toPath());
                    if (!new String(b, 0, Math.min(b.length, 64), java.nio.charset.StandardCharsets.UTF_8).startsWith("SogniChat conversation")) continue;
                    out.add(new pulsekit.JavaRun.FileOut(f.getName(), b));
                    any = true;
                } catch (Exception ignored) {
                    // not read
                }
            }
            // (Only a folder with the run's answers: another program's work folder may be in use.)
            if (any) dirs.add(d);
        }
        return out;
    }

    static void pkDeleteTree(java.io.File f) {
        java.io.File[] kids = f.listFiles();
        if (kids != null) for (java.io.File k : kids) pkDeleteTree(k);
        f.delete();
    }

    /** A SogniChat folder run Pulsekit was closed in the middle of (Android ended it): Go on, Later or Discard. */
    void pkOfferFolderResume() {
        final pulsekit.ChatFolder.Left left = pulsekit.ChatFolder.left();
        if (PK_RUNNING.containsKey("SogniChat.java") || (pkFolderResumeAsk != null && pkFolderResumeAsk.isShowing())) return;
        if (left == null) {
            this.pkOfferLeftAnswers();
            return;
        }
        final int answered = Math.min(left.files, pulsekit.ChatFolder.leftAnswered(left));
        final int rest = Math.max(0, left.files - answered);
        String when = new java.text.SimpleDateFormat("d.M. HH:mm", java.util.Locale.ROOT).format(new java.util.Date(left.started));
        String msg = "SogniChat's folder run on " + (left.folder.isEmpty() ? "its input folder" : left.folder) + " (started " + when + ") was cut off when Pulsekit was closed: "
            + answered + " of " + left.files + " files answered.\n\nGo on: the answers it wrote are saved and processed now"
            + (rest > 0 ? ", then the " + rest + (rest == 1 ? " file" : " files") + " left are asked about (Skip already processed)." : ".");
        pkFolderResumeAsk = new android.app.AlertDialog.Builder(app).setTitle("Go on with the folder run?").setMessage(msg)
            .setPositiveButton("Go on", (d, w) -> this.pkFolderResume(left, rest))
            .setNeutralButton("Later", null)
            .setNegativeButton("Discard", (d, w) -> {
                pulsekit.ChatFolder.forgetLeft();
                java.util.List<java.io.File> dirs = new java.util.ArrayList<java.io.File>();
                this.pkLeftAnswers(left.started, dirs);
                for (java.io.File dd : dirs) pkDeleteTree(dd);
                app.setNow("The cut-off folder run was discarded");
            }).show();
    }

    /**
     * Answers a SogniChat run wrote into its work folder before Pulsekit was closed, with no record of the run (one cut off
     * before Pulsekit kept them): offered to save, with SogniChat's Params as they are now (as Recover answers does).
     */
    void pkOfferLeftAnswers() {
        final java.util.List<java.io.File> dirs = new java.util.ArrayList<java.io.File>();
        final java.util.List<pulsekit.JavaRun.FileOut> answers = this.pkLeftAnswers(0, dirs);
        if (answers.isEmpty()) return;
        long newest = 0;
        for (java.io.File d : dirs) newest = Math.max(newest, d.lastModified());
        String when = new java.text.SimpleDateFormat("d.M. HH:mm", java.util.Locale.ROOT).format(new java.util.Date(newest));
        String msg = answers.size() + (answers.size() == 1 ? " answer" : " answers") + " from a SogniChat run cut off when Pulsekit was closed (last written " + when
            + ") were found, not saved yet.\n\nSave them: saved and processed as the run would have (Output folder, Send to group, word lists, database), with SogniChat's Params as they are now.";
        pkFolderResumeAsk = new android.app.AlertDialog.Builder(app).setTitle("Save the answers left?").setMessage(msg)
            .setPositiveButton("Save them", (d, w) -> {
                String params = PyJavParams.load(app, "SogniChat.java");
                java.util.List<String> argv = pulsekit.JavaRun.split(params == null ? "" : params);
                pulsekit.PendingAnswers.keep(app.getFilesDir(), "SogniChat.java", argv, params, answers);
                this.pkSaveAnswersAgain(pulsekit.PendingAnswers.read(app.getFilesDir(), "SogniChat.java"), () -> {
                    for (java.io.File dd : dirs) pkDeleteTree(dd);
                });
            })
            .setNeutralButton("Later", null)
            .setNegativeButton("Discard", (d, w) -> {
                for (java.io.File dd : dirs) pkDeleteTree(dd);
                app.setNow("The answers left were discarded");
            }).show();
    }

    /** Go on: the left answers saved (as Save the answers again does), then SogniChat run again on the files not answered. */
    void pkFolderResume(final pulsekit.ChatFolder.Left left, final int rest) {
        final java.util.List<java.io.File> dirs = new java.util.ArrayList<java.io.File>();
        final java.util.List<pulsekit.JavaRun.FileOut> answers = this.pkLeftAnswers(left.started, dirs);
        pulsekit.ChatFolder.forgetLeft();
        final Runnable thenRun = () -> {
            for (java.io.File dd : dirs) pkDeleteTree(dd);
            if (rest <= 0) return;
            app.openKitView("py");
            if (app.programMenus != null) app.programMenus.selectProgram("Java", "SogniChat.java");
            this.pkForceSkipDone = true;
            this.pkRunPyJav();
        };
        if (answers.isEmpty()) {
            this.pkAddLogLine("Go on: no answers were left from the cut-off run");
            thenRun.run();
            return;
        }
        pulsekit.PendingAnswers.keep(app.getFilesDir(), "SogniChat.java", left.argv, PyJavParams.load(app, "SogniChat.java"), answers);
        this.pkSaveAnswersAgain(pulsekit.PendingAnswers.read(app.getFilesDir(), "SogniChat.java"), thenRun);
    }

    /**
     * SogniChat's Batch log: its texts sorted as SogniChat's answers are (word lists, groups, avatar and background files), with
     * no Sogni run; marked processed once sorted. Off the screen's thread, what it is doing on the top line and under Run.
     */
    void pkSortBatch(final String program, java.util.List<String> args, final java.util.List<pulsekit.JavaRun.FileOut> texts, java.util.List<String> notes) {
        for (String n : notes) this.pkAddLogLine(n);
        if (texts.isEmpty()) {
            this.pkAddLogLine(pulsekit.BatchInput.NOTHING_LEFT);
            app.setNow(pulsekit.BatchInput.NOTHING_LEFT);
            if (this.pkPyHint != null) this.pkPyHint.setText(pulsekit.BatchInput.NOTHING_LEFT);
            return;
        }
        Thread busy = pkAnswersThread != null && pkAnswersThread.isAlive() ? pkAnswersThread : pkSaveAgainThread != null && pkSaveAgainThread.isAlive() ? pkSaveAgainThread : null;
        if (busy != null) {
            String wait = "Answers are still being saved: Run again once they are";
            this.pkAddLogLine(wait);
            app.setNow(wait);
            return;
        }
        final java.util.List<String> raw = new java.util.ArrayList<String>(args);
        pulsekit.TextReady.takeAutoExclude(app.getFilesDir(), program, raw);
        pulsekit.AnswerParts.take(program, raw);
        final String start = pulsekit.BatchInput.sorting(texts.size());
        this.pkAddLogLine(start);
        app.setNow(start);
        if (this.pkPyHint != null) this.pkPyHint.setText(start);
        final java.util.function.Consumer<String> said = line -> app.runOnUiThread(() -> {
            this.pkAddLogLine(line);
            if (!line.startsWith("Skipped ") && !line.startsWith("Word list ")) this.pkNoteTop(line, null);
        });
        final Thread t = new Thread(() -> {
            try {
                RunKeeper.start(app, "SogniChat: sorting the batch logs' texts");
                TextOffer.saveAnswers(app, program, raw, new pulsekit.JavaRun.Result("Succeeded", texts, 0), said);
                pulsekit.ChatFolder.markDone(pulsekit.ChatFolder.key(raw), pulsekit.BatchInput.namesOf(texts));
                said.accept("Batch log: " + texts.size() + " text" + (texts.size() == 1 ? "" : "s") + " sorted (marked processed)");
            } catch (Throwable ex) {
                said.accept("Batch log: could not sort the texts: " + ex.getClass().getSimpleName() + (ex.getMessage() == null ? "" : ": " + ex.getMessage()));
            } finally {
                TextOffer.stage = null;
                app.runOnUiThread(this::pkSaveOutput);
                try {
                    RunKeeper.stop(app);
                } catch (Throwable ignored) {
                    // the notification goes with the app
                }
            }
        }, "pulsekit-batch-sort");
        // (Behind the screen and the rest: hundreds of texts keep it busy for minutes.)
        t.setPriority(Thread.MIN_PRIORITY);
        pkAnswersThread = t;
        t.start();
        // While it sorts: what it is doing, each second.
        final long from = System.currentTimeMillis();
        app.handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (pkAnswersThread != t) return;
                if (!t.isAlive()) {
                    pkNoteTop(null, null);
                    return;
                }
                long s = (System.currentTimeMillis() - from) / 1000;
                String stage = TextOffer.stage;
                String wait = "Batch log: sorting, " + (stage == null ? "preparing the database" : stage) + "\u2026 " + s + " s";
                app.setNow(wait);
                pkNoteTop(null, wait);
                app.handler.postDelayed(this, 1000);
            }
        }, 1000);
    }


    /** After Avatar_Randomizer (or Sogni writes them): its avatars into the Avatar db and rendered (Auto render), as its Params say. */
    /** Auto render's question when there are more avatars than Count (the tests). */
    static android.app.AlertDialog pkTooManyAsk;

    void pkAfterRandomizer(final java.util.List<String[]> randoms, final java.util.List<String> argv, boolean ok, String status, pulsekit.BatchQueue batch) {
            // Avatar db: each avatar into the Avatar editor's database (with Auto render, its picture's thumbnail once rendered).
            if ((ok || status.startsWith("Stopped")) && argv != null && argv.contains(pulsekit.AvatarDb.TO_DB) && !randoms.isEmpty()) {
                AvatarEditorScreen.init(app);
                pulsekit.AvatarDb.thumbMaker = path -> Thumbs.thumb(path, 256);
                int added = 0;
                for (String[] r : randoms) {
                    try {
                        pulsekit.AvatarDb.addRandom(r[0], r[1]);
                        added++;
                    } catch (Exception ex) {
                        this.pkAddLogLine("Avatar db: " + r[0] + " not added (" + ex.getMessage() + ")");
                    }
                }
                avatarDbSaid = "Avatar db: " + added + " avatar" + (added == 1 ? "" : "s") + " added to the Avatar editor's database"
                    + (argv.contains("--auto_render") ? " (their pictures' thumbnails as they are rendered)" : "");
                this.pkAddLogLine(avatarDbSaid);
            }
            if ((ok || status.startsWith("Stopped")) && argv != null && argv.contains("--auto_render") && !randoms.isEmpty() && batch == null) {
                final java.util.List<String[]> toRender = randoms;
                final String renderer = pulsekit.ChatFolder.arg(argv, "--render_program");
                // Art style's NSFW box: the model for this render's avatars with a style (Dark Beast Krea 2 or Qwen Image).
                pulsekit.AutoRender.styleModel = argv.contains("--art_style") ? pulsekit.AutoRender.styleModelByNsfw(argv.contains("--style_nsfw")) : null;
                final String imageDir = pulsekit.ChatFolder.arg(argv, "--image_outdir");
                // Where each avatar's text file was saved (its name in the batch log opens it).
                final java.util.Map<String, String> where = new java.util.HashMap<String, String>();
                for (String[] r : toRender) where.put(r[0], ArtJava.savedAddress(r[0]));
                // (Film scripts' entries: their avatar's picture's thumbnail.)
                if (pulsekit.AvatarDb.thumbMaker == null) pulsekit.AvatarDb.thumbMaker = path -> Thumbs.thumb(path, 256);
                final boolean send = argv.contains(pulsekit.AutoRender.AUTOSEND_IMAGE), send2 = send && argv.contains(pulsekit.AutoRender.AUTOSEND2);
                // Stop at usage: carried on to the render, its autosends and its chain.
                final int stopAt = pulsekit.SogniUsage.stopLimit(" " + String.join(" ", argv));
                // More avatars than Count asked for (and not Until stop): asked first, not rendered unasked.
                int want = 10;
                try {
                    String c = pulsekit.ChatFolder.arg(argv, "--count");
                    if (c != null && !c.trim().isEmpty()) want = Integer.parseInt(c.trim());
                } catch (Exception ignored) {
                    // 10
                }
                final int count = want;
                app.handler.post(() -> {
                    this.pkNextUsageStop = stopAt;
                    // (Each avatar once.)
                    java.util.Set<String> names = new java.util.HashSet<String>();
                    for (java.util.Iterator<String[]> it = toRender.iterator(); it.hasNext();) if (!names.add(it.next()[0])) it.remove();
                    // (The blended characters rendered with their avatars are not counted: 10 avatars and their characters asked about.)
                    int avatars = pulsekit.SogniWrites.avatarsOnly(toRender);
                    if (!argv.contains("--until_stop") && avatars > count) {
                        this.pkAddLogLine("Avatar_Randomizer: " + avatars + " avatars to render, Count is " + count + ": asked first");
                        pkTooManyAsk = new android.app.AlertDialog.Builder(app).setTitle("Auto render")
                            .setMessage(avatars + " avatars are ready to render, but Count is " + count + ". Render them all, only the first " + count + ", or none?")
                            .setPositiveButton("First " + count, (d, w) -> this.pkRenderRandoms(pulsekit.SogniWrites.firstAvatars(toRender, count), renderer, imageDir, where, send, send2))
                            .setNeutralButton("All " + avatars, (d, w) -> this.pkRenderRandoms(toRender, renderer, imageDir, where, send, send2))
                            .setNegativeButton("Reject all", (d, w) -> {
                                // Rejected: not rendered, and nothing of them kept to be asked about again.
                                pulsekit.AvatarGroups.takeMade();
                                this.pkAddLogLine("Avatar_Randomizer: Auto render of " + toRender.size() + " avatars rejected");
                            })
                            .setCancelable(false).show();
                        return;
                    }
                    this.pkRenderRandoms(toRender, renderer, imageDir, where, send, send2);
                });
            }
            }


    /** The answers kept when Pulsekit stopped while saving them (PendingAnswers): saved again, as their run would have. */
    void pkSaveAnswersAgain(final pulsekit.PendingAnswers.Kept k) {
        pkSaveAnswersAgain(k, null);
    }

    /** As above; `then` on the screen's thread once they are saved. */
    void pkSaveAnswersAgain(final pulsekit.PendingAnswers.Kept k, final Runnable then) {
        if (k == null) return;
        // Its run's Avatars tab, Word lists and the rest as its Params had them (taken off a copy).
        java.util.List<String> raw = pulsekit.JavaRun.split(k.params);
        pulsekit.TextReady.takeAutoExclude(app.getFilesDir(), k.program, raw);
        pulsekit.AnswerParts.take(k.program, raw);
        app.openKitView("py");
        this.pkAddLogLine(pulsekit.PendingAnswers.RESUME + ": " + k.said());
        final java.util.function.Consumer<String> said = line -> app.runOnUiThread(() -> {
            this.pkAddLogLine(line);
            if (!line.startsWith("Skipped ") && !line.startsWith("Word list ")) this.pkNoteTop(line, null);
        });
        Thread t = new Thread(() -> {
            try {
                RunKeeper.start(app, pulsekit.SogniSections.app(k.program) + ": saving the answers");
                TextOffer.saveAnswers(app, k.program, new java.util.ArrayList<String>(k.argv), new pulsekit.JavaRun.Result("Succeeded", k.answers, 0), said);
                pulsekit.PendingAnswers.clear(app.getFilesDir());
                // (Its folder's files: processed now.)
                if (!k.doneKey.isEmpty() && !k.done.isEmpty()) pulsekit.ChatFolder.markDone(k.doneKey, k.done);
            } catch (Throwable ex) {
                said.accept("Could not save the answers: " + ex.getClass().getSimpleName() + (ex.getMessage() == null ? "" : ": " + ex.getMessage()));
            } finally {
                TextOffer.stage = null;
                app.runOnUiThread(this::pkSaveOutput);
                try {
                    RunKeeper.stop(app);
                } catch (Throwable ignored) {
                    // the notification goes with the app
                }
                if (then != null) app.runOnUiThread(then);
            }
        }, "pulsekit-answers-again");
        pkSaveAgainThread = t;
        t.start();
    }

    /** The kept batch gone on with: its runs left, as a batch again. */
    void pkResume(pulsekit.BatchSave.Kept k) {
        if (pulsekit.BatchQueue.current() != null) {
            app.setNow("A batch is running: the kept one waits");
            return;
        }
        String text = PyJavParams.programTextOf(app, k.program);
        // A stopped job's file goes (the batch keeps its place again before each run; failing again, it is kept again).
        if (k.file != null && !k.file.getName().equals(pulsekit.BatchSave.FILE)) pulsekit.BatchSave.remove(k);
        // What came after it: its pictures sent on (Autosend image) once its runs are over.
        int pics = pulsekit.BatchSave.sendAgain(k);
        if (k.runs.isEmpty()) {
            this.pkAddLogLine("Going on with the kept job: " + k.said());
            if (pics > 0) app.handler.post(this::pkStartChatSend);
            else if (!k.chain.isEmpty()) {
                java.util.List<pulsekit.Chain.Item> items = new java.util.ArrayList<pulsekit.Chain.Item>();
                for (String[] c : k.chain) items.add(new pulsekit.Chain.Item(c[0], c[1], c[2].isEmpty() ? null : c[2]));
                this.pkStartChain(k.program, items);
            }
            return;
        }
        pulsekit.BatchQueue q = pulsekit.BatchSave.resume(k, text == null ? new java.util.ArrayList<pulsekit.ProgramParams.Param>() : pulsekit.ProgramParams.parse(text));
        app.openKitView("py");
        app.programMenus.selectProgram("Java", k.program);
        this.pkAddLogLine("Going on with the kept batch: " + k.said());
        this.pkBatchNext(q);
    }

    /** The tests: Stop batch's question shown last. */
    static android.app.AlertDialog pkStopAsk;

    /** The Stop batch button: asked first (a long batch is not stopped by a slip of the finger). */
    void pkAskStopBatch() {
        pulsekit.BatchQueue q = pulsekit.BatchQueue.current();
        if (q == null) {
            this.pkStopBatch();
            return;
        }
        String what = q.runs.size() > 0 ? " (" + Math.min(q.next, q.runs.size()) + " of " + q.runs.size() + " runs started)" : "";
        // Cancel the whole job: the run in progress stopped now, nothing after it (Autosend, the avatar round, a chain);
        // what was left is kept in Batch files. After this run: the run in progress finishes first.
        pkStopAsk = new android.app.AlertDialog.Builder(app).setTitle("Cancel the whole batch job?")
            .setMessage("The batch of " + pulsekit.SogniSections.app(q.program) + what + " is stopped now, the run in progress too, and nothing after it runs "
                + "(Autosend, the avatar round, a chain). What was left is kept in File > Batch files, to resume later.")
            .setPositiveButton(CANCEL_JOB, (d, w) -> this.pkStopBatchNow())
            .setNeutralButton(AFTER_RUN, (d, w) -> this.pkStopBatch())
            .setNegativeButton("Go on", null).show();
    }

    /** Input folder and group both set: the choice made (Both, Folder only, Group only), the question, and what runs after the group's batch. */
    String pkInputChoice;
    static android.app.AlertDialog pkInputAsk;
    Runnable pkAfterBatch;

    /** A run started by a batch (pkBatchNext): not a run of its own, so the batch is not taken as left behind. */
    boolean pkFromBatch;

    /** A program run going on now. */
    android.widget.TextView pkShowRunBtn;
    /** The program the run going on is (set when it starts, taken by its result). */
    String pkRunProgram;
    /** The batch waits while another program's Params are open (said once). */
    boolean pkParamsWaitSaid;

    /** The program running now (a run going, else a batch's between its runs; not a silent one), or null. */
    String pkRunningProgram() {
        pulsekit.JavaRun.Live live = this.pkLive;
        if (live != null && !live.done && !live.aborted()) {
            for (java.util.Map.Entry<String, Object[]> e : PK_RUNNING.entrySet()) if (e.getValue()[0] == live) {
                pulsekit.BatchQueue q = pulsekit.BatchQueue.current();
                return q != null && q.silent && q.takes(e.getKey()) ? null : e.getKey();
            }
        }
        pulsekit.BatchQueue q = pulsekit.BatchQueue.current();
        return q == null || q.silent ? null : q.program;
    }

    /** Show the run: shown while another program is on the page and a run or a batch goes. */
    void pkPaintShowRun() {
        if (this.pkShowRunBtn == null) return;
        String p = this.pkRunningProgram();
        boolean show = p != null && !p.equals(app.pyName);
        this.pkShowRunBtn.setVisibility(show ? 0 : 8);
        if (show) {
            String count = pulsekit.BatchQueue.runCount();
            this.pkShowRunBtn.setText("\u25b6 Show the run: " + pulsekit.SogniSections.app(p) + (count == null ? "" : " (" + count + ")"));
        }
    }

    /** The running program on the page again, its running line kept up. */
    void pkShowTheRun() {
        String p = this.pkRunningProgram();
        if (p == null) {
            this.pkPaintShowRun();
            return;
        }
        app.programMenus.selectProgram(p.toLowerCase(java.util.Locale.ROOT).endsWith(".py") ? "Python" : "Java", p);
        this.pkPaintShowRun();
    }

    boolean pkRunGoing() {
        pulsekit.JavaRun.Live live = this.pkLive;
        return live != null && !live.done && !live.aborted();
    }

    /**
     * A batch with no run going (and not the batch `finished` belongs to, whose run just ended): left
     * behind when its run never came back. Ended, said in the log; true when one was.
     */
    /** A batch idle this long (no run started or ended), with no run going, is ended as stale; a batch between its runs is not. */
    static final long STALE_MS = 180000;

    boolean pkEndStaleBatch(String finished) {
        pulsekit.BatchQueue q = pulsekit.BatchQueue.current();
        if (q == null || this.pkRunGoing() || (finished != null && q.takes(finished))) return false;
        // (Between two runs, or reading Sogni usage, or the answers being saved: alive. SogniChat's run ending ended SogniPadd's batch there.)
        if (System.currentTimeMillis() - q.touched < STALE_MS) return false;
        this.pkAddLogLine("Batch of " + pulsekit.SogniSections.app(q.program) + " ended: it had no run going (" + Math.min(q.next, q.runs.size()) + " of " + q.runs.size() + " started); kept to go on with later");
        q.stopping = true;
        q.kept = true;
        this.pkBatchOver(q);
        return true;
    }

    void pkRunTestCompare(java.util.List<String> args) {
        this.pkPyInputPath = null;
        app.programMenus.selectProgram("Java", "CompareHits.java");
        this.pkForcedArgs = args;
        this.pkRunPyJav();
    }

    /** The test's report: both comparisons, in a dialog; also saved as <wav>-test.txt (Download). */
    void pkShowTestReport(pulsekit.Midi2WavTest t) {
        String text = t.text();
        String name = new java.io.File(t.wav).getName().replaceAll("(?i)\\.wav$", "") + "-test.txt";
        String at = ArtJava.publish(app, name, text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        this.pkAddLogLine("Test done" + (at == null ? "" : ": report saved as " + at));
        android.widget.TextView body = new android.widget.TextView(app);
        body.setText(text);
        body.setTag("midi2wav-test-report");
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextSize(11);
        body.setTextIsSelectable(true);
        body.setPadding(app.dp(14), app.dp(8), app.dp(14), app.dp(8));
        android.widget.HorizontalScrollView wide = new android.widget.HorizontalScrollView(app);
        wide.addView(body);
        android.widget.ScrollView scroll = new android.widget.ScrollView(app);
        scroll.addView(wide);
        pkTestReport = new android.app.AlertDialog.Builder(app).setTitle(t.expect != null ? "SogniMusic test" : "Midi2Wav test").setView(scroll).setPositiveButton("Close", null).show();
    }

    /** A saved sheet: kept in the DB's Prompt files, or written to disk (Download) when that failed; its log lines. */
    String pkWriteSheet(PromptSave.Saved saved, String pending) {
        String lines = saved.note;
        if (saved.bytes != null) {
            String at = ArtJava.publish(app, saved.fileName, saved.bytes);
            lines = lines + (at == null ? "\nCould not save " + saved.fileName : "\nsaved " + at);
        }
        // File > Downloads: the run's sheet and its prompt library version, for Delete.
        Long download = pending == null ? null : DOWNLOAD_OF.get(pending);
        if (download != null) {
            pulsekit.SogniDownloads.saved(download.longValue(), lines, ArtJava.SAVED);
            pulsekit.SogniDownloads.stored(download.longValue(), saved.versionId);
        }
        return lines;
    }

    /** The Sogni run (File > Downloads) of each pending entry (PendingOps) still open. */
    static final java.util.Map<String, Long> DOWNLOAD_OF = new java.util.concurrent.ConcurrentHashMap<String, Long>();

    /** The run's database operations are over (PendingOps), and its downloads finished or failed. */
    void pkDone(String pending) {
        pulsekit.PendingOps.done(pending);
        Long download = pending == null ? null : DOWNLOAD_OF.remove(pending);
        if (download != null) {
            pulsekit.SogniDownloads.done(download.longValue());
            // Another program's run that saved no file: off the list. Move downloaded media files to, automatically.
            if (!pulsekit.SogniDownloads.dropIfEmpty(download.longValue())) {
                // Group, category or tag codes in its Destination subfolder or names: after its ready dialogs.
                if (pulsekit.SogniDownloads.waitsForChoices(download.longValue())) this.pkAfterReady(download.longValue());
                else DownloadsScreen.finished(app);
            }
        }
    }

    /**
     * Once no ready dialog (Picture, Video, Sound ready) is open: the run's files renamed with their
     * picked group, category and tags, then moved (Move automatically).
     */
    void pkAfterReady(final long download) {
        app.handler.postDelayed(() -> {
            if (readyOpen()) pkAfterReady(download);
            else DownloadsScreen.afterReady(app, download);
        }, 700);
    }

    /** A ready dialog (or a dialog opened from one: group, tags) is showing. */
    static boolean readyOpen() {
        if (PictureOffer.last != null && PictureOffer.last.isShowing()) return true;
        if (AudioOffer.last != null && AudioOffer.last.isShowing()) return true;
        VideoOffer.Player v = VideoOffer.last;
        return v != null && v.dialog != null && v.dialog.isShowing();
    }

    /** The entry key of another program's run listed in Downloads (Also other programs' files). */
    static final String OTHER_RUN = "other-run\t";

    /**
     * The run's changed prompt sheets, one by one: where each goes (Save prompt), then stored in the
     * background and written to disk; the run's database operations are over after the last.
     */
    void pkAskSheets(final java.util.List<PromptSave.Pending> sheets, final int i, final pulsekit.JavaRun.Result result,
            final java.util.List<String> argv, final String pending) {
        if (i >= sheets.size()) {
            ASKING.updateAndGet(n -> n > 0 ? n - 1 : 0);
            this.pkDone(pending);
            return;
        }
        final PromptSave.Pending p = sheets.get(i);
        final java.io.File filesDir = app.getFilesDir();
        PromptVault vault = null;
        try {
            vault = PromptVault.open(filesDir);
        } catch (Exception ignored) {
            // the dialog offers no categories then
        }
        SavePromptDialog.show(app, vault, p.sheet, PromptSave.mediaOf(result, p.sheet), choice -> {
            if (choice == null) {
                this.pkAddLogLine(PromptSave.cancelledNote(p.sheet));
                this.pkAskSheets(sheets, i + 1, result, argv, pending);
                return;
            }
            KEEPING.incrementAndGet();
            new Thread(() -> {
                String line;
                try {
                    line = this.pkWriteSheet(PromptSave.store(filesDir, p, result, argv, choice), pending);
                } catch (Throwable ex) {
                    line = "Prompt library: could not store " + p.file.name;
                }
                final String note = line;
                app.runOnUiThread(() -> {
                    KEEPING.decrementAndGet();
                    for (String l : note.split("\n")) this.pkAddLogLine(l);
                    this.pkAskSheets(sheets, i + 1, result, argv, pending);
                });
            }, "pulsekit-prompt-save").start();
        });
    }

    /**
     * One offer after a run (`when` it applies): a problem in it is added to the run's log as a
     * note, with the error's name, instead of failing the run.
     */
    void pkOffer(String what, boolean when, Runnable offer) {
        if (!when) return;
        try {
            offer.run();
        } catch (Throwable ex) {
            String m = ex.getMessage();
            String note = "Note: could not show " + what + " (" + ex.getClass().getSimpleName() + (m == null || m.trim().length() == 0 ? "" : ": " + m) + ")";
            if (this.pkPyLog != null) {
                boolean ours = this.pkLogIsRun();
                String now = this.pkPyLog.getText().toString() + "\n" + note;
                this.pkPyLog.setText(now);
                if (ours) this.pkRunLog = now;
            }
            app.setNow(note);
        }
    }

    /** True while a run's result is being stored in the prompt library (in the background). */
    volatile boolean pkKeeping;
    /** Runs whose results are still being stored, all PyJavs together (the tests wait for 0). */
    static final java.util.concurrent.atomic.AtomicInteger KEEPING = new java.util.concurrent.atomic.AtomicInteger();
    /** Runs started and not yet over, and runs whose prompt sheets are being asked about (Save prompt). */
    static final java.util.concurrent.atomic.AtomicInteger RUNS = new java.util.concurrent.atomic.AtomicInteger();
    static final java.util.concurrent.atomic.AtomicInteger ASKING = new java.util.concurrent.atomic.AtomicInteger();

    /** True while the text below Run is a run's output, not a hint or a note. */
    boolean pkLogIsRun() {
        return this.pkPyLog != null && this.pkRunLog != null && this.pkRunLog.equals(this.pkPyLog.getText().toString());
    }

    boolean pkTakeProgram(byte[] data, String name) {
        if (data != null && name != null && isNodeScript(name)) {
            int slash = Math.max(name.lastIndexOf(47), name.lastIndexOf(58));
            String base = slash >= 0 ? name.substring(slash + 1) : name;
            app.pyName = base;
            app.pkPyBytes = null;
            this.pkPyInputPath = null;
            if (app.pyEditor != null) {
                app.pyEditor.setText(new String(data, StandardCharsets.UTF_8));
            }
            app.show("py");
            return true;
        }
        if (data == null || name == null) return false;
        String low = name.toLowerCase();
        boolean jar = low.endsWith(".jar");
        boolean cls = low.endsWith(".class");
        boolean javaSrc = low.endsWith(".java");
        if (!jar && !cls && !javaSrc) return false;
        if (jar) {
            try {
                java.util.Map files = pulsekit.Engine.unzip(data);
                if (files != null && files.containsKey("pattern.json")) return false;
            } catch (Exception ignored) {}
        }
        int slash = Math.max(name.lastIndexOf(47), name.lastIndexOf(58));
        String base = slash >= 0 ? name.substring(slash + 1) : name;
        app.pyName = base;
        this.pkPyInputPath = null;
        if (jar || cls) app.pkPyBytes = data;
        else app.pkPyBytes = null;
        if (app.pyEditor != null) {
            if (jar || cls) app.pyEditor.setText("// " + base + "\n// Binary. Run uses this file.\n");
            else app.pyEditor.setText(new String(data, java.nio.charset.StandardCharsets.UTF_8));
        }
        app.show("py");
        app.setNow("PyJav · " + base);
        String src = (jar || cls) ? "" : new String(data, java.nio.charset.StandardCharsets.UTF_8);
        String hint = pulsekit.PyJavHints.status(base, src, data);
        this.pkApplyHint(hint);
        byte[] kept = null;
        if (jar || cls) kept = data;
        pulsekit.PyJavRecent.remember(app.getFilesDir(), base, "", src, kept);
        this.pkRefreshRecent(0);
        this.pkShowPromptModes();
        return true;
    }

    public void pkOpenPromptText(String name, String full) {
        if (name == null || name.length() == 0) name = "prompt.prompt";
        if (!name.toLowerCase().endsWith(".prompt")) name = name + ".prompt";
        app.pyName = name;
        app.pkPyBytes = null;
        this.pkPyInputPath = null;
        String text = full == null ? "" : full;
        pulsekit.PromptRun.Sheet sheet = pulsekit.PromptRun.parse(text);
        app.pkPromptSource = text;
        app.pkPromptCategory = sheet == null || sheet.category == null ? "" : sheet.category;
        String body = sheet != null && sheet.body != null ? sheet.body : text;
        if (app.pyEditor != null) app.pyEditor.setText(body);
        this.pkSetPromptRun(pulsekit.PromptRun.runMode(text, sheet));
        this.pkShowPromptModes();
        app.show("py");
        String hint = this.pkPromptReport == null ? "" : this.pkPromptReport;
        app.setNow(hint.replace('\n', ' '));
        this.pkApplyHint(hint);
        this.pkLoadRefs(text);
        pulsekit.PyJavRecent.remember(app.getFilesDir(), name, "", text, null);
        this.pkRefreshRecent(0);
        android.widget.Toast.makeText(app, "Opened " + name, 0).show();
    }

    public void pkBrowsePyJav() {
        android.content.Intent intent = new android.content.Intent("android.intent.action.OPEN_DOCUMENT");
        intent.addCategory("android.intent.category.OPENABLE");
        intent.setType("*/*");
        intent.putExtra("android.intent.extra.MIME_TYPES", new String[]{"*/*", "text/plain", "text/*", "application/octet-stream"});
        app.startActivityForResult(intent, 25);
    }

    public void pkTakePickedProgram(android.net.Uri uri) {
        try {
            byte[] data = app.projectIo.readUri(uri);
            String name = this.displayName(uri, "program.js");
            if (data != null && isNodeScript(name)) {
                app.pyName = name;
                app.pkPyBytes = null;
                this.pkPyInputPath = null;
                if (app.pyEditor != null) {
                    app.pyEditor.setText(new String(data, StandardCharsets.UTF_8));
                }
                app.show("py");
                return;
            }
        }
        catch (Exception exception) {
            // Fall through: the general loader reports the error.
        }
        try {
            byte[] data = app.projectIo.readUri(uri);
            String name = null;
            android.database.Cursor cursor = app.getContentResolver().query(uri, null, null, null, null);
            if (cursor != null) {
                try {
                    if (cursor.moveToFirst()) {
                        int col = cursor.getColumnIndex("_display_name");
                        if (col >= 0) name = cursor.getString(col);
                    }
                } finally { cursor.close(); }
            }
            if (name == null) name = uri.getLastPathSegment();
            if (name == null) name = "program.py";
            int slash = Math.max(name.lastIndexOf(47), name.lastIndexOf(58));
            if (slash >= 0) name = name.substring(slash + 1);
            String low = name.toLowerCase();
            boolean py = low.endsWith(".py");
            boolean jar = low.endsWith(".jar");
            boolean cls = low.endsWith(".class");
            boolean javaSrc = low.endsWith(".java");
            // A playlist: its text in the code area; Run plays it with PlayList.java.
            boolean pls = low.endsWith(".pls");
            boolean prompt = low.endsWith(".prompt") || low.endsWith(".prompt.txt") || low.contains(".prompt");
            if (!prompt && data != null && data.length >= 9) {
                String head = new String(data, 0, Math.min(data.length, 12), java.nio.charset.StandardCharsets.UTF_8);
                if (head.startsWith("PKPROMPT1")) {
                    prompt = true;
                    if (!low.endsWith(".prompt")) name = (low.endsWith(".txt") ? name.substring(0, name.length() - 4) : name) + ".prompt";
                }
            }
            if (!py && !prompt && !jar && !cls && !javaSrc && !pls) {
                String why = "Pick a .py, .java, .class, .jar, .prompt, or .pls file.";
                if (this.pkPyLog != null) this.pkPyLog.setText(why);
                android.widget.Toast.makeText(app, why, 1).show();
                return;
            }
            if (jar) {
                try {
                    java.util.Map files = pulsekit.Engine.unzip(data);
                    if (files != null && files.containsKey("pattern.json")) {
                        if (this.pkPyLog != null) this.pkPyLog.setText("That JAR is a kit snapshot, not a program.");
                        return;
                    }
                } catch (Exception ignored) {}
            }
            app.pyName = name;
            this.pkPyInputPath = null;
            if (jar || cls) app.pkPyBytes = data;
            else app.pkPyBytes = null;
            if (app.pyEditor != null) {
                if (jar || cls) app.pyEditor.setText("// " + name + "\n// Binary. Run uses this file.\n");
                else {
                    String text = new String(data, java.nio.charset.StandardCharsets.UTF_8);
                    if (prompt) {
                        pulsekit.PromptRun.Sheet sheet = pulsekit.PromptRun.parse(text);
                        app.pkPromptSource = text;
                        app.pkPromptCategory = sheet == null || sheet.category == null ? "" : sheet.category;
                        if (sheet != null && sheet.body != null) text = sheet.body;
                    }
                    app.pyEditor.setText(text);
                    if (prompt) this.pkSetPromptRun(pulsekit.PromptRun.runMode(new String(data, java.nio.charset.StandardCharsets.UTF_8), null));
                }
            }
            this.pkShowPromptModes();
            app.show("py");
            app.setNow("PyJav · " + name);
            String src = (jar || cls) ? "" : new String(data, java.nio.charset.StandardCharsets.UTF_8);
            if (prompt) {
                pulsekit.PromptRun.Sheet sheet = pulsekit.PromptRun.parse(src);
                if (sheet != null && sheet.body != null) src = sheet.body;
            }
            String hint = prompt
                ? (this.pkPromptReport == null ? "" : this.pkPromptReport)
                : pls ? PLS_HINT
                : pulsekit.PyJavHints.status(name, src, data);
            this.pkApplyHint(hint);
            if (prompt) this.pkLoadRefs(app.pkPromptSource);
            byte[] kept = null;
            if (jar || cls) kept = data;
            pulsekit.PyJavRecent.remember(app.getFilesDir(), name, "", src, kept);
            this.pkRefreshRecent(0);
            android.widget.Toast.makeText(app, "Opened " + name, 0).show();
        } catch (Exception ex) {
            String m = ex.getMessage();
            if (m == null || m.length() == 0) m = "Could not open that file";
            if (this.pkPyLog != null) this.pkPyLog.setText(m);
            android.widget.Toast.makeText(app, m, 1).show();
        }
    }

    public void pkBrowseInput() {
        android.content.Intent intent = new android.content.Intent("android.intent.action.OPEN_DOCUMENT");
        intent.addCategory("android.intent.category.OPENABLE");
        intent.setType("*/*");
        app.startActivityForResult(intent, 26);
    }

    public void pkTakeInputFile(android.net.Uri uri) {
        try {
            this.pkUseInputPath(this.pkCopyInputFile(uri));
        } catch (Exception ex) {
            String m = ex.getMessage();
            if (this.pkPyLog != null) this.pkPyLog.setText(m != null ? m : "Could not open that input file");
        }
    }

    /** Copies a picked file into PyJav's input folder and returns its path. */
    String pkCopyInputFile(android.net.Uri uri) throws Exception {
        {
            String name = null;
            android.database.Cursor cursor = app.getContentResolver().query(uri, null, null, null, null);
            if (cursor != null) {
                try {
                    if (cursor.moveToFirst()) {
                        int col = cursor.getColumnIndex("_display_name");
                        if (col >= 0) name = cursor.getString(col);
                    }
                } finally { cursor.close(); }
            }
            if (name == null || name.length() == 0) name = "input.wav";
            int slash = Math.max(name.lastIndexOf(47), name.lastIndexOf(58));
            if (slash >= 0) name = name.substring(slash + 1);
            name = name.replace(' ', '_');
            java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
            if (!dir.isDirectory()) dir.mkdirs();
            java.io.File out = new java.io.File(dir, name);
            java.io.InputStream in = app.getContentResolver().openInputStream(uri);
            if (in == null) throw new java.io.IOException("Could not open " + name);
            java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
            try {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            } finally { fos.close(); in.close(); }
            // Read again from there when the phone empties the temp folder (InputOrigins); the address stays readable.
            try {
                app.getContentResolver().takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {
                // only for this session
            }
            pulsekit.InputOrigins.recordUri(app.getFilesDir(), out.getAbsolutePath(), uri.toString());
            return out.getAbsolutePath();
        }
    }

    /** Makes path the PyJav input file and fills the program's args from its hint. */
    void pkUseInputPath(String path) {
        this.pkPyInputPath = path;
        String hint = this.pkPyHint != null ? this.pkHintFull : "";
        java.io.File folder = new java.io.File(app.getCacheDir(), "pyjav-in");
        String note = pulsekit.PyJavHints.outputNotice("", hint, path, folder.getAbsolutePath());
        String next = pulsekit.PyJavHints.fillArgs("", hint, this.pkPyInputToken, path, folder.getAbsolutePath());
        this.pkPyOutputPath = pulsekit.PyJavHints.outputFile(path, hint, folder.getAbsolutePath());
        if (this.pkPyArgs != null) this.pkPyArgs.setText(next);
        if (this.pkPyLog != null) this.pkPyLog.setText(note);
    }

    /**
     * Imported WAV or MP3: copy it into PyJav's input folder and open PyJav, so a
     * program such as MidiDrumGen.java can turn it into MIDI.
     */
    /** Last WAV/MP3 imported as PyJav input; programs opened later still get it. */
    String pkAudioInputPath;

    boolean pkTakeAudioInput(byte[] data, String name) {
        if (data == null || data.length < 4) {
            return false;
        }
        String kind = AudioIo.sniff(data);
        String low = name == null ? "" : name.toLowerCase();
        boolean audio = "wav".equals(kind) || "mp3".equals(kind) || low.endsWith(".wav") || low.endsWith(".wave") || low.endsWith(".mp3");
        if (!audio) {
            return false;
        }
        String base = name == null || name.isEmpty() ? "input." + ("mp3".equals(kind) ? "mp3" : "wav") : name;
        int slash = Math.max(base.lastIndexOf(47), base.lastIndexOf(58));
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        base = base.replace(' ', '_');
        try {
            java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
            if (!dir.isDirectory()) {
                dir.mkdirs();
            }
            java.io.File out = new java.io.File(dir, base);
            java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
            try {
                fos.write(data);
            }
            finally {
                fos.close();
            }
            this.pkAudioInputPath = out.getAbsolutePath();
            app.show("py");
            this.pkUseInputPath(this.pkAudioInputPath);
            app.setNow("PyJav input \u00b7 " + base);
            if (base.toLowerCase().endsWith(".mp3")) {
                // Most programs (DrumMidi_CRT) read WAV only: a WAV beside the MP3 becomes the input once it is made.
                final String mp3 = out.getAbsolutePath();
                AudioOffer.toWav(app, out, (wav, error) -> {
                    if (wav == null || !mp3.equals(this.pkAudioInputPath)) return;
                    this.pkAudioInputPath = wav.getAbsolutePath();
                    if (mp3.equals(this.pkPyInputPath)) this.pkUseInputPath(this.pkAudioInputPath);
                    app.setNow("PyJav input \u00b7 " + wav.getName());
                });
            }
            Toast.makeText((Context)app, (CharSequence)(base + " is the PyJav input. Run MidiDrumGen.java to make MIDI."), (int)1).show();
        }
        catch (Exception exception) {
            String m = exception.getMessage();
            Toast.makeText((Context)app, (CharSequence)(m != null ? m : "Could not use that audio file"), (int)1).show();
        }
        return true;
    }

    public void addProgramMenus() {
        if (app.pyPane == null) return;
        if (app.pyPane.findViewWithTag("program-menus") != null) return;
        int at = app.pyPane.getChildCount() > 2 ? 2 : app.pyPane.getChildCount();
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = app.dp(8);
        app.pyPane.addView(app.programMenus.buildRow(), at, lp);
    }

    /** JavaScript and TypeScript files run with Node.js (Termux on Android). */
    static boolean isNodeScript(String name) {
        String low = name.toLowerCase();
        return low.endsWith(".js") || low.endsWith(".mjs") || low.endsWith(".cjs") || low.endsWith(".jsx") || low.endsWith(".ts") || low.endsWith(".mts") || low.endsWith(".tsx");
    }
}
