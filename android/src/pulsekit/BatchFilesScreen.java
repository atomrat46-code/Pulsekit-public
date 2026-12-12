package pulsekit;

import android.app.AlertDialog;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * File > Batch files: the batch running, and the batches stopped (cancelled) or left unfinished, each with
 * when, its program and input folder, and its files one by one (a thumbnail, what kind of run, completed /
 * processing / pending), and what was to come after it (Autosend image's pictures, a chain). The jobs and
 * files ticked are resumed (Resume) or cancelled (Cancel, asked first; a file's later steps go with it).
 */
final class BatchFilesScreen {
    private BatchFilesScreen() {
    }

    static final String TITLE = "Batch files";
    /** The last batch that is over, said when nothing runs or waits. */
    static final String LAST = "Last completed batch";
    /** Rows shown for each job at most (the rest counted). */
    static final int ROWS = 150;
    /** Thumbnails made for each job at most. */
    static final int THUMBS = 40;

    /** The window, Cancel's question and what the page did last (the tests). */
    static AlertDialog last, cancelAsk;
    static volatile String said = "";

    /** The page's ticks: the running batch's (job null), a kept job's; with a run's index, or -1 for the whole job; or a picture waiting (send). */
    static final class Tick {
        final BatchSave.Kept job;
        final int run, send;
        final CheckBox box;

        Tick(BatchSave.Kept job, int run, int send, CheckBox box) {
            this.job = job;
            this.run = run;
            this.send = send;
            this.box = box;
        }
    }

    static void show(final MainActivity app) {
        if (last != null && last.isShowing()) last.dismiss();
        final java.util.List<Tick> ticks = new java.util.ArrayList<Tick>();
        LinearLayout col = app.col();
        col.setPadding(app.dp(12), app.dp(8), app.dp(12), app.dp(8));
        BatchQueue q = BatchQueue.current();
        java.util.List<BatchSave.Kept> jobs = BatchSave.jobs(app.getFilesDir());
        if (q != null) running(app, col, q, ticks);
        // A program running many files in one run (SogniChat's input folder): no batch of runs, but running all the same.
        boolean going = false;
        for (java.util.Map.Entry<String, Object[]> r : PyJav.PK_RUNNING.entrySet()) {
            Object live = r.getValue() == null || r.getValue().length == 0 ? null : r.getValue()[0];
            if (!(live instanceof JavaRun.Live)) continue;
            if (q != null && q.program.equals(r.getKey())) continue;
            String news = JavaRun.news(((JavaRun.Live) live).text());
            TextView t = app.text(RUNNING_NOW + SogniSections.app(r.getKey()) + (news == null ? "" : " \u00b7 " + news), 14, true);
            t.setTag("bf-program-running:" + r.getKey());
            t.setPadding(0, app.dp(4), 0, app.dp(8));
            col.addView(t);
            going = true;
        }
        for (BatchSave.Kept k : jobs) {
            // The running batch's own place (FILE) is the batch above.
            if (q != null && k.file != null && k.file.getName().equals(BatchSave.FILE)) continue;
            kept(app, col, k, ticks);
        }
        if (ticks.isEmpty()) {
            col.addView(app.text(going ? "No other batches running, pending or cancelled." : "No batches running, pending or cancelled.", 14, false));
            // The last one that is over, when there is one (File > Logs has its runs).
            String over = null;
            try {
                over = BatchLog.lastOver();
            } catch (Exception ignored) {
                // nothing more said
            }
            if (over != null) {
                TextView head = app.text(LAST, 14, true);
                head.setPadding(0, app.dp(12), 0, app.dp(2));
                col.addView(head);
                TextView about = app.text(over, 13, false);
                about.setTag("batchfiles-last");
                col.addView(about);
            }
        }
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        last = new AlertDialog.Builder(app).setTitle(TITLE).setView(sv)
            .setPositiveButton("Resume", null)
            .setNeutralButton("Cancel", null)
            .setNegativeButton("Close", null).create();
        last.setOnShowListener(d -> {
            android.widget.Button resume = last.getButton(AlertDialog.BUTTON_POSITIVE);
            resume.setTag("batch-files-resume");
            resume.setOnClickListener(v -> resume(app, ticks));
            android.widget.Button cancel = last.getButton(AlertDialog.BUTTON_NEUTRAL);
            cancel.setTag("batch-files-cancel");
            cancel.setOnClickListener(v -> askCancel(app, ticks));
        });
        last.show();
    }

    static String when(long t) {
        return new java.text.SimpleDateFormat("d.M.yyyy HH:mm", java.util.Locale.ROOT).format(new java.util.Date(t));
    }

    /** A job's heading row: its tick (the whole job), what it is. */
    /** A program's run going on (a folder run): this before its name and how it goes. */
    static final String RUNNING_NOW = "Running now: ";

    static void heading(MainActivity app, LinearLayout col, String tag, String title, String info, BatchSave.Kept job, java.util.List<Tick> ticks) {
        CheckBox box = new CheckBox(app);
        box.setTag(tag);
        box.setText(title);
        box.setTextColor(MainActivity.FG);
        box.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = app.dp(ticks.isEmpty() ? 0 : 14);
        col.addView(box, lp);
        TextView t = app.text(info, 12, false);
        t.setPadding(app.dp(32), 0, 0, app.dp(4));
        col.addView(t);
        ticks.add(new Tick(job, -1, -1, box));
    }

    /** A file's row: its tick (when it can still be cancelled), thumbnail, name, kind and state. */
    static void row(MainActivity app, LinearLayout col, String tag, String picture, String name, String type, String state, boolean tickable, BatchSave.Kept job, int run, int send,
        java.util.List<Tick> ticks, int[] thumbs) {
        LinearLayout r = new LinearLayout(app);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        r.setPadding(app.dp(20), app.dp(2), 0, app.dp(2));
        if (tickable) {
            CheckBox box = new CheckBox(app);
            box.setTag(tag);
            r.addView(box);
            ticks.add(new Tick(job, run, send, box));
        } else {
            android.view.View gap = new android.view.View(app);
            r.addView(gap, new LinearLayout.LayoutParams(app.dp(32), 1));
        }
        android.graphics.Bitmap bm = picture != null && thumbs[0] < THUMBS ? thumb(picture) : null;
        if (bm != null) {
            thumbs[0]++;
            android.widget.ImageView iv = new android.widget.ImageView(app);
            iv.setImageBitmap(bm);
            iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(app.dp(40), app.dp(40));
            ip.rightMargin = app.dp(8);
            r.addView(iv, ip);
        }
        TextView t = app.text(name + "\n" + type + " · " + state, 12, false);
        t.setTextColor(state.startsWith("processing") ? 0xFF64B5F6 : state.startsWith("completed") ? 0xFF81C784 : state.startsWith("failed") || state.startsWith("cancelled") ? 0xFFE57373 : MainActivity.FG);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(r);
    }

    static android.graphics.Bitmap thumb(String path) {
        try {
            if (path == null || !path.toLowerCase(java.util.Locale.ROOT).matches(".*\\.(png|jpe?g|webp)$") || !new java.io.File(path).isFile()) return null;
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeFile(path, o);
            int s = 1;
            while (o.outWidth / (s * 2) >= 80 && o.outHeight / (s * 2) >= 80) s *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = s;
            return android.graphics.BitmapFactory.decodeFile(path, o);
        } catch (Throwable t) {
            return null;
        }
    }

    /** The batch running now: its runs done, the one going, the ones pending; the pictures waiting to be sent after it. */
    static void running(MainActivity app, LinearLayout col, BatchQueue q, java.util.List<Tick> ticks) {
        int n = q.runs.size();
        String info = when(q.started) + " · " + SogniSections.app(q.program) + (q.folder != null ? " · folder " + q.folder : "") + " · " + Math.min(q.next, n) + " of " + n + " started"
            + (q.stopping ? " (stopping)" : "");
        heading(app, col, "bf-job:running", "Running · " + SogniSections.app(q.program), info, null, ticks);
        int[] thumbs = {0};
        for (int i = 0; i < n && i < ROWS; i++) {
            String state;
            boolean tickable = false;
            if (q.skipped.contains(Integer.valueOf(i))) state = "cancelled";
            else if (i < q.outcomes.size()) state = q.outcomes.get(i) ? "completed" : "failed";
            else if (i == q.next - 1) state = "processing";
            else {
                state = "pending";
                tickable = i >= q.next;
            }
            String input = i < q.inputPaths.size() ? q.inputPaths.get(i) : null;
            row(app, col, "bf-run:running:" + i, input, BatchSave.nameOf(q, i), BatchSave.type(q.kind, q.avatarRound, i < q.outDirs.size() ? q.outDirs.get(i) : null, BatchSave.nameOf(q, i)), state, tickable, null, i, -1,
                ticks, thumbs);
        }
        if (n > ROWS) col.addView(app.text("… " + (n - ROWS) + " more", 12, false));
        java.util.List<Object[]> waiting;
        synchronized (AutoRender.class) {
            waiting = new java.util.ArrayList<Object[]>(AutoRender.SEND_WAITING);
        }
        for (int i = 0; i < waiting.size() && i < ROWS; i++) {
            Object[] w = waiting.get(i);
            row(app, col, "bf-send:running:" + i, String.valueOf(w[1]), String.valueOf(w[0]), "autosend", "pending (after the batch)", true, null, -1, i, ticks, thumbs);
        }
    }

    /** A kept job: the runs done before it stopped, the runs left, and what was to come after it. */
    static void kept(MainActivity app, LinearLayout col, BatchSave.Kept k, java.util.List<Tick> ticks) {
        String id = k.file == null ? "?" : k.file.getName();
        String state = BatchSave.UNFINISHED.equals(k.state) ? "Unfinished" : BatchSave.CANCELLED.equals(k.state) ? "Cancelled" : k.state;
        String info = when(k.saved) + " · " + SogniSections.app(k.program) + (k.folder != null ? " · folder " + k.folder : "") + " · " + k.said();
        heading(app, col, "bf-job:" + id, state + " · " + SogniSections.app(k.program), info, k, ticks);
        int[] thumbs = {0};
        int shown = 0;
        for (String[] d : k.done) {
            if (shown++ >= ROWS) break;
            row(app, col, "bf-done:" + id, null, d[0], BatchSave.type(k.kind, k.avatarRound, null, d[0]), "1".equals(d[1]) ? "completed" : "failed", false, k, -1, -1, ticks, thumbs);
        }
        for (int i = 0; i < k.runs.size(); i++) {
            if (shown++ >= ROWS) break;
            String input = i < k.inputs.size() && !k.inputs.get(i).isEmpty() ? k.inputs.get(i) : null;
            row(app, col, "bf-run:" + id + ":" + i, input, k.nameAt(i), BatchSave.type(k.kind, k.avatarRound, i < k.outDirs.size() ? k.outDirs.get(i) : null, k.nameAt(i)), "pending", true, k, i, -1, ticks,
                thumbs);
        }
        for (int i = 0; i < k.send.size(); i++) {
            if (shown++ >= ROWS) break;
            row(app, col, "bf-send:" + id + ":" + i, k.send.get(i)[1], k.send.get(i)[0], "autosend", "pending (after the batch)", true, k, -1, i, ticks, thumbs);
        }
        for (String[] c : k.chain) {
            if (shown++ >= ROWS) break;
            row(app, col, "bf-chain:" + id, c[2].isEmpty() ? null : c[2], c[0], "chain", "pending (after the batch)", false, k, -1, -1, ticks, thumbs);
        }
        int all = k.done.size() + k.runs.size() + k.send.size() + k.chain.size();
        if (all > ROWS) col.addView(app.text("… " + (all - ROWS) + " more", 12, false));
    }

    /** Resume: the first job ticked (a kept one) gone on with; a job's file ticked counts as its job. */
    static void resume(MainActivity app, java.util.List<Tick> ticks) {
        BatchSave.Kept pick = null;
        for (Tick t : ticks) if (t.box.isChecked() && t.job != null) {
            pick = t.job;
            break;
        }
        if (pick == null) {
            said = "Tick a cancelled or unfinished job to resume";
            android.widget.Toast.makeText(app, said, 0).show();
            return;
        }
        if (BatchQueue.current() != null) {
            said = "A batch is running: resume when it is over";
            android.widget.Toast.makeText(app, said, 0).show();
            return;
        }
        if (app.pyJav == null) return;
        said = "Resumed: " + pick.said();
        last.dismiss();
        app.pyJav.pkResume(pick);
    }

    /** Cancel: asked first, then the jobs and files ticked let go. */
    static void askCancel(final MainActivity app, final java.util.List<Tick> ticks) {
        int jobs = 0, files = 0;
        for (Tick t : ticks) if (t.box.isChecked()) {
            if (t.run < 0 && t.send < 0) jobs++;
            else files++;
        }
        if (jobs + files == 0) {
            said = "Tick the jobs or files to cancel";
            android.widget.Toast.makeText(app, said, 0).show();
            return;
        }
        String what = (jobs > 0 ? jobs + (jobs == 1 ? " job" : " jobs") : "") + (jobs > 0 && files > 0 ? " and " : "") + (files > 0 ? files + (files == 1 ? " file" : " files") : "");
        cancelAsk = new AlertDialog.Builder(app).setTitle("Cancel?").setMessage("Cancel " + what + "? A file's later steps (its Autosend) are cancelled with it. A cancelled job cannot be resumed.")
            .setPositiveButton("Cancel them", (d, w) -> cancel(app, ticks)).setNegativeButton("Keep", null).show();
    }

    static void cancel(MainActivity app, java.util.List<Tick> ticks) {
        int n = 0;
        java.util.Set<BatchSave.Kept> gone = new java.util.HashSet<BatchSave.Kept>();
        BatchQueue q = BatchQueue.current();
        // Whole jobs first.
        for (Tick t : ticks) if (t.box.isChecked() && t.run < 0 && t.send < 0) {
            if (t.job == null) {
                if (q != null) {
                    q.discard = true;
                    synchronized (AutoRender.class) {
                        AutoRender.SEND_WAITING.clear();
                    }
                    if (app.pyJav != null) app.pyJav.pkStopBatch();
                    BatchSave.clear(app.getFilesDir());
                    n++;
                }
            } else {
                BatchSave.remove(t.job);
                gone.add(t.job);
                n++;
            }
        }
        // Files: from the end, so the indexes before stay right.
        for (int i = ticks.size() - 1; i >= 0; i--) {
            Tick t = ticks.get(i);
            if (!t.box.isChecked() || (t.run < 0 && t.send < 0) || (t.job != null && gone.contains(t.job))) continue;
            if (t.job == null) {
                if (q == null || q.discard) continue;
                if (t.run >= 0 && q.drop(t.run)) {
                    dropFollowing(BatchSave.nameOf(q, t.run), q.inputPaths.size() > t.run ? q.inputPaths.get(t.run) : null);
                    n++;
                } else if (t.send >= 0) {
                    synchronized (AutoRender.class) {
                        if (t.send < AutoRender.SEND_WAITING.size()) {
                            AutoRender.SEND_WAITING.remove(t.send);
                            n++;
                        }
                    }
                }
            } else {
                if (t.run >= 0) BatchSave.cancelRun(t.job, t.run);
                else BatchSave.cancelSend(t.job, t.send);
                n++;
            }
        }
        said = "Cancelled: " + n;
        app.setNow(said);
        show(app);
    }

    /** A cancelled run's later steps: the pictures waiting to be sent on that were made from it. */
    static void dropFollowing(String name, String input) {
        String stem = name == null ? "" : name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
        if (stem.length() < 2) return;
        synchronized (AutoRender.class) {
            for (java.util.Iterator<Object[]> it = AutoRender.SEND_WAITING.iterator(); it.hasNext();) if (String.valueOf(it.next()[0]).startsWith(stem)) it.remove();
        }
    }
}
