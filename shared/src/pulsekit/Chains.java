package pulsekit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Utils > Chaining: named chains of programs. A Sogni program's Batch tab picks one (Chaining list); when its
 * batch is over (SogniChat: after Autosend image and the second autosend), its pictures go through the chain's
 * programs in order, each step's pictures on to the next step. Kept in chains.txt:
 * "chain\tName", "about\tDescription", "step\tSogniPedit.java" lines.
 */
public final class Chains {
  private Chains() {}

  public static final String TITLE = "Chaining";
  public static final String FILE = "chains.txt";
  /** Params' rows (the Batch tab): Chaining list ticked, and the chain picked. */
  public static final String LIST = "--pk-chain-list", NAME = "--pk-chain-name";
  public static final String LIST_LABEL = "Chaining list: when the batch is over (SogniChat: after its autosends), its pictures go through the chain picked below, step by step";
  public static final String NAME_LABEL = "Chain (New chain, or Utils > Chaining, makes them)";
  /** The chain list's row when there is no chain. */
  public static final String NONE_YET = "None made yet, create one";
  /** The chain row's button: Add new chain, then the chain picked. */
  public static final String NEW_CHAIN = "New chain";

  /** Where chains.txt is (set by the app). */
  public static volatile File dir;

  /** A chain: its name, description and programs in order. */
  public static final class Chain {
    public String name = "", about = "";
    public final List<String> steps = new ArrayList<String>();

    /** "SogniPedit → ImageUpscaler". */
    public String said() {
      if (this.steps.isEmpty()) return "(no programs yet)";
      StringBuilder sb = new StringBuilder();
      for (String s : this.steps) sb.append(sb.length() == 0 ? "" : " → ").append(SogniSections.app(s));
      return sb.toString();
    }
  }

  /** The chains, in the order made. */
  public static synchronized List<Chain> all() {
    List<Chain> out = new ArrayList<Chain>();
    if (dir == null) return out;
    try {
      File f = new File(dir, FILE);
      if (!f.isFile()) return out;
      Chain c = null;
      for (String raw : new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).split("\n")) {
        int tab = raw.indexOf('\t');
        if (tab < 0) continue;
        String k = raw.substring(0, tab), v = raw.substring(tab + 1).trim();
        if (k.equals("chain")) {
          c = new Chain();
          c.name = v;
          out.add(c);
        } else if (c != null && k.equals("about")) c.about = v;
        else if (c != null && k.equals("step") && v.length() > 0) c.steps.add(v);
      }
    } catch (Exception ignored) {
      // none
    }
    return out;
  }

  public static synchronized void save(List<Chain> chains) {
    if (dir == null) return;
    StringBuilder sb = new StringBuilder();
    for (Chain c : chains) {
      sb.append("chain\t").append(one(c.name)).append('\n');
      if (c.about.length() > 0) sb.append("about\t").append(one(c.about)).append('\n');
      for (String s : c.steps) sb.append("step\t").append(one(s)).append('\n');
    }
    try {
      dir.mkdirs();
      File f = new File(dir, FILE), tmp = new File(dir, FILE + ".tmp");
      java.nio.file.Files.write(tmp.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
      if (!tmp.renameTo(f)) {
        java.nio.file.Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
        tmp.delete();
      }
    } catch (Exception ignored) {
      // not saved
    }
  }

  static String one(String s) {
    return s == null ? "" : s.replace('\n', ' ').replace('\t', ' ').trim();
  }

  public static List<String> names() {
    List<String> out = new ArrayList<String>();
    for (Chain c : all()) out.add(c.name);
    return out;
  }

  public static Chain get(String name) {
    if (name == null) return null;
    for (Chain c : all()) if (c.name.equalsIgnoreCase(name.trim())) return c;
    return null;
  }

  /** A new chain (false: no name, or one of that name is there). */
  public static synchronized boolean add(String name, String about) {
    String n = one(name);
    if (n.isEmpty() || get(n) != null) return false;
    List<Chain> all = all();
    Chain c = new Chain();
    c.name = n;
    c.about = one(about);
    all.add(c);
    save(all);
    return true;
  }

  public static synchronized void delete(String name) {
    List<Chain> all = all();
    for (java.util.Iterator<Chain> it = all.iterator(); it.hasNext();) if (it.next().name.equalsIgnoreCase(name)) it.remove();
    save(all);
  }

  /** The chain's steps as given (its programs in order). */
  public static synchronized void setSteps(String name, List<String> steps) {
    List<Chain> all = all();
    for (Chain c : all) if (c.name.equalsIgnoreCase(name)) {
      c.steps.clear();
      c.steps.addAll(steps);
    }
    save(all);
  }

  public static synchronized void addStep(String name, String program) {
    Chain c = get(name);
    if (c == null || program == null || program.trim().isEmpty()) return;
    List<String> steps = new ArrayList<String>(c.steps);
    steps.add(program.trim());
    setSteps(name, steps);
  }

  /** The Batch tab's rows: Chaining list, and the chain (a list of the chains made). */
  public static List<ProgramParams.Param> rows() {
    List<ProgramParams.Param> out = new ArrayList<ProgramParams.Param>();
    out.add(pulsekit.Chain.flag(LIST, LIST_LABEL));
    ProgramParams.Param n = pulsekit.Chain.value(NAME, NAME_LABEL, "");
    // (A to Z.)
    List<String> names = new ArrayList<String>(names());
    java.util.Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
    n.dropdown = true;
    n.choices = new String[names.size() + 1];
    n.choiceValues = new String[names.size() + 1];
    n.choices[0] = names.isEmpty() ? NONE_YET : "(none)";
    n.choiceValues[0] = "";
    for (int i = 0; i < names.size(); i++) {
      n.choices[i + 1] = names.get(i);
      n.choiceValues[i + 1] = names.get(i);
    }
    n.showWhen = LIST;
    out.add(n);
    return out;
  }

  /** The chain the saved Params pick (Chaining list ticked, a chain with programs), or null. */
  public static Chain picked(String saved) {
    if (saved == null) return null;
    List<String> a = JavaRun.split(saved);
    if (!a.contains(LIST)) return null;
    String n = ChatFolder.arg(a, NAME);
    Chain c = n == null || n.trim().isEmpty() ? null : get(n);
    return c == null || c.steps.isEmpty() ? null : c;
  }

  /** The rows taken off a run's arguments. */
  public static void strip(List<String> argv) {
    if (argv == null) return;
    while (argv.remove(LIST)) {}
    while (argv.remove(CHAT_RAW)) {}
    DownloadMove.takeValue(argv, NAME);
  }

  /** A picture or a video clip a step can go on with (pictures to a picture program, clips to a video program such as SogniJoin). */
  /**
   * SogniChat_Chain: a chain step (not a program file) that asks SogniChat about the pictures it gets (a picture and its
   * "_alt" twin, the step before's prompt's and alternative prompt's, in one question), its answer cleaned with the
   * Auto-exclude list, and gives the next step the answer as its prompt with the same picture(s) (a program of a prompt
   * only, SogniPadd: one run for each answer).
   */
  public static final String CHAT_STEP = "SogniChat_Chain.java";

  /** SogniChat_Chain and SogniPedit_Random_Chain hold only a chain step's Params: they never run alone. */
  public static boolean chainOnly(String name) {
    return CHAT_STEP.equals(name) || "SogniPedit_Random_Chain.java".equals(name);
  }

  public static final String CHAIN_ONLY = "runs only as a chain step (Utils > Chaining); set its options in Params.";
  /**
   * SogniChat's Params (the Batch tab): SogniChat_Chain's answers as they are (faster). Unticked, each answer is cleaned with
   * the Auto-exclude list and, with Group by word list set, also goes into the Send to program's groups of its words.
   */
  public static final String CHAT_RAW = "--chain_answers_raw";
  public static final String CHAT_RAW_LABEL = "SogniChat_Chain: answers as they are (faster): no Auto-exclude list, no word list groups (unticked: each answer cleaned and, with Group by word list, into the Send to program's groups of its words)";

  /**
   * A step that makes something of its pictures and passes the same pictures on (Avatar_Thumbs: thumbnails and their
   * thumbs.txt, and a playlist): run once on all of them (--list), the next step gets the originals.
   */
  public static boolean passesOn(String program) {
    return "Avatar_Thumbs.java".equals(program);
  }

  /** Such a step's Params: its own, with the pictures' list as --list and no single input. */
  public static String listParams(List<ProgramParams.Param> ps, String saved, String listFile) {
    String[] v = ProgramParams.values(ps, saved == null ? "" : saved, "");
    for (int i = 0; i < ps.size() && i < v.length; i++) {
      ProgramParams.Param p = ps.get(i);
      if (p.flag && "--list".equals(p.token)) v[i] = listFile;
      else if (!p.flag && !p.output) v[i] = "";
    }
    return ProgramParams.build(ps, v);
  }

  /** The files in groups of one or two: a file and its "_alt" twin (the same name with _alt) together, in their order. */
  public static List<List<String>> pairs(List<String> files) {
    List<List<String>> out = new ArrayList<List<String>>();
    java.util.Map<String, List<String>> byStem = new java.util.HashMap<String, List<String>>();
    for (String f : files) {
      // (A kept copy's "1234567-" before its name left aside: the twins were kept at different times.)
      String stem = new File(f).getName().replaceFirst("^\\d{6,}-", "").replaceAll("\\.[A-Za-z0-9]{1,5}$", "").replaceAll("(?i)_alt$", "").toLowerCase(java.util.Locale.ROOT);
      List<String> g = byStem.get(stem);
      if (g != null && g.size() < 2) {
        g.add(f);
        continue;
      }
      g = new ArrayList<String>();
      g.add(f);
      byStem.put(stem, g);
      out.add(g);
    }
    return out;
  }

  /** SogniChat's Params for a SogniChat_Chain run: the prompt, its model and filter, the file (and the second one) in one question. */
  public static String chatParams(String prompt, String model, boolean noFilter, List<String> group) {
    StringBuilder sb = new StringBuilder("--prompt ").append(JavaRun.quoteArg(prompt == null || prompt.trim().isEmpty() ? "Describe the image. Be precise." : prompt.trim()));
    if (model != null && !model.trim().isEmpty()) sb.append(" --model ").append(JavaRun.quoteArg(model.trim()));
    if (noFilter) sb.append(" --no_filter");
    if (group.size() > 0) sb.append(" --file ").append(JavaRun.quoteArg(group.get(0)));
    if (group.size() > 1) sb.append(" --file2 ").append(JavaRun.quoteArg(group.get(1)));
    return sb.toString();
  }

  /** A SogniChat chat file's answer (after "=== Sogni ==="), cleaned with the Auto-exclude list; "" when there is none. */
  public static String answerOf(byte[] chat) {
    return answerOf(chat, false);
  }

  /** As above; `raw`: as it is (SogniChat_Chain's answers as they are). */
  public static String answerOf(byte[] chat, boolean raw) {
    if (chat == null) return "";
    if (raw) {
      String t = new String(chat, java.nio.charset.StandardCharsets.UTF_8);
      int at = t.lastIndexOf("=== Sogni ===");
      return at < 0 ? "" : t.substring(at + "=== Sogni ===".length()).trim();
    }
    String t = new String(chat, java.nio.charset.StandardCharsets.UTF_8);
    int at = t.lastIndexOf("=== Sogni ===");
    String answer = at < 0 ? "" : t.substring(at + "=== Sogni ===".length()).trim();
    return answer.isEmpty() ? "" : TextReady.autoExclude(answer).trim();
  }

  /**
   * SogniChat_Chain's answers ({name, text}) into `app`'s groups of the words of `list` (each answer's avatar section, as
   * Folder import's scan), written as a Words and groups log; what it did, or null when there is no list.
   */
  public static String groupAnswers(PromptVault vault, String app, String list, List<String[]> answers) throws Exception {
    if (list == null || list.isEmpty() || answers.isEmpty()) return null;
    final java.util.Iterator<String[]> it = answers.iterator();
    vault.holdSaves();
    WordLists.Scan s;
    try {
      s = WordLists.scan(list, () -> it.hasNext() ? it.next() : null, vault, app, null, null);
    } finally {
      vault.releaseSaves();
    }
    WordLists.log(list, "SogniChat_Chain's answers", app, s);
    return "SogniChat_Chain: " + s.matched + " of " + s.files + " answers into " + app + "'s groups of " + WordLists.shown(list) + " (" + s.added + " added, " + s.there + " there already)";
  }

  /** `params` with `prompt` as its prompt (the program's --prompt row; as it is when it has none). */
  public static String withPrompt(List<ProgramParams.Param> ps, String params, String prompt) {
    if (prompt == null || prompt.isEmpty()) return params;
    String[] v = ProgramParams.values(ps, params == null ? "" : params, "");
    boolean set = false;
    for (int i = 0; i < ps.size() && i < v.length; i++) if (ps.get(i).flag && "--prompt".equals(ps.get(i).token)) {
      v[i] = prompt;
      set = true;
    }
    return set ? ProgramParams.build(ps, v) : params;
  }

  public static boolean usable(String path) {
    return path != null && (picture(path) || video(path)) && new File(path).isFile();
  }

  public static boolean picture(String path) {
    return path != null && path.toLowerCase(java.util.Locale.ROOT).matches(".+\\.(png|jpe?g|webp)");
  }

  public static boolean video(String path) {
    return path != null && path.toLowerCase(java.util.Locale.ROOT).matches(".+\\.(mp4|m4v|mov|webm)");
  }

  /** A program whose input is a video (its usage's first input: <input.mp4>, <video>): it gets the clips, not the pictures. */
  public static boolean takesVideo(String usage) {
    String first = PyJavHints.firstInput(usage);
    return first != null && first.replaceAll("[<>]", "").trim().toLowerCase(java.util.Locale.ROOT).matches(".*\\.(mp4|m4v|mov|webm)|.*video.*|.*clip.*");
  }

  /**
   * Step `step` of `chain`: its program once on each picture ({name, path}), its own Params as they are (its prompt
   * kept), the results named "<picture>_<program>"; null when the program takes no picture.
   */
  public static BatchQueue startStep(Chain chain, int step, List<ProgramParams.Param> ps, String saved, List<Object[]> all, String usage) {
    return startStep(chain, step, ps, saved, all, usage, "", null, false, null, null, false);
  }

  public static BatchQueue startStep(Chain chain, int step, List<ProgramParams.Param> ps, String saved, List<Object[]> all, String usage, String prompt, String extraRef,
      boolean swap, java.util.function.Supplier<String> refEach, String altPrompt, boolean multiple) {
    return startStep(chain, step, ps, saved, all, usage, prompt, extraRef, swap, refEach, altPrompt, multiple, false);
  }

  /**
   * As above, with the step's own settings (its Configure, as Autosend's): `prompt` ("": the program's own), an extra
   * reference (`refEach`: Randomize's), and Variate's alternative prompt (`multiple`: both, one after the other).
   */
  public static BatchQueue startStep(Chain chain, int step, List<ProgramParams.Param> ps, String saved, List<Object[]> all, String usage, String prompt, String extraRef,
      boolean swap, java.util.function.Supplier<String> refEach, String altPrompt, boolean multiple, boolean pairs) {
    String program = chain.steps.get(step);
    // Process both output videos: each file once, those the stage before made with its alternative prompt with this step's.
    pairs = pairs && multiple && altPrompt != null && altPrompt.trim().length() > 0;
    // A video program gets the clips, a picture program the pictures.
    boolean clips = takesVideo(usage);
    List<Object[]> pictures = new ArrayList<Object[]>();
    for (Object[] p : all) if (clips ? video(String.valueOf(p[1])) : picture(String.valueOf(p[1]))) pictures.add(p);
    if (pictures.isEmpty()) return null;
    BatchQueue q = AutoRender.startSendAll(program, ps, saved, pictures, prompt == null ? "" : prompt, usage, extraRef, swap, clips, refEach, altPrompt, null, multiple, pairs ? AutoRender::madeWithAlternative : null);
    if (q == null) return null;
    List<Integer> alts = new ArrayList<Integer>(AutoRender.ALT_RUNS);
    q.outNames.clear();
    String suffix = "_" + SogniSections.app(program).replaceAll("[^A-Za-z0-9]+", "");
    // (Each run's: with Multiple, a picture's second run "_alt".)
    for (int i = 0; i < q.labels.size(); i++) q.outNames.add(q.labels.get(i).replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + suffix + (multiple && alts.contains(i + 1) ? "_alt" : ""));
    q.kind = "chain: " + chain.name;
    q.chainName = chain.name;
    q.chainStep = step;
    q.noShow = true;
    q.notes.clear();
    q.notes.add(TITLE + " \"" + chain.name + "\": step " + (step + 1) + " of " + chain.steps.size() + " (" + SogniSections.app(program) + ") on " + pictures.size()
        + (clips ? (pictures.size() == 1 ? " clip" : " clips") : pictures.size() == 1 ? " picture" : " pictures")
        + (prompt != null && prompt.trim().length() > 0 ? "; the step's prompt" : "; its Params as they are") + (extraRef != null ? ", an extra reference" : "") + ", put back after");
    if (!alts.isEmpty()) q.notes.add("Variate" + (pairs ? " (Process both output videos: the step before's alternative prompt's files with the alternative prompt)" : "") + ": run" + (alts.size() == 1 ? " " : "s ") + alts + " with the alternative prompt (no extra reference)");
    return q;
  }
}
