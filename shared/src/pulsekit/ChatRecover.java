package pulsekit;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * SogniChat's answers from a run's log (File > Logs, Program runs): a folder run cut short (timed out after 75 minutes)
 * was not saved, but its output has each answer, the file it was written as, the question and the model. Made again as
 * SogniChat writes them, they can be saved as the run would have saved them (PendingAnswers, Save the answers again).
 */
public final class ChatRecover {
  private ChatRecover() {}

  /** What a log gives: the run's arguments, the answers ({name, chat text}) and the input files they answer. */
  public static final class Found {
    public final List<String> argv = new ArrayList<String>();
    public final List<JavaRun.FileOut> answers = new ArrayList<JavaRun.FileOut>();
    public final List<String> sources = new ArrayList<String>();
  }

  /** Whether a log entry is a SogniChat run with answers in it. */
  public static boolean has(String log) {
    // (A run that finished saved its answers itself; one closed while saving them offers Save the answers again in its Params.)
    return log != null && log.contains("Program: SogniChat") && log.contains("\nWrote ") && log.contains("Prompt: ") && !recovered(log) && !log.contains("\nExit code: 0\n");
  }

  /** The line a log gets once its answers are recovered (Recover answers is not offered for it again). */
  public static final String DONE_MARK = "Recovered: ";

  public static boolean recovered(String log) {
    return log != null && (log.startsWith(DONE_MARK) || log.contains("\n" + DONE_MARK));
  }

  /** A run's log marked: its answers were saved when it ended (a folder run cut short), nothing to recover. */
  public static void markSaved(java.io.File logFile, int answers) {
    if (logFile == null || answers <= 0) return;
    String line = "\n\n" + DONE_MARK + Logs.time(System.currentTimeMillis()) + ": " + answers + (answers == 1 ? " answer" : " answers") + " saved when the run ended\n";
    try {
      java.nio.file.Files.write(logFile.toPath(), line.getBytes(StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.APPEND);
    } catch (Exception ignored) {
      // (Not marked: Recover answers stays offered.)
    }
  }

  /** The log entry's file marked recovered: a line at its end, when and how many. */
  public static void markRecovered(java.io.File logFile, int answers, int askedAgain) {
    if (logFile == null) return;
    String line = "\n\n" + DONE_MARK + Logs.time(System.currentTimeMillis()) + ": " + answers + (answers == 1 ? " answer" : " answers") + " saved again (Recover answers)"
        + (askedAgain > 0 ? "; " + askedAgain + (askedAgain == 1 ? " file" : " files") + " marked unprocessed to ask about again" : "") + "\n";
    try {
      java.nio.file.Files.write(logFile.toPath(), line.getBytes(StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.APPEND);
    } catch (Exception ignored) {
      // (Not marked: the button stays.)
    }
  }

  /** When the run started ("Started: 2026-12-07 17:46:01" in its log), or 0. */
  public static long started(String log) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^Started: (\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d)").matcher(log == null ? "" : log);
    if (!m.find()) return 0;
    try {
      return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).parse(m.group(1)).getTime();
    } catch (Exception ex) {
      return 0;
    }
  }

  /**
   * The input files the folder run answered, from its batch log (File > Logs, Batches: "SogniChat: input folder ...",
   * begun within a minute of `started`): all of them, also those the run's own log left out (a long log is cut in its middle).
   */
  public static List<String> answeredInBatch(long started) {
    List<String> out = new ArrayList<String>();
    if (started <= 0) return out;
    java.util.regex.Pattern row = java.util.regex.Pattern.compile("^\\s*\\d+\\s+" + BatchLog.DONE + "\\s+(?:\\d\\d:\\d\\d:\\d\\d)?\\s+(.+?)(?:\\s+\u2192 .*)?$");
    for (Logs.Entry e : Logs.entries(BatchLog.TYPE)) {
      if (e.title == null || !e.title.contains("SogniChat: input folder")) continue;
      String t = Logs.text(e);
      long at = started(t);
      if (at == 0 || Math.abs(at - started) > 60000) continue;
      for (String l : t.split("\n")) {
        java.util.regex.Matcher m = row.matcher(l);
        if (m.matches()) out.add(m.group(1).split(BatchLog.ARROW)[0].trim());
      }
      break;
    }
    return out;
  }

  public static Found read(String log) {
    Found f = new Found();
    if (log == null) return f;
    String[] lines = log.replace("\r", "").split("\n", -1);
    for (String l : lines) if (l.startsWith("Arguments: ")) {
      f.argv.addAll(JavaRun.split(l.substring("Arguments: ".length())));
      break;
    }
    String source = null, model = "", prompt = null, picture = null;
    StringBuilder reply = null;
    for (int i = 0; i < lines.length; i++) {
      String l = lines[i];
      java.util.regex.Matcher head = java.util.regex.Pattern.compile("^=== File \\d+ of \\d+: (.+) ===$").matcher(l.trim());
      if (head.matches()) {
        source = head.group(1);
        prompt = null;
        picture = null;
        reply = null;
        continue;
      }
      if (l.startsWith("Model ") && !l.startsWith("Model:")) {
        model = l.substring(6).trim();
        continue;
      }
      if (l.startsWith("Prompt: ")) {
        String p = l.substring(8);
        java.util.regex.Matcher pic = java.util.regex.Pattern.compile("\\s*\\[\\+ picture (.+?), [\\d.]+ [KMG]?B\\]\\s*$").matcher(p);
        if (pic.find()) {
          picture = pic.group(1);
          p = p.substring(0, pic.start());
        }
        prompt = p.trim();
        reply = new StringBuilder();
        continue;
      }
      if (reply == null) continue;
      if (l.startsWith("Tokens: ") || l.startsWith("Wrote ")) {
        String answer = reply.toString().replaceAll("(?m)^Note: .*$", "").trim();
        // The file it was written as: the "Wrote" line after it.
        String name = null;
        for (int j = i; j < lines.length && j < i + 4; j++) if (lines[j].startsWith("Wrote ")) {
          name = lines[j].substring(6).replaceAll(" \\(.*\\)$", "").trim();
          break;
        }
        if (name != null && !answer.isEmpty()) {
          StringBuilder chat = new StringBuilder("SogniChat conversation\nModel: ").append(model).append("\n\n=== You ===\n").append(prompt == null ? "" : prompt);
          if (picture != null) chat.append(prompt == null || prompt.isEmpty() ? "" : "\n\n").append("Picture ").append(picture).append(" is attached.");
          chat.append("\n\n=== Sogni ===\n").append(answer).append('\n');
          f.answers.add(new JavaRun.FileOut(name, chat.toString().getBytes(StandardCharsets.UTF_8)));
          if (source != null) f.sources.add(source);
        }
        reply = null;
        continue;
      }
      // (SogniChat's own timing line, before the answer: not part of it.)
      if (l.startsWith("Sogni answered in ") || l.startsWith("Sogni answered ") && l.contains("asking again")) continue;
      reply.append(l).append('\n');
    }
    return f;
  }
}
