package pulsekit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The batch log's tools both apps share: an avatar text's entities (Entity selector), Go to's file by number, the texts
 * before and after one (◀ ▶), 🔍's counts, Randomize's texts, and Zip's zip of batches.
 */
public final class LogTools {
  private LogTools() {}

  public static final String ENTITY_SELECTOR = "Entity selector", RENDER = "Render", GO_TO = "Go to", FIND_NEXT = "Next";
  public static final String ZIP = "Zip", ZIP_ALL = "Zip all", TEXTS_ONLY = "Texts only", ALL_FILES = "All files";
  public static final String ZIP_ASK = "Texts only: the batch logs and their text files (small, easy to send). All files: the pictures and videos too (can be hundreds of megabytes).";

  /** A text's entities: {first line, line after its last, 1 for a heading (its whole section) else 0}, and their names. */
  public static List<int[]> entities(String[] lines, List<String> names) {
    java.util.regex.Pattern heading = java.util.regex.Pattern.compile("^\\s*\\*\\*([^*]+?):?\\*\\*:?\\s*$");
    java.util.regex.Pattern field = java.util.regex.Pattern.compile("^\\s*[*\\-+]\\s+\\*\\*([^*]+?):?\\*\\*:?.*$");
    List<int[]> out = new ArrayList<int[]>();
    for (int i = 0; i < lines.length; i++) {
      java.util.regex.Matcher h = heading.matcher(lines[i]), f = field.matcher(lines[i]);
      if (h.matches()) {
        out.add(new int[] {i, lines.length, 1});
        names.add(h.group(1).trim());
      } else if (f.matches()) {
        out.add(new int[] {i, lines.length, 0});
        names.add(f.group(1).trim());
      }
    }
    // Each ends where the next one starts (a heading: at the next heading).
    for (int k = 0; k < out.size(); k++) {
      int[] e = out.get(k);
      for (int j = k + 1; j < out.size(); j++) {
        if (e[2] == 1 && out.get(j)[2] != 1) continue;
        e[1] = out.get(j)[0];
        break;
      }
    }
    return out;
  }

  /** `text` without the entities whose numbers are in `off`. */
  public static String withoutEntities(String text, java.util.Set<Integer> off) {
    String[] lines = text.split("\n", -1);
    List<int[]> es = entities(lines, new ArrayList<String>());
    boolean[] cut = new boolean[lines.length];
    for (int k : off) if (k < es.size()) for (int i = es.get(k)[0]; i < es.get(k)[1]; i++) cut[i] = true;
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < lines.length; i++) if (!cut[i]) sb.append(lines[i]).append('\n');
    return TextReady.emptyHeadingsOut(sb.toString()).replaceAll("\n{3,}", "\n\n").trim();
  }

  /** The answer a text belongs to ("X_Avatar12.txt", "X_Action3.txt" and "X.txt": "X"). */
  public static String stemOf(String name) {
    return name == null ? "" : name.replaceAll("(?i)_(?:Avatar|Background|Action)\\d*\\.txt$", "").replaceAll("(?i)\\.txt$", "");
  }

  /** Which part a text is: "Avatar", "Background", "Action", or null (an answer). */
  public static String partOf(String name) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)_(Avatar|Background|Action)\\d*\\.txt$").matcher(name == null ? "" : name);
    if (!m.find()) return null;
    String p = m.group(1).toLowerCase(java.util.Locale.ROOT);
    return Character.toUpperCase(p.charAt(0)) + p.substring(1);
  }

  /** Among `files`, the `part` text ("Action") of the answer `name` belongs to, the latest (highest number); null when none. */
  public static String sibling(String name, String part, java.util.Collection<String> files) {
    String stem = stemOf(name);
    if (stem.isEmpty() || files == null) return null;
    java.util.regex.Pattern p = java.util.regex.Pattern.compile("(?i)" + java.util.regex.Pattern.quote(stem) + "_" + part + "(\\d*)\\.txt");
    String best = null;
    long most = -1;
    for (String n : files) {
      java.util.regex.Matcher m = p.matcher(n);
      if (!m.matches() || n.equalsIgnoreCase(name)) continue;
      long k = m.group(1).isEmpty() ? 0 : Long.parseLong(m.group(1));
      if (k > most) {
        most = k;
        best = n;
      }
    }
    return best;
  }

  /** The `part` text of `name`'s answer and where it is ({name, where}): in `files` (the batch open), else in the batch logs (the newest first); null when none. */
  public static String[] siblingAnywhere(String name, String part, Map<String, String> files) {
    String got = sibling(name, part, files == null ? null : files.keySet());
    if (got != null) return new String[] {got, files.get(got)};
    for (Logs.Entry e : Logs.entries(BatchLog.TYPE)) {
      Map<String, String> fs = BatchLog.files(Logs.text(e));
      got = sibling(name, part, fs.keySet());
      if (got != null) return new String[] {got, fs.get(got)};
    }
    return null;
  }

  /**
   * A picture's or text's own mate among `names` by its name: "X_Background_img302.png" and "X_Background302.txt" (an avatar's
   * the same); null when it is not a part's, or its mate is not there.
   */
  public static String partMate(String name, java.util.Collection<String> names) {
    if (name == null || names == null) return null;
    java.util.regex.Matcher pic = java.util.regex.Pattern.compile("(?i)^(.*)_(Avatar|Background)_img(\\d+)\\.[A-Za-z0-9]+$").matcher(name);
    java.util.regex.Matcher txt = java.util.regex.Pattern.compile("(?i)^(.*)_(Avatar|Background)(\\d+)\\.txt$").matcher(name);
    String want = pic.matches() ? pic.group(1) + "_" + pic.group(2) + pic.group(3) + ".txt" : txt.matches() ? txt.group(1) + "_" + txt.group(2) + "_img" + txt.group(3) + "." : null;
    if (want == null) return null;
    for (String n : names) if (pic.matches() ? n.equalsIgnoreCase(want) : n.toLowerCase(java.util.Locale.ROOT).startsWith(want.toLowerCase(java.util.Locale.ROOT))) return n;
    return null;
  }

  /** Whether a picture was made from an avatar or background text ("X_Avatar_img12.png"). */
  public static boolean partPicture(String name) {
    return name != null && name.matches("(?i).*_(?:Avatar|Background)_img\\d+\\.[A-Za-z0-9]+$");
  }

  /** Each file's mates: the files named on the same line of the log (its source, its answer, its pictures), in the line's order. */
  public static Map<String, List<String>> matesOf(String shown, Map<String, String> files) {
    Map<String, List<String>> out = new java.util.HashMap<String, List<String>>();
    for (String line : shown.split("\n")) {
      List<String> on = new ArrayList<String>();
      for (String n : files.keySet()) if (BatchLog.nameAt(line, n, 0) >= 0) on.add(n);
      final String l = line;
      java.util.Collections.sort(on, (x, y) -> Integer.compare(BatchLog.nameAt(l, x, 0), BatchLog.nameAt(l, y, 0)));
      for (String n : on) {
        List<String> m = out.get(n);
        if (m == null) out.put(n, m = new ArrayList<String>());
        for (String o : on) if (!o.equals(n) && !m.contains(o)) m.add(o);
      }
    }
    return out;
  }

  /** The log's input pictures and videos (a run line's sources: before its first arrow, or alone on the line); the rest are outputs. */
  public static java.util.Set<String> inputsOf(String shown, Map<String, String> files) {
    java.util.Set<String> out = new java.util.HashSet<String>();
    for (String line : shown.split("\n")) {
      int arrow = line.indexOf(BatchLog.ARROW);
      int note = line.indexOf("  \u2192 ");
      for (String n : files.keySet()) {
        int at = BatchLog.nameAt(line, n, 0);
        if (at < 0) continue;
        if (arrow >= 0 ? at < arrow : note < 0 || at < note) out.add(n);
      }
    }
    return out;
  }

  /**
   * `name`'s mate of this kind (`text`: a text, else a picture or video): an avatar's or background's picture and its text by
   * their names; an answer's picture its own (not a part's); a text's picture an output, not the input it was asked about.
   */
  public static String mate(String name, boolean text, Map<String, List<String>> mates, java.util.Set<String> inputs) {
    List<String> m = mates == null ? null : mates.get(name);
    if (m == null) return null;
    String own = partMate(name, m);
    if (own != null) return own;
    boolean answer = !text && partOf(name) == null && name.toLowerCase(java.util.Locale.ROOT).endsWith(".txt");
    String any = null;
    for (String o : m) {
      int k = MediaDir.kind(o);
      boolean media = k == MediaDir.PICTURE || k == MediaDir.VIDEO;
      if (answer && partPicture(o)) continue;
      if (text && partPicture(name) && partOf(o) != null) continue;
      if (text ? !media && o.toLowerCase(java.util.Locale.ROOT).endsWith(".txt") : media) {
        if (text || inputs == null || !inputs.contains(o)) return o;
        if (any == null) any = o;
      }
    }
    return any;
  }

  /** The log's pictures and videos of `name`'s side (inputs or outputs) before and after it ({previous, next}; null at the ends). */
  public static String[] mediaAround(Map<String, String> files, java.util.Set<String> inputs, String name) {
    boolean input = inputs != null && inputs.contains(name);
    List<String> side = new ArrayList<String>();
    for (String n : files.keySet()) {
      int k = MediaDir.kind(n);
      if ((k == MediaDir.PICTURE || k == MediaDir.VIDEO) && (inputs != null && inputs.contains(n)) == input) side.add(n);
    }
    int at = side.indexOf(name);
    if (at < 0) return new String[] {null, null};
    return new String[] {at > 0 ? side.get(at - 1) : null, at + 1 < side.size() ? side.get(at + 1) : null};
  }

  /** A text's kind, shown in its Text preview: Answer file, Avatar, Background or Action. */
  public static String typeLabel(String name) {
    String p = partOf(name);
    if (p == null && name != null && name.matches("(?i)Random_Avatar\\d*\\.txt$")) p = "Avatar";
    return p == null ? "Answer file" : p;
  }

  /** Where a logged file is, as a person reads it (its folders, then its name): ".bck/kv/ai/del/Testi_5.png". */
  public static String shownPath(String name, String where) {
    return withoutStorage(shownPath0(name, where));
  }

  /** A path without the phone's storage part, wherever it starts ("file:///storage/emulated/0/Download/a": "Download/a"). */
  static String withoutStorage(String p) {
    return p == null ? null : p.replaceFirst("^.*?/storage/emulated/\\d+/", "").replaceFirst("^.*?/sdcard/", "");
  }

  static String shownPath0(String name, String where) {
    if (where == null || where.trim().isEmpty()) return name;
    if (where.startsWith("file:")) {
      try {
        where = java.net.URLDecoder.decode(where.replaceFirst("^file:/*", "/").replace("+", "%2B"), "UTF-8");
      } catch (Exception ex) {
        where = where.replaceFirst("^file:/*", "/");
      }
    }
    // A path: as it is, without the phone's storage part ("/storage/emulated/0/Download/x/a.txt": "Download/x/a.txt").
    if (!where.startsWith("content:") && !where.startsWith("file:")) {
      String p = where.replace('\\', '/').replaceFirst("^/storage/emulated/\\d+/", "").replaceFirst("^/sdcard/", "");
      return name != null && !p.endsWith(name) ? p.replaceAll("/+$", "") + "/" + name : p;
    }
    String l = MediaDir.label(where);
    if (name != null && l.endsWith(name)) return l;
    // (Android's own Download list gives a number, not a path.)
    if (where.startsWith("content://media") || l.matches("\\d+")) return "Download/" + name;
    return l + "/" + name;
  }

  /**
   * The picture made from a text, found by name in `files` (the batch open), else in the batch logs (the newest first): an
   * avatar's or background's picture ("X_Background302.txt": "X_Background_img302.png"); an action text's, its answer's
   * background picture. {name, where}, or null.
   */
  public static String[] pictureAnywhere(String name, Map<String, String> files) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)^(.*)_(Avatar|Background|Action)(\\d*)\\.txt$").matcher(name == null ? "" : name);
    if (!m.matches()) return null;
    String prefix = m.group(2).equalsIgnoreCase("Action") ? m.group(1) + "_Background_img" : m.group(1) + "_" + m.group(2) + "_img" + m.group(3) + ".";
    boolean any = m.group(2).equalsIgnoreCase("Action");
    String[] got = pictureIn(files, prefix, any);
    if (got != null) return got;
    for (Logs.Entry e : Logs.entries(BatchLog.TYPE)) {
      got = pictureIn(BatchLog.files(Logs.text(e)), prefix, any);
      if (got != null) return got;
    }
    return null;
  }

  static String[] pictureIn(Map<String, String> files, String prefix, boolean any) {
    if (files == null) return null;
    String best = null;
    for (String n : files.keySet()) {
      if (MediaDir.kind(n) != MediaDir.PICTURE || !n.toLowerCase(java.util.Locale.ROOT).startsWith(prefix.toLowerCase(java.util.Locale.ROOT))) continue;
      if (any && n.substring(prefix.length()).matches("\\d+\\..*") || !any) {
        if (best == null || n.compareTo(best) > 0) best = n;
      }
    }
    return best == null ? null : new String[] {best, files.get(best)};
  }

  /** Whether a file is an avatar text (Entity selector and Render offered). */
  public static boolean avatarText(String name) {
    return name != null && name.matches("(?i).*_Avatar\\d*\\.txt$");
  }

  /** Where the last number in a name's stem is ({start, end}), or null. */
  public static int[] numberIn(String name) {
    if (name == null) return null;
    int dot = name.lastIndexOf('.');
    String stem = dot > 0 ? name.substring(0, dot) : name;
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d+").matcher(stem);
    int[] last = null;
    while (m.find()) last = new int[] {m.start(), m.end()};
    return last;
  }

  /** The prefix of an Output name ("Testi_%n%": "Testi_"): what a number typed in Go to is put after. */
  public static String prefixOf(String out) {
    if (out == null) return "";
    out = out.trim();
    int pc = out.indexOf('%');
    String pre = pc >= 0 ? out.substring(0, pc) : out.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
    return pre.contains("/") ? pre.substring(pre.lastIndexOf('/') + 1) : pre;
  }

  /**
   * The log's file `typed` names (`text`: a text, else a picture or video): "76" is prefix + 76 ("Testi_76.png"), else
   * a name of its own ("Testi_76"); a name whose last number is 76 when no name fits better. Null when there is none.
   */
  public static String goFind(java.util.Collection<String> names, String typed, String prefix, boolean text) {
    String want = typed == null ? "" : typed.trim();
    if (want.isEmpty()) return null;
    boolean number = want.matches("\\d+");
    String exact = number ? prefix + want : want.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
    String startsPrefix = null, anyNumber = null;
    boolean startsPart = false;
    for (String n : names) {
      int k = MediaDir.kind(n);
      boolean isText = n.toLowerCase(java.util.Locale.ROOT).endsWith(".txt");
      if (text ? !isText : k != MediaDir.PICTURE && k != MediaDir.VIDEO) continue;
      int dot = n.lastIndexOf('.');
      String stem = dot > 0 ? n.substring(0, dot) : n;
      if (stem.equalsIgnoreCase(exact)) return n;
      if (!number) continue;
      int[] num = numberIn(n);
      if (num == null || !stem.substring(num[0], num[1]).replaceFirst("^0+(?=\\d)", "").equals(want.replaceFirst("^0+(?=\\d)", ""))) continue;
      // (Not an avatar's or a background's file when a plain one is there.)
      boolean part = n.matches("(?i).*_(Avatar|Background|Action)\\d*\\.txt$") || n.matches("(?i).*_Avatar_img\\d+\\..*");
      if (!prefix.isEmpty() && stem.startsWith(prefix)) {
        if (startsPrefix == null || !part && startsPart) {
          startsPrefix = n;
          startsPart = part;
        }
      } else if (anyNumber == null && !part) anyNumber = n;
    }
    return startsPrefix != null ? startsPrefix : anyNumber;
  }

  /** The log's texts before and after `name` ({previous, next}; null at the ends), or null when it has no other text. */
  public static String[] textsAround(Map<String, String> files, String name) {
    if (files == null || name == null) return null;
    List<String> texts = new ArrayList<String>();
    for (String n : files.keySet()) if (n.toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) texts.add(n);
    int at = texts.indexOf(name);
    if (at < 0 || texts.size() < 2) return null;
    return new String[] {at > 0 ? texts.get(at - 1) : null, at + 1 < texts.size() ? texts.get(at + 1) : null};
  }

  /** How many times `want` is in `text` (case aside). */
  public static int count(String text, String want) {
    String low = text.toLowerCase(java.util.Locale.ROOT), w = want.toLowerCase(java.util.Locale.ROOT);
    int n = 0;
    for (int i = low.indexOf(w); i >= 0; i = low.indexOf(w, i + 1)) n++;
    return n;
  }

  /** Which find (from 0) starts at `at`. */
  public static int index(String text, String want, int at) {
    String low = text.toLowerCase(java.util.Locale.ROOT), w = want.toLowerCase(java.util.Locale.ROOT);
    int n = 0;
    for (int i = low.indexOf(w); i >= 0 && i < at; i = low.indexOf(w, i + 1)) n++;
    return n;
  }

  /** The find of `want` after `after` (from the start again past the last), or -1. */
  public static int next(String text, String want, int after) {
    if (want == null || want.isEmpty()) return -1;
    String low = text.toLowerCase(java.util.Locale.ROOT), w = want.toLowerCase(java.util.Locale.ROOT);
    int n = low.indexOf(w, after + 1);
    return n >= 0 ? n : low.indexOf(w);
  }

  /** Randomize's texts, shuffled: the batch's avatar files ({..., "avatar"} last), else its answers. */
  public static List<String> randomPool(Map<String, String> files, boolean[] fromAvatars) {
    List<String> avatars = new ArrayList<String>(), answers = new ArrayList<String>();
    for (String n : files.keySet()) {
      if (!n.toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) continue;
      if (n.matches("(?i).*_Avatar\\d*\\.txt$")) avatars.add(n);
      else if (!n.matches("(?i).*_(Background|Action)\\d*\\.txt$")) answers.add(n);
    }
    fromAvatars[0] = !avatars.isEmpty();
    List<String> pool = fromAvatars[0] ? avatars : answers;
    java.util.Collections.shuffle(pool);
    return pool;
  }

  /** Randomize's properties of the texts read (`read`: a name's text, null when it cannot be read), up to DRAWN texts. */
  public static List<Map<String, String>> randomTexts(List<String> pool, boolean fromAvatars, java.util.function.Function<String, String> read) {
    List<Map<String, String>> texts = new ArrayList<Map<String, String>>();
    for (String n : pool) {
      if (texts.size() >= RandomTraits.DRAWN) break;
      String t = read.apply(n);
      if (t == null) continue;
      Map<String, String> props = RandomTraits.properties(fromAvatars ? t : AnswerParts.part(t, true));
      if (!props.isEmpty()) texts.add(props);
    }
    return texts;
  }

  /** A batch's zip's name: "Batch 86 - SogniPadd Auto render of the backgrounds.zip". */
  public static String zipName(Logs.Entry e) {
    return safe(e.title).replaceAll("\\s*\\(\\d+ (?:runs?|files?)\\)\\s*$", "") + ".zip";
  }

  public static String safe(String s) {
    String t = (s == null ? "batch" : s).replace(": ", " - ").replaceAll("[\\\\/:*?\"<>|]", "_").replaceAll("\\s+", " ").trim();
    return t.length() > 80 ? t.substring(0, 80).trim() : t;
  }

  /**
   * The zip of `entries` into `out` (closed after): each batch's log and the files it names (`texts`: the text files only), a
   * folder a batch when there are several; `read` a file's bytes (null: not found, listed in missing.txt). What it says.
   */
  public static String writeZip(List<Logs.Entry> entries, java.io.OutputStream out, boolean texts, java.util.function.BiFunction<String, String, byte[]> read,
      java.util.function.Consumer<String> progress) throws java.io.IOException {
    int files = 0, missed = 0;
    java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(out);
    try {
      java.util.Set<String> used = new java.util.HashSet<String>();
      for (int i = 0; i < entries.size(); i++) {
        Logs.Entry e = entries.get(i);
        String text = Logs.text(e);
        String dir = entries.size() == 1 ? "" : safe(e.title) + "/";
        put(zip, used, dir + "batch-log.txt", BatchLog.shown(text).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder missing = new StringBuilder();
        for (Map.Entry<String, String> f : BatchLog.files(text).entrySet()) {
          if (texts && !f.getKey().toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) continue;
          if (progress != null) progress.accept("Zipping batch " + (i + 1) + " of " + entries.size() + ": " + files + " files…");
          byte[] data = read.apply(f.getKey(), f.getValue());
          if (data == null) {
            missing.append(f.getKey()).append('\n');
            missed++;
            continue;
          }
          put(zip, used, dir + f.getKey(), data);
          files++;
        }
        if (missing.length() > 0) put(zip, used, dir + "missing.txt", ("Not found when zipped:\n" + missing).getBytes(java.nio.charset.StandardCharsets.UTF_8));
      }
    } finally {
      zip.close();
    }
    return "Zipped " + entries.size() + " batch" + (entries.size() == 1 ? "" : "es") + ": " + files + " file" + (files == 1 ? "" : "s") + (missed > 0 ? ", " + missed + " not found (listed in missing.txt)" : "");
  }

  static void put(java.util.zip.ZipOutputStream zip, java.util.Set<String> used, String name, byte[] data) throws java.io.IOException {
    String n = name;
    for (int k = 2; !used.add(n); k++) n = name.replaceAll("(\\.[^./]+)?$", " (" + k + ")$1");
    zip.putNextEntry(new java.util.zip.ZipEntry(n));
    zip.write(data);
    zip.closeEntry();
  }
}
