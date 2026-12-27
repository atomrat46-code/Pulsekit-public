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

  public static final String AVATAR = "Avatar editor", BACKGROUND = "Background editor", ACTION = "Action editor";

  /** SogniChat's Avatars tab: its two checkboxes (Pulsekit's, taken off the run). */
  /** SogniChat's bg tab: the background texts' and renders' settings. */
  public static final String BG_TAB = "bg";
  public static final String TAB = "Avatar", CREATE_AVATARS = "--create_avatars", CREATE_BACKGROUNDS = "--create_backgrounds", RENDER_AVATARS = "--auto_render_avatars", RENDER_BACKGROUNDS = "--auto_render_backgrounds", CREATE_ACTIONS = "--create_actions", NO_LORAS = "--avatar_no_loras", AVATAR_MODEL = "--avatar_model", CLEAN_SKIN = "--avatar_clean_skin",
      KEEP_NUDITY = "--keep_nudity";
  /** Avatar render background: what the avatar round's prompts end with (the model makes up a scene when told nothing). */
  public static final String AVATAR_BACKGROUND = "--avatar_background";
  public static final String AVATAR_BACKGROUND_DEFAULT = "plain neutral light gray studio background, no scenery";
  public static final String AVATAR_BACKGROUND_LABEL = "Avatar render background: added to the end of each avatar text Auto render avatars renders (the program's Batch prompt and reference pictures are left out of those runs)";
  public static final String AVATAR_BACKGROUND_HINT = "empty: " + AVATAR_BACKGROUND_DEFAULT + "; none: nothing added";
  /** This run's Avatar render background (what the avatar round's prompts end with; "" none). */
  public static volatile String avatarBackground = AVATAR_BACKGROUND_DEFAULT;

  /** Background render ending (the Avatars tab): its checkbox, and the field with what background renders' prompts end with. */
  public static final String BACKGROUND_END_ON = "--background_ending", BACKGROUND_END = "--background_ending_text";
  public static final String BACKGROUND_END_DEFAULT = "unoccupied, well-kept, tidy place";
  public static final String BACKGROUND_END_ON_LABEL = "Background render ending: a short background text, or one only of light, time of day or mood, ends with the Background render ending field (empty: \"" + BACKGROUND_END_DEFAULT + "\"); a model that puts someone into an empty place is told otherwise (a long text of a place is rendered as it is)";

  /** A background text this short (in words) gets the ending too. */
  public static final int SHORT_BACKGROUND_WORDS = 40;

  /** The ending for this background text: only a short one, or one of light only (the model would make the place up, often with people). */
  public static String backgroundEndFor(String text) {
    if (backgroundEnd == null || backgroundEnd.isEmpty()) return "";
    String plain = text == null ? "" : RX.all(RX.all(text, "\\*\\*[^*]+\\*\\*:?", " "), "[*#]", " ").trim();
    int words = plain.isEmpty() ? 0 : plain.split("\\s+").length;
    return words <= SHORT_BACKGROUND_WORDS || lightOnly(text) ? backgroundEnd : "";
  }
  public static final String BACKGROUND_END_LABEL = "Background render ending: added to the end of each background text Auto render backgrounds renders (with its checkbox ticked)";
  public static final String BACKGROUND_END_HINT = "empty: " + BACKGROUND_END_DEFAULT;
  /** Leave out plain indoor backgrounds (the Avatars tab): a room with nothing in it of note makes no background; Interesting words keep one. */
  public static final String NO_INDOOR = "--background_no_indoor", INTERESTING = "--interesting_words";
  public static final String INTERESTING_DEFAULT = "library, castle, palace, ballroom, cathedral, church, temple, cafe, café, restaurant, cocktail bar, bar counter, pub, nightclub, tavern, neon, stained glass, fireplace, greenhouse, conservatory, aquarium, museum, gallery, theater stage, swimming pool, indoor pool, spa, sauna, mansion, gothic, baroque, art deco, candlelit, lanterns, fairy lights, christmas tree, laboratory, dungeon, spaceship, train carriage, log cabin";
  public static final String NO_INDOOR_LABEL = "Leave out plain indoor backgrounds: a room (walls, curtains, a window, a floor, a chandelier) with nothing outdoors in it, or a bland place (nondescript, minimalist, generic), makes no background, unless it has one of the Interesting words";
  public static final String INTERESTING_LABEL = "Interesting words: an indoor background with one of these is kept (with Leave out plain indoor backgrounds), separated by commas";
  public static final String INTERESTING_HINT = "empty: " + INTERESTING_DEFAULT;
  public static volatile boolean noIndoor;
  public static volatile String interesting = INTERESTING_DEFAULT;

  /** Avatar folder and Background folder (the Avatars tab): where those files go instead of beside the answer ("": beside it). */
  public static final String AVATAR_OUTDIR = "--avatar_outdir", BACKGROUND_OUTDIR = "--background_outdir";
  public static final String AVATAR_OUTDIR_LABEL = "Avatar folder: the avatar renders' pictures (Auto render avatars) go here (a name: a folder in Download, made when missing)";
  public static final String BACKGROUND_OUTDIR_LABEL = "Background folder: the background renders' pictures (Auto render backgrounds) go here (a name: a folder in Download, made when missing)";
  public static final String PART_OUTDIR_HINT = "empty: where the renderer puts its pictures (its Batch folder, or Download); % codes: avatars%ddmmyy";
  public static volatile String avatarOut = "", backgroundOut = "";

  /** This run's folder for avatar (`avatar`) or background texts, as given ("" beside the answer). */
  public static String outFor(boolean avatar) {
    return avatar ? avatarOut : backgroundOut;
  }

  /** Only backgrounds with a place (the Avatars tab): a background text of light, time of day or mood only makes no background. */
  public static final String PLACE_ONLY = "--background_place_only";
  public static final String PLACE_ONLY_LABEL = "Only backgrounds with a place: a background text of light, time of day or mood only (\"The lighting suggests it is daytime\") makes no background; the model would make up a place, often with people in it";
  public static volatile boolean placeOnly;
  /** This run's Background render ending ("" when its checkbox is off). */
  public static volatile String backgroundEnd = "";

  /** What an avatar prompt ends with for the field's value `given` (empty: the default; "none": nothing). */
  public static String backgroundOf(String given) {
    String g = given == null ? "" : given.trim();
    if (g.isEmpty()) return AVATAR_BACKGROUND_DEFAULT;
    return g.equalsIgnoreCase("none") ? "" : g;
  }

  /** An avatar text as the avatar round's prompt: the text, then the background asked for. */
  public static String avatarPrompt(String text, String background) {
    // (Its markdown out: heading lines, stars and bullets; the fields under them say what they are.)
    String t = text == null ? "" : RX.all(RX.all(RX.all(text, "(?m)^\\s*(?:[*\\-+]\\s+)?\\*\\*[^*]+\\*\\*\\s*:?\\s*$", "").replace("*", ""), "(?m)^\\s*[-+]\\s+", ""), "\\s+", " ").trim();
    String b = background == null ? "" : background.trim();
    if (b.isEmpty()) return t;
    return t.isEmpty() ? b : RX.all(t, "[\\s.]+$", "") + ". " + b.substring(0, 1).toUpperCase(Locale.ROOT) + b.substring(1) + (b.endsWith(".") ? "" : ".");
  }

  public static final String NO_LORAS_LABEL = "No LoRAs in avatar and background renders: their runs leave out the program's LoRAs (--loras none); a LoRA made for people can draw one into an empty scene";
  public static final String CLEAN_SKIN_TEXT = "clean dry skin, matte natural complexion";
  public static final String CLEAN_SKIN_LABEL = "Clean dry skin: avatar renders' prompts end with \"" + CLEAN_SKIN_TEXT + "\" (before the Avatar render background): a model that adds wet or shiny skin by itself is told otherwise";
  /** This run's Clean dry skin (avatar renders, Render). */
  public static volatile boolean cleanSkin;
  public static final String AVATAR_MODEL_LABEL = "Model for avatar and background renders (SogniPadd's --model; LoRAs only with the Krea 2 ones)";
  /** This run's model for the avatar and background renders ("": the program's own). */
  public static volatile String avatarModel = "";
  /** This run's No LoRAs (avatar and background renders, Render). */
  public static volatile boolean noLoras;
  public static final String ACTIONS_LABEL = "Create actions: each answer's action text too (<answer>_Action<n>.txt; not rendered): what she does, her pose and the other people, taken out of the avatar text";
  public static final String RENDER_BACKGROUNDS_LABEL = "Auto render backgrounds (with Create backgrounds and Auto render): each background text rendered as it is in the extra round too (the program's Batch prompt and reference pictures left out); its pictures named <answer>_Background_img<the background's number>";
  public static final String KEEP_NUDITY_LABEL = "Keep nudity descriptions: avatar texts keep the sentences about nudity (topless, bare breasts...); unticked they are left out";
  public static final String RENDER_AVATARS_LABEL = "Auto render avatars (with Create avatars and Auto render): when everything else is finished, each avatar text rendered too, in an extra round; its pictures named <answer>_Avatar_img<the avatar's number>";
  public static final String AVATARS_LABEL = "Create avatars automatically: each answer's avatar text (face, hair, clothing...), once processed, into <answer>_Avatar%n.txt in the output folder",
      BACKGROUNDS_LABEL = "Create backgrounds automatically: each answer's background text (background, lighting, setting...), once processed, into <answer>_Background%n.txt in the output folder";
  /** The run's checkboxes, as the last SogniChat run had them. */
  public static volatile boolean avatarsOn, backgroundsOn, renderAvatarsOn, renderBackgroundsOn, actionsOn;
  /** Auto render random avatars: each Random_Avatar file rendered in the avatar round too. */
  public static final String RENDER_RANDOMS = "--auto_render_randoms";
  public static final String RENDER_RANDOMS_LABEL = "Auto render random avatars (with Random avatar and Auto render): each Random_Avatar file rendered in the extra round too; its pictures named Random_Avatar_img<its number>";
  public static volatile boolean renderRandomsOn;
  /** Process backgrounds only (the bg tab): the answers' background texts into the database's Background table, nothing else done with them. */
  public static final String BACKGROUNDS_ONLY = "--process_backgrounds_only";
  public static final String BACKGROUNDS_ONLY_LABEL = "Process backgrounds only: each answer's background text goes into the Background table (Avatar editor > File > Background editor) and nothing else is done with the answers: no files, groups or renders";
  /** Process actions (the Avatar tab): the answers' action texts into the database's Action table, as they are. */
  public static final String PROCESS_ACTIONS = "--process_actions";
  public static final String PROCESS_ACTIONS_LABEL = "Process actions: each answer's action text (what she does, her pose, the other people) goes into the Action table as it is (Avatar editor > File > Action editor)";
  public static volatile boolean backgroundsOnly, processActions;
  /** Process backgrounds only's line for each read answer. */
  public static String backgroundsOnlySaid(int k, int of, String source, String bg, boolean added) {
    return "Process backgrounds only: answer " + k + " of " + of + " (" + source + "): "
        + (bg == null || bg.trim().isEmpty() ? "no background in it" : added ? "its background added to the Background table" : "its background is in the Background table already")
        + "; nothing else written";
  }

  /** The Background table written: Process backgrounds only, or Do not render's both tables. */
  public static volatile boolean backgroundTable;

  /** Keep nudity descriptions (Avatars tab): off, the avatar text's sentences about nudity are left out. */
  public static volatile boolean keepNudity;

  /** SogniChat's run: its Avatars tab's checkboxes taken off the arguments and kept for its answers. */
  public static void take(String program, List<String> argv) {
    // (New settings: the parts made under the old ones forgotten.)
    synchronized (PARTS) {
      PARTS.clear();
    }
    if (argv == null || !"SogniChat.java".equals(program)) return;
    boolean a = false, b = false;
    while (argv.remove(CREATE_AVATARS)) a = true;
    while (argv.remove(CREATE_BACKGROUNDS)) b = true;
    boolean ac = false;
    while (argv.remove(CREATE_ACTIONS)) ac = true;
    AutoRender.takeUseLoraOff(argv);
    boolean cs = false;
    while (argv.remove(CLEAN_SKIN)) cs = true;
    cleanSkin = cs;
    boolean nl = false;
    while (argv.remove(NO_LORAS)) nl = true;
    noLoras = nl;
    actionsOn = ac;
    boolean r = false, k = false;
    // Avatar render background (its value after it; a value starting "--" is the next switch).
    String bg = null;
    for (int at = argv.indexOf(AVATAR_BACKGROUND); at >= 0; at = argv.indexOf(AVATAR_BACKGROUND)) {
      argv.remove(at);
      bg = at < argv.size() && !argv.get(at).startsWith("--") ? argv.remove(at) : "";
    }
    avatarBackground = backgroundOf(bg);
    avatarOut = valueOf(argv, AVATAR_OUTDIR);
    backgroundOut = valueOf(argv, BACKGROUND_OUTDIR);
    boolean ni = false;
    while (argv.remove(NO_INDOOR)) ni = true;
    noIndoor = ni;
    String iw = valueOf(argv, INTERESTING);
    interesting = iw.isEmpty() ? INTERESTING_DEFAULT : iw;
    boolean po = false;
    while (argv.remove(PLACE_ONLY)) po = true;
    placeOnly = po;
    boolean beOn = false;
    while (argv.remove(BACKGROUND_END_ON)) beOn = true;
    String be = null;
    for (int at = argv.indexOf(BACKGROUND_END); at >= 0; at = argv.indexOf(BACKGROUND_END)) {
      argv.remove(at);
      be = at < argv.size() && !argv.get(at).startsWith("--") ? argv.remove(at) : "";
    }
    backgroundEnd = !beOn ? "" : be == null || be.trim().isEmpty() ? BACKGROUND_END_DEFAULT : be.trim();
    String am = "";
    for (int at = argv.indexOf(AVATAR_MODEL); at >= 0; at = argv.indexOf(AVATAR_MODEL)) {
      argv.remove(at);
      am = at < argv.size() && !argv.get(at).startsWith("--") ? argv.remove(at).trim() : "";
    }
    avatarModel = am;
    while (argv.remove(RENDER_AVATARS)) r = true;
    boolean rb = false;
    while (argv.remove(RENDER_BACKGROUNDS)) rb = true;
    while (argv.remove(KEEP_NUDITY)) k = true;
    keepNudity = k;
    avatarsOn = a;
    String wl = valueOf(argv, WordLists.TOKEN);
    WordLists.inUse = wl.isEmpty() ? null : wl;
    boolean ra = false;
    while (argv.remove(RANDOM_AVATAR)) ra = true;
    if (ra != randomAvatarOn) RandomTraits.restart();
    randomAvatarOn = ra;
    boolean sg = false;
    while (argv.remove(TextReady.SEND_GROUP_ON)) sg = true;
    TextReady.sendGroupOn = sg;
    boolean as = false;
    while (argv.remove(AutoRender.AUTOSEND_IMAGE)) as = true;
    boolean nr = false;
    while (argv.remove(AutoRender.NO_RENDER)) nr = true;
    AutoRender.noRender = nr;
    if (nr) as = false;
    boolean[] files = new boolean[AutoRender.NR_FILES.length];
    for (int i = 0; i < files.length; i++) while (argv.remove(AutoRender.NR_FILES[i])) files[i] = true;
    AutoRender.writeAnswer = !nr || files[0];
    AutoRender.writeAvatar = !nr || files[1];
    AutoRender.writeBackground = !nr || files[2];
    AutoRender.writeAction = !nr || files[3];
    AutoRender.writeRandom = !nr || files[4];
    while (argv.remove(AutoRender.AUTOSEND2)) {}
    Chains.strip(argv);
    AutoRender.autosendImage = as;
    backgroundsOn = b;
    boolean bo = false;
    while (argv.remove(BACKGROUNDS_ONLY)) bo = true;
    backgroundsOnly = bo;
    boolean pa = false;
    while (argv.remove(PROCESS_ACTIONS)) pa = true;
    // Do not render's both tables: Action and Background entries written, Process backgrounds only overridden.
    boolean nt = false;
    while (argv.remove(AutoRender.NR_TABLES)) nt = true;
    nt = nt && nr;
    if (nt) backgroundsOnly = bo = false;
    processActions = pa || nt;
    backgroundTable = bo || nt;
    // Process backgrounds only: no answer, avatar, action or random files, no groups, no renders.
    if (bo) {
      AutoRender.noRender = true;
      AutoRender.autosendImage = false;
      AutoRender.writeAnswer = AutoRender.writeAvatar = AutoRender.writeBackground = AutoRender.writeAction = AutoRender.writeRandom = false;
      TextReady.sendGroupOn = false;
      WordLists.inUse = null;
      avatarsOn = backgroundsOn = actionsOn = false;
    }
    renderAvatarsOn = r && a && !AutoRender.noRender;
    boolean rr = false;
    while (argv.remove(RENDER_RANDOMS)) rr = true;
    renderRandomsOn = rr && ra && !AutoRender.noRender;
    renderBackgroundsOn = rb && b && !AutoRender.noRender;
    AVATAR_ROUND.clear();
    // A new run: the folder run's entry (if this is one) set again when it begins; the answers' files known afresh.
    ChatFolder.lastLog = null;
    MADE_FOR.clear();
  }

  /** A switch's value taken off the arguments (its last; "" when not there or empty). */
  static String valueOf(List<String> argv, String token) {
    String v = "";
    for (int at = argv.indexOf(token); at >= 0; at = argv.indexOf(token)) {
      argv.remove(at);
      v = at < argv.size() && !argv.get(at).startsWith("--") ? argv.remove(at).trim() : "";
    }
    return v;
  }

  /** "Testi_43 - photo5_Avatar12.txt" for the answer "Testi_43 - photo5.txt" (%n: the next number, counted on across runs). */
  public static String fileName(String answerName, boolean avatar) {
    return fileName(answerName, avatar ? "Avatar" : "Background");
  }

  /** As above for a part named `part` ("Avatar", "Background", "Action"). */
  public static String fileName(String answerName, String part) {
    String stem = answerName == null ? "answer" : RX.all(answerName, "(?i)\\.txt$", "");
    return stem + "_" + part + nextNumber(part) + ".txt";
  }

  static synchronized int nextNumber(boolean avatar) {
    return nextNumber(avatar ? "Avatar" : "Background");
  }

  static synchronized int nextNumber(String part) {
    java.io.File f = new java.io.File(Logs.dir(), part.toLowerCase(Locale.ROOT) + "-number.txt");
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
    forRound(answer, avatarName, avatarAt, text, true);
  }

  /** As above for an avatar (`avatar`) or a background (Auto render backgrounds: rendered as it is). */
  public static void forRound(String answer, String avatarName, String avatarAt, String text, boolean avatar) {
    // (A Random_Avatar file: rendered with Auto render random avatars, not Auto render avatars.)
    boolean random = avatar && avatarName != null && RX.matches(avatarName, "(?i)Random_Avatar\\d*\\.txt");
    if (!(random ? renderRandomsOn : avatar ? renderAvatarsOn : renderBackgroundsOn) || avatarName == null || text == null || text.trim().isEmpty()) return;
    // The picture numbered as its text ("x_Avatar12.txt": "x_Avatar_img12"), running on across runs like it;
    // one with no number: the next free one (%n).
    String part = avatar ? "_Avatar" : "_Background";
    java.util.regex.Matcher num = RX.p("(?i)^(.*)" + part + "(\\d+)\\.txt$").matcher(avatarName);
    String stem = avatarName.replaceAll("(?i)" + part + "\\d*\\.txt$", "");
    String[] v = {avatarAt, text, num.matches() ? num.group(1) + part + "_img" + num.group(2) : stem + part + "_img%n", avatar ? "avatar" : "background"};
    AVATAR_ROUND.put(avatarName, v);
    AVATAR_ROUND_ALL.put(avatarName, v);
  }

  /** The avatar round's runs ({avatar file, its text, its pictures' name}), taken (the round runs once). */
  public static List<String[]> avatarRound() {
    List<String[]> out = new ArrayList<String[]>();
    synchronized (AVATAR_ROUND) {
      for (java.util.Map.Entry<String, String[]> e : AVATAR_ROUND.entrySet()) out.add(new String[] {e.getKey(), e.getValue()[1], e.getValue()[2], e.getValue().length > 3 ? e.getValue()[3] : "avatar"});
      AVATAR_ROUND.clear();
    }
    return out;
  }

  /** Stop batch: the avatar round waiting left out (how many); it does not start after a stopped batch. */
  public static int dropRound() {
    synchronized (AVATAR_ROUND) {
      int n = AVATAR_ROUND.size();
      AVATAR_ROUND.clear();
      return n;
    }
  }

  /** Whether an avatar round waits (Auto render avatars, avatars written). */
  public static boolean roundWaiting() {
    return (renderAvatarsOn || renderBackgroundsOn || renderRandomsOn) && !AVATAR_ROUND.isEmpty();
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
        List<String[]> bpics = AVATAR_IMAGES.get(m[2]);
        // (The action text after it, below.)
        if (bpics != null && !bpics.isEmpty()) {
          sb.append(BatchLog.ARROW);
          for (int i = 0; i < bpics.size(); i++) {
            e.file(bpics.get(i)[0], bpics.get(i)[1]);
            sb.append(i == 0 ? "" : ", ").append(bpics.get(i)[0]);
          }
        }
      }
      if (m.length > 5 && m[4] != null) {
        e.file(m[4], m[5]);
        sb.append(m[0] != null || m[2] != null ? ", " : "").append(m[4]);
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
      this.add(raw, answer, answerWhere, avatar, avatarWhere, background, backgroundWhere, null, null);
    }

    /** As above, with the action text (Create actions). */
    public void add(String raw, String answer, String answerWhere, String avatar, String avatarWhere, String background, String backgroundWhere, String action, String actionWhere) {
      this.rows.add(new String[] {answer, answerWhere, avatar, avatarWhere, background, backgroundWhere, raw, action, actionWhere});
    }

    /** The files written (avatars and backgrounds). */
    public int count() {
      int n = 0;
      for (String[] r : this.rows) n += (r[2] != null ? 1 : 0) + (r[4] != null ? 1 : 0) + (r.length > 7 && r[7] != null ? 1 : 0);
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
        if (r.length > 7 && r[7] != null) e.file(r[7], r[8]);
      }
    }

    static String line(String[] r) {
      StringBuilder sb = new StringBuilder(r[0]).append(BatchLog.ARROW);
      if (r[2] != null) sb.append(r[2]);
      if (r[4] != null) sb.append(r[2] != null ? ", " : "").append(r[4]);
      if (r.length > 7 && r[7] != null) sb.append(r[2] != null || r[4] != null ? ", " : "").append(r[7]);
      return sb.toString();
    }
  }

  static final String[] AVATAR_WORDS = {"breasts", "breast", "nipples", "areolas", "proportions", "face", "facial", "hair", "hairline", "eye", "eyes", "eyebrow", "eyebrows", "eyelash", "eyelashes", "glasses", "nose", "nostril", "nostrils", "mouth",
      "lip", "lips", "smile", "teeth", "skin", "complexion", "forehead", "cheek", "cheeks", "chin", "jaw", "jawline", "ear", "ears", "expression", "makeup", "make-up",
      "clothing", "clothes", "outfit", "garment", "garments", "dress", "shirt", "top", "jacket", "coat", "jewelry", "jewellery", "earring", "earrings", "necklace",
      "accessories", "accessory", "hat", "subject", "person", "body", "pose", "posture", "age", "gender", "neck", "shoulders", "hands", "hand", "nails", "tattoo",
      "tattoos", "beard", "physical", "features", "appearance", "head", "brows", "freckles", "build", "attire", "wardrobe", "action", "activity",
      "object", "headwear", "tears", "anatomy", "torso", "woman", "girl", "man", "exposed", "chest", "positioning", "position", "legs", "arms", "wings", "wing", "gown", "costume", "decolletage", "fairy", "skirt", "lingerie", "robe", "armor", "armour", "accents", "figure", "props", "styling",
      // (Her, by what she is in the picture: "The Rider" on the rooster, "The Princess".)
      "rider", "lady", "heroine", "princess", "queen", "bride", "dancer", "mermaid", "elf", "witch", "angel", "goddess", "nymph", "warrior", "knight", "character",
      // (The people a picture is of: "Main Subjects", "The Female", "Characters", "Foreground Figures".)
      "subjects", "characters", "figures", "female", "women", "girls"};
  static final String[] BACKGROUND_WORDS = {"background", "backdrop", "lighting", "light", "lights", "scenery", "scene", "setting", "environment", "location",
      "sky", "weather", "atmosphere", "surroundings", "landscape", "room", "interior", "exterior", "place", "mood", "ambience", "ambiance", "time", "season",
      "foreground", "objects", "architecture", "nature", "colour", "color", "palette", "shadows", "technical", "artistic",
      // (The picture's planes and sides: "Midground", "Middle Ground", "Center", "Left Side", "Right Side"; a heading naming her
      // too, "Face (Left Side)", stays hers: her words win a tie.)
      "midground", "mid-ground", "middleground", "ground", "center", "centre", "side", "sides", "walls", "wall", "windows", "window", "floor", "furniture"};

  /** Random avatar (the Avatar tab): a Random_Avatar file made from every RandomTraits.EVERY avatar texts of a batch (its Configure: the properties). */
  public static final String RANDOM_AVATAR = "--random_avatar";
  public static final String RANDOM_AVATAR_LABEL = "Random avatar (with Create avatars): after every " + RandomTraits.EVERY + " avatar texts, a Random_Avatar file made from them (each property ticked in Configure from one of them, picked at random); in the batch log; rendered with Auto render random avatars";
  public static volatile boolean randomAvatarOn;

  /** Cut into model: the Model collection, a subcollection a section, its texts there. */
  public static final String CUT_INTO_MODEL = "Cut into model", MODEL = "Model";

  /** The words of an action heading ("Action", "Pose", "Body Position", "Interaction"). */
  static final String[] ACTION_WORDS = {"act", "action", "actions", "activity", "pose", "posing", "posture", "position", "positions", "positioning", "interaction", "movement", "gesture", "stance"};

  /** Whether a heading is about what she does (an action word, and no other part of her: "Pose", not "Pose and Attire"). */
  static boolean actionHeading(String name) {
    String low = " " + RX.all(name.toLowerCase(Locale.ROOT), "[^a-z\\-]+", " ") + " ";
    boolean action = false;
    for (String w : ACTION_WORDS) action |= low.contains(" " + w + " ");
    if (!action) return false;
    java.util.Set<String> acts = new java.util.HashSet<String>(java.util.Arrays.asList(ACTION_WORDS));
    // (What she holds goes with what she does: "Props and Action" is an action heading; "Props" alone stays hers.)
    // ("Subject and Action", "Action and Subject Matter", "Subject and Activity": the subject is who does it.)
    for (String w : AVATAR_WORDS) if (!acts.contains(w) && !w.equals("body") && !w.equals("props") && !w.equals("subject") && !w.equals("subjects") && !w.equals("figures") && !w.equals("anatomy") && !w.equals("characters") && !w.equals("matter") && !w.equals("physical") && low.contains(" " + w + " ")) return false;
    return true;
  }

  /** Whether a sentence is about what she does: her pose or action, or the other person with her. */
  static boolean actionSentence(String sentence, boolean twoPeople) {
    // (A garment that hugs her body is how it fits, not something she does.)
    sentence = RX.all(sentence, "(?i)\\bhug(?:s|ging)?\\s+(?:her\\s+)?(?:torso|body|figure|curves|hips|waist|frame|form|chest|legs|bust)", "fits");
    if (OBJECT_SENTENCE.matcher(sentence).find()) return true;
    if (twoPeople && (OTHER_PERSON.matcher(sentence).find() || HIS_SENTENCE.matcher(sentence).find())) return true;
    if (THIRD.matcher(sentence).find()) return true;
    if (ABOUT_PICTURE.matcher(sentence).find()) return false;
    // Her pose or action as much as anything else in it ("The woman is positioned on a sofa": pose, not appearance).
    int act = 0, other = 0;
    for (int si = 0; si < SENTENCE_SECTIONS.length; si++) {
      String[] s = SENTENCE_SECTIONS[si];
      // (Each made once: made again for every sentence, a folder's answers took minutes.)
      Matcher m = sectionPattern(si).matcher(sentence);
      int n = 0;
      while (m.find()) n++;
      if (s[0].equals("Pose") || s[0].equals("Action")) act += n;
      // (What she wears or holds is her look: "In her left hand, she holds a tan handbag" stays hers.)
      else if ((s[0].equals("Clothing") || s[0].equals("Accessories")) && n > 0) return false;
      else other = Math.max(other, n);
    }
    return act > 0 && act >= other;
  }

  /** A sentence about the photograph itself (a selfie, the camera's angle, "the image"): in neither part. */
  static final Pattern PHOTO_SENTENCE = RX.p("(?i)\\b(?:selfie|(?:camera|slight|low|high|eye-level)\\s+angle|(?:the|this)\\s+(?:image|photo(?:graph)?|picture|shot)\\b)");
  static final Pattern HOLDING = RX.p("(?i)\\b(?:fingers?|hands?|palms?|grip\\w*|grasp\\w*|wrap\\w*|support\\w*|hold\\w*|cradl\\w*|clutch\\w*|cups?|saucers?|glass(?:es)?|mugs?|bottles?)\\b");
  static final Pattern NAILS = RX.p("(?i)\\b(?:nails?|fingernails?|manicured?|manicure)\\b");

  /** A sentence about her look alone (her nails, makeup, clothes, jewellery), nothing she does or holds in it. */
  static boolean lookSentence(String sentence) {
    if (OBJECT_SENTENCE.matcher(sentence).find() || actionSentence(sentence, false)) return false;
    // Her hands on what she holds ("Her fingers wrap around the cup"): what she does, not her look (her nails aside).
    if (HOLDING.matcher(sentence).find() && !NAILS.matcher(sentence).find()) return false;
    String s = sentenceSection(sentence);
    return s != null && !s.equals("Pose") && !s.equals("Action");
  }

  /**
   * Create actions: the avatar text ({avatar, action}) split: an action heading's section ("Pose", "Action", "Body Position")
   * and the sentences about what she does elsewhere (her pose, the other people) into the action text; the rest stays hers.
   */
  public static String[] withActions(String text) {
    String full = partWith(text, true, true);
    boolean twoPeople = HER.matcher(text == null ? "" : text).find() && RX.p("(?i)\\b(?:he|his|him)\\b").matcher(text).find();
    StringBuilder av = new StringBuilder(), ac = new StringBuilder();
    Pattern label = RX.p("^(\\s*[*\\-+]\\s+\\*\\*([^*]+)\\*\\*:?\\s*)(.*)$");
    String heading = null;
    boolean sectionAction = false, sectionActs = false;
    for (String line : full.split("\n", -1)) {
      Matcher hm = HEADING.matcher(line);
      if (hm.matches()) {
        heading = line;
        sectionAction = actionHeading(hm.group(1)) || otherHeading(hm.group(1)) || kind(hm.group(1)) == 0 && !mixed(hm.group(1));
        // (What she does, Props and Action: its sentences about her look alone, her painted nails, stay hers.)
        sectionActs = actionHeading(hm.group(1)) && !otherHeading(hm.group(1));
        av.append('\n').append(line).append('\n');
        ac.append('\n').append(line).append('\n');
        continue;
      }
      if (line.trim().isEmpty()) continue;
      Matcher lm = label.matcher(line);
      boolean fieldAction = lm.matches() && (actionHeading(lm.group(2)) || twoPeople && OTHER_PERSON.matcher(lm.group(2)).find() && !HER.matcher(lm.group(2)).find());
      if (sectionAction && !sectionActs || fieldAction) {
        ac.append(line).append('\n');
        continue;
      }
      String head = lm.matches() ? lm.group(1) : line.substring(0, line.length() - RX.all(line, "^\\s*(?:[*\\-+]\\s+)?", "").length());
      String body = lm.matches() ? lm.group(3) : line.substring(head.length());
      StringBuilder a = new StringBuilder(), b = new StringBuilder();
      Matcher sm = SENTENCE.matcher(body);
      while (sm.find()) {
        String sentence = sm.group().trim();
        if (sentence.isEmpty()) continue;
        // (About the photo, a selfie, the camera's angle: in neither.)
        if (sectionActs && (PHOTO_SENTENCE.matcher(sentence).find() || VISIBLE_IN_CORNER.matcher(sentence).find())) continue;
        // (What the frame's cut left of a sentence, "Her legs.": nothing she does.)
        if (sectionActs && RX.matches(sentence, "(?i)^\\W*her\\s+[\\w-]+\\W*$")) continue;
        StringBuilder to = (sectionActs ? !lookSentence(sentence) : actionSentence(sentence, twoPeople)) ? b : a;
        to.append(to.length() == 0 ? "" : " ").append(sentence);
      }
      if (a.length() > 0) av.append(head).append(a).append('\n');
      if (b.length() > 0) ac.append(head).append(b).append('\n');
    }
    // How they are placed, from a sentence of the place's ("They are positioned on a surface that appears to be a bed"): the action text's too.
    StringBuilder placed = new StringBuilder();
    Matcher all = SENTENCE.matcher(RX.all((text == null ? "" : text), "(?m)^\\s*(?:[*\\-+]\\s+)?\\*\\*[^*]+\\*\\*:?", " "));
    while (all.find()) {
      String act = placedAction(all.group());
      if (act != null && ac.indexOf(act) < 0 && placed.indexOf(act) < 0) placed.append(placed.length() == 0 ? "" : " ").append(act);
    }
    if (placed.length() > 0) ac.append("\n**Position**\n").append(placed).append('\n');
    return new String[] {mergeSame(TextReady.emptyHeadingsOut(av.toString())), mergeSame(TextReady.emptyHeadingsOut(ac.toString()))};
  }

  /** The action text (Create actions) of an answer's text, or "". */
  public static String actionPart(String text) {
    if (text == null) return "";
    String key = "c" + actionsOn + placeOnly + noIndoor + keepNudity + cleanSkin + "|" + interesting;
    synchronized (PARTS) {
      String[] had = PARTS.get("\u0001" + text);
      if (had != null && had[0].equals(key)) return had[1];
    }
    String base = withActions(text)[1];
    String made = rescuedActions(text, base);
    synchronized (PARTS) {
      PARTS.put("\u0001" + text, new String[] {key, made});
    }
    return made;
  }

  /** The viewer's side and the frame's place in a sentence of what she does: "(on the viewer's left)", "slightly closer to the center of the image". */
  static final Pattern RESCUE_VIEWER = RX.p("(?i)\\s*\\((?:on\\s+)?the\\s+viewer.?s\\s+(?:left|right)\\)|,?\\s*(?:slightly\\s+)?(?:closer\\s+to|near|toward|towards|in)\\s+the\\s+(?:center|centre|edge|bottom|top|middle)[^,.;]*?\\b(?:image|frame)\\b|,?\\s*(?:slightly\\s+)?out\\s+of\\s+(?:full\\s+)?view|\\s*(?:to|on|at)\\s+the\\s+(?:far\\s+)?(?:left|right|bottom|top)(?:\\s+(?:side|edge|corner|half))?\\s+of\\s+the\\s+(?:image|frame)|^\\s*in\\s+the\\s+[\\w-]+(?:\\s+[\\w-]+)?\\s+of\\s+the\\s+(?:frame|image)\\s*,\\s*");

  /**
   * The answer's sentences of what she does that went into no part ("Her left hand rests flat on the car's hood", "A young woman
   * ... is walking through a lush garden"): into the action text, under their heading, the viewer's side and the frame cut.
   */
  static String rescuedActions(String text, String base) {
    if (!hasHeadings(text) || scenery(text) && !backgroundHeadingsOnly(text)) return base;
    String used = plainWords(base + "\n" + part(text, true) + "\n" + part(text, false));
    boolean twoPeople = HER.matcher(text).find() && RX.p("(?i)\\b(?:he|his|him)\\b").matcher(text).find();
    StringBuilder add = new StringBuilder();
    String heading = null;
    StringBuilder mine = new StringBuilder();
    for (String line : inlineSplit(text).split("\n")) {
      Matcher h = HEADING.matcher(line);
      if (h.matches()) {
        if (heading != null && mine.length() > 0) add.append("\n**").append(heading).append("**\n").append(mine.toString().trim()).append('\n');
        heading = RX.all(h.group(1), "[:\\s]+$", "").trim();
        mine.setLength(0);
        continue;
      }
      if (heading == null || line.trim().isEmpty()) continue;
      String body = stopSpaced(RX.all(line, "^\\s*[*\\-+]\\s+", "").replace("**", "").trim());
      Matcher m = UNSORTED_SENTENCE.matcher(body);
      while (m.find()) {
        String sentence = m.group().trim();
        if (plainWords(sentence).length() < 3 || inParts(sentence, used)) continue;
        String bare = RX.first(sentence, "^(?:[A-Z][A-Za-z /&-]{0,30}:\\s+)+", "");
        // ("Subject Her arms are...", "The Male Subject * Position: A male subject...": the leftover field name off.)
        if (RX.p("(?i)^(?:the\\s+)?(?:male\\s+|female\\s+|main\\s+)?subject\\b").matcher(bare).lookingAt()) {
          Matcher sl = SUBJECT_LEAD.matcher(bare);
          if (sl.lookingAt() && sl.end() < bare.length()) bare = bare.substring(sl.end());
        }
        // ("The image is sexually explicit, showing the man's ..." -> "The man's ...")
        bare = actionLead(bare);
        String put = RESCUE_VIEWER.matcher(bare).replaceAll("");
        put = RX.first(FRAME_WORDS.matcher(put).replaceAll(""), "^[\\s,;:.-]+", "").trim();
        Matcher fl = RX.p("^([A-Z][A-Za-z /&-]{0,30}):\\s+").matcher(sentence);
        boolean thingField = fl.lookingAt() && THING_HEADING.matcher(fl.group(1)).find() && !HER_HEADING.matcher(fl.group(1)).find();
        // (A sexual act, whoever the sentence starts with, "A hand is visible, gripping...", "One man ... engaging in anal sex": what
        // she does with them, the action's: the Action table's texts in a Random avatar sit under its title, no action heading.)
        boolean sexAct = keepNudity && SEX_ACT.matcher(put).find() || PARTNER_POSE.matcher(put).find();
        boolean actHead = actionHeading(heading) || fl.lookingAt() && actionHeading(fl.group(1)) || thingField || sexAct;
        if (thingField) put = RX.first(put, "(?i)^dominating\\s+the\\s+(?:center|centre|middle|foreground|frame)(?:\\s+of\\s+the\\s+(?:image|frame|picture))?\\s+(?:is|are)\\s+", "");
        if (put.isEmpty() || !actHead && !RESCUE_SHE.matcher(put).lookingAt() && !RX.p("(?i)^\\W*(?:a|the)\\s+(?:[\\w-]+\\s+){0,2}?(?:woman|girl)\\b").matcher(put).find()) continue;
        // ("She is positioned in a cowgirl position, straddling the male figure": what she does with him is hers to do.)
        boolean herAct = sexAct || RESCUE_SHE.matcher(put).lookingAt() && RX.p("(?i)\\b(?:straddl\\w*|cowgirl|riding|penetrat\\w*|kiss(?:es|ing)?|embrac\\w*|hugg?(?:s|ing))\\b").matcher(put).find();
        if (!keepNudity && NUDITY.matcher(put).find() || !actHead && !herAct && (OTHER_PERSON.matcher(put).find() || RESCUE_PERSON_ELSE.matcher(put).find())) continue;
        if (!thingField && !sexAct && !actionSentence(put, twoPeople) && !RESCUE_DOES.matcher(put).find()) continue;
        put = Character.toUpperCase(put.charAt(0)) + put.substring(1);
        if (!RX.matches(put, ".*[.!?]$")) put = put + ".";
        if (put.split("\\s+").length < 4 || inParts(put, used)) continue;
        mine.append(mine.length() == 0 ? "" : " ").append(put);
      }
    }
    if (heading != null && mine.length() > 0) add.append("\n**").append(heading).append("**\n").append(mine.toString().trim()).append('\n');
    if (add.length() == 0) return base;
    return (base.trim().isEmpty() ? "" : RX.all(base, "\\s+$", "") + "\n") + RX.first(add.toString(), "^\\n", base.trim().isEmpty() ? "" : "\n");
  }

  /**
   * A background sentence's own words: "The Main Subject (Foreground) A low stone parapet", "* Behind her: Against a wall, a plant...",
   * "Midground and Trees: * The main subject is a grove of trees", "Subject and Composition The background is...", "... visible behind
   * the characters": the field names, bullets and the people around it off.
   */
  static String bgBare(String bare) {
    String b = bare;
    for (int i = 0; i < 3; i++) b = RX.first(RX.first(b, "^\\s*[*\\-+]\\s+", ""), "^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)", "");
    b = RX.first(b, "(?i)^(?:the\\s+)?(?:main\\s+)?subject\\s*\\((?:foreground|background|midground)\\)\\s+", "");
    b = RX.first(b, "^(?:Subject|Composition|Setting|Scene|Background|Environment)(?:\\s+and\\s+[A-Z][a-z]+)?\\s+(?=The\\b)", "");
    b = RX.first(b, "(?i)^(?:the\\s+)?main\\s+subject\\s+(?:is|are)\\s+", "");
    b = RX.all(b, "(?i),?\\s+(?:behind|beside|next\\s+to|near|around)\\s+the\\s+(?:characters|figures|people|couple|pair|two)\\b", "");
    // ("Beyond her, the ocean stretches...", "Fine sand covers the ground, compacted where she lies": the place without her.)
    b = RX.first(b, "(?i)^(?:beyond|behind|around|near|beside|above|below|in\\s+front\\s+of|next\\s+to)\\s+her,?\\s+", "");
    // ("The surface she lies on is a low office table", "Shallow water surrounding her": the thing itself.)
    b = RX.first(b, "(?i)^(?:the\\s+)?(?:surface|ground|floor|bed|spot|place|area|bench|chair|sofa|seat|table|blanket|towel|rock)\\s+(?:that\\s+|on\\s+which\\s+|where\\s+)?she\\s+[\\w-]+(?:\\s+(?:on|in|at|against|upon))?\\s+(?:is|are)\\s+", "");
    // ("A gray sofa is to her left, its armrest under her lifted foot": the sofa to the left; what her body does on it, the action's.)
    b = RX.all(b, "(?i),?\\s+(?:its|with\\s+its|the)\\s+[\\w-]+(?:\\s+[\\w-]+)?\\s+(?:under|beneath|underneath|against|supporting|behind|holding|touching)\\s+her\\b[^,.;]*", "");
    b = RX.all(b, "(?i)\\b(to|on)\\s+her\\s+(left|right)\\b", "$1 the $2");
    b = RX.all(b, "(?i),?\\s+(?:surrounding|around|beneath|under|underneath|behind|beside|below|above|in\\s+front\\s+of|next\\s+to)\\s+her\\b", "");
    b = RX.all(b, "(?i),?\\s+(?:[\\w-]+\\s+)?(?:where|on\\s+which|in\\s+which)\\s+she\\s+[\\w-]+(?:\\s+(?:on|in|at))?(?=[,.;]|$)", "");
    return b.isEmpty() ? bare : Character.toUpperCase(b.charAt(0)) + b.substring(1);
  }

  /** Things of a place OP_STRONG_PLACE does not name: rocks, clouds, a shoreline, a cabinet, a jar. */
  static final Pattern BG_THING = RX.p("(?i)\\b(?:rocks?|rocky|stones?|pebbles|boulders?|lichen|crevices?|cliffs?|peaks?|hills?|clouds?|cumulus|stratocumulus|horizon|shore|coast\\w*|sand|dunes?|waterfall|trunks?|canopy|branches|bush(?:es)?|shrubs?|potted|cabinet|tv\\s+stand|dresser|nightstand|decanter|bottles?|jars?|vase|candles?|rug|carpet|mirror|parapet|lamp|doors|closets?|wardrobes?|ground|snow|ice|ocean|horizon|grove|pot|terracotta)\\b");

  /** A sexual act described (Keep nudity descriptions): the action's, whoever the sentence names first. */
  static final Pattern SEX_ACT = RX.p("(?i)\\b(?:penetrat\\w*|intercourse|(?:anal|oral|vaginal)\\s+sex|sex\\s+act|vaginally|anally|straddl\\w*|thrust\\w*|fellatio|cunnilingus|blowjob|handjob"
      + "|penis|cock|dick|shaft|scrotum|testicles|vaginas?|vaginal|vulva|labia(?:\\s+m(?:ajora|inora))?|clitoris|pussy|anus|rectum|genitals?|genital\\s+area|orgasm\\w*|ejaculat\\w*"
      + "|dildo|sex\\s+toy|vibrator|between\\s+her\\s+(?:legs|thighs))\\b"
      + "|\\b(?:grip\\w*|hold\\w*|strok\\w*|touch\\w*|lick\\w*|suck\\w*)\\b[^.;]{0,40}\\b(?:breasts?|nipples?|buttocks?)\\b"
      // ("Her nipples are bare, erect, and being sucked by a man": the same done to them, said the other way round.)
      + "|\\b(?:breasts?|nipples?|buttocks?)\\b[^.;]{0,40}\\b(?:being\\s+)?(?:gripped|held|stroked|touched|licked|sucked|kissed|fondled|groped|squeezed|caressed)\\s+by\\b");

  /** "He is behind her, with his hand resting near her hip", "a male figure is positioned beneath her": where her partner is, the action's. */
  static final Pattern PARTNER_POSE = RX.p("(?i)\\b(?:he|the\\s+man|a\\s+man|one\\s+man|another\\s+man|a\\s+second\\s+man|the\\s+other\\s+man|the\\s+male|a\\s+male(?:\\s+figure)?|the\\s+male\\s+figure|male\\s+figure|her\\s+partner|the\\s+partner)\\s+(?:is\\s+)?(?:positioned\\s+|standing\\s+|kneeling\\s+|lying\\s+)?(?:directly\\s+)?(?:behind|beneath|underneath|under|on\\s+top\\s+of|in\\s+front\\s+of|beside|next\\s+to|between)\\s+her\\b|\\blegs\\s+spread\\b");

  /**
   * How the picture is framed: its shot (close-up, portrait, headshot, full-body, waist-up), the crop and the camera ("The image is a
   * medium close-up from the chest up", "shot from a low angle", "The framing is tight on her face"). These sentences are in no
   * part on purpose (the picture itself): they go to the Framing table instead (Avatar_Randomizer's Mode).
   */
  static final Pattern FRAMING_SENTENCE = RX.p("(?i)\\b(?:close-?up|extreme\\s+close|medium\\s+(?:close|shot|long|wide)|headshot|head-and-shoulders|head\\s+and\\s+shoulders|portrait\\s+(?:shot|orientation|format|photo\\w*)|"
      + "full[- ](?:body|length)\\s+(?:shot|portrait|photo\\w*|view|image)|three-quarter\\s+(?:shot|view|length)|waist[- ]up|chest[- ]up|from\\s+the\\s+(?:waist|chest|knees|hips|shoulders)\\s+up|"
      + "(?:wide|long|tight|cowboy|establishing)\\s+shot|cropped\\s+(?:at|just|above|below|to)|the\\s+(?:framing|crop|composition)\\s+(?:is|shows|focuses|centers|centres)|framed\\s+(?:from|tightly|at|so)|"
      + "(?:low|high|eye[- ]level|overhead|bird.?s[- ]eye|dutch|side)\\s+angle|shot\\s+from\\s+(?:above|below|behind|the\\s+side|a\\s+\\w+\\s+angle)|over[- ]the[- ]shoulder|point[- ]of[- ]view|pov\\b|"
      + "(?:the\\s+)?camera\\s+(?:is|looks|angle|faces|captures|frames|is\\s+positioned)|selfie|mirror\\s+selfie|rule\\s+of\\s+thirds|centered\\s+in\\s+the\\s+frame|fills\\s+the\\s+frame)\\b");

  /** A camera sentence: where the camera is around her (front, side, behind) or how high (eye level, above, below). */
  static final Pattern CAMERA_SENTENCE = RX.p("(?i)\\b(?:(?:low|high|eye[- ]level|overhead|bird.?s[- ]eye|worm.?s[- ]eye|dutch|side|camera|shooting|three-quarter|oblique)\\s+angle|"
      + "(?:shot|seen|viewed|photographed|captured|taken)\\s+from\\s+(?:above|below|behind|the\\s+(?:side|front|back|left|right|ground)|her\\s+(?:left|right|side)|a\\s+(?:low|high|slight|side)|directly\\s+(?:above|below)|ground\\s+level|eye\\s+level)|"
      + "at\\s+(?:her\\s+)?(?:eye|waist|hip)[- ]level|waist[- ]level\\s+(?:shot|view|camera)|point[- ]of[- ]view|pov|first[- ]person\\s+(?:view|perspective)|eye[- ]level\\s+(?:shot|view|camera)|over[- ]the[- ]shoulder|bird.?s[- ]eye\\s+view|worm.?s[- ]eye\\s+view|top[- ]down\\s+view|"
      + "(?:the\\s+)?camera\\s+(?:is\\s+(?:positioned|placed|low|high|behind|above|below|at)|looks\\s+(?:up|down)|angle)|looking\\s+(?:up|down)\\s+at\\s+her|her\\s+back\\s+(?:is\\s+)?to\\s+the\\s+camera|"
      + "(?:faces|facing)\\s+the\\s+camera|(?:in|from\\s+a)\\s+(?:side\\s+)?profile\\s+view)\\b");
  /** A shot's size (close-up, full body...): a sentence with one is a framing sentence also when it says the camera too. */
  static final Pattern SHOT_SIZE = RX.p("(?i)\\b(?:close-?up|headshot|head[- ]and[- ]shoulders|portrait|full[- ](?:body|length)|three-quarter\\s+(?:shot|length)|waist[- ]up|chest[- ]up|"
      + "from\\s+the\\s+(?:waist|chest|knees|hips|shoulders)\\s+up|(?:wide|long|tight|cowboy|establishing|medium)\\s+shot|cropped|framed|framing|fills\\s+the\\s+frame)\\b");

  /** A pose sentence: how she holds her body (she stands, sits, kneels, lies, leans...). */
  static final Pattern POSE_SENTENCE = RX.p("(?i)\\b(?:she|her\\s+body|the\\s+woman|the\\s+girl)\\b[^.!?]{0,40}\\b(?:stands?|standing|sits?|sitting|seated|kneels?|kneeling|lies|lying|lays|laying|reclines?|reclining|leans?|leaning|"
      + "crouch(?:es|ing)?|squat(?:s|ting)?|poses?|posing|perched|sprawled|curled\\s+up|propped)\\b|\\b(?:posture|pose|stance)\\s+(?:is|of)\\b|\\b(?:her\\s+)?weight\\s+(?:on|shifted)\\b|\\bcontrapposto\\b");

  /** The pose sentences of an answer (POSE_SENTENCE), each once, their field names off; "" when none. */
  public static String posePart(String text) {
    return partSentences(text, POSE_SENTENCE, null);
  }

  /** The camera sentences of an answer (CAMERA_SENTENCE), each once, their field names off; "" when none. */
  public static String cameraPart(String text) {
    return partSentences(text, CAMERA_SENTENCE, null);
  }

  /** The framing sentences of an answer (FRAMING_SENTENCE), each once, their field names off; "" when none. */
  public static String framingPart(String text) {
    // (Only the camera said: the Camera table's, not this.)
    return partSentences(text, FRAMING_SENTENCE, CAMERA_SENTENCE);
  }

  /** An answer's sentences that `want` finds, each once (one that `cameraOnly` finds and no shot size does left out). */
  static String partSentences(String text, Pattern want, Pattern cameraOnly) {
    if (text == null || text.isEmpty()) return "";
    java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<String>();
    for (String line : inlineSplit(text).split("\n")) {
      if (HEADING.matcher(line).matches()) continue;
      String body = stopSpaced(RX.all(line, "^\\s*[*\\-+]\\s+", "").replace("**", "").trim());
      Matcher m = UNSORTED_SENTENCE.matcher(body);
      while (m.find()) {
        String sentence = RX.first(m.group().trim(), "^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)+", "").trim();
        if (sentence.length() < 12 || sentence.length() > 300 || !want.matcher(sentence).find()) continue;
        if (cameraOnly != null && cameraOnly.matcher(sentence).find() && !SHOT_SIZE.matcher(sentence).find()) continue;
        out.add(Character.toUpperCase(sentence.charAt(0)) + sentence.substring(1));
      }
    }
    return String.join(" ", out);
  }

  /** "moist.A man inserts...": a sentence's stop with no space after it (a text joined by hand) split there. */
  static String stopSpaced(String body) {
    return body.indexOf('.') < 0 && body.indexOf('!') < 0 && body.indexOf('?') < 0 ? body : RX.all(body, "(?<=[a-z]{2})([.!?])(?=[A-Z][a-z])", "$1 ");
  }

  /** "Subject 1 (Woman) Her...", "The Male Subject * Position: A male...": a field's leftover name before the sentence. */
  static final Pattern SUBJECT_LEAD = RX.p("(?i)^(?:(?:the\\s+)?(?:male\\s+|female\\s+|main\\s+)?subject(?:\\s+\\d+)?(?:\\s*\\([^)]*\\))?(?:\\s+and\\s+\\w+)?\\s+)?(?:[*\\-+]\\s+)?(?:[A-Z][A-Za-z /&-]{0,30}:\\s+)?");

  /** What she does: her hands, her body's place, walking, holding. */
  static final Pattern RESCUE_DOES = RX.p("(?i)\\b(?:tongue|protrud\\w*|extends?|extending|penetration|genitals|vagina|phallus|penis|contact|kiss(?:es|ing)?|licking|straddl\\w*|embrac\\w*|weight|shifted|hands?|arms?|fingers|rests?|resting|holds?|holding|leans?|leaning|walk(?:s|ing)?|sits?|sitting|seated|stands?|standing|kneel(?:s|ing)?|lies|lying|reclin(?:es|ing|ed)|carr(?:ies|ying)|grips?|gripping|touch(?:es|ing)|reach(?:es|ing)|raised|crossed|placed)\\b");

  /**
   * What of an answer went into none of its parts (avatar, action, background): {heading, its sentences left out}, a heading
   * of which nothing was used or the sentences of it that were not. The text before the first heading ("Based on the image
   * provided...") is not counted. Kept in the Not sorted log: a heading or a word the parts do not know yet, or a sentence an
   * Auto-exclude rule could take.
   */
  public static List<String[]> unsorted(String text) {
    List<String[]> out = new ArrayList<String[]>();
    if (text == null || text.trim().isEmpty()) return out;
    String used = plainWords(part(text, true) + "\n" + part(text, false) + "\n" + actionPart(text));
    String heading = null;
    StringBuilder left = new StringBuilder();
    for (String line : text.replace("\r", "").split("\n")) {
      Matcher h = HEADING.matcher(line);
      if (h.matches()) {
        if (heading != null && left.length() > 0) out.add(new String[] {heading, left.toString().trim()});
        heading = RX.all(h.group(1), "[:\\s]+$", "").trim();
        left.setLength(0);
        continue;
      }
      if (heading == null || line.trim().isEmpty()) continue;
      // (A field's name with its text: "*   **Hair:** Long and red." -> "Hair: Long and red.")
      String body = stopSpaced(RX.all(line, "^\\s*[*\\-+]\\s+", "").replace("**", "").trim());
      Matcher m = UNSORTED_SENTENCE.matcher(body);
      while (m.find()) {
        String sentence = m.group().trim();
        String p = plainWords(sentence);
        if (p.length() < 3) continue;
        if (inParts(sentence, used)) continue;
        // (Placed with its clause about her cut off, or "The image is a portrait of" taken off.)
        String bare = bgBare(RX.first(sentence, "^[A-Z][A-Za-z /&-]{0,30}:\\s+", ""));
        String cut = RESCUE_AND_HER.matcher(RESCUE_HER_CLAUSE.matcher(bare).replaceAll("")).replaceAll("").trim();
        String framed = FRAME_WORDS.matcher(RESCUE_FRAME.matcher(bare).replaceFirst("")).replaceAll("").trim();
        String through = placeOf(RX.first(bare, "^(?:[A-Z][A-Za-z /&-]{0,30}:\\s+)+", ""));
        if (through.length() > 5) through = Character.toUpperCase(through.charAt(0)) + through.substring(1);
        if (cut.length() > 10 && used.contains(plainWords(cut)) || framed.length() > 10 && used.contains(plainWords(framed))
            || through.length() > 5 && used.contains(plainWords(through))
            || through.length() > 5 && plainWords(backgroundOnly("**x**\n" + through + "\n").replace("**x**", "").trim()).length() > 5
                && used.contains(plainWords(backgroundOnly("**x**\n" + through + "\n").replace("**x**", "").trim()))
            || HAIR_THE.matcher(bare).lookingAt() && used.contains(plainWords(hairSubject(bare)))
            || !seenOf(bare).equals(bare) && plainWords(seenOf(bare)).length() > 5 && used.contains(plainWords(seenOf(bare)))
            || !actionLead(bare).equals(bare) && plainWords(actionLead(bare)).length() > 5 && used.contains(plainWords(actionLead(bare)))
            || used.contains(plainWords(RX.first(bare, "(?i)^(?:the\\s+subject|the\\s+woman|the\\s+model)\\s+(has|wears|is|looks|appears)\\b", "She $1"))) && RX.p("(?i)^(?:the\\s+subject|the\\s+woman|the\\s+model)\\s").matcher(bare).find()
            || heading != null && (heading.toLowerCase(Locale.ROOT).contains("hair") || HAIR_STATE.matcher(bare).find()) && RX.matches(bare, "(?is)^(?:it|they)\\s+(?:is|are|appears?|looks?|seems?)\\b.*") && used.contains(plainWords(hairSubject(bare)))) continue;
        // (Left out by the parts' own rules: not listed.)
        if (onPurpose(sentence)) continue;
        left.append(left.length() == 0 ? "" : " ").append(sentence);
      }
    }
    if (heading != null && left.length() > 0) out.add(new String[] {heading, left.toString().trim()});
    return out;
  }

  /** A sentence (a dot inside "f/1.8" or "photo.png" does not end it). */
  static final Pattern UNSORTED_SENTENCE = TextReady.SENTENCE_END;

  /** Not listed in Not sorted, the parts leave it out on purpose (ONE_PURPOSE_SAID). */
  public static final String ON_PURPOSE_SAID = "Not listed, left out on purpose: a plain backdrop (nothing to render), the picture itself (framing, composition, "
      + "aesthetic, depth of field), the camera's view (worm's-eye, from ground level), the art style (cartoon, comic), sounds, what she lies or kneels on (under her), "
      + "light or shadows on her, nudity (unless Keep nudity descriptions), other people, empty field names.";
  static final Pattern OP_PLAIN = RX.p("(?i)\\b(?:plain|solid|neutral|seamless|simple|uniform|flat|mottled|muted|gradient|out[- ]of[- ]focus|blurr?(?:ed|y)|bokeh|vignette|depth\\s+of\\s+field|backdrop)\\b");
  static final Pattern OP_BACKDROP = RX.p("(?i)\\b(?:background|backdrop|wall|studio|focus|bokeh|depth\\s+of\\s+field)\\b");
  static final Pattern OP_STRONG_PLACE = RX.p("(?i)\\b(?:castle|tower|mountains?|building|mansion|chateau|trees?|street|road|car|aircraft|plane|windows?|staircase|flag|garden|park|city|beach|sea|ocean|sky|forest|fields|lake|river|bridge|room|furniture|sofa|bed|door|stairs|balcony|battlements?|aircraft|airplane|vehicle|flags?|standards?|griffin|heraldic|carvings?|stonework|railings?|handrails?|staircase|interior|lawn|surfboard|flowers?|roses?|lavender|palms?|pillow|velvet|grass|foliage|hedges?|cabin|doorway|path|pathway|parapet|alley|alleyway|avenue|facade|fa\\u00e7ade|balconies|chairs?|armrests?|plants?|leaves|vegetation|greenery|trellis|poles?|floor|shoreline|pillar|plaza|banners?|ivy|vines?|moss|structure|roof|entrance|niches?|arch(?:es|way)?|columns?|dome|fountain|statues?|vehicles|cars|road|railing|aircraft|sedan|airplane|fuselage|jets?|helicopters?|yachts?|fence|gate|seats?|bench|chandelier|fixtures?|desert|tropical|jungle|meadow|climate|sunny\\s+day|pipe|wooden\\s+surface|table|desk|cloth|office|supermarket|drugstore|store|shop|retail|kitchen|bathroom|bedroom|living\\s+room|gym|cafe|restaurant|hotel|library|classroom|marina|harbou?r|dock|pier|horses|sandy|counter|springtime|spring|summer|autumn|winter|hedges?|greenery|brick\\s+wall|high-rise|cart|linens|pillars|columns|event|exhibition|gallery|museum|party|ballroom|gala|corridor|hallway|snowflakes|towels?|slat|fronds|cushions?|couch|armchair|banister|balustrade|spindles|water|waves|pool|shelving|sconces?|framed\\s+(?:[\\w-]+\\s+){0,3}?print|curtains?|drapes|monitor|keyboard|computer|shelf|shelves|bookshelf|papers|balloon|cobblestones?|cobblestone)\\b");
  static final Pattern OP_PICTURE = RX.p("(?i)\\b(?:aesthetic|composition|rule\\s+of\\s+thirds|catchlights?|editorial|advertisement|juxtaposition|photograph(?:y|ed|er)?|studio[- ](?:style|quality)|portrait|vertically\\s+oriented|framed|framing|frame|quadrant|off-center|off-frame|viewer'?s?|focal\\s+point|sharp\\s+focus|in\\s+focus|lens|shot|look\\s+(?:is|of))\\b");
  static final Pattern OP_LIGHT = RX.p("(?i)\\b(?:lighting|light|lit|shadows?|shadowed|glow|glowing|glints?|highlight\\w*|catchlights?|illuminat\\w*|halo|rim\\s+lighting|casts?|sun|sunlight|daylight|sunny|backlit|backlighting|tones?|palette|hues?|reflections?|reflection\\s+dot)\\b");
  /** The picture's look, its cut or its camera: "The overall mood is serious", "The image cuts off at her chest". */
  static final Pattern OP_PICTURE2 = RX.p("(?i)\\b(?:mood|cinematic|emulates|visual\\s+style|cuts?\\s+off|portion\\s+of\\s+(?:the\\s+)?(?:image|frame)|camera|point\\s+of\\s+view|rotated|aspect\\s+ratio|brand(?:\\s+name)?|crops?|cropped|styling|fashion\\s+(?:trend|photography|week)|aesthetic|photography|perspective|symmetrical\\s+and\\s+proportionate|centered|centred|orientation|gr[ae]yscale|monochrome|sepia|black\\s+and\\s+white|(?:artistic|art|photographic|realistic|painterly)\\s+style|highly\\s+detailed)\\b|^\\W*only\\b.*\\bvisible\\b|^\\W*(?:the\\s+)?(?:overall\\s+)?(?:style|tone|atmosphere)\\b");
  static final Pattern OP_ON_HER = RX.p("(?i)\\b(?:faces|bodies|subjects'?|her|she|face|cheeks?|chin|nose|neck|jaw(?:line)?|eyes|subject|features|woman|model|skin|hair|character)\\b");

  /** Whether the parts leave this sentence out on purpose (see ON_PURPOSE_SAID). */
  /** "Her legs are partially visible in the lower-left corner": where the frame cuts her, nothing she does or looks like. */
  static final Pattern VISIBLE_IN_CORNER = RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*her\\s+[\\w\\s-]{1,30}?\\s+(?:is|are)\\s+(?:partially\\s+|partly\\s+|only\\s+)?visible\\s+(?:in|at|near)\\s+the\\s+[\\w\\s-]*?(?:corner|edge|bottom|top)\\s*[.!]?$");

  /** "At the bottom of the shadow silhouette, the outlines of a sleeve and an arm": someone's shadow, no place. */
  static boolean shadowOfPerson(String t) {
    return RX.p("(?i)\\b(?:shadow|silhouette)\\b").matcher(t).find() && RX.p("(?i)\\b(?:arms?|hands?|sleeves?|fingers|head|silhouette)\\b").matcher(t).find()
        && !OP_STRONG_PLACE.matcher(t).find();
  }

  static final Pattern CAM_VIEW = RX.p("(?i)\\b(?:worm|bird)['\u2019]?s[- ]eye\\b|\\b(?:seen\\s+|viewed\\s+)?from\\s+(?:the\\s+)?ground\\s+level\\b|\\bcamera\\s+(?:looking|tilted|angled)\\s+(?:up|down)\\b|\\b(?:seen|viewed)\\s+from\\s+(?:far\\s+)?(?:below|above|a\\s+low|a\\s+high)\\b");
  static final Pattern ART_LOOK = RX.p("(?i)\\b(?:cartoon|comic|anime|manga|cel)(?:[- ](?:style|yellow|like|book))?\\b|\\bdrawn\\s+in\\b|\\bcolou?r\\s+blocks\\b|\\bbold\\s+(?:black\\s+)?outlines\\b");
  static final Pattern SOUNDS = RX.p("(?i)\\b(?:quiet|silent|silence|sounds?|noises?|noisy|humm?(?:s|ing)?|echo(?:es|ing)?)\\b");
  static final Pattern UNDER_HER = RX.p("(?i)\\b(?:beneath|under|underneath|below)\\s+her(?:\\s+(?:torso|body|back|knees|hips|stomach|belly|legs|feet|chest|head))?\\b");

  static boolean onPurpose(String s) {
    String t = s.trim();
    if (RX.matches(t, "^[^.!?]{0,80}:\\s*$") || RX.all(t, "[A-Z][A-Za-z /&-]{0,30}:\\s*", "").trim().isEmpty()) return true;
    if (!keepNudity && NUDITY.matcher(t).find()) return true;
    // (The camera's view of the place, "A bedroom seen from ground level, looking up (worm's-eye view)": the camera's, the room said elsewhere.)
    if (CAM_VIEW.matcher(t).find()) return true;
    // (The art style, "drawn in the same cartoon style", "flat, bright, cartoon-style color blocks": the picture's look.)
    if (ART_LOOK.matcher(t).find()) return true;
    // (Sounds, "The scene is quiet except for the movement of her body": nothing to render.)
    if (SOUNDS.matcher(t).find() && !OP_STRONG_PLACE.matcher(t).find()) return true;
    // (What she lies or kneels on, "A dark leather sofa runs horizontally under her torso": her action's.)
    if (UNDER_HER.matcher(t).find()) return true;
    boolean strong = OP_STRONG_PLACE.matcher(t).find();
    if (OP_BACKDROP.matcher(t).find() && OP_PLAIN.matcher(t).find() && !strong) return true;
    if (RESCUE_SHOT.matcher(t).lookingAt()) return true;
    // ("The image has square dimensions": the picture's shape.)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:the\\s+)?(?:image|picture|photo)\\s+(?:has|is\\s+in|is)\\s+(?:an?\\s+)?(?:square|portrait|landscape|vertical|horizontal|wide|tall|[0-9]+:[0-9]+)\\s+(?:dimensions|format|orientation|aspect(?:\\s+ratio)?|shape|ratio|crop)\\s*[.!]?$").matcher(t).find()) return true;
    // ("The image is a tight headshot"; "black outlines ... stippling and hatched lines ... cel-shaded": how the picture is made.)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:the\\s+)?(?:image|picture|photo|shot)\\s+is\\s+an?\\s+(?:[\\w-]+\\s+){0,2}?(?:headshot|close-?up|portrait|selfie|bust(?:-up)?\\s+shot|full-body\\s+shot|medium\\s+shot|wide\\s+shot)\\s*[.!]?$").matcher(t).find()) return true;
    if (!strong && RX.p("(?i)\\b(?:stippl\\w*|cross-?hatch\\w*|hatch(?:ed|ing)\\s+lines|cel-shad\\w*|line\\s*work|line\\s+art|(?:black|bold|thick)\\s+outlines|brush\\s*strokes|smooth\\s+gradients)\\b").matcher(t).find()) return true;
    if (OP_PICTURE.matcher(t).find() && !strong) return true;
    // ("A slow orbit around her from her left, worm's-eye view": the camera's move, no place.)
    if (RX.p("(?i)\\b(?:orbit(?:s|ing)?\\s+around|worm['\u2019]s[- ]eye|bird['\u2019]s[- ]eye|three-quarter\\s+angle|dolly|pans?\\s+(?:left|right|across)|tilts?\\s+(?:up|down)|push(?:es)?\\s+in|pulls?\\s+out|tracking\\s+shot|crane\\s+shot|handheld)\\b").matcher(t).find() && !strong) return true;
    // ("No other objects in the floor area": nothing there to render.)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:there\\s+(?:is|are)\\s+)?(?:no\\s+other|nothing\\s+else|no\\s+(?:objects|items|furniture|props))\\b").matcher(t).find()) return true;
    if (OP_PICTURE2.matcher(t).find() && (!strong || OP_ON_HER.matcher(t).find())) return true;
    // ("The perspective is at eye level, looking down the path, creating a vanishing point": the camera's, whatever it looks at.)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:the\\s+)?(?:perspective|viewpoint|vantage\\s+point|camera\\s+angle|angle|composition|framing|shot)\\s+(?:is|was)\\b").matcher(t).find()
        || RX.p("(?i)\\bvanishing\\s+point\\b").matcher(t).find()) return true;
    if (OP_LIGHT.matcher(t).find() && OP_ON_HER.matcher(t).find()) return true;
    // (The blur alone, "The background is softly out of focus, emphasizing the railing": no place behind it but what she's in front of.)
    if (RX.p("(?i)\\b(?:sexual|erotic|intimate|romantic)\\s+(?:encounter|act|scene|moment|situation)\\b").matcher(t).find() && !strong) return true;
    if (RX.p("(?i)\\bgives?\\s+(?:the\\s+)?(?:image|photo|picture|shot|it)\\b").matcher(t).find() && !strong) return true;
    // (What it does for her in the picture, "keeping the sole focus on the subject"; the picture's impression, tone, tint and lines.)
    if (RX.p("(?i)\\b(?:focus|attention|eye)\\s+(?:\\w+\\s+){0,2}?on\\s+(?:the\\s+)?(?:subject|her|woman|model)\\b").matcher(t).find() && !strong) return true;
    if (RX.p("(?i)\\b(?:overall\\s+(?:impression|feel|feeling|mood|vibe|effect)|(?:image|photo|picture|scene)\\s+(?:conveys|evokes|exudes)|overall\\b[^.]*\\btone)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)\\b(?:tint|cast|grade|grading|tone|hue|glow)\\s+(?:to|over|on)\\s+the\\s+(?:overall\\s+|whole\\s+|entire\\s+)?(?:image|photo|picture)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)\\b(?:one-point\\s+perspective|converging\\s+lines|leading\\s+lines|vanishing\\s+point)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)\\b(?:depth\\s+of\\s+field|out[\\s-]+of[\\s-]+focus|soft\\s+focus|bokeh|blurr?(?:ed|y)?)\\b").matcher(t).find()
        && !OP_STRONG_PLACE.matcher(placeOf(RX.first(t, "^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)+", ""))).find()) return true;
    // ("These background branches and trees are completely out of focus, ... bokeh highlights": the blur, nothing to render.)
    if (RX.p("(?i)\\b(?:completely|entirely|heavily|very|totally)\\s+(?:out[\\s-]+of[\\s-]+focus|blurr?ed)\\b").matcher(t).find()) return true;
    if (placeOnly && lightOnly(t)) return true;
    // (The picture's colours, "The overall color palette is warm", and a studio's light: nothing to place.)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:the\\s+)?(?:overall\\s+)?colou?r\\s+(?:palette|scheme|grading|tones?)\\b").matcher(t).find() && !strong) return true;
    if (RX.p("(?i)\\bstudio\\b").matcher(t).find() && !strong) return true;
    if (RX.p("(?i)\\bcolou?r\\s+palette\\b").matcher(t).find() && !strong) return true;
    // (A selfie or the camera's angle; a person's shadow, "the outlines of what might be a sleeve and an arm".)
    if (RX.p("(?i)\\b(?:selfie|(?:high|low|slightly\\s+high|slightly\\s+low|eye[\\s-]level)\\s+angle)\\b").matcher(t).find()) return true;
    if (shadowOfPerson(t)) return true;
    // (Someone else, "a flight attendant in a dark uniform at the top of the stairs": other people, not hers nor the place's.)
    if (THIRD.matcher(t).find() && !HER.matcher(t).find()) return true;
    // ("The image is explicit"; "The image has a high color saturation": the picture's, nothing to draw.)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*the\\s+(?:image|picture|photo)\\s+is\\s+(?:sexually\\s+|very\\s+|highly\\s+)?explicit\\s*[.!]?$").matcher(t).find()) return true;
    if (RX.p("(?i)\\b(?:image|picture|photo)\\s+has\\s+(?:a\\s+|an\\s+)?(?:[\\w-]+\\s+){0,2}?(?:colou?r\\s+)?(?:saturation|contrast|grain|exposure|sharpness|resolution|white\\s+balance)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:she|the\\s+woman|the\\s+subject)\\s+is\\s+(?:shown|seen|captured|depicted|framed)\\s+in\\s+an?\\s+(?:[\\w-]+\\s*,?\\s*){0,3}?(?:close-up|closeup|medium\\s+shot|full-body\\s+shot|shot)\\b").matcher(t).find()) return true;
    // (The picture's aesthetic, mood or concept; "It appears as though"; "A distinct feature of the image is".)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:the\\s+)?(?:overall\\s+)?(?:aesthetic|mood|atmosphere|vibe|tone|feel)\\s+is\\b").matcher(t).find()) return true;
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:this|the)\\s+(?:image|picture|photo)\\s+(?:epitomizes|embodies|captures\\s+the\\s+essence|exemplifies|represents|evokes|conveys)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*it\\s+(?:appears|seems|looks)\\s+as\\s+(?:though|if)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:a|the|one)\\s+(?:distinct|notable|striking|key|prominent|unique)\\s+(?:feature|element|detail)\\s+of\\s+the\\s+(?:image|picture|photo)\\b").matcher(t).find()) return true;
    // ("She is oriented slightly to the left"; "The woman is the primary focus of the image".)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:she|the\\s+woman|the\\s+subject)\\s+is\\s+(?:oriented|angled|turned|positioned|placed)\\s+(?:slightly\\s+|mostly\\s+)?(?:(?:to(?:ward)?s?|on)\\s+the\\s+)?(?:left|right|center|centre|camera)\\W*$").matcher(t).find()) return true;
    if (RX.p("(?i)\\b(?:primary|main|central|principal)\\s+(?:focus|subject|focal\\s+point)\\s+of\\s+the\\s+(?:image|picture|photo|composition|frame)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:the\\s+)?overall\\s+(?:image|photo|picture|shot)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)\\b(?:image|photo|picture|scene|shot)\\s+has\\s+(?:the|a|an)\\s+(?:[\\w,-]+\\s+){0,4}?(?:feel|look|vibe|quality|air|atmosphere|mood|ambiance|ambience|tone)\\b").matcher(t).find() && !OP_STRONG_PLACE.matcher(t).find()) return true;
    // (An artwork's means, "vibes" of a film, her anatomy said in general, "It appears viscous", the water line at her chest.)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*the\\s+(?:artwork|illustration|rendering|painting|drawing|artist)\\s+(?:utilizes|uses|employs|has|features|shows)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)\\bvibes?\\b|\\b(?:visibility\\s+of|prominence\\s+of)\\s+her\\s+anatomy\\b|\\bwater\\s*line\\s+is\\s+(?:visible\\s+)?(?:just\\s+)?(?:at|around)\\s+her\\b").matcher(t).find()) return true;
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*it\\s+(?:appears|looks|seems)\\s+(?:slightly\\s+|very\\s+)?[\\w-]+\\s*[.!]?$").matcher(t).find() && !HAIR_STATE.matcher(t).find()) return true;
    if (RX.p("(?i)\\b(?:light\\s+effect|lens\\s+flare|light\\s+leak|flare|glare|haze|effect)\\s+(?:across|over|on)\\s+the\\s+(?:image|frame|picture|photo)\\b").matcher(t).find()) return true;
    // (What is not there, "There are no texts or logos"; a field name left alone, "Physical Features*"; her legs "visible in the corner".)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*there\\s+(?:are|is)\\s+no\\b").matcher(t).find()) return true;
    if (RX.matches(t, "^\\W*[\\w /&()-]{1,40}\\*+\\s*$")) return true;
    if (VISIBLE_IN_CORNER.matcher(t).find()) return true;
    // (A line or band along the picture's edge; "The lower half shows explicit nudity", which says nothing to draw.)
    if (RX.p("(?i)\\b(?:band|border|bar|strip|stripe|line|vignette)\\b[^.]*\\bedge\\s+of\\s+the\\s+(?:image|frame|picture|photo)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)\\b(?:shows|depicts|contains|features|includes)\\s+(?:explicit\\s+|full\\s+|partial\\s+|frontal\\s+)*(?:nudity|sexual\\s+content)\\s*[.!]?$").matcher(t).find()) return true;
    // ("She is depicted from the upper thighs up": the frame's cut, not her.)
    if (RX.p("(?i)\\b(?:depicted|shown|captured|photographed|framed|visible|seen|cropped)\\s+from\\s+(?:the\\s+)?(?:(?:upper|lower|mid)[\\s-]+)?(?:thighs?|waist|hips?|chest|knees?|shoulders?|torso|bust|neck)\\s+(?:up|upward|upwards|down)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:he|his|the\\s+man|a\\s+man|the\\s+other\\s+person|another\\s+person)\\b").matcher(t).find()) return true;
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:the\\s+)?(?:photo|image|picture|shot|it)\\s+(?:is|was|appears\\s+to\\s+(?:be|have\\s+been))\\s+taken\\s+(?:outdoors|outside|indoors|inside)\\s*[.!]?$").matcher(t).find()) return true;
    // ("The subject is posed indoors": no place named, nothing to draw.)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*(?:she|the\\s+subject|the\\s+woman|the\\s+model)\\s+(?:is|appears\\s+to\\s+be|seems\\s+to\\s+be)\\s+(?:posed\\s+|positioned\\s+|standing\\s+|sitting\\s+|seated\\s+|photographed\\s+)?(?:indoors|outdoors|inside|outside)\\s*[.!]?$").matcher(t).find()) return true;
    // ("This isolated the subject", "This keeps the focus on her face": what the sentence before does to the picture.)
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*this\\s+(?:enhances?|highlights?|accentuates?|brings?|lends?|softens?|flatters?|isolat\\w*|keeps?|kept|draws?|drew|helps?|makes?|made|creates?|created|adds?|gives?|emphasi[sz]es?|focuses)\\b").matcher(t).find()) return true;
    // (Contrast with her hair or shirt; a cluster of light on her cheek: the picture's light on her.)
    if (RX.p("(?i)\\bcontrast\\b").matcher(t).find() && (HER.matcher(t).find() || RX.p("(?i)\\b(?:subject|stand\\s+out)\\b").matcher(t).find())) return true;
    if (RX.p("(?i)\\bmakes?\\s+(?:her|the\\s+subject|the\\s+woman)\\s+stand\\s+out\\b").matcher(t).find()) return true;
    // (Two people together, "two individuals in a close, intimate position": the action's, if anyone's.)
    if (RX.p("(?i)\\b(?:two|both|several|three)\\s+(?:individuals|people|persons|figures|women|subjects)\\b|\\bcouple\\b").matcher(t).find()) return true;
    if (RX.p("(?i)\\b(?:cluster|spots?|specks?|flecks?|dots?|patch(?:es)?)\\b").matcher(t).find() && OP_ON_HER.matcher(t).find() && !RESCUE_SHE.matcher(t).lookingAt()) return true;
    // (Other people: a crowd, people on a beach, a man in a painting, "no other people visible".)
    if (RESCUE_PERSON.matcher(t).find() && !RESCUE_SHE.matcher(t).lookingAt() && !HER.matcher(t).find()) return true;
    if (RX.p("(?i)\\b(?:crowd|people|persons?|figures|men)\\b").matcher(t).find() && !RESCUE_SHE.matcher(t).lookingAt()) return true;
    if (RX.p("(?i)^(?:[A-Z][A-Za-z /&()-]{0,40}:\\s+)*\\W*they\\s+(?:are|were)\\s+(?:wearing|dressed|holding|standing|walking)\\b").matcher(t).find()) return true;
    return false;
  }

  /** How many times `p` is found in `t`. */
  static int count(Pattern p, String t) {
    int n = 0;
    Matcher m = p.matcher(t);
    while (m.find()) n++;
    return n;
  }

  /**
   * Whether a sentence is in the parts (`used`, plainWords of them): as it is, its start, or most of its words (a part can cut a
   * clause off it or take "The image is a portrait of" off its start).
   */
  static boolean inParts(String sentence, String used) {
    String bare = RX.first(sentence, "^[A-Z][A-Za-z /&-]{0,30}:\\s+", "");
    String p = plainWords(bare);
    String start = p.length() > 40 ? p.substring(0, 40) : p;
    if (used.contains(p) || used.contains(start)) return true;
    String framed = plainWords(RESCUE_FRAME.matcher(bare).replaceFirst(""));
    if (framed.length() > 3 && used.contains(framed.length() > 40 ? framed.substring(0, 40) : framed)) return true;
    int words = 0, found = 0;
    for (String w : p.trim().split(" ")) {
      if (w.length() < 4) continue;
      words++;
      if (used.contains(" " + w + " ")) found++;
    }
    return words >= 5 && found * 10 >= words * 6;
  }

  /** Lower case words only, one space between (markdown, bullets and signs out). */
  static String plainWords(String t) {
    return RX.all((" " + RX.all((t == null ? "" : t).toLowerCase(Locale.ROOT), "[^a-z0-9]+", " ").trim() + " "), " +", " ");
  }

  /** An avatar text's main sections ({name, its text}): each heading ("**Hair**", "**Facial Features:**") and the lines under it. */
  public static List<String[]> sections(String text) {
    List<String[]> out = new ArrayList<String[]>();
    if (text == null) return out;
    String name = null;
    StringBuilder body = new StringBuilder();
    for (String line : text.replace("\r", "").split("\n")) {
      Matcher h = HEADING.matcher(line);
      if (h.matches()) {
        if (name != null && body.toString().trim().length() > 0) out.add(new String[] {name, body.toString().trim()});
        name = RX.all(h.group(1), "[:\\s]+$", "").trim();
        body.setLength(0);
        continue;
      }
      if (name != null) body.append(line).append('\n');
    }
    if (name != null && body.toString().trim().length() > 0) out.add(new String[] {name, body.toString().trim()});
    return out;
  }

  /** "**Exposed Area:** Her shoulders are bare." (a heading with its text on the line, no bullet). */
  static final Pattern INLINE_HEADING = RX.p("(?m)^(\\s*\\*\\*[^*]+?:\\*\\*|\\s*\\*\\*[^*]+?\\*\\*:)[ \\t]+(\\S.*)$");
  /** "**Physical Features and Facial Details:**" (a heading line by itself). */
  static final Pattern HEADING = RX.p("^\\s*\\*\\*([^*]+?):?\\*\\*:?\\s*$");
  /** "*   **Hair:** text" (a field), its name. */
  static final Pattern FIELD = RX.p("^\\s*[*\\-+]\\s+\\*\\*([^*]+?):?\\*\\*:?.*$");

  /** A section about the picture itself (its overview, composition, framing): in neither part. */
  static final String[] PICTURE_WORDS = {"overview", "composition", "framing", "camera", "style", "quality", "summary", "impression", "aesthetic"};

  /** A field named only by a general word ("Color", "Colour", "Palette", "Tone"): it belongs to its section. */
  static boolean general(String name) {
    return RX.matches(RX.all(name.trim().toLowerCase(Locale.ROOT), "[^a-z ]+", " ").trim(), "(?:colou?rs?|palette|tones?|shades?|light|lights|mood|texture|finish|style|details?|pattern)");
  }

  /** Whether a heading names the room, the light or the scenery ("Background and Composition"). */
  static boolean namesRoom(String name) {
    String low = " " + RX.all(name.toLowerCase(Locale.ROOT), "[^a-z\\-]+", " ") + " ";
    for (String w : BACKGROUND_WORDS) if (low.contains(" " + w + " ")) return true;
    return false;
  }

  /** Whether a heading names the person and the room or the picture too ("Pose and Setting", "Expression and Lighting"). */
  static boolean mixed(String name) {
    String low = " " + RX.all(name.toLowerCase(Locale.ROOT), "[^a-z\\-]+", " ") + " ";
    for (String w : BACKGROUND_WORDS) if (low.contains(" " + w + " ")) return true;
    for (String w : PICTURE_WORDS) if (low.contains(" " + w + " ")) return true;
    return false;
  }

  /** 1: avatar, 2: background, 0: neither (by the words in `name`). */
  /** kind's answers by heading (the same few headings asked for every sentence of every answer: a core busy sorting a batch log). */
  static final java.util.Map<String, Integer> KINDS = new java.util.concurrent.ConcurrentHashMap<String, Integer>();

  static int kind(String name) {
    if (name == null) return 0;
    Integer had = KINDS.get(name);
    if (had != null) return had.intValue();
    int k = kindOf(name);
    if (KINDS.size() > 5000) KINDS.clear();
    KINDS.put(name, Integer.valueOf(k));
    return k;
  }

  static int kindOf(String name) {
    String low = " " + RX.all(name.toLowerCase(Locale.ROOT), "[^a-z\\-]+", " ") + " ";
    int a = 0, b = 0;
    // (A picture's panels ("Top Panel", "Bottom Panel") hold anything: each sentence goes where it fits.)
    if (RX.matches(low, ".* panels? .*") && !RX.matches(low, ".* (?:background|setting|environment|subject|woman|clothing|outfit|action) .*")) return 0;
    for (String w : AVATAR_WORDS) if (low.contains(" " + w + " ")) a++;
    for (String w : BACKGROUND_WORDS) if (low.contains(" " + w + " ")) b++;
    // About the picture (composition, style...): neither, unless it names the person too ("Expression and Composition", "Subject and Composition").
    // ("Background and Framing": the background's, the framing said with it.)
    for (String w : PICTURE_WORDS) if (low.contains(" " + w + " ")) return a > 0 && b == 0 ? 1 : a == 0 && RX.matches(low, ".* (?:background|setting|environment|location|surroundings) .*") ? 2 : 0;
    return a == 0 && b == 0 ? 0 : a >= b ? 1 : 2;
  }

  /** The answer's avatar part (`avatar`) or background part: its fields with their headings, in their order; "" when there is none. */
  /** "From her waist level, ...": a leading camera height (the place itself after it). */
  static final Pattern LEVEL_LEAD = RX.p("(?i)(^|\\n|\\*\\*\\s|:\\s|\\.\\s)(?:seen\\s+|viewed\\s+|shot\\s+)?(?:from|at)\\s+(?:her\\s+)?(?:eye|waist|hip|knee|chest|ground|floor)[- ]level,\\s*([a-z])");
  static final Pattern LEVEL_WORDS = RX.p("(?i)\\b(eye|waist|hip|knee|chest)([- ])(level|height)\\b");

  static String levelMasked(String text) {
    Matcher m = LEVEL_LEAD.matcher(text);
    StringBuffer sb = new StringBuffer();
    while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + m.group(2).toUpperCase(java.util.Locale.ROOT)));
    m.appendTail(sb);
    // (Her own "eye level": the place's; "from her eye level" the camera's, not hers.)
    String t = RX.all(sb.toString(), "(?i)\\b(?:from|at)\\s+her\\s+(eye|waist|hip|knee|chest)[- ](level|height)\\b", "at $1 $2");
    m = LEVEL_WORDS.matcher(t);
    sb = new StringBuffer();
    while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement("\u2063lvl" + m.group(1) + (m.group(2).equals("-") ? "h" : "s") + m.group(3)));
    m.appendTail(sb);
    return sb.toString();
  }

  static String levelUnmasked(String text) {
    Matcher m = RX.p("\u2063lvl([A-Za-z]+?)([hs])(level|height|Level|Height|LEVEL|HEIGHT)").matcher(text);
    StringBuffer sb = new StringBuffer();
    while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + (m.group(2).equals("h") ? "-" : " ") + m.group(3)));
    m.appendTail(sb);
    return sb.toString();
  }

  public static String part(String text, boolean avatar) {
    if (text == null) return "";
    String key = (avatar ? "a" : "b") + actionsOn + placeOnly + noIndoor + keepNudity + cleanSkin + "|" + interesting;
    synchronized (PARTS) {
      // (The avatar's and the background's each kept: one entry for both, each part made again each time the other was asked.)
      String[] had = PARTS.get((avatar ? "\u0002" : "\u0003") + text);
      if (had != null && had[0].equals(key)) return had[1];
    }
    // The background's: "hung at eye level", "From her waist level, a living room": the camera's or a height, not her eyes or
    // her body (such sentences were left out of the background, Not sorted). Masked while sorted, put back after.
    String in = avatar ? text : levelMasked(text);
    String made = rescued(in, avatar, partBase(in, avatar));
    if (!avatar) made = levelUnmasked(made);
    synchronized (PARTS) {
      PARTS.put((avatar ? "\u0002" : "\u0003") + text, new String[] {key, made});
    }
    return made;
  }

  /** The last answers' parts (the same answer is asked for its parts many times as it is saved). */
  private static final java.util.Map<String, String[]> PARTS = new java.util.LinkedHashMap<String, String[]>(64, 0.75f, true) {
    @Override
    protected boolean removeEldestEntry(java.util.Map.Entry<String, String[]> e) {
      return size() > 48;
    }
  };

  /** A sentence about the place, the light or a building ("The background is a plain gray wall", "The lighting is soft"). */
  static final Pattern RESCUE_PLACE = RX.p("(?i)\\b(?:mid-?ground|middle\\s+ground|background|backdrop|wall|walls|studio|lighting|lit|light|sunlight|daylight|shadows?|palette|colou?r\\s+palette|castle|architecture|towers?|roofs?|spires?|windows?|arch(?:es)?|stone|building|structure|sky|trees?|path(?:way)?|street|room|floor|lanterns?|fixtures?|landscape|scene|scenery|setting|atmosphere|vane|vanes|slate|tiles?|walls?|flags?|banners?|standards?|heraldic|crenellations|battlements?|balcony|staircase|stairs|stairwell|handrails?|railings?|ironwork|aircraft|airplane|plane|propeller|fuselage|cockpit|car|vehicle|grille|bumper|chrome|hood|mountains?|hills?|grass|foliage|bushes|hedges?|chimneys?|turrets?|mansion|chateau|ch\\u00e2teau|fortress|ruins?|courtyard|garden|interior|stucco|plaster|reliefs?|carvings?|columns?|pillars?|windshield|wiper|surfboard|lawn|roses?|lavender|flowers?|palm|beach|sofa|pillow|bed|sheets)\\b");
  static final Pattern RESCUE_SHOT = RX.p("(?i)^\\s*(?:the\\s+)?(?:framing|composition|shot|camera(?:\\s+angle)?|angle|depth\\s+of\\s+field|focus|photo(?:graph)?\\s+(?:is|was)|image\\s+(?:is|has)\\s+(?:sharp|tightly|cropped|framed))\\b");

  /** A clause about her or someone after a comma: ", creating a flattering glow on her skin", ", which draws the eye to the woman". */
  static final Pattern RESCUE_HER_CLAUSE = RX.p("(?i),\\s*(?:creating|with|which|highlighting|keeping|casting|making|giving|adding|drawing|focusing|leaving|framing|emphasi[sz]ing|accentuating|illuminating|lighting|matching|complementing|echoing|contrasting)\\b[^,.;]*?\\b(?:her|she|woman|girl|subject|man|him|his|person|figure)\\b[^,.;]*");
  /** Someone in a list of things: "of the trees and the woman", "the woman and the trees". */
  static final Pattern RESCUE_AND_HER = RX.p("(?i)\\s+and\\s+(?:the|a)\\s+(?:main\\s+)?(?:woman|girl|man|person|figure|subject)\\b|\\b(?:the|a)\\s+(?:woman|girl|man|person|figure|subject)\\s+and\\s+|\\s*,?\\s*(?:(?:is|are)\\s+)?(?:clearly\\s+)?visible\\s+(?:behind|beside|near|to)\\s+(?:her|the\\s+woman)\\b[^,.;]*|\\s+(?:surrounds?|frames?|encircles?)\\s+her\\b");
  /** Her or the picture before the place: "She appears to be standing on ", "The subject is standing directly in front of ". */
  static final Pattern RESCUE_THROUGH_HER = RX.p("(?i)^\\s*(?:.*?\\b(?:set\\s+)?against\\s+the\\s+backdrop\\s+of\\s+|(?:directly\\s+)?behind\\s+(?:her|the\\s+woman|the\\s+subject)\\s*(?:to\\s+the\\s+(?:viewer'?s\\s+)?(?:left|right)\\s+)?(?:,|is|are|stands|stand)\\s*|(?:the\\s+)?background\\s+(?:indicates|suggests|shows)\\s+(?:that\\s+)?(?:she|the\\s+subject|the\\s+woman)\\s+is\\s+(?:sitting\\s+|standing\\s+|seated\\s+|lying\\s+)?(?:inside|in|at|on)\\s+|it\\s+appears\\s+to\\s+be\\s+(?=an?\\s)|surrounding\\s+(?:her|the\\s+subject|the\\s+woman)\\s+(?:is|are)\\s+|visible\\s+(?:behind|around|beside)\\s+(?:her|the\\s+subject|the\\s+woman)\\s+(?:is|are)\\s+|(?:their\\s+bodies|they|both)\\s+(?:are\\s+)?(?:resting|lying|sitting|seated|reclining)\\s+(?:on|upon|in)\\s+|this\\s+(?:implies|suggests|indicates|means)\\s+(?:that\\s+)?(?:she|the\\s+subject)\\s+is\\s+(?:outdoors|indoors|outside|inside)?\\s*,?\\s*(?:possibly|likely|probably)?\\s*(?:at|in|on)\\s+|behind\\s+(?:the\\s+subject|her)(?:'s)?\\s+(?:lower\\s+|upper\\s+)?(?:body|back|head|legs|torso)\\s*,\\s*(?:there\\s+(?:is|are)\\s+)?|(?:the\\s+)?(?:image|scene|photo|picture)\\s+takes\\s+place\\s+(?:in|at|on)\\s+|(?:to|on)\\s+her\\s+(?:left|right)\\s+(?:stands?|sits?|hangs?|rises?|lies)\\s+|(?:beneath|under|underneath|below)\\s+her\\s+(?:is|are)\\s+|behind\\s+the\\s+(?:main\\s+)?subject\\s*,\\s*(?:there\\s+(?:is|are)\\s+)?|(?:a\\s+young\\s+woman|she|the\\s+woman|the\\s+subject)\\s+is\\s+the\\s+(?:central\\s+|main\\s+)?(?:focus|subject)\\s*,\\s*(?:positioned|standing|sitting|seated|kneeling|lying)\\s+[^,.]*?\\s+(?:in|on|at)\\s+(?=an?\\s)|(?:she|the\\s+subject|the\\s+woman)\\s+(?:is|appears\\s+to\\s+be|seems\\s+to\\s+be)\\s+(?:positioned\\s+|posed\\s+|standing\\s+|sitting\\s+|seated\\s+)?(?:indoors|outdoors|inside|outside)\\s*,?\\s*(?:likely|probably|possibly)?\\s*(?:in|at|on)\\s+|behind\\s+her\\s+(?:head|back|shoulders?|body)\\s*(?:,\\s*(?:there\\s+(?:is|are)\\s+)?|(?:is|are)\\s+)|flanking\\s+(?:her|the\\s+subject|the\\s+woman)(?:'s)?(?:\\s+(?:head|face|body|shoulders))?\\s+(?:is|are)\\s+|on\\s+(?:either|both)\\s+sides?\\s+of\\s+(?:her|the\\s+subject|the\\s+woman)\\s*,\\s*(?:there\\s+(?:is|are)\\s+)?|(?:the\\s+)?(?:photo|image|picture|shot)\\s+(?:appears\\s+to\\s+(?:be|have\\s+been)\\s+|was\\s+|is\\s+)?taken\\s+(?:outdoors\\s+|outside\\s+|indoors\\s+)?(?:in|at|on|inside|within)\\s+|(?:to|on)\\s+(?:her|the)\\s+(?:immediate\\s+)?(?:right|left)(?:\\s+and\\s+(?:right|left))?(?:\\s+and\\s+slightly\\s+behind\\s+her)?(?:\\s*\\([^)]*\\))?\\s*(?:,\\s*(?:there\\s+(?:is|are)\\s+)?|\\s+(?:is|are)\\s+)|(?:the\\s+)?(?:image|photo|scene|picture)\\s+(?:appears\\s+to\\s+be|seems\\s+to\\s+be|is)\\s+set\\s+(?:on|in|at)\\s+|behind\\s+her\\s+(?:left|right)\\s+shoulder\\s*(?:\\([^)]*\\))?\\s*,\\s*(?:there\\s+(?:is|are)\\s+)?|to\\s+the\\s+(?:left|right)(?:\\s+and\\s+(?:left|right))?(?:\\s+sides?)?\\s+of\\s+(?:the\\s+subject|her|the\\s+woman)(?:'s\\s+[\\w-]+)?\\s*,\\s*(?:there\\s+(?:is|are)\\s+)?|(?:she|the\\s+subject|the\\s+woman|the\\s+character|the\\s+figure|the\\s+model)\\s+is\\s+(?:partially\\s+|partly\\s+)?(?:framed|surrounded|flanked|encircled|shaded|sheltered|covered)\\s+(?:on\\s+(?:both|either|all)\\s+sides?\\s+)?by\\s+|(?:the\\s+)?image\\s+extends\\s+[^,]*,\\s*showing\\s+|(?:the\\s+)?(?:image|picture)\\s+is\\s+an?\\s+[^.]{0,60}?\\b(?:photograph|photo|picture|shot|image)\\s+(?:capturing|showing|depicting|framing|of)\\s+|(?:she|the\\s+subject|the\\s+main\\s+subject|the\\s+woman|the\\s+character|the\\s+figure|a\\s+young\\s+woman)\\s+(?:is|appears\\s+to\\s+be|seems\\s+to\\s+be|stands|sits|leans|walks)\\s+(?:standing|sitting|seated|leaning|positioned|posed|walking|situated|located|perched|lounging|reclining|lying|kneeling)?\\s*(?:leaning\\s+)?(?:indoors|outdoors)?\\s*(?:directly\\s+|immediately\\s+|right\\s+|just\\s+)?(?:on|in\\s+front\\s+of|against|beside|next\\s+to|near|by|in|inside|within|under|at|before|behind|along|across|through|over)\\s+(?:the\\s+(?:hood|side)\\s+(?:or\\s+side\\s+)?of\\s+)?|(?:the\\s+)?image\\s+is\\s+(?:brightly\\s+)?(?:lit|bathed)\\s+(?:by|in|with)\\s+|(?:the\\s+)?(?:main\\s+subject|image|picture)\\s+(?:is|features|depicts|shows|captures|displays)\\s+)");
  /** The place in a sentence said through her or the picture, she and the frame taken out (the background's rescue). */
  /** "A small portion of bikini bottoms is visible at the very bottom right corner of the frame" -> "bikini bottoms." */
  static String seenOf(String rest) {
    return RX.all(RX.first(rest, "(?i)^(?:a\\s+)?(?:small\\s+)?(?:portion|part|glimpse|hint)\\s+of\\s+(?:(?:her|the)\\s+)?(?:matching\\s+)?", "")
, "(?i)\\s+(?:is|are)\\s+(?:partially\\s+|partly\\s+|also\\s+)?visible\\s+(?:at|in|near)\\s+the\\s+[\\w\\s-]*?(?:corner|edge|bottom|top)(?:\\s+(?:left|right))?(?:\\s+(?:corner|edge))?(?:\\s+of\\s+the\\s+(?:frame|image|picture))?", "");
  }

  /** An action said through the picture: "The most prominent action is the woman protruding her tongue" -> "She is protruding
   * her tongue"; "The image is sexually explicit, showing the man's ..." -> "the man's ...". */
  static String actionLead(String bare) {
    String b = RX.first(bare, "(?i)^the\\s+(?:most\\s+prominent|main|primary|central|key)\\s+action\\s+(?:in\\s+the\\s+(?:image|picture)\\s+)?is\\s+(?:the\\s+woman|the\\s+subject|she)\\s+(?=\\w+ing\\b)", "She is ");
    return RX.first(b, "(?i)^the\\s+(?:image|picture|photo)\\s+is\\s+(?:sexually\\s+)?explicit\\s*,\\s*(?:clearly\\s+)?showing\\s+", "");
  }

  /** A hair field's sentence about the hair without naming it: "The texture is wavy". */
  static final Pattern HAIR_THE = RX.p("(?i)^\\W*the\\s+(texture|style|colou?r|length|cut|volume|shine|parting|part|ends|roots|strands)\\b");

  /** What only hair is: "It appears slightly windblown." */
  static final Pattern HAIR_STATE = RX.p("(?i)\\b(?:unkempt|wispy|windblown|wind-swept|windswept|tousled|messy|damp|wet|frizzy|wavy|curly|braided|tangled)\\b");

  /** "It appears slightly damp." under a hair heading -> "Her hair appears slightly damp." */
  static String hairSubject(String rest) {
    // ("Hair: The texture is wavy" -> "Her hair's texture is wavy".)
    Matcher th = HAIR_THE.matcher(rest);
    if (th.lookingAt()) return "Her hair's " + RX.first(rest.substring(th.end() - th.group(1).length()), "^\\w", rest.substring(th.end() - th.group(1).length(), th.end() - th.group(1).length() + 1).toLowerCase(Locale.ROOT));
    return "Her hair " + RX.first(RX.first(rest, "(?i)^(?:it|they)\\s+(?:is|are)\\b", "is"), "(?i)^(?:it|they)\\s+(appear|look|seem)s?\\b", "$1s");
  }

  static String placeOf(String bare) {
    // ("The image is a photograph set outdoors, framed by a canopy of flowers" -> "a canopy of flowers"; "The subject is seated,
    // though the chair itself is mostly obscured by her legs" -> "A chair".)
    bare = RX.first(RX.first(bare, "(?i)^(?:the\\s+)?(?:image|photo)\\s+is\\s+an?\\s+(?:[\\w-]+\\s+)?(?:photograph|photo|picture|shot|image)\\s+(?:set|taken)\\s+(?:outdoors|indoors|outside|inside)\\s*,?\\s*(?:framed\\s+by|surrounded\\s+by|among|amid|with|in)\\s+", ""),
        "(?i)^(?:she|the\\s+subject|the\\s+woman)\\s+is\\s+(?:seated|sitting|standing|lying)\\s*,?\\s*though\\s+the\\s+([\\w-]+)\\s+(?:itself\\s+)?is\\s+(?:mostly\\s+|partly\\s+|partially\\s+|largely\\s+)?(?:obscured|hidden|covered)\\s+by\\s+her\\s+[\\w-]+\\s*\\.?$", "A $1, mostly out of view.");
    // ("On the left side of the frame, behind her face, there is a lake"; "She occupies the foreground, with a beach setting in the
    // background"; "similar to her blouse"; "deeply out of focus to emphasize the subject".)
    bare = RX.first(bare, "(?i)^([A-Z][A-Za-z /&()-]{0,30}:\\s+)?(?:on|to|at)\\s+the\\s+(?:far\\s+)?(?:left|right)(?:\\s+(?:side|edge))?(?:\\s+of\\s+the\\s+(?:frame|image|picture))?\\s*,\\s*(?:behind\\s+her\\s+(?:face|head|back|shoulders?)\\s*,\\s*)?(?:there\\s+(?:is|are)\\s+)?", "$1");
    // ("The prompt mentions a city street; the image shows a bedroom interior" -> what the picture shows.)
    bare = RX.first(bare, "(?i)^the\\s+prompt\\s+(?:mentions|asks\\s+for|describes|says)\\b[^;.]*[;,]\\s*(?:but\\s+|while\\s+|whereas\\s+)?", "");
    // ("The image features a central female subject positioned in the foreground, outdoors, in front of a large tree trunk" -> "a large tree trunk".)
    bare = RX.first(bare, "(?i)^(?:the\\s+)?(?:image|picture|photo)\\s+(?:features|shows|depicts)\\s+an?\\s+(?:[\\w-]+\\s+){0,3}?(?:subject|woman|girl|figure|model)\\s+(?:positioned|standing|seated|sitting|placed|posed|kneeling|lying)\\b[^.]*?\\s(?:in\\s+front\\s+of|against|beside|next\\s+to|near|under|beneath|by)\\s+", "");
    // ("displaying the same golden lion emblem seen on her tabard" -> "displaying a golden lion emblem"; "a soft-focus, bokeh-style forest".)
    bare = RX.all(bare, "(?i)\\bthe\\s+same\\s+([^.,;]*?)\\s+(?:seen|shown|found|worn|as)\\s+on\\s+her\\s+[\\w-]+", "a $1");
    bare = RX.all(bare, "(?i)\\b(?:soft[\\s-]focus|bokeh-style|blurred|out-of-focus)\\s*,\\s*(?=[\\w-]+)", "");
    bare = RX.all(bare, "(?i)\\bbokeh-style\\s+", "");
    bare = RX.first(bare, "(?i)^(?:she|the\\s+subject|the\\s+woman)\\s+(?:occupies|fills|dominates)\\s+[^,.]*,\\s*with\\s+", "");
    bare = RX.all(bare, "(?i),?\\s*(?:similar\\s+to|matching|like|echoing|mirroring|reflecting)\\s+(?:that\\s+of\\s+)?her\\s+[\\w-]+(?:\\s+(?!and\\b|or\\b)[\\w-]+)?", "");
    // ("The setting suggests she is standing outside near a small plane" -> "Outdoors near a small plane"; "Directly behind her is a
    // large private jet" -> "a large private jet"; "To the viewer's left and right, there are lush bushes" -> "lush bushes".)
    bare = RX.first(bare, "(?i)^(?:the\\s+)?(?:setting|scene|background)\\s+(?:suggests|indicates|implies)\\s+(?:that\\s+)?(?:she|the\\s+subject|the\\s+woman)\\s+is\\s+(?:(?:standing|sitting|seated|posing|waiting|located)\\s+)?(?:outside|outdoors)\\b\\s*,?\\s*", "Outdoors ");
    bare = RX.first(bare, "(?i)^(?:the\\s+)?(?:setting|scene|background)\\s+(?:suggests|indicates|implies)\\s+(?:that\\s+)?(?:she|the\\s+subject|the\\s+woman)\\s+is\\s+(?:(?:standing|sitting|seated|posing|waiting|located)\\s+)?(?:inside|indoors)\\b\\s*,?\\s*", "Indoors ");
    bare = RX.first(bare, "(?i)^(?:directly\\s+|just\\s+|immediately\\s+)?behind\\s+(?:the\\s+(?:female\\s+|main\\s+)?(?:subject|woman|figure)|her)\\s+(?:is|are|stands|stand|sits|sit|looms|rises)\\s+", "");
    bare = RX.first(bare, "(?i)^(?:to|on|at)\\s+the\\s+viewer'?s\\s+(?:far\\s+)?(?:left|right)(?:\\s+and\\s+(?:left|right))?(?:\\s+sides?)?\\s*,\\s*(?:there\\s+(?:is|are)\\s+)?", "");
    bare = RX.all(bare, "(?i),?\\s*to\\s+(?:emphasi[sz]e|highlight|isolate|draw\\s+attention\\s+to|focus\\s+on)\\s+(?:the\\s+subject|her|the\\s+woman)\\b", "");
    // ("the heads of two horses are visible over her shoulder" -> "the heads of two horses"; "an out-of-focus glowing light" -> "a glowing light"; "which creates a warm bokeh effect" cut.)
    bare = RX.all(bare, "(?i)\\s+(?:(?:is|are)\\s+)?(?:visible\\s+|seen\\s+)?(?:over|past)\\s+her\\s+(?:left\\s+|right\\s+)?shoulders?\\b", "");
    bare = RX.all(RX.all(bare, "(?i)\\b(a)n\\s+(?:out[\\s-]+of[\\s-]+focus|blurr?(?:ed|y))\\s*,?\\s+(?![aeiou])", "$1 "), "(?i)\\b(a)\\s+(?:out[\\s-]+of[\\s-]+focus|blurr?(?:ed|y))\\s*,?\\s+(?=[aeiou])", "$1n ");
    bare = RX.all(bare, "(?i),?\\s*(?:which\\s+|that\\s+)?(?:creates?|creating|casts?|casting|produces?|producing)\\s+(?:an?\\s+)?(?:[\\w-]+\\s+){0,2}?bokeh(?:\\s+effects?)?", "");
    // ("a stack of lined paper under her hand"; "on the desk, one under her left hand and another to her right"; "Behind the female
    // subject, to the left, a dark, rounded shape (likely a chair or couch armrest) is partially visible" -> "a dark, rounded chair or
    // couch armrest"; "The background is an out-of-focus, bokeh-heavy depiction of a natural setting" -> "a natural setting".)
    bare = RX.all(bare, "(?i)\\s*[\u2014\u2013,]\\s*one\\s+(?:under|in|near|by|beside|beneath)\\s+her\\b[^.;]*", "");
    bare = RX.all(bare, "(?i)\\s+(?:under|beneath|below|in|near|by|beside|between)\\s+her\\s+(?:left\\s+|right\\s+|two\\s+)?(?:hands?|fingers|palms?|arms?|elbows?)\\b", "");
    bare = RX.first(bare, "(?i)^(?:directly\\s+)?behind\\s+(?:the\\s+(?:female\\s+|male\\s+|main\\s+)?(?:subject|woman|figure)|her)\\s*,\\s*(?:(?:to|on)\\s+the\\s+(?:left|right)\\s*,\\s*)?", "");
    bare = RX.all(bare, "(?i)\\b([\\w,\\s-]{0,30}?)\\s*\\b(?:shape|form|silhouette)\\s*\\(\\s*(?:likely|probably|possibly|perhaps)\\s+(?:an?\\s+|the\\s+)?([^()]+?)\\s*\\)", "$1 $2");
    bare = RX.all(bare, "(?i)\\s+(?:is|are)\\s+(?:only\\s+)?(?:partially|partly)\\s+(?:visible|seen|in\\s+view)\\b", "");
    bare = RX.first(bare, "(?i)^(?:the\\s+)?background\\s+is\\s+an?\\s+(?:[\\w-]+,?\\s+){0,3}?(?:depiction|view|rendering|impression)\\s+of\\s+", "");
    // ("To the left and right of her head are off-white walls"; "She appears to be outdoors, likely poolside" -> "Outdoors by a
    // pool"; "..., but they are indistinguishable due to the depth of field" cut.)
    bare = RX.first(bare, "(?i)^(?:to|on)\\s+the\\s+(?:left|right)(?:\\s+and\\s+(?:left|right))?(?:\\s+sides?)?\\s+of\\s+(?:her|the\\s+subject'?s?|the\\s+woman'?s?)\\s+(?:head|face|body|shoulders?|torso)\\s*(?:,\\s*(?:there\\s+(?:is|are)\\s+)?|(?:is|are)\\s+)", "");
    bare = RX.first(bare, "(?i)^(?:she|the\\s+subject|the\\s+woman)\\s+(?:is|appears\\s+to\\s+be|seems\\s+to\\s+be)\\s+(?:outdoors|outside)\\s*,?\\s*(?:likely|probably|possibly)?\\s*poolside\\b", "Outdoors by a pool");
    bare = RX.all(bare, "(?i),?\\s*but\\s+(?:they|it|these|those|the\\s+details)\\s+(?:are|is)\\s+(?:largely\\s+|mostly\\s+)?(?:indistinguishable|unclear|hard\\s+to\\s+(?:make\\s+out|see|discern)|blurred|blurry|not\\s+clear|indistinct)\\b[^.;]*", "");
    String place = RESCUE_THROUGH_HER.matcher(bare).replaceFirst("");
    place = RX.all(place, "(?i)\\bbetween\\s+the\\s+(?:woman|subject|girl)\\s+and\\s+", "in front of ");
    place = RESCUE_AND_HER.matcher(place).replaceAll("");
    place = RESCUE_HER_CLAUSE.matcher(place).replaceAll("");
    // (Where it is in the picture, or how it feels to the viewer: the thing itself kept. "The bottom third of the image is dominated
    // by the roof of the car the photo was taken from" -> "The roof of the car"; "very close to the viewer" -> "in the near
    // foreground"; a wall's "face" is no person's.)
    place = RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.first(RX.first(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.first(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.first(RX.first(RX.first(RX.first(RX.all(RX.all(RX.all(RX.all(RX.first(RX.all(RX.all(RX.all(RX.all(RX.first(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.first(RX.first(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.first(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(RX.first(RX.first(RX.first(RX.all(RX.all(RX.all(RX.all(RX.all(place, "(?i)^(?:the\\s+)?(?:bottom|top|lower|upper|left|right)\\s+(?:third|half|quarter|part|portion|edge|side)\\s+of\\s+the\\s+(?:image|frame|picture|photo)\\s+(?:is|are)\\s+(?:dominated|filled|taken\\s+up|occupied|framed)\\s+by\\s+", "")
, "(?i)\\s+(?:that\\s+|which\\s+)?the\\s+(?:photo|picture|image|shot)\\s+was\\s+taken\\s+(?:from|in|through)\\b", "")
, "(?i)\\b(?:very\\s+|quite\\s+)?close\\s+to\\s+the\\s+(?:viewer|camera)\\b", "in the near foreground")
, "(?i),?\\s*(?:creating|giving|adding)\\s+(?:a|an)\\s+[\\w\\s-]{0,30}?(?:feel|feeling|atmosphere|sense|mood|effect)\\b[^.]*", "")
, "(?i)\\bits\\s+face\\b", "its front")
        // ("*Water:* A body of water ..."; "The bokeh effect suggests a city street" -> "a city street"; "hazy circles, likely bokeh
        // from sunlight" -> "hazy circles of sunlight"; "It consists of muted greens, with bokeh lights that suggest a park" -> "Muted
        // greens, in a park".)
, "^\\*[^*]{1,30}:\\*\\s*", "")
, "(?i)^visible\\s+(?:items|objects|details)\\s+include\\s+", "")
        // ("She appears to be outdoors during the springtime" -> "Outdoors in springtime".)
, "(?i)^(?:she|the\\s+subject|the\\s+woman)\\s+(?:appears\\s+to\\s+be|seems\\s+to\\s+be|is)\\s+(outdoors|outside|indoors|inside)\\s+(?:during|in|on|at)\\s+(?:the\\s+)?", "$1 in ")
        // (A framed photograph on the wall is a print, not the picture itself; a plane's body is no one's; "to the viewer's left";
        // "There is a glimpse of", "a portion of", "The main focus is".)
, "(?i)\\b(framed\\s+(?:[\\w-]+\\s+){0,3}?)(?:photograph|photo|image)\\b", "$1print")
, "(?i)\\b(plane|car|vehicle|aircraft|boat|ship|truck|bus|train)'s\\s+body\\b", "$1")
, "(?i)\\bsmartphone\\b", "phone")
        // (v889: "on either side of her"; "flanking her on both sides"; "that reaches her chest"; ", which is visible behind her head,";
        // "creating a frame around her head"; "adding depth to the image"; bokeh "created by"; a camera that is a thing there.)
, "(?i)\\s+(?:on|at)\\s+(?:either|both|each)\\s+sides?\\s+of\\s+(?:her|the\\s+subject|the\\s+woman)\\b", " on either side")
, "(?i),?\\s*flanking\\s+her(?:\\s+on\\s+(?:both|either)\\s+sides?)?\\s*,?", "")
, "(?i),?\\s*(?:that|which)\\s+reaches?\\s+(?:up\\s+to\\s+)?her\\s+[\\w-]+", "")
, "(?i),\\s*which\\s+(?:is|are)\\s+(?:partially\\s+)?visible\\s+(?:behind|above|beside|below)\\s+her(?:\\s+[a-z]+)?\\s*,", ",")
, "(?i),?\\s*creating\\s+a\\s+(?:natural\\s+)?frame\\s+around\\s+her\\b[^.;]*", "")
, "(?i),?\\s*adding\\s+depth\\b[^.;]*", "")
, "(?i),\\s*which\\s*,\\s*(is|are)\\s+", " $1 ")
, "(?i)\\bframes?\\s+the\\s+(foreground|background)\\b", "stand in the $1")
, "(?i),?\\s*(?:create|creates|creating|cast|casting)\\s+(?:soft\\s+)?bokeh(?:\\s+effects?)?", "")
, "(?i)^there\\s+(?:are|is)\\s+(?:numerous\\s+|many\\s+|several\\s+)?(?:soft\\s+)?bokeh\\s+(?:effects?|lights|circles)\\s+created\\s+by\\s+", "")
, "(?i)\\b(cinema|security|film|video|surveillance|dome-style|cctv)\\s+camera\\b", "$1 cam")
, "(?i)\\bsoft[\\s-]focus\\s+", "")
, "(?i)\\s+to\\s+keep\\s+the\\s+(?:attention|focus)\\b[^.;]*", "")
, "(?i)\\s+that\\s+appears\\s+to\\s+be\\s+", ", likely ")
        // ("..., and a few stray flakes are visible on her skin and hair"; "possibly a hair tie"; "right behind the subject's torso".)
, "(?i),\\s*and\\s+[^,.;]*\\b(?:on|in|over)\\s+her\\b[^.;]*", "")
, "(?i),\\s*(?:possibly|probably|likely|perhaps|maybe)\\s+an?\\s+[^,.]*\\b(?:hair|her)\\b[^,.]*(?:,(?=\\s)|(?=\\.))", "")
, "(?i),?\\s*(?:right\\s+|just\\s+|directly\\s+)?behind\\s+(?:the\\s+subject|the\\s+woman|her)(?:'s)?(?:\\s+(?!is\\b|are\\b)[a-z][\\w-]*)?(?=\\s*[.!?]?$)", "")
, "(?i)\\s+frame\\s+the\\s+(?:subject|woman|model)\\b", " all around")
, "(?i),?\\s*(?:suggesting|like|indicating)\\s+(?:a\\s+)?shallow\\s+depth\\s+of\\s+field\\b", "")
, "(?i),?\\s*which\\s+gives\\b[^.;]*", "")
, "(?i)^the\\s+most\\s+prominent\\s+(?:feature|element|object)\\s+is\\s+", "")
, "(?i)^the\\s+foreground\\s+consists\\s+of\\s+", "")
, "(?i)\\s+where\\s+she\\s+is\\s+(?:standing|sitting|lying|kneeling|seated|walking)\\b", "")
, "(?i)\\s+(?:to|on)\\s+her\\s+(?:left|right)\\b", "")
, "(?i),?\\s*one\\s+on\\s+(?:each|either)\\s+side\\s+of\\s+her(?:\\s+[\\w-]+)?", "")
, "(?i)(?:the\\s+)?(?:soft,?\\s+)?bokeh(?:\\s+effect)?\\s+of\\s+(?:the\\s+)?", "")
, "(?i),?\\s*(?:creates?|creating|adds?|adding)\\s+(?:a|an)\\s+[\\w\\s-]{0,30}?(?:atmosphere|feel|mood|vibe)\\b", "")
, "(?i),?\\s*(?:and\\s+)?contrasts?\\s+with\\s+her\\b[^.;]*", "")
, "(?i)\\s+(?:behind\\s+and\\s+)?(?:to\\s+the\\s+(?:left|right)\\s+of|behind|above)\\s+the\\s+(?:camera|viewer|photographer)\\b", "")
, "(?i)\\s+(?:are|is)\\s+superimposed\\s+over\\s+the\\s+(?:entire\\s+|whole\\s+)?(?:image|frame|picture)\\s*,?", "")
, "(?i)\\s+through\\s+the\\s+(?:blur|haze|bokeh)\\b", "")
, "(?i)(?:a\\s+)?(?:vertical\\s+|soft\\s+|dark\\s+|light\\s+)?blur\\s+that\\s+(?:could|might|may)\\s+be\\s+", "")
, "(?i),\\s*(?:reinforcing|aligning\\s+with|confirming|consistent\\s+with|matching)\\b[^.;]*", "")
, "(?i)^there\\s+is\\s+an?\\s+(?:man|woman|person|figure|couple)\\s+[^,]*,\\s*and\\s+", "There are ")
, "(?i)\\s+visible\\s+in\\s+the\\s+(?:(?:upper|lower|top|bottom)\\s+)?(?:(?:left|right)\\s+)?corners?\\b", "")
, "(?i)\\s+(?:that\\s+|which\\s+)?she\\s+(?:sits|sat|is\\s+sitting|lies|is\\s+lying|leans|is\\s+leaning|stands|is\\s+standing|kneels|is\\s+kneeling|reclines|is\\s+reclining|is\\s+posing|poses|is\\s+perched|is\\s+lounging)\\s+(?:on|in|against|by|upon)\\b", "")
, "(?i)\\s+frame\\s+the\\s+(?:image|picture|photo|shot)\\b", " stand")
, "(?i)\\bbokeh\\s+(reflections|lights|highlights|sparkles)\\b", "$1")
, "(?i)^an?\\s+scene\\s+(?:in|at|on|inside)\\s+", "")
, "(?i)\\s+(?:is|are)\\s+(?:partially\\s+)?visible\\s+(?:behind|beside|next\\s+to|near|under|above|below|beneath)\\s+her(?:\\s+(?:(?:left|right)\\s+)?(?!and\\b)[a-z][\\w-]*)?", "")
, "(?i)\\s*[\\u2014\\u2013-]\\s*one\\s+(?:visible|on|at)\\b[^.]*", "")
, "(?i)^to\\s+the\\s+viewer'?s\\s+(?:left|right)\\s*,\\s*", "")
, "(?i)\\s+(?:to|on)\\s+the\\s+viewer'?s\\s+(?:left|right)\\b", "")
, "(?i)^there\\s+is\\s+a\\s+glimpse\\s+of\\s+", "")
, "(?i)^(?:a\\s+)?(?:small\\s+)?(?:portion|part|section|glimpse)\\s+of\\s+", "")
, "(?i)^the\\s+main\\s+(?:focus|feature|element|subject)\\s+(?:of\\s+the\\s+\\w+\\s+)?is\\s+", "")
        // ("The setting is an interior room with a rustic aesthetic" -> "An interior room with a rustic style".)
, "(?i)^the\\s+setting\\s+is\\s+(?=an?\\s)", "")
, "(?i)(\\bwith\\s+an?\\s+[^.]{0,60}?)\\baesthetic\\b", "$1style")
, "(?i),?\\s*creating\\s+(?:a\\s+)?(?:sense\\s+of\\s+)?depth(?:\\s+of\\s+field)?\\b", "")
, "(?i)\\s+(?:is|are)\\s+(?:partially|partly|only\\s+partly)\\s+visible\\b", "")
, "(?i)\\(viewer'?s\\s+(?:left|right)\\)\\s*", "")
, "(?i)^(?:the\\s+)?(?:[\\w-]+\\s+){0,3}?(?:bokeh|blur)(?:\\s+(?:effect|lights?|circles?))?\\s+(?:suggests?|indicates?|hints?\\s+at)\\s+", "")
, "(?i),?\\s*(?:likely|probably|possibly)?\\s*bokeh\\s+(?:from|of|caused\\s+by)\\s+", " of ")
, "(?i),?\\s*with\\s+[^,.]*\\bbokeh\\b[^,.]*?\\s+that\\s+(?:suggest|suggests|indicate|indicates)\\s+(?:an?\\s+)?", ", in an ")
, "(?i)^(?:it|the\\s+background)\\s+consists\\s+of\\s+", "")
, "(?i)\\b(left|right|front|back|rear|north|south|east|west)\\s+face\\b", "$1 side")
        // (The blur and what it does to the picture: "out-of-focus foliage, creating a shallow depth of field" -> "foliage".)
, "(?i)\\s*\\((?:shallow\\s+depth\\s+of\\s+field|bokeh|left\\s+side|right\\s+side|left|right)\\)", "")
, "(?i),?\\s*(?:creating|giving|with)\\s+(?:a\\s+)?(?:shallow\\s+depth\\s+of\\s+field|bokeh)[^.,]*", "")
, "(?i),?\\s*(?:emphasizing|emphasising|keeping|drawing\\s+attention\\s+to|highlighting|isolating)\\s+[^.]*", "")
, "(?i)\\b(?:softly\\s+|slightly\\s+|completely\\s+|heavily\\s+|deeply\\s+)?out[\\s-]+of[\\s-]+focus(?:\\s+|(?=[,.]))", "")
, "(?i)^(?:the\\s+)?background\\s+is\\s*[^,.]*,\\s*but\\s+(?:clearly\\s+)?(?:shows|features|reveals|depicts)\\s+", "")
, "(?i)^(?:the\\s+)?background\\s+is\\s*,\\s*(?:and\\s+)?", "")
, "(?i)\\b(?:is|are)\\s+and\\s+(features|shows|has|contains|depicts|consists\\s+of)\\b", "$1")
, "(?i)^(the\\s+[\\w\\s-]{2,30}?)\\s+(?:is|are)\\s*[,.]?\\s*$", "$1.")
        // ("suggesting the photo was taken during the golden hour" -> "in the golden hour"; "can be seen", "from the viewer".)
, "(?i),?\\s*suggesting\\s+(?:that\\s+)?the\\s+(?:photo|image|picture|shot)\\s+was\\s+taken\\s+(?:during|at|in)\\s+(?:the\\s+)?", ", in the ")
, "(?i)\\s+(?:can|could)\\s+be\\s+seen\\b", "")
        // ("suggesting dappled sunlight through trees" -> "like dappled sunlight"; a guess about the photo or the car it was taken from: cut.)
, "(?i),?\\s*suggesting\\s+(?:that\\s+)?it\\s+was\\s+taken\\s+(?:during|at|in)\\s+(?:the\\s+)?", ", in the ")
, "(?i)(?:heavily\\s+|strongly\\s+)?suggesting\\s+(?=(?:dappled|soft|warm|bright|strong|a|an)\\b)", "like ")
, "(?i),?\\s*(?:suggesting|indicating|implying)\\b[^.;]*", "")
, "(?i)\\s*\\((?:evoking|reminiscent\\s+of|like|similar\\s+to|matching|consistent\\s+with|aligning\\s+with|possibly|probably|likely|perhaps|maybe)[^)]*\\)", "")
, "(?i),?\\s*(?:evoking|reminiscent\\s+of|conveying)\\b[^.;]*", "")
        // (A room's or a building's aesthetic is its style: "the picture itself" only alone.)
, "(?i)\\baesthetic\\b(?!s)", "style")
, "(?i)\\s+given\\s+the\\s+(?:background|setting|view)\\b", "")
, "(?i),?\\s*due\\s+to\\s+(?:a\\s+)?(?:shallow\\s+)?depth\\s+of\\s+field\\b", "")
, "(?i)(?:soft\\s+)?bokeh(?:\\s+effects?)?\\s+from\\s+", "dappled ")
, "(?i)^(the\\s+[\\w\\s-]+?)\\s+is\\s*,\\s*as\\s+are\\s+(?:the\\s+)?", "$1 and the ")
, "(?i),?\\s*giving\\s+(?:the\\s+)?(?:image|photo|picture|scene|it)\\b[^.;]*", "")
, "(?i),?\\s*(?:and\\s+)?casting\\s+(?:only\\s+)?(?:(?:soft|minimal|gentle|subtle|faint|few|no|little|long|deep|harsh|strong|dappled)\\s+)*shadows\\b[^.;]*", "")
, "(?i),?\\s*appearing\\s+as\\s+[^.,;]*\\bbokeh\\b[^.,;]*", "")
, "(?i)\\s*\\([^)]*\\b(?:her|she|subject|woman|bokeh|focus|depth\\s+of\\s+field)\\b[^)]*\\)", "")
, "(?i)\\s+facing\\s+the\\s+(?:viewer|camera)\\b", "")
, "(?i)\\s+of\\s+the\\s+(?:image|frame|picture|photo)\\b", "")
, "(?i)([a-z])\\s+(?:directly\\s+|just\\s+)?(?:behind|beside|next\\s+to|around|near|below|above|beneath|under|underneath)\\s+her(?:\\s+(?:face|head|body|shoulders?|hair|feet|legs|back|chest|waist|arms?))?\\b(?!\\s+(?:left|right))", "$1")
, "(?i)^(?:in|at)\\s+the\\s+(?:(?:bottom|top|lower|upper|far)\\s+)?(?:(?:left|right)\\s+)?(?:corner|edge|background|foreground|side)\\s*,\\s*(?:there\\s+(?:is|are)\\s+)?", "")
, "(?i)^(?:to|on)\\s+the\\s+(?:bottom|top|upper|lower|far)?\\s*(?:left|right)(?:\\s+side)?\\s*,\\s*(?:there\\s+(?:is|are)\\s+)?", "")
, "(?i)^(?:a\\s+)?(?:small\\s+)?(?:portion|part|section|glimpse)\\s+of\\s+", "")
, "(?i)^the\\s+(?:image|photo|picture)\\s+(?:uses|utilizes|employs|features)\\s+(?=[\\w,\\s\"'-]*\\b(?:lighting|light|sunlight)\\b)", "")
, "(?i)\\s+(?:is|are)\\s+visible\\b", "")
, "(?i)^the\\s+(?:image|photo|picture)\\s+has\\s+(?=[\\w,\\s-]*\\b(?:lighting|light|sunlight)\\b)", "")
, "(?i)\\s+(?:is|are)\\s+visible\\s*,\\s*(likely|probably|possibly)\\b", ", $1")
, "(?i)\\s+from\\s+the\\s+(?:viewer|camera)\\b", "")
, "(?i)\\b(?:the\\s+)?body\\s+of\\s+(a|the)\\s+(car|vehicle|truck|bus|boat|plane|aircraft|motorcycle)\\b", "$1 $2")
        // ("the body of a car she is standing next to" -> "the body of a car".)
, "(?i)\\s+(?:that\\s+|which\\s+)?(?:she|the\\s+woman|the\\s+subject)\\s+(?:is\\s+)?(?:standing|sitting|leaning|posing|seated|lying|kneeling|reclining|perched|lounging)\\s+(?:next\\s+to|beside|on|in|against|by|near|under)\\b", "")
        // ("Small points of light, likely from street lamps, appear as circular bokeh orbs scattered across the midground": the lamps kept.)
, "(?i),\\s*(?:likely|probably|possibly|perhaps)\\s+(from\\s+[^,]+),", " $1")
, "(?i)\\s+(?:appear|appears|show|shows)\\s+as\\s+(?:soft\\s+|small\\s+|large\\s+)?(?:circular\\s+|round\\s+)?bokeh(?:\\s+(?:orbs?|circles?|lights?|dots?|balls?))?", "");
    place = RX.all(place, "(?i)\\s+(?:occupies|fills|takes\\s+up)\\s+the\\s+[\\w-]+(?:\\s+[\\w-]+)?\\s+(?:side|half|part|portion|corner)\\s+of\\s+the\\s+(?:image|frame|picture)\\s*,?", "");
    place = RX.all(place, "(?i)\\bin\\s+the\\s+foreground\\s+and\\s+(?:the\\s+)?background\\b", "all around");
    place = FRAME_WORDS.matcher(place).replaceAll("").trim();
    // (What the cuts left behind: "The background is, like an urban street" -> "An urban street"; "clouds,." -> "clouds.")
    // (A bracket its cut left open: "a golden lion emblem (." -> "a golden lion emblem.")
    if (place.lastIndexOf('(') > place.lastIndexOf(')')) place = place.substring(0, place.lastIndexOf('(')).trim() + (RX.matches(place, ".*[.!?]$") ? "." : "");
    return RX.all(RX.all(RX.all(RX.first(place, "(?i)^(?:the\\s+)?background\\s+is\\s*,\\s*(?:like\\s+|and\\s+)?", ""), "(?i)\\s+that\\s+(?:is|are)\\s*(?=[.,!?]|$)", ""), ",\\s*([.!?])", "$1"), "\\s+([.,])", "$1").trim();
  }

  /** A sentence about her by its start: "She ...", "Her ...". */
  static final Pattern RESCUE_SHE = RX.p("(?i)^\\W*(?:she|her|(?:a|the)\\s+(?:young\\s+)?(?:adult\\s+)?woman|the\\s+hair)\\b");
  /** Her look and gaze: what makes a "She ..." sentence hers though the camera is in it. */
  static final Pattern RESCUE_LOOK = RX.p("(?i)\\b(?:teeth|canines|nostrils?|nude|naked|bare-chested|bare-breasted|[1-9]0'?s|texture|ears?|braids?|braided|forehead|temples?|profile|areolas?|nipples?|appearance|glamou?r|glamorous|barefoot|bare\\s+feet|feet|foot|thighs?|legs|stomach|waist|midriff|abdomen|navel|breasts|windblown|tousled|messy|wavy|curly|teens|twenties|thirties|forties|fifties|years\\s+old|aged|happy|relaxed|calm|serene|confident|playful|content|joyful|cheerful|serious|pensive|thoughtful|stoic|styled|demeanou?r|bearing|composure|poise|attitude|hair|eyes?|eyebrows?|gaze|gazes|gazing|looking|looks|facing|faces|expression|smil(?:e|es|ing)|head|chin|tilt(?:ed|ing)?|makeup|lips?|lip\\s+colou?r|skin|face|posture|stance|freckles|eyeliner|mascara|dressed|warrior|knight|princess|queen|noble|facial|features|topless|nude|naked|unclothed|areolas?|nipples?|breasts?|torso|chest|body|figure|build|curves|shoulders?|bare-shouldered|clavicles?|collarbones?|neck|damp|wet|windswept)\\b");
  /** What she wears or holds: "draped over her arms is a fur wrap". */
  static final Pattern RESCUE_WEAR = RX.p("(?i)\\b(?:wrap|stole|fur|boa|cape|cloak|dress|gown|skirt|top|jacket|coat|garment|clothing|attire|armou?r|hoops?|earrings?|necklace|jewel(?:le)?ry|hairpiece|hat|scarf|gloves?|breastplate|belt|cincher|corset|bodice|emblem|crest|shield|sword|wings?|tiara|crown|veil|boots?|bracelets?|rings?|buttons?|gown|velvet|surcoat|tunic|blouse|sweater|vest|lace|panel|neckline|sleeves?|collar|trim|fabric|straps?|sheath|scabbard|glasses|eyeglasses|spectacles|sunglasses|lenses|endpieces|bikini|bottoms|swimwear|swimsuit|lingerie|panties|bra|underwear|thong|material|zipper|zip|suit|jumpsuit|bodysuit|swimsuit|bracers|gauntlets|vambraces|detailing|metal|steel|scrollwork|filigree|rivets?|accents|hinges|embellishments|beads|seams?|stitching|styled|sneakers?|shoes?|heels|sandals|trainers|socks|stockings|tights|leggings|jeans|trousers|pants|shorts)\\b");
  /** The frame's words before her look: "In the foreground, ", "Visible in the lower left of the frame is ". */
  static final Pattern RESCUE_LEAD = RX.p("(?i)^\\s*(?:in\\s+the\\s+(?:foreground|background|frame)|at\\s+the\\s+bottom\\s+of\\s+the\\s+frame)\\s*,\\s*");
  /** Someone else than her in a sentence. */
  static final Pattern RESCUE_PERSON_ELSE = RX.p("(?i)\\b(?:another|second|other)\\s+(?:woman|person|figure|girl)\\b");
  /** Anyone in a sentence (not for the background). */
  static final Pattern RESCUE_PERSON = RX.p("(?i)\\b(?:woman|women|girl|girls|man|men|person|people|figure|figures|he|his|him)\\b|^\\W*they\\s+(?:are|were)\\s+(?:wearing|dressed|holding|standing|walking|sitting)\\b");
  /** A sentence about her: she, her look, her clothes. */
  static final Pattern RESCUE_HER = RX.p("(?i)\\b(?:she|her|hers|woman|girl|lady|hair|face|eyes?|skin|complexion|lips|smile|smiling|expression|garment|clothing|clothes|dress|shirt|top|straps?|tank\\s+top|glasses|earrings?|necklace|jewel(?:le)?ry|makeup|freckles|blonde|brunette)\\b");
  /** The picture's words before what it is of: "The image is a close-up, head-and-shoulders portrait of ", "The image features ". */
  static final Pattern RESCUE_FRAME = RX.p("(?i)^\\s*(?:the\\s+)?(?:(?:bottom|top|lower|upper|left|right)(?:\\s+(?:half|part|portion|third|edge|side))?\\s+of\\s+the\\s+(?:image|frame|picture)|image|picture|photo(?:graph)?|central\\s+focus|main\\s+subject|focal\\s+point(?:\\s+of\\s+the\\s+(?:image|picture))?)\\s+(?:is|features|shows|depicts|captures|presents)\\s+(?:(?:a|an)\\s+[^.]*?\\b(?:portrait|shot|photo(?:graph)?|image|view|picture|close-up)\\s+of\\s+)?");

  /**
   * The answer's sentences that went into none of its parts, each put where it belongs by what it says: the place, the light or
   * a building into the background (under its heading), her and her look into the avatar ("The image is a close-up portrait of"
   * taken off it). A heading's sorting stays as it was; only what it left out is placed.
   */
  static String rescued(String text, boolean avatar, String base) {
    if (!hasHeadings(text)) return base;
    // (A scenery has no avatar; its background still takes a place said with the picture: "The image captures a street".)
    if (avatar && scenery(text) && !backgroundHeadingsOnly(text)) return base;
    // (The background left empty on purpose, its own headings there: a plain room with Leave out plain indoor backgrounds, light
    // alone with Only backgrounds with a place. Not filled again.)
    if (!avatar && base.trim().isEmpty() && (noIndoor || placeOnly)) {
      for (String line : text.split("\n")) {
        Matcher bh = HEADING.matcher(line);
        if (bh.matches() && kind(bh.group(1)) == 2) return base;
      }
    }
    String other = partBase(text, !avatar);
    String used = plainWords(base + "\n" + other + "\n" + withActions(text)[1]);
    boolean person = HER.matcher(text).find() || RX.p("(?i)\\b(?:woman|girl)\\b").matcher(text).find();
    StringBuilder add = new StringBuilder();
    String heading = null;
    StringBuilder mine = new StringBuilder();
    for (String line : inlineSplit(text).split("\n")) {
      Matcher h = HEADING.matcher(line);
      if (h.matches()) {
        if (heading != null && mine.length() > 0) add.append("\n**").append(avatar && kind(heading) == 2 ? "Appearance" : !avatar && kind(heading) == 1 ? "Background" : heading).append("**\n").append(mine.toString().trim()).append('\n');
        heading = RX.all(h.group(1), "[:\\s]+$", "").trim();
        mine.setLength(0);
        continue;
      }
      if (heading == null || line.trim().isEmpty()) continue;
      // (A background heading's sentences: the background part chose them already, a blurred one cut, a plain room left out;
      // only a place it left out because she or the picture was named with it is taken, see below.)
      // (A heading that names the setting with her, "Pose and Environment", "Setting and Props": its places the background's too.)
      boolean bgHeading0 = !avatar && (kind(heading) == 2 || RX.matches(heading, "(?i).*\\b(?:setting|background|environment|surroundings|location|scenery|foreground|midground|vehicle|car|boat|aircraft|airplane|building|architecture|interior|room|furniture)\\b.*"));
      String body = stopSpaced(RX.all(line, "^\\s*[*\\-+]\\s+", "").replace("**", "").trim());
      Matcher m = UNSORTED_SENTENCE.matcher(body);
      while (m.find()) {
        String sentence = m.group().trim();
        String p = plainWords(sentence);
        if (p.length() < 3) continue;
        if (inParts(sentence, used)) continue;
        // (A field's name before it, "Background: The background is ...", is not the sentence's.)
        String bare = RX.all(RX.first(RX.first(sentence, "^(?:[A-Z][A-Za-z /&-]{0,30}:\\s+)+", ""), "(?i)^(?:overall|in\\s+general|altogether),\\s*(?=she\\b|her\\b)", ""),
            "(?i)\\bthe\\s+background\\s+of\\s+(the|her)\\s+(?=(?:sweater|dress|shirt|top|blouse|jacket|coat|skirt|fabric|garment|outfit|print|pattern)\\b)", "the base of $1 ");
        // (A field named after a thing of the place, "The Aircraft:" or "Flag:" under "Attire and Accessories": its sentence the place's.)
        Matcher fieldName = RX.p("^([A-Z][A-Za-z /&-]{0,30}):\\s+").matcher(sentence);
        // ("The foreground consists of jagged rocks...", under any heading: the place's, as under a background heading.)
        // ("There is a dark wooden cabinet or TV stand on the left", "Its sturdy, dark trunk...", "The Clouds: ... cumulus": a thing of
        // the place with no one named, under her heading too (a Random avatar's background has its title only): the place's.)
        if (!avatar) bare = bgBare(bare);
        boolean bgThing = !avatar && !HER.matcher(bare).find() && !OTHER_PERSON.matcher(bare).find() && !RX.p("(?i)\\b(?:she|woman|women|girl|people|person|subject|its\\s+(?:ears|tail|paws|fur|snout))\\b").matcher(bare).find()
            && (OP_STRONG_PLACE.matcher(bare).find() || BG_THING.matcher(bare).find());
        boolean bgLead = bgThing || !avatar && RX.p("(?i)^(?:in\\s+)?the\\s+(?:foreground|background|midground|distance)\\b").matcher(bare).lookingAt();
        boolean bgHeading = bgHeading0 || bgLead || !avatar && fieldName.lookingAt() && OP_STRONG_PLACE.matcher(fieldName.group(1)).find() && kind(fieldName.group(1)) != 1 && !HER_HEADING.matcher(fieldName.group(1)).find();
        // The place said through her or the picture: "She appears to be standing on a high balcony of a stone castle" -> "A high
        // balcony of a stone castle"; "The main subject is a castle tower" -> "A castle tower". For the background only, a real place.
        if (!avatar) {
          if (shadowOfPerson(bare)) continue;
          String place = placeOf(bare);
          boolean light = !placeOnly && OP_LIGHT.matcher(place).find();
          boolean reworded = !place.equals(bare);
          // (Under a background heading too: a real place it left out because the frame or she was named with it.)
          boolean lightHeading = bgHeading && light;
          // (Under a background heading, any thing there, "a lamp", "white sheets", "a boat hull": the background's, unless it is
          // about her, anyone, or the picture itself; the place words needed only elsewhere.)
          boolean thing = bgHeading && !onPurpose(bare) && !(placeOnly && lightOnly(place)) && !backgroundOnly("**x**\n" + place + "\n").replace("**x**", "").trim().isEmpty();
          if ((reworded || bgHeading) && place.length() > 8 && (OP_STRONG_PLACE.matcher(place).find() || (reworded || lightHeading) && light || thing) && !HER.matcher(place).find() && !RESCUE_PERSON.matcher(place).find()) {
            place = place.trim();
            place = Character.toUpperCase(place.charAt(0)) + place.substring(1);
            if (!inParts(place, used)) mine.append(mine.length() == 0 ? "" : " ").append(RX.matches(place, ".*[.!?]$") ? place : place + ".");
            continue;
          }
          if (bgHeading) continue;
        }
        // (Its clause about her or anyone cut off for the background: "The lighting is soft, creating a glow on her skin." ->
        // "The lighting is soft."; "shadows of the trees and the woman" -> "shadows of the trees".)
        // (The picture itself, "The framing is tight", "The camera angle is low": no part's; left for Auto-exclude.)
        if (RESCUE_SHOT.matcher(bare).lookingAt()) continue;
        if (!avatar && !RESCUE_FRAME.matcher(bare).lookingAt()) {
          String cut = RESCUE_HER_CLAUSE.matcher(bare).replaceAll("");
          cut = RESCUE_AND_HER.matcher(cut).replaceAll("").trim();
          if (!RX.matches(cut, ".*[.!?]$")) cut = cut + ".";
          bare = cut;
        }
        String low = bare.toLowerCase(Locale.ROOT);
        boolean placeFirst = RX.matches(low, "^(?:the\\s+)?(?:background|backdrop|lighting|light|overall\\s+colou?r|colou?r\\s+palette|shadows?|setting|scene)\\b.*");
        int herWords = person ? count(RESCUE_HER, bare) : 0, placeWords = count(RESCUE_PLACE, bare);
        boolean her = herWords > 0;
        // (What it is about first decides between them: "A young woman walking down a stone path" is hers, "The sunlight casts
        // shadows of the trees and the woman" the place's.)
        Matcher hm = RESCUE_HER.matcher(bare), pm = RESCUE_PLACE.matcher(bare);
        int herAt = her && hm.find() ? hm.start() : Integer.MAX_VALUE, placeAt = pm.find() ? pm.start() : Integer.MAX_VALUE;
        boolean toBackground = placeFirst || placeWords > 0 && (herWords == 0 || placeAt < herAt && placeWords >= herWords);
        // (Under her own heading, "It appears slightly damp." is still hers: the heading says whose.)
        boolean hairField = heading != null && heading.toLowerCase(Locale.ROOT).contains("hair") || RX.matches(sentence, "(?is)^\\W*hair\\W*:.*");
        boolean itsHers = heading != null && kind(heading) == 1 && RX.p("(?i)^\\W*(?:it|they)\\s").matcher(bare).find() && RESCUE_LOOK.matcher(bare).find()
            || (hairField || HAIR_STATE.matcher(bare).find()) && HAIR_THE.matcher(bare).lookingAt();
        boolean hersByHeading = heading != null && kind(heading) == 1 && (RESCUE_WEAR.matcher(bare).find() || RESCUE_LOOK.matcher(bare).find() && !OP_STRONG_PLACE.matcher(bare).find());
        // (Under a heading of hers alone, "Subject and Appearance": a sentence naming her is hers, flowers in her braid too.)
        if (heading != null && kind(heading) == 1 && HER.matcher(bare).find() && !RX.matches(heading, "(?i).*\\b(?:setting|background|environment|scene|location|surroundings|backdrop|lighting)\\b.*")) toBackground = false;
        // (Her clothes seen at the frame's edge under a heading of no part, "A small portion of bikini bottoms is visible".)
        boolean wornAlone = heading != null && kind(heading) != 2 && RESCUE_WEAR.matcher(bare).find() && !OP_STRONG_PLACE.matcher(bare).find() && !RESCUE_PERSON.matcher(bare).find()
            && RX.p("(?i)\\b(?:visible|portion|glimpse|hint)\\b").matcher(bare).find();
        if (wornAlone) toBackground = false;
        // (A field of hers, "Eyebrows: Full, dark brown"; her body said first, "The skin on her shoulders has a glossy appearance".)
        Matcher lab = RX.p("^([A-Z][A-Za-z /&-]{0,30}):\\s+").matcher(sentence);
        boolean herLabel = lab.lookingAt() && kind(lab.group(1)) == 1 && !actionHeading(lab.group(1)) && !OP_STRONG_PLACE.matcher(bare).find() && !onPurpose(bare);
        boolean herPart = (HER.matcher(bare).find() || RX.p("(?i)^\\W*(?:the\\s+subject|the\\s+woman|she)\\s+(?:has|wears|is|looks|appears)\\b").matcher(bare).find()) && RESCUE_LOOK.matcher(bare).find() && !OP_STRONG_PLACE.matcher(bare).find()
            && RX.p("(?i)^\\W*(?:the\\s+[\\w-]+\\s+(?:on|of)\\s+her|her|the\\s+subject\\s+(?:has|wears|is|looks|appears)|the\\s+woman\\s+(?:has|wears|is|looks|appears)|she\\s+(?:has|wears|is|looks|appears))\\b").matcher(bare).find() && !onPurpose(bare);
        if (herLabel || herPart) toBackground = false;
        boolean toAvatar = !toBackground && (her || itsHers || hersByHeading || wornAlone || herLabel || herPart);
        // (A thing of the room said where it stands, "To the right, there is a side table with a patterned top": never hers;
        // nor a sentence about the background first, "The background is a plain gray, a contrast to her hair".)
        if (ROOM_THING.matcher(bare).find() && !HER.matcher(bare).find() || besideHer(bare)) {
          toAvatar = false;
          toBackground = true;
        }
        if (avatar && placeFirst && RX.matches(low, "^(?:the\\s+)?(?:background|backdrop|setting|scene)\\b.*")) toAvatar = false;
        // (A figure's sentence said of "they" or "he": someone else's, not hers.)
        if (heading != null && FIGURE_HEADING.matcher(heading).find() && !HER.matcher(bare).find() && RX.p("(?i)^\\W*(?:they|he|his|the\\s+(?:figure|person|man|individual))\\b").matcher(bare).find()) toAvatar = false;
        if (avatar ? !toAvatar : !toBackground) continue;
        // The parts' own choices stay: the background never about her or anyone ("draws the eye to the woman"), nor light alone
        // with Only backgrounds with a place; the avatar only a sentence that says what the picture is of ("The image is a
        // close-up portrait of a young woman ..."), and none its rules leave out (nudity, another figure, the picture itself).
        if (!avatar && (HER.matcher(bare).find() || RESCUE_PERSON.matcher(bare).find() || placeOnly && lightOnly(bare))) continue;
        if (avatar) {
          boolean framed = RESCUE_FRAME.matcher(bare).lookingAt() && RESCUE_FRAME.matcher(bare).replaceFirst("").length() < bare.length();
          // (Her look said with the camera or the frame in it: "She is looking directly at the camera", "Her hair ... framing her
          // face", "In the foreground, draped over her arms is a fur wrap".)
          boolean looks = (RESCUE_SHE.matcher(bare).lookingAt() || kind(heading) == 1 && (HER.matcher(bare).find() || HAIR_THE.matcher(bare).lookingAt() || RX.p("(?i)^\\W*(?:it|they|most\\s+of\\s+the\\s+hair|the\\s+hair)\\b").matcher(bare).find()))
              && RESCUE_LOOK.matcher(bare).find();
          boolean wears = (HER.matcher(bare).find() || kind(heading) == 1) && RESCUE_WEAR.matcher(bare).find();
          boolean hers = looks || wears || hersByHeading || wornAlone || herLabel || herPart;
          if (!framed && !hers) continue;
          String rest = framed ? RESCUE_FRAME.matcher(bare).replaceFirst("") : RESCUE_LEAD.matcher(bare).replaceFirst("");
          // ("A small portion of snake-print bikini bottoms is visible at the very bottom right corner of the frame" -> "Snake-print bikini bottoms".)
          rest = seenOf(rest);
          if (herLabel && !HER.matcher(rest).find() && !RESCUE_SHE.matcher(rest).lookingAt()) rest = lab.group(1) + ": " + rest;
          // ("The subject has a direct gaze" -> "She has a direct gaze": the avatar's own words.)
          rest = RX.first(rest, "(?i)^(?:the\\s+subject|the\\s+woman|the\\s+model)\\s+(has|wears|is|looks|appears)\\b", "She $1");
          if (!keepNudity && NUDITY.matcher(rest).find() || OTHER_PERSON.matcher(rest).find() || RESCUE_PERSON_ELSE.matcher(rest).find()) continue;
          rest = FRAME_WORDS.matcher(rest).replaceAll("").trim();
          // ("It appears slightly damp." under a hair heading: say whose, or the line means nothing alone.)
          if ((hairField || HAIR_STATE.matcher(rest).find()) && HAIR_THE.matcher(rest).lookingAt()) rest = hairSubject(rest);
          else if (heading != null && (heading.toLowerCase(Locale.ROOT).contains("hair") || HAIR_STATE.matcher(rest).find()) && RX.matches(rest, "(?is)^(?:it|they)\\s+(?:is|are|appears?|looks?|seems?)\\b.*"))
            rest = hairSubject(rest);
          if (framed && NOT_AVATAR.matcher(rest).find()) continue;
          if (actionsOn && !framed && !wears && !herPart && actionSentence(rest, false)) continue;
          rest = RX.first(RESCUE_VIEWER.matcher(rest).replaceAll(""), "^[\\s,;:.-]+", "").trim();
          bare = framed ? bare : rest;
        }
        String put = bare;
        if (avatar) {
          // (Her, not the picture: "The image is a close-up portrait of a young woman facing ..." -> "A young woman facing ...".)
          put = RESCUE_FRAME.matcher(put).replaceFirst("");
          put = FRAME_WORDS.matcher(put).replaceAll("");
        } else {
          put = RESCUE_FRAME.matcher(put).replaceFirst("");
        }
        put = put.trim();
        if (put.split("\\s+").length < 3 || inParts(put, used)) continue;
        put = Character.toUpperCase(put.charAt(0)) + put.substring(1);
        if (!RX.matches(put, ".*[.!?]$")) put = put + ".";
        mine.append(mine.length() == 0 ? "" : " ").append(put);
      }
    }
    if (heading != null && mine.length() > 0) add.append("\n**").append(avatar && kind(heading) == 2 ? "Appearance" : !avatar && kind(heading) == 1 ? "Background" : heading).append("**\n").append(mine.toString().trim()).append('\n');
    if (add.length() == 0) return base;
    if (!avatar) {
      // (Through the background's own cuts, its blur words, its people: as its own sentences are; and its own checks after.)
      String a2 = backgroundOnly(add.toString()).trim();
      // (What its cuts left is the background's own already, "A grey rug under the bodies" -> "A grey rug.": not twice.)
      String had = plainWords(base);
      StringBuilder fresh = new StringBuilder();
      boolean anyNew = false;
      for (String l : a2.split("\n")) {
        boolean head = HEADING.matcher(l).matches() || l.trim().isEmpty();
        if (!head && plainWords(l).trim().length() > 3 && had.contains(plainWords(l).trim())) continue;
        if (!head) anyNew = true;
        fresh.append(l).append('\n');
      }
      a2 = anyNew ? fresh.toString().trim() : "";
      if (a2.isEmpty()) return base;
      add.setLength(0);
      add.append('\n').append(a2).append('\n');
      String full = (base + "\n" + a2).trim();
      if (plainOnly(full) || placeOnly && lightOnly(full) || noIndoor && plainIndoor(full, interesting)) return base;
    }
    return (base.trim().isEmpty() ? "" : RX.all(base, "\\s+$", "") + "\n") + RX.first(add.toString(), "^\\n", base.trim().isEmpty() ? "" : "\n");
  }

  static String partBase(String text, boolean avatar) {
    // A scenery (no one in it): all of it the background (a plain paragraph of a street lost most of it), no avatar.
    // (A text already the background's, every heading a background one: as before, its sentences sorted.)
    if (scenery(text) && !backgroundHeadingsOnly(text)) {
      if (avatar) return "";
      String bg = sceneryText(text);
      return bg == null || plainOnly(bg) || placeOnly && lightOnly(bg) ? "" : bg;
    }
    // Create actions: what she does goes to the action text, not hers.
    if (avatar && actionsOn) return withActions(text)[0];
    return partWith(text, avatar, false);
  }

  /** As above; `keepOthers`: the other people's sentences kept (Create actions takes them). */
  static String partWith(String text, boolean avatar, boolean keepOthers) {
    if (text == null) return "";
    text = vehiclesSplit(lines(text));
    // An answer of plain paragraphs (no headings, no fields): her sentences sorted into the avatar's sections, as a Subject
    // section's are; the place's and the light's into a Background section.
    if (!hasHeadings(text)) {
      if (avatar) text = "**Subject**\n" + text;
      else {
        StringBuilder place = new StringBuilder();
        Matcher sm = SENTENCE.matcher(text.replace("\n", " "));
        while (sm.find()) {
          String sentence = sm.group().trim();
          if (!sentence.isEmpty() && PLACE_SENTENCE.matcher(sentence).find()) place.append(place.length() == 0 ? "" : " ").append(sentence);
        }
        if (place.length() == 0) return "";
        text = "**Background**\n" + place;
      }
    }
    int want = avatar ? 1 : 2;
    StringBuilder out = new StringBuilder();
    String heading = null;
    int headingKind = 0;
    boolean headingShown = false;
    int fieldKind = 0;
    // A Subject section's prose (not its fields): its sentences sorted into sections of their own (Pose, Clothing...), for the avatar.
    boolean subject = false;
    // A section about someone else ("The Attendant", "Second Figure", "The Man"): not hers (kept for Create actions' text).
    boolean otherSection = false, vehicleSection = false;
    java.util.Map<String, StringBuilder> sorted = new java.util.LinkedHashMap<String, StringBuilder>();
    // An Action and Positioning section: only its sentences about the person (what they do, how they are placed, what they hold), not the camera's or the room's.
    boolean personOnly = false;
    boolean generalSection = false;
    // ("**Exposed Area:** text" on one line: its heading, then its text.)
    text = INLINE_HEADING.matcher(text.replace("\r", "")).replaceAll("$1\n$2");
    for (String line : text.split("\n")) {
      Matcher h = HEADING.matcher(line);
      if (h.matches()) {
        flush(sorted, out);
        String words = " " + RX.all(h.group(1).toLowerCase(Locale.ROOT), "[^a-z]+", " ") + " ";
        otherSection = (avatar || INTIMATE_HEADING.matcher(h.group(1)).find()) && otherHeading(h.group(1));
        // A car's section (its driver taken out by vehiclesSplit): the background's only, not the avatar's or the action's.
        vehicleSection = avatar && vehicleHeading(h.group(1));
        // ("The Male Subject and Interaction": his, not her Subject's sentences to sort.)
        subject = avatar && words.contains(" subject ") && !otherSection;
        if (otherSection && !keepOthers || vehicleSection) {
          heading = null;
          headingKind = 0;
          fieldKind = 0;
          continue;
        }
        personOnly = avatar && words.contains(" action ") && (words.contains(" positioning ") || words.contains(" position "));
        // "Overall Composition and Theme": its sentences about the person (she is a fairy, sitting on a teal sofa) for the avatar.
        boolean overview = avatar && kind(h.group(1)) == 0 && !namesRoom(h.group(1)) && (words.contains(" composition ") || words.contains(" theme ") || words.contains(" overview ") || words.contains(" summary "));
        heading = line;
        headingKind = overview ? 1 : kind(h.group(1));
        // "General Observations", "Notes": no part's own; the place's and the light's sentences to the background, hers sorted into the avatar's sections.
        generalSection = !overview && kind(h.group(1)) == 0 && GENERAL_HEADING.matcher(h.group(1)).find() && !otherHeading(h.group(1));
        if (generalSection) {
          headingKind = avatar ? 1 : 2;
          if (avatar) subject = true;
        }
        // Create actions: a section of something else in the picture ("The Rooster" she rides) kept for the action text.
        if (avatar && keepOthers && headingKind == 0 && !overview && !mixed(h.group(1))) headingKind = 1;
        // (Someone or something else's section, "Erotic/Nude Nature" or "Objects" too: the action text's, whatever its words.)
        if (avatar && keepOthers && otherSection) headingKind = 1;
        if (overview) personOnly = true;
        // A heading of the person and of the room or the picture ("Pose and Setting", "Clothing and Lighting"): only its sentences about her.
        if (avatar && headingKind == 1 && mixed(h.group(1)) && !otherSection) personOnly = true;
        headingShown = false;
        fieldKind = headingKind;
        continue;
      }
      if (otherSection && !keepOthers || vehicleSection) continue;
      Matcher f = FIELD.matcher(line);
      if (f.matches()) {
        int k = kind(f.group(1));
        // A field of no clear kind takes its section's; so does one named only by a general word ("Color" under Hair).
        fieldKind = k != 0 && !(headingKind != 0 && general(f.group(1))) ? k : headingKind;
      } else if (line.trim().isEmpty()) {
        continue;
      } else if (subject && fieldKind == headingKind) {
        Matcher s = SENTENCE.matcher(line.trim());
        while (s.find()) {
          String sentence = PHOTO_LEAD.matcher(s.group().trim()).replaceFirst("");
          if (!sentence.isEmpty()) sentence = Character.toUpperCase(sentence.charAt(0)) + sentence.substring(1);
          String section = sentenceSection(sentence);
          if (section == null || sentence.isEmpty()) continue;
          // Someone else in the picture (an attendant behind her): not sorted into her sections.
          if (!keepOthers && THIRD.matcher(sentence).find()) continue;
          StringBuilder b = sorted.get(section);
          if (b == null) sorted.put(section, b = new StringBuilder());
          b.append(b.length() == 0 ? "" : " ").append(sentence);
        }
        continue;
      }
      // (Text under a field, a sub-bullet or a paragraph, goes with the field it follows.)
      if (fieldKind != want) continue;
      // A general section in the background: its sentences of the place and the light only.
      if (!avatar && generalSection) {
        Matcher s = SENTENCE.matcher(line);
        StringBuilder kept = new StringBuilder();
        while (s.find()) {
          String sentence = s.group();
          String bare = RX.all(sentence, "(?i),?\\s*(?:and\\s+)?(?:casting|creating|with|leaving)\\s+(?:only\\s+)?(?:minimal|soft|few|no|little|gentle|subtle|faint)\\s+shadows\\b", "");
          if (PLACE_SENTENCE.matcher(bare).find() && !aboutPerson(bare)) kept.append(sentence);
        }
        String indent = RX.all(line, "^(\\s*).*$", "$1");
        line = indent + RX.all(kept.toString(), "^\\s+", "");
        if (RX.all(line, "[*\\-+:\\s]", "").isEmpty()) continue;
      }
      if (personOnly) {
        Matcher s = SENTENCE.matcher(line);
        StringBuilder kept = new StringBuilder();
        while (s.find()) {
          String sentence = s.group();
          if (sentence.trim().isEmpty() || sentenceSection(RX.all(sentence, "\\*\\*[^*]+\\*\\*:?", "")) != null) kept.append(sentence);
        }
        // (A dropped first sentence leaves the next one's space: the line's own indent kept, no more.)
        String indent = RX.all(line, "^(\\s*).*$", "$1");
        line = indent + RX.all(kept.toString(), "^\\s+", "");
        if (RX.all(line, "[*\\-+:\\s]", "").isEmpty()) continue;
      }
      // (A heading of the other part not shown over a field of this one: "Background and Lighting" over a clothing note.)
      if (heading != null && !headingShown && headingKind != want) headingShown = true;
      if (heading != null && !headingShown) {
        if (out.length() > 0) out.append('\n');
        out.append(heading).append('\n');
        headingShown = true;
      }
      out.append(line).append('\n');
    }
    flush(sorted, out);
    if (avatar) return avatarOnly(out.toString(), keepOthers).trim();
    String bg = backgroundOnly(out.toString()).trim();
    // A plain backdrop and its light only ("a solid, neutral beige background, a subtle vignette"): nothing to render, no background.
    return plainOnly(bg) || placeOnly && lightOnly(bg) || noIndoor && plainIndoor(bg, interesting) ? "" : bg;
  }

  /** A room's words, and the outdoors' (a room with a view of a street is not a plain one). */
  static final Pattern INDOOR = RX.p("(?i)\\b(?:room|rooms|walls?|ceilings?|curtains?|drapes|windows?|floors?|flooring|carpet(?:ed)?|rugs?|doors?|doorways?|chandeliers?|radiators?|hallways?|corridors?|bedrooms?|interior|indoors?|wallpaper|moldings?|mouldings?|skirting|baseboards?|parquet|floorboards|mirrors?|sofas?|couch|beds?|headboard|wardrobes?|dresser|lamps?|sconces?|outlets?|air\\s+conditioner|apartment|staircase|closets?|cupboards?|cabinets?|cabinetry|shelves|shelving|plaster|panel(?:l)?ing|paneled|panelled)\\b");
  static final Pattern OUTDOOR = RX.p("(?i)\\b(?:sky|skies|clouds?|trees?|forest|woods|street|road|park|garden|beach|sea|ocean|lake|river|mountains?|hills?|field|meadow|outdoors?|outside|city|skyline|desert|snow|waterfall)\\b");

  static final Pattern BLAND = RX.p("(?i)\\b(?:nondescript|featureless|generic|unremarkable|minimalist|minimalistic|bland)\\b");

  /** Whether a background is a plain room: its words a room's, none of the outdoors' and none of `words` (Interesting words, comma-separated). */
  static boolean plainIndoor(String bg, String words) {
    // A bland place, indoors or out ("nondescript, grey and industrial buildings"), is a plain one too.
    boolean bland = BLAND.matcher(bg).find();
    if (bg.isEmpty() || !bland && !INDOOR.matcher(bg).find()) return false;
    // (A window's view counts as a room's: "a window looking out onto trees" is outdoors.)
    if (!bland && OUTDOOR.matcher(RX.all(bg, "(?i)christmas\\s+trees?", "")).find()) return false;
    String low = bg.toLowerCase(Locale.ROOT);
    for (String w : (words == null ? "" : words).split(",")) {
      String t = w.trim().toLowerCase(Locale.ROOT);
      if (!t.isEmpty() && RX.p("(?i)(?<![a-z])" + Pattern.quote(t) + "(?![a-z])").matcher(low).find()) return false;
    }
    return true;
  }

  /** Words of light, time of day and mood: no place in them. */
  static final Pattern LIGHT_WORD = RX.p("(?i)\\b(?:day|daytime|night|nighttime|morning|evening|afternoon|midday|noon|dusk|dawn|twilight|sunset|sunrise|golden|hour|glow|glows|glowing|sunny|sun|sunlight|sunshine|moonlight|light|lights|lighting|natural|ambient|harsh|direct|indirect|overhead|coming|comes|come|falls|falling|from|upper|lower|left|right|front|side|sides|top|bottom|above|seemingly|suggests|suggesting|suggest|appears|appear|seems|seem|be|across|scene|setting|atmosphere|mood|feel|feeling|calm|serene|peaceful|cozy|cosy|romantic|dreamy|moody|overall|creating|creates|create|casting|casts|cast|gentle|high|key|low|contrast|exposure|highlights|shadows?|hazy|haze|glare|bathed|bathes|filled|fills|tone|atmospheric|cinematic|dramatic|vibrant|airy|hint|hints|indicating|indicates|time|be|by|as|at|on|for|has|have|had|been|being|was|were|generally|mostly|primarily|mainly|likely|probably|somewhat|quite|fairly|rather|bit|more|less|most|much)\\b");

  /** Whether a background text is only light, time of day or mood (no place, no thing in it). */
  static boolean lightOnly(String bg) {
    if (bg.isEmpty()) return false;
    for (String line : bg.split("\n")) {
      if (HEADING.matcher(line).matches() || line.trim().isEmpty()) continue;
      String body = RX.all(line, "^\\s*(?:[*\\-+]\\s+)?(?:\\*\\*[^*]+\\*\\*:?)?", "");
      body = LIGHT_WORD.matcher(FILLER.matcher(body).replaceAll(" ")).replaceAll(" ");
      if (!RX.all(body, "[^A-Za-z]+", "").isEmpty()) return false;
    }
    return true;
  }

  /** Words of a plain backdrop: its colour, its light, its softness. */
  static final Pattern PLAIN_WORD = RX.p("(?i)\\b(?:solid|plain|neutral|seamless|studio|simple|blank|uniform|gradient|vignett\\w*)\\b");
  static final Pattern FILLER = RX.p("(?i)\\b(?:the|a|an|is|are|of|or|and|with|there|it|its|this|that|in|to|which|very|slightly|subtle|subtly|soft|softly|even|evenly|smooth|solid|plain|neutral|seamless|simple|blank|uniform|muted|pale|light|dark|deep|warm|cool|bright|dim|diffused|diffuse|gentle|flat|clean|minimal|minimalist|studio|background|backdrop|wall|color|colour|colored|coloured|tone|toned|tones|shade|hue|effect|vignette|vignetting|gradient|lighting|lit|illumination|illuminated|appears|gr[ae]y|grayish|greyish|beige|white|off-white|black|cream|creamy|ivory|tan|taupe|brown|blue|pink|red|green|yellow|orange|purple|lavender|teal|silver|gold|golden|peach|charcoal|edges|corners|darker|lighter|toward|towards)\\b");

  /** Whether a background text is only a plain backdrop and its light (every sentence of filler words, one of them plain). */
  static boolean plainOnly(String bg) {
    if (bg.isEmpty()) return false;
    boolean plain = false;
    for (String line : bg.split("\n")) {
      if (HEADING.matcher(line).matches() || line.trim().isEmpty()) continue;
      String body = RX.all(line, "^\\s*(?:[*\\-+]\\s+)?(?:\\*\\*[^*]+\\*\\*:?)?", "");
      if (PLAIN_WORD.matcher(body).find()) plain = true;
      if (!RX.all(FILLER.matcher(body).replaceAll(" "), "[^A-Za-z]+", "").isEmpty()) return false;
    }
    return plain;
  }

  /** Whether a text has a heading or a field (else it is plain paragraphs). */
  /**
   * "**Background:** Beyond her, the ocean..." (a heading with its text on the line): the heading a line of its own. (The rescue
   * steps follow heading lines only: an answer written so had none, its sentences none's, every one of them skipped.)
   */
  static String inlineSplit(String text) {
    String t = text.replace("\r", "");
    return t.indexOf("**") < 0 ? t : INLINE_HEADING.matcher(t).replaceAll("$1\n$2");
  }

  static boolean hasHeadings(String text) {
    text = lines(text);
    for (String line : text.replace("\r", "").split("\n")) if (HEADING.matcher(line).matches() || FIELD.matcher(line).matches() || INLINE_HEADING.matcher(line).find()) return true;
    return false;
  }

  static final Pattern FLAT_FIELD = RX.p("[ \\t]+[*\\-+][ \\t]+(\\*\\*[^*\\n]{1,80}?(?::\\*\\*|\\*\\*:))");
  static final Pattern FLAT_BARE = RX.p("(?:^|(?<=[.!?\"\u201d)])[ \\t]+)(\\*\\*[^*\\n:]{1,60}\\*\\*)(?:[ \\t]+(?=\\S)|(?=\\n)|$)");
  static final Pattern FLAT_HEADING = RX.p("([^\\s*])[ \\t]+(\\*\\*[^*\\n]{1,80}?(?::\\*\\*|\\*\\*:))");

  /**
   * A text kept on one line (a group's section: "**Subject:** ... *   **Hair:** ... **Lighting:** ..."): its headings and
   * fields back on lines of their own, as the answer had them. A text of several lines is as it is.
   */
  static String lines(String text) {
    if (text == null || text.indexOf('\n') >= 0 || text.indexOf("**") < 0) return text;
    String t = FLAT_FIELD.matcher(text).replaceAll("\n*   $1");
    t = FLAT_HEADING.matcher(t).replaceAll("$1\n$2");
    // ("**Body and Pose** The subject is...": a heading with no colon, at the start or after a sentence, on a line of its own.)
    return RX.first(FLAT_BARE.matcher(t).replaceAll("\n$1\n"), "^\n", "");
  }

  /** A section of no part's own ("General Observations", "Notes", "Description"): split between the avatar and the background. */
  static final Pattern GENERAL_HEADING = RX.p("(?i)\\b(?:general|observations?|notes?|description|overall|misc\\w*|additional)\\b");

  /** A sentence about the place or its light (a plain answer's background). */
  static final Pattern PLACE_SENTENCE = RX.p("(?i)\\b(?:background|backdrop|setting|scene|environment|surroundings|lighting|light|lit|room|wall|walls|curtains?|drapes|window|sky|outdoors?|indoors?|interior|landscape|street|forest|beach|garden|park)\\b");

  /** A sentence: up to . ! ? followed by a space or the end (a dot inside a name, "photo.png.jpg", does not end it). */
  static final Pattern SENTENCE = RX.p("(?:[^.!?]|[.!?]+(?=[^\\s.!?\"'\u201d)\\]]))+(?:[.!?]+[\"'\u201d)\\]]*|$)");
  /** A Subject sentence's section, the first that fits (null: about the picture, or nothing for the avatar). */
  /** A Subject sentence's sections, by its words (the section with the most of them wins; on a tie the first here). */
  private static volatile Pattern[] SECTION_PATTERNS;

  /** SENTENCE_SECTIONS' pattern `i` ("(?i)" + its words), made once. */
  static Pattern sectionPattern(int i) {
    Pattern[] ps = SECTION_PATTERNS;
    if (ps == null) {
      ps = new Pattern[SENTENCE_SECTIONS.length];
      for (int k = 0; k < ps.length; k++) ps[k] = RX.p("(?i)" + SENTENCE_SECTIONS[k][1]);
      SECTION_PATTERNS = ps;
    }
    return ps[i];
  }

  static final String[][] SENTENCE_SECTIONS = {
      {"Appearance", "\\b(fairy|fairies|elf|elven|mermaid|angel|angelic|witch|princess|nymph|goddess|vampire|hair|hairs|blonde|brunette|redhead|auburn|skin|complexion|eyes?|eyebrows?|eyelashes|lashes|nose|nostrils?|lips|mouth|smile|smiling|smirk|teeth|cheeks?|chin|jaw|jawline|face|expression|makeup|eyeshadow|eyeliner|mascara|lipstick|blush|young|adult|aged?|woman|man|girl|boy|lady|freckles|nails?|fingernails?|manicured?|manicure|nail\\s+polish)\\b"},
      {"Accessories", "\\b(earrings?|necklaces?|jewell?ery|bracelets?|rings?|glasses|eyeglasses|sunglasses|watch|piercings?|pendant|choker|bag|handbag|purse|clutch|scarf|crown|tiara|headband|headpiece|accessori[sz]ed|accessories)\\b"},
      {"Clothing", "\\b(wear|wears|wearing|worn|dressed|costume|gown|dress|shirt|top|blouse|jacket|coat|hat|cap|beanie|skirt|jeans|trousers|pants|shorts|bikini|swimsuit|outfit|attire|clothing|clothes|garment|sweater|turtleneck|cardigan|hoodie|suit|gown|shoes|boots|sneakers|heels|sleeves?|stole|wrap|cloak|cape|shawl|mantle|robe|bodysuit|armor|armour|corset|camisole|bralette|lingerie|stockings|leggings|fur|lace|satin|silk|denim)\\b"},
      {"Pose", "\\b(positioned|position|reclining|reclines|reclined|perched|crouch|crouches|crouching|squat|squats|squatting|bending|bends|bent|straddling|stand|stands|standing|sit|sits|sitting|seated|pose|poses|posing|posture|lean|leans|leaning|kneel|kneels|kneeling|lying|lies|walking|walks|arms?|hands?|legs?|crossed|hips?|angled|tilted|gaze)\\b"},
      {"Action", "\\b(holding|holds|biting|bites|bite|eating|eats|drinking|drinks|riding|rides|straddling|straddles|playing|plays|reading|reads|carrying|carries|hugging|hugs|waving|dancing|dances|running|jumping|jumps)\\b"},
      {"Body", "\\b(tattoos?|chest|shoulders?|waist|figure|build|slim|athletic|petite|tall|body|hourglass|curvy)\\b"}};
  /** The sections as written: the person first, then how they stand, what they wear. */
  static final String[] SHOWN_ORDER = {"Appearance", "Pose", "Action", "Clothing", "Accessories", "Body"};
  static final Pattern ABOUT_PICTURE = RX.p("(?i)\\b(image|picture|photo|photograph|portrait|frame|framing|camera|shot|close-up|composition|rendering|rendered|depicts|lighting|lit|shadows?|background|view|bust-up|waist-up|headshot|head-and-shoulders|illustration|artwork|focal\\s+point|central\\s+focus|cropped|centered|foreground|selfie|(?:camera|slight|low|high|eye-level)\\s+angle)\\b");

  static String sentenceSection(String sentence) {
    if (ABOUT_PICTURE.matcher(sentence).find()) return null;
    String best = null;
    int most = 0;
    for (int si = 0; si < SENTENCE_SECTIONS.length; si++) {
      String[] s = SENTENCE_SECTIONS[si];
      // (Each made once: made again for every sentence, a folder's answers took minutes.)
      Matcher m = sectionPattern(si).matcher(sentence);
      int n = 0;
      while (m.find()) n++;
      if (n > most) {
        most = n;
        best = s[0];
      }
    }
    return best;
  }

  /**
   * The avatar text's sentences that are not about the person alone left out: about the picture ("The image is cropped
   * ...", "Only the collar is visible ..."), a sexual act or another figure in it; "visible at the bottom edge of the frame"
   * and the like cut from a sentence that stays. A field left with no sentence goes, and a heading left with nothing under it.
   */
  static final Pattern NOT_AVATAR = RX.p("(?i)^\\s*(?:the|this)\\s+(?:image|picture|photo|frame|framing|composition)\\b|^\\s*only\\b.*\\bvisible\\b|\\bcropped\\b|\\blighting\\b"
      // The room behind her, the light on her, how the picture was made: not the person.
      + "|\\b(?:the|in\\s+the|into\\s+the|against\\s+the)\\s+(?:back|fore)ground\\b|\\bbehind\\s+her\\b|\\bwalls?\\b|\\bwindows?\\b|\\bsunlit\\b|\\bshaded\\b(?![^.]*\\b(?:eyeshadow|eye\\s+shadow|eyeliner|makeup|make-up|blush|kohl)\\b)|\\bshadows?\\s+(?:is\\s+|are\\s+)?cast\\b|\\b(?:of|in)\\s+the\\s+(?:image|picture|photo|frame)\\b|\\bdoors?\\b|\\b(?:living\\s+|bed|class|bath)?room\\b|\\bdaylight\\b|\\bsunlight\\b|\\billuminat\\w*|\\bscene\\b"
      + "|\\b(?:digitally\\s+)?rendered\\b|\\brendering\\b|\\bretouched\\b|\\bairbrushed\\b|\\bai\\s+images?\\b"
      + "|\\b(?:penetrat\\w*|cowgirl|fellatio|penis|erect|erection|sexual(?:ly)?|intercourse|ejaculat\\w*|masturbat\\w*|genitals?|vagina|male\\s+figure|second\\s+figure|another\\s+(?:person|figure))\\b");
  /** Sentences about nudity (left out of the avatar text unless Keep nudity descriptions is ticked). */
  // ("Nude" as a colour is not nudity: nude lipstick, a nude shade, pinkish-nude, nude-pink, "pink or nude lip gloss".)
  static final Pattern NUDITY = RX.p("(?i)\\b(?:phallus|penis|topless|shirtless|bottomless|(?<!-)nude(?!-|(?:\\s+or\\s+[\\w-]+)?\\s+(?:lips?|lipstick|lipsticks|lip\\s*gloss|gloss|glossy|shades?|colou?rs?|colou?red|tones?|toned|tint(?:ed)?|polish|nails?|manicure|eyeliner|eyeshadow|finish|hue|palette|makeup|make-up|heels|pumps|shoes|sandals|stockings|tights|beige|pink|peach|brown|mauve|rose|taupe|matte)\\b)|nudity|naked|breasts?|nipples?|areolas?|areolae|bare\\s+chest(?:ed)?|buttocks|pubic|undressed|unclothed)\\b");
  static final Pattern FRAME_WORDS = RX.p("(?i)\\s+(?:centrally|centered)\\s+framed\\b|,?\\s+in\\s+the\\s+(?:center\\s+|lower\\s+|upper\\s+|left\\s+|right\\s+)?foreground\\b|\\s*\\([^()]*\\b(?:image|viewer|viewer's|frame|picture|photo)\\b[^()]*\\)|,?\\s*(?:visible\\s+)?(?:on|at|in)\\s+the\\s+(?:far\\s+|lower\\s+|upper\\s+|bottom\\s+|top\\s+)?(?:left|right|bottom|top)(?:\\s+(?:side|edge|corner|half))?\\s+of\\s+the\\s+(?:image|frame|picture|photo)\\b|,?\\s*(?:which|that)\\s+(?:is|are)\\s+(?:only\\s+)?visible\\s+(?:at|in|on|along)\\s+the\\s+[^.;,]*"
      + "|\\s+(?:is|are)\\s+(?:only\\s+|just\\s+|partially\\s+)?visible\\s+(?:at|in|on|along)\\s+the\\s+[^.;,]*?\\b(?:edge|corner|frame|image)\\b(?:\\s+of\\s+the\\s+(?:frame|image))?(?=\\s*[.,;])"
      + "|,?\\s*disappearing\\s+off\\s+[^.;]*?frame|,?\\s*(?:though|but)\\s+(?:it\\s+is\\s+)?(?:mostly\\s+)?out\\s+of\\s+(?:the\\s+)?frame");

  /** "The image features a young woman...": the photo's lead, cut so the sentence about her stays. */
  static final Pattern PHOTO_LEAD = RX.p("(?i)^(?:the|this)\\s+(?:image|picture|photo(?:graph)?|portrait|shot)\\s+(?:features|shows|depicts|portrays|presents|captures|displays|is\\s+of)\\s+");

  /** A thing of the room said where it stands ("To the right, there is a dark wooden side table with a patterned top"): the background's, under any heading. */
  static final Pattern ROOM_THING = RX.p("(?i)^\\W*(?:(?:to|on|at)\\s+the\\s+(?:far\\s+)?(?:left|right)(?:\\s+(?:side|edge))?(?:\\s+of\\s+the\\s+(?:frame|image|picture))?\\s*,\\s*|in\\s+the\\s+(?:background|corner)\\s*,\\s*|behind\\s+(?:her|the\\s+subject)\\s*,\\s*)?there\\s+(?:is|are)\\s+(?:also\\s+)?(?:an?|two|three|several|some)\\s+[^.]*?\\b(?:tables?|chairs?|armchairs?|upholstery|lamps?|sofas?|couch|couches|beds?|shelf|shelves|cabinets?|dressers?|desks?|plants?|vases?|windows?|doors?|curtains?|paintings?|mirrors?|rugs?|pillows?|cushions?|stools?|benches?|nightstands?|wardrobes?|bookcases?|trees?|bushes|flowers?)\\b");

  /** A section about a figure, a person or people ("Human Figure", "Background Figure", "Person"). */
  static final Pattern FIGURE_HEADING = RX.p("(?i)\\b(?:figures?|persons?|people|individuals?|passers?-?by|bystanders?|crowd)\\b");

  /** Where a thing stands beside her ("To the right of the woman, a large evergreen tree dominates the mid-ground"). */
  static final Pattern BESIDE_HER = RX.p("(?i)^\\W*(?:(?:directly|just|immediately)\\s+)?(?:(?:to|on)\\s+the\\s+(?:far\\s+)?(?:left|right)\\s+(?:side\\s+)?of|behind|beside|next\\s+to|above|beyond)\\s+(?:the\\s+(?:woman|subject|girl|model|figure)|her)"
      // ("Directly behind her is a large private jet": the thing said straight after, no comma.)
      + "(?:\\s*,\\s*|\\s+(?:is|are|stands|stand|sits|looms|rises|hangs)\\s+)");

  /** A thing beside her, said of itself (no more of her, nor her clothes): the background's. */
  static boolean besideHer(String sentence) {
    Matcher m = BESIDE_HER.matcher(sentence);
    if (!m.lookingAt()) return false;
    String rest = sentence.substring(m.end());
    return !HER.matcher(rest).find() && !RESCUE_WEAR.matcher(rest).find() && !RX.p("(?i)\\b(?:woman|man|person|people|figure|subject)\\b").matcher(rest).find();
  }

  /** A sentence about an object (the thing in her mouth or hands, "The object—which appears to be a thick stick"): not her look; the action text's with Create actions. */
  static final Pattern OBJECT_SENTENCE = RX.p("(?i)^\\W*(?:the|this|that|an?)\\s+(?:[\\w-]+\\s+)?object\\b|\\bobject\\b[^.]*\\b(?:mouth|lips|inside|between)\\b|\\b(?:mouth|lips)\\b[^.]*\\bobject\\b");

  /** He and she both in a text: two people (the avatar is hers; his sentences left out). */
  static final Pattern HER = RX.p("(?i)\\b(?:she|her|hers|herself)\\b");
  /** Someone else in the picture: an attendant, a bystander, another woman, a second figure. */
  static final Pattern THIRD = RX.p("(?i)\\b(?:attendants?|stewardess(?:es)?|bystanders?|passers?-?by|pedestrians?|crowds?|onlookers?|spectators?|waiters?|waitress(?:es)?|guards?|officers?|soldiers?|companions?|audience)\\b"
      + "|\\b(?:another|a\\s+second|the\\s+second|the\\s+other|other|second|third)\\s+(?:woman|women|girl|man|men|person|people|figure|figures|individual|character)\\b|\\b(?:people|persons|figures)\\s+in\\s+the\\s+background\\b");
  /** A heading about someone else ("The Attendant", "Second Figure", "The Man", "Other People"). */
  static final Pattern OTHER_HEADING = RX.p("(?i)\\b(?:attendant|bystander|crowd|onlookers?|secondary\\s+(?:figure|person|character|subject|woman|man|people)s?|second\\s+(?:figure|person|woman|man)|other\\s+(?:people|persons|figures?|woman|man)|the\\s+man|male\\s+figure|background\\s+(?:figure|person|people)s?)\\b"
      // (02122026: him and the two together: "Lower Subject (Male)", "The Male Partner", "Intercourse and Anatomy", "Erotic/Nude Nature".)
      + "|\\b(?:male|man's|partner|intercourse|erotic|nude|nudity|sexual|explicit|areas\\s+of\\s+interest|lower\\s+body|lower\\s+half)\\b");
  /** A heading about him or the two of them together: never the background's ("Erotic/Nude Nature"). */
  static final Pattern INTIMATE_HEADING = RX.p("(?i)\\b(?:male|man's|partner|intercourse|erotic|nude|nudity|sexual|areas\\s+of\\s+interest)\\b");
  /**
   * "They are positioned on a surface that appears to be a bed or floor covered with a rug": how they are placed is the
   * action's ("They are positioned on a surface."), the place the background's ("The surface is a bed or floor covered with a rug.").
   */
  static final Pattern PLACED_ON = RX.p("(?i)^(\\W*(?:they|she|he|the\\s+(?:two\\s+)?(?:figures|couple|pair|woman|man|subjects?))\\s+(?:are|is)\\s+(?:positioned|lying|laying|sitting|seated|kneeling|reclining|placed|resting|propped)\\s+(?:on|upon|in|against|atop)\\s+(?:a|an|the)\\s+([a-z-]+))\\s+(?:that|which)\\s+(?:appears\\s+to\\s+be|seems\\s+to\\s+be|looks\\s+like|is)\\s+(.+?)[.!?]?\\s*$");

  /** The action's half of such a sentence ("They are positioned on a surface."), or null. */
  static String placedAction(String sentence) {
    Matcher m = PLACED_ON.matcher(sentence.trim());
    return m.matches() ? m.group(1).trim() + "." : null;
  }

  /** The background's half ("The surface is a bed..."), or null. */
  static String placedPlace(String sentence) {
    Matcher m = PLACED_ON.matcher(sentence.trim());
    return m.matches() ? "The " + m.group(2).toLowerCase(Locale.ROOT) + " is " + m.group(3).trim() + "." : null;
  }

  /** A heading about a creature or a thing in the picture, not her ("The Bird", "The Object", "Eagle", "The Rooster"). */
  static final Pattern THING_HEADING = RX.p("(?i)\\b(?:objects?|items?|toys?|birds?|eagles?|owls?|hawks?|falcons?|parrots?|roosters?|chickens?|hens?|ducks?|swans?|dogs?|pupp(?:y|ies)|cats?|kittens?|horses?|ponies|pony|unicorns?|dragons?|animals?|creatures?|pets?|wolf|wolves|foxes|fox|bears?|rabbits?|bunn(?:y|ies)|deer|snakes?|fish|butterfl(?:y|ies)|monsters?|beasts?|vehicles?|cars?)\\b");
  static final Pattern HER_HEADING = RX.p("(?i)\\b(?:woman|women|girl|lady|subject|fairy|figure|model|person|character|avatar|she|her|heroine|princess|mermaid|elf|witch|angel|goddess|nymph|queen|bride|dancer|rider|holding|holds|hands?|props?|accessor(?:y|ies)|clothing|attire|outfit)\\b");

  /** A heading about someone or something other than her: another person ("The Man") or a creature or thing ("The Bird", "The Object"). */
  static boolean otherHeading(String name) {
    return OTHER_HEADING.matcher(name).find() || THING_HEADING.matcher(name).find() && !HER_HEADING.matcher(name).find();
  }

  /** A sentence about him ("He is positioned behind her..."). */
  static final Pattern HIS_SENTENCE = RX.p("(?i)^\\W*(?:he|his|him|the\\s+man|the\\s+man's|a\\s+man)\\b");
  static final Pattern OTHER_PERSON = RX.p("(?i)\\b(?:he|his|him|himself|man|man's|male|boy|boyfriend|husband|partner)\\b");

  static String avatarOnly(String text) {
    return avatarOnly(text, false);
  }

  /** Someone in a background sentence (the person the picture is of, or anyone). */
  static final Pattern PERSON = RX.p("(?i)\\b(?:she|her|hers|herself|he|him|his|woman|women|girl|man|men|person|people|subject|model|figure|characters?|viewer|viewer's"
      + "|face|faces|cheeks?|cheekbones?|nose|forehead|temples?|eyes?|lips|mouth|skin|hair|chin|jawline|shadows?|silhouette|muscles?|muscular|muscle\\s+definition|abs|physique|torso|body|bodies|blonde?|brunette|redhead|auburn|ginger)\\b");
  /** A background sentence about a person: PERSON's words, shadows alone not one ("soft light with long shadows" is the place's). */
  static boolean aboutPerson(String sentence) {
    // (A body of water is no one's body.)
    // (A temple is a building unless it is hers.)
    // (A clock's or a cliff's face is no one's: "It has a white face with black Roman numerals".)
    String t0 = RX.p("(?i)\\b(?:clock|dial|numerals|watch|cliff|rock|mountain)\\b").matcher(sentence).find() ? RX.all(sentence, "(?i)\\bfaces?\\b", "") : sentence;
    // (A sofa that faces a television: the verb, no one's face.)
    t0 = RX.all(t0, "(?i)\\bfaces\\s+(?=(?:a|an|the|toward|towards|onto|out)\\b)", "");
    // (A car's, a plane's or a phone's model is no one's: "a classic 1960s model, likely a Ford Mustang".)
    if (RX.p("(?i)\\b(?:car|cars|vehicle|truck|motorcycle|bike|plane|aircraft|boat|phone|camera|cam|mustang|ford|porsche|ferrari|camaro|chevrolet|cockpit|jet|roof|hood|fuselage)\\b").matcher(t0).find())
      t0 = RX.all(t0, "(?i)\\b(?:models?|bod(?:y|ies)|muscle|nose)\\b", "");
    t0 = RX.all(t0, "(?i)\\bsilhouettes?\\s+of\\s+(?:a|the)\\s+(?:distant\\s+)?(?:skyscraper|building|tower|city|skyline)", "");
    String t = RX.all(RX.all(RX.all(t0, "(?i)(?<!her\\s)(?<!his\\s)(?<!the\\s)\\btemples?\\b", ""), "(?i)\\bshadows?\\b", ""), "(?i)\\bbod(?:y|ies)\\s+of\\s+(?:[\\w,-]+\\s+){0,4}?water\\b", "water");
    // (A silhouette of trees, a skyline or a mountain is the place's: "giving them a clean, vertical silhouette".)
    if (SILHOUETTE_OF_PLACE.matcher(t).find()) t = RX.all(t, "(?i)\\bsilhouett(?:e|es|ed)\\b", "");
    return PERSON.matcher(t).find();
  }

  /** Things of a place that can be a silhouette ("palm trees ... a vertical silhouette", "the skyline's silhouette"). */
  static final Pattern SILHOUETTE_OF_PLACE = RX.p("(?i)\\b(?:trees?|palms?|fronds|trunks?|branches|forest|mountains?|hills?|peaks?|ridges?|cliffs?|rocks?|buildings?|skyline|towers?|spires?|rooftops?|city|castle|church|bridge|cranes?|masts?|ships?|boats?|fences?|poles?)\\b");

  /** A heading about a vehicle ("The Foreground (The Vehicle)", "The Car", "Motorcycle"), not her ("The Woman on the Motorcycle" is hers). */
  static final Pattern VEHICLE_HEADING = RX.p("(?i)\\b(?:vehicles?|cars?|automobiles?|convertibles?|trucks?|pickups?|jeeps?|vans?|buses|bus|motorcycles?|motorbikes?|scooters?|bicycles?|bikes?|boats?|yachts?|ships?|trains?|trams?|tractors?|carriages?|sleds?|sleighs?|limousines?|taxis?|cockpit|dashboard)\\b");
  static boolean vehicleHeading(String name) {
    return VEHICLE_HEADING.matcher(name).find() && !HER_HEADING.matcher(name).find() && !OTHER_HEADING.matcher(name).find();
  }
  /** The people in a vehicle. */
  static final Pattern RIDER = RX.p("(?i)\\b(?:drivers?|driver['\u2019]s|passengers?|passenger['\u2019]s|riders?|occupants?)\\b(?![\\s-]+(?:side|door|doors|window|windows|seat|seats|mirror|footwell|area|compartment))");
  /** The seat she is in ("the driver's seat"): the action's "She sits in the driver's seat." */
  static final Pattern SEAT_SPOT = RX.p("(?i)\\b(?:the\\s+)?((?:driver['\u2019]s|passenger(?:['\u2019]s)?|front|back|rear)\\s+seat)\\b");
  /** Driving or riding: what she does there. */
  static final Pattern DRIVING = RX.p("(?i)\\b(?:driver['\u2019]s\\s+seat|passenger(?:['\u2019]s)?\\s+seat|(?:front|back|rear)\\s+seat|steering\\s+wheel|behind\\s+the\\s+wheel|at\\s+the\\s+wheel|handlebars?|driv(?:e|es|ing)|rid(?:e|es|ing)|steer(?:s|ing)?|saddle)\\b");
  /** Where she is in it ("is visible in the driver's seat"), cut from her look. */
  static final Pattern SEAT_PLACE = RX.p("(?i),?\\s+(?:is\\s+|are\\s+)?(?:(?:clearly\\s+|partially\\s+)?visible\\s+|seen\\s+|sitting\\s+|seated\\s+|sits\\s+)?(?:in|at|behind|on)\\s+the\\s+(?:driver['\u2019]s|passenger(?:['\u2019]s)?|front|back|rear)\\s+seat\\b");
  /** "Through the windshield, a woman...": how she is seen, cut. */
  static final Pattern SEEN_THROUGH = RX.p("(?i)^\\W*(?:through|inside|in|behind|beyond)\\s+the\\s+(?:[\\w-]+\\s+)?(?:windshield|windscreen|window|glass|car|vehicle|cab|cabin|cockpit)\\s*,\\s*");

  /**
   * A vehicle's section: its sentences about the driver or a passenger taken out of it, her look into a Subject section
   * and her driving (the driver's seat, the steering wheel) into an Action section after it; the car's own stay (the background's).
   */
  static String vehiclesSplit(String text) {
    if (text == null || !VEHICLE_HEADING.matcher(text).find()) return text;
    StringBuilder out = new StringBuilder(), look = new StringBuilder(), act = new StringBuilder();
    Pattern label = RX.p("^(\\s*[*\\-+]\\s+\\*\\*[^*]+\\*\\*:?\\s*)(.*)$");
    Pattern both = RX.p("(?i)^(\\W*(?:she|he|they|the\\s+(?:woman|man|driver|passenger))\\s+(?:is|are)\\s+.+?)(?:,\\s*|\\s+)and\\s+(?:is|are)\\s+(.+)$");
    boolean in = false;
    String[] all = text.split("\n", -1);
    for (int i = 0; i < all.length; i++) {
      String line = all[i];
      Matcher hm = HEADING.matcher(line);
      if (hm.matches()) {
        riders(out, look, act);
        in = vehicleHeading(hm.group(1));
        out.append(line).append('\n');
        continue;
      }
      if (!in || line.trim().isEmpty()) {
        out.append(line).append(i < all.length - 1 ? "\n" : "");
        continue;
      }
      Matcher lm = label.matcher(line);
      String head = lm.matches() ? lm.group(1) : line.substring(0, line.length() - RX.all(line, "^\\s*(?:[*\\-+]\\s+)?", "").length());
      String body = lm.matches() ? lm.group(2) : line.substring(head.length());
      StringBuilder kept = new StringBuilder();
      Matcher sm = SENTENCE.matcher(body);
      while (sm.find()) {
        String sentence = sm.group().trim();
        if (sentence.isEmpty()) continue;
        if (!SCENE_PERSON.matcher(sentence).find() && !RIDER.matcher(sentence).find()) {
          kept.append(kept.length() == 0 ? "" : " ").append(sentence);
          continue;
        }
        // "She is wearing a white top and is holding the steering wheel": her look and her driving apart.
        List<String> pieces = new ArrayList<String>();
        Matcher b = both.matcher(RX.all(sentence, "[.!?]+$", ""));
        if (b.matches() && DRIVING.matcher(b.group(1)).find() != DRIVING.matcher(b.group(2)).find()) {
          pieces.add(b.group(1).trim() + ".");
          pieces.add(RX.first(b.group(1), "(?i)^(\\W*\\w+(?:\\s+(?:woman|man|driver|passenger))?\\s+(?:is|are)\\s+).*$", "$1") + b.group(2).trim() + ".");
        } else pieces.add(sentence);
        for (String p : pieces) {
          String seen = SEEN_THROUGH.matcher(p).replaceFirst("");
          seen = seen.isEmpty() ? seen : Character.toUpperCase(seen.charAt(0)) + seen.substring(1);
          if (DRIVING.matcher(p).find()) {
            // "A woman ... is visible in the driver's seat": "She sits in the driver's seat." (her look goes to the Subject).
            Matcher seat = SEAT_SPOT.matcher(p);
            String only = DRIVING.matcher(SEAT_PLACE.matcher(p).replaceAll("")).find() ? null : seat.find() ? seat.group(1) : null;
            String who = RX.p("(?i)\\b(?:he|his|him|man)\\b").matcher(p).find() && !HER.matcher(p).find() ? "He" : "She";
            String said = only != null ? who + " sits in the " + only.toLowerCase(Locale.ROOT) + "." : seen;
            act.append(act.length() == 0 ? "" : " ").append(said);
          }
          // Her look, without where she sits: "A woman with long brown hair."
          String her = RX.all(RX.all(SEAT_PLACE.matcher(seen).replaceAll(""), "\\s+(?:is|are)\\s+(?:clearly\\s+|partially\\s+)?(?:visible|seen)\\s*(?=[.!?]?$)", ""), "\\s+([.,;])", "$1");
          String section = sentenceSection(DRIVING.matcher(her).replaceAll(""));
          if (section != null && !section.equals("Pose") && !section.equals("Action") && !(DRIVING.matcher(her).find() && act.indexOf(seen) >= 0 && section == null))
            look.append(look.length() == 0 ? "" : " ").append(RX.matches(her, ".*[.!?]$") ? her : her + ".");
        }
      }
      if (kept.length() > 0) out.append(head).append(kept).append('\n');
    }
    riders(out, look, act);
    return out.toString();
  }

  /** The riders taken out of a vehicle's section: after it, as Subject (her look) and Action (her driving). */
  private static void riders(StringBuilder out, StringBuilder look, StringBuilder act) {
    if (look.length() == 0 && act.length() == 0) return;
    while (out.length() > 1 && out.charAt(out.length() - 1) == '\n' && out.charAt(out.length() - 2) == '\n') out.setLength(out.length() - 1);
    if (look.length() > 0) out.append("\n**Subject**\n").append(look).append('\n');
    if (act.length() > 0) out.append("\n**Action**\n").append(act).append('\n');
    out.append('\n');
    look.setLength(0);
    act.setLength(0);
  }

  /**
   * Someone in the picture: a person's words ("a mountain face", "a body of water", "man-made", people far off in a
   * street are not). An answer with none is a scenery: all of it its background, no avatar.
   */
  static final Pattern SCENE_PERSON = RX.p("(?i)\\b(?:she|her|hers|herself|he|him|his|himself|woman|women|girls?|(?<!-)man(?!-)|(?<!-)men(?!-)|boys?|lady|ladies|gentleman|person|model|bride|groom|child|guy|couple"
      + "|selfie|wearing|wears|worn|dressed|outfit|hair|hairstyle|eyes|lips|cheeks?|smil(?:e|es|ing)|posing|poses|avatar)\\b");

  /** Whether an answer is a scenery (no one in it): its text after the question, as written. */
  public static boolean scenery(String text) {
    if (text == null || text.trim().isEmpty()) return false;
    // (A refusal, or a text of no place at all, is no scenery: nothing to render.)
    return !SCENE_PERSON.matcher(text).find() && SCENE_PLACE.matcher(text).find() && !REFUSAL.matcher(text).find();
  }

  /** A place's words (a scenery has one at least). */
  static final Pattern SCENE_PLACE = RX.p("(?i)\\b(?:background|setting|scene|scenery|environment|surroundings|landscape|cityscape|seascape|sky|clouds?|sun|sunset|sunrise|dawn|dusk|night|"
      + "mountains?|hills?|valley|lake|river|sea|ocean|beach|shore|coast|waves?|water|forest|woods|trees?|garden|park|field|meadow|desert|snow|street|road|alley|town|city|village|buildings?|houses?|"
      + "architecture|church|castle|bridge|harbou?r|room|interior|indoors?|outdoors?|lighting|light|foreground)\\b");
  /** A refusal or an apology instead of a description. */
  static final Pattern REFUSAL = RX.p("(?i)\\b(?:i\\s+can(?:'|\u2019)?t|i\\s+cannot|i\\s+am\\s+unable|i'm\\s+unable|unable\\s+to\\s+(?:help|provide|describe)|sorry|i\\s+won't)\\b");

  /** Whether a text has headings or fields and all of them are the background's ("Background", "Setting and Lighting"). */
  static boolean backgroundHeadingsOnly(String text) {
    Matcher m = RX.p("\\*\\*([^*\\n]+?)\\*\\*").matcher(text);
    boolean any = false;
    while (m.find()) {
      any = true;
      if (kind(m.group(1)) != 2) return false;
    }
    return any;
  }

  /** A line before the description ("Here is a description of the image:", "Sure!"): not the place's. */
  static final Pattern INTRO_LINE = RX.p("(?i)^\\s*(?:here\\s+is|here's|sure|okay|ok|certainly|of\\s+course|absolutely)\\b[^\\n]*$|^[^*\\n]*\\bdescri(?:be|ption)\\b[^*\\n]*:\\s*$");

  /** A scenery's background text: all of it, its lead-in lines left out, "The image shows a street" as "A street"; null when nothing is left. */
  static String sceneryText(String text) {
    StringBuilder out = new StringBuilder();
    for (String line : lines(text).split("\n")) {
      if (INTRO_LINE.matcher(line).matches()) continue;
      String t = line;
      Matcher lead = PHOTO_LEAD.matcher(t.trim());
      if (lead.find()) {
        String rest = t.trim().substring(lead.end());
        t = rest.isEmpty() ? "" : Character.toUpperCase(rest.charAt(0)) + rest.substring(1);
      }
      if (t.trim().isEmpty() && out.length() == 0) continue;
      out.append(t).append('\n');
    }
    String bg = RX.all(out.toString(), "\n{3,}", "\n\n").trim();
    if (bg.isEmpty()) return null;
    return hasHeadings(bg) ? bg : "**Background**\n" + bg;
  }

  /** About the photograph, not the place (focus, bokeh, resolution, the camera): nothing for a render to draw. */
  static final Pattern PHOTO_ONLY = RX.p("(?i)\\b(?:visual\\s+style|art\\s+style|aesthetic|digitally\\s+illustrated|illustrat(?:ed|ion)|anime|comic(?:-book)?|cartoon|rendered|shading|out\\s+of\\s+focus|bokeh|depth\\s+of\\s+field|soft\\s+focus|in\\s+focus|blurr?(?:ed|y)?|resolution|smartphone|camera|photo(?:graph)?|image|selfie)\\b");
  /** The photo's blur in a sentence of the place ("completely out of focus", "blurred"): cut, the place kept. */
  static final Pattern BLUR_WORDS = RX.p("(?i)\\s*\\b(?:completely|slightly|heavily|softly|very|mostly|entirely)?\\s*(?:out[\\s-]+of[\\s-]+focus|blurr?(?:ed|y)|soft-focus|in\\s+soft\\s+focus)(?:\\s+\\(bokeh\\))?\\b");
  static final String BLUR_REPLACE = "";

  /** Where things are from her ("behind her", "Directly above and slightly behind her"): the place kept, her left out. */
  static final Pattern FROM_HER = RX.p("(?i)\\b(above|behind|beside|below|beneath|around|near|over|under)(\\s+and\\s+(?:slightly\\s+)?(?:above|behind|beside|below))?\\s+(?:her\\s+(?:left\\s+|right\\s+)?(?:arms?|hands?|elbows?|legs?|hips?|knees?|feet|foot|shoulders?)|her(?:\\s+(?:head|shoulders?|back|body|neck|hair))?|the\\s+(?:woman|subject|model)(?:['\u2019]s\\s+(?:head|shoulders?|back|body|neck|hair|face|feet|legs?))?)\\b");
  static final Pattern NEXT_TO_HER = RX.p("(?i),?\\s*\\b(?:(?:next\\s+to|in\\s+front\\s+of|to\\s+the\\s+(?:left|right)\\s+of|close\\s+to|around)\\s+(?:her|the\\s+(?:woman|subject|model))"
      // ("A coffee table to her side", "a grey rug under the bodies", "the floor area where she is positioned": the thing, not where she is.)
      + "|(?:to|at|by)\\s+her\\s+(?:left\\s+|right\\s+)?side|(?:under|beneath|below|around|beside)\\s+(?:the\\s+bodies|their\\s+bodies|them)"
      + "|where\\s+(?:she|they)\\s+(?:is|are)\\s+(?:positioned|placed|lying|sitting|kneeling|standing))\\b");
  /** A clause about her in a sentence of the place (", which draws the viewer's eye to the woman in the foreground"). */
  static final Pattern HER_CLAUSE = RX.p("(?i)(?:,\\s*|\\s+(?=(?:that|which)\\s))(?:which|that|with|drawing|framing|highlighting|creating|making|emphasizing|focusing|casting|giving|accentuating|illuminating|lighting|falling|softening)\\b[^.;!?]*?\\b(?:her|she|woman|subject|model|viewer's\\s+eye)\\b[^.;!?]*");

  /**
   * The background text: the place only. Where things are from her kept without her ("Behind her to the right is a
   * staircase": "Behind, to the right, is a staircase"), a clause about her cut, a sentence still about someone left out.
   */
  static final Pattern HER_FIRST = RX.p("(?i)^\\W*(?:she|her|the\\s+woman|the\\s+subject)\\b");
  static final Pattern UNDER_HER_VERB = RX.p("(?i)\\s+(?:lies|lie|lying|runs|run|sits|sit|stretches|spreads|rests|is|are|extends|sprawls)\\b[^,.;]*?\\b(?:beneath|under|underneath|below)\\s+her\\b[^.!?]*");
  static final Pattern BENEATH_HER_IS = RX.p("(?i)^\\W*(?:beneath|under|underneath|below)\\s+her(?:\\s+(?:torso|body|back|knees|hips|feet|legs))?\\s*,?\\s+(?:is|are|lies|lie|there\\s+(?:is|are))\\s+");
  static final Pattern UNDER_HER_CUT = RX.p("(?i),?\\s+(?:beneath|under|underneath|below)\\s+her\\b[^.!?]*");

  static String backgroundOnly(String text) {
    StringBuilder out = new StringBuilder();
    Pattern label = RX.p("^(\\s*[*\\-+]\\s+\\*\\*[^*]+\\*\\*:?\\s*)(.*)$");
    for (String line : text.split("\n", -1)) {
      if (HEADING.matcher(line).matches() || line.trim().isEmpty()) {
        out.append(line).append('\n');
        continue;
      }
      Matcher lm = label.matcher(line);
      String head = lm.matches() ? lm.group(1) : line.substring(0, line.length() - RX.all(line, "^\\s*(?:[*\\-+]\\s+)?", "").length());
      String body = lm.matches() ? lm.group(2) : line.substring(head.length());
      StringBuilder kept = new StringBuilder();
      Matcher sm = SENTENCE.matcher(body);
      boolean first = true;
      while (sm.find()) {
        String sentence = sm.group().trim();
        if (sentence.isEmpty()) continue;
        boolean wasFirst = first;
        first = false;
        // "They are positioned on a surface that appears to be a bed...": the place only.
        String place = placedPlace(sentence);
        if (place != null) sentence = place;
        // ("Beneath her is a wooden floor": the floor.)
        Matcher bh = BENEATH_HER_IS.matcher(sentence);
        if (bh.lookingAt() && sentence.length() > bh.end() + 2) sentence = Character.toUpperCase(sentence.charAt(bh.end())) + sentence.substring(bh.end() + 1);
        sentence = HER_CLAUSE.matcher(sentence).replaceAll("");
        // ("A dark leather sofa runs horizontally under her torso": the sofa kept, the "under her" its action's.)
        if (!HER_FIRST.matcher(sentence).lookingAt()) {
          String was = sentence;
          sentence = UNDER_HER_VERB.matcher(sentence).replaceAll("");
          if (sentence.equals(was)) sentence = UNDER_HER_CUT.matcher(sentence).replaceAll("");
          if (!sentence.equals(was) && !RX.matches(sentence, ".*[.!?]$")) sentence = sentence.trim() + ".";
        }
        // (Where things are from her first: "around the woman's head" keeps "around".)
        Matcher f = FROM_HER.matcher(sentence);
        StringBuffer sb = new StringBuffer();
        while (f.find()) f.appendReplacement(sb, Matcher.quoteReplacement(f.group(1) + (f.group(2) == null ? "" : f.group(2)) + ","));
        f.appendTail(sb);
        sentence = RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(NEXT_TO_HER.matcher(sb.toString()).replaceAll(""), "\\s+and\\s*(?=[.,;!?]|$)", ""), ",(\\s+and\\b)", "$1"), ",\\s*,", ","), ",\\s*(?=\\s+(?:is|are|hangs|hang|stands|sits|lies|rises)\\b)", ""), "\\s+([.,;])", "$1"), ",+\\s*(?=[.;!?]|$)", "").trim();
        // "...soft and bright, casting minimal shadows": the shadows' clause cut, the light kept.
        sentence = RX.all(sentence, "(?i),?\\s*(?:and\\s+)?(?:casting|creating|with|leaving)\\s+(?:only\\s+)?(?:minimal|soft|few|no|little|gentle|subtle|faint)\\s+shadows\\b", "");
        // "The lighting in the image is soft": the photo cut, the light kept.
        sentence = RX.all(sentence, "(?i)\\s+(?:in|of|within|throughout)\\s+the\\s+(?:image|picture|photo(?:graph)?|shot)\\b", "");
        // "The background is completely out of focus, consisting of a park": the photo's words cut, the place kept.
        sentence = RX.all(RX.all(RX.all(RX.all(RX.all(RX.all(BLUR_WORDS.matcher(RX.all(sentence, "(?i),\\s*(?:very\\s+|slightly\\s+)?(?:out[\\s-]+of[\\s-]+focus|blurr?(?:ed|y))(?=\\s+[a-z])", "")).replaceAll(BLUR_REPLACE), "\\b(?:is|are)\\s*,\\s*consisting\\s+of\\b", "consists of")
, "\\b(?:is|are)\\s*,\\s*", ""), "\\b(?:is|are)\\s+and\\s+", ""), "\\s*\\(\\s*\\)", ""), "\\s+,", ","), " {2,}", " ").trim();
        // (Nothing left of it but "The background is.": out.)
        if (RX.matches(sentence, "(?i)^\\W*(?:the\\s+|its\\s+)?[\\w-]+(?:\\s+[\\w-]+)?\\s+(?:is|are|appears|seems)\\s*[.!?]?$")) continue;
        // ("No other objects in the immediate floor area": nothing there to render.)
        if (RX.p("(?i)^\\W*(?:there\\s+(?:is|are)\\s+)?(?:no\\s+other|nothing\\s+else|no\\s+(?:objects|items|furniture|props))\\b").matcher(sentence).find()) continue;
        if (PHOTO_ONLY.matcher(sentence).find() && !lm.matches()) continue;
        if (PHOTO_ONLY.matcher(sentence).find() && lm.matches() && !wasFirst) continue;
        if (aboutPerson(sentence) || PHOTO_ONLY.matcher(sentence).find()) {
          // A field whose first sentence is about her (her handbag): the rest of it is too ("It features a gold clasp").
          if (wasFirst && lm.matches()) {
            kept.setLength(0);
            break;
          }
          continue;
        }
        kept.append(kept.length() == 0 ? "" : " ").append(sentence);
      }
      if (kept.length() == 0) continue;
      out.append(head).append(kept).append('\n');
    }
    return TextReady.emptyHeadingsOut(out.toString());
  }

  static String avatarOnly(String text, boolean keepOthers) {
    StringBuilder out = new StringBuilder();
    boolean twoPeople = !keepOthers && HER.matcher(text).find() && RX.p("(?i)\\b(?:he|his|him)\\b").matcher(text).find();
    Pattern label = RX.p("^(\\s*[*\\-+]\\s+\\*\\*[^*]+\\*\\*:?\\s*)(.*)$");
    java.util.Set<String> headings = new java.util.HashSet<String>();
    String last = null;
    // (Someone or something else's section, kept for Create actions: its sentences are not checked as hers.)
    boolean otherHere = false;
    for (String line : text.split("\n", -1)) {
      Matcher hm = HEADING.matcher(line);
      if (hm.matches()) {
        // The same heading again right after its section (a Subject sentence sorted into Clothing, then the answer's Clothing): one.
        String name = hm.group(1).trim().toLowerCase(Locale.ROOT);
        if (name.equals(last)) {
          while (out.length() > 0 && out.charAt(out.length() - 1) == '\n' && out.length() > 1 && out.charAt(out.length() - 2) == '\n') out.setLength(out.length() - 1);
          continue;
        }
        last = name;
        otherHere = keepOthers && otherHeading(hm.group(1));
        headings.add(name);
        // (A background heading's sentence about her, "**Background** She is wearing a tan top": hers under Appearance, not Background.)
        if (kind(hm.group(1)) == 2 && !otherHere) line = "**Appearance**";
        out.append(line).append('\n');
        continue;
      }
      if (line.trim().isEmpty()) {
        out.append(line).append('\n');
        continue;
      }
      Matcher lm = label.matcher(line);
      if (twoPeople && lm.matches() && OTHER_PERSON.matcher(lm.group(1)).find() && !HER.matcher(lm.group(1)).find()) continue;
      String head = lm.matches() ? lm.group(1) : line.substring(0, line.length() - RX.all(line, "^\\s*(?:[*\\-+]\\s+)?", "").length());
      String body = lm.matches() ? lm.group(2) : line.substring(head.length());
      StringBuilder kept = new StringBuilder();
      Matcher sm = SENTENCE.matcher(body);
      while (sm.find()) {
        String sentence = sm.group().trim();
        // ("on the left side of the image" and the like cut first: the sentence about her stays.)
        sentence = RX.all(FRAME_WORDS.matcher(sentence).replaceAll(""), "\\s+([.,;])", "$1");
        // (Any blur in the avatar text: a render takes it as blur.)
        // (Another person's sentence, kept for Create actions' text, is not checked as hers: "A man stands behind her".)
        boolean others = otherHere || keepOthers && (OTHER_PERSON.matcher(sentence).find() && !HER.matcher(RX.all(sentence, "(?i)\\b(?:behind|beside|next\\s+to|with|on|around)\\s+her\\b", "")).find() || THIRD.matcher(sentence).find());
        if (sentence.isEmpty() || !others && NOT_AVATAR.matcher(sentence).find() || TextReady.BLUR.matcher(sentence).find()) continue;
        // ("Genitalia: The image is explicit.": says nothing of her.)
        if (RX.p("(?i)^\\W*(?:[A-Z][\\w /&-]{0,30}:\\s+)?the\\s+(?:image|picture|photo)\\s+is\\s+(?:sexually\\s+|very\\s+|highly\\s+)?explicit\\W*$").matcher(sentence).matches()) continue;
        // Another person in the picture (a man beside her): his sentences not hers.
        if (twoPeople && (OTHER_PERSON.matcher(sentence).find() && !HER.matcher(sentence).find() || HIS_SENTENCE.matcher(sentence).find())) continue;
        if (!keepOthers && (THIRD.matcher(sentence).find() || OBJECT_SENTENCE.matcher(sentence).find())) continue;
        if (ROOM_THING.matcher(sentence).find() && !HER.matcher(sentence).find() || besideHer(sentence)) continue;
        // (A figure's section said of "they" or "he", "**Human Figure:** They appear to be wearing dark clothing": someone else.)
        if (!keepOthers && FIGURE_HEADING.matcher(last == null ? "" : last).find() && !HER.matcher(sentence).find() && RX.p("(?i)^\\W*(?:they|he|his|the\\s+(?:figure|person|man|individual))\\b").matcher(sentence).find()) continue;
        if (!keepNudity && NUDITY.matcher(sentence).find()) continue;
        sentence = RX.all(FRAME_WORDS.matcher(sentence).replaceAll(""), "\\s+([.,;])", "$1");
        kept.append(kept.length() == 0 ? "" : " ").append(sentence);
      }
      if (kept.length() == 0) continue;
      out.append(head).append(kept).append('\n');
    }
    return mergeSame(TextReady.emptyHeadingsOut(out.toString()));
  }

  /** The same heading twice ("**Pose**" from the Subject's sentences and the answer's own Pose): one, its lines together, where it came first. */
  static String mergeSame(String text) {
    java.util.LinkedHashMap<String, StringBuilder> sections = new java.util.LinkedHashMap<String, StringBuilder>();
    java.util.Map<String, String> shown = new java.util.HashMap<String, String>();
    StringBuilder before = new StringBuilder();
    String key = null;
    for (String line : text.split("\n", -1)) {
      Matcher hm = HEADING.matcher(line);
      if (hm.matches()) {
        key = RX.all(hm.group(1), "[:\\s]+$", "").trim().toLowerCase(Locale.ROOT);
        if (!sections.containsKey(key)) {
          sections.put(key, new StringBuilder());
          shown.put(key, line);
        }
        continue;
      }
      if (line.trim().isEmpty()) continue;
      (key == null ? before : sections.get(key)).append(line).append('\n');
    }
    StringBuilder out = new StringBuilder(before);
    for (java.util.Map.Entry<String, StringBuilder> e : sections.entrySet()) {
      if (e.getValue().length() == 0) continue;
      if (out.length() > 0) out.append('\n');
      out.append(shown.get(e.getKey())).append('\n').append(e.getValue());
    }
    return out.toString().trim();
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
