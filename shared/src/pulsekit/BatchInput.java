package pulsekit;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * SogniChat's Batch log row: the text files of a batch log (or of all of them) as the input, in place of the Input folder.
 * The run copies them into a folder of their own first (the logs' own files only: no pictures, no subfolders), and runs
 * that folder; Max files and Skip already processed work on it as on any input folder.
 */
public final class BatchInput {
  private BatchInput() {}

  public static final String TOKEN = "--pk-batch-log";
  public static final String LABEL = "Batch log: the text files of a batch log, or of all of them, as the input (only the logs' own text files; Input folder and Include subfolders not used)";
  public static final String HINT = "Pick: All batch logs, or one";
  public static final String ALL = "all";

  /** Its Params row (SogniChat's). */
  public static ProgramParams.Param row() {
    ProgramParams.Param p = new ProgramParams.Param();
    p.token = TOKEN;
    p.flag = true;
    p.takesValue = true;
    p.optional = true;
    p.label = LABEL;
    p.hint = HINT;
    return p;
  }

  /** The batch log picked in the run's arguments ("all", or a log's time), or null. */
  public static String of(List<String> argv) {
    String g = ChatFolder.arg(argv, TOKEN);
    return g == null || g.trim().isEmpty() ? null : g.trim();
  }

  public static void strip(List<String> argv) {
    if (argv != null) DownloadMove.takeValue(argv, TOKEN);
  }

  /** The picked logs with texts: all of them, or the one of that time. */
  public static List<Object[]> logs(String sel) {
    List<Object[]> all = ChatFolder.batchTexts();
    if (sel == null || ALL.equals(sel)) return all;
    List<Object[]> one = new ArrayList<Object[]>();
    for (Object[] b : all) if (String.valueOf(((Logs.Entry) b[0]).when).equals(sel)) one.add(b);
    return one;
  }

  /** The value for a log of the list (its time). */
  public static String valueOf(Object[] b) {
    return String.valueOf(((Logs.Entry) b[0]).when);
  }

  /** The folder its texts are copied into. */
  public static File folder(File base, String sel, List<Object[]> logs) {
    if (ALL.equals(sel) || logs.isEmpty()) return ChatFolder.allBatchFolder(base);
    return ChatFolder.batchFolder(base, (Logs.Entry) logs.get(0)[0]);
  }

  /** The row's line: what is picked. */
  public static String label(String sel) {
    if (sel == null || sel.trim().isEmpty()) return "None picked";
    if (ALL.equals(sel)) return "All batch logs";
    List<Object[]> l = logs(sel);
    return l.isEmpty() ? "A batch log no longer kept" : ChatFolder.batchLabel(l.get(0));
  }

  /** The texts' names of the picked logs (each once, in the logs' order). */
  public static List<String> names(List<Object[]> logs) {
    java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<String>();
    for (Object[] b : logs) out.addAll(((java.util.Map<String, ?>) b[1]).keySet());
    return new ArrayList<String>(out);
  }

  /** "Texts: 2838, unprocessed: 1240": the logs' texts and those not answered yet (Skip already processed). */
  public static String count(File base, String sel) {
    if (sel == null || sel.trim().isEmpty()) return "";
    List<Object[]> logs = logs(sel);
    List<String> names = names(logs);
    java.util.Set<String> done = ChatFolder.done(doneKey(base));
    // (Copied once already: a text whose file was not found then, a log's text deleted or moved since, is not counted unprocessed:
    // it can never be sorted. Counted apart, as not found.)
    File dir = folder(base, sel, logs);
    boolean copied = dir.isDirectory();
    int left = 0, missing = 0;
    for (String n : names) {
      String safe = ChatFolder.safeName(n);
      if (copied && !new File(dir, safe).isFile()) missing++;
      else if (!done.contains(safe)) left++;
    }
    return "Texts: " + names.size() + (missing > 0 ? " (" + missing + " not found)" : "") + ", unprocessed: " + left;
  }

  /** The texts copied (those there already left as they are); what was done. */
  public static String copy(File base, String sel, java.util.function.BiFunction<String, String, byte[]> read) {
    return copy(base, sel, read, null);
  }

  /** As above; `progress` told how far the copying is. */
  public static String copy(File base, String sel, java.util.function.BiFunction<String, String, byte[]> read, java.util.function.Consumer<String> progress) {
    if (progress != null) progress.accept("Batch log: reading the batch logs\u2026");
    List<Object[]> logs = logs(sel);
    if (logs.isEmpty()) return "No batch log with text files";
    File dir = folder(base, sel, logs);
    return ALL.equals(sel) ? ChatFolder.copyBatches(logs, dir, read, progress) : ChatFolder.copyBatch(logs.get(0), dir, read, progress);
  }

  /**
   * The texts to sort this Run: the copied folder's not processed yet (always so: the row's unprocessed count), at most Max files,
   * read. `notes` gets what was left out. (Not sent to Sogni: they are sorted as SogniChat's answers are, word lists and groups.)
   */
  public static List<JavaRun.FileOut> texts(List<String> args, List<String> notes) {
    List<String> a = new ArrayList<String>(args);
    if (!a.contains("--skip_done")) a.add("--skip_done");
    List<String> exp = ChatFolder.expand(a, notes);
    List<JavaRun.FileOut> out = new ArrayList<JavaRun.FileOut>();
    for (int i = 0; i + 1 < exp.size(); i++) {
      if (!"--dir_file".equals(exp.get(i))) continue;
      File f = new File(exp.get(++i));
      if (!f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) continue;
      try {
        out.add(new JavaRun.FileOut(f.getName(), java.nio.file.Files.readAllBytes(f.toPath())));
      } catch (Exception ex) {
        if (notes != null) notes.add("Could not read " + f.getName());
      }
    }
    return out;
  }

  /** The names of texts (marked processed once sorted). */
  public static List<String> namesOf(List<JavaRun.FileOut> texts) {
    List<String> out = new ArrayList<String>();
    for (JavaRun.FileOut f : texts) out.add(f.name);
    return out;
  }

  public static final String NOTHING_LEFT = "Batch log: nothing left to sort (every text was processed before)";

  /** What a sort starting says. */
  public static String sorting(int n) {
    return "Batch log: sorting " + n + " text" + (n == 1 ? "" : "s") + " with the word lists and groups (not sent to Sogni)\u2026";
  }

  /**
   * Where the processed texts are listed: one list for all batch logs (a text sorted from one log is processed in All batch
   * logs too, and the other way round).
   */
  public static String doneKey(File base) {
    return ChatFolder.allBatchFolder(base).getAbsolutePath();
  }

  /** The picked texts marked processed. */
  public static int processed(File base, String sel) {
    if (sel == null || sel.trim().isEmpty()) return 0;
    java.util.Set<String> done = ChatFolder.done(doneKey(base));
    int n = 0;
    for (String name : names(logs(sel))) if (done.contains(ChatFolder.safeName(name))) n++;
    return n;
  }

  /** Reset processed: the picked texts unprocessed again (all of them, or that log's); how many. */
  public static int reset(File base, String sel) {
    if (sel == null || sel.trim().isEmpty()) return 0;
    if (ALL.equals(sel)) return ChatFolder.clearDone(doneKey(base));
    List<String> safe = new ArrayList<String>();
    for (String name : names(logs(sel))) safe.add(ChatFolder.safeName(name));
    return ChatFolder.unmark(doneKey(base), safe);
  }

  /** Reset processed's question. */
  public static String resetAsk(File base, String sel) {
    int n = processed(base, sel);
    return n == 0 ? "No text of " + label(sel) + " is marked processed."
        : "Mark the " + n + (n == 1 ? " processed text" : " processed texts") + " of " + label(sel) + " unprocessed? The next Runs sort them again.";
  }

  /** The run's arguments with the copied folder as the Input folder (Include subfolders and this row taken off). */
  public static List<String> argsFor(List<String> argv, File dir) {
    List<String> out = new ArrayList<String>(argv);
    strip(out);
    DownloadMove.takeValue(out, "--input_dir");
    DownloadMove.takeValue(out, "--done_key");
    out.add("--done_key");
    out.add(new File(dir.getParentFile(), "all-batch-logs").getAbsolutePath());
    while (out.remove("--subfolders")) {
      // all of them
    }
    out.add("--input_dir");
    out.add(dir.getAbsolutePath());
    return out;
  }
}
