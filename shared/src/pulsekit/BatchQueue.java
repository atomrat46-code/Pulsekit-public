package pulsekit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * BatchRun's plan, run by PyJav: the program's runs one after another (each an ordinary run, with
 * its log, File > Downloads and reconnects), then with --join JoinVideo on the clips in order.
 * What each run makes is kept on disk and not shown (no player or picture window for each); Stop
 * batch ends it after the run in progress. One batch at a time, the same on the phone and the desktop.
 */
public final class BatchQueue {
  public static final String PLANNER = "BatchRun.java";

  /** The program run ("SogniVideo.java"), its runs' arguments, and the next run's place. */
  public String program = "";
  public final List<List<String>> runs = new ArrayList<List<String>>();
  public int next;
  /** --join: JoinVideo on the clips once every run is over; true while JoinVideo runs. */
  public boolean join;
  public boolean joining;
  /** The files the runs made (paths), in order; how many runs succeeded and failed. */
  public final List<String> made = new ArrayList<String>();
  public int ok;
  public int failed;
  /** Picture ready's and Video ready's button while files are made one after another (a batch, a folder run). */
  public static final String STOP_RUN = "Stop run";

  /** The Running line's count of a batch's runs ("Batch 3/20"), or null (no batch, JoinVideo at its end, or one run only). */
  public static String runCount() {
    BatchQueue q = current();
    if (q == null || q.joining || q.runs.size() < 2 || q.next < 1) return null;
    return "Batch " + Math.min(q.next, q.runs.size()) + "/" + q.runs.size() + (q.usageShort == null ? "" : " \u00b7 " + q.usageShort);
  }

  /** A batch going (not stopped yet). */
  public static boolean going() {
    BatchQueue q = current();
    return q != null && !q.stopping;
  }

  /** Stop batch was pressed: no run after the one in progress. */
  public boolean stopping;

  /** Params' Batch folder, its % codes filled in at the batch's first run (every run's files there); null: Download. */
  public String outFolder;

  /** Sogni's usage read before the batch's first run (Params' Usage warning). */
  public boolean usageChecked;
  /** Sogni usage as read before the batch (the log's line), kept for the running line and the summary; null when not read. */
  public String usage;
  /** Its short form for the running line ("Sogni 85.5%"). */
  public String usageShort;

  /** Each run's outcome as it ended (true: succeeded), in order: Batch files' list. */
  public final List<Boolean> outcomes = new ArrayList<Boolean>();
  /** Cancelled (Batch files): stopped, and nothing of it kept to go on with. */
  public boolean discard;

  /** A Chaining list step's chain and step (null / -1: not one). */
  public String chainName;
  public int chainStep = -1;
  /** The pictures its runs made, copied aside for what comes after (a chain's next step, the second autosend): set `collect` first. */
  public boolean collect;
  public final List<String> pictures = new ArrayList<String>();
  /** Where those copies go (set by the app). */
  public static volatile File keepDir;

  /** When the batch was made (Batch files). */
  public final long started = System.currentTimeMillis();
  /** Which batch this is (BatchSave: a batch over deletes only its own kept file, not the one of a batch started after it). */
  public final long uid = System.nanoTime() ^ (long) (Math.random() * Long.MAX_VALUE);

  /** Runs cancelled before they started (Batch files): passed over, with the steps after them. */
  public final java.util.Set<Integer> skipped = new java.util.HashSet<Integer>();

  /** Run `i` (not started yet) cancelled. False: started already, or no such run. */
  public synchronized boolean drop(int i) {
    if (i < this.next || i >= this.runs.size()) return false;
    this.skipped.add(Integer.valueOf(i));
    return true;
  }

  /** The cancelled runs next in line passed over (said in the batch log); how many. */
  public synchronized int passSkipped() {
    int n = 0;
    // (Retry failed: only the failed runs go again; those cancelled were passed over already.)
    if (this.retrying) return 0;
    while (this.next < this.runs.size() && this.skipped.contains(Integer.valueOf(this.next))) {
      while (this.outcomes.size() < this.next) this.outcomes.add(Boolean.TRUE);
      this.outcomes.add(Boolean.FALSE);
      try {
        if (this.log == null) this.log = BatchLog.begin(this);
        this.log.run(this.next, BatchLog.FAILED, "cancelled (Batch files)");
      } catch (Throwable ignored) {
        // no log
      }
      this.next++;
      n++;
    }
    return n;
  }

  /** Kept on disk to go on with later (BatchSave): no connection, or left behind; its file is not removed when it ends. */
  public boolean kept;

  /** A chain's batch (Chain: SogniPadd's pictures or prompts going on); its runs chain no further. */
  public boolean chained;
  /** What the batch's runs made for a chain to go on with (SogniPadd with Chain ticked). */
  public final List<Chain.Item> chainItems = new ArrayList<Chain.Item>();

  /** Params' Batch group, its % codes filled in at the batch's first run (every run's files put in it); null: none. */
  public String group;

  /** The batch `program`'s run is one of (not JoinVideo at the end), or null. */
  public static BatchQueue runOf(String program) {
    BatchQueue q = current();
    return q != null && !q.joining && q.takes(program) ? q : null;
  }

  /**
   * Run sections (the Sogni image and video programs' Params): each run is the program's Params with
   * one saved section's entries, not BatchRun's arguments. Its Params, label and what it made.
   */
  public final List<String> params = new ArrayList<String>();
  public final List<String> labels = new ArrayList<String>();
  public final List<String> said = new ArrayList<String>();
  /** Run sections: the program's Params rows (the argument line's own switches are left out for each run). */
  public List<ProgramParams.Param> ps = new ArrayList<ProgramParams.Param>();

  /** An input folder's runs (FolderRuns): each file's name, and Skip already processed's list (each done file added). */
  public final List<String> fileNames = new ArrayList<String>();
  public String doneKey;
  /** What starting it said (files left out, Max files, the section): first in its summary. */
  public final List<String> notes = new ArrayList<String>();
  /** Auto render of SogniChat's answers (its avatars rendered after, Auto render avatars); and that avatar round itself. */
  public boolean chatAuto, avatarRound;

  /** Render, Clean up, Remove people: one run off the screen; its picture shown in Picture ready, no summary window, the program open before put back. */
  public boolean silent;
  public Object quietWas;
  /** When it last did something (a run started or ended): only a batch idle for minutes is ended as stale. */
  public volatile long touched = System.currentTimeMillis();
  /** A silent run's input file (a program whose picture is its first argument, ImageUpscaler's input.png). */
  public String inputPath;
  /** Each run's input file (Autosend of SogniChat's pictures), when it has one. */
  public final List<String> inputPaths = new ArrayList<String>();
  /** Autosend's pictures sent, one for each run (what came back is compared with it: unaltered is said). */
  public final List<String> sentPictures = new ArrayList<String>();

  /** This run's picture sent (Autosend), or null. */
  public String sentNow() {
    return this.next >= 1 && this.next <= this.sentPictures.size() ? this.sentPictures.get(this.next - 1) : null;
  }
  /** No Picture ready or Video ready for what it makes (SogniChat's Autosend image). */
  public boolean noShow;
  /** Another batch log its results are written into too (the SogniChat batch whose pictures they were made from). */
  public BatchLog.Entry alsoLog;

  /** This run's input file (null: none). */
  public String inputNow() {
    if (this.next >= 1 && this.next <= this.inputPaths.size()) return this.inputPaths.get(this.next - 1);
    return this.inputPath;
  }
  /** What the batch log calls it ("edit", "autosend: SogniVideo"); null: by how it runs. */
  public String kind;
  /** Edit: the picture edited (its name and where it is), offered to be replaced by what the run made. */
  public String replaces, replacesName;
  /** Each run's own output name (null: the line's as it is). */
  public final List<String> outNames = new ArrayList<String>();
  /** Each run's own folder for its files (the avatar round's Avatar folder, Background folder), null or "": the batch's. */
  public final List<String> outDirs = new ArrayList<String>();
  /** Where a run's text was saved, by its label (Avatar_Randomizer's avatars): the batch log links it. */
  /** Avatar_Randomizer's Auto render: its pictures sent on (Autosend image), and those again (Secondary autosend). */
  public boolean randomSend, randomSend2;
  public final java.util.Map<String, String> labelFiles = new java.util.concurrent.ConcurrentHashMap<String, String>();

  /** The folder the run in progress keeps its files in, as given ("" when it has none of its own). */
  public String runOutDir() {
    String d = this.next >= 1 && this.next <= this.outDirs.size() ? this.outDirs.get(this.next - 1) : null;
    return d == null ? "" : d.trim();
  }

  /** An input folder's run: the argument line with %f (in its output name) the file's name, for the run in progress. */
  public String withFile(String line) {
    // The run's own output name (the avatar round's "<answer>_Avatar_img12"): in place of the line's.
    if (line != null && this.next >= 1 && this.next <= this.outNames.size() && this.outNames.get(this.next - 1) != null)
      line = ProgramParams.withOutput(this.ps, line, this.outNames.get(this.next - 1), true);
    if (line == null || !this.byFiles() || this.next < 1 || this.next > this.fileNames.size()) return line;
    String stem = this.fileNames.get(this.next - 1).replaceAll("\\.[A-Za-z0-9]{1,7}$", "").replaceAll("[\\\\/:*?\"<>| ]", "_");
    return line.replace("%f", stem);
  }

  /** Whether the runs are an input folder's files (FolderRuns) rather than sections. */
  public boolean byFiles() {
    return !this.fileNames.isEmpty();
  }

  /** An input folder's runs: each its own Params (`params`), labelled with its file. */
  public static synchronized BatchQueue files(String program, List<ProgramParams.Param> ps, List<String> params, List<String> labels, List<String> names, String doneKey) {
    if (program == null || params == null || params.isEmpty()) return null;
    BatchQueue q = new BatchQueue();
    q.program = program;
    if (ps != null) q.ps = ps;
    q.params.addAll(params);
    q.labels.addAll(labels);
    q.fileNames.addAll(names);
    q.doneKey = doneKey;
    for (int i = 0; i < params.size(); i++) q.runs.add(new ArrayList<String>());
    now = q;
    lastMade = q;
    return q;
  }

  /** A kept batch again (BatchSave): its runs, their Params (Run sections, input folders, Auto render), labels and files. */
  public static synchronized BatchQueue restore(String program, List<ProgramParams.Param> ps, List<List<String>> runs, List<String> params, List<String> labels, List<String> names, String doneKey) {
    BatchQueue q = new BatchQueue();
    q.program = program;
    if (ps != null) q.ps = ps;
    for (List<String> r : runs) q.runs.add(new ArrayList<String>(r));
    if (params != null) q.params.addAll(params);
    if (labels != null) q.labels.addAll(labels);
    boolean anyName = false;
    if (names != null) for (String n : names) if (n != null && !n.isEmpty()) anyName = true;
    if (anyName) q.fileNames.addAll(names);
    q.doneKey = doneKey;
    now = q;
    lastMade = q;
    return q;
  }

  private static BatchQueue now;
  /** The batch made last (the tests: a chain step that started and ended before it was looked at). */
  public static volatile BatchQueue lastMade;

  private BatchQueue() {}

  public static synchronized BatchQueue current() {
    return now;
  }

  public static synchronized void stop() {
    now = null;
  }

  /** Batch `q` over: no batch current any more, unless another one started after it is (left going). */
  public static synchronized void stop(BatchQueue q) {
    if (q == null || now == q) now = null;
  }

  /**
   * BatchRun's run is over: its plan ("Batch program:", "Batch join:" and "Batch run:" lines) starts
   * the batch, unless it was only planned (--plan) or failed. Null when there is nothing to run.
   */
  public static synchronized BatchQueue start(String program, List<String> argv, String status, String log) {
    if (!PLANNER.equals(program) || status == null || !status.startsWith("Succeeded") || (argv != null && argv.contains("--plan")) || log == null) return null;
    BatchQueue q = new BatchQueue();
    for (String line : log.split("\n")) {
      String t = line.trim();
      if (t.startsWith("Batch program: ")) q.program = t.substring(15).trim();
      else if (t.startsWith("Batch join:")) q.join = true;
      else if (t.startsWith("Batch run: ")) q.runs.add(JavaRun.split(t.substring(11)));
    }
    if (q.program.length() == 0 || q.runs.isEmpty()) return null;
    now = q;
    lastMade = q;
    return q;
  }

  /**
   * Run sections: `program`'s runs one after another, each with the Params `saved` (the rows as
   * they are now) and one section's entries in its rows (the rows a section keeps and it leaves
   * empty, empty). Null when no section is picked.
   */
  public static synchronized BatchQueue sections(String program, String saved, List<ProgramParams.Param> ps, List<PromptVault.SogniSection> picked) {
    if (program == null || picked == null || picked.isEmpty()) return null;
    BatchQueue q = new BatchQueue();
    q.program = program;
    if (ps != null) q.ps = ps;
    for (PromptVault.SogniSection s : picked) {
      q.params.add(paramsFor(ps, saved, s));
      q.labels.add(SogniSections.label(s));
      q.runs.add(new ArrayList<String>());
    }
    now = q;
    lastMade = q;
    return q;
  }

  /** The Params `saved` with a section's entries in the rows a section keeps. */
  public static String paramsFor(List<ProgramParams.Param> ps, String saved, PromptVault.SogniSection s) {
    String[] values = ProgramParams.values(ps, saved == null ? "" : saved, "");
    java.util.Map<String, String> f = SogniSections.read(s.text);
    for (int i = 0; i < ps.size() && i < values.length; i++) {
      if (!SogniSections.kept(ps.get(i))) continue;
      String v = f.get(ps.get(i).token);
      values[i] = v == null ? "" : v;
    }
    // The program's Batch prompt after the section's prompt.
    return Chain.addBatch(ps, ProgramParams.build(ps, values));
  }

  /** Whether the runs are sections' (Params) rather than BatchRun's arguments. */
  public boolean bySections() {
    return !this.params.isEmpty();
  }

  /** True when this finished run is the batch's (its program, or JoinVideo at the end). */
  public boolean takes(String program) {
    return this.joining ? "JoinVideo.java".equals(program) : this.program.equals(program);
  }

  public boolean hasNext() {
    if (this.retrying) return !this.stopping && !this.retries.isEmpty();
    return !this.stopping && this.next < this.runs.size();
  }

  /** Retry failed: the failed runs going again (their indices, in order), each in its own place (its log row, input, output name). */
  public final java.util.LinkedList<Integer> retries = new java.util.LinkedList<Integer>();
  /** Failed runs gone through again; Retry failed asked already (once a batch). */
  public boolean retrying, retryAsked;
  /** Why each failed run failed (by its index), for Retry failed's question. */
  public final java.util.Map<Integer, String> whyFailed = new java.util.TreeMap<Integer, String>();

  /** The runs that failed (indices), in order. */
  public synchronized List<Integer> failedRuns() {
    List<Integer> out = new ArrayList<Integer>();
    for (int i = 0; i < this.outcomes.size() && i < this.runs.size(); i++) if (Boolean.FALSE.equals(this.outcomes.get(i)) && !this.skipped.contains(Integer.valueOf(i))) out.add(Integer.valueOf(i));
    return out;
  }

  /** Retry failed's question: how many failed, and why (each run's label and verdict). */
  public synchronized String retryQuestion() {
    List<Integer> f = this.failedRuns();
    StringBuilder sb = new StringBuilder();
    sb.append(f.size()).append(" of ").append(this.runs.size()).append(" runs of ").append(this.program.replaceAll("\\.(java|py|jar)$", "")).append(" failed:");
    for (Integer i : f) {
      String label = i.intValue() < this.labels.size() ? this.labels.get(i.intValue()) : "run " + (i.intValue() + 1);
      String why = this.whyFailed.get(i);
      if (why == null || why.isEmpty()) why = "no verdict";
      if (why.length() > 120) why = why.substring(0, 120) + "\u2026";
      sb.append("\n\u2022 ").append(label).append(": ").append(why);
    }
    sb.append("\n\nRetry them before going on?");
    return sb.toString();
  }

  /** Retry failed: the failed runs queued to go again (not counted as failed meanwhile); how many. */
  public synchronized int retryFailed() {
    List<Integer> f = this.failedRuns();
    if (f.isEmpty()) return 0;
    this.retries.clear();
    this.retries.addAll(f);
    this.failed = Math.max(0, this.failed - f.size());
    this.retrying = true;
    this.stopping = false;
    this.touched = System.currentTimeMillis();
    return f.size();
  }

  /** The batch made the one going on again (Retry failed after it was over). */
  public static synchronized void again(BatchQueue q) {
    now = q;
    lastMade = q;
  }

  /** Where the phone saved each file a run made, by its name ("Download/Batches/Testi_5.png"): the batch log's previews. */
  public final java.util.Map<String, String> savedAs = new java.util.concurrent.ConcurrentHashMap<String, String>();
  /** The run's sound files (their names), for the batch log: set before done. */
  public final List<String> sounds = new ArrayList<String>();
  /** The same files' addresses (a content:// address or a path), read by the batch log's previews after a restart too. */
  public final java.util.Map<String, String> savedAt = new java.util.concurrent.ConcurrentHashMap<String, String>();

  /** Stop at usage (Avatar_Randomizer's): Sogni's usage read before each run, the batch stopped at this % or over (0: not read). */
  public int usageStop;
  /** The run whose usage was read last (not read again for it); why the batch was stopped (said in its log). */
  public int usageReadFor = -1;
  public String stopWhy;

  /** A step that passes its pictures on (Avatar_Thumbs): the pictures the next step gets, not what it made. */
  public List<String> passPics;
  /** SogniChat_Chain's step: its answers as they are (no Auto-exclude, no groups); the word list and program its answers go into the groups of. */
  public boolean chatRaw;
  public String chatWordList, chatSendTo;
  /** SogniChat_Chain's step: each run's pictures (one or two), and its answer once made (by the run's index). */
  public List<List<String>> chatPics;
  public final java.util.Map<Integer, String> chatAnswers = new java.util.TreeMap<Integer, String>();

  /** Its entry in File > Logs' Batches (begun with its first run). */
  public BatchLog.Entry log;

  /** The next run's arguments (the run marked running in the batch log). */
  public List<String> nextArgs() {
    // Retry failed: the failed run again, in its own place.
    if (this.retrying) this.next = this.retries.removeFirst().intValue();
    List<String> out = new ArrayList<String>(this.runs.get(this.next++));
    try {
      if (this.log == null) this.log = BatchLog.begin(this);
      this.log.run(this.next - 1, BatchLog.RUNNING, null);
    } catch (Throwable ignored) {
      // no log
    }
    return out;
  }

  /** The batch is over (done, stopped, paused): its state in the batch log. */
  public void ended(String state) {
    if (this.log != null) this.log.state(state, true);
  }

  /** An input folder's batch: the folder's name (said with each run), else null. */
  public String folder;

  /** "Batch: run 2 of 5 (SogniVideo)" for the log and the status line. */
  public String progress() {
    if (this.retrying) return "Retry: run " + this.next + " of " + this.runs.size() + " (" + this.program.replaceAll("\\.(java|py|jar)$", "") + ")" + (this.next - 1 < this.labels.size() && (this.byFiles() || this.bySections()) ? " \u00b7 " + this.labels.get(this.next - 1) : "");
    if (this.byFiles()) return "Files: run " + this.next + " of " + this.runs.size() + " (" + this.program.replaceAll("\\.(java|py|jar)$", "") + (this.folder != null ? ", folder " + this.folder : "") + ") \u00b7 " + this.labels.get(Math.max(0, this.next - 1));
    if (this.bySections()) return "Sections: run " + this.next + " of " + this.runs.size() + " (" + this.program.replaceAll("\\.(java|py|jar)$", "") + ") \u00b7 " + this.labels.get(Math.max(0, this.next - 1));
    return "Batch: run " + this.next + " of " + this.runs.size() + " (" + this.program.replace(".java", "") + ")";
  }

  /** A run of the batch is over: its verdict and the files it saved (paths). */
  public synchronized void done(String status, List<String> files) {
    this.touched = System.currentTimeMillis();
    if (this.collect && status != null && status.startsWith("Succeeded") && files != null) for (String f : files) {
      if (!Chains.usable(f)) continue;
      File from = new File(f), to = from;
      if (keepDir != null) {
        try {
          keepDir.mkdirs();
          to = new File(keepDir, System.nanoTime() + "-" + from.getName());
          java.nio.file.Files.copy(from.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ex) {
          to = from;
        }
      }
      this.pictures.add(to.getAbsolutePath());
    }
    if (this.next >= 1 && !this.joining && this.outcomes.size() < this.next) {
      while (this.outcomes.size() < this.next - 1) this.outcomes.add(Boolean.TRUE);
      this.outcomes.add(Boolean.valueOf(status != null && status.startsWith("Succeeded")));
    } else if (this.retrying && this.next >= 1 && !this.joining && this.next <= this.outcomes.size()) this.outcomes.set(this.next - 1, Boolean.valueOf(status != null && status.startsWith("Succeeded")));
    if (this.next >= 1 && !this.joining) {
      if (status != null && status.startsWith("Succeeded")) this.whyFailed.remove(Integer.valueOf(this.next - 1));
      else this.whyFailed.put(Integer.valueOf(this.next - 1), status == null ? "no verdict" : status);
    }
    // JoinVideo at the end is not one of the runs.
    if (this.joining) return;
    if (status != null && status.startsWith("Succeeded")) {
      this.ok++;
      // Skip already processed: the file done kept.
      if (this.doneKey != null && this.next >= 1 && this.next <= this.fileNames.size()) {
        List<String> one = new ArrayList<String>();
        one.add(this.fileNames.get(this.next - 1));
        ChatFolder.markDone(this.doneKey, one);
      }
    } else this.failed++;
    if (files != null) this.made.addAll(files);
    if (this.log != null && this.next >= 1) {
      boolean good = status != null && status.startsWith("Succeeded");
      StringBuilder names = new StringBuilder();
      if (files != null) for (int i = 0; i < files.size(); i++) names.append(i == 0 ? "" : ", ").append(new File(files.get(i)).getName());
      // Its sounds too (SogniMusic's MP3s: not among the pictures and videos above).
      for (String n : this.sounds) {
        names.append(names.length() == 0 ? "" : ", ").append(n);
        this.log.file(n, this.savedAt.containsKey(n) ? this.savedAt.get(n) : this.savedAs.containsKey(n) ? this.savedAs.get(n) : n);
      }
      this.sounds.clear();
      // Auto render: the run's line "source picture --> answer --> pictures made" (the answer as it is renamed), the pictures' folder on the first line.
      // The files it made, where they are (a tap on a name in the log previews it).
      String firstAt = null;
      java.util.Map<String, String> named = new java.util.LinkedHashMap<String, String>();
      if (files != null) for (String f : files) {
        String n = new File(f).getName();
        String at = this.savedAs.containsKey(n) ? this.savedAs.get(n) : f;
        if (firstAt == null) firstAt = at;
        this.log.file(n, this.savedAt.containsKey(n) ? this.savedAt.get(n) : at);
        named.put(n, this.savedAt.containsKey(n) ? this.savedAt.get(n) : at);
      }
      String label = this.next <= this.labels.size() ? this.labels.get(this.next - 1) : null;
      // Avatar_Randomizer's Avatar db: the avatar's first picture's thumbnail into its entry.
      if (good && label != null && files != null && AvatarDb.WAITING.containsKey(label)) {
        for (String f : files) {
          String n = new File(f).getName();
          if (!n.toLowerCase(java.util.Locale.ROOT).matches(".+\\.(png|jpe?g|webp)$")) continue;
          String said = AvatarDb.pictureMade(label, f, named.get(n));
          if (said != null) this.log.addAfter(said);
          break;
        }
      }
      // Auto render the video: the video linked to its film script entry.
      if (good && label != null && files != null) for (String f : files) {
        String n = new File(f).getName();
        if (MediaDir.kind(n) != MediaDir.VIDEO) continue;
        String said = Logs.filmVideoMade(label, n, named.get(n), f);
        if (said != null) this.log.addAfter(said);
        break;
      }
      // A film script entry of the avatar: its picture shown with the script.
      if (good && label != null && files != null) for (String f : files) {
        String n = new File(f).getName();
        if (!n.toLowerCase(java.util.Locale.ROOT).matches(".+\\.(png|jpe?g|webp)$")) continue;
        String said = Logs.pictureMade(label, f, named.get(n));
        if (said != null) this.log.addAfter(said);
        break;
      }
      String trace = good && label != null ? BatchLog.trace(label, files) : null;
      if (trace != null) {
        // The answer (as it is renamed with the pictures) and its source picture, where they are.
        String where = AnswerNames.WHERE.get(label);
        if (where != null) {
          String saved = AnswerNames.nameIn(where);
          String renamed = AnswerNames.nameWith(saved, AnswerNames.made(files));
          String name = renamed != null ? renamed : saved;
          // Its address when known (a picked folder's answer: its name is no path; the rename puts the new one in after).
          String address = AnswerNames.ADDRESS.get(label);
          this.log.file(name, address != null ? address : where.substring(0, where.length() - saved.length()) + name);
          named.put(name, address != null ? address : where.substring(0, where.length() - saved.length()) + name);
        }
        String source = ChatFolder.SOURCE_OF.get(label);
        if (source != null && ChatFolder.SOURCE_PATH.get(source) != null) this.log.file(source, ChatFolder.SOURCE_PATH.get(source));
        this.log.label(this.next - 1, trace);
        // The avatar round: the pictures made from each avatar kept with it (the logs' Avatars and backgrounds block);
        // else the answer's avatar and background files in this entry's block.
        if (this.avatarRound) AnswerParts.avatarMade(label, named);
        else AnswerParts.showBlock(this.log, java.util.Collections.singletonList(label));
        // SogniChat's folder run's entry too: its line for this answer's file traced on to the pictures.
        ChatFolder.answerTraced(label, trace, named, this.log);
        if (this.log.folders != null && this.log.folders.endsWith("(not made yet)") && firstAt != null)
          this.log.folders(this.log.folders.replace("(not made yet)", BatchLog.folderOf(firstAt)));
      }
      this.log.run(this.next - 1, good ? BatchLog.DONE : BatchLog.FAILED, good ? (trace != null ? "" : names.toString()) : status == null ? "no verdict" : status);
    }
    if (this.next >= 1) {
      boolean good = status != null && status.startsWith("Succeeded");
      // SogniChat's Autosend image: what it made, in the SogniChat batch's log too.
      if (this.alsoLog != null) {
        String from = this.next <= this.labels.size() ? this.labels.get(this.next - 1) : "";
        if (good && files != null) for (String f : files) {
          String n = new File(f).getName();
          this.alsoLog.file(n, this.savedAt.containsKey(n) ? this.savedAt.get(n) : this.savedAs.containsKey(n) ? this.savedAs.get(n) : f);
          this.alsoLog.addAfter(AutoRender.AUTOSEND + ": " + from + " \u2192 " + n);
        }
        else if (!good) this.alsoLog.addAfter(AutoRender.AUTOSEND + ": " + from + " failed (" + (status == null ? "no verdict" : status) + ")");
      }
    }
    // SogniChat's Autosend image: the pictures its auto render made, kept for the Autosend batch after it.
    if (AutoRender.autosendImage && (this.chatAuto || this.avatarRound) && !this.silent && status != null && status.startsWith("Succeeded") && files != null)
      for (String f : files) AutoRender.keepForSend(f, this.log);
    if (this.bySections() && this.next >= 1 && (this.said.size() < this.next || this.retrying)) {
      StringBuilder sb = new StringBuilder(this.labels.get(this.next - 1)).append(": ");
      String v = status == null || status.isEmpty() ? "no verdict" : status.startsWith("Succeeded") && files != null && !files.isEmpty() ? "Succeeded" : status;
      sb.append(v.length() > 80 ? v.substring(0, 80) + "\u2026" : v);
      if (files != null && !files.isEmpty()) {
        sb.append(" \u2192 ");
        for (int i = 0; i < files.size(); i++) sb.append(i == 0 ? "" : ", ").append(new File(files.get(i)).getName());
      }
      if (this.said.size() < this.next) this.said.add(sb.toString());
      else this.said.set(this.next - 1, sb.toString());
    }
  }

  /** The clips to join (MP4s the runs made, in order). */
  public List<String> clips() {
    List<String> out = new ArrayList<String>();
    for (String f : this.made) if (f.toLowerCase(java.util.Locale.ROOT).matches(".+\\.(mp4|m4v|mov)") && !f.toLowerCase(java.util.Locale.ROOT).matches(".+-merged(\\(\\d+\\))?\\.mp4")) out.add(f);
    return out;
  }

  /** True when JoinVideo is next: --join, every run over (not stopped), two clips at least. */
  public boolean joinNext() {
    return this.join && !this.joining && !this.stopping && (this.retrying ? this.retries.isEmpty() : this.next >= this.runs.size()) && this.clips().size() >= 2;
  }

  /** JoinVideo's arguments: a list of the clips written into `dir`. */
  public List<String> joinArgs(File dir) throws java.io.IOException {
    dir.mkdirs();
    File list = new File(dir, "batch-clips.txt");
    StringBuilder sb = new StringBuilder();
    for (String c : this.clips()) sb.append(c).append('\n');
    java.nio.file.Files.write(list.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    this.joining = true;
    List<String> out = new ArrayList<String>();
    out.add("--list");
    out.add(list.getAbsolutePath());
    return out;
  }

  /** The batch is over: what it did, for the log. */
  public String summary() {
    StringBuilder sb = new StringBuilder(this.byFiles() ? (this.stopping ? "Files stopped: " : "Files done: ")
        : this.bySections() ? (this.stopping ? "Sections stopped: " : "Sections done: ") : this.stopping ? "Batch stopped: " : "Batch done: ");
    sb.append(this.ok).append(" of ").append(this.runs.size()).append(" runs succeeded");
    if (this.failed > 0) sb.append(", ").append(this.failed).append(" failed");
    int notRun = this.retrying ? this.retries.size() : this.runs.size() - this.next;
    if (this.stopping && notRun > 0) sb.append(", ").append(notRun).append(" not run");
    if (this.retrying) sb.append(" (failed runs retried)");
    for (String n : this.notes) sb.append("\n  ").append(n);
    for (String line : this.said) sb.append("\n  ").append(line);
    if (this.usage != null) sb.append("\n  ").append(this.usage);
    return sb.toString();
  }
}
