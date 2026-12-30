package pulsekit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Downloads > Finished: Move downloaded media files to. Images, videos and music each have a box
 * and a folder; Move now moves the finished downloads of the ticked kinds out of Download into
 * their folders; Move automatically does so as each run finishes. Kept in download-move.txt beside
 * the Downloads list.
 */
public final class DownloadMove {
  private DownloadMove() {}

  public static final String TITLE = "Move downloaded media files to";
  public static final String MOVE_NOW = "Move now";
  public static final String AUTO = "Move automatically";
  /** The kinds (SogniDownloads.kindOf) and their names. */
  public static final String[] KINDS = {"picture", "video", "audio"};
  public static final String[] NAMES = {"Images", "Videos", "Music"};
  static final String FILE = "download-move.txt";

  public static boolean on;
  public static boolean auto;
  /** Clear automatically: the downloads moved (every file of the run) taken off the list after each move. */
  public static boolean clearAuto;
  public static final String CLEAR_AUTO = "Clear automatically";
  /**
   * Also other programs' files: the runs of Pulsekit's other programs (MidiDrumGen, DrumMidi_CRT,
   * Midi2Wav, vst_render...) are listed too once they end, with the files they saved, so Move now and
   * Move automatically move their images, videos and music as well.
   */
  public static boolean others;
  public static final String OTHERS = "Also other programs' files (MidiDrumGen, DrumMidi_CRT, Midi2Wav\u2026)";
  public static final String OTHERS_NOTE = "Their runs are listed from now on; files they made before are not.";

  /** Other programs' runs are listed (the box on). */
  public static synchronized boolean othersOn() {
    load();
    return others;
  }

  /**
   * Move automatically put off: the run's zip (--zip) is still being made, and --zip_delete deletes
   * the files it zipped once it is saved; the move follows the zip.
   */
  public static volatile boolean waitingForZip;

  /** Zips being written now (a run's --zip, after the run): Move automatically waits for them. */
  public static final java.util.concurrent.atomic.AtomicInteger zipping = new java.util.concurrent.atomic.AtomicInteger();

  /** A download's file no longer there (deleted after its zip, say): left out of the move, not a failure. */
  public static final String GONE = "\u0000gone";
  /** Each kind's box, folder (a path, or a granted folder's address) and the folder's name as shown. */
  public static final Map<String, Boolean> ticked = new LinkedHashMap<String, Boolean>();
  public static final Map<String, String> folder = new LinkedHashMap<String, String>();
  public static final Map<String, String> label = new LinkedHashMap<String, String>();
  /** Each kind's subfolder under its folder (made when missing), with % codes: %dd%mm%yyyy/pics. */
  public static final Map<String, String> sub = new LinkedHashMap<String, String>();
  private static File loadedFrom;

  /** The subfolder field's hint. */
  public static final String SUB_HINT = "Subfolder (optional), e.g. %ddmmyyyy/pics";
  public static final String SUB_NOTE = "Subfolder codes after %: dd day, mm month, yyyy or yy year, n the next free number (d, m: no leading 0). Made when missing.";

  /**
   * A subfolder path with its % codes filled in for `now`: after a %, dd (day, 04), d (4), mm
   * (month, 11), m, yyyy (2026), yy (26) and n (the next number: the first, from 1, whose folder
   * `taken` says is not there yet) follow each other until another character; %% is a %.
   * "%ddmmyyyy/pics" is "04112026/pics". Slashes are kept; empty parts, "." and ".." are left out.
   */
  public static String expand(String pattern, java.util.Calendar now, java.util.function.Predicate<String> taken) {
    if (pattern == null) return "";
    String once = fill(pattern.trim().replace('\\', '/'), now, -1);
    if (!pattern.contains("%")) return once;
    // No %n in it: as it is (filled with 1 and 2 alike).
    String withN = fill(pattern.trim().replace('\\', '/'), now, 1);
    if (withN.equals(fill(pattern.trim().replace('\\', '/'), now, 2))) return once;
    // The number's folder: the parts up to the first one %n changes (set%n/%yyyy: set1 taken, then set2).
    String[] a = withN.split("/"), b = fill(pattern.trim().replace('\\', '/'), now, 2).split("/");
    int upTo = 0;
    while (upTo < Math.min(a.length, b.length) - 1 && a[upTo].equals(b[upTo])) upTo++;
    for (int n = 1; n < 100000; n++) {
      String p = fill(pattern.trim().replace('\\', '/'), now, n);
      String[] parts = p.split("/");
      StringBuilder head = new StringBuilder();
      for (int i = 0; i <= upTo && i < parts.length; i++) head.append(i == 0 ? "" : "/").append(parts[i]);
      if (taken == null || !taken.test(head.toString())) return p;
    }
    return withN;
  }

  /** The % codes filled in; n as `n` (-1: none asked yet, "1"). */
  static String fill(String pattern, java.util.Calendar now, int n) {
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < pattern.length(); i++) {
      char c = pattern.charAt(i);
      if (c != '%') {
        out.append(c);
        continue;
      }
      if (i + 1 < pattern.length() && pattern.charAt(i + 1) == '%') {
        out.append('%');
        i++;
        continue;
      }
      int j = i + 1;
      while (j < pattern.length()) {
        String rest = pattern.substring(j);
        if (rest.startsWith("yyyy")) {
          out.append(String.format(java.util.Locale.ROOT, "%04d", now.get(java.util.Calendar.YEAR)));
          j += 4;
        } else if (rest.startsWith("yy")) {
          out.append(String.format(java.util.Locale.ROOT, "%02d", now.get(java.util.Calendar.YEAR) % 100));
          j += 2;
        } else if (rest.startsWith("dd")) {
          out.append(String.format(java.util.Locale.ROOT, "%02d", now.get(java.util.Calendar.DAY_OF_MONTH)));
          j += 2;
        } else if (rest.startsWith("d")) {
          out.append(now.get(java.util.Calendar.DAY_OF_MONTH));
          j += 1;
        } else if (rest.startsWith("mm")) {
          out.append(String.format(java.util.Locale.ROOT, "%02d", now.get(java.util.Calendar.MONTH) + 1));
          j += 2;
        } else if (rest.startsWith("m")) {
          out.append(now.get(java.util.Calendar.MONTH) + 1);
          j += 1;
        } else if (rest.startsWith("n")) {
          out.append(n < 0 ? 1 : n);
          j += 1;
        } else {
          break;
        }
      }
      // A lone % (no code after it): kept as it is. A code may end with one too (%ddmmyy%).
      if (j == i + 1) out.append('%');
      else if (closes(pattern, j)) j++;
      i = j - 1;
    }
    StringBuilder clean = new StringBuilder();
    for (String part : out.toString().split("/")) {
      String t = part.trim();
      if (t.length() == 0 || t.equals(".") || t.equals("..")) continue;
      if (clean.length() > 0) clean.append('/');
      clean.append(t.replaceAll("[:*?\"<>|]", "_"));
    }
    return clean.toString();
  }

  /**
   * Params' Destination subfolder (Sogni programs): Pulsekit takes it off the program's arguments and
   * keeps it with the run (SogniDownloads.Run.subfolder); Move puts the run's files in it, under their
   * type's folder (and its subfolder), made when missing.
   */
  public static final String SUB_PARAM = "--pk-subfolder";
  public static final String SUB_PARAM_LABEL = "Destination subfolder: Downloads' Move puts this run's files in it, under their type's folder (made when missing)";
  public static final String SUB_PARAM_HINT = "e.g. %g/%ddmmyyyy; % codes: g group, c or c1 category, c2 a second one, t1 first tag, t2 second; dd mm yyyy n as in Downloads (%g% works too)";

  /**
   * Params' Batch folder (the Sogni programs): where a batch's files go (Run sections, an input folder's runs,
   * SogniChat's Auto render) in place of Download. PyJav takes it off; a single run leaves it unused.
   */
  public static final String BATCH_PARAM = "--pk-batch-dir";
  public static final String BATCH_PARAM_LABEL = "Batch folder: files made one after another (Run sections, an input folder, SogniChat's Auto render) go here instead of Download (made when missing; a single run still goes to Download)";
  public static final String BATCH_PARAM_HINT = "e.g. Batches/%ddmmyyyy-%n (under Download; Browse: another folder); % codes filled in once a batch";

  /** Params' Batch group: a batch's files put in this group by themselves; %g in the output name is it. PyJav takes it off. */
  public static final String BATCH_GROUP = "--pk-batch-group";
  public static final String BATCH_GROUP_LABEL = "Batch group: files made one after another (Run sections, an input folder, SogniChat's Auto render) put in this group by themselves; %g in the output name is it (a single run: not used)";
  public static final String BATCH_GROUP_HINT = "e.g. Batch %ddmmyy (made when missing); empty: none";

  /** A switch's value taken off a run's arguments (PyJav's own rows), "" when none. */
  public static String takeValue(List<String> args, String flag) {
    String got = "";
    for (int i = 0; args != null && i < args.size(); i++) {
      if (!flag.equals(args.get(i))) continue;
      args.remove(i);
      if (i < args.size() && !args.get(i).startsWith("--")) got = args.remove(i).trim();
      i--;
    }
    return got;
  }

  /** The Batch folder taken off a run's arguments (the program never sees it); "" when there is none. */
  public static String takeBatch(List<String> args) {
    String got = "";
    for (int i = 0; args != null && i < args.size(); i++) {
      if (!BATCH_PARAM.equals(args.get(i))) continue;
      args.remove(i);
      if (i < args.size() && !args.get(i).startsWith("--")) got = args.remove(i).trim();
      i--;
    }
    return got;
  }

  /** The Destination subfolder taken off a run's arguments (the program never sees it); "" when there is none. */
  public static String takeSub(List<String> args) {
    String got = "";
    for (int i = 0; args != null && i < args.size(); i++) {
      if (!SUB_PARAM.equals(args.get(i))) continue;
      args.remove(i);
      if (i < args.size()) got = args.remove(i).trim();
      i--;
    }
    return got;
  }

  /** The Destination subfolder put back on a run's arguments (run again, reconnect, resume). */
  public static void giveSub(List<String> args, String pattern) {
    if (args != null && pattern != null && pattern.trim().length() > 0) {
      args.add(SUB_PARAM);
      args.add(pattern.trim());
    }
  }

  /**
   * What a file was given in its ready dialog (or after): its groups, categories and tags, in their
   * lists' order, for the codes %g, %c (%c1), %c2, %t1 and %t2.
   */
  public static final class Choices {
    public final List<String> groups = new ArrayList<String>();
    public final List<String> categories = new ArrayList<String>();
    public final List<String> tags = new ArrayList<String>();
  }

  /** A file's choices by its name and size (FileGroups and MediaTags, loaded by the caller). */
  public static Choices choicesOf(String name, long size) {
    Choices c = new Choices();
    c.groups.addAll(FileGroups.groupsOf(new String[] {MarkFile.mediaKey(name, size)}));
    String key = MediaTags.key(name, size);
    String cat = MediaTags.category(key);
    if (cat != null && cat.trim().length() > 0) c.categories.add(cat.trim());
    c.tags.addAll(MediaTags.tags(key));
    return c;
  }

  /** Whether a pattern (a subfolder, an output name) has a choice code: %g, %c, %c1, %c2, %t1, %t2. */
  public static boolean needsChoices(String pattern) {
    if (pattern == null) return false;
    for (int i = 0; i + 1 < pattern.length(); i++) {
      if (pattern.charAt(i) != '%') continue;
      char c = pattern.charAt(i + 1);
      if (c == '%') {
        i++;
        continue;
      }
      if (c == 'g' || c == 'c' || (c == 't' && i + 2 < pattern.length() && (pattern.charAt(i + 2) == '1' || pattern.charAt(i + 2) == '2'))) return true;
    }
    return false;
  }

  /**
   * The choice codes filled in: %g the file's group (its first), %c and %c1 its category (its
   * last part: "Video / Clips" is "Clips"), %c2 a second one, %t1 its first tag, %t2 the second. One it
   * does not have is left out ("" ). The date codes and %n stay for expand; %% stays as it is. A value's
   * slashes and the signs a file name cannot have become "-".
   */
  public static String fillChoices(String pattern, Choices ch) {
    if (pattern == null || pattern.indexOf('%') < 0) return pattern == null ? "" : pattern;
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < pattern.length(); i++) {
      char c = pattern.charAt(i);
      if (c != '%' || i + 1 >= pattern.length()) {
        out.append(c);
        continue;
      }
      char n = pattern.charAt(i + 1);
      char d = i + 2 < pattern.length() ? pattern.charAt(i + 2) : ' ';
      if (n == '%') {
        out.append("%%");
        i++;
      } else if (n == 'g') {
        out.append(part(ch == null ? null : first(ch.groups, 0)));
        i++;
        if (closes(pattern, i + 1)) i++;
      } else if (n == 'c' && (d == '1' || d == '2')) {
        out.append(part(ch == null ? null : last(first(ch.categories, d - '1'))));
        i += 2;
        if (closes(pattern, i + 1)) i++;
      } else if (n == 'c') {
        out.append(part(ch == null ? null : last(first(ch.categories, 0))));
        i++;
        if (closes(pattern, i + 1)) i++;
      } else if (n == 't' && (d == '1' || d == '2')) {
        out.append(part(ch == null ? null : first(ch.tags, d - '1')));
        i += 2;
        if (closes(pattern, i + 1)) i++;
      } else {
        out.append(c);
      }
    }
    return out.toString();
  }

  /**
   * Whether the % at j closes the code before it (%g%, %ddmmyy%): a % that starts no code of its own
   * (none of y, d, m, n, g, c, t or % after it). It is then left out of the name.
   */
  static boolean closes(String pattern, int j) {
    return j < pattern.length() && pattern.charAt(j) == '%' && (j + 1 >= pattern.length() || "ydmngct%".indexOf(pattern.charAt(j + 1)) < 0);
  }

  private static String first(List<String> l, int i) {
    return l == null || i >= l.size() ? null : l.get(i);
  }

  private static String last(String category) {
    if (category == null) return null;
    String[] p = category.split("\\s*/\\s*");
    return p[p.length - 1];
  }

  private static String part(String v) {
    return v == null ? "" : v.trim().replaceAll("[\\\\/:*?\"<>|]", "-");
  }

  /**
   * The subfolder a file of a run goes to under its type's folder: the type's own subfolder, then the
   * run's Destination subfolder with the file's choices filled in; the date codes and %n filled in last
   * (`taken`: whether a folder under the type's folder is there). "" for the folder itself.
   */
  public static String subFor(String kind, String runPattern, Choices ch, java.util.function.Predicate<String> taken) {
    String own = subOf(kind), run = fillChoices(runPattern == null ? "" : runPattern.trim(), ch);
    String both = own.length() == 0 ? run : run.length() == 0 ? own : own + "/" + run;
    return expand(both, java.util.Calendar.getInstance(), taken);
  }

  /**
   * An output name made with choice codes (Img-%g.png), once the file's choices are made: its name with
   * them filled in (Img-Trip.png); the same name when it has none. Separators a missing one leaves twice
   * or at the ends ("Img-.png") are taken off.
   */
  public static String nameFor(String name, Choices ch) {
    if (!needsChoices(name)) return name;
    String filled = fillChoices(name, ch).replace("%%", "%");
    String stem = filled.replaceAll("\\.[A-Za-z0-9]{1,5}$", ""), ext = filled.substring(stem.length());
    stem = stem.replaceAll("([-_ .])[-_ .]+", "$1").replaceAll("^[-_ .]+|[-_ .]+$", "");
    return (stem.length() == 0 ? "file" : stem) + ext;
  }

  /** A file renamed (its choice codes filled in): its tags, category and groups go with its new name. */
  public static void carryChoices(String oldName, String newName, long size) {
    MediaTags.renamed(MediaTags.key(oldName, size), MediaTags.key(newName, size));
    String from = MarkFile.mediaKey(oldName, size), to = MarkFile.mediaKey(newName, size);
    for (String g : FileGroups.groupsOf(from)) {
      FileGroups.set(g, to, true);
      FileGroups.set(g, from, false);
    }
  }

  /** The kind's subfolder pattern, or "". */
  public static synchronized String subOf(String kind) {
    String v = sub.get(kind);
    return v == null ? "" : v;
  }

  public static synchronized void setSub(String kind, String pattern) {
    sub.put(kind, pattern == null ? "" : pattern.trim());
    save();
  }

  /** The subfolder a move into the kind's folder goes to now ("" for the folder itself). */
  public static String subNow(String kind, java.util.function.Predicate<String> taken) {
    return expand(subOf(kind), java.util.Calendar.getInstance(), taken);
  }

  /** The settings kept beside the Downloads list (read again only for another folder). */
  public static synchronized void load() {
    File dir = SogniDownloads.dir();
    if (dir != null && dir.equals(loadedFrom)) return;
    loadedFrom = dir;
    on = false;
    auto = false;
    clearAuto = false;
    others = false;
    ticked.clear();
    folder.clear();
    label.clear();
    sub.clear();
    if (dir == null) return;
    File f = new File(dir, FILE);
    if (!f.isFile()) return;
    try {
      for (String line : new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).split("\n")) {
        String[] p = line.split("\t", -1);
        if (p[0].equals("on")) on = p.length > 1 && "1".equals(p[1]);
        else if (p[0].equals("auto")) auto = p.length > 1 && "1".equals(p[1]);
        else if (p[0].equals("clear")) clearAuto = p.length > 1 && "1".equals(p[1]);
        else if (p[0].equals("others")) others = p.length > 1 && "1".equals(p[1]);
        else if (p.length >= 4) {
          ticked.put(p[0], "1".equals(p[1]));
          folder.put(p[0], p[2]);
          label.put(p[0], p[3]);
          if (p.length >= 5) sub.put(p[0], p[4]);
        }
      }
    } catch (Exception ignored) {
      // the defaults
    }
  }

  public static synchronized void save() {
    File dir = SogniDownloads.dir();
    if (dir == null) return;
    StringBuilder sb = new StringBuilder();
    sb.append("on\t").append(on ? "1" : "0").append('\n').append("auto\t").append(auto ? "1" : "0").append('\n');
    sb.append("clear\t").append(clearAuto ? "1" : "0").append('\n');
    sb.append("others\t").append(others ? "1" : "0").append('\n');
    for (String k : KINDS) {
      sb.append(k).append('\t').append(isTicked(k) ? "1" : "0").append('\t').append(clean(folder.get(k))).append('\t').append(clean(label.get(k))).append('\t').append(clean(sub.get(k))).append('\n');
    }
    try {
      SafeWrite.write(new File(dir, FILE), sb.toString().getBytes(StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // kept while Pulsekit runs
    }
  }

  public static synchronized boolean isTicked(String kind) {
    Boolean b = ticked.get(kind);
    return b != null && b.booleanValue();
  }

  /** The kind's folder, or "" when none is picked. */
  public static synchronized String folderOf(String kind) {
    String f = folder.get(kind);
    return f == null ? "" : f;
  }

  /** The Media browser's File menu item: the folder's files of the kinds ticked moved to their folders. */
  public static final String DEFAULTS = "Move defined media types";

  /** Settings' section (the same folders as Downloads > Finished). */
  public static final String SETTINGS_TITLE = "Default move folders";
  public static final String SETTINGS_NOTE = "Each type ticked, with a folder: Downloads' Move now and Move automatically, and the Media browser's "
      + "File > Move defined media types, move its files there.";

  /** The question when no type has a folder yet (the Media browser's Move defined media types). */
  public static final String FOLDERS_ASK = "Tick the types to move and pick a folder for each, then Move.";

  /** The folder a file of this name goes to (its kind ticked, a folder picked), or "". */
  public static synchronized String defaultFor(String name) {
    String k = kindOf(name);
    return isTicked(k) ? folderOf(k) : "";
  }

  /**
   * "picture", "video" or "audio" as the Media browser counts them (MIDI is music, so are WAVE and
   * HEIC / 3GP pictures and videos), else as the Downloads list does.
   */
  public static String kindOf(String name) {
    int k = MediaDir.kind(name);
    if (k == MediaDir.PICTURE) return "picture";
    if (k == MediaDir.VIDEO) return "video";
    if (k == MediaDir.SOUND) return "audio";
    return SogniDownloads.kindOf(name);
  }

  /** Whether any kind is ticked with its folder (else Move defined media types asks for them). */
  public static synchronized boolean anyDefault() {
    for (String k : KINDS) if (isTicked(k) && folderOf(k).length() > 0) return true;
    return false;
  }

  /** What Move defined media types says when done. */
  public static String defaultsSaid(int moved, int failed, String firstProblem) {
    if (moved == 0 && failed == 0) return "Nothing to move: no file here is of a type ticked with a folder (or each is in its folder already)";
    return said(moved, failed, firstProblem);
  }

  /** The kind's folder as shown: its name, or "No folder". */
  public static synchronized String labelOf(String kind) {
    String l = label.get(kind);
    return l == null || l.length() == 0 ? "No folder" : l;
  }

  public static synchronized void setFolder(String kind, String where, String shown) {
    folder.put(kind, where == null ? "" : where);
    label.put(kind, shown == null ? "" : shown);
    save();
  }

  /**
   * The finished downloads to move now: of a ticked kind with a folder, still in Download. {run, item}
   * pairs, the oldest run first (the folder gets them in the order they were made).
   */
  /** A folder pattern's %ar and %r (%ar%, %r%): the run's aspect ratio ("16x9") and size ("1920x1080"), from --aspect, --width, --height. */
  public static String sizeCodes(String pattern, List<String> argv) {
    if (pattern == null || pattern.indexOf('%') < 0 || argv == null) return pattern;
    String aspect = ChatFolder.arg(argv, "--aspect"), w = ChatFolder.arg(argv, "--width"), h = ChatFolder.arg(argv, "--height");
    int width = 0, height = 0;
    try {
      if (w != null && h != null) {
        width = (int) Double.parseDouble(w.trim());
        height = (int) Double.parseDouble(h.trim());
      }
    } catch (NumberFormatException ignored) {
      width = height = 0;
    }
    if (width <= 0 && aspect != null && SogniApi.sizeFor(aspect) != null) {
      int[] wh = SogniApi.sizeFor(aspect);
      width = wh[0];
      height = wh[1];
    }
    String ar = aspect != null && aspect.trim().length() > 0 ? aspect.trim().replace(':', 'x') : width > 0 ? width + "x" + height : "";
    String res = width > 0 ? width + "x" + height : "";
    return pattern.replace("%ar%", ar).replace("%ar", ar).replace("%r%", res).replaceAll("%r(?![a-z])", java.util.regex.Matcher.quoteReplacement(res));
  }

  /** Runs whose files went into a Batch folder: Move (now, automatically) leaves them where they are. */
  private static final java.util.Set<Long> KEPT = new java.util.HashSet<Long>();

  /** A batch run that saved into its Batch folder: its files are not moved. */
  public static synchronized void keep(long runId) {
    KEPT.add(Long.valueOf(runId));
  }

  /** When a run's files were made: its end, else its start. */
  static long madeAt(SogniDownloads.Run r) {
    return r.ended > 0 ? r.ended : r.started;
  }

  public static synchronized List<Object[]> due() {
    List<Object[]> out = new ArrayList<Object[]>();
    List<SogniDownloads.Run> runs = new ArrayList<SogniDownloads.Run>(SogniDownloads.tab(SogniDownloads.FINISHED));
    java.util.Collections.sort(runs, (a, b) -> Long.compare(a.started, b.started));
    for (SogniDownloads.Run r : runs) {
      if (KEPT.contains(Long.valueOf(r.id))) continue;
      for (SogniDownloads.Item item : r.items) {
        String k = item.kind();
        if (item.away || !isTicked(k) || folderOf(k).length() == 0 || item.where == null || item.where.length() == 0) continue;
        out.add(new Object[] {r, item, Long.valueOf(createdAt(r, item))});
      }
    }
    // In the order the files were made (each file's own time when it can be read, else its run's), the runs' order kept on a tie.
    java.util.Collections.sort(out, (a, b) -> Long.compare((Long) a[2], (Long) b[2]));
    return out;
  }

  /** The platform's: when a file was made (its address or path; 0 when unknown). The phone reads Download's own dates. */
  public static volatile java.util.function.Function<String, Long> fileTime;

  /** When a download's file was made: its own time, else its run's end, else its start. */
  static long createdAt(SogniDownloads.Run r, SogniDownloads.Item item) {
    long t = 0;
    try {
      java.util.function.Function<String, Long> f = fileTime;
      Long got = f == null ? null : f.apply(item.where);
      if (got != null) t = got.longValue();
      if (t <= 0 && item.where != null && !item.where.startsWith("content:")) t = new java.io.File(item.where).lastModified();
    } catch (Throwable ignored) {
      t = 0;
    }
    return t > 0 ? t : madeAt(r);
  }

  /** Whether runs that finish move their files now (the box ticked, Move automatically ticked). */
  public static synchronized boolean automatic() {
    load();
    return on && auto;
  }

  /** What Move now said: "Moved 3 files (2 images, 1 video)", or why nothing moved. */
  public static String said(int moved, int failed, String firstProblem) {
    if (moved == 0 && failed == 0) return "Nothing to move: no finished downloads of the ticked kinds are left in Download (each kind needs a folder)";
    return "Moved " + moved + (moved == 1 ? " file" : " files") + (failed > 0 ? "; " + failed + " could not be moved" + (firstProblem != null ? " (" + firstProblem + ")" : "") : "");
  }

  /** After a move: with Clear automatically, the runs moved whole taken off the list; how many. */
  public static int afterMove(int moved) {
    return moved > 0 && clearAuto ? SogniDownloads.clearMoved() : 0;
  }

  /** Move now done (by hand): the moved downloads off the list? (Move automatically does not ask.) */
  public static final String CLEAR_TITLE = "Clear the list";
  public static String clearAsk(int runs) {
    return "Moving is done. Take the " + runs + (runs == 1 ? " download" : " downloads") + " moved off the list? The files stay in their folders.";
  }

  /** Clear all's question, with the files not moved yet said. */
  public static String clearAllAsk(int notMoved) {
    return "Take every finished download off this list? The files stay where they are."
        + (notMoved > 0 ? "\n\n" + notMoved + (notMoved == 1 ? " file has" : " files have") + " not been moved out of Download yet. Are you sure?" : "");
  }

  /** A download's Clear when it was not moved: asked first. */
  public static String clearOneAsk(String name) {
    return name + " has not been moved out of Download. Take it off the list anyway? The file stays.";
  }

  /** "12.3 MB" (Move now's progress). */
  public static String mb(long bytes) {
    return String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1048576.0);
  }

  private static String clean(String s) {
    return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ');
  }
}
