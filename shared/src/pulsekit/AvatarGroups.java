package pulsekit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Avatar_Randomizer's way into Pulsekit (called by reflection, so the program needs nothing but the JDK): a
 * program's groups and their avatar texts as its source, and the avatars it makes into a program's group.
 * The app sets `vault` (how the database is opened) when it starts.
 */
public final class AvatarGroups {
  private AvatarGroups() {}

  /** Opens the app's database (set by the app; null outside Pulsekit). */
  public static volatile java.util.concurrent.Callable<PromptVault> vault;
  /** Where the avatar properties seen are kept (one a line; set by the app): Params' Config lists them. */
  public static volatile java.io.File seenFile;

  /** The groups Avatar_Randomizer leaves out unless picked: unsorted ones of every answer. */
  public static final String DEFAULT_EXCLUDED = "Chat nassut; Uudet; Random; Random avatars; Unsorted backgrounds";

  /** A ";"- or ","-separated list of names, lower case, trimmed. */
  static java.util.Set<String> names(String list) {
    java.util.Set<String> out = new java.util.HashSet<String>();
    if (list == null) return out;
    for (String n : list.split("[;,\\n]")) if (!n.trim().isEmpty()) out.add(n.trim().toLowerCase(Locale.ROOT));
    return out;
  }

  static PromptVault open() throws Exception {
    java.util.concurrent.Callable<PromptVault> v = vault;
    if (v == null) throw new IllegalStateException("Pulsekit's database is not open here");
    return v.call();
  }

  /** The Action table's texts (SogniChat's Process actions fills it): Avatar_Randomizer's Add random actions. */
  public static List<String> actions() throws Exception {
    List<String> out = new ArrayList<String>();
    for (PromptVault.PartRow r : open().parts(PromptVault.ACTION_PART)) if (r.text != null && !r.text.trim().isEmpty()) out.add(r.text.trim());
    return out;
  }

  /**
   * The Action table's texts of the groups named ("Standing; Sitting": only those; "!Oral sex": all but that one;
   * "(no group)" the ones in none): Avatar_Randomizer's Action groups.
   */
  public static List<String> actions(String groups) throws Exception {
    return tableTexts(PromptVault.ACTION_APP, groups);
  }

  /** The Background table's texts: Avatar_Randomizer's Add random backgrounds. */
  public static List<String> backgrounds() throws Exception {
    return tableTexts(PromptVault.BACKGROUND_APP, "");
  }

  /** The Background table's texts of the groups named (as actions(groups)): Avatar_Randomizer's Background groups. */
  public static List<String> backgrounds(String groups) throws Exception {
    return tableTexts(PromptVault.BACKGROUND_APP, groups);
  }

  /** The Background table's groups (and "(no group)"), A to Z: Background groups' check list. */
  public static List<String> backgroundGroups() {
    return tableGroups(PromptVault.BACKGROUND_APP);
  }

  /** A table's texts of the groups named ("A; B" only those, "!C" all but it, "(no group)" the ones in none; empty: all). */
  static List<String> tableTexts(String tableApp, String groups) throws Exception {
    java.util.Set<String> in = new java.util.HashSet<String>(), out = new java.util.HashSet<String>();
    for (String g : (groups == null ? "" : groups).split("[;,]")) {
      String t = g.trim();
      if (t.isEmpty()) continue;
      if (t.startsWith("!")) out.add(t.substring(1).trim().toLowerCase(java.util.Locale.ROOT));
      else in.add(t.toLowerCase(java.util.Locale.ROOT));
    }
    List<String> res = new ArrayList<String>();
    for (PromptVault.SogniSection s : open().sogniSections(tableApp)) {
      String g = s.group == null || s.group.trim().isEmpty() ? NO_GROUP : s.group.trim();
      // (The word lists' Check groups are texts to look over and move, not backgrounds or actions: drawn, they put her
      // face, clothing or pose and the picture's framing into the avatar, and the faces and actions were alike again.)
      if (reviewGroup(g)) continue;
      String k = g.toLowerCase(java.util.Locale.ROOT);
      if (out.contains(k) || !in.isEmpty() && !in.contains(k)) continue;
      String text = SectionCollection.formOf(s).prompt.trim();
      if (!text.isEmpty()) res.add(text);
    }
    return res;
  }

  /** A word list's review group ("Check: to Actions", "Check: picture only"): never drawn at random. */
  public static boolean reviewGroup(String g) {
    return g != null && g.trim().toLowerCase(java.util.Locale.ROOT).startsWith("check:");
  }

  /** Action groups' name for the actions in none. */
  public static final String NO_GROUP = "(no group)";

  // ---- Framings (Avatar_Randomizer's Mode) ----

  /** The Framing table's ready framings (a group each), put in once each: Mode lists them. */
  public static final String[][] FRAMING_DEFAULTS = {
      {"Full body", "Her whole body in the picture, head to feet."},
      {"Tight full body", "Tight full body: her whole body from the top of her head to her feet fills the frame, zoomed in as close as it goes "
          + "without cutting any of her off; little space around her, her face and clothing in clear detail."},
      {"Portrait", "A portrait: a close-up of her face and upper body, cropped and zoomed in; what she does shows in her expression and "
          + "emotion; the background behind her slightly out of focus."},
      {"Close-up face portrait", "A close-up portrait of her face: her face fills the frame, from the top of her head to her chin; sharp detail "
          + "in her eyes and skin; what she does shows in her expression; the background softly blurred."},
      {"Head and shoulders", "Head and shoulders: framed from the top of her head to just below her shoulders, her face the focus; the "
          + "background slightly out of focus."},
      {"Side profile", "Side profile: she is seen from the side, her face in profile, its line clear against the background."},
      {"Seated half body", "Seated, half body: she sits, framed from her head to her hips, her hands and lap in view."},
      {"Three-quarter", "Three-quarter shot: framed from her head to just above her knees."},
      {"Torso close-up", "Torso close-up: her chest and upper body fill the frame, from just below her chin to her waist, zoomed in as close as it goes; "
          + "her face out of the frame or only her chin at the top edge; her skin, clothing and what her hands do in sharp detail."}};
  /** The group the framing sentences of answers go into when none of the ready framings' words is in them. */
  public static final String FRAMING_UNSORTED = "Unsorted framings";
  /** Which ready framing an answer's framing sentences are (the first whose words they have): its group. */
  static final String[][] FRAMING_WORDS = {
      {"Torso close-up", "(?i)\\b(?:torso|midriff|chest\\s+and\\s+(?:upper\\s+body|stomach|belly)|from\\s+(?:just\\s+)?below\\s+her\\s+chin|chin\\s+to\\s+(?:her\\s+)?waist|neck\\s+(?:down\\s+)?to\\s+(?:her\\s+)?waist)\\b"},
      {"Side profile", "(?i)\\b(?:profile|side\\s+view|from\\s+the\\s+side|seen\\s+side-?on)\\b"},
      {"Close-up face portrait", "(?i)\\b(?:extreme\\s+close-?up|close-?up\\s+(?:of\\s+her\\s+face|portrait|headshot|shot\\s+of\\s+her\\s+face)|headshot|face\\s+fills|tight(?:ly)?\\s+(?:framed\\s+)?on\\s+her\\s+face)\\b"},
      {"Head and shoulders", "(?i)\\b(?:head[- ]and[- ]shoulders|shoulders\\s+up|bust\\s+shot|from\\s+the\\s+shoulders\\s+up)\\b"},
      {"Seated half body", "(?i)\\b(?:seated|sitting|sits)\\b.*\\b(?:half|waist|hips|lap|upper\\s+body)\\b|\\b(?:half|waist|upper\\s+body)\\b.*\\b(?:seated|sitting|sits)\\b"},
      {"Three-quarter", "(?i)\\b(?:three-quarter|3/4|knees\\s+up|from\\s+the\\s+knees|mid-thigh|thighs\\s+up|cowboy\\s+shot)\\b"},
      {"Portrait", "(?i)\\b(?:medium\\s+close-?up|waist[- ]up|chest[- ]up|from\\s+the\\s+(?:waist|chest)\\s+up|upper\\s+body|portrait|close-?up)\\b"},
      {"Tight full body", "(?i)\\b(?:tight(?:ly)?\\s+(?:framed\\s+)?full[- ](?:body|length)|full[- ]body\\b.*\\b(?:fills\\s+the\\s+frame|zoomed\\s+in|as\\s+close\\s+as)|(?:fills\\s+the\\s+frame|zoomed\\s+in)\\b.*\\bhead\\s+to\\s+(?:toe|feet))\\b"},
      {"Full body", "(?i)\\b(?:full[- ](?:body|length)|head\\s+to\\s+(?:toe|feet)|whole\\s+body|wide\\s+shot|long\\s+shot)\\b"}};

  /** The ready framing group an answer's framing sentences belong to, or Unsorted framings. */
  public static String framingGroupFor(String sentences) {
    for (String[] w : FRAMING_WORDS) if (java.util.regex.Pattern.compile(w[1]).matcher(sentences == null ? "" : sentences).find()) return w[0];
    return FRAMING_UNSORTED;
  }

  /** The group the camera sentences of answers go into when none of the directions' or heights' words is in them. */
  public static final String CAMERA_UNSORTED = "Unsorted cameras";
  /** Camera directions' words (the first found names it), as Avatar_Randomizer's Camera direction. */
  static final String[][] CAMERA_DIRECTION_WORDS = {
      {"POV", "(?i)\\b(?:point[- ]of[- ]view|pov|first[- ]person\\s+(?:view|perspective|shot)|through\\s+the\\s+eyes\\s+of)\\b"},
      {"Over the shoulder", "(?i)\\bover[- ](?:the|her)[- ]shoulder\\b"},
      {"Behind", "(?i)\\b(?:from\\s+behind|behind\\s+her|her\\s+back\\s+(?:is\\s+)?(?:to|toward)|from\\s+the\\s+back|rear\\s+view)\\b"},
      {"Three-quarter", "(?i)\\b(?:three-quarter\\s+(?:angle|view)|oblique\\s+angle|3/4\\s+view)\\b"},
      {"Side", "(?i)\\b(?:side\\s+(?:angle|view|profile)|from\\s+(?:the|her)\\s+(?:side|left|right)|profile\\s+view|in\\s+profile)\\b"},
      {"Front", "(?i)\\b(?:from\\s+the\\s+front|front(?:al)?\\s+view|(?:faces|facing)\\s+the\\s+camera|head-on)\\b"}};
  /** Camera heights' words. */
  static final String[][] CAMERA_HEIGHT_WORDS = {
      {"Overhead", "(?i)\\b(?:overhead|bird.?s[- ]eye|top[- ]down|directly\\s+above)\\b"},
      {"Ground level", "(?i)\\b(?:worm.?s[- ]eye|ground\\s+level|from\\s+the\\s+ground)\\b"},
      {"Low angle", "(?i)\\b(?:low[- ]angle|from\\s+(?:slightly\\s+)?below|looking\\s+up\\s+at|camera\\s+(?:is\\s+)?low)\\b"},
      {"High angle", "(?i)\\b(?:high[- ]angle|from\\s+(?:slightly\\s+)?above|looking\\s+down\\s+at|camera\\s+(?:is\\s+)?high)\\b"},
      {"Waist level", "(?i)\\b(?:waist[- ]level|hip[- ]level|waist[- ]height)\\b"},
      {"Eye level", "(?i)\\beye[- ]level\\b"}};

  /** The Camera table group of an answer's camera sentences: its direction, its height, or both ("Side, Low angle"); else Unsorted cameras. */
  public static String cameraGroupFor(String sentences) {
    String t = sentences == null ? "" : sentences, d = null, h = null;
    for (String[] w : CAMERA_DIRECTION_WORDS) if (java.util.regex.Pattern.compile(w[1]).matcher(t).find()) { d = w[0]; break; }
    for (String[] w : CAMERA_HEIGHT_WORDS) if (java.util.regex.Pattern.compile(w[1]).matcher(t).find()) { h = w[0]; break; }
    return d == null && h == null ? CAMERA_UNSORTED : d == null ? h : h == null ? d : d + ", " + h;
  }

  /** The Pose table's groups: answers' pose sentences by what she does with her body; the Posture window's own poses in Custom poses. */
  public static final String POSE_UNSORTED = "Unsorted poses", POSE_CUSTOM = "Custom poses";
  static final String[][] POSE_WORDS = {
      {"Lying", "(?i)\\b(?:lies|lying|lays|laying|reclin\\w*|sprawled|on\\s+her\\s+(?:back|stomach|side))\\b"},
      {"Kneeling", "(?i)\\bkneel\\w*|on\\s+her\\s+knees\\b"},
      {"Crouching", "(?i)\\b(?:crouch\\w*|squat\\w*|sits?\\s+on\\s+her\\s+heels)\\b"},
      {"Sitting", "(?i)\\b(?:sits?|sitting|seated|perched)\\b"},
      {"Leaning", "(?i)\\b(?:leans?|leaning|propped)\\b"},
      {"Walking", "(?i)\\b(?:walks?|walking|strid\\w*|mid-stride)\\b"},
      {"Running", "(?i)\\b(?:runs?|running|sprint\\w*)\\b"},
      {"Jumping", "(?i)\\b(?:jumps?|jumping|leaps?|leaping|mid-air)\\b"},
      {"Dancing", "(?i)\\b(?:danc\\w*|twirl\\w*|spin\\w*)\\b"},
      {"Bending", "(?i)\\b(?:bend\\w*|bent\\s+(?:over|forward)|arched?)\\b"},
      {"Stretching", "(?i)\\b(?:stretch\\w*|arms?\\s+raised|raises?\\s+her\\s+arms)\\b"},
      {"Standing", "(?i)\\b(?:stands?|standing|contrapposto|weight\\s+(?:on|shifted))\\b"}};

  /** The Pose table group of an answer's pose sentences (the first posture whose words they have), else Unsorted poses. */
  public static String poseGroupFor(String sentences) {
    for (String[] w : POSE_WORDS) if (java.util.regex.Pattern.compile(w[1]).matcher(sentences == null ? "" : sentences).find()) return w[0];
    return POSE_UNSORTED;
  }

  /** The poses written in the Posture window (the Pose table's Custom poses), newest last; none when the database is closed. */
  public static List<String> customPoses() {
    try {
      return tableTexts(PromptVault.POSE_APP, POSE_CUSTOM);
    } catch (Exception e) {
      return new ArrayList<String>();
    }
  }

  /** A saved text replaced by its changed one (Save after Load…, Replace): false when it is not there any more. */
  public static boolean replaceCustom(String tableApp, String group, String oldText, String newText) {
    String o = oldText == null ? "" : oldText.trim(), n = newText == null ? "" : newText.replace("\n", " ").trim();
    if (o.isEmpty() || n.isEmpty()) return false;
    try {
      PromptVault v = open();
      for (PromptVault.SogniSection s : v.sogniSections(tableApp)) {
        if (s.group == null || !s.group.trim().equalsIgnoreCase(group)) continue;
        // (The table keeps a text on one line: compared with its spaces as one.)
        if (SogniSections.promptOf(s.text).trim().replaceAll("\\s+", " ").equals(o.replaceAll("\\s+", " "))) return v.updatePart(s.id, n);
      }
    } catch (Exception ignored) {
      // not replaced
    }
    return false;
  }

  /** The table a Save / Load group's texts are in (Custom poses, Custom actions, Additional text's Custom); null: none known. */
  public static String tableOfCustom(String group) {
    if (POSE_CUSTOM.equals(group)) return PromptVault.POSE_APP;
    if (ACTION_CUSTOM.equals(group)) return PromptVault.ACTION_APP;
    if (ADDITIONAL_CUSTOM.equals(group)) return PromptVault.ADDITIONAL_APP;
    if (ACTION_DIALOG.equals(group) || ACTION_BASE.equals(group)) return PromptVault.ACTION_APP;
    return null;
  }

  /** A saved text changed in Load's list (its long press: Edit); false when it is not there any more. */
  public static boolean editCustom(String group, String oldText, String newText) {
    String app = tableOfCustom(group);
    return app != null && replaceCustom(app, group, oldText, newText);
  }

  /** A saved text deleted from its group (Load's list, its long press: Delete); false when it was not there. */
  public static boolean deleteCustom(String group, String text) {
    String app = tableOfCustom(group), o = text == null ? "" : text.trim().replaceAll("\\s+", " ");
    if (app == null || o.isEmpty()) return false;
    try {
      PromptVault v = open();
      List<Long> ids = new ArrayList<Long>();
      for (PromptVault.SogniSection s : v.sogniSections(app)) {
        if (s.group == null || !s.group.trim().equalsIgnoreCase(group)) continue;
        if (SogniSections.promptOf(s.text).trim().replaceAll("\\s+", " ").equals(o)) ids.add(Long.valueOf(s.id));
      }
      return !ids.isEmpty() && v.deleteSogniSections(ids) > 0;
    } catch (Exception e) {
      return false;
    }
  }

  public static boolean replaceCustomPose(String oldText, String newText) {
    return replaceCustom(PromptVault.POSE_APP, POSE_CUSTOM, oldText, newText);
  }

  public static boolean replaceCustomAction(String oldText, String newText) {
    return replaceCustom(PromptVault.ACTION_APP, ACTION_CUSTOM, oldText, newText);
  }

  /** Film script's line of dialogue: Save and Load (the Action table's Dialog group, the lines said in scripts there too). */
  public static List<String> customDialog() {
    try {
      return tableTexts(PromptVault.ACTION_APP, ACTION_DIALOG);
    } catch (Exception e) {
      return new ArrayList<String>();
    }
  }

  public static boolean addCustomDialog(String line) {
    return addDialogLines(java.util.Collections.singletonList(line)) > 0;
  }

  public static boolean replaceCustomDialog(String oldText, String newText) {
    return replaceCustom(PromptVault.ACTION_APP, ACTION_DIALOG, oldText, newText);
  }

  public static boolean replaceCustomAdditional(String oldText, String newText) {
    return replaceCustom(PromptVault.ADDITIONAL_APP, ADDITIONAL_CUSTOM, oldText, newText);
  }

  /** A film script Sogni wrote kept in the Film script table, in its role's group; false when not added (empty or there already). */
  public static boolean addFilmScript(String role, String script, String source) {
    return addFilmScript(role, script, source, false);
  }

  /** As above; `intoGroup`: kept in that group even when the same text is in another one (Save as into a group). */
  public static boolean addFilmScript(String role, String script, String source, boolean intoGroup) {
    String t = script == null ? "" : script.trim();
    if (t.isEmpty()) return false;
    try {
      PromptVault v = open();
      String g = role == null || role.trim().isEmpty() ? "Film scripts" : role.trim();
      PromptVault.PartRow r = v.addPart(PromptVault.FILM_PART, source == null ? "" : source, t, intoGroup ? g : null);
      if (r == null) return false;
      v.groupSogniSection(r.id, role == null || role.trim().isEmpty() ? "Film scripts" : role.trim());
      return true;
    } catch (Exception e) {
      return false;
    }
  }

  /** A film script's row in the Film script table noted (its description: the videos rendered from it). */
  public static void noteFilmScript(String script, String note) {
    String o = script == null ? "" : script.trim().replaceAll("\\s+", " ");
    if (o.isEmpty()) return;
    try {
      PromptVault v = open();
      for (PromptVault.SogniSection s : v.sogniSections(PromptVault.FILM_APP)) {
        if (!SogniSections.promptOf(s.text).trim().replaceAll("\\s+", " ").equals(o)) continue;
        String had = s.note == null ? "" : s.note.trim();
        v.nameSogniSection(s.id, s.name, had.isEmpty() ? note : had + "\n" + note);
      }
    } catch (Exception ignored) {
      // not noted
    }
  }

  /** The Additional text table's group Additional text 1 and 2's Save puts them in. */
  public static final String ADDITIONAL_CUSTOM = "Custom";

  /** The additional texts saved (the Additional text table's Custom group). */
  public static List<String> customAdditional() {
    try {
      return tableTexts(PromptVault.ADDITIONAL_APP, ADDITIONAL_CUSTOM);
    } catch (Exception e) {
      return new ArrayList<String>();
    }
  }

  /** An additional text kept in the Additional text table's Custom group (one already there: kept once); false when not added. */
  public static boolean addCustomAdditional(String text) {
    String t = text == null ? "" : text.replace("\n", " ").trim();
    if (t.isEmpty()) return false;
    try {
      PromptVault v = open();
      PromptVault.PartRow r = v.addPart(PromptVault.ADDITIONAL_PART, "Additional text window", t);
      if (r == null) return false;
      v.groupSogniSection(r.id, ADDITIONAL_CUSTOM);
      return true;
    } catch (Exception e) {
      return false;
    }
  }

  /** The Action table's group Custom action's texts are saved into (its Save and Load…). */
  public static final String ACTION_CUSTOM = "Custom actions";

  /** The actions saved from the Custom action window (the Action table's Custom actions). */
  public static List<String> customActions() {
    try {
      return tableTexts(PromptVault.ACTION_APP, ACTION_CUSTOM);
    } catch (Exception e) {
      return new ArrayList<String>();
    }
  }

  /** A Custom action text kept in the Action table's Custom actions (one already there: kept once); false when not added. */
  /** The Action table's group of the lines said in the film scripts (No speech unticked). */
  public static final String ACTION_DIALOG = "Dialog";

  /** The lines said in a film script into the Action table's Dialog group (each once); how many were new. */
  public static int addDialogLines(List<String> lines) {
    int n = 0;
    if (lines == null || lines.isEmpty()) return 0;
    try {
      PromptVault v = open();
      for (String l : lines) {
        String t = l == null ? "" : l.replace("\n", " ").trim();
        if (t.isEmpty()) continue;
        PromptVault.PartRow r = v.addPart(PromptVault.ACTION_PART, "Film script", t);
        if (r == null) continue;
        v.groupSogniSection(r.id, ACTION_DIALOG);
        n++;
      }
    } catch (Exception ignored) {
      // the script is kept still
    }
    return n;
  }

  /** The Action table's group the Custom action window's base texts are saved into (its Save and Load…). */
  public static final String ACTION_BASE = "Base texts";

  public static List<String> customBases() {
    try {
      return tableTexts(PromptVault.ACTION_APP, ACTION_BASE);
    } catch (Exception e) {
      return new ArrayList<String>();
    }
  }

  public static boolean addCustomBase(String text) {
    String t = text == null ? "" : text.replace("\n", " ").trim();
    if (t.isEmpty()) return false;
    try {
      PromptVault v = open();
      PromptVault.PartRow r = v.addPart(PromptVault.ACTION_PART, "Custom action window", t);
      if (r == null) return false;
      v.groupSogniSection(r.id, ACTION_BASE);
      return true;
    } catch (Exception e) {
      return false;
    }
  }

  public static boolean replaceCustomBase(String oldText, String newText) {
    return replaceCustom(PromptVault.ACTION_APP, ACTION_BASE, oldText, newText);
  }

  public static boolean addCustomAction(String action) {
    String t = action == null ? "" : action.replace("\n", " ").trim();
    if (t.isEmpty()) return false;
    try {
      PromptVault v = open();
      PromptVault.PartRow r = v.addPart(PromptVault.ACTION_PART, "Custom action window", t);
      if (r == null) return false;
      v.groupSogniSection(r.id, ACTION_CUSTOM);
      return true;
    } catch (Exception e) {
      return false;
    }
  }

  /** The last custom pose used (the Posture window's text field starts with it). */
  public static String lastCustomPose() {
    java.io.File f = ChatFolder.doneDir == null ? null : new java.io.File(ChatFolder.doneDir, "last-custom-pose.txt");
    try {
      return f != null && f.isFile() ? new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8).trim() : "";
    } catch (Exception e) {
      return "";
    }
  }

  public static void setLastCustomPose(String pose) {
    String t = pose == null ? "" : pose.replace("\n", " ").trim();
    if (t.isEmpty() || ChatFolder.doneDir == null) return;
    try {
      ChatFolder.doneDir.mkdirs();
      java.nio.file.Files.write(new java.io.File(ChatFolder.doneDir, "last-custom-pose.txt").toPath(), t.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // not kept
    }
  }

  /** A pose written in the Posture window kept in Custom poses (one already there: kept once); false when not added. */
  public static boolean addCustomPose(String pose) {
    String t = pose == null ? "" : pose.replace("\n", " ").trim();
    if (t.isEmpty()) return false;
    try {
      PromptVault v = open();
      PromptVault.PartRow r = v.addPart(PromptVault.POSE_PART, "Posture window", t);
      if (r == null) return false;
      v.groupSogniSection(r.id, POSE_CUSTOM);
      return true;
    } catch (Exception e) {
      return false;
    }
  }

  /** Where the ready framings put in are noted (a name a line): one deleted by hand is not put in again. */
  static java.io.File framingsMarker() {
    return ChatFolder.doneDir == null ? null : new java.io.File(ChatFolder.doneDir, "framing-defaults.txt");
  }

  /** The ready framings put in already (or deleted since): the marker's names. */
  static java.util.Set<String> framingsDone() {
    java.util.Set<String> done = new java.util.HashSet<String>();
    java.io.File marker = framingsMarker();
    try {
      if (marker != null && marker.isFile()) for (String l : new String(java.nio.file.Files.readAllBytes(marker.toPath()), java.nio.charset.StandardCharsets.UTF_8).split("\n")) if (!l.trim().isEmpty()) done.add(l.trim());
    } catch (Exception ignored) {
      // none read
    }
    return done;
  }

  /** ensureFramings has run (this start): Mode's list reads the table only. */
  static volatile boolean framingsEnsured;

  /** The ready framings not put in yet, put in (each its own group), with one save. */
  public static synchronized void ensureFramings() {
    // (Mode's list read again after.)
    framingCache = null;
    try {
      PromptVault v = open();
      java.io.File marker = framingsMarker();
      java.util.Set<String> done = framingsDone();
      boolean all = true;
      for (String[] d : FRAMING_DEFAULTS) all &= done.contains(d[0]);
      if (all) {
        framingsEnsured = true;
        return;
      }
      // (Before the marker: the first two were put in when the table was empty; taken as done when their groups are there.)
      java.util.Set<String> groupsHad = new java.util.HashSet<String>();
      for (PromptVault.SogniSection x : v.sogniSections(PromptVault.FRAMING_APP)) if (x.group != null) groupsHad.add(x.group.trim().toLowerCase(Locale.ROOT));
      StringBuilder add = new StringBuilder();
      // (A save each took the screen 5 s: Android closed Pulsekit as Params were read on the main thread.)
      v.holdSaves();
      try {
      for (String[] d : FRAMING_DEFAULTS) {
        if (done.contains(d[0])) continue;
        if (!groupsHad.contains(d[0].toLowerCase(Locale.ROOT))) {
          PromptVault.PartRow r = v.addPart(PromptVault.FRAMING_PART, d[0], d[1]);
          if (r != null) v.groupSogniSection(r.id, d[0]);
        }
        add.append(d[0]).append('\n');
      }
      } finally {
        v.releaseSaves();
      }
      if (add.length() > 0 && marker != null) {
        marker.getParentFile().mkdirs();
        java.nio.file.Files.write(marker.toPath(), add.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
      }
      framingsEnsured = true;
    } catch (Exception ignored) {
      // none here
    }
  }

  /** The Framing table's groups (Mode's list), its first framings put in when it has none; Unsorted framings not listed. */
  /** Mode's list as read last (Params are read on the screen's thread: read again on a thread of its own after the first time). */
  static volatile List<String> framingCache;
  static volatile Object framingVault;
  static final java.util.concurrent.atomic.AtomicBoolean framingReading = new java.util.concurrent.atomic.AtomicBoolean();

  /** Mode's list read on a thread of its own (at start), so the screen's first read is the kept one. */
  public static void warmFramings() {
    if (framingCache != null || !framingReading.compareAndSet(false, true)) return;
    Thread t = new Thread(() -> {
      try {
        List<String> now = framingGroupsNow();
        try {
          framingVault = open();
        } catch (Exception ignored) {
          // none
        }
        framingCache = now;
      } catch (Throwable ignored) {
        // read on the screen's thread then
      } finally {
        framingReading.set(false);
      }
    }, "pulsekit-framing-warm");
    t.setDaemon(true);
    t.setPriority(Thread.MIN_PRIORITY);
    t.start();
  }

  public static List<String> framingGroups() {
    // (Another database than the one read last, or its framings not all put in yet: read now.)
    Object at = null;
    try {
      at = open();
    } catch (Exception ignored) {
      // none
    }
    List<String> cached = framingCache;
    if (cached != null && (at != framingVault || !framingsEnsured)) cached = null;
    framingVault = at;
    if (cached != null) {
      if (framingReading.compareAndSet(false, true)) {
        Thread t = new Thread(() -> {
          try {
            framingCache = framingGroupsNow();
          } finally {
            framingReading.set(false);
          }
        }, "pulsekit-framing-groups");
        t.setDaemon(true);
        t.start();
      }
      return new ArrayList<String>(cached);
    }
    List<String> now = framingGroupsNow();
    framingCache = now;
    return new ArrayList<String>(now);
  }

  static List<String> framingGroupsNow() {
    // Put in on a thread of its own (Params are read on the main thread); listed meanwhile as the ones about to be there.
    java.util.Set<String> pending = new java.util.HashSet<String>();
    if (!framingsEnsured) {
      java.util.Set<String> done = framingsDone();
      for (String[] d : FRAMING_DEFAULTS) if (!done.contains(d[0])) pending.add(d[0]);
      if (!pending.isEmpty()) {
        Thread t = new Thread(AvatarGroups::ensureFramings, "pulsekit-framings");
        t.setDaemon(true);
        t.start();
      } else framingsEnsured = true;
    }
    java.util.TreeSet<String> all = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
    all.addAll(pending);
    for (String g : tableGroups(PromptVault.FRAMING_APP)) if (!g.equalsIgnoreCase(FRAMING_UNSORTED) && !g.equals(NO_GROUP)) all.add(g);
    return new ArrayList<String>(all);
  }

  /** The framings of a group ("random": of every group but Unsorted framings). */
  public static List<String> framings(String group) throws Exception {
    ensureFramings();
    String g = group == null ? "" : group.trim();
    return tableTexts(PromptVault.FRAMING_APP, g.equalsIgnoreCase("random") ? "!" + FRAMING_UNSORTED + "; !" + NO_GROUP : g);
  }

  /** The Action table's groups (and "(no group)" when some are in none), A to Z: Action groups' check list. */
  public static List<String> actionGroups() {
    return tableGroups(PromptVault.ACTION_APP);
  }

  static List<String> tableGroups(String tableApp) {
    java.util.TreeMap<String, String> by = new java.util.TreeMap<String, String>();
    boolean loose = false;
    try {
      for (PromptVault.SogniSection s : open().sogniSections(tableApp)) {
        String g = s.group == null ? "" : s.group.trim();
        if (g.isEmpty()) loose = true;
        else if (!reviewGroup(g)) by.put(g.toLowerCase(java.util.Locale.ROOT), g);
      }
    } catch (Exception ignored) {
      // none
    }
    List<String> out = new ArrayList<String>(by.values());
    if (loose) out.add(NO_GROUP);
    return out;
  }

  /** Avatar_Randomizer's random action of each avatar it made (its file's name -> the action), for the Avatar db's link. */
  public static final Map<String, String> ACTION_OF = new java.util.concurrent.ConcurrentHashMap<String, String>();

  /** The avatar `name` got the random action `action` (Avatar_Randomizer, Add random actions). */
  public static void actionOf(String name, String action) {
    if (name != null && action != null) ACTION_OF.put(name, action);
  }

  /** The program's groups ("name\tsections"), A to Z, any case of a name one group. */
  public static List<String> groups(String program) throws Exception {
    Map<String, int[]> count = new java.util.TreeMap<String, int[]>(String.CASE_INSENSITIVE_ORDER);
    for (PromptVault.SogniSection s : open().sogniSections(SogniSections.app(program))) {
      String g = s.group == null ? "" : s.group.trim();
      if (g.isEmpty()) continue;
      int[] c = count.get(g);
      if (c == null) count.put(g, c = new int[1]);
      c[0]++;
    }
    List<String> out = new ArrayList<String>();
    for (Map.Entry<String, int[]> e : count.entrySet()) out.add(e.getKey() + "\t" + e.getValue()[0]);
    return out;
  }

  /**
   * The avatar texts of the program's groups: those of `include` (empty: every group) but not of `exclude`, each
   * answer once (it is in many groups), its avatar part when it is a whole answer, its lines put back.
   */
  public static List<String> texts(String program, String include, String exclude) throws Exception {
    return texts(program, include, exclude, "0");
  }

  /**
   * As above, at most `max` texts (a number; 0: all), drawn at random from the groups' answers: each answer's avatar part takes
   * a few milliseconds, and tens of thousands of them took minutes before the first avatar (a few thousand are plenty to mix).
   * What it does is said as it goes (the run's output).
   */
  public static List<String> texts(String program, String include, String exclude, String max) throws Exception {
    int limit = 0;
    try {
      limit = Integer.parseInt(max.trim());
    } catch (Exception ignored) {
      // all
    }
    java.util.Set<String> in = names(include), out = names(exclude);
    Map<String, int[]> seen = new LinkedHashMap<String, int[]>();
    List<String> texts = new ArrayList<String>();
    java.util.Set<String> answers = new java.util.HashSet<String>();
    // The groups' answers, each once (one answer is in many groups: by its name, else by its text).
    List<PromptVault.SogniSection> pool = new ArrayList<PromptVault.SogniSection>();
    for (PromptVault.SogniSection s : open().sogniSections(SogniSections.app(program))) {
      String g = s.group == null ? "" : s.group.trim().toLowerCase(Locale.ROOT);
      if (g.isEmpty() || out.contains(g) || !in.isEmpty() && !in.contains(g)) continue;
      String key = s.name != null && !s.name.trim().isEmpty() ? "n:" + s.name.trim().toLowerCase(Locale.ROOT) : "t:" + TextReady.plainOf(s);
      if (answers.add(key)) pool.add(s);
    }
    System.out.println("Groups read: " + pool.size() + " different answers");
    // At most `limit` of them, at random (the order shuffled: avatars mix answers from the whole pool).
    java.util.Collections.shuffle(pool);
    if (limit > 0 && pool.size() > limit) {
      System.out.println("Taking " + limit + " of them at random (Answers drawn from); making their avatar texts\u2026");
      pool = new ArrayList<PromptVault.SogniSection>(pool.subList(0, limit));
    } else System.out.println("Making their avatar texts\u2026");
    int done = 0;
    long said = System.currentTimeMillis();
    for (PromptVault.SogniSection s : pool) {
      if (Thread.currentThread().isInterrupted()) break;
      if (++done % 200 == 0 && System.currentTimeMillis() - said > 3000) {
        said = System.currentTimeMillis();
        System.out.println("Avatar texts: " + done + " of " + pool.size());
      }
      String t = avatarOf(SectionCollection.formOf(s).prompt);
      if (t.trim().isEmpty()) continue;
      texts.add(t);
      for (String k : RandomTraits.properties(t).keySet()) {
        int[] c = seen.get(k);
        if (c == null) seen.put(k, c = new int[1]);
        c[0]++;
      }
    }
    // (Those many texts have: Config's list stays short.)
    List<String> common = new ArrayList<String>();
    for (Map.Entry<String, int[]> e : seen.entrySet()) if (e.getValue()[0] >= KEEP_MIN) common.add(e.getKey());
    keepSeen(common);
    return texts;
  }

  /** A text read from a groups zip (Avatar_Randomizer's Groups zip, by reflection): its avatar part, Auto-exclude's sentences out. */
  public static String avatarText(String text) {
    return avatarOf(text);
  }

  /** A section's avatar text with its lines (a whole answer's avatar part; a one-line text split at its headings). */
  static String avatarOf(String text) {
    if (text == null) return "";
    // (An avatar made by Avatar_Randomizer, in a word list's group too: not a source again, or its own texts come back ever more.)
    if (randomized(text)) return "";
    String av = AnswerParts.partWith(text, true, false);
    if (av == null || av.trim().isEmpty() || RandomTraits.properties(av).isEmpty()) {
      // A place's text (a room, a street: its background part, or no one in it): no avatar. Else a text the parts do not
      // sort (its own headings): as it is.
      if (AnswerParts.scenery(text) || !AnswerParts.part(text, false).trim().isEmpty()) return "";
      av = AnswerParts.lines(text);
    }
    return clean(av);
  }

  /** Whether a text is an avatar Avatar_Randomizer made ("**Randomized character**" first). */
  static boolean randomized(String text) {
    return text.replaceFirst("^\\s+", "").regionMatches(true, 0, "**" + RandomTraits.TITLE + "**", 0, RandomTraits.TITLE.length() + 4);
  }

  /** The Auto-exclude words' sentences (SogniChat's Word list, as edited) out of an avatar text, its conversions made. */
  public static String clean(String text) {
    return text == null ? "" : TextReady.autoExclude(text);
  }

  /** The properties seen (Params' Config: the checkbox list), common ones first. */
  public static List<String> seen() {
    LinkedHashSet<String> out = new LinkedHashSet<String>(java.util.Arrays.asList(RandomTraits.COMMON));
    java.io.File f = seenFile;
    try {
      if (f != null && f.isFile()) for (String n : new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8).split("\n")) if (!n.trim().isEmpty()) out.add(n.trim());
    } catch (Exception ignored) {
      // the common ones
    }
    return new ArrayList<String>(out);
  }

  /** A property common() names: at least this many texts have it. */
  static final int SEEN_MIN = 5;
  /** A property Config lists after a run: at least this many of the run's texts had it. */
  static final int KEEP_MIN = 20;

  static synchronized void keepSeen(java.util.Collection<String> found) {
    java.io.File f = seenFile;
    if (f == null) return;
    try {
      LinkedHashSet<String> all = new LinkedHashSet<String>(seen());
      int before = all.size();
      all.addAll(found);
      if (all.size() == before) return;
      StringBuilder sb = new StringBuilder();
      for (String n : all) sb.append(n).append('\n');
      if (f.getParentFile() != null) f.getParentFile().mkdirs();
      java.nio.file.Files.write(f.toPath(), sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // not kept
    }
  }

  /** The properties in `texts` that at least SEEN_MIN have, most common first. */
  public static List<String> common(List<String> texts) {
    List<Map<String, String>> ps = new ArrayList<Map<String, String>>();
    for (String t : texts) ps.add(RandomTraits.properties(t));
    List<String> out = new ArrayList<String>();
    for (Object[] c : RandomTraits.choices(ps)) if ((Integer) c[1] >= SEEN_MIN) out.add((String) c[0]);
    return out;
  }

  // The run's group writes: the database held between saves (one encrypted write per FLUSH avatars, not each).
  static PromptVault writing;
  static TextReady.GroupIndex index;
  static int unsaved;
  static final int FLUSH = 20;
  /** What this run put in groups ({name, text}), for Auto render (taken by the app when the run is over). */
  static final List<String[]> MADE = new ArrayList<String[]>();

  /** The avatar as a section of `program`'s group (made when missing); what was done. */
  public static synchronized String add(String program, String group, String name, String text) throws Exception {
    return add(program, group, name, text, true);
  }

  /**
   * As above; `made`: the avatar counted as one this run made (for its Auto render). Into groups by trait puts one avatar into
   * many groups and counts none (each put it on the list again: one avatar rendered dozens of times, the list growing run after run).
   */
  public static synchronized String add(String program, String group, String name, String text, boolean made) throws Exception {
    if (writing == null) {
      writing = open();
      writing.holdSaves();
      index = TextReady.GroupIndex.of(new java.util.HashMap<String, TextReady.GroupIndex>(), writing, SogniSections.app(program));
    } else if (!index.app.equals(SogniSections.app(program))) {
      index = TextReady.GroupIndex.of(new java.util.HashMap<String, TextReady.GroupIndex>(), writing, SogniSections.app(program));
    }
    String said = index.send(writing, name, text, group);
    boolean there = false;
    for (String[] m : MADE) if (m[0].equals(name)) there = true;
    if (made && !there) MADE.add(new String[] {name, text});
    if (++unsaved >= FLUSH) {
      unsaved = 0;
      writing.releaseSaves();
      writing.holdSaves();
    }
    return said;
  }

  /** The run's writes saved (the program calls it when it is over, stopped or not). */
  public static synchronized void finish() throws Exception {
    PromptVault v = writing;
    TextReady.GroupIndex i = index;
    writing = null;
    index = null;
    unsaved = 0;
    if (v != null) v.releaseSaves();
    if (v != null && i != null) i.keepNow();
  }

  /** The avatars the last run made ({name, text}), taken (none left). */
  public static synchronized List<String[]> takeMade() {
    List<String[]> out = new ArrayList<String[]>(MADE);
    MADE.clear();
    return out;
  }

  /** A run starts: nothing made yet. */
  public static synchronized void start() {
    MADE.clear();
  }

  /** The group texts' properties and how many have each (the run's log). */
  public static Map<String, Integer> counts(List<String> texts) {
    Map<String, Integer> out = new LinkedHashMap<String, Integer>();
    List<Map<String, String>> ps = new ArrayList<Map<String, String>>();
    for (String t : texts) ps.add(RandomTraits.properties(t));
    for (Object[] c : RandomTraits.choices(ps)) out.put((String) c[0], (Integer) c[1]);
    return out;
  }
}
