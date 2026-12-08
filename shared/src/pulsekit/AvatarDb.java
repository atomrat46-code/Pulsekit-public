package pulsekit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The Avatar editor's own database (avatar-db/entries.txt, thumbnails in avatar-db/thumbs): each profile's avatar,
 * action and background texts, a thumbnail of each one's picture linked to the full-size original, its autosend
 * pictures' thumbnails, a favourite mark and its type. Only thumbnails are kept, never full-size pictures. Read and
 * written off the screen's thread by the editor (no ANR); Export zips it all, Import merges such a zip.
 */
public final class AvatarDb {
  private AvatarDb() {}

  public static final String TITLE = "Avatar browser / editor";
  public static final String FILE = "entries.txt", THUMBS = "thumbs", PROFILE_EXT = ".avatar.txt";
  public static final String[] KINDS = {"avatar", "action", "background"};

  /** Where it is (set by the app): <files>/sogni/avatar-db. */
  public static volatile File dir;

  /** One profile. Texts and thumbs by kind (avatar, action, background); `orig` the full-size pictures' paths. */
  public static final class Entry {
    public long id;
    public String name = "", type = "avatar";
    public boolean favourite;
    public final java.util.Map<String, String> text = new java.util.LinkedHashMap<String, String>(), thumb = new java.util.LinkedHashMap<String, String>(),
        orig = new java.util.LinkedHashMap<String, String>();
    /** Its autosend pictures: {thumb name, original path}. */
    public final List<String[]> autosend = new ArrayList<String[]>();

    public String get(String kind) {
      String t = this.text.get(kind);
      return t == null ? "" : t;
    }

    /** The first line of its avatar text (or action text), for a list. */
    public String said() {
      String t = this.get("avatar").trim();
      if (t.isEmpty()) t = this.get("action").trim();
      String first = t.isEmpty() ? "" : t.split("\n")[0].replaceAll("[*#]", "").trim();
      if (first.length() > 60) first = first.substring(0, 60) + "\u2026";
      return (this.favourite ? "\u2605 " : "") + (this.name.isEmpty() ? "(no name)" : this.name) + (first.isEmpty() ? "" : " \u00b7 " + first);
    }

    public Entry copy() {
      Entry e = new Entry();
      e.id = this.id;
      e.name = this.name;
      e.type = this.type;
      e.favourite = this.favourite;
      e.text.putAll(this.text);
      e.thumb.putAll(this.thumb);
      e.orig.putAll(this.orig);
      for (String[] a : this.autosend) e.autosend.add(a.clone());
      return e;
    }
  }

  static String esc(String v) {
    return v == null ? "" : v.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t");
  }

  /** The entries, in the order saved. */
  public static synchronized List<Entry> all() {
    List<Entry> out = new ArrayList<Entry>();
    if (dir == null) return out;
    File f = new File(dir, FILE);
    if (!f.isFile()) return out;
    try {
      return parse(new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
    } catch (Exception ex) {
      return out;
    }
  }

  static List<Entry> parse(String text) {
    List<Entry> out = new ArrayList<Entry>();
    Entry e = null;
    for (String raw : text.split("\n")) {
      int tab = raw.indexOf('\t');
      if (tab < 0) continue;
      String k = raw.substring(0, tab), v = BatchSave.unescape(raw.substring(tab + 1));
      if (k.equals("entry")) {
        e = new Entry();
        try {
          e.id = Long.parseLong(v.trim());
        } catch (NumberFormatException ex) {
          e.id = System.nanoTime();
        }
        out.add(e);
      } else if (e == null) continue;
      else if (k.equals("name")) e.name = v;
      else if (k.equals("type")) e.type = v;
      else if (k.equals("favourite")) e.favourite = v.equals("1");
      else if (k.startsWith("text.")) e.text.put(k.substring(5), v);
      else if (k.startsWith("thumb.")) e.thumb.put(k.substring(6), v);
      else if (k.startsWith("orig.")) e.orig.put(k.substring(5), v);
      else if (k.equals("autosend")) {
        String[] p = v.split("\u001f", -1);
        e.autosend.add(new String[] {p[0], p.length > 1 ? p[1] : ""});
      }
    }
    return out;
  }

  static String text(List<Entry> all) {
    StringBuilder sb = new StringBuilder();
    for (Entry e : all) {
      sb.append("entry\t").append(e.id).append('\n');
      sb.append("name\t").append(esc(e.name)).append('\n');
      sb.append("type\t").append(esc(e.type)).append('\n');
      if (e.favourite) sb.append("favourite\t1\n");
      for (java.util.Map.Entry<String, String> t : e.text.entrySet()) if (!t.getValue().isEmpty()) sb.append("text.").append(t.getKey()).append('\t').append(esc(t.getValue())).append('\n');
      for (java.util.Map.Entry<String, String> t : e.thumb.entrySet()) if (t.getValue() != null && !t.getValue().isEmpty()) sb.append("thumb.").append(t.getKey()).append('\t').append(esc(t.getValue())).append('\n');
      for (java.util.Map.Entry<String, String> t : e.orig.entrySet()) if (t.getValue() != null && !t.getValue().isEmpty()) sb.append("orig.").append(t.getKey()).append('\t').append(esc(t.getValue())).append('\n');
      for (String[] a : e.autosend) sb.append("autosend\t").append(esc(a[0] + "\u001f" + a[1])).append('\n');
    }
    return sb.toString();
  }

  static synchronized void write(List<Entry> all) throws java.io.IOException {
    dir.mkdirs();
    File f = new File(dir, FILE), tmp = new File(dir, FILE + ".tmp");
    java.nio.file.Files.write(tmp.toPath(), text(all).getBytes(StandardCharsets.UTF_8));
    if (!tmp.renameTo(f)) {
      java.nio.file.Files.write(f.toPath(), text(all).getBytes(StandardCharsets.UTF_8));
      tmp.delete();
    }
  }

  /** Save: the entry as it is now, over the one with its id, else a new one (an id given). Its copy. */
  public static synchronized Entry save(Entry e) throws java.io.IOException {
    if (dir == null) throw new java.io.IOException("the Avatar editor's database has no folder");
    List<Entry> all = all();
    Entry c = e.copy();
    if (c.id == 0) c.id = freshId(all);
    boolean found = false;
    for (int i = 0; i < all.size(); i++) if (all.get(i).id == c.id) {
      all.set(i, c);
      found = true;
    }
    if (!found) all.add(c);
    write(all);
    e.id = c.id;
    return c;
  }

  /** A new entry's id: the time now, past every id there (two saved in the same millisecond differ). */
  static long freshId(List<Entry> all) {
    long id = System.currentTimeMillis();
    for (Entry e : all) if (e.id >= id) id = e.id + 1;
    return id;
  }

  public static synchronized void delete(long id) throws java.io.IOException {
    List<Entry> all = all();
    for (java.util.Iterator<Entry> it = all.iterator(); it.hasNext();) {
      Entry e = it.next();
      if (e.id != id) continue;
      it.remove();
      for (String t : e.thumb.values()) new File(thumbs(), t).delete();
      for (String[] a : e.autosend) new File(thumbs(), a[0]).delete();
    }
    write(all);
  }

  // ---- Avatar_Randomizer's Avatar db (--to_avatar_db) ----

  public static final String TO_DB = "--to_avatar_db";
  /** The avatars written into the database, waiting for their rendered picture: entry id by the avatar's file name. */
  public static final java.util.Map<String, Long> WAITING = new java.util.concurrent.ConcurrentHashMap<String, Long>();
  /** A picture's thumbnail (JPEG, at most 256 pixels), made by the app (Android's own decoder); null: none made. */
  public static volatile java.util.function.Function<String, byte[]> thumbMaker;

  /** An avatar Avatar_Randomizer made, as a random avatar entry (named by its file, its text the avatar's); it then waits for its picture. */
  public static Entry addRandom(String fileName, String text) throws java.io.IOException {
    Entry e = new Entry();
    e.name = fileName.replaceAll("(?i)\\.txt$", "");
    e.type = "random_avatar";
    e.text.put("avatar", text == null ? "" : text.trim());
    save(e);
    WAITING.put(fileName, e.id);
    return e;
  }

  /**
   * Auto render made the avatar `label`'s picture (`local`: the file as made; `address`: where it was saved): its thumbnail into
   * the thumbs folder, the entry's avatar picture (linked to the original; the thumbnail stays when the original is gone). What
   * was done, or null when the avatar is not waiting.
   */
  public static String pictureMade(String label, String local, String address) {
    Long id = label == null ? null : WAITING.remove(label);
    if (id == null) return null;
    try {
      Entry e = get(id);
      if (e == null) return null;
      java.util.function.Function<String, byte[]> maker = thumbMaker;
      byte[] jpg = maker == null || local == null ? null : maker.apply(local);
      if (jpg == null) return "Avatar db: no thumbnail of " + new File(local == null ? "?" : local).getName();
      String orig = address != null && !address.isEmpty() ? address : local;
      e.thumb.put("avatar", keepThumb(orig, jpg));
      e.orig.put("avatar", orig);
      save(e);
      return "Avatar db: " + e.name + "'s picture added";
    } catch (Exception ex) {
      return "Avatar db: " + ex.getMessage();
    }
  }

  public static synchronized Entry get(long id) {
    for (Entry e : all()) if (e.id == id) return e;
    return null;
  }

  public static File thumbs() {
    return new File(dir, THUMBS);
  }

  /** A thumbnail's file (null: none, or not there). */
  public static File thumbFile(String name) {
    if (name == null || name.isEmpty() || dir == null) return null;
    File f = new File(thumbs(), name);
    return f.isFile() ? f : null;
  }

  /** A thumbnail's bytes kept as a new file in the thumbs folder; its name. */
  public static String keepThumb(String from, byte[] jpg) throws java.io.IOException {
    File t = thumbs();
    t.mkdirs();
    String stem = from == null ? "thumb" : new File(from).getName().replaceAll("\\.[A-Za-z0-9]{1,5}$", "").replaceAll("[^A-Za-z0-9 _.-]", "_");
    File f = new File(t, stem + "_thumb.jpg");
    for (int n = 1; f.exists(); n++) f = new File(t, stem + "_thumb(" + n + ").jpg");
    java.nio.file.Files.write(f.toPath(), jpg);
    return f.getName();
  }

  /** The entries matching `term` (in a name or a text; * and ? wildcards) of `type` ("all", "avatar", "action", "random_avatar", "favourites"). */
  public static List<Entry> search(String term, String type) {
    List<Entry> out = new ArrayList<Entry>();
    String t = term == null ? "" : term.trim().toLowerCase(java.util.Locale.ROOT);
    java.util.regex.Pattern p = t.isEmpty() ? null : java.util.regex.Pattern.compile(".*" + java.util.regex.Pattern.quote(t).replace("*", "\\E.*\\Q").replace("?", "\\E.\\Q") + ".*",
        java.util.regex.Pattern.DOTALL);
    for (Entry e : all()) {
      if (type != null && !type.equals("all")) {
        if (type.equals("favourites") ? !e.favourite : type.equals("action") ? e.get("action").trim().isEmpty() : !type.equals(e.type)) continue;
      }
      if (p != null) {
        String hay = (e.name + "\n" + e.get("avatar") + "\n" + e.get("action") + "\n" + e.get("background")).toLowerCase(java.util.Locale.ROOT);
        if (!p.matcher(hay).matches()) continue;
      }
      out.add(e);
    }
    return out;
  }

  /** Save as: the profile as a text of its own ("Avatar profile: name", then [Avatar], [Action], [Background]). */
  public static String profile(Entry e) {
    StringBuilder sb = new StringBuilder("Avatar profile: ").append(e.name).append('\n');
    sb.append("Type: ").append(e.type).append('\n');
    for (String k : KINDS) {
      String t = e.get(k).trim();
      if (t.isEmpty()) continue;
      sb.append('\n').append('[').append(Character.toUpperCase(k.charAt(0))).append(k.substring(1)).append("]\n").append(t).append('\n');
    }
    return sb.toString();
  }

  /** A profile's text read back (null: not one). */
  public static Entry readProfile(String text) {
    if (text == null || !text.startsWith("Avatar profile:")) return null;
    Entry e = new Entry();
    String kind = null;
    StringBuilder cur = new StringBuilder();
    for (String line : text.split("\r?\n", -1)) {
      if (kind == null && line.startsWith("Avatar profile:")) e.name = line.substring(15).trim();
      else if (kind == null && line.startsWith("Type:")) e.type = line.substring(5).trim();
      else if (line.matches("\\[(Avatar|Action|Background)\\]")) {
        if (kind != null) e.text.put(kind, cur.toString().trim());
        kind = line.substring(1, line.length() - 1).toLowerCase(java.util.Locale.ROOT);
        cur.setLength(0);
      } else if (kind != null) cur.append(line).append('\n');
    }
    if (kind != null) e.text.put(kind, cur.toString().trim());
    return e;
  }

  /** Export: the database and its thumbnails in a zip (no full-size pictures). */
  public static byte[] zip() throws java.io.IOException {
    java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
    java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(bytes);
    try {
      z.putNextEntry(new java.util.zip.ZipEntry("avatar-db/" + FILE));
      z.write(text(all()).getBytes(StandardCharsets.UTF_8));
      z.closeEntry();
      File[] fs = dir == null ? null : thumbs().listFiles();
      if (fs != null) for (File f : fs) {
        if (!f.isFile()) continue;
        z.putNextEntry(new java.util.zip.ZipEntry("avatar-db/" + THUMBS + "/" + f.getName()));
        z.write(java.nio.file.Files.readAllBytes(f.toPath()));
        z.closeEntry();
      }
    } finally {
      z.close();
    }
    return bytes.toByteArray();
  }

  /** Import: such a zip merged in (an entry with the same id replaced, the others added); a profile file added. How many entries. */
  public static synchronized int unzip(java.io.InputStream in) throws java.io.IOException {
    java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(in);
    List<Entry> got = new ArrayList<Entry>();
    java.util.zip.ZipEntry ze;
    while ((ze = z.getNextEntry()) != null) {
      String n = ze.getName().replace('\\', '/');
      if (ze.isDirectory()) continue;
      java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      for (int r; (r = z.read(buf)) > 0;) b.write(buf, 0, r);
      if (n.endsWith("/" + FILE) || n.equals(FILE)) got.addAll(parse(new String(b.toByteArray(), StandardCharsets.UTF_8)));
      else if (n.contains("/" + THUMBS + "/")) {
        String name = n.substring(n.lastIndexOf('/') + 1);
        if (name.isEmpty() || name.contains("..")) continue;
        thumbs().mkdirs();
        java.nio.file.Files.write(new File(thumbs(), name).toPath(), b.toByteArray());
      } else if (n.endsWith(PROFILE_EXT)) {
        Entry e = readProfile(new String(b.toByteArray(), StandardCharsets.UTF_8));
        if (e != null) got.add(e);
      }
    }
    if (got.isEmpty()) return 0;
    List<Entry> all = all();
    for (Entry e : got) {
      if (e.id == 0) e.id = freshId(all);
      boolean found = false;
      for (int i = 0; i < all.size(); i++) if (all.get(i).id == e.id) {
        all.set(i, e);
        found = true;
      }
      if (!found) all.add(e);
    }
    write(all);
    return got.size();
  }
}
