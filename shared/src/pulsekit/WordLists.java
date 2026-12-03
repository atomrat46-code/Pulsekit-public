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

  public static String text(String name) {
    StringBuilder sb = new StringBuilder();
    for (String w : words(name)) sb.append(w).append('\n');
    return sb.toString();
  }

  /** Saved (made when new); false when it could not be. */
  public static boolean save(String name, String text) {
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
    return dir != null && name != null && new File(dir, fileName(name)).delete();
  }

  /** The list's words found in `text` (whole words, case aside), in the list's order. */
  public static List<String> matches(String list, String text) {
    List<String> out = new ArrayList<String>();
    if (text == null) return out;
    for (String w : words(list)) {
      String low = w.toLowerCase(Locale.ROOT);
      // (A word in the list twice, "Brunette" and "brunette": once.)
      if (!out.contains(low) && java.util.regex.Pattern.compile("(?i)(?<![\\w-])" + java.util.regex.Pattern.quote(w) + "(?![\\w-])").matcher(text).find()) out.add(low);
    }
    return out;
  }
}
