package pulsekit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * SogniChat's answers while they are being saved (into the folders, the groups, the word lists' groups): kept in the
 * app's files first, so when Pulsekit stops before it is done (out of memory, closed by Android) they can be saved
 * again from SogniChat's Params (its Resume bar). Cleared once saved.
 */
public final class PendingAnswers {
  private PendingAnswers() {}

  public static final String DIR = "pending-answers";
  public static final String RESUME = "Save the answers again";

  /** The answers kept: the program, its arguments as the save step had them, its saved Params, the answers and when. */
  public static final class Kept {
    public String program = "", params = "";
    /** The folder run's input files these answer (marked processed once saved; Skip already processed), and its key. */
    public String doneKey = "";
    public final List<String> done = new ArrayList<String>();
    public final List<String> argv = new ArrayList<String>();
    public final List<JavaRun.FileOut> answers = new ArrayList<JavaRun.FileOut>();
    public long saved;
    /** How many were saved before Pulsekit stopped (left out of these). */
    public int savedBefore;

    public String said() {
      return answers.size() + (answers.size() == 1 ? " answer" : " answers") + " of " + SogniSections.app(program) + " (Pulsekit stopped while saving them"
          + (savedBefore > 0 ? "; " + savedBefore + " saved already" : "") + ")";
    }
  }

  static File home(File filesDir) {
    return new File(filesDir, DIR);
  }

  /** The answers kept before they are saved (any kept before replaced). */
  public static synchronized void keep(File filesDir, String program, List<String> argv, String params, List<JavaRun.FileOut> answers) {
    keep(filesDir, program, argv, params, answers, null, null);
  }

  public static synchronized void keep(File filesDir, String program, List<String> argv, String params, List<JavaRun.FileOut> answers, String doneKey, List<String> done) {
    if (filesDir == null || answers == null || answers.isEmpty()) return;
    try {
      clear(filesDir);
      File d = new File(home(filesDir), "answers");
      if (!d.mkdirs() && !d.isDirectory()) return;
      int i = 0;
      StringBuilder names = new StringBuilder();
      for (JavaRun.FileOut f : answers) {
        // (By number on disk, the name in the list: a name can have characters a file cannot.)
        Files.write(new File(d, (i++) + ".txt").toPath(), f.bytes);
        names.append(f.name.replace('\n', ' ')).append('\n');
      }
      StringBuilder a = new StringBuilder();
      for (String s : argv) a.append(s.replace('\n', ' ')).append('\n');
      Files.write(new File(home(filesDir), "names.txt").toPath(), names.toString().getBytes(StandardCharsets.UTF_8));
      Files.write(new File(home(filesDir), "argv.txt").toPath(), a.toString().getBytes(StandardCharsets.UTF_8));
      Files.write(new File(home(filesDir), "params.txt").toPath(), (params == null ? "" : params).getBytes(StandardCharsets.UTF_8));
      StringBuilder dn = new StringBuilder(doneKey == null ? "" : doneKey.replace('\n', ' ')).append('\n');
      if (done != null) for (String n : done) dn.append(n.replace('\n', ' ')).append('\n');
      Files.write(new File(home(filesDir), "done.txt").toPath(), dn.toString().getBytes(StandardCharsets.UTF_8));
      // (Written last: the answers are complete when it is there.)
      Files.write(new File(home(filesDir), "program.txt").toPath(), (program + "\n" + System.currentTimeMillis()).getBytes(StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // not kept
    }
  }

  /** The answers kept for `program` (null: any program), or null. */
  public static synchronized Kept read(File filesDir, String program) {
    if (filesDir == null) return null;
    File h = home(filesDir);
    try {
      File p = new File(h, "program.txt");
      if (!p.isFile()) return null;
      String[] head = new String(Files.readAllBytes(p.toPath()), StandardCharsets.UTF_8).split("\n");
      Kept k = new Kept();
      k.program = head[0].trim();
      if (program != null && !program.equals(k.program)) return null;
      k.saved = head.length > 1 ? Long.parseLong(head[1].trim()) : p.lastModified();
      for (String s : new String(Files.readAllBytes(new File(h, "argv.txt").toPath()), StandardCharsets.UTF_8).split("\n")) if (!s.isEmpty()) k.argv.add(s);
      File pf = new File(h, "params.txt");
      k.params = pf.isFile() ? new String(Files.readAllBytes(pf.toPath()), StandardCharsets.UTF_8) : "";
      File df = new File(h, "done.txt");
      if (df.isFile()) {
        String[] dl = new String(Files.readAllBytes(df.toPath()), StandardCharsets.UTF_8).split("\n");
        k.doneKey = dl.length > 0 ? dl[0] : "";
        for (int i = 1; i < dl.length; i++) if (!dl[i].isEmpty()) k.done.add(dl[i]);
      }
      String[] names = new String(Files.readAllBytes(new File(h, "names.txt").toPath()), StandardCharsets.UTF_8).split("\n");
      // (The ones saved before Pulsekit stopped: left out, the rest saved.)
      java.util.Set<String> done = new java.util.HashSet<String>();
      File sf = new File(h, "saved.txt");
      if (sf.isFile()) for (String s : new String(Files.readAllBytes(sf.toPath()), StandardCharsets.UTF_8).split("\n")) if (!s.isEmpty()) done.add(s);
      for (int i = 0; i < names.length; i++) {
        File f = new File(new File(h, "answers"), i + ".txt");
        if (!names[i].isEmpty() && f.isFile() && !done.contains(names[i])) k.answers.add(new JavaRun.FileOut(names[i], Files.readAllBytes(f.toPath())));
      }
      k.savedBefore = done.size();
      return k.answers.isEmpty() ? null : k;
    } catch (Exception ex) {
      return null;
    }
  }

  /** These answers saved (their database writes done): a Save the answers again after Pulsekit stops leaves them out. */
  public static synchronized void savedSome(File filesDir, List<String> names) {
    if (filesDir == null || names == null || names.isEmpty() || !new File(home(filesDir), "program.txt").isFile()) return;
    StringBuilder sb = new StringBuilder();
    for (String n : names) sb.append(n.replace('\n', ' ')).append('\n');
    try {
      Files.write(new File(home(filesDir), "saved.txt").toPath(), sb.toString().getBytes(StandardCharsets.UTF_8),
          java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
    } catch (Exception ignored) {
      // all saved again next time
    }
  }

  public static synchronized void clear(File filesDir) {
    if (filesDir == null) return;
    delete(home(filesDir));
  }

  private static void delete(File f) {
    File[] kids = f.listFiles();
    if (kids != null) for (File k : kids) delete(k);
    f.delete();
  }
}
