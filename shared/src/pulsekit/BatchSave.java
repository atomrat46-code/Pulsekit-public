package pulsekit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * A batch's place kept on disk (batch-resume.txt) before each of its runs: the program, the runs not done
 * yet (the one starting included) and what they need. When the batch ends the file goes; when it does not
 * (no connection to Sogni, Android stopped Pulsekit, a crash) the next start offers to go on from there.
 */
public final class BatchSave {
  private BatchSave() {}

  public static final String FILE = "batch-resume.txt";

  /** Words of the connection failures that pause a batch (kept, to go on later) instead of running on. */
  static final String[] OFFLINE = {"unable to resolve host", "unknownhostexception", "no address associated", "network is unreachable", "failed to connect",
      "connection refused", "software caused connection abort", "connection reset", "sockettimeoutexception", "timeout while connecting"};

  /** A run's verdict or log that says the connection was lost (not a fault of the run itself). */
  public static boolean offline(String text) {
    if (text == null) return false;
    String t = text.toLowerCase(java.util.Locale.ROOT);
    for (String w : OFFLINE) if (t.contains(w)) return true;
    return false;
  }

  /** The batch kept from run `from` (its index) on; nothing when the batch has no such run. */
  public static void save(File dir, BatchQueue q, int from) {
    if (dir == null || q == null || q.joining || from < 0 || from >= q.runs.size()) return;
    Kept k = of(q, from, "unfinished");
    try {
      dir.mkdirs();
      k.write(new File(dir, FILE));
    } catch (Exception ignored) {
      // not kept: the batch only cannot be gone on with later
    }
  }

  /** Stopped (Stop batch, cancelled) batches and the steps after them, kept to go on with: Batch files, Params' Resume. */
  public static final String JOBS = "batch-jobs";
  public static final String UNFINISHED = "unfinished", CANCELLED = "cancelled", PAUSED = "paused";

  /**
   * A batch stopped before its end kept as a job of its own (state `state`): its runs from `from` on, and
   * what was to come after it (SogniChat's Autosend image's pictures, a chain's pictures). Null when nothing is left.
   */
  public static File stash(File dir, BatchQueue q, int from, String state, List<Object[]> sendWaiting) {
    if (dir == null || q == null || q.joining) return null;
    Kept k = of(q, Math.max(0, Math.min(from, q.runs.size())), state);
    if (sendWaiting != null) for (Object[] w : sendWaiting) if (w != null && w.length >= 2) k.send.add(new String[] {String.valueOf(w[0]), String.valueOf(w[1])});
    if (k.runs.isEmpty() && k.send.isEmpty() && k.chain.isEmpty()) return null;
    File jobs = new File(dir, JOBS);
    jobs.mkdirs();
    File f = new File(jobs, k.saved + ".txt");
    for (int n = 1; f.exists(); n++) f = new File(jobs, k.saved + "-" + n + ".txt");
    try {
      k.write(f);
      return f;
    } catch (Exception ex) {
      return null;
    }
  }

  /** The batch `q` from run `from` on, as kept. */
  static Kept of(BatchQueue q, int from, String state) {
    Kept k = new Kept();
    k.state = state;
    k.program = q.program;
    k.uid = q.uid;
    k.join = q.join;
    k.chained = q.chained;
    k.chatAuto = q.chatAuto;
    k.avatarRound = q.avatarRound;
    k.noShow = q.noShow;
    k.kind = q.kind;
    k.doneKey = q.doneKey;
    k.outFolder = q.outFolder;
    k.group = q.group;
    k.folder = q.folder;
    k.total = q.runs.size();
    k.from = from;
    k.saved = System.currentTimeMillis();
    for (int i = 0; i < from && i < q.runs.size(); i++) k.done.add(new String[] {nameOf(q, i), i < q.outcomes.size() ? (q.outcomes.get(i) ? "1" : "0") : "1"});
    for (int i = from; i < q.runs.size(); i++) {
      if (q.skipped.contains(Integer.valueOf(i))) continue;
      k.runs.add(new ArrayList<String>(q.runs.get(i)));
      k.params.add(at(q.params, i));
      k.labels.add(at(q.labels, i));
      k.files.add(at(q.fileNames, i));
      k.inputs.add(at(q.inputPaths, i));
      k.outNames.add(at(q.outNames, i));
      k.outDirs.add(at(q.outDirs, i));
      k.sent.add(at(q.sentPictures, i));
    }
    for (Chain.Item c : q.chainItems) k.chain.add(new String[] {c.label, c.prompt, c.picture == null ? "" : c.picture});
    k.notes.addAll(q.notes);
    return k;
  }

  static String at(List<String> l, int i) {
    String v = i < l.size() ? l.get(i) : null;
    return v == null ? "" : v;
  }

  /** What run `i` of `q` is called: its file, label, or input picture's name; else "run i+1". */
  public static String nameOf(BatchQueue q, int i) {
    String n = at(q.fileNames, i);
    if (n.isEmpty()) n = at(q.labels, i);
    if (n.isEmpty() && !at(q.inputPaths, i).isEmpty()) n = new File(q.inputPaths.get(i)).getName();
    return n.isEmpty() ? "run " + (i + 1) : n;
  }

  /** The batch kept now (the run going on, FILE) and the jobs kept (stopped ones), newest first. */
  public static List<Kept> jobs(File dir) {
    List<Kept> out = new ArrayList<Kept>();
    if (dir == null) return out;
    Kept now = load(dir);
    if (now != null) out.add(now);
    File[] fs = new File(dir, JOBS).listFiles();
    if (fs != null) for (File f : fs) {
      Kept k = read(f);
      if (k != null) out.add(k);
    }
    java.util.Collections.sort(out, new java.util.Comparator<Kept>() {
      public int compare(Kept a, Kept b) {
        return a.saved == b.saved ? 0 : a.saved > b.saved ? -1 : 1;
      }
    });
    return out;
  }

  /** The newest job of `program` (null: none), not counting the batch running now. */
  public static Kept jobOf(File dir, String program) {
    for (Kept k : jobs(dir)) if (k.program.equals(program)) return k;
    return null;
  }

  /** A job let go (Cancel): its file gone. */
  public static void remove(Kept k) {
    if (k != null && k.file != null) k.file.delete();
  }

  /** Run `i` of job `k` cancelled, and the steps after it from that file (its pictures waiting to be sent). False when nothing was left. */
  public static boolean cancelRun(Kept k, int i) {
    if (k == null || i < 0 || i >= k.runs.size()) return false;
    String name = k.nameAt(i);
    String stem = name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
    k.runs.remove(i);
    for (List<String> l : new List[] {k.params, k.labels, k.files, k.inputs, k.outNames, k.outDirs, k.sent}) if (i < l.size()) l.remove(i);
    if (stem.length() > 0) for (java.util.Iterator<String[]> it = k.send.iterator(); it.hasNext();) if (it.next()[0].startsWith(stem)) it.remove();
    k.total = Math.max(0, k.total - 1);
    if (k.runs.isEmpty() && k.send.isEmpty() && k.chain.isEmpty()) {
      remove(k);
      return false;
    }
    try {
      if (k.file != null) k.write(k.file);
    } catch (Exception ignored) {
      // kept as it was
    }
    return true;
  }

  /** A picture waiting to be sent (`n`) cancelled. */
  public static boolean cancelSend(Kept k, int n) {
    if (k == null || n < 0 || n >= k.send.size()) return false;
    k.send.remove(n);
    if (k.runs.isEmpty() && k.send.isEmpty() && k.chain.isEmpty()) {
      remove(k);
      return false;
    }
    try {
      if (k.file != null) k.write(k.file);
    } catch (Exception ignored) {
      // kept as it was
    }
    return true;
  }

  static void line(StringBuilder sb, String key, String value) {
    sb.append(key).append('\t').append(value == null ? "" : value.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t")).append('\n');
  }

  static String unescape(String t) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < t.length(); i++) {
      char c = t.charAt(i);
      if (c == '\\' && i + 1 < t.length()) {
        char n = t.charAt(++i);
        sb.append(n == 'n' ? '\n' : n == 't' ? '\t' : n);
      } else sb.append(c);
    }
    return sb.toString();
  }

  /** The batch ended (done, stopped): nothing to go on with. */
  public static void clear(File dir) {
    if (dir != null) new File(dir, FILE).delete();
  }

  /**
   * Batch `q` over: its kept file deleted, but not another batch's (one started after it, such as the film videos started
   * while it asked Retry failed?: that one was lost when Android closed Pulsekit).
   */
  public static void clear(File dir, BatchQueue q) {
    if (dir == null) return;
    File f = new File(dir, FILE);
    if (q != null && f.isFile()) {
      Kept k = read(f);
      if (k != null && k.uid != 0 && k.uid != q.uid) return;
    }
    f.delete();
  }

  /** A kept batch: its program, how many runs are left of how many, and when it was kept. */
  public static final class Kept {
    public String program = "", state = UNFINISHED;
    public int total, from;
    public long saved, uid;
    public boolean join, chained, chatAuto, avatarRound, noShow;
    public String doneKey, outFolder, group, folder, kind;
    /** Where it is kept (FILE: the batch going on or left behind; a job file: a stopped one). */
    public File file;
    public final List<List<String>> runs = new ArrayList<List<String>>();
    public final List<String> params = new ArrayList<String>(), labels = new ArrayList<String>(), files = new ArrayList<String>(), notes = new ArrayList<String>();
    public final List<String> inputs = new ArrayList<String>(), outNames = new ArrayList<String>(), outDirs = new ArrayList<String>(), sent = new ArrayList<String>();
    /** The runs done before it was kept: {name, "1" succeeded / "0" failed}. */
    public final List<String[]> done = new ArrayList<String[]>();
    /** Pictures waiting to be sent on (SogniChat's Autosend image): {name, path}. */
    public final List<String[]> send = new ArrayList<String[]>();
    /** A chain's pictures or prompts waiting: {label, prompt, picture}. */
    public final List<String[]> chain = new ArrayList<String[]>();

    public int left() {
      return this.runs.size();
    }

    /** What run `i` left is called. */
    public String nameAt(int i) {
      String n = at(this.files, i);
      if (n.isEmpty()) n = at(this.labels, i);
      if (n.isEmpty() && !at(this.inputs, i).isEmpty()) n = new File(this.inputs.get(i)).getName();
      return n.isEmpty() ? "run " + (this.from + i + 1) : n;
    }

    /** "SogniPadd: 23 of 62 runs left (from 40, a.txt)". */
    public String said() {
      String s = SogniSections.app(this.program) + ": " + this.left() + " of " + this.total + " runs left" + (this.labels.isEmpty() || this.labels.get(0).isEmpty() ? "" : " (from " + this.labels.get(0) + ")");
      if (!this.send.isEmpty()) s += ", then " + AutoRender.AUTOSEND + " of " + this.send.size() + (this.send.size() == 1 ? " picture" : " pictures");
      if (!this.chain.isEmpty()) s += ", then a chain of " + this.chain.size();
      return s;
    }

    void write(File f) throws java.io.IOException {
      StringBuilder sb = new StringBuilder();
      line(sb, "program", this.program);
      if (this.uid != 0) line(sb, "uid", String.valueOf(this.uid));
      line(sb, "state", this.state);
      line(sb, "join", this.join ? "1" : "");
      line(sb, "chained", this.chained ? "1" : "");
      line(sb, "chatAuto", this.chatAuto ? "1" : "");
      line(sb, "avatarRound", this.avatarRound ? "1" : "");
      line(sb, "noShow", this.noShow ? "1" : "");
      line(sb, "kind", this.kind);
      line(sb, "doneKey", this.doneKey);
      line(sb, "outFolder", this.outFolder);
      line(sb, "group", this.group);
      line(sb, "folder", this.folder);
      line(sb, "total", String.valueOf(this.total));
      line(sb, "from", String.valueOf(this.from));
      line(sb, "saved", String.valueOf(this.saved));
      for (String[] d : this.done) line(sb, "done", d[0] + "\u001f" + d[1]);
      for (int i = 0; i < this.runs.size(); i++) {
        line(sb, "run", String.join("\u001f", this.runs.get(i)));
        line(sb, "params", at(this.params, i));
        line(sb, "label", at(this.labels, i));
        line(sb, "file", at(this.files, i));
        line(sb, "input", at(this.inputs, i));
        line(sb, "outName", at(this.outNames, i));
        line(sb, "outDir", at(this.outDirs, i));
        line(sb, "sent", at(this.sent, i));
      }
      for (String[] w : this.send) line(sb, "send", w[0] + "\u001f" + w[1]);
      for (String[] c : this.chain) line(sb, "chain", c[0] + "\u001f" + c[1] + "\u001f" + c[2]);
      for (String n : this.notes) line(sb, "note", n);
      File tmp = new File(f.getPath() + ".tmp");
      java.nio.file.Files.write(tmp.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
      if (!tmp.renameTo(f)) {
        java.nio.file.Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
        tmp.delete();
      }
      this.file = f;
    }
  }

  /** The kept batch, or null. */
  public static Kept load(File dir) {
    return dir == null ? null : read(new File(dir, FILE));
  }

  /** A kept batch's file read (null: none, or nothing left in it). */
  public static Kept read(File f) {
    try {
      if (!f.isFile()) return null;
      Kept k = new Kept();
      k.file = f;
      for (String raw : new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).split("\n")) {
        int tab = raw.indexOf('\t');
        if (tab < 0) continue;
        String key = raw.substring(0, tab), v = unescape(raw.substring(tab + 1));
        if (key.equals("program")) k.program = v;
        else if (key.equals("state")) k.state = v.isEmpty() ? UNFINISHED : v;
        else if (key.equals("join")) k.join = v.equals("1");
        else if (key.equals("chained")) k.chained = v.equals("1");
        else if (key.equals("chatAuto")) k.chatAuto = v.equals("1");
        else if (key.equals("avatarRound")) k.avatarRound = v.equals("1");
        else if (key.equals("noShow")) k.noShow = v.equals("1");
        else if (key.equals("kind")) k.kind = v.isEmpty() ? null : v;
        else if (key.equals("doneKey")) k.doneKey = v.isEmpty() ? null : v;
        else if (key.equals("outFolder")) k.outFolder = v.isEmpty() ? null : v;
        else if (key.equals("group")) k.group = v.isEmpty() ? null : v;
        else if (key.equals("folder")) k.folder = v.isEmpty() ? null : v;
        else if (key.equals("total")) k.total = Integer.parseInt(v.trim());
        else if (key.equals("from")) k.from = Integer.parseInt(v.trim());
        else if (key.equals("saved")) k.saved = Long.parseLong(v.trim());
        else if (key.equals("uid")) k.uid = Long.parseLong(v.trim());
        else if (key.equals("run")) {
          List<String> args = new ArrayList<String>();
          if (!v.isEmpty()) for (String a : v.split("\u001f", -1)) args.add(a);
          k.runs.add(args);
        }
        else if (key.equals("params")) k.params.add(v);
        else if (key.equals("label")) k.labels.add(v);
        else if (key.equals("file")) k.files.add(v);
        else if (key.equals("input")) k.inputs.add(v);
        else if (key.equals("outName")) k.outNames.add(v);
        else if (key.equals("outDir")) k.outDirs.add(v);
        else if (key.equals("sent")) k.sent.add(v);
        else if (key.equals("note")) k.notes.add(v);
        else if (key.equals("done") || key.equals("send") || key.equals("chain")) {
          String[] p = v.split("\u001f", -1);
          if (key.equals("done")) k.done.add(new String[] {p[0], p.length > 1 ? p[1] : "1"});
          else if (key.equals("send") && p.length >= 2) k.send.add(new String[] {p[0], p[1]});
          else if (key.equals("chain") && p.length >= 3) k.chain.add(new String[] {p[0], p[1], p[2]});
        }
      }
      // (v947-v948 ran a Batch log's texts as one SogniChat run a text: such a batch kept is not gone on with; Batch log
      // runs them in one SogniChat run now, Skip already processed leaving out the ones answered.)
      if ("SogniChat.java".equals(k.program) && k.doneKey != null && k.doneKey.replace('\\', '/').contains("/from-batch/")) return null;
      return k.program.isEmpty() || k.runs.isEmpty() && k.send.isEmpty() && k.chain.isEmpty() ? null : k;
    } catch (Exception ex) {
      return null;
    }
  }

  /** The kept batch as a batch again (its Params rows `ps`), ready to go on with its first run left. */
  public static BatchQueue resume(Kept k, List<ProgramParams.Param> ps) {
    boolean byParams = false;
    for (String p : k.params) if (p != null && !p.isEmpty()) byParams = true;
    BatchQueue q = BatchQueue.restore(k.program, ps, k.runs, byParams ? k.params : null, k.labels, k.files, k.doneKey);
    q.join = k.join;
    q.chained = k.chained;
    q.outFolder = k.outFolder;
    q.group = k.group;
    q.folder = k.folder;
    q.chatAuto = k.chatAuto;
    q.avatarRound = k.avatarRound;
    q.noShow = k.noShow;
    q.kind = k.kind;
    if (nonEmpty(k.inputs)) q.inputPaths.addAll(k.inputs);
    if (nonEmpty(k.outNames)) for (String n : k.outNames) q.outNames.add(n.isEmpty() ? null : n);
    if (nonEmpty(k.outDirs)) q.outDirs.addAll(k.outDirs);
    if (nonEmpty(k.sent)) q.sentPictures.addAll(k.sent);
    for (String[] c : k.chain) q.chainItems.add(new Chain.Item(c[0], c[1], c[2].isEmpty() ? null : c[2]));
    q.notes.addAll(k.notes);
    q.notes.add("Gone on with a kept batch: " + k.left() + " of " + k.total + " runs");
    return q;
  }

  /**
   * What kind of run (Batch files): autosend, avatar, background, random_avatar, action, or result_pic
   * (a picture of a program's own run), by the batch's kind, its avatar round and the run's folder and name.
   */
  public static String type(String kind, boolean avatarRound, String outDir, String name) {
    String k = kind == null ? "" : kind.toLowerCase(java.util.Locale.ROOT);
    String n = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT);
    String d = outDir == null ? "" : outDir.toLowerCase(java.util.Locale.ROOT);
    if (k.startsWith("autosend") || n.contains("_autosend")) return n.contains("_autosend2") || k.contains("2") ? "autosend2" : "autosend";
    if (k.startsWith("edit")) return "edit";
    if (k.startsWith("chain")) return "chain";
    if (n.contains("random_avatar") || n.contains("random avatar")) return "random_avatar";
    if (avatarRound) {
      if (d.contains("background") || n.contains("background")) return "background";
      if (n.contains("action")) return "action";
      return "avatar";
    }
    if (n.contains("_action")) return "action";
    return "result_pic";
  }

  static boolean nonEmpty(List<String> l) {
    for (String v : l) if (v != null && !v.isEmpty()) return true;
    return false;
  }

  /** The pictures a job had waiting to be sent on, back in line for SogniChat's Autosend image. */
  public static int sendAgain(Kept k) {
    int n = 0;
    for (String[] w : k.send) if (new File(w[1]).isFile()) {
      synchronized (AutoRender.class) {
        boolean there = false;
        for (Object[] x : AutoRender.SEND_WAITING) if (w[1].equals(x[1]) || w[0].equals(x[0])) there = true;
        if (there) continue;
        AutoRender.SEND_WAITING.add(new Object[] {w[0], w[1], null});
      }
      n++;
    }
    return n;
  }
}
