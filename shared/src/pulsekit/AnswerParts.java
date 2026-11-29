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
  public static final String TAB = "Avatars", CREATE_AVATARS = "--create_avatars", CREATE_BACKGROUNDS = "--create_backgrounds", RENDER_AVATARS = "--auto_render_avatars";
  public static final String RENDER_AVATARS_LABEL = "Auto render avatars (with Create avatars and Auto render): when everything else is finished, each avatar text rendered too, in an extra round; its pictures named <answer>_Avatar_img<the avatar's number>";
  public static final String AVATARS_LABEL = "Create avatars automatically: each answer's avatar text (face, hair, clothing...), once processed, into <answer>_Avatar%n.txt in the output folder",
      BACKGROUNDS_LABEL = "Create backgrounds automatically: each answer's background text (background, lighting, setting...), once processed, into <answer>_Background%n.txt in the output folder";
  /** The run's checkboxes, as the last SogniChat run had them. */
  public static volatile boolean avatarsOn, backgroundsOn, renderAvatarsOn;

  /** SogniChat's run: its Avatars tab's checkboxes taken off the arguments and kept for its answers. */
  public static void take(String program, List<String> argv) {
    if (argv == null || !"SogniChat.java".equals(program)) return;
    boolean a = false, b = false;
    while (argv.remove(CREATE_AVATARS)) a = true;
    while (argv.remove(CREATE_BACKGROUNDS)) b = true;
    boolean r = false;
    while (argv.remove(RENDER_AVATARS)) r = true;
    avatarsOn = a;
    backgroundsOn = b;
    renderAvatarsOn = r && a;
    AVATAR_ROUND.clear();
    // A new run: the folder run's entry (if this is one) set again when it begins; the answers' files known afresh.
    ChatFolder.lastLog = null;
    MADE_FOR.clear();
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

  /** Each answer (the chat file's name) -> its avatar and background files {avatar, its place, background, its place} (the batch logs' lines). */
  public static final java.util.Map<String, String[]> MADE_FOR = new java.util.concurrent.ConcurrentHashMap<String, String[]>();

  /** The avatar round to come (Auto render avatars): each avatar file's name -> {its place, its text, the pictures' name}, in order. */
  static final java.util.Map<String, String[]> AVATAR_ROUND = java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<String, String[]>());
  /** As above, kept after the round starts (the batch log's lines for its runs). */
  public static final java.util.Map<String, String[]> AVATAR_ROUND_ALL = new java.util.concurrent.ConcurrentHashMap<String, String[]>();
  /** Each avatar file -> the pictures made from it ({name, place}). */
  static final java.util.Map<String, List<String[]>> AVATAR_IMAGES = new java.util.concurrent.ConcurrentHashMap<String, List<String[]>>();
  /** The entries showing an Avatars and backgrounds block, with their answers (refreshed as the avatar round makes pictures). */
  static final java.util.Map<BatchLog.Entry, List<String>> BLOCKS = java.util.Collections.synchronizedMap(new java.util.IdentityHashMap<BatchLog.Entry, List<String>>());
  public static final String BLOCK_HEAD = "Avatars and backgrounds:";

  /** An avatar written for `answer` (the chat file's name): kept for the avatar round when Auto render avatars is on. */
  public static void forRound(String answer, String avatarName, String avatarAt, String text) {
    if (!renderAvatarsOn || avatarName == null || text == null || text.trim().isEmpty()) return;
    // The picture numbered as its avatar text ("x_Avatar12.txt": "x_Avatar_img12"), running on across runs like it;
    // an avatar with no number: the next free one (%n).
    java.util.regex.Matcher num = Pattern.compile("(?i)^(.*)_Avatar(\\d+)\\.txt$").matcher(avatarName);
    String stem = avatarName.replaceAll("(?i)_Avatar\\d*\\.txt$", "");
    String[] v = {avatarAt, text, num.matches() ? num.group(1) + "_Avatar_img" + num.group(2) : stem + "_Avatar_img%n"};
    AVATAR_ROUND.put(avatarName, v);
    AVATAR_ROUND_ALL.put(avatarName, v);
  }

  /** The avatar round's runs ({avatar file, its text, its pictures' name}), taken (the round runs once). */
  public static List<String[]> avatarRound() {
    List<String[]> out = new ArrayList<String[]>();
    synchronized (AVATAR_ROUND) {
      for (java.util.Map.Entry<String, String[]> e : AVATAR_ROUND.entrySet()) out.add(new String[] {e.getKey(), e.getValue()[1], e.getValue()[2]});
      AVATAR_ROUND.clear();
    }
    return out;
  }

  /** Whether an avatar round waits (Auto render avatars, avatars written). */
  public static boolean roundWaiting() {
    return renderAvatarsOn && !AVATAR_ROUND.isEmpty();
  }

  /** The avatar round made `pictures` (name -> place) from the avatar `avatarName`: kept, and the blocks showing it written again. */
  public static void avatarMade(String avatarName, java.util.Map<String, String> pictures) {
    if (avatarName == null || pictures == null) return;
    List<String[]> pics = new ArrayList<String[]>();
    for (java.util.Map.Entry<String, String> p : pictures.entrySet()) if (MediaDir.kind(p.getKey()) != MediaDir.SOUND) pics.add(new String[] {p.getKey(), p.getValue()});
    AVATAR_IMAGES.put(avatarName, pics);
    List<BatchLog.Entry> entries;
    synchronized (BLOCKS) {
      entries = new ArrayList<BatchLog.Entry>(BLOCKS.keySet());
    }
    for (BatchLog.Entry e : entries) refresh(e);
  }

  /** `e` shows the Avatars and backgrounds block for `answers` too (below a line, after its runs; their files tap-open). */
  public static void showBlock(BatchLog.Entry e, List<String> answers) {
    if (e == null || answers == null) return;
    boolean any = false;
    for (String a : answers) any |= MADE_FOR.containsKey(a);
    if (!any) return;
    synchronized (BLOCKS) {
      List<String> have = BLOCKS.get(e);
      if (have == null) BLOCKS.put(e, have = new ArrayList<String>());
      for (String a : answers) if (!have.contains(a)) have.add(a);
    }
    refresh(e);
  }

  static void refresh(BatchLog.Entry e) {
    List<String> answers;
    synchronized (BLOCKS) {
      List<String> have = BLOCKS.get(e);
      answers = have == null ? new ArrayList<String>() : new ArrayList<String>(have);
    }
    List<String> lines = new ArrayList<String>();
    for (String a : answers) {
      String[] m = MADE_FOR.get(a);
      if (m == null) continue;
      String where = AnswerNames.WHERE.get(a);
      StringBuilder sb = new StringBuilder(where != null ? AnswerNames.nameIn(where) : a).append(BatchLog.ARROW);
      if (m[0] != null) {
        e.file(m[0], m[1]);
        sb.append(m[0]);
        List<String[]> pics = AVATAR_IMAGES.get(m[0]);
        if (pics != null && !pics.isEmpty()) {
          sb.append(BatchLog.ARROW);
          for (int i = 0; i < pics.size(); i++) {
            e.file(pics.get(i)[0], pics.get(i)[1]);
            sb.append(i == 0 ? "" : ", ").append(pics.get(i)[0]);
          }
        }
      }
      if (m[2] != null) {
        e.file(m[2], m[3]);
        sb.append(m[0] != null ? ", " : "").append(m[2]);
      }
      lines.add(sb.toString());
    }
    e.block(BLOCK_HEAD, lines);
  }

  /** What one save of answers made (answer, avatar, its place, background, its place), for the batch log. */
  public static final class Made {
    final List<String[]> rows = new ArrayList<String[]>();

    public void add(String answer, String answerWhere, String avatar, String avatarWhere, String background, String backgroundWhere) {
      this.add(null, answer, answerWhere, avatar, avatarWhere, background, backgroundWhere);
    }

    /** As above, with the chat file's name (`raw`: the logs' blocks find its files by it). */
    public void add(String raw, String answer, String answerWhere, String avatar, String avatarWhere, String background, String backgroundWhere) {
      this.rows.add(new String[] {answer, answerWhere, avatar, avatarWhere, background, backgroundWhere, raw});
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
      List<String> raws = new ArrayList<String>();
      for (String[] r : this.rows) if (r.length > 6 && r[6] != null) raws.add(r[6]);
      if (raws.isEmpty()) {
        synchronized (e) {
          files(e);
          e.tail.add(BatchLog.SEPARATOR);
          e.tail.add(BLOCK_HEAD);
          for (String[] r : this.rows) e.tail.add("  " + line(r));
        }
        e.write();
      } else showBlock(e, raws);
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
      "tattoos", "beard", "physical", "features", "appearance", "head", "brows", "freckles", "build", "attire", "wardrobe", "action", "activity",
      "object", "headwear"};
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
    // A Subject section's prose (not its fields): its sentences sorted into sections of their own (Pose, Clothing...), for the avatar.
    boolean subject = false;
    java.util.Map<String, StringBuilder> sorted = new java.util.LinkedHashMap<String, StringBuilder>();
    for (String line : text.replace("\r", "").split("\n")) {
      Matcher h = HEADING.matcher(line);
      if (h.matches()) {
        flush(sorted, out);
        subject = avatar && (" " + h.group(1).toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ") + " ").contains(" subject ");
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
      } else if (subject && fieldKind == headingKind) {
        Matcher s = SENTENCE.matcher(line.trim());
        while (s.find()) {
          String sentence = s.group().trim();
          String section = sentenceSection(sentence);
          if (section == null || sentence.isEmpty()) continue;
          StringBuilder b = sorted.get(section);
          if (b == null) sorted.put(section, b = new StringBuilder());
          b.append(b.length() == 0 ? "" : " ").append(sentence);
        }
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
    flush(sorted, out);
    return out.toString().trim();
  }

  /** A sentence: up to . ! ? followed by a space or the end (a dot inside a name, "photo.png.jpg", does not end it). */
  static final Pattern SENTENCE = Pattern.compile("(?:[^.!?]|[.!?]+(?=[^\\s.!?\"'\u201d)\\]]))+(?:[.!?]+[\"'\u201d)\\]]*|$)");
  /** A Subject sentence's section, the first that fits (null: about the picture, or nothing for the avatar). */
  static final String[][] SENTENCE_SECTIONS = {
      {"Pose", "\\b(stand|stands|standing|sit|sits|sitting|seated|pose|poses|posing|posture|lean|leans|leaning|kneel|kneels|kneeling|lying|lies|walking|walks|arms?|hands?|legs?|crossed|hips?)\\b"},
      {"Accessories", "\\b(earrings?|necklaces?|jewell?ery|bracelets?|rings?|glasses|sunglasses|watch|piercings?|pendant|choker|bag|handbag|scarf)\\b"},
      {"Clothing", "\\b(wear|wears|wearing|worn|dressed|dress|shirt|top|blouse|jacket|coat|hat|cap|skirt|jeans|trousers|pants|shorts|bikini|swimsuit|outfit|clothing|clothes|garment|sweater|hoodie|suit|gown|shoes|boots|sleeves?)\\b"},
      {"Action", "\\b(holding|holds|biting|bites|eating|eats|drinking|drinks|riding|rides|straddling|straddles|playing|plays|reading|reads|carrying|carries|hugging|hugs|waving|waves|dancing|dances|running|runs|jumping|jumps)\\b"},
      {"Body", "\\b(tattoos?|chest|shoulders?|waist|figure|build|slim|athletic|petite|tall|body)\\b"},
      {"Appearance", "\\b(hair|blonde|brunette|redhead|skin|complexion|eyes?|eyebrows?|eyelashes|lashes|nose|lips|mouth|smile|smiling|teeth|cheeks?|chin|jaw|jawline|face|expression|makeup|young|adult|aged?|woman|man|girl|boy|lady|freckles)\\b"}};
  /** The sections as written: the person first, then how they stand, what they wear. */
  static final String[] SHOWN_ORDER = {"Appearance", "Pose", "Action", "Clothing", "Accessories", "Body"};
  static final Pattern ABOUT_PICTURE = Pattern.compile("(?i)\\b(image|picture|photo|photograph|portrait|frame|framing|camera|shot|close-up|composition|rendering|rendered|depicts|lighting|lit|shadows?|background)\\b");

  static String sentenceSection(String sentence) {
    if (ABOUT_PICTURE.matcher(sentence).find()) return null;
    for (String[] s : SENTENCE_SECTIONS) if (Pattern.compile("(?i)" + s[1]).matcher(sentence).find()) return s[0];
    return null;
  }

  /** The Subject's sorted sentences as sections ("**Pose**" and its sentences), in the sections' order. */
  static void flush(java.util.Map<String, StringBuilder> sorted, StringBuilder out) {
    if (sorted.isEmpty()) return;
    for (String name : SHOWN_ORDER) {
      StringBuilder b = sorted.get(name);
      if (b == null) continue;
      if (out.length() > 0) out.append('\n');
      out.append("**").append(name).append("**\n").append(b).append('\n');
    }
    sorted.clear();
  }
}
