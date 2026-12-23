package pulsekit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * File > Downloads: the Sogni runs PyJav made and the files they downloaded (pictures, videos,
 * music, SogniChat's tool results and its answer as a text file), with the prompt sheet each saved
 * and the prompt library version it was stored as. A run is in progress from Run until its result
 * is in, pending while what it stores (the prompt library, Save prompt) is not done yet, then
 * finished or failed. Kept beside the prompt library (sogni-downloads.txt), each run sealed with the
 * library's key (file names stay private); a run the app was stopped in is failed when it starts
 * again. At most MAX runs, the oldest go first.
 */
public final class SogniDownloads {
  public static final String PENDING = "pending";
  public static final String PROGRESS = "progress";
  public static final String FINISHED = "finished";
  public static final String FAILED = "failed";
  public static final int MAX = 200;

  /** A file a run downloaded: its name, where it is (a path, or a content:// address), its kind. */
  public static final class Item {
    public String name = "";
    public String where = "";
    /** Download/name, a folder's label: where it is, said for people. */
    public String shown = "";
    /** Moved out of Download (Move to, Move downloaded media files to): not moved again. */
    public boolean away;

    public String kind() {
      return kindOf(name);
    }
  }

  /** One run. */
  public static final class Run {
    /** Its line as last sealed (and the text sealed): a write seals only the runs that changed (each seal is a keystore call). */
    String sealedText, sealedLine;
    public long id;
    public String program = "";
    public long started;
    public long ended;
    public String state = PROGRESS;
    /** Its verdict ("Succeeded: x.png", "Failed: ..."). */
    public String status = "";
    public final List<Item> items = new ArrayList<Item>();
    /** The prompt sheet it saved (where), and the prompt library version it was stored as (0: none). */
    public String sheet = "";
    public String sheetName = "";
    public long versionId;
    /** The arguments it ran with (Create again loads the program with them). */
    public String args = "";
    /** Its Sogni workflow ("Workflow: <id>" in the run's log), kept as soon as it is known: Resume download joins it again. */
    public String workflow = "";
    /** The exact arguments it ran with (Resume download runs it with them and --workflow). */
    public final List<String> argv = new ArrayList<String>();
    /**
     * Params' Destination subfolder (DownloadMove.SUB_PARAM): Move puts the run's files in it, under their
     * type's folder; its % codes are filled in for each file when it is moved. "" for none.
     */
    public String subfolder = "";

    /** "SogniPedit" for SogniPedit.java. */
    public String programName() {
      return program.replaceAll("\\.(java|py|jar|class)$", "");
    }

    /** "10-12 14:22". */
    public String when() {
      return new java.text.SimpleDateFormat("MM-dd HH:mm", Locale.ROOT).format(new java.util.Date(started));
    }
  }

  private static File file;
  private static final List<Run> RUNS = new ArrayList<Run>();
  private static long next = 1;

  private SogniDownloads() {}

  /** The list kept in `dir`; a run left in progress or pending (the app stopped) is failed. */
  public static synchronized void init(File dir) {
    File at = dir == null ? null : new File(dir, "sogni-downloads.txt");
    if (at != null && at.equals(file)) return;
    // (A write waiting: done into the list it was for, before another is read.)
    if (pending) writeNow();
    file = at;
    RUNS.clear();
    if (file == null || !file.isFile()) return;
    boolean stopped = false;
    try {
      for (String line : new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).split("\n")) {
        if (!line.startsWith("run=")) continue;
        Run r;
        try {
          String text = Sealed.openText(line.substring(4).trim());
          r = decode(text);
          if (r != null) {
            r.sealedText = text;
            r.sealedLine = line.substring(4).trim();
          }
        } catch (Exception ex) {
          continue;
        }
        if (r == null) continue;
        if (PROGRESS.equals(r.state) || PENDING.equals(r.state)) {
          r.state = FAILED;
          if (r.status.length() == 0 || r.status.startsWith("Running") || r.status.startsWith("Reconnecting") || r.status.startsWith("Resuming") || r.status.startsWith("Queued")) {
            r.status = "Failed: Pulsekit was closed during the run" + (r.workflow.length() > 0 ? " (Resume download fetches it)" : "");
          }
          // Params' --workflow list says so for its workflow.
          if (r.workflow.length() > 0) SogniHistory.closed(r.workflow, r.program);
          stopped = true;
        }
        RUNS.add(r);
        next = Math.max(next, r.id + 1);
      }
    } catch (Exception ignored) {
      // an unreadable list starts empty
    }
    if (stopped) write();
  }

  /** True for the programs whose downloads are listed: the Sogni programs, and the others with Also other programs' files. */
  public static boolean listed(String program) {
    return sogni(program) || other(program) && DownloadMove.othersOn();
  }

  /** A Sogni program. */
  public static boolean sogni(String program) {
    return program != null && program.toLowerCase(Locale.ROOT).startsWith("sogni");
  }

  /** One of Pulsekit's other programs (not a Sogni one, not a prompt sheet). */
  public static boolean other(String program) {
    return program != null && program.length() > 0 && !sogni(program) && !program.toLowerCase(Locale.ROOT).endsWith(".prompt");
  }

  /** A run of another program that ended without saving a file: taken off the list (true when it was). */
  public static synchronized boolean dropIfEmpty(long id) {
    Run r = run(id);
    if (r == null || sogni(r.program) || !r.items.isEmpty()) return false;
    RUNS.remove(r);
    write();
    return true;
  }

  /** Run pressed: the run is in progress. Its id. */
  public static synchronized long started(String program, long now) {
    Run r = new Run();
    r.id = Math.max(next, now);
    next = r.id + 1;
    r.program = program == null ? "" : program;
    r.started = now;
    r.state = PROGRESS;
    RUNS.add(r);
    while (RUNS.size() > MAX) RUNS.remove(0);
    write();
    return r.id;
  }

  /** The run timed out with its workflow still going on Sogni and is joined again: in progress, saying so. */
  public static synchronized void reconnecting(long id, String note) {
    Run r = run(id);
    if (r == null) return;
    r.state = PROGRESS;
    r.status = note == null ? "" : note;
    write();
  }

  /** The run's Sogni workflow, from its log as it runs ("Workflow: <id>"); kept at once, so a run the app lost can be resumed. */
  public static synchronized void workflow(long id, String workflow) {
    Run r = run(id);
    if (r == null || workflow == null || workflow.trim().length() == 0 || workflow.trim().equals(r.workflow)) return;
    r.workflow = workflow.trim();
    write();
    // Params' --workflow list has it at once too (not only when the run ends).
    SogniHistory.started(r.workflow, r.program, System.currentTimeMillis());
  }

  /**
   * The run waits for its files' choices (group, category, tags: their ready dialogs) before Move
   * automatically moves it, and before its files named with choice codes are renamed: its Destination
   * subfolder or a file's name has their codes (%g, %c, %c1, %c2, %t1, %t2).
   */
  public static synchronized boolean waitsForChoices(long id) {
    Run r = run(id);
    if (r == null) return false;
    if (DownloadMove.needsChoices(r.subfolder)) return true;
    for (Item item : r.items) if (DownloadMove.needsChoices(item.name)) return true;
    return false;
  }

  /** The run's files named with choice codes (an output name such as Img-%g), still to be renamed. */
  public static synchronized List<Item> namedWithChoices(long id) {
    List<Item> out = new ArrayList<Item>();
    Run r = run(id);
    if (r != null) for (Item item : r.items) if (!item.away && DownloadMove.needsChoices(item.name)) out.add(item);
    return out;
  }

  /** The run's Destination subfolder (Params' DownloadMove.SUB_PARAM, taken off the program's arguments). */
  public static synchronized void subfolder(long id, String pattern) {
    Run r = run(id);
    if (r == null) return;
    r.subfolder = pattern == null ? "" : pattern.trim();
    write();
  }

  /** The exact arguments the run started with (Resume download). */
  public static synchronized void argv(long id, List<String> argv) {
    Run r = run(id);
    if (r == null || argv == null) return;
    r.argv.clear();
    for (String a : argv) r.argv.add(a == null ? "" : a);
    write();
  }

  /** The workflow id in a run's log so far ("Workflow: <id>"), or null. */
  public static String workflowIn(String log) {
    if (log == null) return null;
    int at = log.lastIndexOf("Workflow: ");
    if (at < 0) return null;
    int end = log.indexOf('\n', at);
    String id = (end < 0 ? log.substring(at + 10) : log.substring(at + 10, end)).trim();
    return id.length() == 0 || id.indexOf(' ') >= 0 ? null : id;
  }

  /** Resume download is offered: a failed run with its workflow known and nothing downloaded. */
  public static boolean canResume(Run r) {
    return r != null && FAILED.equals(r.state) && r.workflow.length() > 0 && r.items.isEmpty();
  }

  /** Resume download's arguments: the run's own, with --workflow <its workflow> (so the prompt and its sheet stay the same). */
  public static List<String> resumeArgs(Run r) {
    List<String> out = new ArrayList<String>();
    for (int i = 0; i < r.argv.size(); i++) {
      String a = r.argv.get(i);
      if ("--workflow".equals(a)) {
        i++;
        continue;
      }
      out.add(a);
    }
    out.add("--workflow");
    out.add(r.workflow);
    // Its Destination subfolder stays with it (PyJav takes it off again).
    if (r.subfolder.length() > 0) {
      out.add(DownloadMove.SUB_PARAM);
      out.add(r.subfolder);
    }
    return out;
  }

  public static final String RESUME = "Resume download";

  /** Resume download pressed: the run is in progress again, saying so; the note. */
  public static synchronized String resuming(long id) {
    Run r = run(id);
    if (r == null) return "";
    String note = "Resuming workflow " + r.workflow + "\u2026";
    r.state = PROGRESS;
    r.status = note;
    r.started = r.started <= 0 ? System.currentTimeMillis() : r.started;
    write();
    return note;
  }

  /** Mark as ready: a pending or in-progress run the app lost track of is let go (finished, or failed with nothing saved). */
  public static synchronized void markReady(long id) {
    Run r = run(id);
    if (r == null) return;
    if (!PROGRESS.equals(r.state) && !PENDING.equals(r.state)) return;
    if (r.status.length() == 0 || r.status.startsWith("Reconnecting") || r.status.startsWith("Running")) r.status = r.items.isEmpty() ? "Failed: marked as ready" : "Marked as ready";
    r.state = r.status.startsWith("Succeeded") || (!r.status.startsWith("Failed") && !r.items.isEmpty()) ? FINISHED : FAILED;
    r.ended = System.currentTimeMillis();
    write();
  }

  /** "12 min 5 s" since the run started (for In progress and Pending). */
  public static String elapsed(Run r, long now) {
    long s = Math.max(0, (now - r.started) / 1000);
    if (s < 60) return s + " s";
    if (s < 3600) return (s / 60) + " min " + (s % 60) + " s";
    return (s / 3600) + " h " + ((s / 60) % 60) + " min";
  }

  /** Why a run is where it is, for Pending and In progress: "queued", "reconnecting", "storing in the prompt library". */
  public static String reason(Run r) {
    String st = r.status == null ? "" : r.status;
    if (PENDING.equals(r.state)) return st.startsWith("Failed") ? "failed, finishing up" : "storing in the prompt library";
    if (st.startsWith("Reconnecting")) return "reconnecting";
    if (st.startsWith("Queued")) return "queued";
    return "running";
  }

  /**
   * The run's result is in: its verdict, and the files it says it saved ("saved Download/x.png",
   * "Saved /home/me/Downloads/x.png" lines in `log`); `where` gives a file's content:// address
   * when one is known (by what the line says). Pending until done().
   */
  public static synchronized void result(long id, String status, String log, java.util.Map<String, String> where) {
    Run r = run(id);
    if (r == null) return;
    r.status = status == null ? "" : status;
    r.state = PENDING;
    addSaved(r, log, where);
    write();
  }

  /** More files the run saved (a prompt sheet, after Save prompt), from "saved ..." lines. */
  public static synchronized void saved(long id, String log, java.util.Map<String, String> where) {
    Run r = run(id);
    if (r == null) return;
    addSaved(r, log, where);
    write();
  }

  /** The prompt library version the run's sheet was stored as. */
  public static synchronized void stored(long id, long versionId) {
    Run r = run(id);
    if (r == null || versionId == 0) return;
    r.versionId = versionId;
    // The Sogni boxes in General settings leave out the prompts their programs stored.
    SogniShown.record(versionId, r.program);
    write();
  }

  /** What the run stores is stored: finished, or failed when its verdict is not "Succeeded". */
  public static synchronized void done(long id) {
    Run r = run(id);
    if (r == null) return;
    r.state = r.status.startsWith("Succeeded") || (!r.status.startsWith("Failed") && !r.items.isEmpty()) ? FINISHED : FAILED;
    r.ended = System.currentTimeMillis();
    write();
  }

  private static void addSaved(Run r, String log, java.util.Map<String, String> where) {
    if (log == null) return;
    for (String line : log.split("\n")) {
      String t = line.trim();
      String at = t.startsWith("saved ") ? t.substring(6).trim() : t.startsWith("Saved ") ? t.substring(6).trim() : null;
      if (at == null || at.length() == 0 || at.startsWith("prompt ")) continue;
      int slash = Math.max(at.lastIndexOf('/'), at.lastIndexOf('\\'));
      String name = slash >= 0 ? at.substring(slash + 1) : at;
      // The workflow's own records are not downloads.
      if (name.startsWith("sogni_workflow")) continue;
      String uri = where == null ? null : where.get(at);
      if (name.toLowerCase(Locale.ROOT).endsWith(".prompt")) {
        r.sheet = uri != null ? uri : at;
        r.sheetName = name;
        continue;
      }
      boolean seen = false;
      for (Item i : r.items) if (i.shown.equals(at)) seen = true;
      if (seen) continue;
      Item item = new Item();
      item.name = name;
      item.shown = at;
      item.where = uri != null ? uri : at;
      r.items.add(item);
    }
  }

  /** Finished's Sort by: newest first (the default), oldest first, by program, by type (pictures, videos, sounds...). */
  public static final String[] SORTS = {"Newest first", "Oldest first", "Program", "Type"};
  public static String sort = SORTS[0];

  /** Whether the tab shows its runs under program headings (Sort by Program, and the Pending and In progress tabs). */
  public static boolean byProgram(String state) {
    return !FINISHED.equals(state) || "Program".equals(sort);
  }

  /** The program whose run stored this prompt version, or null. */
  public static synchronized String programOfVersion(long versionId) {
    if (versionId == 0) return null;
    for (Run r : RUNS) if (r.versionId == versionId) return r.program;
    return null;
  }

  /**
   * Whether General settings show the run: its program by the Sogni boxes, and (once it has files)
   * one of them by the file types (a run that made only videos is not shown with Show videos off).
   */
  public static boolean shown(Run r) {
    if (!AppSettings.listsProgram(r.program)) return false;
    return r.items.isEmpty() || !shownItems(r).isEmpty();
  }

  /** The run's files General settings show (the file types and the Sogni boxes). */
  public static List<Item> shownItems(Run r) {
    List<Item> out = new ArrayList<Item>();
    for (Item it : r.items) if (AppSettings.showsFile(it.name)) out.add(it);
    return out;
  }

  /** Where the newest download named `name` is now (after a Move to its folder, a rename), or null when none is listed. */
  public static synchronized String whereNow(String name) {
    if (name == null) return null;
    // (Its own name first; then a copy of it: Move renames one that meets a file of its name, "Testi_59 (1).png".)
    Item best = null;
    long when = -1;
    for (int pass = 0; pass < 2 && best == null; pass++) for (Run r : RUNS) for (Item it : r.items) {
      long t = r.ended > 0 ? r.ended : r.started;
      if ((pass == 0 ? name.equals(it.name) : ChatFolder.copyOf(name, it.name)) && t >= when && it.where != null && !it.where.isEmpty()) {
        best = it;
        when = t;
      }
    }
    return best == null || best.where == null || best.where.isEmpty() ? null : best.where;
  }

  /** The runs in one tab (PENDING, PROGRESS, or FINISHED for finished and failed); Finished in the order Sort by says, the others by program, the newest first. */
  public static synchronized List<Run> tab(String state) {
    List<Run> out = new ArrayList<Run>();
    for (Run r : RUNS) {
      boolean in = FINISHED.equals(state) ? FINISHED.equals(r.state) || FAILED.equals(r.state) : state.equals(r.state);
      // Those General settings leave out (the Sogni boxes, the file types) are not listed.
      if (in && shown(r)) out.add(r);
    }
    final String how = FINISHED.equals(state) ? sort : "Program";
    Collections.sort(out, new Comparator<Run>() {
      @Override
      public int compare(Run a, Run b) {
        long ta = a.ended > 0 ? a.ended : a.started, tb = b.ended > 0 ? b.ended : b.started;
        if ("Oldest first".equals(how)) return Long.compare(ta, tb);
        if ("Type".equals(how)) {
          int k = typeOf(a).compareTo(typeOf(b));
          if (k != 0) return k;
        } else if ("Program".equals(how)) {
          int p = a.programName().compareToIgnoreCase(b.programName());
          if (p != 0) return p;
        }
        return Long.compare(tb, ta);
      }
    });
    return out;
  }

  /** A run's type for Sort by Type: its first file's kind ("picture", "video"...), "~" for none (last). */
  static String typeOf(Run r) {
    return r.items.isEmpty() ? "~" : r.items.get(0).kind();
  }

  /** Clear all (Finished): the finished and failed runs leave the list (their files stay); how many went. */
  public static synchronized int clearFinished() {
    int n = 0;
    for (int i = RUNS.size() - 1; i >= 0; i--) {
      if (FINISHED.equals(RUNS.get(i).state) || FAILED.equals(RUNS.get(i).state)) {
        RUNS.remove(i);
        n++;
      }
    }
    write();
    return n;
  }

  /** The finished runs whose files were all moved out of Download, taken off the list; how many. */
  public static synchronized int clearMoved() {
    int n = 0;
    for (int i = RUNS.size() - 1; i >= 0; i--) {
      if (allMoved(RUNS.get(i))) {
        RUNS.remove(i);
        n++;
      }
    }
    write();
    return n;
  }

  /** How many finished runs have all their files moved out of Download (Clear the list asks about them). */
  public static synchronized int movedRuns() {
    int n = 0;
    for (Run r : RUNS) if (allMoved(r)) n++;
    return n;
  }

  private static boolean allMoved(Run r) {
    if (!FINISHED.equals(r.state) || r.items.isEmpty()) return false;
    for (Item it : r.items) if (!it.away) return false;
    return true;
  }

  /** The download (still in Download) known by one of these places or addresses, or null. */
  public static synchronized Item inDownload(java.util.Collection<String> olds) {
    for (Run r : RUNS) for (Item it : r.items) if (!it.away && it.where != null && olds.contains(it.where)) return it;
    return null;
  }

  /** The finished downloads' files not moved out of Download yet (Clear all says so). */
  public static synchronized int notMoved() {
    int n = 0;
    for (Run r : RUNS) if (FINISHED.equals(r.state)) for (Item it : r.items) if (!it.away) n++;
    return n;
  }

  /** The arguments a run started with (Create again). */
  public static synchronized void args(long id, String line) {
    Run r = run(id);
    if (r == null) return;
    r.args = line == null ? "" : line;
    write();
  }

  public static synchronized int count() {
    return RUNS.size();
  }

  public static synchronized Run run(long id) {
    for (Run r : RUNS) if (r.id == id) return r;
    return null;
  }

  /** Clear: the item leaves the list (the file stays); a run with no items left, and a failed one, goes. */
  public static synchronized void clear(long id, Item item) {
    Run r = run(id);
    if (r == null) return;
    if (item != null) r.items.remove(item);
    if (item == null || r.items.isEmpty()) RUNS.remove(r);
    write();
  }

  /** The item is now `name` at `where` (renamed or moved). */
  public static synchronized void moved(Item item, String name, String where, String shown) {
    item.name = name;
    item.where = where;
    item.shown = shown;
    write();
  }

  /** The item moved out of Download to `where` (Move to, Move downloaded media files to): not moved again. */
  public static synchronized void movedAway(Item item, String name, String where, String shown) {
    item.away = true;
    moved(item, name, where, shown);
  }

  /** The folder the list is kept in (Move downloaded media files to keeps its settings beside it). */
  public static synchronized File dir() {
    return file == null ? null : file.getParentFile();
  }

  /** The run's prompt sheet and library version are gone (deleted with a file). */
  public static synchronized void unlinked(Run r) {
    r.sheet = "";
    r.sheetName = "";
    r.versionId = 0;
    write();
  }

  /** "picture", "video", "audio", "text" or "file". */
  public static String kindOf(String name) {
    // (The ending looked up, no pattern compiled for each file.)
    String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
    int dot = n.lastIndexOf('.');
    String e = dot >= 0 ? n.substring(dot + 1) : "";
    if (e.equals("png") || e.equals("jpg") || e.equals("jpeg") || e.equals("webp") || e.equals("gif") || e.equals("bmp")) return "picture";
    if (e.equals("mp4") || e.equals("m4v") || e.equals("webm") || e.equals("mov") || e.equals("mkv")) return "video";
    if (e.equals("mp3") || e.equals("wav") || e.equals("flac") || e.equals("m4a") || e.equals("ogg") || e.equals("aac")) return "audio";
    if (e.equals("txt") || e.equals("md") || e.equals("json") || e.equals("prompt")) return "text";
    return "file";
  }

  /** "Finished · 10-12 14:22 · Succeeded: x.png". */
  public static String runLabel(Run r) {
    return runLabel(r, System.currentTimeMillis());
  }

  /** In progress and Pending also say how long since Run and why: "In progress \u00b7 10-12 14:22 \u00b7 3 min 5 s, queued". */
  public static String runLabel(Run r, long now) {
    boolean going = PROGRESS.equals(r.state) || PENDING.equals(r.state);
    String state = PROGRESS.equals(r.state) ? "In progress" : PENDING.equals(r.state) ? "Pending" : FINISHED.equals(r.state) ? "Finished" : "Failed";
    String s = r.status.length() > 80 ? r.status.substring(0, 80) + "\u2026" : r.status;
    return state + " \u00b7 " + r.when() + (going ? " \u00b7 " + elapsed(r, now) + ", " + reason(r) : "") + (s.length() == 0 ? "" : " \u00b7 " + s);
  }

  /** Runs opened or closed in the list (a run's caption toggles its files), by run id. */
  public static final java.util.Map<Long, Boolean> OPEN = new java.util.concurrent.ConcurrentHashMap<Long, Boolean>();

  /** A run is open (its files shown) as last toggled; else when it is the newest of the list or has few files. */
  public static boolean isOpen(Run r, List<Run> list) {
    Boolean b = OPEN.get(r.id);
    if (b != null) return b.booleanValue();
    if (r.items.size() <= 5) return true;
    long newest = Long.MIN_VALUE;
    if (list != null) for (Run x : list) newest = Math.max(newest, x.started);
    return r.started >= newest;
  }

  public static void toggle(Run r, List<Run> list) {
    OPEN.put(r.id, !isOpen(r, list));
  }

  /** A run's caption: an arrow when it has files (open or closed), its program (when no headings say it), the run, and how many files. */
  public static String caption(Run r, boolean program, List<Run> list) {
    int n = shownItems(r).size();
    String arrow = n == 0 ? "" : isOpen(r, list) ? "\u25be " : "\u25b8 ";
    return arrow + (program ? r.programName() + " \u00b7 " : "") + runLabel(r) + (n == 0 ? "" : " \u00b7 " + n + (n == 1 ? " file" : " files"));
  }

  /** The tab's title: "In progress (1)". */
  public static String tabLabel(String state) {
    String name = PROGRESS.equals(state) ? "In progress" : PENDING.equals(state) ? "Pending" : "Finished / failed";
    return name + " (" + tab(state).size() + ")";
  }

  /** The tab shown first: In progress when a run is going, else Pending when one waits, else Finished / failed. */
  public static String firstTab() {
    if (!tab(PROGRESS).isEmpty()) return PROGRESS;
    if (!tab(PENDING).isEmpty()) return PENDING;
    return FINISHED;
  }

  /** A write waiting (the list written once, a moment after its last change, off the caller's thread). */
  private static boolean pending;
  /** Writes in the background (off in the tests: each change written at once). */
  public static volatile boolean background = true;

  private static void write() {
    if (file == null) return;
    // (On the screen's thread each run's start wrote the whole list, every run encoded again: 2.5 to 4.5 s, and memory.)
    if (!background) {
      writeNow();
      return;
    }
    if (pending) return;
    pending = true;
    Thread t = new Thread(() -> {
      try {
        Thread.sleep(1500);
      } catch (InterruptedException ignored) {
        // written now
      }
      synchronized (SogniDownloads.class) {
        if (pending) writeNow();
      }
    }, "pulsekit-downloads-write");
    t.setDaemon(true);
    t.setPriority(Thread.MIN_PRIORITY);
    t.start();
  }

  /** The list written now (a write waiting, done). */
  public static synchronized void flush() {
    if (pending) writeNow();
  }

  private static void writeNow() {
    pending = false;
    if (file == null) return;
    StringBuilder sb = new StringBuilder();
    for (Run r : RUNS) {
      try {
        String text = encode(r);
        // Unchanged since it was last sealed: its sealed line as it was (sealing them all made each write take seconds).
        if (r.sealedLine == null || !text.equals(r.sealedText)) {
          r.sealedLine = Sealed.sealText(text);
          r.sealedText = text;
        }
        sb.append("run=").append(r.sealedLine).append('\n');
      } catch (Exception ex) {
        // without the library's key the list is kept for this session only
      }
    }
    try {
      SafeWrite.write(file, sb.toString().getBytes(StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // kept in memory
    }
  }

  private static final char F = '\u001f';
  private static final char I = '\u001e';

  static String encode(Run r) {
    StringBuilder sb = new StringBuilder();
    sb.append(r.id).append(F).append(clean(r.program)).append(F).append(r.started).append(F).append(r.ended).append(F).append(r.state).append(F)
        .append(clean(r.status)).append(F).append(clean(r.sheet)).append(F).append(clean(r.sheetName)).append(F).append(r.versionId).append(F);
    for (int i = 0; i < r.items.size(); i++) {
      Item item = r.items.get(i);
      if (i > 0) sb.append(I);
      sb.append(clean(item.name)).append('\t').append(clean(item.where)).append('\t').append(clean(item.shown)).append('\t').append(item.away ? "1" : "0");
    }
    // After the items (a list from before has none).
    sb.append(F).append(clean(r.args));
    sb.append(F).append(clean(r.workflow)).append(F);
    for (int i = 0; i < r.argv.size(); i++) sb.append(i == 0 ? "" : String.valueOf(I)).append(clean(r.argv.get(i)));
    sb.append(F).append(clean(r.subfolder));
    return sb.toString();
  }

  static Run decode(String s) {
    String[] f = s.split(String.valueOf(F), -1);
    if (f.length < 10) return null;
    Run r = new Run();
    try {
      r.id = Long.parseLong(f[0]);
      r.program = f[1];
      r.started = Long.parseLong(f[2]);
      r.ended = Long.parseLong(f[3]);
      r.state = f[4];
      r.status = f[5];
      r.sheet = f[6];
      r.sheetName = f[7];
      r.versionId = Long.parseLong(f[8]);
    } catch (NumberFormatException ex) {
      return null;
    }
    if (f[9].length() > 0) {
      for (String one : f[9].split(String.valueOf(I))) {
        String[] p = one.split("\t", -1);
        if (p.length < 3) continue;
        Item item = new Item();
        item.name = p[0];
        item.where = p[1];
        item.shown = p[2];
        item.away = p.length > 3 && "1".equals(p[3]);
        r.items.add(item);
      }
    }
    if (f.length > 10) r.args = f[10];
    if (f.length > 11) r.workflow = f[11];
    if (f.length > 12 && f[12].length() > 0) for (String a : f[12].split(String.valueOf(I), -1)) r.argv.add(a);
    if (f.length > 13) r.subfolder = f[13];
    return r;
  }

  private static String clean(String s) {
    return s == null ? "" : s.replace(F, ' ').replace(I, ' ').replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
  }
}
