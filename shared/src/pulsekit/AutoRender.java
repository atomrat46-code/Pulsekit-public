package pulsekit;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * SogniChat's Auto render (--auto_render): its answer (one, when Document ready closes, as shown there; an
 * input folder's each) as the prompt of its Send to program (--send_program), rendered with that program's
 * Params as they are (aspect, width, height...), one run an answer as a batch (Stop batch ends it). Each
 * run's Params are put back as they were after it, the prompt too. Without a Send to program it is left out.
 */
public final class AutoRender {
  private AutoRender() {}

  /** SogniChat's Use the renderer's LoRA drop-out: Auto render's runs leave out the LoRA its program's Leave one LoRA out picked (off: all). */
  public static final String USE_LORA_OFF = "--use_lora_off";
  public static final String USE_LORA_OFF_LABEL = "Use the renderer's LoRA drop-out: Auto render leaves out the LoRA picked in the program's Leave one LoRA out (unticked: all its LoRAs)";
  public static volatile boolean useLoraOff;

  /** The run's Use the renderer's LoRA drop-out taken off its arguments. */
  public static void takeUseLoraOff(List<String> argv) {
    boolean on = false;
    if (argv != null) while (argv.remove(USE_LORA_OFF)) on = true;
    useLoraOff = on;
  }

  /** The program Auto render renders with ("SogniPadd.java"), or null (not ticked, or no Send to program). */
  public static String target(List<String> argv) {
    if (noRender || argv == null || argv.contains(NO_RENDER) || !argv.contains("--auto_render")) return null;
    String p = ChatFolder.arg(argv, "--send_program");
    return p == null ? null : SogniSections.app(p.replaceAll("(?i)\\.java$", "") + ".java") + ".java";
  }

  /** One answer's Params for the program: its Params with the answer as the prompt (its input folder's rows left out). */
  public static String paramsFor(List<ProgramParams.Param> ps, String saved, String text) {
    String[] values = ProgramParams.values(ps, saved == null ? "" : saved, "");
    for (int i = 0; i < ps.size() && i < values.length; i++) {
      ProgramParams.Param p = ps.get(i);
      if (java.util.Arrays.asList(FolderRuns.OWN).contains(p.token)) values[i] = "";
      else if (p.flag && p.token.equals("--prompt")) values[i] = ProgramParams.oneLine(text);
      else if (p.token.equals("--lora_off") && !useLoraOff) values[i] = "";
    }
    // The program's Batch prompt after the answer (SogniChat's) it was given.
    return Chain.addBatch(ps, ProgramParams.build(ps, values));
  }

  /** The batch: each answer ({its file's name, its text}) rendered by `program`; null when there is none. */
  public static BatchQueue start(String program, List<ProgramParams.Param> ps, String saved, List<String[]> answers) {
    return start(program, ps, saved, answers, false);
  }

  /**
   * An avatar text's Params: the program's with the text and the Avatar render background as the prompt; its Batch prompt
   * and reference pictures left out (they brought scenes into the avatar's pictures).
   */
  public static String paramsForAvatar(List<ProgramParams.Param> ps, String saved, String text, String background) {
    String[] values = ProgramParams.values(ps, saved == null ? "" : saved, "");
    for (int i = 0; i < ps.size() && i < values.length; i++) {
      ProgramParams.Param p = ps.get(i);
      if (java.util.Arrays.asList(FolderRuns.OWN).contains(p.token) || p.token.equals("--lora_off") && (!useLoraOff || AnswerParts.noLoras) || REFERENCE.matcher(p.token).matches() || p.token.equals(Chain.BATCH_PROMPT) || p.token.equals(Chain.BATCH_TEXT)) values[i] = "";
      else if (p.flag && p.token.equals("--prompt")) values[i] = ProgramParams.oneLine(AnswerParts.avatarPrompt(text, background));
      // No LoRAs in avatar and background renders: none of the program's.
      else if (AnswerParts.noLoras && p.flag && p.token.equals("--loras")) values[i] = "none";
      // Model for avatar and background renders: that one, not the program's.
      else if (!AnswerParts.avatarModel.isEmpty() && p.flag && p.token.equals("--model")) values[i] = AnswerParts.avatarModel;
    }
    // An art style's avatar (its text starts with Style): the style model (a photo model drew photos); its LoRAs kept (the action
    // needs them).
    String sm = styleModel;
    if (sm != null && !sm.equals("same") && text != null && text.trim().startsWith("**Style:**")) {
      for (int i = 0; i < ps.size() && i < values.length; i++) {
        ProgramParams.Param p = ps.get(i);
        if (p.flag && p.token.equals("--model")) values[i] = sm.isEmpty() ? STYLE_MODEL_DEFAULT : sm;
      }
    }
    return ProgramParams.build(ps, values);
  }

  /** The model for Avatar_Randomizer's avatars with an art style, by its NSFW box ("same": not changed; null: not Avatar_Randomizer's render). */
  public static volatile String styleModel;
  /** By NSFW: Avatar_Randomizer's NSFW box (--style_nsfw) ticked, this; unticked, STYLE_MODEL_SFW. */
  public static final String STYLE_MODEL_DEFAULT = "dark-beast-krea2", STYLE_MODEL_SFW = "qwen-2512";

  /** The model "By NSFW" picks. */
  public static String styleModelByNsfw(boolean nsfw) {
    return nsfw ? STYLE_MODEL_DEFAULT : STYLE_MODEL_SFW;
  }

  /** What an avatar render's prompt ends with: Clean dry skin's words (when ticked), then the Avatar render background. */
  public static String avatarEnd() {
    String bg = AnswerParts.avatarBackground;
    if (!AnswerParts.cleanSkin) return bg;
    return bg == null || bg.isEmpty() ? AnswerParts.CLEAN_SKIN_TEXT : AnswerParts.CLEAN_SKIN_TEXT + ", " + bg;
  }

  /** A reference picture's row (--ref1, --image2, --reference, --persona...). */
  static final java.util.regex.Pattern REFERENCE = java.util.regex.Pattern.compile("--(?:ref|image|reference|refimage|ref_image|persona)\\w*");

  static BatchQueue start(String program, List<ProgramParams.Param> ps, String saved, List<String[]> answers, boolean avatars) {
    List<String> params = new ArrayList<String>(), labels = new ArrayList<String>(), outs = new ArrayList<String>(), dirs = new ArrayList<String>();
    for (String[] a : answers) {
      if (a[1] == null || a[1].trim().isEmpty()) continue;
      // (A background text as it is: only the Background render ending after it, when ticked.)
      boolean background = avatars && a.length > 3 && "background".equals(a[3]);
      params.add(avatars ? paramsForAvatar(ps, saved, a[1], background ? AnswerParts.backgroundEndFor(a[1]) : avatarEnd()) : paramsFor(ps, saved, a[1]));
      labels.add(a[0]);
      outs.add(a.length > 2 ? a[2] : null);
      // Avatar folder / Background folder (the Avatars tab): the render's picture there.
      dirs.add(avatars ? AnswerParts.outFor(!background) : "");
    }
    if (params.isEmpty()) return null;
    BatchQueue q = BatchQueue.files(program, ps, params, labels, labels, null);
    if (q != null) {
      q.outNames.addAll(outs);
      q.outDirs.addAll(dirs);
      q.chatAuto = true;
      q.notes.add("Auto render: SogniChat's answer" + (labels.size() == 1 ? "" : "s") + " as " + SogniSections.app(program) + "'s prompt; its Params put back after each run");
    }
    return q;
  }

  /** The program's saved Params with one row's value set (a film script's Render: its --duration). */
  public static String withValue(List<ProgramParams.Param> ps, String saved, String token, String value) {
    String[] values = ProgramParams.values(ps, saved == null ? "" : saved, "");
    for (int i = 0; i < ps.size() && i < values.length; i++) if (ps.get(i).token.equals(token)) values[i] = value;
    return ProgramParams.build(ps, values);
  }

  /** Render (an avatar text's Text preview): the text rendered once by `program` as the avatar round renders it; null when it is empty. */
  public static BatchQueue startTest(String program, List<ProgramParams.Param> ps, String saved, String label, String text) {
    // An avatar text as the avatar round renders it, a background text as Auto render backgrounds does; any other text
    // (an answer, an action) as Auto render renders an answer: with the program's Params as they are.
    String part = LogTools.partOf(label);
    if (part == null && label != null && label.matches("(?i)Random_Avatar\\d*\\.txt$")) part = "Avatar";
    boolean background = "Background".equals(part), avatar = "Avatar".equals(part) || part == null && label != null && label.endsWith("-avatar.txt");
    List<String[]> one = new ArrayList<String[]>();
    one.add(new String[] {label, text, null, background ? "background" : "avatar"});
    BatchQueue q = start(program, ps, saved, one, avatar || background);
    if (q == null) return null;
    q.chatAuto = false;
    q.silent = true;
    q.kind = "render";
    q.notes.clear();
    String end = background ? AnswerParts.backgroundEndFor(text) : avatar ? avatarEnd() : "";
    q.notes.add("Test render: " + label + " as " + SogniSections.app(program) + "'s prompt" + (end.isEmpty() ? "" : ", ending \"" + end + "\"")
        + (avatar || background ? " (its Batch prompt and reference pictures left out)" : " (with its Params as they are)") + "; its Params put back after");
    return q;
  }

  /** Clean up skin: SogniPedit's prompt for a picture with liquid, paint or stains on the skin. */
  public static final String CLEAN_UP = "Clean up skin (SogniPedit)";
  public static final String CLEAN_UP_PROMPT = "Remove all liquid, fluid, drips, splashes, paint, ink and stains from the skin, face, hair and neck; the skin clean, dry and matte. Keep the person, the face, the expression, the hair, the clothing, the jewellery, the pose, the lighting and the background exactly the same.";

  /** Remove people: SogniPedit's prompt for a background picture with someone in it. */
  public static final String REMOVE_PEOPLE = "Remove people (SogniPedit)";
  public static final String REMOVE_PEOPLE_PROMPT = "Remove every person, figure, face, body part and animal from the picture, filling their place with the scenery that would be behind them. Keep the place, the objects, the colours, the lighting and the composition exactly the same.";

  public static BatchQueue startCleanUp(String program, List<ProgramParams.Param> ps, String saved, String picture, String name) {
    return startCleanUp(program, ps, saved, picture, name, false);
  }

  /**
   * Autosend (Picture ready): `program` once on the picture (its first picture row) with `prompt` in its --prompt row
   * (left out when it has none), its other Params as they are; null when it takes no picture.
   */
  public static BatchQueue startSend(String program, List<ProgramParams.Param> ps, String saved, String picture, String name, String prompt) {
    return startSend(program, ps, saved, picture, name, prompt, null);
  }

  /** As above; `usage` (the program's usage line): a picture as its first argument (<input.png>) when it has no picture row. */
  public static BatchQueue startSend(String program, List<ProgramParams.Param> ps, String saved, String picture, String name, String prompt, String usage) {
    return startSend(program, ps, saved, picture, name, prompt, usage, null, false);
  }

  /** The program's picture rows (at most two: --image, --image2). */
  static List<String> pictureSlots(List<ProgramParams.Param> ps) {
    List<String> out = new ArrayList<String>();
    for (ProgramParams.Param p : ps) if (p.flag && p.takesValue && ProgramParams.previewsPicture(p) && !out.contains(p.token) && out.size() < 2) out.add(p.token);
    return out;
  }

  /**
   * As above; `extraRef`: an extra reference file into the second picture row (the picture into the first), or with `swap`
   * the other way round; left out when the program has one picture row.
   */
  public static BatchQueue startSend(String program, List<ProgramParams.Param> ps, String saved, String picture, String name, String prompt, String usage, String extraRef, boolean swap) {
    String[] values = ProgramParams.values(ps, saved == null ? "" : saved, "");
    List<String> slots = pictureSlots(ps);
    String slot = slots.isEmpty() ? null : slots.get(0);
    String refSlot = null;
    if (extraRef != null && !extraRef.isEmpty() && slots.size() > 1) {
      slot = slots.get(swap ? 1 : 0);
      refSlot = slots.get(swap ? 0 : 1);
    }
    String first = PyJavHints.firstInput(usage);
    boolean asInput = slot == null && first != null && first.replaceAll("[<>]", "").trim().toLowerCase().matches(".*\\.(png|jpe?g|webp|gif|bmp)|.*(image|picture|photo).*");
    if (slot == null && !asInput) return null;
    for (int i = 0; i < ps.size() && i < values.length; i++) {
      ProgramParams.Param p = ps.get(i);
      if (java.util.Arrays.asList(FolderRuns.OWN).contains(p.token)) values[i] = "";
      else if (p.token.equals(slot)) values[i] = picture;
      else if (refSlot != null && p.token.equals(refSlot)) values[i] = extraRef;
      else if (p.flag && p.token.equals("--prompt") && prompt != null && prompt.trim().length() > 0) values[i] = prompt.trim();
      else if (p.flag && !p.takesValue && p.token.equals("--delete_from_sogni")) values[i] = "true";
    }
    List<String> params = new ArrayList<String>(), labels = new ArrayList<String>();
    params.add(ProgramParams.build(ps, values));
    labels.add(name);
    BatchQueue q = BatchQueue.files(program, ps, params, labels, labels, null);
    if (q == null) return null;
    q.outNames.add(name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + "_" + program.replaceAll("\\.(java|py|jar)$", ""));
    q.silent = true;
    q.kind = "autosend";
    q.sentPictures.add(picture);
    if (asInput) q.inputPath = picture;
    q.notes.add(AUTOSEND + ": " + name + " to " + program + (prompt != null && prompt.trim().length() > 0 ? " with the prompt \"" + prompt.trim() + "\"" : "")
        + (refSlot != null ? "; extra reference " + new File(extraRef).getName() + " as " + refSlot : extraRef != null && !extraRef.isEmpty() ? "; the extra reference left out (" + program + " takes one picture)" : "") + "; its Params put back after");
    return q;
  }

  public static final String AUTOSEND = "Autosend";
  /** Film scripts' Auto render the video: its batch's kind. */
  public static final String FILM_KIND = "film video";

  /**
   * Film scripts' Auto render the video: `program` on each picture with its own script as the prompt ({name, path, script}), one
   * silent batch; null when the program takes no picture.
   */
  public static BatchQueue startFilmSend(String program, List<ProgramParams.Param> ps, String saved, List<String[]> sends, String usage) {
    List<String> params = new ArrayList<String>(), labels = new ArrayList<String>();
    List<String> pics = new ArrayList<String>();
    String path0 = null;
    for (String[] s : sends) {
      BatchQueue one = startSend(program, ps, saved, s[1], s[0], s[2], usage);
      if (one == null || one.params.isEmpty()) return null;
      params.add(one.params.get(0));
      labels.add(s[0]);
      pics.add(s[1]);
      if (path0 == null && one.inputPath != null) path0 = one.inputPath;
    }
    if (params.isEmpty()) return null;
    BatchQueue q = BatchQueue.files(program, ps, params, labels, labels, null);
    if (q == null) return null;
    for (String l : labels) q.outNames.add(l.replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + "_video");
    // Shown as it goes (the program on the page, its Output and timer kept up): run quietly, the page went back to the program
    // open before after each video, its finished Output shown while the next one ran, and the running one's froze.
    q.silent = false;
    q.kind = FILM_KIND;
    // (No Video ready for each: the videos are linked in their film entries, with thumbnails, and in the batch log.)
    q.noShow = true;
    q.sentPictures.addAll(pics);
    if (path0 != null) q.inputPath = path0;
    q.notes.add("Film scripts' Auto render: each picture to " + program + " with its film script as the prompt; each video linked to its script; its Params put back after");
    return q;
  }

  /** SogniChat's Autosend image (its Batch tab): each picture its auto render makes, sent on to a program afterwards. */
  public static final String AUTOSEND_IMAGE = "--autosend_image";
  public static final String AUTOSEND_IMAGE_LABEL = "Autosend image: each picture Auto render makes is sent on, when the batch is over, to the program and prompt set in Configure (off the screen; the results named <picture>_autosend, in the batch log)";
  public static volatile boolean autosendImage;
  /** SogniChat's Do not render (its Batch tab): the answers saved and grouped (Send to group, Group by word list), nothing rendered. */
  public static final String NO_RENDER = "--no_render";
  public static final String NO_RENDER_LABEL = "Do not render: the answers are only collected into the Send to program's groups (by Send to group and Group by word list); no Auto render, no avatar or background renders, no Autosend. Untick it to render again";
  public static volatile boolean noRender;

  /** Do not render's files: which of an answer's files are written (none ticked: only the groups' sections). */
  public static final String NR_ANSWER = "--nr_answer_files", NR_AVATAR = "--nr_avatar_files", NR_BACKGROUND = "--nr_background_files", NR_ACTION = "--nr_action_files",
      NR_RANDOM = "--nr_random_files";
  /** Do not render: both the Action table (as Process actions) and the Background table written; overrides Process backgrounds only. */
  public static final String NR_TABLES = "--nr_tables";
  public static final String NR_TABLES_LABEL = "Do not render: write both the Action and the Background entries to the database (Action table as Process actions does, Background table as Process backgrounds only does; overrides Process backgrounds only: the other ticked files and groups are written too)";
  public static final String[] NR_FILES = {NR_ANSWER, NR_AVATAR, NR_BACKGROUND, NR_ACTION, NR_RANDOM};
  public static final String[] NR_LABELS = {"Do not render: write the answer files (and keep the raw chats)", "Do not render: write the avatar files (X_Avatar.txt)",
      "Do not render: write the background files (X_Background.txt)", "Do not render: write the action files (X_Action.txt)",
      "Do not render: write the Random avatar files (Random_Avatar.txt, every " + RandomTraits.EVERY + " avatar texts; its properties as Configure has them)"};
  /** As ticked for this run (all true when rendering: the Avatars tab's Create boxes decide then). */
  public static volatile boolean writeAnswer = true, writeAvatar = true, writeBackground = true, writeAction = true, writeRandom = true;
  /** Secondary autosend (SogniChat's Batch tab): the first autosend's pictures sent on again, to the program set in its own Configure. */
  public static final String AUTOSEND2 = "--secondary_autosend";
  public static final String AUTOSEND2_LABEL = "Secondary autosend: once Autosend image is over, each picture it made is sent on again, to the program and prompt set in this Configure (results <picture>_autosend2)";
  /** The kinds of the two autosend batches (Batch files and the batch log tell them apart). */
  public static final String KIND1 = "autosend image", KIND2 = "autosend image 2";
  /** Avatar_Randomizer's Auto render and its two autosend batches. */
  public static final String RANDOM_KIND = "random", RANDOM_KIND1 = "random autosend", RANDOM_KIND2 = "random autosend 2";
  /** Where the pictures wait (set by the app); the pictures waiting: {name, path, the batch log entry they were made in}. */
  public static volatile File sendDir;
  public static final List<Object[]> SEND_WAITING = new ArrayList<Object[]>();

  /** A picture Auto render made, copied aside (the run's own folder is emptied by the next run) for the Autosend batch. */
  public static synchronized void keepForSend(String path, BatchLog.Entry entry) {
    if (path == null || !path.toLowerCase().matches(".*\\.(png|jpe?g|webp)$")) return;
    File f = new File(path);
    if (!f.isFile()) return;
    File to = f;
    if (sendDir != null) {
      try {
        sendDir.mkdirs();
        to = new File(sendDir, f.getName());
        java.nio.file.Files.copy(f.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception ex) {
        to = f;
      }
    }
    // (The same picture once: a pile of 72 sends of one picture went to SogniPadd.)
    for (Object[] w : SEND_WAITING) if (f.getName().equals(w[0]) || to.getAbsolutePath().equals(w[1])) return;
    SEND_WAITING.add(new Object[] {f.getName(), to.getAbsolutePath(), entry});
  }

  /** The pictures without repeats (the same file, or the same name, once), in order. */
  public static List<Object[]> once(List<Object[]> pictures) {
    List<Object[]> out = new ArrayList<Object[]>();
    java.util.Set<String> seen = new java.util.HashSet<String>();
    if (pictures != null) for (Object[] p : pictures) {
      if (p == null) continue;
      String path = p.length > 1 && p[1] != null ? String.valueOf(p[1]) : "", name = p.length > 0 && p[0] != null ? String.valueOf(p[0]) : "";
      String key = path.isEmpty() ? "n:" + name : "p:" + new File(path).getAbsolutePath();
      if (seen.add(key)) out.add(p);
    }
    return out;
  }

  /** The pictures waiting taken (cleared). */
  public static synchronized List<Object[]> takeWaiting() {
    List<Object[]> out = new ArrayList<Object[]>(SEND_WAITING);
    SEND_WAITING.clear();
    return out;
  }

  /** SogniChat's Autosend image: `program` once on each picture waiting with `prompt`; results "<picture>_autosend", no ready screens. */
  public static BatchQueue startSendAll(String program, List<ProgramParams.Param> ps, String saved, List<Object[]> pictures, String prompt, String usage) {
    return startSendAll(program, ps, saved, pictures, prompt, usage, null, false);
  }

  /** As above, with an extra reference file (as startSend takes it). */
  public static BatchQueue startSendAll(String program, List<ProgramParams.Param> ps, String saved, List<Object[]> pictures, String prompt, String usage, String extraRef, boolean swap) {
    return startSendAll(program, ps, saved, pictures, prompt, usage, extraRef, swap, false);
  }

  /** As above; `clips`: video clips as the program's first input (<input.mp4>: SogniJoin), its picture rows left as they are. */
  public static BatchQueue startSendAll(String program, List<ProgramParams.Param> ps, String saved, List<Object[]> pictures, String prompt, String usage, boolean clips) {
    return startSendAll(program, ps, saved, pictures, prompt, usage, null, false, clips);
  }

  static BatchQueue startSendAll(String program, List<ProgramParams.Param> ps, String saved, List<Object[]> pictures, String prompt, String usage, String extraRef, boolean swap, boolean clips) {
    return startSendAll(program, ps, saved, pictures, prompt, usage, extraRef, swap, clips, null);
  }

  /** As above; `refEach`: each picture's own extra reference (Randomize: a random one from where the file was picked), else `extraRef`. */
  public static BatchQueue startSendAll(String program, List<ProgramParams.Param> ps, String saved, List<Object[]> pictures, String prompt, String usage, String extraRef, boolean swap, boolean clips,
      java.util.function.Supplier<String> refEach) {
    return startSendAll(program, ps, saved, pictures, prompt, usage, extraRef, swap, clips, refEach, null, null);
  }

  /** Which runs Variate gave the alternative prompt (their numbers from 1), for the batch log; set by startSendAll. */
  public static final List<Integer> ALT_RUNS = new ArrayList<Integer>();

  /**
   * As above; `altPrompt` (Variate, null: off): each picture's prompt picked at random between `prompt` and it; a run with the
   * alternative prompt gets no extra reference (its picture in the first picture row).
   */
  public static BatchQueue startSendAll(String program, List<ProgramParams.Param> ps, String saved, List<Object[]> pictures, String prompt, String usage, String extraRef, boolean swap, boolean clips,
      java.util.function.Supplier<String> refEach, String altPrompt, java.util.Random random) {
    return startSendAll(program, ps, saved, pictures, prompt, usage, extraRef, swap, clips, refEach, altPrompt, random, false);
  }

  /** As above; `multiple`: each picture sent twice, with the prompt and then the alternative one (results <picture>_autosend_alt). */
  public static BatchQueue startSendAll(String program, List<ProgramParams.Param> ps, String saved, List<Object[]> pictures, String prompt, String usage, String extraRef, boolean swap, boolean clips,
      java.util.function.Supplier<String> refEach, String altPrompt, java.util.Random random, boolean multiple) {
    return startSendAll(program, ps, saved, pictures, prompt, usage, extraRef, swap, clips, refEach, altPrompt, random, multiple, false);
  }

  /** Autosend 1's Multiple made a picture with its alternative prompt (named <picture>_autosend_alt). */
  public static boolean fromAlternative(String name) {
    return name != null && name.toLowerCase(java.util.Locale.ROOT).contains("_autosend_alt");
  }

  /**
   * Whether the stage before made this file with its alternative prompt: its name ends "_alt" (Autosend's "_autosend_alt",
   * Secondary autosend's "_autosend2_alt", a chain step's "_SogniJoin_alt"), a number or "(1)" after it allowed.
   */
  public static boolean madeWithAlternative(String name) {
    if (name == null) return false;
    String stem = new java.io.File(name).getName().replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
    return stem.matches("(?i).*_alt([_-]?\\d+)?(\\s*\\(\\d+\\))?");
  }

  /** Secondary autosend's output names, one for each run: "<picture>_autosend2", "_alt" after it for a run with its alternative prompt. */
  public static List<String> secondNames(BatchQueue q, List<Integer> altRuns) {
    List<String> out = new ArrayList<String>();
    for (int i = 0; i < q.labels.size(); i++) {
      String stem = q.labels.get(i).replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
      out.add((stem.endsWith("_autosend") ? stem + "2" : stem + "_autosend2") + (altRuns != null && altRuns.contains(Integer.valueOf(i + 1)) ? "_alt" : ""));
    }
    return out;
  }

  /**
   * As above; `pairs` (Secondary autosend's Process both output images from Autosend 1): each picture once, Autosend 1's
   * alternative prompt's pictures with the alternative prompt (no extra reference), the others with the prompt.
   */
  public static BatchQueue startSendAll(String program, List<ProgramParams.Param> ps, String saved, List<Object[]> pictures, String prompt, String usage, String extraRef, boolean swap, boolean clips,
      java.util.function.Supplier<String> refEach, String altPrompt, java.util.Random random, boolean multiple, boolean pairs) {
    return startSendAll(program, ps, saved, pictures, prompt, usage, extraRef, swap, clips, refEach, altPrompt, random, multiple, pairs ? AutoRender::fromAlternative : null);
  }

  /**
   * As above; `altOf` (null: no pairs) says which files go with the alternative prompt, each file once: Secondary autosend's
   * Autosend 1's alternative pictures, a chain step's Process both output videos (the files the stage before made with its alternative prompt).
   */
  public static BatchQueue startSendAll(String program, List<ProgramParams.Param> ps, String saved, List<Object[]> pictures, String prompt, String usage, String extraRef, boolean swap, boolean clips,
      java.util.function.Supplier<String> refEach, String altPrompt, java.util.Random random, boolean multiple, java.util.function.Predicate<String> altOf) {
    boolean pairs = altOf != null;
    ALT_RUNS.clear();
    pictures = once(pictures);
    if (pictures.isEmpty()) return null;
    java.util.Random pick = random != null ? random : new java.util.Random();
    boolean variate = altPrompt != null && altPrompt.trim().length() > 0;
    List<String> slots = clips ? new ArrayList<String>() : pictureSlots(ps);
    String slot = slots.isEmpty() ? null : slots.get(0);
    String refSlot = null;
    if (extraRef != null && !extraRef.isEmpty() && slots.size() > 1) {
      slot = slots.get(swap ? 1 : 0);
      refSlot = slots.get(swap ? 0 : 1);
    }
    String first = PyJavHints.firstInput(usage);
    boolean asInput = slot == null && first != null && (clips ? Chains.takesVideo(usage) : first.replaceAll("[<>]", "").trim().toLowerCase().matches(".*\\.(png|jpe?g|webp|gif|bmp)|.*(image|picture|photo).*"));
    if (slot == null && !asInput) return null;
    List<String> params = new ArrayList<String>(), labels = new ArrayList<String>(), inputs = new ArrayList<String>(), outs = new ArrayList<String>();
    BatchLog.Entry from = null;
    List<String> sent = new ArrayList<String>();
    for (Object[] pic : pictures) {
      String name = (String) pic[0], path = (String) pic[1];
      if (from == null && pic[2] instanceof BatchLog.Entry) from = (BatchLog.Entry) pic[2];
      // Variate: Randomize, the prompt or the alternative one at random; Multiple, the prompt and then the alternative one.
      boolean[] kinds = variate && pairs ? new boolean[] {altOf.test(name)} : variate && multiple ? new boolean[] {false, true} : new boolean[] {variate && pick.nextBoolean()};
      for (boolean alt : kinds) {
      // (The alternative: no extra reference, the picture in the first picture row.)
      if (alt) ALT_RUNS.add(params.size() + 1);
      String runPrompt = alt ? altPrompt : prompt;
      String runSlot = alt && !slots.isEmpty() ? slots.get(0) : slot, runRefSlot = alt ? null : refSlot;
      String[] values = ProgramParams.values(ps, saved == null ? "" : saved, "");
      for (int i = 0; i < ps.size() && i < values.length; i++) {
        ProgramParams.Param p = ps.get(i);
        if (java.util.Arrays.asList(FolderRuns.OWN).contains(p.token)) values[i] = "";
        else if (p.token.equals(runSlot)) values[i] = path;
        else if (runRefSlot != null && p.token.equals(runRefSlot)) {
          String own = refEach == null ? null : refEach.get();
          values[i] = own != null && !own.isEmpty() ? own : extraRef;
        }
        else if (alt && (refSlot != null && p.token.equals(refSlot) || slot != null && p.token.equals(slot))) values[i] = "";
        else if (p.flag && p.token.equals("--prompt") && runPrompt != null && runPrompt.trim().length() > 0) values[i] = runPrompt.trim();
        else if (p.flag && !p.takesValue && p.token.equals("--delete_from_sogni")) values[i] = "true";
      }
      params.add(ProgramParams.build(ps, values));
      labels.add(name);
      inputs.add(asInput ? path : null);
      outs.add(name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + (alt && multiple && !pairs ? "_autosend_alt" : "_autosend"));
      sent.add(path);
      }
    }
    BatchQueue q = BatchQueue.files(program, ps, params, labels, labels, null);
    if (q == null) return null;
    q.outNames.addAll(outs);
    q.inputPaths.addAll(inputs);
    q.sentPictures.addAll(sent);
    q.silent = true;
    q.noShow = true;
    q.kind = KIND1;
    q.alsoLog = from;
    q.notes.add(AUTOSEND + " image: " + pictures.size() + (pictures.size() == 1 ? " picture" : " pictures") + " from SogniChat's batch to " + program
        + (prompt != null && prompt.trim().length() > 0 ? " with the prompt \"" + prompt.trim() + "\"" : "") + "; its Params put back after");
    if (!ALT_RUNS.isEmpty()) q.notes.add("Variate" + (pairs ? " (Process both output images from Autosend 1: its alternative prompt's pictures with the alternative prompt)" : multiple ? " (Multiple: each picture with the prompt, then the alternative one)" : "") + ": run" + (ALT_RUNS.size() == 1 ? " " : "s ") + ALT_RUNS + " with the alternative prompt (no extra reference)");
    return q;
  }

  /** Variate's Multiple for a single Autosend: the picture sent again with the alternative prompt (no extra reference), a run after the first. */
  public static boolean addAltRun(BatchQueue q, String program, List<ProgramParams.Param> ps, String saved, String picture, String name, String altPrompt) {
    if (q == null || altPrompt == null || altPrompt.trim().isEmpty()) return false;
    List<String> slots = pictureSlots(ps);
    String slot = slots.isEmpty() ? null : slots.get(0);
    String[] values = ProgramParams.values(ps, saved == null ? "" : saved, "");
    for (int i = 0; i < ps.size() && i < values.length; i++) {
      ProgramParams.Param p = ps.get(i);
      if (java.util.Arrays.asList(FolderRuns.OWN).contains(p.token)) values[i] = "";
      else if (slot != null && p.token.equals(slot)) values[i] = picture;
      else if (slots.contains(p.token)) values[i] = "";
      else if (p.flag && p.token.equals("--prompt")) values[i] = altPrompt.trim();
      else if (p.flag && !p.takesValue && p.token.equals("--delete_from_sogni")) values[i] = "true";
    }
    q.params.add(ProgramParams.build(ps, values));
    q.labels.add(name);
    q.fileNames.add(name);
    q.runs.add(new ArrayList<String>());
    q.outNames.add(name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + "_" + program.replaceAll("\\.(java|py|jar)$", "") + "_alt");
    q.sentPictures.add(picture);
    q.notes.add("Variate (Multiple): then again with the alternative prompt (no extra reference)");
    return true;
  }

  /** A silent run's Delete from Sogni switched on (when the program has it). */
  static void deleteOnSogni(BatchQueue q) {
    boolean has = false;
    for (ProgramParams.Param p : q.ps) if (p.flag && !p.takesValue && p.token.equals("--delete_from_sogni")) has = true;
    if (!has) return;
    for (int i = 0; i < q.params.size(); i++) if (!JavaRun.split(q.params.get(i)).contains("--delete_from_sogni")) q.params.set(i, q.params.get(i) + " --delete_from_sogni");
  }

  /** Edit (Image preview): SogniPedit once on the picture with the prompt given; the picture made named "<name>_edit". */
  public static final String EDIT = "Edit";

  public static BatchQueue startEdit(String program, List<ProgramParams.Param> ps, String saved, String picture, String name, String prompt) {
    if (prompt == null || prompt.trim().isEmpty()) return null;
    BatchQueue q = cleanUpRun(program, ps, saved, picture, name, prompt.trim(), "_edit");
    if (q == null) return null;
    q.silent = true;
    q.kind = "edit";
    // Delete from Sogni: on (the picture is kept here).
    deleteOnSogni(q);
    q.notes.add(EDIT + ": " + name + " with the prompt \"" + prompt.trim() + "\"; its Params put back after");
    return q;
  }

  /** Remove people (`people`): as Clean up skin, with its own prompt; the picture made named "<name>_empty". */
  public static BatchQueue startCleanUp(String program, List<ProgramParams.Param> ps, String saved, String picture, String name, boolean people) {
    BatchQueue q = cleanUpRun(program, ps, saved, picture, name, people ? REMOVE_PEOPLE_PROMPT : CLEAN_UP_PROMPT, people ? "_empty" : "_clean");
    if (q != null) q.silent = true;
    if (q != null) q.kind = people ? "remove people" : "clean up";
    if (q != null) q.notes.add((people ? REMOVE_PEOPLE : CLEAN_UP) + ": " + name + " with the prompt \"" + (people ? REMOVE_PEOPLE_PROMPT : CLEAN_UP_PROMPT) + "\"; its Params put back after");
    return q;
  }

  /**
   * Clean up skin: SogniPedit run once on `picture` (its path) with the cleanup prompt, its other Params as they are (its input
   * folder rows, second picture and LoRAs left out); the picture made named "<name>_clean". Null when SogniPedit has no --image row.
   */
  static BatchQueue cleanUpRun(String program, List<ProgramParams.Param> ps, String saved, String picture, String name, String prompt, String suffix) {
    String[] values = ProgramParams.values(ps, saved == null ? "" : saved, "");
    boolean image = false;
    for (int i = 0; i < ps.size() && i < values.length; i++) {
      ProgramParams.Param p = ps.get(i);
      if (java.util.Arrays.asList(FolderRuns.OWN).contains(p.token) || p.token.equals("--image2") || p.token.equals(Persona.TOKEN)) values[i] = "";
      else if (p.flag && p.token.equals("--image")) {
        values[i] = picture;
        image = true;
      } else if (p.flag && p.token.equals("--prompt")) values[i] = prompt;
      else if (p.flag && p.token.equals("--loras")) values[i] = "none";
    }
    if (!image) return null;
    List<String> params = new ArrayList<String>(), labels = new ArrayList<String>();
    params.add(ProgramParams.build(ps, values));
    labels.add(name);
    BatchQueue q = BatchQueue.files(program, ps, params, labels, labels, null);
    if (q == null) return null;
    q.outNames.add(name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + suffix);
    return q;
  }

  /** The avatar round (Auto render avatars): each avatar text rendered last, its pictures named "<answer>_Avatar_img<the avatar's number>"; null when there is none. */
  public static BatchQueue startAvatars(String program, List<ProgramParams.Param> ps, String saved) {
    List<String[]> round = AnswerParts.avatarRound();
    if (round.isEmpty()) return null;
    BatchQueue q = start(program, ps, saved, round, true);
    if (q == null) return null;
    q.avatarRound = true;
    q.notes.clear();
    boolean avatars = false, backgrounds = false, randoms = false;
    for (String[] a : round) {
      if (a.length > 3 && "background".equals(a[3])) backgrounds = true;
      else if (a[0] != null && a[0].matches("(?i)Random_Avatar\\d*\\.txt")) randoms = true;
      else avatars = true;
    }
    if (randoms) q.notes.add("Auto render random avatars: each Random_Avatar file as " + SogniSections.app(program) + "'s prompt" + (avatarEnd().isEmpty() ? "" : ", ending \"" + avatarEnd() + "\"")
        + " (its Batch prompt and reference pictures left out), its pictures named Random_Avatar_img<its number>");
    if (avatars) q.notes.add("Auto render avatars: each answer's avatar text as " + SogniSections.app(program) + "'s prompt" + (avatarEnd().isEmpty() ? "" : ", ending \"" + avatarEnd() + "\"")
        + " (its Batch prompt and reference pictures left out), its pictures named <answer>_Avatar_img<the avatar's number>");
    if (backgrounds) q.notes.add("Auto render backgrounds: each answer's background text as it is as " + SogniSections.app(program) + "'s prompt" + (AnswerParts.backgroundEnd.isEmpty() ? "" : ", ending \"" + AnswerParts.backgroundEnd + "\"") + " (its Batch prompt and reference pictures left out), its pictures named <answer>_Background_img<the background's number>");
    return q;
  }

}
