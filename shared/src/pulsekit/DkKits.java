package pulsekit;

import java.util.ArrayList;
import java.util.List;

/**
 * DK_Tool's kits (drum kits cut from songs): read from its run's output ("DK kit: <zip> (<drums>)", "DK sf2: <file>")
 * and written into File > Logs, Batches, as an entry of their own: a line a kit, its zip and SoundFont named there (a click
 * on one: its test beat played, or onto the pads).
 */
public final class DkKits {
  private DkKits() {}

  public static final String PROGRAM = "DK_Tool.java";
  public static final String KIT_SAID = "DK kit: ", SF2_SAID = "DK sf2: ";
  public static final String TEST_BEAT = "Play test beat", TO_PADS = "Load onto the pads";

  /** The kits a run made: {name, zip path, sf2 path or null, its drums}. */
  public static List<String[]> kits(String log) {
    List<String[]> out = new ArrayList<String[]>();
    if (log == null) return out;
    for (String line : log.split("\n")) {
      String t = line.trim();
      if (t.startsWith(KIT_SAID)) {
        String rest = t.substring(KIT_SAID.length());
        String drums = "";
        int open = rest.lastIndexOf(" (");
        if (open > 0 && rest.endsWith(")")) {
          drums = rest.substring(open + 2, rest.length() - 1);
          rest = rest.substring(0, open);
        }
        String file = rest.replace('\\', '/');
        String name = file.substring(file.lastIndexOf('/') + 1).replaceAll("(?i)-DK\\.zip$", "");
        out.add(new String[] {name, rest, null, drums});
      } else if (t.startsWith(SF2_SAID) && !out.isEmpty()) out.get(out.size() - 1)[2] = t.substring(SF2_SAID.length());
    }
    return out;
  }

  static String fileName(String path) {
    String p = path.replace('\\', '/');
    return p.substring(p.lastIndexOf('/') + 1);
  }

  /** The run's kits as a Batches entry ("DK_Tool: 3 kits"); null when it made none. */
  public static BatchLog.Entry log(String log, String songs) {
    List<String[]> kits = kits(log);
    if (kits.isEmpty()) return null;
    List<String> labels = new ArrayList<String>();
    for (String[] k : kits) labels.add(k[0] + BatchLog.ARROW + fileName(k[1]) + (k[2] == null ? "" : ", " + fileName(k[2])));
    List<String> about = new ArrayList<String>();
    if (songs != null) about.add("Songs: " + songs);
    about.add("A kit's zip or .sf2: " + TEST_BEAT + " (vst_render's test beat through it) or " + TO_PADS + " (a new drum set)");
    BatchLog.Entry e = BatchLog.begin("DK_Tool: " + kits.size() + " drum kit" + (kits.size() == 1 ? "" : "s") + " from songs", labels, about);
    for (int i = 0; i < kits.size(); i++) {
      String[] k = kits.get(i);
      e.file(fileName(k[1]), k[1]);
      if (k[2] != null) e.file(fileName(k[2]), k[2]);
      e.run(i, BatchLog.DONE, k[3]);
    }
    e.state("finished", true);
    return e;
  }

  /** Whether a logged file is a kit (its zip or SoundFont). */
  public static boolean isKit(String name) {
    String low = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT);
    return low.endsWith("-dk.zip") || low.endsWith(".sf2");
  }
}
