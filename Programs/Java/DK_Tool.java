import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DK_Tool: drum kits (DK) from songs. Every MP3 in a folder has its drums separated from the other instruments
 * (Demucs, set up with setup_demucs.py in PyJav's Python menu) and DrumMidi finds and cuts its drums' cleanest
 * hits; each kit is zipped as an SFZ kit (its WAVs, kit.sfz and set.txt), and with --sf2 also written as a
 * SoundFont. vst_render plays either one as its --plugin; Pulsekit's Pads page takes the zip (Add zip).
 *
 *   java DK_Tool --songs <folder> [--out <folder>] [--subfolders] [--several] [--sf2] [--hits N] [--keep_work]
 *
 * --songs FOLDER  The MP3s (and WAVs) to make kits from.
 * --out FOLDER    Where the kits' zips (and .sf2 files) go. Default: <songs>/DK kits.
 * --subfolders    Include subdirectories: the MP3s in the folder's subfolders too.
 * --several       Several samples: the songs of one folder share their drums (an album, a band's session):
 *                 one kit per folder, each drum from the song where it is clearest. Without it: a kit per MP3.
 * --sf2           Each kit also as a SoundFont (<kit>.sf2) beside its zip.
 * --hits N        Hits of each drum kept (1 to 8, default 3): several play as velocity layers.
 * --keep_work     The working folder (DrumMidi's MIDI files and sets) kept: <out>/.dk-work.
 *
 * Pulsekit gives --drummidi <DrumMidi_CRT.jar> and --java <java> by itself. Plain Java 8.
 */
public final class DK_Tool {
  private DK_Tool() {}

  static final String KIT_SAID = "DK kit: ", SF2_SAID = "DK sf2: ";

  public static void main(String[] args) {
    try {
      int made = run(args);
      System.exit(made > 0 ? 0 : 1);
    } catch (Throwable ex) {
      String m = ex.getMessage();
      System.out.println("Failed: " + (m == null || m.length() == 0 ? ex.toString() : m));
      System.exit(1);
    }
  }

  static void usage() {
    System.out.println("Usage: java DK_Tool --songs <folder> [--out <folder>] [--subfolders] [--several] [--sf2] [--hits N] [--keep_work]");
  }

  static String value(List<String> a, String key) {
    int at = a.indexOf(key);
    return at >= 0 && at + 1 < a.size() && !a.get(at + 1).startsWith("--") ? a.get(at + 1).trim() : null;
  }

  static int run(String[] argv) throws Exception {
    List<String> a = new ArrayList<String>(Arrays.asList(argv));
    String songsAt = value(a, "--songs");
    if (songsAt == null || songsAt.isEmpty()) {
      usage();
      System.out.println("Failed: no --songs folder given");
      return 0;
    }
    File songs = new File(songsAt).getAbsoluteFile();
    if (!songs.isDirectory()) {
      System.out.println("Failed: " + songs + " is not a folder");
      return 0;
    }
    String outAt = value(a, "--out");
    File out = outAt == null || outAt.isEmpty() ? new File(songs, "DK kits") : new File(outAt).getAbsoluteFile();
    boolean sub = a.contains("--subfolders"), several = a.contains("--several"), sf2 = a.contains("--sf2"), keep = a.contains("--keep_work");
    int hits = 3;
    try {
      if (value(a, "--hits") != null) hits = Math.max(1, Math.min(8, Integer.parseInt(value(a, "--hits"))));
    } catch (NumberFormatException ex) {
      System.out.println("Note: --hits is not a number: 3 used");
    }
    File jar = jar(value(a, "--drummidi"));
    if (jar == null) {
      System.out.println("Failed: DrumMidi_CRT.jar not found (run DK_Tool from Pulsekit's PyJav, or give --drummidi <DrumMidi_CRT.jar>)");
      return 0;
    }
    String java = value(a, "--java") != null ? value(a, "--java") : "java";
    List<File> found = new ArrayList<File>();
    songsIn(songs, sub, out, found);
    if (found.isEmpty()) {
      System.out.println("Failed: no MP3 (or WAV) files in " + songs + (sub ? " or its subfolders" : " (Include subdirectories: its subfolders too)"));
      return 0;
    }
    if (!demucsThere()) System.out.println("Note: Demucs is not set up (PyJav, Python menu: setup_demucs.py): the drums are cut from the whole songs, the other instruments in them too");
    // The kits: a song each, or (Several samples) a folder's songs together.
    Map<String, List<File>> kits = new LinkedHashMap<String, List<File>>();
    for (File f : found) {
      String name = several ? kitName(songs, f.getParentFile()) : stem(f.getName());
      List<File> l = kits.get(name);
      if (l == null) kits.put(name, l = new ArrayList<File>());
      l.add(f);
    }
    System.out.println("DK_Tool: " + found.size() + " song" + (found.size() == 1 ? "" : "s") + " in " + songs + ", " + kits.size() + " kit" + (kits.size() == 1 ? "" : "s")
        + (several ? " (one per folder)" : " (one per song)") + " into " + out);
    out.mkdirs();
    File work = new File(out, ".dk-work");
    int made = 0, k = 0;
    List<String> failed = new ArrayList<String>();
    for (Map.Entry<String, List<File>> e : kits.entrySet()) {
      k++;
      String name = e.getKey();
      System.out.println("== Kit " + k + " of " + kits.size() + ": " + name + " (" + e.getValue().size() + " song" + (e.getValue().size() == 1 ? "" : "s") + ")");
      File dir = new File(work, safe(name));
      deleteDir(dir);
      dir.mkdirs();
      for (File song : e.getValue()) {
        System.out.println("Song: " + song.getName());
        List<String> cmd = new ArrayList<String>(Arrays.asList(java, "-cp", jar.getAbsolutePath(), "DrumMidi_CRT", song.getAbsolutePath(),
            new File(dir, safe(stem(song.getName())) + ".mid").getAbsolutePath(), "--separate", "--make-set", "--set-hits", String.valueOf(hits)));
        exec(cmd, dir);
      }
      List<File> sets = new ArrayList<File>();
      File[] in = dir.listFiles();
      if (in != null) {
        Arrays.sort(in);
        for (File f : in) if (f.isDirectory() && new File(f, "set.txt").isFile()) sets.add(f);
      }
      File kitDir = sets.isEmpty() ? null : sets.get(0);
      if (sets.size() > 1) {
        File comb = new File(dir, safe(name) + " combined-set");
        exec(new ArrayList<String>(Arrays.asList(java, "-cp", jar.getAbsolutePath(), "DrumMidi_CRT", "--combine-sets", dir.getAbsolutePath(), comb.getAbsolutePath())), dir);
        if (new File(comb, "set.txt").isFile()) kitDir = comb;
      }
      if (kitDir == null) {
        System.out.println("Failed " + name + ": no drum clear enough to cut in its song" + (e.getValue().size() == 1 ? "" : "s"));
        failed.add(name);
        continue;
      }
      try {
        String said = writeKit(kitDir, name, out, sf2);
        System.out.println(said);
        made++;
      } catch (Exception ex) {
        System.out.println("Failed " + name + ": " + ex.getMessage());
        failed.add(name);
      }
    }
    if (!keep) deleteDir(work);
    else System.out.println("Working folder kept: " + work);
    if (made == 0) System.out.println("Failed: no kit made" + (failed.isEmpty() ? "" : " (" + String.join(", ", failed) + ")"));
    else System.out.println("Succeeded: " + made + " kit" + (made == 1 ? "" : "s") + " in " + out + (failed.isEmpty() ? "" : "; failed: " + String.join(", ", failed)));
    return made;
  }

  /** The kit's name for a folder of songs: its path under the songs' folder ("Album/CD1": "Album - CD1"), the folder's own name at the top. */
  static String kitName(File songs, File folder) {
    String rel = songs.toURI().relativize(folder.toURI()).getPath().replaceAll("/+$", "");
    return rel.isEmpty() ? songs.getName() : rel.replace("/", " - ");
  }

  static void songsIn(File dir, boolean sub, File out, List<File> into) {
    File[] in = dir.listFiles();
    if (in == null) return;
    Arrays.sort(in);
    for (File f : in) {
      String low = f.getName().toLowerCase(java.util.Locale.ROOT);
      if (f.isFile() && !f.getName().startsWith(".") && (low.endsWith(".mp3") || low.endsWith(".wav"))) into.add(f);
    }
    if (sub) for (File f : in) if (f.isDirectory() && !f.getName().startsWith(".") && !f.getAbsoluteFile().equals(out)) songsIn(f, true, out, into);
  }

  /** DrumMidi_CRT.jar: the one given, else beside DK_Tool or in the folder it runs in. */
  static File jar(String given) {
    if (given != null && new File(given).isFile()) return new File(given);
    for (String p : new String[] {"DrumMidi_CRT.jar", "../DrumMidi_CRT.jar"}) if (new File(p).isFile()) return new File(p).getAbsoluteFile();
    return null;
  }

  static boolean demucsThere() {
    File pk = new File(System.getProperty("user.home", "."), ".pulsekit");
    return new File(pk, "demucs.txt").isFile() || new File(pk, "demucs/bin/python").isFile() || new File(pk, "demucs/Scripts/python.exe").isFile()
        || System.getenv("PULSEKIT_DEMUCS") != null;
  }

  /** A command run in `dir`, its output passed on (indented) as it comes. */
  static int exec(List<String> cmd, File dir) throws Exception {
    ProcessBuilder pb = new ProcessBuilder(cmd);
    pb.directory(dir);
    pb.redirectErrorStream(true);
    Process p = pb.start();
    BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
    for (String line; (line = r.readLine()) != null; ) System.out.println("  " + line);
    return p.waitFor();
  }

  static String stem(String name) {
    return name.replaceAll("\\.[^.]+$", "");
  }

  static String safe(String s) {
    String t = s.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
    return t.isEmpty() ? "kit" : t;
  }

  /** The GM names of DrumMidi's set notes (kit.sfz's comments). */
  static String drum(int note) {
    switch (note) {
      case 36: return "kick";
      case 38: return "snare";
      case 42: return "closed hat";
      case 44: return "pedal hat";
      case 46: return "open hat";
      case 49: return "crash";
      case 51: return "ride";
      case 48: case 50: return "rack tom";
      case 45: case 47: return "mid tom";
      case 41: case 43: return "floor tom";
      default: return "note " + note;
    }
  }

  /** One hit of the set: its note, file, its samples (mono 16-bit), rate and peak. */
  static final class Hit {
    int note;
    String file;
    short[] pcm;
    int rate;
    int peak;
  }

  /**
   * The set folder as a kit: <out>/<name>-DK.zip (a folder <name>/ with the set's WAVs, set.txt and kit.sfz: each
   * drum's hits as velocity layers, the quietest for the softest notes); with `sf2` also <out>/<name>.sf2. What it says.
   */
  static String writeKit(File set, String name, File out, boolean sf2) throws Exception {
    List<Hit> hits = new ArrayList<Hit>();
    for (String line : new String(Files.readAllBytes(new File(set, "set.txt").toPath()), StandardCharsets.UTF_8).split("\n")) {
      if (line.startsWith("#") || line.trim().isEmpty()) continue;
      String[] f = line.split("\t");
      if (f.length < 2) continue;
      File w = new File(set, f[1].trim());
      if (!w.isFile()) continue;
      Hit h = new Hit();
      h.note = Integer.parseInt(f[0].trim());
      h.file = f[1].trim();
      readWav(Files.readAllBytes(w.toPath()), h);
      hits.add(h);
    }
    if (hits.isEmpty()) throw new Exception("its set has no drums");
    Map<Integer, List<Hit>> byNote = new LinkedHashMap<Integer, List<Hit>>();
    for (Hit h : hits) {
      List<Hit> l = byNote.get(h.note);
      if (l == null) byNote.put(h.note, l = new ArrayList<Hit>());
      l.add(h);
    }
    for (List<Hit> l : byNote.values()) {
      java.util.Collections.sort(l, new java.util.Comparator<Hit>() {
        public int compare(Hit x, Hit y) {
          return Integer.compare(x.peak, y.peak);
        }
      });
    }
    StringBuilder sfz = new StringBuilder("// DK kit " + name + " (DK_Tool: drums cut from songs by DrumMidi)\n<group> loop_mode=one_shot\n");
    StringBuilder drums = new StringBuilder();
    for (Map.Entry<Integer, List<Hit>> e : byNote.entrySet()) {
      List<Hit> l = e.getValue();
      sfz.append("// ").append(drum(e.getKey())).append('\n');
      for (int i = 0; i < l.size(); i++) {
        int lo = i == 0 ? 1 : 1 + 127 * i / l.size(), hi = 127 * (i + 1) / l.size();
        sfz.append("<region> sample=").append(l.get(i).file).append(" key=").append(e.getKey()).append(" lovel=").append(lo).append(" hivel=").append(hi).append('\n');
      }
      drums.append(drums.length() == 0 ? "" : ", ").append(drum(e.getKey())).append(l.size() > 1 ? " x" + l.size() : "");
    }
    String folder = safe(name);
    File zip = new File(out, folder + "-DK.zip");
    java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new FileOutputStream(zip));
    try {
      File[] files = set.listFiles();
      if (files != null) {
        Arrays.sort(files);
        for (File f : files) if (f.isFile()) put(z, folder + "/" + f.getName(), Files.readAllBytes(f.toPath()));
      }
      put(z, folder + "/kit.sfz", sfz.toString().getBytes(StandardCharsets.UTF_8));
    } finally {
      z.close();
    }
    String said = KIT_SAID + zip.getAbsolutePath() + " (" + drums + ")";
    if (sf2) {
      File sf = new File(out, folder + ".sf2");
      Files.write(sf.toPath(), sf2(byNote, name));
      said += "\n" + SF2_SAID + sf.getAbsolutePath();
    }
    return said;
  }

  static void put(java.util.zip.ZipOutputStream z, String name, byte[] data) throws Exception {
    z.putNextEntry(new java.util.zip.ZipEntry(name));
    z.write(data);
    z.closeEntry();
  }

  /** A WAV (PCM 16/24/32-bit or 32-bit float, any channels) into `h` as mono 16-bit. */
  static void readWav(byte[] d, Hit h) throws Exception {
    if (d.length < 12 || d[0] != 'R' || d[1] != 'I' || d[8] != 'W') throw new Exception(h.file + " is not a WAV");
    int ch = 1, bits = 16, fmt = 1, rate = 44100, at = 12;
    int dataAt = -1, dataLen = 0;
    while (at + 8 <= d.length) {
      String id = new String(d, at, 4, StandardCharsets.US_ASCII);
      int len = le32(d, at + 4);
      if (id.equals("fmt ")) {
        fmt = le16(d, at + 8);
        ch = le16(d, at + 10);
        rate = le32(d, at + 12);
        bits = le16(d, at + 22);
      } else if (id.equals("data")) {
        dataAt = at + 8;
        dataLen = Math.min(len, d.length - dataAt);
        break;
      }
      at += 8 + len + (len & 1);
    }
    if (dataAt < 0) throw new Exception(h.file + " has no sound");
    int bps = bits / 8, frame = bps * ch, n = dataLen / frame;
    short[] pcm = new short[n];
    int peak = 0;
    for (int i = 0; i < n; i++) {
      double sum = 0;
      for (int c = 0; c < ch; c++) {
        int o = dataAt + i * frame + c * bps;
        double v;
        if (fmt == 3 && bits == 32) v = Float.intBitsToFloat(le32(d, o));
        else if (bits == 16) v = (short) le16(d, o) / 32768.0;
        else if (bits == 24) v = ((d[o] & 0xff) | (d[o + 1] & 0xff) << 8 | d[o + 2] << 16) / 8388608.0;
        else if (bits == 32) v = le32(d, o) / 2147483648.0;
        else v = ((d[o] & 0xff) - 128) / 128.0;
        sum += v;
      }
      int s = (int) Math.round(Math.max(-1, Math.min(1, sum / ch)) * 32767);
      pcm[i] = (short) s;
      peak = Math.max(peak, Math.abs(s));
    }
    h.pcm = pcm;
    h.rate = rate;
    h.peak = peak;
  }

  static int le16(byte[] d, int o) {
    return (d[o] & 0xff) | (d[o + 1] & 0xff) << 8;
  }

  static int le32(byte[] d, int o) {
    return (d[o] & 0xff) | (d[o + 1] & 0xff) << 8 | (d[o + 2] & 0xff) << 16 | (d[o + 3] & 0xff) << 24;
  }

  // ---- The SoundFont: one preset (bank 128, a drum kit), one instrument, a zone per hit (its key and velocities).

  static byte[] sf2(Map<Integer, List<Hit>> byNote, String name) throws Exception {
    List<Hit> samples = new ArrayList<Hit>();
    List<int[]> zones = new ArrayList<int[]>();
    for (Map.Entry<Integer, List<Hit>> e : byNote.entrySet()) {
      List<Hit> l = e.getValue();
      for (int i = 0; i < l.size(); i++) {
        int lo = i == 0 ? 0 : 1 + 127 * i / l.size(), hi = 127 * (i + 1) / l.size();
        zones.add(new int[] {e.getKey(), samples.size(), lo, hi});
        samples.add(l.get(i));
      }
    }
    int pad = 46, frames = 0;
    int[] starts = new int[samples.size()], ends = new int[samples.size()];
    for (int i = 0; i < samples.size(); i++) {
      starts[i] = frames;
      ends[i] = frames + samples.get(i).pcm.length;
      frames += samples.get(i).pcm.length + pad;
    }
    byte[] smpl = new byte[frames * 2];
    int o = 0;
    for (Hit h : samples) {
      for (short v : h.pcm) {
        smpl[o++] = (byte) (v & 0xff);
        smpl[o++] = (byte) ((v >> 8) & 0xff);
      }
      o += pad * 2;
    }
    int n = samples.size();
    byte[] shdr = new byte[46 * (n + 1)];
    for (int i = 0; i < n; i++) {
      int b = i * 46;
      Hit h = samples.get(i);
      str(shdr, b, (drum(h.note).replace(" ", "") + (i + 1)), 20);
      p32(shdr, b + 20, starts[i]);
      p32(shdr, b + 24, ends[i]);
      p32(shdr, b + 28, starts[i]);
      p32(shdr, b + 32, ends[i]);
      p32(shdr, b + 36, h.rate);
      shdr[b + 40] = (byte) h.note;
      p16(shdr, b + 44, 1);
    }
    str(shdr, n * 46, "EOS", 20);
    int per = 4;
    byte[] igen = new byte[4 * (zones.size() * per + 1)];
    for (int i = 0; i < zones.size(); i++) {
      int[] z = zones.get(i);
      int b = i * per * 4;
      p16(igen, b, 43);
      p16(igen, b + 2, z[0] | (z[0] << 8));
      p16(igen, b + 4, 44);
      p16(igen, b + 6, z[2] | (z[3] << 8));
      p16(igen, b + 8, 58);
      p16(igen, b + 10, z[0]);
      p16(igen, b + 12, 53);
      p16(igen, b + 14, z[1]);
    }
    byte[] ibag = new byte[4 * (zones.size() + 1)];
    for (int i = 0; i <= zones.size(); i++) p16(ibag, i * 4, i * per);
    byte[] inst = new byte[44];
    str(inst, 0, "Drumkit", 20);
    str(inst, 22, "EOI", 20);
    p16(inst, 42, zones.size());
    byte[] pgen = new byte[4];
    p16(pgen, 0, 41);
    byte[] pbag = new byte[8];
    p16(pbag, 4, 1);
    byte[] phdr = new byte[76];
    str(phdr, 0, name, 20);
    p16(phdr, 22, 128);
    str(phdr, 38, "EOP", 20);
    p16(phdr, 38 + 24, 1);
    byte[] ifil = new byte[4];
    p16(ifil, 0, 2);
    p16(ifil, 2, 1);
    byte[] body = cat(list("INFO", ck("ifil", ifil), ck("isng", "EMU8000".getBytes(StandardCharsets.US_ASCII)), ck("INAM", ascii(name))),
        list("sdta", ck("smpl", smpl)),
        list("pdta", ck("phdr", phdr), ck("pbag", pbag), ck("pmod", new byte[10]), ck("pgen", pgen), ck("inst", inst), ck("ibag", ibag), ck("imod", new byte[10]), ck("igen", igen), ck("shdr", shdr)));
    ByteArrayOutputStream riff = new ByteArrayOutputStream();
    riff.write(ascii("RIFF"));
    byte[] len = new byte[4];
    p32(len, 0, 4 + body.length);
    riff.write(len);
    riff.write(ascii("sfbk"));
    riff.write(body);
    return riff.toByteArray();
  }

  static byte[] ascii(String s) {
    return s.replaceAll("[^\\x20-\\x7e]", "_").getBytes(StandardCharsets.US_ASCII);
  }

  static byte[] ck(String id, byte[] data) {
    byte[] out = new byte[8 + data.length + (data.length & 1)];
    id(out, 0, id);
    p32(out, 4, data.length);
    System.arraycopy(data, 0, out, 8, data.length);
    return out;
  }

  static byte[] list(String type, byte[]... parts) {
    byte[] inner = cat(parts);
    byte[] out = new byte[12 + inner.length];
    id(out, 0, "LIST");
    p32(out, 4, 4 + inner.length);
    id(out, 8, type);
    System.arraycopy(inner, 0, out, 12, inner.length);
    return out;
  }

  static byte[] cat(byte[]... parts) {
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    for (byte[] p : parts) b.write(p, 0, p.length);
    return b.toByteArray();
  }

  /** A chunk's four-letter id (no room kept for an ending zero, as a name has). */
  static void id(byte[] d, int o, String s) {
    System.arraycopy(ascii(s), 0, d, o, 4);
  }

  /** A name in a field of `max` bytes, an ending zero kept. */
  static void str(byte[] d, int o, String s, int max) {
    byte[] b = ascii(s);
    System.arraycopy(b, 0, d, o, Math.min(b.length, max - 1));
  }

  static void p16(byte[] d, int o, int v) {
    d[o] = (byte) v;
    d[o + 1] = (byte) (v >> 8);
  }

  static void p32(byte[] d, int o, int v) {
    d[o] = (byte) v;
    d[o + 1] = (byte) (v >> 8);
    d[o + 2] = (byte) (v >> 16);
    d[o + 3] = (byte) (v >> 24);
  }

  static void deleteDir(File f) {
    File[] in = f.listFiles();
    if (in != null) for (File c : in) deleteDir(c);
    f.delete();
  }
}
