package pulsekit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Delete from Sogni when a run did not get to it: a run with --delete_from_sogni stopped (Stop run,
 * Stop batch, Android ending Pulsekit) or failed after Sogni started its workflow leaves the creation on
 * Sogni. Its workflow (the "Workflow: id" line every Sogni program writes) is kept in sogni-leftovers.txt;
 * a sweep deletes the projects of each one Sogni has finished, and keeps the ones still going (for a day).
 */
public final class SogniLeftovers {
  private SogniLeftovers() {}

  public static final String FILE = "sogni-leftovers.txt";
  public static final String DELETE = "--delete_from_sogni";
  static final long KEEP_MS = 24L * 60 * 60 * 1000;

  /** The workflow ids a run's log names ("Workflow: id"), in order. */
  public static List<String> workflows(String log) {
    List<String> out = new ArrayList<String>();
    if (log == null) return out;
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^\\s*Workflow: ([A-Za-z0-9_-]{4,100})\\s*$").matcher(log);
    while (m.find()) if (!out.contains(m.group(1))) out.add(m.group(1));
    return out;
  }

  /** The run deleted on Sogni (or said why not) by itself. */
  static boolean handled(String log) {
    return log != null && (log.contains("Deleted from Sogni: project") || log.contains("nothing was deleted on Sogni") || log.contains("could not delete Sogni project"));
  }

  /** After a run: its workflows kept for the sweep when it asked for deletion and did not get to it. How many were kept. */
  public static synchronized int check(File dir, List<String> argv, String log) {
    if (dir == null || argv == null || !argv.contains(DELETE) || handled(log)) return 0;
    List<String> ids = workflows(log);
    if (ids.isEmpty()) return 0;
    List<String[]> all = read(dir);
    int added = 0;
    for (String id : ids) {
      boolean there = false;
      for (String[] e : all) if (e[0].equals(id)) there = true;
      if (!there) {
        all.add(new String[] {id, String.valueOf(System.currentTimeMillis())});
        added++;
      }
    }
    if (added > 0) write(dir, all);
    return added;
  }

  /** The workflows waiting: {id, millis kept}. */
  public static synchronized List<String[]> read(File dir) {
    List<String[]> out = new ArrayList<String[]>();
    try {
      File f = new File(dir, FILE);
      if (!f.isFile()) return out;
      for (String line : new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).split("\n")) {
        String[] p = line.trim().split("\t");
        if (p.length >= 1 && p[0].length() > 0) out.add(new String[] {p[0], p.length > 1 ? p[1] : "0"});
      }
    } catch (Exception ignored) {
      // nothing waiting
    }
    return out;
  }

  static synchronized void write(File dir, List<String[]> all) {
    try {
      File f = new File(dir, FILE);
      if (all.isEmpty()) {
        f.delete();
        return;
      }
      StringBuilder sb = new StringBuilder();
      for (String[] e : all) sb.append(e[0]).append('\t').append(e[1]).append('\n');
      dir.mkdirs();
      java.nio.file.Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // tried again next time
    }
  }

  /** What Sogni is asked: the workflow's record, and deleting a project (the tests answer for Sogni). */
  public interface Sogni {
    Map<String, Object> workflow(String id) throws java.io.IOException;

    void deleteProject(String id) throws java.io.IOException;
  }

  /** Sogni itself (the key as the programs find it). */
  public static Sogni sogni() throws java.io.IOException {
    String key = SogniApi.findKey(null);
    final SogniApi api = new SogniApi(null, key);
    return new Sogni() {
      public Map<String, Object> workflow(String id) throws java.io.IOException {
        return api.workflow(id);
      }

      public void deleteProject(String id) throws java.io.IOException {
        api.deleteProject(id);
      }
    };
  }

  /** Each waiting workflow Sogni has finished: its projects deleted; one still going kept (a day at most). Lines for the log. */
  public static List<String> sweep(File dir, Sogni sogni) {
    List<String> lines = new ArrayList<String>();
    List<String[]> all = read(dir);
    if (all.isEmpty() || sogni == null) return lines;
    List<String[]> keep = new ArrayList<String[]>();
    long now = System.currentTimeMillis();
    for (String[] e : all) {
      long at = 0;
      try {
        at = Long.parseLong(e[1].trim());
      } catch (NumberFormatException ignored) {
        // old: let go below
      }
      try {
        Map<String, Object> wf = sogni.workflow(e[0]);
        Object st = wf == null ? null : wf.get("status");
        String status = st == null ? null : String.valueOf(st);
        if (!SogniApi.isDone(status)) {
          if (now - at < KEEP_MS) keep.add(e);
          else lines.add("Sogni clean-up: workflow " + e[0] + " still not finished after a day: left as it is");
          continue;
        }
        List<String> ids = SogniApi.projectIds(wf);
        if (ids.isEmpty()) lines.add("Sogni clean-up: workflow " + e[0] + " names no project: nothing deleted");
        for (String id : ids) {
          try {
            sogni.deleteProject(id);
            lines.add("Sogni clean-up: deleted project " + id + " (left by a stopped run)");
          } catch (java.io.IOException ex) {
            lines.add("Sogni clean-up: could not delete project " + id + " (" + ex.getMessage() + ")");
          }
        }
      } catch (Exception ex) {
        // no connection: tried again later (a day at most)
        if (now - at < KEEP_MS) keep.add(e);
      }
    }
    write(dir, keep);
    return lines;
  }
}
