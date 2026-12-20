package pulsekit;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Avatar_Randomizer's Sogni writes them: the run writes a request for each character (Sogni_Request_<date>_<n>.txt); Pulsekit
 * then runs SogniChat once over them (its own Input folder run, its Params as they are: model, word lists, groups, Avatars tab),
 * Sogni writing each character, and SogniChat's answers sorted as always.
 */
public final class SogniWrites {
  private SogniWrites() {}

  public static final String TOKEN = "--sogni_writes";
  public static final String PREFIX = "Sogni_Request_";
  /** SogniChat's prompt for each request (the request is the attached text). */
  public static final String CHAT_PROMPT = "Write what the attached file asks for: only that, under its headings.";

  /** The requests a run wrote. */
  public static List<JavaRun.FileOut> requests(List<JavaRun.FileOut> files) {
    List<JavaRun.FileOut> out = new ArrayList<JavaRun.FileOut>();
    if (files != null) for (JavaRun.FileOut f : files) if (f != null && f.name != null && f.bytes != null && f.name.startsWith(PREFIX) && (f.name.endsWith(".prompt") || f.name.endsWith(".txt"))) out.add(f);
    return out;
  }

  /** A run's own folder for its requests (under the app's sogni folder). */
  public static File folder(File base) {
    String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(new java.util.Date());
    File dir = new File(new File(base, "from-randomizer"), "requests-" + stamp);
    for (int i = 2; dir.exists(); i++) dir = new File(new File(base, "from-randomizer"), "requests-" + stamp + "-" + i);
    return dir;
  }

  /**
   * The Auto-exclude list's own words (those you added and left on), as a line for each request: Sogni leaves them out from the
   * start, so Auto-exclude does not take whole sentences out after. "" when SogniChat's Auto-exclude is off (`set`) or none.
   */
  public static String avoidLine(String[] set) {
    if (set == null || set.length <= TextReady.F_AUTO || !TextReady.ON.equals(set[TextReady.F_AUTO])) return "";
    java.util.LinkedHashSet<String> words = new java.util.LinkedHashSet<String>();
    for (String w : TextReady.ADDED_WORDS) {
      if (w == null || w.trim().isEmpty() || TextReady.conversion(w) || TextReady.OFF_WORDS.contains(w)) continue;
      String plain = w.replace("*", "").trim();
      if (plain.length() > 1) words.add(plain);
      if (words.size() >= 120) break;
    }
    if (words.isEmpty()) return "";
    return "Do not mention any of these, not even to say she has none: " + String.join(", ", words) + ".";
  }

  /** The requests written into `dir`; how many. */
  public static int write(List<JavaRun.FileOut> requests, File dir) {
    return write(requests, dir, "");
  }

  /** As above, `avoid` (avoidLine) after each request. */
  public static int write(List<JavaRun.FileOut> requests, File dir, String avoid) {
    dir.mkdirs();
    int n = 0;
    for (JavaRun.FileOut f : requests) {
      try {
        // (A .prompt: asked about. A .txt in an input folder is an answer already to SogniChat, never sent to Sogni.)
        byte[] b = f.bytes;
        if (avoid != null && !avoid.isEmpty()) b = (new String(f.bytes, java.nio.charset.StandardCharsets.UTF_8).replaceAll("\\s+$", "") + "\n" + avoid + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        java.nio.file.Files.write(new File(dir, f.name.replaceAll("\\.txt$", ".prompt")).toPath(), b);
        n++;
      } catch (Exception ignored) {
        // left out
      }
    }
    return n;
  }

  /** SogniChat's arguments for them: its own as they are, the requests' folder its Input folder (all of them), its prompt the request's. */
  public static List<String> chatArgs(List<String> argv, File dir, int n) {
    List<String> out = new ArrayList<String>(argv);
    BatchInput.strip(out);
    for (String t : new String[] {"--input_dir", "--prompt", "--max_files", "--done_key", "--dir_file"}) DownloadMove.takeValue(out, t);
    while (out.remove("--subfolders")) {
      // all of them
    }
    while (out.remove("--skip_done")) {
      // a new folder
    }
    out.add("--prompt");
    out.add(CHAT_PROMPT);
    out.add("--input_dir");
    out.add(dir.getAbsolutePath());
    out.add("--max_files");
    out.add(String.valueOf(Math.max(1, n)));
    return out;
  }

  /** SogniChat's answers as Avatar_Randomizer's avatars: {Random_Avatar_<date>_<n>.txt, the answer processed as SogniChat's are}. */
  public static List<String[]> avatars(List<JavaRun.FileOut> answers, String[] set) {
    List<String[]> out = new ArrayList<String[]>();
    String stamp = new java.text.SimpleDateFormat("yyMMdd_HHmmss", java.util.Locale.ROOT).format(new java.util.Date());
    for (JavaRun.FileOut f : answers) {
      // (Sogni's reply only, whatever SogniChat's Document ready settings: the request before it is no avatar.)
      String t = TextReady.result(TextReady.lastReply(TextReady.text(f.bytes)), set).trim();
      if (t.isEmpty()) continue;
      out.add(new String[] {"Random_Avatar_" + stamp + "_" + (out.size() + 1) + ".txt", t + "\n"});
    }
    return out;
  }

  public static String madeSaid(int n) {
    return "Sogni writes them: " + n + " avatar" + (n == 1 ? "" : "s") + " written by Sogni (Random_Avatar files; Avatar db and Auto render as Avatar_Randomizer's Params say)";
  }

  public static String said(int n) {
    return "Sogni writes them: SogniChat asks Sogni " + n + " character" + (n == 1 ? "" : "s") + " (its Params: model, word lists, groups); its answers are sorted as SogniChat's are";
  }
}
