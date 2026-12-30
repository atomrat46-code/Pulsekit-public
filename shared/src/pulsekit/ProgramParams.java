package pulsekit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * PyJav's Params screen (Android and desktop): the parameters a loaded program takes, read from
 * its "Usage:" line (Java strings split over lines are joined) or its argparse add_argument calls.
 * A parameter named like a .wav, .mp3, .mid or .txt file gets a file picker; anything else a text field.
 * Output files are left to PyJav, which names them.
 */
public final class ProgramParams {
  private ProgramParams() {}

  /** Posture's list (Avatar_Randomizer's --posture): Not said, Random, the postures and poses, Custom. */
  public static final String[] POSTURES = {"standing straight", "standing with her weight on one leg", "standing with her hands on her hips", "standing with her arms crossed",
      "leaning against a wall", "walking towards the camera", "walking away, looking back", "running", "jumping", "dancing", "sitting on a chair", "sitting on the edge of a bed",
      "sitting cross-legged on the floor", "sitting with her knees pulled up, hugging them", "sitting on her heels", "kneeling", "squatting", "crouching", "lying on her back",
      "lying on her side, head propped on one hand", "lying on her stomach, feet up", "reclining on one elbow", "stretching her arms above her head", "hands behind her head",
      "bending forward", "twisting at the waist, looking over her shoulder", "one knee raised, foot on a step", "arms raised"};
  public static final String POSTURE_NOT_SAID = "Not said", POSTURE_RANDOM = "Random", POSTURE_CUSTOM = "Custom", POSTURE_BUTTON = "Posture\u2026",
      POSTURE_NEW = "New pose (write it below)", POSE_SAVE = "Save", POSE_LOAD = "Load\u2026", POSE_SAVED = "Saved in Custom poses",
      POSE_THERE = "In Custom poses already", POSE_NONE = "No custom poses saved yet",
      BASE_SAVED = "Saved in the Action table's Base texts", BASE_THERE = "In Base texts already", BASE_NONE = "No base texts saved yet",
      ACTION_SAVED = "Saved in Custom actions", ACTION_THERE = "In Custom actions already", ACTION_NONE = "No custom actions saved yet",
      SAVE_CHANGED = "This text was loaded from %s and changed. Replace the saved one with it, or add it as a new one?",
      SAVE_REPLACE = "Replace", SAVE_AS_NEW = "Add as new", SAVE_REPLACED = "Replaced in %s", SAVE_GONE = "The loaded one is gone: added as new",
      DIALOG_SAVED = "Saved in the Action table's Dialog group", DIALOG_THERE = "In the Dialog group already", DIALOG_NONE = "No lines of dialogue saved yet",
      ADDITIONAL_SAVED = "Saved in Additional texts' Custom", ADDITIONAL_THERE = "In Additional texts' Custom already", ADDITIONAL_NONE = "No additional texts saved yet";

  /** The Posture window's Custom list: New pose, then the poses kept in the Pose table's Custom poses. */
  public static String[] customPoseChoices(java.util.List<String> saved) {
    java.util.List<String> out = new java.util.ArrayList<String>();
    out.add(POSTURE_NEW);
    if (saved != null) for (String s : saved) if (s != null && !s.trim().isEmpty() && !out.contains(s.trim())) out.add(s.trim());
    return out.toArray(new String[0]);
  }

  /** The Posture window's list: Not said, Random, each posture, Custom. */
  public static String[] postureChoices() {
    String[] out = new String[POSTURES.length + 3];
    out[0] = POSTURE_NOT_SAID;
    out[1] = POSTURE_RANDOM;
    for (int i = 0; i < POSTURES.length; i++) out[i + 2] = Character.toUpperCase(POSTURES[i].charAt(0)) + POSTURES[i].substring(1);
    out[out.length - 1] = POSTURE_CUSTOM;
    return out;
  }

  /** Posture's Random custom: a saved custom pose at random for each avatar (--posture's value). */
  public static final String POSTURE_RANDOM_CUSTOM = "custom-random", RANDOM_CUSTOM = "Random custom (a different saved custom pose for each picture)";

  /** The list's place of a --posture value (custom: Custom). */
  public static int postureIndex(String value) {
    String v = value == null ? "" : value.trim();
    if (v.isEmpty()) return 0;
    if (v.equalsIgnoreCase(POSTURE_RANDOM_CUSTOM)) return POSTURES.length + 2;
    if (v.equalsIgnoreCase("random")) return 1;
    for (int i = 0; i < POSTURES.length; i++) if (POSTURES[i].equalsIgnoreCase(v)) return i + 2;
    return POSTURES.length + 2;
  }

  /** A custom posture's text (its value without "custom:"). */
  public static String postureCustom(String value) {
    String v = value == null ? "" : value.trim();
    return postureIndex(v) == POSTURES.length + 2 && !v.equalsIgnoreCase(POSTURE_RANDOM_CUSTOM) ? v.replaceFirst("(?i)^custom:\\s*", "") : "";
  }

  /** The --posture value of the list's pick (Custom: "custom:" and its text; empty text: not said). */
  public static String postureValue(int index, String custom) {
    if (index <= 0) return "";
    if (index == 1) return "random";
    if (index - 2 < POSTURES.length) return POSTURES[index - 2];
    String c = custom == null ? "" : custom.replace("\n", " ").trim();
    return c.isEmpty() ? "" : "custom:" + c;
  }

  /** As postureValue; Random custom ticked (Custom picked): "custom-random". */
  public static String postureValue(int index, String custom, boolean randomCustom) {
    return randomCustom && index == POSTURES.length + 2 ? POSTURE_RANDOM_CUSTOM : postureValue(index, custom);
  }

  /** The line under Posture…: what is set. */
  public static String postureSummary(String value) {
    if (value != null && value.trim().equalsIgnoreCase(POSTURE_RANDOM_CUSTOM)) return "Random custom: a saved custom pose for each picture";
    int i = postureIndex(value);
    return i == POSTURES.length + 2 ? "Custom: " + postureCustom(value) : postureChoices()[i];
  }

  /** Activities' ready list (as Avatar_Randomizer's SOGNI_ACTIVITIES). */
  public static final String[] ACTIVITIES_READY = {"eating", "drinking coffee", "reading a book", "singing", "playing cards", "playing chess", "playing a ball game",
      "enjoying the sun", "watching TV", "cooking", "dancing", "working on a laptop", "painting", "playing a musical instrument", "talking on the phone", "taking a selfie",
      "shopping", "gardening", "doing yoga", "swimming", "walking", "resting", "writing", "listening to music"};
  public static final String ACTIVITIES_TITLE = "Activities";

  /** The activities of a value ("eating; !cooking": "!" unticked; empty or "random": the ready ones, all ticked; one alone: only it ticked). */
  public static java.util.List<Role> activities(String value) {
    String v = value == null ? "" : value.trim();
    java.util.List<Role> out = new java.util.ArrayList<Role>();
    if (v.isEmpty() || v.equalsIgnoreCase("random") || !v.contains(";") && !v.startsWith("!")) {
      boolean one = !v.isEmpty() && !v.equalsIgnoreCase("random"), found = false;
      for (String a : ACTIVITIES_READY) {
        boolean on = !one || a.equalsIgnoreCase(v);
        found |= one && on;
        out.add(new Role("", a, on));
      }
      if (one && !found) out.add(new Role("", v, true));
      return out;
    }
    for (String t : v.split(";")) {
      String x = t.trim();
      boolean on = !x.startsWith("!");
      if (!on) x = x.substring(1).trim();
      if (!x.isEmpty()) out.add(new Role("", x, on));
    }
    return out;
  }

  public static String activitiesValue(java.util.List<Role> list) {
    StringBuilder sb = new StringBuilder();
    for (Role r : list) {
      String n = r.name == null ? "" : r.name.replace(";", ",").trim();
      if (n.isEmpty()) continue;
      sb.append(sb.length() == 0 ? "" : "; ").append(r.on ? "" : "!").append(n);
    }
    // (One ticked and no others: still a list, so the others are kept.)
    return sb.toString().contains(";") ? sb.toString() : sb + ";";
  }

  public static String activitiesSummary(String value) {
    java.util.List<Role> rs = activities(value);
    java.util.List<String> on = new java.util.ArrayList<String>();
    for (Role r : rs) if (r.on) on.add(r.name);
    String s = String.join(", ", on);
    return rs.size() + " activities, " + on.size() + " ticked" + (on.isEmpty() ? " (none: any of the ready ones)" : ": " + (s.length() > 110 ? s.substring(0, 110) + "\u2026" : s));
  }

  /** Woman role's ready roles: {kind, name}; the kinds Profession and Fantasy role. */
  public static final String ROLE_PROFESSION = "Profession", ROLE_FANTASY = "Fantasy role";
  public static final String[] ROLE_PROFESSIONS = {"Photo model", "Actress", "Doctor", "Nurse", "Singer", "Musician", "Dancer", "Athlete", "Rock band member",
      "Businesswoman", "Receptionist", "Lawyer", "Store seller", "Scientist", "University teacher", "Anthropologist", "Gym instructor"};
  public static final String[] ROLE_FANTASIES = {"Cowgirl", "Maid", "Princess", "Elf", "Fairy", "Warrior", "Knight", "Sorceress", "Adventurer",
      "Private detective", "Agent", "Superhero"};
  public static final String ROLES_TITLE = "Woman role";

  /** A role of the list: its kind, name and whether it is ticked. */
  public static final class Role {
    public String kind, name;
    public boolean on;

    public Role(String kind, String name, boolean on) {
      this.kind = kind;
      this.name = name;
      this.on = on;
    }

    public String label() {
      return this.kind == null || this.kind.isEmpty() ? this.name : this.name + " (" + this.kind.toLowerCase(java.util.Locale.ROOT) + ")";
    }
  }

  /** The roles of a value ("Profession=Nurse; !Fantasy role=Elf": "!" unticked; empty: the ready ones, all ticked). */
  public static java.util.List<Role> roles(String value) {
    java.util.List<Role> out = new java.util.ArrayList<Role>();
    if (value == null || value.trim().isEmpty()) {
      for (String n : ROLE_PROFESSIONS) out.add(new Role(ROLE_PROFESSION, n, true));
      for (String n : ROLE_FANTASIES) out.add(new Role(ROLE_FANTASY, n, true));
      return out;
    }
    for (String r : value.split(";")) {
      String t = r.trim();
      if (t.isEmpty()) continue;
      boolean on = !t.startsWith("!");
      if (!on) t = t.substring(1).trim();
      int eq = t.indexOf('=');
      String kind = eq > 0 ? t.substring(0, eq).trim() : ROLE_PROFESSION, name = eq > 0 ? t.substring(eq + 1).trim() : t;
      if (!name.isEmpty()) out.add(new Role(kind.equalsIgnoreCase(ROLE_FANTASY) ? ROLE_FANTASY : ROLE_PROFESSION, name, on));
    }
    return out;
  }

  public static String rolesValue(java.util.List<Role> roles) {
    StringBuilder sb = new StringBuilder();
    for (Role r : roles) {
      String n = r.name == null ? "" : r.name.replace(";", ",").replace("=", "-").trim();
      if (n.isEmpty()) continue;
      sb.append(sb.length() == 0 ? "" : "; ").append(r.on ? "" : "!").append(r.kind).append('=').append(n);
    }
    return sb.toString();
  }

  /** Under Config: "29 roles, 29 ticked: Photo model, Actress, ...". */
  public static String rolesSummary(String value) {
    java.util.List<Role> rs = roles(value);
    java.util.List<String> on = new java.util.ArrayList<String>();
    for (Role r : rs) if (r.on) on.add(r.name);
    String s = String.join(", ", on);
    return rs.size() + " roles, " + on.size() + " ticked" + (on.isEmpty() ? "" : ": " + (s.length() > 110 ? s.substring(0, 110) + "\u2026" : s));
  }

  /** Avoid list's ready definitions (a definition on each row; stored as one value, ";" between them). */
  public static final String[] AVOID_PREMADE = {"Missing limbs", "Extra limbs", "Body parts without a body", "Unnatural and impossible postures",
      "Lower and upper body pointing in opposite directions", "Unnatural and impossible body angles", "Unnatural and impossible neck and head angles",
      "Deformation", "Objects in a male mouth", "Opposite sex genitalia"};
  public static final String AVOID_TITLE = "Avoid list", AVOID_RESET = "Ready list";

  /** The Avoid list's rows of a value (empty: the ready ones). */
  public static java.util.List<String> avoidRows(String value) {
    java.util.List<String> out = new java.util.ArrayList<String>();
    if (value == null || value.trim().isEmpty()) {
      out.addAll(java.util.Arrays.asList(AVOID_PREMADE));
      return out;
    }
    for (String r : value.split(";")) if (!r.trim().isEmpty()) out.add(r.trim());
    return out;
  }

  /** The value of the rows of the window's text (a definition on each row). */
  public static String avoidValue(String text) {
    StringBuilder sb = new StringBuilder();
    for (String r : (text == null ? "" : text).split("\n")) {
      String t = r.replace(";", ",").trim();
      if (!t.isEmpty()) sb.append(sb.length() == 0 ? "" : "; ").append(t);
    }
    return sb.toString();
  }

  /** Under Config: "10 definitions: Missing limbs, Extra limbs, ...". */
  public static String avoidSummary(String value) {
    java.util.List<String> r = avoidRows(value);
    String s = String.join(", ", r);
    return r.size() + (r.size() == 1 ? " definition: " : " definitions: ") + (s.length() > 120 ? s.substring(0, 120) + "\u2026" : s);
  }

  /** Film script's Config: its roles (who writes the script) and lengths; the value "role|length|extra". */
  public static final String[] FILM_ROLES = {"Random", "Professional video director", "Semi-professional", "Amateur", "POV home video"};
  public static final String[] FILM_ROLE_VALUES = {"random", "professional", "semiprofessional", "amateur", "pov"};
  public static final String[] FILM_LENGTHS = {"About 10 seconds", "About 30 seconds", "About 1 minute"};
  public static final String[] FILM_LENGTH_VALUES = {"10s", "30s", "1min"};
  public static final String FILM_TITLE = "Film script";

  /** {role, length, extra, "on" with her appearance} of a --film_config value (empty parts: random, about 10 seconds, none, off). */
  public static String[] filmParts(String value) {
    String[] p = (value == null ? "" : value).split("\\|", 36);
    String role = p.length > 0 && java.util.Arrays.asList(FILM_ROLE_VALUES).contains(p[0].trim()) ? p[0].trim() : "random";
    String len = p.length > 1 && java.util.Arrays.asList(FILM_LENGTH_VALUES).contains(p[1].trim()) ? p[1].trim() : "10s";
    return new String[] {role, len, p.length > 2 ? p[2].trim() : "", p.length > 3 && p[3].trim().equals("on") ? "on" : "", p.length > 4 && p[4].trim().equals("on") ? "on" : "",
        p.length > 5 && filmFramings().contains(p[5].trim()) ? p[5].trim() : "", p.length > 6 && p[6].trim().equals("on") ? "on" : "",
        p.length > 7 && p[7].trim().equals("on") ? "on" : "", filmChoice(CAMERA_DIRECTION_VALUES, p, 8), filmChoice(CAMERA_HEIGHT_VALUES, p, 9),
        p.length > 10 ? p[10].trim() : "", filmChoice(FILM_LIGHT_VALUES, p, 11),
        p.length > 12 && p[12].trim().equals("on") ? "on" : "", p.length > 13 && p[13].trim().matches("[2-6]") ? p[13].trim() : "",
        p.length > 14 && p[14].trim().equals("on") ? "on" : "", p.length > 15 ? p[15].trim() : "", filmChoice(FILM_MOVES_VALUES, p, 16),
        p.length > 17 && p[17].trim().equals("on") ? "on" : "", p.length > 18 && java.util.Arrays.asList(FILM_VIDEO_PROGRAMS).contains(p[18].trim()) ? p[18].trim() : "",
        p.length > 19 && p[19].trim().equals("on") ? "on" : "", p.length > 20 ? p[20].trim() : "", p.length > 21 && p[21].trim().equals("on") ? "on" : "", p.length > 22 ? p[22].trim() : "",
        filmChoice(CAMERA_DIRECTION_VALUES, p, 23), filmChoice(FILM_MOVES_VALUES, p, 24), p.length > 25 && p[25].trim().equals("on") ? "on" : "",
        filmMoodValue(FILM_MOOD_VALUES, p, 26), filmMoodValue(FILM_INTENSITY_VALUES, p, 27), filmChoice(FILM_HEIGHTS2_VALUES, p, 28),
        filmChoice(CAMERA_ZOOM_VALUES, p, 29), filmChoice(FILM_ZOOMS2_VALUES, p, 30),
        p.length > 31 && p[31].trim().equals("on") ? "on" : "", p.length > 32 ? p[32].trim() : "",
        p.length > 33 && p[33].trim().equals("on") ? "on" : "", p.length > 34 ? p[34].trim() : "", p.length > 35 && p[35].trim().equals("on") ? "on" : ""};
  }

  /** Film script's Extract last frame: each video's last frame saved as a picture once the video is made. */
  public static final String FILM_LAST_FRAME = "Extract last frame: each video's last frame saved as a picture";

  public static boolean filmLastFrame(String value) {
    return "on".equals(filmParts(value)[35]);
  }

  /** Film script's line of dialogue: hers, said word for word in the scene (ignored unticked). */
  public static final String FILM_DIALOG = "Her line of dialogue (said word for word in the scene; ignored unticked)";
  /** Film script's co-actor's line: the other person's, said word for word (ignored unticked). */
  public static final String FILM_DIALOG2 = "Co-actor's line of dialogue (the other person says it word for word; ignored unticked)";

  /** Film script's Scene mood and Scene intensity: Not said, Random, the list, Custom (its own text: "custom:..."). */
  public static final String[] FILM_MOODS = {"Not said", "Random", "Romantic", "Tender", "Playful", "Passionate", "Sensual", "Seductive", "Mysterious", "Dreamy",
      "Melancholic", "Joyful", "Tense", "Dark", "Dramatic", "Custom"};
  public static final String[] FILM_MOOD_VALUES = {"", "random", "romantic", "tender", "playful", "passionate", "sensual", "seductive", "mysterious", "dreamy",
      "melancholic", "joyful", "tense", "dark", "dramatic", "custom"};
  public static final String[] FILM_INTENSITIES = {"Not said", "Random", "Romantic (gentle)", "Sensual", "Steamy", "Explicit", "Intense", "Very intense hardcore", "Custom"};
  public static final String[] FILM_INTENSITY_VALUES = {"", "random", "romantic", "sensual", "steamy", "explicit", "intense", "hardcore", "custom"};

  static String filmMoodValue(String[] values, String[] p, int i) {
    String v = p.length > i ? p[i].trim() : "";
    if (v.toLowerCase(java.util.Locale.ROOT).startsWith("custom:")) return v.substring(7).trim().isEmpty() ? "" : "custom:" + v.substring(7).trim();
    return java.util.Arrays.asList(values).contains(v) && !v.equals("custom") ? v : "";
  }

  /** The list's place of a mood or intensity value (Custom: the last), and the value of a place (Custom: "custom:" and its text). */
  public static int filmMoodIndex(String[] values, String value) {
    if (value == null || value.isEmpty()) return 0;
    if (value.startsWith("custom:")) return values.length - 1;
    return Math.max(0, java.util.Arrays.asList(values).indexOf(value));
  }

  public static String filmMoodPick(String[] values, int index, String custom) {
    if (index <= 0 || index >= values.length) return "";
    if (index == values.length - 1) {
      String c = custom == null ? "" : custom.replace("|", "/").replace("\n", " ").trim();
      return c.isEmpty() ? "" : "custom:" + c;
    }
    return values[index];
  }

  static String filmMoodSaid(String[] names, String[] values, String v) {
    if (v.startsWith("custom:")) return v.substring(7);
    return names[Math.max(0, java.util.Arrays.asList(values).indexOf(v))].toLowerCase(java.util.Locale.ROOT);
  }

  /** Film script's No speech: nobody speaks, only other sounds; unticked, the lines said are kept in the Action table's Dialog group. */
  public static final String FILM_NO_SPEECH = "No speech: only other sounds, nothing said aloud (unticked: the lines said in the scripts are kept in the Action table's Dialog group)";

  public static boolean filmNoSpeech(String value) {
    return "on".equals(filmParts(value)[25]);
  }

  /** Film script's Custom additional text 1 and 2: added after the script when Custom action text 1 (or 2) was used in its avatar. */
  public static final String FILM_ADD1 = "Custom additional text 1: added when Custom action text 1 is used";
  public static final String FILM_ADD2 = "Custom additional text 2: added when Custom action text 2 is used";

  /** Custom additional text 1 or 2 (`n`) to put after the script when that Custom action text was used ("" when off). */
  public static String filmAddFor(String value, int n) {
    String[] p = filmParts(value);
    return n == 1 ? ("on".equals(p[19]) ? p[20] : "") : n == 2 ? ("on".equals(p[21]) ? p[22] : "") : "";
  }

  /** Film script's Auto render: each script and its avatar's picture (rendered by Auto render) sent to a program that makes a video of the picture. */
  public static final String FILM_AUTO_VIDEO = "Auto render the video: the picture and the script (the script only) to the program below, once the picture is rendered (with Auto render)";
  public static final String[] FILM_VIDEO_PROGRAMS = {"SogniVideo.java", "Sogni_RTV.java"};

  /** The program Auto render sends the picture and the script to ("" when off). */
  public static String filmVideoProgram(String value) {
    String[] p = filmParts(value);
    return "on".equals(p[17]) ? (p[18].isEmpty() ? FILM_VIDEO_PROGRAMS[0] : p[18]) : "";
  }

  /** Film script's Camera movement choices (Avatar_Randomizer says each in the request). */
  public static final String[] FILM_MOVES = {"Not said", "Random", "Static (locked off)", "Slow push in", "Slow pull out", "Pan left", "Pan right", "Tilt up",
      "Tilt down", "Tracking (following her)", "Orbit around her", "Handheld", "Crane up", "Crane down"};
  public static final String[] FILM_MOVES_VALUES = {"", "random", "static", "push in", "pull out", "pan left", "pan right", "tilt up", "tilt down", "tracking",
      "orbit", "handheld", "crane up", "crane down"};

  /** Film script's shot count (1 the default). */
  public static final String[] FILM_SHOTS = {"1", "2", "3", "4", "5", "6"};
  /** Film script's Custom additional text: put after the script's shots by Pulsekit (the one kept and rendered). */
  public static final String FILM_ADD = "Custom additional text: added after the shot description";

  /** The shot count of a --film_config value. */
  public static int filmShots(String value) {
    String s = filmParts(value)[13];
    return s.isEmpty() ? 1 : Integer.parseInt(s);
  }

  /** The Custom additional text to put after the script ("" when off). */
  public static String filmAdd(String value) {
    String[] p = filmParts(value);
    return "on".equals(p[14]) ? p[15] : "";
  }

  /** Film script's Lighting choices (Avatar_Randomizer says each in the request). */
  public static final String[] FILM_LIGHTS = {"Not said", "Random", "Natural daylight", "Golden hour", "Soft studio light", "Low-key, moody", "High-key, bright",
      "Candlelight", "Neon", "Night, street lights", "Backlit, silhouette", "Overcast, soft"};
  public static final String[] FILM_LIGHT_VALUES = {"", "random", "daylight", "golden hour", "studio", "low-key", "high-key", "candlelight", "neon", "night", "backlit", "overcast"};

  /** Camera direction and height: Avatar_Randomizer's choices (Params and the film script's Config). */
  public static final String[] CAMERA_DIRECTIONS = {"Not said", "Random", "Front", "Three-quarter left", "Three-quarter right", "Left side", "Right side", "Behind", "Over the shoulder", "POV (the viewer's own eyes)", "POV front (face to face with her)", "POV front below (face to face, looking up at her)"};
  public static final String[] CAMERA_DIRECTION_VALUES = {"", "random", "front", "three-quarter left", "three-quarter right", "left side", "right side", "behind", "over the shoulder", "pov", "pov front", "pov front below"};
  public static final String[] CAMERA_HEIGHTS = {"Not said", "Random", "Eye level", "Waist level", "From above (high angle)", "From below (low angle)", "Overhead (bird's-eye)", "Ground level (worm's-eye)"};
  public static final String[] CAMERA_HEIGHT_VALUES = {"", "random", "eye level", "waist level", "above", "below", "overhead", "ground level"};
  /** Camera zoom's choices (the picture's, and the film script's Zoom); Zoom 2's with Same as camera 1 after Random. */
  public static final String[] CAMERA_ZOOMS = {"Not said", "Random", "Wide (zoomed out)", "Normal", "Close (zoomed in)", "Very close (extreme close-up)", "Very close face portrait", "Tight (face and shoulders)", "Telephoto (from far away)"};
  public static final String[] CAMERA_ZOOM_VALUES = {"", "random", "wide", "normal", "close", "very close", "face portrait", "tight", "telephoto"};
  public static final String[] FILM_ZOOMS2 = {"Not said", "Random", "Same as camera 1", "Wide (zoomed out)", "Normal", "Close (zoomed in)", "Very close (extreme close-up)", "Very close face portrait", "Tight (face and shoulders)", "Telephoto (from far away)"};
  public static final String[] FILM_ZOOMS2_VALUES = {"", "random", "same", "wide", "normal", "close", "very close", "face portrait", "tight", "telephoto"};

  /** Camera height 2's list: Camera height's, with Same as camera 1 after Random (its value "same"). */
  public static final String[] FILM_HEIGHTS2, FILM_HEIGHTS2_VALUES;
  static {
    java.util.List<String> n = new java.util.ArrayList<String>(java.util.Arrays.asList(CAMERA_HEIGHTS)), v = new java.util.ArrayList<String>(java.util.Arrays.asList(CAMERA_HEIGHT_VALUES));
    n.add(2, "Same as camera 1");
    v.add(2, "same");
    FILM_HEIGHTS2 = n.toArray(new String[0]);
    FILM_HEIGHTS2_VALUES = v.toArray(new String[0]);
  }

  static String filmChoice(String[] values, String[] p, int i) {
    return p.length > i && java.util.Arrays.asList(values).contains(p[i].trim()) ? p[i].trim() : "";
  }

  /** Film script's default framings: the Framing table's ready framings. */
  public static java.util.List<String> filmFramings() {
    java.util.List<String> l = new java.util.ArrayList<String>();
    for (String[] f : AvatarGroups.FRAMING_DEFAULTS) l.add(f[0]);
    return l;
  }

  public static final String FILM_FRAME = "Default framing: the video's framing, restored after any zoom in";
  public static final String FILM_NSFW = "NSFW project: the script is for an adult (NSFW) video";
  public static final String FILM_NO_ZOOM = "No zooming outside its boundaries: zooming that breaks the default framing avoided";

  public static String filmValue(int role, int length, String extra) {
    return filmValue(role, length, extra, false);
  }

  public static String filmValue(int role, int length, String extra, boolean look) {
    return filmValue(role, length, extra, look, false);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background) {
    return filmValue(role, length, extra, look, background, null, false);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom) {
    return filmValue(role, length, extra, look, background, frame, noZoom, false);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, 0, 0);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, "");
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, 0);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, false);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, 1, false, "");
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, shots, addOn, add, 0);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add, int move) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, shots, addOn, add, move, false, "");
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add, int move, boolean autoVideo, String videoProgram) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, shots, addOn, add, move, autoVideo, videoProgram, false, "", false, "");
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add, int move, boolean autoVideo, String videoProgram, boolean add1On, String add1, boolean add2On, String add2) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, shots, addOn, add, move, autoVideo, videoProgram, add1On, add1, add2On, add2, 0, 0);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add, int move, boolean autoVideo, String videoProgram, boolean add1On, String add1, boolean add2On, String add2, int camDir2, int move2) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, shots, addOn, add, move, autoVideo, videoProgram, add1On, add1, add2On, add2, camDir2, move2, false);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add, int move, boolean autoVideo, String videoProgram, boolean add1On, String add1, boolean add2On, String add2, int camDir2, int move2, boolean noSpeech) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, shots, addOn, add, move, autoVideo, videoProgram, add1On, add1, add2On, add2, camDir2, move2, noSpeech, "", "");
  }

  /** Film script's Posture list: Posture's, with Random custom after Random. */
  public static String[] filmPostures() {
    String[] c = postureChoices();
    String[] out = new String[c.length + 2];
    out[0] = c[0];
    out[1] = c[1];
    out[2] = "Random custom (a saved custom pose)";
    out[3] = FILM_SAME_POSE;
    System.arraycopy(c, 2, out, 4, c.length - 2);
    return out;
  }

  /** Film script's Posture: the picture's own (Avatar_Randomizer's Posture, as the avatar's Action has her); its value "same". */
  public static final String FILM_SAME_POSE = "Same as image", FILM_SAME_VALUE = "same";
  /** Film script's checkbox: the video's action the picture's (its Action section). */
  public static final String FILM_SAME_ACTION = "Use same Action as image: she does in the video what she does in the picture";

  /** Its list's place of a posture value, and the value of a place (Custom: its text). */
  public static int filmPostureIndex(String value) {
    if (value != null && value.trim().equalsIgnoreCase(POSTURE_RANDOM_CUSTOM)) return 2;
    if (value != null && value.trim().equalsIgnoreCase(FILM_SAME_VALUE)) return 3;
    int i = postureIndex(value);
    return i <= 1 ? i : i + 2;
  }

  public static String filmPostureValue(int index, String custom) {
    if (index == 2) return POSTURE_RANDOM_CUSTOM;
    if (index == 3) return FILM_SAME_VALUE;
    return postureValue(index <= 1 ? index : index - 2, custom);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add, int move, boolean autoVideo, String videoProgram, boolean add1On, String add1, boolean add2On, String add2, int camDir2, int move2, boolean noSpeech, String mood, String intensity) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, shots, addOn, add, move, autoVideo, videoProgram, add1On, add1, add2On, add2, camDir2, move2, noSpeech, mood, intensity, 0);
  }

  /** frame: a default framing (null or empty: none); noZoom: zooming past it avoided (only with a framing). */
  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add, int move, boolean autoVideo, String videoProgram, boolean add1On, String add1, boolean add2On, String add2, int camDir2, int move2, boolean noSpeech, String mood, String intensity, int camHeight2) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, shots, addOn, add, move, autoVideo, videoProgram, add1On, add1, add2On, add2, camDir2, move2, noSpeech, mood, intensity, camHeight2, 0, 0);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add, int move, boolean autoVideo, String videoProgram, boolean add1On, String add1, boolean add2On, String add2, int camDir2, int move2, boolean noSpeech, String mood, String intensity, int camHeight2, int zoom, int zoom2) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, shots, addOn, add, move, autoVideo, videoProgram, add1On, add1, add2On, add2, camDir2, move2, noSpeech, mood, intensity, camHeight2, zoom, zoom2, false, "");
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add, int move, boolean autoVideo, String videoProgram, boolean add1On, String add1, boolean add2On, String add2, int camDir2, int move2, boolean noSpeech, String mood, String intensity, int camHeight2, int zoom, int zoom2, boolean dialogOn, String dialog) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, shots, addOn, add, move, autoVideo, videoProgram, add1On, add1, add2On, add2, camDir2, move2, noSpeech, mood, intensity, camHeight2, zoom, zoom2, dialogOn, dialog, false, "");
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add, int move, boolean autoVideo, String videoProgram, boolean add1On, String add1, boolean add2On, String add2, int camDir2, int move2, boolean noSpeech, String mood, String intensity, int camHeight2, int zoom, int zoom2, boolean dialogOn, String dialog, boolean dialog2On, String dialog2) {
    return filmValue(role, length, extra, look, background, frame, noZoom, nsfw, camDir, camHeight, posture, light, sameAction, shots, addOn, add, move, autoVideo, videoProgram, add1On, add1, add2On, add2, camDir2, move2, noSpeech, mood, intensity, camHeight2, zoom, zoom2, dialogOn, dialog, dialog2On, dialog2, false);
  }

  public static String filmValue(int role, int length, String extra, boolean look, boolean background, String frame, boolean noZoom, boolean nsfw, int camDir, int camHeight, String posture, int light, boolean sameAction, int shots, boolean addOn, String add, int move, boolean autoVideo, String videoProgram, boolean add1On, String add1, boolean add2On, String add2, int camDir2, int move2, boolean noSpeech, String mood, String intensity, int camHeight2, int zoom, int zoom2, boolean dialogOn, String dialog, boolean dialog2On, String dialog2, boolean lastFrame) {
    String f = frame == null || !filmFramings().contains(frame) ? "" : frame;
    String[] p = {FILM_ROLE_VALUES[Math.max(0, role)], FILM_LENGTH_VALUES[Math.max(0, length)], extra == null ? "" : extra.replace("|", "/").replace("\n", " ").trim(),
        look ? "on" : "", background ? "on" : "", f, noZoom && !f.isEmpty() ? "on" : "", nsfw ? "on" : "",
        CAMERA_DIRECTION_VALUES[Math.max(0, camDir)], CAMERA_HEIGHT_VALUES[Math.max(0, camHeight)],
        posture == null ? "" : posture.replace("|", "/").replace("\n", " ").trim(), FILM_LIGHT_VALUES[Math.max(0, Math.min(light, FILM_LIGHT_VALUES.length - 1))], sameAction ? "on" : "",
        shots > 1 && shots <= 6 ? String.valueOf(shots) : "", addOn ? "on" : "", add == null ? "" : add.replace("|", "/").replace("\n", " ").trim(),
        FILM_MOVES_VALUES[Math.max(0, Math.min(move, FILM_MOVES_VALUES.length - 1))], autoVideo ? "on" : "",
        autoVideo && videoProgram != null && java.util.Arrays.asList(FILM_VIDEO_PROGRAMS).contains(videoProgram) ? videoProgram : "",
        add1On ? "on" : "", add1 == null ? "" : add1.replace("|", "/").replace("\n", " ").trim(), add2On ? "on" : "", add2 == null ? "" : add2.replace("|", "/").replace("\n", " ").trim(),
        CAMERA_DIRECTION_VALUES[Math.max(0, Math.min(camDir2, CAMERA_DIRECTION_VALUES.length - 1))], FILM_MOVES_VALUES[Math.max(0, Math.min(move2, FILM_MOVES_VALUES.length - 1))], noSpeech ? "on" : "",
        mood == null ? "" : mood.replace("|", "/").replace("\n", " ").trim(), intensity == null ? "" : intensity.replace("|", "/").replace("\n", " ").trim(),
        FILM_HEIGHTS2_VALUES[Math.max(0, Math.min(camHeight2, FILM_HEIGHTS2_VALUES.length - 1))],
        CAMERA_ZOOM_VALUES[Math.max(0, Math.min(zoom, CAMERA_ZOOM_VALUES.length - 1))], FILM_ZOOMS2_VALUES[Math.max(0, Math.min(zoom2, FILM_ZOOMS2_VALUES.length - 1))],
        dialogOn ? "on" : "", dialog == null ? "" : dialog.replace("|", "/").replace("\n", " ").trim(),
        dialog2On ? "on" : "", dialog2 == null ? "" : dialog2.replace("|", "/").replace("\n", " ").trim(), lastFrame ? "on" : ""};
    int n = p.length;
    while (n > 3 && p[n - 1].isEmpty()) n--;
    StringBuilder sb = new StringBuilder(p[0]);
    for (int i = 1; i < n; i++) sb.append('|').append(p[i]);
    return sb.toString();
  }

  /** Film script's option: the background picked (Background type) named in the script's note too. */
  public static final String FILM_BG = "The background picked (Background type) as a note too, when something specific is picked";

  /** Film script's version with her appearance kept too (the script alone always). */
  public static final String FILM_LOOK = "Also a version with her appearance (her Character description before the script)";
  /** Render's choices: the video's length (SogniTextVideo: 5 to 15 s) and the version. */
  public static final String[] FILM_RENDER_SECONDS = {"5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15"};
  public static final String[] FILM_VERSIONS = {"The script only", "With her appearance", "With her appearance + custom prompt"};

  /** The line under Config…: "Professional video director, about 30 seconds". */
  public static String filmSummary(String value) {
    String[] p = filmParts(value);
    String s = FILM_ROLES[java.util.Arrays.asList(FILM_ROLE_VALUES).indexOf(p[0])] + ", " + FILM_LENGTHS[java.util.Arrays.asList(FILM_LENGTH_VALUES).indexOf(p[1])].toLowerCase(java.util.Locale.ROOT);
    if (!p[3].isEmpty()) s += ", also with her appearance";
    if (!p[4].isEmpty()) s += ", its background noted";
    if (!p[5].isEmpty()) s += ", default framing " + p[5] + (p[6].isEmpty() ? "" : " (no zooming outside it)");
    if (!p[7].isEmpty()) s += ", NSFW project";
    boolean herSays = !p[31].isEmpty() && !p[32].isEmpty(), otherSays = !p[33].isEmpty() && !p[34].isEmpty(), says = herSays || otherSays;
    if (herSays) s += ", she says: \u201c" + p[32] + "\u201d";
    if (otherSays) s += ", co-actor says: \u201c" + p[34] + "\u201d";
    if (!p[25].isEmpty()) s += says ? ", no other speech" : ", no speech";
    if (!p[26].isEmpty()) s += ", mood: " + filmMoodSaid(FILM_MOODS, FILM_MOOD_VALUES, p[26]);
    if (!p[27].isEmpty()) s += ", intensity: " + filmMoodSaid(FILM_INTENSITIES, FILM_INTENSITY_VALUES, p[27]);
    if (!p[8].isEmpty() || !p[9].isEmpty()) s += ", camera " + (p[8].isEmpty() ? "" : CAMERA_DIRECTIONS[java.util.Arrays.asList(CAMERA_DIRECTION_VALUES).indexOf(p[8])].toLowerCase(java.util.Locale.ROOT))
        + (p[8].isEmpty() || p[9].isEmpty() ? "" : ", ") + (p[9].isEmpty() ? "" : CAMERA_HEIGHTS[java.util.Arrays.asList(CAMERA_HEIGHT_VALUES).indexOf(p[9])].toLowerCase(java.util.Locale.ROOT));
    if (!p[10].isEmpty()) s += ", posture: " + (p[10].equalsIgnoreCase(FILM_SAME_VALUE) ? FILM_SAME_POSE : postureSummary(p[10])).toLowerCase(java.util.Locale.ROOT);
    if (!p[11].isEmpty()) s += ", lighting: " + FILM_LIGHTS[java.util.Arrays.asList(FILM_LIGHT_VALUES).indexOf(p[11])].toLowerCase(java.util.Locale.ROOT);
    if (!p[12].isEmpty()) s += ", same action as the image";
    if (!p[13].isEmpty()) s += ", " + p[13] + " shots";
    if (!p[29].isEmpty()) s += ", zoom: " + CAMERA_ZOOMS[java.util.Arrays.asList(CAMERA_ZOOM_VALUES).indexOf(p[29])].toLowerCase(java.util.Locale.ROOT);
    if (!p[16].isEmpty()) s += ", camera movement: " + FILM_MOVES[java.util.Arrays.asList(FILM_MOVES_VALUES).indexOf(p[16])].toLowerCase(java.util.Locale.ROOT);
    if (!p[23].isEmpty() || !p[24].isEmpty() || !p[28].isEmpty() || !p[30].isEmpty()) {
      java.util.List<String> half = new java.util.ArrayList<String>();
      if (!p[23].isEmpty()) half.add(CAMERA_DIRECTIONS[java.util.Arrays.asList(CAMERA_DIRECTION_VALUES).indexOf(p[23])].toLowerCase(java.util.Locale.ROOT));
      if (!p[28].isEmpty()) half.add(FILM_HEIGHTS2[java.util.Arrays.asList(FILM_HEIGHTS2_VALUES).indexOf(p[28])].toLowerCase(java.util.Locale.ROOT));
      if (!p[30].isEmpty()) half.add("zoom " + FILM_ZOOMS2[java.util.Arrays.asList(FILM_ZOOMS2_VALUES).indexOf(p[30])].toLowerCase(java.util.Locale.ROOT));
      if (!p[24].isEmpty()) half.add(FILM_MOVES[java.util.Arrays.asList(FILM_MOVES_VALUES).indexOf(p[24])].toLowerCase(java.util.Locale.ROOT));
      s += ", from halfway: " + String.join(", ", half);
    }
    if (!p[14].isEmpty() && !p[15].isEmpty()) s += ", additional text after it";
    if (!p[19].isEmpty() && !p[20].isEmpty() || !p[21].isEmpty() && !p[22].isEmpty()) s += ", additional texts with the custom actions";
    if (!p[35].isEmpty()) s += ", last frame saved";
    if (!p[17].isEmpty()) s += ", auto render with " + SogniSections.app(p[18].isEmpty() ? FILM_VIDEO_PROGRAMS[0] : p[18]);
    return p[2].isEmpty() ? s : s + "; " + p[2];
  }

  public static final class Param {
    /** "--sens" for a switch, or the name of a file or value given in order, such as "drums.mid". */
    public String token = "";
    public String label = "";
    /** The program's own value, shown in an empty field. */
    public String hint = "";
    public String suggested = "";
    /** A switch starting with "-". Otherwise a value given in order. */
    public boolean flag;
    /** A popup's title and text for a button after the row (Auto-exclude's Word list), or null. */
    public String moreTitle, more;
    /** A drop-out dropdown (SogniPadd's --lora_off): its choices made from the --loras row's text each time it opens. */
    public boolean loraOff;
    /** The switch is followed by a value. False for on/off switches such as --no-hpss. */
    public boolean takesValue = true;
    public boolean optional;
    /** "wav", "mp3", "mid" or "txt" when the value is a file of that kind, else null. */
    public String ext;
    /** Values to pick from (SogniMusic's --genre: Pulsekit's style database), or null. */
    public String[] choices;
    /** What each choice puts in the field, when it differs from its label (--workflow: the id); else null. */
    public String[] choiceValues;

    /** The value a picked choice puts in the field. */
    public String choiceValue(int i) {
      return this.choiceValues != null && i < this.choiceValues.length ? this.choiceValues[i] : this.choices[i];
    }
    /** A file that can also come from the prompt library's reference files (Browse DB, on the phone). */
    public boolean refs;
    /** A video input row (SogniJoin's, SogniVideoUpscale's): a video tapped in Choose file is picked (not played), Recent lists videos. */
    public boolean video;
    /**
     * An audio input that a MIDI file can stand in for (DrumMidi's): a MIDI picked with Browse DB is
     * rendered with the kit's sounds to a WAV, which the program gets.
     */
    public boolean midiAsAudio;
    /** An output file: PyJav names it, so the screen leaves it alone. */
    public boolean output;
    /** SogniChat's saved chat to continue: the row has New chat, which clears it (the next run starts a new chat). */
    public boolean newChat;
    /** SogniChat's Chat model: a note under it says image analyze mode or tools mode (chatModelNote). */
    public boolean modelNote;
    /** An on/off switch that starts ticked in Params until the program's Params are saved (SogniVideo's --saveprompt and --no_filter). */
    public boolean defaultOn;
    /**
     * Switches this one unticks when it is ticked (SogniMusic's instrument sessions: one at a time),
     * unless `clearsUnless` is ticked (--multi_session: several at once).
     */
    public String[] clears;
    public String clearsUnless;
    /**
     * SogniVideo's --join: a file row behind a "Join with this video" checkbox (its buttons work
     * only when it is ticked); PyJav unticks it after every run (drop).
     */
    public boolean join;
    /**
     * A folder (MediaBrowser's &lt;directory&gt;): the row has Browse, which picks a folder and opens
     * the Media browser on it. On the phone the value is the folder's content:// address.
     */
    public boolean dir;
    /**
     * A folder whose full path is shown in a text field (vst_render's --zip_outdir): Browse puts the
     * picked folder in it, and the path can then be written on, % codes and all.
     */
    public boolean typed;
    /** Several folders, separated by ";": Browse adds the folder picked to them (the benches' input folders). */
    public boolean several;
    /**
     * A VST2 or VST3 plugin (vst_render.py's --plugin and --effect): on the desktop the row's chooser
     * starts in the computer's VST folders and also takes a .vst3 bundle folder.
     */
    public boolean plugin;
    /** A folder or list row (--dir, --list) that also takes a playlist (.pls): the row has Playlist, which picks one of Pulsekit's. */
    public boolean pls;
    /** The Params page's tab the row is on (vst_render's Input, Output, Plugins, Settings); null: no tabs. */
    public String tab;
    /**
     * Its choices as a drop-down list (the field is not typed in): the first choice is the default (its
     * value ""). vst_render's bench rows (Model A, Model B...).
     */
    public boolean dropdown;
    /**
     * Shown only when other rows are so (else null: always): "--model_compare" (that switch ticked, or
     * that row filled in), "--model_a=kits" (that row's value; "a|b" one of them); several joined by "&".
     */
    public String showWhen;
    /** A list row with Import: a text file's lines (or comma-separated names; # comments left out) put into it (vst_render's Kits left out). */
    public boolean importList;
    /**
     * A check list (Avatar_Randomizer's Config: the avatar properties): a checkbox for each of these, the row's value the
     * ticked ones ("Hair; Eyes"); none ticked: the program's own choice.
     */
    public String[] checkList;
    /** A list of the program's groups (Avatar_Randomizer's): Pick groups ticks them from --from_program's groups. */
    public boolean pickGroups;
    /** A long text written in its own window (Avatar_Randomizer's Additional text): the row a button and the text's start. */
    public boolean textWindow;
    /** Its check list on a page of its own (a Config button and what is picked under it): Avatar_Randomizer's Action groups. */
    public boolean checkListWindow;
    /** Avatar_Randomizer's Custom actions: "end|random|text 1|text 2", set in a window of its own (two texts, where, random). */
    public boolean customActionWindow;
    /** Posture (Avatar_Randomizer): a button opens its window, a list of postures and poses, or Custom with a text of one's own. */
    public boolean postureWindow;
    /** Film script's Config (Avatar_Randomizer): its window, the role, the length and a note of one's own. */
    public boolean filmWindow;
    /** Avoid list (Avatar_Randomizer): its Config window, an editable list, a definition on each row. */
    public boolean avoidWindow;
    /** Woman role (Avatar_Randomizer): its Config window, a list of roles (on or off) with Add, Edit and Delete. */
    public boolean rolesWindow;
    /** Activities (Avatar_Randomizer): its Config window, a list of activities (on or off) with Add, Edit and Delete. */
    public boolean activityWindow;
    /** A button, not a value (SogniChat's Document ready settings): its text; the app does what it says. */
    public String action;

    public boolean isFile() {
      return ext != null && !output;
    }
  }

  /** The input rows moved together, in their order, after the first picture row (--image), else the prompt. */
  static void moveInputRows(List<Param> out) {
    String[] order = {"--input_dir", BatchInput.TOKEN, InputGroup.TOKEN, "--subfolders", "--max_files", "--skip_done", ChatFolder.STRICT, "--input_as", "--section"};
    List<Param> moved = new ArrayList<Param>();
    for (String t : order) {
      for (java.util.Iterator<Param> it = out.iterator(); it.hasNext();) {
        Param p = it.next();
        if (p.flag && p.token.equals(t)) {
          moved.add(p);
          it.remove();
          break;
        }
      }
    }
    int at = -1;
    for (int i = 0; i < out.size(); i++) if (out.get(i).flag && out.get(i).token.equals("--image")) {
      at = i;
      break;
    }
    if (at < 0) for (int i = 0; i < out.size(); i++) if (out.get(i).flag && out.get(i).token.equals("--prompt")) {
      at = i;
      break;
    }
    out.addAll(at < 0 ? out.size() : at + 1, moved);
  }

  /** vst_render's --plugin2 to --plugin4 (and their --map, --kit_name): "Second", "Third", "Fourth". */
  static String ordinal(String token) {
    char n = token.charAt(token.length() - 1);
    return n == '2' ? "Second" : n == '3' ? "Third" : "Fourth";
  }

  private static final Pattern FILE_EXT = Pattern.compile("(?i)\\.(wav|wave|mp3|midi?|txt|mp4|sf2)\\b");

  /** The parameters in `text` (a program's source or readable strings), in the order the program lists them. */
  public static List<Param> parse(String text) {
    List<Param> out = fromUsage(text);
    if (out.isEmpty()) out = fromArgparse(text);
    // SogniChat_Chain (a chain step): Exclude words ticked to begin with, the word list picked from Utils > Word lists.
    if (has(out, "--exclude_words") && has(out, "--to_groups")) {
      for (Param p : out) {
        if (p.token.equals("--exclude_words")) {
          p.defaultOn = true;
          p.label = "Use Exclude word list: each answer cleaned with the Auto-exclude list (Utils > Auto-exclude list) before it goes on";
        } else if (p.token.equals("--to_groups")) p.label = "Write to the program's groups: each answer also into the groups (of Write to program) named after the word list's words it has";
        else if (p.token.equals("--word_list")) {
          List<String> names = WordLists.names();
          p.dropdown = true;
          p.choices = new String[names.size() + 2];
          p.choiceValues = new String[names.size() + 2];
          p.choices[0] = "(none)";
          p.choiceValues[0] = "";
          p.choices[1] = WordLists.ALL_LABEL;
          p.choiceValues[1] = WordLists.ALL;
          for (int k = 0; k < names.size(); k++) {
            p.choices[k + 2] = names.get(k);
            p.choiceValues[k + 2] = names.get(k);
          }
          p.label = "Word list (Utils > Word lists) for Write to the program's groups";
        } else if (p.token.equals("--to_program")) {
          p.label = "Write to program: the program whose groups get the answers";
          p.hint = "empty: SogniPadd";
        } else if (p.token.equals("--prompt")) {
          p.label = "Prompt: the question asked about each picture";
          p.hint = "empty: the step's Configure prompt, else SogniChat's";
        } else if (p.token.equals("--model")) {
          p.label = "Model: the chat model";
          p.hint = "empty: SogniChat's";
        }
      }
    }
    // SogniPedit_Random_Chain (a chain step): the outfit's settings.
    if (has(out, "--outfit_groups") && has(out, "--no_colors")) {
      for (Param p : out) {
        if (p.token.equals("--prompt")) {
          p.label = "Prompt: what each prompt starts with, before the random outfit";
          p.hint = "empty: the step's Configure prompt, else: keep her face, hair, body and pose; change only her outfit";
        } else if (p.token.equals("--outfit_groups")) {
          p.label = RandomOutfit.GROUPS_LABEL;
          p.hint = RandomOutfit.GROUPS_HINT;
        } else if (p.token.equals("--no_colors")) p.label = "No random colours: the outfit's pieces as the groups name them";
      }
    }
    boolean drumMidi = has(out, "--sens") && has(out, "--no-hpss");
    // SogniChat: --prompt is a question and --system the role and way to answer, not a music description.
    boolean chat = has(out, "--prompt") && has(out, "--system");
    // MidiDrumGen: --style takes Pulsekit's style names.
    boolean drumGen = has(out, "--style") && has(out, "--intensity");
    // DrumAlong: a drum beat played along with an instrument track (--busy, --half-time).
    boolean drumAlong = has(out, "--busy") && has(out, "--half-time");
    // SplitWav: one WAV split in two (--output_file1, --output_file2).
    boolean splitWav = has(out, "--output_file1") && has(out, "--output_file2");
    // CutWav: one WAV cut at a time or size (--split_time).
    boolean cutWav = has(out, "--split_time");
    // Wav2Mp3: a WAV (or a folder of them) as MP3, at a bitrate and stereo mode, with tags.
    boolean wav2mp3 = has(out, "--bitrate") && has(out, "--mode") && has(out, "--album");
    // CompareHits: a WAV and two MIDI files (the source and the song).
    boolean compareHits = has(out, "input.wav") && has(out, "drums.mid") && has(out, "song.mid");
    // SogniVideo: pictures to animate, and MiniMax H3's sizes.
    boolean video = has(out, "--image") && has(out, "--end_image");
    // Sogni_RTV: MiniMax H3 reference-to-video, from up to 12 reference files (pictures, videos, sounds).
    boolean rtv = has(out, "--ref1") && has(out, "--ref12");
    // SogniVideoUpscale: a video made larger on Sogni (RelayVSR or FlashVSR).
    boolean videoUp = has(out, "--upscaler") && has(out, "--detail");
    // SogniJoin: a video carried on (MiniMax H3 Extend Video).
    boolean join = has(out, "--extend_output");
    // Avatar_Randomizer: avatars made of other avatar texts' properties (a program's groups as the source).
    boolean randomizer = has(out, "--from_program") && has(out, "--to_group");
    // LoRA_Trainer: an SDXL LoRA from the rendered avatars (a computer's NVIDIA GPU, kohya-ss sd-scripts).
    boolean loraTrainer = has(out, "--sd_scripts") && has(out, "--trigger");
    // SogniPedit: Krea 2 Identity Edit of a picture, with Skin Detail and other Krea 2 LoRAs.
    boolean pic = has(out, "--image2") && has(out, "--skin_detail");
    // SogniPadd: a picture from a prompt alone, with Krea 2 LoRAs.
    boolean padd = has(out, "--loras") && has(out, "--seed") && !has(out, "--image2");
    // SogniTextVideo: a clip from a prompt alone, with H3 LoRAs.
    boolean textVideo = has(out, "--loras") && has(out, "--duration") && !has(out, "--image") && !has(out, "--ref1");
    // ImageUpscaler: a picture made larger (bicubic, or Real-ESRGAN on the desktop), in a size and shape.
    boolean upscaler = has(out, "--aspect") && has(out, "--fit");
    // JoinVideo: two MP4s as one.
    boolean joinVideo = has(out, "--b_first") && has(out, "--addtodb");
    // BatchRun: a batch of another program's runs (one a picture, or a prompt sheet).
    boolean batchRun = has(out, "--prompt_file") && has(out, "--slot") && has(out, "--plan");
    // Midi2Wav: a drum MIDI played with a SoundFont, as a WAV.
    boolean midi2wav = has(out, "--sf2") && has(out, "--addtodb");
    // Midi2HydroPattern: MIDI patterns as Hydrogen patterns, one file or a folder of them.
    // (DrumMidi_CRT takes --kit and --recursive too: not this one.)
    boolean midi2hydro = has(out, "--kit") && has(out, "--recursive") && !drumMidi;
    // vst_render.py: a MIDI (or WAV) played through a VST instrument (and an effect), as a WAV.
    boolean vstRender = has(out, "--plugin") && has(out, "--effect_state");
    // VideoFrames: pictures from a video (first, last, at times, every N seconds).
    boolean videoFrames = has(out, "--first") && has(out, "--last") && has(out, "--every");
    // MidiBatch: MIDI files from a folder or a list into a batch folder, copied or joined at random.
    boolean midiBatch = has(out, "--combine") && has(out, "--cut") && has(out, "--list");
    // SogniMusic: music on Sogni, compared between models or made in random styles.
    boolean sogniMusic = has(out, "--compare_models") && has(out, "--random");
    // DK_Tool: drum kits from a folder of songs (--songs, --several).
    boolean dkTool = has(out, "--songs") && has(out, "--several");
    // setup_demucs.py: Demucs and Beat This! in a Python of their own (--gpu, --dir).
    boolean setupDemucs = has(out, "--gpu") && has(out, "--dir") && out.size() == 2;
    // vst_render's --scan (list the installed plugins): the Plugins tab's Plugins list and Scan do it.
    if (vstRender) for (java.util.Iterator<Param> it = out.iterator(); it.hasNext();) {
      Param p = it.next();
      if (p.flag && p.token.equals("--scan")) it.remove();
    }
    // SogniChat's --batch_prompt: Pulsekit's Batch prompt row (and its text) gives it, so it has no row of its own.
    if (chat) for (java.util.Iterator<Param> it = out.iterator(); it.hasNext();) {
      Param p = it.next();
      if (p.flag && p.token.equals("--batch_prompt")) it.remove();
    }
    for (Param p : out) {
      known(p, drumMidi, chat);
      if (dkTool) knownDk(p);
      // SogniPedit's and SogniPadd's Input folder (FolderRuns): the program run once for each file.
      // (SogniVideo's folder: pictures too; SogniTextVideo's: text files, as SogniPadd's.)
      boolean pics = pic || video, texts = padd || textVideo;
      if (p.flag && p.takesValue && p.token.equals("--input_dir") && !chat && (pics || texts)) {
        p.dir = true;
        p.label = pics ? "Input folder: each picture (PNG, JPEG, WebP) " + (video ? "made a video" : "edited") + " in turn, one run a picture"
            : "Input folder: each .txt or .prompt file's prompt rendered in turn, one run a file";
        p.hint = "the Params are each run's; %f in the output name: the file's name";
      }
      if (p.flag && p.takesValue && p.token.equals("--max_files") && !chat && (pics || texts)) {
        p.label = "Max files (the first by name; in case of a big folder)";
        p.hint = "20";
      }
      if (p.flag && !p.takesValue && p.token.equals("--skip_done") && !chat && (pics || texts)) p.label = "Skip already processed: the input folder's files done in earlier runs left out";
      if (p.flag && !p.takesValue && p.token.equals("--subfolders") && (pics || texts || chat))
        p.label = "Include subfolders: the input folder's subfolders' files too (Skip already processed remembers them by their path)";
      // Input as: the folder's pictures as reference image 1 or 2 (SogniVideo: its start or end picture).
      if (p.flag && p.takesValue && p.token.equals("--input_as") && pics) {
        p.label = "Input folder's pictures as";
        p.dropdown = true;
        p.choices = video ? new String[] {"Start picture (--image)", "End picture (--end_image)"} : new String[] {"Reference image 1 (--image)", "Reference image 2 (--image2)"};
        p.choiceValues = new String[] {"", "2"};
      }
      if (p.flag && p.takesValue && p.token.equals("--section") && (pics || texts)) {
        p.label = "Section: a saved section's entries (prompt, LoRAs...) with each file (by its name)";
        p.hint = "e.g. Soft light; empty: the Params as they are";
      }
      // DrumMidi's, CompareHits', SplitWav's, CutWav's and Wav2Mp3's audio input can also come from the prompt library (Browse DB, sound files only).
      if ((drumMidi || compareHits || splitWav || cutWav || wav2mp3) && !p.flag && p.isFile() && isAudio(p)) p.refs = true;
      // DrumMidi's and CompareHits' audio input can be a MIDI from the library too, played with the kit to a WAV.
      if ((drumMidi || compareHits) && !p.flag && p.isFile() && isAudio(p)) p.midiAsAudio = true;
      // CompareHits' drums and song MIDI too (MIDI files only), beside From file set.
      if (compareHits && !p.flag && p.isFile() && "mid".equals(p.ext)) p.refs = true;
      if (video) knownVideo(p);
      if (videoUp) knownVideoUp(p);
      if (join) knownJoin(p);
      if (rtv) {
        knownVideo(p);
        knownRtv(p);
      }
      if (joinVideo) knownJoinVideo(p);
      if (upscaler) knownUpscaler(p);
      if (midi2wav) knownMidi2Wav(p);
      if (midi2hydro) knownMidi2Hydro(p);
      if (vstRender) {
        knownVstRender(p);
        p.tab = vstTab(p);
      }
      if (splitWav || cutWav || wav2mp3) knownWavFolder(p);
      if (wav2mp3) knownWav2Mp3(p);
      if (randomizer) knownRandomizer(p);
      if (loraTrainer) knownLoraTrainer(p);
      // Aspect ratio 2 (SogniPadd, SogniTextVideo): each picture or video made again in that shape.
      if (p.flag && p.token.equals("--aspect2") && (padd || textVideo)) {
        p.label = "Aspect ratio 2: each " + (textVideo ? "video" : "picture") + " made again in this shape (the same as the first: not made)";
        p.hint = "e.g. 16:9; empty: one " + (textVideo ? "video" : "picture");
      }
      // MidiDrumGen's --towav and --test hand its MIDI on to Midi2Wav.
      if (drumGen && p.token.equals("--towav")) p.label = "Make a WAV of it (Midi2Wav, Pulsekit's kit)";
      if (drumGen && p.token.equals("--test")) p.label = "Test it: the WAV, DrumMidi on it, CompareHits report";
      if (drumGen && p.token.equals("--vst")) p.label = "Play it through a VST instead (vst_render.py's saved plugin; computer only)";
      if (drumGen) knownDrumGenBatch(p);
      if (drumAlong) knownDrumAlong(p);
      if (videoFrames) knownVideoFrames(p);
      if (midiBatch) knownMidiBatch(p);
      if (batchRun) knownBatchRun(p);
      if (sogniMusic) knownSogniMusic(p);
      if (setupDemucs && p.token.equals("--gpu")) p.label = "For an NVIDIA graphics card (PyTorch with CUDA); off: for the processor";
      if (setupDemucs && p.token.equals("--dir")) {
        p.dir = true;
        p.label = "Install folder (a drive with room: 1-3 GB)";
        p.hint = "empty: ~/.pulsekit/demucs";
      }
      // CompareHits --batch: a MidiDrumGen batch folder after vst_render.py --dir --test.
      if (compareHits && p.token.equals("--batch")) {
        p.dir = true;
        p.label = "Batch folder: sum vst_render's DrumMidi results per style (instead of the files above)";
        p.hint = "the folder MidiDrumGen --count made; empty: the files above";
      }
      // The batch programs' folder (or list) can be a playlist (.pls) too: its files are the ones used.
      if ((midi2wav || midi2hydro || drumMidi || vstRender || splitWav || cutWav || wav2mp3 || videoFrames || midiBatch || batchRun) && p.flag && p.takesValue && p.token.equals("--dir")) p.pls = true;
      if ((midiBatch || batchRun || joinVideo) && p.flag && p.takesValue && p.token.equals("--list")) p.pls = true;
      if (p.pls) p.hint = (p.hint == null || p.hint.length() == 0 ? "" : p.hint + "; ") + "or a playlist (.pls): Playlist";
      if (pic) knownPedit(p);
      if (padd) knownPadd(p);
      if (textVideo) knownTextVideo(p);
      // A folder given in order (MediaBrowser's <directory>): Browse picks it.
      if (!p.flag && p.ext == null && p.token.matches("(?i)dir(ectory)?|folder")) {
        p.dir = true;
        p.label = "Directory";
        p.hint = "a folder of pictures, videos and sounds";
      }
      // SogniVideo, SogniMusic and SogniChat: Sogni's Safe Content Filter off for the run.
      if (p.flag && !p.takesValue && p.token.equals("--no_filter")) p.label = "Content filter off (Sogni's Safe Content Filter)";
      // Avatar_Thumbs: its thumbnails into one of the app's playlists.
      if (p.flag && p.takesValue && p.token.equals("--to_playlist")) {
        p.label = "Add the thumbnails to playlist";
        p.hint = "a playlist's name (made when new); empty: none";
      }
      if (drumGen && p.flag && p.takesValue && p.token.equals("--style")) {
        p.hint = "the app's style, or one from the list";
        p.choices = StyleDb.names();
      }
    }
    // vst_render's --edit (the plugin's window before the run, one plugin only) is not a row: each plugin row's
    // Edit settings does it, for one plugin or four; a box ticked by mistake stopped runs of several plugins.
    if (vstRender) {
      for (java.util.Iterator<Param> it = out.iterator(); it.hasNext();) if (it.next().token.equals("--edit")) it.remove();
    }
    // The Sogni programs that download pictures, videos and music: Destination subfolder (PyJav takes it off
    // and keeps it with the run; Downloads' Move puts the run's files there).
    if ((video || pic || padd || textVideo || sogniMusic || rtv) && !has(out, DownloadMove.SUB_PARAM)) {
      Param sub = new Param();
      sub.token = DownloadMove.SUB_PARAM;
      sub.flag = true;
      sub.takesValue = true;
      sub.optional = true;
      sub.label = DownloadMove.SUB_PARAM_LABEL;
      sub.hint = DownloadMove.SUB_PARAM_HINT;
      out.add(sub);
    }
    // Their Batch group: a batch's files put in that group by themselves (%g in the output name is it).
    if ((video || pic || padd || textVideo) && !has(out, DownloadMove.BATCH_GROUP)) {
      Param g = new Param();
      g.token = DownloadMove.BATCH_GROUP;
      g.flag = true;
      g.takesValue = true;
      g.optional = true;
      g.label = DownloadMove.BATCH_GROUP_LABEL;
      g.hint = DownloadMove.BATCH_GROUP_HINT;
      out.add(g);
    }
    // Their Usage warning: Sogni's fair-use usage read before a batch; at it or over, the batch asks first.
    if ((video || pic || padd || textVideo || sogniMusic) && !has(out, SogniUsage.WARN_PARAM)) {
      Param w = new Param();
      w.token = SogniUsage.WARN_PARAM;
      w.flag = true;
      w.takesValue = true;
      w.optional = true;
      w.label = SogniUsage.WARN_LABEL;
      w.hint = SogniUsage.WARN_HINT;
      out.add(w);
    }
    // Their Batch folder: a batch's files there instead of Download (PyJav takes it off; a folder to type or browse).
    if ((video || pic || padd || textVideo || sogniMusic) && !has(out, DownloadMove.BATCH_PARAM)) {
      Param b = new Param();
      b.token = DownloadMove.BATCH_PARAM;
      b.flag = true;
      b.takesValue = true;
      b.optional = true;
      b.dir = true;
      b.typed = true;
      b.label = DownloadMove.BATCH_PARAM_LABEL;
      b.hint = DownloadMove.BATCH_PARAM_HINT;
      out.add(b);
    }
    // SogniChat's Auto-exclude words: its answers without the sentences that spoil a render (Pulsekit's, taken off the run).
    if (chat && !has(out, TextReady.AUTO_EXCLUDE)) {
      Param ax = new Param();
      ax.token = TextReady.AUTO_EXCLUDE;
      ax.flag = true;
      ax.takesValue = false;
      ax.optional = true;
      ax.label = TextReady.AUTO_LABEL;
      ax.moreTitle = TextReady.AUTO_WORDS_TITLE;
      ax.more = TextReady.AUTO_WORDS;
      out.add(ax);
    }
    // SogniChat's Avatars tab: avatar and background texts made from each answer (Pulsekit's, taken off the run).
    if (chat) for (String t : new String[] {AnswerParts.CREATE_AVATARS, AnswerParts.RENDER_AVATARS, AnswerParts.KEEP_NUDITY, AnswerParts.CREATE_BACKGROUNDS, AnswerParts.RENDER_BACKGROUNDS, AnswerParts.BACKGROUND_END_ON, AnswerParts.PLACE_ONLY, AnswerParts.NO_INDOOR, AnswerParts.NO_LORAS, AnswerParts.CLEAN_SKIN, AnswerParts.CREATE_ACTIONS, AnswerParts.PROCESS_ACTIONS, AnswerParts.BACKGROUNDS_ONLY, AnswerParts.RANDOM_AVATAR, AnswerParts.RENDER_RANDOMS}) {
      if (has(out, t)) continue;
      Param av = new Param();
      av.token = t;
      av.flag = true;
      av.takesValue = false;
      av.optional = true;
      av.label = t.equals(AnswerParts.CREATE_AVATARS) ? AnswerParts.AVATARS_LABEL : t.equals(AnswerParts.RENDER_AVATARS) ? AnswerParts.RENDER_AVATARS_LABEL
          : t.equals(AnswerParts.KEEP_NUDITY) ? AnswerParts.KEEP_NUDITY_LABEL : t.equals(AnswerParts.RENDER_BACKGROUNDS) ? AnswerParts.RENDER_BACKGROUNDS_LABEL : t.equals(AnswerParts.CREATE_ACTIONS) ? AnswerParts.ACTIONS_LABEL : t.equals(AnswerParts.PROCESS_ACTIONS) ? AnswerParts.PROCESS_ACTIONS_LABEL : t.equals(AnswerParts.BACKGROUNDS_ONLY) ? AnswerParts.BACKGROUNDS_ONLY_LABEL : t.equals(AnswerParts.NO_LORAS) ? AnswerParts.NO_LORAS_LABEL : t.equals(AnswerParts.CLEAN_SKIN) ? AnswerParts.CLEAN_SKIN_LABEL : t.equals(AnswerParts.BACKGROUND_END_ON) ? AnswerParts.BACKGROUND_END_ON_LABEL : t.equals(AnswerParts.PLACE_ONLY) ? AnswerParts.PLACE_ONLY_LABEL : t.equals(AnswerParts.NO_INDOOR) ? AnswerParts.NO_INDOOR_LABEL : t.equals(AnswerParts.RANDOM_AVATAR) ? AnswerParts.RANDOM_AVATAR_LABEL : t.equals(AnswerParts.RENDER_RANDOMS) ? AnswerParts.RENDER_RANDOMS_LABEL : AnswerParts.BACKGROUNDS_LABEL;
      out.add(av);
    }
    // Send to group's checkbox, right before Send to group (the Batch tab).
    if (chat && !has(out, TextReady.SEND_GROUP_ON)) {
      Param sg = new Param();
      sg.token = TextReady.SEND_GROUP_ON;
      sg.flag = true;
      sg.takesValue = false;
      sg.optional = true;
      sg.label = TextReady.SEND_GROUP_ON_LABEL;
      int at = -1;
      for (int k = 0; k < out.size(); k++) if (out.get(k).token.equals("--send_group")) at = k;
      if (at >= 0) out.add(at, sg);
      else out.add(sg);
    }
    // Group by word list, right after Send to group (the Batch tab): the File > Word lists' names to pick from.
    if (chat && !has(out, WordLists.TOKEN)) {
      Param wl = new Param();
      wl.token = WordLists.TOKEN;
      wl.flag = true;
      wl.takesValue = true;
      wl.optional = true;
      wl.label = WordLists.LABEL;
      List<String> names = WordLists.names();
      wl.dropdown = true;
      // (none), All word lists (every list's groups), then each list.
      wl.choices = new String[names.size() + 2];
      wl.choiceValues = new String[names.size() + 2];
      wl.choices[0] = "(none)";
      wl.choiceValues[0] = "";
      wl.choices[1] = WordLists.ALL_LABEL;
      wl.choiceValues[1] = WordLists.ALL;
      for (int k = 0; k < names.size(); k++) {
        wl.choices[k + 2] = names.get(k);
        wl.choiceValues[k + 2] = names.get(k);
      }
      int at = -1;
      for (int k = 0; k < out.size(); k++) if (out.get(k).token.equals("--send_group")) at = k;
      if (at >= 0) out.add(at + 1, wl);
      else out.add(wl);
    }
    // Autosend image (the Batch tab): Auto render's pictures sent on to a program (its Configure button).
    if (chat && !has(out, AutoRender.AUTOSEND_IMAGE)) {
      Param as = new Param();
      as.token = AutoRender.AUTOSEND_IMAGE;
      as.flag = true;
      as.takesValue = false;
      as.optional = true;
      as.label = AutoRender.AUTOSEND_IMAGE_LABEL;
      out.add(as);
    }
    // Do not render: the answers only collected into groups (nothing rendered); first among the Batch tab's render rows.
    if (chat && !has(out, AutoRender.NO_RENDER)) {
      Param nr = new Param();
      nr.token = AutoRender.NO_RENDER;
      nr.flag = true;
      nr.takesValue = false;
      nr.optional = true;
      nr.label = AutoRender.NO_RENDER_LABEL;
      int at = -1;
      for (int k = 0; k < out.size(); k++) if (out.get(k).token.equals("--auto_render")) at = k;
      if (at >= 0) out.add(at, nr);
      else out.add(nr);
      // Its files: each kind written only when ticked (none: only the sections in the groups).
      for (int i = AutoRender.NR_FILES.length - 1; i >= 0; i--) {
        Param w = new Param();
        w.token = AutoRender.NR_FILES[i];
        w.flag = true;
        w.takesValue = false;
        w.optional = true;
        w.label = AutoRender.NR_LABELS[i];
        w.showWhen = AutoRender.NO_RENDER;
        out.add(out.indexOf(nr) + 1, w);
      }
      Param nt = new Param();
      nt.token = AutoRender.NR_TABLES;
      nt.flag = true;
      nt.takesValue = false;
      nt.optional = true;
      nt.label = AutoRender.NR_TABLES_LABEL;
      nt.showWhen = AutoRender.NO_RENDER;
      out.add(out.indexOf(nr) + 1 + AutoRender.NR_FILES.length, nt);
    }
    // Secondary autosend: the first autosend's pictures sent on once more (its own Configure).
    if (chat && !has(out, AutoRender.AUTOSEND2)) {
      Param a2 = new Param();
      a2.token = AutoRender.AUTOSEND2;
      a2.flag = true;
      a2.takesValue = false;
      a2.optional = true;
      a2.label = AutoRender.AUTOSEND2_LABEL;
      a2.showWhen = AutoRender.AUTOSEND_IMAGE;
      out.add(a2);
    }
    // Use the renderer's LoRA drop-out: Auto render's runs leave out the LoRA picked in the program's Leave one LoRA out.
    if (chat && !has(out, AutoRender.USE_LORA_OFF)) {
      Param ul = new Param();
      ul.token = AutoRender.USE_LORA_OFF;
      ul.flag = true;
      ul.takesValue = false;
      ul.optional = true;
      ul.label = AutoRender.USE_LORA_OFF_LABEL;
      out.add(ul);
    }
    // Avatar render background (the Avatars tab): what the avatar round's prompts end with.
    if (chat && !has(out, AnswerParts.AVATAR_BACKGROUND)) {
      Param bg = new Param();
      bg.token = AnswerParts.AVATAR_BACKGROUND;
      bg.flag = true;
      bg.takesValue = true;
      bg.optional = true;
      bg.typed = true;
      bg.label = AnswerParts.AVATAR_BACKGROUND_LABEL;
      bg.hint = AnswerParts.AVATAR_BACKGROUND_HINT;
      out.add(bg);
    }
    // Avatar folder and Background folder (the Avatars tab): those texts in folders of their own.
    for (String t : new String[] {AnswerParts.AVATAR_OUTDIR, AnswerParts.BACKGROUND_OUTDIR}) {
      if (!chat || has(out, t)) continue;
      Param fo = new Param();
      fo.token = t;
      fo.flag = true;
      fo.takesValue = true;
      fo.optional = true;
      fo.dir = true;
      fo.typed = true;
      fo.label = t.equals(AnswerParts.AVATAR_OUTDIR) ? AnswerParts.AVATAR_OUTDIR_LABEL : AnswerParts.BACKGROUND_OUTDIR_LABEL;
      fo.hint = AnswerParts.PART_OUTDIR_HINT;
      out.add(fo);
    }
    // Background render ending (the Avatars tab): what the background renders' prompts end with, when its checkbox is ticked.
    if (chat && !has(out, AnswerParts.BACKGROUND_END)) {
      Param be = new Param();
      be.token = AnswerParts.BACKGROUND_END;
      be.flag = true;
      be.takesValue = true;
      be.optional = true;
      be.typed = true;
      be.label = AnswerParts.BACKGROUND_END_LABEL;
      be.hint = AnswerParts.BACKGROUND_END_HINT;
      out.add(be);
    }
    // Interesting words (the Avatars tab): an indoor background with one of them kept.
    if (chat && !has(out, AnswerParts.INTERESTING)) {
      Param iw = new Param();
      iw.token = AnswerParts.INTERESTING;
      iw.flag = true;
      iw.takesValue = true;
      iw.optional = true;
      iw.label = AnswerParts.INTERESTING_LABEL;
      iw.hint = AnswerParts.INTERESTING_HINT;
      out.add(iw);
    }
    // Model for avatar and background renders (the Avatars tab): SogniPadd's models.
    if (chat && !has(out, AnswerParts.AVATAR_MODEL)) {
      Param am = new Param();
      am.token = AnswerParts.AVATAR_MODEL;
      am.flag = true;
      am.takesValue = true;
      am.optional = true;
      am.label = AnswerParts.AVATAR_MODEL_LABEL;
      am.dropdown = true;
      am.choices = new String[] {"SogniPadd's own (its Model)", "Dark Beast Krea 2", "Krea 2 Turbo", "MOSS-Image", "Qwen Image"};
      am.choiceValues = new String[] {"", "dark-beast-krea2", "krea-2-turbo", "moss-image", "qwen-2512"};
      out.add(am);
    }
    // SogniPedit's Randomize outfit and Outfit groups (Pulsekit's): a random outfit added to the prompt, from a program's group names.
    if (pic && !has(out, RandomOutfit.TOKEN)) {
      Param ro = new Param();
      ro.token = RandomOutfit.TOKEN;
      ro.flag = true;
      ro.takesValue = false;
      ro.optional = true;
      ro.label = RandomOutfit.LABEL;
      out.add(ro);
      Param og = new Param();
      og.token = RandomOutfit.GROUPS;
      og.flag = true;
      og.takesValue = true;
      og.optional = true;
      og.typed = true;
      og.label = RandomOutfit.GROUPS_LABEL;
      og.hint = RandomOutfit.GROUPS_HINT;
      out.add(og);
    }
    // Persona (Sogni_RTV, SogniPedit): an Avatars subcollection's pictures as references, its avatar text before the prompt (Pulsekit's).
    if ((rtv || pic) && !has(out, Persona.TOKEN)) {
      Param pe = new Param();
      pe.token = Persona.TOKEN;
      pe.flag = true;
      pe.takesValue = true;
      pe.optional = true;
      pe.typed = true;
      pe.label = Persona.LABEL;
      pe.hint = Persona.HINT;
      out.add(pe);
    }
    // Strict duplicate rule (the Sogni programs with an Input folder): copies of a file there left out.
    if ((pic || video || padd || textVideo || chat) && has(out, "--input_dir") && !has(out, ChatFolder.STRICT)) {
      Param sd = new Param();
      sd.token = ChatFolder.STRICT;
      sd.flag = true;
      sd.takesValue = false;
      sd.optional = true;
      sd.defaultOn = true;
      sd.label = ChatFolder.STRICT_LABEL;
      out.add(sd);
    }
    // Input group (the programs with an Input folder): a group's sections run in turn.
    if ((pic || video || padd || textVideo) && has(out, "--input_dir") && !has(out, InputGroup.TOKEN)) out.add(InputGroup.row());
    // Batch log (SogniChat): a batch log's text files, or all logs', as the input in place of the Input folder.
    if (chat && has(out, "--input_dir") && !has(out, BatchInput.TOKEN)) out.add(BatchInput.row());
    // The input rows (Input folder, Input group, Include subfolders, Max files, Skip already processed, Input as,
    // Section) right under the input file (SogniPedit's and SogniVideo's picture), else under the prompt.
    if ((pic || video || padd || textVideo || chat) && has(out, "--input_dir")) moveInputRows(out);
    // SogniPadd's Chain (and Chain to); the Sogni prompt programs' Batch prompt (and its text).
    String chainName = padd ? "SogniPadd.java" : textVideo ? "SogniTextVideo.java" : video ? "SogniVideo.java" : pic ? "SogniPedit.java" : sogniMusic ? "SogniMusic.java" : chat ? "SogniChat.java" : null;
    if (chainName != null) for (Param r : Chain.rows(chainName)) if (!has(out, r.token)) out.add(r);
    // Chaining list (Utils > Chaining's chains): the batch's pictures through a chain of programs when it is over.
    if (chainName != null) for (Param r : Chains.rows()) if (!has(out, r.token)) out.add(r);
    // SogniChat's Settings tab: Document ready settings (its window with no answer: the settings, Open test answer).
    if (chat && !has(out, TextReady.DOC_READY_ROW)) {
      Param doc = new Param();
      doc.token = TextReady.DOC_READY_ROW;
      doc.flag = true;
      doc.takesValue = false;
      doc.optional = true;
      doc.action = TextReady.DOC_READY_SETTINGS;
      doc.label = "Document ready's settings, and a test answer to try them on";
      out.add(doc);
    }
    // Avatar_Randomizer's Use chain (Run tab, after Secondary autosend): the last pictures through a chain when its autosends are over.
    if (randomizer && !has(out, Chains.LIST)) {
      int at = out.size();
      for (int i = 0; i < out.size(); i++) if (out.get(i).token.equals(AutoRender.AUTOSEND2)) at = i + 1;
      List<Param> rows = Chains.rows();
      rows.get(0).label = "Use chain: when the render and its autosends are over, the last pictures go through the chain picked below";
      rows.get(1).label = "Chain";
      for (Param r : rows) r.tab = RANDOM_RUN;
      out.addAll(at, rows);
    }
    // Any program without a --saveprompt of its own: Save this run into DB (PyJav takes the switch off and stores the run).
    if (!out.isEmpty() && !has(out, "--saveprompt") && !has(out, PromptKeep.SAVE_RUN)) {
      Param save = new Param();
      save.token = PromptKeep.SAVE_RUN;
      save.flag = true;
      save.takesValue = false;
      save.optional = true;
      save.label = "Save this run into DB (the program, all its params, input and result files)";
      out.add(save);
      if (loraTrainer) save.tab = LORA_TRAINING;
    }
    // SogniMusic, MidiDrumGen and DrumMidi_CRT: their result into the AudioMixer (Pulsekit adds it).
    if ((drumMidi || drumGen || sogniMusic || drumAlong) && !has(out, MixerOut.FLAG)) out.add(MixerOut.param());
    // Tabs: the Sogni programs' Input, Output, Batch and Settings; DrumMidi's Input, Output and Settings.
    if (pic || video || padd || textVideo || sogniMusic || chat || rtv || videoUp || join) for (Param p : out) p.tab = sogniTab(p);
    else if (drumMidi) for (Param p : out) p.tab = drumMidiTab(p);
    return out;
  }

  static List<Param> fromUsage(String text) {
    List<Param> out = new ArrayList<Param>();
    if (text == null) return out;
    int at = 0;
    while ((at = text.indexOf("Usage:", at)) >= 0) {
      String line = usageLine(text, at + 6);
      at += 6;
      List<Param> found = usageParams(line);
      if (!found.isEmpty()) return found;
    }
    return out;
  }

  /** The usage text after "Usage:" (up to 6000 characters: vst_render's and Avatar_Randomizer's are long), with Java "..." + "..." joins removed, up to the end of the string or line. */
  static String usageLine(String text, int from) {
    String tail = text.substring(from, Math.min(text.length(), from + 6000));
    tail = tail.replaceAll("\"\\s*\\+\\s*\"", "");
    int end = tail.length();
    int q = tail.indexOf('"');
    if (q >= 0) end = Math.min(end, q);
    int nl = tail.indexOf('\n');
    if (nl >= 0) end = Math.min(end, nl);
    return tail.substring(0, end).trim();
  }

  static List<Param> usageParams(String line) {
    List<Param> out = new ArrayList<Param>();
    List<String> words = new ArrayList<String>();
    // One level of brackets inside brackets is part of the same parameter ([--time mm:ss[.ms]]).
    Matcher m = Pattern.compile("\\[(?:[^\\[\\]]|\\[[^\\]]*\\])*\\]|<[^>]*>|\\S+").matcher(line);
    while (m.find()) words.add(m.group());
    int i = 0;
    // Skip "java", "python", "python3" and the program's name.
    while (i < words.size()) {
      String w = words.get(i);
      if (w.startsWith("[") || w.startsWith("<") || w.startsWith("-")) break;
      i++;
    }
    for (; i < words.size(); i++) {
      String w = words.get(i);
      // A shortened Usage line (PyJav's hint keeps 220 characters) can end inside a bracket: stop there.
      if (w.startsWith("[") && !w.endsWith("]") || w.startsWith("<") && !w.endsWith(">")) break;
      boolean optional = w.startsWith("[");
      String inner = optional ? w.substring(1, w.length() - 1).trim() : w;
      if (inner.startsWith("-")) {
        String[] parts = inner.split("\\s+");
        Param p = new Param();
        p.flag = true;
        p.optional = optional;
        p.token = parts[0].replaceAll("[,|].*$", "");
        String value = parts.length > 1 ? parts[1] : null;
        if (!optional && value == null && i + 1 < words.size() && isValueWord(words.get(i + 1))) value = words.get(++i);
        p.takesValue = value != null;
        if (value != null) p.ext = ext(value);
        // The value's word as a hint ("mm:ss.ms", "MB"), unless it is only N or a <name>.
        if (value != null && !value.equals("N") && !value.startsWith("<") && p.ext == null) p.hint = value;
        p.output = p.token.toLowerCase(Locale.ROOT).startsWith("--out") || p.token.equals("-o");
        if (p.token.length() > 1 && !has(out, p.token)) out.add(p);
      } else {
        String name = inner.replaceAll("^<|>$", "").trim();
        if (name.length() == 0 || name.equals("...")) continue;
        Param p = new Param();
        p.token = name;
        p.optional = optional;
        p.ext = ext(name);
        p.output = name.toLowerCase(Locale.ROOT).startsWith("out");
        out.add(p);
      }
    }
    return out;
  }

  private static boolean isValueWord(String w) {
    if (w.startsWith("<")) return true;
    return w.matches("[A-Z][A-Z0-9_]*");
  }

  static List<Param> fromArgparse(String text) {
    List<Param> out = new ArrayList<Param>();
    if (text == null) return out;
    Matcher m = Pattern.compile("add_argument\\(([^)]*)\\)").matcher(text);
    while (m.find()) {
      String args = m.group(1);
      Matcher names = Pattern.compile("^\\s*([\"'][^\"']+[\"'](?:\\s*,\\s*[\"'][^\"']+[\"'])*)").matcher(args);
      if (!names.find()) continue;
      String token = null;
      for (String n : names.group(1).split(",")) {
        String v = n.trim().replaceAll("^[\"']|[\"']$", "");
        if (token == null || v.startsWith("--")) token = v;
      }
      if (token == null) continue;
      Param p = new Param();
      p.flag = token.startsWith("-");
      p.token = token;
      p.optional = p.flag || args.contains("nargs=\"?\"") || args.contains("nargs='?'");
      p.takesValue = !args.matches("(?s).*action\\s*=\\s*[\"']store_(true|false)[\"'].*");
      Matcher def = Pattern.compile("default\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^,\\s)]+)").matcher(args);
      if (def.find()) p.hint = def.group(1).replaceAll("^[\"']|[\"']$", "");
      Matcher help = Pattern.compile("help\\s*=\\s*(\"[^\"]*\"|'[^']*')").matcher(args);
      if (help.find()) p.label = help.group(1).substring(1, help.group(1).length() - 1);
      String nameForExt = p.flag ? p.hint + " " + token : token;
      p.ext = ext(nameForExt);
      p.output = token.toLowerCase(Locale.ROOT).replaceAll("^-+", "").startsWith("out");
      if (!has(out, p.token)) out.add(p);
    }
    return out;
  }

  /** Labels, hints and suggested values for DrumMidi's switches; a readable label for anything else. */
  /**
   * SogniChat Params' note under Chat model: a DeepSeek vision model is image analyze mode (it reads
   * the pictures sent; no other tools), any other model tools mode.
   */
  public static String chatModelNote(String model) {
    String m = model == null ? "" : model.trim().toLowerCase(java.util.Locale.ROOT);
    if (m.contains("deepseek")) return "Image analyze mode: this model reads the pictures sent with File; no other Sogni tools are available with it";
    return "Tools mode: Sogni's tools (pictures, music, video) can be used with this model (Offer Sogni tools, Unlimited Plan)";
  }

  /** The chat models Sogni offered (SogniChat --models, October 2026), the default first. */
  static final String[] CHAT_MODELS = {
    "qwen3.6-35b-a3b-gguf-iq4xs", "deepseek-v4-flash-vision-exp-dspark-1m", "qwen3.5-35b-a3b-abliterated-gguf-q4km"
  };
  static final String[] CHAT_MODEL_LABELS = {
    "qwen3.6-35b-a3b-gguf-iq4xs (default)", "deepseek-v4-flash-vision-exp-dspark-1m", "qwen3.5-35b-a3b-abliterated-gguf-q4km"
  };

  private static void known(Param p, boolean drumMidi, boolean chat) {
    int i = drumMidi && p.flag ? DrumMidiArgs.index(p.token) : -1;
    if (i >= 0) {
      p.label = DrumMidiArgs.LABELS[i];
      p.hint = DrumMidiArgs.HINTS[i];
      p.suggested = DrumMidiArgs.SUGGESTED[i];
    }
    // DrumMidi_CRT's zips: the MIDI made (and the log) also in a zip, in parts of at most N MB, in a folder of its own.
    if (drumMidi && p.flag && p.token.equals("--zip") && !p.takesValue) p.label = "Zip the output: the MIDI (and the log) in a zip too";
    if (drumMidi && p.flag && p.token.equals("--zip_mb")) {
      p.label = "Zips of at most this many MB each (zip implied)";
      p.hint = "empty: one zip; e.g. 5 makes part1of3, part2of3...";
    }
    // DrumMidi_CRT's drum sound library profile: Pulsekit gives its own when there is one.
    if (drumMidi && p.flag && p.token.equals("--library")) {
      p.label = "Drum sound library profile (kick and toms told apart by your library's sounds when no kit profile is given)";
      p.hint = "empty: Pulsekit's drum-library.kit when the library has a ready kick and tom; none: not used";
    }
    if (drumMidi && p.flag && p.takesValue && p.token.equals("--dir")) {
      p.dir = true;
      p.label = "Folder of audio files (DrumMidi on each WAV and MP3, and on those in its zips)";
      p.clears = new String[] {MixerOut.FLAG};
      p.hint = "each one's MIDI is <name>-dm.mid; a zip's files are unpacked beside it";
    }
    if (drumMidi && p.flag && p.token.equals("--recursive")) p.label = "Its subfolders too";
    // DrumMidi --separate: Demucs takes the drums out of the song first (a computer with setup_demucs.py run).
    if (drumMidi && p.flag && !p.takesValue && p.token.equals("--separate"))
      p.label = "Separate drums first: Demucs takes the drums out of the whole song (vocals, bass, guitars, keys), then DrumMidi listens to them alone in drum-stem mode (computer only: setup_demucs.py in PyJav's Python menu, once); without it, the whole song with fewer, less sure hits";
    // DrumMidi --keep-stems: --separate's four stems kept as WAVs beside the MIDI (AudioMixer tracks, with its switch).
    if (drumMidi && p.flag && !p.takesValue && p.token.equals("--keep-stems")) {
      p.label = "Keep the separated stems: drums, bass, vocals and the rest (guitars, keys) as WAVs beside the MIDI (<song>-bass.wav...); with Add the result to the AudioMixer they are offered as tracks";
      p.showWhen = "--separate";
    }
    // DrumMidi --drum-stem: the input is drums separated already (the drum-stem mode --separate turns on itself).
    if (drumMidi && p.flag && !p.takesValue && p.token.equals("--drum-stem"))
      p.label = "Drums separated already (Demucs's drums.wav or another separation): no bass, guitar or keys guards";
    // DrumMidi --make-set: a drum set from the song's own drums (a clean hit of each drum cut out).
    if (drumMidi && p.flag && !p.takesValue && p.token.equals("--make-set"))
      p.label = "Make a drum set from the song's drums: a clean hit of each drum cut out (beside the MIDI, <name>-set), and on a computer a new drum set on the Pads page; best with Separate drums first. On a folder (Dir): the songs' sets also made one, each drum from the song where it is clearest";
    // DrumMidi --set-hits: several hits of each drum kept (vst_render's Pads set plays them as velocity layers).
    if (drumMidi && p.flag && p.takesValue && p.token.equals("--set-hits")) {
      p.label = "Hits kept of each drum (several: the best first on the pad, and vst_render's Pads set plays them all as velocity layers, its hits varying)";
      p.hint = "1; up to 8";
      p.showWhen = "--make-set";
    }
    // DrumMidi's hit model: the built-in one (recordings from anywhere), or the one tuned on Ugritone kits' renders.
    if (drumMidi && p.flag && p.takesValue && p.token.equals("--hit-model")) {
      p.label = "Hit model (kicks, snares and toms)";
      p.dropdown = true;
      p.choices = new String[] {"General: recordings from anywhere (other makers' kits, real songs)",
          "Ugritone-tuned: Ugritone kits' renders (Ugritone Drums, KVLT, Riot, Anarchy); worse on other kits"};
      p.choiceValues = new String[] {"", "ugritone"};
    }
    if (drumMidi && p.flag && p.takesValue && p.token.equals("--kit")) {
      p.label = "Kit profile (the kit's own kick, toms and cymbals, as vst_render.py --test learns them)";
      p.hint = "empty: none; a .kit file";
    }
    if (drumMidi && p.flag && p.token.equals("--zip_outdir")) {
      // Browse puts the picked folder in the field; % codes can be added to it.
      p.dir = true;
      p.typed = true;
      p.label = "Zip folder (made when missing)";
      p.hint = "empty: beside the MIDI (Download / the program files folder); % codes: dm%ddmmyy, zips%n";
    }
    if (p.label == null || p.label.length() == 0) {
      String s = p.token.replaceAll("^-+", "").replace('_', ' ').replace('-', ' ');
      if (!p.flag && p.ext != null) p.label = p.token;
      else p.label = s.length() == 0 ? p.token : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
    if (p.output && p.optional && p.hint.length() == 0) p.hint = "optional; the program picks a name";
    if (p.flag && p.takesValue && p.token.equals("--prompt")) p.hint = chat ? "your question" : "genre, mood, instruments";
    if (p.flag && p.takesValue && p.token.equals("--model") && chat) {
      p.label = "Chat model";
      p.hint = "empty for the default, or one from the list";
      p.choices = CHAT_MODEL_LABELS;
      p.choiceValues = CHAT_MODELS;
      p.modelNote = true;
    }
    if (p.flag && p.takesValue && p.token.equals("--file") && chat) {
      // SogniChat reads text, MIDI, pictures, audio and video: any file can be picked, also from the prompt library (Browse DB).
      p.ext = "any";
      p.refs = true;
      p.label = "File (text, MIDI, picture, audio or video)";
    }
    if (p.flag && p.takesValue && p.token.equals("--file2") && chat) {
      p.ext = "any";
      p.refs = true;
      p.label = "Second file (sent in the same question)";
      p.hint = "optional";
    }
    if (p.flag && p.token.equals("--no_wav")) p.label = "No WAV copy (PyJav keeps every track also as a WAV)";
    if (p.takesValue && p.token.equals("--compare_models")) {
      p.label = "Compare models: the same request on each, ranked (each is a paid run)";
      p.choices = new String[] {"turbo,sft", "turbo,music3", "sft,music3", "all"};
      p.hint = "empty: the models Model lists (turbo,sft), or one";
    }
    if (p.flag && p.token.equals("--zip")) p.label = "Zip it all: tracks, WAVs, MIDI, results and logs into one zip in Download";
    if (p.flag && p.token.equals("--zip_by_session")) p.label = "A zip for each instrument session (Multi-instrument session): its tracks, MIDI and logs";
    if (p.flag && p.token.equals("--zip_delete")) p.label = "Then delete the zipped files (the zip and Pulsekit's file sets stay)";
    if (p.flag && p.token.equals("--compare_to_file_sets")) p.label = "Tracks into file sets: DrumMidi on each (SogniMusic run N <model>)";
    if (p.flag && p.token.equals("--no_compare")) p.label = "No comparison: the tracks not measured or ranked (faster for hundreds of tracks; Tracks into file sets still makes their file sets)";
    if (p.flag && p.token.equals("--vst")) p.label = "VST: DrumMidi's MIDI of the track through vst_render.py's saved plugin (computer only)";
    if (p.flag && p.takesValue && p.token.equals("--batchdir")) {
      p.dir = true;
      p.label = "Batch folder: DrumMidi's MIDI of the track joins it (a MidiDrumGen or MidiBatch folder)";
      p.hint = "empty: none; then vst_render.py --dir renders them all";
    }
    // SogniPadd's LoRA drop-out (a test): one of the --loras row's LoRAs left out.
    if (p.flag && p.takesValue && p.token.equals("--lora_off")) {
      p.label = "Leave one LoRA out (a test): the one picked is left out of the run";
      p.loraOff = true;
      p.dropdown = true;
      p.choices = new String[] {LORA_OFF_NONE};
      p.choiceValues = new String[] {""};
    }
    // SogniPadd's model: Sogni's hosted generate_image keys (LoRAs only with the Krea 2 ones).
    if (p.flag && p.takesValue && p.token.equals("--model") && p.hint != null && p.hint.contains("krea-2-turbo")) {
      p.label = "Model (LoRAs only with Dark Beast Krea 2 and Krea 2 Turbo)";
      p.dropdown = true;
      p.choices = new String[] {"Dark Beast Krea 2 (default)", "Krea 2 Turbo", "MOSS-Image", "Qwen Image"};
      p.choiceValues = new String[] {"", "krea-2-turbo", "moss-image", "qwen-2512"};
    }
    if (p.flag && p.token.equals("--test") && p.label.equals("Test")) p.label = "Test: DrumMidi on the WAV, then CompareHits (what was asked for, checks, suggestions)";
    if (p.flag && p.token.equals("--truth")) p.label = "The first MIDI is the drums played (DrumMidi's MIDI checked against it)";
    if (p.flag && chat && p.token.equals("--tools")) p.label = "Offer Sogni tools (show proposed calls)";
    if (p.flag && chat && p.token.equals("--run_tools")) p.label = "Run proposed tool calls (paid)";
    if (p.flag && chat && p.token.equals("--answer_tool")) {
      p.label = "Pass the answer to a Sogni tool (paid): it is the prompt of a picture, video or music; Edit and Animate work on the picture given";
      p.dropdown = true;
      p.choices = new String[] {"(none)", "Picture (generate_image)", "Edit the picture (edit_image)", "Animate the picture (animate_photo)", "Video (generate_video)", "Music (generate_music)"};
      p.choiceValues = new String[] {"", "image", "edit", "animate", "video", "music"};
    }
    if (p.flag && chat && p.token.equals("--confirm_cost")) p.label = "Confirm the charge";
    if (p.flag && chat && p.token.equals("--unlimited")) p.label = "Unlimited Plan (Sogni runs tools in the chat; fair use limits apply)";
    // SogniChat runs with the filter off; this switch turns it on.
    if (p.flag && chat && p.token.equals("--filter_on")) p.label = "Content filter on (Sogni's Safe Content Filter; off by default)";
    if (p.flag && p.takesValue && chat && p.token.equals("--max_cost")) {
      p.label = "Max cost (capacity units)";
      p.hint = "e.g. 10; empty for no limit";
    }
    if (!p.flag && p.output && chat) {
      // SogniChat's output is a base name for everything it saves, not one file.
      p.label = "Output name";
      p.hint = "e.g. kit-ideas: kit-ideas.txt, results kit-ideas-1.png...; % codes: Image%n, Image%ddmmyy, Image-%g (its group, picked in its ready dialog, or Document ready's Send to group; also %c, %t1)";
    }
    // SogniChat --input_dir: the same question about each file of a folder (ChatFolder).
    if (p.flag && p.takesValue && chat && p.token.equals("--input_dir")) {
      p.dir = true;
      p.label = "Input folder: the same question about each of its files, one after another";
      p.hint = "each its own chat: <output name>-<file>.txt (%f: the file's name), else <file>.txt";
    }
    if (p.flag && !p.takesValue && chat && p.token.equals("--skip_done")) p.label = "Skip already processed: the input folder's files answered in earlier runs left out (only the new ones asked about)";
    if (p.flag && p.takesValue && chat && p.token.equals(SogniUsage.STOP_PARAM)) {
      p.label = "Stop at usage (%): Sogni's fair-use usage read before each input folder file, and before each Auto render, autosend and chain run; at this or over, they stop (Run asks first when it is near)";
      p.hint = "e.g. 95; empty: not read";
    }
    if (p.flag && p.takesValue && chat && p.token.equals("--max_files")) {
      p.label = "Max files (the first by name; in case of a big folder)";
      p.hint = "20";
    }
    if (p.flag && p.takesValue && chat && p.token.equals("--output_dir")) {
      p.dir = true;
      p.typed = true;
      p.label = "Output folder: each answer cut at Document ready's delimiter (the one used last) and saved there";
      p.hint = "the answer saved when Document ready closes (as shown there); empty: an input folder's answers beside the chats as <name>-trimmed.txt; % codes: answers%ddmmyy, %g the group Send to group used";
    }
    if (p.flag && p.takesValue && chat && p.token.equals("--send_program")) {
      p.label = "Send to program: answers go into its group as sections (an input folder's by themselves; Document ready: a button)";
      p.dropdown = true;
      p.choices = new String[] {"(none)", "SogniPadd", "SogniPedit", "SogniVideo", "SogniTextVideo", "SogniMusic", "SogniChat"};
      p.choiceValues = new String[] {"", "SogniPadd", "SogniPedit", "SogniVideo", "SogniTextVideo", "SogniMusic", "SogniChat"};
    }
    if (p.flag && !p.takesValue && chat && p.token.equals(ChatFolder.SILENT))
      p.label = "Silent auto mode: no Document ready; the answer saved (Output name, Output folder), sent to the group and rendered by itself (only with Auto render)";
    if (p.flag && !p.takesValue && chat && p.token.equals("--auto_render"))
      p.label = "Auto render: the answer as the Send to program's prompt, rendered with its Params (aspect, width, height...); its prompt put back after (no Send to program: not used)";
    if (p.flag && p.takesValue && chat && p.token.equals("--send_group")) {
      p.label = "Send to group (made when missing; %g in the output name and folder)";
      p.hint = "e.g. Moods";
    }
    if (p.flag && p.takesValue && p.token.equals("--run") && chat) {
      p.label = "Follow chat run (id)";
      p.hint = "a run id from an earlier log, e.g. after a time-out";
    }
    if (p.flag && p.takesValue && p.token.equals("--continue") && chat) {
      p.label = "Continue from saved chat";
      p.hint = "a sogni-chat .txt from an earlier run";
      p.newChat = true;
    }
    if (p.flag && p.takesValue && p.token.equals("--system") && chat) {
      p.label = "System role/answer";
      p.hint = "who answers and how, e.g. You are a drum teacher. Answer briefly.";
    }
    if (p.flag && !p.takesValue && p.token.equals("--saveprompt")) p.label = "Save the prompt into DB (all its settings, reference and result files)";
    // Sogni programs: the render deleted on Sogni once it is downloaded (Sogni keeps it up to 48 hours otherwise).
    if (p.flag && !p.takesValue && p.token.equals("--delete_from_sogni")) p.label = "Delete from Sogni after download";
    // Sogni programs: numberOfVariations, how many results Sogni makes in one run; each is saved (name, name-2...).
    if (p.flag && p.takesValue && p.token.equals("--variations")) {
      p.label = "Variations (results a run makes)";
      p.hint = "1; each one is charged";
      p.choices = new String[] {"1", "2", "3", "4"};
      p.choiceValues = new String[] {"1", "2", "3", "4"};
    }
    // SogniChat: the sheet goes into the prompt library with the saved chat (.txt) as its result file.
    if (p.flag && !p.takesValue && p.token.equals("--saveprompt") && chat) p.label = "Save the prompt, and the answer .txt as its result file in DB";
    if (p.flag && p.takesValue && p.token.equals("--instruments")) p.hint = "e.g. bass, rhodes piano";
    if (p.flag && p.takesValue && p.token.equals("--keyscale") && p.hint.equals("key")) p.hint = "e.g. C major, A minor (or C, Am)";
    if (p.flag && p.takesValue && p.token.equals("--timesig") && p.hint.indexOf('|') >= 0) p.hint = "2, 3, 4 or 6 (4 = 4/4, 6 = 6/8)";
    if (p.flag && p.takesValue && p.token.equals("--genre")) {
      p.hint = "the app's style, or one from the list";
      p.choices = StyleDb.names();
    }
    if (p.flag && p.takesValue && p.token.equals("--workflow")) {
      // Runs PyJav saw start, newest first: picking one fills in its id.
      String[][] runs = SogniHistory.choices();
      p.hint = runs == null ? "a Workflow: id from a run's log" : "a past run, from the list";
      if (runs != null) {
        p.choices = runs[0];
        p.choiceValues = runs[1];
      }
    }
    if (!p.flag && p.hint.length() == 0 && p.optional) p.hint = "optional";
    if (p.flag && !p.takesValue && p.hint.length() == 0) p.hint = "1 to turn on";
    if (p.flag && p.takesValue && p.hint.length() == 0 && p.token.matches("--?log(file)?")) p.hint = "a file name, such as results.txt";
  }

  /** ImageUpscaler's labels: the picture (also from the prompt library), the method, the size and the shape. */
  private static void knownUpscaler(Param p) {
    if (!p.flag && p.output) {
      p.label = "Output name";
      p.hint = "optional; <picture>-upscaled.png (.png, .jpg; phone also .webp)";
      return;
    }
    if (!p.flag) {
      p.ext = "any";
      p.refs = true;
      p.label = "Picture to upscale";
      p.hint = "a PNG or JPEG";
      return;
    }
    if (p.token.equals("--method")) {
      p.label = "Upscale method";
      p.hint = "1 (default), 2 or 3";
      p.choices = new String[] {"1 = standard bicubic resize, 2x (built in; phone and desktop)",
        "2 = Real-ESRGAN AI upscale, 4x (desktop only; needs realesrgan-ncnn-vulkan)",
        "3 = Sogni AI upscale (RTX VSR, online; phone and desktop; paid)"};
      p.choiceValues = new String[] {"1", "2", "3"};
    } else if (p.token.equals("--scale")) {
      p.label = "Scale (times larger)";
      p.hint = "2 for method 1, 4 for method 2; 0.1 to 8";
    } else if (p.token.equals("--width")) {
      p.label = "Preferred width (pixels)";
      p.hint = "empty: from the scale; width alone keeps the shape";
    } else if (p.token.equals("--height")) {
      p.label = "Preferred height (pixels)";
      p.hint = "empty: from the scale; both width and height give that exact size";
    } else if (p.token.equals("--aspect")) {
      p.label = "Aspect ratio (width:height)";
      p.hint = "empty: the picture's own; e.g. 16:9";
      p.choices = new String[] {"1:1", "4:3", "3:4", "3:2", "2:3", "16:9", "9:16", "4:5", "5:4", "4:7", "21:9"};
    } else if (p.token.equals("--fit")) {
      p.label = "When the shape changes";
      p.hint = "crop (default), pad or stretch";
      p.choices = new String[] {"crop (cut the edges)", "pad (add bars)", "stretch"};
      p.choiceValues = new String[] {"crop", "pad", "stretch"};
    } else if (p.token.equals("--quality")) {
      p.label = "JPEG / WebP quality (1-100)";
      p.hint = "92";
    } else if (p.token.equals("--key_file")) {
      p.label = "Sogni API key file (method 3)";
      p.hint = "empty: the one in Drum Midi Settings";
    } else if (p.token.equals("--max_cost")) {
      p.label = "Max cost (capacity units, method 3)";
      p.hint = "e.g. 5; empty for no limit";
    } else if (p.token.equals("--confirm_cost")) {
      p.label = "Confirm the charge (method 3)";
    } else if (p.token.equals("--unlimited")) {
      p.label = "Unlimited Plan (method 3; fair use limits apply)";
    } else if (p.token.equals("--output_dir")) {
      p.label = "Output directory";
      p.hint = "download (default) or original: also beside the input picture";
      p.choices = new String[] {"download (Download / program files folder)", "original (also in the input picture's folder)"};
      p.choiceValues = new String[] {"download", "original"};
    } else if (p.token.equals("--addtodb")) {
      p.label = "Add the picture to DB as a Reference file";
    } else if (p.token.equals("--delete_from_sogni")) {
      p.label = "Delete from Sogni after download (method 3)";
    }
  }

  /** Midi2Wav's labels: the drum MIDI (also from the prompt library), the WAV, the SoundFont, the rate and the library. */
  private static void knownMidi2Wav(Param p) {
    if (!p.flag && p.output) {
      p.label = "Output WAV name";
      p.hint = "optional; <drums>2wav.wav";
    } else if (!p.flag && p.isFile()) {
      p.label = "Drum MIDI file";
      p.hint = "a .mid; its drum channel is played; empty with a batch folder below";
      p.refs = true;
      p.optional = true;
    } else if (p.token.equals("--dir")) {
      p.dir = true;
      p.label = "Batch folder: every MIDI in it, each as <midi>-<kit>.wav (instead of the file above)";
      p.hint = "a MidiDrumGen --count or MidiBatch folder";
    } else if (p.token.equals("--recursive")) {
      p.label = "Its subfolders too";
    } else if (p.token.equals("--kits")) {
      p.dir = true;
      p.label = "Batch kits: every SoundFont and SFZ kit (.sf2, .sfz) in this folder (with the one above)";
      p.hint = "empty: the SoundFont above, else Pulsekit's kit";
    } else if (p.token.equals("--sf2")) {
      p.label = "SoundFont (.sf2) or SFZ kit (.sfz, .zip, .tar.gz)";
      p.hint = "empty: Pulsekit's kit (the active drum set); one kit of a package: package.zip#folder/kit.sfz";
      p.refs = true;
    } else if (p.token.equals("--rate")) {
      p.label = "Sample rate";
      p.hint = "44100";
      p.choices = new String[] {"22050 Hz", "44100 Hz (default)", "48000 Hz"};
      p.choiceValues = new String[] {"22050", "44100", "48000"};
    } else if (p.token.equals("--volume")) {
      p.label = "Volume (percent)";
      p.hint = "100; a mix that would clip is turned down to fit";
    } else if (p.token.equals("--addtodb")) {
      p.label = "Add the MIDI, the SoundFont and the WAV to DB";
    } else if (p.token.equals("--test")) {
      p.label = "Test: DrumMidi on the WAV, then CompareHits (analysis and suggestions); a batch: CompareHits --batch";
    }
  }

  /** vst_render.py's labels: the MIDI, the plugins and their settings files, the render's format. */
  /** VideoFrames: the video (also from the library's video files), which frames, a folder of videos, where they go. */
  private static void knownVideoFrames(Param p) {
    if (!p.flag && p.isFile()) {
      p.label = "Video";
      p.hint = "an MP4, WebM or MOV";
      p.refs = true;
    } else if (p.token.equals("--first")) p.label = "First frame";
    else if (p.token.equals("--last")) p.label = "Last frame";
    else if (p.token.equals("--at")) {
      p.label = "Frames at these times";
      p.hint = "0:12.345, 1:05 or seconds (12.5); a comma between";
    } else if (p.token.equals("--every")) {
      p.label = "A frame every N seconds";
      p.hint = "empty: none";
    } else if (p.token.equals("--dir")) {
      p.dir = true;
      p.label = "Every video in this folder (instead of one)";
      p.hint = "empty: the video above";
    } else if (p.token.equals("--recursive")) p.label = "Its subfolders too";
    else if (p.token.equals("--max")) {
      p.label = "Largest side (pixels)";
      p.hint = "empty: the video's own size";
    } else if (p.token.equals("--outdir")) {
      p.dir = true;
      p.label = "Folder for the pictures";
      p.hint = "empty: with PyJav's other output";
    } else if (p.token.equals("--upscale")) p.label = "Then upscale the first picture (ImageUpscaler, its Params open)";
  }

  /** MidiBatch's labels: where the MIDI files come from, the batch folder, and joining them. */
  private static void knownMidiBatch(Param p) {
    if (p.token.equals("--dir")) {
      p.dir = true;
      p.label = "MIDI files in this folder";
      p.hint = "empty: the list below";
    } else if (p.token.equals("--recursive")) p.label = "Its subfolders too";
    else if (p.token.equals("--list")) {
      p.ext = "txt";
      p.label = "Or a list of MIDI files (list.txt, one a line)";
      p.hint = "every batch folder gets the list it used";
    } else if (p.token.equals("--outdir")) {
      p.dir = true;
      p.label = "Batch folder";
      p.hint = "empty: midi-mix-<seed> in the program files folder";
    } else if (p.token.equals("--max")) {
      p.label = "Only this many files, picked at random";
      p.hint = "empty: all of them";
    } else if (p.token.equals("--combine")) {
      p.label = "Join this many random files into each new one";
      p.hint = "empty: the files are copied as they are";
    } else if (p.token.equals("--count")) {
      p.label = "How many joined files";
      p.hint = "empty: 10";
    } else if (p.token.equals("--cut")) {
      p.label = "Bars of each file to use";
      p.hint = "empty: all of it";
    } else if (p.token.equals("--seed")) {
      p.label = "Seed (the same seed picks the same files)";
      p.hint = "empty: a new one each run";
    }
  }

  /** MidiDrumGen's batch: --count grooves in random styles, into --outdir, made again with --seed. */
  private static void knownDrumGenBatch(Param p) {
    if (p.token.equals("--count")) {
      p.label = "Batch: how many grooves (each a random style and settings)";
      p.hint = "empty: one groove, as set above";
    } else if (p.token.equals("--outdir")) {
      p.dir = true;
      p.label = "Batch folder";
      p.hint = "empty: midi-batch-<seed> in the program files folder";
    } else if (p.token.equals("--seed")) {
      p.label = "Batch seed (the same seed makes the same batch)";
      p.hint = "empty: a new one each run";
    } else if (p.token.equals("--styles")) {
      p.label = "Batch styles (comma list)";
      p.hint = "empty: every style; e.g. rock,funk,metal";
    } else if (p.token.equals("--zip")) {
      p.label = "Batch: the MIDI files and batch.txt in a zip too";
    } else if (p.token.equals("--zip_mb")) {
      p.label = "Batch: zips of at most this many MB each";
      p.hint = "empty: one zip; e.g. 1 makes part1of3, part2of3...";
    }
  }

  /**
   * Switch `ticked` was just ticked: the rows to untick (its `clears`), none when its `clearsUnless`
   * is ticked (`on`: each row's tick now).
   */
  public static List<Integer> toClear(List<Param> ps, int ticked, boolean[] on) {
    List<Integer> out = new ArrayList<Integer>();
    Param p = ps.get(ticked);
    if (p.clears == null) return out;
    for (int i = 0; i < ps.size(); i++) if (p.clearsUnless != null && ps.get(i).token.equals(p.clearsUnless) && on[i]) return out;
    for (int i = 0; i < ps.size(); i++) {
      if (i == ticked || !on[i]) continue;
      for (String c : p.clears) if (c.equals(ps.get(i).token)) out.add(i);
    }
    return out;
  }

  /** DrumAlong's rows: the track (WAV or MP3, from the library too), the style, how busy, the switches. */
  private static void knownDrumAlong(Param p) {
    if (!p.flag && p.isFile() && isAudio(p)) {
      p.refs = true;
      p.label = "Instrument track: guitar, bass or keys without drums (WAV or MP3)";
    }
    if (p.flag && p.takesValue && p.token.equals("--style")) {
      p.label = "Style (empty: picked from the track)";
      p.hint = "empty: from the track; rock, punk, metal, funk, shuffle, ballad, hip-hop, reggae, country, house, or a Pulsekit style";
      String[] own = {"rock", "punk", "metal", "funk", "shuffle", "ballad", "hip-hop", "reggae", "country", "house"};
      String[] all = StyleDb.names();
      String[] both = new String[own.length + all.length];
      System.arraycopy(own, 0, both, 0, own.length);
      System.arraycopy(all, 0, both, own.length, all.length);
      p.choices = both;
    }
    if (p.flag && p.takesValue && p.token.equals("--busy")) {
      p.label = "Busy: how much the drummer plays, 1 (simple, steady) to 10 (ghost notes, sixteenths, long fills)";
      p.hint = "empty: as busy as the track";
    }
    if (p.flag && p.takesValue && p.token.equals("--bpm")) {
      p.label = "Tempo (BPM)";
      p.hint = "empty: heard from the track";
    }
    if (p.flag && p.takesValue && p.token.equals("--timesig")) {
      p.label = "Meter";
      p.hint = "empty: heard from the track (4/4 or 3/4); 6/8 for a compound feel";
    }
    if (p.flag && p.token.equals("--half-time")) p.label = "Half time: the snare on three only";
    if (p.flag && p.token.equals("--separate") && !p.takesValue) p.label = "Separate the song first (Demucs, computer only): a whole song with drums and vocals; the beat follows its bass and its guitars and keys";
    if (p.flag && p.token.equals("--own-beats") && !p.takesValue) p.label = "DrumAlong's own beat finder (not Beat This!, which setup_demucs.py installs on a computer; phones always use their own)";
    if (p.flag && p.token.equals("--shift")) p.label = "Snare on the other beats: the bar a beat later (when the snare falls on 1 and 3)";
    if (p.flag && p.token.equals("--no-fills")) p.label = "No fills (at the ends of phrases and before sections)";
    if (p.flag && p.token.equals("--no-crashes")) p.label = "No crashes (where sections and phrases start)";
    if (p.flag && p.token.equals("--no-ghosts")) p.label = "No ghost notes (soft snares between the beats when busy)";
    if (p.flag && p.token.equals("--grid")) p.label = "On a steady grid (for editing): not following the player's small tempo drifts";
  }

  private static void knownSogniMusic(Param p) {
    if (p.flag && p.takesValue && p.token.equals("--outdir")) {
      // Browse puts the picked folder in the field; a name typed (Sogni) is a folder under Download, made when missing.
      p.dir = true;
      p.typed = true;
      p.label = "Output folder: the tracks, WAVs and zip go here (a name: a folder in Download, made when missing)";
      p.hint = "empty: Download / the program files folder; % codes: music%ddmmyy, run%n";
    }
    if (p.flag && p.takesValue && p.token.equals("--zip_outdir")) {
      // The zip's own folder: Browse puts the picked folder in the field; % codes can be added to it.
      p.dir = true;
      p.typed = true;
      p.label = "Zip folder: the zip (Zip ticked) goes here, the tracks stay in the output folder (a name: a folder in Download, made when missing)";
      p.hint = "empty: the output folder; % codes: zips%ddmmyy, run%n";
    }
    if (!p.flag && p.output) p.hint = "optional; sogni-<genre>-<run>.mp3; % codes: Song%n, Song%ddmmyy, Song-%g (its group, picked in its ready dialog; also %c, %t1)";
    // Instrument sessions: one at a time, or several (each a track) with Multi-instrument session.
    String[][] sessions = MusicExpect.SESSIONS;
    for (int i = 0; i < sessions.length; i++) {
      if (!p.flag || p.takesValue || !p.token.equals(sessions[i][0])) continue;
      p.label = new String[] {"Drums only", "Drums & bass only", "Drums & guitar only", "Drums, bass & guitar only", "Drums & piano only", "Drums & synth only", "Full band with vocals: drums, bass, guitars, synth and a singer (Lyrics sung)", "Piano only, no drums", "Synth only, no drums", "Bass only, no drums", "Guitar only, no drums"}[i] + " (instrument session)";
      List<String> others = new ArrayList<String>();
      for (String[] o : sessions) if (!o[0].equals(p.token)) others.add(o[0]);
      p.clears = others.toArray(new String[0]);
      p.clearsUnless = MusicExpect.MULTI;
    }
    if (p.flag && !p.takesValue && p.token.equals(MusicExpect.MULTI)) {
      p.label = "Multi-instrument session: each ticked session below is a track of its own (each a paid run)";
    }
    if (p.takesValue && p.token.equals("--duration")) {
      p.label = "Duration in seconds: 10 to 600";
      p.hint = "empty: 30; with Random: drawn for each track, 30 to 90";
    }
    if (p.takesValue && p.token.equals("--bpm")) p.hint = "empty: Pulsekit's tempo; with Random: one that suits each track's style";
    if (p.takesValue && p.token.equals("--keyscale")) p.hint = "e.g. C major, A minor (or C, Am); empty with Random: drawn for each track";
    if (p.takesValue && p.token.equals("--timesig")) p.hint = "2, 3, 4 or 6; empty with Random: drawn for each track (mostly 4)";
    if (p.takesValue && p.token.equals("--model")) p.hint = "turbo, sft or music3; a list (turbo,sft) compares them, or makes each Random track with each";
    if (p.takesValue && p.token.equals("--random")) {
      p.label = "Random styles: this many tracks, each a style from the list (each is a paid run)";
      p.hint = "e.g. 5; empty: one track (--genre)";
    }
    if (p.takesValue && p.token.equals("--styles")) {
      p.label = "Random styles from (| list)";
      p.hint = "empty: every Pulsekit style; e.g. Rock|Funk|Metal";
    }
    if (p.takesValue && p.token.equals("--seed")) {
      p.label = "Random seed (the same seed draws the same styles)";
      p.hint = "empty: a new draw each run";
    }
  }

  /** vst_render's Params tabs: what it plays, what it writes, the plugins, and the test's settings. */
  public static final String INPUT = "Input", OUTPUT = "Output", PLUGINS = "Plugins", SETTINGS = "Settings";
  public static final String FILES = PluginFiles.TAB;
  /** vst_render's cymbal model bench (--model_compare, --leave_one_out): its own tab, after the others. */
  public static final String MODEL = "Cymbal model";
  /** vst_render's hit model bench (--hit_bench: DrumMidi's kicks, snares and toms on the kits' tests). */
  public static final String HITS = "Hit model";
  /** The Sogni programs' Batch tab (Batch folder, group, usage warning, Chain, Batch prompt, Auto render). */
  public static final String BATCH = "Batch";
  /** Avatar_Randomizer's tabs. */
  public static final String RANDOM_CONFIG = "Config", RANDOM_RUN = "Run", RANDOM_CHARACTER = "Character";
  public static final String[] VST_TABS = {INPUT, OUTPUT, PLUGINS, BATCH, AnswerParts.TAB, AnswerParts.BG_TAB, SETTINGS, FILES, MODEL, HITS};

  /** A Sogni program's row's tab: Input (what it starts from), Output (where its files go), Batch, else Settings. */
  static String sogniTab(Param p) {
    String t = p.token;
    if (!p.flag) return p.output ? OUTPUT : INPUT;
    if (java.util.Arrays.asList("--prompt", "--image", "--image2", "--end_image", "--file", "--file2", "--system", "--input_dir", BatchInput.TOKEN, InputGroup.TOKEN, "--subfolders", "--max_files",
        "--skip_done", ChatFolder.STRICT, Persona.TOKEN, "--input_as", "--section", "--workflow", "--chat", "--run", "--continue").contains(t) || t.matches("--ref\\d+")) return INPUT;
    if (java.util.Arrays.asList("--output_dir", DownloadMove.SUB_PARAM, "--saveprompt", PromptKeep.SAVE_RUN, "--delete_from_sogni", MixerOut.FLAG, "--outdir", "--zip",
        "--zip_outdir", "--zip_delete").contains(t)) return OUTPUT;
    if (java.util.Arrays.asList(DownloadMove.BATCH_PARAM, DownloadMove.BATCH_GROUP, SogniUsage.WARN_PARAM, Chain.CHAIN, Chain.CHAIN_TO, Chain.BATCH_PROMPT, Chain.BATCH_TEXT,
        "--send_program", TextReady.SEND_GROUP_ON, "--send_group", WordLists.TOKEN, "--auto_render", "--silent_auto", AutoRender.AUTOSEND_IMAGE, AutoRender.AUTOSEND2, AutoRender.NO_RENDER, AutoRender.NR_ANSWER, AutoRender.NR_AVATAR, AutoRender.NR_BACKGROUND, AutoRender.NR_ACTION, AutoRender.NR_RANDOM, AutoRender.NR_TABLES, Chains.LIST, Chains.NAME, "--answer_tool", TextReady.AUTO_EXCLUDE, SogniUsage.STOP_PARAM).contains(t)) return BATCH;
    // The bg tab: the backgrounds' texts and renders.
    if (t.equals(AnswerParts.CREATE_BACKGROUNDS) || t.equals(AnswerParts.RENDER_BACKGROUNDS) || t.equals(AnswerParts.BACKGROUND_END_ON) || t.equals(AnswerParts.BACKGROUND_END) || t.equals(AnswerParts.PLACE_ONLY)
        || t.equals(AnswerParts.NO_INDOOR) || t.equals(AnswerParts.INTERESTING) || t.equals(AnswerParts.BACKGROUND_OUTDIR) || t.equals(AnswerParts.BACKGROUNDS_ONLY)) return AnswerParts.BG_TAB;
    if (t.equals(AnswerParts.CREATE_AVATARS) || t.equals(AnswerParts.RENDER_AVATARS) || t.equals(AnswerParts.KEEP_NUDITY) || t.equals(AnswerParts.AVATAR_BACKGROUND) || t.equals(AnswerParts.CREATE_ACTIONS) || t.equals(AnswerParts.PROCESS_ACTIONS) || t.equals(AnswerParts.NO_LORAS) || t.equals(AnswerParts.AVATAR_MODEL) || t.equals(AnswerParts.CLEAN_SKIN) || t.equals(AnswerParts.AVATAR_OUTDIR) || t.equals(AnswerParts.RANDOM_AVATAR) || t.equals(AnswerParts.RENDER_RANDOMS)) return AnswerParts.TAB;
    return SETTINGS;
  }

  /** DrumMidi's row's tab: Input (the song, a folder, the kit), Output (the MIDI and where it goes), else Settings. */
  static String drumMidiTab(Param p) {
    String t = p.token;
    if (!p.flag) return p.output ? OUTPUT : INPUT;
    if (java.util.Arrays.asList("--dir", "--kit", "--map").contains(t)) return INPUT;
    if (java.util.Arrays.asList("--zip", "--zip_outdir", "--zip_delete", "--outdir", MixerOut.FLAG, PromptKeep.SAVE_RUN).contains(t)) return OUTPUT;
    return SETTINGS;
  }
  /** The Cymbal model and Hit model tabs' button: the benches' unzipped files deleted (asked first). */
  public static final String DELETE_EXTRACTED = "Delete extracted files";
  public static final String DELETE_EXTRACTED_OFF = "On with Settings' Don't delete the benches' unzipped files (else each bench deletes them itself)";

  static String vstTab(Param p) {
    String t = p.token;
    if (!p.flag) return p.output ? OUTPUT : INPUT;
    // The plugins' files: Carla's project, DrumGizmo's kit and map, the saved settings.
    if (t.equals("--note_map") || t.equals("--carla") || t.equals("--drumgizmo") || t.equals("--midimap") || t.equals("--state") || t.equals("--effect_state")) return FILES;
    if (t.equals("--hit_bench") || t.equals("--hit_bench_when")) return SETTINGS;
    if (t.startsWith("--hit_")) return HITS;
    if (t.equals("--bench_dir") || t.equals("--bench_unzip") || t.equals("--bench_skip") || t.startsWith("--model_") || t.equals("--leave_one_out") || t.startsWith("--loo_") || t.startsWith("--new_") || t.equals("--bench_work")) return MODEL;
    if (t.equals("--wav") || t.startsWith("--dir") || t.equals("--recursive") || t.startsWith("--bpm") || t.equals("--skip_existing")) return INPUT;
    if (t.equals("--outdir") || t.equals("--rate") || t.equals("--tail") || t.equals("--volume") || t.equals("--bits") || t.equals("--mp3")
        || t.equals("--keep_wav") || t.startsWith("--zip") || t.startsWith("--results_")) return OUTPUT;
    if (t.startsWith("--plugin") || t.equals("--padset") || t.equals("--vary") || t.equals("--max_wait") || t.equals("--wait_rounds") || t.equals("--parts") || t.equals("--carla") || t.startsWith("--clap") || t.equals("--drumgizmo") || t.equals("--midimap") || t.equals("--state")
        || t.startsWith("--effect") || t.startsWith("--kit_name") || t.equals("--edit") || t.equals("--check") || t.equals("--scan")) return PLUGINS;
    return SETTINGS;
  }

  /**
   * Whether the row is shown (showWhen) with the rows' values now: `valueOf` gives a row's value by its
   * index ("on" for a ticked switch, "" for one not ticked).
   */
  public static boolean shown(Param p, List<Param> ps, java.util.function.IntFunction<String> valueOf) {
    if (p.showWhen == null) return true;
    for (String clause : p.showWhen.split("&")) {
      String token = clause, want = null;
      int eq = clause.indexOf('=');
      if (eq >= 0) {
        token = clause.substring(0, eq);
        want = clause.substring(eq + 1);
      }
      int at = -1;
      for (int i = 0; i < ps.size(); i++) if (ps.get(i).token.equals(token)) at = i;
      if (at < 0) return false;
      String v = valueOf.apply(at);
      v = v == null ? "" : v.trim();
      if (want == null) {
        if (v.length() == 0 || !DrumMidiArgs.on(v) && !ps.get(at).takesValue) return false;
      } else if (!java.util.Arrays.asList(want.split("\\|", -1)).contains(v)) {
        return false;
      }
    }
    return true;
  }

  /** A list file's names (one a line, or comma-separated; # comments and empty lines left out) as a row's value: "A, B". */
  public static String importedList(String text) {
    List<String> out = new ArrayList<String>();
    for (String line : (text == null ? "" : text).split("\r?\n")) {
      int hash = line.indexOf('#');
      if (hash >= 0) line = line.substring(0, hash);
      for (String part : line.split(",")) if (part.trim().length() > 0) out.add(part.trim());
    }
    return String.join(", ", out);
  }

  /** The tabs the rows are on, in order (none: the page has no tabs). */
  public static List<String> tabs(List<Param> ps) {
    List<String> out = new ArrayList<String>();
    // (Avatar_Randomizer's: Input, Config, Run, Output.)
    String[] order = VST_TABS;
    for (Param p : ps) if (RANDOM_CONFIG.equals(p.tab)) order = new String[] {INPUT, RANDOM_CONFIG, RANDOM_CHARACTER, RANDOM_RUN, OUTPUT};
    for (Param p : ps) if (LORA_DATASET.equals(p.tab)) order = new String[] {LORA_DATASET, LORA_TRAINING, LORA_SETUP};
    for (String t : order) for (Param p : ps) if (t.equals(p.tab) && !out.contains(t)) out.add(t);
    for (Param p : ps) if (p.tab != null && !out.contains(p.tab)) out.add(p.tab);
    return out;
  }

  /** The plugin rows' tokens (--plugin to --plugin4) in order: where a favourite or recent plugin can go. */
  public static List<String> pluginRows(List<Param> ps) {
    List<String> out = new ArrayList<String>();
    for (Param p : ps) if (p.plugin && p.token.matches("--plugin\\d?")) out.add(p.token);
    return out;
  }

  /** The rows a listed plugin can be used as ({token, label}): Plugin 1 to 4, CLAP plugin, Effect plugin. */
  public static List<String[]> useTargets(List<Param> ps) {
    List<String[]> out = new ArrayList<String[]>();
    for (String t : pluginRows(ps)) out.add(new String[] {t, "Plugin " + (t.length() == "--plugin".length() ? "1" : t.substring("--plugin".length()))});
    for (Param p : ps) if (p.plugin && p.token.equals("--clap")) out.add(new String[] {p.token, "CLAP plugin"});
    for (Param p : ps) if (p.plugin && p.token.equals("--effect")) out.add(new String[] {p.token, "Effect plugin"});
    return out;
  }

  /** "Use as plugin 2" for --plugin2 (--plugin: "Use as plugin 1"); "Use as CLAP plugin", "Use as effect plugin". */
  public static String useAs(String token) {
    if (token.equals("--clap")) return "Use as CLAP plugin";
    if (token.equals("--effect")) return "Use as effect plugin";
    String n = token.substring("--plugin".length());
    return "Use as plugin " + (n.length() == 0 ? "1" : n);
  }

  private static void knownVstRender(Param p) {
    if (!p.flag && p.output) {
      p.label = "Output WAV name";
      p.hint = "optional; <song>-<plugin>.wav";
    } else if (!p.flag && p.isFile()) {
      p.label = "MIDI file";
      p.hint = "a .mid; every channel is played";
      p.refs = true;
    } else if (p.token.equals("--plugin")) {
      p.label = "Plugin (VST2 .dll / VST3 .vst3) or SoundFont (.sf2 / .sfz)";
      p.ext = "any";
      p.plugin = true;
    } else if (p.token.equals("--plugin2") || p.token.equals("--plugin3") || p.token.equals("--plugin4")) {
      p.label = ordinal(p.token) + " plugin: the whole run again with it (its own WAVs, report and zip)";
      p.hint = "empty: only the plugin above; plays with its last Edit settings";
      p.ext = "any";
      p.plugin = true;
    } else if (p.token.equals("--carla")) {
      p.label = "Carla project (.carxp): its LV2, VST or bridged plugins play it (no Windows needed on Linux)";
      p.hint = "set the kit up in Carla and save the project; the plugin above can stay empty";
      p.ext = "any";
    } else if (p.token.equals("--clap")) {
      p.label = "CLAP plugin (.clap): Carla's rack plays it (Carla 2.6 or newer)";
      p.hint = "the plugin above can stay empty; Edit opens the rack with it";
      p.ext = "any";
      p.plugin = true;
    } else if (p.token.equals("--clap_id")) {
      p.label = "Plugin id: a .clap's plugin, or an LV2 bundle's (x42 AVL Drumkits: its kit, \"Red Zeppelin\"; Test lists them)";
      p.hint = "empty: the file's first plugin";
    } else if (p.token.equals("--drumgizmo")) {
      p.label = "DrumGizmo kit (its drumkit .xml): DrumGizmo plays it, no plugin needed (Linux)";
      p.hint = "free kits at drumgizmo.org; the plugin above stays empty";
      p.ext = "any";
    } else if (p.token.equals("--midimap")) {
      p.label = "DrumGizmo MIDI map (.xml)";
      p.hint = "empty: the kit folder's Midimap*.xml";
      p.ext = "any";
    } else if (p.token.equals("--state")) {
      p.label = "Plugin settings (from Edit, .fxp, .vstpreset)";
      p.hint = "empty: the settings last saved with Edit";
      p.ext = "any";
    } else if (p.token.equals("--wav")) {
      p.label = "WAV to play through the plugin (an effect) instead of MIDI";
    } else if (p.token.equals("--effect")) {
      p.label = "Effect after the plugin (amp, reverb)";
      p.ext = "any";
      p.plugin = true;
    } else if (p.token.equals("--effect_state")) {
      p.label = "Effect settings";
      p.hint = "empty: the settings last saved with Edit";
      p.ext = "any";
    } else if (p.token.equals("--rate")) {
      p.label = "Sample rate";
      p.hint = "44100";
      p.choices = new String[] {"44100 Hz (default)", "48000 Hz"};
      p.choiceValues = new String[] {"44100", "48000"};
    } else if (p.token.equals("--tail")) {
      p.label = "Tail (seconds after the last note)";
      p.hint = "2";
    } else if (p.token.equals("--volume")) {
      p.label = "Volume (percent)";
      p.hint = "100; a mix that would clip is turned down to fit";
    } else if (p.token.equals("--bits")) {
      p.label = "Bits";
      p.hint = "16";
      p.choices = new String[] {"16-bit (default)", "24-bit"};
      p.choiceValues = new String[] {"16", "24"};
    } else if (p.token.equals("--edit")) {
      p.label = "Edit: open the plugin's window first (load a kit, close it: the settings are saved)";
    } else if (p.token.equals("--scan")) {
      p.label = "List the installed plugins (then stop)";
    } else if (p.token.equals("--check")) {
      p.label = "Check only: a test beat through each plugin (does it play with its settings?), its WAV written";
    } else if (p.token.equals("--dir")) {
      p.dir = true;
      p.label = "Render every MIDI in this folder (instead of one)";
      p.hint = "empty: the MIDI file above";
    } else if (p.token.equals("--dir2")) {
      p.dir = true;
      p.label = "A second folder rendered in the same run (fills here, patterns there)";
      p.hint = "empty: only the folder above; in the WAVs' folder each goes under its own name";
    } else if (p.token.equals("--bpm_from_name")) {
      p.label = "Tempo from the name: a MIDI with no tempo of its own plays at the number in its file or folder name";
    } else if (p.token.equals("--recursive")) {
      p.label = "Its subfolders too";
    } else if (p.token.equals("--outdir")) {
      p.dir = true;
      p.label = "Folder for the WAVs";
      p.hint = "empty: beside each MIDI";
    } else if (p.token.equals("--skip_existing")) {
      p.label = "Skip what is already made: WAVs (and DrumMidi's MIDI) from a run that was stopped";
    } else if (p.token.equals("--test")) {
      p.label = "Test: DrumMidi on each WAV, its hits against the MIDI (report vst-test-<plugin>.txt)";
    } else if (p.token.equals("--no-toms")) {
      p.label = "No toms in the test (DrumMidi writes none, the report leaves them out)";
    } else if (p.token.equals("--snare-leak")) {
      p.label = "Snare leak in the test: DrumMidi leaves out hats a bright snare makes (fewer false hats, a few real ones lost)";
    } else if (p.token.equals("--faded-opens")) {
      p.label = "Faded opens in the test: DrumMidi writes open hats that fade like closed ones as closed (more closed hats right, some open ones lost)";
    } else if (p.token.equals("--no-kit")) {
      p.label = "No kit profile in the test (else the test beat's kick and toms, played alone, teach DrumMidi this kit: vst-kit-<plugin>.kit)";
    } else if (p.token.equals("--results_no_beats")) {
      p.label = "Test results zip without the test beats (they stay on disk beside it): a smaller zip to sync";
    } else if (p.token.equals("--results_no_hits")) {
      p.label = "Test results zip without the hits folders (the test beats' hits for the drum sound library, most of its size; they stay on disk)";
    } else if (p.token.equals("--no-cymbal-check")) {
      p.label = "No cymbal check in the test (else each crash and ride, and each hat of map.txt's hats line, is struck alone and with a kick after the test beat, and the report says what DrumMidi wrote)";
    } else if (p.token.equals("--compare_kits")) {
      p.label = "Compare kit profiles in the test: DrumMidi again with none, Pulsekit's reference and each earlier kit's vst-kit-*.kit (slower)";
    } else if (p.token.equals("--map")) {
      p.label = "Test: notes the plugin plays differently (45=46,41=none), or a text file of them ([plugin name] sections: one file for every plugin)";
      p.hint = "drum-kits.txt (Pulsekit's: Anarchy, Riot, KVLT, Artillery), pairs such as 45=46,41=none, or a file; empty: drum-kits.txt's section for the plugin, if it has one";
    } else if (p.token.equals("--parts")) {
      p.label = "Parts: the drums split between the plugin rows, played in one run and mixed into one WAV (kick=2: the kick by plugin 2)";
      p.hint = "kick=2,snare=1,toms=1,cymbals=3 (also hats); the notes not named: plugin 1; empty: each plugin its own run";
    } else if (p.token.equals("--max_wait")) {
      p.label = "Maximum plugin wait (seconds): how long a test waits for a plugin's silent notes (a kit still loading), when the longest Stop timer time is shorter";
      p.hint = "empty or 0: the longest Stop timer time; less than it: that time";
    } else if (p.token.equals("--wait_rounds")) {
      p.label = "Wait rounds: when notes are still silent after the whole wait, it is waited again, up to this many rounds in all (a virus scan or an update slowing the computer as a kit loads)";
      p.hint = "empty or 0: one round";
    } else if (p.token.equals("--vary")) {
      p.label = "Vary each hit of a Pads set or SoundFont: level, pitch and brightness a little different every hit, as a drummer's (0 none, 50 light, 100 the most)";
      p.hint = "empty: none";
    } else if (p.token.equals("--padset")) {
      // The Pads tab's drum sets: the one picked is written as a SoundFont and played after the plugins.
      p.label = "Pads set: one of the Pads tab's drum sets, played after the plugins (its own WAVs, test and zips, as one more plugin)";
      p.dropdown = true;
      List<String> sets = DrumSetStore.names();
      p.choices = new String[sets.size() + 1];
      p.choiceValues = new String[sets.size() + 1];
      p.choices[0] = "Off";
      p.choiceValues[0] = "";
      for (int i = 0; i < sets.size(); i++) {
        p.choices[i + 1] = sets.get(i);
        p.choiceValues[i + 1] = sets.get(i);
      }
    } else if (p.token.equals("--chokes")) {
      p.label = "Chokes: the plugin's choke notes (a cymbal = its choked one, or =at: the plugin chokes by aftertouch); Test plays them alone after the test beat and says what DrumMidi wrote there";
      p.hint = "x42 AVL Drumkits: 49=50,51=52,57=58; aftertouch: at (or 49=at,51=at); empty: none";
    } else if (p.token.equals("--note_map")) {
      p.label = "Note map: the MIDI's notes sent to the plugin's pads (36=48: the kick on its pad 48; 41=none), or a text file of them ([plugin name] sections)";
      p.hint = "empty: map.txt below (Edit), its lines for the plugin; pairs such as 36=48,38=50 or a file";
    } else if (p.token.equals("--no-map")) {
      p.label = "Test with no map (else, with --map empty, drum-kits.txt's section for the plugin is used when it has one)";
    } else if (p.token.equals("--map2") || p.token.equals("--map3") || p.token.equals("--map4")) {
      p.label = "Test: the " + ordinal(p.token).toLowerCase(java.util.Locale.ROOT) + " plugin's own notes map";
      p.hint = "empty: the map above is its map too";
    } else if (p.token.equals("--kit_name")) {
      p.label = "Kit loaded in the plugin (KVLT: Finnish Metal 2000): in the files' names and the report";
      p.hint = "empty: the plugin's name only";
    } else if (p.token.equals("--kit_name2") || p.token.equals("--kit_name3") || p.token.equals("--kit_name4")) {
      p.label = "Kit loaded in the " + ordinal(p.token).toLowerCase(java.util.Locale.ROOT) + " plugin";
      p.hint = "empty: its name only";
    } else if (p.token.equals("--mp3")) {
      p.label = "MP3s instead of WAVs (after the test): the WAVs are made MP3s at this bitrate and deleted";
      p.hint = "empty: WAVs; 192 is about a seventh of the WAV";
      p.choices = new String[] {"WAV only (default)", "128 kbps", "192 kbps", "256 kbps", "320 kbps"};
      p.choiceValues = new String[] {"", "128", "192", "256", "320"};
    } else if (p.token.equals("--keep_wav")) {
      p.label = "Keep the WAVs too (with MP3s)";
    } else if (p.token.equals("--zip")) {
      p.label = "Zip: the MIDI files, the WAVs (and the test's MIDI files and report) in one zip";
    } else if (p.token.equals("--zip_mb")) {
      p.label = "Several zips of at most this many MB (zips without the box above)";
      p.hint = "30 for a 30 MB chat limit; empty: one zip";
    } else if (p.token.equals("--zip_nowav")) {
      p.label = "Zip without the WAVs (the MIDI files and the report are small; zips without the Zip box)";
    } else if (p.token.equals("--bench_dir")) {
      p.dir = true;
      p.typed = true;
      p.several = true;
      p.label = "Input folders: the tests' zips (vst-render-*.zip), their subfolders too (the folders that hold the runs' folders, such as Claude/Samples); several separated by ; (Browse adds one)";
      p.hint = "empty: the Input tab's folder; J:\\TEST; D:\\Claude\\Samples";
    } else if (p.token.equals("--bench_unzip")) {
      p.dir = true;
      p.label = "Unzip folder: the kits' zips unpacked here (a drive with room, not the zips' cloud drive); each kit's renders deleted once DrumMidi's results are kept";
      p.hint = "empty: the kits folder in the bench's folder (below)";
    } else if (p.token.equals("--bench_skip")) {
      p.label = "Kits left out (a bad run, another plugin's test): parts of their zips' names, comma-separated; a run's date and time (20261121-135203) leaves only that run out, the kit's newest other run counts; the summary's kits.txt lists the kits found";
      p.hint = "Riot Default kit, Cardinal, 20261121-135203; empty: every kit found (each kit's newest run)";
      p.importList = true;
    } else if (p.token.equals("--hit_dir")) {
      p.dir = true;
      p.typed = true;
      p.several = true;
      p.label = "Input folders (Run separately): the tests' zips (vst-render-*.zip), their subfolders too; several separated by ; (Browse adds one; Run last reads the zips the run makes)";
      p.hint = "a folder, or several: J:\\TEST; D:\\Claude\\Samples";
    } else if (p.token.equals("--hit_unzip")) {
      p.dir = true;
      p.label = "Unzip folder: the kits' zips unpacked here (a drive with room, not the zips' cloud drive)";
      p.hint = "empty: hit-bench/kits in the output folder";
    } else if (p.token.equals("--hit_zip_outdir")) {
      p.dir = true;
      p.typed = true;
      p.label = "Zip folder: the bench's zip and the hit-model file copied into this folder";
      p.hint = "empty: they stay in the output folder (Run last: the run's zip folder); % codes: %ddmmyyyy, run-%n (the next free number)";
    } else if (p.token.equals("--hit_bench")) {
      p.label = "Hit model bench: DrumMidi on the kits' tests (vst-render zips) with its rules alone and with its hit model, kicks, snares and toms; the Hit model tab's parts (off: not run)";
    } else if (p.token.equals("--hit_bench_when")) {
      p.label = "Hit model bench: when";
      p.dropdown = true;
      p.showWhen = "--hit_bench";
      p.choices = new String[] {"Run separately: the tests' zips in the Hit model tab's input folder (no plugin played)",
          "Run last: after the run's renders and tests (and the cymbal model comparison, when it runs last too), on the tests' zips the run made"};
      p.choiceValues = new String[] {"", "last"};
    } else if (p.token.equals("--bench_keep")) {
      p.label = "Don't delete the benches' unzipped files automatically (a bench run again does not unpack the kits' zips again; the Cymbal model and Hit model tabs' Delete extracted files deletes them)";
    } else if (p.token.equals("--hit_band")) {
      p.label = "Band mixes too: each kit's songs also with a band over them (bass and guitar, piano, synth or clean guitar, as loud as the drums), learned from too, so the hit model learns drums under other instruments (DrumMidi runs twice as long)";
    } else if (p.token.equals("--hit_loo")) {
      p.label = "Leave one out: each kit told by a model learned from the other plugins' kits, and a model learned from all of them (hit-model-<date>.txt in the output folder; Settings: Hit model bench on)";
    } else if (p.token.equals("--hit_model_file")) {
      p.label = "Hit model file: DrumMidi uses it in place of its own hit model, in the tests and the bench (a hit-model-<date>.txt the bench learned)";
      p.hint = "empty: DrumMidi's own hit model";
      p.ext = "txt";
    } else if (p.token.equals("--cymbal_bench")) {
      p.label = "Cymbal model comparison: the Cymbal model tab's Compare and Leave one out (off: not run)";
    } else if (p.token.equals("--cymbal_bench_when")) {
      p.label = "Cymbal model comparison: when";
      p.dropdown = true;
      p.showWhen = "--cymbal_bench";
      p.choices = new String[] {"Run separately (no plugin played)", "Run last, after the run's renders and tests"};
      p.choiceValues = new String[] {"", "last"};
    } else if (p.token.equals("--model_compare")) {
      p.label = "Compare two cymbal models on the kits' tests; its zip goes into the output folder (Settings: Cymbal model comparison on)";
    } else if (p.token.equals("--model_a") || p.token.equals("--model_b")) {
      boolean a = p.token.equals("--model_a");
      p.label = a ? "Model A" : "Model B";
      p.dropdown = true;
      p.showWhen = "--model_compare";
      p.choices = a ? new String[] {"DrumMidi's own model (built-in)", "No model", "Learned from every kit found", "Learned from the kits before the new ones", "Learned from the first N kits tested\u2026"}
          : new String[] {"Learned from every kit found", "DrumMidi's own model (built-in)", "No model", "Learned from the kits before the new ones", "Learned from the first N kits tested\u2026"};
      p.choiceValues = a ? new String[] {"", "none", "all", "older", "kits"} : new String[] {"", "builtin", "none", "older", "kits"};
    } else if (p.token.equals("--model_a_kits") || p.token.equals("--model_b_kits")) {
      String row = p.token.substring(0, p.token.length() - "_kits".length());
      p.label = (row.equals("--model_a") ? "Model A" : "Model B") + ": how many kits (the first ones tested)";
      p.hint = "30";
      p.showWhen = "--model_compare&" + row + "=kits";
    } else if (p.token.equals("--leave_one_out")) {
      p.label = "Leave one out: each kit scored with a model learned from the other kits (it never saw the kit); its own zip into the output folder";
    } else if (p.token.equals("--loo_kits")) {
      p.label = "Leave one out: the kits";
      p.dropdown = true;
      p.showWhen = "--leave_one_out";
      p.choices = new String[] {"The new kits", "Every kit found", "Kits named\u2026"};
      p.choiceValues = new String[] {"", "all", "named"};
    } else if (p.token.equals("--loo_names")) {
      p.label = "Leave one out: parts of the kits' names";
      p.hint = "Bucket, Garage";
      p.showWhen = "--leave_one_out&--loo_kits=named";
    } else if (p.token.equals("--new_kits")) {
      p.label = "Kits counted as new (their totals apart; Leave one out's new kits)";
      p.dropdown = true;
      p.choices = new String[] {"The newest run's kits (its folder)", "The newest N runs' kits\u2026", "Kits named\u2026", "None"};
      p.choiceValues = new String[] {"", "runs", "named", "none"};
    } else if (p.token.equals("--new_runs")) {
      p.label = "Kits counted as new: how many of the newest runs";
      p.hint = "2";
      p.showWhen = "--new_kits=runs";
    } else if (p.token.equals("--new_names")) {
      p.label = "Kits counted as new: parts of their names";
      p.hint = "Bucket, Garage";
      p.showWhen = "--new_kits=named";
    } else if (p.token.equals("--bench_work")) {
      p.dir = true;
      p.label = "Where the bench keeps the kits unpacked and DrumMidi's results (the next bench only runs DrumMidi on new kits)";
      p.hint = "empty: cymbal-bench in the output folder";
    } else if (p.token.equals("--zip_outdir")) {
      p.dir = true;
      p.typed = true;
      p.label = "Copy the run's zips (and the test results zip) into this folder too";
      p.hint = "empty: the zips stay beside the WAVs; % codes: %ddmmyyyy, run-%n (the next free number)";
    }
  }

  /** Midi2HydroPattern's labels: the MIDI pattern or a folder of them, Hydrogen's category, name and kit. */
  private static void knownMidi2Hydro(Param p) {
    if (!p.flag && p.output) {
      p.label = "Output pattern name";
      p.hint = "optional; <input>.h2pattern";
    } else if (!p.flag && p.isFile()) {
      p.label = "MIDI pattern";
      p.hint = "a General MIDI drum .mid (or give a folder below)";
      p.refs = true;
    } else if (p.token.equals("--category")) {
      p.label = "Category in Hydrogen";
      p.hint = "Uncategorized; with subfolders, each one's name";
    } else if (p.token.equals("--name")) {
      p.label = "Pattern name in Hydrogen";
      p.hint = "the file's name";
    } else if (p.token.equals("--kit")) {
      p.label = "Drum kit";
      p.choices = new String[] {"GMkit (default: instrument = note - 36)", "GMRockKit"};
      p.choiceValues = new String[] {"GMkit", "GMRockKit"};
    } else if (p.token.equals("--dir")) {
      p.dir = true;
      p.label = "Folder of MIDI files (all of them at once)";
      p.hint = "every .mid in it, each to its own .h2pattern";
    } else if (p.token.equals("--recursive")) {
      p.label = "Its subfolders too";
    } else if (p.token.equals("--outdir")) {
      p.dir = true;
      p.label = "Output folder";
      p.hint = "next to each MIDI file; on the phone: Download";
    }
  }

  /** Wav2Mp3's labels: the output, the bitrate and stereo mode as choices, and the ID3 tags. */
  private static void knownWav2Mp3(Param p) {
    if (!p.flag && p.output) {
      p.label = "Output MP3 name";
      p.hint = "optional; <input>.mp3";
    } else if (!p.flag && p.isFile()) {
      p.label = "WAV to turn into MP3";
      p.hint = "8, 16, 24 or 32-bit, or float; mono or stereo";
    } else if (p.token.equals("--bitrate")) {
      p.label = "Bitrate";
      p.hint = "192 kbps (default)";
      p.choices = new String[] {"32 kbps", "64 kbps", "96 kbps", "128 kbps", "160 kbps", "192 kbps (default)", "224 kbps", "256 kbps", "320 kbps (best)"};
      p.choiceValues = new String[] {"32", "64", "96", "128", "160", "192", "224", "256", "320"};
    } else if (p.token.equals("--mode")) {
      p.label = "Stereo mode";
      p.hint = "joint (default)";
      p.choices = new String[] {"joint stereo (default: mid/side where it helps)", "stereo (left and right apart)", "mono (a stereo WAV is mixed down)"};
      p.choiceValues = new String[] {"joint", "stereo", "mono"};
    } else if (p.token.equals("--title")) {
      p.label = "Title (ID3 tag)";
      p.hint = "optional";
    } else if (p.token.equals("--artist")) {
      p.label = "Artist (ID3 tag)";
      p.hint = "optional";
    } else if (p.token.equals("--album")) {
      p.label = "Album (ID3 tag)";
      p.hint = "optional";
    }
  }


  /** Avatar_Randomizer's rows: where the texts come from (Input), the properties (Config), how many (Run), where they go (Output). */
  private static void knownRandomizer(Param p) {
    String t = p.token;
    if (t.equals("--mode")) {
      p.tab = INPUT;
      p.label = "Mode: how the picture is framed, one of the Framing table's groups (Utils > Framing Collections: Full body, Portrait and your own; answers' framing sentences go into Unsorted framings), or a random one each avatar";
      p.dropdown = true;
      List<String> fg = AvatarGroups.framingGroups();
      List<String> ch = new ArrayList<String>(), va = new ArrayList<String>();
      ch.add("Full body");
      va.add("");
      ch.add("Random framing");
      va.add("random");
      for (String g : fg) if (!g.equalsIgnoreCase("Full body")) {
        ch.add(g);
        va.add(g);
      }
      if (fg.isEmpty()) {
        ch.add("Portrait");
        va.add("Portrait");
      }
      p.choices = ch.toArray(new String[0]);
      p.choiceValues = va.toArray(new String[0]);
    } else if (t.equals("--camera_direction")) {
      p.tab = INPUT;
      p.label = "Camera direction: where the camera is around her (in the Framing section, and asked of Sogni when Sogni writes them)";
      p.dropdown = true;
      p.choices = CAMERA_DIRECTIONS;
      p.choiceValues = CAMERA_DIRECTION_VALUES;
    } else if (t.equals("--camera_zoom")) {
      p.tab = INPUT;
      p.label = "Camera zoom: how far the camera is zoomed (wide, normal, close, tight, telephoto), with the camera's direction and height";
      p.dropdown = true;
      p.choices = CAMERA_ZOOMS;
      p.choiceValues = CAMERA_ZOOM_VALUES;
    } else if (t.equals("--camera_height")) {
      p.tab = INPUT;
      p.label = "Camera height: from above, below or her eye level";
      p.dropdown = true;
      p.choices = CAMERA_HEIGHTS;
      p.choiceValues = CAMERA_HEIGHT_VALUES;
    } else if (t.equals("--camera_pov")) {
      p.tab = INPUT;
      p.label = "POV: the picture as seen through the viewer's own eyes, close to her, she looks into the camera";
    } else if (t.equals("--film_script")) {
      p.tab = INPUT;
      p.label = "Additional film script: Sogni also writes a short video scene script for each character (its role in Config\u2026), kept in the Film scripts table (Utils > Film Script Collections), not in the avatar";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--film_config")) {
      p.tab = INPUT;
      p.label = "Film script's Config: who writes it (Role) and how long the scene is";
      p.hint = "random|10s|";
      p.filmWindow = true;
      p.showWhen = "--film_script";
    } else if (t.equals("--posture")) {
      p.tab = INPUT;
      p.label = "Posture: her posture or pose (Posture\u2026 opens the list; Custom: your own), in the Framing section and asked of Sogni when Sogni writes them";
      p.hint = "not said";
      p.postureWindow = true;
    } else if (t.equals("--sogni_writes")) {
      p.tab = INPUT;
      p.label = "Sogni writes them: Sogni's chat invents each character at random (Character, Action and Background, precisely) instead of mixing the groups' texts; SogniChat then asks Sogni them in one run (Count: how many), and its answers are sorted as SogniChat's are (its Params: model, word lists, groups, Avatars tab)";
    } else if (t.equals("--sogni_age")) {
      p.tab = INPUT;
      p.label = "Age range: each character's age picked evenly between these (left to Sogni, nearly all were 57 or 58)";
      p.hint = "19-50 (default); e.g. 20-30, or 25 for all";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--sogni_add_after")) {
      p.tab = INPUT;
      p.label = "Add after: Custom action and Additional text not given to Sogni, but added to its answer once it is back (the custom action at the end of its Action section, the additional text last). Unticked: they are in the request";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--sogni_add_after_what")) {
      p.tab = INPUT;
      p.label = "Add after what: both, Custom action only or Additional text only (the other is in the request)";
      p.dropdown = true;
      p.choices = new String[] {"Both", "Custom action", "Additional text"};
      p.choiceValues = new String[] {"both", "action", "extra"};
      p.showWhen = "--sogni_add_after";
    } else if (t.equals("--sogni_ethnicity")) {
      p.tab = INPUT;
      p.label = "Ethnicity: picked for each character (left to Sogni, nine in ten were Asian). Random: from Ethnicity mix (Character tab; with Random ethnicity unticked, each as likely)";
      p.dropdown = true;
      p.choices = new String[] {"Random (Ethnicity mix)", "Sogni chooses", "East Asian", "Southeast Asian", "South Asian", "Middle Eastern", "Black", "Latina", "White European", "Nordic", "Indigenous", "Pacific Islander", "Mixed-race"};
      p.choiceValues = new String[] {"", "sogni", "East Asian", "Southeast Asian", "South Asian", "Middle Eastern", "Black", "Latina", "White European", "Nordic", "Indigenous", "Pacific Islander", "mixed-race"};
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--pk_chooses")) {
      p.tab = INPUT;
      p.label = "Pulsekit chooses ethnicity and hair: picked here for each character and told to Sogni: the ethnicity (as above, from Ethnicity mix when it says Sogni chooses), the hair colour (from Hair colour mix, dark ones only with Fit ethnicity for an ethnicity other than White European or Nordic), the hair's length and style (long and wavy, chin-length in a bob...), her body type (slim, athletic, curvy, petite...), her skin tone (for White European and Nordic how tanned she is, for the others their own tones), her eye colour, and her lip colour and eyeshadow (natural lips and none with Makeup No makeup or Natural), her nails (length, shape, manicure and polish colour), and her rings, bracelet, earrings and necklace";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--random_glasses")) {
      p.tab = INPUT;
      p.label = "Random glasses: some characters wear glasses (Glasses chance below; wire-framed, cat-eye, tortoiseshell, rimless...), told to Sogni";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--glasses_chance")) {
      p.tab = INPUT;
      p.label = "Glasses chance: how many in a hundred wear them";
      p.hint = "25";
      p.showWhen = "--random_glasses";
    } else if (t.equals("--sunglasses")) {
      p.tab = INPUT;
      p.label = "Sunglasses too: some of the pairs sunglasses (aviators, oversized, cat-eye, pushed up on her head...)";
      p.showWhen = "--random_glasses";
    } else if (t.equals("--hair_length")) {
      p.tab = INPUT;
      p.label = "Hair length (Pulsekit chooses): Random (one that goes with the hairstyle), Sogni chooses, or one";
      p.dropdown = true;
      p.choices = new String[] {"Random", "Sogni chooses", "Very short", "Short", "Chin-length", "Shoulder-length", "Mid-back length", "Long", "Very long"};
      p.choiceValues = new String[] {"", "sogni", "very short", "short", "chin-length", "shoulder-length", "mid-back length", "long", "very long"};
      p.showWhen = "--pk_chooses";
    } else if (t.equals("--hair_style")) {
      p.tab = INPUT;
      p.label = "Hairstyle (Pulsekit chooses): Random (one that goes with the length), Sogni chooses, or one";
      p.dropdown = true;
      p.choices = new String[] {"Random", "Sogni chooses", "Straight and loose", "Wavy", "Curly", "Loose beach waves", "High ponytail", "Low ponytail", "Messy bun", "Sleek high bun",
          "Single braid", "Two braids", "Pixie cut", "Bob", "Layered", "Side-swept", "Elegant updo", "Half up, half down"};
      p.choiceValues = new String[] {"", "sogni", "straight and loose", "wavy", "curly", "in loose beach waves", "in a high ponytail", "in a low ponytail", "in a messy bun",
          "in a sleek high bun", "in a single braid", "in two braids", "in a pixie cut", "in a bob", "layered", "side-swept", "in an elegant updo", "half up, half down"};
      p.showWhen = "--pk_chooses";
    } else if (t.equals("--expression")) {
      p.tab = INPUT;
      p.label = "Expression: her facial expression and emotion, Sogni chooses (not said), Random, one of the list, or Custom (your own words below)";
      p.dropdown = true;
      p.choices = new String[] {"Sogni chooses", "Random", "Smiling", "Laughing", "Soft smile", "Serious", "Confident", "Seductive", "Flirty", "Playful", "Shy", "Surprised", "Pensive", "Dreamy", "Calm", "Sad", "Angry", "Excited", "Ecstatic", "Mischievous", "Determined", "Nervous", "Bored", "Tired", "Custom"};
      p.choiceValues = new String[] {"", "random", "smiling", "laughing", "soft smile", "serious", "confident", "seductive", "flirty", "playful", "shy", "surprised", "pensive", "dreamy", "calm", "sad", "angry", "excited", "ecstatic", "mischievous", "determined", "nervous", "bored", "tired", "custom"};
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--expression_text")) {
      p.tab = INPUT;
      p.label = "Custom expression: your own words, used when Expression is Custom";
      p.hint = "e.g. biting her lip with a sly smile";
      p.showWhen = "--expression";
    } else if (t.equals("--blend_other")) {
      p.tab = INPUT;
      p.label = "Blend with other: a picture (or a video's first frame) sent with each request; Sogni describes the person in it and blends her with the character";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--blend_file")) {
      p.tab = INPUT;
      p.label = "Picture or video to blend with (a video: its first frame)";
      p.ext = "any";
      p.refs = true;
      p.showWhen = "--blend_other";
    } else if (t.equals("--render_character")) {
      p.tab = INPUT;
      p.label = "Auto render separate character: each avatar's character (its Character section alone; a blended avatar's blended character) rendered too, after the avatar";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--blend_mix")) {
      p.tab = INPUT;
      p.label = "Blend: how much of the pictured person";
      p.dropdown = true;
      p.choices = new String[] {"Even (half of each)", "Light (a touch of her)", "Strong (mostly her)"};
      p.choiceValues = new String[] {"even", "light", "strong"};
      p.showWhen = "--blend_other";
    } else if (t.equals("--makeup")) {
      p.tab = INPUT;
      p.label = "Makeup: Sogni chooses (not said), Random, or one, from no makeup to strong full glam (in between: natural, light, soft glam...; styles: smoky eye, red lip, winged liner, pin-up, K-beauty, gothic, festival...)";
      p.dropdown = true;
      p.choices = new String[] {"Sogni chooses", "Random", "No makeup", "Natural, barely there", "Light everyday", "Dewy glow", "Matte", "Sun-kissed bronze", "Soft glam", "Classic red lip", "Winged eyeliner", "Smoky eye", "Retro pin-up", "K-beauty", "Gothic dark", "Colourful festival", "Editorial art", "Bold glam", "Full strong glam"};
      p.choiceValues = new String[] {"", "random", "none", "natural", "light", "dewy", "matte", "bronzed", "softglam", "redlip", "winged", "smoky", "pinup", "kbeauty", "goth", "festival", "editorial", "bold", "fullglam"};
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--art_style")) {
      p.tab = INPUT;
      p.label = "Art style: the character as a cartoon, comic, anime... (Realistic: not said). Sogni writes her for it, and the avatar's text starts with a Style section";
      p.dropdown = true;
      p.choices = new String[] {"Realistic", "Random", "Cartoon", "Comic book", "Anime", "Manga", "Chibi", "3D animated", "Cel-shaded", "Watercolour", "Oil painting", "Pixel art", "Pop art", "Pencil sketch"};
      p.choiceValues = new String[] {"", "random", "cartoon", "comic", "anime", "manga", "chibi", "3d", "cel", "watercolor", "oil", "pixel", "popart", "sketch"};
    } else if (t.equals("--style_nsfw")) {
      p.tab = INPUT;
      p.label = "NSFW: the avatars with an art style rendered with Dark Beast Krea 2 (its LoRAs kept); unticked, with Qwen Image";
      p.showWhen = "--art_style";
    } else if (t.equals("--avoid_list")) {
      p.tab = INPUT;
      p.label = "Avoid list: what Sogni is told to avoid (missing or extra limbs, impossible postures and angles, deformation...), with natural postures, anatomy and genitalia asked for; its Config below";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--avoid_items")) {
      p.tab = INPUT;
      p.label = "Avoid list's definitions (Config: a definition on each row)";
      p.avoidWindow = true;
      p.showWhen = "--avoid_list";
    } else if (t.equals("--woman_role")) {
      p.tab = INPUT;
      p.label = "Woman role: each character one of the roles ticked in Config (a profession or a fantasy role), and it shapes her appearance, clothing, what she holds, the scene's things and the place";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--roles")) {
      p.tab = INPUT;
      p.label = "Woman role's roles (Config: tick, Add, Edit, Delete)";
      p.rolesWindow = true;
      p.showWhen = "--woman_role";
    } else if (t.equals("--trait_groups")) {
      p.tab = INPUT;
      p.label = "Into groups by trait: each avatar Sogni writes also into a group of each trait picked for it (its art style, ethnicity, hair colour, hairstyle, body type, glasses): Anime, Nordic, Red hair, Messy bun, Curvy, Glasses... in Avatar_Randomizer's groups";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--pk_face")) {
      p.tab = INPUT;
      p.label = "Pulsekit chooses her face: a random face for each character (its shape, eyes, nose, lips, brows, cheekbones, jaw and one more feature) given to Sogni; Sogni writes her body, clothing and the rest";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--hair_mix")) {
      p.tab = INPUT;
      p.label = "Hair colour mix: how likely each one is, a colour and a weight (empty: black, dark brown, chestnut brown, light brown, auburn, red, copper, strawberry blonde, honey blonde, golden blonde, ash blonde and platinum blonde, each as likely)";
      p.hint = "red 3; auburn 2; blonde 2; black 1 (0 leaves one out; any colour as written)";
      p.showWhen = "--pk_chooses";
    } else if (t.equals("--sogni_action")) {
      p.tab = INPUT;
      p.label = "Action type: what each character does set here (the choices below), Sogni describing it its own way; unticked: Sogni picks";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--sogni_company")) {
      p.tab = INPUT;
      p.label = "Alone or with someone";
      p.dropdown = true;
      p.choices = new String[] {"Either", "Alone", "With someone"};
      p.choiceValues = new String[] {"", "alone", "with someone"};
      p.showWhen = "--sogni_action";
    } else if (t.equals("--sogni_activity")) {
      p.tab = INPUT;
      p.label = "Activities: what she does (Config: tick them, Add, Edit, Delete; each character gets one of the ticked at random), said first in the request and in the avatar";
      p.activityWindow = true;
      p.showWhen = "--sogni_action";
    } else if (t.equals("--sogni_scene")) {
      p.tab = INPUT;
      p.label = "Background type: each character's place set here (the choices below), Sogni describing it its own way; unticked: Sogni picks the place";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--sogni_setting")) {
      p.tab = INPUT;
      p.label = "Indoors or outdoors";
      p.dropdown = true;
      p.choices = new String[] {"Either", "Indoors", "Outdoors"};
      p.choiceValues = new String[] {"", "indoors", "outdoors"};
      p.showWhen = "--sogni_scene";
    } else if (t.equals("--sogni_area")) {
      p.tab = INPUT;
      p.label = "City or countryside";
      p.dropdown = true;
      p.choices = new String[] {"Either", "City", "Countryside"};
      p.choiceValues = new String[] {"", "city", "countryside"};
      p.showWhen = "--sogni_scene";
    } else if (t.equals("--sogni_place")) {
      p.tab = INPUT;
      p.label = "Preferred scene (Random: any place that fits the two above)";
      p.dropdown = true;
      p.choices = SCENE_CHOICES;
      p.choiceValues = SCENE_VALUES;
      p.showWhen = "--sogni_scene";
    } else if (t.equals("--sogni_seeds")) {
      p.tab = INPUT;
      p.label = "Seeds: each request gets an ethnicity (Ethnicity mix), Distinct faces' face, a place and an action of its own. Unticked: Sogni chooses everything (new words for the word lists and new groups), only your Custom action and Additional text added";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--sogni_prompt")) {
      p.tab = INPUT;
      p.label = "Sogni's request: what each character's request asks (her seeds added after it)";
      p.hint = "empty: a completely random woman under Character, Action and Background (the background without her)";
      p.showWhen = "--sogni_writes";
    } else if (t.equals("--from_program")) {
      p.tab = INPUT;
      p.label = "Program whose groups the avatar texts come from";
      p.hint = "SogniPadd (default)";
    } else if (t.equals("--pool")) {
      p.tab = INPUT;
      p.label = "Answers drawn from: at most this many of the groups' answers, picked at random (a big program's every answer took minutes to read)";
      p.hint = "2000 (default); 0: all";
    } else if (t.equals("--groups")) {
      p.tab = INPUT;
      p.pickGroups = true;
      p.label = "Groups: only these (Pick groups)";
      p.hint = "empty: every group";
    } else if (t.equals("--exclude_groups")) {
      p.tab = INPUT;
      p.pickGroups = true;
      p.label = "Groups left out: big unsorted ones (Pick groups)";
      p.hint = "empty: " + AvatarGroups.DEFAULT_EXCLUDED + "; none: none left out";
    } else if (t.equals("--text_dir")) {
      p.tab = INPUT;
      p.dir = true;
      p.label = "Or a folder of avatar text files (instead of the groups)";
      p.hint = "empty: the groups";
    } else if (t.equals("--text_zip")) {
      p.tab = INPUT;
      p.ext = "zip";
      p.label = "Or a zip of groups (Program Section Collections' Extract all, All groups in one zip): Groups and Groups left out pick among its folders";
      p.hint = "empty: the groups";
    } else if (t.equals("--sections")) {
      p.tab = RANDOM_CONFIG;
      p.label = "Avatar sections used: each from a text that has it, picked at random";
      p.hint = "none ticked: every section the texts have, each as often as they have it (only the length limit on the Run tab); \u2192 leaves a section out completely, \u2190 puts it back";
      p.checkList = AvatarGroups.seen().toArray(new String[0]);
    } else if (t.equals("--count")) {
      p.tab = RANDOM_RUN;
      p.label = "Run until this many avatars are made";
      p.hint = "10 (default)";
    } else if (t.equals("--use_additional_text")) {
      p.tab = RANDOM_CONFIG;
      p.label = "Use additional text 1 (unticked: kept, not written)";
    } else if (t.equals("--additional_text")) {
      p.tab = RANDOM_CONFIG;
      p.textWindow = true;
      p.label = "Additional text 1: written last in each avatar, after the random sections";
      p.hint = "none";
    } else if (t.equals("--use_additional_text2")) {
      p.tab = RANDOM_CONFIG;
      p.label = "Use additional text 2 (both ticked: text 2 after text 1)";
    } else if (t.equals("--additional_text2")) {
      p.tab = RANDOM_CONFIG;
      p.textWindow = true;
      p.label = "Additional text 2";
      p.hint = "none";
    } else if (t.equals("--use_additional_text3")) {
      p.tab = RANDOM_CONFIG;
      p.label = "Use additional text 3 (after texts 1 and 2)";
    } else if (t.equals("--additional_text3")) {
      p.tab = RANDOM_CONFIG;
      p.textWindow = true;
      p.label = "Additional text 3";
      p.hint = "none";
    } else if (t.equals("--additional_random")) {
      p.tab = RANDOM_CONFIG;
      p.label = "Random additional text: two or three ticked, any one, any two or all of them picked at random for each avatar";
    } else if (t.equals("--every_section")) {
      p.tab = RANDOM_CONFIG;
      p.label = "Every ticked section in each avatar (unticked, or no section ticked: each as often as the texts have it: Glasses about one in seven)";
    } else if (t.equals("--max_chars")) {
      p.tab = RANDOM_RUN;
      p.label = "Longest avatar, in characters: the render's prompt (Dark Beast Krea 2 takes 6,000 at most)";
      p.hint = "2500 (default); 0: no limit";
    } else if (t.equals("--until_stop")) {
      p.tab = RANDOM_RUN;
      p.label = "Run until Stop is pressed (not a count)";
    } else if (t.equals("--pause")) {
      p.tab = RANDOM_RUN;
      p.label = "Seconds between avatars";
      p.hint = "0 (default); 2 with Run until Stop";
    } else if (t.equals("--auto_render")) {
      p.tab = RANDOM_RUN;
      p.label = "Auto render the avatars made (when the run is over)";
    } else if (t.equals("--render_program")) {
      p.tab = RANDOM_RUN;
      p.label = "Program that renders them";
      p.hint = "SogniPadd (default)";
      p.showWhen = "--auto_render";
    } else if (t.equals(AutoRender.AUTOSEND_IMAGE)) {
      p.tab = RANDOM_RUN;
      p.label = "Autosend image: each rendered picture sent on, when the render is over, to the program and prompt set in Configure (results <picture>_autosend)";
      p.showWhen = "--auto_render";
    } else if (t.equals(AutoRender.AUTOSEND2)) {
      p.tab = RANDOM_RUN;
      p.label = "Secondary autosend: once Autosend image is over, its pictures sent on again, to the program and prompt set in this Configure (results <picture>_autosend2)";
      p.showWhen = "--auto_render&" + AutoRender.AUTOSEND_IMAGE;
    } else if (t.equals(SogniUsage.STOP_PARAM)) {
      p.tab = RANDOM_RUN;
      p.label = "Stop at usage (%): Sogni's fair-use usage read before each render, autosend and chain run; at this or over, they stop (Run asks first when it is near)";
      p.hint = "e.g. 95; empty: not read";
      p.showWhen = "--auto_render";
    } else if (t.equals("--want")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Want: general parameters each avatar has (a section whose text has all of a term's words is taken for it first), separated by ;";
      p.hint = "e.g. red hair; 1950s; formal; empty: none";
    } else if (t.equals("--avoid")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Avoid: section texts with any of these never used, separated by ;";
      p.hint = "e.g. glasses; tattoo; empty: none";
    } else if (t.equals("--character_model")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Character model: the sections picked to fit together (a section's text sharing more words with the avatar's others more likely: a vintage dress with victory rolls)";
    } else if (t.equals("--mixed_faces")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Mixed faces: the face's sections (face, eyes, nose, lips, hair, skin) from different answers too. Unticked: each avatar's face, hair and skin from one answer, a different one for each avatar (mixed, the render model filled in the same face for many)";
    } else if (t.equals("--distinct_faces")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Distinct faces: each avatar gets a random face of her own first (age, face shape, eyes, nose, lips, brows, cheekbones, jaw and one more feature such as a high forehead). The answers' faces are much alike, and the render model filled them in with its usual face";
    } else if (t.equals("--random_ethnicity")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Random ethnicity: an avatar whose face does not name one gets a random ethnicity (East Asian, South Asian, Black, Latina, White European...; each as likely), in her Distinct face line or a line of its own. It can clash with the answer's skin or hair";
    } else if (t.equals("--ethnicity_mix")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Ethnicity mix: how likely each one is, a name and a weight (empty: East Asian, Southeast Asian, South Asian, Middle Eastern, Black, Latina, White European, Nordic, Indigenous, Pacific Islander and mixed-race, each as likely)";
      p.hint = "White European 5; Nordic 2; East Asian 1; Black 1; Latina 1 (0 leaves one out; other names used as written)";
      p.showWhen = "--random_ethnicity";
    } else if (t.equals("--fit_ethnicity")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Fit skin, hair and eyes to it: with a random ethnicity other than White European or Nordic, her skin's section left out (the render gives the ethnicity's own) and light hair and eye colours made dark. The answer's pale skin, blonde hair and blue eyes made the faces Caucasian whatever the ethnicity";
      p.showWhen = "--random_ethnicity";
    } else if (t.equals("--random_actions")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Add random actions: each avatar gets one of the Action table's texts (what she does, her pose; SogniChat's Process actions fills it). With no actions in the database yet, the run says so";
    } else if (t.equals("--action_groups")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Action groups: the Action Collections' groups random actions come from";
      p.hint = "none ticked: every action; \u2192 leaves a group out completely, \u2190 puts it back";
      p.checkList = AvatarGroups.actionGroups().toArray(new String[0]);
      p.checkListWindow = true;
      p.showWhen = "--random_actions";
    } else if (t.equals("--action_first")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Action first: the action written early, right after her face's sections (face, eyes, hair, skin) and before the others, so the render keeps both her face and the pose with a background added too; unticked: after all her sections";
      p.showWhen = "--random_actions";
    } else if (t.equals("--custom_action")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Custom action: one or two texts of your own with each avatar's random action (Config: the texts, beginning or end, one of the two at random)";
    } else if (t.equals("--custom_actions")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Custom actions: where (beginning or end), random or both, and the two texts";
      p.hint = "end|random|She smiles at the viewer.|She waves.";
      p.customActionWindow = true;
      p.showWhen = "--custom_action";
    } else if (t.equals("--random_backgrounds")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Add random backgrounds: each avatar gets one of the Background table's texts (a place, its light; Utils > Background Collections), after its action";
    } else if (t.equals("--background_groups")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Background groups: the Background Collections' groups random backgrounds come from";
      p.hint = "none ticked: every background; \u2192 leaves a group out completely, \u2190 puts it back";
      p.checkList = AvatarGroups.backgroundGroups().toArray(new String[0]);
      p.checkListWindow = true;
      p.showWhen = "--random_backgrounds";
    } else if (t.equals("--variety")) {
      p.tab = RANDOM_CHARACTER;
      p.label = "Variety: a section's text used already in this run less likely (fewer look-alike avatars)";
    } else if (t.equals("--seed")) {
      p.tab = RANDOM_RUN;
      p.label = "Seed: the same avatars again from the same texts";
      p.hint = "empty: new ones each run";
    } else if (t.equals("--outdir")) {
      p.tab = OUTPUT;
      p.dir = true;
      p.label = "Output folder: the avatar text files (Random_Avatar_<date>_<n>.txt)";
      p.hint = "Download's subfolder, e.g. Avatars/%ddmmyyyy; empty: Download";
    } else if (t.equals("--image_outdir")) {
      p.tab = OUTPUT;
      p.dir = true;
      p.label = "Output folder: Auto render's pictures";
      p.hint = "Download's subfolder; empty: the render program's own folder";
    } else if (t.equals("--to_program")) {
      p.tab = OUTPUT;
      p.label = "Program whose group gets the avatars";
      p.hint = "Avatar_Randomizer (default)";
    } else if (t.equals("--to_group")) {
      p.tab = OUTPUT;
      p.label = "Its group";
      p.hint = "Random avatars (default)";
    } else if (t.equals("--no_group")) {
      p.tab = OUTPUT;
      p.label = "Not into a group: the text files only";
    } else if (t.equals(AvatarDb.TO_DB)) {
      p.tab = OUTPUT;
      p.label = "Avatar db: each avatar into the Avatar editor's database too (with Auto render, its picture's thumbnail once rendered, linked to the picture; the thumbnail stays if the picture is gone)";
    }
  }

  /** LoRA_Trainer's tabs. */
  public static final String LORA_DATASET = "Dataset", LORA_TRAINING = "Training", LORA_SETUP = "Setup";

  /** LoRA_Trainer's rows: the pictures and their captions (Dataset), the training (Training), sd-scripts (Setup). */
  private static void knownLoraTrainer(Param p) {
    String t = p.token;
    String[][] rows = {
        {"--step", LORA_DATASET, "Step: dataset (the folder only), train (an existing dataset), all (both), setup (sd-scripts and its Python packages, once)", "all (default)"},
        {"--images", LORA_DATASET, "Rendered pictures (X_Avatar_img12.png, Random_Avatar_..._img1.png; _autosend ones left out)", "a folder", "dir"},
        {"--texts", LORA_DATASET, "Their avatar texts (X_Avatar12.txt, Random_Avatar_....txt): each picture's caption", "empty: beside the pictures", "dir"},
        {"--subfolders", LORA_DATASET, "Include subfolders"},
        {"--dataset", LORA_DATASET, "Dataset folder made (img/<repeats>_<trigger>: each picture and its caption)", "empty: <pictures>/LoRA dataset", "dir"},
        {"--trigger", LORA_DATASET, "Trigger word: the LoRA learns it (put it in a prompt to call the look)", "pkchar (default)"},
        {"--class_word", LORA_DATASET, "What it is, after the trigger word", "woman (default); none: left out"},
        {"--caption_chars", LORA_DATASET, "Longest caption, in characters (SDXL reads about 225 tokens)", "600 (default)"},
        {"--min_size", LORA_DATASET, "Pictures smaller than this (short side, pixels) left out", "512 (default)"},
        {"--repeats", LORA_DATASET, "Each picture seen this many times an epoch", "10 (default)"},
        {"--base_model", LORA_TRAINING, "SDXL checkpoint trained on (.safetensors: SDXL base 1.0, or one made from it)", "a file"},
        {"--output", LORA_TRAINING, "Where the LoRA goes", "empty: <dataset>/output", "dir"},
        {"--name", LORA_TRAINING, "LoRA's file name", "pk_avatars (default)"},
        {"--resolution", LORA_TRAINING, "Resolution (SDXL's own 1024; 768 with little video memory)", "1024 (default; 768 with Low VRAM)"},
        {"--dim", LORA_TRAINING, "LoRA size (network dim)", "16 (default)"},
        {"--alpha", LORA_TRAINING, "Network alpha", "8 (default)"},
        {"--learning_rate", LORA_TRAINING, "Learning rate", "1e-4 (default)"},
        {"--epochs", LORA_TRAINING, "Epochs", "10 (default)"},
        {"--save_every", LORA_TRAINING, "A LoRA saved every this many epochs too (to compare them)", "2 (default)"},
        {"--batch", LORA_TRAINING, "Pictures a step", "1 (default)"},
        {"--unet_only", LORA_TRAINING, "U-Net only: the text encoders not trained (less video memory)"},
        {"--low_vram", LORA_TRAINING, "Low VRAM (8 GB): U-Net only, 768, latents on disk, Adafactor"},
        {"--dry_run", LORA_TRAINING, "Dry run: the command written (train.bat / train.sh in the dataset), not run"},
        {"--sd_scripts", LORA_SETUP, "kohya-ss sd-scripts folder (Step setup downloads it here)", "e.g. C:\\AI\\sd-scripts", "dir"},
        {"--python", LORA_SETUP, "Its Python", "empty: its venv's (setup: python, 3.10)"},
        {"--cuda", LORA_SETUP, "Setup: PyTorch's CUDA build", "cu124 (default); cu121, cu118"}};
    for (String[] r : rows) {
      if (!r[0].equals(t)) continue;
      p.tab = r[1];
      p.label = r[2];
      if (r.length > 3) p.hint = r[3];
      if (r.length > 4) p.dir = true;
      if (t.equals("--step")) p.choices = new String[] {"all", "dataset", "train", "setup"};
      if (t.equals("--base_model")) p.ext = "safetensors";
    }
  }

  /** DK_Tool's rows: the songs' folder, the kits' folder, Include subdirectories, Several samples, sf2, hits. */
  private static void knownDk(Param p) {
    if (p.token.equals("--songs")) {
      p.dir = true;
      p.typed = true;
      p.label = "Input folder: every MP3 in it (Include subdirectories: its subfolders' too); Demucs separates the drums (setup_demucs.py in the Python menu)";
      p.hint = "the songs' folder";
    } else if (p.token.equals("--out")) {
      p.dir = true;
      p.typed = true;
      p.label = "Output folder: each kit's zip (an SFZ kit: its WAVs, kit.sfz, set.txt) and, with sf2, its .sf2";
      p.hint = "empty: <input folder>/DK kits";
    } else if (p.token.equals("--subfolders")) {
      p.label = "Include subdirectories";
    } else if (p.token.equals("--several")) {
      p.label = "Several samples: the songs of a folder share their drums (an album): one kit per folder, each drum from the song where it is clearest; unticked: a kit per MP3";
    } else if (p.token.equals("--sf2")) {
      p.label = "sf2: each kit also as a SoundFont (.sf2) beside its zip";
    } else if (p.token.equals("--hits")) {
      p.label = "Hits of each drum (1-8): several play as velocity layers";
      p.hint = "3";
    } else if (p.token.equals("--keep_work")) {
      p.label = "Keep the working folder (DrumMidi's MIDI files and sets, <output>/.dk-work)";
    }
  }

  /** SplitWav's, CutWav's and Wav2Mp3's folder switches: every WAV in a folder at once. */
  private static void knownWavFolder(Param p) {
    if (p.token.equals("--dir")) {
      p.dir = true;
      p.label = "Folder of WAV files (all of them at once)";
      p.hint = "every .wav in it, each as the input; the input file above is not needed";
    } else if (p.token.equals("--recursive")) {
      p.label = "Its subfolders too";
    } else if (p.token.equals("--outdir")) {
      p.dir = true;
      p.label = "Output folder";
      p.hint = "next to each WAV; on the phone: Download";
    }
  }

  /** JoinVideo's labels: the two videos (also from the prompt library), the order, and the library. */
  private static void knownJoinVideo(Param p) {
    if (!p.flag && p.output) {
      p.label = "Output name";
      p.hint = "optional; <video a>-merged.mp4";
    } else if (!p.flag && p.isFile()) {
      p.refs = true;
      p.label = p.token.contains("_b") ? "Video b" : "Video a";
      p.hint = "an MP4; the two must have the same picture format";
    }
    if (p.flag && p.takesValue && p.token.matches("--video_[c-f]")) {
      // More videos after a and b, each a file row with Browse DB too.
      p.ext = "mp4";
      p.refs = true;
      p.label = "Video " + p.token.charAt(8) + " (optional)";
      p.hint = "after the videos before it";
    }
    if (p.flag && p.token.equals("--b_first")) p.label = "Video b first (then video a; c to f follow)";
    // One size: Pulsekit makes every video that size first (VLC on a computer, the phone's encoder).
    if (p.flag && p.takesValue && p.token.equals(JoinSizes.SIZE)) {
      p.label = "Make them one size first (videos of other sizes or shapes)";
      p.hint = "empty: joined as they are (one format only); largest: the largest video's size";
      p.choices = new String[] {JoinSizes.LARGEST, "1080x1920", "720x1280", "1920x1080", "1280x720", "1080x1080"};
      p.choiceValues = p.choices;
    }
    if (p.flag && p.takesValue && p.token.equals(JoinSizes.FIT)) {
      p.label = "One size: crop to fill, or fit with black bars (pad)";
      p.choices = new String[] {"crop", "pad"};
      p.choiceValues = p.choices;
    }
    if (p.flag && p.takesValue && p.token.equals(JoinSizes.AREA)) {
      p.label = "One size, cropping: the part kept";
      p.choices = new String[] {"centre", "top", "bottom"};
      p.choiceValues = p.choices;
    }
    if (p.flag && p.token.equals("--addtodb")) p.label = "Add the joined video to the prompt library (DB)";
    if (p.flag && p.takesValue && p.token.equals("--list")) {
      p.ext = "txt";
      p.label = "Or a list of videos to join, in order (one a line)";
      p.hint = "BatchRun --join writes one";
    }
  }

  /** BatchRun's labels: the program, the prompt sheet or a folder of them, the pictures, where each goes, the rest. */
  private static void knownBatchRun(Param p) {
    if (p.token.equals("--program")) {
      p.label = "Program to run";
      p.hint = "SogniVideo";
      p.choices = new String[] {"SogniVideo", "SogniPedit", "SogniPadd", "ImageUpscaler", "VideoFrames", "Wav2Mp3"};
      p.choiceValues = p.choices;
    } else if (p.token.equals("--prompt_file")) {
      p.ext = "prompt";
      p.refs = true;
      p.label = "Prompt sheet: its prompt for every run";
      p.hint = "a .prompt (Browse DB: the prompt library's prompt files)";
    } else if (p.token.equals("--prompts")) {
      p.dir = true;
      p.label = "Or a folder of prompt sheets: a run for each";
      p.hint = "empty: the sheet above";
    } else if (p.token.equals("--dir")) {
      p.dir = true;
      p.label = "Files in this folder: a run for each";
      p.hint = "pictures (PNG, JPEG, WebP) for a Sogni program or ImageUpscaler";
    } else if (p.token.equals("--list")) {
      p.ext = "txt";
      p.label = "Or a list of files (one a line)";
    } else if (p.token.equals("--slot")) {
      p.label = "Each file goes in";
      p.hint = "image (ImageUpscaler: input)";
      p.choices = new String[] {"image (the first frame / the picture)", "image2 (SogniPedit's second reference)", "end_image (SogniVideo's last frame)",
          "input (first: the program's input file)"};
      p.choiceValues = new String[] {"image", "image2", "end_image", "input"};
    } else if (p.token.equals("--args")) {
      p.label = "The rest of each run's arguments";
      p.hint = "as the program's Arguments box: --duration 6 --unlimited";
    } else if (p.token.equals("--join")) {
      p.label = "Then join the clips in order (JoinVideo; SogniVideo)";
    } else if (p.token.equals("--max")) {
      p.label = "At most this many runs (each costs credit)";
      p.hint = "empty: all of them";
    } else if (p.token.equals("--plan")) {
      p.label = "Only show the plan (nothing is run)";
    }
  }

  /** SogniPedit's labels: the pictures are files (also from the prompt library), the LoRAs a list; Unlimited Plan and Save the prompt start ticked. */
  private static void knownPedit(Param p) {
    if (!p.flag && p.output) {
      p.label = "Output name";
      p.hint = "optional; sogni-pedit-<first words>.png; % codes: Image%n, Image%ddmmyy, Image-%g (its group, picked in its ready dialog; also %c, %t1)";
    }
    if (!p.flag || !p.takesValue) {
      if (p.token.equals("--saveprompt")) p.label = "Save the prompt into DB (all its settings, reference and result files)";
      if (p.token.equals("--unlimited")) p.label = "Unlimited Plan (the subscription pays; fair use limits apply)";
      if (p.token.equals("--confirm_cost")) p.label = "Confirm the charge";
      if (p.token.equals("--saveprompt") || p.token.equals("--unlimited")) p.defaultOn = true;
      return;
    }
    if (p.token.equals("--prompt")) p.hint = "what changes: clothing, hair, pose, background, light or style (1-4 sentences)";
    if (p.token.equals("--image")) {
      p.ext = "any";
      p.refs = true;
      p.label = "Picture to edit";
      p.hint = "the person or character keeps their likeness";
    }
    if (p.token.equals("--image2")) {
      p.ext = "any";
      p.refs = true;
      p.label = "Second reference picture (optional)";
      p.hint = "an outfit, a pose, a style or another detail to use";
    }
    if (p.token.equals("--model")) {
      p.label = "Model (Krea 2 LoRAs work with each)";
      p.dropdown = true;
      p.choices = new String[] {"Krea 2 Identity Edit V2 (default: keeps the likeness)", "Krea 2 General Edit V2 (remove, recolor, relight, background, outfit)",
          "Dark Beast Identity Edit V2 (uncensored)", "Dark Beast General Edit V2 (uncensored)", "Krea 2 Identity Edit (v1.2)", "Dark Beast Identity Edit (v1.2)"};
      p.choiceValues = new String[] {"", "krea-general-edit-v2", "dark-beast-krea2-identity-edit-v2", "dark-beast-krea2-general-edit-v2", "krea-identity-edit", "dark-beast-krea2-identity-edit"};
    }
    if (p.token.equals("--skin_detail")) {
      p.label = "Skin detail (Krea 2 Skin Detail LoRA)";
      p.hint = "1.1 (default); -0.5 smoother to 3 more detail; 0 off";
    }
    if (p.token.equals("--loras")) {
      p.label = "More Krea 2 LoRAs (id:strength or name strength, comma separated)";
      p.hint = "e.g. krea2-warm-light:0.6,krea2-film-grain:1";
    }
    if (p.token.equals("--max_cost")) {
      p.label = "Max cost (capacity units)";
      p.hint = "e.g. 50; empty for no limit";
    }
  }

  /** SogniPadd's labels: the LoRAs a list (its default set when empty), the size; Unlimited Plan and Save the prompt start ticked. */
  private static void knownPadd(Param p) {
    if (!p.flag && p.output) {
      p.label = "Output name";
      p.hint = "optional; sogni-padd-<first words>.png; % codes: Image%n, Image%ddmmyy, Image-%g (its group, picked in its ready dialog; also %c, %t1)";
    }
    if (!p.flag || !p.takesValue) {
      if (p.token.equals("--saveprompt")) p.label = "Save the prompt into DB (all its settings, reference and result files)";
      if (p.token.equals("--unlimited")) p.label = "Unlimited Plan (the subscription pays; fair use limits apply)";
      if (p.token.equals("--confirm_cost")) p.label = "Confirm the charge";
      if (p.token.equals("--saveprompt") || p.token.equals("--unlimited")) p.defaultOn = true;
      return;
    }
    if (p.token.equals("--prompt")) p.hint = "the picture to make";
    if (p.token.equals("--loras")) {
      p.label = "Krea 2 LoRAs (id:strength or name strength, comma separated)";
      p.hint = "empty: Mystic X 1, Realism Engine 0.8, Chest Size 0.5, Weight -1, Filter Bypass 2vector 1; none for no LoRAs";
    }
    if (p.token.equals("--aspect")) p.hint = "e.g. 9:16 or 4:5 (its size: 1080 on the short side, e.g. 1080x1920); empty for 1024 square";
    if (p.token.equals("--aspect2")) {
      p.label = "Aspect ratio 2: each picture made again in this shape (its own size; the same as the first: not made)";
      p.hint = "e.g. 16:9; empty: one picture";
    }
    if (p.token.equals("--width") || p.token.equals("--height")) p.hint = "256 to 2560; empty: from the aspect ratio; width and height win over it";
    if (p.token.equals("--seed")) p.hint = "empty for a new picture each run";
    if (p.token.equals("--max_cost")) {
      p.label = "Max cost (capacity units)";
      p.hint = "e.g. 50; empty for no limit";
    }
  }

  /** SogniTextVideo's labels: the H3 sizes, the LoRA list (its default set when empty); Unlimited Plan and Save the prompt start ticked. */
  private static void knownTextVideo(Param p) {
    if (!p.flag && p.output) {
      p.label = "Output name";
      p.hint = "optional; sogni-textvideo-<first words>.mp4; % codes: Image%n, Image%ddmmyy, Image-%g (its group, picked in its ready dialog; also %c, %t1)";
    }
    if (!p.flag || !p.takesValue) {
      if (p.token.equals("--no_audio")) p.label = "No sound (silent clip)";
      if (p.token.equals("--exact_prompt")) p.label = "Send the prompt as written";
      if (p.token.equals("--saveprompt")) p.label = "Save the prompt into DB (all its settings, reference and result files)";
      if (p.token.equals("--unlimited")) p.label = "Unlimited Plan (the subscription pays; fair use limits apply)";
      if (p.token.equals("--confirm_cost")) p.label = "Confirm the charge";
      if (p.token.equals("--saveprompt") || p.token.equals("--unlimited")) p.defaultOn = true;
      return;
    }
    if (p.token.equals("--prompt")) p.hint = "what happens: the scene, the motion, the camera, the sound";
    if (p.token.equals("--duration")) p.hint = "5 to 15 seconds (default 5)";
    if (p.token.equals("--resolution")) {
      p.hint = "768 (default), or a two-stage size";
      p.choices = new String[] {"768 (FastH3, about 4 Spark/s)", "720 two-stage (about 4 Spark/s)", "1080 two-stage (about 10 Spark/s)", "1440 two-stage, 2K (about 16 Spark/s)"};
      p.choiceValues = new String[] {"768", "720", "1080", "1440"};
    }
    if (p.token.equals("--aspect")) p.hint = "e.g. 16:9 or 9:16; empty for the model's own";
    if (p.token.equals("--loras")) {
      p.label = "H3 LoRAs (id:strength or name strength, comma separated)";
      p.hint = "empty: Mystic X v4 0.5, VBVR Video Reasoning 1; none for no LoRAs";
    }
    if (p.token.equals("--max_cost")) {
      p.label = "Max cost (capacity units)";
      p.hint = "e.g. 100; empty for no limit";
    }
  }

  /** SogniVideo's labels: pictures are picked as files, the resolution from MiniMax H3's sizes. */
  private static void knownVideo(Param p) {
    if (!p.flag && p.output) {
      p.label = "Output name";
      p.hint = "optional; sogni-video-<first words>.mp4; % codes: Image%n, Image%ddmmyy, Image-%g (its group, picked in its ready dialog; also %c, %t1)";
    }
    if (!p.flag || !p.takesValue) {
      if (p.token.equals("--no_audio")) p.label = "No sound (silent clip)";
      if (p.token.equals("--exact_prompt")) p.label = "Send the prompt as written";
      if (p.token.equals("--saveprompt")) p.label = "Save the prompt into DB (all its settings, reference and result files)";
      // Ticked in Params from the start: the sheet keeps the prompt, and the filter can pause a run for a safety review.
      if (p.token.equals("--saveprompt") || p.token.equals("--no_filter")) p.defaultOn = true;
      if (p.token.equals("--unlimited")) p.label = "Unlimited Plan (the subscription pays; fair use limits apply)";
      if (p.token.equals("--confirm_cost")) p.label = "Confirm the charge";
      if (p.token.equals("--join_first")) p.label = "Joined video first (then the new clip)";
      return;
    }
    // Join with this video at one size: Pulsekit makes the two that size after the run and joins them.
    if (p.takesValue && p.token.equals(JoinSizes.JOIN_SIZE)) {
      p.label = "Join at one size (the clip and the video of other sizes or shapes)";
      p.hint = "empty: joined as they are (one format only); largest: the larger one's size";
      p.choices = new String[] {JoinSizes.LARGEST, "1080x1920", "720x1280", "1920x1080", "1280x720", "1080x1080"};
      p.choiceValues = p.choices;
    }
    if (p.takesValue && p.token.equals(JoinSizes.JOIN_FIT)) {
      p.label = "Join at one size: crop to fill, or fit with black bars (pad)";
      p.choices = new String[] {"crop", "pad"};
      p.choiceValues = p.choices;
    }
    if (p.takesValue && p.token.equals(JoinSizes.JOIN_AREA)) {
      p.label = "Join at one size, cropping: the part kept";
      p.choices = new String[] {"centre", "top", "bottom"};
      p.choiceValues = p.choices;
    }
    if (p.token.equals("--prompt")) p.hint = "what happens: the motion, the camera, the sound";
    if (p.token.equals("--image")) {
      p.ext = "any";
      p.refs = true;
      p.label = "Picture to animate (first frame)";
      p.hint = "optional; without one the clip comes from the prompt alone";
    }
    if (p.token.equals("--end_image")) {
      p.ext = "any";
      p.refs = true;
      p.label = "Last frame picture";
      p.hint = "optional; the clip moves from the first picture to this one";
    }
    if (p.token.equals("--join")) {
      p.ext = "any";
      p.refs = true;
      p.join = true;
      p.label = "Join with this video";
      p.hint = "the clip first, then this MP4, saved as <clip name>-merged.mp4";
    }
    if (p.token.equals("--duration")) p.hint = "5 to 15 seconds (default 5)";
    if (p.token.equals("--resolution")) {
      p.hint = "768 (default), or a two-stage size";
      p.choices = new String[] {"768 (FastH3, about 4 Spark/s)", "720 two-stage (about 4 Spark/s)", "1080 two-stage (about 10 Spark/s)", "1440 two-stage, 2K (about 16 Spark/s)"};
      p.choiceValues = new String[] {"768", "720", "1080", "1440"};
    }
    if (p.token.equals("--aspect")) p.hint = "e.g. 16:9 or 9:16; empty keeps the picture's shape";
    if (p.token.equals("--loras")) {
      p.label = "H3 LoRAs (id:strength or name strength, comma separated)";
      p.hint = "empty: h3-vbvr-video-reasoning:1 with the filter off; none for no LoRAs; e.g. h3-better-motion:0.6";
    }
    if (p.token.equals("--max_cost")) {
      p.label = "Max cost (capacity units)";
      p.hint = "e.g. 100; empty for no limit";
    }
  }

  /** SogniVideoUpscale's labels: the video, the size, the upscaler and FlashVSR's own settings. */
  private static void knownVideoUp(Param p) {
    if (!p.flag && !p.output) {
      p.ext = "any";
      p.refs = true;
      p.label = "Video to upscale";
      p.video = true;
      p.hint = "an MP4, MOV or WebM of up to 100 MB";
    } else if (!p.flag) {
      p.label = "Output name";
      p.hint = "optional; <video>-upscaled-1440p.mp4";
    } else if (p.token.equals("--resolution")) {
      p.label = "Size (the short edge)";
      p.dropdown = true;
      p.choices = new String[] {"1440p, 2K (default)", "1080p, Full HD", "2160p, 4K (RelayVSR)"};
      p.choiceValues = new String[] {"1440", "1080", "2160"};
    } else if (p.token.equals("--upscaler")) {
      p.label = "Upscaler";
      p.dropdown = true;
      p.choices = new String[] {"RelayVSR (recommended; up to 4K)", "FlashVSR (up to 1440p; its own detail, speed and seed)"};
      p.choiceValues = new String[] {"relayvsr", "flashvsr"};
    } else if (p.token.equals("--detail")) {
      p.label = "FlashVSR detail";
      p.dropdown = true;
      p.choices = new String[] {"(default: stable)", "stable", "sharper"};
      p.choiceValues = new String[] {"", "stable", "sharper"};
      p.showWhen = "--upscaler=flashvsr";
    } else if (p.token.equals("--speed")) {
      p.label = "FlashVSR speed";
      p.dropdown = true;
      p.choices = new String[] {"(default: stable)", "stable", "faster"};
      p.choiceValues = new String[] {"", "stable", "faster"};
      p.showWhen = "--upscaler=flashvsr";
    } else if (p.token.equals("--seed")) {
      p.label = "FlashVSR seed";
      p.hint = "empty: 0 (repeatable); -1 random";
      p.showWhen = "--upscaler=flashvsr";
    } else if (p.token.equals("--unlimited")) p.label = "Unlimited Plan (the subscription pays; fair use limits apply)";
    else if (p.token.equals("--confirm_cost")) p.label = "Confirm the charge";
    else if (p.token.equals("--max_cost")) {
      p.label = "Max cost (capacity units)";
      p.hint = "e.g. 100; empty for no limit";
    }
  }

  /** SogniJoin's labels: the video, what happens next, the length, the result, the model, and the switches to try Sogni's arguments. */
  private static void knownJoin(Param p) {
    if (!p.flag && !p.output) {
      p.ext = "any";
      p.refs = true;
      p.label = "Video to carry on";
      p.video = true;
      p.hint = "an MP4, MOV or WebM of at least a second, up to 100 MB";
    } else if (!p.flag) {
      p.label = "Output name";
      p.hint = "optional; <video>-extended.mp4";
    } else if (p.token.equals("--prompt")) {
      p.label = "What happens next";
      p.hint = "the closing shot carried on: the same people, place and voices, and what they do next";
    } else if (p.token.equals("--duration")) {
      p.label = "Length rendered (s)";
      p.hint = "5 to 15; empty: Sogni's 5 (the new part is about a second shorter)";
    } else if (p.token.equals("--extend_output")) {
      p.label = "Result";
      p.dropdown = true;
      p.choices = new String[] {"Full video (the source and the new part)", "New part only"};
      p.choiceValues = new String[] {"extended", "continuation"};
    } else if (p.token.equals("--model")) {
      p.label = "Model";
      p.dropdown = true;
      p.choices = new String[] {"Auto (Sogni picks; default)", "LTX 2.5", "LTX 2.3", "Seedance 2", "Seedance 2 Mini", "Seedance 2 Mini uncensored", "Seedance 2.5", "Seedance 2.5 Flash", "Seedance 2.5 Flash uncensored", "Seedance 2.5 uncensored",
          "Seedance 2.6", "Seedance 2.6 Flash", "Seedance 2.6 Flash uncensored", "Seedance 2.6 uncensored", "HappyWan", "HappyWan Prime", "HappyWan uncensored", "HappyWan Prime uncensored"};
      p.choiceValues = new String[] {"auto", "ltx25", "ltx23", "seedance2", "seedance2-mini", "seedance2-mini-uncensored", "seedance2-5", "seedance2-5-flash", "seedance2-5-flash-uncensored", "seedance2-5-uncensored",
          "seedance2-6", "seedance2-6-flash", "seedance2-6-flash-uncensored", "seedance2-6-uncensored", "happywan", "happywan-prime", "happywan-uncensored", "happywan-prime-uncensored"};
    } else if (p.token.equals("--resolution")) {
      p.label = "Resolution";
      p.dropdown = true;
      p.choices = new String[] {"(default: 768)", "768", "720 two-stage", "1080 two-stage", "1440 two-stage, 2K"};
      p.choiceValues = new String[] {"", "768", "720", "1080", "1440"};
    } else if (p.token.equals("--no_audio")) p.label = "No sound";
    else if (p.token.equals("--exact")) p.label = "The prompt as written (no prompt processing)";
    else if (p.token.equals("--tool")) {
      p.label = "Sogni tool (to try another)";
      p.hint = "empty: extend_video";
    } else if (p.token.equals("--arg")) {
      p.label = "Extra argument for Sogni (name=value; - removes one)";
      p.hint = "e.g. keepOriginalAudio=false, duration=-";
    } else if (p.token.equals("--unlimited")) p.label = "Unlimited Plan (the subscription pays; fair use limits apply)";
    else if (p.token.equals("--confirm_cost")) p.label = "Confirm the charge";
    else if (p.token.equals("--no_filter")) {
      p.label = "Content filter off (Sogni's Safe Content Filter)";
      p.defaultOn = true; // with the filter on, Sogni can pause the run for a safety review
    }
    else if (p.token.equals("--max_cost")) {
      p.label = "Max cost (capacity units)";
      p.hint = "e.g. 100; empty for no limit";
    }
  }

  /** Sogni_RTV's labels: its 12 reference slots, the tier, and the prompt naming them. */
  private static void knownRtv(Param p) {
    if (!p.flag && p.output) p.hint = "optional; sogni-rtv-<first words>.mp4; % codes: Clip%n, Clip%ddmmyy";
    if (!p.flag) return;
    if (p.token.matches("--ref([1-9]|1[0-2])")) {
      p.ext = "any";
      p.refs = true;
      p.label = "Reference " + p.token.substring(5) + ": a picture, video or sound";
      p.hint = p.token.equals("--ref1") ? "PNG/JPEG/WebP, MP4/MOV/WebM, MP3/WAV/M4A; named by kind in the prompt: <Picture 1>, <Video 1>, <Audio 1>..." : "optional";
    }
    if (p.token.equals("--prompt")) p.hint = "name the references: the woman in <Picture 1> walks as the camera moves in <Video 1>, to the tune of <Audio 1>";
    if (p.token.equals("--model")) {
      p.label = "Model (H3 reference-to-video tier)";
      p.dropdown = true;
      p.choices = new String[] {"Balanced (8 steps)", "Standard (20 steps, slower)", "Turbo (4 steps, 960x544, no two-stage)", "FastH3 Reference (fastest)"};
      p.choiceValues = new String[] {"balanced", "standard", "turbo", "fasth3"};
    }
    if (p.token.equals("--resolution")) {
      p.choices = new String[] {"768 (one stage)", "720 two-stage", "1080 two-stage", "1440 two-stage, 2K"};
      p.choiceValues = new String[] {"768", "720", "1080", "1440"};
    }
    if (p.token.equals("--aspect")) p.hint = "e.g. 16:9 or 9:16; empty: Sogni's choice";
    if (p.token.equals("--loras")) p.hint = "empty or none: no LoRAs; e.g. h3-better-motion:0.6";
  }

  static String ext(String name) {
    if (name == null) return null;
    Matcher m = FILE_EXT.matcher(name);
    if (!m.find()) return null;
    String e = m.group(1).toLowerCase(Locale.ROOT);
    if (e.startsWith("mid")) return "mid";
    return e.equals("wave") ? "wav" : e;
  }

  /** A value typed with its switch in front ("--workflow wf_1" in the --workflow field) without it. */
  static String withoutOwnSwitch(Param p, String v) {
    String t = v.trim();
    while (t.equals(p.token) || t.startsWith(p.token + " ") || t.startsWith(p.token + "=")) t = t.substring(p.token.length()).replaceFirst("^[\\s=]+", "");
    return t;
  }

  /** "mid", "txt", "any" (SogniChat's --file) or "audio" (wav and mp3 stand in for each other). */
  static String kind(String ext) {
    return "mid".equals(ext) || "txt".equals(ext) || "any".equals(ext) ? ext : "audio";
  }

  /** A switch that takes a sentence or more (a prompt, a system text, lyrics), shown as a field of several lines. */
  /** Custom actions' window: where the texts go, and its setting's parts. */
  /** Avatar_Randomizer's Preferred scene (as its SCENES; "nature": a forest, meadow, sea, beach, lake, river, mountains or field). */
  static final String[] SCENE_CHOICES = {"Random", "Random nature", "Forest", "Meadow", "Sea", "Beach", "Lake", "River", "Mountains", "Field", "Village street", "Farmyard", "City center", "City street", "City park", "Rooftop", "Harbour", "Shopping mall", "Museum", "Hotel room", "Hotel lobby", "Cafe", "Restaurant", "Office", "Gym", "Library", "Train station", "Living room", "Bedroom", "Kitchen", "Bathroom", "Cabin", "Barn", "Greenhouse"};
  static final String[] SCENE_VALUES = {"", "nature", "forest", "meadow", "sea", "beach", "lake", "river", "mountains", "field", "village street", "farmyard", "city center", "city street", "city park", "rooftop", "harbour", "shopping mall", "museum", "hotel room", "hotel lobby", "cafe", "restaurant", "office", "gym", "library", "train station", "living room", "bedroom", "kitchen", "bathroom", "cabin", "barn", "greenhouse"};

  public static final String[] CUSTOM_AT = {"Beginning", "End"};

  /**
   * "end|random|a|b|on|off|base|on|off" as {at, random ("random" or "both"), text 1, text 2, text 1 used, text 2 used, base text,
   * base before text 1, base before text 2} ("on"/"off"; used on, base off when not said).
   */
  public static String[] customParts(String v) {
    String[] f = (v == null ? "" : v).split("\\|", -1);
    return new String[] {f.length > 0 && f[0].trim().equalsIgnoreCase("beginning") ? "beginning" : "end", f.length > 1 && f[1].trim().equalsIgnoreCase("both") ? "both" : f.length > 1 && f[1].trim().equalsIgnoreCase("alternate") ? "alternate" : "random",
        f.length > 2 ? f[2].trim() : "", f.length > 3 ? f[3].trim() : "", f.length > 4 && f[4].trim().equalsIgnoreCase("off") ? "off" : "on",
        f.length > 5 && f[5].trim().equalsIgnoreCase("off") ? "off" : "on", f.length > 6 ? f[6].trim() : "",
        f.length > 7 && f[7].trim().equalsIgnoreCase("on") ? "on" : "off", f.length > 8 && f[8].trim().equalsIgnoreCase("on") ? "on" : "off",
        f.length > 9 && f[9].trim().equalsIgnoreCase("off") ? "off" : "on"};
  }

  /** The Custom action window's Base text checkbox: unticked, the base text kept but not written. */
  public static final String CUSTOM_BASE_USE = "Base text (before the texts that tick it)";

  /** The setting from the window's fields ("|" in a text made "/": it separates the parts). */
  /** With two texts ticked: one at random, alternately (1, 2, 1...: as many of each), or both; their settings' words. */
  public static final String[] CUSTOM_MODES = {"One of the two at random", "Alternate (1, 2, 1, 2\u2026)", "Both"};
  public static final String[] CUSTOM_MODE_WORDS = {"random", "alternate", "both"};

  public static String customValue(boolean beginning, boolean random, String t1, String t2, boolean use1, boolean use2, String base, boolean base1, boolean base2) {
    return customValue(beginning, random ? "random" : "both", t1, t2, use1, use2, base, base1, base2);
  }

  public static String customValue(boolean beginning, String mode, String t1, String t2, boolean use1, boolean use2, String base, boolean base1, boolean base2) {
    return customValue(beginning, mode, t1, t2, use1, use2, base, base1, base2, true);
  }

  public static String customValue(boolean beginning, String mode, String t1, String t2, boolean use1, boolean use2, String base, boolean base1, boolean base2, boolean baseOn) {
    return (beginning ? "beginning" : "end") + "|" + mode + "|" + t1.replace("|", "/").trim() + "|" + t2.replace("|", "/").trim()
        + "|" + (use1 ? "on" : "off") + "|" + (use2 ? "on" : "off") + "|" + base.replace("|", "/").trim() + "|" + (base1 ? "on" : "off") + "|" + (base2 ? "on" : "off") + (baseOn ? "" : "|off");
  }

  public static String customValue(boolean beginning, boolean random, String t1, String t2, boolean use1, boolean use2) {
    return customValue(beginning, random, t1, t2, use1, use2, "", false, false);
  }

  public static String customValue(boolean beginning, boolean random, String t1, String t2) {
    return customValue(beginning, random, t1, t2, true, true);
  }

  /** A text as it is written: the base text before it when its box is ticked. */
  static String customText(String[] c, int k) {
    String t = c[2 + k];
    return !c[6].isEmpty() && "on".equals(c[9]) && "on".equals(c[7 + k]) ? (c[6] + " " + t).trim() : t;
  }

  /** Under the Config button: what is set (a text unticked left out; the base text before those that take it). */
  public static String customSummary(String v) {
    String[] c = customParts(v);
    String a = "on".equals(c[4]) ? customText(c, 0) : "", b = "on".equals(c[5]) ? customText(c, 1) : "";
    if (a.isEmpty() && b.isEmpty()) return c[2].isEmpty() && c[3].isEmpty() ? "No texts yet" : "No text ticked";
    String texts = a.isEmpty() || b.isEmpty() ? "\"" + (a.isEmpty() ? b : a) + "\"" : "\"" + a + "\" " + ("random".equals(c[1]) ? "or" : "alternate".equals(c[1]) ? "then" : "and") + " \"" + b + "\"" + ("alternate".equals(c[1]) ? " in turn" : "");
    return texts + " at the " + c[0] + " of the action";
  }

  public static boolean longText(Param p) {
    if (p == null || !p.flag || !p.takesValue || p.choices != null) return false;
    String t = p.token;
    // A LoRA list (SogniVideo, SogniPedit, SogniPadd) too: wrapped so the whole list shows.
    return t.equals("--prompt") || t.equals("--system") || t.equals("--lyrics") || t.equals("--instruments") || t.equals("--loras") || t.equals(Chain.BATCH_TEXT)
        // (Avatar_Randomizer's lists: the whole mix seen and edited without sliding along one line.)
        || t.equals("--ethnicity_mix") || t.equals("--hair_mix") || t.equals("--want") || t.equals("--avoid") || t.equals("--sogni_prompt");
  }

  /** Whether the field is a program's prompt (--prompt): Params offers Select file and Browse DB for a text file to fill it. */
  /** SogniMusic's --styles row: its list can be read from a text file (Select file, Browse DB). */
  public static boolean stylesFromFile(Param p) {
    return p != null && p.flag && p.takesValue && p.token.equals("--styles");
  }

  /** A text file's styles as --styles takes them: one a line, or with | ; or , between ("#" lines left out); "Funk|Hard Rock|Metal". */
  public static String styleList(String text) {
    java.util.List<String> out = new java.util.ArrayList<String>();
    for (String line : (text == null ? "" : text).split("\n")) {
      if (line.trim().startsWith("#")) continue;
      for (String s : line.split("[|;,]")) {
        String t = s.trim();
        if (t.length() > 0 && !out.contains(t)) out.add(t);
      }
    }
    return String.join("|", out);
  }

  public static boolean promptFromFile(Param p) {
    return p != null && p.flag && p.takesValue && !p.isFile() && p.token.equals("--prompt");
  }

  /**
   * A picked text file's contents for a prompt field (an Answer Prompt 1.txt made by Extract
   * prompt, say): UTF-8 without a byte order mark, trimmed; a Pulsekit prompt sheet gives its prompt.
   */
  public static String promptText(byte[] bytes) {
    if (bytes == null) return "";
    String text = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    if (text.startsWith("\uFEFF")) text = text.substring(1);
    PromptRun.Sheet sheet = PromptRun.parse(text);
    if (sheet != null) text = sheet.body;
    return text.replace("\r\n", "\n").replace('\r', '\n').trim();
  }

  /** A several-line field's text as one argument: lines joined with spaces. */
  public static String oneLine(String text) {
    return text == null ? "" : text.trim().replaceAll("\\s*\\n\\s*", " ");
  }

  /** A .wav or .mp3 parameter. */
  public static boolean isAudio(Param p) {
    return p.ext != null && "audio".equals(kind(p.ext));
  }

  /**
   * A file row that can hold a picture (a reference image, the picture to upscale): it has a
   * Preview button, which works while the file picked is a picture.
   */
  public static boolean previewsPicture(Param p) {
    if (p == null || !p.isFile() || p.output || p.dir || p.join || p.newChat || p.plugin || p.midiAsAudio || p.video) return false;
    if (isAudio(p) || "mid".equals(p.ext) || "mp4".equals(p.ext)) return false;
    return p.refs || p.ext != null && p.ext.toLowerCase().matches("png|jpe?g|webp|gif|bmp|image");
  }

  /** A picked file that is a video (by its name, or an MP4's "ftyp" box). */
  public static boolean isVideo(String path) {
    if (path == null || path.length() == 0) return false;
    if (path.toLowerCase().matches(".+\\.(mp4|m4v|webm|mkv|3gp|mov)")) return true;
    byte[] b = new byte[12];
    int n = 0;
    try (java.io.InputStream in = new java.io.FileInputStream(path)) {
      while (n < b.length) {
        int r = in.read(b, n, b.length - n);
        if (r < 0) break;
        n += r;
      }
    } catch (Exception ex) {
      return false;
    }
    return n >= 8 && b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p';
  }

  /**
   * A video picked for a picture row: the rows it fills, as {row, which frame} (0 the first frame, -1
   * the last): this row with the first frame, and the program's next picture row that is still
   * empty (SogniVideo's end picture, SogniPedit's second picture) with the last. Empty when the row
   * is not a picture row or the file is no video.
   */
  public static int[][] framesFor(List<Param> ps, String[] values, int index, String path) {
    if (ps == null || index < 0 || index >= ps.size() || !previewsPicture(ps.get(index)) || !isVideo(path)) return new int[0][];
    int other = -1;
    for (int k = 1; k < ps.size() && other < 0; k++) {
      int i = (index + k) % ps.size();
      if (previewsPicture(ps.get(i)) && (values[i] == null || values[i].trim().length() == 0)) other = i;
    }
    return other < 0 ? new int[][] {{index, 0}} : new int[][] {{index, 0}, {other, -1}};
  }

  /** A picked file that is a picture: by its name, or (without a picture's extension) by its first bytes. */
  public static boolean isPicture(String path) {
    if (path == null || path.length() == 0) return false;
    if (path.toLowerCase().matches(".+\\.(png|jpe?g|webp|gif|bmp)")) return true;
    byte[] b = new byte[12];
    int n = 0;
    try (java.io.InputStream in = new java.io.FileInputStream(path)) {
      while (n < b.length) {
        int r = in.read(b, n, b.length - n);
        if (r < 0) break;
        n += r;
      }
    } catch (Exception ex) {
      return false;
    }
    if (n >= 8 && (b[0] & 0xff) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return true;
    if (n >= 3 && (b[0] & 0xff) == 0xff && (b[1] & 0xff) == 0xd8) return true;
    if (n >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F') return true;
    if (n >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return true;
    return n >= 2 && b[0] == 'B' && b[1] == 'M';
  }

  private static boolean has(List<Param> ps, String token) {
    for (Param p : ps) if (p.token.equals(token)) return true;
    return false;
  }

  /** DrumMidi's note for its suggested values, or a general one. */
  public static String note(List<Param> ps) {
    if (hasSuggested(ps)) return DrumMidiArgs.NOTE;
    return "Read from the program itself.";
  }

  /** File name for a file set's source MIDI copied in for a program, such as "Passing_Ships_source.mid". */
  public static String fileSetMidiFile(String label) {
    String n = label == null ? "" : label.trim().replaceAll("[^A-Za-z0-9._-]+", "_").replaceAll("^_+|_+$", "");
    if (n.length() == 0) n = "fileset";
    if (n.length() > 40) n = n.substring(0, 40);
    return n + "_source.mid";
  }

  public static boolean hasSuggested(List<Param> ps) {
    for (Param p : ps) if (p.suggested != null && p.suggested.length() > 0) return true;
    return false;
  }

  /** Switches only, from field values (one per parameter). Empty fields are left out. */
  /** The arguments without `token` and its value (SogniVideo's --join after a run). */
  public static String drop(String extra, String token) {
    List<String> words = JavaRun.split(extra == null ? "" : extra);
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < words.size(); i++) {
      String w = words.get(i);
      if (w.equals(token)) {
        if (i + 1 < words.size() && !words.get(i + 1).startsWith("--")) i++;
        continue;
      }
      append(sb, quote(w));
    }
    return sb.toString();
  }

  public static String build(List<Param> ps, String[] values) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < ps.size() && i < values.length; i++) {
      Param p = ps.get(i);
      String v = values[i] == null ? "" : values[i].trim();
      // (A button row is never an argument.)
      if (!p.flag || v.length() == 0 || p.action != null) continue;
      if (!p.takesValue) {
        if (DrumMidiArgs.on(v)) append(sb, p.token);
        continue;
      }
      v = withoutOwnSwitch(p, v);
      if (v.length() == 0) continue;
      append(sb, p.token);
      append(sb, quote(v));
    }
    return sb.toString();
  }

  /**
   * The arguments given in order (files and values), from field values; empty optional ones end
   * the list. An output keeps what the arguments had, or its &lt;name&gt; so PyJav fills it in.
   */
  public static String ordered(List<Param> ps, String[] values, String extra) {
    List<String> before = orderedValues(ps, extra);
    StringBuilder sb = new StringBuilder();
    int k = 0;
    for (int i = 0; i < ps.size() && i < values.length; i++) {
      Param p = ps.get(i);
      if (p.flag) continue;
      String v = values[i] == null ? "" : values[i].trim();
      // An output PyJav names keeps what the arguments had, or its <name>. An optional one the
      // program names itself (CutWav's [output.wav]) is left out unless one was given.
      if (p.output && !p.optional) v = k < before.size() ? before.get(k) : "<" + p.token + ">";
      k++;
      if (v.length() == 0) {
        if (p.optional) break;
        v = "<" + p.token + ">";
      }
      append(sb, quote(v));
    }
    return sb.toString();
  }

  /** The new argument line: values in order, then switches. */
  public static String line(List<Param> ps, String[] values, String extra) {
    String a = ordered(ps, values, extra);
    String b = build(ps, values);
    if (a.length() == 0) return b;
    if (b.length() == 0) return a;
    return a + " " + b;
  }

  /**
   * A file or folder switch (vst_render's --plugin2, --dir2): its row can be left out of the run
   * with its file kept (the row's Use box unticked), so it is back with one tick.
   */
  public static boolean canTurnOff(Param p) {
    return p.flag && p.takesValue && (p.isFile() || p.dir || p.token.equals("--parts") || p.token.equals(BatchInput.TOKEN));
  }

  /**
   * Where the rows left out are kept beside the program's Params (its name with this after it), as
   * their switches ("--plugin2 C:\\VST\\Riot.vst3 --dir2 F:\\fills"): the Params saved for the run
   * have them not, so a run leaves them out; Params shows them again in their rows, unticked.
   */
  public static final String OFF_KEY = "#off";

  /** The saved Params with one switch's value set (the rest as they are). */
  public static String withValue(List<Param> ps, String saved, String token, String value) {
    String[] values = values(ps, saved, "");
    for (int i = 0; i < ps.size(); i++) if (ps.get(i).flag && ps.get(i).token.equals(token)) values[i] = value == null ? "" : value;
    return build(ps, values);
  }

  /** The Output name given in Params (a program's optional output: Sogni's [output.png]), kept beside its Params. */
  public static final String OUTPUT_KEY = "#output";
  public static final String LORA_OFF_NONE = "(none)";

  /**
   * The drop-out row's choices ({shown, value}): "(none)", then each LoRA of the --loras row's text (its default set when
   * empty, from the row's hint "empty: ...; ..."), shown as written, its value the LoRA without its strength.
   */
  public static List<String[]> loraOffChoices(String loras, String hint) {
    List<String[]> out = new ArrayList<String[]>();
    out.add(new String[] {LORA_OFF_NONE, ""});
    String text = loras == null ? "" : loras.trim();
    if (text.isEmpty() && hint != null && hint.startsWith("empty:")) {
      text = hint.substring(6);
      int semi = text.indexOf(';');
      if (semi >= 0) text = text.substring(0, semi);
    }
    if (text.trim().equalsIgnoreCase("none")) return out;
    for (String entry : text.split("[,;\\r\\n]+")) {
      String e = entry.trim();
      if (e.isEmpty()) continue;
      String name = e.replaceAll("(?:\\s*:\\s*|\\s+)-?\\d*\\.?\\d+$", "").trim();
      if (!name.isEmpty()) out.add(new String[] {e, name});
    }
    return out;
  }

  /** The Params' Output name (the program's optional output row), "" when none. */
  public static String outputValue(List<Param> ps, String[] values) {
    for (int i = 0; i < ps.size() && i < values.length; i++) {
      Param p = ps.get(i);
      if (!p.flag && p.output && p.optional) return values[i] == null ? "" : values[i].trim();
    }
    return "";
  }

  /**
   * A program selected again: its argument line from its usage (`filled`), with the Output name it was given
   * in Params last (Select program started it from the usage alone: the name was lost). `filled` as it is
   * when none was kept, or the program has no such row.
   */
  public static String withOutput(List<Param> ps, String filled, String kept) {
    return withOutput(ps, filled, kept, false);
  }

  /**
   * As above; `replace`: the kept name in place of the one the line has (a program picked from Select program's
   * list: its last run's line, but the Output name as its Params have it now; kept "" there clears it).
   */
  public static String withOutput(List<Param> ps, String filled, String kept, boolean replace) {
    if (replace && kept != null) {
      int at = -1;
      for (int i = 0; i < ps.size(); i++) if (!ps.get(i).flag && ps.get(i).output && ps.get(i).optional) at = at < 0 ? i : at;
      if (at < 0) return filled;
      String line = filled == null ? "" : filled;
      String[] values = values(ps, "", line);
      if ((values[at] == null ? "" : values[at].trim()).equals(kept.trim())) return filled;
      values[at] = kept.trim();
      return line(ps, values, line);
    }
    if (kept == null || kept.trim().isEmpty()) return filled;
    int at = -1;
    for (int i = 0; i < ps.size(); i++) if (!ps.get(i).flag && ps.get(i).output && ps.get(i).optional) at = at < 0 ? i : at;
    if (at < 0) return filled;
    String[] values = values(ps, "", filled == null ? "" : filled);
    if (values[at] != null && !values[at].trim().isEmpty()) return filled;
    values[at] = kept.trim();
    return line(ps, values, filled == null ? "" : filled);
  }

  /** The rows left out, switch → its file or folder, from what was kept beside the Params. */
  public static Map<String, String> offValues(List<Param> ps, String kept) {
    Map<String, String> out = new LinkedHashMap<String, String>();
    if (kept == null) return out;
    for (Map.Entry<String, String> e : read(ps, kept).entrySet()) {
      Param p = find(ps, e.getKey());
      if (p != null && canTurnOff(p) && e.getValue().length() > 0) out.put(e.getKey(), e.getValue());
    }
    return out;
  }

  /** The values the run is given: those of the rows left out (`off`) blank, so their switches are not in its arguments. */
  public static String[] withoutOff(List<Param> ps, String[] values, java.util.Set<String> off) {
    String[] out = values.clone();
    for (int i = 0; i < ps.size(); i++) if (off.contains(ps.get(i).token) && canTurnOff(ps.get(i))) out[i] = "";
    return out;
  }

  /** Only the rows left out (the others blank): what is kept beside the Params. */
  public static String[] onlyOff(List<Param> ps, String[] values, java.util.Set<String> off) {
    String[] out = new String[values.length];
    for (int i = 0; i < ps.size(); i++) out[i] = off.contains(ps.get(i).token) && canTurnOff(ps.get(i)) ? values[i] : "";
    return out;
  }

  /**
   * A remembered run's arguments put back in the field (a program picked again from Recent): with
   * Params saved, its own switches give way to them (the files kept), so a switch the Params have
   * unticked since (an instrument session) is not ticked again, nor run.
   */
  public static String withSaved(List<Param> ps, String args, String saved) {
    if (args == null) args = "";
    if (saved == null || ps == null || ps.isEmpty()) return args;
    String files = strip(ps, args);
    return line(ps, values(ps, saved, files), files);
  }

  /** Field values from saved switches and the current arguments (saved switches win). */
  public static String[] values(List<Param> ps, String saved, String extra) {
    Map<String, String> fromSaved = read(ps, saved);
    Map<String, String> fromArgs = read(ps, extra);
    List<String> inOrder = orderedValues(ps, extra);
    // The file arguments (song.mid) the Params were saved with, where the arguments have none: kept as the switches are.
    List<String> savedOrder = saved == null ? new ArrayList<String>() : orderedValues(ps, saved);
    String[] out = new String[ps.size()];
    int k = 0;
    for (int i = 0; i < ps.size(); i++) {
      Param p = ps.get(i);
      if (p.flag) {
        String v = saved != null && fromSaved.containsKey(p.token) ? fromSaved.get(p.token) : fromArgs.get(p.token);
        // A default-on switch starts ticked until the program's Params are saved (then the saved choice wins).
        if (v == null && saved == null && p.defaultOn && !p.takesValue) v = "1";
        out[i] = v == null ? "" : v;
      } else {
        String v = k < inOrder.size() ? inOrder.get(k) : "";
        if ((v.length() == 0 || v.startsWith("<")) && k < savedOrder.size()) v = savedOrder.get(k);
        k++;
        // A file of the wrong kind (another program's output.mid in a .wav slot) is not this one's.
        String has = ext(v);
        if (p.ext != null && !"any".equals(p.ext) && has != null && !kind(has).equals(kind(p.ext))) v = "";
        out[i] = v.startsWith("<") ? "" : v;
      }
    }
    return out;
  }

  /** Switch → value in the arguments ("1" for an on/off switch). */
  public static Map<String, String> read(List<Param> ps, String extra) {
    Map<String, String> out = new LinkedHashMap<String, String>();
    List<String> words = JavaRun.split(extra);
    for (int i = 0; i < words.size(); i++) {
      Param p = find(ps, words.get(i));
      if (p == null) continue;
      if (!p.takesValue) out.put(p.token, "1");
      else if (i + 1 < words.size() && !words.get(i + 1).startsWith("-")) out.put(p.token, words.get(++i));
    }
    return out;
  }

  /** The arguments that are not switches or their values, in order. */
  static List<String> orderedValues(List<Param> ps, String extra) {
    List<String> out = new ArrayList<String>();
    List<String> words = JavaRun.split(extra);
    for (int i = 0; i < words.size(); i++) {
      String w = words.get(i);
      if (w.startsWith("-")) {
        Param p = find(ps, w);
        if ((p == null || p.takesValue) && i + 1 < words.size() && !words.get(i + 1).startsWith("-")) i++;
        continue;
      }
      out.add(w);
    }
    return out;
  }

  /** The arguments without this program's switches. */
  public static String strip(List<Param> ps, String extra) {
    List<String> words = JavaRun.split(extra);
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < words.size(); i++) {
      Param p = find(ps, words.get(i));
      if (p != null && p.flag) {
        if (p.takesValue && i + 1 < words.size() && !words.get(i + 1).startsWith("-")) i++;
        continue;
      }
      append(sb, quote(words.get(i)));
    }
    return sb.toString();
  }

  /**
   * The run's arguments from the Arguments field and the program's saved Params: a switch of the
   * program's typed in the field (a --plugin added by hand) keeps its value; the saved Params give
   * the others. The field's file arguments stay as they are.
   */
  public static String merge(List<Param> ps, String extra, String saved) {
    if (ps == null || ps.isEmpty()) return DrumMidiArgs.merge(extra, saved);
    if (saved == null) return extra == null ? "" : extra.trim();
    StringBuilder sb = new StringBuilder(strip(ps, extra));
    append(sb, typed(ps, extra));
    append(sb, without(ps, saved, read(ps, extra).keySet()));
    return sb.toString();
  }

  /** The program's switches in the arguments (with their values), as typed. */
  public static String typed(List<Param> ps, String extra) {
    List<String> words = JavaRun.split(extra);
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < words.size(); i++) {
      Param p = find(ps, words.get(i));
      if (p == null || !p.flag) continue;
      append(sb, p.token);
      if (p.takesValue && i + 1 < words.size() && !words.get(i + 1).startsWith("-")) append(sb, quote(words.get(++i)));
    }
    return sb.toString();
  }

  /** The switches with the ones in `tokens` (and their values) left out. */
  static String without(List<Param> ps, String switches, java.util.Set<String> tokens) {
    List<String> words = JavaRun.split(switches);
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < words.size(); i++) {
      Param p = find(ps, words.get(i));
      boolean value = p != null && p.takesValue && i + 1 < words.size() && !words.get(i + 1).startsWith("-");
      if (p != null && tokens.contains(p.token)) {
        if (value) i++;
        continue;
      }
      append(sb, quote(words.get(i)));
      if (value) append(sb, quote(words.get(++i)));
    }
    return sb.toString();
  }

  private static Param find(List<Param> ps, String token) {
    for (Param p : ps) if (p.flag && p.token.equals(token)) return p;
    return null;
  }

  private static String quote(String v) {
    return JavaRun.quoteArg(v);
  }

  private static void append(StringBuilder sb, String s) {
    if (s == null || s.length() == 0) return;
    if (sb.length() > 0) sb.append(' ');
    sb.append(s);
  }
}
