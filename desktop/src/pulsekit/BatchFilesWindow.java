package pulsekit;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

/**
 * File > Batch files (as the phone's): the batch running, its runs one by one (completed / processing / pending), a
 * program running many files in one run (SogniChat's input folder), and the last batch that is over when nothing runs.
 * The batches stopped (cancelled) or left unfinished (Pulsekit closed, no connection) with their runs left; the jobs
 * ticked are resumed (Resume) or cancelled (Cancel, asked first), as the phone's.
 */
final class BatchFilesWindow {
  private BatchFilesWindow() {}

  static final String TITLE = "Batch files", LAST = "Last completed batch", RUNNING_NOW = "Running now: ";
  static final int ROWS = 150;
  static JDialog last;
  /** What it said last; the scenarios' answer to Cancel's question. */
  static volatile String said = "";
  static Boolean sure;

  /** A tick: the whole batch (run -1) or one of its runs. */
  static final class Tick {
    final BatchSave.Kept job;
    final int run, send;
    final JCheckBox box;

    Tick(int run, JCheckBox box) {
      this(null, run, -1, box);
    }

    Tick(BatchSave.Kept job, int run, int send, JCheckBox box) {
      this.job = job;
      this.run = run;
      this.send = send;
      this.box = box;
    }
  }

  static void show(final Pulsekit app) {
    if (last != null) last.dispose();
    final JDialog d = new JDialog(app, TITLE, false);
    last = d;
    d.setName("batch-files");
    final List<Tick> ticks = new ArrayList<Tick>();
    JPanel col = new JPanel();
    col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
    BatchQueue q = BatchQueue.current();
    if (q != null) running(col, q, ticks);
    boolean going = false;
    for (java.util.Map.Entry<String, PyJav.Shown> r : PyJav.RUNNING.entrySet()) {
      PyJav.Shown s = r.getValue();
      if (s == null || s.live == null || s.live.done || s.live.aborted()) continue;
      if (q != null && q.program.equals(r.getKey())) continue;
      String news = JavaRun.news(s.live.text());
      JLabel t = new JLabel(RUNNING_NOW + SogniSections.app(r.getKey()) + (news == null ? "" : " · " + news));
      t.setName("bf-program-running:" + r.getKey());
      t.setFont(t.getFont().deriveFont(java.awt.Font.BOLD));
      col.add(t);
      going = true;
    }
    for (BatchSave.Kept k : BatchSave.jobs(PromptDb.dir())) {
      // (The running batch's own place is the batch above.)
      if (q != null && k.file != null && k.file.getName().equals(BatchSave.FILE)) continue;
      kept(col, k, ticks);
    }
    if (ticks.isEmpty()) {
      col.add(new JLabel(going ? "No other batches running, pending or cancelled." : "No batches running, pending or cancelled."));
      String over = null;
      try {
        over = BatchLog.lastOver();
      } catch (Exception ignored) {
        // nothing more said
      }
      if (over != null) {
        JLabel head = new JLabel(LAST);
        head.setFont(head.getFont().deriveFont(java.awt.Font.BOLD));
        col.add(head);
        javax.swing.JTextArea about = new javax.swing.JTextArea(over);
        about.setName("batchfiles-last");
        about.setEditable(false);
        about.setAlignmentX(0f);
        col.add(about);
      }
    }
    JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
    JButton resume = new JButton("Resume");
    resume.setName("batch-files-resume");
    resume.addActionListener(e -> resume(app, ticks));
    JButton cancel = new JButton("Cancel");
    cancel.setName("batch-files-cancel");
    cancel.addActionListener(e -> cancel(app, ticks));
    JButton refresh = new JButton("Refresh");
    refresh.setName("batch-files-refresh");
    refresh.addActionListener(e -> show(app));
    JButton close = new JButton("Close");
    close.addActionListener(e -> d.dispose());
    south.add(resume);
    south.add(cancel);
    south.add(refresh);
    south.add(close);
    d.getContentPane().add(new JScrollPane(col), BorderLayout.CENTER);
    d.getContentPane().add(south, BorderLayout.SOUTH);
    d.setSize(620, 560);
    d.setLocationRelativeTo(app);
    d.setVisible(true);
  }

  static void running(JPanel col, BatchQueue q, List<Tick> ticks) {
    int n = q.runs.size();
    JCheckBox head = new JCheckBox("Running · " + SogniSections.app(q.program));
    head.setName("bf-job:running");
    head.setFont(head.getFont().deriveFont(java.awt.Font.BOLD));
    col.add(head);
    ticks.add(new Tick(-1, head));
    col.add(new JLabel("    " + new java.text.SimpleDateFormat("d.M.yyyy HH:mm", java.util.Locale.ROOT).format(new java.util.Date(q.started)) + " · "
        + (q.folder != null ? "folder " + q.folder + " · " : "") + Math.min(q.next, n) + " of " + n + " started" + (q.stopping ? " (stopping)" : "")));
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
      String line = BatchSave.nameOf(q, i) + "  · " + BatchSave.type(q.kind, q.avatarRound, i < q.outDirs.size() ? q.outDirs.get(i) : null, BatchSave.nameOf(q, i)) + " · " + state;
      if (tickable) {
        JCheckBox b = new JCheckBox(line);
        b.setName("bf-run:running:" + i);
        col.add(b);
        ticks.add(new Tick(i, b));
      } else {
        JLabel l = new JLabel("      " + line);
        l.setForeground(state.startsWith("processing") ? new java.awt.Color(0x64B5F6) : state.startsWith("completed") ? new java.awt.Color(0x81C784)
            : state.startsWith("failed") || state.startsWith("cancelled") ? new java.awt.Color(0xE57373) : l.getForeground());
        col.add(l);
      }
    }
    if (n > ROWS) col.add(new JLabel("… " + (n - ROWS) + " more"));
  }

  /** A kept job: the runs done before it stopped, the runs left, and what was to come after it. */
  static void kept(JPanel col, BatchSave.Kept k, List<Tick> ticks) {
    String id = k.file == null ? "?" : k.file.getName();
    String state = BatchSave.UNFINISHED.equals(k.state) ? "Unfinished" : BatchSave.CANCELLED.equals(k.state) ? "Cancelled" : k.state;
    JCheckBox head = new JCheckBox(state + " \u00b7 " + SogniSections.app(k.program));
    head.setName("bf-job:" + id);
    head.setFont(head.getFont().deriveFont(java.awt.Font.BOLD));
    col.add(head);
    ticks.add(new Tick(k, -1, -1, head));
    col.add(new JLabel("    " + new java.text.SimpleDateFormat("d.M.yyyy HH:mm", java.util.Locale.ROOT).format(new java.util.Date(k.saved)) + " \u00b7 "
        + (k.folder != null ? "folder " + k.folder + " \u00b7 " : "") + k.said()));
    int shown = 0;
    for (String[] d : k.done) {
      if (shown++ >= ROWS) break;
      col.add(new JLabel("      " + d[0] + "  \u00b7 " + BatchSave.type(k.kind, k.avatarRound, null, d[0]) + " \u00b7 " + ("1".equals(d[1]) ? "completed" : "failed")));
    }
    for (int i = 0; i < k.runs.size(); i++) {
      if (shown++ >= ROWS) break;
      JCheckBox b = new JCheckBox(k.nameAt(i) + "  \u00b7 " + BatchSave.type(k.kind, k.avatarRound, i < k.outDirs.size() ? k.outDirs.get(i) : null, k.nameAt(i)) + " \u00b7 pending");
      b.setName("bf-run:" + id + ":" + i);
      col.add(b);
      ticks.add(new Tick(k, i, -1, b));
    }
    for (int i = 0; i < k.send.size(); i++) {
      if (shown++ >= ROWS) break;
      JCheckBox b = new JCheckBox(k.send.get(i)[0] + "  \u00b7 autosend \u00b7 pending (after the batch)");
      b.setName("bf-send:" + id + ":" + i);
      col.add(b);
      ticks.add(new Tick(k, -1, i, b));
    }
    for (String[] c : k.chain) {
      if (shown++ >= ROWS) break;
      col.add(new JLabel("      " + c[0] + "  \u00b7 chain \u00b7 pending (after the batch)"));
    }
    int all = k.done.size() + k.runs.size() + k.send.size() + k.chain.size();
    if (all > ROWS) col.add(new JLabel("\u2026 " + (all - ROWS) + " more"));
  }

  /** Resume: the first job ticked (a kept one) gone on with; a job's run ticked counts as its job. */
  static void resume(Pulsekit app, List<Tick> ticks) {
    BatchSave.Kept pick = null;
    for (Tick t : ticks) if (t.box.isSelected() && t.job != null) {
      pick = t.job;
      break;
    }
    if (pick == null) {
      said = "Tick a cancelled or unfinished job to resume";
      if (sure == null) JOptionPane.showMessageDialog(last, said);
      return;
    }
    if (BatchQueue.current() != null) {
      said = "A batch is running: resume when it is over";
      if (sure == null) JOptionPane.showMessageDialog(last, said);
      return;
    }
    said = "Resumed: " + pick.said();
    last.dispose();
    app.pyJav.resume(pick);
  }

  /** Cancel: asked first; the whole batch (stopped after the run in progress) or the runs ticked dropped. */
  static void cancel(Pulsekit app, List<Tick> ticks) {
    int jobs = 0, runs = 0;
    for (Tick t : ticks) if (t.box.isSelected()) {
      if (t.run < 0) jobs++;
      else runs++;
    }
    if (jobs + runs == 0) {
      said = "Tick the batch or its runs to cancel";
      JOptionPane.showMessageDialog(last, said);
      return;
    }
    if (sure == null && JOptionPane.showConfirmDialog(last, "Cancel " + (jobs > 0 ? jobs + (jobs == 1 ? " job" : " jobs") + (runs > 0 ? " and " : "") : "") + (runs > 0 ? runs + (runs == 1 ? " run" : " runs") : "")
        + "? A cancelled job cannot be resumed.", "Cancel?",
        JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
    if (sure != null && !sure) return;
    BatchQueue q = BatchQueue.current();
    int n = 0;
    // Kept jobs: whole ones first, then their runs (from the end, so the indexes before stay right).
    java.util.Set<BatchSave.Kept> gone = new java.util.HashSet<BatchSave.Kept>();
    for (Tick t : ticks) if (t.box.isSelected() && t.job != null && t.run < 0 && t.send < 0) {
      BatchSave.remove(t.job);
      gone.add(t.job);
      n++;
    }
    for (int i = ticks.size() - 1; i >= 0; i--) {
      Tick t = ticks.get(i);
      if (!t.box.isSelected() || t.job == null || gone.contains(t.job) || (t.run < 0 && t.send < 0)) continue;
      if (t.run >= 0) BatchSave.cancelRun(t.job, t.run);
      else BatchSave.cancelSend(t.job, t.send);
      n++;
    }
    boolean runningTicked = false;
    for (Tick t : ticks) runningTicked |= t.job == null && t.box.isSelected() && t.run < 0;
    if (q != null) {
      if (runningTicked) {
        q.discard = true;
        app.pyJav.stopBatch();
        BatchSave.clear(PromptDb.dir());
        n++;
      } else for (int i = ticks.size() - 1; i >= 0; i--) {
        Tick t = ticks.get(i);
        if (t.job == null && t.box.isSelected() && t.run >= 0 && q.drop(t.run)) n++;
      }
    }
    said = "Cancelled: " + n;
    app.setNow(said);
    show(app);
  }
}
