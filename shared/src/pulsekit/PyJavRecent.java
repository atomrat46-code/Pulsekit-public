package pulsekit;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Recently run PyJav programs and the extra arguments used with them. The Recent list shows each
 * program once (programs()); a long press lists its runs (runsOf()); a tap runs tapped().
 */
public final class PyJavRecent {
  /** Runs kept: all of them, and of one program. */
  private static final int MAX = 60;
  private static final int PER_PROGRAM = 8;
  private static final int MAX_BYTES = 400000;

  public static final class Item {
    public final String name;
    public final String extra;
    public final String source;
    public final byte[] bytes;

    public Item(String name, String extra, String source, byte[] bytes) {
      this.name = name == null ? "script.py" : name;
      this.extra = extra == null ? "" : extra;
      this.source = source == null ? "" : source;
      this.bytes = bytes;
    }

    public String label() {
      String args = extra == null ? "" : extra.trim();
      String shown = name == null || name.length() == 0 ? "program" : name;
      return args.isEmpty() ? shown : shown + "  " + args;
    }
  }

  private PyJavRecent() {}

  /** The runs, and the programs' own list (one entry each: Select program keeps every program run, whatever happens to the runs' file). */
  static final String FILE = "pyjav-recent.txt", PROGRAMS = "pyjav-programs.txt";

  public static List<Item> load(File dir) {
    List<Item> out = new ArrayList<Item>();
    if (dir == null) return out;
    out.addAll(readItems(new File(dir, FILE), MAX));
    // Each program known: its own entry when its runs are not among the runs (the runs' file cut short, say).
    File pf = new File(dir, PROGRAMS);
    // (First time: the programs' own list made from the runs there are.)
    if (!pf.isFile() && !out.isEmpty()) {
      List<Item> first = new ArrayList<Item>();
      List<String> seen = new ArrayList<String>();
      for (Item it : out) if (!seen.contains(it.name)) {
        seen.add(it.name);
        first.add(it);
      }
      writeItems(pf, first);
    }
    List<Item> programs = readItems(pf, Integer.MAX_VALUE);
    List<String> have = programs(out);
    for (Item p : programs) if (!have.contains(p.name)) {
      out.add(p);
      have.add(p.name);
    }
    // A run kept without its source (one copy each): the source of the program's run that has it.
    for (int i = 0; i < out.size(); i++) {
      Item it = out.get(i);
      if (!it.source.isEmpty()) continue;
      for (Item o : out) if (o.name.equals(it.name) && !o.source.isEmpty()) {
        out.set(i, new Item(it.name, it.extra, o.source, it.bytes));
        break;
      }
      if (out.get(i).source.isEmpty()) for (Item o : programs) if (o.name.equals(it.name) && !o.source.isEmpty()) {
        out.set(i, new Item(it.name, it.extra, o.source, it.bytes));
        break;
      }
    }
    return out;
  }

  static List<Item> readItems(File file, int max) {
    List<Item> out = new ArrayList<Item>();
    if (!file.isFile()) return out;
    try {
      String text = new String(read(file), StandardCharsets.UTF_8);
      // -1 keeps trailing empty fields: an item without bytes ends in an empty line.
      String[] lines = text.split("\n", -1);
      for (int i = 0; i + 3 < lines.length && out.size() < max; i += 4) {
        String name = decode(lines[i]);
        if (name.isEmpty()) continue;
        out.add(new Item(name, decode(lines[i + 1]), decode(lines[i + 2]), b64(lines[i + 3])));
      }
    } catch (Throwable ignored) {
      return out;
    }
    return out;
  }

  /** Whether the program is on the Select program list already (a batch's runs are not each remembered). */
  public static boolean known(File dir, String name) {
    for (Item p : readItems(new File(dir, PROGRAMS), Integer.MAX_VALUE)) if (p.name.equals(name)) return true;
    return false;
  }

  /** The program taken off the list (all its runs). Returns how many runs went. */
  public static int forget(File dir, String name) {
    if (dir == null || name == null) return 0;
    List<Item> list = new ArrayList<Item>();
    int gone = 0;
    for (Item old : load(dir)) {
      if (old.name.equals(name)) gone++;
      else list.add(old);
    }
    if (gone > 0) write(dir, list);
    // (Off the programs' own list too: Select program no longer shows it.)
    List<Item> programs = new ArrayList<Item>();
    for (Item p : readItems(new File(dir, PROGRAMS), Integer.MAX_VALUE)) if (!p.name.equals(name)) programs.add(p);
    writeItems(new File(dir, PROGRAMS), programs);
    return gone;
  }

  public static void remember(File dir, String name, String extra, String source, byte[] bytes) {
    if (dir == null || name == null || name.trim().isEmpty()) return;
    if (!dir.isDirectory() && !dir.mkdirs()) return;
    byte[] kept = bytes != null && bytes.length > 0 && bytes.length <= MAX_BYTES ? bytes : null;
    Item fresh = new Item(name, extra, source, kept);
    List<Item> list = new ArrayList<Item>();
    list.add(fresh);
    int same = 1;
    for (Item old : readItems(new File(dir, FILE), MAX)) {
      if (list.size() >= MAX) break;
      if (old.name.equals(fresh.name) && old.extra.equals(fresh.extra)) continue;
      if (old.name.equals(fresh.name) && ++same > PER_PROGRAM) continue;
      list.add(old);
    }
    write(dir, list);
    // The programs' own list: this program's entry the newest run.
    List<Item> programs = new ArrayList<Item>();
    programs.add(fresh);
    for (Item p : readItems(new File(dir, PROGRAMS), Integer.MAX_VALUE)) if (!p.name.equals(fresh.name)) programs.add(p);
    writeItems(new File(dir, PROGRAMS), programs);
  }

  private static void write(File dir, List<Item> list) {
    // One copy of each program's source (the newest run's): sixty copies of SogniPadd made the file megabytes, read and written each run.
    List<Item> slim = new ArrayList<Item>();
    java.util.Set<String> sourced = new java.util.HashSet<String>();
    for (Item it : list) slim.add(it.source.isEmpty() || sourced.add(it.name) ? it : new Item(it.name, it.extra, "", it.bytes));
    writeItems(new File(dir, FILE), slim);
  }

  /** Written whole or not at all (a temporary file, then renamed): a write cut off no longer leaves the list short. */
  static void writeItems(File file, List<Item> list) {
    StringBuilder text = new StringBuilder();
    for (Item item : list) {
      text.append(encode(item.name)).append('\n');
      text.append(encode(item.extra)).append('\n');
      text.append(encode(item.source)).append('\n');
      text.append(item.bytes == null ? "" : b64(item.bytes)).append('\n');
    }
    try {
      File tmp = new File(file.getPath() + ".tmp");
      FileOutputStream out = new FileOutputStream(tmp);
      try {
        out.write(text.toString().getBytes(StandardCharsets.UTF_8));
      } finally {
        out.close();
      }
      if (!tmp.renameTo(file)) {
        file.delete();
        tmp.renameTo(file);
      }
    } catch (Throwable ignored) {
      /* recent list is optional */
    }
  }

  /** The programs run, each once, the one run last first. */
  public static List<String> programs(List<Item> items) {
    List<String> out = new ArrayList<String>();
    if (items == null) return out;
    for (Item item : items) if (!out.contains(item.name)) out.add(item.name);
    return out;
  }

  /** The runs of `name`, the last first. */
  public static List<Item> runsOf(List<Item> items, String name) {
    List<Item> out = new ArrayList<Item>();
    if (items == null) return out;
    for (Item item : items) if (item.name.equals(name)) out.add(item);
    return out;
  }

  /**
   * The run a tap on the program's name starts: its run without parameters when one is remembered,
   * else its last run; null when it has none.
   */
  public static Item tapped(List<Item> items, String name) {
    List<Item> runs = runsOf(items, name);
    for (Item item : runs) if (item.extra.trim().length() == 0) return item;
    return runs.isEmpty() ? null : runs.get(0);
  }

  /** "(no parameters)" for a run without extra arguments, else the arguments. */
  public static String argsLabel(Item item) {
    String args = item == null ? "" : item.extra.trim();
    return args.length() == 0 ? "(no parameters)" : args;
  }

  private static byte[] read(File file) throws Exception {
    FileInputStream in = new FileInputStream(file);
    try {
      ByteArrayOutputStream bos = new ByteArrayOutputStream();
      byte[] buf = new byte[4096];
      int n;
      while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
      return bos.toByteArray();
    } finally {
      in.close();
    }
  }

  private static String encode(String text) {
    return b64((text == null ? "" : text).getBytes(StandardCharsets.UTF_8));
  }

  private static String decode(String text) {
    byte[] data = b64(text == null ? "" : text.trim());
    return data == null ? "" : new String(data, StandardCharsets.UTF_8);
  }

  private static final char[] ALPH = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();

  static String b64(byte[] data) {
    if (data == null || data.length == 0) return "";
    StringBuilder out = new StringBuilder(((data.length + 2) / 3) * 4);
    int i = 0;
    while (i < data.length) {
      int b0 = data[i++] & 255;
      int b1 = i < data.length ? data[i++] & 255 : -1;
      int b2 = i < data.length ? data[i++] & 255 : -1;
      out.append(ALPH[b0 >> 2]);
      out.append(ALPH[((b0 & 3) << 4) | (b1 < 0 ? 0 : (b1 >> 4))]);
      out.append(b1 < 0 ? '=' : ALPH[((b1 & 15) << 2) | (b2 < 0 ? 0 : (b2 >> 6))]);
      out.append(b2 < 0 ? '=' : ALPH[b2 & 63]);
    }
    return out.toString();
  }

  static byte[] b64(String text) {
    if (text == null) return null;
    String s = text.trim();
    if (s.isEmpty()) return null;
    int pads = 0;
    if (s.endsWith("==")) pads = 2;
    else if (s.endsWith("=")) pads = 1;
    int len = s.length() * 3 / 4 - pads;
    byte[] out = new byte[Math.max(0, len)];
    int n = 0;
    int acc = 0;
    int bits = 0;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      int v;
      if (c >= 'A' && c <= 'Z') v = c - 'A';
      else if (c >= 'a' && c <= 'z') v = c - 'a' + 26;
      else if (c >= '0' && c <= '9') v = c - '0' + 52;
      else if (c == '+') v = 62;
      else if (c == '/') v = 63;
      else continue;
      acc = (acc << 6) | v;
      bits += 6;
      if (bits >= 8) {
        bits -= 8;
        if (n < out.length) out[n++] = (byte) ((acc >> bits) & 255);
      }
    }
    return out;
  }
}
