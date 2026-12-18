package pulsekit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Word lists (File > Word lists): named lists of words, one per line, kept in the app's own folder. SogniChat's Group by
 * word list puts each avatar text into the Send to program's group named after a word of the list it has ("blond").
 */
public final class WordLists {
  private WordLists() {
  }

  public static final String TITLE = "Word lists";
  /** SogniChat's Group by word list (the Batch tab, after Send to group): the list's name. */
  public static final String TOKEN = "--group_wordlist";
  public static final String LABEL = "Group by word list: an avatar text with a word of this list (File > Word lists) also goes into the Send to program's group named after that word (blond, brunette, redhead...)";
  /** The list SogniChat's run uses (set from its Params); null: none. */
  public static volatile String inUse;
  /** Group by word list's "All word lists": every list's groups (each text looked through all of them). */
  public static final String ALL = "*", ALL_LABEL = "All word lists (every group; slower)";

  /** What the log calls the list in use. */
  public static String shown(String list) {
    return ALL.equals(list) ? "all word lists" : list;
  }
  /** Where the lists are (set by the app). */
  public static volatile File dir;

  /** The lists' names, in order. */
  public static List<String> names() {
    List<String> out = new ArrayList<String>();
    File[] fs = dir == null ? null : dir.listFiles();
    if (fs == null) return out;
    for (File f : fs) if (f.getName().endsWith(".txt")) out.add(f.getName().substring(0, f.getName().length() - 4));
    java.util.Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
    return out;
  }

  /** A safe file name for the list's name. */
  public static String fileName(String name) {
    return name.trim().replaceAll("[\\\\/:*?\"<>|]", "_") + ".txt";
  }

  /** The list's words (blank lines and repeats left out); empty when there is no such list. */
  /** How many words the list has (its Main category's line not counted). */
  public static int count(String name) {
    int n = 0;
    for (String w : words(name)) if (!w.startsWith(PART_MARK)) n++;
    return n;
  }

  public static List<String> words(String name) {
    List<String> out = new ArrayList<String>();
    if (name == null || name.trim().isEmpty() || dir == null) return out;
    File f = new File(dir, fileName(name));
    if (!f.isFile()) return out;
    try {
      for (String w : new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).split("\n")) {
        String t = w.trim();
        if (!t.isEmpty() && !out.contains(t)) out.add(t);
      }
    } catch (Exception ignored) {
      // none
    }
    return out;
  }

  /**
   * Where a list's words are looked for: the answer's avatar section (as it has been), its background section (Setting,
   * Lighting: the place and the light are not in the avatar's), or the whole answer (Framing: the camera's).
   * A line "@background" or "@whole" in the list says which; the group gets that part's text.
   */
  public static final String PART_MARK = "@", AVATAR = "avatar", BACKGROUND = "background", WHOLE = "whole", ACTION = "action";
  /** A list's main category: avatars, backgrounds, actions (or the whole answer), the part its words are looked for in. */
  public static final String CATEGORY = "Main category";
  public static final String[] PARTS = {AVATAR, BACKGROUND, ACTION, WHOLE};
  public static final String[] PART_LABELS = {"Avatars (the avatar section)", "Backgrounds (the background section)", "Actions (the action text: what she does, her pose)", "The whole answer"};
  public static final String[] CATEGORIES = {"Avatars", "Backgrounds", "Actions", "Whole answer"};

  /** The list's main category in a word ("Backgrounds"). */
  public static String category(String list) {
    int at = java.util.Arrays.asList(PARTS).indexOf(part(list));
    return CATEGORIES[Math.max(0, at)];
  }

  public static String part(String list) {
    // (From the entries kept: a scan asks for every text.)
    for (String[] e : cached(list)) {
      if (!e[0].startsWith(PART_MARK)) continue;
      String p = e[0].substring(1);
      if (p.equals(BACKGROUND) || p.equals(WHOLE) || p.equals(ACTION)) return p;
    }
    return AVATAR;
  }

  /** The list's text with its part line as given (none for the avatar section). */
  public static String withPart(String text, String part) {
    StringBuilder sb = new StringBuilder();
    if (part != null && !part.equals(AVATAR)) sb.append(PART_MARK).append(part).append('\n');
    for (String l : (text == null ? "" : text).split("\n")) if (!l.trim().startsWith(PART_MARK)) sb.append(l).append('\n');
    return sb.toString();
  }

  /** The lists a list name stands for (All word lists: every one). */
  static List<String> listsOf(String list) {
    List<String> out = new ArrayList<String>();
    if (ALL.equals(list)) out.addAll(names());
    else if (list != null) out.add(list);
    return out;
  }

  /** Whether one of the lists looks in the background section (it is made from the answer only then). */
  public static boolean wantsBackground(String list) {
    for (String n : listsOf(list)) if (BACKGROUND.equals(part(n))) return true;
    return false;
  }

  /** Whether one of the lists looks in the action text (Actions, its main category). */
  public static boolean wantsAction(String list) {
    for (String n : listsOf(list)) if (ACTION.equals(part(n))) return true;
    return false;
  }

  public static List<String[]> matchParts(String list, String avatar, String background, String whole) {
    return matchParts(list, avatar, background, whole, null);
  }

  /**
   * The groups of `list` in an answer: each list looks in its own part (`avatar`, `background`, `whole`, `action`; a part
   * not given: that list passed over). {group, the text it was found in (the group's section)}, a group once.
   */
  public static List<String[]> matchParts(String list, String avatar, String background, String whole, String action) {
    List<String[]> out = new ArrayList<String[]>();
    for (String n : listsOf(list)) {
      String p = part(n);
      String t = BACKGROUND.equals(p) ? background : WHOLE.equals(p) ? whole : ACTION.equals(p) ? action : avatar;
      if (t == null || t.trim().isEmpty()) continue;
      for (String g : matches(n, t)) {
        boolean have = false;
        for (String[] o : out) have |= o[0].equalsIgnoreCase(g);
        if (!have) out.add(new String[] {g, t});
      }
    }
    return out;
  }

  /** `low` with each phrase (lower case) blanked out where it stands as words ("cupid's bow": its "bow" not a Bow). */
  static String without(String low, List<String> phrases) {
    for (String x : phrases) {
      if (x.isEmpty() || low.indexOf(x) < 0) continue;
      java.util.regex.Matcher m = pattern(x).matcher(low);
      StringBuffer sb = new StringBuffer();
      while (m.find()) m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(m.group().replaceAll("\\S", " ")));
      m.appendTail(sb);
      low = sb.toString();
    }
    return low;
  }

  public static String text(String name) {
    StringBuilder sb = new StringBuilder();
    for (String w : words(name)) sb.append(w).append('\n');
    return sb.toString();
  }

  /** Saved (made when new); false when it could not be. */
  public static boolean save(String name, String text) {
    ENTRIES.clear();
    if (name == null || name.trim().isEmpty() || dir == null) return false;
    try {
      dir.mkdirs();
      java.nio.file.Files.write(new File(dir, fileName(name)).toPath(), (text == null ? "" : text).getBytes(StandardCharsets.UTF_8));
      return true;
    } catch (Exception ex) {
      return false;
    }
  }

  public static boolean delete(String name) {
    ENTRIES.clear();
    return dir != null && name != null && new File(dir, fileName(name)).delete();
  }

  /**
   * The list's entries: {group, its words...}. A plain line is a word and its own group ("blond"); a synonyms line
   * "Red hair = redhead, red-head, red-haired" is a group of those words (the group's name matches too).
   */
  /** Each word's whole-word pattern, made once (lower case; the texts are lower-cased before). */
  private static final java.util.Map<String, java.util.regex.Pattern> PATTERNS = new java.util.concurrent.ConcurrentHashMap<String, java.util.regex.Pattern>();

  static java.util.regex.Pattern pattern(String w) {
    java.util.regex.Pattern p = PATTERNS.get(w);
    if (p == null) {
      if (PATTERNS.size() > 20000) PATTERNS.clear();
      // (A word with "-style", "-like", "-inspired" or "-type" after it is that word: "a turtleneck-style collar" is a turtleneck.)
      // ("eye..green": the words in that order, at most six words between them, "her visible eye is a light shade of green".)
      if (w.contains("..")) {
        StringBuilder rx = new StringBuilder("(?<![\\w-])");
        String[] parts = w.split("\\.\\.");
        for (int i = 0; i < parts.length; i++) {
          if (i > 0) rx.append("(?:[^\\w.!?;]+[\\w'-]+){0,6}?[^\\w.!?;]+");
          rx.append(java.util.regex.Pattern.quote(parts[i].trim())).append("(?:-(?:style|styled|like|inspired|type))?");
        }
        p = java.util.regex.Pattern.compile(rx.append("(?![\\w-])").toString());
      } else
      p = java.util.regex.Pattern.compile("(?<![\\w-])" + java.util.regex.Pattern.quote(w) + "(?:-(?:style|styled|like|inspired|type))?(?![\\w-])");
      PATTERNS.put(w, p);
    }
    return p;
  }

  /** A list's entries, read once until its file changes (a scan asks for them for every text). */
  private static final java.util.Map<String, Object[]> ENTRIES = new java.util.concurrent.ConcurrentHashMap<String, Object[]>();

  @SuppressWarnings("unchecked")
  static List<String[]> cached(String list) {
    File f = dir == null || list == null ? null : new File(dir, fileName(list));
    long stamp = f == null || !f.isFile() ? -1 : f.lastModified() * 31 + f.length();
    Object[] c = ENTRIES.get(list == null ? "" : list);
    if (c != null && ((Long) c[0]).longValue() == stamp && c[2] == dir) return (List<String[]>) c[1];
    List<String[]> e = entries(list);
    ENTRIES.put(list == null ? "" : list, new Object[] {Long.valueOf(stamp), e, dir});
    return e;
  }

  public static List<String[]> entries(String list) {
    List<String[]> out = new ArrayList<String[]>();
    for (String line : words(list)) {
      // ("@background": where the list's words are looked for, not a word: a row of its own.)
      if (line.startsWith(PART_MARK)) {
        out.add(new String[] {line.toLowerCase(Locale.ROOT).replaceAll("\\s+", "")});
        continue;
      }
      int eq = line.indexOf('=');
      if (eq <= 0) {
        out.add(new String[] {line.toLowerCase(Locale.ROOT), line});
        continue;
      }
      String name = line.substring(0, eq).trim();
      List<String> ws = new ArrayList<String>();
      ws.add(name);
      for (String w : line.substring(eq + 1).split(",")) if (!w.trim().isEmpty()) ws.add(w.trim());
      List<String> row = new ArrayList<String>();
      row.add(name);
      row.addAll(ws);
      out.add(row.toArray(new String[0]));
    }
    return out;
  }

  /** The list's synonym groups' names ("Red hair" of "Red hair = redhead, red-haired"), in order. */
  public static List<String> groups(String list) {
    List<String> out = new ArrayList<String>();
    for (String line : words(list)) {
      int eq = line.indexOf('=');
      if (eq > 0) out.add(line.substring(0, eq).trim());
    }
    return out;
  }

  /**
   * `word` into the list: into the synonym group `group` (its line), as a group of its own named `group` when there is no
   * such group yet, or as a word of its own (`group` null). What was done, said; null when it was there already.
   */
  public static String add(String list, String group, String word) {
    String w = word.replaceAll("\\s+", " ").trim();
    if (w.isEmpty()) return null;
    List<String> lines = new ArrayList<String>(words(list));
    for (String[] e : entries(list)) for (int i = 1; i < e.length; i++) if (e[i].equalsIgnoreCase(w)) return null;
    boolean done = false;
    if (group != null) {
      for (int i = 0; i < lines.size() && !done; i++) {
        String line = lines.get(i);
        int eq = line.indexOf('=');
        if (eq > 0 && line.substring(0, eq).trim().equalsIgnoreCase(group.trim())) {
          lines.set(i, line.trim() + (line.substring(eq + 1).trim().isEmpty() ? " " : ", ") + w);
          done = true;
        }
      }
      if (!done) lines.add(group.trim() + " = " + w);
    } else lines.add(w);
    StringBuilder sb = new StringBuilder();
    for (String l : lines) sb.append(l).append('\n');
    save(list, sb.toString());
    return group == null ? w + " added to the word list " + list : w + " added to " + list + "'s group " + group.trim();
  }

  /** A synonyms line ("Red hair = redhead, red-haired"). */
  public static String synonymsLine(String name, List<String> words) {
    StringBuilder sb = new StringBuilder(name.trim()).append(" = ");
    for (int i = 0; i < words.size(); i++) sb.append(i == 0 ? "" : ", ").append(words.get(i).trim());
    return sb.toString();
  }

  /** The groups of the list's words found in `text` (whole words, case aside), in the list's order: a word's own, or its synonyms' name. */
  public static List<String> matches(String list, String text) {
    List<String> out = new ArrayList<String>();
    if (text == null) return out;
    // All word lists: every list's groups looked for (slower, more groups).
    List<String[]> all = new ArrayList<String[]>();
    if (ALL.equals(list)) for (String n : names()) all.addAll(cached(n));
    else all = cached(list);
    // (The text lower-cased once; a word not in it at all is passed over before any pattern: a folder's thousands
    // of texts against every list's words compiled a pattern each time, a core busy for minutes until Android closed Pulsekit.)
    String low = text.toLowerCase(Locale.ROOT);
    // Phrases left out ("-cupid's bow"): a line of its own for the whole list, a "-" word in a group for that group.
    List<String> outAll = new ArrayList<String>();
    for (String[] e : all) if (e[0].startsWith("-")) outAll.add(e[0].substring(1).trim().toLowerCase(Locale.ROOT));
    if (!outAll.isEmpty()) low = without(low, outAll);
    // (The text's words once, as a set: a word whose first word is not among them passed over without searching the text.
    // Thousands of words, each looked for through each answer, kept a core busy a minute while answers were saved.)
    java.util.Set<String> tokens = tokens(low);
    for (String[] e : all) {
      if (e[0].startsWith("-") || e[0].startsWith(PART_MARK) || e.length < 2) continue;
      // (A group once: "Brunette" and "brunette", or two synonyms in one text.)
      boolean have = false;
      for (String o : out) have |= o.equalsIgnoreCase(e[0]);
      if (have) continue;
      String in = low;
      List<String> outHere = null;
      for (int k = 2; k < e.length; k++) if (e[k].startsWith("-")) {
        if (outHere == null) outHere = new ArrayList<String>();
        outHere.add(e[k].substring(1).trim().toLowerCase(Locale.ROOT));
      }
      if (outHere != null) in = without(low, outHere);
      for (int k = 1; k < e.length; k++) {
        String w = e[k].toLowerCase(Locale.ROOT);
        if (w.isEmpty() || w.startsWith("-")) continue;
        String first = firstToken(w);
        if (first != null && !tokens.contains(first)) continue;
        if (w.contains("..") ? !allIn(in, w) : in.indexOf(w) < 0) continue;
        if (pattern(w).matcher(in).find()) {
          out.add(e[0]);
          break;
        }
      }
    }
    return out;
  }

  /** The text's words (runs of a-z, 0-9 and _, as a pattern's \\w sees them), lower case. */
  static java.util.Set<String> tokens(String low) {
    java.util.Set<String> out = new java.util.HashSet<String>();
    int n = low.length(), at = -1;
    for (int i = 0; i <= n; i++) {
      char c = i < n ? low.charAt(i) : ' ';
      boolean w = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_';
      if (w && at < 0) at = i;
      else if (!w && at >= 0) {
        out.add(low.substring(at, i));
        at = -1;
      }
    }
    return out;
  }

  /** A word's first word as a whole word ("blue-eyed": blue); null when it does not start with one (then not filtered). */
  static String firstToken(String w) {
    int n = w.length(), i = 0;
    while (i < n) {
      char c = w.charAt(i);
      if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_')) break;
      i++;
    }
    if (i == 0) return null;
    // (A word ending inside the text's word, "bikini" for "bikinis"? The pattern wants it whole, so its first word is whole too.)
    return w.substring(0, i);
  }

  /** Each word of a near rule ("eye..green") in the text (before any pattern). */
  static boolean allIn(String in, String w) {
    for (String p : w.split("\\.\\.")) if (!p.trim().isEmpty() && in.indexOf(p.trim()) < 0) return false;
    return true;
  }

  /** Folder import's (and a group's) scan: one text read ({name, text}); null when it could not be. */
  public interface Source {
    String[] next() throws Exception;
  }

  /** What a scan did: files read, matched and the group operations, as lines (the output and the log). */
  public static final class Scan {
    public int files, matched, added, there, noAvatar;
    /** Answers whose older version in a group was replaced by this one (a rescan: one section per answer). */
    public int replaced;
    public final List<String> lines = new ArrayList<String>();
    /** The texts with an avatar section but no word of the list (they need a word or a rule). */
    public final List<String> unmatched = new ArrayList<String>();
    /** The texts with no avatar section (a refusal, a picture of a place): matched as a whole; named under Without an avatar section. */
    public final List<String> noAvatarFiles = new ArrayList<String>();
    /** A name's address (Folder import: where the file is), for the log's names to open. */
    public final java.util.Map<String, String> where = new java.util.LinkedHashMap<String, String>();
    /** An unmatched text with no file (a group's section): its text, for the log's name to show it. */
    public final java.util.Map<String, String> texts = new java.util.LinkedHashMap<String, String>();
    public final java.util.Map<String, int[]> perGroup = new java.util.TreeMap<String, int[]>(String.CASE_INSENSITIVE_ORDER);

    /** Unmatched files and Without an avatar section, each file named on a line of its own. */
    public String namesSaid() {
      StringBuilder sb = new StringBuilder();
      if (!unmatched.isEmpty()) {
        sb.append("\nUnmatched files (").append(unmatched.size()).append("):\n");
        for (String u : unmatched) sb.append(u).append('\n');
      }
      if (!noAvatarFiles.isEmpty()) {
        sb.append("\nWithout an avatar section (").append(noAvatarFiles.size()).append("; matched as a whole text):\n");
        for (String u : noAvatarFiles) sb.append(u).append('\n');
      }
      return sb.toString();
    }

    public String summary(String list, String app) {
      StringBuilder sb = new StringBuilder();
      sb.append("Files processed: ").append(files).append(", with words of ").append(list).append(": ").append(matched)
          .append(noAvatar > 0 ? ", without an avatar section: " + noAvatar + " (matched as a whole text)" : "").append('\n');
      for (java.util.Map.Entry<String, int[]> e : perGroup.entrySet())
        sb.append(e.getKey()).append(": added to ").append(app).append("'s group ").append(e.getKey()).append(' ').append(e.getValue()[0]).append(e.getValue()[0] == 1 ? " time" : " times")
            .append(e.getValue()[1] > 0 ? " (" + e.getValue()[1] + " there already)" : "").append('\n');
      return sb.toString();
    }
  }

  /**
   * Folder import: each text's avatar section (an avatar file as it is, else the answer's avatar part) looked through for
   * the list's words; a text with one into `app`'s group of each (the same text there already: not again). `done` gets
   * each text read (Skip already processed); `stop` asked between texts.
   */
  public static Scan scan(String list, Source source, PromptVault vault, String app, java.util.function.Consumer<String> done, java.util.function.BooleanSupplier stop) throws Exception {
    Scan s = new Scan();
    // The program's sections by group and text, once for the scan (a text into each group it matches).
    TextReady.GroupIndex index = new TextReady.GroupIndex(vault, app);
    for (String[] t = source.next(); t != null; t = source.next()) {
      if (stop != null && stop.getAsBoolean()) break;
      s.files++;
      String name = t[0], text = t[1] == null ? "" : t[1];
      String at = t.length > 2 && t[2] != null ? t[2] : name;
      if (t.length > 2 && t[2] != null) s.where.put(name, t[2]);
      boolean avatarFile = name.matches("(?i).*_Avatar\\d*\\.txt$") || name.matches("(?i)Random_Avatar\\d*\\.txt$");
      String avatar = avatarFile ? text : AnswerParts.partWith(text, true, false);
      boolean whole = avatar == null || avatar.trim().isEmpty();
      // No avatar section (a picture of a place, a refusal): the whole text looked through instead (a scene to Setting's
      // and Lighting's groups; a refusal, no word, to Unmatched), and named under Without an avatar section.
      if (whole) {
        s.noAvatar++;
        s.noAvatarFiles.add(name);
        avatar = text;
      }
      // Each list in its own part: the avatar section, the background section (Setting, Lighting) or the whole answer.
      String background = avatarFile || !wantsBackground(list) ? null : whole ? text : AnswerParts.partWith(text, false, false);
      List<String[]> found = avatar.trim().isEmpty() ? new ArrayList<String[]>() : matchParts(list, avatar, background, text);
      List<String> groups = new ArrayList<String>();
      for (String[] f : found) groups.add(f[0]);
      if (!groups.isEmpty()) s.matched++;
      for (String[] f : found) {
        String g = f[0];
        String said = index.send(vault, name, f[1], g);
        int[] c = s.perGroup.get(g);
        if (c == null) s.perGroup.put(g, c = new int[2]);
        String note = whole ? " (whole text, no avatar section)" : "";
        if (said.startsWith(TextReady.REPLACED)) {
          s.replaced++;
          c[0]++;
          s.lines.add(name + ": " + g + " \u2192 its older version in " + app + "'s group " + g + " replaced" + note);
        } else if (said.startsWith("Sent")) {
          s.added++;
          c[0]++;
          s.lines.add(name + ": " + g + " \u2192 added to " + app + "'s group " + g + note);
        } else {
          s.there++;
          c[1]++;
          s.lines.add(name + ": " + g + " \u2192 there already" + note);
        }
      }
      if (groups.isEmpty()) {
        s.lines.add(name + ": no word of " + list + (whole ? " (no avatar section; the whole text)" : ""));
        s.unmatched.add(name);
        if (!s.where.containsKey(name)) s.texts.put(name, text);
      }
      if (done != null) done.accept(name);
    }
    return s;
  }

  /** The scan written as a log of its own (File > Logs, Words and groups). */
  public static void log(String list, String from, String app, Scan s) {
    StringBuilder sb = new StringBuilder(s.summary(list, app)).append('\n');
    for (String l : s.lines) sb.append(l).append('\n');
    sb.append(s.namesSaid());
    // (Hidden lines: where each named file is, so a tap on its name opens it.)
    for (java.util.Map.Entry<String, String> f : s.where.entrySet()) sb.append(BatchLog.FILE_MARK).append(f.getKey()).append('\t').append(f.getValue()).append('\n');
    for (java.util.Map.Entry<String, String> t : s.texts.entrySet()) sb.append(BatchLog.textLine(t.getKey(), t.getValue()));
    Logs.put(Logs.WORDS, "Word list " + list + ": " + from, sb.toString());
  }

  /** Export: every list (its words, synonyms lines and groupings) as <name>.txt in one zip. */
  public static byte[] zipAll() throws java.io.IOException {
    java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
    java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(bytes);
    for (String n : names()) {
      z.putNextEntry(new java.util.zip.ZipEntry(fileName(n)));
      z.write(text(n).getBytes(StandardCharsets.UTF_8));
      z.closeEntry();
    }
    z.close();
    return bytes.toByteArray();
  }

  /** Word lists' tabs: Avatar (avatar and whole-answer lists), Action, Background; the main category a tab's new and imported lists get. */
  public static final String[] TABS = {"Avatar", "Action", "Background"};
  public static final String[] TAB_PARTS = {AVATAR, ACTION, BACKGROUND};

  /** The tab a list is under (0 Avatar, 1 Action, 2 Background). */
  public static int tabOf(String list) {
    String p = part(list);
    return ACTION.equals(p) ? 1 : BACKGROUND.equals(p) ? 2 : 0;
  }

  /** The lists under the tab, in order. */
  public static List<String> namesIn(int tab) {
    List<String> out = new ArrayList<String>();
    for (String n : names()) if (tabOf(n) == tab) out.add(n);
    return out;
  }

  /** Export of the tab's lists only. */
  public static byte[] zipOf(List<String> lists) throws java.io.IOException {
    java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
    java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(bytes);
    for (String n : lists) {
      z.putNextEntry(new java.util.zip.ZipEntry(fileName(n)));
      z.write(text(n).getBytes(StandardCharsets.UTF_8));
      z.closeEntry();
    }
    z.close();
    return bytes.toByteArray();
  }

  /** A tab's Import: the zip's lists saved, each under the tab (its main category the tab's; Avatar's keeps a whole-answer list's). */
  public static List<String> unzipInto(java.io.InputStream in, int tab) throws java.io.IOException {
    List<String> got = unzipAll(in);
    for (String n : got) {
      String want = TAB_PARTS[tab];
      if (tab == 0 && WHOLE.equals(part(n))) continue;
      if (!want.equals(part(n))) save(n, withPart(text(n), want));
    }
    return got;
  }

  /** Import: a zip's lists (<name>.txt each) saved, the ones of the same name replaced; their names. */
  public static List<String> unzipAll(java.io.InputStream in) throws java.io.IOException {
    List<String> out = new ArrayList<String>();
    java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(in);
    for (java.util.zip.ZipEntry e = z.getNextEntry(); e != null; e = z.getNextEntry()) {
      String n = e.getName().replaceAll("^.*/", "");
      if (e.isDirectory() || !n.toLowerCase(Locale.ROOT).endsWith(".txt")) continue;
      java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      for (int r; (r = z.read(buf)) > 0; ) b.write(buf, 0, r);
      String name = n.substring(0, n.length() - 4);
      if (save(name, new String(b.toByteArray(), StandardCharsets.UTF_8))) out.add(name);
    }
    return out;
  }
}
