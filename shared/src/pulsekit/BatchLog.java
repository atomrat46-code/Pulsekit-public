package pulsekit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * File > Logs' Batches: one entry a batch (Run sections, an input folder, Auto render, a chain,
 * SogniChat's folder), written again as it goes: the program, where its files come from, its state
 * (running, finished, stopped, paused, interrupted) and each run's state (done, failed, running,
 * waiting) with its time and result. Written whether or not Logging on is ticked. An entry still
 * "running" when Pulsekit starts again was interrupted (Android closed Pulsekit): said so, and the
 * kept batch (BatchSave) or Skip already processed goes on from there.
 */
public final class BatchLog {
  private BatchLog() {}

  public static final String TYPE = "Batches";
  /** A batch log left "running" by a Pulsekit that was stopped (Android ended it for memory): said so on its State line. */
  public static final String UNFINISHED = "unfinished (Pulsekit stopped before it was over)";
  private static boolean unfinishedMarked;

  /**
   * Once a process: the batch logs still "running" (no batch can be running yet in a process just started) marked unfinished.
   * How many were.
   */
  public static synchronized int markUnfinished() {
    if (unfinishedMarked) return 0;
    unfinishedMarked = true;
    int n = 0;
    for (Logs.Entry e : Logs.entries(TYPE)) {
      try {
        String t = new String(java.nio.file.Files.readAllBytes(e.file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
        if (!t.contains("\nState: " + RUNNING + "\n")) continue;
        java.nio.file.Files.write(e.file.toPath(), t.replace("\nState: " + RUNNING + "\n", "\nState: " + UNFINISHED + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        n++;
      } catch (Exception ignored) {
        // left as it is
      }
    }
    return n;
  }
  /** The line above a block after the runs (SogniChat's avatars and backgrounds). */
  public static final String SEPARATOR = "\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500";
  public static final String RUNNING = "running", DONE = "done", FAILED = "failed", WAITING = "waiting", NOT_RUN = "not run";

  /** One batch's entry. */
  public static final class Entry {
    File file;
    String title;
    /** The first line: where the files come from and go ("Folders: source ... | answers ... | pictures ..."), or null. */
    String folders;
    String state = RUNNING;
    final long started = System.currentTimeMillis();
    /** Its number (Batch 12), counted on from the batches before. */
    int number;
    /** The files it names, by name: where each is (a path, Download/..., or a content:// address); written as hidden @file lines. */
    final java.util.Map<String, String> files = new java.util.LinkedHashMap<String, String>();

    /** "Batch 12: SogniPadd: input folder glamourize (3 runs)". */
    String heading() {
      return "Batch " + this.number + ": " + this.title;
    }

    /** A file the entry names and where it is (a tap on its name in File > Logs opens its preview). */
    public synchronized void file(String name, String where) {
      if (name == null || where == null || name.isEmpty()) return;
      this.files.put(name, where);
    }

    /** As above, written at once (a file's address known later: an answer renamed). */
    public synchronized void fileNow(String name, String where) {
      this.file(name, where);
      this.write();
    }
    final List<String> about = new ArrayList<String>();
    final List<String> labels = new ArrayList<String>(), states = new ArrayList<String>(), notes = new ArrayList<String>();
    final List<Long> times = new ArrayList<Long>();

    synchronized String text() {
      int done = 0, failed = 0, running = 0, waiting = 0;
      for (String s : this.states) {
        if (s.equals(DONE)) done++;
        else if (s.equals(FAILED)) failed++;
        else if (s.equals(RUNNING)) running++;
        else waiting++;
      }
      StringBuilder sb = new StringBuilder();
      sb.append("Batch ").append(this.number).append(' ').append(new java.text.SimpleDateFormat("ddMMyyyy HH:mm:ss", java.util.Locale.ROOT).format(new java.util.Date(this.started))).append('\n');
      if (this.folders != null) sb.append(this.folders).append('\n');
      sb.append("State: ").append(this.state).append('\n');
      sb.append("Started: ").append(Logs.time(this.started)).append('\n');
      sb.append("Runs: ").append(this.labels.size()).append(" (").append(done).append(" done, ").append(failed).append(" failed, ")
          .append(running).append(" running, ").append(waiting).append(" not run yet)\n");
      for (String a : this.about) sb.append(a).append('\n');
      sb.append('\n');
      int w = String.valueOf(this.labels.size()).length();
      for (int i = 0; i < this.labels.size(); i++) {
        String n = String.valueOf(i + 1);
        while (n.length() < w) n = " " + n;
        String st = this.states.get(i);
        String pad = st;
        while (pad.length() < 8) pad += " ";
        long t = this.times.get(i).longValue();
        sb.append(n).append("  ").append(pad).append(t > 0 ? Logs.time(t).substring(11) : "        ").append("  ").append(this.labels.get(i));
        String note = this.notes.get(i);
        if (note != null && !note.isEmpty()) sb.append("  → ").append(note);
        sb.append('\n');
      }
      // Lines after the runs (SogniChat's avatars and backgrounds made from its answers).
      if (!this.tail.isEmpty()) sb.append('\n');
      for (String a : this.tail) sb.append(a).append('\n');
      // Where its files are (not shown: File > Logs makes their names open previews).
      for (java.util.Map.Entry<String, String> f : this.files.entrySet()) sb.append(FILE_MARK).append(f.getKey()).append('\t').append(f.getValue()).append('\n');
      return sb.toString();
    }

    /** Written again (its file kept: the same entry). */
    synchronized void write() {
      String body = this.text();
      if (this.file == null) {
        this.file = Logs.put(TYPE, this.heading(), body);
        return;
      }
      try {
        String old = new String(java.nio.file.Files.readAllBytes(this.file.toPath()), StandardCharsets.UTF_8);
        int head = old.indexOf("\n\n");
        // (Its title as it is now: Auto render's is known once its answers are.)
        String top = head < 0 ? "Type: " + TYPE + "\nTitle: " + this.heading() : old.substring(0, head).replaceFirst("(?m)^Title: .*$", java.util.regex.Matcher.quoteReplacement("Title: " + Logs.oneLine(this.heading())));
        java.nio.file.Files.write(this.file.toPath(), (top + "\n\n" + body + "\n").getBytes(StandardCharsets.UTF_8));
      } catch (Exception ex) {
        // a new entry instead
        this.file = Logs.put(TYPE, this.heading(), body);
      }
    }

    /** Run `i`'s state (and its result or why), written at once. */
    public synchronized void run(int i, String state, String note) {
      if (i < 0 || i >= this.labels.size()) return;
      this.states.set(i, state);
      this.times.set(i, Long.valueOf(System.currentTimeMillis()));
      if (note != null) this.notes.set(i, note.length() > 160 ? note.substring(0, 160) + "…" : note);
      this.write();
    }

    /** The batch's state: finished, stopped, paused...; the runs still running then "not run" when it ended. */
    public synchronized void state(String s, boolean over) {
      this.state = s;
      if (over) for (int i = 0; i < this.states.size(); i++) if (this.states.get(i).equals(RUNNING)) this.states.set(i, NOT_RUN);
      this.write();
    }

    final List<String> tail = new ArrayList<String>();

    /** A block after the runs, below a line ("────" then its head and its lines), put there again in place of the one before. */
    public synchronized void block(String head, List<String> lines) {
      int at = this.tail.indexOf(head);
      if (at >= 0) {
        int start = at > 0 && this.tail.get(at - 1).equals(SEPARATOR) ? at - 1 : at, end = at + 1;
        while (end < this.tail.size() && this.tail.get(end).startsWith("  ")) end++;
        this.tail.subList(start, end).clear();
      }
      if (lines == null || lines.isEmpty()) {
        this.write();
        return;
      }
      this.tail.add(SEPARATOR);
      this.tail.add(head);
      for (String l : lines) this.tail.add("  " + l);
      this.write();
    }

    /** A line after the runs, written at once. */
    public synchronized void addAfter(String line) {
      this.tail.add(line);
      this.write();
    }

    public synchronized void add(String line) {
      this.about.add(line);
      this.write();
    }

    /** Run `i`'s label changed (the trace once its pictures are known), written at once. */
    public synchronized void label(int i, String label) {
      if (i < 0 || i >= this.labels.size() || label == null) return;
      this.labels.set(i, label);
      this.write();
    }

    /** The first line (the folders), written at once. */
    public synchronized void folders(String line) {
      this.folders = line;
      this.write();
    }

    /** Index of the run labelled `label`, or -1. */
    public synchronized int indexOf(String label) {
      return this.labels.indexOf(label);
    }
  }

  /** A batch begun: its title ("SogniPadd: input folder glamourize"), its runs' labels, more lines about it. */
  public static Entry begin(String title, List<String> labels, List<String> about) {
    Entry e = new Entry();
    e.title = title;
    e.number = nextNumber();
    if (about != null) e.about.addAll(about);
    if (labels != null) for (String l : labels) {
      e.labels.add(l == null || l.isEmpty() ? "(run " + (e.labels.size() + 1) + ")" : l);
      e.states.add(WAITING);
      e.notes.add("");
      e.times.add(Long.valueOf(0));
    }
    e.write();
    return e;
  }

  /** A hidden line naming a file and where it is ("@file Testi_5.png<TAB>Download/Batches/Testi_5.png"). */
  public static final String FILE_MARK = "@file ";
  /** A hidden line with a named text that has no file ("@text Testi_5.txt<TAB>its text, \\n for its lines"): a tap on the name shows it. */
  public static final String TEXT_MARK = "@text ";

  /** The hidden line for a text with no file. */
  public static String textLine(String name, String text) {
    return TEXT_MARK + name + '\t' + (text == null ? "" : text).replace("\\", "\\\\").replace("\r", "").replace("\n", "\\n").replace("\t", " ") + '\n';
  }

  /** The texts an entry's @text lines hold, by name. */
  public static java.util.Map<String, String> texts(String text) {
    java.util.Map<String, String> out = new java.util.LinkedHashMap<String, String>();
    if (text == null || text.indexOf(TEXT_MARK) < 0) return out;
    for (String line : text.split("\n")) {
      if (!line.startsWith(TEXT_MARK)) continue;
      int tab = line.indexOf('\t');
      if (tab <= TEXT_MARK.length()) continue;
      String v = line.substring(tab + 1);
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < v.length(); i++) {
        char c = v.charAt(i);
        if (c == '\\' && i + 1 < v.length()) {
          char n = v.charAt(++i);
          sb.append(n == 'n' ? '\n' : n);
        } else sb.append(c);
      }
      out.put(line.substring(TEXT_MARK.length(), tab), sb.toString());
    }
    return out;
  }
  static final String NUMBER_FILE = "batch-number.txt";

  /** The next batch's number (kept in the logs folder: Batch 1, 2, 3... across starts). */
  static synchronized int nextNumber() {
    File f = new File(Logs.dir(), NUMBER_FILE);
    int n = 0;
    try {
      if (f.isFile()) n = Integer.parseInt(new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).trim());
    } catch (Exception ignored) {
      // from 1
    }
    n++;
    try {
      f.getParentFile().mkdirs();
      java.nio.file.Files.write(f.toPath(), String.valueOf(n).getBytes(StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // counted again next time
    }
    return n;
  }

  /** An entry's text as File > Logs shows it (without its hidden @file lines). */
  public static String shown(String text) {
    if (text == null || text.indexOf(FILE_MARK) < 0 && text.indexOf(TEXT_MARK) < 0) return text;
    StringBuilder sb = new StringBuilder();
    for (String line : text.split("\n", -1)) if (!line.startsWith(FILE_MARK) && !line.startsWith(TEXT_MARK)) sb.append(line).append('\n');
    return sb.toString().replaceAll("\n+$", "\n");
  }

  /** The files an entry's text names and where each is (its @file lines). */
  public static java.util.Map<String, String> files(String text) {
    java.util.Map<String, String> out = new java.util.LinkedHashMap<String, String>();
    if (text == null) return out;
    for (String line : text.split("\n")) {
      if (!line.startsWith(FILE_MARK)) continue;
      int tab = line.indexOf('\t');
      if (tab > FILE_MARK.length()) out.put(line.substring(FILE_MARK.length(), tab), line.substring(tab + 1));
    }
    return out;
  }

  /** Where `name` first appears in `shown` from `from` on, as a whole name (not inside a longer one); -1 when not there. */
  public static int nameAt(String shown, String name, int from) {
    int at = shown.indexOf(name, from);
    while (at >= 0) {
      boolean before = at == 0 || !Character.isLetterOrDigit(shown.charAt(at - 1)) && shown.charAt(at - 1) != '_' && shown.charAt(at - 1) != '-';
      int end = at + name.length();
      boolean after = end >= shown.length() || !Character.isLetterOrDigit(shown.charAt(end)) && shown.charAt(end) != '_';
      if (before && after) return at;
      at = shown.indexOf(name, at + 1);
    }
    return -1;
  }

  /** The batch log's line for the blended avatars. */
  public static String blendedSaid(List<String> names, String picture) {
    return "Blended" + (picture == null ? "" : " with " + picture) + " (Blend with other): " + names.size() + " avatar" + (names.size() == 1 ? "" : "s") + ": "
        + String.join(", ", names);
  }

  /** The trace arrow: source picture --> answer --> picture made. */
  public static final String ARROW = " --> ";

  /** A BatchQueue's entry (its program, where its runs come from, the runs' labels; Auto render: each answer's source picture first). */
  public static Entry begin(BatchQueue q) {
    Entry e = beginPlain(q);
    // Auto render of SogniChat's answers: each run "source picture --> answer", the folders first.
    boolean traced = false;
    for (int i = 0; i < e.labels.size(); i++) {
      String answer = i < q.labels.size() ? q.labels.get(i) : null;
      String t = trace(answer, null);
      if (t != null) {
        e.labels.set(i, t);
        traced = true;
      }
    }
    // A run's text kept where it was saved (Avatar_Randomizer's avatars): its name opens it, its pictures' Text too.
    boolean named = false;
    for (String l : q.labels) {
      String w = l == null ? null : q.labelFiles.get(l);
      if (w == null) continue;
      e.file(l, w);
      named = true;
    }
    if (named) e.write();
    // Blend with other: the avatars Sogni blended with the picture, named (their names open them).
    List<String> blended = new ArrayList<String>();
    for (String l : q.labels) if (l != null && SogniWrites.BLENDED_NAMES.contains(l)) blended.add(l);
    if (!blended.isEmpty()) {
      e.add(blendedSaid(blended, SogniWrites.blendPictureName));
      // Each blended character's text (its Character section only), after the runs.
      for (String l : blended) {
        String ch = SogniWrites.BLENDED_TEXT.get(l);
        if (ch == null) continue;
        // Its own text file (opened in the preview, rendered from there): its name in the heading.
        String at = SogniWrites.BLENDED_FILE.get(l);
        String cn = SogniWrites.characterName(l);
        if (at != null) e.file(cn, at);
        e.addAfter("");
        e.addAfter("Blended character, " + (at != null ? cn : l) + ":");
        for (String line : ch.split("\n")) e.addAfter("  " + line);
      }
    }
    if (q.avatarRound) {
      boolean av = false, bg = false;
      for (String l : q.labels) {
        String[] r = AnswerParts.AVATAR_ROUND_ALL.get(l);
        if (r != null && r.length > 3 && "background".equals(r[3])) bg = true;
        else av = true;
      }
      e.title = SogniSections.app(q.program) + ": Auto render of the " + (av && bg ? "avatars and backgrounds" : bg ? "backgrounds" : "avatars") + " (" + q.runs.size() + (q.runs.size() == 1 ? " run)" : " runs)");
      for (String l : q.labels) if (AnswerParts.AVATAR_ROUND_ALL.get(l) != null) e.file(l, AnswerParts.AVATAR_ROUND_ALL.get(l)[0]);
      e.write();
      return e;
    }
    if (traced) {
      e.title = SogniSections.app(q.program) + ": Auto render of SogniChat's answers (" + q.runs.size() + (q.runs.size() == 1 ? " run)" : " runs)");
      String answers = null;
      for (String l : q.labels) if (answers == null && AnswerNames.WHERE.get(l) != null) answers = folderOf(AnswerNames.WHERE.get(l));
      e.folders = "Folders: source " + (ChatFolder.lastSource == null ? "?" : ChatFolder.lastSource) + " | answers " + (answers == null ? "?" : answers) + " | pictures " + (q.outFolder != null ? q.outFolder : "(not made yet)");
      e.write();
    }
    return e;
  }

  /** "photo12.jpg --> photo12 - Testi_5.txt" (and " --> Testi_5.png" with `made`) for an answer Auto render renders, or null when it is not one. */
  public static String trace(String answer, List<String> made) {
    if (answer == null) return null;
    // The avatar round's run: the avatar text --> the pictures made from it.
    String[] avatar = AnswerParts.AVATAR_ROUND_ALL.get(answer);
    if (avatar != null) {
      List<String> pics = AnswerNames.made(made);
      return answer + (pics.isEmpty() ? "" : ARROW + String.join(", ", pics));
    }
    String where = AnswerNames.WHERE.get(answer);
    String source = ChatFolder.SOURCE_OF.get(answer);
    if (where == null && source == null) return null;
    String saved = where == null ? answer : AnswerNames.nameIn(where);
    List<String> pics = AnswerNames.made(made);
    String renamed = AnswerNames.nameWith(saved, pics);
    StringBuilder sb = new StringBuilder(source == null ? "?" : source).append(ARROW).append(renamed != null ? renamed : saved);
    if (!pics.isEmpty()) sb.append(ARROW).append(String.join(", ", pics));
    return sb.toString();
  }

  /** The folder part of a saved file's place ("Download/Batches" of "Download/Batches/a.png"), or "Download". */
  public static String folderOf(String where) {
    if (where == null) return null;
    int slash = Math.max(where.lastIndexOf('/'), where.lastIndexOf('\\'));
    return slash > 0 ? where.substring(0, slash) : "Download";
  }

  static Entry beginPlain(BatchQueue q) {
    String app = SogniSections.app(q.program);
    String kind = q.kind != null ? q.kind : q.chained ? "chain" : q.byFiles() ? "input folder" + (q.folder != null ? " " + q.folder : "") : q.bySections() ? "sections" : "batch";
    List<String> labels = new ArrayList<String>();
    for (int i = 0; i < q.runs.size(); i++) labels.add(i < q.labels.size() ? q.labels.get(i) : "");
    List<String> about = new ArrayList<String>();
    about.add("Program: " + q.program);
    if (q.outFolder != null) about.add("Batch folder: " + q.outFolder);
    if (q.group != null && !q.group.isEmpty()) about.add("Batch group: " + q.group);
    for (String n : q.notes) about.add(n);
    return begin(app + ": " + kind + " (" + q.runs.size() + (q.runs.size() == 1 ? " run)" : " runs)"), labels, about);
  }

  /**
   * The last batch that is over (File > Batch files when nothing runs or waits): "Batch 12: SogniPadd: ... (3 runs)",
   * its state ("finished: 3 of 3 succeeded") and when it ended; null when there is none.
   */
  public static String lastOver() {
    java.util.regex.Pattern state = java.util.regex.Pattern.compile("(?m)^State: (.*)$"), runs = java.util.regex.Pattern.compile("(?m)^Runs: (.*)$");
    for (Logs.Entry e : Logs.entries(TYPE)) {
      String t = Logs.text(e);
      java.util.regex.Matcher m = state.matcher(t);
      if (!m.find()) continue;
      String st = m.group(1).trim();
      if (st.equals(RUNNING) || st.startsWith("retrying")) continue;
      java.util.regex.Matcher r = runs.matcher(t);
      return e.title + "\n" + st + (r.find() ? "\nRuns: " + r.group(1).trim() : "") + "\nEnded: " + Logs.time(e.file.lastModified());
    }
    return null;
  }

  /** Entries left "running" by a process that is gone (Android closed Pulsekit): said to be interrupted. Called once at start. */
  public static int interrupted() {
    int n = 0;
    for (Logs.Entry e : Logs.entries(TYPE)) {
      String t = Logs.text(e);
      if (!t.contains("State: " + RUNNING + "\n")) continue;
      String now = t.replace("State: " + RUNNING + "\n", "State: interrupted (Pulsekit was closed while it ran; a kept batch is offered to go on, a folder's answered files are left out with Skip already processed)\n")
          .replaceAll("(?m)^(\\s*\\d+  )running ", "$1stopped ").replaceAll("(?m)^(Runs: .*), (\\d+) running, ", "$1, $2 stopped, ");
      try {
        java.nio.file.Files.write(e.file.toPath(), now.getBytes(StandardCharsets.UTF_8));
        n++;
      } catch (Exception ignored) {
        // left as it is
      }
    }
    return n;
  }
}
