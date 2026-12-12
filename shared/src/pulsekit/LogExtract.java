package pulsekit;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Extract (File > Logs, a Program runs entry of a SogniChat run): the answers in the log, and from each the sections of the
 * kinds asked (Avatar, Action, Background; All: the three), the rest of the log left out. Into one file, or a file each.
 */
public final class LogExtract {
  private LogExtract() {}

  public static final String EXTRACT = "Extract";
  public static final String[] KINDS = {"All", "Avatar", "Action", "Background"};

  /** Whether the entry's text has answers to extract. */
  public static boolean has(String log) {
    return log != null && log.contains("Program: SogniChat") && log.contains("\nWrote ") && log.contains("Prompt: ");
  }

  /**
   * The pieces ({file name, text}) of the log's answers: for each answer, its avatar, action and background sections as
   * asked (`avatar`, `action`, `background`), processed as SogniChat's Avatars tab makes them (`set`: Document ready's).
   */
  public static List<String[]> pieces(String log, boolean avatar, boolean action, boolean background, String[] set) {
    List<String[]> out = new ArrayList<String[]>();
    for (JavaRun.FileOut f : ChatRecover.read(log).answers) {
      String raw = TextReady.text(f.bytes);
      String text = set == null ? raw : TextReady.result(raw, set);
      if (text == null || text.trim().isEmpty()) continue;
      String stem = f.name.replaceAll("^.*/", "").replaceAll("\\.txt$", "");
      if (avatar) {
        // (With Action asked too: what she does is the action's, not in hers twice.)
        String a = action ? AnswerParts.withActions(text)[0] : AnswerParts.part(text, true);
        if (!a.trim().isEmpty()) out.add(new String[] {stem + "_Avatar.txt", a.trim() + "\n"});
      }
      if (action) {
        String a = AnswerParts.actionPart(text);
        if (!a.trim().isEmpty()) out.add(new String[] {stem + "_Action.txt", a.trim() + "\n"});
      }
      if (background) {
        String b = AnswerParts.part(text, false);
        if (!b.trim().isEmpty()) out.add(new String[] {stem + "_Background.txt", b.trim() + "\n"});
      }
    }
    return out;
  }

  /** The pieces in one text, each under a line with its name. */
  public static String oneFile(List<String[]> pieces) {
    StringBuilder sb = new StringBuilder();
    for (String[] p : pieces) sb.append("##### ").append(p[0]).append('\n').append(p[1]).append('\n');
    return sb.toString();
  }

  /** The kinds asked in a word, for file names ("avatar-background", "all"). */
  public static String said(boolean avatar, boolean action, boolean background) {
    if (avatar && action && background) return "all";
    List<String> k = new ArrayList<String>();
    if (avatar) k.add("avatar");
    if (action) k.add("action");
    if (background) k.add("background");
    return String.join("-", k);
  }

  public static byte[] bytes(String s) {
    return s.getBytes(StandardCharsets.UTF_8);
  }
}
