package pulsekit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A SogniChat answer's parts, by its fields: "**Section:**" headings with "* **Field:** text" bullets under
 * them. Avatar: the fields about the person (face, hair, eyes, skin, expression, clothing, accessories...);
 * Background: the fields about where they are (background, lighting, scenery, setting...). A field is
 * sorted by its own name, else by its section's heading. Text preview's Avatar editor and Background
 * editor open the part in an editor of its own.
 */
public final class AnswerParts {
  private AnswerParts() {}

  public static final String AVATAR = "Avatar editor", BACKGROUND = "Background editor";

  /** SogniChat's Avatars tab: its two checkboxes (Pulsekit's, taken off the run). */
  public static final String TAB = "Avatars", CREATE_AVATARS = "--create_avatars", CREATE_BACKGROUNDS = "--create_backgrounds";
  public static final String AVATARS_LABEL = "Create avatars automatically: each answer's avatar text (face, hair, clothing...), once processed, into <answer>_Avatar%n.txt in the output folder",
      BACKGROUNDS_LABEL = "Create backgrounds automatically: each answer's background text (background, lighting, setting...), once processed, into <answer>_Background%n.txt in the output folder";
  /** The run's checkboxes, as the last SogniChat run had them. */
  public static volatile boolean avatarsOn, backgroundsOn;

  /** SogniChat's run: its Avatars tab's checkboxes taken off the arguments and kept for its answers. */
  public static void take(String program, List<String> argv) {
    if (argv == null || !"SogniChat.java".equals(program)) return;
    boolean a = false, b = false;
    while (argv.remove(CREATE_AVATARS)) a = true;
    while (argv.remove(CREATE_BACKGROUNDS)) b = true;
    avatarsOn = a;
    backgroundsOn = b;
    // A new run: the folder run's entry (if this is one) set again when it begins.
    ChatFolder.lastLog = null;
  }

  /** "Testi_43 - photo5_Avatar12.txt" for the answer "Testi_43 - photo5.txt" (%n: the next number, counted on across runs). */
  public static String fileName(String answerName, boolean avatar) {
    String stem = answerName == null ? "answer" : answerName.replaceAll("(?i)\\.txt$", "");
    return stem + (avatar ? "_Avatar" : "_Background") + nextNumber(avatar) + ".txt";
  }

  static synchronized int nextNumber(boolean avatar) {
    java.io.File f = new java.io.File(Logs.dir(), avatar ? "avatar-number.txt" : "background-number.txt");
    int n = 0;
    try {
      if (f.isFile()) n = Integer.parseInt(new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8).trim());
    } catch (Exception ignored) {
      // from 1
    }
    n++;
    try {
      f.getParentFile().mkdirs();
      java.nio.file.Files.write(f.toPath(), String.valueOf(n).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // counted again next time
    }
    return n;
  }

  /** What one save of answers made (answer, avatar, its place, background, its place), for the batch log. */
  public static final class Made {
    final List<String[]> rows = new ArrayList<String[]>();

    public void add(String answer, String answerWhere, String avatar, String avatarWhere, String background, String backgroundWhere) {
      this.rows.add(new String[] {answer, answerWhere, avatar, avatarWhere, background, backgroundWhere});
    }

    /** The files written (avatars and backgrounds). */
    public int count() {
      int n = 0;
      for (String[] r : this.rows) n += (r[2] != null ? 1 : 0) + (r[4] != null ? 1 : 0);
      return n;
    }

    public boolean isEmpty() {
      return this.rows.isEmpty();
    }

    /** Into the batch log: the folder run's entry, else an entry of its own; each line "answer --> avatar, background". */
    public BatchLog.Entry log(String folder) {
      if (this.rows.isEmpty()) return null;
      BatchLog.Entry e = ChatFolder.lastLog;
      if (e == null) {
        List<String> labels = new ArrayList<String>();
        for (String[] r : this.rows) labels.add(line(r));
        List<String> about = new ArrayList<String>();
        about.add("Program: SogniChat.java (its answers' avatar and background texts)");
        if (folder != null) about.add("Output folder: " + folder);
        e = BatchLog.begin("SogniChat: avatars and backgrounds (" + this.rows.size() + (this.rows.size() == 1 ? " answer)" : " answers)"), labels, about);
        for (int i = 0; i < this.rows.size(); i++) e.run(i, BatchLog.DONE, null);
        files(e);
        e.state("finished", true);
        return e;
      }
      synchronized (e) {
        files(e);
        e.tail.add("Avatars and backgrounds" + (folder == null ? "" : " (in " + folder + ")") + ":");
        for (String[] r : this.rows) e.tail.add("  " + line(r));
      }
      e.write();
      return e;
    }

    void files(BatchLog.Entry e) {
      for (String[] r : this.rows) {
        if (r[1] != null) e.file(r[0], r[1]);
        if (r[2] != null) e.file(r[2], r[3]);
        if (r[4] != null) e.file(r[4], r[5]);
      }
    }

    static String line(String[] r) {
      StringBuilder sb = new StringBuilder(r[0]).append(BatchLog.ARROW);
      if (r[2] != null) sb.append(r[2]);
      if (r[4] != null) sb.append(r[2] != null ? ", " : "").append(r[4]);
      return sb.toString();
    }
  }

  static final String[] AVATAR_WORDS = {"face", "facial", "hair", "hairline", "eye", "eyes", "eyebrow", "eyebrows", "eyelash", "eyelashes", "glasses", "nose", "mouth",
      "lip", "lips", "smile", "teeth", "skin", "complexion", "forehead", "cheek", "cheeks", "chin", "jaw", "jawline", "ear", "ears", "expression", "makeup", "make-up",
      "clothing", "clothes", "outfit", "garment", "garments", "dress", "shirt", "top", "jacket", "coat", "jewelry", "jewellery", "earring", "earrings", "necklace",
      "accessories", "accessory", "hat", "subject", "person", "body", "pose", "posture", "age", "gender", "neck", "shoulders", "hands", "hand", "nails", "tattoo",
      "tattoos", "beard", "physical", "features", "appearance", "head", "brows", "freckles", "build", "attire", "wardrobe"};
  static final String[] BACKGROUND_WORDS = {"background", "backdrop", "lighting", "light", "lights", "scenery", "scene", "setting", "environment", "location",
      "sky", "weather", "atmosphere", "surroundings", "landscape", "room", "interior", "exterior", "place", "mood", "ambience", "ambiance", "time", "season",
      "foreground", "props", "objects", "architecture", "nature", "colour", "color", "palette", "shadows"};

  /** "**Physical Features and Facial Details:**" (a heading line by itself). */
  static final Pattern HEADING = Pattern.compile("^\\s*\\*\\*([^*]+?):?\\*\\*:?\\s*$");
  /** "*   **Hair:** text" (a field), its name. */
  static final Pattern FIELD = Pattern.compile("^\\s*[*\\-+]\\s+\\*\\*([^*]+?):?\\*\\*:?.*$");

  /** A section about the picture itself (its overview, composition, framing): in neither part. */
  static final String[] PICTURE_WORDS = {"overview", "composition", "framing", "camera", "style", "quality", "summary", "impression", "aesthetic"};

  /** 1: avatar, 2: background, 0: neither (by the words in `name`). */
  static int kind(String name) {
    if (name == null) return 0;
    String low = " " + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z\\-]+", " ") + " ";
    for (String w : PICTURE_WORDS) if (low.contains(" " + w + " ")) return 0;
    // "**Subject:**" alone: an overview of the picture (its fields, Hair, Clothing..., are sorted by their own names).
    if (low.trim().equals("subject")) return 0;
    int a = 0, b = 0;
    for (String w : AVATAR_WORDS) if (low.contains(" " + w + " ")) a++;
    for (String w : BACKGROUND_WORDS) if (low.contains(" " + w + " ")) b++;
    return a == 0 && b == 0 ? 0 : a >= b ? 1 : 2;
  }

  /** The answer's avatar part (`avatar`) or background part: its fields with their headings, in their order; "" when there is none. */
  public static String part(String text, boolean avatar) {
    if (text == null) return "";
    int want = avatar ? 1 : 2;
    StringBuilder out = new StringBuilder();
    String heading = null;
    int headingKind = 0;
    boolean headingShown = false;
    int fieldKind = 0;
    for (String line : text.replace("\r", "").split("\n")) {
      Matcher h = HEADING.matcher(line);
      if (h.matches()) {
        heading = line;
        headingKind = kind(h.group(1));
        headingShown = false;
        fieldKind = headingKind;
        continue;
      }
      Matcher f = FIELD.matcher(line);
      if (f.matches()) {
        int k = kind(f.group(1));
        // A field of no clear kind takes its section's.
        fieldKind = k != 0 ? k : headingKind;
      } else if (line.trim().isEmpty()) {
        continue;
      }
      // (Text under a field, a sub-bullet or a paragraph, goes with the field it follows.)
      if (fieldKind != want) continue;
      if (heading != null && !headingShown) {
        if (out.length() > 0) out.append('\n');
        out.append(heading).append('\n');
        headingShown = true;
      }
      out.append(line).append('\n');
    }
    return out.toString().trim();
  }
}
