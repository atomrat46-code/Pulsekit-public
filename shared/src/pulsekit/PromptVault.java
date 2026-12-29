package pulsekit;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * AES-GCM prompt database, the same on the phone and the desktop. The file on disk is ciphertext;
 * the key comes from the platform (keys): the Android keystore on the phone, a key file readable
 * only by the user on the desktop.
 */
public final class PromptVault {
  /** Where the library's AES key comes from: set by the app at start. */
  public interface Keys {
    SecretKey key() throws Exception;
  }

  public static volatile Keys keys;

  public static final class Category {
    public long id;
    public long parentId;
    public String name;
  }

  public static final class Prompt {
    public long id;
    public long categoryId;
    public String title;
    public long created;
    /** Its tags, ";" between (Tag 1–3 in Save prompt): "beach;night". */
    public String tags = "";
  }

  public static final class Version {
    public long id;
    public long promptId;
    public String description;
    public String body;
    public String ref1Name;
    public byte[] ref1;
    public String ref2Name;
    public byte[] ref2;
    public String resultName;
    public byte[] result;
    public String model;
    public String codeType;
    public String resultText;
    public long created;
    public boolean finalVersion;
    /**
     * A large file (BLOB_MIN or more) is kept in its own encrypted file and read only when asked
     * for (PromptVault.fileBytes): its name and size here, and its byte[] field above is empty.
     */
    String ref1Blob, ref2Blob, resultBlob;
    int ref1Size, ref2Size, resultSize;
  }

  /**
   * A Sogni program's saved Params (its "section": Params > Save; Browse sections loads it): the
   * program and its text rows as a definitions file has them (ParamDefs: "Prompt: ...", "Loras: ...").
   */
  public static final class SogniSection {
    public long id;
    public String app;
    public String text;
    public long created;
    /** Browse sections' marks: a favourite (★) and a final one (F). */
    public boolean favourite, fin;
    /** The group it was added to (Add to group…), or "" for the one its prompt's start makes. */
    public String group = "";
    /** Section Collection's Edit name: its name and description ("" when it has none). */
    public String name = "", note = "";
    /** Its entries' key's fingerprint (findSogniSection), and the text it was made of (a changed text: made again). */
    transient String keyFp, keyOf;
    /** As a Background or Action table's row: its prompt's fingerprint, and the text it was made of. */
    transient String partFp, partOf;
    /** Its row's label (SogniSections.label), and the text it was made of. */
    transient String rowLabel, rowOf;
  }

  /** A group of a Sogni program's sections (Section Collection's Add new): kept even while it has no sections. */
  public static final class SectionGroup {
    public String app = "", name = "", note = "";
  }

  private static final int MAGIC = 0x504B4442;
  private static final byte[] FILE_MAGIC = new byte[] {'P', 'K', 'V', '1'};
  /**
   * Sealed in chunks: a data key of its own (sealed by the keystore's key), then the data in CHUNK pieces, each AES-GCM with
   * its own IV, its number and whether it is the last as its associated data (a piece missing, moved or cut off is found).
   */
  /** Sections read twice under one id (a reload's doubling), left out; the next save writes the library without them. */
  public int droppedSections;
  private static final byte[] FILE_MAGIC2 = new byte[] {'P', 'K', 'V', '2'};
  static final int CHUNK = 1 << 20;
  private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();

  private static boolean starts(byte[] raw, byte[] magic) {
    if (raw == null || raw.length < magic.length) return false;
    for (int i = 0; i < magic.length; i++) if (raw[i] != magic[i]) return false;
    return true;
  }

  private static byte[] aad(long index, boolean last) {
    return java.nio.ByteBuffer.allocate(9).putLong(index).put((byte) (last ? 1 : 0)).array();
  }

  /** Writes FILE_MAGIC2, the sealed data key, then the chunks as they fill; close writes the last one. */
  static final class SealOut extends java.io.OutputStream {
    private final java.io.OutputStream to;
    private final javax.crypto.spec.SecretKeySpec dataKey;
    private final byte[] buf = new byte[CHUNK];
    private int n;
    private long index;
    private boolean closed;

    SealOut(java.io.OutputStream to) throws Exception {
      this.to = to;
      byte[] raw = new byte[32];
      RANDOM.nextBytes(raw);
      this.dataKey = new javax.crypto.spec.SecretKeySpec(raw, "AES");
      Cipher wrap = Cipher.getInstance("AES/GCM/NoPadding");
      wrap.init(Cipher.ENCRYPT_MODE, key());
      byte[] iv = wrap.getIV();
      byte[] sealed = wrap.doFinal(raw);
      java.util.Arrays.fill(raw, (byte) 0);
      DataOutputStream d = new DataOutputStream(to);
      d.write(FILE_MAGIC2);
      d.writeInt(iv.length);
      d.write(iv);
      d.writeInt(sealed.length);
      d.write(sealed);
      d.flush();
    }

    @Override
    public void write(int b) throws java.io.IOException {
      this.buf[this.n++] = (byte) b;
      if (this.n == CHUNK) this.chunk(false);
    }

    @Override
    public void write(byte[] b, int off, int len) throws java.io.IOException {
      while (len > 0) {
        int k = Math.min(len, CHUNK - this.n);
        System.arraycopy(b, off, this.buf, this.n, k);
        this.n += k;
        off += k;
        len -= k;
        if (this.n == CHUNK) this.chunk(false);
      }
    }

    private void chunk(boolean last) throws java.io.IOException {
      try {
        byte[] iv = new byte[12];
        RANDOM.nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, this.dataKey, new GCMParameterSpec(128, iv));
        c.updateAAD(aad(this.index, last));
        byte[] body = c.doFinal(this.buf, 0, this.n);
        DataOutputStream d = new DataOutputStream(this.to);
        d.writeInt(body.length);
        d.write(iv);
        d.write(body);
        d.flush();
        this.index++;
        this.n = 0;
      } catch (java.io.IOException ex) {
        throw ex;
      } catch (Exception ex) {
        throw new java.io.IOException("Could not encrypt the database: " + ex.getMessage(), ex);
      }
    }

    @Override
    public void close() throws java.io.IOException {
      if (this.closed) return;
      this.closed = true;
      this.chunk(true);
      this.to.close();
    }
  }

  /** The data of FILE_MAGIC2's chunks in `in` (from its start): counted first, then opened into one array of its size. */
  static byte[] openSealed(java.nio.ByteBuffer in) throws Exception {
    in.position(FILE_MAGIC2.length);
    byte[] iv = new byte[in.getInt()];
    in.get(iv);
    byte[] sealed = new byte[in.getInt()];
    in.get(sealed);
    Cipher unwrap = Cipher.getInstance("AES/GCM/NoPadding");
    unwrap.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
    byte[] raw = unwrap.doFinal(sealed);
    javax.crypto.spec.SecretKeySpec dataKey = new javax.crypto.spec.SecretKeySpec(raw, "AES");
    java.util.Arrays.fill(raw, (byte) 0);
    int start = in.position();
    long total = 0;
    while (in.remaining() >= 4) {
      int len = in.getInt();
      if (len < 16 || in.remaining() < 12 + len) throw new IllegalStateException("Prompt database is damaged");
      in.position(in.position() + 12 + len);
      total += len - 16;
    }
    if (in.remaining() != 0 || total > Integer.MAX_VALUE - 8) throw new IllegalStateException("Prompt database is damaged");
    byte[] out = new byte[(int) total];
    in.position(start);
    int at = 0;
    long index = 0;
    while (in.remaining() > 0) {
      int len = in.getInt();
      byte[] civ = new byte[12];
      in.get(civ);
      boolean last = in.remaining() == len;
      Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
      c.init(Cipher.DECRYPT_MODE, dataKey, new GCMParameterSpec(128, civ));
      c.updateAAD(aad(index, last));
      java.nio.ByteBuffer body = in.slice();
      body.limit(len);
      at += c.doFinal(body, java.nio.ByteBuffer.wrap(out, at, out.length - at));
      in.position(in.position() + len);
      index++;
    }
    if (index == 0 || at != out.length) throw new IllegalStateException("Prompt database is damaged");
    return out;
  }

  /** The library file opened when sealed in chunks (mapped, not read into memory first); null when it is in another format. */
  static byte[] sealedFile(File f) throws Exception {
    java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r");
    try {
      byte[] head = new byte[FILE_MAGIC2.length];
      if (raf.length() < head.length) return null;
      raf.readFully(head);
      if (!starts(head, FILE_MAGIC2)) return null;
      java.nio.MappedByteBuffer map = raf.getChannel().map(java.nio.channels.FileChannel.MapMode.READ_ONLY, 0, raf.length());
      return openSealed(map);
    } finally {
      raf.close();
    }
  }
  private static final int MAX_BYTES = 128 * 1024 * 1024;

  private final File file;
  private final List<Category> categories = new ArrayList<Category>();
  private final List<Prompt> prompts = new ArrayList<Prompt>();
  private final List<Version> versions = new ArrayList<Version>();
  private final List<LibraryFile> library = new ArrayList<LibraryFile>();
  private final List<SogniSection> sogniSections = new ArrayList<SogniSection>();
  /**
   * The sections live in a file of their own beside the library (<library>.sections): read only when they are first needed,
   * written only when they changed. False until then (an older library's sections, in the library itself: true at once).
   */
  private boolean sectionsLoaded;
  /** The sections' fingerprint when last read or written (Long.MIN_VALUE: to be written). */
  private long sectionsHash = Long.MIN_VALUE;
  /** The sections file's time when this copy last read or wrote it. */
  private long sectionsStamp;
  /** The tests: sections file writes and reads so far. */
  public static volatile int sectionWrites, sectionReads;
  /** The sections file's name after the library's. */
  static final String SECTIONS_EXT = ".sections";
  private static final int SECTIONS_MAGIC = 0x504B5353;
  private final List<SectionGroup> sectionGroups = new ArrayList<SectionGroup>();
  /** The Background and Action tables (SogniChat's Process backgrounds only and Process actions): their texts, apart from the groups. */
  private final List<PartRow> partRows = new ArrayList<PartRow>();
  /** The collections (MediaCollections: containers and their links), as their text. */
  private String collections = "";
  private long nextId = 1;

  /**
   * The one library in memory: the Prompts page, PyJav (saved sheets, MidiDrumGen output), Browse
   * DB and File > Import all use it, so a save from one never writes back an older copy over what
   * another stored. Read again only when the file changed on disk since this copy last wrote or
   * read it.
   */
  private static volatile PromptVault shared;
  /** The file's time when this copy last read or wrote it; 0 before. */
  private long stamp;

  private PromptVault(File file) {
    this.file = file;
    this.plain = PLAIN_NAME.equals(file.getName());
  }

  /**
   * The library in `dir` when it is already in memory and up to date, else null: open() would have
   * to read and decrypt the file, slow for a large library (videos kept in it). Never waits.
   */
  /** Counts the library's saves (and reloads from disk): a gallery shown with an older count is out of date. */
  public static volatile long changes;

  public static PromptVault ready(File dir) {
    PromptVault v = shared;
    File at = fileIn(dir);
    if (v == null || !v.file.getAbsolutePath().equals(at.getAbsolutePath())) return null;
    if (v.stale(at)) return null;
    return v;
  }

  /** The library kept in `dir` (the app's files folder on the phone, ~/.pulsekit on the desktop). */
  public static synchronized PromptVault open(File dir) throws Exception {
    File at = fileIn(dir);
    if (shared != null && shared.file.getAbsolutePath().equals(at.getAbsolutePath())) {
      if (shared.stale(at)) shared.reload();
      return shared;
    }
    PromptVault vault = new PromptVault(at);
    vault.load();
    shared = vault;
    return vault;
  }

  /** Changed on disk since this copy read or wrote it: the library, or its sections file (once read). */
  private boolean stale(File at) {
    if (at.isFile() ? at.lastModified() != stamp : stamp != 0) return true;
    if (!sectionsLoaded) return false;
    File sf = sectionsFile();
    return sf.isFile() ? sf.lastModified() != sectionsStamp : sectionsStamp != 0;
  }

  /** The sections file (<library>.sections). */
  File sectionsFile() {
    return new File(file.getParentFile(), file.getName() + SECTIONS_EXT);
  }

  /** The sections read from their file when not yet (none there: none); a file that cannot be read throws, nothing written over it. */
  private synchronized void ensureSections() {
    if (sectionsLoaded) return;
    File sf = sectionsFile();
    if (sf.isFile() && sf.length() > 0) {
      begin("Opening the sections");
      try {
        byte[] data = sealedFile(sf);
        if (data == null) data = unseal(readAll(sf));
        readSections(data);
        sectionsStamp = sf.lastModified();
        sectionReads++;
      } catch (RuntimeException ex) {
        sogniSections.clear();
        throw ex;
      } catch (Exception ex) {
        sogniSections.clear();
        throw new IllegalStateException("The sections file could not be read: " + ex.getMessage(), ex);
      } finally {
        end();
      }
    }
    sectionsLoaded = true;
    sectionsHash = droppedSections > 0 ? Long.MIN_VALUE : sectionsHash();
    if (sogniSections.size() > 2000) {
      Thread warm = new Thread(this::warmKeys, "pulsekit-section-keys");
      warm.setDaemon(true);
      warm.setPriority(Thread.MIN_PRIORITY);
      warm.start();
    }
  }

  /** The sections as they are now, in one number (a save writes their file only when it changed). */
  private long sectionsHash() {
    long h = 1125899906842597L;
    for (SogniSection sec : sogniSections) {
      h = 31 * h + sec.id;
      h = 31 * h + (sec.app == null ? 0 : sec.app.hashCode());
      h = 31 * h + (sec.text == null ? 0 : sec.text.hashCode());
      h = 31 * h + sec.created;
      h = 31 * h + (sec.favourite ? 1 : 0) + (sec.fin ? 2 : 0);
      h = 31 * h + (sec.group == null ? 0 : sec.group.hashCode());
      h = 31 * h + (sec.name == null ? 0 : sec.name.hashCode());
      h = 31 * h + (sec.note == null ? 0 : sec.note.hashCode());
    }
    return h == Long.MIN_VALUE ? h + 1 : h;
  }

  /** The sections file's content: its rows (each text once), then their marks and groups, then their names and descriptions. */
  private void writeSections(DataOutputStream out, List<SogniSection> secs) throws Exception {
    out.writeInt(secs.size());
    java.util.Map<String, Integer> textAt = new java.util.HashMap<String, Integer>();
    List<String> texts = new ArrayList<String>();
    for (SogniSection sec : secs) {
      String t = sec.text == null ? "" : sec.text;
      if (!textAt.containsKey(t)) {
        textAt.put(t, texts.size());
        texts.add(t);
      }
    }
    out.writeInt(texts.size());
    for (String t : texts) writeUtf(out, t);
    for (SogniSection sec : secs) {
      out.writeLong(sec.id);
      writeUtf(out, sec.app);
      out.writeInt(textAt.get(sec.text == null ? "" : sec.text));
      out.writeLong(sec.created);
    }
  }

  private void writeSectionMarks(DataOutputStream out, List<SogniSection> secs) throws Exception {
    int marked = 0;
    for (SogniSection sec : secs) if (marked(sec)) marked++;
    out.writeInt(marked);
    for (SogniSection sec : secs) {
      if (!marked(sec)) continue;
      out.writeLong(sec.id);
      out.writeInt((sec.favourite ? 1 : 0) | (sec.fin ? 2 : 0));
      writeUtf(out, sec.group == null ? "" : sec.group);
    }
    int named = 0;
    for (SogniSection sec : secs) if (!empty(sec.name) || !empty(sec.note)) named++;
    out.writeInt(named);
    for (SogniSection sec : secs) {
      if (empty(sec.name) && empty(sec.note)) continue;
      out.writeLong(sec.id);
      writeUtf(out, sec.name == null ? "" : sec.name);
      writeUtf(out, sec.note == null ? "" : sec.note);
    }
  }

  /** The sections file written (as the library is: sealed in chunks, or unencrypted), then put in place of the old one. */
  private void writeSectionsFile() throws Exception {
    File sf = sectionsFile();
    File tmp = new File(sf.getParentFile(), sf.getName() + ".tmp");
    java.io.OutputStream fileOut = new java.io.BufferedOutputStream(new FileOutputStream(tmp), 1 << 16);
    java.io.OutputStream sink;
    try {
      if (plain) {
        fileOut.write(PLAIN_MAGIC);
        sink = fileOut;
      } else sink = new SealOut(fileOut);
    } catch (Exception ex) {
      fileOut.close();
      tmp.delete();
      throw ex;
    }
    DataOutputStream out = new DataOutputStream(new java.io.BufferedOutputStream(sink, 1 << 16));
    try {
      out.writeInt(SECTIONS_MAGIC);
      out.writeInt(1);
      writeSections(out, sogniSections);
      writeSectionMarks(out, sogniSections);
    } catch (Exception ex) {
      try {
        out.close();
      } catch (Exception ignored) {
        // as far as it got
      }
      tmp.delete();
      throw ex;
    }
    out.close();
    if (sf.exists() && !sf.delete()) throw new IllegalStateException("Could not replace the sections file");
    if (!tmp.renameTo(sf)) throw new IllegalStateException("Could not store the sections file");
    sectionsStamp = sf.lastModified();
    sectionWrites++;
  }

  /** The sections file's content read into the sections. */
  private void readSections(byte[] plainData) throws Exception {
    DataInputStream data = new DataInputStream(new ByteArrayInputStream(plainData));
    if (data.readInt() != SECTIONS_MAGIC) throw new IllegalStateException("The sections file is damaged");
    int version = data.readInt();
    if (version < 1 || version > 1) throw new IllegalStateException("The sections file is from a newer app");
    int nsec = data.readInt();
    String[] texts = new String[data.readInt()];
    for (int i = 0; i < texts.length; i++) texts[i] = readUtf(data);
    java.util.Set<Long> seen = new java.util.HashSet<Long>();
    java.util.Map<String, String> apps = new java.util.HashMap<String, String>();
    java.util.Map<Long, SogniSection> byId = new java.util.HashMap<Long, SogniSection>();
    for (int i = 0; i < nsec; i++) {
      SogniSection sec = new SogniSection();
      sec.id = data.readLong();
      String app = readUtf(data);
      String had = apps.get(app);
      if (had == null) apps.put(app, had = app);
      sec.app = had;
      int at = data.readInt();
      sec.text = at >= 0 && at < texts.length ? texts[at] : "";
      sec.created = data.readLong();
      if (seen.add(sec.id)) {
        sogniSections.add(sec);
        byId.put(sec.id, sec);
      } else droppedSections++;
    }
    int nmarks = data.readInt();
    for (int i = 0; i < nmarks; i++) {
      long id = data.readLong();
      int m = data.readInt();
      String group = readUtf(data);
      SogniSection sec = byId.get(id);
      if (sec != null) {
        sec.favourite = (m & 1) != 0;
        sec.fin = (m & 2) != 0;
        sec.group = group;
      }
    }
    int nnamed = data.readInt();
    for (int i = 0; i < nnamed; i++) {
      long id = data.readLong();
      String name = readUtf(data);
      String note = readUtf(data);
      SogniSection sec = byId.get(id);
      if (sec != null) {
        sec.name = name;
        sec.note = note;
      }
    }
  }

  private void load() throws Exception {
    begin("Opening the encrypted database");
    try {
      if (file.isFile()) read();
      if (categories.isEmpty()) seed();
      ensure("Image");
      ensure("video");
    } finally {
      end();
    }
    // The sections' keys made now, off the screen's thread (Params' star compares with every section).
    if (sogniSections.size() > 2000) {
      Thread warm = new Thread(this::warmKeys, "pulsekit-section-keys");
      warm.setDaemon(true);
      warm.setPriority(Thread.MIN_PRIORITY);
      warm.start();
    }
  }

  private static final java.util.concurrent.atomic.AtomicInteger BUSY = new java.util.concurrent.atomic.AtomicInteger();
  private static volatile long busySince;
  private static volatile String busyWhat = "";

  /**
   * Set on a thread that reads files for thumbnails in the background (the galleries, Browse DB):
   * its reads are not "Processing DB" (one after another for minutes, the notice kept coming back).
   */
  private static final ThreadLocal<Boolean> QUIET = new ThreadLocal<Boolean>();

  public static void quiet(boolean on) {
    if (on) QUIET.set(Boolean.TRUE);
    else QUIET.remove();
  }

  /** When the library became busy (0: it is not), so a notice is given once for each time. */
  public static long busySince() {
    return busySince;
  }

  private static boolean quietRead() {
    return QUIET.get() != null;
  }

  private static void begin(String what) {
    if (BUSY.getAndIncrement() == 0) {
      busyWhat = what;
      busySince = System.currentTimeMillis();
    }
  }

  private static void end() {
    if (BUSY.decrementAndGet() <= 0) {
      BUSY.set(0);
      busySince = 0;
    }
  }

  /**
   * What the library is doing for longer than `ms` milliseconds ("Saving the encrypted database"),
   * or null: the apps show "Processing DB, please wait" while it lasts. Never waits.
   */
  public static String busy(long ms) {
    long since = busySince;
    if (since == 0 || System.currentTimeMillis() - since < ms) return null;
    return busyWhat;
  }

  /** Reads the file again into this same library (it changed on disk). */
  private synchronized void reload() throws Exception {
    changes++;
    edits++;
    lastBlob = null;
    lastBlobBytes = null;
    categories.clear();
    prompts.clear();
    versions.clear();
    library.clear();
    // (The sections and groups too: kept, each reload added the file's sections again, the library doubling.)
    sogniSections.clear();
    sectionsLoaded = false;
    sectionsHash = Long.MIN_VALUE;
    sectionsStamp = 0;
    droppedSections = 0;
    sectionGroups.clear();
    partRows.clear();
    collections = "";
    nextId = 1;
    stamp = 0;
    load();
  }

  public synchronized List<Category> categories() {
    return new ArrayList<Category>(categories);
  }

  public synchronized List<Category> mains() {
    List<Category> out = new ArrayList<Category>();
    for (int i = 0; i < categories.size(); i++) {
      if (categories.get(i).parentId == 0) out.add(categories.get(i));
    }
    return out;
  }

  public synchronized List<Category> children(long parentId) {
    List<Category> out = new ArrayList<Category>();
    for (int i = 0; i < categories.size(); i++) {
      if (categories.get(i).parentId == parentId) out.add(categories.get(i));
    }
    return out;
  }

  /** The main category above `id` (subcategories nest: up through each parent). */
  public synchronized long mainOf(long id) {
    Category category = category(id);
    if (category == null) return 0;
    for (int depth = 0; category.parentId != 0 && depth < 32; depth++) {
      Category parent = category(category.parentId);
      if (parent == null) break;
      category = parent;
    }
    return category.id;
  }

  /** Subcategories nest this many levels under a main category at most. */
  public static final int MAX_DEPTH = 5;

  /** The categories from the main one down to `id` (empty when it is gone). */
  public synchronized List<Category> pathTo(long id) {
    List<Category> out = new ArrayList<Category>();
    Category c = category(id);
    for (int depth = 0; c != null && depth < 32; depth++) {
      out.add(0, c);
      c = c.parentId == 0 ? null : category(c.parentId);
    }
    return out;
  }

  /** How deep `id` is: 0 for a main category, 1 for its subcategories... */
  public synchronized int depth(long id) {
    return Math.max(0, pathTo(id).size() - 1);
  }

  /** Every category under `id`, each before its own subcategories. */
  public synchronized List<Category> descendants(long id) {
    List<Category> out = new ArrayList<Category>();
    for (Category c : children(id)) {
      out.add(c);
      if (c.id != id) out.addAll(descendants(c.id));
    }
    return out;
  }

  /** "Video / Clips / Night": the category's place from its main category. */
  public synchronized String pathName(long id) {
    StringBuilder sb = new StringBuilder();
    for (Category c : pathTo(id)) sb.append(sb.length() == 0 ? "" : " / ").append(c.name);
    return sb.toString();
  }

  /** Every prompt, in every category. */
  public synchronized List<Prompt> allPrompts() {
    return new ArrayList<Prompt>(prompts);
  }

  public synchronized List<Prompt> prompts(long categoryId) {
    List<Prompt> out = new ArrayList<Prompt>();
    for (int i = 0; i < prompts.size(); i++) {
      Prompt prompt = prompts.get(i);
      if (prompt.categoryId == categoryId) out.add(prompt);
    }
    return out;
  }

  public static final class StoredFile {
    public long versionId;
    public int which;
    public String name;
    public String promptTitle;
    public int size;
    /** When it was kept (its prompt version's date, or when it was imported; ms); 0 unknown. */
    public long created;
    /** How many prompts (and imported files) use this same file: it is listed once, kept once. */
    public int uses = 1;
    /** Kept in separate storage (a large import, unencrypted beside the library, linked to it). */
    public boolean linked;
    String key;

    /** When it was kept, "2026-10-18 14:05"; "" when not known (imported before dates were kept). */
    public String when() {
      return created <= 0 ? "" : new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.ROOT).format(new java.util.Date(created));
    }

    /** The prompt's title, with how many more use the file: "Sunset +2". */
    public String shownTitle() {
      String t = promptTitle == null ? "" : promptTitle;
      return uses > 1 ? t + " +" + (uses - 1) : t;
    }
  }

  /**
   * The reference files, newest first. The same file (same name and contents) used by several
   * prompts or versions is one row, under the newest prompt using it ("Sunset +2"): it is also
   * kept once on disk (a large file is stored by its contents).
   */
  public synchronized List<StoredFile> referenceFiles() {
    List<StoredFile> out = new ArrayList<StoredFile>();
    for (int i = library.size() - 1; i >= 0; i--) if (library.get(i).which == 1 || library.get(i).which == 2) addLibrary(out, library.get(i));
    for (int i = versions.size() - 1; i >= 0; i--) {
      Version version = versions.get(i);
      addStored(out, version, 1);
      addStored(out, version, 2);
    }
    newestFirst(out);
    List<StoredFile> once = new ArrayList<StoredFile>();
    java.util.Map<String, StoredFile> seen = new java.util.HashMap<String, StoredFile>();
    java.util.Map<String, java.util.Set<String>> titles = new java.util.HashMap<String, java.util.Set<String>>();
    for (int i = 0; i < out.size(); i++) {
      StoredFile row = out.get(i);
      String k = row.name.toLowerCase(java.util.Locale.ROOT) + "\u0000" + row.size + "\u0000" + contentKey(row);
      StoredFile have = seen.get(k);
      if (have == null) {
        seen.put(k, row);
        java.util.Set<String> t = new java.util.HashSet<String>();
        t.add(row.promptTitle);
        titles.put(k, t);
        once.add(row);
        continue;
      }
      if (titles.get(k).add(row.promptTitle)) have.uses++;
    }
    return once;
  }

  /** What a listed file holds: its kept file's name (named by its contents), or a digest of its bytes. */
  private String contentKey(StoredFile row) {
    if (row.key != null) return row.key;
    String blob = null;
    byte[] bytes = null;
    Version version = version(row.versionId);
    if (version != null) {
      blob = row.which == 1 ? version.ref1Blob : row.which == 2 ? version.ref2Blob : version.resultBlob;
      if (blob == null) bytes = row.which == 1 ? version.ref1 : row.which == 2 ? version.ref2 : version.result;
    } else {
      LibraryFile image = libraryFile(row.versionId);
      if (image != null) {
        blob = image.blob;
        if (blob == null) bytes = image.bytes;
      }
    }
    if (blob != null) {
      // prompts-blob-<hash>.dat and its unencrypted twin hold the same contents.
      row.key = blob.replaceAll("^.*-([0-9a-f]{24})\\.dat$", "$1");
      return row.key;
    }
    try {
      java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
      byte[] d = md.digest(bytes == null ? new byte[0] : bytes);
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < 12; i++) sb.append(String.format("%02x", d[i] & 0xff));
      row.key = sb.toString();
    } catch (Exception ex) {
      row.key = String.valueOf(row.versionId) + ":" + row.which;
    }
    return row.key;
  }

  public synchronized List<StoredFile> resultFiles() {
    List<StoredFile> out = new ArrayList<StoredFile>();
    // Files imported as result files (File > Import as Result file) first, newest first.
    for (int i = library.size() - 1; i >= 0; i--) if (library.get(i).which == 3) addLibrary(out, library.get(i));
    for (int i = versions.size() - 1; i >= 0; i--) addStored(out, versions.get(i), 3);
    newestFirst(out);
    return out;
  }

  /** Newest first: imported files and prompt versions together (their ids count up as they are made). */
  private static void newestFirst(List<StoredFile> out) {
    java.util.Collections.sort(out, new java.util.Comparator<StoredFile>() {
      @Override
      public int compare(StoredFile a, StoredFile b) {
        return a.versionId == b.versionId ? 0 : a.versionId > b.versionId ? -1 : 1;
      }
    });
  }

  /** The kind of a prompt file kept in the library (a run's --saveprompt sheet): Prompt files on the Prompts page. */
  public static final int PROMPT_FILE = 4;

  /** The prompt files (the sheets runs saved with --saveprompt), newest first; `promptTitle` is the prompt and its version ("Smile v2"). */
  public synchronized List<StoredFile> promptFiles() {
    List<StoredFile> out = new ArrayList<StoredFile>();
    for (int i = library.size() - 1; i >= 0; i--) if (library.get(i).which == PROMPT_FILE) addLibrary(out, library.get(i));
    return out;
  }

  /**
   * The prompt version a prompt file belongs to, from its "Smile v2" (the prompt of that title with
   * at least that many versions, the newest such prompt first); null when there is none.
   */
  public synchronized Version versionOf(StoredFile f) {
    if (f == null || f.promptTitle == null) return null;
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*) v(\\d+)$").matcher(f.promptTitle.trim());
    if (!m.find()) return null;
    String title = m.group(1).trim();
    int n = Integer.parseInt(m.group(2));
    for (int i = prompts.size() - 1; i >= 0; i--) {
      Prompt p = prompts.get(i);
      if (p.title == null || !p.title.trim().equalsIgnoreCase(title)) continue;
      List<Version> rows = versions(p.id);
      if (n >= 1 && n <= rows.size()) return rows.get(rows.size() - n);
    }
    return null;
  }

  /**
   * A prompt sheet kept in the library instead of on disk, under Prompt files. `note` is its
   * prompt and version ("Smile v2"); a sheet of the same name and note is replaced.
   */
  public synchronized long addPromptFile(String name, byte[] bytes, String note) throws Exception {
    if (bytes == null || bytes.length == 0) throw new IllegalArgumentException("That prompt file is empty");
    if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("File is too large (max 128 MB)");
    String clean = fileTitle(name);
    if (clean.length() == 0) clean = "prompt.prompt";
    String label = note == null ? "" : note.replace('\n', ' ').replace('\r', ' ').trim();
    for (int i = 0; i < library.size(); i++) {
      LibraryFile have = library.get(i);
      if (have.which == PROMPT_FILE && clean.equalsIgnoreCase(have.name) && label.equals(have.note)) {
        have.bytes = copy(bytes);
        have.blob = null;
        save();
        return have.id;
      }
    }
    LibraryFile file = new LibraryFile();
    file.id = nextId++;
    file.created = System.currentTimeMillis();
    file.name = clean;
    file.bytes = copy(bytes);
    file.note = label;
    file.which = PROMPT_FILE;
    library.add(file);
    save();
    return file.id;
  }

  public synchronized byte[] fileBytes(long versionId, int which) {
    Version version = version(versionId);
    if (version != null) return bytesOf(version, which);
    LibraryFile image = libraryFile(versionId);
    if (image == null) return new byte[0];
    if (image.blob != null) return blobBytes(image.blob);
    return copy(image.bytes);
  }

  /** The version's file (1 reference file 1, 2 reference file 2, 3 result), a copy; empty when it has none. */
  public synchronized byte[] bytesOf(Version version, int which) {
    if (version == null) return new byte[0];
    String blob = which == 1 ? version.ref1Blob : which == 2 ? version.ref2Blob : version.resultBlob;
    if (blob != null) return blobBytes(blob);
    return copy(which == 1 ? version.ref1 : which == 2 ? version.ref2 : version.result);
  }

  /** Whether the library still has the file (a version's, or one kept on its own), without reading it. */
  public synchronized boolean hasFile(long versionId, int which) {
    Version version = version(versionId);
    if (version != null) return sizeOf(version, which) > 0;
    return libraryFile(versionId) != null;
  }

  /** The size of the version's file in bytes, without reading it (0 when it has none). */
  public synchronized int sizeOf(Version version, int which) {
    if (version == null) return 0;
    String blob = which == 1 ? version.ref1Blob : which == 2 ? version.ref2Blob : version.resultBlob;
    if (blob != null) return which == 1 ? version.ref1Size : which == 2 ? version.ref2Size : version.resultSize;
    byte[] bytes = which == 1 ? version.ref1 : which == 2 ? version.ref2 : version.result;
    return bytes == null ? 0 : bytes.length;
  }

  private void addStored(List<StoredFile> out, Version version, int which) {
    int size = sizeOf(version, which);
    if (size == 0) return;
    String name = which == 1 ? version.ref1Name : which == 2 ? version.ref2Name : version.resultName;
    if (name == null || name.length() == 0) name = "file";
    String title = titleOf(version.promptId);
    for (int i = 0; i < out.size(); i++) {
      StoredFile have = out.get(i);
      if (have.which == which && have.size == size && name.equals(have.name) && title.equals(have.promptTitle)) return;
    }
    StoredFile row = new StoredFile();
    row.versionId = version.id;
    row.which = which;
    row.name = name;
    row.promptTitle = title;
    row.size = size;
    row.created = version.created;
    out.add(row);
  }

  /** A still image kept in the encrypted database so it can be picked as a reference file. */
  public synchronized long addReferenceImage(String name, byte[] bytes, String note, int which) throws Exception {
    if (bytes == null || bytes.length == 0) throw new IllegalArgumentException("That frame is empty");
    if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("Frame is too large (max 128 MB)");
    String clean = fileTitle(name);
    if (clean.length() == 0) clean = "frame.jpg";
    String lower = clean.toLowerCase(java.util.Locale.US);
    if (!lower.endsWith(".jpg") && !lower.endsWith(".jpeg") && !lower.endsWith(".png")) clean = clean + ".jpg";
    String label = note == null ? "" : note.replace('\n', ' ').replace('\r', ' ').trim();
    if (label.length() == 0) label = "Frame";
    for (int i = 0; i < library.size(); i++) {
      LibraryFile have = library.get(i);
      if (have.name != null && have.name.equalsIgnoreCase(clean)) {
        have.bytes = copy(bytes);
        have.blob = null;
        have.note = label;
        have.which = which == 2 ? 2 : 1;
        save();
        return have.id;
      }
    }
    LibraryFile image = new LibraryFile();
    image.id = nextId++;
    image.created = System.currentTimeMillis();
    image.name = clean;
    image.bytes = copy(bytes);
    image.note = label;
    image.which = which == 2 ? 2 : 1;
    library.add(image);
    save();
    return image.id;
  }

  /**
   * A file kept on its own (File > Import as Ref file / Import as Result file), `which` 1 for a
   * reference file, 3 for a result file. Its name is kept as it is; a file of the same name and
   * kind is replaced. `note` shows where a prompt's title would.
   */
  public synchronized long addLibraryFile(String name, byte[] bytes, String note, int which) throws Exception {
    if (bytes == null || bytes.length == 0) throw new IllegalArgumentException("That file is empty");
    if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("File is too large (max 128 MB)");
    String clean = fileTitle(name);
    if (clean.length() == 0) clean = "file";
    int kind = which == 3 ? 3 : 1;
    String label = note == null ? "" : note.replace('\n', ' ').replace('\r', ' ').trim();
    for (int i = 0; i < library.size(); i++) {
      LibraryFile have = library.get(i);
      if (have.which == kind && have.name != null && have.name.equalsIgnoreCase(clean)) {
        have.bytes = copy(bytes);
        have.blob = null;
        have.note = label;
        save();
        return have.id;
      }
    }
    LibraryFile file = new LibraryFile();
    file.id = nextId++;
    file.created = System.currentTimeMillis();
    file.name = clean;
    file.bytes = copy(bytes);
    file.note = label;
    file.which = kind;
    library.add(file);
    save();
    return file.id;
  }

  /**
   * A large file (LINK_MIN or more) imported into separate storage: copied as it is (not
   * encrypted, never read whole into memory) beside the library as prompts-linked-<hash>.dat, and
   * the library links to it. Listed, tagged and grouped as any reference or result file.
   */
  public synchronized long addLinkedFile(String name, java.io.InputStream in, String note, int which) throws Exception {
    File dir = file.getParentFile();
    File tmp = new File(dir, LINKED_PREFIX + System.nanoTime() + ".tmp");
    java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
    long size = 0;
    FileOutputStream out = new FileOutputStream(tmp);
    try {
      byte[] buf = new byte[256 * 1024];
      for (int n; (n = in.read(buf)) > 0; ) {
        out.write(buf, 0, n);
        md.update(buf, 0, n);
        size += n;
        if (size > Integer.MAX_VALUE - 1024) throw new IllegalArgumentException("File is too large");
      }
    } catch (Exception ex) {
      out.close();
      tmp.delete();
      throw ex;
    } finally {
      out.close();
    }
    if (size == 0) {
      tmp.delete();
      throw new IllegalArgumentException("That file is empty");
    }
    byte[] d = md.digest();
    StringBuilder sb = new StringBuilder(LINKED_PREFIX);
    for (int i = 0; i < 12; i++) sb.append(String.format("%02x", d[i] & 0xff));
    String blobName = sb.append(".dat").toString();
    File kept = new File(dir, blobName);
    if (kept.isFile()) tmp.delete();
    else if (!tmp.renameTo(kept)) throw new IllegalStateException("Could not keep " + name);
    String clean = fileTitle(name);
    if (clean.length() == 0) clean = "file";
    int kind = which == 3 ? 3 : 1;
    String label = note == null ? "" : note.replace('\n', ' ').replace('\r', ' ').trim();
    LibraryFile f = null;
    for (int i = 0; i < library.size(); i++) {
      LibraryFile have = library.get(i);
      if (have.which == kind && have.name != null && have.name.equalsIgnoreCase(clean)) f = have;
    }
    if (f == null) {
      f = new LibraryFile();
      f.id = nextId++;
      f.created = System.currentTimeMillis();
      f.name = clean;
      f.which = kind;
      library.add(f);
    }
    f.bytes = new byte[0];
    f.blob = blobName;
    f.blobSize = (int) size;
    f.note = label;
    save();
    return f.id;
  }

  /** A linked file's place on disk (separate storage); null for any other file. */
  public synchronized File linkedFile(long id, int which) {
    if (version(id) != null) return null;
    LibraryFile f = libraryFile(id);
    if (f == null || f.blob == null || !f.blob.startsWith(LINKED_PREFIX)) return null;
    File at = new File(file.getParentFile(), f.blob);
    return at.isFile() ? at : null;
  }

  private void addLibrary(List<StoredFile> out, LibraryFile image) {
    if (image == null || image.size() == 0) return;
    String name = image.name == null || image.name.length() == 0 ? "frame.jpg" : image.name;
    String title = image.note == null || image.note.length() == 0 ? "Frame" : image.note;
    StoredFile row = new StoredFile();
    row.versionId = image.id;
    row.which = image.which == 2 || image.which == 3 || image.which == PROMPT_FILE ? image.which : 1;
    row.name = name;
    row.promptTitle = title;
    row.size = image.size();
    row.created = image.created;
    row.linked = image.blob != null && image.blob.startsWith(LINKED_PREFIX);
    out.add(row);
  }

  private LibraryFile libraryFile(long id) {
    for (int i = 0; i < library.size(); i++) {
      if (library.get(i).id == id) return library.get(i);
    }
    return null;
  }

  private static final class LibraryFile {
    long id;
    String name;
    byte[] bytes;
    String note;
    int which;
    /** Kept in its own file (see Version.ref1Blob): its name and size, and bytes is empty. */
    String blob;
    int blobSize;
    /** When it was added (ms); 0 for a file added before the library kept dates. */
    long created;

    int size() {
      return blob != null ? blobSize : bytes == null ? 0 : bytes.length;
    }
  }

  private String titleOf(long promptId) {
    Prompt prompt = prompt(promptId);
    if (prompt == null || prompt.title == null || prompt.title.length() == 0) return "Prompt";
    return prompt.title;
  }

  public synchronized Prompt prompt(long id) {
    for (int i = 0; i < prompts.size(); i++) {
      if (prompts.get(i).id == id) return prompts.get(i);
    }
    return null;
  }

  public synchronized Category category(long id) {
    for (int i = 0; i < categories.size(); i++) {
      if (categories.get(i).id == id) return categories.get(i);
    }
    return null;
  }

  public synchronized long addCategory(String name) throws Exception {
    String clean = clean(name);
    if (clean.length() == 0) throw new IllegalArgumentException("Name the category");
    Category category = new Category();
    category.id = nextId++;
    category.name = clean;
    category.parentId = 0;
    categories.add(category);
    save();
    return category.id;
  }

  /** A subcategory of `parentId` (a main category or a subcategory: they nest MAX_DEPTH deep). */
  public synchronized long addSubcategory(long parentId, String name) throws Exception {
    if (category(parentId) == null) throw new IllegalArgumentException("Pick a category");
    if (depth(parentId) >= MAX_DEPTH) throw new IllegalArgumentException("Subcategories go " + MAX_DEPTH + " levels deep at most");
    long main = parentId;
    String clean = clean(name);
    if (clean.length() == 0) throw new IllegalArgumentException("Name the subcategory");
    List<Category> kids = children(main);
    for (int i = 0; i < kids.size(); i++) {
      if (clean.equalsIgnoreCase(kids.get(i).name)) throw new IllegalArgumentException("That subcategory already exists");
    }
    Category category = new Category();
    category.id = nextId++;
    category.parentId = main;
    category.name = clean;
    categories.add(category);
    save();
    return category.id;
  }

  public synchronized long addPrompt(long categoryId, String title) throws Exception {
    if (category(categoryId) == null) throw new IllegalArgumentException("Pick a category");
    String clean = clean(title);
    if (clean.length() == 0) throw new IllegalArgumentException("Name the prompt");
    Prompt prompt = new Prompt();
    prompt.id = nextId++;
    prompt.categoryId = categoryId;
    prompt.title = clean;
    prompt.created = System.currentTimeMillis();
    prompts.add(prompt);
    save();
    return prompt.id;
  }

  public synchronized void setCategory(long promptId, long categoryId) throws Exception {
    Prompt prompt = prompt(promptId);
    if (prompt == null || category(categoryId) == null) return;
    prompt.categoryId = categoryId;
    save();
  }

  public synchronized List<Version> versions(long promptId) {
    List<Version> out = new ArrayList<Version>();
    for (int i = versions.size() - 1; i >= 0; i--) {
      if (versions.get(i).promptId == promptId) out.add(versions.get(i));
    }
    return out;
  }

  public synchronized Version version(long id) {
    for (int i = 0; i < versions.size(); i++) {
      if (versions.get(i).id == id) return versions.get(i);
    }
    return null;
  }

  public synchronized Version finalVersion(long promptId) {
    Version latest = null;
    for (int i = 0; i < versions.size(); i++) {
      Version version = versions.get(i);
      if (version.promptId != promptId) continue;
      if (version.finalVersion) return version;
      latest = version;
    }
    return latest;
  }

  /** Final version of the named prompt, or the version whose reference names match. */
  public synchronized Version selectedRefs(String title, String category, String ref1Name, String ref2Name) {
    String wantTitle = title == null ? "" : title.trim();
    String wantCat = category == null ? "" : category.trim();
    String n1 = ref1Name == null ? "" : ref1Name.trim();
    String n2 = ref2Name == null ? "" : ref2Name.trim();
    Prompt match = null;
    for (int i = 0; i < prompts.size(); i++) {
      Prompt prompt = prompts.get(i);
      String have = prompt.title == null ? "" : prompt.title.trim();
      if (wantTitle.length() > 0 && !wantTitle.equalsIgnoreCase(have)) continue;
      if (wantCat.length() > 0 && !categoryMatches(prompt, wantCat)) continue;
      match = prompt;
      break;
    }
    if (match == null && (n1.length() > 0 || n2.length() > 0)) {
      for (int i = versions.size() - 1; i >= 0; i--) {
        Version version = versions.get(i);
        if (n1.length() > 0 && n1.equals(version.ref1Name)) return version;
        if (n2.length() > 0 && n2.equals(version.ref2Name)) return version;
      }
    }
    if (match == null) return null;
    if (n1.length() > 0 || n2.length() > 0) {
      List<Version> rows = versions(match.id);
      for (int i = 0; i < rows.size(); i++) {
        Version version = rows.get(i);
        boolean ok1 = n1.length() == 0 || n1.equals(version.ref1Name);
        boolean ok2 = n2.length() == 0 || n2.equals(version.ref2Name);
        boolean has = sizeOf(version, 1) > 0 || sizeOf(version, 2) > 0;
        if (ok1 && ok2 && has) return version;
      }
    }
    return finalVersion(match.id);
  }

  private boolean categoryMatches(Prompt prompt, String want) {
    Category cat = category(prompt.categoryId);
    if (cat == null || cat.name == null) return false;
    if (want.equalsIgnoreCase(cat.name.trim())) return true;
    Category parent = category(cat.parentId);
    return parent != null && parent.name != null && want.equalsIgnoreCase(parent.name.trim());
  }

  public synchronized long addVersion(long promptId, String title, String description, String body, String model, String ref1Name, byte[] ref1, String ref2Name, byte[] ref2, String resultName, byte[] result, String codeType, String resultText) throws Exception {
    Prompt prompt = prompt(promptId);
    if (prompt == null) throw new IllegalArgumentException("That prompt is gone");
    String clean = clean(title);
    if (clean.length() == 0) throw new IllegalArgumentException("Name the prompt");
    if (ref1 != null && ref1.length > MAX_BYTES) throw new IllegalArgumentException("Reference file 1 is too large (max 128 MB)");
    if (ref2 != null && ref2.length > MAX_BYTES) throw new IllegalArgumentException("Reference file 2 is too large (max 128 MB)");
    if (result != null && result.length > MAX_BYTES) throw new IllegalArgumentException("Result file is too large (max 128 MB)");
    prompt.title = clean;
    Version version = new Version();
    version.id = nextId++;
    version.promptId = promptId;
    version.description = description == null ? "" : description;
    version.body = body == null ? "" : body;
    version.ref1Name = ref1Name == null ? "" : ref1Name;
    version.ref1 = copy(ref1);
    version.ref2Name = ref2Name == null ? "" : ref2Name;
    version.ref2 = copy(ref2);
    version.resultName = resultName == null ? "" : resultName;
    version.result = copy(result);
    version.model = model == null ? "" : model.replace('\n', ' ').replace('\r', ' ').trim();
    version.codeType = PromptRun.normalizeType(codeType);
    version.resultText = resultText == null ? "" : resultText;
    version.created = System.currentTimeMillis();
    version.finalVersion = versions(promptId).isEmpty();
    versions.add(version);
    save();
    return version.id;
  }

  /**
   * Save: the version's text, model, type and files replaced with these, in place (its number,
   * date and Final mark stay). A file the same as the one stored (name and bytes) is kept as it is.
   */
  public synchronized void updateVersion(long versionId, String title, String description, String body, String model, String ref1Name, byte[] ref1, String ref2Name, byte[] ref2, String resultName, byte[] result, String codeType, String resultText) throws Exception {
    Version version = version(versionId);
    if (version == null) throw new IllegalArgumentException("That version is gone");
    Prompt prompt = prompt(version.promptId);
    if (prompt == null) throw new IllegalArgumentException("That prompt is gone");
    String clean = clean(title);
    if (clean.length() == 0) throw new IllegalArgumentException("Name the prompt");
    if (ref1 != null && ref1.length > MAX_BYTES) throw new IllegalArgumentException("Reference file 1 is too large (max 128 MB)");
    if (ref2 != null && ref2.length > MAX_BYTES) throw new IllegalArgumentException("Reference file 2 is too large (max 128 MB)");
    if (result != null && result.length > MAX_BYTES) throw new IllegalArgumentException("Result file is too large (max 128 MB)");
    prompt.title = clean;
    version.description = description == null ? "" : description;
    version.body = body == null ? "" : body;
    version.model = model == null ? "" : model.replace('\n', ' ').replace('\r', ' ').trim();
    version.codeType = PromptRun.normalizeType(codeType);
    version.resultText = resultText == null ? "" : resultText;
    setFile(version, 1, ref1Name, ref1);
    setFile(version, 2, ref2Name, ref2);
    setFile(version, 3, resultName, result);
    save();
  }

  private void setFile(Version version, int which, String name, byte[] bytes) {
    String clean = name == null ? "" : name;
    String now = which == 1 ? version.ref1Name : which == 2 ? version.ref2Name : version.resultName;
    byte[] given = bytes == null ? new byte[0] : bytes;
    if (clean.equals(now) && java.util.Arrays.equals(given, bytesOf(version, which))) return;
    byte[] stored = copy(given);
    if (which == 1) {
      version.ref1Name = clean;
      version.ref1 = stored;
      version.ref1Blob = null;
    } else if (which == 2) {
      version.ref2Name = clean;
      version.ref2 = stored;
      version.ref2Blob = null;
    } else {
      version.resultName = clean;
      version.result = stored;
      version.resultBlob = null;
    }
  }

  public synchronized void putCodeType(long versionId, String codeType) throws Exception {
    Version version = version(versionId);
    if (version == null) return;
    version.codeType = PromptRun.normalizeType(codeType);
    save();
  }

  /** Stores pasted result text on the open version without starting another one. */
  public synchronized void putResultText(long versionId, String text) throws Exception {
    Version version = version(versionId);
    if (version == null) throw new IllegalArgumentException("Open a prompt first");
    String body = text == null ? "" : text;
    if (body.length() > 1000000) throw new IllegalArgumentException("Result text is too large");
    version.resultText = body;
    save();
  }

  /** Write one attached file into the encrypted database without starting another version. */
  public synchronized void putFile(long versionId, int which, String name, byte[] bytes) throws Exception {
    Version version = version(versionId);
    if (version == null) throw new IllegalArgumentException("Open a prompt first");
    if (bytes != null && bytes.length > MAX_BYTES) throw new IllegalArgumentException("File is too large (max 128 MB)");
    byte[] stored = copy(bytes);
    String clean = name == null ? "" : name;
    if (which == 1) {
      version.ref1Name = clean;
      version.ref1 = stored;
      version.ref1Blob = null;
    } else if (which == 2) {
      version.ref2Name = clean;
      version.ref2 = stored;
      version.ref2Blob = null;
    } else {
      version.resultName = clean;
      version.result = stored;
      version.resultBlob = null;
    }
    save();
  }

  private static byte[] copy(byte[] bytes) {
    if (bytes == null || bytes.length == 0) return new byte[0];
    byte[] out = new byte[bytes.length];
    System.arraycopy(bytes, 0, out, 0, bytes.length);
    return out;
  }

  public synchronized void renameCategory(long id, String name) throws Exception {
    Category category = category(id);
    if (category == null) throw new IllegalArgumentException("That category is gone");
    String clean = clean(name);
    if (clean.length() == 0) throw new IllegalArgumentException(category.parentId == 0 ? "Name the category" : "Name the subcategory");
    List<Category> peers = category.parentId == 0 ? mains() : children(category.parentId);
    for (int i = 0; i < peers.size(); i++) {
      Category peer = peers.get(i);
      if (peer.id != id && peer.name != null && clean.equalsIgnoreCase(peer.name)) {
        throw new IllegalArgumentException(category.parentId == 0 ? "That category already exists" : "That subcategory already exists");
      }
    }
    category.name = clean;
    save();
  }

  public synchronized void deleteCategory(long id) throws Exception {
    Category category = category(id);
    if (category == null) return;
    if (category.parentId == 0 && mains().size() <= 1) throw new IllegalArgumentException("Keep at least one category");
    List<Long> drop = new ArrayList<Long>();
    drop.add(Long.valueOf(id));
    // Its subcategories, and theirs, go with it.
    for (Category kid : descendants(id)) drop.add(Long.valueOf(kid.id));
    for (int i = categories.size() - 1; i >= 0; i--) {
      if (drop.contains(Long.valueOf(categories.get(i).id))) categories.remove(i);
    }
    List<Long> gone = new ArrayList<Long>();
    for (int i = prompts.size() - 1; i >= 0; i--) {
      if (drop.contains(Long.valueOf(prompts.get(i).categoryId))) {
        gone.add(Long.valueOf(prompts.get(i).id));
        prompts.remove(i);
      }
    }
    for (int i = versions.size() - 1; i >= 0; i--) {
      if (gone.contains(Long.valueOf(versions.get(i).promptId))) versions.remove(i);
    }
    save();
  }

  /** A prompt's tags (Tag 1–3 in Save prompt), in order. */
  public synchronized List<String> tags(long promptId) {
    Prompt prompt = prompt(promptId);
    List<String> out = new ArrayList<String>();
    if (prompt == null || prompt.tags == null) return out;
    for (String t : prompt.tags.split(";")) if (t.trim().length() > 0) out.add(t.trim());
    return out;
  }

  /** The prompt's tags, in place of those it had; they also join the tag list the Media browser uses. */
  public synchronized void setTags(long promptId, List<String> tags) throws Exception {
    Prompt prompt = prompt(promptId);
    if (prompt == null) throw new IllegalArgumentException("That prompt is gone");
    StringBuilder sb = new StringBuilder();
    List<String> seen = new ArrayList<String>();
    for (String typed : tags) {
      String t = MediaTags.cleanTag(typed);
      if (t.length() == 0 || seen.contains(t.toLowerCase(java.util.Locale.ROOT))) continue;
      seen.add(t.toLowerCase(java.util.Locale.ROOT));
      sb.append(sb.length() == 0 ? "" : ";").append(t);
    }
    if (sb.toString().equals(prompt.tags)) return;
    prompt.tags = sb.toString();
    save();
  }

  /** Every tag the library's prompts have, by name. */
  public synchronized List<String> allTags() {
    java.util.TreeSet<String> out = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
    for (Prompt p : prompts) if (p.tags != null) for (String t : p.tags.split(";")) if (t.trim().length() > 0) out.add(t.trim());
    return new ArrayList<String>(out);
  }

  public synchronized void renamePrompt(long id, String title) throws Exception {
    Prompt prompt = prompt(id);
    if (prompt == null) throw new IllegalArgumentException("That prompt is gone");
    String clean = clean(title);
    if (clean.length() == 0) throw new IllegalArgumentException("Name the prompt");
    prompt.title = clean;
    save();
  }

  public synchronized void deletePrompt(long id) throws Exception {
    for (int i = prompts.size() - 1; i >= 0; i--) {
      if (prompts.get(i).id == id) prompts.remove(i);
    }
    for (int i = versions.size() - 1; i >= 0; i--) {
      if (versions.get(i).promptId == id) versions.remove(i);
    }
    save();
  }

  /** Deletes one version of a prompt (File > Downloads: Delete with its prompt library entry); the prompt goes with its last version. */
  public synchronized void deleteVersion(long versionId) throws Exception {
    Version v = version(versionId);
    if (v == null) return;
    versions.remove(v);
    boolean left = false;
    for (Version o : versions) if (o.promptId == v.promptId) left = true;
    if (!left) {
      for (int i = prompts.size() - 1; i >= 0; i--) if (prompts.get(i).id == v.promptId) prompts.remove(i);
    }
    save();
  }

  public synchronized String renameFile(long versionId, int which, String name) throws Exception {
    String clean = fileTitle(name);
    if (clean.length() == 0) throw new IllegalArgumentException("Name the file");
    Version version = version(versionId);
    if (version == null) {
      LibraryFile image = libraryFile(versionId);
      if (image == null) throw new IllegalArgumentException("That file is gone");
      image.name = clean;
      save();
      return clean;
    }
    if (which == 1) version.ref1Name = clean;
    else if (which == 2) version.ref2Name = clean;
    else version.resultName = clean;
    save();
    return clean;
  }

  public synchronized void deleteFile(long versionId, int which) throws Exception {
    Version version = version(versionId);
    if (version == null) {
      for (int i = library.size() - 1; i >= 0; i--) {
        if (library.get(i).id == versionId) library.remove(i);
      }
      save();
      return;
    }
    if (which == 1) {
      version.ref1Name = "";
      version.ref1 = new byte[0];
      version.ref1Blob = null;
    } else if (which == 2) {
      version.ref2Name = "";
      version.ref2 = new byte[0];
      version.ref2Blob = null;
    } else {
      version.resultName = "";
      version.result = new byte[0];
      version.resultBlob = null;
    }
    save();
  }

  public static String fileTitle(String name) {
    String clean = name == null ? "" : name.replace('\n', ' ').replace('\r', ' ').trim();
    int slash = Math.max(clean.lastIndexOf('/'), clean.lastIndexOf('\\'));
    if (slash >= 0) clean = clean.substring(slash + 1).trim();
    return clean;
  }

  public synchronized void markFinal(long versionId) throws Exception {
    Version chosen = version(versionId);
    if (chosen == null) return;
    for (int i = 0; i < versions.size(); i++) {
      Version version = versions.get(i);
      if (version.promptId == chosen.promptId) version.finalVersion = version.id == versionId;
    }
    save();
  }

  private Version blank(long promptId) {
    Version version = new Version();
    version.id = nextId++;
    version.promptId = promptId;
    version.description = "";
    version.body = "";
    version.ref1Name = "";
    version.ref1 = new byte[0];
    version.ref2Name = "";
    version.ref2 = new byte[0];
    version.resultName = "";
    version.result = new byte[0];
    version.model = "";
    version.codeType = "";
    version.resultText = "";
    version.created = System.currentTimeMillis();
    return version;
  }

  private void seed() throws Exception {
    String[] names = {"General", "Writing", "Code", "Music", "Image", "video"};
    for (int i = 0; i < names.length; i++) {
      Category category = new Category();
      category.id = nextId++;
      category.name = names[i];
      categories.add(category);
    }
    save();
  }

  private void ensure(String name) throws Exception {
    for (int i = 0; i < categories.size(); i++) {
      String current = categories.get(i).name;
      if (current != null && current.equalsIgnoreCase(name)) return;
    }
    Category category = new Category();
    category.id = nextId++;
    category.name = name;
    categories.add(category);
    save();
  }

  /** holdSaves: saves wait until releaseSaves (many changes, one encrypted write: a folder's answers sent as sections). */
  private int held;
  private boolean dirty;

  public synchronized void holdSaves() {
    held++;
  }

  /** The hold ended: one save when something changed meanwhile. */
  public synchronized void releaseSaves() throws Exception {
    if (held > 0) held--;
    if (held == 0 && dirty) {
      dirty = false;
      save();
    }
  }

  /**
   * The sections let go of (memory short: Android's onTrimMemory), read again from their file when next asked. Only when nothing
   * of them is unsaved and they have a file of their own (a library holding its own sections keeps them). True when let go.
   * (A big program's 85000 sections held all the time: Pulsekit at 578 MB, closed by the phone's own memory killer.)
   */
  public synchronized boolean unloadSections() {
    if (!sectionsLoaded || held > 0 || dirty || !sectionsFile().isFile()) return false;
    if (sectionsHash == Long.MIN_VALUE || sectionsHash() != sectionsHash) return false;
    sogniSections.clear();
    sectionsLoaded = false;
    partIdx.clear();
    partIdxOf = null;
    partIdxEdits = -1;
    edits++;
    return true;
  }

  /** Each change counted (a save asked for, held or not): a screen's search kept while nothing changed. */
  public volatile int edits;

  private synchronized void save() throws Exception {
    edits++;
    if (held > 0) {
      dirty = true;
      return;
    }
    begin("Saving the encrypted database");
    try {
      write();
    } finally {
      end();
    }
  }

  /** The tests: encrypted writes so far. */
  public static volatile int writes;

  private void write() throws Exception {
    writes++;
    // The sections into their own file first, when they changed (then the library without them: a stop in between leaves the
    // library's own sections, which are read as the sections).
    if (sectionsLoaded) {
      long h = sectionsHash();
      if (h != sectionsHash || (!sogniSections.isEmpty() && !sectionsFile().isFile())) {
        writeSectionsFile();
        sectionsHash = h;
      }
    }
    final List<SogniSection> sogniSections = new ArrayList<SogniSection>();
    // Written as it goes into the file (sealed in chunks when encrypted): the whole library held once more, then encrypted
    // at once, ran the phone out of memory (a 70 MB library of sections).
    File tmp = new File(file.getParentFile(), file.getName() + ".tmp");
    java.io.OutputStream fileOut = new java.io.BufferedOutputStream(new FileOutputStream(tmp), 1 << 16);
    java.io.OutputStream sink;
    try {
      if (plain) {
        fileOut.write(PLAIN_MAGIC);
        sink = fileOut;
      } else sink = new SealOut(fileOut);
    } catch (Exception ex) {
      fileOut.close();
      tmp.delete();
      throw ex;
    }
    DataOutputStream out = new DataOutputStream(new java.io.BufferedOutputStream(sink, 1 << 16));
    try {
    out.writeInt(MAGIC);
    // 11: each section text written once (a text in many groups: its sections point at it).
    out.writeInt(11);
    blobsUsed.clear();
    out.writeInt(categories.size());
    for (int i = 0; i < categories.size(); i++) {
      Category category = categories.get(i);
      out.writeLong(category.id);
      writeUtf(out, category.name);
      out.writeLong(category.parentId);
    }
    out.writeInt(prompts.size());
    for (int i = 0; i < prompts.size(); i++) {
      Prompt prompt = prompts.get(i);
      out.writeLong(prompt.id);
      out.writeLong(prompt.categoryId);
      writeUtf(out, prompt.title);
      out.writeLong(prompt.created);
      writeUtf(out, prompt.tags);
    }
    out.writeInt(versions.size());
    for (int i = 0; i < versions.size(); i++) {
      Version version = versions.get(i);
      out.writeLong(version.id);
      out.writeLong(version.promptId);
      writeUtf(out, version.description);
      writeUtf(out, version.body);
      writeUtf(out, version.ref1Name);
      if (version.ref1Blob == null && version.ref1 != null && version.ref1.length >= BLOB_MIN) {
        version.ref1Size = version.ref1.length;
        version.ref1Blob = keepBlob(version.ref1);
        version.ref1 = new byte[0];
      }
      writeBytes(out, version.ref1, version.ref1Blob);
      writeUtf(out, version.ref2Name);
      if (version.ref2Blob == null && version.ref2 != null && version.ref2.length >= BLOB_MIN) {
        version.ref2Size = version.ref2.length;
        version.ref2Blob = keepBlob(version.ref2);
        version.ref2 = new byte[0];
      }
      writeBytes(out, version.ref2, version.ref2Blob);
      out.writeLong(version.created);
      out.writeBoolean(version.finalVersion);
      writeUtf(out, version.model);
      writeUtf(out, version.resultName);
      if (version.resultBlob == null && version.result != null && version.result.length >= BLOB_MIN) {
        version.resultSize = version.result.length;
        version.resultBlob = keepBlob(version.result);
        version.result = new byte[0];
      }
      writeBytes(out, version.result, version.resultBlob);
      writeUtf(out, version.codeType);
      writeUtf(out, version.resultText);
    }
    out.writeLong(nextId);
    // Version 9: the library files, their dates and the Sogni sections always follow (counts of 0 too).
    {
      out.writeInt(library.size());
      for (int i = 0; i < library.size(); i++) {
        LibraryFile image = library.get(i);
        out.writeLong(image.id);
        writeUtf(out, image.name);
        writeUtf(out, image.note);
        out.writeInt(image.which);
        if (image.blob == null && image.bytes != null && image.bytes.length >= BLOB_MIN) {
          image.blobSize = image.bytes.length;
          image.blob = keepBlob(image.bytes);
          image.bytes = new byte[0];
        }
        writeBytes(out, image.bytes, image.blob);
      }
      // The files' dates, after them: a library written before dates were kept simply has none.
      out.writeInt(library.size());
      for (int i = 0; i < library.size(); i++) {
        out.writeLong(library.get(i).id);
        out.writeLong(library.get(i).created);
      }
    }
    out.writeInt(sogniSections.size());
    // The texts once each (85000 sections were 17000 texts: the file five times smaller, saved and read five times faster),
    // then each section: its id, program, its text's number, its time.
    java.util.Map<String, Integer> textAt = new java.util.HashMap<String, Integer>();
    List<String> texts = new ArrayList<String>();
    for (SogniSection sec : sogniSections) {
      String t = sec.text == null ? "" : sec.text;
      if (!textAt.containsKey(t)) {
        textAt.put(t, texts.size());
        texts.add(t);
      }
    }
    out.writeInt(texts.size());
    for (String t : texts) writeUtf(out, t);
    for (SogniSection sec : sogniSections) {
      out.writeLong(sec.id);
      writeUtf(out, sec.app);
      out.writeInt(textAt.get(sec.text == null ? "" : sec.text));
      out.writeLong(sec.created);
    }
    // 10: the collections (MediaCollections' text).
    writeUtf(out, collections);
    // After them, the sections' marks (favourite 1, final 2) and groups: an older library simply has none.
    int marked = 0;
    for (SogniSection sec : sogniSections) if (marked(sec)) marked++;
    out.writeInt(marked);
    for (SogniSection sec : sogniSections) {
      if (!marked(sec)) continue;
      out.writeLong(sec.id);
      out.writeInt((sec.favourite ? 1 : 0) | (sec.fin ? 2 : 0));
      writeUtf(out, sec.group == null ? "" : sec.group);
    }
    // After them, the sections' names and descriptions, then the groups kept (Section Collection): an older library has none.
    int named = 0;
    for (SogniSection sec : sogniSections) if (!empty(sec.name) || !empty(sec.note)) named++;
    out.writeInt(named);
    for (SogniSection sec : sogniSections) {
      if (empty(sec.name) && empty(sec.note)) continue;
      out.writeLong(sec.id);
      writeUtf(out, sec.name == null ? "" : sec.name);
      writeUtf(out, sec.note == null ? "" : sec.note);
    }
    out.writeInt(sectionGroups.size());
    for (SectionGroup g : sectionGroups) {
      writeUtf(out, g.app);
      writeUtf(out, g.name);
      writeUtf(out, g.note == null ? "" : g.note);
    }
    // After them, the Background and Action tables (an older library has none; an older app reads past them).
    out.writeInt(partRows.size());
    for (PartRow r : partRows) {
      out.writeLong(r.id);
      out.writeInt(r.kind);
      writeUtf(out, r.source == null ? "" : r.source);
      writeUtf(out, r.text == null ? "" : r.text);
      out.writeLong(r.created);
    }
    } catch (Exception ex) {
      try {
        out.close();
      } catch (Exception ignored) {
        // as far as it got
      }
      tmp.delete();
      throw ex;
    }
    out.close();
    if (file.exists() && !file.delete()) throw new IllegalStateException("Could not replace the prompt database");
    if (!tmp.renameTo(file)) throw new IllegalStateException("Could not store the prompt database");
    stamp = file.lastModified();
    changes++;
    // Kept files no version or library file uses any more (deleted, replaced) go too.
    File[] kids = file.getParentFile() == null ? null : file.getParentFile().listFiles();
    if (kids != null) {
      for (File k : kids) {
        String n = k.getName();
        if ((n.startsWith(blobPrefix()) || n.startsWith(LINKED_PREFIX)) && n.endsWith(".dat") && !blobsUsed.contains(n)) k.delete();
      }
    }
  }

  private void read() throws Exception {
    byte[] plain = sealedFile(file);
    if (plain == null) plain = unseal(readAll(file));
    stamp = file.lastModified();
    readFrom(plain);
    // An older library keeps its sections in itself: those are the sections (the next save moves them into their own file).
    if (!sogniSections.isEmpty()) {
      sectionsLoaded = true;
      sectionsHash = Long.MIN_VALUE;
    }
  }

  private static byte[] readAll(File f) throws Exception {
    FileInputStream in = new FileInputStream(f);
    byte[] raw;
    try {
      ByteArrayOutputStream bos = new ByteArrayOutputStream();
      byte[] buf = new byte[65536];
      int n;
      while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
      raw = bos.toByteArray();
    } finally {
      in.close();
    }
    return raw;
  }

  private void readFrom(byte[] plain) throws Exception {
    DataInputStream data = new DataInputStream(new ByteArrayInputStream(plain));
    if (data.readInt() != MAGIC) throw new IllegalStateException("Prompt database is damaged");
    int version = data.readInt();
    if (version < 1 || version > 11) throw new IllegalStateException("Prompt database is from a newer app");
    fileVersion = version;
    int ncat = data.readInt();
    for (int i = 0; i < ncat; i++) {
      Category category = new Category();
      category.id = data.readLong();
      category.name = readUtf(data);
      category.parentId = version >= 4 ? data.readLong() : 0;
      categories.add(category);
    }
    int np = data.readInt();
    for (int i = 0; i < np; i++) {
      Prompt prompt = new Prompt();
      prompt.id = data.readLong();
      prompt.categoryId = data.readLong();
      prompt.title = readUtf(data);
      prompt.created = data.readLong();
      prompt.tags = version >= 8 ? readUtf(data) : "";
      prompts.add(prompt);
    }
    int nv = data.readInt();
    for (int i = 0; i < nv; i++) {
      Version row = new Version();
      row.id = data.readLong();
      row.promptId = data.readLong();
      row.description = readUtf(data);
      row.body = readUtf(data);
      row.ref1Name = readUtf(data);
      row.ref1 = readBytes(data);
      if (readBlob != null) {
        row.ref1Blob = readBlob;
        row.ref1Size = readSize;
      }
      row.ref2Name = readUtf(data);
      row.ref2 = readBytes(data);
      if (readBlob != null) {
        row.ref2Blob = readBlob;
        row.ref2Size = readSize;
      }
      row.created = data.readLong();
      row.finalVersion = data.readBoolean();
      row.model = version >= 2 ? readUtf(data) : "";
      if (version >= 3) {
        row.resultName = readUtf(data);
        row.result = readBytes(data);
        if (readBlob != null) {
          row.resultBlob = readBlob;
          row.resultSize = readSize;
        }
      } else {
        row.resultName = "";
        row.result = new byte[0];
      }
      row.codeType = version >= 5 ? PromptRun.normalizeType(readUtf(data)) : "";
      row.resultText = version >= 6 ? readUtf(data) : "";
      versions.add(row);
    }
    nextId = data.readLong();
    if (nextId < 1) nextId = 1;
    if (data.available() > 0) {
      int nlib = data.readInt();
      for (int i = 0; i < nlib; i++) {
        LibraryFile image = new LibraryFile();
        image.id = data.readLong();
        image.name = readUtf(data);
        image.note = readUtf(data);
        image.which = data.readInt();
        image.bytes = readBytes(data);
        if (readBlob != null) {
          image.blob = readBlob;
          image.blobSize = readSize;
        }
        if (image.size() > 0) library.add(image);
        else droppedOnRead++;
      }
      if (data.available() >= 4) {
        int ndates = data.readInt();
        java.util.Map<Long, Long> dates = new java.util.HashMap<Long, Long>();
        for (int i = 0; i < ndates && data.available() >= 16; i++) dates.put(data.readLong(), data.readLong());
        for (LibraryFile image : library) if (dates.containsKey(image.id)) image.created = dates.get(image.id);
      }
      if (version >= 9 && data.available() >= 4) {
        int nsec = data.readInt();
        // (A section kept twice under one id, a reload's doubling: once.)
        java.util.Set<Long> seen = new java.util.HashSet<Long>();
        // (One answer is in many groups: its text kept once, every section of it sharing it.)
        java.util.Map<String, String> same = new java.util.HashMap<String, String>();
        // 11: the texts first, each once.
        String[] texts = null;
        if (version >= 11) {
          texts = new String[data.readInt()];
          for (int i = 0; i < texts.length; i++) texts[i] = readUtf(data);
        }
        for (int i = 0; i < nsec; i++) {
          SogniSection sec = new SogniSection();
          sec.id = data.readLong();
          sec.app = readUtf(data);
          String had;
          if (texts != null) {
            int at = data.readInt();
            had = at >= 0 && at < texts.length ? texts[at] : "";
          } else {
            String read = readUtf(data);
            had = same.get(read);
            if (had == null) same.put(read, had = read);
          }
          sec.text = had;
          String app = same.get(sec.app);
          if (app == null) same.put(sec.app, app = sec.app);
          sec.app = app;
          sec.created = data.readLong();
          if (seen.add(sec.id)) sogniSections.add(sec);
          else droppedSections++;
        }
      }
      if (version >= 10 && data.available() >= 4) {
        collections = readUtf(data);
        // (The sections by id, once: each mark looked through all of them, tens of thousands of times over.)
        java.util.Map<Long, SogniSection> byId = new java.util.HashMap<Long, SogniSection>();
        for (SogniSection sec : sogniSections) byId.put(sec.id, sec);
        if (data.available() >= 4) {
          int nmarks = data.readInt();
          for (int i = 0; i < nmarks && data.available() >= 12; i++) {
            long id = data.readLong();
            int m = data.readInt();
            String group = readUtf(data);
            SogniSection sec = byId.get(id);
            if (sec != null) {
              sec.favourite = (m & 1) != 0;
              sec.fin = (m & 2) != 0;
              sec.group = group;
            }
          }
        }
        if (data.available() >= 4) {
          int nnamed = data.readInt();
          for (int i = 0; i < nnamed && data.available() >= 12; i++) {
            long id = data.readLong();
            String name = readUtf(data);
            String note = readUtf(data);
            SogniSection sec = byId.get(id);
            if (sec != null) {
              sec.name = name;
              sec.note = note;
            }
          }
        }
        if (data.available() >= 4) {
          int ngroups = data.readInt();
          for (int i = 0; i < ngroups && data.available() >= 6; i++) {
            SectionGroup g = new SectionGroup();
            g.app = readUtf(data);
            g.name = readUtf(data);
            g.note = readUtf(data);
            // (A group kept twice, a reload's doubling: once.)
            if (keptGroup(g.app, g.name) == null) sectionGroups.add(g);
          }
        }
        if (data.available() >= 4) {
          int nparts = data.readInt();
          java.util.Set<Long> seenParts = new java.util.HashSet<Long>();
          for (int i = 0; i < nparts && data.available() >= 12; i++) {
            PartRow r = new PartRow();
            r.id = data.readLong();
            r.kind = data.readInt();
            r.source = readUtf(data);
            r.text = readUtf(data);
            r.created = data.readLong();
            if (seenParts.add(r.id)) partRows.add(r);
          }
        }
      }
    }
  }

  // ------------------------------------------------------------ Background and Action tables

  /** The Background table's kind (PartRow.kind). */
  public static final int BACKGROUND_PART = 1;
  /** The Action table's kind. */
  public static final int ACTION_PART = 2;
  /** The Framing table's kind (how the picture is framed: Avatar_Randomizer's Mode). */
  public static final int FRAMING_PART = 3;
  /** The Camera table's kind (where the camera is around her and how high: answers' camera sentences). */
  public static final int CAMERA_PART = 4;
  /** The Pose table's kind (her posture: answers' pose sentences, and the Posture window's custom poses). */
  public static final int POSE_PART = 5;
  /** The Additional text table's kind (Avatar_Randomizer's Additional texts saved: its Custom group). */
  public static final int ADDITIONAL_PART = 6;
  /** The Film script table's kind (Sogni's film scripts written with Sogni writes them, a group by role). */
  public static final int FILM_PART = 7;

  /** A row of the Background or Action table: its text, the answer it came from, when it was added. */
  public static final class PartRow {
    public long id;
    public int kind;
    public String source = "", text = "";
    public long created;
    /** Its text's fingerprint (spaces as one), made once. */
    transient String fp;
  }

  private static String partFp(PartRow r) {
    if (r.fp == null) r.fp = TextReady.fingerprint((r.text == null ? "" : r.text).trim().replaceAll("\\s+", " "));
    return r.fp;
  }

  /**
   * The tables are kept as sections of their own programs ("Backgrounds", "Actions": Utils' Background and Action
   * Collections give them groups, search, Rescan...). Their rows of before, the library's, moved there once.
   */
  public static final String BACKGROUND_APP = "Backgrounds", ACTION_APP = "Actions", FRAMING_APP = "Framings", CAMERA_APP = "Cameras", POSE_APP = "Poses", ADDITIONAL_APP = "Additional texts", FILM_APP = "Film scripts";

  /** The table's program (BACKGROUND_PART, ACTION_PART or FRAMING_PART). */
  public static String partApp(int kind) {
    return kind == ACTION_PART ? ACTION_APP : kind == FRAMING_PART ? FRAMING_APP : kind == CAMERA_PART ? CAMERA_APP : kind == POSE_PART ? POSE_APP : kind == ADDITIONAL_PART ? ADDITIONAL_APP : kind == FILM_PART ? FILM_APP : BACKGROUND_APP;
  }

  /** The library's table rows of before moved into the tables' sections (once; then none left there). */
  private void partsNow() throws Exception {
    ensureSections();
    if (partRows.isEmpty()) return;
    java.util.Set<Long> have = new java.util.HashSet<Long>();
    for (SogniSection x : sogniSections) have.add(x.id);
    for (PartRow r : partRows) {
      if (have.contains(r.id)) continue;
      SogniSection sec = new SogniSection();
      sec.id = r.id;
      sec.app = partApp(r.kind);
      sec.text = partText(r.text);
      sec.name = r.source == null ? "" : r.source;
      sec.created = r.created;
      sogniSections.add(sec);
      if (r.id >= nextId) nextId = r.id + 1;
    }
    partRows.clear();
    save();
  }

  /** The tables' rows of before moved (when there are any): any reading of the sections sees them. */
  private void tablesMoved() {
    if (partRows.isEmpty()) return;
    try {
      partsNow();
    } catch (Exception ignored) {
      // read as they are; moved at the next reading
    }
  }

  /** A table row's text as its section's ("Prompt: ..."). */
  static String partText(String text) {
    SectionCollection.Form f = new SectionCollection.Form();
    f.prompt = text == null ? "" : text.trim();
    return SectionCollection.textOf(f);
  }

  /** The section as a table row. */
  private static PartRow rowOf(SogniSection x, int kind) {
    PartRow r = new PartRow();
    r.id = x.id;
    r.kind = kind;
    r.source = x.name == null ? "" : x.name;
    r.text = SectionCollection.formOf(x).prompt;
    r.created = x.created;
    return r;
  }

  private static String sectionPartFp(SogniSection x) {
    if (x.partFp == null || x.partOf != x.text) {
      x.partOf = x.text;
      x.partFp = TextReady.fingerprint(SectionCollection.formOf(x).prompt.trim().replaceAll("\\s+", " "));
    }
    return x.partFp;
  }

  /** The table's rows (BACKGROUND_PART or ACTION_PART), newest first. */
  public synchronized List<PartRow> parts(int kind) {
    try {
      partsNow();
    } catch (Exception ignored) {
      // as they are
    }
    List<PartRow> out = new ArrayList<PartRow>();
    String app = partApp(kind);
    for (int i = sogniSections.size() - 1; i >= 0; i--) if (sogniSections.get(i).app.equalsIgnoreCase(app)) out.add(rowOf(sogniSections.get(i), kind));
    return out;
  }

  /** How many rows the table has. */
  public synchronized int partCount(int kind) {
    try {
      partsNow();
    } catch (Exception ignored) {
      // as they are
    }
    int n = 0;
    String app = partApp(kind);
    for (SogniSection x : sogniSections) if (x.app.equalsIgnoreCase(app)) n++;
    return n;
  }

  /**
   * A program's sections as they are now, in one number: which sections (the objects: a reload makes new ones), their texts and
   * groups (a change makes a new string). Equal: nothing of them changed (an index made of them still holds).
   */
  /** Every section's id (all programs): what TextReady's fingerprints keep (those of deleted sections let go). */
  public synchronized java.util.Set<Long> sectionIds() {
    ensureSections();
    java.util.Set<Long> ids = new java.util.HashSet<Long>(sogniSections.size() * 2);
    for (SogniSection x : sogniSections) ids.add(Long.valueOf(x.id));
    return ids;
  }

  public synchronized long sectionsSig(String app) {
    ensureSections();
    long sig = 0;
    int n = 0;
    for (SogniSection x : sogniSections) {
      if (!x.app.equalsIgnoreCase(app)) continue;
      n++;
      sig = sig * 1000003L + System.identityHashCode(x) * 31L + System.identityHashCode(x.text) * 17L + System.identityHashCode(x.group);
    }
    return sig * 31 + n;
  }

  /** addPart's look-up: a part table's sections by their text's fingerprint, by app (each add went through all the sections). */
  private final java.util.Map<String, java.util.Map<String, List<SogniSection>>> partIdx = new java.util.HashMap<String, java.util.Map<String, List<SogniSection>>>();
  private int partIdxEdits = -1, partIdxSize = -1;
  private List<SogniSection> partIdxOf;

  private boolean partIdxHolds() {
    return partIdxEdits == edits && partIdxSize == sogniSections.size() && partIdxOf == sogniSections;
  }

  private java.util.Map<String, List<SogniSection>> partIndex(String app) {
    if (!partIdxHolds()) {
      partIdx.clear();
      partIdxEdits = edits;
      partIdxSize = sogniSections.size();
      partIdxOf = sogniSections;
    }
    String a = app.toLowerCase(java.util.Locale.ROOT);
    java.util.Map<String, List<SogniSection>> m = partIdx.get(a);
    if (m == null) {
      m = new java.util.HashMap<String, List<SogniSection>>();
      for (SogniSection x : sogniSections) if (x.app.equalsIgnoreCase(app)) partInto(m, x);
      partIdx.put(a, m);
    }
    return m;
  }

  private static void partInto(java.util.Map<String, List<SogniSection>> m, SogniSection x) {
    String k = sectionPartFp(x);
    List<SogniSection> l = m.get(k);
    if (l == null) m.put(k, l = new ArrayList<SogniSection>(1));
    l.add(x);
  }

  /** The text into the table, from the answer `source`; null when empty or the table has the same text already. */
  public synchronized PartRow addPart(int kind, String source, String text) throws Exception {
    return addPart(kind, source, text, null);
  }

  /** As above; `inGroup`: the same text in another group still added (only one in that group is "there already"). */
  public synchronized PartRow addPart(int kind, String source, String text, String inGroup) throws Exception {
    partsNow();
    String t = text == null ? "" : text.trim().replaceAll("\\s*\n\\s*", " ");
    if (t.isEmpty()) return null;
    String fp = TextReady.fingerprint(t.replaceAll("\\s+", " "));
    String app = partApp(kind);
    java.util.Map<String, List<SogniSection>> pm = partIndex(app);
    List<SogniSection> same = pm.get(fp);
    if (same != null) for (SogniSection x : same) if (x.app.equalsIgnoreCase(app) && fp.equals(sectionPartFp(x))
        && (inGroup == null || (x.group == null ? "" : x.group.trim()).equalsIgnoreCase(inGroup.trim()))) return null;
    SogniSection sec = new SogniSection();
    sec.id = nextId++;
    sec.app = app;
    sec.text = partText(t);
    sec.name = source == null ? "" : source;
    sec.created = System.currentTimeMillis();
    sogniSections.add(sec);
    save();
    // (The look-up kept: this add put into it, not made again.)
    if (partIdxEdits == edits - 1 && partIdxSize == sogniSections.size() - 1 && partIdxOf == sogniSections) {
      partInto(pm, sec);
      partIdxEdits = edits;
      partIdxSize = sogniSections.size();
    }
    return rowOf(sec, kind);
  }

  /** The row's text changed; false when it is gone. */
  public synchronized boolean updatePart(long id, String text) throws Exception {
    partsNow();
    SogniSection x = sectionById(id);
    if (x == null) return false;
    x.text = partText(text);
    save();
    return true;
  }

  /** The rows deleted; how many went. */
  public synchronized int removeParts(java.util.Collection<Long> ids) throws Exception {
    partsNow();
    return deleteSogniSections(ids);
  }

  // ------------------------------------------------------------ Sogni sections (Params > Save, Browse sections)

  /** A program's saved sections, newest first. */
  public synchronized List<SogniSection> sogniSections(String app) {
    ensureSections();
    tablesMoved();
    List<SogniSection> out = new ArrayList<SogniSection>();
    for (int i = sogniSections.size() - 1; i >= 0; i--) if (sogniSections.get(i).app.equalsIgnoreCase(app)) out.add(sogniSections.get(i));
    return out;
  }

  /** The programs that have sections saved (their names as sections keep them: "SogniPedit"), A to Z. */
  public synchronized List<String> sogniSectionApps() {
    ensureSections();
    tablesMoved();
    java.util.TreeMap<String, String> by = new java.util.TreeMap<String, String>();
    for (SogniSection sec : sogniSections) by.put(sec.app.toLowerCase(java.util.Locale.ROOT), sec.app);
    for (SectionGroup g : sectionGroups) by.put(g.app.toLowerCase(java.util.Locale.ROOT), g.app);
    return new ArrayList<String>(by.values());
  }

  /** The program's section with the same entries (SogniSections.same), or null. */
  public synchronized SogniSection findSogniSection(String app, String text) {
    ensureSections();
    // (Each section's key kept with it as a short fingerprint, made once: tens of thousands of sections, every star shown.)
    String want = TextReady.fingerprint(SogniSections.keyNow(text));
    for (SogniSection sec : sogniSections) if (sec.app.equalsIgnoreCase(app) && want.equals(keyFp(sec))) return sec;
    return null;
  }

  /** A section's key's fingerprint, made once (again only when its text changed). */
  static String keyFp(SogniSection sec) {
    String t = sec.text;
    if (sec.keyFp == null || sec.keyOf != t) {
      // (Kept by text across the sections file's reloads: a reload after each save during a run made every key again,
      // tens of thousands, a minute of the CPU each time.)
      String fp;
      synchronized (KEY_FPS) {
        fp = KEY_FPS.get(t);
      }
      if (fp == null) {
        fp = TextReady.fingerprint(SogniSections.keyNow(t));
        synchronized (KEY_FPS) {
          if (KEY_FPS.size() > 200000) KEY_FPS.clear();
          KEY_FPS.put(t, fp);
        }
      }
      sec.keyFp = fp;
      sec.keyOf = t;
    }
    return sec.keyFp;
  }

  /** Sections' texts → their keys' fingerprints, made once for the app's life. */
  static final java.util.Map<String, String> KEY_FPS = new java.util.HashMap<String, String>();

  /** The sections' keys made ahead, off the screen's thread (the first star shown then waits for none). */
  public void warmKeys() {
    final List<SogniSection> all;
    synchronized (this) {
      ensureSections();
      all = new ArrayList<SogniSection>(sogniSections);
    }
    for (SogniSection sec : all) keyFp(sec);
  }

  /** The entries kept as the program's new section; null when the same is saved already. */
  public synchronized SogniSection addSogniSection(String app, String text) throws Exception {
    return addSogniSection(app, text, false);
  }

  /** As above; `copy`: kept even when a section has the same entries (Edit data's Save as, under another name). */
  public synchronized SogniSection addSogniSection(String app, String text, boolean copy) throws Exception {
    ensureSections();
    if (!copy && findSogniSection(app, text) != null) return null;
    SogniSection sec = new SogniSection();
    sec.id = nextId++;
    sec.app = app;
    sec.text = text;
    sec.created = System.currentTimeMillis();
    sogniSections.add(sec);
    save();
    return sec;
  }

  /** The collections' text (MediaCollections reads and writes it). */
  public synchronized String collectionsText() {
    return collections == null ? "" : collections;
  }

  public synchronized void setCollectionsText(String text) throws Exception {
    collections = text == null ? "" : text;
    save();
  }

  /** Edit section: the section's entries changed (its date kept); false when it is gone. */
  public synchronized boolean updateSogniSection(long id, String text) throws Exception {
    SogniSection sec = sectionById(id);
    if (sec == null) return false;
    sec.text = text == null ? "" : text;
    save();
    return true;
  }

  /** A section marked (or not) as a favourite and as final; false when it is gone. */
  public synchronized boolean markSogniSection(long id, boolean favourite, boolean fin) throws Exception {
    SogniSection sec = sectionById(id);
    if (sec == null) return false;
    sec.favourite = favourite;
    sec.fin = fin;
    save();
    return true;
  }

  private static boolean marked(SogniSection sec) {
    return sec.favourite || sec.fin || (sec.group != null && sec.group.length() > 0);
  }

  /** A section added to a group by its name ("" takes it out); false when it is gone. */
  public synchronized boolean groupSogniSection(long id, String group) throws Exception {
    SogniSection sec = sectionById(id);
    if (sec == null) return false;
    sec.group = group == null ? "" : SPACES.matcher(group).replaceAll(" ").trim();
    // A group used by name is kept from then on (Section Collection lists it while it is empty too).
    if (!sec.group.isEmpty() && keptGroup(sec.app, sec.group) == null) {
      SectionGroup g = new SectionGroup();
      g.app = sec.app;
      g.name = sec.group;
      sectionGroups.add(g);
    }
    save();
    return true;
  }

  /** Many sections into groups at once (id -> group), one pass and one save (Rescan all's thousands); how many moved. */
  public synchronized int groupSogniSections(java.util.Map<Long, String> to) throws Exception {
    ensureSections();
    int n = 0;
    java.util.Set<String> kept = new java.util.HashSet<String>();
    for (SectionGroup g : sectionGroups) kept.add(g.app.toLowerCase(java.util.Locale.ROOT) + "\u0000" + g.name.toLowerCase(java.util.Locale.ROOT));
    for (SogniSection sec : sogniSections) {
      String g = to.get(sec.id);
      if (g == null) continue;
      sec.group = SPACES.matcher(g).replaceAll(" ").trim();
      n++;
      String k = sec.app.toLowerCase(java.util.Locale.ROOT) + "\u0000" + sec.group.toLowerCase(java.util.Locale.ROOT);
      if (!sec.group.isEmpty() && kept.add(k)) {
        SectionGroup sg = new SectionGroup();
        sg.app = sec.app;
        sg.name = sec.group;
        sectionGroups.add(sg);
      }
    }
    if (n > 0) save();
    return n;
  }

  private static boolean empty(String s) {
    return s == null || s.isEmpty();
  }

  private static String tidy(String s) {
    if (s == null || s.isEmpty()) return "";
    // (Most names have no run of spaces: no matcher made for each of thousands of sections, the screen held.)
    boolean plain = true;
    for (int i = 0, n = s.length(); i < n && plain; i++) {
      char c = s.charAt(i);
      if (Character.isWhitespace(c) && (c != ' ' || i + 1 < n && Character.isWhitespace(s.charAt(i + 1)))) plain = false;
    }
    return plain ? s.trim() : SPACES.matcher(s).replaceAll(" ").trim();
  }

  /** Edit name: a section's name and description; false when it is gone. */
  public synchronized boolean nameSogniSection(long id, String name, String note) throws Exception {
    SogniSection sec = sectionById(id);
    if (sec == null) return false;
    sec.name = tidy(name);
    sec.note = note == null ? "" : note.trim();
    save();
    return true;
  }

  /**
   * The program's groups, A to Z: the ones kept (Section Collection's Add new) and the ones its sections
   * were put in by name (Add to group…), which are kept from now on too (with no description).
   */
  public synchronized List<SectionGroup> sectionGroups(String app) {
    ensureSections();
    java.util.TreeMap<String, SectionGroup> by = new java.util.TreeMap<String, SectionGroup>();
    for (SectionGroup g : sectionGroups) if (g.app.equalsIgnoreCase(app)) by.put(g.name.toLowerCase(java.util.Locale.ROOT), g);
    for (SogniSection sec : sogniSections) {
      String n = tidy(sec.group);
      if (!sec.app.equalsIgnoreCase(app) || n.isEmpty() || by.containsKey(n.toLowerCase(java.util.Locale.ROOT))) continue;
      SectionGroup g = new SectionGroup();
      g.app = app;
      g.name = n;
      by.put(n.toLowerCase(java.util.Locale.ROOT), g);
    }
    return new ArrayList<SectionGroup>(by.values());
  }

  /** A section by its id: looked for from the newest (just added, as Group by word list's thousands are), not from the oldest. */
  private static final java.util.regex.Pattern SPACES = java.util.regex.Pattern.compile("\\s+");

  private SogniSection sectionById(long id) {
    ensureSections();
    for (int i = sogniSections.size() - 1; i >= 0; i--) if (sogniSections.get(i).id == id) return sogniSections.get(i);
    return null;
  }

  private SectionGroup keptGroup(String app, String name) {
    String n = tidy(name);
    for (SectionGroup g : sectionGroups) if (g.app.equalsIgnoreCase(app) && g.name.equalsIgnoreCase(n)) return g;
    return null;
  }

  /** Add new: a group of the program's (its description changed when it is there already). */
  public synchronized SectionGroup addSectionGroup(String app, String name, String note) throws Exception {
    SectionGroup g = keptGroup(app, name);
    if (g == null) {
      g = new SectionGroup();
      g.app = app;
      g.name = tidy(name);
      sectionGroups.add(g);
    }
    g.note = note == null ? "" : note.trim();
    save();
    return g;
  }

  /** Rename: the group and its sections under the new name (with a group of that name already, they join it). */
  public synchronized void renameSectionGroup(String app, String old, String now) throws Exception {
    ensureSections();
    String to = tidy(now);
    SectionGroup g = keptGroup(app, old);
    SectionGroup there = keptGroup(app, to);
    if (g != null && there != null && g != there) sectionGroups.remove(g);
    else if (g != null) g.name = to;
    else if (there == null) {
      g = new SectionGroup();
      g.app = app;
      g.name = to;
      sectionGroups.add(g);
    }
    for (SogniSection sec : sogniSections) if (sec.app.equalsIgnoreCase(app) && tidy(sec.group).equalsIgnoreCase(tidy(old))) sec.group = to;
    save();
  }

  /** Delete: the group goes; its sections stay, in no group. */
  public synchronized void deleteSectionGroup(String app, String name) throws Exception {
    ensureSections();
    SectionGroup g = keptGroup(app, name);
    if (g != null) sectionGroups.remove(g);
    for (SogniSection sec : sogniSections) if (sec.app.equalsIgnoreCase(app) && tidy(sec.group).equalsIgnoreCase(tidy(name))) sec.group = "";
    save();
  }

  /** Sections deleted at once, one save (thousands one by one went through the list each time); how many went. */
  public synchronized int deleteSogniSections(java.util.Collection<Long> ids) throws Exception {
    ensureSections();
    final java.util.Set<Long> gone = new java.util.HashSet<Long>(ids);
    int before = sogniSections.size();
    for (java.util.Iterator<SogniSection> it = sogniSections.iterator(); it.hasNext();) if (gone.contains(it.next().id)) it.remove();
    int n = before - sogniSections.size();
    if (n > 0) save();
    return n;
  }

  public synchronized boolean deleteSogniSection(long id) throws Exception {
    ensureSections();
    for (int i = 0; i < sogniSections.size(); i++) {
      if (sogniSections.get(i).id != id) continue;
      sogniSections.remove(i);
      save();
      return true;
    }
    return false;
  }

  private static byte[] encrypt(byte[] plain) throws Exception {
    ByteArrayOutputStream bos = new ByteArrayOutputStream(plain.length + plain.length / CHUNK * 32 + 128);
    SealOut o = new SealOut(bos);
    o.write(plain, 0, plain.length);
    o.close();
    return bos.toByteArray();
  }

  /** The keystore sealing it all at once (before PKV2): its copies of a big library ran the phone out of memory. Kept for reading the old files' format in tests. */
  static byte[] encryptWhole(byte[] plain) throws Exception {
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(Cipher.ENCRYPT_MODE, key());
    byte[] iv = cipher.getIV();
    byte[] body = cipher.doFinal(plain);
    ByteArrayOutputStream out = new ByteArrayOutputStream(FILE_MAGIC.length + iv.length + body.length);
    out.write(FILE_MAGIC);
    out.write(iv);
    out.write(body);
    return out.toByteArray();
  }

  private static byte[] decrypt(byte[] raw) throws Exception {
    if (starts(raw, FILE_MAGIC2)) return openSealed(java.nio.ByteBuffer.wrap(raw));
    if (raw.length < FILE_MAGIC.length + 12 + 16) throw new IllegalStateException("Prompt database is damaged");
    for (int i = 0; i < FILE_MAGIC.length; i++) {
      if (raw[i] != FILE_MAGIC[i]) throw new IllegalStateException("Prompt database is damaged");
    }
    byte[] iv = new byte[12];
    System.arraycopy(raw, FILE_MAGIC.length, iv, 0, 12);
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
    return cipher.doFinal(raw, FILE_MAGIC.length + 12, raw.length - FILE_MAGIC.length - 12);
  }

  private static SecretKey key() throws Exception {
    SecretKey here = KEY_HERE.get();
    if (here != null) return here;
    Keys k = keys;
    if (k == null) throw new IllegalStateException("The prompt library has no key");
    return k.key();
  }

  private static void writeUtf(DataOutputStream out, String text) throws Exception {
    // (The charset given, not its name: looked up by name for each of tens of thousands of texts.)
    byte[] bytes = (text == null ? "" : text).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    out.writeInt(bytes.length);
    out.write(bytes);
  }

  private static String readUtf(DataInputStream in) throws Exception {
    int n = in.readInt();
    if (n < 0 || n > 8 * 1024 * 1024) throw new IllegalStateException("Prompt database is damaged");
    byte[] bytes = new byte[n];
    in.readFully(bytes);
    return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
  }

  /**
   * A file of BLOB_MIN bytes or more (a picture, a video) is kept in its own encrypted file beside
   * the library (prompts-blob-<hash>.dat), named by its contents, and the library holds only its
   * name: a save then encrypts the small index and any new file, not every stored video again
   * (which took half a minute with a large library), and opening reads only the index: a kept file
   * is read and decrypted when it is asked for, so the library does not hold every video in memory
   * (which ran the phone out of memory). Smaller files stay inside.
   */
  private void writeBytes(DataOutputStream out, byte[] bytes, String blob) throws Exception {
    if (blob != null) {
      blobsUsed.add(blob);
      out.writeInt(-1);
      writeUtf(out, blob);
      return;
    }
    if (bytes == null) bytes = new byte[0];
    out.writeInt(bytes.length);
    out.write(bytes);
  }

  /** Writes `bytes` to its kept file (unless one with the same contents is there) and returns its name. */
  private String keepBlob(byte[] bytes) throws Exception {
    java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
    byte[] d = md.digest(bytes);
    StringBuilder sb = new StringBuilder(blobPrefix());
    for (int i = 0; i < 12; i++) sb.append(String.format("%02x", d[i] & 0xff));
    String name = sb.append(".dat").toString();
    File blob = new File(file.getParentFile(), name);
    if (!blob.isFile()) {
      File tmp = new File(file.getParentFile(), name + ".tmp");
      FileOutputStream fos = new FileOutputStream(tmp);
      try {
        fos.write(seal(bytes));
      } finally {
        fos.close();
      }
      if (!tmp.renameTo(blob)) throw new IllegalStateException("Could not store " + name);
    }
    return name;
  }

  /** Set by readBytes: the kept file's name and size when the entry is one (bytes then empty), else null. */
  private String readBlob;
  private int readSize;

  private byte[] readBytes(DataInputStream in) throws Exception {
    readBlob = null;
    readSize = 0;
    int n = in.readInt();
    if (n == -1) {
      String name = readUtf(in);
      if (!(name.startsWith(BLOB_PREFIX) || name.startsWith(PLAIN_BLOB_PREFIX) || name.startsWith(LINKED_PREFIX)) || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0) throw new IllegalStateException("Prompt database is damaged");
      File blob = new File(file.getParentFile(), name);
      if (!blob.isFile()) return new byte[0];
      if (name.startsWith(LINKED_PREFIX)) {
        // Separate storage: the file as it is.
        readBlob = name;
        readSize = (int) Math.min(Integer.MAX_VALUE, blob.length());
        return new byte[0];
      }
      // The kept file is the magic, the 12-byte IV, the file and the 16-byte tag (unencrypted: the magic and the file).
      long size = blob.length() - FILE_MAGIC.length - (name.startsWith(PLAIN_BLOB_PREFIX) ? 0 : 12 + 16);
      if (size <= 0) return new byte[0];
      readBlob = name;
      readSize = (int) Math.min(Integer.MAX_VALUE, size);
      return new byte[0];
    }
    if (n < 0 || n > MAX_BYTES) throw new IllegalStateException("Prompt database is damaged");
    byte[] bytes = new byte[n];
    in.readFully(bytes);
    return bytes;
  }

  /** The kept file read and decrypted (empty when it is gone or cannot be read). The last one read is kept for the next ask. */
  private byte[] blobBytes(String name) {
    if (name.equals(lastBlob) && lastBlobBytes != null) return copy(lastBlobBytes);
    File blob = new File(file.getParentFile(), name);
    if (!blob.isFile()) return new byte[0];
    if (name.startsWith(LINKED_PREFIX)) {
      // Separate storage: read as it is, once (not kept: it is large).
      try {
        byte[] raw = new byte[(int) blob.length()];
        DataInputStream fin = new DataInputStream(new FileInputStream(blob));
        try {
          fin.readFully(raw);
        } finally {
          fin.close();
        }
        return raw;
      } catch (Exception ex) {
        return new byte[0];
      }
    }
    boolean quiet = quietRead();
    if (!quiet) begin("Reading a file from the encrypted database");
    try {
      byte[] raw = new byte[(int) blob.length()];
      DataInputStream fin = new DataInputStream(new FileInputStream(blob));
      try {
        fin.readFully(raw);
      } finally {
        fin.close();
      }
      byte[] bytes = unseal(raw);
      // Kept for the next ask only when small: a big video held twice ran the phone low on memory.
      if (bytes.length <= 8 * 1024 * 1024) {
        lastBlob = name;
        lastBlobBytes = bytes;
        return copy(bytes);
      }
      lastBlob = null;
      lastBlobBytes = null;
      return bytes;
    } catch (Exception ex) {
      return new byte[0];
    } finally {
      if (!quiet) end();
    }
  }

  private String lastBlob;
  private byte[] lastBlobBytes;

  /** The kept file, for setEncrypted; throws when it cannot be read (nothing is lost then). */
  private byte[] storedBlob(String name) {
    byte[] bytes = blobBytes(name);
    if (bytes.length == 0) throw new IllegalStateException("Could not read a stored file (" + name + ")");
    return bytes;
  }

  /** The version the library file was written in (7 keeps large files on their own). */
  private int fileVersion = 7;

  /**
   * A library written by an older app keeps its large files inside: saved once in the new form
   * (slow, as every save was before), so later saves are quick. The app calls it off the main
   * thread, after opening the library at start. True when it saved.
   */
  public synchronized boolean upgrade() throws Exception {
    if (fileVersion >= 7 || !file.isFile()) return false;
    save();
    fileVersion = 7;
    return true;
  }

  /** Files this large or larger are kept in their own encrypted files (see writeBytes). */
  static final int BLOB_MIN = 64 * 1024;
  static final String BLOB_PREFIX = "prompts-blob-";

  /**
   * General settings > Use encrypted DB, unticked: the library is kept unencrypted as
   * prompts-plain.vault and prompts-plainblob-*.dat (a quicker save and open on a slow phone). Its
   * being there is the setting. The encrypted one stays as it was; ticked again, it is brought up to
   * date from the unencrypted one, which is then deleted.
   */
  static final String PLAIN_NAME = "prompts-plain.vault";
  static final String PLAIN_BLOB_PREFIX = "prompts-plainblob-";
  /** Separate storage: large imports kept as they are, linked to the library (addLinkedFile). */
  static final String LINKED_PREFIX = "prompts-linked-";
  /** Imports this large or larger go into separate storage (after asking). */
  public static final long LINK_MIN = 20L * 1024 * 1024;
  private static final byte[] PLAIN_MAGIC = new byte[] {'P', 'K', 'V', '0'};
  private final boolean plain;

  /** The library file in use in `dir`: the active DB's (Database settings), the unencrypted one when it is there, else the encrypted one. */
  static File fileIn(File dir) {
    return fileAt(DbSlots.home(dir));
  }

  /** The library file in the folder `home` itself (a DB's own folder). */
  static File fileAt(File home) {
    File p = new File(home, PLAIN_NAME);
    return p.isFile() ? p : new File(home, ENCRYPTED_NAME);
  }

  static final String ENCRYPTED_NAME = "prompts.vault";

  /** Whether the library in `dir` is the encrypted one (Database settings > Use encrypted DB). */
  public static boolean encrypted(File dir) {
    return !new File(DbSlots.home(dir), PLAIN_NAME).isFile();
  }

  /** Whether a file in a DB's folder is one of the DB's own (the library, its kept and linked files). */
  public static boolean isDbFile(String name) {
    if (name == null) return false;
    String n = name.endsWith(".tmp") ? name.substring(0, name.length() - 4) : name;
    return n.equals(ENCRYPTED_NAME) || n.equals(PLAIN_NAME) || n.equals(ENCRYPTED_NAME + SECTIONS_EXT) || n.equals(PLAIN_NAME + SECTIONS_EXT)
        || ((n.startsWith(BLOB_PREFIX) || n.startsWith(PLAIN_BLOB_PREFIX) || n.startsWith(LINKED_PREFIX)) && (n.endsWith(".dat") || name.endsWith(".tmp")));
  }

  /** A key used in place of the app's own on this thread (a DB from another computer, read with its key file). */
  private static final ThreadLocal<SecretKey> KEY_HERE = new ThreadLocal<SecretKey>();

  /** The library in the folder `home`, read on its own (not the one the app uses): for a DB being imported. */
  public static PromptVault openAt(File home) throws Exception {
    PromptVault v = new PromptVault(fileAt(home));
    if (v.file.isFile()) v.read();
    return v;
  }

  /** Forgets the library in memory (its files were moved): the next open reads it again. */
  public static synchronized void forget() {
    shared = null;
  }

  /** Library files left out as the library was read (their kept file was not there): prune() saves without them. */
  private int droppedOnRead;

  /** No prompts and no library files (the categories made at first do not count). */
  public synchronized boolean isEmpty() {
    // (The sections not read for this: their file there with something in it is enough.)
    boolean noSections = sectionsLoaded ? sogniSections.isEmpty() : !(sectionsFile().isFile() && sectionsFile().length() > 0);
    return prompts.isEmpty() && library.isEmpty() && noSections;
  }

  /** "3 prompts, 4 versions, 12 files". */
  public synchronized String summary() {
    return prompts.size() + (prompts.size() == 1 ? " prompt, " : " prompts, ") + versions.size() + (versions.size() == 1 ? " version, " : " versions, ")
        + library.size() + (library.size() == 1 ? " file" : " files");
  }

  /**
   * What the library links to that is not on disk any more (a DB brought from another computer
   * without some of its files): the library files go, a version's file is cleared. Saved when any
   * went; how many.
   */
  public synchronized int prune() throws Exception {
    // Library files whose kept file was not there were left out as the library was read.
    int gone = droppedOnRead;
    droppedOnRead = 0;
    File dir = file.getParentFile();
    for (int i = library.size() - 1; i >= 0; i--) {
      LibraryFile f = library.get(i);
      if ((f.blob != null && !new File(dir, f.blob).isFile()) || f.size() == 0) {
        library.remove(i);
        gone++;
      }
    }
    for (Version v : versions) {
      if (missing(dir, v.ref1Name, v.ref1, v.ref1Blob)) {
        v.ref1Name = "";
        v.ref1 = new byte[0];
        v.ref1Blob = null;
        gone++;
      }
      if (missing(dir, v.ref2Name, v.ref2, v.ref2Blob)) {
        v.ref2Name = "";
        v.ref2 = new byte[0];
        v.ref2Blob = null;
        gone++;
      }
      if (missing(dir, v.resultName, v.result, v.resultBlob)) {
        v.resultName = "";
        v.result = new byte[0];
        v.resultBlob = null;
        gone++;
      }
    }
    if (gone > 0 || !file.isFile()) save();
    return gone;
  }

  /** A version's file named but not there: its kept file gone, or (read so) no bytes at all. */
  private static boolean missing(File dir, String name, byte[] bytes, String blob) {
    if (name == null || name.length() == 0) return false;
    if (blob != null) return !new File(dir, blob).isFile();
    return bytes == null || bytes.length == 0;
  }

  /**
   * Database settings > Send db to zip: the library in use copied unencrypted into `toDir`
   * (prompts-plain.vault, its kept files decrypted, its linked files copied), one file at a time.
   */
  public static void exportPlain(File dir, File toDir) throws Exception {
    PromptVault from = open(dir);
    toDir.mkdirs();
    PromptVault to = new PromptVault(new File(toDir, PLAIN_NAME));
    begin("Copying the database for the zip");
    try {
      copyInto(from, to, true);
      to.save();
    } finally {
      end();
    }
  }

  /**
   * An encrypted DB in `home` (another computer's, its key given) made unencrypted there: the
   * library and its kept files written unencrypted, the encrypted ones deleted. Throws when the key
   * does not open it.
   */
  public static void toPlain(File home, SecretKey key) throws Exception {
    KEY_HERE.set(key);
    try {
      PromptVault from = new PromptVault(new File(home, ENCRYPTED_NAME));
      try {
        from.read();
      } catch (javax.crypto.AEADBadTagException ex) {
        throw new IllegalStateException("That key does not open this DB");
      }
      PromptVault to = new PromptVault(new File(home, PLAIN_NAME));
      copyInto(from, to, false);
      to.save();
    } finally {
      KEY_HERE.remove();
    }
    File[] kids = home.listFiles();
    if (kids != null) for (File k : kids) if (k.getName().equals(ENCRYPTED_NAME) || k.getName().equals(ENCRYPTED_NAME + SECTIONS_EXT) || k.getName().startsWith(BLOB_PREFIX)) k.delete();
  }

  private String blobPrefix() {
    return plain ? PLAIN_BLOB_PREFIX : BLOB_PREFIX;
  }

  private byte[] seal(byte[] bytes) throws Exception {
    if (!plain) return encrypt(bytes);
    byte[] out = new byte[PLAIN_MAGIC.length + bytes.length];
    System.arraycopy(PLAIN_MAGIC, 0, out, 0, PLAIN_MAGIC.length);
    System.arraycopy(bytes, 0, out, PLAIN_MAGIC.length, bytes.length);
    return out;
  }

  private static byte[] unseal(byte[] raw) throws Exception {
    boolean bare = raw.length >= PLAIN_MAGIC.length;
    for (int i = 0; bare && i < PLAIN_MAGIC.length; i++) bare = raw[i] == PLAIN_MAGIC[i];
    if (bare) return java.util.Arrays.copyOfRange(raw, PLAIN_MAGIC.length, raw.length);
    return decrypt(raw);
  }

  /**
   * General settings > Use encrypted DB: `on` false copies the library into the unencrypted one and
   * uses that; true brings the encrypted one up to date from it and deletes the unencrypted files.
   * Each kept file is read and written one at a time. Throws with what went wrong (the library in use
   * stays as it was).
   */
  public static synchronized void setEncrypted(File dir, boolean on) throws Exception {
    if (encrypted(dir) == on) return;
    File home = DbSlots.home(dir);
    PromptVault from = open(dir);
    begin(on ? "Encrypting the database" : "Copying the database unencrypted");
    try {
      PromptVault to = new PromptVault(new File(home, on ? ENCRYPTED_NAME : PLAIN_NAME));
      // A linked file stays where it is (both libraries link to it).
      copyInto(from, to, false);
      to.save();
      if (on) {
        // Back to the encrypted library: the unencrypted files go.
        File[] kids = home.listFiles();
        if (kids != null) {
          for (File k : kids) {
            String n = k.getName();
            if (n.equals(PLAIN_NAME) || n.equals(PLAIN_NAME + SECTIONS_EXT) || n.startsWith(PLAIN_BLOB_PREFIX)) k.delete();
          }
        }
      }
      shared = to;
    } finally {
      end();
    }
  }

  /**
   * Everything of `from` into `to` (not saved yet): each kept file read and written one at a time,
   * as `to` keeps them. A linked file is linked to as it is, or (`copyLinked`, `to` in another
   * folder) copied beside `to`.
   */
  private static void copyInto(PromptVault from, PromptVault to, boolean copyLinked) throws Exception {
    synchronized (from) {
      // The sections too: read from their file when not yet; `to`'s are these (written to its own sections file on save).
      from.ensureSections();
      to.sogniSections.clear();
      to.sectionsLoaded = true;
      to.sectionsHash = Long.MIN_VALUE;
      to.nextId = from.nextId;
      for (Category c : from.categories) {
        Category n = new Category();
        n.id = c.id;
        n.parentId = c.parentId;
        n.name = c.name;
        to.categories.add(n);
      }
      for (Prompt p : from.prompts) {
        Prompt n = new Prompt();
        n.id = p.id;
        n.categoryId = p.categoryId;
        n.title = p.title;
        n.created = p.created;
        n.tags = p.tags;
        to.prompts.add(n);
      }
      for (Version v : from.versions) {
        Version n = new Version();
        n.id = v.id;
        n.promptId = v.promptId;
        n.description = v.description;
        n.body = v.body;
        n.ref1Name = v.ref1Name;
        n.ref2Name = v.ref2Name;
        n.resultName = v.resultName;
        n.model = v.model;
        n.codeType = v.codeType;
        n.resultText = v.resultText;
        n.created = v.created;
        n.finalVersion = v.finalVersion;
        n.ref1 = copy(v.ref1);
        n.ref2 = copy(v.ref2);
        n.result = copy(v.result);
        if (v.ref1Blob != null) {
          n.ref1Blob = carry(from, to, v.ref1Blob);
          n.ref1Size = n.ref1Blob == null ? 0 : v.ref1Size;
        }
        if (v.ref2Blob != null) {
          n.ref2Blob = carry(from, to, v.ref2Blob);
          n.ref2Size = n.ref2Blob == null ? 0 : v.ref2Size;
        }
        if (v.resultBlob != null) {
          n.resultBlob = carry(from, to, v.resultBlob);
          n.resultSize = n.resultBlob == null ? 0 : v.resultSize;
        }
        to.versions.add(n);
      }
      to.collections = from.collections;
      for (SogniSection sec : from.sogniSections) {
        SogniSection n = new SogniSection();
        n.id = sec.id;
        n.app = sec.app;
        n.text = sec.text;
        n.created = sec.created;
        n.favourite = sec.favourite;
        n.fin = sec.fin;
        n.group = sec.group;
        n.name = sec.name;
        n.note = sec.note;
        to.sogniSections.add(n);
      }
      for (SectionGroup g : from.sectionGroups) {
        SectionGroup n = new SectionGroup();
        n.app = g.app;
        n.name = g.name;
        n.note = g.note;
        to.sectionGroups.add(n);
      }
      for (LibraryFile f : from.library) {
        LibraryFile n = new LibraryFile();
        n.id = f.id;
        n.name = f.name;
        n.note = f.note;
        n.which = f.which;
        n.created = f.created;
        n.bytes = copy(f.bytes);
        if (f.blob != null) {
          if (f.blob.startsWith(LINKED_PREFIX)) {
            n.blob = f.blob;
            File src = new File(from.file.getParentFile(), f.blob);
            File dst = new File(to.file.getParentFile(), f.blob);
            if (copyLinked && !dst.getAbsoluteFile().equals(src.getAbsoluteFile())) {
              if (!src.isFile()) continue;
              java.nio.file.Files.copy(src.toPath(), dst.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
          } else {
            n.blob = carry(from, to, f.blob);
            // Its kept file gone (a DB from elsewhere without it): the file is left out.
            if (n.blob == null) continue;
          }
          n.blobSize = f.blobSize;
        }
        to.library.add(n);
      }
    }
  }
  /** A kept file of `from` written as `to` keeps it; null when it is not on disk. */
  private static String carry(PromptVault from, PromptVault to, String blob) throws Exception {
    if (!new File(from.file.getParentFile(), blob).isFile()) return null;
    return to.keepBlob(from.storedBlob(blob));
  }

  /** The files the last save named. */
  private final java.util.HashSet<String> blobsUsed = new java.util.HashSet<String>();

  /** The library's size on disk in `dir`, its kept files included (bytes). */
  public static long storedSize(File dir) {
    return storedSizeAt(DbSlots.home(dir));
  }

  /** A DB's size in its folder `home`: the library in use there and its kept and linked files (bytes). */
  public static long storedSizeAt(File home) {
    File dir = home;
    long total = 0;
    File at = fileAt(home);
    String prefix = PLAIN_NAME.equals(at.getName()) ? PLAIN_BLOB_PREFIX : BLOB_PREFIX;
    File[] kids = dir == null ? null : dir.listFiles();
    if (kids == null) return 0;
    for (File k : kids) {
      String n = k.getName();
      if (n.equals(at.getName()) || ((n.startsWith(prefix) || n.startsWith(LINKED_PREFIX)) && n.endsWith(".dat"))) total += k.length();
    }
    return total;
  }

  private static String clean(String text) {
    if (text == null) return "";
    return text.replace('\n', ' ').replace('\r', ' ').trim();
  }
}
