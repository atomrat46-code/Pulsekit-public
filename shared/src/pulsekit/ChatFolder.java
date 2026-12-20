package pulsekit;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * SogniChat --input_dir: the folder's files asked about one after another (the same question for
 * each), at most --max_files of them (by name). Before the run the app lists them and gives each as
 * --dir_file (a big JPEG then gets its smaller copy, as a --file does); SogniChat lists the folder
 * itself only when run on its own. After the run each answer is cut at Document ready's delimiter
 * (TextReady, the one used last) and saved, into --output_dir when it is given; no Document ready.
 */
public final class ChatFolder {
  private ChatFolder() {}

  /** --max_files when not given. */
  public static final int MAX_DEFAULT = 20;

  /** The files SogniChat reads (text, MIDI, pictures, audio, video, prompt sheets). */
  public static final List<String> KINDS = Arrays.asList("txt", "md", "csv", "json", "log", "prompt", "mid", "midi", "png", "jpg", "jpeg", "webp", "gif",
      "mp3", "wav", "flac", "m4a", "mp4", "mov", "webm");

  public static boolean kind(String name) {
    int dot = name.lastIndexOf('.');
    return dot > 0 && !name.startsWith(".") && KINDS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
  }

  /** The value after `flag` in argv, or null (none, empty, or another switch). */
  public static String arg(List<String> argv, String flag) {
    if (argv == null) return null;
    int at = argv.indexOf(flag);
    if (at < 0 || at + 1 >= argv.size()) return null;
    String v = argv.get(at + 1) == null ? "" : argv.get(at + 1).trim();
    return v.isEmpty() || v.startsWith("--") ? null : v;
  }

  /** --max_files, else MAX_DEFAULT (at least 1). */
  public static int max(List<String> argv) {
    try {
      String v = arg(argv, "--max_files");
      return v == null ? MAX_DEFAULT : Math.max(1, Integer.parseInt(v));
    } catch (NumberFormatException ex) {
      return MAX_DEFAULT;
    }
  }

  /** The folder's files SogniChat reads, by name (not its subfolders'); all of them, the cap left to the caller. */
  public static List<File> files(File dir) {
    return files(dir, false);
  }

  /** Strict duplicate rule (Params, the programs with an Input folder): copies of a file in the folder left out. Pulsekit's, taken off the run. */
  public static final String STRICT = "--strict_duplicates";
  public static final String STRICT_LABEL = "Strict duplicate rule: copies of a file in the input folder (\"Image1 (1)\", \"Image1(2)\", \"Image1(1)(1)\" beside \"Image1\") left out";
  /** The run's Strict duplicate rule (SogniChat's folder listing reads it). */
  public static volatile boolean strict;

  /** The run's Strict duplicate rule taken off its arguments. */
  public static void takeStrict(List<String> argv) {
    if (argv == null) return;
    boolean on = false;
    while (argv.remove(STRICT)) on = true;
    strict = on;
  }

  /** As above; `deep`: its subfolders' files too (by name). Copies ("Image1 (1).png" beside "Image1.png") left out with the Strict duplicate rule. */
  public static List<File> files(File dir, boolean deep) {
    return files(dir, deep, strict);
  }

  public static List<File> files(File dir, boolean deep, boolean strictRule) {
    List<File> out = new ArrayList<File>();
    collect(dir, deep, out, 0);
    java.util.Collections.sort(out, (a, b) -> {
      int c = a.getName().compareToIgnoreCase(b.getName());
      return c != 0 ? c : a.getName().compareTo(b.getName());
    });
    lastCopies = 0;
    if (!strictRule) return out;
    List<String> keys = new ArrayList<String>();
    java.util.Map<String, Long> sizes = new java.util.HashMap<String, Long>();
    for (File f : out) {
      keys.add(f.getParent() + File.separator + f.getName());
      sizes.put(f.getParent() + File.separator + f.getName(), f.length());
    }
    java.util.Set<String> copies = new java.util.HashSet<String>(copies(keys, sizes));
    List<File> kept = new ArrayList<File>();
    for (File f : out) if (!copies.contains(f.getParent() + File.separator + f.getName())) kept.add(f);
    lastCopies = out.size() - kept.size();
    return kept;
  }

  /** How many copies the last listing left out (the run's note). */
  public static volatile int lastCopies;

  /** A copy's name: its stem ending in "(n)" groups ("Image1 (1)", "Image1(1)(1)"), the name before them in group 1. */
  static final java.util.regex.Pattern COPY = java.util.regex.Pattern.compile("^(.*?)\\s*((?:\\s*\\(\\d+\\))+)$");

  /** Whether `have` is `name` or a copy of it ("Testi_59.png": "Testi_59 (1).png", "Testi_59(2)(1).png"): a moved file renamed beside one of the same name. */
  public static boolean copyOf(String name, String have) {
    if (name == null || have == null) return false;
    if (have.equals(name)) return true;
    int d1 = name.lastIndexOf('.'), d2 = have.lastIndexOf('.');
    String s1 = d1 > 0 ? name.substring(0, d1) : name, e1 = d1 > 0 ? name.substring(d1) : "";
    String s2 = d2 > 0 ? have.substring(0, d2) : have, e2 = d2 > 0 ? have.substring(d2) : "";
    if (!e1.equalsIgnoreCase(e2)) return false;
    java.util.regex.Matcher m = COPY.matcher(s2);
    return m.matches() && m.group(1).trim().equals(s1.trim());
  }

  /**
   * The names among `names` that are copies of another: "Image1 (1).png", "Image1(2).png" and "Image1(1)(1).png" when
   * "Image1.png" is there (same folder, same extension); with no original, the copies after the first one (by name).
   */
  public static List<String> copies(List<String> names) {
    return copies(names, null);
  }

  /**
   * As above; `sizes` (a name's size in bytes) known, a "(n)" name is a copy only when it is the size of the one it copies:
   * "Testi_1% (142).png" beside "Testi_1% (141).png" is another picture named alike, not a copy.
   */
  public static List<String> copies(List<String> names, java.util.Map<String, Long> sizes) {
    java.util.Map<String, List<String>> groups = new java.util.LinkedHashMap<String, List<String>>();
    java.util.Set<String> plain = new java.util.HashSet<String>();
    java.util.Map<String, String> plainName = new java.util.HashMap<String, String>();
    for (String n : names) {
      int slash = Math.max(n.lastIndexOf('/'), n.lastIndexOf('\\'));
      String dir = slash < 0 ? "" : n.substring(0, slash + 1);
      String file = n.substring(slash + 1);
      int dot = file.lastIndexOf('.');
      String stem = dot > 0 ? file.substring(0, dot) : file, ext = dot > 0 ? file.substring(dot).toLowerCase(Locale.ROOT) : "";
      java.util.regex.Matcher m = COPY.matcher(stem);
      if (m.matches() && !m.group(1).trim().isEmpty()) {
        String key = (dir + m.group(1).trim() + ext).toLowerCase(Locale.ROOT);
        List<String> g = groups.get(key);
        if (g == null) groups.put(key, g = new ArrayList<String>());
        g.add(n);
      } else {
        String key = (dir + stem.trim() + ext).toLowerCase(Locale.ROOT);
        plain.add(key);
        plainName.put(key, n);
      }
    }
    List<String> out = new ArrayList<String>();
    for (java.util.Map.Entry<String, List<String>> g : groups.entrySet()) {
      List<String> list = g.getValue();
      String original = plainName.get(g.getKey());
      if (original != null) {
        for (String n : list) if (sameSize(sizes, n, original)) out.add(n);
        continue;
      }
      // (No original there: the first copy by name stands for it; a later one is a copy of one before it of its size.)
      for (int i = 1; i < list.size(); i++) {
        for (int j = 0; j < i; j++) {
          if (sameSize(sizes, list.get(i), list.get(j))) {
            out.add(list.get(i));
            break;
          }
        }
      }
    }
    return out;
  }

  /** Whether two names' files are the same size (either size unknown: taken as the same, by name alone). */
  static boolean sameSize(java.util.Map<String, Long> sizes, String a, String b) {
    if (sizes == null) return true;
    Long x = sizes.get(a), y = sizes.get(b);
    return x == null || y == null || x.longValue() == y.longValue();
  }

  static void collect(File dir, boolean deep, List<File> out, int depth) {
    File[] all = dir == null ? null : dir.listFiles();
    if (all == null) return;
    for (File f : all) {
      if (f.isFile() && kind(f.getName())) out.add(f);
      else if (deep && f.isDirectory() && !f.getName().startsWith(".") && depth < 8) collect(f, true, out, depth + 1);
    }
  }

  /** Silent auto mode: Document ready skipped (only with Auto render and a Send to program). */
  public static final String SILENT = "--silent_auto";

  /** Silent auto mode in effect: ticked, with Auto render and its Send to program (else not used). */
  public static boolean silent(String program, List<String> argv) {
    return "SogniChat.java".equals(program) && argv != null && argv.contains(SILENT) && AutoRender.target(argv) != null;
  }

  /** A run whose answers are saved, sent and rendered by themselves (no Document ready): an input folder's, or silent. */
  public static boolean autoSaved(String program, List<String> argv) {
    return folderRun(program, argv) || silent(program, argv);
  }

  /** Auto render ticked with no Send to program: asked before the run. */
  public static boolean autoWithoutProgram(String program, List<String> argv) {
    return "SogniChat.java".equals(program) && argv != null && argv.contains("--auto_render") && arg(argv, "--send_program") == null;
  }

  public static final String AUTO_NO_PROGRAM = "Auto render is ticked, but Send to program is empty: there is no program to render the answer with.";
  public static final String RUN_WITHOUT_AUTO = "Run without Auto render", CHOOSE_PROGRAM = "Choose the program", RUN_ANYWAY = "Run anyway";
  /** The programs Auto render can render with (Send to program's list). */
  public static final String[] RENDER_PROGRAMS = {"SogniPadd", "SogniPedit", "SogniVideo", "SogniTextVideo", "SogniMusic"};

  /** Auto render and Silent auto mode taken off a run's arguments (Run without Auto render). */
  public static void withoutAuto(List<String> argv) {
    while (argv.remove("--auto_render")) {}
    while (argv.remove(SILENT)) {}
  }

  /** Silent auto mode's fields left empty (Output name, Output folder, Send to group): asked about before the run. */
  public static List<String> silentEmpty(String program, List<ProgramParams.Param> ps, List<String> argv) {
    List<String> out = new ArrayList<String>();
    if (!silent(program, argv)) return out;
    if (outputName(ps, argv) == null) out.add("Output name");
    if (arg(argv, "--output_dir") == null) out.add("Output folder");
    if (arg(argv, "--send_group") == null) out.add("Send to group");
    return out;
  }

  /** The question when Silent auto mode would run with fields empty. */
  public static String silentEmptyAsk(List<String> empty) {
    StringBuilder sb = new StringBuilder("Silent auto mode would run with these left empty:");
    if (empty.contains("Output name")) sb.append("\n\u2022 Output name: the answer is named after the chat");
    if (empty.contains("Output folder")) sb.append("\n\u2022 Output folder: the answer is saved in Download");
    if (empty.contains("Send to group")) sb.append("\n\u2022 Send to group: the answer is not kept as a section");
    return sb.append("\n\nRun it like this?").toString();
  }

  /** A SogniChat run on a folder (--input_dir given). */
  public static boolean folderRun(String program, List<String> argv) {
    return PictureCopies.wants(program) && arg(argv, "--input_dir") != null;
  }

  /**
   * argv with the folder's files (at most --max_files) given as --dir_file each, after a note of how
   * many there are; argv itself without --input_dir or when the folder cannot be read. `notes` gets
   * what was left out.
   */
  public static List<String> expand(List<String> argv, List<String> notes) {
    String dir = arg(argv, "--input_dir");
    if (dir == null || argv.contains("--dir_file")) return argv;
    File d = new File(dir);
    if (!d.isDirectory()) return argv;
    // Include subfolders: their files too (on the phone a picked folder's are copied side by side already).
    List<File> all = files(d, argv.contains("--subfolders"));
    // Empty files (0 bytes: a picture whose save failed): never answerable, left out and named.
    List<String> empty = new ArrayList<String>();
    for (java.util.Iterator<File> it = all.iterator(); it.hasNext();) {
      File f = it.next();
      if (f.isFile() && f.length() == 0) {
        empty.add(f.getName());
        it.remove();
      }
    }
    // (Counted as processed: Skip already processed leaves them out from now on.)
    if (!empty.isEmpty()) markDone(key(argv), empty);
    if (!empty.isEmpty() && notes != null) {
      StringBuilder sb = new StringBuilder("Note: " + empty.size() + " empty file" + (empty.size() == 1 ? "" : "s") + " (0 bytes: a picture whose save failed; nothing in it to ask about) left out and counted as processed: ");
      for (int i = 0; i < empty.size() && i < 20; i++) sb.append(i == 0 ? "" : ", ").append(empty.get(i));
      if (empty.size() > 20) sb.append(" and ").append(empty.size() - 20).append(" more");
      notes.add(sb.toString());
    }
    // Skip already processed: the files answered in earlier runs on this folder left out (before Max files).
    int skipped = 0;
    if (argv.contains("--skip_done")) {
      java.util.Set<String> done = done(key(argv));
      List<File> fresh = new ArrayList<File>();
      for (File f : all) if (!done.contains(f.getName())) fresh.add(f);
      skipped = all.size() - fresh.size();
      all = fresh;
    }
    int max = max(argv);
    if (lastCopies > 0 && notes != null) notes.add("Note: " + lastCopies + " cop" + (lastCopies == 1 ? "y" : "ies") + " left out (\"name (1)\", \"name (2)\"... of a file there)");
    List<String> out = new ArrayList<String>(argv);
    // (Listed here: SogniChat does not list the folder again, also when nothing is left.)
    out.add("--listed");
    // Videos: their first frame asked about, as a picture, in their place (FirstFrames).
    List<File> given = FirstFrames.replaced(new ArrayList<File>(all.subList(0, Math.min(max, all.size()))), notes);
    for (File f : given) {
      out.add("--dir_file");
      out.add(f.getAbsolutePath());
    }
    if (skipped > 0 && notes != null) notes.add("Note: " + skipped + " file" + (skipped == 1 ? "" : "s") + " in " + d.getName() + " answered before, left out (Skip already processed)");
    if (all.size() > max && notes != null) notes.add("Note: " + all.size() + " files in " + d.getName() + "; the first " + max + " by name are asked about (Max files)");
    return out;
  }

  /**
   * An input folder run with no file left to give (all processed before with Skip already processed, or none
   * the program takes): what to say instead of running; null when there are files.
   */
  public static String nothingLeft(List<String> argv, List<String> expanded) {
    String dir = arg(argv, "--input_dir");
    if (dir == null || expanded == null || argv.contains("--dir_file") || expanded.contains("--dir_file")) return null;
    File d = new File(dir);
    if (!d.isDirectory()) return null;
    String name = MediaDir.label(key(argv) == null ? dir : key(argv));
    boolean skip = argv.contains("--skip_done");
    return "Nothing left to process in " + name + (skip ? ": every file there was processed before (Skip already processed is on: untick it to go over them again)"
        : ": it has no files SogniChat takes (pictures, text, PDF...)");
  }

  /** Where the list of answered files is kept (the app's own folder, set at start). */
  public static volatile File doneDir;
  static final String DONE_FILE = "chat-folder-done.txt";

  /** The input folder as given (a picked folder's address on the phone: --done_key, its copy's path not). */
  public static String key(List<String> argv) {
    String k = arg(argv, "--done_key");
    return k != null ? k : arg(argv, "--input_dir");
  }

  /** The names of the files of the folder `key` answered in earlier runs. */
  public static java.util.Set<String> done(String key) {
    java.util.Set<String> out = new java.util.HashSet<String>();
    File f = doneDir == null ? null : new File(doneDir, DONE_FILE);
    if (key == null || f == null || !f.isFile()) return out;
    // (Read once while the file stays as it was: a run marks files done each second, and reading the whole list each time,
    // thousands of lines, ran Pulsekit out of memory with a long run's answers held.)
    synchronized (DONE_CACHE) {
      String stamp = f.length() + ":" + f.lastModified();
      java.util.Set<String> had = DONE_CACHE.get(key);
      if (had != null && stamp.equals(DONE_STAMP.get(key))) return new java.util.HashSet<String>(had);
    }
    String prefix = key + "\t";
    try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(f), java.nio.charset.StandardCharsets.UTF_8))) {
      for (String line = r.readLine(); line != null; line = r.readLine()) {
        if (line.startsWith(prefix)) out.add(line.substring(prefix.length()));
      }
    } catch (Exception ignored) {
      // none known
    }
    synchronized (DONE_CACHE) {
      DONE_CACHE.put(key, new java.util.HashSet<String>(out));
      DONE_STAMP.put(key, f.length() + ":" + f.lastModified());
    }
    return out;
  }

  /** done()'s lists read, by folder key, with the file's length and time they were read at. */
  static final java.util.Map<String, java.util.Set<String>> DONE_CACHE = new java.util.HashMap<String, java.util.Set<String>>();
  static final java.util.Map<String, String> DONE_STAMP = new java.util.HashMap<String, String>();

  /** The files a folder run answered (its log's "=== File k of n: name ===" blocks with a "Succeeded:" line). */
  static final java.util.regex.Pattern FILE_HEAD = java.util.regex.Pattern.compile("^=== File \\d+ of \\d+: (.+) ===$");

  public static List<String> answered(String log) {
    List<String> out = new ArrayList<String>();
    String cur = null;
    boolean ok = false;
    for (String line : (log == null ? "" : log).split("\n")) {
      java.util.regex.Matcher m = FILE_HEAD.matcher(line.trim());
      if (m.matches() || line.trim().startsWith("Folder done:")) {
        if (cur != null && ok) out.add(cur);
        cur = m.matches() ? m.group(1) : null;
        ok = false;
      } else if (cur != null && line.trim().startsWith("Succeeded")) {
        ok = true;
      }
    }
    if (cur != null && ok) out.add(cur);
    return out;
  }

  /** The file a folder run's log is on now (its last "=== File k of n: name ===" line), or null. */
  public static String answering(String log) {
    String cur = null;
    for (String line : (log == null ? "" : log).split("\n")) {
      java.util.regex.Matcher m = FILE_HEAD.matcher(line.trim());
      if (m.matches()) cur = m.group(1);
    }
    return cur;
  }

  // ------------------------------------------------------------ A folder run's batch log, as it goes

  /** The folder run going on: its batch log entry, the folder's key (Skip already processed) and its log's length seen. */
  static volatile BatchLog.Entry runLog;
  /** Each answer a folder run wrote (its file's name) -> the file it was asked about; and that folder (the batch log's trace). */
  public static final java.util.Map<String, String> SOURCE_OF = new java.util.concurrent.ConcurrentHashMap<String, String>();
  public static volatile String lastSource;
  /** Each folder file asked about (its name) -> its path (the batch log's previews). */
  public static final java.util.Map<String, String> SOURCE_PATH = new java.util.concurrent.ConcurrentHashMap<String, String>();
  static volatile String runKey;
  /** Each answer saved from a folder run (the chat file's name) -> that run's entry (its line traced on as Auto render makes pictures). */
  public static final java.util.Map<String, BatchLog.Entry> ENTRY_OF = new java.util.concurrent.ConcurrentHashMap<String, BatchLog.Entry>();

  /** An answer saved: the folder run's line for its file "source --> answer" (a tap on the answer opens its processed text). */
  public static void answerSaved(String answer, String where, String address) {
    BatchLog.Entry e = lastLog;
    String source = answer == null ? null : SOURCE_OF.get(answer);
    if (e == null || source == null || where == null) return;
    int i = e.indexOf(source);
    if (i < 0) return;
    String name = AnswerNames.nameIn(where);
    String at = AnswerNames.ADDRESS.get(answer);
    ENTRY_OF.put(answer, e);
    e.file(name, at != null ? at : where);
    e.label(i, source + BatchLog.ARROW + name);
  }

  /** After an answer's name in a batch log: it was empty once processed (a refusal, all cut); the name shown red. */
  public static final String EMPTY_MARK = " (file empty and deleted: refused or all cut, not rendered)";

  /** An answer empty once processed: its folder run's line "source --> answer (empty...)", the file done. */
  public static void answerEmpty(String answer) {
    BatchLog.Entry e = lastLog;
    String source = answer == null ? null : SOURCE_OF.get(answer);
    int at = e == null || source == null ? -1 : e.indexOf(source);
    if (at < 0) return;
    e.label(at, source + BatchLog.ARROW + answer + EMPTY_MARK);
    e.run(at, BatchLog.DONE, "file empty and deleted");
  }

  /** Auto render made pictures from `answer`: its folder run's line traced on ("source --> answer --> pictures"), the files named. */
  public static void answerTraced(String answer, String trace, java.util.Map<String, String> files, BatchLog.Entry not) {
    BatchLog.Entry e = answer == null ? null : ENTRY_OF.get(answer);
    String source = answer == null ? null : SOURCE_OF.get(answer);
    if (e == null || e == not || source == null || trace == null) return;
    int i = -1;
    synchronized (e) {
      for (int k = 0; k < e.labels.size(); k++) if (e.labels.get(k).equals(source) || e.labels.get(k).startsWith(source + BatchLog.ARROW)) i = k;
      if (files != null) for (java.util.Map.Entry<String, String> f : files.entrySet()) e.file(f.getKey(), f.getValue());
    }
    if (i >= 0) e.label(i, trace);
  }

  /** A file the answer's folder run names now has another name (the answer renamed with its pictures). */
  public static void answerFile(String answer, String name, String where) {
    BatchLog.Entry e = answer == null ? null : ENTRY_OF.get(answer);
    if (e != null) e.fileNow(name, where);
  }

  /** The folder run's entry, kept after it ends (its answers' avatars and backgrounds added to it); null from each SogniChat run's start. */
  public static volatile BatchLog.Entry lastLog;
  static int runSeen = -1;

  // ---- A folder run Pulsekit was closed in the middle of (Android ended it): kept, to go on with ----

  /** The folder run going on: its arguments, when it began and how many files; gone when the run ends. */
  static final String LEFT_FILE = "chat-folder-left.txt";

  /** A folder run left in the middle: when it began, its files, its folder as shown, its arguments. */
  public static final class Left {
    public long started;
    public int files;
    public String folder = "";
    public final List<String> argv = new ArrayList<String>();
  }

  static void keepLeft(List<String> argv, int files) {
    if (doneDir == null) return;
    StringBuilder sb = new StringBuilder();
    sb.append(System.currentTimeMillis()).append('\n').append(files).append('\n');
    String k = key(argv);
    sb.append(k == null ? "" : k.startsWith("content:") ? MediaDir.label(k) : new File(k).getName()).append('\n');
    for (String a : argv) sb.append(a.replace("\\", "\\\\").replace("\n", "\\n")).append('\n');
    try {
      doneDir.mkdirs();
      java.nio.file.Files.write(new File(doneDir, LEFT_FILE).toPath(), sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // not kept: no Go on offered
    }
  }

  /** The folder run Pulsekit was closed in the middle of, or null. */
  public static Left left() {
    File f = doneDir == null ? null : new File(doneDir, LEFT_FILE);
    if (f == null || !f.isFile()) return null;
    try {
      String[] lines = new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8).split("\n", -1);
      if (lines.length < 4) return null;
      Left l = new Left();
      l.started = Long.parseLong(lines[0].trim());
      l.files = Integer.parseInt(lines[1].trim());
      l.folder = lines[2];
      for (int i = 3; i < lines.length; i++) {
        if (i == lines.length - 1 && lines[i].isEmpty()) break;
        StringBuilder a = new StringBuilder();
        String t = lines[i];
        for (int k = 0; k < t.length(); k++) {
          char c = t.charAt(k);
          if (c == '\\' && k + 1 < t.length()) {
            char n = t.charAt(++k);
            a.append(n == 'n' ? '\n' : n);
          } else a.append(c);
        }
        l.argv.add(a.toString());
      }
      return l;
    } catch (Exception ex) {
      return null;
    }
  }

  /** The left run forgotten (gone on with, or discarded). */
  public static void forgetLeft() {
    if (doneDir != null) new File(doneDir, LEFT_FILE).delete();
  }

  /** How many of the left run's files were answered (kept for Skip already processed as they came). */
  public static int leftAnswered(Left l) {
    return l == null ? 0 : done(key(l.argv)).size();
  }

  /** A folder run begins (its files, as --dir_file gives them): its entry in File > Logs' Batches. */
  public static void runBegins(List<String> argv, List<String> expanded) {
    runLog = null;
    runSeen = -1;
    if (expanded == null || !expanded.contains("--dir_file")) return;
    List<String> names = new ArrayList<String>();
    for (int i = 0; i + 1 < expanded.size(); i++) {
      if (!"--dir_file".equals(expanded.get(i))) continue;
      String path = expanded.get(i + 1);
      names.add(new File(path).getName());
      SOURCE_PATH.put(new File(path).getName(), path);
    }
    List<String> about = new ArrayList<String>();
    about.add("Program: SogniChat.java (each file asked about in turn)");
    String dir = arg(argv, "--input_dir");
    about.add("Input folder: " + (key(argv) != null ? MediaDir.label(key(argv)) : dir));
    if (argv.contains("--skip_done")) about.add("Skip already processed: on (each file answered is kept as it is answered)");
    runKey = key(argv);
    // (A picked folder's address as people read it; a path as it is.)
    String k = key(argv);
    lastSource = k != null && k.startsWith("content:") ? MediaDir.label(k) : k != null ? k : dir;
    lastLog = runLog = BatchLog.begin("SogniChat: input folder " + (dir == null ? "" : new File(dir).getName()) + " (" + names.size() + " files)", names, about);
    // Kept until the run ends: Pulsekit closed meanwhile offers to go on with it.
    keepLeft(argv, names.size());
    for (String n : names) runLog.file(n, SOURCE_PATH.get(n));
  }

  /** The run's log so far (each second while it runs): the files answered marked done (and kept for Skip already processed at once), the one asked about running. */
  public static void runProgress(String log) {
    BatchLog.Entry e = runLog;
    if (e == null || log == null || log.length() == runSeen) return;
    runSeen = log.length();
    // (Each label's place once for the run, and the files marked done already: a long folder's log went through every
    // label for every answered file, each second, on the screen's thread.)
    if (runIndexOf != e) {
      runIndexOf = e;
      runIndex.clear();
      runMarked.clear();
      runScanAt = 0;
      runCur = null;
      runOk = false;
      runNow = null;
      synchronized (e) {
        for (int k = 0; k < e.labels.size(); k++) if (!runIndex.containsKey(e.labels.get(k))) runIndex.put(e.labels.get(k), k);
      }
    }
    // (Only the log's new lines read: a long run's log, every answer's text in it, was split whole three times a second.)
    if (log.length() < runScanAt) {
      runScanAt = 0;
      runCur = null;
      runOk = false;
      runNow = null;
    }
    List<String> done = new ArrayList<String>();
    int at = runScanAt;
    while (true) {
      int nl = log.indexOf('\n', at);
      if (nl < 0) break;
      String t = log.substring(at, nl).trim();
      at = nl + 1;
      java.util.regex.Matcher m = t.startsWith("=== File ") ? FILE_HEAD.matcher(t) : null;
      boolean head = m != null && m.matches();
      if (head || t.startsWith("Folder done:")) {
        if (runCur != null && runOk) done.add(runCur);
        runCur = head ? m.group(1) : null;
        runOk = false;
        if (head) runNow = runCur;
      } else if (runCur != null && t.startsWith("Succeeded")) {
        runOk = true;
      } else if (runCur != null && t.startsWith("Wrote ")) {
        String w = t.substring(6).replaceAll("\\s*\\(.*\\)$", "").trim();
        if (w.toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) SOURCE_OF.put(w, runCur);
      }
    }
    runScanAt = at;
    // (The file being answered now: its "Succeeded" seen, done already, before the next file's line.)
    if (runCur != null && runOk) done.add(runCur);
    List<String> fresh = new ArrayList<String>();
    for (String n : done) {
      if (!runMarked.add(n)) continue;
      fresh.add(n);
      Integer i = runIndex.get(n);
      if (i != null && !BatchLog.DONE.equals(e.states.get(i))) e.run(i, BatchLog.DONE, null);
    }
    String now = runNow;
    Integer i = now == null ? null : runIndex.get(now);
    if (i != null && BatchLog.WAITING.equals(e.states.get(i))) e.run(i, BatchLog.RUNNING, null);
    // Kept as they come: a run Android closes goes on from here with Skip already processed (only the newly answered).
    if (runKey != null && !fresh.isEmpty()) markDone(runKey, fresh);
  }

  /** runProgress's run: its labels' places and the files it marked done. */
  static BatchLog.Entry runIndexOf;
  static final java.util.Map<String, Integer> runIndex = new java.util.HashMap<String, Integer>();
  static final java.util.Set<String> runMarked = new java.util.HashSet<String>();
  /** runProgress's place in the log read so far, and the file it was on there (asked, answered), and the last one asked. */
  static int runScanAt;
  static String runCur, runNow;
  static boolean runOk;

  /** The answers the log says each file got ("=== File k of n: photo12.jpg ===" then "Wrote photo12.txt") into SOURCE_OF. */
  static void sources(String log) {
    String cur = null;
    for (String line : log.split("\n")) {
      String t = line.trim();
      java.util.regex.Matcher m = FILE_HEAD.matcher(t);
      if (m.matches()) cur = m.group(1);
      else if (cur != null && t.startsWith("Wrote ")) {
        String w = t.substring(6).replaceAll("\\s*\\(.*\\)$", "").trim();
        if (w.toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) SOURCE_OF.put(w, cur);
      }
    }
  }

  /** The run is over: its files left marked failed (asked, no answer) or not run, and the state. */
  public static void runEnds(String log, int code) {
    // (Over, one way or another: nothing left to go on with.)
    forgetLeft();
    BatchLog.Entry e = runLog;
    if (e == null) return;
    runProgress(log);
    runSeen = -1;
    int done = 0;
    synchronized (e) {
      for (int i = 0; i < e.states.size(); i++) {
        String st = e.states.get(i);
        if (BatchLog.DONE.equals(st)) done++;
        else if (BatchLog.RUNNING.equals(st)) e.run(i, BatchLog.FAILED, "no answer");
      }
    }
    e.state("finished: " + done + " of " + e.labels.size() + " answered" + (code == 0 ? "" : " (the run ended with code " + code + ")"), true);
    runLog = null;
  }

  /** The folder `key`'s files `names` unprocessed again (Skip already processed asks about them next run); how many. */
  public static int unmark(String key, java.util.Collection<String> names) {
    if (key == null || key.isEmpty() || doneDir == null || names == null || names.isEmpty()) return 0;
    File f = new File(doneDir, DONE_FILE);
    if (!f.isFile()) return 0;
    java.util.Set<String> drop = new java.util.HashSet<String>();
    for (String n : names) drop.add(FirstFrames.original(n));
    try {
      StringBuilder keep = new StringBuilder();
      int gone = 0;
      for (String line : new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
        if (line.isEmpty()) continue;
        int t = line.indexOf('\t');
        if (t > 0 && line.substring(0, t).equals(key) && drop.contains(line.substring(t + 1))) gone++;
        else keep.append(line).append('\n');
      }
      java.nio.file.Files.write(f.toPath(), keep.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
      return gone;
    } catch (Exception ex) {
      return 0;
    }
  }

  /** Reset processed: the folder `key`'s files all unprocessed again (Skip already processed goes over them next run); how many were forgotten. */
  public static int clearDone(String key) {
    if (key == null || key.isEmpty() || doneDir == null) return 0;
    File f = new File(doneDir, DONE_FILE);
    if (!f.isFile()) return 0;
    try {
      StringBuilder keep = new StringBuilder();
      int gone = 0;
      for (String line : new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
        if (line.isEmpty()) continue;
        int t = line.indexOf('\t');
        if (t > 0 && line.substring(0, t).equals(key)) gone++;
        else keep.append(line).append('\n');
      }
      java.nio.file.Files.write(f.toPath(), keep.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
      return gone;
    } catch (Exception ex) {
      return 0;
    }
  }

  /** The files answered added to the folder's list (kept also when Skip already processed is off). */
  public static void markDone(String key, List<String> names) {
    if (key == null || names.isEmpty() || doneDir == null) return;
    java.util.Set<String> have = done(key);
    StringBuilder sb = new StringBuilder();
    // (A video's first frame: kept by the video's own name, the one the folder lists next time.)
    List<String> real = new ArrayList<String>();
    for (String n : names) real.add(FirstFrames.original(n));
    for (String n : real) if (have.add(n)) sb.append(key).append('\t').append(n).append('\n');
    if (sb.length() == 0) return;
    try {
      doneDir.mkdirs();
      File f = new File(doneDir, DONE_FILE);
      java.nio.file.Files.write(f.toPath(), sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8),
          java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
      // (The list kept as now written: the next done() reads nothing again.)
      synchronized (DONE_CACHE) {
        DONE_CACHE.put(key, have);
        DONE_STAMP.put(key, f.length() + ":" + f.lastModified());
      }
    } catch (Exception ignored) {
      // only not kept
    }
  }

  /**
   * Whether a run's raw answer (the chat as SogniChat wrote it) is written to disk: not when Output name is
   * given (the processed copy is saved under that name: into the Output folder, else Download; the raw one is
   * only read for it). `programText` the program's source (its Params: which argument is Output name).
   */
  public static boolean rawKept(String program, String programText, List<String> argv) {
    if (!"SogniChat.java".equals(program) || argv == null) return true;
    return outputName(programText == null ? java.util.Collections.<ProgramParams.Param>emptyList() : parsed(programText), argv) == null;
  }

  /** The program's Params, parsed once while its text stays the same (parsed after each run on the screen's thread, it took seconds). */
  static String parsedText;
  static List<ProgramParams.Param> parsedParams;

  static synchronized List<ProgramParams.Param> parsed(String text) {
    if (parsedParams == null || !text.equals(parsedText)) {
      parsedParams = ProgramParams.parse(text);
      parsedText = text;
    }
    return parsedParams;
  }

  /** The run's Output name (its first argument that is not a switch or a switch's value), or null. */
  public static String outputName(List<ProgramParams.Param> ps, List<String> argv) {
    for (int i = 0; argv != null && i < argv.size(); i++) {
      String w = argv.get(i) == null ? "" : argv.get(i).trim();
      if (w.startsWith("-")) {
        ProgramParams.Param p = null;
        for (ProgramParams.Param q : ps) if (q.flag && q.token.equals(w)) p = q;
        if ((p == null || p.takesValue) && i + 1 < argv.size() && argv.get(i + 1) != null && !argv.get(i + 1).startsWith("-")) i++;
        continue;
      }
      if (!w.isEmpty()) return w;
    }
    return null;
  }

  /** Where the processed answer goes: --output_dir, else "" (Download) when the raw one is not kept, else null (not saved by itself). */
  public static String answerDir(List<String> argv, boolean rawKept) {
    String given = arg(argv, "--output_dir");
    return given != null ? given : rawKept ? null : "";
  }

  /** The text files the run wrote (its answers), in order. */
  public static List<JavaRun.FileOut> answers(List<JavaRun.FileOut> files) {
    List<JavaRun.FileOut> out = new ArrayList<JavaRun.FileOut>();
    if (files != null) for (JavaRun.FileOut f : files) if (f != null && f.name != null && f.bytes != null && f.name.toLowerCase(Locale.ROOT).endsWith(".txt")) out.add(f);
    return out;
  }

  /** An answer's file name once cut: the same name in --output_dir, else <name>-trimmed.txt beside the chat. */
  public static String cutName(String name, boolean ownFolder) {
    return ownFolder ? name : TextReady.savedName(name);
  }

  /** As above, %g (Send to group's group; "" none) and the other choice codes filled in. */
  public static String cutName(String name, boolean ownFolder, String group) {
    return cutName(TextReady.outName(name, group), ownFolder);
  }

  /** The log's words for the answers sent to the preset group (Send to program and group), "" when none. */
  public static String sentNote(int n, String[] preset) {
    return preset == null || n == 0 ? "" : "; " + n + " sent to " + preset[0] + "'s group " + preset[1] + " as sections";
  }

  /** The log's words for answers left out because nothing was left of them once processed ("" when none). */
  public static String emptyNote(int n) {
    return n == 0 ? "" : "; " + n + " empty after processing, left out (not saved, sent or rendered)";
  }

  /** The log's line after the answers are saved. */
  public static String saved(int n, String where, String[] setting) {
    String how = TextReady.NO_CUT.equals(setting[0]) || setting[1].isEmpty() ? "whole" : setting[0].toLowerCase(Locale.ROOT) + " “" + setting[1] + "”";
    return "Answers saved (" + how + "): " + n + " file" + (n == 1 ? "" : "s") + " in " + where;
  }

  /** Input folder's Batch log button: a batch log's text files (Random avatars, answers...) as the input folder. */
  public static final String FROM_BATCH = "Batch log";

  /** The batch logs with text files, newest first: {the log, its text files' names in order (name -> where)}. */
  public static List<Object[]> batchTexts() {
    List<Object[]> out = new ArrayList<Object[]>();
    for (Logs.Entry e : Logs.entries(BatchLog.TYPE)) {
      java.util.Map<String, String> texts = new java.util.LinkedHashMap<String, String>();
      for (java.util.Map.Entry<String, String> f : BatchLog.files(Logs.text(e)).entrySet()) if (f.getKey().toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) texts.put(f.getKey(), f.getValue());
      if (!texts.isEmpty()) out.add(new Object[] {e, texts});
    }
    return out;
  }

  /** A batch log's row in the list: its title, when, and how many texts. */
  public static String batchLabel(Object[] b) {
    Logs.Entry e = (Logs.Entry) b[0];
    int n = ((java.util.Map<?, ?>) b[1]).size();
    return e.title + " \u00b7 " + new java.text.SimpleDateFormat("d.M. HH:mm", java.util.Locale.ROOT).format(new java.util.Date(e.when)) + " \u00b7 " + n + (n == 1 ? " text" : " texts");
  }

  /** A logged text's name as its copy is named (no characters a file name cannot have). */
  public static String safeName(String name) {
    return name.replaceAll("[\\\\/:*?\"<>|]", "_");
  }

  /** All batch logs: the first row of the list. */
  public static String allLabel(List<Object[]> logs) {
    int n = 0;
    for (Object[] b : logs) n += ((java.util.Map<?, ?>) b[1]).size();
    return "All batch logs \u00b7 " + n + (n == 1 ? " text" : " texts") + " in " + logs.size() + (logs.size() == 1 ? " log" : " logs");
  }

  /** All batch logs' folder (the same each time: Skip already processed leaves out what was answered; new logs' texts added). */
  public static File allBatchFolder(File base) {
    return new File(new File(base, "from-batch"), "all-batch-logs");
  }

  /** Every log's texts into `dir` (a name copied already left as it is). What was done. */
  public static String copyBatches(List<Object[]> logs, File dir, java.util.function.BiFunction<String, String, byte[]> read) {
    return copyBatches(logs, dir, read, null);
  }

  public static String copyBatches(List<Object[]> logs, File dir, java.util.function.BiFunction<String, String, byte[]> read, java.util.function.Consumer<String> progress) {
    java.util.Map<String, String> all = new java.util.LinkedHashMap<String, String>();
    for (Object[] b : logs) {
      @SuppressWarnings("unchecked")
      java.util.Map<String, String> texts = (java.util.Map<String, String>) b[1];
      for (java.util.Map.Entry<String, String> t : texts.entrySet()) if (!all.containsKey(t.getKey())) all.put(t.getKey(), t.getValue());
    }
    Logs.Entry first = logs.isEmpty() ? null : (Logs.Entry) logs.get(0)[0];
    String said = copyBatch(new Object[] {first, all}, dir, read, progress);
    return said.replaceFirst(" of \"[^\"]*\" in the input folder", " of all " + logs.size() + " batch logs in the input folder");
  }

  /** The folder a batch log's texts are copied into (the same for the same log: Skip already processed works again). */
  public static File batchFolder(File base, Logs.Entry e) {
    return new File(new File(base, "from-batch"), "batch-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(new java.util.Date(e.when)));
  }

  /** A text read where its log says (`read`: name, where -> its bytes, or null); written into `dir`. What was done. */
  public static String copyBatch(Object[] b, File dir, java.util.function.BiFunction<String, String, byte[]> read) {
    return copyBatch(b, dir, read, null);
  }

  /** As above; `progress` told every 25 texts ("Batch log: 150 of 2838 texts…"). */
  public static String copyBatch(Object[] b, File dir, java.util.function.BiFunction<String, String, byte[]> read, java.util.function.Consumer<String> progress) {
    @SuppressWarnings("unchecked")
    java.util.Map<String, String> texts = (java.util.Map<String, String>) b[1];
    dir.mkdirs();
    int got = 0;
    List<String> missing = new ArrayList<String>();
    int seen = 0;
    for (java.util.Map.Entry<String, String> t : texts.entrySet()) {
      if (progress != null && ++seen % 25 == 0) progress.accept("Batch log: copying the texts, " + seen + " of " + texts.size() + "\u2026");
      File to = new File(dir, safeName(t.getKey()));
      if (to.isFile() && to.length() > 0) {
        got++;
        continue;
      }
      byte[] bytes = null;
      try {
        bytes = read.apply(t.getKey(), t.getValue());
      } catch (Exception ignored) {
        // not there
      }
      if (bytes == null) {
        missing.add(t.getKey());
        continue;
      }
      try {
        java.nio.file.Files.write(to.toPath(), bytes);
        got++;
      } catch (Exception ex) {
        missing.add(t.getKey());
      }
    }
    return got + " of " + texts.size() + (texts.size() == 1 ? " text" : " texts") + " of \"" + (b[0] == null ? "" : ((Logs.Entry) b[0]).title) + "\" in the input folder"
        + (missing.isEmpty() ? "" : "; not found: " + String.join(", ", missing.subList(0, Math.min(5, missing.size()))) + (missing.size() > 5 ? ", ..." : ""));
  }
}
