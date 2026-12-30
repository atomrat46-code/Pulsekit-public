package pulsekit;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Avatar_Randomizer's Sogni writes them: the run writes a request for each character (Sogni_Request_<date>_<n>.txt); Pulsekit
 * then runs SogniChat once over them (its own Input folder run, its Params as they are: model, word lists, groups, Avatars tab),
 * Sogni writing each character, and SogniChat's answers sorted as always.
 */
public final class SogniWrites {
  private SogniWrites() {}

  public static final String TOKEN = "--sogni_writes";
  public static final String PREFIX = "Sogni_Request_";
  /** SogniChat's prompt for each request (the request is the attached text). */
  public static final String CHAT_PROMPT = "Write what the attached file asks for: only that, under its headings.";

  /** The requests a run wrote. */
  public static List<JavaRun.FileOut> requests(List<JavaRun.FileOut> files) {
    List<JavaRun.FileOut> out = new ArrayList<JavaRun.FileOut>();
    if (files != null) for (JavaRun.FileOut f : files) if (f != null && f.name != null && f.bytes != null && f.name.startsWith(PREFIX) && (f.name.endsWith(".prompt") || f.name.endsWith(".txt"))) out.add(f);
    return out;
  }

  /** Add after: each request's Custom action and Additional text ({action, extra}), by its name without the extension. */
  public static java.util.Map<String, String[]> afters(List<JavaRun.FileOut> files) {
    java.util.Map<String, String[]> out = new java.util.HashMap<String, String[]>();
    if (files != null) for (JavaRun.FileOut f : files) {
      if (f == null || f.name == null || f.bytes == null || !f.name.startsWith(PREFIX) || !f.name.endsWith(".after")) continue;
      String[] ae = {"", "", "", "", "", "", ""};
      for (String line : new String(f.bytes, java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
        if (line.startsWith("action\t")) ae[0] = line.substring(7).trim();
        else if (line.startsWith("extra\t")) ae[1] = line.substring(6).trim();
        else if (line.startsWith("frame\t")) ae[2] = line.substring(6).trim();
        else if (line.startsWith("film\t")) ae[3] = line.substring(5).trim();
        else if (line.startsWith("filmadd\t")) ae[4] = line.substring(8).trim();
        else if (line.startsWith("style\t")) ae[5] = line.substring(6).trim();
        else if (line.startsWith("groups\t")) ae[6] = (ae[6].isEmpty() ? "" : ae[6] + "; ") + line.substring(7).trim();
      }
      out.put(f.name.substring(0, f.name.length() - ".after".length()), ae);
    }
    // Each request the run wrote, with nothing to add after (no .after file): its own too, empty (only the run's own answers
    // become avatars: with .after files alone, the answers of the requests without one were left out, 4 avatars of 10).
    if (files != null) for (JavaRun.FileOut f : files) {
      if (f == null || f.name == null || !f.name.startsWith(PREFIX) || !f.name.endsWith(".prompt")) continue;
      String k = f.name.substring(0, f.name.length() - ".prompt".length());
      if (!out.containsKey(k)) out.put(k, new String[] {"", "", "", "", "", "", ""});
    }
    return out;
  }

  /** This run's requests with no answer among `answers` (their names, in order). */
  public static List<String> missing(List<JavaRun.FileOut> answers, java.util.Map<String, String[]> afters) {
    List<String> out = new ArrayList<String>();
    if (afters == null) return out;
    java.util.Set<String> answered = new java.util.HashSet<String>();
    if (answers != null) for (JavaRun.FileOut f : answers) {
      java.util.regex.Matcher m = REQUEST_NAME.matcher(f.name == null ? "" : f.name);
      if (m.find()) answered.add(m.group());
    }
    for (String k : new java.util.TreeSet<String>(afters.keySet())) if (!answered.contains(k)) out.add(k);
    return out;
  }

  /**
   * The missing requests' answers found in these folders (and their folders one down): a text file named after the request.
   * (SogniChat answered all 10, the run's own files held 5: a folder run gone on after Pulsekit was closed, its first answers saved
   * in the first part.)
   */
  public static List<JavaRun.FileOut> findAnswers(List<String> missing, java.io.File... dirs) {
    List<JavaRun.FileOut> out = new ArrayList<JavaRun.FileOut>();
    if (missing == null || missing.isEmpty()) return out;
    java.util.Set<String> left = new java.util.LinkedHashSet<String>(missing);
    for (java.io.File d : dirs) {
      if (d == null || !d.isDirectory()) continue;
      List<java.io.File> files = new ArrayList<java.io.File>();
      java.io.File[] kids = d.listFiles();
      if (kids == null) continue;
      for (java.io.File k : kids) {
        if (k.isFile()) files.add(k);
        else if (k.isDirectory()) {
          java.io.File[] more = k.listFiles();
          if (more != null) for (java.io.File m : more) if (m.isFile()) files.add(m);
        }
      }
      for (java.io.File f : files) {
        String n = f.getName();
        if (!n.toLowerCase(java.util.Locale.ROOT).endsWith(".txt") || f.length() > 2000000) continue;
        java.util.regex.Matcher m = REQUEST_NAME.matcher(n);
        if (!m.find() || !left.contains(m.group())) continue;
        try {
          out.add(new JavaRun.FileOut(n, java.nio.file.Files.readAllBytes(f.toPath())));
          left.remove(m.group());
        } catch (Exception ignored) {
          // not read
        }
      }
    }
    return out;
  }

  static final java.util.regex.Pattern REQUEST_NAME = java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(PREFIX) + "[0-9]+_[0-9]+_[0-9]+");
  static final java.util.regex.Pattern ACTION_SECTION = java.util.regex.Pattern.compile("(?is)(\\*\\*\\s*Action\\s*:?\\s*\\*\\*:?.*?)(\\s*\\n\\s*\\n\\s*\\*\\*|\\s*$)");

  /** The Film script section Sogni was asked for last ("**Film script:**" to the end). */
  static final java.util.regex.Pattern FILM_SECTION = java.util.regex.Pattern.compile("(?ims)^[ \\t]*(?:#+[ \\t]*)?(?:\\*\\*[ \\t]*Film\\s+script[ \\t]*:?[ \\t]*\\*\\*[ \\t]*:?|#+[ \\t]*Film\\s+script[ \\t]*:?|Film\\s+script[ \\t]*:[ \\t]*$)[ \\t]*(.*)$");

  /** An answer's film script ("" when none). */
  public static String filmScript(String text) {
    if (text == null) return "";
    java.util.regex.Matcher m = FILM_SECTION.matcher(text);
    return m.find() ? m.group(1).trim() : "";
  }

  /** The answer without its film script (the avatar and the sorting never see it). */
  public static String withoutFilmScript(String text) {
    if (text == null) return null;
    java.util.regex.Matcher m = FILM_SECTION.matcher(text);
    return m.find() ? text.substring(0, m.start()).replaceAll("\\s+$", "") + "\n" : text;
  }

  /** The film scripts of SogniChat's answers kept in the Film script table (a group by each request's role); how many were added. */
  public static int keepFilmScripts(List<JavaRun.FileOut> answers, java.util.Map<String, String[]> afters) {
    return keepFilmScripts(answers, afters, false);
  }

  /** Her Character section of an answer (her looks), "" when none. */
  static final java.util.regex.Pattern CHARACTER_SECTION = java.util.regex.Pattern.compile("(?is)\\*\\*\\s*Character\\s*:?\\s*\\*\\*\\s*:?\\s*(.*?)(?=\\n\\s*\\n\\s*(?:#+\\s*)?\\*\\*[^*\\n]{1,40}\\*\\*|$)");

  public static String appearanceOf(String text) {
    if (text == null) return "";
    java.util.regex.Matcher m = CHARACTER_SECTION.matcher(withoutFilmScript(text));
    return m.find() ? m.group(1).trim() : "";
  }

  /** The script with her appearance before it (Film script's version with her looks). */
  public static String withAppearance(String look, String script) {
    return look == null || look.trim().isEmpty() ? script : "Her appearance: " + look.trim().replaceAll("\\s*\\n\\s*", " ") + "\n\n" + script;
  }

  /** As above; `withLook`: a version with her appearance kept too (in "<role> (with appearance)"). */
  public static int keepFilmScripts(List<JavaRun.FileOut> answers, java.util.Map<String, String[]> afters, boolean withLook) {
    return keepFilmScripts(answers, afters, withLook, "");
  }

  /** The film scripts kept as --film_config says: its version with her appearance, its Custom additional text after the shots. */
  public static int keepFilmScripts(List<JavaRun.FileOut> answers, java.util.Map<String, String[]> afters, String filmConfig) {
    String video = ProgramParams.filmVideoProgram(filmConfig);
    filmVideo = video;
    filmDialog = !ProgramParams.filmNoSpeech(filmConfig);
    filmLastFrame = ProgramParams.filmLastFrame(filmConfig);
    try {
      return keepFilmScripts(answers, afters, "on".equals(ProgramParams.filmParts(filmConfig)[3]), ProgramParams.filmAdd(filmConfig));
    } finally {
      filmVideo = "";
      filmDialog = false;
      filmLastFrame = false;
    }
  }

  /** Extract last frame: the entries written now ask for their video's last frame. */
  static volatile boolean filmLastFrame;

  /** The lines said kept in the Action table's Dialog group (No speech unticked). */
  static volatile boolean filmDialog;

  /** A quoted line ("Yes."), with what it is said with: the sentence it is in ("She moans, \"Yes.\""), each once. */
  static final java.util.regex.Pattern QUOTED = java.util.regex.Pattern.compile("[\"\u201c]([^\"\u201c\u201d\n]{2,300})[\"\u201d]");

  public static List<String> dialogLines(String script) {
    List<String> out = new ArrayList<String>();
    if (script == null) return out;
    for (String line : script.split("\n")) {
      java.util.regex.Matcher m = QUOTED.matcher(line);
      while (m.find()) {
        // The sentence the quote is in: from the sentence's start before it to the quote's end (its "She says," with it).
        int from = m.start();
        while (from > 0 && ".!?:".indexOf(line.charAt(from - 1)) < 0) from--;
        String s = line.substring(from, m.end()).replaceAll("^[\\s*\\-]+", "").replaceAll("^(?i)(?:dialogue|dialog|sound|audio|voice(?:-over)?|vo)\\s*:\\s*", "").trim();
        if (s.length() > 400) s = line.substring(m.start(), m.end()).trim();
        if (!s.isEmpty() && !out.contains(s)) out.add(s);
      }
    }
    return out;
  }

  /** The program the scripts kept now go to with their pictures (Auto render the video), "" none. */
  static volatile String filmVideo = "";

  /** As above; `add`: a text put after the script's shots (Custom additional text), "" none. */
  public static int keepFilmScripts(List<JavaRun.FileOut> answers, java.util.Map<String, String[]> afters, boolean withLook, String add) {
    int n = 0;
    if (answers != null) for (JavaRun.FileOut f : answers) {
      String raw = TextReady.lastReply(TextReady.text(f.bytes));
      String script = filmScript(raw);
      if (script.isEmpty()) {
        // Auto render the video: this avatar gets no video; said in the video batch's log.
        if (!filmVideo.isEmpty()) Logs.filmMissed(AVATAR_OF.remove(f.name), "Sogni's answer had no film script (it may have refused or cut it short), so no video");
        continue;
      }
      if (add != null && !add.trim().isEmpty()) script = script.replaceAll("\\s+$", "") + "\n\n" + add.trim();
      // Custom additional text 1 or 2: the one of the Custom action text its avatar was given (Avatar_Randomizer says it in the .after).
      java.util.regex.Matcher an = REQUEST_NAME.matcher(f.name);
      String[] ae0 = afters != null && an.find() ? afters.get(an.group()) : null;
      // Custom action and Additional text: in the script too (the video's prompt), when Sogni's script left them out.
      if (ae0 != null) {
        String lo = loose(script);
        if (!ae0[0].isEmpty() && !lo.contains(loose(ae0[0]))) script = script.replaceAll("\\s+$", "") + "\n\n" + ae0[0].trim();
        if (ae0.length > 1 && !ae0[1].isEmpty() && !lo.contains(loose(ae0[1]))) script = script.replaceAll("\\s+$", "") + "\n\n" + ae0[1].trim();
      }
      if (ae0 != null && ae0.length > 4 && !ae0[4].isEmpty()) script = script.replaceAll("\\s+$", "") + "\n\n" + ae0[4].trim();
      String look = withLook ? appearanceOf(raw) : "";
      String role = "Film scripts";
      java.util.regex.Matcher rn = REQUEST_NAME.matcher(f.name);
      if (afters != null && rn.find()) {
        String[] ae = afters.get(rn.group());
        if (ae != null && ae.length > 3 && !ae[3].isEmpty()) role = ae[3];
      }
      if (AvatarGroups.addFilmScript(role, script, f.name)) n++;
      // No speech unticked: its lines said into the Action table's Dialog group.
      if (filmDialog) AvatarGroups.addDialogLines(dialogLines(script));
      String both = look.isEmpty() ? "" : withAppearance(look, script);
      if (!both.isEmpty()) AvatarGroups.addFilmScript(role + LOOK_GROUP, both, f.name);
      // Its own log entry too (File > Logs > Film scripts, written whatever Logging on says: data gathered), Render there.
      try {
        String avatar = AVATAR_OF.remove(f.name);
        File entry = Logs.put(Logs.FILMS, role + ": " + f.name, "Role: " + role + "\nAnswer: " + f.name + (avatar == null ? "" : "\n" + Logs.AVATAR_MARK + " " + avatar)
            + (filmLastFrame ? "\n" + Logs.LAST_FRAME_WANTED : "") + "\n\n" + Logs.SCRIPT_MARK + "\n" + script + (both.isEmpty() ? "" : "\n\n" + Logs.SCRIPT_LOOK_MARK + "\n" + both));
        // Its avatar's picture: noted in the entry (and its thumbnail kept) when it is rendered.
        if (entry != null && avatar != null) Logs.pictureWaits(avatar, entry, filmVideo, script);
        else if (entry == null && !filmVideo.isEmpty()) Logs.filmMissed(avatar, "its film script's log entry could not be written, so no video");
      } catch (Throwable ignored) {
        // the table has it
      }
    }
    return n;
  }

  /** The group of the scripts with her appearance: the role's, with this after it. */
  public static final String LOOK_GROUP = " (with appearance)";

  public static String filmSaid(int n) {
    return "Film scripts: " + n + " kept in the Film script table (Utils > Film Script Collections)";
  }

  /** A text for "is it in there": lower case, its spaces one, no * and quotes, no full stop at the end. */
  static String loose(String s) {
    return s == null ? "" : s.replaceAll("[*\"\u201c\u201d]", "").replaceAll("\\s+", " ").trim().replaceAll("[.!\\s]+$", "").toLowerCase(java.util.Locale.ROOT);
  }

  /**
   * An answer with its request's Custom action and Additional text, near its start (after Style and Framing): the render follows a
   * prompt's start most, and Sogni's answers are long (at their end they were left out of the pictures). Sogni wrote them in its
   * answer too: taken out there, not said twice.
   */
  public static String withAfter(String text, String[] ae) {
    if (ae == null) return text;
    String t = text.replaceAll("\\s+$", "");
    StringBuilder head = new StringBuilder();
    for (int k = 0; k < 2 && k < ae.length; k++) {
      String w = ae[k] == null ? "" : ae[k].trim();
      if (w.isEmpty()) continue;
      t = without(t, w);
      head.append(k == 0 ? "**What she does:** " : "").append(w).append("\n\n");
    }
    t = head + t;
    // Portrait: its Framing section first (the render follows a prompt's start most).
    if (ae.length > 2 && !ae[2].isEmpty()) t = "**Framing:** " + ae[2] + "\n\n" + t;
    // Art style (cartoon, anime...): first of all, said once more last, and the answer's photo words out (a photo model followed
    // them: most cartoon avatars came out as photos).
    if (ae.length > 5 && !ae[5].isEmpty()) {
      String style = Character.toUpperCase(ae[5].charAt(0)) + ae[5].substring(1);
      t = "**Style:** " + style + ". " + NOT_PHOTO + "\n\n" + withoutPhotoWords(t) + "\n\n**Style:** " + style + ", " + NOT_PHOTO_END;
    }
    return t + "\n";
  }

  /** Said with an art style, first and last. */
  public static final String NOT_PHOTO = "An illustration, not a photograph: not photorealistic, no real camera look.";
  static final String NOT_PHOTO_END = "an illustration, not a photo.";
  static final java.util.regex.Pattern PHOTO_WORDS = java.util.regex.Pattern.compile("(?i)\\b(?:(?:ultra|hyper|super)[- ]?)?(?:photo[- ]?realistic(?:ally)?|realistic|lifelike|life-like|true[- ]to[- ]life)\\b"
      + "|\\b(?:RAW )?photo(?:graph(?:ic|ed)?)?\\b|\\bphotography\\b|\\b\\d{2,3} ?mm(?: lens)?\\b|\\bDSLR\\b|\\bbokeh\\b|\\b[48]k\\b|\\bfilm grain\\b"
      + "|\\b(?:visible |skin )?pores\\b|\\bshallow depth of field\\b|\\bdepth of field\\b");

  /** An avatar's text for an art style: the words that make a render a photo taken out ("photo" made "picture"). */
  public static String withoutPhotoWords(String t) {
    java.util.regex.Matcher m = PHOTO_WORDS.matcher(t);
    StringBuffer sb = new StringBuffer();
    while (m.find()) {
      String w = m.group().toLowerCase(java.util.Locale.ROOT);
      String to = w.equals("photo") || w.equals("photograph") ? "picture" : w.equals("photographed") ? "drawn" : "";
      m.appendReplacement(sb, to);
    }
    m.appendTail(sb);
    // ("shot on an 85mm lens": its words left alone, out too.)
    return sb.toString().replaceAll("(?i)\\b(?:shot|taken|captured|filmed) (?:on|with)(?: (?:an?|the))?(?=\\s*[,.;]|\\s*$)", "").replaceAll("[ \\t]{2,}", " ").replaceAll("\\s+([,.;:])", "$1").replaceAll("([,;:])(?:\\s*[,;:])+", "$1")
        .replaceAll("(?m)^[ \\t]*[,;:][ \\t]*", "").replaceAll("\\(\\s*\\)", "");
  }

  /** The text without `w` where it is in it (case and full stop aside); as it is when it is not. */
  static String without(String t, String w) {
    String core = w.replaceAll("[.!\\s]+$", "");
    if (core.isEmpty()) return t;
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)" + java.util.regex.Pattern.quote(core) + "[.!]?").matcher(t);
    if (!m.find()) return t;
    String out = t.substring(0, m.start()) + t.substring(m.end());
    return out.replaceAll("[ \\t]{2,}", " ").replaceAll("(?m)^[ \\t]+$", "").replaceAll("\\n{3,}", "\n\n").trim();
  }

  /** A run's own folder for its requests (under the app's sogni folder). */
  public static File folder(File base) {
    String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(new java.util.Date());
    File dir = new File(new File(base, "from-randomizer"), "requests-" + stamp);
    for (int i = 2; dir.exists(); i++) dir = new File(new File(base, "from-randomizer"), "requests-" + stamp + "-" + i);
    return dir;
  }

  /**
   * The Auto-exclude list's own words (those you added and left on), as a line for each request: Sogni leaves them out from the
   * start, so Auto-exclude does not take whole sentences out after. "" when SogniChat's Auto-exclude is off (`set`) or none.
   */
  public static String avoidLine(String[] set) {
    if (set == null || set.length <= TextReady.F_AUTO || !TextReady.ON.equals(set[TextReady.F_AUTO])) return "";
    java.util.LinkedHashSet<String> words = new java.util.LinkedHashSet<String>();
    for (String w : TextReady.ADDED_WORDS) {
      if (w == null || w.trim().isEmpty() || TextReady.conversion(w) || TextReady.OFF_WORDS.contains(w)) continue;
      String plain = w.replace("*", "").trim();
      if (plain.length() > 1) words.add(plain);
      if (words.size() >= 120) break;
    }
    if (words.isEmpty()) return "";
    return "Do not mention any of these, not even to say she has none: " + String.join(", ", words) + ".";
  }

  /** The requests written into `dir`; how many. */
  public static int write(List<JavaRun.FileOut> requests, File dir) {
    return write(requests, dir, "");
  }

  /** As above, `avoid` (avoidLine) after each request. */
  public static int write(List<JavaRun.FileOut> requests, File dir, String avoid) {
    dir.mkdirs();
    int n = 0;
    for (JavaRun.FileOut f : requests) {
      try {
        // (A .prompt: asked about. A .txt in an input folder is an answer already to SogniChat, never sent to Sogni.)
        byte[] b = f.bytes;
        if (avoid != null && !avoid.isEmpty()) b = (new String(f.bytes, java.nio.charset.StandardCharsets.UTF_8).replaceAll("\\s+$", "") + "\n" + avoid + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        java.nio.file.Files.write(new File(dir, f.name.replaceAll("\\.txt$", ".prompt")).toPath(), b);
        n++;
      } catch (Exception ignored) {
        // left out
      }
    }
    return n;
  }

  /** SogniChat's arguments for them: its own as they are, the requests' folder its Input folder (all of them), its prompt the request's. */
  /**
   * Blend with other: the picture to send with each request (`ra`: Avatar_Randomizer's arguments), a video's first frame
   * read for it; null when Blend with other is off, no file is picked, or it cannot be read.
   */
  public static File blendPicture(List<String> ra) {
    if (ra == null || !ra.contains("--blend_other")) return null;
    String v = ChatFolder.arg(ra, "--blend_file");
    if (v == null || v.trim().isEmpty()) return null;
    File f = new File(v.trim());
    if (!f.isFile()) return null;
    if (FirstFrames.video(f.getName())) return FirstFrames.frameOf(f);
    return f;
  }

  /** Output's line for Blend with other: the picture sent, or why none. */
  public static String blendSaid(List<String> ra, File blend) {
    String v = ChatFolder.arg(ra, "--blend_file");
    if (blend != null) return "Blend with other: " + blend.getName() + (v != null && FirstFrames.video(v) ? " (the video's first frame)" : "") + " sent with each request";
    if (v == null || v.trim().isEmpty()) return "Blend with other: no picture or video picked, the requests sent without one";
    return "Blend with other: " + new File(v.trim()).getName() + " could not be read" + (FirstFrames.video(v) ? " (its first frame)" : "") + ", the requests sent without it";
  }

  /** The chat's question with a picture to blend with sent too (the request file is the one to answer). */
  public static final String CHAT_PROMPT_BLEND = "Write what the attached text file asks for: only that, under its headings. The attached picture is the one its blend line names.";

  /** As below, with Blend with other's picture sent with each request (null: none). */
  public static List<String> chatArgs(List<String> argv, File dir, int n, File blend) {
    blendSent = blend != null;
    blendPictureName = blend == null ? null : blend.getName();
    List<String> out = chatArgs(argv, dir, n);
    if (blend == null) return out;
    int p = out.lastIndexOf("--prompt");
    if (p >= 0 && p + 1 < out.size()) out.set(p + 1, CHAT_PROMPT_BLEND);
    DownloadMove.takeValue(out, "--file2");
    out.add("--file2");
    out.add(blend.getAbsolutePath());
    return out;
  }

  public static List<String> chatArgs(List<String> argv, File dir, int n) {
    List<String> out = new ArrayList<String>(argv);
    BatchInput.strip(out);
    for (String t : new String[] {"--input_dir", "--prompt", "--max_files", "--done_key", "--dir_file"}) DownloadMove.takeValue(out, t);
    while (out.remove("--subfolders")) {
      // all of them
    }
    while (out.remove("--skip_done")) {
      // a new folder
    }
    out.add("--prompt");
    out.add(CHAT_PROMPT);
    out.add("--input_dir");
    out.add(dir.getAbsolutePath());
    out.add("--max_files");
    out.add(String.valueOf(Math.max(1, n)));
    // An answer without its **Character** section (incomplete: no avatar) asked again, twice at most.
    out.add("--require_section");
    out.add("Character");
    out.add("--section_retries");
    out.add("2");
    return out;
  }

  /** SogniChat's answers as Avatar_Randomizer's avatars: {Random_Avatar_<date>_<n>.txt, the answer processed as SogniChat's are}. */
  /** Into groups by trait: an avatar's groups ("Anime; Nordic; Red hair"), by its name; taken by traitGroups. */
  public static final java.util.Map<String, String> TRAIT_GROUPS = new java.util.concurrent.ConcurrentHashMap<String, String>();

  /** The avatars ({name, text}) into the groups of their traits, in `program`'s groups; how many went in. */
  public static int traitGroups(List<String[]> avatars, String program) {
    int n = 0;
    lastCharacters = 0;
    if (avatars == null) return 0;
    try {
      for (String[] r : avatars) {
        // Blend with other: the blended character alone (its Character section) into Blended characters too.
        String ch = BLENDED_TEXT.get(r[0]);
        if (ch != null && String.valueOf(AvatarGroups.add(program == null || program.trim().isEmpty() ? "Avatar_Randomizer" : program.trim(), BLENDED_CHARACTERS,
            characterName(r[0]), characterFile(ch), false)).startsWith("Sent")) lastCharacters++;
        String gs = TRAIT_GROUPS.remove(r[0]);
        if (gs == null) continue;
        for (String g : gs.split(";")) {
          if (g.trim().isEmpty()) continue;
          if (String.valueOf(AvatarGroups.add(program == null || program.trim().isEmpty() ? "Avatar_Randomizer" : program.trim(), g.trim(), r[0], r[1], false)).startsWith("Sent")) n++;
        }
      }
    } catch (Exception ignored) {
      // the avatars are written still
    } finally {
      try {
        AvatarGroups.finish();
      } catch (Exception ignored) {
        // saved with the next write
      }
    }
    return n;
  }

  /** Blend with other's group; whether its picture went with this run's requests (chatArgs). */
  public static final String BLENDED = "Blended", BLENDED_CHARACTERS = "Blended characters";
  /** How many blended characters the last traitGroups put into Blended characters. */
  public static volatile int lastCharacters;
  public static volatile boolean blendSent;
  /** The picture sent (its file's name), and the avatars Sogni blended with it (their names): the render's batch log marks them. */
  public static volatile String blendPictureName;
  /** Each blended avatar's character text (its Character section only), by its name: in the render's batch log. */
  public static final java.util.Map<String, String> BLENDED_TEXT = new java.util.concurrent.ConcurrentHashMap<String, String>();

  /** Each blended character's own text file (Random_Avatar_..._1_character.txt): where it was saved, by its avatar's name. */
  public static final java.util.Map<String, String> BLENDED_FILE = new java.util.concurrent.ConcurrentHashMap<String, String>();

  /** A blended avatar's character file's name: "Random_Avatar_261229_1_1.txt" gives "Random_Avatar_261229_1_1_character.txt". */
  public static String characterName(String avatarName) {
    return avatarName.replaceAll("\\.txt$", "") + "_character.txt";
  }

  /** Render blended characters: the avatars to render with each blended character's own text after its avatar. */
  public static List<String[]> withCharacters(List<String[]> avatars, List<String> ra) {
    if (avatars == null || !renderCharacter(ra)) return avatars;
    List<String[]> out = new ArrayList<String[]>();
    for (String[] r : avatars) {
      out.add(r);
      String ch = characterFor(r[0], ra);
      if (ch != null) out.add(new String[] {characterName(r[0]), characterFile(ch)});
    }
    return out;
  }

  /** How many of these are avatars (a blended character's own text not counted). */
  public static int avatarsOnly(List<String[]> rows) {
    int n = 0;
    if (rows != null) for (String[] r : rows) if (!r[0].endsWith("_character.txt")) n++;
    return n;
  }

  /** The first `n` avatars, each with its blended character's text when it has one. */
  public static List<String[]> firstAvatars(List<String[]> rows, int n) {
    List<String[]> out = new ArrayList<String[]>();
    int k = 0;
    for (String[] r : rows) {
      boolean ch = r[0].endsWith("_character.txt");
      if (!ch && k >= n) break;
      if (!ch) k++;
      out.add(r);
    }
    return out;
  }

  /** Each avatar's character (its Character section, cleaned), by its name: Auto render separate character's. */
  public static final java.util.Map<String, String> CHARACTER_TEXT = new java.util.concurrent.ConcurrentHashMap<String, String>();

  /** Auto render separate character (Render blended characters' saved Params too). */
  public static boolean renderCharacter(List<String> ra) {
    return ra != null && (ra.contains("--render_character") || ra.contains("--render_blended"));
  }

  /** The character text kept for an avatar: its blended character, else (Auto render separate character) its own; null when none. */
  public static String characterFor(String name, List<String> ra) {
    String b = BLENDED_TEXT.get(name);
    if (b != null) return b;
    // (The old Render blended characters: the blended ones only.)
    return ra != null && ra.contains("--render_character") ? CHARACTER_TEXT.get(name) : null;
  }

  /** A blended character's text cleaned as the avatars are (SogniChat's Auto-exclude and Skip sentences with, as `set` has them). */
  public static String cleanCharacter(String ch, String[] set) {
    String c = ch;
    if (set != null && set.length > TextReady.F_AUTO && TextReady.ON.equals(set[TextReady.F_AUTO])) c = TextReady.autoExclude(c);
    if (set != null && set.length > TextReady.F_SKIP && set[TextReady.F_SKIP] != null && !set[TextReady.F_SKIP].trim().isEmpty())
      c = TextReady.skipSentences(c, TextReady.needles(set[TextReady.F_SKIP]));
    return c == null ? "" : c.trim();
  }

  /** A blended character's file's text: its Character section, under its heading (a prompt of its own). */
  public static String characterFile(String character) {
    return "**Character:**\n" + character.trim() + "\n";
  }

  /** The heading of a section ("**Character:**", "## Action", "Character:"), its name in group 1. */
  static final java.util.regex.Pattern SECTION_HEAD = java.util.regex.Pattern.compile("(?m)^[ \\t]*(?:#+[ \\t]*)?(?:[*\\-+][ \\t]+)?\\*\\*[ \\t]*([^*\\n:]{1,40}?)[ \\t]*:?[ \\t]*\\*\\*[ \\t]*:?|(?m)^[ \\t]*#+[ \\t]*([^\\n:]{1,40}):?[ \\t]*$");

  static final String NOT_CHARACTER = "action|actions|pose|posture|background|setting|scene|framing|camera|style|film script|what she does|lighting|place|environment|composition";

  /** A heading at the start of its line, not a field inside a section ("*   **Hair:**"). */
  static boolean isTopHeading(String text, java.util.regex.Matcher m) {
    String head = text.substring(m.start(), m.end()).replaceAll("^[ \\t]+", "");
    return head.startsWith("**") || head.startsWith("#");
  }

  /** The avatar's Character section alone (her look, without her action, pose or the place); "" when it has none. */
  public static String characterOf(String text) {
    if (text == null) return "";
    java.util.regex.Matcher m = SECTION_HEAD.matcher(text);
    int from = -1;
    while (m.find()) {
      String h = (m.group(1) != null ? m.group(1) : m.group(2)).trim().toLowerCase(java.util.Locale.ROOT);
      if (from >= 0) {
        // (A field inside it, "**Hair:**", stays: only a section of its own ends it.)
        if (h.matches("action|actions|pose|posture|background|setting|scene|framing|camera|style|film script|what she does|lighting|place|environment")) return text.substring(from, m.start()).trim();
        continue;
      }
      if (h.matches("character|her character|the character")) from = m.end();
    }
    return from < 0 ? "" : text.substring(from).trim();
  }

  public static final java.util.Set<String> BLENDED_NAMES = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());

  /** The answer's "Blend: used" / "Blend: not used" line (Avatar_Randomizer's blend line asks for it). */
  static final java.util.regex.Pattern BLEND_LINE = java.util.regex.Pattern.compile("(?im)^[ \\t*#>_-]*blend\\s*:?\\s*\\**\\s*(not\\s+used|used)\\b[^\\n]*\\n?");
  /** Sogni saying it could not see or use the picture, or a filter's refusal. (Not "filtered" alone: "light filtered through the
   * curtains" left half of the blended avatars without their characters.) */
  static final java.util.regex.Pattern BLEND_FAILED = java.util.regex.Pattern.compile("(?is)\\b(?:can(?:no|')t|unable\\s+to|could\\s*n[o']t|not\\s+able\\s+to|don'?t\\s+see|do\\s+not\\s+see)\\s+(?:\\w+\\s+){0,3}?(?:see|view|open|access|process|analy[sz]e|read|look\\s+at|describe)\\s+(?:\\w+\\s+){0,3}?(?:image|picture|photo|attachment)"
      + "|\\bno\\s+(?:image|picture|photo)\\s+(?:was\\s+|is\\s+)?(?:attached|provided|included|visible|shown)|\\b(?:image|picture|photo)\\s+(?:was|is)\\s+(?:not|n't)\\s+(?:attached|provided|visible|available|shown)"
      + "|\\b(?:content|safety)\\s+(?:filter|policy|guidelines?)\\b");

  /**
   * This run's requests whose answer is no use (no answer, no **Character** section, or nothing left once SogniChat's settings
   * cleaned it): asked once more in a run of their own (`set`: SogniChat's Document ready settings).
   */
  public static List<String> unusable(List<JavaRun.FileOut> answers, String[] set, java.util.Map<String, String[]> afters) {
    List<String> out = new ArrayList<String>();
    if (afters == null || afters.isEmpty()) return out;
    java.util.Set<String> good = new java.util.HashSet<String>();
    if (answers != null) for (JavaRun.FileOut f : answers) {
      java.util.regex.Matcher m = REQUEST_NAME.matcher(f.name == null ? "" : f.name);
      if (!m.find() || !afters.containsKey(m.group())) continue;
      String reply = BLEND_LINE.matcher(TextReady.lastReply(TextReady.text(f.bytes))).replaceAll("");
      if (characterOf(reply).replaceAll("[^\\p{L}]", "").length() < 3) continue;
      if (TextReady.result(withoutFilmScript(reply), set).trim().isEmpty()) continue;
      good.add(m.group());
    }
    for (String k : new java.util.TreeSet<String>(afters.keySet())) if (!good.contains(k)) out.add(k);
    return out;
  }

  /** Those requests' files (Sogni_Request_..._n.prompt) copied from `from` into `to`; how many. */
  public static int copyRequests(File from, File to, List<String> keys) {
    int n = 0;
    File[] kids = from == null ? null : from.listFiles();
    if (kids == null) return 0;
    to.mkdirs();
    for (File f : kids) {
      java.util.regex.Matcher m = REQUEST_NAME.matcher(f.getName());
      if (!f.isFile() || !m.find() || !keys.contains(m.group())) continue;
      try {
        java.nio.file.Files.copy(f.toPath(), new File(to, f.getName()).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        n++;
      } catch (Exception ignored) {
        // not asked again
      }
    }
    return n;
  }

  /** The answers whose request is not among `keys` (those kept from the first run while the others are asked again). */
  public static List<JavaRun.FileOut> without(List<JavaRun.FileOut> answers, List<String> keys) {
    List<JavaRun.FileOut> out = new ArrayList<JavaRun.FileOut>();
    if (answers != null) for (JavaRun.FileOut f : answers) {
      java.util.regex.Matcher m = REQUEST_NAME.matcher(f.name == null ? "" : f.name);
      if (m.find() && keys.contains(m.group())) continue;
      out.add(f);
    }
    return out;
  }

  /** Output's line for the requests asked again. */
  public static String askedAgainSaid(int n) {
    return "Sogni writes them: " + n + " answer" + (n == 1 ? "" : "s") + " of no use (no **Character** section, or empty once cleaned): asked again";
  }

  /** How many times SogniChat asked each request (its folder run's "asking again (try n of m)" lines), by the request's name. */
  public static final java.util.Map<String, Integer> TRIES = new java.util.concurrent.ConcurrentHashMap<String, Integer>();

  /** The tries read from SogniChat's run log ("=== File k of n: Sogni_Request_... ===" then its "try n of m" lines). */
  public static void triesFrom(String log) {
    TRIES.clear();
    if (log == null) return;
    String at = null;
    java.util.regex.Pattern tryLine = java.util.regex.Pattern.compile("asking again \\(try (\\d+) of \\d+\\)");
    for (String line : log.split("\n")) {
      if (line.startsWith("=== File ")) {
        java.util.regex.Matcher m = REQUEST_NAME.matcher(line);
        at = m.find() ? m.group() : null;
        continue;
      }
      java.util.regex.Matcher t = tryLine.matcher(line);
      if (at != null && t.find()) TRIES.put(at, Integer.valueOf(t.group(1)));
    }
  }

  /** " (after n tries)" for an answer whose request SogniChat asked more than once; "" otherwise. */
  static String triesSaid(String answerName) {
    java.util.regex.Matcher m = REQUEST_NAME.matcher(answerName == null ? "" : answerName);
    Integer n = m.find() ? TRIES.get(m.group()) : null;
    return n == null ? "" : " (after " + n + " tries)";
  }

  /** Why an avatar got no blended character, one line each (Output and the Errors log): the last avatars() call's. */
  public static final List<String> BLEND_NOTES = new java.util.concurrent.CopyOnWriteArrayList<String>();

  /** Why Sogni's answer is taken as not blended: its own line, or its words (quoted). */
  static String blendWhyNot(String reply) {
    java.util.regex.Matcher m = BLEND_LINE.matcher(reply == null ? "" : reply);
    if (m.find()) return "Sogni wrote \"" + m.group().trim() + "\"";
    java.util.regex.Matcher f = BLEND_FAILED.matcher(reply == null ? "" : reply);
    if (f.find()) return "its answer says \"" + f.group().trim() + "\" (no Blend: line)";
    return "no reason found";
  }

  /** Output's lines for the avatars without a blended character ("" when none). */
  public static String blendNotesSaid() {
    if (BLEND_NOTES.isEmpty()) return null;
    return "Blend with other: " + BLEND_NOTES.size() + " avatar" + (BLEND_NOTES.size() == 1 ? "" : "s") + " without a blended character:\n  " + String.join("\n  ", BLEND_NOTES);
  }

  /** Whether Sogni used the blend picture: its own line says so; without it, no word of not seeing it (or of a filter). */
  public static boolean blendUsed(String reply) {
    if (reply == null) return false;
    java.util.regex.Matcher m = BLEND_LINE.matcher(reply);
    if (m.find()) return !m.group(1).toLowerCase(java.util.Locale.ROOT).startsWith("not");
    return !BLEND_FAILED.matcher(reply).find();
  }

  /** "Anime; Blended; Red hair" without `group`. */
  static String withoutGroup(String groups, String group) {
    StringBuilder sb = new StringBuilder();
    for (String g : groups.split(";")) {
      if (g.trim().isEmpty() || g.trim().equalsIgnoreCase(group)) continue;
      sb.append(sb.length() == 0 ? "" : "; ").append(g.trim());
    }
    return sb.toString();
  }

  /** Whether the avatars' groups from their .after are put in: Into groups by trait, or Blend with other (its Blended group, its picture sent). */
  public static boolean groupsWanted(List<String> ra) {
    return ra != null && (ra.contains("--trait_groups") || ra.contains("--blend_other") && blendSent);
  }

  /** What putting them in said: Into groups by trait's words, or Blend with other's alone. */
  public static String groupsSaid(int n, List<String> ra) {
    String chars = lastCharacters == 0 ? "" : "; " + lastCharacters + " character" + (lastCharacters == 1 ? "" : "s") + " into Blended characters";
    if (ra != null && ra.contains("--trait_groups")) return traitGroupsSaid(n) + chars;
    return "Blend with other: " + n + " avatar" + (n == 1 ? "" : "s") + " into the Blended group" + chars;
  }

  public static String traitGroupsSaid(int n) {
    return "Into groups by trait: " + n + " avatar group entr" + (n == 1 ? "y" : "ies") + " (Anime, Red hair, Glasses... in Avatar_Randomizer's groups)";
  }

  /** An answer's avatar (its Random_Avatar file name), by the answer's name. */
  public static final java.util.Map<String, String> AVATAR_OF = new java.util.concurrent.ConcurrentHashMap<String, String>();

  public static List<String[]> avatars(List<JavaRun.FileOut> answers, String[] set) {
    return avatars(answers, set, null);
  }

  /** As above, with each request's Custom action and Additional text added (Add after), found by the request's name in the answer's. */
  public static List<String[]> avatars(List<JavaRun.FileOut> answers, String[] set, java.util.Map<String, String[]> afters) {
    List<String[]> out = new ArrayList<String[]>();
    LEFT_OUT.clear();
    BLEND_NOTES.clear();
    CHARACTER_TEXT.clear();
    String stamp = new java.text.SimpleDateFormat("yyMMdd_HHmmss", java.util.Locale.ROOT).format(new java.util.Date());
    for (JavaRun.FileOut f : answers) {
      // Only the answers to this run's own requests (their .after files): any other text the run's folder had (an earlier
      // run's answers) was an avatar too, and Auto render rendered 118 of them.
      if (afters != null && !afters.isEmpty()) {
        java.util.regex.Matcher own = REQUEST_NAME.matcher(f.name == null ? "" : f.name);
        if (!own.find() || !afters.containsKey(own.group())) {
          LEFT_OUT.add(f.name + ": not an answer to this run's requests");
          continue;
        }
      }
      // (Sogni's reply only, whatever SogniChat's Document ready settings: the request before it is no avatar.)
      String reply = TextReady.lastReply(TextReady.text(f.bytes));
      // Blend with other: whether Sogni used the picture (its "Blend: used" line, else no word of not seeing it); the line itself out.
      // (A clear **Character** section with something in it, or Sogni's answer is incomplete: no avatar of it.)
      if (characterOf(reply).replaceAll("[^\\p{L}]", "").length() < 3) {
        LEFT_OUT.add(f.name + ": no **Character** section in Sogni's answer" + triesSaid(f.name) + " (incomplete: no avatar made of it)");
        continue;
      }
      boolean blended = blendSent && blendUsed(reply);
      String notBlended = blendSent && !blended ? blendWhyNot(reply) : null;
      reply = BLEND_LINE.matcher(reply).replaceAll("");
      String t = TextReady.result(withoutFilmScript(reply), set).trim();
      if (t.isEmpty()) {
        LEFT_OUT.add(f.name + ": " + (reply.trim().isEmpty() ? "Sogni's answer is empty" : withoutFilmScript(reply).trim().isEmpty() ? "only a film script in it, no avatar"
            : "nothing left once SogniChat's Document ready settings (Auto-exclude, sections) cleaned it"));
        continue;
      }
      if (afters != null && !afters.isEmpty()) {
        java.util.regex.Matcher rn = REQUEST_NAME.matcher(f.name);
        if (rn.find()) t = withAfter(t, afters.get(rn.group())).trim();
      }
      String name = "Random_Avatar_" + stamp + "_" + (out.size() + 1) + ".txt";
      // Its character (its Character section from Sogni's answer, cleaned): Auto render separate character renders it too.
      String own = characterOf(reply);
      if (own.isEmpty()) own = characterOf(t);
      own = own.isEmpty() ? "" : cleanCharacter(own, set);
      if (own.replaceAll("[^\\p{L}]", "").length() >= 3) CHARACTER_TEXT.put(name, own);
      // Into groups by trait: the groups its request named.
      if (afters != null) {
        java.util.regex.Matcher gn = REQUEST_NAME.matcher(f.name);
        String[] ga = gn.find() ? afters.get(gn.group()) : null;
        if (ga != null && ga.length > 6 && !ga[6].isEmpty()) {
          // (Blended only when its picture was sent with the requests: not read, the avatar is no blend.)
          String gs = blended ? ga[6] : withoutGroup(ga[6], BLENDED);
          if (blended && !gs.equals(withoutGroup(gs, BLENDED))) {
            BLENDED_NAMES.add(name);
            // (From Sogni's own answer: SogniChat's Document ready settings may have changed the avatar text's headings.)
            String ch = characterOf(reply);
            if (ch.isEmpty()) ch = characterOf(t);
            // Cleaned as the avatar text is: Auto-exclude's spoiling sentences and Skip sentences with's out.
            if (!ch.isEmpty()) {
              ch = cleanCharacter(ch, set);
              if (ch.replaceAll("[^\\p{L}]", "").length() < 3) ch = "";
            }
            if (!ch.isEmpty()) BLENDED_TEXT.put(name, ch);
            else BLEND_NOTES.add(name + ": no character text found in it" + triesSaid(f.name));
          } else if (notBlended != null && ga[6].contains(BLENDED)) BLEND_NOTES.add(name + ": not blended, " + notBlended);
          if (!gs.isEmpty()) TRAIT_GROUPS.put(name, gs);
        }
      }
      // (Its film script's log entry: the avatar's picture shown with it once rendered.)
      if (f.name != null) AVATAR_OF.put(f.name, name);
      out.add(new String[] {name, t + "\n"});
    }
    return out;
  }

  /** The answers avatars() left out last, each with why ("name: reason"). */
  public static final List<String> LEFT_OUT = new java.util.concurrent.CopyOnWriteArrayList<String>();

  /** "Sogni writes them: 2 of 10 answers became avatars; left out: ..." (null when none was left out). */
  public static String leftOutSaid(int answers) {
    if (LEFT_OUT.isEmpty()) return null;
    return "Sogni writes them: " + (answers - LEFT_OUT.size()) + " of " + answers + " answers became avatars; left out: " + String.join("; ", LEFT_OUT);
  }

  public static String madeSaid(int n) {
    return "Sogni writes them: " + n + " avatar" + (n == 1 ? "" : "s") + " written by Sogni (Random_Avatar files; Avatar db and Auto render as Avatar_Randomizer's Params say)";
  }

  public static String said(int n) {
    return "Sogni writes them: SogniChat asks Sogni " + n + " character" + (n == 1 ? "" : "s") + " (its Params: model, word lists, groups); its answers are sorted as SogniChat's are";
  }
}
