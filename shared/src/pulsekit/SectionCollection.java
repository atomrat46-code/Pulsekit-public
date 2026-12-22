package pulsekit;

import java.util.ArrayList;
import java.util.List;

/**
 * Section Collection (Browse sections' SC): a Sogni program's sections in groups. The groups on the
 * left, A to Z, each with how many sections it has and a + that opens its list; the sections in no
 * group on the right, each in a text box (its name above it). A section dragged onto a group (or its
 * menu's Move into group) goes into that group; on the left, sections are dragged from group to group.
 * The texts and actions here; the phone's and the desktop's windows show them.
 */
public final class SectionCollection {
  private SectionCollection() {}

  public static final String TITLE = "Section Collection";
  /** Browse sections' button that opens it. */
  public static final String BUTTON = "SC";
  public static final String BUTTON_TIP = "Section Collection: the sections in groups (add, name, move between groups)";
  /** A section's full view (a tap on one under its group). */
  public static final String FULL_TIP = "Click: the section shown fully";
  public static final String ADD_GROUP = "Add new group", ADD_SECTION = "Add new section", CLOSE = "Close";
  public static final String GROUP_NAME = "Group name", DESCRIPTION = "Description (optional)";
  public static final String SECTION_NAME = "Section name (optional)", SECTION_TEXT = "Section text (\"Prompt: ...\", \"Loras: ...\" a line each; plain text is the prompt)";
  /** A section's menu. */
  public static final String SAVE = "Save", DELETE = "Delete", MOVE = "Move into group", EDIT_NAME = "Edit data", OUT_OF_GROUP = "Take out of the group";
  /** A group's menu. */
  public static final String RENAME = "Rename";
  /** Edit name's dialog. */
  public static final String NAME = "Name", EXIT = "Exit";
  public static final String OPEN = "+", SHUT = "-";
  public static final String NO_SECTIONS = "No sections in no group: Add new section makes one, a group's sections are under it (+).";
  public static final String NO_GROUPS = "No groups yet: Add new group makes one.";
  public static final String DROP_TIP = "Drag a section onto a group to put it there (its menu: Move into group)";

  /** A group as the left side shows it: its name, description and sections (the newest first). */
  /** File > Utils' Program Section Collections (each program's groups and sections). */
  public static final String PROGRAM_COLLECTIONS = "Program Section Collections";
  /** Utils' Action and Background Collections: the Action and Background tables as a Section Collection (PromptVault.ACTION_APP, BACKGROUND_APP). */
  public static final String ACTION_COLLECTIONS = "Action Collections", BACKGROUND_COLLECTIONS = "Background Collections", FRAMING_COLLECTIONS = "Framing Collections", CAMERA_COLLECTIONS = "Camera Collections", POSE_COLLECTIONS = "Pose Collections", ADDITIONAL_COLLECTIONS = "Additional Text Collections", FILM_COLLECTIONS = "Film Script Collections";

  /** Whether the program is one of the tables (listed under its own Utils item, not Program Section Collections'). */
  public static boolean isTable(String app) {
    return PromptVault.ACTION_APP.equalsIgnoreCase(app) || PromptVault.BACKGROUND_APP.equalsIgnoreCase(app);
  }

  public static final class Group {
    public String name = "", note = "";
    public final List<PromptVault.SogniSection> sections = new ArrayList<PromptVault.SogniSection>();
  }

  /** A search's pattern: the words (* and ? as wildcards) anywhere, case aside; null when empty. */
  public static java.util.regex.Pattern searchPattern(String term) {
    String t = term == null ? "" : term.trim().toLowerCase(java.util.Locale.ROOT);
    if (t.isEmpty()) return null;
    return java.util.regex.Pattern.compile(".*" + java.util.regex.Pattern.quote(t).replace("*", "\\E.*\\Q").replace("?", "\\E.\\Q") + ".*", java.util.regex.Pattern.DOTALL);
  }

  /**
   * Search: the groups whose name matches (all their sections) and the groups with sections whose text, name or note
   * matches (only those sections); `bySection` gets the names of the latter.
   */
  public static List<Group> search(List<Group> groups, String term, java.util.Set<String> bySection) {
    return search(groups, term, bySection, IN_BOTH);
  }

  /** Search's places: groups' names and sections' texts, groups' names only (quick), or sections' texts only. */
  public static final int IN_BOTH = 0, IN_GROUPS = 1, IN_SECTIONS = 2;
  public static final String[] SEARCH_IN = {"Groups and sections", "Groups only", "Sections only"};
  /** Where the search looks now (the screens' "In:" button). */
  public static int searchIn = IN_BOTH;

  /** The "In:" button's text. */
  public static String searchInLabel() {
    return "In: " + SEARCH_IN[searchIn];
  }

  /** A search's cache key: the program (its page), where it looked and the term. */
  public static String searchKey(String app, String term) {
    return app + "\n" + searchIn + "\n" + term;
  }

  /** The search's line: what was found, and where it looked. */
  public static String searchSaid(String term, int groups, int secs, int loose) {
    String where = searchIn == IN_GROUPS ? " (groups' names only)" : searchIn == IN_SECTIONS ? " (sections only)" : "";
    return "Search \"" + term + "\"" + where + ": " + groups + (groups == 1 ? " group" : " groups") + ", " + secs + " sections in them; "
        + (searchIn == IN_GROUPS ? "sections in no group not searched" : loose + " in no group");
  }

  /** As search(groups, term, bySection), looking only where `in` says (IN_BOTH, IN_GROUPS, IN_SECTIONS). */
  public static List<Group> search(List<Group> groups, String term, java.util.Set<String> bySection, int in) {
    String p = term == null ? "" : term.trim().toLowerCase(java.util.Locale.ROOT);
    if (p.isEmpty()) return groups;
    List<Group> out = new ArrayList<Group>();
    for (Group g : groups) {
      if (in != IN_SECTIONS && termIn(p, g.name.toLowerCase(java.util.Locale.ROOT))) {
        out.add(g);
        continue;
      }
      if (in == IN_GROUPS) continue;
      Group hit = new Group();
      hit.name = g.name;
      hit.note = g.note;
      for (PromptVault.SogniSection sec : g.sections) if (sectionMatches(p, sec)) hit.sections.add(sec);
      if (!hit.sections.isEmpty()) {
        out.add(hit);
        if (bySection != null) bySection.add(g.name.toLowerCase(java.util.Locale.ROOT));
      }
    }
    return out;
  }

  /** The sections whose text, name or note matches the search. */
  public static List<PromptVault.SogniSection> search(List<PromptVault.SogniSection> secs, String term, int in) {
    if (in == IN_GROUPS && term != null && !term.trim().isEmpty()) return new ArrayList<PromptVault.SogniSection>();
    return search(secs, term);
  }

  public static List<PromptVault.SogniSection> search(List<PromptVault.SogniSection> secs, String term) {
    String p = term == null ? "" : term.trim().toLowerCase(java.util.Locale.ROOT);
    if (p.isEmpty()) return secs;
    List<PromptVault.SogniSection> out = new ArrayList<PromptVault.SogniSection>();
    for (PromptVault.SogniSection sec : secs) if (sectionMatches(p, sec)) out.add(sec);
    return out;
  }

  static boolean sectionMatches(String p, PromptVault.SogniSection sec) {
    // (Without * or ?: each of name, note and text looked through as it is, nothing joined.)
    // (Case aside where it is compared, nothing made lower case: each long text copied at every search held the screen.)
    if (p.indexOf('*') < 0 && p.indexOf('?') < 0) return hasIgnoreCase(sec.name, p) || hasIgnoreCase(sec.note, p) || hasIgnoreCase(sec.text, p);
    String hay = ((sec.name == null ? "" : sec.name) + "\n" + (sec.note == null ? "" : sec.note) + "\n" + (sec.text == null ? "" : sec.text)).toLowerCase(java.util.Locale.ROOT);
    return termIn(p, hay);
  }

  /**
   * The search term (lower case) in the text: * any characters, ? any one, anywhere in it. Without regular expressions: a
   * ".*term.*" pattern over thousands of long sections kept the screen busy until Android closed Pulsekit.
   */
  static boolean termIn(String term, String hay) {
    int at = 0;
    for (String part : term.split("\\*", -1)) {
      if (part.isEmpty()) continue;
      int i = indexOfQ(hay, part, at);
      if (i < 0) return false;
      at = i + part.length();
    }
    return true;
  }

  /** The lower case term in the text, case aside, without copying it. */
  static boolean hasIgnoreCase(String hay, String term) {
    if (hay == null) return false;
    int n = term.length();
    if (n == 0) return true;
    char first = term.charAt(0), up = Character.toUpperCase(first);
    for (int i = 0, last = hay.length() - n; i <= last; i++) {
      char c = hay.charAt(i);
      if (c != first && c != up && Character.toLowerCase(c) != first) continue;
      if (hay.regionMatches(true, i, term, 0, n)) return true;
    }
    return false;
  }

  static int indexOfQ(String hay, String part, int from) {
    if (part.indexOf('?') < 0) return hay.indexOf(part, from);
    outer:
    for (int i = from; i + part.length() <= hay.length(); i++) {
      for (int j = 0; j < part.length(); j++) {
        char c = part.charAt(j);
        if (c != '?' && hay.charAt(i + j) != c) continue outer;
      }
      return i;
    }
    return -1;
  }

  /** A section's menu: its text into SogniChat's Action or Background table, out of the program's sections. */
  public static final String TO_ACTIONS = "Move to Actions", TO_BACKGROUNDS = "Move to Backgrounds";
  /** → Actions / → Backgrounds: where in the table it goes (asked): by the word lists, no group, or a group picked. */
  public static final String TO_AUTO = "By word lists (automatic)", TO_NO_GROUP = "No group", GROUP_SEARCH = "Search";

  /** The table's group a text goes to by its tab's word lists (the first word it has), Unsorted when none. */
  public static String autoGroup(String tableApp, String text) {
    String w = wordsText(text);
    for (String l : rescanLists(tableApp)) {
      List<String> m = WordLists.matches(l, w);
      if (!m.isEmpty()) return m.get(0);
    }
    return UNSORTED;
  }

  /** The table's groups to pick from: its kept groups and those its sections are in, A to Z. */
  public static List<String> tableGroups(PromptVault vault, int kind) {
    java.util.TreeMap<String, String> by = new java.util.TreeMap<String, String>();
    String app = PromptVault.partApp(kind);
    for (PromptVault.SectionGroup g : vault.sectionGroups(app)) by.put(key(g.name), g.name);
    for (PromptVault.SogniSection x : vault.sogniSections(app)) if (x.group != null && !x.group.trim().isEmpty()) by.put(key(x.group), x.group.trim());
    return new ArrayList<String>(by.values());
  }

  /** A move's target besides the tables: the avatar program's sections (SogniPadd's, where answers' avatar texts go). */
  public static final int AVATAR_PART = 0;
  public static final String TO_AVATAR = "Move to Avatar", FULL_AVATAR = "\u2192 Avatar";

  /** The avatar program (its sections the avatars' texts). */
  public static String avatarApp() {
    return SogniSections.app("SogniPadd.java");
  }

  /** Where a program's sections can be moved: the Action table's to Avatar and Backgrounds, the Background table's to Avatar and Actions, any other's to Actions and Backgrounds. */
  public static int[] targets(String app) {
    if (PromptVault.ACTION_APP.equalsIgnoreCase(app)) return new int[] {AVATAR_PART, PromptVault.BACKGROUND_PART};
    if (PromptVault.BACKGROUND_APP.equalsIgnoreCase(app)) return new int[] {AVATAR_PART, PromptVault.ACTION_PART};
    return new int[] {PromptVault.ACTION_PART, PromptVault.BACKGROUND_PART};
  }

  public static String fullLabel(int kind) {
    return kind == AVATAR_PART ? FULL_AVATAR : kind == PromptVault.ACTION_PART ? FULL_ACTIONS : FULL_BACKGROUNDS;
  }

  public static String toLabel(int kind) {
    return kind == AVATAR_PART ? TO_AVATAR : kind == PromptVault.ACTION_PART ? TO_ACTIONS : TO_BACKGROUNDS;
  }

  /** A target's word in tags ("avatar", "actions", "backgrounds"). */
  /** A group's Send all to…: its every text moved to another page (picked from a list), into a group of it or by word lists. */
  /** A group's Search: the ticked texts deleted (asked first). */
  public static final String DELETE_SELECTED = "Delete selected";

  public static String deleteSelectedAsk(int count, String group) {
    return "Delete the " + count + " selected " + (count == 1 ? "entry" : "entries") + " from " + group + "? This cannot be undone.";
  }

  public static final String SEND_ALL = "Send all to\u2026";

  /** The page's name in Send all to's list. */
  public static String pageName(int kind) {
    return kind == AVATAR_PART ? "Avatar (" + avatarApp() + ")" : kind == PromptVault.ACTION_PART ? "Actions" : "Backgrounds";
  }

  public static String tagOf(int kind) {
    return kind == AVATAR_PART ? "avatar" : kind == PromptVault.ACTION_PART ? "actions" : "backgrounds";
  }

  /** The target's groups to pick from, A to Z. */
  public static List<String> targetGroups(PromptVault vault, int kind) {
    if (kind != AVATAR_PART) return tableGroups(vault, kind);
    java.util.TreeMap<String, String> by = new java.util.TreeMap<String, String>();
    String app = avatarApp();
    for (PromptVault.SectionGroup g : vault.sectionGroups(app)) by.put(key(g.name), g.name);
    for (PromptVault.SogniSection x : vault.sogniSections(app)) if (x.group != null && !x.group.trim().isEmpty()) by.put(key(x.group), x.group.trim());
    return new ArrayList<String>(by.values());
  }

  /** Into the target (AVATAR_PART, ACTION_PART, BACKGROUND_PART), into `group` there (null: none; TO_AUTO: by the word lists). */
  public static String moveTo(PromptVault vault, PromptVault.SogniSection s, int kind, String group) throws Exception {
    return kind == AVATAR_PART ? moveToAvatar(vault, s, group) : moveToPart(vault, s, kind, group);
  }

  /** Many at once into the target. */
  public static String moveAllTo(PromptVault vault, List<PromptVault.SogniSection> secs, int kind, String group) throws Exception {
    if (kind != AVATAR_PART) return moveAllToPart(vault, secs, kind, group);
    int moved = 0, there = 0;
    vault.holdSaves();
    try {
      for (PromptVault.SogniSection s : secs) {
        if (moveToAvatar(vault, s, group).startsWith("Moved")) moved++;
        else there++;
      }
    } finally {
      vault.releaseSaves();
    }
    return moved + (moved == 1 ? " entry" : " entries") + " moved to " + avatarApp() + (there > 0 ? "; " + there + " it had already (deleted here)" : "");
  }

  /** The section into the avatar program's sections (its group by the Avatar tab's word lists, none, or `group`), out of here. */
  public static String moveToAvatar(PromptVault vault, PromptVault.SogniSection s, String group) throws Exception {
    String app = avatarApp();
    if (app.equalsIgnoreCase(s.app)) return "It is in " + app + " already";
    String text = formOf(s).prompt.trim();
    if (text.isEmpty()) return "Nothing to move: the section has no text";
    String g = group;
    if (TO_AUTO.equals(group)) {
      g = UNSORTED;
      String w = wordsText(text);
      for (String l : WordLists.namesIn(0)) {
        List<String> m = WordLists.matches(l, w);
        if (!m.isEmpty()) {
          g = m.get(0);
          break;
        }
      }
    }
    vault.holdSaves();
    try {
      Form f = new Form();
      f.prompt = text;
      PromptVault.SogniSection made = vault.addSogniSection(app, textOf(f));
      if (made != null) {
        if (s.name != null && !s.name.isEmpty()) vault.nameSogniSection(made.id, s.name, s.note == null ? "" : s.note);
        if (g != null && !g.trim().isEmpty()) vault.groupSogniSection(made.id, g);
      }
      vault.deleteSogniSection(s.id);
      String shortText = text.length() > 50 ? text.substring(0, 47) + "..." : text;
      return made == null ? app + " had this text already; the section deleted: " + shortText : "Moved to " + app + ": " + shortText + (g != null && !g.trim().isEmpty() ? " (group " + g + ")" : "");
    } finally {
      vault.releaseSaves();
    }
  }

  /** As moveToPart, into `group` of the table (null: none; TO_AUTO: by the word lists). */
  public static String moveToPart(PromptVault vault, PromptVault.SogniSection s, int kind, String group) throws Exception {
    java.util.Map<String, String> f = SogniSections.read(s.text == null ? "" : s.text);
    String text = (f.containsKey("--prompt") ? f.get("--prompt") : s.text == null ? "" : s.text).trim();
    String g = TO_AUTO.equals(group) ? autoGroup(PromptVault.partApp(kind), text) : group;
    vault.holdSaves();
    try {
      String said = moveToPart(vault, s, kind);
      if (g != null && !g.trim().isEmpty() && said.startsWith("Moved")) {
        // (The row it made: the table's newest with this text.)
        for (PromptVault.SogniSection x : vault.sogniSections(PromptVault.partApp(kind))) {
          if (formOf(x).prompt.trim().equals(text.replaceAll("\\s*\n\\s*", " ").trim())) {
            vault.groupSogniSection(x.id, g);
            break;
          }
        }
        said = said + " (group " + g + ")";
      }
      return said;
    } finally {
      vault.releaseSaves();
    }
  }

  /** Many sections into the table at once (each as moveToPart, `group` the same for all), one save; what was done. */
  public static String moveAllToPart(PromptVault vault, List<PromptVault.SogniSection> secs, int kind, String group) throws Exception {
    int moved = 0, there = 0, other = 0;
    java.util.Map<String, Integer> into = new java.util.TreeMap<String, Integer>(String.CASE_INSENSITIVE_ORDER);
    vault.holdSaves();
    try {
      for (PromptVault.SogniSection s : secs) {
        String said = moveToPart(vault, s, kind, group);
        if (said.startsWith("Moved")) {
          moved++;
          java.util.regex.Matcher gm = java.util.regex.Pattern.compile("\\(group (.*)\\)$").matcher(said);
          if (gm.find()) into.merge(gm.group(1), 1, Integer::sum);
        } else if (said.contains("had this text already")) there++;
        else other++;
      }
    } finally {
      vault.releaseSaves();
    }
    String table = kind == PromptVault.ACTION_PART ? "Action" : "Background";
    StringBuilder g = new StringBuilder();
    for (java.util.Map.Entry<String, Integer> e : into.entrySet()) g.append(g.length() == 0 ? "" : ", ").append(e.getKey()).append(' ').append(e.getValue());
    return moved + (moved == 1 ? " entry" : " entries") + " moved to the " + table + " table" + (g.length() > 0 ? " (" + g + ")" : "")
        + (there > 0 ? "; " + there + " it had already (deleted here)" : "") + (other > 0 ? "; " + other + " not moved" : "");
  }

  /** Many sections into one group of their program at once; what was done. */
  public static String moveAllToGroup(PromptVault vault, List<PromptVault.SogniSection> secs, String group) throws Exception {
    java.util.Map<Long, String> to = new java.util.HashMap<Long, String>();
    for (PromptVault.SogniSection s : secs) to.put(Long.valueOf(s.id), group == null ? "" : group);
    vault.holdSaves();
    int n;
    try {
      n = vault.groupSogniSections(to);
    } finally {
      vault.releaseSaves();
    }
    return n + (n == 1 ? " entry" : " entries") + " moved " + (group == null || group.isEmpty() ? "out of their group" : "into " + group);
  }

  /** A section's full view: Delete (asked first) and Keep selected (the section's prompt made only the text selected). */
  public static final String FULL_DELETE = "Delete", FULL_KEEP = "Keep selected", FULL_EDIT = "Edit";

  /** Edit's Save: the section's prompt the text given (its other entries kept); what was done. */
  public static String savePrompt(PromptVault vault, PromptVault.SogniSection s, String text) throws Exception {
    String t = text == null ? "" : text.trim();
    if (t.isEmpty()) return "Empty: nothing saved (Delete removes the section)";
    Form f = formOf(s);
    f.prompt = t;
    vault.updateSogniSection(s.id, textOf(f));
    return "Saved: " + (t.length() > 60 ? t.substring(0, 57) + "..." : t);
  }

  /** Keep selected: the section's prompt only `selected` now (its other entries kept); what was done. */
  public static String keepSelected(PromptVault vault, PromptVault.SogniSection s, String selected) throws Exception {
    String sel = selected == null ? "" : selected.trim();
    // (The full view's own lines and the "Prompt:" label are not the text.)
    sel = sel.replaceFirst("^(?i)prompt:\\s*", "").trim();
    if (sel.isEmpty()) return "Select the text to keep first (hold on it in the text)";
    Form f = formOf(s);
    f.prompt = sel;
    vault.updateSogniSection(s.id, textOf(f));
    return "Kept: " + (sel.length() > 60 ? sel.substring(0, 57) + "..." : sel);
  }

  /** Recent search terms (the newest first), kept in `file` (one a line). */
  public static List<String> recentTerms(java.io.File file) {
    List<String> out = new ArrayList<String>();
    try {
      if (file != null && file.isFile()) for (String l : new String(java.nio.file.Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8).split("\n")) if (!l.trim().isEmpty() && !out.contains(l.trim())) out.add(l.trim());
    } catch (Exception ignored) {
      // none
    }
    return out;
  }

  /** The term kept first in `file` (at most 20 kept). */
  public static void rememberTerm(java.io.File file, String term) {
    if (file == null || term == null || term.trim().isEmpty()) return;
    List<String> all = recentTerms(file);
    all.remove(term.trim());
    all.add(0, term.trim());
    while (all.size() > 20) all.remove(all.size() - 1);
    try {
      if (file.getParentFile() != null) file.getParentFile().mkdirs();
      java.nio.file.Files.write(file.toPath(), String.join("\n", all).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // not kept
    }
  }

  /** A section's full view: its move buttons. */
  public static final String FULL_MOVE = "Move into group\u2026", FULL_ACTIONS = "\u2192 Actions", FULL_BACKGROUNDS = "\u2192 Backgrounds";

  /** The section's prompt (its whole text when it has no Prompt field) into the table (PromptVault.ACTION_PART or BACKGROUND_PART), the section deleted; what was done. */
  public static String moveToPart(PromptVault vault, PromptVault.SogniSection s, int kind) throws Exception {
    java.util.Map<String, String> f = SogniSections.read(s.text == null ? "" : s.text);
    String text = (f.containsKey("--prompt") ? f.get("--prompt") : s.text == null ? "" : s.text).trim();
    String table = kind == PromptVault.ACTION_PART ? "Action" : "Background";
    if (text.isEmpty()) return "Nothing to move: the section has no text";
    if (PromptVault.partApp(kind).equalsIgnoreCase(s.app)) return "It is in the " + table + " table already";
    String source = s.name != null && !s.name.trim().isEmpty() ? s.name.trim() : heading(s);
    vault.holdSaves();
    try {
      PromptVault.PartRow r = vault.addPart(kind, source, text);
      vault.deleteSogniSection(s.id);
      return (r == null ? "The " + table + " table had this text already; the section deleted: " : "Moved to the " + table + " table: ") + (text.length() > 50 ? text.substring(0, 47) + "..." : text);
    } finally {
      vault.releaseSaves();
    }
  }

  /** The search made last: {term, the database, its changes, groups found, loose found, groups found by their sections}. */
  public static Object[] lastSearch;

  /** The Action and Background pages' Rescan all, and the group the texts with no word go to. */
  public static final String RESCAN_ALL = "Rescan all", UNSORTED = "Unsorted";

  /** A text as its words are looked for in: its headings ("**Background and Setting**") and bullets out. */
  static String wordsText(String prompt) {
    return prompt == null ? "" : prompt.replaceAll("\\*\\*[^*]{1,60}\\*\\*:?", " ").replaceAll("(?m)^\\s*[*\\-+]\\s+", " ").replaceAll("\\s\\*\\s", " ");
  }

  /** Rescan all's question. */
  public static String rescanAllAsk(String app, List<String> lists) {
    return rescanAllAsk(app, lists, false);
  }

  /** Rescan all's places: only the entries in no group or Unsorted (the rest stay), or every group's (matches move). */
  public static final String RESCAN_UNSORTED = "Unsorted and no group only", RESCAN_EVERY_GROUP = "Every group (matches move, the rest stay)";

  /** The page's word list tab: Avatar 0, Action 1, Background 2. */
  static int tabOf(String app) {
    return PromptVault.ACTION_APP.equalsIgnoreCase(app) ? 1 : PromptVault.BACKGROUND_APP.equalsIgnoreCase(app) ? 2 : 0;
  }

  /** Rescan all's first choice: every list of the page's tab. */
  public static String allListsLabel(String app) {
    return "All " + WordLists.TABS[tabOf(app)] + " word lists";
  }

  public static String rescanAllAsk(String app, List<String> lists, boolean every) {
    return "Sort " + app + "'s entries " + (every ? "in every group" : "in no group or in " + UNSORTED) + " with " + (lists.size() == 1 ? "the word list " + lists.get(0)
        : "the " + lists.size() + " word lists of Word lists' " + WordLists.TABS[tabOf(app)] + " tab (" + String.join(", ", lists) + ")") + "?\n\nEach goes into the group of the first word it has (made when there is none); "
        + (every ? "entries with none of the words stay where they are." : "the rest into " + UNSORTED + ". Entries in other groups stay.");
  }

  /** The word lists a program's Rescan all uses: the Action table's the Action tab's, the Background table's the Background tab's, any other's the Avatar tab's. */
  public static List<String> rescanLists(String app) {
    int tab = PromptVault.ACTION_APP.equalsIgnoreCase(app) ? 1 : PromptVault.BACKGROUND_APP.equalsIgnoreCase(app) ? 2 : 0;
    return WordLists.namesIn(tab);
  }

  /**
   * Rescan all: each of the program's sections in no group or in Unsorted into the group of the first word of its lists it
   * has (the lists A to Z, each list's groups in their order; a group made when there is none), the others into Unsorted.
   * Sections in other groups stay where they are. What was done.
   */
  public static String rescanAll(PromptVault vault, String app) throws Exception {
    return rescanAll(vault, app, rescanLists(app), false);
  }

  /** As rescanAll(vault, app), with these lists; `every`: every group's entries looked at too (those with a word moved, the rest stay). */
  public static String rescanAll(PromptVault vault, String app, List<String> lists, boolean every) throws Exception {
    int tab = tabOf(app);
    if (lists.isEmpty()) return "No word lists under Word lists' " + WordLists.TABS[tab] + " tab: make or import some there first";
    java.util.Map<Long, String> to = new java.util.HashMap<Long, String>();
    java.util.Map<String, Integer> counts = new java.util.HashMap<String, Integer>();
    int looked = 0, stayed = 0, kept = 0;
    for (PromptVault.SogniSection x : vault.sogniSections(app)) {
      String g = x.group == null ? "" : x.group.trim();
      boolean loose = g.isEmpty() || key(g).equals(key(UNSORTED));
      if (!loose && !every) {
        stayed++;
        continue;
      }
      looked++;
      String text = wordsText(formOf(x).prompt);
      String into = null;
      for (String l : lists) {
        List<String> m = WordLists.matches(l, text);
        if (!m.isEmpty()) {
          into = m.get(0);
          break;
        }
      }
      if (into == null && !loose) {
        kept++;
        continue;
      }
      if (into == null) into = UNSORTED;
      counts.merge(into, 1, Integer::sum);
      if (!key(into).equals(key(g))) to.put(Long.valueOf(x.id), into);
    }
    vault.holdSaves();
    try {
      vault.groupSogniSections(to);
    } finally {
      vault.releaseSaves();
    }
    int unsorted = counts.containsKey(UNSORTED) ? counts.remove(UNSORTED).intValue() : 0;
    int sorted = looked - unsorted - kept;
    List<java.util.Map.Entry<String, Integer>> es = new ArrayList<java.util.Map.Entry<String, Integer>>(counts.entrySet());
    java.util.Collections.sort(es, (a, b) -> b.getValue().intValue() != a.getValue().intValue() ? b.getValue().intValue() - a.getValue().intValue() : a.getKey().compareToIgnoreCase(b.getKey()));
    StringBuilder top = new StringBuilder();
    for (int i = 0; i < es.size() && i < 10; i++) top.append(i == 0 ? "" : ", ").append(es.get(i).getKey()).append(' ').append(es.get(i).getValue());
    return app + ": " + sorted + " of " + looked + " entries sorted into " + es.size() + (es.size() == 1 ? " group" : " groups") + (top.length() > 0 ? " (" + top + (es.size() > 10 ? ", ..." : "") + ")" : "")
        + "; " + unsorted + " into " + UNSORTED + (stayed > 0 ? "; " + stayed + " already in other groups left as they are" : "")
        + (kept > 0 ? "; " + kept + " in other groups without the words left as they are" : "");
  }

  /** Rescan: the group's menu item. */
  public static final String RESCAN = "Rescan";

  /**
   * Rescan's plan: the group's sections with words of `list` (File > Word lists; WordLists.ALL every list), each
   * {section, its prompt, the other groups it belongs in (List of String), whether it belongs in this group too}. A
   * backgrounds group's sections are looked through as backgrounds (a landscape's red roofs are no red hair).
   */
  public static List<Object[]> rescanPlan(PromptVault vault, String app, String group, String list) {
    List<Object[]> out = new ArrayList<Object[]>();
    // (The Background table's sections are backgrounds, the Action table's actions: each looked through as that part only.)
    boolean actions = PromptVault.ACTION_APP.equalsIgnoreCase(app);
    boolean bg = PromptVault.BACKGROUND_APP.equalsIgnoreCase(app) || !actions && key(group).contains("background");
    boolean wantsBg = WordLists.wantsBackground(list), wantsAc = WordLists.wantsAction(list);
    for (PromptVault.SogniSection x : inGroup(vault, app, group)) {
      String prompt = formOf(x).prompt;
      if (prompt == null || prompt.trim().isEmpty()) continue;
      String background = actions ? null : bg ? prompt : wantsBg ? AnswerParts.partWith(prompt, false, false) : null;
      String action = actions ? prompt : wantsAc && !bg ? AnswerParts.actionPart(prompt) : null;
      List<String> into = new ArrayList<String>();
      boolean here = false;
      for (String[] f : WordLists.matchParts(list, bg || actions ? null : prompt, background, prompt, action)) {
        if (key(f[0]).equals(key(group))) here = true;
        else into.add(f[0]);
      }
      if (!into.isEmpty()) out.add(new Object[] {x, prompt, into, Boolean.valueOf(here)});
    }
    return out;
  }

  /** The plan's groups with how many sections go into each ("Dress 12, Jeans 3"), the most first. */
  public static String rescanGroups(List<Object[]> plan) {
    java.util.Map<String, Integer> n = new java.util.LinkedHashMap<String, Integer>();
    for (Object[] p : plan) for (Object g : (List<?>) p[2]) n.merge(g.toString(), 1, Integer::sum);
    List<java.util.Map.Entry<String, Integer>> es = new ArrayList<java.util.Map.Entry<String, Integer>>(n.entrySet());
    java.util.Collections.sort(es, (a, b) -> b.getValue().intValue() - a.getValue().intValue());
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < es.size(); i++) {
      if (i == 12) {
        sb.append(", and ").append(es.size() - 12).append(" more");
        break;
      }
      sb.append(i == 0 ? "" : ", ").append(es.get(i).getKey()).append(' ').append(es.get(i).getValue());
    }
    return sb.toString();
  }

  /** Rescan's choice that looks through every tab's lists (the page's own tab first; the other tabs' matches moved to their programs). */
  public static final String RESCAN_EVERY = "Avatar, Action and Background lists (Action and Background matches moved to their tables)";
  public static final String RESCAN_EVERY_TABLE = "Action, Avatar and Background lists (other tabs' matches moved to Avatar or the other table)";

  /** The choice's name on a page. */
  public static String rescanEveryLabel(String app) {
    return isTable(app) ? RESCAN_EVERY_TABLE.replace("Action, Avatar", PromptVault.ACTION_APP.equalsIgnoreCase(app) ? "Action, Avatar" : "Background, Avatar")
        .replace("and Background lists", PromptVault.ACTION_APP.equalsIgnoreCase(app) ? "and Background lists" : "and Action lists") : RESCAN_EVERY;
  }

  /** A plan's target: the page's own program (into its group). */
  static final int SAME = -1;

  /** The tabs looked through, in order, each with where its matches go: {tab, target}. */
  static int[][] everyOrder(String app) {
    if (PromptVault.ACTION_APP.equalsIgnoreCase(app)) return new int[][] {{1, SAME}, {0, AVATAR_PART}, {2, PromptVault.BACKGROUND_PART}};
    if (PromptVault.BACKGROUND_APP.equalsIgnoreCase(app)) return new int[][] {{2, SAME}, {0, AVATAR_PART}, {1, PromptVault.ACTION_PART}};
    return new int[][] {{0, SAME}, {1, PromptVault.ACTION_PART}, {2, PromptVault.BACKGROUND_PART}};
  }

  /**
   * Rescan with every tab's lists: each of the group's sections into the group of the first word of the page's own tab's lists
   * (in its own program), else of the other tabs' (moved to that program: Avatar's SogniPadd, the Action or Background table);
   * none: it stays. Each {section, target (SAME: its own program), group}.
   */
  public static List<Object[]> rescanEveryPlan(PromptVault vault, String app, String group) {
    List<Object[]> out = new ArrayList<Object[]>();
    int[][] order = everyOrder(app);
    for (PromptVault.SogniSection x : inGroup(vault, app, group)) {
      String w = wordsText(formOf(x).prompt);
      if (w.trim().isEmpty()) continue;
      found:
      for (int[] o : order) {
        for (String l : WordLists.namesIn(o[0])) {
          List<String> m = WordLists.matches(l, w);
          if (m.isEmpty()) continue;
          if (o[1] == SAME && key(m.get(0)).equals(key(group))) break found;
          out.add(new Object[] {x, Integer.valueOf(o[1]), m.get(0)});
          break found;
        }
      }
    }
    return out;
  }

  static String targetName(String app, int target) {
    return target == SAME ? "this " + (isTable(app) ? "table" : "program") + "'s groups" : target == AVATAR_PART ? avatarApp() + "'s groups (Avatar)" : target == PromptVault.ACTION_PART ? "the Action table's groups" : "the Background table's groups";
  }

  /** The plan in lines: how many to each target. */
  public static String rescanEveryAsk(String app, String group, int all, List<Object[]> plan) {
    StringBuilder sb = new StringBuilder(plan.size() + " of " + all + " entries of " + group + " have words of the word lists:\n\n");
    for (int[] o : everyOrder(app)) {
      int n = 0;
      for (Object[] p : plan) if (((Integer) p[1]).intValue() == o[1]) n++;
      sb.append(n).append(" into ").append(targetName(app, o[1])).append(" (").append(WordLists.TABS[o[0]]).append(" lists)\n");
    }
    return sb.append("\nMove them? The others stay in ").append(group).append('.').toString();
  }

  /** The plan done (one save); what was done. */
  public static String rescanEvery(PromptVault vault, String app, String group, List<Object[]> plan) throws Exception {
    java.util.Map<Long, String> inApp = new java.util.HashMap<Long, String>();
    java.util.Map<Integer, Integer> n = new java.util.HashMap<Integer, Integer>();
    vault.holdSaves();
    try {
      for (Object[] p : plan) {
        PromptVault.SogniSection x = (PromptVault.SogniSection) p[0];
        int kind = ((Integer) p[1]).intValue();
        if (kind == SAME) inApp.put(Long.valueOf(x.id), (String) p[2]);
        else moveTo(vault, x, kind, (String) p[2]);
        n.merge(kind, 1, Integer::sum);
      }
      if (!inApp.isEmpty()) vault.groupSogniSections(inApp);
    } finally {
      vault.releaseSaves();
    }
    StringBuilder sb = new StringBuilder(group + ": ");
    int k = 0;
    for (int[] o : everyOrder(app)) sb.append(k++ == 0 ? "" : ", ").append(n.getOrDefault(o[1], 0)).append(" into ").append(targetName(app, o[1]).replace(" (Avatar)", ""));
    return sb.toString();
  }

  /** Rescan's question. */
  public static String rescanAsk(String group, String list, int all, List<Object[]> plan) {
    return plan.size() + " of " + all + (all == 1 ? " entry" : " entries") + " of " + group + " have words of " + WordLists.shown(list) + ": " + rescanGroups(plan)
        + ".\n\nMove them into those groups? (One with words of " + group + " itself is copied there, not moved.) The others stay in " + group + ".";
  }

  /** Rescan: each planned section into its groups (the same text there already: not again), out of `group` unless it belongs there too; what was done. */
  public static String rescan(PromptVault vault, String app, String group, List<Object[]> plan) throws Exception {
    TextReady.GroupIndex index = new TextReady.GroupIndex(vault, app);
    int moved = 0, copied = 0, added = 0, there = 0;
    java.util.Set<String> into = new java.util.HashSet<String>();
    java.util.List<Long> gone = new java.util.ArrayList<Long>();
    vault.holdSaves();
    try {
      for (Object[] p : plan) {
        PromptVault.SogniSection x = (PromptVault.SogniSection) p[0];
        // (Its own name, or none: a section without one named from its text there, never taking another's place.)
        String name = x.name == null ? "" : x.name.trim();
        for (Object g : (List<?>) p[2]) {
          String said = index.send(vault, name, (String) p[1], g.toString());
          if (said.startsWith("Sent") || said.startsWith(TextReady.REPLACED)) added++;
          else there++;
          into.add(key(g.toString()));
        }
        if (((Boolean) p[3]).booleanValue()) copied++;
        else {
          gone.add(Long.valueOf(x.id));
          moved++;
        }
      }
      if (!gone.isEmpty()) vault.deleteSogniSections(gone);
    } finally {
      vault.releaseSaves();
    }
    return group + ": " + moved + (moved == 1 ? " entry" : " entries") + " moved" + (copied > 0 ? ", " + copied + " copied" : "") + " into " + into.size() + (into.size() == 1 ? " group" : " groups")
        + " (" + added + " added, " + there + " there already)";
  }

  /** Clear group: the group's menu item; its choices. */
  public static final String CLEAR = "Clear group", CLEAR_LAST = "Entries added in the last save", CLEAR_ALL = "All its entries";

  /** A batch's sections are added within this of each other (a save of answers). */
  static final long BATCH_GAP = 10 * 60 * 1000L;

  /** The program's sections in the group (all of them, a search aside). */
  public static List<PromptVault.SogniSection> inGroup(PromptVault vault, String app, String group) {
    List<PromptVault.SogniSection> out = new ArrayList<PromptVault.SogniSection>();
    String k = key(group);
    for (PromptVault.SogniSection s : vault.sogniSections(app)) if (key(s.group).equals(k)) out.add(s);
    return out;
  }

  /**
   * When the program's last batch of sections began (the last save of answers): from its newest section back, as long as
   * each was added within BATCH_GAP of the next; 0 when it has none.
   */
  public static long lastBatchStart(List<PromptVault.SogniSection> all) {
    long[] t = new long[all.size()];
    for (int i = 0; i < t.length; i++) t[i] = all.get(i).created;
    java.util.Arrays.sort(t);
    if (t.length == 0) return 0;
    int i = t.length - 1;
    while (i > 0 && t[i] - t[i - 1] <= BATCH_GAP) i--;
    return t[i];
  }

  /** The group's sections added in the program's last batch (its last save of answers). */
  public static List<PromptVault.SogniSection> lastBatch(PromptVault vault, String app, String group) {
    long from = lastBatchStart(vault.sogniSections(app));
    List<PromptVault.SogniSection> out = new ArrayList<PromptVault.SogniSection>();
    for (PromptVault.SogniSection s : inGroup(vault, app, group)) if (from > 0 && s.created >= from) out.add(s);
    return out;
  }

  /** "09:05–09:18" (the day too when not today): when the sections were added. */
  public static String addedWhen(List<PromptVault.SogniSection> secs) {
    long a = Long.MAX_VALUE, b = 0;
    for (PromptVault.SogniSection s : secs) {
      a = Math.min(a, s.created);
      b = Math.max(b, s.created);
    }
    if (b == 0) return "";
    java.text.SimpleDateFormat day = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT);
    java.text.SimpleDateFormat hm = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT);
    String d = day.format(new java.util.Date(b));
    return (d.equals(day.format(new java.util.Date())) ? "" : d + " ") + hm.format(new java.util.Date(a)) + (hm.format(new java.util.Date(a)).equals(hm.format(new java.util.Date(b))) ? "" : "\u2013" + hm.format(new java.util.Date(b)));
  }

  /** Clear group: the sections deleted with one save, the group kept (an empty group of its own); how many went. */
  public static int clear(PromptVault vault, String app, String group, List<PromptVault.SogniSection> secs) throws Exception {
    boolean kept = false;
    for (Group g : groups(vault, app)) if (key(g.name).equals(key(group))) kept = true;
    java.util.List<Long> ids = new java.util.ArrayList<Long>();
    for (PromptVault.SogniSection x : secs) ids.add(x.id);
    vault.holdSaves();
    try {
      int gone = vault.deleteSogniSections(ids);
      boolean still = false;
      for (Group g : groups(vault, app)) if (key(g.name).equals(key(group))) still = true;
      if (kept && !still) vault.addSectionGroup(app, group, "");
      return gone;
    } finally {
      vault.releaseSaves();
    }
  }

  /** Clear group's question for the entries chosen. */
  public static String clearAsk(String group, List<PromptVault.SogniSection> secs, boolean last) {
    return "Delete " + secs.size() + (secs.size() == 1 ? " entry" : " entries") + " of " + group + (last ? " added in the last save (" + addedWhen(secs) + ")" : "")
        + "? The group itself is kept.";
  }

  /** The program's groups, A to Z, with their sections. */
  public static List<Group> groups(PromptVault vault, String app) {
    List<Group> out = new ArrayList<Group>();
    List<PromptVault.SogniSection> all = vault.sogniSections(app);
    // The sections sorted into their groups in one pass (each group name tidied once: thousands of sections compared
    // with each group by regular expressions kept the screen busy until Android closed Pulsekit).
    java.util.Map<String, List<PromptVault.SogniSection>> byGroup = new java.util.HashMap<String, List<PromptVault.SogniSection>>();
    for (PromptVault.SogniSection s : all) {
      String k = key(s.group);
      if (k.isEmpty()) continue;
      List<PromptVault.SogniSection> l = byGroup.get(k);
      if (l == null) byGroup.put(k, l = new ArrayList<PromptVault.SogniSection>());
      l.add(s);
    }
    for (PromptVault.SectionGroup g : vault.sectionGroups(app)) {
      Group row = new Group();
      row.name = g.name;
      row.note = g.note == null ? "" : g.note;
      List<PromptVault.SogniSection> l = byGroup.get(key(g.name));
      if (l != null) row.sections.addAll(l);
      out.add(row);
    }
    return out;
  }

  /** The sections in no group (the right side), the newest first. */
  public static List<PromptVault.SogniSection> loose(PromptVault vault, String app) {
    List<PromptVault.SogniSection> out = new ArrayList<PromptVault.SogniSection>();
    for (PromptVault.SogniSection s : vault.sogniSections(app)) if (s.group == null || s.group.trim().isEmpty()) out.add(s);
    return out;
  }

  static boolean same(String a, String b) {
    return tidy(a).equalsIgnoreCase(tidy(b)) && tidy(a).length() > 0;
  }

  static String tidy(String s) {
    if (s == null) return "";
    // (Without a regular expression: called for every section.)
    StringBuilder b = new StringBuilder(s.length());
    boolean space = false;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (Character.isWhitespace(c)) space = b.length() > 0;
      else {
        if (space) b.append(' ');
        space = false;
        b.append(c);
      }
    }
    return b.toString();
  }

  /** A group name as compared: tidied, case aside. */
  static String key(String s) {
    return tidy(s).toLowerCase(java.util.Locale.ROOT);
  }

  /** A group's row: its name, and "(n)" when it has sections. */
  public static String groupLabel(Group g) {
    return g.name + (g.sections.isEmpty() ? "" : " (" + g.sections.size() + ")");
  }

  /** A section's row under its group on the left: its name, else its label. */
  public static String shortLabel(PromptVault.SogniSection s) {
    return SogniSections.label(s);
  }

  /** The name printed above a section's text box ("" when it has none). */
  public static String heading(PromptVault.SogniSection s) {
    return s.name == null ? "" : s.name;
  }

  /** A section's text as typed: entry lines as they are; plain text (no "Prompt:" line) is the prompt. */
  public static String entries(String typed) {
    String t = typed == null ? "" : typed.trim();
    if (t.isEmpty()) return "";
    if (!SogniSections.read(t).isEmpty()) return t.endsWith("\n") ? t : t + "\n";
    return "Prompt: " + t.replaceAll("\\s*\n\\s*", " ") + "\n";
  }

  /** Add new: a group (null when it was made, else what is wrong). */
  public static String addGroup(PromptVault vault, String app, String name, String note) throws Exception {
    if (tidy(name).isEmpty()) return "A group needs a name";
    vault.addSectionGroup(app, name, note);
    return null;
  }

  /** Add new section's own rows: the prompt, the LoRAs (recent ones to pick), the group. */
  public static final String PROMPT = "Prompt", LORAS = "LoRAs", GROUP = "Group";
  public static final String NO_LORAS = "(no LoRAs)", NO_GROUP_PICK = "(no group)";

  /**
   * Add new section's LoRA list: "(no LoRAs)", then the LoRA values used last (the Params' now first,
   * then the program's sections', the newest first), each once.
   */
  public static List<String> recentLoras(PromptVault vault, String app, String paramsNow) {
    java.util.LinkedHashSet<String> got = new java.util.LinkedHashSet<String>();
    String now = paramsNow == null ? "" : paramsNow.trim();
    if (now.length() > 0) got.add(now);
    // (Only its Loras line looked at, not every line read: thousands of sections held the screen until Android closed Pulsekit.)
    for (PromptVault.SogniSection s : vault.sogniSections(app)) {
      String l = lorasLine(s.text);
      if (l != null && l.length() > 0) got.add(l);
    }
    List<String> out = new ArrayList<String>();
    out.add(NO_LORAS);
    out.addAll(got);
    return out;
  }

  /**
   * A section's data as Add new section and Edit data show it: its name and description, the prompt, the
   * LoRAs (a pick), its group (a pick) and the program's other rows a section keeps (aspect, width, height...).
   */
  public static final class Form {
    public String name = "", note = "", prompt = "", loras = NO_LORAS, group = NO_GROUP_PICK;
    public final java.util.LinkedHashMap<String, String> extra = new java.util.LinkedHashMap<String, String>();
    /** Edit data's Save as: kept as a new section (the one edited stays as it was). */
    public boolean asNew;
  }

  /** Edit data's third button. */
  public static final String SAVE_AS = "Save as";

  /** The rows the form shows besides the prompt and the LoRAs: the program's Aspect, Width and Height. */
  public static final java.util.Set<String> FORM_ROWS = new java.util.HashSet<String>(java.util.Arrays.asList("--aspect", "--width", "--height"));

  /** The program's rows the form shows besides the prompt and the LoRAs (Aspect, Width, Height). */
  public static List<ProgramParams.Param> extraRows(List<ProgramParams.Param> ps) {
    List<ProgramParams.Param> out = new ArrayList<ProgramParams.Param>();
    if (ps != null) for (ProgramParams.Param p : ps) if (SogniSections.kept(p) && FORM_ROWS.contains(p.token)) out.add(p);
    return out;
  }

  /** A row's label in the form: its Params label without the hint after a colon or bracket. */
  public static String rowLabel(ProgramParams.Param p) {
    String l = p.label == null || p.label.isEmpty() ? p.token.substring(2) : p.label;
    return l.replaceAll("\\s*[(:].*$", "").trim();
  }

  /** The form of entries as the Params have them (switch → value). */
  public static Form formOf(java.util.Map<String, String> entries) {
    Form f = new Form();
    for (java.util.Map.Entry<String, String> e : entries.entrySet()) {
      String v = e.getValue() == null ? "" : e.getValue().trim();
      if (e.getKey().equals("--prompt")) f.prompt = v;
      else if (e.getKey().equals("--loras")) f.loras = v.isEmpty() ? NO_LORAS : v;
      else if (v.length() > 0) f.extra.put(e.getKey(), v);
    }
    return f;
  }

  /** A saved section's form. */
  public static Form formOf(PromptVault.SogniSection s) {
    Form f = formOf(SogniSections.read(s.text));
    f.name = s.name == null ? "" : s.name;
    f.note = s.note == null ? "" : s.note;
    f.group = s.group == null || s.group.trim().isEmpty() ? NO_GROUP_PICK : s.group.trim();
    return f;
  }

  /** The form's entries as a section's text ("Prompt: ...", "Loras: ...", "aspect: 4:7"). */
  public static String textOf(Form f) {
    java.util.LinkedHashMap<String, String> m = new java.util.LinkedHashMap<String, String>();
    String p = f.prompt == null ? "" : f.prompt.trim().replaceAll("\\s*\n\\s*", " ");
    if (p.length() > 0) m.put("--prompt", p);
    String l = f.loras == null || NO_LORAS.equals(f.loras) ? "" : f.loras.trim();
    if (l.length() > 0) m.put("--loras", l);
    for (java.util.Map.Entry<String, String> e : f.extra.entrySet()) if (e.getValue() != null && e.getValue().trim().length() > 0) m.put(e.getKey(), e.getValue().trim());
    return SogniSections.text(m);
  }

  /** The LoRAs list for a form: the form's own LoRAs first (when it has some), then the recent ones. */
  public static List<String> lorasFor(PromptVault vault, String app, String lorasNow, Form f) {
    List<String> all = recentLoras(vault, app, lorasNow);
    if (f != null && f.loras != null && !NO_LORAS.equals(f.loras) && !all.contains(f.loras)) all.add(1, f.loras);
    return all;
  }

  /** Add new section (or Save's new one): the form kept as a section. Null when it was made, else what is wrong. */
  public static String add(PromptVault vault, String app, Form f) throws Exception {
    return add(vault, app, f, null);
  }

  /**
   * Edit data's Save as: the form kept as a new section beside `from` (it stays). The same entries are
   * kept again only under another name.
   */
  public static String saveAs(PromptVault vault, PromptVault.SogniSection from, Form f) throws Exception {
    return add(vault, from.app, f, from);
  }

  /**
   * Group by word list: the form as a section in its group even when the same text is in another group of the program
   * (a text with words of several groups goes into each); the caller makes sure it is not in this group already.
   */
  public static String addInGroup(PromptVault vault, String app, Form f) throws Exception {
    if (f.prompt == null || f.prompt.trim().isEmpty()) return "A section needs its prompt";
    PromptVault.SogniSection s = vault.addSogniSection(app, textOf(f), true);
    if (tidy(f.name).length() > 0 || (f.note != null && f.note.trim().length() > 0)) vault.nameSogniSection(s.id, f.name, f.note);
    String g = f.group == null || NO_GROUP_PICK.equals(f.group) ? "" : tidy(f.group);
    if (g.length() > 0) vault.groupSogniSection(s.id, g);
    lastAdded = s;
    return null;
  }

  static String add(PromptVault vault, String app, Form f, PromptVault.SogniSection from) throws Exception {
    if (f.prompt == null || f.prompt.trim().isEmpty()) return "A section needs its prompt";
    String t = textOf(f);
    boolean copy = false;
    if (from != null) {
      PromptVault.SogniSection same = vault.findSogniSection(app, t);
      if (same != null) {
        if (tidy(f.name).isEmpty() || tidy(f.name).equalsIgnoreCase(tidy(same.name))) return "Save as: give the copy another name (or change an entry)";
        copy = true;
      }
    }
    PromptVault.SogniSection s = vault.addSogniSection(app, t, copy);
    if (s == null) return "The same section is saved already";
    if (tidy(f.name).length() > 0 || (f.note != null && f.note.trim().length() > 0)) vault.nameSogniSection(s.id, f.name, f.note);
    String g = f.group == null || NO_GROUP_PICK.equals(f.group) ? "" : tidy(f.group);
    if (g.length() > 0) vault.groupSogniSection(s.id, g);
    lastAdded = s;
    return null;
  }

  /** The section add() made last. */
  public static PromptVault.SogniSection lastAdded;

  /** Edit data: the section's entries, name, description and group as the form has them. Null when saved, else what is wrong. */
  public static String update(PromptVault vault, PromptVault.SogniSection s, Form f) throws Exception {
    if (f.prompt == null || f.prompt.trim().isEmpty()) return "A section needs its prompt";
    String t = textOf(f);
    PromptVault.SogniSection same = vault.findSogniSection(s.app, t);
    if (same != null && same.id != s.id) return "Another section has the same entries: " + SogniSections.label(same);
    if (!SogniSections.same(t, s.text)) vault.updateSogniSection(s.id, t);
    vault.nameSogniSection(s.id, f.name, f.note);
    vault.groupSogniSection(s.id, f.group == null || NO_GROUP_PICK.equals(f.group) ? "" : tidy(f.group));
    return null;
  }

  /** The --loras value in a Params' saved switches ("" when it has none). */
  public static String lorasIn(String params) {
    List<String> w = JavaRun.split(params == null ? "" : params);
    for (int i = 0; i + 1 < w.size(); i++) if (w.get(i).equals("--loras") && !w.get(i + 1).startsWith("--")) return w.get(i + 1);
    return "";
  }

  /** Import sections from folder: its .txt and .prompt files, each a section (or one a definition in it). */
  public static final String IMPORT = "Import sections from folder";
  public static final String IMPORT_GROUP_ASK = "Import the sections into which group?";

  /** A file the import reads: a .txt or a .prompt (not a hidden one). */
  public static boolean importable(String name) {
    String n = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT);
    return !n.startsWith(".") && (n.endsWith(".txt") || n.endsWith(".prompt"));
  }

  /** Import's question: how many files, from where, for which program, into which group. */
  public static String importAsk(int files, String folder, String app, String group) {
    return "Import the " + files + " .txt and .prompt file" + (files == 1 ? "" : "s") + " in " + folder + " as " + app + " sections into "
        + (group == null || group.isEmpty() || NO_GROUP_PICK.equals(group) ? "no group (on the right)" : "the group " + group) + "?";
  }

  /**
   * A file's sections: a definitions file (Prompt:, Loras:... lines, "----" between them) gives one a
   * definition (those for `app` or none), named as the file (with its number when there are several);
   * any other text (a .prompt sheet's prompt) one, its prompt the whole text.
   */
  public static List<Form> importForms(String fileName, byte[] bytes, String app) {
    List<Form> out = new ArrayList<Form>();
    String stem = fileName.replaceAll("\\.[A-Za-z0-9]{1,7}$", "");
    String raw = bytes == null ? "" : new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    if (raw.startsWith("\uFEFF")) raw = raw.substring(1);
    if (ParamDefs.looksLike(raw)) {
      List<ParamDefs.Def> defs = ParamDefs.forProgram(ParamDefs.parse(raw, FORM_ROWS), app);
      for (int i = 0; i < defs.size(); i++) {
        Form f = formOf(defs.get(i).fields);
        f.name = defs.size() == 1 ? stem : stem + " " + (i + 1);
        out.add(f);
      }
      if (!out.isEmpty()) return out;
    }
    String text = ProgramParams.promptText(bytes);
    if (!text.isEmpty()) {
      Form f = new Form();
      f.name = stem;
      f.prompt = text;
      out.add(f);
    }
    return out;
  }

  /** Import: the files' sections (name -> bytes, in order) added into `group`; {added, saved already, files without text}. */
  public static int[] importAll(PromptVault vault, String app, java.util.Map<String, byte[]> files, String group) throws Exception {
    int[] r = new int[3];
    for (java.util.Map.Entry<String, byte[]> e : files.entrySet()) {
      List<Form> forms = importForms(e.getKey(), e.getValue(), app);
      if (forms.isEmpty()) r[2]++;
      for (Form f : forms) {
        f.group = group == null || group.isEmpty() ? NO_GROUP_PICK : group;
        String bad = add(vault, app, f);
        if (bad == null) r[0]++;
        else if (bad.startsWith("The same")) r[1]++;
        else r[2]++;
      }
    }
    return r;
  }

  public static String imported(int[] r, String group) {
    String where = group == null || group.isEmpty() || NO_GROUP_PICK.equals(group) ? "no group" : group;
    return "Imported " + r[0] + " section" + (r[0] == 1 ? "" : "s") + " into " + where + (r[1] > 0 ? "; " + r[1] + " saved already" : "")
        + (r[2] > 0 ? "; " + r[2] + " without a prompt" : "");
  }

  /** The files of a folder the import reads, by name. */
  public static List<java.io.File> importFiles(java.io.File dir) {
    List<java.io.File> out = new ArrayList<java.io.File>();
    java.io.File[] all = dir == null ? null : dir.listFiles();
    if (all != null) for (java.io.File f : all) if (f.isFile() && importable(f.getName())) out.add(f);
    java.util.Collections.sort(out, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
    return out;
  }

  /** A section text's "Loras:" (or "Lora:") line's value, or null. */
  static String lorasLine(String text) {
    if (text == null || text.indexOf(':') < 0) return null;
    int from = 0;
    while (true) {
      int at = indexOfIgnoreCase(text, "lora", from);
      if (at < 0) return null;
      if (at == 0 || text.charAt(at - 1) == '\n') {
        int end = text.indexOf('\n', at);
        String line = end < 0 ? text.substring(at) : text.substring(at, end);
        int c = line.indexOf(':');
        String key = c < 0 ? "" : line.substring(0, c).trim().toLowerCase(java.util.Locale.ROOT);
        if (key.equals("loras") || key.equals("lora")) return line.substring(c + 1).trim();
      }
      from = at + 4;
    }
  }

  static int indexOfIgnoreCase(String s, String what, int from) {
    for (int i = Math.max(0, from), n = s.length() - what.length(); i <= n; i++) if (s.regionMatches(true, i, what, 0, what.length())) return i;
    return -1;
  }

  /** Add new section's group list: "(no group)", then the program's groups A to Z. */
  public static List<String> groupPicks(PromptVault vault, String app) {
    List<String> out = new ArrayList<String>();
    out.add(NO_GROUP_PICK);
    for (PromptVault.SectionGroup g : vault.sectionGroups(app)) out.add(g.name);
    return out;
  }

  /**
   * Add new section with its own rows: a name and description, the prompt, the LoRAs picked ("(no
   * LoRAs)": none) and the group picked ("(no group)": none). Null when it was made, else what is wrong.
   */
  public static String addSection(PromptVault vault, String app, String name, String note, String prompt, String loras, String group) throws Exception {
    Form f = new Form();
    f.name = name == null ? "" : name;
    f.note = note == null ? "" : note;
    f.prompt = prompt == null ? "" : prompt;
    f.loras = loras == null ? NO_LORAS : loras;
    f.group = group == null ? NO_GROUP_PICK : group;
    return add(vault, app, f);
  }

  /** Add new section: a section with a name (null when it was made, else what is wrong). */
  public static String addSection(PromptVault vault, String app, String name, String text) throws Exception {
    String t = entries(text);
    if (t.isEmpty()) return "A section needs its text";
    PromptVault.SogniSection s = vault.addSogniSection(app, t);
    if (s == null) return "The same section is saved already";
    if (tidy(name).length() > 0) vault.nameSogniSection(s.id, name, "");
    return null;
  }

  /** Save: the text box's text as the section's (null when saved or unchanged, else what is wrong). */
  public static String save(PromptVault vault, PromptVault.SogniSection s, String text) throws Exception {
    String t = entries(text);
    if (t.isEmpty()) return "A section needs its text";
    if (t.trim().equals(s.text == null ? "" : s.text.trim())) return null;
    vault.updateSogniSection(s.id, t);
    return null;
  }

  /** Move into group (or dragged onto one): the section in that group; "" takes it out. */
  public static void move(PromptVault vault, long id, String group) throws Exception {
    vault.groupSogniSection(id, group);
  }

  public static String deleteAsk(PromptVault.SogniSection s) {
    return "Delete this section? It cannot be brought back.\n\n" + SogniSections.label(s);
  }

  public static String deleteGroupAsk(Group g) {
    return "Delete the group " + g.name + "?" + (g.sections.isEmpty() ? "" : "\n\nIts " + (g.sections.size() == 1 ? "section stays, in" : g.sections.size() + " sections stay, in") + " no group (on the right).");
  }

  /** A section's menu: Cut, Copy, Paste, and Send to another Sogni program (or one of its groups). */
  public static final String CUT = "Cut", COPY = "Copy", PASTE = "Paste";
  public static final String SEND = "Send to other program\u2026", SEND_GROUP = "Send to other program's group\u2026";
  public static final String PICK_PROGRAM = "Send to which program?", PICK_GROUP = "Into which group?";

  /** The section cut or copied (Paste puts it in), or null. */
  public static final class Clip {
    public String app = "", text = "", name = "", note = "";
    public long id;
    public boolean cut;
  }

  public static Clip clip;

  /** Cut or Copy: the section held for Paste (its text is on the system clipboard too, where there is one). */
  public static String hold(PromptVault.SogniSection s, boolean cut) {
    Clip c = new Clip();
    c.app = s.app;
    c.id = s.id;
    c.text = s.text == null ? "" : s.text;
    c.name = s.name == null ? "" : s.name;
    c.note = s.note == null ? "" : s.note;
    c.cut = cut;
    clip = c;
    return (cut ? "Cut: " : "Copied: ") + SogniSections.label(s) + (cut ? " (Paste puts it where you paste)" : "");
  }

  /**
   * Paste: the section cut or copied into `app`'s `group` ("" none). The same program's section is moved
   * there (a program keeps a section once); another program's is added there (Cut: and taken out of its
   * own program). What it did.
   */
  public static String paste(PromptVault vault, String app, String group) throws Exception {
    Clip c = clip;
    if (c == null) return "Nothing to paste: Cut or Copy a section first";
    String g = group == null ? "" : tidy(group);
    String done = put(vault, c, app, g);
    if (c.cut) clip = null;
    return done;
  }

  /** The section held put into a program's group: moved (the same program) or added (another one). */
  static String put(PromptVault vault, Clip c, String app, String g) throws Exception {
    PromptVault.SogniSection same = vault.findSogniSection(app, c.text);
    if (same != null) {
      vault.groupSogniSection(same.id, g);
      if (c.cut && same.id != c.id) vault.deleteSogniSection(c.id);
      return "In " + (g.isEmpty() ? "no group" : g) + (app.equalsIgnoreCase(c.app) ? "" : " of " + app) + ": " + SogniSections.label(same);
    }
    PromptVault.SogniSection n = vault.addSogniSection(app, c.text);
    if (n == null) return "Could not add it";
    if (c.name.length() > 0 || c.note.length() > 0) vault.nameSogniSection(n.id, c.name, c.note);
    if (!g.isEmpty()) vault.groupSogniSection(n.id, g);
    if (c.cut) vault.deleteSogniSection(c.id);
    return "Added to " + app + (g.isEmpty() ? "" : " \u203a " + g) + ": " + SogniSections.label(n);
  }

  /** Send to other program (its group, or none): the section copied there. What it did. */
  public static String send(PromptVault vault, PromptVault.SogniSection s, String app, String group) throws Exception {
    Clip c = new Clip();
    c.app = s.app;
    c.id = s.id;
    c.text = s.text == null ? "" : s.text;
    c.name = s.name == null ? "" : s.name;
    c.note = s.note == null ? "" : s.note;
    return put(vault, c, app, group == null ? "" : tidy(group));
  }

  /** The other Sogni programs a section can go to: Pulsekit's and those with sections (not `app`), A to Z. */
  public static List<String> programs(PromptVault vault, String app) {
    java.util.TreeMap<String, String> by = new java.util.TreeMap<String, String>();
    for (String p : ParamsClip.SOGNI) {
      String a = SogniSections.app(p);
      if (!a.equals("SogniChat") && !a.equals("SogniMusic")) by.put(a.toLowerCase(java.util.Locale.ROOT), a);
    }
    for (String a : vault.sogniSectionApps()) by.put(a.toLowerCase(java.util.Locale.ROOT), a);
    by.remove(app == null ? "" : app.toLowerCase(java.util.Locale.ROOT));
    return new ArrayList<String>(by.values());
  }

  /** What a section's drag carries (and a drop reads back): "pk-section:<id>". */
  public static String dragText(PromptVault.SogniSection s) {
    return "pk-section:" + s.id;
  }

  public static long dragged(String text) {
    if (text == null || !text.startsWith("pk-section:")) return -1;
    try {
      return Long.parseLong(text.substring(11).trim());
    } catch (NumberFormatException e) {
      return -1;
    }
  }
  /**
   * Older versions: a group's sections of the same answer (the same name: a rescan stored its avatar text again when it
   * was found differently), all but the newest of each. Sections with no name are left alone.
   */
  public static List<PromptVault.SogniSection> olderVersions(List<PromptVault.SogniSection> secs) {
    java.util.Map<String, PromptVault.SogniSection> newest = new java.util.HashMap<String, PromptVault.SogniSection>();
    for (PromptVault.SogniSection x : secs) {
      if (x.name == null || x.name.trim().isEmpty()) continue;
      String k = (x.group == null ? "" : x.group.trim().toLowerCase(java.util.Locale.ROOT)) + "\u0000" + x.name.trim().toLowerCase(java.util.Locale.ROOT);
      PromptVault.SogniSection have = newest.get(k);
      if (have == null || x.id > have.id) newest.put(k, x);
    }
    List<PromptVault.SogniSection> out = new java.util.ArrayList<PromptVault.SogniSection>();
    for (PromptVault.SogniSection x : secs) {
      if (x.name == null || x.name.trim().isEmpty()) continue;
      String k = (x.group == null ? "" : x.group.trim().toLowerCase(java.util.Locale.ROOT)) + "\u0000" + x.name.trim().toLowerCase(java.util.Locale.ROOT);
      if (newest.get(k) != x) out.add(x);
    }
    return out;
  }

  /** Remove duplicate entries: a group's sections whose prompt is the same as an earlier one's (case, spaces and quotes aside). */
  public static List<PromptVault.SogniSection> duplicates(List<PromptVault.SogniSection> secs) {
    List<PromptVault.SogniSection> out = new java.util.ArrayList<PromptVault.SogniSection>();
    java.util.Set<String> seen = new java.util.HashSet<String>();
    for (PromptVault.SogniSection x : secs) if (!seen.add(TextReady.plainOf(x))) out.add(x);
    return out;
  }

  /**
   * Rem. all dupl.: in every group, the sections whose prompt is the same as another's there (case, spaces and quotes
   * aside), all but the oldest (a recovery or a rescan saving the same answers again).
   */
  public static List<PromptVault.SogniSection> duplicatesInGroups(List<PromptVault.SogniSection> secs) {
    List<PromptVault.SogniSection> byAge = new java.util.ArrayList<PromptVault.SogniSection>(secs);
    java.util.Collections.sort(byAge, (a, b) -> Long.compare(a.id, b.id));
    List<PromptVault.SogniSection> out = new java.util.ArrayList<PromptVault.SogniSection>();
    java.util.Set<String> seen = new java.util.HashSet<String>();
    for (PromptVault.SogniSection x : byAge) {
      String k = (x.group == null ? "" : x.group.trim().toLowerCase(java.util.Locale.ROOT)) + "\u0000" + TextReady.plainOf(x);
      if (!seen.add(k)) out.add(x);
    }
    return out;
  }

  /** A file name of a section (its label and id), for a zip. */
  static String fileOf(PromptVault.SogniSection x) {
    String n = SogniSections.label(x).replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
    if (n.length() > 60) n = n.substring(0, 60);
    return n + "-" + x.id + ".txt";
  }

  public static final String NO_GROUP_FOLDER = "(no group)";

  /** Export: the sections (each group's in a folder of its name, the rest in "(no group)") as text files in one zip. */
  public static byte[] zip(List<PromptVault.SogniSection> secs) throws java.io.IOException {
    java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
    zipTo(secs, bytes);
    return bytes.toByteArray();
  }

  /** As zip(), written straight into `to` (a program's every group: not held in memory as one big array). `to` is closed. */
  public static void zipTo(List<PromptVault.SogniSection> secs, java.io.OutputStream to) throws java.io.IOException {
    java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new java.io.BufferedOutputStream(to, 65536));
    java.util.Set<String> names = new java.util.HashSet<String>();
    // (A group in one folder whatever the case of its name: "Brown hair" and an older "brown hair" are one group.)
    java.util.Map<String, String> spelled = new java.util.HashMap<String, String>();
    for (PromptVault.SogniSection x : secs) {
      String g0 = x.group == null ? "" : x.group.trim();
      if (!g0.isEmpty()) {
        String k = g0.toLowerCase(java.util.Locale.ROOT);
        if (spelled.containsKey(k)) g0 = spelled.get(k);
        else spelled.put(k, g0);
      }
      String g = g0.isEmpty() ? NO_GROUP_FOLDER : g0.replaceAll("[\\\\/:*?\"<>|]", "_");
      String entry = g + "/" + fileOf(x);
      if (!names.add(entry)) continue;
      z.putNextEntry(new java.util.zip.ZipEntry(entry));
      z.write(formOf(x).prompt.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      z.closeEntry();
    }
    z.close();
  }

  /** Import: a zip's text files as the program's sections, each into the group of its folder (none: no group); the same text there already: not again. {added, there}. */
  public static int[] unzip(PromptVault vault, String app, java.io.InputStream in) throws Exception {
    int[] out = new int[2];
    java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(in);
    for (java.util.zip.ZipEntry e = z.getNextEntry(); e != null; e = z.getNextEntry()) {
      if (e.isDirectory() || !e.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) continue;
      java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      for (int r; (r = z.read(buf)) > 0; ) b.write(buf, 0, r);
      String text = new String(b.toByteArray(), java.nio.charset.StandardCharsets.UTF_8).trim();
      if (text.isEmpty()) continue;
      String name = e.getName();
      int slash = name.lastIndexOf('/');
      String group = slash > 0 ? name.substring(name.lastIndexOf('/', slash - 1) + 1, slash) : null;
      if (NO_GROUP_FOLDER.equals(group)) group = null;
      String file = name.substring(slash + 1).replaceAll("-\\d+\\.txt$", "").replaceAll("\\.txt$", "").replace('_', ' ');
      String said = TextReady.toGroup(vault, app, file, text, group);
      if (said.startsWith("Sent")) out[0]++;
      else out[1]++;
    }
    return out;
  }
}
