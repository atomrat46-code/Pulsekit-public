package pulsekit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Document ready: after a SogniChat run, the text it wrote (answer.txt...) shown, cut at a delimiter
 * so only the answer is left (the chat before it dropped), with Copy and Send as prompt (into another
 * Sogni program's Params as its prompt). The delimiter and the cut are remembered for each program.
 */
public final class TextReady {
  private TextReady() {}

  public static final String TITLE = "Document ready";
  /** SogniChat's Settings tab: its button (a row that is never an argument), and Document ready's button for a test answer. */
  public static final String DOC_READY_ROW = "--pk-doc-ready-settings", DOC_READY_SETTINGS = "Document ready settings", OPEN_TEST = "Open test answer";
  public static final String NO_CUT = "No cut", CUT_AFTER = "Cut after", CUT_BEFORE = "Cut before";
  public static final String[] MODES = {CUT_AFTER, CUT_BEFORE, NO_CUT};
  public static final String DELIMITER = "Delimiter";
  public static final String HINT = "Cut after: the text after the delimiter (its first one). Cut before: the text before it (its first one).";
  public static final String COPY = "Copy", SAVE = "Save", SEND = "Send as prompt…", CLOSE = "Close";
  /** Document ready's menu holding Copy, Save, Send as prompt, Send to group and the preset send. */
  public static final String FILE_MENU = "File";
  public static final String SEND_TITLE = "Send as prompt to";
  /** SogniChat's reply follows this line in the file it writes. */
  public static final String SOGNI_REPLY = "=== Sogni ===";
  static final String FILE = "text-ready.txt";

  /** Whether a run of `program` gets Document ready on the text it wrote. */
  public static boolean wanted(String program) {
    return "SogniChat.java".equals(program);
  }

  /** The text file a run wrote (its last .txt), or null. */
  public static JavaRun.FileOut textOf(List<JavaRun.FileOut> files) {
    JavaRun.FileOut out = null;
    if (files != null) for (JavaRun.FileOut f : files) if (f != null && f.name != null && f.bytes != null && f.name.toLowerCase().endsWith(".txt")) out = f;
    return out;
  }

  public static String text(byte[] bytes) {
    return bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
  }

  /** The text cut at `delim`: after its first appearance, before its first, or all of it (no cut, or the delimiter not in it). */
  public static String cut(String text, String delim, String mode) {
    if (text == null) return "";
    if (delim == null || delim.isEmpty() || NO_CUT.equals(mode)) return text.trim();
    if (CUT_AFTER.equals(mode)) {
      // After its first appearance (all the rest of the text).
      int at = text.indexOf(delim);
      return at < 0 ? text.trim() : text.substring(at + delim.length()).trim();
    }
    if (CUT_BEFORE.equals(mode)) {
      int at = text.indexOf(delim);
      return at < 0 ? text.trim() : text.substring(0, at).trim();
    }
    return text.trim();
  }

  /** Under the text: what was cut, or that the delimiter is not in it. */
  public static String note(String text, String delim, String mode) {
    if (delim == null || delim.isEmpty() || NO_CUT.equals(mode)) return "The whole text";
    if (text == null || text.indexOf(delim) < 0) return "The delimiter is not in the text: the whole text is shown";
    return (CUT_AFTER.equals(mode) ? "The text after " : "The text before ") + "“" + delim + "”";
  }

  /** Text after: where Select text takes it from, and the text added after the answer. */
  public static final String AFTER = "Text after", FROM_FILE = "From file", FROM_SECTIONS = "From sections";
  public static final String[] AFTER_FROM = {FROM_FILE, FROM_SECTIONS};
  public static final String SELECT_TEXT = "Select text", CLEAR_TEXT = "Clear";
  /** Document ready's buttons under the delimiter: the text after the answer from a file or a saved section. */
  public static final String SELECT_FILE = "Select file", BROWSE_SECTIONS = "Browse sections";

  /** Send to group: the text as a section in a Sogni program's group; that group is %g in the saved answer's names. */
  public static final String SEND_GROUP = "Send to group\u2026", SEND_GROUP_PROGRAM = "Send to which program's group?";

  /** %g (the group Send to group used; "" none) as the choice codes have it. */
  public static DownloadMove.Choices choices(String group) {
    DownloadMove.Choices c = new DownloadMove.Choices();
    if (group != null && !group.trim().isEmpty() && !SectionCollection.NO_GROUP_PICK.equals(group)) c.groups.add(group.trim());
    return c;
  }

  /** The answer's name in its output folder: the chat's name, %g (and the other choice codes) filled in. */
  public static String outName(String fileName, String group) {
    return DownloadMove.nameFor(fileName, choices(group));
  }

  /** The output folder's pattern with %g filled in (the date codes and %n stay for the folder's own filling). */
  public static String outDir(String pattern, String group) {
    return pattern == null ? null : DownloadMove.fillChoices(pattern, choices(group)).replace("%%", "%");
  }

  /** Send to group's section: named as the answer (no codes), its prompt the text, in `group` ("(no group)": none). */
  public static String sendToGroup(PromptVault vault, String app, String fileName, String text, String group) throws Exception {
    return toGroup(vault, app, DownloadMove.nameFor(fileName, choices(null)).replaceAll("\\.[A-Za-z0-9]{1,5}$", ""), text, group);
  }

  /**
   * Group by word list (SogniChat's, Folder import's): the program's sections by group and text, made once for a whole run
   * (each add looked through every section before: thousands of sections for each of a text's groups). A text goes into
   * each group it matches once; the same text in another group does not keep it out (it reached only its first group).
   */
  public static final class GroupIndex {
    /**
     * (64-bit hashes, not strings: a text's group and fingerprint as one string for each of a big program's 85000 sections, in each
     * index kept, took tens of MB; with the save's other work Pulsekit ran out of memory.)
     */
    final java.util.Set<Long> keys = new java.util.HashSet<Long>();
    /** The texts in any of the program's groups (an answer sorted by hand out of Unsorted is there still). */
    final java.util.Set<Long> texts = new java.util.HashSet<Long>();
    /** Each group's sections by name (an answer's, by its file): {id, its key}; a rescan's newer text replaces it. */
    final java.util.Map<Long, long[]> byName = new java.util.HashMap<Long, long[]>();
    /** Each group's name as the program has it (lower case to it): a list's "Brown hair" goes into a "brown hair" there. */
    final java.util.Map<String, String> spelled = new java.util.HashMap<String, String>();
    final String app;
    /** Kept for the next save (see of): its database, and its sections' sig when this index last matched them (0: not kept). */
    PromptVault vault;
    long sig;
    /** The database's change count after this index's own last change; another change in between: not kept (it may miss it). */
    int editsAt;
    boolean keepable = true;

    public GroupIndex(PromptVault vault, String app) {
      this.app = app;
      this.vault = vault;
      if (!plainsLoaded) loadPlains();
      prunePlains(vault);
      if (vault != null) for (PromptVault.SogniSection s : vault.sogniSections(app)) {
        String p = plainOf(s);
        long k = key(s.group, p);
        this.keys.add(Long.valueOf(k));
        this.texts.add(Long.valueOf(h64(p)));
        if (s.group != null && !s.group.trim().isEmpty()) this.spelled.put(s.group.trim().toLowerCase(java.util.Locale.ROOT), s.group.trim());
        // (Newest first: the newest of an answer's sections is the one kept and replaced.)
        Long n = Long.valueOf(key(s.group, nameKey(s.name)));
        if (s.name != null && !s.name.trim().isEmpty() && !this.byName.containsKey(n)) this.byName.put(n, new long[] {s.id, k});
      }
      savePlains();
      if (vault != null) this.editsAt = vault.edits;
    }

    /**
     * A save over: its indexes kept for the next save, each with its sections' sig worked out once now (worked out on every answer
     * sent before: each counted all of a big program's sections twice, a core busy through the whole save).
     */
    public static void keep(java.util.Map<String, GroupIndex> made) {
      if (made != null) for (GroupIndex g : made.values()) g.keepNow();
    }

    void keepNow() {
      this.sig = this.keepable && this.vault != null ? this.vault.sectionsSig(this.app) : 0;
    }

    /** The last indexes made, by program and database: the next save's when its sections have not changed since (a soft hold). */
    static final java.util.Map<String, java.lang.ref.SoftReference<GroupIndex>> KEPT = new java.util.HashMap<String, java.lang.ref.SoftReference<GroupIndex>>();
    /** The tests: indexes made and reused. */
    static int built, reused;

    /** The program's index from `made` (one a program and database), made when it is not there yet. */
    public static GroupIndex of(java.util.Map<String, GroupIndex> made, PromptVault vault, String app) {
      String k = app + "\u0000" + System.identityHashCode(vault);
      GroupIndex g = made.get(k);
      if (g != null) return g;
      // (Each save of a batch's answers made it again from every section: tens of seconds of the CPU with a big program.)
      synchronized (KEPT) {
        java.lang.ref.SoftReference<GroupIndex> r = KEPT.get(k);
        g = r == null ? null : r.get();
      }
      if (g != null && (g.vault != vault || g.sig == 0 || vault == null || g.sig != vault.sectionsSig(app))) g = null;
      if (g == null) {
        g = new GroupIndex(vault, app);
        built++;
      } else reused++;
      made.put(k, g);
      synchronized (KEPT) {
        KEPT.put(k, new java.lang.ref.SoftReference<GroupIndex>(g));
      }
      return g;
    }

    static long key(String group, String plain) {
      long f = h64(0xcbf29ce484222325L, group == null ? "" : group.trim().toLowerCase(java.util.Locale.ROOT));
      f ^= 0;
      f *= 0x100000001b3L;
      return h64(f, plain);
    }

    /** A string's 64-bit FNV-1a hash. */
    static long h64(String t) {
      return h64(0xcbf29ce484222325L, t);
    }

    static long h64(long f, String t) {
      if (t != null) for (int i = 0; i < t.length(); i++) {
        f ^= t.charAt(i);
        f *= 0x100000001b3L;
      }
      return f;
    }

    static String nameKey(String name) {
      return name == null ? "" : name.trim().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * The text into the group (named after its file), unless it is in that group already. The same answer there with
     * another text (an older scan's: the avatar section found differently then): that section's text replaced, not a
     * second one added. What was done, said ("Sent..." when added, REPLACED when replaced).
     */
    /** The text in one of the program's groups already, whichever. */
    public boolean inAnyGroup(String text) {
      if (text != null && text == this.lastText) return this.texts.contains(Long.valueOf(h64(this.lastFp)));
      return this.texts.contains(Long.valueOf(h64(plainFingerprint(text))));
    }

    private String lastText, lastFp;

    public String send(PromptVault vault, String fileName, String text, String group) throws Exception {
      if (group != null) {
        String have = this.spelled.get(group.trim().toLowerCase(java.util.Locale.ROOT));
        if (have != null) group = have;
        else if (!group.trim().isEmpty()) this.spelled.put(group.trim().toLowerCase(java.util.Locale.ROOT), group.trim());
      }
      // (One answer sent to many word list groups: its fingerprint made once.)
      String fp;
      if (text != null && text == this.lastText) fp = this.lastFp;
      else {
        fp = plainFingerprint(text);
        this.lastText = text;
        this.lastFp = fp;
      }
      Long k = Long.valueOf(key(group, fp));
      // Changed by something else since it was made or last sent to: not kept for the next save (it may miss those).
      if (vault != this.vault || vault.edits != this.editsAt) this.keepable = false;
      if (this.keys.contains(k)) return ALREADY + "in " + this.app + "'s group " + group + ": not added again";
      SectionCollection.Form f = new SectionCollection.Form();
      String name = DownloadMove.nameFor(fileName, choices(null)).replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
      f.name = name.trim().isEmpty() ? customName(text) : name.trim();
      f.prompt = text == null ? "" : text.trim();
      f.group = group == null ? SectionCollection.NO_GROUP_PICK : group;
      Long nk = Long.valueOf(key(group, nameKey(f.name)));
      long[] older = name.trim().isEmpty() ? null : this.byName.get(nk);
      if (older != null && vault.updateSogniSection(older[0], SectionCollection.textOf(f))) {
        this.keys.remove(Long.valueOf(older[1]));
        this.keys.add(k);
        this.texts.add(Long.valueOf(h64(fp)));
        older[1] = k.longValue();
        this.editsAt = vault.edits;
        return REPLACED + "in " + this.app + "'s group " + group + ": the answer's older version";
      }
      String bad = SectionCollection.addInGroup(vault, this.app, f);
      if (bad != null) return bad;
      this.editsAt = vault.edits;
      this.keys.add(k);
      this.texts.add(Long.valueOf(h64(fp)));
      if (SectionCollection.lastAdded != null && !name.trim().isEmpty()) this.byName.put(nk, new long[] {SectionCollection.lastAdded.id, k.longValue()});
      return "Sent to " + this.app + "'s group " + group + " as a section";
    }
  }

  /** The text as a section named `name` in the program's group (Custom text's Add into program's group; Send to group). */
  public static String toGroup(PromptVault vault, String app, String name, String text, String group) throws Exception {
    // The same text there already (case, spaces and quotes aside): not added again.
    PromptVault.SogniSection have = sameText(vault, app, text);
    if (have != null) return ALREADY + SogniSections.label(have) + (have.group == null || have.group.isEmpty() ? "" : " (group " + have.group + ")") + ": not added again";
    SectionCollection.Form f = new SectionCollection.Form();
    f.name = name == null || name.trim().isEmpty() ? customName(text) : name.trim();
    f.prompt = text == null ? "" : text.trim();
    f.group = group == null ? SectionCollection.NO_GROUP_PICK : group;
    String bad = SectionCollection.add(vault, app, f);
    return bad != null ? bad : "Sent to " + app + "'s " + (SectionCollection.NO_GROUP_PICK.equals(f.group) ? "sections (no group)" : "group " + f.group) + " as a section";
  }

  /** Skip sentences with: the field's words and hint; Auto-exclude words: SogniChat's option. */
  public static final String SKIP_LABEL = "Skip sentences with", SKIP_HINT = "words; separated; by semicolons", AUTO_EXCLUDE = "--pk-auto-exclude",
      AUTO_LABEL = "Auto-exclude words in response text: sentences with words that spoil a render left out";

  /** SogniChat's run: its Auto-exclude words switch taken off the arguments and kept with its Document ready setting. */
  public static void takeAutoExclude(File dir, String program, List<String> argv) {
    if (argv == null || !"SogniChat.java".equals(program)) return;
    boolean on = false;
    while (argv.remove(AUTO_EXCLUDE)) on = true;
    String[] v = setting(dir, program).clone();
    if (v.length > F_AUTO && !(on ? ON : OFF).equals(v[F_AUTO])) {
      v[F_AUTO] = on ? ON : OFF;
      rememberAll(dir, program, v);
    }
  }

  /** Skip sentences with's strings: ";" between them, spaces around each left out, empty ones too. */
  public static List<String> needles(String field) {
    List<String> out = new ArrayList<String>();
    if (field == null) return out;
    for (String n : field.split(";")) if (!n.trim().isEmpty()) out.add(n.trim());
    return out;
  }

  /** The words Auto-exclude leaves out (with their plurals), case aside. */
  static final java.util.regex.Pattern SPOILERS = java.util.regex.Pattern.compile(
      "\\b(marks?|specks?|spots?|scars?|liquids?|freckles?|moles?|wrinkles?|anomaly|anomalies|artifacts?|artefacts?|deformed|deformations?|deformity|deformities|tear\\s+ducts?"
          + "|fringes?|watermarks?|water\\s+marks?|fly-?aways?|nasolabial|crow['’]?s|stray\\s+(?:hairs?|strands?)|strands?|creases?|creased|creasing|foams?|foamy|dewy|smears?|smeared|smearing|noise|noisy|screenshots?|screen\\s+shots?|drips?|dripping|dripped|pooling|pooled|bags|waxy|warping|warped|unnatural|unnaturally|patch|horizontal\\s+lines?|forehead\\s+lines?|vertical\\s+lip\\s+lines?|puffy|puffiness|double\\s+chins?|resemblance|visible\\s+texture|digital\\s+generation|shine\\s+of\\s+(?:her|his|the)\\s+skin|slight\\s+redness|spiky|rosy\\s+flush|freckl(?:ing|ed|y)|faint\\s+vertical\\s+lines?|highlight(?:s|ing)?\\s+the\\s+texture|fine\\s+lines?|worry\\s+lines?|expression\\s+lines?|pinkish\\s+flush|geographical\\s+inconsistenc(?:y|ies)|pixels?|pixelation|pixelated|white\\s+space|interspersed|pixelated\\s+squares?|significantly\\s+altered|visual\\s+inconsistenc(?:y|ies)|anatomical\\s+inconsistenc(?:y|ies)|glitch(?:-like|y|es)?|mashed\\s+together|visual\\s+merge|merg(?:e|es|ed|ing)|errors?|lacks\\s+anatomical\\s+coherence|blend(?:s|ed|ing)|surreal|grotesque|unrealistic(?:ally)?|distort(?:ed|ion|ions)|mass|masses|drastic(?:ally)?|anatomically\\s+incorrect|pinkish\\s+structure|dark\\s+dots?|unable\\s+to\\s+provide|interacting|indistinct\\s+shapes?|rectangular\\s+shapes?|pinkish-red\\s+flush(?:ing|ed)?|anatomical\\s+rendering|physically\\s+inconsistent|yellow\\s+highlights?|distinct\\s+highlights?|stylized\\s+highlights?|white\\s+highlights?|specular\\s+highlights?|highlight\\s+lines?|phallic|reddish\\s+tint|swirling\\s+patterns?|glossy\\s+texture|unusually\\s+shaped|pinkish-white\\s+substance|stark\\s+reflections?|wet\\s+appearance|avatarro|eternal-ai|image\\s+is\\s+titled|ai[-\\s]generated|ai\\s+generation|skin\\s+texture|droplets?|streaks?|streaked|streaky|streaking|prominent\\s+streams?|asymmetr(?:y|ies|ic|ical|ically)|glabellar|file\\s*names?|bumps?|enhanced|high\\s+level\\s+of\\s+detail|fuzzy|tooth\\s+jewels?|pigmentation|peach\\s+fuzz|short\\s+hairs|shaving|shaven|porous|pores|textured|sheens?|sheeny|down\\s+the\\s+bridge|receding\\s+hairlines?|texture\\s+sprays?|painterly|flash|flashes|bright\\s+circular\\s+highlights?|digitally\\s+painted|patches|patchy|smudges?|smudged|smudging|sections?|crinkles?|crinkled|crinkly|flares?|flaring|over-?exposure|over-?exposed|sweat|sweaty|sweating|pores?|cross-?hatch(?:ing|ed|es)?|brush-?strokes?|brush\\s+strokes?|white\\s+liquids?|xxx|external\\s+sites?|liquid-like\\s+substances?|fluids?|milky|serum-like\\s+substances?|wet\\s+or\\s+humid\\s+environments?|distressed\\s+borders?|artguru|nsfw|cleft|dimpled?|dimples|anatomically\\s+impossible|white\\s+substances?|dramatic\\s+black\\s+eyelashes|(?:stylized\\s+)?anatomical\\s+lines|shading\\s+lines|structurally\\s+inconsistent|inconsistent|over-?process(?:ed|ing)?|almost\\s+white|sharp\\s+highlights?|(?:white|stark)\\s+(?:[\\w-]+\\s+){0,2}highlights?|stylized\\s+filters?|image\\s+generation|retouch(?:ed|ing)?|ai\\s+images?|ai\\s+(?:art|imagery)|(?:digitally|ai)[\\s-]+generated|generated\\s+(?:by|or|with|into)|artificial\\s+intelligence|computer[\\s-]+generated|by\\s+ai\\b|uncanny|airbrush(?:ed|ing)?|overly\\s+smooth|hyper-smooth|plastic-like|high[\\s-]resolution|signatures?|malformed|physically\\s+impossible|illogical|compression\\s+signs?|image\\s+nature|aberrations?|lacks?\\s+(?:[\\w-]+\\s+){0,2}details?|third\\s+(?:hand|arm|leg)|additional\\s+limbs?|extra\\s+(?:fingers?|limbs?|hands?|arms?|legs?)|no\\s+corresponding|logical\\s+way|visible\\s+belt\\s+loops?|prominent\\s+waves?|red\\s+lines?|veins?|veiny|shows\\s+definition|rhinestones?|irregular\\s+stains?|artifact(?:ing|ed)|smudgy|background\\s+consists\\s+of\\s+a\\s+body\\s+of\\s+water|heavy\\s+application\\s+of\\s+(?:[\\w-]+\\s+){0,3}blush|halftone(?:\\s+dots?)?|heavily\\s+shadowed|outlined\\s+in\\s+black|(?:stylized\\s+)?hatching(?:\\s+lines?)?|creamy\\s+highlights?|defined\\s+with\\s+shading|obscuring\\s+the\\s+rest|single\\s+highlights?|highlights?\\s+on\\s+the\\s+tip|flush\\s+of\\s+(?:[\\w-]+\\s+)?pink|pink\\s+flush|(?:single\\s+)?curved\\s+lines?|single\\s+lines?|outlines?\\s+at\\s+the\\s+tip|dark\\s+circles?|faint\\s+shadows?|shadows?\\s+under\\s+(?:her|his|the)\\s+eyes|masked\\s+into|hold(?:s|ing)?\\s+open\\s+the\\s+skin|complete\\s+absence|separate\\s+anatomical\\s+areas?|misaligned|indentations?|(?:ornate\\s+)?line-?work|confusing\\s+mishmash|different\\s+body\\s+parts?|what\\s+appears\\s+to\\s+be|image\\s+you\\s+provided)\\b"
          // (02122026: thumb placement, geometric correctness, integration, and the excluded words list.)
          + "|\\b(?:thumb\\s+placement|lacks\\s+correct|geometrically\\s+(?:in)?correct|integrat(?:ion|ions|ed\\s+into|es\\s+into|ing\\s+into)|additional\\s+hands?|misshapen|disconnected|low-resolution"
          + "|digitally|rendered|melded|anatomical|realism|foreground\\s+phallus|provided|contains|prohibit\\w*|mimic\\w*|melted|fused|incorrect|incorrectly|detached"
          + "|leng(?:ht|th)ened|describe[sd]?|describing|ignoring\\s+gravity|disproportionate\\w*|aw?kward|aw?kwardly|out\\s+of\\s+proportion|bizarre|indistinct)\\b"
          + "|anatomical\\s+and\\s+structural\\s+inconsistenc(y|ies)" + "|\\bnote\\s*:|\\*\\s*note\\b"
          // (0512: a render's texture said to be unlike a photograph's.)
          + "|\\bsharp\\s+resolution\\b|\\bresolution\\s+of\\s+a\\s+photograph\\b|\\btextures?\\s+(?:are|is)\\s+uneven\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  /**
   * SPOILERS by the letter its words start with: a sentence looked through only for the words that can start in it (one
   * pattern of hundreds of words, tried at every word of every sentence of every answer, kept a core busy while answers were saved).
   * Finds what SPOILERS finds.
   */
  static final FirstLetters SPOILER_BUCKETS = new FirstLetters(SPOILERS);

  /** A pattern split by its words' first letters (`\\b(a|b|...)\\b` groups); what starts otherwise is always looked for. */
  static final class FirstLetters {
    final java.util.regex.Pattern[] byLetter = new java.util.regex.Pattern[26];
    final java.util.regex.Pattern any;

    FirstLetters(java.util.regex.Pattern whole) {
      int flags = whole.flags();
      List<String> tops = alternatives(whole.pattern());
      List<List<String>> letters = new ArrayList<List<String>>();
      for (int i = 0; i < 26; i++) letters.add(new ArrayList<String>());
      List<String> rest = new ArrayList<String>();
      for (String top : tops) {
        String inner = null;
        if (top.startsWith("\\b(?:") && top.endsWith(")\\b")) inner = top.substring(6, top.length() - 3);
        else if (top.startsWith("\\b(") && !top.startsWith("\\b(?") && top.endsWith(")\\b")) inner = top.substring(3, top.length() - 3);
        // (The group must close at its end: "\\b(a)|(b)\\b" is no group of its own.)
        if (inner != null && !closesAtEnd(top.substring(top.indexOf('('))) ) inner = null;
        if (inner == null) {
          rest.add(top);
          continue;
        }
        for (String alt : alternatives(inner)) {
          char c = alt.isEmpty() ? 0 : Character.toLowerCase(alt.charAt(0));
          // (A first letter followed by ?, * or { is not certain: looked for always.)
          boolean sure = c >= 'a' && c <= 'z' && (alt.length() < 2 || "?*{".indexOf(alt.charAt(1)) < 0);
          if (sure) letters.get(c - 'a').add(alt);
          else rest.add("\\b(?:" + alt + ")\\b");
        }
      }
      for (int i = 0; i < 26; i++) if (!letters.get(i).isEmpty()) byLetter[i] = java.util.regex.Pattern.compile("\\b(?:" + String.join("|", letters.get(i)) + ")\\b", flags);
      any = rest.isEmpty() ? null : java.util.regex.Pattern.compile(String.join("|", rest), flags);
    }

    /** The alternatives (regular expressions) each between `pre` and `post`, by their first letter. */
    FirstLetters(List<String> alts, String pre, String post, int flags) {
      List<List<String>> letters = new ArrayList<List<String>>();
      for (int i = 0; i < 26; i++) letters.add(new ArrayList<String>());
      List<String> rest = new ArrayList<String>();
      for (String alt : alts) {
        // (Quoted: "\\Qscar\\E": its first letter after \\Q.)
        String lead = alt.startsWith("\\Q") ? alt.substring(2) : alt;
        char c = lead.isEmpty() ? 0 : Character.toLowerCase(lead.charAt(0));
        boolean sure = c >= 'a' && c <= 'z' && (lead.length() < 2 || "?*{".indexOf(lead.charAt(1)) < 0 || alt.startsWith("\\Q"));
        if (sure) letters.get(c - 'a').add(alt);
        else rest.add(alt);
      }
      for (int i = 0; i < 26; i++) if (!letters.get(i).isEmpty()) byLetter[i] = java.util.regex.Pattern.compile(pre + "(?:" + String.join("|", letters.get(i)) + ")" + post, flags);
      any = rest.isEmpty() ? null : java.util.regex.Pattern.compile(pre + "(?:" + String.join("|", rest) + ")" + post, flags);
    }

    boolean find(String s) {
      if (s == null) return false;
      boolean[] seen = new boolean[26];
      int n = s.length();
      for (int i = 0; i < n; i++) {
        char c = s.charAt(i);
        if (!Character.isLetterOrDigit(c) && c != '_') continue;
        // (A start wherever the letter before is no ASCII letter, digit or _: as many starts as any of the patterns' own, or more.)
        char b = i == 0 ? ' ' : s.charAt(i - 1);
        boolean start = !(b >= 'a' && b <= 'z' || b >= 'A' && b <= 'Z' || b >= '0' && b <= '9' || b == '_');
        if (!start) continue;
        char l = Character.toLowerCase(c);
        if (l >= 'a' && l <= 'z' && !seen[l - 'a']) {
          seen[l - 'a'] = true;
          if (byLetter[l - 'a'] != null && byLetter[l - 'a'].matcher(s).find()) return true;
        }
      }
      return any != null && any.matcher(s).find();
    }

    /** A pattern's alternatives at its own level ("a|(b|c)|d": a, (b|c), d), escapes and classes kept whole. */
    static List<String> alternatives(String p) {
      List<String> out = new ArrayList<String>();
      int depth = 0, from = 0;
      boolean cls = false;
      for (int i = 0; i < p.length(); i++) {
        char c = p.charAt(i);
        if (c == '\\') {
          i++;
          continue;
        }
        if (cls) {
          if (c == ']') cls = false;
          continue;
        }
        if (c == '[') cls = true;
        else if (c == '(') depth++;
        else if (c == ')') depth--;
        else if (c == '|' && depth == 0) {
          out.add(p.substring(from, i));
          from = i + 1;
        }
      }
      out.add(p.substring(from));
      return out;
    }

    /** Whether the group opening at `g`'s start closes at its last ")" before "\\b" only. */
    static boolean closesAtEnd(String g) {
      int depth = 0;
      boolean cls = false;
      int end = g.length() - 3;
      for (int i = 0; i < g.length(); i++) {
        char c = g.charAt(i);
        if (c == '\\') {
          i++;
          continue;
        }
        if (cls) {
          if (c == ']') cls = false;
          continue;
        }
        if (c == '[') cls = true;
        else if (c == '(') depth++;
        else if (c == ')') {
          depth--;
          if (depth == 0) return i == end;
        }
      }
      return false;
    }
  }

  static final java.util.regex.Pattern CAST = java.util.regex.Pattern.compile("\\b(cast|casts|casting)\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern FOREHEAD = java.util.regex.Pattern.compile("\\bforeheads?\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern TEXTURE = java.util.regex.Pattern.compile("\\btextur(e|es|ed)\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern WET_RIBBED = java.util.regex.Pattern.compile("\\b(wet|wetness|ribbed|ribbing)\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern REFLECTION = java.util.regex.Pattern.compile("\\breflections?\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern LINES = java.util.regex.Pattern.compile("\\blines?\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern FACE = java.util.regex.Pattern.compile("\\b(face|faces|facial)\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  /** Two words that spoil a render only together in one sentence. */
  static final java.util.regex.Pattern REFLECTIVE = java.util.regex.Pattern.compile("\\breflective\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern VERTICAL_LINES = java.util.regex.Pattern.compile("\\bvertical\\s+lines?\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern EYEBROWS = java.util.regex.Pattern.compile("\\beyebrows?\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern INDENTATION = java.util.regex.Pattern.compile("\\bindentations?\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern CHIN = java.util.regex.Pattern.compile("\\bchins?\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern HEAVY = java.util.regex.Pattern.compile("\\bheavy\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern EYELIDS = java.util.regex.Pattern.compile("\\beyelids?\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern LIGHT_HITTING = java.util.regex.Pattern.compile("\\blight(?:ing)?\\s+hit(?:s|ting)?\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern NOTICEABLE_HIGHLIGHT = java.util.regex.Pattern.compile("\\bnoticeable\\s+highlights?\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern HAIR = java.util.regex.Pattern.compile("\\bhairs?\\b", java.util.regex.Pattern.CASE_INSENSITIVE);
  static final java.util.regex.Pattern LIPS = java.util.regex.Pattern.compile("(?i)\\blips?\\b"), PAINTED = java.util.regex.Pattern.compile("(?i)\\bpainted\\b");
  /** Blur about her (her face, skin, hair, a figure): the sentence out; a blurred background keeps its sentence (its place). */
  static final java.util.regex.Pattern BLUR = java.util.regex.Pattern.compile("(?i)\\bblur(?:s|red|ry|ring)?\\b");
  static final java.util.regex.Pattern ABOUT_HER = java.util.regex.Pattern.compile("(?i)\\b(?:she|her|hers|herself|he|him|his|woman|girl|man|person|people|subject|model|figure|character|face|facial|features|skin|complexion|hair|eyes?|lips|mouth|nose|cheeks?|chin|forehead|neck|shoulders?|arms?|hands?|fingers?|legs?|body|torso|chest|portrait)\\b");
  /** A highlight on her face or skin ("a subtle highlight on the bridge of her nose", "highlighting her cheekbones"): out; her hair's highlights stay. */
  static final java.util.regex.Pattern HIGHLIGHT = java.util.regex.Pattern.compile("(?i)\\bhighlight(?:s|ed|ing|er)?\\b");
  static final java.util.regex.Pattern FACE_SKIN = java.util.regex.Pattern.compile("(?i)\\b(?:face|facial|nose|forehead|chin|cheeks?|cheekbones?|jaw|jawline|temples?|brow\\s+bone|cupid'?s\\s+bow|skin|complexion|collarbones?|d[eé]colletage)\\b");
  static final java.util.regex.Pattern[][] PAIRS = {{HIGHLIGHT, FACE_SKIN}, {BLUR, ABOUT_HER}, {LIPS, PAINTED}, {CAST, FOREHEAD}, {WET_RIBBED, TEXTURE}, {REFLECTION, FACE}, {REFLECTION, FOREHEAD}, {LINES, FACE}, {HAIR, TEXTURE},
      {FOREHEAD, REFLECTIVE}, {VERTICAL_LINES, EYEBROWS}, {INDENTATION, CHIN}, {HEAVY, EYELIDS}, {LIGHT_HITTING, FOREHEAD}, {NOTICEABLE_HIGHLIGHT, FOREHEAD}};
  /** "*Note this is an AI picture.*" (an asterisk before Note, no colon): cut out whole. */
  static final java.util.regex.Pattern NOTE_SPAN = java.util.regex.Pattern.compile("(?i)[ \\t]*\\*\\s*note\\b(?!\\s*:)[^*\\n]*\\*?");
  /** Words cut out of a sentence that is otherwise kept ("hair that appears wet and is pulled back": "hair that is pulled back"). */
  static final java.util.regex.Pattern CUT_WORDS = java.util.regex.Pattern.compile("(?i)\\b(appears\\s+wet\\s+and|moist\\s+or)\\s+|"
      // "... and are coated in a glossy, deep crimson red lipstick.": the lipstick's coat cut, the lips kept.
      + ",?\\s+and\\s+(?:are\\s+|is\\s+)?coated\\s+in\\s+a\\s+glossy\\b[^.;!]*?\\blipstick(?=\\s*[.;!])|"
      + ",?\\s+with\\s+soft,?\\s+voluminous\\s+waves\\b|"
      + "\\s*\\bMascara\\s+is\\s+visible\\s+on\\s+her\\s+lower\\s+lashes\\.|"
      + "(?<=\\bwith\\s)a\\s+slight\\s+natural\\s+flush\\s+or\\s+|"
      + ",?\\s*(?:with\\s+|and\\s+)?spiderweb-like\\s+patterns?\\b[^.,;!?]*|"
      + ",?\\s*such\\s+as\\s+shock,\\s*ecstasy,?\\s*or\\s+intense\\s+exertion\\b|"
      // "object that is highly phallic in shape": the object kept, the guess cut.
      + "\\s*,?\\s*(?:that|which)\\s+(?:is|are|looks|appears)\\s+(?:\\w+\\s+)?phallic(?:\\s+in\\s+shape)?(?=\\s*[.,;])|"
      // "eyes with dark pupils and white specular highlights.": the highlights at the sentence's end cut, the eyes kept.
      + ",?\\s+(?:and|with)\\s+(?:[\\w-]+\\s+){0,3}?(?:specular|white|distinct|stylized|yellow)\\s+highlights?(?=\\s*[.;!])|,\\s*unusual\\b(?=\\s)|\\bunusual\\s+(?=\\w)|,?\\s+with\\s+(?:(?:some|visible|faint|subtle|fine|small)\\s+)*vertical\\s+(?:lip\\s+)?lines?\\b(?=\\s*[.;!])|(?:,?\\s+(?:and|but)\\s+)?\\bslightly\\s+uneven\\b(?:\\s*\\([^)]*\\))?(?:\\s+and\\b)?");
  /** A bold heading line ("**Skin:**", "* **Specific Visual Anomalies (AI Artifacts):**"); the artifacts one starts a section left out. */
  static final java.util.regex.Pattern HEADING = java.util.regex.Pattern.compile("^\\s*(?:[*\\-+]\\s+)?\\*\\*[^*]+:\\s*\\*\\*.*$|^\\s*(?:[*\\-+]\\s+)?\\*\\*[^*]+\\*\\*:.*$|^\\s*\\*\\*[^*]+\\*\\*\\s*$");
  static final java.util.regex.Pattern ARTIFACT_HEADING = java.util.regex.Pattern.compile("anomal|artifact|artefact|rendering\\s+details|overall\\s+(quality|aesthetic|impression)|skin\\s+(and\\s+)?texture|technical\\s+notes?|distinctive\\s+features?|glitch\\s+effects?|content\\s+warnings?|important\\s+note|image\\s+quality|text\\s+and\\s+editing|watermarks?|avatarro|image\\s+metadata|image\\s+style|image\\s+details?|technical\\s+(?:observations?|details?)|other\\s+details?|artistic\\s+details?|fusion|user\\s+interface(?:\\s+elements)?|image\\s+type(?:\\s+and\\s+context)?|top\\s+edge|formatting|(?:top|bottom)\\s+(?:black\\s+)?bar|on\\s+the\\s+face\\s*:|the\\s+extra\\s+figure|^\\W*quality\\W*$|technical\\s*/\\s*stylistic\\s+notes?|stylistic\\s+rendering|anatomical\\s+(?:errors?|inconsistenc(?:y|ies))|\\*\\*\\s*text\\s*:?\\s*\\*\\*\\s*:?\\s*$", java.util.regex.Pattern.CASE_INSENSITIVE);
  /** A Skin Texture field ("* **Skin Texture:** ...", "    *   Skin Texture: ..."): the line left out whole. */
  static final java.util.regex.Pattern HEADING_ONLY_OUT = java.util.regex.Pattern.compile("(?i)^\\s*(?:[*\\-+]\\s+)?\\*\\*\\s*(?:text|composition)\\s+and\\s+markings\\s*:?\\s*\\*\\*\\s*:?\\s*$");
  static final java.util.regex.Pattern TEXT_FIELD = java.util.regex.Pattern.compile("(?i)^\\s*(?:[*\\-+]\\s+)?\\*\\*\\s*(?:text|avatarro)\\s*:?\\s*\\*\\*");
  static final java.util.regex.Pattern SKIN_TEXTURE_FIELD = java.util.regex.Pattern.compile("(?i)^\\s*(?:[*\\-+]\\s+)?(?:\\*\\*)?skin\\s+(?:and\\s+)?texture(?:\\*\\*)?\\s*:");

  /** Auto-exclude's Word list button, and what its popup lists. */
  public static final String WORD_LIST = "Word list";
  public static final String AUTO_WORDS_TITLE = "Auto-exclude: words and sections left out";
  /** Utils menu's item for it. */
  public static final String AUTO_WORDS_MENU = "Auto-exclude list";
  public static final String AUTO_WORDS = "Sentences with these words are left out: mark, spot, scar, freckle, mole, wrinkle, anomaly, artifact, deformed, tear duct, facial lines, fringe, watermark, flyaway, nasolabial, crow's feet, stray hair, strand, pores, cross-hatching, brushstroke, crease, foam, dewy, smeared, blur (about her: face, skin, hair, a figure), highlights on her face or skin, noise, Note:, screenshot, drips, pooling, cast with forehead, smudge, sections, crinkled, flares, overexposure, sweat, bags, waxy, digitally painted, patches, sheen, down the bridge, wet or ribbed with texture, reflection with face, receding hairline, texture spray, painterly, flash, bright circular highlight, hair with texture, warping, unnatural, patch, reflections with forehead, forehead with reflective, horizontal lines, vertical lines with eyebrows, pigmentation, peach fuzz, short hairs, shaving, porous, textured, *Note, indentation with chin, bump, enhanced, high level of detail, heavy with eyelids, forehead lines, fuzzy, tooth jewel; puffiness, double chin, resemblance, visible texture, digital generation, vertical lip lines, shine of her skin, slight redness, spiky, rosy flush, light hitting the forehead, faint vertical lines, pinkish flush, geographical inconsistencies, distressed border, artguru, NSFW, cleft, dimple, anatomically impossible, white substance, dramatic black eyelashes, stylized anatomical lines, shading lines, structurally inconsistent, inconsistent, lips with painted, over-processing, almost white, sharp highlights, white vertical highlights, stylized filter, image generation, retouching, AI images, AI art, AI-generated, generated by, artificial intelligence, computer-generated, uncanny, airbrushed, overly smooth, hyper-smooth, plastic-like, high-resolution, signature, malformed, physically impossible, illogical, compression signs, image nature, aberration, lacks detail, third hand, additional limbs, extra fingers, no corresponding, logical way, visible belt loops, a prominent wave, red lines, veins, shows definition, rhinestone, irregular stain, the background consists of a body of water, **Text:** and **Avatarro** fields, white liquid, xxx, external site, liquid-like substance, fluids, fluid, milky, serum-like substance, wet or humid environment, pixels, pixelation, pixelated, white space, interspersed, pixelated squares, significantly altered, visual / anatomical inconsistencies, glitch-like, mashed together, visual merge, merging, error, lacks anatomical coherence, blending, surreal, grotesque, unrealistic, distorted, distortion, mass, masses, drastically, anatomically incorrect, pinkish structure, dark dot, unable to provide, interacting, indistinct shapes, rectangular shape, pinkish-red flushing, specific anatomical rendering, physically inconsistent, yellow / distinct / stylized / white / specular highlights, highlight lines, phallic, reddish tint, swirling patterns, glossy texture, unusually shaped, pinkish-white substance, heavy application of blush, halftone dots, heavily shadowed, outlined in black, hatching lines, creamy highlight, defined with shading, obscuring the rest, single highlight, highlight on the tip, flush of pink, curved line, single line, outline at the tip, dark circles, faint shadows, shadows under her eyes, masked into, hold open the skin, complete absence, separate anatomical area, misaligned, indentation, ornate line-work, confusing mishmash, different body part, what appears to be, image you provided, thumb placement, lacks correct, geometrically correct / incorrect, integration (Necklace Integration and the like), additional hand, misshapen, disconnected, low-resolution, digitally, rendered, melded, anatomical, realism, foreground phallus, provided, contains, prohibit, mimic, melted, fused, incorrect, detached, lengthened, describe, ignoring gravity, disproportionate, awkward, awkwardly, out of proportion, bizarre, indistinct, stark reflections, wet appearance, Avatarro, eternal-ai, image is titled, AI-generated, AI generation, skin texture, droplets, streaks, prominent stream, asymmetry, glabellar lines, filename, noticeable highlight with forehead, highlights the texture, fine lines, worry lines, expression lines, freckling; \"slightly uneven (...)\" cut out; the Rendering Details, Overall Quality, Overall Aesthetic, Overall Impression, Skin Texture, Important Note on Content, Watermark, Text/Watermarks and Technical/Stylistic Notes, Text, Avatarro, Image Metadata and Style, Image Style, Image Quality, Text and Editing, Image Details, Technical Observation, Technical Details, Other Details, Artistic Details, Fusion and Quality sections; the User Interface (Elements), Image Type and Context, Top Edge, Formatting, Top / Bottom (Black) Bar, On the face and The Extra Figure sections and fields; the Text and Markings and Composition and Markings headings (their text kept); \"appears wet and\", \"moist or\", \"and are coated in a glossy ... lipstick\", \"with soft, voluminous waves\", \"Mascara is visible on her lower lashes.\", \"with a slight natural flush or\", \"spiderweb-like patterns\" and \", such as shock, ecstasy, or intense exertion\" cut out of their sentences.\n\nThe \"AI artifacts\" section is left out too.";

  /** A sentence Auto-exclude leaves out. */
  /** The Word list's own edits (set by the app): words added (a sentence with one is left out) and built-in ones deleted (no longer leave a sentence out). */
  public static final List<String> ADDED_WORDS = new java.util.concurrent.CopyOnWriteArrayList<String>();
  public static final List<String> DELETED_WORDS = new java.util.concurrent.CopyOnWriteArrayList<String>();
  /** Added words switched off (kept in the list, not used: to test what one does). */
  public static final List<String> OFF_WORDS = new java.util.concurrent.CopyOnWriteArrayList<String>();
  /** Built-in words taken out of the list with ✕ (not used, as deleted ones, and not listed): "x" lines. */
  public static final List<String> REMOVED_WORDS = new java.util.concurrent.CopyOnWriteArrayList<String>();

  /**
   * An added word as a pattern: "*" any letters ("horr*": horrible, horrid), whole words only, case aside.
   */
  /** The words' patterns, made once (the answers' every sentence asked for each added word's again). */
  private static final java.util.Map<String, java.util.regex.Pattern> WORD_PATTERNS = new java.util.concurrent.ConcurrentHashMap<String, java.util.regex.Pattern>();
  private static final java.util.Map<String, java.util.regex.Pattern> FORM_PATTERNS = new java.util.concurrent.ConcurrentHashMap<String, java.util.regex.Pattern>();

  public static java.util.regex.Pattern wordPattern(String w) {
    java.util.regex.Pattern p = WORD_PATTERNS.get(w);
    if (p == null) {
      if (WORD_PATTERNS.size() > 5000) WORD_PATTERNS.clear();
      WORD_PATTERNS.put(w, p = makeWordPattern(w));
    }
    return p;
  }

  /** A deleted word with its forms ("mark": marks, marked), made once. */
  static java.util.regex.Pattern formPattern(String w) {
    java.util.regex.Pattern p = FORM_PATTERNS.get(w);
    if (p == null) {
      if (FORM_PATTERNS.size() > 5000) FORM_PATTERNS.clear();
      FORM_PATTERNS.put(w, p = java.util.regex.Pattern.compile("(?i)(?<![\\w-])" + java.util.regex.Pattern.quote(w) + "(?:s|es|ed|ing|y)?(?![\\w-])"));
    }
    return p;
  }

  static java.util.regex.Pattern makeWordPattern(String w) {
    StringBuilder sb = new StringBuilder("(?i)(?<![\\w-])");
    String[] parts = w.trim().split("\\*", -1);
    for (int i = 0; i < parts.length; i++) {
      if (i > 0) sb.append("[\\w-]*");
      sb.append(java.util.regex.Pattern.quote(parts[i]));
    }
    return java.util.regex.Pattern.compile(sb.append("(?![\\w-])").toString());
  }

  /** Whether an added entry is a conversion ("ugly=beautiful", "horrible="). */
  public static boolean conversion(String entry) {
    return entry.indexOf('=') > 0;
  }

  /**
   * The Word list's conversions on the text: "ugly=beautiful" puts beautiful for ugly; "horrible=" (nothing after =) cuts
   * horrible and the rest of its sentence ("horr*=" with any letters).
   */
  public static String convert(String text) {
    if (text == null) return null;
    for (String e : ADDED_WORDS) {
      if (!conversion(e)) continue;
      int eq = e.indexOf('=');
      String from = e.substring(0, eq).trim(), to = e.substring(eq + 1).trim();
      if (from.isEmpty()) continue;
      java.util.regex.Pattern p = wordPattern(from);
      if (to.isEmpty()) {
        // The word and the rest of its sentence out (its end kept: the next sentence starts as it did).
        text = java.util.regex.Pattern.compile(p.pattern() + "[^.!?\\n]*").matcher(text).replaceAll("");
        text = text.replaceAll("[ \\t]*,?[ \\t]+([.!?])", "$1").replaceAll("(?m)[ \\t]+$", "");
      } else text = p.matcher(text).replaceAll(java.util.regex.Matcher.quoteReplacement(to));
    }
    return text;
  }

  /** The Word list's built-in items, as the list shows them ("mark", "cast with forehead", ...). */
  public static List<String> builtInWords() {
    String t = AUTO_WORDS.substring(AUTO_WORDS.indexOf(':') + 1);
    int end = t.indexOf("; the ");
    if (end > 0) t = t.substring(0, end);
    List<String> out = new ArrayList<String>();
    for (String w : t.split(",\\s*|;\\s*")) if (!w.trim().isEmpty()) out.add(w.trim());
    return out;
  }

  /** An item's word as found in a sentence ("cast with forehead": cast; "blur (about her...)": blur; "geometrically correct / incorrect": geometrically correct). */
  private static final java.util.Map<String, String> ITEM_WORDS = new java.util.concurrent.ConcurrentHashMap<String, String>();

  public static String itemWord(String item) {
    String w = ITEM_WORDS.get(item);
    if (w == null) {
      if (ITEM_WORDS.size() > 5000) ITEM_WORDS.clear();
      ITEM_WORDS.put(item, w = makeItemWord(item));
    }
    return w;
  }

  static String makeItemWord(String item) {
    return item.replaceAll("(?i)\\s+with\\s+.*$", "").replaceAll("\\s*\\(.*$", "").replaceAll("\\s*/.*$", "").replaceAll("[\"*]", "").trim();
  }

  /** The edits as kept in a file: "+word" added, "-item" deleted, a line each. */
  public static String editsText() {
    StringBuilder sb = new StringBuilder();
    for (String w : ADDED_WORDS) sb.append('+').append(w).append('\n');
    for (String w : OFF_WORDS) sb.append('~').append(w).append('\n');
    for (String w : DELETED_WORDS) sb.append('-').append(w).append('\n');
    for (String w : REMOVED_WORDS) sb.append('x').append(w).append('\n');
    return sb.toString();
  }

  public static void readEdits(String text) {
    ADDED_WORDS.clear();
    DELETED_WORDS.clear();
    OFF_WORDS.clear();
    REMOVED_WORDS.clear();
    if (text == null) return;
    for (String line : text.split("\n")) {
      String w = line.trim();
      if (w.length() < 2) continue;
      if (w.charAt(0) == '+') ADDED_WORDS.add(w.substring(1).trim());
      else if (w.charAt(0) == '-') DELETED_WORDS.add(w.substring(1).trim());
      else if (w.charAt(0) == '~') OFF_WORDS.add(w.substring(1).trim());
      else if (w.charAt(0) == 'x' && w.length() > 1) {
        // Removed: not used (as a deleted one) and not listed.
        String r = w.substring(1).trim();
        REMOVED_WORDS.add(r);
        if (!DELETED_WORDS.contains(r)) DELETED_WORDS.add(r);
      }
    }
  }

  /** The added words (conversions aside) as one pattern, and the deleted ones with their forms as another, made again only when the lists change. */
  private static volatile Object[] wordsOnce;

  private static Object[] wordPatterns() {
    int key = ADDED_WORDS.hashCode() * 31 + DELETED_WORDS.hashCode();
    Object[] w = wordsOnce;
    if (w != null && (Integer) w[0] == key) return w;
    List<String> added = new ArrayList<String>();
    for (String a : ADDED_WORDS) if (!a.isEmpty() && !conversion(a)) added.add(a);
    List<String> deleted = new ArrayList<String>();
    for (String item : DELETED_WORDS) {
      String d = itemWord(item);
      if (!d.isEmpty() && !deleted.contains(d)) deleted.add(d);
    }
    // (Longer first: "red hair" before "red".)
    java.util.Comparator<String> longer = (a, b) -> b.length() - a.length();
    java.util.Collections.sort(added, longer);
    java.util.Collections.sort(deleted, longer);
    java.util.regex.Pattern add = null, del = null;
    FirstLetters addBy = null;
    if (!added.isEmpty()) {
      StringBuilder sb = new StringBuilder("(?i)(?<![\\w-])(?:");
      List<String> alts = new ArrayList<String>();
      for (int i = 0; i < added.size(); i++) {
        if (i > 0) sb.append('|');
        StringBuilder one = new StringBuilder();
        String[] parts = added.get(i).trim().split("\\*", -1);
        for (int k = 0; k < parts.length; k++) {
          if (k > 0) one.append("[\\w-]*");
          one.append(java.util.regex.Pattern.quote(parts[k]));
        }
        sb.append(one);
        alts.add(one.toString());
      }
      add = java.util.regex.Pattern.compile(sb.append(")(?![\\w-])").toString());
      // (By their first letters too: what spoils() looks through.)
      addBy = new FirstLetters(alts, "(?i)(?<![\\w-])", "(?![\\w-])", 0);
    }
    if (!deleted.isEmpty()) {
      StringBuilder sb = new StringBuilder("(?i)(?<![\\w-])(?:");
      for (int i = 0; i < deleted.size(); i++) sb.append(i > 0 ? "|" : "").append(java.util.regex.Pattern.quote(deleted.get(i)));
      del = java.util.regex.Pattern.compile(sb.append(")(?:s|es|ed|ing|y)?(?![\\w-])").toString());
    }
    w = new Object[] {key, add, del, addBy};
    wordsOnce = w;
    return w;
  }

  /**
   * The chat's own talk at an answer's end ("You can use this detailed prompt in tools like Midjourney, DALL-E 3, or Stable
   * Diffusion...", "Let me know if...", "I hope this helps"): no part of the picture, left out (it landed in Not sorted).
   */
  static final java.util.regex.Pattern CHAT_TALK = java.util.regex.Pattern.compile("(?i)\\b(?:you\\s+can\\s+use\\s+this|use\\s+this\\s+(?:detailed\\s+)?(?:prompt|description)"
      + "|midjourney|dall[-\u00b7 ]?e|stable\\s+diffusion|let\\s+me\\s+know\\s+if|i\\s+hope\\s+this\\s+helps|feel\\s+free\\s+to|if\\s+you(?:'|\u2019)?d\\s+like|would\\s+you\\s+like\\s+me\\s+to"
      + "|here(?:'|\u2019)?s\\s+(?:a|the)\\s+(?:detailed\\s+)?(?:prompt|description)\\s+(?:you|for)|to\\s+recreate\\s+this\\s+(?:character|image|picture)"
      // ("This appears to be a separate look for the same character, perhaps ... an alternate outfit suggestion"; "She is
      // wearing the same outfit and hat": the chat comparing its own texts, no picture of anything.)
      + "|(?:separate|different|alternate|alternative)\\s+(?:look|outfit|version|variant)s?\\s+(?:for|of)\\s+the\\s+same\\s+character|alternate\\s+outfit\\s+suggestion"
      + "|perhaps\\s+for\\s+a\\s+different\\s+scene|(?:image|picture|photo)\\s+(?:depicts|contains|shows)\\s+(?:graphic|explicit)\\s+sexual\\s+content|remove\\s+(?:all\\s+)?(?:the\\s+)?(?:texts?|writing|watermarks?)\\s+from\\s+(?:the\\s+)?(?:image|picture|photo)|(?:wearing|in)\\s+the\\s+same\\s+(?:outfit|clothes|clothing|attire|dress)(?:\\s+and\\s+(?:a\\s+|her\\s+)?\\w+)?(?=\\s*[.!]?\\s*$))\\b");

  static boolean spoils(String sentence) {
    if (CHAT_TALK.matcher(sentence).find()) return true;
    // The Word list's own: an added word leaves the sentence out; a deleted one is taken out of it before the built-in words are looked for.
    // (Each list one pattern: a word's own pattern for each of hundreds of words, for every sentence of every answer, took minutes.)
    Object[] wp = wordPatterns();
    if (wp[3] != null ? ((FirstLetters) wp[3]).find(sentence) : wp[1] != null && ((java.util.regex.Pattern) wp[1]).matcher(sentence).find()) return true;
    // (Its forms too: "mark" takes "marks", "marked".)
    if (wp[2] != null) sentence = ((java.util.regex.Pattern) wp[2]).matcher(sentence).replaceAll(" ");
    if (SPOILER_BUCKETS.find(sentence)) return true;
    // Words left out only together in one sentence: cast and forehead, wet or ribbed and texture, reflection and face, lines and face.
    for (java.util.regex.Pattern[] pair : PAIRS) if (pair[0].matcher(sentence).find() && pair[1].matcher(sentence).find()) return true;
    return false;
  }

  /** Auto-exclude words: the "AI artifacts" section (its heading to the next bold heading) and each sentence with a spoiling word left out. */
  public static String autoExclude(String text) {
    // First the words cut out of sentences that stay.
    if (text != null) text = CUT_WORDS.matcher(text).replaceAll("");
    // The Word list's conversions ("ugly=beautiful", "horrible=").
    if (text != null) text = convert(text);
    // A typo the model makes: "i.s" for "is" (its dot would end the sentence there).
    if (text != null) text = text.replaceAll("\\bi\\.s\\b", "is");
    // An "*Note ...*" aside: cut whole, its closing asterisk too.
    if (text != null) text = NOTE_SPAN.matcher(text).replaceAll("");
    if (text == null) return "";
    StringBuilder kept = new StringBuilder();
    boolean in = false, sectionOut = false;
    for (String line : text.replace("\r", "").split("\n", -1)) {
      boolean heading = HEADING.matcher(line).matches();
      // "**Text and Markings**", "**Composition and Markings**": a heading in the wrong place: the line out, its text kept.
      if (heading && HEADING_ONLY_OUT.matcher(line).find()) {
        in = false;
        continue;
      }
      // A section out ("**User Interface Elements**"): its fields too, whatever their names; a field out: only it.
      if (heading && line.trim().startsWith("**")) {
        sectionOut = ARTIFACT_HEADING.matcher(line).find();
        in = sectionOut;
      } else if (heading) in = sectionOut || ARTIFACT_HEADING.matcher(line).find();
      // A field with its text on the line ("* **Skin Texture:** High detail."): only that line out, not a section.
      if (heading && in && !sectionOut && headingLevel(line) < 0 && line.trim().startsWith("*") && !line.trim().startsWith("**")) {
        in = false;
        continue;
      }
      if (in) continue;
      if (SKIN_TEXTURE_FIELD.matcher(line).find()) continue;
      // "**Text:** ..." and "**Avatarro** ..." (with their text on the line): out whole.
      if (TEXT_FIELD.matcher(line).find()) continue;
      // A field named by a spoiling word ("*   **Warping:** ...", "*   **Unnatural Reflection:** ..."): out whole.
      java.util.regex.Matcher lab = FIELD_LABEL.matcher(line);
      if (lab.lookingAt() && spoils(lab.group().replace("*", " "))) continue;
      kept.append(line).append('\n');
    }
    String t = kept.length() > 0 ? kept.substring(0, kept.length() - 1) : "";
    return sentencesOut(t, (List<String>) null);
  }

  /** Skip sentences with: each sentence holding one of `needles` (case aside) left out. */
  public static String skipSentences(String text, List<String> needles) {
    if (text == null || needles == null || needles.isEmpty()) return text == null ? "" : text;
    List<String> low = new ArrayList<String>();
    for (String n : needles) low.add(n.toLowerCase(java.util.Locale.ROOT));
    return sentencesOut(text, low);
  }

  /**
   * The text without the sentences that match (`needles`, else Auto-exclude's words): line by line, a sentence
   * ending at . ! ? (or the line's end); a line left with only its bullet or bold label goes too.
   */
  /** A field's label at a line's start: "*   **Earrings:** " (its bullet, its bold name, the colon and spaces after). */
  static final java.util.regex.Pattern FIELD_LABEL = java.util.regex.Pattern.compile("^\\s*[*\\-+]\\s+\\*\\*[^*]+\\*\\*:?\\s*");

  static String sentencesOut(String text, List<String> needles) {
    final List<String> low = needles;
    return sentencesOut(text, (java.util.function.Predicate<String>) sentence -> {
      if (low == null) return spoils(sentence);
      String sl = sentence.toLowerCase(java.util.Locale.ROOT);
      for (String n : low) if (sl.contains(n)) return true;
      return false;
    });
  }

  /**
   * The model's refusals ("I'm sorry, but I can't help with that.", "I am unable to provide a description of this
   * image."): never wanted in a prompt, left out always (a text with only a refusal is empty: skipped, its name red in the batch log).
   */
  static final java.util.regex.Pattern REFUSAL = java.util.regex.Pattern.compile(
      "\\b(?:i\\s*(?:'|\u2019)?\\s*m|i\\s+am)\\s+(?:so\\s+|very\\s+|truly\\s+)?sorry\\b|^\\W*sorry\\b"
          + "|\\bi\\s+(?:can\\s*(?:'|\u2019)?\\s*t|cannot|can\\s+not|won\\s*(?:'|\u2019)?\\s*t|will\\s+not|am\\s+(?:unable|not\\s+able)|(?:'|\u2019)\\s*m\\s+(?:unable|not\\s+able)|must\\s+decline|have\\s+to\\s+decline|(?:'|\u2019)\\s*ll\\s+have\\s+to\\s+decline)\\b"
          + "|\\b(?:unable|not\\s+able)\\s+to\\s+(?:provide|describe|assist|help|fulfil|fulfill|comply|process|analy[sz]e|create|generate|identify|discuss|view|see)\\b"
          + "|\\bprogrammed\\s+to\\s+(?:decline|refuse|avoid|not)\\b|\\b(?:decline|refuse)\\s+(?:requests?|to\\s+(?:describe|provide|help|assist|analy[sz]e))\\b"
          + "|\\bas\\s+an\\s+ai\\b|\\bagainst\\s+(?:my|the|our)\\s+(?:content\\s+)?(?:guidelines|polic(?:y|ies)|rules)\\b|\\bcontent\\s+polic(?:y|ies)\\b"
          + "|\\bhelp\\s+(?:you\\s+)?with\\s+(?:something|anything)\\s+else\\b|\\bother\\s+(?:questions|requests)\\b",
      java.util.regex.Pattern.CASE_INSENSITIVE);

  /** The text without the model's refusal sentences. */
  public static String withoutRefusals(String text) {
    if (text == null || text.isEmpty()) return text == null ? "" : text;
    if (!REFUSAL.matcher(text).find()) return text;
    return sentencesOut(text, (java.util.function.Predicate<String>) sentence -> REFUSAL.matcher(sentence.trim()).find()).trim();
  }

  static final java.util.regex.Pattern SENTENCE_END = java.util.regex.Pattern.compile("(?:[^.!?]|[.!?]+(?=[^\\s.!?\"'\u201d)\\]]))+(?:[.!?]+[\"'\u201d)\\]]*|$)");
  static final java.util.regex.Pattern HEADING_LINE = java.util.regex.Pattern.compile("^(\\s*)([*\\-+]\\s+)?\\*\\*[^*]+\\*\\*\\s*:?\\s*$");

  static String sentencesOut(String text, java.util.function.Predicate<String> drop) {
    StringBuilder out = new StringBuilder();
    // (A dot inside a name, "photo.png.jpg", does not end the sentence: only one followed by a space or the line's end.)
    java.util.regex.Pattern end = SENTENCE_END;
    for (String line : text.split("\n", -1)) {
      if (line.trim().isEmpty()) {
        out.append(line).append('\n');
        continue;
      }
      // A field's label ("*   **Earrings:** "): kept with whatever of its sentences stays, not lost with the first one.
      java.util.regex.Matcher lab = FIELD_LABEL.matcher(line);
      String label = lab.lookingAt() ? lab.group() : "";
      java.util.regex.Matcher m = end.matcher(line.substring(label.length()));
      StringBuilder kept = new StringBuilder(label);
      boolean dropped = false;
      while (m.find()) {
        String sentence = m.group();
        if (sentence.trim().isEmpty()) {
          kept.append(sentence);
          continue;
        }
        boolean out1 = drop.test(sentence);
        if (out1) dropped = true;
        else kept.append(sentence);
      }
      String k = kept.toString().replaceAll("\\s+$", "");
      // Only a bullet or a bold label left ("*   **Skin:**"): the line goes.
      if (dropped && k.replaceAll("^\\s*[*\\-+]?\\s*(\\*\\*[^*]*\\*\\*)?\\s*:?\\s*$", "").isEmpty()) continue;
      String indent = line.substring(0, line.length() - line.replaceAll("^\\s+", "").length());
      out.append(dropped ? indent + k.trim().replaceAll("(\\S)\\s{2,}(?=\\S)", "$1 ") : line).append('\n');
    }
    String t = out.length() > 0 ? out.substring(0, out.length() - 1) : "";
    return emptyHeadingsOut(t.replaceAll("\n{3,}", "\n\n").trim());
  }

  static final java.util.regex.Pattern STARS_ONLY = java.util.regex.Pattern.compile("[*\\s]+");

  /** A heading-only line ("**Background and Lighting:**") of which nothing stayed, up to the next heading of its level or above (or the end): out. */
  static String emptyHeadingsOut(String text) {
    String[] lines = text.split("\n", -1);
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < lines.length; i++) {
      int lv = headingLevel(lines[i]);
      if (lv >= 0) {
        int j = i + 1;
        while (j < lines.length && lines[j].trim().isEmpty()) j++;
        if (j == lines.length || (headingLevel(lines[j]) >= 0 && headingLevel(lines[j]) <= lv)) {
          // Its blank line after goes too.
          while (i + 1 < lines.length && lines[i + 1].trim().isEmpty() && i + 1 < j) i++;
          continue;
        }
      }
      // (A line of stars only, "**" left over from a cut field, goes; so do a line's unmatched closing stars.)
      if (!lines[i].trim().isEmpty() && STARS_ONLY.matcher(lines[i]).matches()) continue;
      String line = lines[i];
      if ((line.length() - line.replace("**", "").length()) / 2 % 2 == 1) line = line.replaceAll("\\s*\\*\\*\\s*$", "");
      out.append(line).append('\n');
    }
    String t = out.length() > 0 ? out.substring(0, out.length() - 1) : "";
    return t.replaceAll("\n{3,}", "\n\n").trim();
  }

  /** A heading with no text after it: its level (0 unbulleted, else 1 + its indent); -1 for any other line. */
  static int headingLevel(String line) {
    java.util.regex.Matcher m = HEADING_LINE.matcher(line);
    if (!m.matches()) return -1;
    return m.group(2) == null ? 0 : 1 + m.group(1).length();
  }

  /** Custom text: the item in the Select list, its field's hint, and its long press menu. */
  public static final String SELECT_MENU = "Select \u25be", CUSTOM_TEXT = "Custom text", CUSTOM_HINT = "Custom text: added after the answer (long press: Save, Add into program's group)",
      CUSTOM_SAVE = "Save", CUSTOM_GROUP = "Add into program's group", CUSTOM_CLEAR = "Clear", CUT = "Cut", COPY_TEXT = "Copy", PASTE = "Paste", FIELDS_HIDE = "\u2212", FIELDS_SHOW = "+", SECTION_NAME = "Section name", CUSTOM_FILE = "custom-text.txt";

  /** A section name for a text: its first words (at most 40 characters), else "Custom text". */
  public static String customName(String text) {
    String t = text == null ? "" : text.replaceAll("\\s+", " ").trim();
    if (t.length() > 40) {
      int sp = t.lastIndexOf(' ', 40);
      t = t.substring(0, sp > 10 ? sp : 40).trim();
    }
    return t.isEmpty() ? CUSTOM_TEXT : t;
  }

  /** Send to group's word when the text is a section of the program already. */
  public static final String ALREADY = "Already there: ";
  /** Group by word list: an answer's older section in the group given its newer text. */
  public static final String REPLACED = "Replaced: ";

  /** The program's section whose prompt is `text` (case, spaces and quotes around it aside), or null. */
  public static PromptVault.SogniSection sameText(PromptVault vault, String app, String text) {
    String p = plain(text);
    if (vault == null || p.isEmpty()) return null;
    String want = fingerprint(p);
    for (PromptVault.SogniSection s : vault.sogniSections(app)) if (want.equals(plainOf(s))) return s;
    return null;
  }

  /** A section's prompt as plain() makes it, kept by its text (hundreds of sections compared with each answer sent: each made once). */
  /**
   * (Not dropped oldest first past a limit: the deleted sections' were never let go, the map grew past it, and going over all the
   * sections in order put each out before it was asked again: every save worked them all out again and wrote the whole file each
   * 20000, minutes of the CPU. Those of sections no longer there are let go instead, see prunePlains.)
   */
  static final java.util.Map<Long, Plain> PLAINS = new java.util.HashMap<Long, Plain>(1024);

  /** A section's fingerprint, with its text's length and hash (a changed text: made again); no strings but the fingerprint. */
  static final class Plain {
    final long k;
    final String p;

    Plain(long k, String p) {
      this.k = k;
      this.p = p;
    }
  }

  static long textKey(String t) {
    return ((long) t.length() << 32) | (t.hashCode() & 0xffffffffL);
  }

  /** "length:hash" as kept on disk, and back. */
  static String textKeySaid(long k) {
    return (k >>> 32) + ":" + (int) k;
  }

  static long textKeyOf(String said) {
    int c = said.indexOf(':');
    return (Long.parseLong(said.substring(0, c)) << 32) | (Integer.parseInt(said.substring(c + 1)) & 0xffffffffL);
  }
  /** The database whose sections the fingerprints were last pruned to (once a database a session). */
  static java.lang.ref.WeakReference<PromptVault> plainsPruned;
  static final int PLAINS_MAX = 400000;

  /**
   * Memory nearly all in use (a big save going on): the indexes kept for later saves let go, the fingerprints kept on disk and let
   * go (made again or read back when needed). True when anything was let go. (The heap filled up during a save: Pulsekit was closed.)
   */
  public static boolean relieveMemory() {
    return relieveMemory(false);
  }

  /** As above; `now`: let go whatever memory is left (Android said memory is short). */
  public static boolean relieveMemory(boolean now) {
    Runtime rt = Runtime.getRuntime();
    long left = now ? 0 : rt.maxMemory() - (rt.totalMemory() - rt.freeMemory());
    if (left > Math.max(48L << 20, rt.maxMemory() / 8)) return false;
    // (Nothing kept to let go: not said again for each answer.)
    // (The fingerprints only when memory is very short: let go, a big program's were all worked out again, minutes of the CPU.)
    boolean veryShort = left < Math.max(24L << 20, rt.maxMemory() / 16);
    synchronized (GroupIndex.KEPT) {
      synchronized (PLAINS) {
        if (GroupIndex.KEPT.isEmpty() && (!veryShort || PLAINS.isEmpty())) return false;
      }
    }
    synchronized (GroupIndex.KEPT) {
      GroupIndex.KEPT.clear();
    }
    if (!veryShort) {
      relieved++;
      return true;
    }
    // (Not written now: the whole list as one text would take the memory that is short. Those made since the last write are
    // made again when needed.)
    synchronized (PLAINS) {
      plainsNew = 0;
      PLAINS.clear();
      plainsLoaded = false;
      plainsPruned = null;
    }
    relieved++;
    return true;
  }

  /** How often memory was relieved (the tests, the log). */
  static int relieved;

  /** The fingerprints of sections no longer in `vault` let go (all its programs'); kept on disk then when any went. */
  static void prunePlains(PromptVault vault) {
    if (vault == null) return;
    synchronized (PLAINS) {
      if (plainsPruned != null && plainsPruned.get() == vault) return;
      plainsPruned = new java.lang.ref.WeakReference<PromptVault>(vault);
    }
    java.util.Set<Long> live;
    try {
      live = vault.sectionIds();
    } catch (Exception e) {
      return;
    }
    int before;
    synchronized (PLAINS) {
      before = PLAINS.size();
      PLAINS.keySet().retainAll(live);
      if (PLAINS.size() < before) plainsNew = Math.max(plainsNew, 200);
    }
  }

  /**
   * A section's prompt as plain() makes it, as a fingerprint (its length and two hashes): only compared, so the texts of tens of
   * thousands of sections are not held in memory twice more (SogniPadd's 85000 sections ran Save the answers out of memory).
   */
  /** PLAINS kept on disk (a big program's 85000 sections took half a minute of the CPU at the first save after each start). */
  static final String PLAINS_FILE = "section-fingerprints.txt";
  static boolean plainsLoaded;
  static int plainsNew;

  static java.io.File plainsFile() {
    return ChatFolder.doneDir == null ? null : new java.io.File(ChatFolder.doneDir, PLAINS_FILE);
  }

  static void loadPlains() {
    synchronized (PLAINS) {
      if (plainsLoaded) return;
      plainsLoaded = true;
      java.io.File f = plainsFile();
      if (f == null || !f.isFile()) return;
      try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(f), java.nio.charset.StandardCharsets.UTF_8))) {
        for (String line = r.readLine(); line != null; line = r.readLine()) {
          String[] p = line.split("\t");
          if (p.length == 3 && PLAINS.size() < PLAINS_MAX) {
            try {
              PLAINS.put(Long.valueOf(p[0]), new Plain(textKeyOf(p[1]), p[2]));
            } catch (RuntimeException bad) {
              // a line not read: made again
            }
          }
        }
      } catch (Exception ignored) {
        // made again as needed
      }
    }
  }

  /** The fingerprints made since they were last kept, written (after an index of a program's sections is made). */
  static void savePlains() {
    java.io.File f = plainsFile();
    if (f == null) return;
    synchronized (PLAINS) {
      if (plainsNew < 200) return;
      plainsNew = 0;
      StringBuilder sb = new StringBuilder(PLAINS.size() * 48);
      for (java.util.Map.Entry<Long, Plain> e : PLAINS.entrySet()) sb.append(e.getKey()).append('\t').append(textKeySaid(e.getValue().k)).append('\t').append(e.getValue().p).append('\n');
      try {
        f.getParentFile().mkdirs();
        java.io.File tmp = new java.io.File(f.getPath() + ".tmp");
        java.nio.file.Files.write(tmp.toPath(), sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (!tmp.renameTo(f)) {
          f.delete();
          tmp.renameTo(f);
        }
      } catch (Exception ignored) {
        // made again next time
      }
    }
  }

  static String plainOf(PromptVault.SogniSection s) {
    if (!plainsLoaded) loadPlains();
    String t = s.text == null ? "" : s.text;
    // (Kept by the section's id, with its text's own fingerprint: the text itself not kept; a changed text made again.)
    long k = textKey(t);
    Long id = Long.valueOf(s.id);
    synchronized (PLAINS) {
      Plain p = PLAINS.get(id);
      if (p != null && p.k == k) return p.p;
    }
    String p = plainFingerprint(SogniSections.promptOf(t));
    boolean keep;
    synchronized (PLAINS) {
      // (Over the limit even with the gone ones let go: made again from now, the work of one save.)
      if (PLAINS.size() >= PLAINS_MAX) PLAINS.clear();
      PLAINS.put(id, new Plain(k, p));
      keep = ++plainsNew >= 20000;
    }
    // (Kept on disk as they are made: Pulsekit closed by Android in the middle of a big program's first save made them all
    // again at the next start, and again, the save each time taking the memory.)
    if (keep) savePlains();
    return p;
  }

  /** A text's buffer for plainFingerprint, one a thread (no copies of each section's text made: the memory went to them). */
  private static final ThreadLocal<char[][]> PLAIN_BUF = new ThreadLocal<char[][]>() {
    @Override
    protected char[][] initialValue() {
      return new char[][] {new char[4096]};
    }
  };

  /** fingerprint(plain(t)) without making plain(t): the same result, the text's copies not made. */
  public static String plainFingerprint(String t) {
    if (t == null) t = "";
    int len = t.length();
    // (Letters whose lower case is not one letter, or depends on the letters around: as plain() makes them.)
    for (int i = 0; i < len; i++) {
      char c = t.charAt(i);
      if (c == '\u0130' || c == '\u03a3' || Character.isSurrogate(c)) {
        if (c != '\u0130' && c != '\u03a3') {
          int cp = t.codePointAt(i);
          if (Character.toLowerCase(cp) == cp) continue;
        }
        return fingerprint(plain(t));
      }
    }
    char[][] holder = PLAIN_BUF.get();
    char[] buf = holder[0];
    if (buf.length < len) {
      buf = new char[Math.max(len, buf.length * 2)];
      // (A very long one not kept for the thread.)
      if (buf.length <= 1 << 20) holder[0] = buf;
    }
    int n = 0;
    boolean space = false;
    for (int i = 0; i < len; i++) {
      char c = t.charAt(i);
      if (Character.isWhitespace(c)) space = n > 0;
      else {
        if (space) buf[n++] = ' ';
        space = false;
        buf[n++] = c;
      }
    }
    int a = 0, b = n;
    while (a < b && isQuote(buf[a])) a++;
    while (b > a && isQuote(buf[b - 1])) b--;
    while (a < b && buf[a] <= ' ') a++;
    while (b > a && buf[b - 1] <= ' ') b--;
    int h = 0;
    long f = 0xcbf29ce484222325L;
    for (int i = a; i < b; i++) {
      char c = Character.toLowerCase(buf[i]);
      h = 31 * h + c;
      f ^= c;
      f *= 0x100000001b3L;
    }
    return (b - a) + ":" + Integer.toHexString(h) + ":" + Long.toHexString(f);
  }

  /** A text's fingerprint: its length and two hashes (equal texts, equal fingerprints; different ones practically never equal). */
  public static String fingerprint(String t) {
    long h = 0xcbf29ce484222325L;
    for (int i = 0; i < t.length(); i++) {
      h ^= t.charAt(i);
      h *= 0x100000001b3L;
    }
    return t.length() + ":" + Integer.toHexString(t.hashCode()) + ":" + Long.toHexString(h);
  }

  static String plain(String t) {
    // (Without regular expressions: thousands of sections each save, and Android checks each replacement.)
    if (t == null) return "";
    StringBuilder sb = new StringBuilder(t.length());
    boolean space = false;
    for (int i = 0; i < t.length(); i++) {
      char c = t.charAt(i);
      if (Character.isWhitespace(c)) space = sb.length() > 0;
      else {
        if (space) sb.append(' ');
        space = false;
        sb.append(c);
      }
    }
    int a = 0, b = sb.length();
    while (a < b && isQuote(sb.charAt(a))) a++;
    while (b > a && isQuote(sb.charAt(b - 1))) b--;
    return sb.substring(a, b).trim().toLowerCase(java.util.Locale.ROOT);
  }

  static boolean isQuote(char c) {
    return c == '"' || c == '\'' || c == '\u201c' || c == '\u201d' || c == '\u2018' || c == '\u2019';
  }

  /**
   * SogniChat's Send to program and Send to group (--send_program, --send_group): {program ("SogniPadd"),
   * group}, or null when either is not given. An input folder's answers go there by themselves; Document
   * ready's preset button sends one there with a click.
   */
  /** Send to group's checkbox (before it): unticked, an answer is not sent into the group by itself (the group still names %g). */
  public static final String SEND_GROUP_ON = "--send_group_on";
  public static final String SEND_GROUP_ON_LABEL = "Send answers to the group by themselves (unticked: not sent; saves time; the group still fills %g)";
  public static volatile boolean sendGroupOn = true;

  public static String[] preset(List<String> argv) {
    String p = ChatFolder.arg(argv, "--send_program"), g = ChatFolder.arg(argv, "--send_group");
    if (p == null || g == null) return null;
    return new String[] {SogniSections.app(p.replaceAll("(?i)\\.java$", "") + ".java"), g.replaceAll("\\s+", " ").trim()};
  }

  /**
   * The preset's group with its % codes filled in, once for a run (or a Document ready): the date codes, and %n
   * the first number no group of the program has yet (Uudet%n: Uudet1, the next run Uudet2).
   */
  public static String[] resolved(PromptVault vault, String[] preset) {
    if (preset == null || preset[1].indexOf('%') < 0 || vault == null) return preset;
    final java.util.Set<String> have = new java.util.HashSet<String>();
    for (PromptVault.SectionGroup g : vault.sectionGroups(preset[0])) have.add(g.name.toLowerCase(java.util.Locale.ROOT));
    String name = DownloadMove.expand(preset[1], java.util.Calendar.getInstance(), n -> have.contains(n.toLowerCase(java.util.Locale.ROOT)));
    return new String[] {preset[0], name.replaceAll("[/\\\\]", "-").trim()};
  }

  /** The preset button's text: "Send to SogniPadd: Moods". */
  public static String presetLabel(String[] p) {
    return "Send to " + p[0] + ": " + p[1];
  }

  /** Whether the line under the delimiter is shown: only when the delimiter is not in the text. */
  public static boolean noteShown(String text, String delim, String mode) {
    return note(text, delim, mode).startsWith("The delimiter is not");
  }

  /**
   * The program's settings: {cut, delimiter, text after, where Select text takes it from}, remembered,
   * else SogniChat's reply line with Cut after (no text after).
   */
  /** A program's settings' fields: cut, delimiter, text after, where it came from, Add, Remove note sections, Sogni cut,
   *  Remove section, its B and E, Custom text and whether it is added, whether the two text fields are shown (+/-), Skip sentences with, Auto-exclude words. */
  public static final int F_MODE = 0, F_DELIM = 1, F_AFTER = 2, F_FROM = 3, F_ADD = 4, F_NOTES = 5, F_SOGNI = 6, F_SECTION = 7, F_B = 8, F_E = 9, F_CUSTOM = 10, F_CUSTOM_ADD = 11, F_SHOWN = 12, F_SKIP = 13, F_AUTO = 14, FIELDS = 15;

  public static String[] setting(File dir, String program) {
    String[] got = load(dir).get(program);
    if (got != null) return got;
    return "SogniChat.java".equals(program) ? new String[] {CUT_AFTER, SOGNI_REPLY, "", FROM_FILE, ON, OFF, OFF, OFF, "", "", "", ON, ON, "", OFF}
        : new String[] {NO_CUT, "", "", FROM_FILE, ON, OFF, OFF, OFF, "", "", "", ON, ON, "", OFF};
  }

  /** The cut and delimiter remembered; the text after as it was. */
  public static void remember(File dir, String program, String mode, String delim) {
    String[] was = setting(dir, program);
    remember(dir, program, mode, delim, was[2], was[3]);
  }

  public static void remember(File dir, String program, String mode, String delim, String after, String from) {
    remember(dir, program, mode, delim, after, from, setting(dir, program)[F_ADD]);
  }

  /** As above, with Add text after on ("on") or off ("off"). */
  public static void remember(File dir, String program, String mode, String delim, String after, String from, String add) {
    remember(dir, program, mode, delim, after, from, add, setting(dir, program)[F_NOTES]);
  }

  public static void remember(File dir, String program, String mode, String delim, String after, String from, String add, String notes) {
    remember(dir, program, mode, delim, after, from, add, notes, setting(dir, program)[F_SOGNI]);
  }

  /** As above, with Remove note sections and Sogni cut on ("on") or off (Remove section as it was). */
  public static void remember(File dir, String program, String mode, String delim, String after, String from, String add, String notes, String sogni) {
    String[] v = setting(dir, program).clone();
    v[F_MODE] = mode;
    v[F_DELIM] = delim;
    v[F_AFTER] = after;
    v[F_FROM] = from;
    v[F_ADD] = add;
    v[F_NOTES] = notes;
    v[F_SOGNI] = sogni;
    rememberAll(dir, program, v);
  }

  /** All of a program's settings remembered (FIELDS of them, in the F_ order). */
  public static void rememberAll(File dir, String program, String[] in) {
    String[] v = new String[FIELDS];
    for (int i = 0; i < FIELDS; i++) v[i] = in != null && i < in.length && in[i] != null ? in[i] : "";
    v[F_MODE] = v[F_MODE].isEmpty() ? NO_CUT : v[F_MODE];
    v[F_DELIM] = oneLine(v[F_DELIM]);
    v[F_FROM] = v[F_FROM].isEmpty() ? FROM_FILE : v[F_FROM];
    v[F_ADD] = OFF.equals(v[F_ADD]) ? OFF : ON;
    v[F_NOTES] = ON.equals(v[F_NOTES]) ? ON : OFF;
    v[F_SOGNI] = ON.equals(v[F_SOGNI]) ? ON : OFF;
    v[F_SECTION] = ON.equals(v[F_SECTION]) ? ON : OFF;
    v[F_CUSTOM_ADD] = OFF.equals(v[F_CUSTOM_ADD]) ? OFF : ON;
    v[F_SHOWN] = OFF.equals(v[F_SHOWN]) ? OFF : ON;
    v[F_AUTO] = ON.equals(v[F_AUTO]) ? ON : OFF;
    v[F_SKIP] = oneLine(v[F_SKIP]);
    v[F_B] = oneLine(v[F_B]);
    v[F_E] = oneLine(v[F_E]);
    Map<String, String[]> all = load(dir);
    all.put(program, v);
    StringBuilder sb = new StringBuilder();
    for (Map.Entry<String, String[]> e : all.entrySet()) {
      String[] w = e.getValue();
      sb.append(e.getKey());
      for (int i = 0; i < FIELDS; i++) sb.append('\t').append(i == F_AFTER || i == F_CUSTOM ? escape(w[i]) : w[i]);
      sb.append('\n');
    }
    try {
      dir.mkdirs();
      java.nio.file.Files.write(new File(dir, FILE).toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // only not remembered
    }
  }

  static String oneLine(String t) {
    return t == null ? "" : t.replace('\n', ' ').replace('\t', ' ').replace("\r", "");
  }

  static String escape(String t) {
    return t.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t").replace("\r", "");
  }

  static String unescape(String t) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < t.length(); i++) {
      char c = t.charAt(i);
      if (c == '\\' && i + 1 < t.length()) {
        char n = t.charAt(++i);
        sb.append(n == 'n' ? '\n' : n == 't' ? '\t' : n);
      } else sb.append(c);
    }
    return sb.toString();
  }

  static Map<String, String[]> load(File dir) {
    Map<String, String[]> out = new LinkedHashMap<String, String[]>();
    try {
      File f = new File(dir, FILE);
      if (!f.isFile()) return out;
      for (String line : new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).split("\n")) {
        String[] p = line.split("\t", -1);
        if (p.length < 3) continue;
        String[] v = new String[FIELDS];
        for (int i = 0; i < FIELDS; i++) v[i] = i + 1 < p.length ? p[i + 1] : "";
        v[F_AFTER] = unescape(v[F_AFTER]);
        v[F_CUSTOM] = unescape(v[F_CUSTOM]);
        if (v[F_FROM].isEmpty()) v[F_FROM] = FROM_FILE;
        v[F_ADD] = OFF.equals(v[F_ADD]) ? OFF : ON;
        v[F_NOTES] = ON.equals(v[F_NOTES]) ? ON : OFF;
        v[F_SOGNI] = ON.equals(v[F_SOGNI]) ? ON : OFF;
        v[F_SECTION] = ON.equals(v[F_SECTION]) ? ON : OFF;
        v[F_CUSTOM_ADD] = OFF.equals(v[F_CUSTOM_ADD]) ? OFF : ON;
        v[F_SHOWN] = OFF.equals(v[F_SHOWN]) ? OFF : ON;
        v[F_AUTO] = ON.equals(v[F_AUTO]) ? ON : OFF;
        out.put(p[0], v);
      }
    } catch (Exception ignored) {
      // none remembered
    }
    return out;
  }

  /** Sogni cut: the checkbox's words. */
  public static final String SOGNI_CUT = "Sogni cut";

  /** The text without its "=== Sogni ===" blocks: each from that line to the next blank line (both left out too). */
  public static String sogniCut(String text) {
    if (text == null) return "";
    String[] lines = text.replace("\r", "").split("\n", -1);
    StringBuilder out = new StringBuilder();
    boolean in = false;
    for (String l : lines) {
      if (!in && l.trim().equals(SOGNI_REPLY)) {
        in = true;
        continue;
      }
      if (in) {
        if (l.trim().isEmpty()) in = false;
        continue;
      }
      out.append(l).append('\n');
    }
    return out.toString().replaceAll("\n{3,}", "\n\n").trim();
  }

  /** Remove section: the checkbox's words and its two fields'. */
  public static final String REMOVE_SECTION = "Remove section", SECTION_B = "B", SECTION_E = "E";

  /**
   * The text without its sections from `b` to the next `e` (both left out too), each of them; and the blank lines they
   * leave. As it is when `b` or `e` is empty; a `b` with no `e` after it stays.
   */
  public static String withoutSections(String text, String b, String e) {
    if (text == null) return "";
    if (b == null || b.isEmpty() || e == null || e.isEmpty()) return text;
    StringBuilder out = new StringBuilder();
    int from = 0;
    while (true) {
      int at = text.indexOf(b, from);
      if (at < 0) break;
      int end = text.indexOf(e, at + b.length());
      if (end < 0) break;
      out.append(text, from, at);
      from = end + e.length();
    }
    out.append(text.substring(from));
    return out.toString().replaceAll("[ \\t]+\n", "\n").replaceAll("\n{3,}", "\n\n").trim();
  }

  /** Remove note sections: the checkbox's words. */
  public static final String REMOVE_NOTES = "Remove note sections";

  /**
   * The text without its note sections: each from "*Note:" to the next "*" (the lines between too), and the
   * blank lines they leave.
   */
  public static String withoutNotes(String text) {
    if (text == null) return "";
    String out = text.replaceAll("(?s)\\*Note:.*?\\*", "");
    out = out.replaceAll("[ \\t]+\n", "\n").replaceAll("\n{3,}", "\n\n");
    return out.trim();
  }

  /** Add text after (the checkbox before Select file): ON adds the text after to the answer, OFF keeps it aside. */
  public static final String ON = "on", OFF = "off", ADD_AFTER = "Add";

  /** The answer as shown and saved: cut at the delimiter, the text after added after it (on a line of its own) when Add is on. */
  /** Whether the answer itself is empty once processed (a refusal, all cut): the text after it and Custom text not counted. */
  public static boolean emptyAnswer(String text, String[] set) {
    return emptyAnswer(text, set, null);
  }

  /**
   * As above; `cleaned`: the answer as result() made it with `set` already. Without Custom text that is the same answer: not cleaned
   * a second time (each answer's whole cleaning done twice, a core busy through the save).
   */
  public static boolean emptyAnswer(String text, String[] set, String cleaned) {
    String[] bare = set.clone();
    if (bare.length > 4) bare[4] = OFF;
    else bare[2] = "";
    if (bare.length > F_CUSTOM_ADD) bare[F_CUSTOM_ADD] = OFF;
    if (bare.length > F_CUSTOM) bare[F_CUSTOM] = "";
    if (cleaned != null && java.util.Arrays.equals(bare, set)) return cleaned.trim().isEmpty();
    return result(text, bare).trim().isEmpty();
  }

  /**
   * An answer that is itself a whole SogniChat conversation (an answer file read again: "SogniChat conversation / Model: ... /
   * === You === / Be precise. / [Answer file: ...]"): the conversation's lines before its answer left out.
   */
  public static String withoutChatHead(String text) {
    if (text == null || !text.contains("[Answer file:")) return text;
    int at = text.lastIndexOf("[Answer file:");
    int end = text.indexOf(']', at);
    if (end < 0) return text;
    String t = text.substring(end + 1).replaceFirst("^\\s+", "");
    // (A nested one: its own head out too.)
    if (t.contains("[Answer file:")) return withoutChatHead(t);
    // (Its "=== Sogni ===" line out too: the answer file's text is no Sogni reply. Left in, Sogni cut took the line and
    // the text after it to the first blank line: a whole avatar, every answer file empty once processed.)
    return t.startsWith(SOGNI_REPLY) ? t.substring(SOGNI_REPLY.length()).replaceFirst("^[ \\t]*\\r?\\n", "").replaceFirst("^\\s+", "") : t;
  }

  /** A SogniChat conversation's last reply (the text after its last "=== Sogni ===" line); any other text as it is. */
  public static String lastReply(String text) {
    if (text == null || !text.startsWith("SogniChat conversation")) return text;
    int at = text.lastIndexOf("\n" + SOGNI_REPLY);
    if (at < 0) return text;
    String reply = text.substring(at + 1 + SOGNI_REPLY.length()).replaceFirst("^[ \\t]*\\r?\\n", "");
    return reply.trim().isEmpty() ? text : reply;
  }

  public static String result(String text, String[] set) {
    text = withoutChatHead(text);
    // (A film script asked with Sogni writes them: kept in the Film script table, not sorted into the groups or the avatar.)
    text = SogniWrites.withoutFilmScript(text);
    // (Blend with other's "Blend: used" line: Pulsekit's, not the avatar's.)
    if (text != null) text = SogniWrites.BLEND_LINE.matcher(text).replaceAll("");
    // Sogni cut first: SogniChat's "=== Sogni ===" blocks (the line, the lines after it, to a blank line) out of the text.
    // (A SogniChat conversation, its raw chat: its last reply only. The question before it, a request's own "**Character:**
    // her looks only..." lines, is no answer; and Sogni cut took the reply's first paragraph, a whole Character section.)
    if (set.length > F_SOGNI && ON.equals(set[F_SOGNI])) text = sogniCut(lastReply(text));
    String cut = withoutRefusals(cut(text, set[1], set[0]));
    boolean add = set.length <= 4 || !OFF.equals(set[4]);
    String after = add && set.length > 2 && set[2] != null ? set[2].trim() : "";
    String all = after.isEmpty() ? cut : cut.isEmpty() ? after : cut + "\n" + after;
    // Remove note sections, and Remove section (B to E): from the whole processed text (the answer and the text after it).
    if (set.length > F_NOTES && ON.equals(set[F_NOTES])) all = withoutNotes(all);
    if (set.length > F_E && ON.equals(set[F_SECTION])) all = withoutSections(all, set[F_B], set[F_E]);
    // Auto-exclude words (SogniChat's option): the sentences with words that spoil a render, and the "AI artifacts" section.
    if (set.length > F_AUTO && ON.equals(set[F_AUTO])) all = autoExclude(all);
    // Skip sentences with: each sentence holding one of the strings (";" between them) left out.
    if (set.length > F_SKIP && set[F_SKIP] != null && !set[F_SKIP].trim().isEmpty()) all = skipSentences(all, needles(set[F_SKIP]));
    // Custom text: the user's own, after the processed text (not cut), when its checkbox is ticked.
    boolean customOn = set.length <= F_CUSTOM_ADD || !OFF.equals(set[F_CUSTOM_ADD]);
    String custom = customOn && set.length > F_CUSTOM && set[F_CUSTOM] != null ? set[F_CUSTOM].trim() : "";
    if (!custom.isEmpty()) all = all.isEmpty() ? custom : all + "\n" + custom;
    return all;
  }

  /** From sections: the Sogni programs' saved sections, each labelled with its program; their prompts in `texts`. */
  public static List<String> sectionChoices(PromptVault vault, List<String> texts) {
    List<String> labels = new ArrayList<String>();
    for (String app : vault.sogniSectionApps()) {
      for (PromptVault.SogniSection sec : vault.sogniSections(app)) {
        String prompt = SectionCollection.formOf(sec).prompt;
        String t = prompt == null || prompt.trim().isEmpty() ? (sec.text == null ? "" : sec.text.trim()) : prompt.trim();
        if (t.isEmpty()) continue;
        labels.add(app + " \u00b7 " + SogniSections.label(sec));
        texts.add(t);
      }
    }
    return labels;
  }

  /** Save's file name: answer.txt's text as shown, answer-trimmed.txt. */
  public static String savedName(String fileName) {
    String stem = fileName == null ? "" : fileName.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
    return (stem.isEmpty() ? "text" : stem) + "-trimmed.txt";
  }

  public static String copied(String text) {
    return text.trim().isEmpty() ? "No text to copy" : "Copied the text (" + text.trim().length() + " characters)";
  }

  /** The Sogni programs whose Params have a prompt (SogniChat too). */
  public static List<String> targets(java.util.function.Function<String, String> textOf) {
    List<String> out = new ArrayList<String>();
    for (String s : ParamsClip.SOGNI) {
      String t = textOf.apply(s);
      if (t == null) continue;
      for (ProgramParams.Param p : ProgramParams.parse(t)) {
        if (p.flag && p.token.equals("--prompt")) {
          out.add(s);
          break;
        }
      }
    }
    return out;
  }
}
