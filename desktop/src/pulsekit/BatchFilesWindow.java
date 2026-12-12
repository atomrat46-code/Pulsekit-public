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
 * The runs ticked (or the whole batch) are cancelled (asked first). The desktop keeps no stopped batches to resume yet.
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
    final int run;
    final JCheckBox box;

    Tick(int run, JCheckBox box) {
      this.run = run;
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
    JButton cancel = new JButton("Cancel");
    cancel.setName("batch-files-cancel");
    cancel.addActionListener(e -> cancel(app, ticks));
    JButton refresh = new JButton("Refresh");
    refresh.setName("batch-files-refresh");
    refresh.addActionListener(e -> show(app));
    JButton close = new JButton("Close");
    close.addActionListener(e -> d.dispose());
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
    if (sure == null && JOptionPane.showConfirmDialog(last, "Cancel " + (jobs > 0 ? "the batch" : runs + (runs == 1 ? " run" : " runs")) + "?", "Cancel?",
        JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
    if (sure != null && !sure) return;
    BatchQueue q = BatchQueue.current();
    int n = 0;
    if (q != null) {
      if (jobs > 0) {
        q.discard = true;
        app.pyJav.stopBatch();
        n = 1;
      } else for (int i = ticks.size() - 1; i >= 0; i--) {
        Tick t = ticks.get(i);
        if (t.box.isSelected() && t.run >= 0 && q.drop(t.run)) n++;
      }
    }
    said = "Cancelled: " + n;
    app.setNow(said);
    show(app);
  }
}
