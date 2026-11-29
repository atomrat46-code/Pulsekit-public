package pulsekit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * SogniChat's answers rendered by Auto render: each saved answer renamed with the names of the pictures
 * (or videos) made from it, "photo12 - Testi_5.txt" (several: "Testi_5+Testi_5-16x9"), so a word in the
 * answer can be traced to the picture it went into, and back.
 */
public final class AnswerNames {
  private AnswerNames() {}

  /** Where each answer was saved (its chat file's name: Auto render's run label -> where saveAnswers put it). */
  public static final Map<String, String> WHERE = new java.util.concurrent.ConcurrentHashMap<String, String>();

  /** The longest name made (the system's limit is 255 bytes). */
  static final int MAX = 180;

  /** Each answer's address (a picked folder's content:// document, a path), when it is not `where` itself. */
  public static final Map<String, String> ADDRESS = new java.util.concurrent.ConcurrentHashMap<String, String>();

  /** An answer saved: `answer` (the chat file's name) is at `where`. */
  public static void saved(String answer, String where) {
    if (answer != null && where != null) WHERE.put(answer, where);
    ChatFolder.answerSaved(answer, where, null);
  }

  /** As above, with its address (a picked folder's document: its name is not a path). */
  public static void saved(String answer, String where, String address) {
    if (answer != null && address != null) ADDRESS.put(answer, address);
    saved(answer, where);
  }

  /** The pictures and videos among a run's files, by their names without folders. */
  public static List<String> made(List<String> files) {
    List<String> out = new ArrayList<String>();
    if (files == null) return out;
    for (String f : files) {
      String n = new java.io.File(f).getName();
      int kind = MediaDir.kind(n);
      if (kind == MediaDir.PICTURE || kind == MediaDir.VIDEO) out.add(n);
    }
    return out;
  }

  /** `current` (the answer's file name) with the pictures' names after it: "photo12 - Testi_5.txt"; null when none. */
  public static String nameWith(String current, List<String> pictures) {
    if (current == null || pictures == null || pictures.isEmpty()) return null;
    String ext = current.matches(".*\\.[A-Za-z0-9]{1,5}$") ? current.substring(current.lastIndexOf('.')) : "";
    String stem = current.substring(0, current.length() - ext.length());
    StringBuilder made = new StringBuilder();
    for (String p : pictures) {
      String s = p.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
      // Already named so (a resumed batch renders it again): not added twice.
      if (stem.contains(s)) continue;
      made.append(made.length() == 0 ? "" : "+").append(s);
    }
    if (made.length() == 0) return null;
    String name = stem + " - " + made + ext;
    if (name.length() > MAX) name = (stem + " - " + made).substring(0, MAX - ext.length()) + ext;
    return name.replaceAll("[\\\\/:*?\"<>|]", "_");
  }

  /** The answer name in `where` (its last part). */
  public static String nameIn(String where) {
    String w = where == null ? "" : where;
    int slash = Math.max(w.lastIndexOf('/'), w.lastIndexOf('\\'));
    return slash >= 0 ? w.substring(slash + 1) : w;
  }
}
