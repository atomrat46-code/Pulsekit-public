package pulsekit;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Point;
import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * Section Collection (Browse sections' SC) on the desktop: the program's groups on the left (Add new
 * at the top; each with (n) and + to open its sections; right click or hold: Delete, Rename), the
 * sections in no group on the right (Add new section at the top right; each its text in a box, its name
 * above; right click or hold: Save, Delete, Move into group, Edit name). A section dragged onto a group
 * goes into it; on the left, a group's sections are dragged onto another group. Close at the bottom right.
 */
public final class SectionCollectionWindow {
  private final Component owner;
  private final String app;
  /** The LoRAs the Params have now (Add new section lists them first), or "". */
  private final String lorasNow;
  /** The program's other rows a section keeps (Aspect, Width, Height...), from its Params; may be none. */
  private final List<ProgramParams.Param> extras;
  final JDialog dialog;
  final JPanel left = new JPanel();
  final JPanel right = new JPanel();
  /** The groups open (+ pressed), by name in lower case. */
  final Set<String> open = new HashSet<String>();
  /** The group picked with a click on its name (Import sections from folder puts the sections in it); null: none. */
  String selected;
  /** The tests: Import's folder (else one picked), its group when none is selected (else asked), and what it said. */
  static java.io.File importDir;
  static String importGroup;
  static volatile String importSaid = "";
  /** The menu shown last (the tests). */
  JPopupMenu lastMenu;

  /** The window shown last, and the tests' answers: dialogs' texts in order (null: asked), yes/no. */
  static SectionCollectionWindow last;
  static java.util.Deque<String[]> answers;
  static Boolean sure;

  private SectionCollectionWindow(Component owner, String app, String lorasNow, List<ProgramParams.Param> ps) {
    this.owner = owner;
    this.app = app;
    this.extras = SectionCollection.extraRows(ps);
    this.lorasNow = lorasNow == null ? "" : lorasNow;
    java.awt.Window w = owner == null ? null : SwingUtilities.getWindowAncestor(owner);
    this.dialog = new JDialog(w, SectionCollection.TITLE + " · " + app, java.awt.Dialog.ModalityType.APPLICATION_MODAL);
    this.dialog.setName("section-collection");
    this.left.setLayout(new BoxLayout(this.left, BoxLayout.Y_AXIS));
    this.right.setLayout(new BoxLayout(this.right, BoxLayout.Y_AXIS));
    JButton addGroup = new JButton(SectionCollection.ADD_GROUP);
    addGroup.setName("sc-add-group");
    addGroup.addActionListener(e -> this.addGroup());
    JButton addSection = new JButton(SectionCollection.ADD_SECTION);
    addSection.setName("sc-add-section");
    addSection.addActionListener(e -> this.addSection());
    JButton importDirButton = new JButton(SectionCollection.IMPORT);
    importDirButton.setName("sc-import");
    importDirButton.addActionListener(e -> this.importFolder());
    JPanel leftTop = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
    leftTop.add(addGroup);
    leftTop.add(importDirButton);
    // The Action and Background tables: Rescan all (their entries in no group or Unsorted sorted by the tab's word lists).
    {
      JButton all = new JButton(SectionCollection.RESCAN_ALL);
      all.setName("sc-rescan-all");
      all.addActionListener(e -> this.rescanAll());
      leftTop.add(all);
    }
    JPanel rightTop = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 2));
    rightTop.add(addSection);
    // Search: the groups whose name has the words, and the groups with sections that have them (only those shown).
    final javax.swing.JTextField term = new javax.swing.JTextField(14);
    term.setName("sc-search-term");
    term.setToolTipText("A group or section with these words (* and ? as wildcards)");
    JButton go = new JButton("\uD83D\uDD0D");
    go.setName("sc-search");
    go.addActionListener(e -> {
      this.searchTerm = term.getText().trim();
      SectionCollection.rememberTerm(termsFile(), this.searchTerm);
      this.refresh();
    });
    term.addActionListener(e -> go.doClick());
    // ▾: the recent search terms to pick.
    JButton recent = new JButton("\u25be");
    recent.setName("sc-search-recent");
    recent.setToolTipText("Recent searches");
    recent.addActionListener(e -> {
      JPopupMenu pm = new JPopupMenu();
      for (final String r : SectionCollection.recentTerms(termsFile())) {
        JMenuItem it = new JMenuItem(r);
        it.addActionListener(x -> {
          term.setText(r);
          go.doClick();
        });
        pm.add(it);
      }
      if (pm.getComponentCount() == 0) pm.add(new JMenuItem("No searches yet")).setEnabled(false);
      pm.show(recent, 0, recent.getHeight());
    });
    JPanel find = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
    find.add(term);
    find.add(recent);
    find.add(go);
    // Where the search looks: groups' names and sections, groups' names only (light), or sections only.
    final JButton where = new JButton(SectionCollection.searchInLabel());
    where.setName("sc-search-in");
    where.addActionListener(e -> {
      JPopupMenu pm = new JPopupMenu();
      for (int k = 0; k < SectionCollection.SEARCH_IN.length; k++) {
        final int in = k;
        JMenuItem it = new JMenuItem(SectionCollection.SEARCH_IN[k]);
        it.setName("sc-search-in:" + k);
        it.addActionListener(x -> {
          SectionCollection.searchIn = in;
          where.setText(SectionCollection.searchInLabel());
          if (!this.searchTerm.isEmpty()) this.refresh();
        });
        pm.add(it);
      }
      pm.show(where, 0, where.getHeight());
    });
    find.add(where);
    JPanel tops = new JPanel(new BorderLayout());
    tops.add(leftTop, BorderLayout.NORTH);
    tops.add(find, BorderLayout.SOUTH);
    JPanel leftSide = new JPanel(new BorderLayout());
    leftSide.add(tops, BorderLayout.NORTH);
    JPanel leftHold = new JPanel(new BorderLayout());
    leftHold.add(this.left, BorderLayout.NORTH);
    leftSide.add(new JScrollPane(leftHold), BorderLayout.CENTER);
    JPanel rightSide = new JPanel(new BorderLayout());
    rightSide.add(rightTop, BorderLayout.NORTH);
    JPanel rightHold = new JPanel(new BorderLayout());
    rightHold.add(this.right, BorderLayout.NORTH);
    rightSide.add(new JScrollPane(rightHold), BorderLayout.CENTER);
    JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftSide, rightSide);
    split.setResizeWeight(0.35);
    split.setDividerLocation(300);
    JButton close = new JButton(SectionCollection.CLOSE);
    close.setName("sc-close");
    close.addActionListener(e -> this.dialog.dispose());
    JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
    bottom.add(close);
    // Extract all, Keep newest, Rem. all dupl.: every group of the program at once (as the phone's Program Section Collections).
    JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
    JButton extract = new JButton(EXTRACT);
    extract.setName("sc-extract");
    extract.addActionListener(e -> this.extractAll());
    JButton older = new JButton(OLDER);
    older.setName("sc-older");
    older.addActionListener(e -> this.keepNewest());
    JButton dupl = new JButton(DUPL);
    dupl.setName("sc-dupl");
    dupl.addActionListener(e -> this.removeDuplicates());
    tools.add(extract);
    tools.add(older);
    tools.add(dupl);
    JPanel content = new JPanel(new BorderLayout());
    content.add(tools, BorderLayout.NORTH);
    content.add(split, BorderLayout.CENTER);
    content.add(bottom, BorderLayout.SOUTH);
    this.dialog.setContentPane(content);
    this.dialog.setSize(new Dimension(900, 600));
    this.dialog.setLocationRelativeTo(owner);
    this.refresh();
  }

  /** Shows the program's Section Collection (until Close). */
  public static void show(Component owner, String app) {
    show(owner, app, "");
  }

  /** Shows it with the LoRAs the Params have now (Add new section's list has them first). */
  public static void show(Component owner, String app, String lorasNow) {
    show(owner, app, lorasNow, null);
  }

  /** Shows it with the Params' LoRAs now and the program's rows (Add new section and Edit data have its other rows). */
  public static void show(Component owner, String app, String lorasNow, List<ProgramParams.Param> ps) {
    SectionCollectionWindow sc = new SectionCollectionWindow(owner, app, lorasNow, ps);
    last = sc;
    sc.dialog.setVisible(true);
  }

  PromptVault vault() throws Exception {
    return PromptDb.vault();
  }

  /**
   * Import sections from folder: a folder picked; its .txt and .prompt files (asked first) added as new
   * sections into the selected group, or the one asked for when none is selected.
   */
  void importFolder() {
    java.io.File dir = importDir;
    if (dir == null) {
      javax.swing.JFileChooser ch = new javax.swing.JFileChooser();
      ch.setFileSelectionMode(javax.swing.JFileChooser.DIRECTORIES_ONLY);
      ch.setDialogTitle(SectionCollection.IMPORT);
      if (ch.showOpenDialog(this.dialog) != javax.swing.JFileChooser.APPROVE_OPTION) return;
      dir = ch.getSelectedFile();
    }
    List<java.io.File> files = SectionCollection.importFiles(dir);
    if (files.isEmpty()) {
      importSaid = "No .txt or .prompt files in " + dir.getName();
      this.say(importSaid);
      return;
    }
    try {
      String group = this.selected;
      if (group == null) {
        List<String> picks = SectionCollection.groupPicks(this.vault(), this.app);
        Object got = importGroup != null ? importGroup
            : JOptionPane.showInputDialog(this.dialog, SectionCollection.IMPORT_GROUP_ASK, SectionCollection.IMPORT, JOptionPane.QUESTION_MESSAGE, null,
                picks.toArray(), picks.get(0));
        if (got == null) return;
        group = String.valueOf(got);
      }
      if (!this.confirm(SectionCollection.importAsk(files.size(), dir.getName(), this.app, group), SectionCollection.IMPORT)) return;
      java.util.Map<String, byte[]> read = new java.util.LinkedHashMap<String, byte[]>();
      for (java.io.File f : files) read.put(f.getName(), java.nio.file.Files.readAllBytes(f.toPath()));
      int[] r = SectionCollection.importAll(this.vault(), this.app, read, group);
      if (!SectionCollection.NO_GROUP_PICK.equals(group)) this.open.add(group.toLowerCase(java.util.Locale.ROOT));
      this.refresh();
      importSaid = SectionCollection.imported(r, group);
      this.say(importSaid);
    } catch (Exception ex) {
      importSaid = "Could not import the sections: " + ex.getMessage();
      this.say(importSaid);
    }
  }

  static final String EXTRACT = "Extract all", OLDER = "Keep newest", DUPL = "Rem. all dupl.";
  static final String EACH_ZIP = "A zip for each group", ONE_ZIP = "All groups in one zip";
  /** The scenarios' answers: Extract all's folder and choice (true: one zip); what the tools said last. */
  static volatile File extractDir;
  static volatile Boolean extractOne;
  static volatile String toolSaid = "";

  /** Extract all: every group of the program zipped, a zip for each or all in one (a folder for each group inside), into a folder picked. */
  void extractAll() {
    Boolean one = extractOne;
    if (one == null) {
      Object[] opts = {EACH_ZIP, ONE_ZIP, "Cancel"};
      int a = JOptionPane.showOptionDialog(this.dialog, "Every group of " + this.app + " is zipped (its sections, as a group's Export makes them).", EXTRACT + " \u00b7 " + this.app,
          JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opts, opts[0]);
      if (a != 0 && a != 1) return;
      one = a == 1;
    }
    File dir = extractDir;
    if (dir == null) {
      javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
      fc.setFileSelectionMode(javax.swing.JFileChooser.DIRECTORIES_ONLY);
      fc.setDialogTitle(EXTRACT + ": the folder the zips go into");
      if (fc.showSaveDialog(this.dialog) != javax.swing.JFileChooser.APPROVE_OPTION) return;
      dir = fc.getSelectedFile();
    }
    dir.mkdirs();
    try {
      List<PromptVault.SogniSection> all = this.vault().sogniSections(this.app);
      List<PromptVault.SogniSection> grouped = new java.util.ArrayList<PromptVault.SogniSection>();
      for (PromptVault.SogniSection x : all) if (x.group != null && !x.group.trim().isEmpty()) grouped.add(x);
      int groups = SogniSections.groupNames(all).size();
      if (grouped.isEmpty()) toolSaid = this.app + " has no groups";
      else if (one) {
        File to = new File(dir, this.app.replaceAll("[\\\\/:*?\"<>|\\s]+", "_") + "-all-groups-sections.zip");
        // (Written straight into the file, as the phone's: a big program's zip is not held in memory as one array.)
        try (java.io.OutputStream zo = new java.io.BufferedOutputStream(new java.io.FileOutputStream(to), 1 << 16)) {
          SectionCollection.zipTo(grouped, zo);
        }
        toolSaid = "Done: " + groups + " groups (" + grouped.size() + " sections) in one zip, " + (to.length() / 1024) + " KB: " + to.getPath();
      } else {
        java.util.Map<String, List<PromptVault.SogniSection>> by = new java.util.LinkedHashMap<String, List<PromptVault.SogniSection>>();
        for (PromptVault.SogniSection x : grouped) {
          String k = x.group.trim().toLowerCase(java.util.Locale.ROOT);
          if (!by.containsKey(k)) by.put(k, new java.util.ArrayList<PromptVault.SogniSection>());
          by.get(k).add(x);
        }
        for (List<PromptVault.SogniSection> g : by.values()) {
          String file = (this.app + "-" + g.get(0).group.trim()).replaceAll("[\\\\/:*?\"<>|\\s]+", "_") + "-sections.zip";
          java.nio.file.Files.write(new File(dir, file).toPath(), SectionCollection.zip(g));
        }
        toolSaid = "Done: " + by.size() + (by.size() == 1 ? " group" : " groups") + " (" + grouped.size() + " sections) zipped into " + dir.getPath();
      }
    } catch (Exception ex) {
      toolSaid = "Stopped: " + ex.getMessage();
    }
    this.say(toolSaid);
  }

  /** Keep newest: every group's older versions of its answers (a rescan stored them again), deleted when asked. */
  void keepNewest() {
    this.deleteAsked(true);
  }

  /** Rem. all dupl.: every group's sections with the same prompt as an older one there, deleted when asked (the oldest kept). */
  void removeDuplicates() {
    this.deleteAsked(false);
  }

  void deleteAsked(boolean olderVersions) {
    try {
      PromptVault v = this.vault();
      List<PromptVault.SogniSection> gone = olderVersions ? SectionCollection.olderVersions(v.sogniSections(this.app)) : SectionCollection.duplicatesInGroups(v.sogniSections(this.app));
      java.util.Set<String> groups = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
      for (PromptVault.SogniSection x : gone) groups.add(x.group == null ? "" : x.group);
      if (gone.isEmpty()) {
        toolSaid = this.app + (olderVersions ? ": one version of each answer in every group already" : ": no duplicates in its groups");
        this.say(toolSaid);
        return;
      }
      String what = gone.size() + (olderVersions ? (gone.size() == 1 ? " older version" : " older versions") : (gone.size() == 1 ? " duplicate" : " duplicates"));
      if (!this.confirm(what + " in " + groups.size() + (groups.size() == 1 ? " group" : " groups") + ". Delete them?", olderVersions ? OLDER : DUPL)) return;
      java.util.List<Long> ids = new java.util.ArrayList<Long>();
      for (PromptVault.SogniSection x : gone) ids.add(x.id);
      int n = v.deleteSogniSections(ids);
      toolSaid = this.app + ": " + n + (olderVersions ? (n == 1 ? " older version" : " older versions") : (n == 1 ? " duplicate" : " duplicates")) + " deleted from " + groups.size() + (groups.size() == 1 ? " group" : " groups");
      this.say(toolSaid);
      this.refresh();
    } catch (Exception ex) {
      toolSaid = "Could not read the groups: " + ex.getMessage();
      this.say(toolSaid);
    }
  }

  /** The program Sections opened last (opened with it next time). */
  static File lastProgramFile() {
    return new File(new File(System.getProperty("user.home", "."), ".pulsekit"), "collections-program.txt");
  }

  /** Sections (as the phone's Program Section Collections): a program with sections (the one used last first), then its collection. */
  static void pickAndShow(Component owner, String answer) {
    java.util.List<String> apps = new java.util.ArrayList<String>();
    try {
      for (String a : PromptDb.vault().sogniSectionApps()) if (!SectionCollection.isTable(a)) apps.add(a);
    } catch (Exception ignored) {
      // none
    }
    if (apps.isEmpty()) {
      JOptionPane.showMessageDialog(owner, "No program has sections yet.");
      return;
    }
    String last = null;
    try {
      last = new String(java.nio.file.Files.readAllBytes(lastProgramFile().toPath()), java.nio.charset.StandardCharsets.UTF_8).trim();
    } catch (Exception ignored) {
      // none yet
    }
    if (last != null && apps.contains(last)) {
      apps.remove(last);
      apps.add(0, last);
    }
    Object got = answer != null ? answer : JOptionPane.showInputDialog(owner, "Program", SectionCollection.PROGRAM_COLLECTIONS, JOptionPane.QUESTION_MESSAGE, null, apps.toArray(), apps.get(0));
    if (got == null) return;
    try {
      lastProgramFile().getParentFile().mkdirs();
      java.nio.file.Files.write(lastProgramFile().toPath(), got.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // not kept
    }
    show(owner, got.toString());
  }

  void say(String text) {
    if (answers == null) JOptionPane.showMessageDialog(this.dialog, text, SectionCollection.TITLE, JOptionPane.PLAIN_MESSAGE);
  }

  /** The two-field dialog (group or section, Edit name): the texts, or null when cancelled. */
  String[] ask(String title, String first, String firstNow, String second, String secondNow, boolean longSecond, String ok, String cancel) {
    if (answers != null) return answers.poll();
    JTextField a = new JTextField(firstNow, 28);
    JTextArea b = new JTextArea(secondNow, longSecond ? 6 : 3, 40);
    b.setLineWrap(true);
    b.setWrapStyleWord(true);
    TextMenu.attach(a);
    JPanel p = new JPanel();
    p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
    p.add(new JLabel(first));
    p.add(a);
    p.add(Box.createVerticalStrut(6));
    p.add(new JLabel(second));
    p.add(new JScrollPane(b));
    Object[] options = {ok, cancel};
    int ans = JOptionPane.showOptionDialog(this.dialog, p, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
    return ans == 0 ? new String[] {a.getText(), b.getText()} : null;
  }

  boolean confirm(String text, String title) {
    if (sure != null) return sure;
    return JOptionPane.showConfirmDialog(this.dialog, text, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION;
  }

  void addGroup() {
    String[] got = this.ask(SectionCollection.ADD_GROUP, SectionCollection.GROUP_NAME, "", SectionCollection.DESCRIPTION, "", false, "OK", "Cancel");
    if (got == null) return;
    try {
      String bad = SectionCollection.addGroup(this.vault(), this.app, got[0], got[1]);
      if (bad != null) this.say(bad);
    } catch (Exception ex) {
      this.say("Could not add the group: " + ex.getMessage());
    }
    this.refresh();
  }

  /** The tests' form: what OK gives for the form shown (null: Cancel). */
  static java.util.function.UnaryOperator<SectionCollection.Form> formAnswer;

  /**
   * The section form (Add new section, Edit data, the Params' Save as new): name, description, prompt,
   * LoRAs (a list), group (a list) and the program's other rows. The form as OK left it, or null.
   */
  static SectionCollection.Form form(Component at, String title, SectionCollection.Form init, List<String> loras, List<String> groups, List<ProgramParams.Param> extras) {
    if (formAnswer != null) return formAnswer.apply(init);
    JTextField name = new JTextField(init.name, 28);
    TextMenu.attach(name);
    JTextArea note = new JTextArea(init.note, 2, 40);
    note.setLineWrap(true);
    note.setWrapStyleWord(true);
    JTextArea prompt = new JTextArea(init.prompt, 5, 40);
    prompt.setLineWrap(true);
    prompt.setWrapStyleWord(true);
    javax.swing.JComboBox<String> lp = new javax.swing.JComboBox<String>(loras.toArray(new String[0]));
    lp.setName("sc-new-loras");
    lp.setSelectedItem(loras.contains(init.loras) ? init.loras : loras.get(0));
    javax.swing.JComboBox<String> gp = new javax.swing.JComboBox<String>(groups.toArray(new String[0]));
    gp.setName("sc-new-group");
    gp.setSelectedItem(groups.contains(init.group) ? init.group : groups.get(0));
    JPanel p = new JPanel();
    p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
    java.util.List<Object[]> rows = new java.util.ArrayList<Object[]>();
    rows.add(new Object[] {SectionCollection.SECTION_NAME, name});
    rows.add(new Object[] {SectionCollection.DESCRIPTION, new JScrollPane(note)});
    rows.add(new Object[] {SectionCollection.PROMPT, new JScrollPane(prompt)});
    rows.add(new Object[] {SectionCollection.LORAS, lp});
    rows.add(new Object[] {SectionCollection.GROUP, gp});
    // The program's other rows (and any other entry the section has): a field each.
    java.util.LinkedHashMap<String, JTextField> other = new java.util.LinkedHashMap<String, JTextField>();
    java.util.LinkedHashMap<String, String> labels = new java.util.LinkedHashMap<String, String>();
    for (ProgramParams.Param x : SectionCollection.extraRows(extras)) labels.put(x.token, SectionCollection.rowLabel(x));
    for (java.util.Map.Entry<String, String> e : labels.entrySet()) {
      JTextField f = new JTextField(init.extra.containsKey(e.getKey()) ? init.extra.get(e.getKey()) : "", 20);
      f.setName("sc-new-row:" + e.getKey());
      TextMenu.attach(f);
      other.put(e.getKey(), f);
      rows.add(new Object[] {e.getValue(), f});
    }
    for (Object[] row : rows) {
      JLabel l = new JLabel((String) row[0]);
      l.setAlignmentX(0f);
      ((javax.swing.JComponent) row[1]).setAlignmentX(0f);
      p.add(l);
      p.add((Component) row[1]);
      p.add(Box.createVerticalStrut(6));
    }
    JScrollPane sp = new JScrollPane(p);
    sp.setPreferredSize(new Dimension(520, Math.min(620, p.getPreferredSize().height + 20)));
    boolean edit = SectionCollection.EDIT_NAME.equals(title);
    // Edit data: Save, Save as (a new section, the one edited kept) and Exit.
    Object[] options = edit ? new Object[] {SectionCollection.SAVE, SectionCollection.SAVE_AS, SectionCollection.EXIT} : new Object[] {"OK", "Cancel"};
    int ans = JOptionPane.showOptionDialog(at, sp, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
    if (ans != 0 && !(edit && ans == 1)) return null;
    SectionCollection.Form f = new SectionCollection.Form();
    f.asNew = edit && ans == 1;
    f.name = name.getText();
    f.note = note.getText();
    f.prompt = prompt.getText();
    f.loras = (String) lp.getSelectedItem();
    f.group = (String) gp.getSelectedItem();
    f.extra.putAll(init.extra);
    for (java.util.Map.Entry<String, JTextField> e : other.entrySet()) f.extra.put(e.getKey(), e.getValue().getText());
    return f;
  }

  /** Add new section: the form, empty (the Params' LoRAs listed first). */
  void addSection() {
    addSection(null);
  }

  /** Add new section, its group picked already (a group's menu: that group; null: none). */
  void addSection(String group) {
    List<String> loras, groups;
    try {
      loras = SectionCollection.recentLoras(this.vault(), this.app, this.lorasNow);
      groups = SectionCollection.groupPicks(this.vault(), this.app);
    } catch (Exception ex) {
      this.say("Could not read the sections: " + ex.getMessage());
      return;
    }
    this.lastLoras = loras;
    this.lastGroups = groups;
    SectionCollection.Form f;
    if (answers != null && formAnswer == null) {
      String[] got = answers.poll();
      if (got == null) return;
      f = new SectionCollection.Form();
      f.name = got[0];
      f.note = got[1];
      f.prompt = got[2];
      f.loras = got[3];
      f.group = got[4];
    } else {
      SectionCollection.Form init = new SectionCollection.Form();
      if (group != null) init.group = group;
      f = form(this.dialog, SectionCollection.ADD_SECTION, init, loras, groups, this.extras);
    }
    if (f == null) return;
    try {
      String bad = SectionCollection.add(this.vault(), this.app, f);
      if (bad != null) this.say(bad);
    } catch (Exception ex) {
      this.say("Could not add the section: " + ex.getMessage());
    }
    this.refresh();
  }

  /** Edit data: the section's form, every field (its rows too). */
  void editData(PromptVault.SogniSection s) {
    SectionCollection.Form init = SectionCollection.formOf(s);
    SectionCollection.Form f;
    try {
      if (answers != null && formAnswer == null) {
        String[] got = answers.poll();
        if (got == null) return;
        f = init;
        f.name = got[0];
        f.note = got[1];
      } else f = form(this.dialog, SectionCollection.EDIT_NAME, init, SectionCollection.lorasFor(this.vault(), this.app, this.lorasNow, init),
          SectionCollection.groupPicks(this.vault(), this.app), this.extras);
      if (f == null) return;
      String bad = f.asNew ? SectionCollection.saveAs(this.vault(), s, f) : SectionCollection.update(this.vault(), s, f);
      if (bad != null) this.say(bad);
    } catch (Exception ex) {
      this.say("Could not save the section: " + ex.getMessage());
    }
    this.refresh();
  }

  /** Add new section's lists shown last (the tests). */
  List<String> lastLoras, lastGroups;

  /** Both sides drawn again from the library. */
  /** The search typed ("" none), and the groups it found by their sections (shown open). */
  String searchTerm = "";
  final java.util.Set<String> searchOpen = new java.util.HashSet<String>();

  @SuppressWarnings("unchecked")
  void refresh() {
    this.left.removeAll();
    this.right.removeAll();
    List<SectionCollection.Group> groups;
    List<PromptVault.SogniSection> loose;
    try {
      groups = SectionCollection.groups(this.vault(), this.app);
      loose = SectionCollection.loose(this.vault(), this.app);
    } catch (Exception ex) {
      this.left.add(new JLabel("Could not read the sections: " + ex.getMessage()));
      this.left.revalidate();
      return;
    }
    this.searchOpen.clear();
    if (!this.searchTerm.isEmpty()) {
      // (The term and the sections as they were: the last search's results again, nothing searched.)
      PromptVault sv;
      try {
        sv = this.vault();
      } catch (Exception ex) {
        sv = null;
      }
      final int in = SectionCollection.searchIn;
      final String key = SectionCollection.searchKey(this.app, this.searchTerm);
      Object[] kept = SectionCollection.lastSearch;
      if (sv != null && kept != null && key.equals(kept[0]) && kept[1] == sv && ((Integer) kept[2]).intValue() == sv.edits) {
        groups = (List<SectionCollection.Group>) kept[3];
        loose = (List<PromptVault.SogniSection>) kept[4];
        this.searchOpen.addAll((java.util.Set<String>) kept[5]);
      } else {
        groups = SectionCollection.search(groups, this.searchTerm, this.searchOpen, in);
        loose = SectionCollection.search(loose, this.searchTerm, in);
        if (sv != null) SectionCollection.lastSearch = new Object[] {key, sv, Integer.valueOf(sv.edits), groups, loose, new java.util.HashSet<String>(this.searchOpen)};
      }
      int secs = 0;
      for (SectionCollection.Group g : groups) secs += g.sections.size();
      JLabel found = new JLabel(SectionCollection.searchSaid(this.searchTerm, groups.size(), secs, loose.size()));
      found.setName("sc-search-said");
      this.left.add(found);
    }
    if (groups.isEmpty()) this.left.add(new JLabel(this.searchTerm.isEmpty() ? SectionCollection.NO_GROUPS : "No group found"));
    for (SectionCollection.Group g : groups) this.left.add(this.groupRow(g));
    if (loose.isEmpty()) this.right.add(new JLabel(SectionCollection.NO_SECTIONS));
    for (PromptVault.SogniSection s : loose) this.right.add(this.sectionBox(s));
    this.left.revalidate();
    this.left.repaint();
    this.right.revalidate();
    this.right.repaint();
  }

  JPanel groupRow(final SectionCollection.Group g) {
    JPanel row = new JPanel();
    row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
    row.setAlignmentX(0f);
    row.setName("sc-group:" + g.name);
    JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 1));
    head.setName("sc-group:" + g.name);
    head.setAlignmentX(0f);
    final boolean picked = g.name.equalsIgnoreCase(this.selected);
    JLabel name = new JLabel((picked ? "\u25b8 " : "") + SectionCollection.groupLabel(g));
    name.setName("sc-group:" + g.name);
    name.setFont(name.getFont().deriveFont(Font.BOLD));
    if (picked) {
      name.setOpaque(true);
      name.setBackground(javax.swing.UIManager.getColor("List.selectionBackground"));
      name.setForeground(javax.swing.UIManager.getColor("List.selectionForeground"));
    }
    // A click on the name selects the group (again: none); Import sections from folder puts its sections there.
    name.addMouseListener(new java.awt.event.MouseAdapter() {
      @Override
      public void mouseClicked(java.awt.event.MouseEvent e) {
        if (!SwingUtilities.isLeftMouseButton(e)) return;
        SectionCollectionWindow.this.selected = picked ? null : g.name;
        SectionCollectionWindow.this.refresh();
      }
    });
    name.setToolTipText(g.note.isEmpty() ? SectionCollection.DROP_TIP : g.note);
    head.add(name);
    final boolean isOpen = this.open.contains(g.name.toLowerCase(java.util.Locale.ROOT)) != this.searchOpen.contains(g.name.toLowerCase(java.util.Locale.ROOT));
    if (!g.sections.isEmpty()) {
      JButton plus = new JButton(isOpen ? SectionCollection.SHUT : SectionCollection.OPEN);
      plus.setName("sc-open:" + g.name);
      plus.setMargin(new java.awt.Insets(0, 6, 0, 6));
      plus.addActionListener(e -> {
        String k = g.name.toLowerCase(java.util.Locale.ROOT);
        if (!this.open.remove(k)) this.open.add(k);
        this.refresh();
      });
      head.add(plus);
    }
    row.add(head);
    if (!g.note.isEmpty()) {
      JLabel note = new JLabel(g.note);
      note.setFont(note.getFont().deriveFont(Font.ITALIC, note.getFont().getSize2D() - 1f));
      note.setBorder(BorderFactory.createEmptyBorder(0, 8, 2, 0));
      note.setAlignmentX(0f);
      row.add(note);
    }
    onMenu(name, () -> this.groupMenu(g));
    onMenu(head, () -> this.groupMenu(g));
    if (isOpen) {
      for (final PromptVault.SogniSection s : g.sections) {
        JLabel one = new JLabel(SectionCollection.shortLabel(s));
        one.setName("sc-in:" + s.id);
        one.setBorder(BorderFactory.createEmptyBorder(1, 22, 1, 4));
        one.setAlignmentX(0f);
        one.setToolTipText(s.text);
        this.dragsOnto(one, s);
        onMenu(one, () -> this.sectionMenu(s, null));
        // A click: the section shown fully (its row may be cut short).
        one.setToolTipText(SectionCollection.FULL_TIP);
        one.addMouseListener(new java.awt.event.MouseAdapter() {
          @Override
          public void mouseClicked(java.awt.event.MouseEvent e) {
            if (SwingUtilities.isLeftMouseButton(e)) SectionCollectionWindow.this.showFull(s, g.sections);
          }
        });
        row.add(one);
      }
    }
    row.add(Box.createVerticalStrut(4));
    return row;
  }

  JPanel sectionBox(final PromptVault.SogniSection s) {
    JPanel box = new JPanel(new BorderLayout(0, 2));
    box.setName("sc-section:" + s.id);
    box.setBorder(BorderFactory.createEmptyBorder(4, 4, 6, 4));
    box.setAlignmentX(0f);
    JLabel head = new JLabel(SectionCollection.heading(s).isEmpty() ? "☰" : "☰ " + SectionCollection.heading(s));
    head.setName("sc-head:" + s.id);
    head.setFont(head.getFont().deriveFont(Font.BOLD));
    head.setToolTipText(SectionCollection.DROP_TIP + (s.note == null || s.note.isEmpty() ? "" : " · " + s.note));
    final JTextArea text = new JTextArea(s.text == null ? "" : s.text.trim(), 3, 40);
    text.setName("sc-text:" + s.id);
    text.setLineWrap(true);
    text.setWrapStyleWord(true);
    box.add(head, BorderLayout.NORTH);
    box.add(new JScrollPane(text), BorderLayout.CENTER);
    box.setMaximumSize(new Dimension(Integer.MAX_VALUE, box.getPreferredSize().height + 40));
    this.dragsOnto(head, s);
    onMenu(head, () -> this.sectionMenu(s, text));
    onMenu(text, () -> this.sectionMenu(s, text));
    return box;
  }

  /** The full view shown last (the tests). */
  String lastFull;

  /** A section shown fully: its name, description, when it was saved and its entries. */
  void showFull(PromptVault.SogniSection s) {
    this.showFull(s, null);
  }

  /** A section shown fully, ◀ ▶ to the one before and after it in `list` (null: none). */
  void showFull(PromptVault.SogniSection s, List<PromptVault.SogniSection> list) {
    this.lastFull = SogniSections.full(s);
    if (answers != null) return;
    JTextArea t = new JTextArea(this.lastFull, Math.min(16, this.lastFull.split("\n").length + 1), 50);
    t.setEditable(false);
    t.setLineWrap(true);
    t.setWrapStyleWord(true);
    // Its move buttons: into another group, or into SogniChat's Action or Background table.
    int at = -1;
    if (list != null) for (int i = 0; i < list.size(); i++) if (list.get(i).id == s.id) at = i;
    boolean nav = at >= 0 && list.size() > 1;
    // (The page's own targets: a program's to Actions and Backgrounds, a table's to Avatar and the other table.)
    final int[] tg = SectionCollection.targets(this.app);
    Object[] options = nav ? new Object[] {"\u23ee", "\u25c0", "\u25b6", "\u23ed", SectionCollection.FULL_MOVE, SectionCollection.fullLabel(tg[0]), SectionCollection.fullLabel(tg[1]), SectionCollection.FULL_KEEP, SectionCollection.FULL_DELETE, SectionCollection.FULL_EDIT, SectionCollection.CLOSE}
        : new Object[] {SectionCollection.FULL_MOVE, SectionCollection.fullLabel(tg[0]), SectionCollection.fullLabel(tg[1]), SectionCollection.FULL_KEEP, SectionCollection.FULL_DELETE, SectionCollection.FULL_EDIT, SectionCollection.CLOSE};
    String title = SogniSections.label(s) + (nav ? " (" + (at + 1) + "/" + list.size() + ")" : "");
    int pick = JOptionPane.showOptionDialog(this.dialog, new JScrollPane(t), title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[options.length - 1]);
    if (nav) {
      if (pick >= 0 && pick <= 3) {
        int to = pick == 0 ? 0 : pick == 3 ? list.size() - 1 : at + (pick == 1 ? -1 : 1);
        if (to >= 0 && to < list.size()) this.showFull(list.get(to), list);
        else this.showFull(s, list);
        return;
      }
      pick -= 4;
    }
    if (pick == 5) {
      // Edit: the prompt in a box; Save keeps it, the section shown again.
      JTextArea area = new JTextArea(SectionCollection.formOf(s).prompt, 10, 50);
      area.setLineWrap(true);
      area.setWrapStyleWord(true);
      if (JOptionPane.showConfirmDialog(this.dialog, new JScrollPane(area), SectionCollection.FULL_EDIT, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
        try {
          lastSaid = SectionCollection.savePrompt(this.vault(), s, area.getText());
        } catch (Exception ex) {
          lastSaid = "Could not save: " + ex.getMessage();
        }
        this.say(lastSaid);
        this.refresh();
      }
      this.showFull(s, list);
      return;
    }
    if (pick == 3) {
      // Keep selected: only the text selected stays; shown again.
      try {
        lastSaid = SectionCollection.keepSelected(this.vault(), s, t.getSelectedText());
      } catch (Exception ex) {
        lastSaid = "Could not keep it: " + ex.getMessage();
      }
      this.say(lastSaid);
      this.refresh();
      this.showFull(s, list);
      return;
    }
    if (pick == 4) {
      if (!this.confirm(SectionCollection.deleteAsk(s), SectionCollection.DELETE)) {
        this.showFull(s, list);
        return;
      }
      try {
        this.vault().deleteSogniSection(s.id);
      } catch (Exception ex) {
        this.say("Could not delete the section: " + ex.getMessage());
      }
      this.refresh();
      if (nav) {
        List<PromptVault.SogniSection> rest = new java.util.ArrayList<PromptVault.SogniSection>(list);
        rest.remove(at);
        this.showFull(rest.get(Math.min(at, rest.size() - 1)), rest);
      }
      return;
    }
    if (pick == 0) this.pickGroup(s);
    else if (pick == 1 || pick == 2) {
      boolean moved = this.toPart(s, pick == 1 ? tg[0] : tg[1]);
      // (The next one shown: going through a group one by one; the group's question cancelled: this one again.)
      if (!moved) this.showFull(s, list);
      else if (nav) {
        List<PromptVault.SogniSection> rest = new java.util.ArrayList<PromptVault.SogniSection>(list);
        rest.remove(at);
        this.showFull(rest.get(Math.min(at, rest.size() - 1)), rest);
      }
    }
  }

  /** Move into group from the full view: the program's other groups to pick from (and out of its group). */
  void pickGroup(PromptVault.SogniSection s) {
    List<String> names = new java.util.ArrayList<String>();
    try {
      for (PromptVault.SectionGroup g : this.vault().sectionGroups(this.app)) if (!SectionCollection.same(g.name, s.group)) names.add(g.name);
    } catch (Exception ignored) {
      // none listed
    }
    if (s.group != null && !s.group.trim().isEmpty()) names.add(SectionCollection.OUT_OF_GROUP);
    if (names.isEmpty()) {
      this.say(SectionCollection.NO_GROUPS);
      return;
    }
    Object got = JOptionPane.showInputDialog(this.dialog, SectionCollection.MOVE, SectionCollection.MOVE, JOptionPane.PLAIN_MESSAGE, null, names.toArray(), names.get(0));
    if (got != null) this.moveTo(s, SectionCollection.OUT_OF_GROUP.equals(got) ? "" : got.toString());
  }

  /** Move to Actions / Backgrounds: the section's text into SogniChat's table, the section deleted. */
  /** → Actions / → Backgrounds' group (the tests): a choice's text; null asks. */
  static String partGroup;

  /** The table's group asked first (by the word lists, none, or one of its groups); false when cancelled. */
  boolean toPart(PromptVault.SogniSection s, int kind) {
    try {
      PromptVault v = this.vault();
      List<String> groups = new java.util.ArrayList<String>();
      groups.add(SectionCollection.TO_AUTO);
      groups.add(SectionCollection.TO_NO_GROUP);
      groups.addAll(SectionCollection.targetGroups(v, kind));
      Object got = partGroup != null ? partGroup : JOptionPane.showInputDialog(this.dialog, "Into which group?", SectionCollection.toLabel(kind),
          JOptionPane.PLAIN_MESSAGE, null, groups.toArray(), groups.get(0));
      if (got == null) return false;
      lastSaid = SectionCollection.moveTo(v, s, kind, SectionCollection.TO_NO_GROUP.equals(got) ? null : got.toString());
    } catch (Exception ex) {
      lastSaid = "Could not move: " + ex.getMessage();
    }
    this.say(lastSaid);
    this.refresh();
    return true;
  }

  /** The moved ones out of the Search's list. */
  void removeMoved(javax.swing.DefaultListModel<String> model, List<PromptVault.SogniSection> hits, int[] at) {
    for (int k = at.length - 1; k >= 0; k--) {
      if (at[k] < hits.size()) hits.remove(at[k]);
      if (at[k] < model.size()) model.remove(at[k]);
    }
  }

  /** The recent search terms' file. */
  static File termsFile() {
    return new File(lastProgramFile().getParentFile(), "search-terms.txt");
  }

  /** A group's Search's term (the tests); null asks. */
  static String groupTerm;
  /** What a group's Search found last (the tests). */
  static List<PromptVault.SogniSection> groupFound;

  /** A group's Search: a term (the recent ones to pick), then the group's texts with it listed; a double click shows one fully (◀ ▶ through those found). */
  void groupSearch(String group) {
    String t = groupTerm;
    if (t == null) {
      javax.swing.JComboBox<String> box = new javax.swing.JComboBox<String>(SectionCollection.recentTerms(termsFile()).toArray(new String[0]));
      box.setEditable(true);
      box.setSelectedItem("");
      if (JOptionPane.showConfirmDialog(this.dialog, box, SectionCollection.GROUP_SEARCH + ": " + group, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
      Object o = box.getEditor().getItem();
      t = o == null ? "" : o.toString().trim();
    }
    SectionCollection.rememberTerm(termsFile(), t);
    List<PromptVault.SogniSection> all;
    try {
      all = SectionCollection.inGroup(this.vault(), this.app, group);
    } catch (Exception ex) {
      this.say("Could not read the sections: " + ex.getMessage());
      return;
    }
    final List<PromptVault.SogniSection> hits = SectionCollection.search(all, t);
    groupFound = hits;
    lastSaid = hits.size() + " of " + all.size() + " in " + group + (t.isEmpty() ? "" : " with \"" + t + "\"");
    if (answers != null) return;
    javax.swing.DefaultListModel<String> model = new javax.swing.DefaultListModel<String>();
    for (PromptVault.SogniSection x : hits) model.addElement(SectionCollection.shortLabel(x));
    final javax.swing.JList<String> list = new javax.swing.JList<String>(model);
    list.addMouseListener(new java.awt.event.MouseAdapter() {
      @Override
      public void mouseClicked(java.awt.event.MouseEvent e) {
        int at = list.locationToIndex(e.getPoint());
        if (e.getClickCount() == 2 && at >= 0 && at < hits.size()) SectionCollectionWindow.this.showFull(hits.get(at), hits);
      }
    });
    list.setSelectionMode(javax.swing.ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
    JPanel p = new JPanel(new BorderLayout());
    p.add(new JLabel(lastSaid + " (double click: shown fully; select several with Ctrl or Shift)"), BorderLayout.NORTH);
    JScrollPane sp = new JScrollPane(list);
    sp.setPreferredSize(new java.awt.Dimension(560, 380));
    p.add(sp, BorderLayout.CENTER);
    // The selected ones: → Actions, → Backgrounds, into one of the program's groups.
    JPanel acts = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
    JButton selAll = new JButton("Select all");
    selAll.addActionListener(e -> list.setSelectionInterval(0, Math.max(0, model.size() - 1)));
    acts.add(selAll);
    // Delete selected: the selected texts deleted (asked first).
    JButton del = new JButton(SectionCollection.DELETE_SELECTED);
    del.setName("sc-gs-delete");
    del.addActionListener(e -> {
      List<PromptVault.SogniSection> picked = new java.util.ArrayList<PromptVault.SogniSection>();
      for (int i : list.getSelectedIndices()) picked.add(hits.get(i));
      if (picked.isEmpty()) return;
      if (JOptionPane.showConfirmDialog(p, SectionCollection.deleteSelectedAsk(picked.size(), group), SectionCollection.DELETE, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
      int gone = 0;
      try {
        PromptVault v = this.vault();
        v.holdSaves();
        try {
          for (PromptVault.SogniSection x : picked) if (v.deleteSogniSection(x.id)) gone++;
        } finally {
          v.releaseSaves();
        }
        lastSaid = gone + (gone == 1 ? " entry" : " entries") + " deleted from " + group;
      } catch (Exception ex) {
        lastSaid = "Could not delete: " + ex.getMessage();
      }
      JOptionPane.showMessageDialog(p, lastSaid);
      this.removeMoved(model, hits, list.getSelectedIndices());
      this.refresh();
    });
    acts.add(del);
    for (final int kind : SectionCollection.targets(this.app)) {
      JButton to = new JButton(SectionCollection.fullLabel(kind));
      to.addActionListener(e -> {
        List<PromptVault.SogniSection> picked = new java.util.ArrayList<PromptVault.SogniSection>();
        for (int i : list.getSelectedIndices()) picked.add(hits.get(i));
        if (picked.isEmpty()) return;
        try {
          PromptVault v = this.vault();
          List<String> groups = new java.util.ArrayList<String>();
          groups.add(SectionCollection.TO_AUTO);
          groups.add(SectionCollection.TO_NO_GROUP);
          groups.addAll(SectionCollection.targetGroups(v, kind));
          Object got = JOptionPane.showInputDialog(p, "Into which group?", SectionCollection.toLabel(kind) + " (" + picked.size() + ")",
              JOptionPane.PLAIN_MESSAGE, null, groups.toArray(), groups.get(0));
          if (got == null) return;
          lastSaid = SectionCollection.moveAllTo(v, picked, kind, SectionCollection.TO_NO_GROUP.equals(got) ? null : got.toString());
        } catch (Exception ex) {
          lastSaid = "Could not move: " + ex.getMessage();
        }
        JOptionPane.showMessageDialog(p, lastSaid);
        this.removeMoved(model, hits, list.getSelectedIndices());
        this.refresh();
      });
      acts.add(to);
    }
    JButton mv = new JButton(SectionCollection.FULL_MOVE);
    mv.addActionListener(e -> {
      List<PromptVault.SogniSection> picked = new java.util.ArrayList<PromptVault.SogniSection>();
      for (int i : list.getSelectedIndices()) picked.add(hits.get(i));
      if (picked.isEmpty()) return;
      List<String> names = new java.util.ArrayList<String>();
      try {
        for (PromptVault.SectionGroup sg : this.vault().sectionGroups(this.app)) if (!SectionCollection.same(sg.name, group)) names.add(sg.name);
      } catch (Exception ignored) {
        // none listed
      }
      names.add(SectionCollection.OUT_OF_GROUP);
      Object got = JOptionPane.showInputDialog(p, SectionCollection.MOVE, SectionCollection.MOVE + " (" + picked.size() + ")", JOptionPane.PLAIN_MESSAGE, null, names.toArray(), names.get(0));
      if (got == null) return;
      try {
        lastSaid = SectionCollection.moveAllToGroup(this.vault(), picked, SectionCollection.OUT_OF_GROUP.equals(got) ? "" : got.toString());
      } catch (Exception ex) {
        lastSaid = "Could not move: " + ex.getMessage();
      }
      JOptionPane.showMessageDialog(p, lastSaid);
      this.removeMoved(model, hits, list.getSelectedIndices());
      this.refresh();
    });
    acts.add(mv);
    p.add(acts, BorderLayout.SOUTH);
    JOptionPane.showMessageDialog(this.dialog, p, SectionCollection.GROUP_SEARCH + ": " + group, JOptionPane.PLAIN_MESSAGE);
  }

  /** Right click, or a hold of 0.6 s: the menu. */
  static void onMenu(final Component c, final java.util.function.Supplier<JPopupMenu> menu) {
    java.awt.event.MouseAdapter a = new java.awt.event.MouseAdapter() {
      javax.swing.Timer hold;
      Point at;

      @Override
      public void mousePressed(java.awt.event.MouseEvent e) {
        this.at = e.getPoint();
        if (SwingUtilities.isRightMouseButton(e) || e.isPopupTrigger()) {
          menu.get().show(c, e.getX(), e.getY());
          return;
        }
        this.hold = new javax.swing.Timer(600, ev -> menu.get().show(c, this.at.x, this.at.y));
        this.hold.setRepeats(false);
        this.hold.start();
      }

      @Override
      public void mouseReleased(java.awt.event.MouseEvent e) {
        if (this.hold != null) this.hold.stop();
      }

      @Override
      public void mouseDragged(java.awt.event.MouseEvent e) {
        // A drag (onto a group) is not a hold.
        if (this.hold != null) this.hold.stop();
      }
    };
    c.addMouseListener(a);
    c.addMouseMotionListener(a);
  }

  /** Dragging `handle` and letting go over a group puts the section in it. */
  void dragsOnto(final Component handle, final PromptVault.SogniSection s) {
    java.awt.event.MouseAdapter drag = new java.awt.event.MouseAdapter() {
      boolean moved;

      @Override
      public void mousePressed(java.awt.event.MouseEvent e) {
        this.moved = false;
      }

      @Override
      public void mouseDragged(java.awt.event.MouseEvent e) {
        this.moved = true;
        handle.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.MOVE_CURSOR));
      }

      @Override
      public void mouseReleased(java.awt.event.MouseEvent e) {
        handle.setCursor(java.awt.Cursor.getDefaultCursor());
        if (!this.moved) return;
        Point p = SwingUtilities.convertPoint(handle, e.getPoint(), SectionCollectionWindow.this.dialog.getContentPane());
        Component under = SwingUtilities.getDeepestComponentAt(SectionCollectionWindow.this.dialog.getContentPane(), p.x, p.y);
        String group = groupOf(under);
        if (group != null) SectionCollectionWindow.this.moveTo(s, group);
      }
    };
    handle.addMouseListener(drag);
    handle.addMouseMotionListener(drag);
  }

  /** The group a component is in (a group's row, or one of its sections' rows), or null. */
  static String groupOf(Component c) {
    for (Component k = c; k != null; k = k.getParent()) {
      String n = k.getName();
      if (n != null && n.startsWith("sc-group:")) return n.substring(9);
    }
    return null;
  }

  /** Dragged onto a group, or Move into group: the section in that group ("" takes it out). */
  void moveTo(PromptVault.SogniSection s, String group) {
    try {
      SectionCollection.move(this.vault(), s.id, group);
    } catch (Exception ex) {
      this.say("Could not move the section: " + ex.getMessage());
    }
    this.refresh();
  }

  JPopupMenu sectionMenu(final PromptVault.SogniSection s, final JTextArea text) {
    JPopupMenu m = new JPopupMenu();
    if (text != null) {
      JMenuItem save = new JMenuItem(SectionCollection.SAVE);
      save.setName("sc-save");
      save.addActionListener(e -> {
        try {
          String bad = SectionCollection.save(this.vault(), s, text.getText());
          if (bad != null) this.say(bad);
        } catch (Exception ex) {
          this.say("Could not save the section: " + ex.getMessage());
        }
        this.refresh();
      });
      m.add(save);
    } else {
      // (A group's row has no text box: Edit opens its prompt in one, Save keeps it.)
      JMenuItem edit = new JMenuItem(SectionCollection.FULL_EDIT);
      edit.setName("sc-edit");
      edit.addActionListener(e -> {
        JTextArea area = new JTextArea(SectionCollection.formOf(s).prompt, 10, 50);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        if (JOptionPane.showConfirmDialog(this.dialog, new JScrollPane(area), SectionCollection.FULL_EDIT, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
          lastSaid = SectionCollection.savePrompt(this.vault(), s, area.getText());
        } catch (Exception ex) {
          lastSaid = "Could not save: " + ex.getMessage();
        }
        this.say(lastSaid);
        this.refresh();
      });
      m.add(edit);
    }
    // Cut, Copy (held for Paste; the text on the clipboard too) and Paste (into this section's group).
    for (final boolean cut : new boolean[] {true, false}) {
      JMenuItem hold = new JMenuItem(cut ? SectionCollection.CUT : SectionCollection.COPY);
      hold.setName(cut ? "sc-cut" : "sc-copy");
      hold.addActionListener(e -> {
        String said = SectionCollection.hold(s, cut);
        try {
          java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(s.text == null ? "" : s.text.trim()), null);
        } catch (Exception ignored) {
          // held for Paste all the same
        }
        this.said = said;
      });
      m.add(hold);
    }
    if (SectionCollection.clip != null) {
      JMenuItem paste = new JMenuItem(SectionCollection.PASTE);
      paste.setName("sc-paste");
      paste.addActionListener(e -> this.pasteInto(s.group));
      m.add(paste);
    }
    // Send to other program (or one of its groups): the section copied there.
    JMenu send = new JMenu(SectionCollection.SEND);
    send.setName("sc-send");
    JMenu sendGroup = new JMenu(SectionCollection.SEND_GROUP);
    sendGroup.setName("sc-send-group");
    try {
      for (final String p : SectionCollection.programs(this.vault(), this.app)) {
        JMenuItem to = new JMenuItem(p);
        to.setName("sc-send-to:" + p);
        to.addActionListener(e -> this.sendTo(s, p, ""));
        send.add(to);
        JMenu groups = new JMenu(p);
        groups.setName("sc-send-group-to:" + p);
        for (final PromptVault.SectionGroup g : this.vault().sectionGroups(p)) {
          JMenuItem gi = new JMenuItem(g.name);
          gi.setName("sc-send-into:" + p + ":" + g.name);
          gi.addActionListener(e -> this.sendTo(s, p, g.name));
          groups.add(gi);
        }
        groups.setEnabled(groups.getItemCount() > 0);
        sendGroup.add(groups);
      }
    } catch (Exception ignored) {
      // none listed
    }
    m.add(send);
    m.add(sendGroup);
    JMenuItem delete = new JMenuItem(SectionCollection.DELETE);
    delete.setName("sc-delete");
    delete.addActionListener(e -> {
      if (!this.confirm(SectionCollection.deleteAsk(s), SectionCollection.DELETE)) return;
      try {
        this.vault().deleteSogniSection(s.id);
      } catch (Exception ex) {
        this.say("Could not delete the section: " + ex.getMessage());
      }
      this.refresh();
    });
    m.add(delete);
    JMenu move = new JMenu(SectionCollection.MOVE);
    move.setName("sc-move");
    try {
      for (final PromptVault.SectionGroup g : this.vault().sectionGroups(this.app)) {
        if (SectionCollection.same(g.name, s.group)) continue;
        JMenuItem to = new JMenuItem(g.name);
        to.setName("sc-move-to:" + g.name);
        to.addActionListener(e -> this.moveTo(s, g.name));
        move.add(to);
      }
    } catch (Exception ignored) {
      // no groups listed
    }
    if (s.group != null && !s.group.trim().isEmpty()) {
      JMenuItem out = new JMenuItem(SectionCollection.OUT_OF_GROUP);
      out.setName("sc-move-out");
      out.addActionListener(e -> this.moveTo(s, ""));
      move.add(out);
    }
    move.setEnabled(move.getItemCount() > 0);
    m.add(move);
    // Move to Actions / Backgrounds: its text into SogniChat's tables, out of the sections.
    for (final int kind : SectionCollection.targets(this.app)) {
      JMenuItem to = new JMenuItem(SectionCollection.toLabel(kind));
      to.setName("sc-to-" + SectionCollection.tagOf(kind));
      to.addActionListener(e -> this.toPart(s, kind));
      m.add(to);
    }
    JMenuItem edit = new JMenuItem(SectionCollection.EDIT_NAME);
    edit.setName("sc-edit-name");
    edit.addActionListener(e -> this.editData(s));
    m.add(edit);
    MenuCancel.add(m);
    this.lastMenu = m;
    return m;
  }

  /** What Cut, Copy, Paste or Send said last. */
  String said;

  void pasteInto(String group) {
    try {
      this.said = SectionCollection.paste(this.vault(), this.app, group);
    } catch (Exception ex) {
      this.said = "Could not paste: " + ex.getMessage();
    }
    this.refresh();
  }

  void sendTo(PromptVault.SogniSection s, String program, String group) {
    try {
      this.said = SectionCollection.send(this.vault(), s, program, group);
    } catch (Exception ex) {
      this.said = "Could not send it: " + ex.getMessage();
    }
    this.say(this.said);
  }

  /** Rescan all: asked, then the program's entries in no group or Unsorted sorted into the groups of the tab's word lists. */
  void rescanAll() {
    List<String> lists = SectionCollection.rescanLists(this.app);
    List<String> use = lists;
    boolean every = false;
    if (!lists.isEmpty()) {
      List<String> choices = new java.util.ArrayList<String>();
      choices.add(SectionCollection.allListsLabel(this.app));
      choices.addAll(lists);
      Object got = JOptionPane.showInputDialog(this.dialog, "Which word list?", SectionCollection.RESCAN_ALL + ": " + this.app, JOptionPane.PLAIN_MESSAGE, null, choices.toArray(), choices.get(0));
      if (got == null) return;
      if (!choices.get(0).equals(got)) use = java.util.Collections.singletonList(got.toString());
      String[] where = {SectionCollection.RESCAN_UNSORTED, SectionCollection.RESCAN_EVERY_GROUP};
      Object w = JOptionPane.showInputDialog(this.dialog, "Which entries?", SectionCollection.RESCAN_ALL, JOptionPane.PLAIN_MESSAGE, null, where, where[0]);
      if (w == null) return;
      every = where[1].equals(w);
      if (!this.confirm(SectionCollection.rescanAllAsk(this.app, use, every), SectionCollection.RESCAN_ALL)) return;
    }
    try {
      this.say(lastSaid = SectionCollection.rescanAll(this.vault(), this.app, use, every));
    } catch (Exception ex) {
      this.say(lastSaid = "Could not rescan: " + ex.getMessage());
    }
    this.refresh();
  }

  /** Rescan's word list (the tests); null asks. */
  static String rescanList;

  /** Rescan: which word list (All word lists first), the plan, asked, done. */
  void rescan(String group) {
    List<String> lists = new java.util.ArrayList<String>();
    lists.add(WordLists.ALL_LABEL);
    lists.addAll(WordLists.names());
    if (lists.size() == 1) {
      this.say(lastSaid = "No word lists yet: File > Word lists makes one");
      return;
    }
    lists.add(0, SectionCollection.rescanEveryLabel(this.app));
    Object got = rescanList != null ? rescanList
        : JOptionPane.showInputDialog(this.dialog, "Which word list?", SectionCollection.RESCAN + " " + group, JOptionPane.PLAIN_MESSAGE, null, lists.toArray(), lists.get(0));
    if (got == null) return;
    if (SectionCollection.rescanEveryLabel(this.app).equals(got)) {
      try {
        PromptVault v = this.vault();
        List<Object[]> plan = SectionCollection.rescanEveryPlan(v, this.app, group);
        if (plan.isEmpty()) {
          this.say(lastSaid = group + ": no entry has words of the word lists");
          return;
        }
        if (!this.confirm(SectionCollection.rescanEveryAsk(this.app, group, SectionCollection.inGroup(v, this.app, group).size(), plan), SectionCollection.RESCAN)) return;
        this.say(lastSaid = SectionCollection.rescanEvery(v, this.app, group, plan));
      } catch (Exception ex) {
        this.say(lastSaid = "Could not rescan: " + ex.getMessage());
      }
      this.refresh();
      return;
    }
    String list = WordLists.ALL_LABEL.equals(got) ? WordLists.ALL : got.toString();
    try {
      PromptVault v = this.vault();
      List<Object[]> plan = SectionCollection.rescanPlan(v, this.app, group, list);
      if (plan.isEmpty()) {
        this.say(lastSaid = group + ": no entry has words of " + WordLists.shown(list) + " (other than " + group + "'s own)");
        return;
      }
      if (!this.confirm(SectionCollection.rescanAsk(group, list, SectionCollection.inGroup(v, this.app, group).size(), plan), SectionCollection.RESCAN)) return;
      this.say(lastSaid = SectionCollection.rescan(v, this.app, group, plan));
    } catch (Exception ex) {
      this.say(lastSaid = "Could not rescan: " + ex.getMessage());
    }
    this.refresh();
  }

  /** Clear group's choice (the tests): 0 the last save's entries, 1 all; null asks. */
  static Integer clearPick;
  /** What Clear group said last (the tests). */
  static volatile String lastSaid;

  /** Clear group: the entries added in the program's last save of answers, or all of them, deleted (asked first); the group kept. */
  void clearGroup(final String name) {
    try {
      PromptVault v = this.vault();
      List<PromptVault.SogniSection> all = SectionCollection.inGroup(v, this.app, name);
      if (all.isEmpty()) {
        this.say(lastSaid = name + ": no entries");
        return;
      }
      List<PromptVault.SogniSection> last = SectionCollection.lastBatch(v, this.app, name);
      boolean both = !last.isEmpty() && last.size() < all.size();
      int pick = 1;
      if (both) {
        String[] options = {SectionCollection.CLEAR_LAST + " (" + last.size() + ", " + SectionCollection.addedWhen(last) + ")", SectionCollection.CLEAR_ALL + " (" + all.size() + ")", "Cancel"};
        pick = clearPick != null ? clearPick.intValue()
            : JOptionPane.showOptionDialog(this.dialog, "Which entries of " + name + " to delete?", SectionCollection.CLEAR, JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
        if (pick != 0 && pick != 1) return;
      }
      List<PromptVault.SogniSection> secs = pick == 0 ? last : all;
      if (!this.confirm(SectionCollection.clearAsk(name, secs, pick == 0), SectionCollection.CLEAR)) return;
      int gone = SectionCollection.clear(v, this.app, name, secs);
      this.say(lastSaid = name + ": " + gone + (gone == 1 ? " entry" : " entries") + " deleted");
    } catch (Exception ex) {
      this.say("Could not delete: " + ex.getMessage());
    }
    this.refresh();
  }

  JPopupMenu groupMenu(final SectionCollection.Group g) {
    JPopupMenu m = new JPopupMenu();
    JMenuItem delete = new JMenuItem(SectionCollection.DELETE);
    delete.setName("sc-group-delete");
    delete.addActionListener(e -> {
      if (!this.confirm(SectionCollection.deleteGroupAsk(g), SectionCollection.DELETE)) return;
      try {
        this.vault().deleteSectionGroup(this.app, g.name);
      } catch (Exception ex) {
        this.say("Could not delete the group: " + ex.getMessage());
      }
      this.refresh();
    });
    if (SectionCollection.clip != null) {
      JMenuItem paste = new JMenuItem(SectionCollection.PASTE);
      paste.setName("sc-group-paste");
      paste.addActionListener(e -> this.pasteInto(g.name));
      m.add(paste);
    }
    JMenuItem rename = new JMenuItem(SectionCollection.RENAME);
    rename.setName("sc-group-rename");
    rename.addActionListener(e -> {
      String[] got = this.ask(SectionCollection.RENAME, SectionCollection.GROUP_NAME, g.name, SectionCollection.DESCRIPTION, g.note, false, "OK", "Cancel");
      if (got == null || got[0].trim().isEmpty()) return;
      try {
        if (!got[0].trim().equalsIgnoreCase(g.name)) {
          if (this.open.remove(g.name.toLowerCase(java.util.Locale.ROOT))) this.open.add(got[0].trim().toLowerCase(java.util.Locale.ROOT));
          this.vault().renameSectionGroup(this.app, g.name, got[0]);
        }
        this.vault().addSectionGroup(this.app, got[0], got[1]);
      } catch (Exception ex) {
        this.say("Could not rename the group: " + ex.getMessage());
      }
      this.refresh();
    });
    // Clear group: its entries deleted, the group kept (those of the last save of answers, or all).
    JMenuItem clear = new JMenuItem(SectionCollection.CLEAR);
    clear.setName("sc-group-clear");
    clear.addActionListener(e -> this.clearGroup(g.name));
    // Rescan: the group's sections looked through with a word list (or all), those with its words moved into their groups.
    JMenuItem rescan = new JMenuItem(SectionCollection.RESCAN);
    rescan.setName("sc-group-rescan");
    rescan.addActionListener(e -> this.rescan(g.name));
    m.add(delete);
    m.add(clear);
    m.add(rename);
    m.add(rescan);
    // Search: this group's texts only.
    JMenuItem gsearch = new JMenuItem(SectionCollection.GROUP_SEARCH);
    gsearch.setName("sc-group-search");
    gsearch.addActionListener(e -> this.groupSearch(g.name));
    m.add(gsearch);
    // Send all to…: the group's every text to another page (picked, OK), then into which group (or by word lists).
    JMenuItem sendAll = new JMenuItem(SectionCollection.SEND_ALL);
    sendAll.setName("sc-group-send-all");
    sendAll.addActionListener(e -> this.sendAll(g.name));
    m.add(sendAll);
    // Add new section: the form with this group picked.
    JMenuItem addHere = new JMenuItem(SectionCollection.ADD_SECTION);
    addHere.setName("sc-group-add-section");
    addHere.addActionListener(e -> this.addSection(g.name));
    m.add(addHere);
    MenuCancel.add(m);
    this.lastMenu = m;
    return m;
  }

  /** Send all to…: the page picked from a list (OK), then its group asked (Cancel still possible), all moved. */
  void sendAll(String group) {
    int[] tg = SectionCollection.targets(this.app);
    String[] names = new String[tg.length];
    for (int k = 0; k < tg.length; k++) names[k] = SectionCollection.pageName(tg[k]);
    Object page = JOptionPane.showInputDialog(this.dialog, "Send all of " + group + " to:", SectionCollection.SEND_ALL, JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
    if (page == null) return;
    int kind = tg[java.util.Arrays.asList(names).indexOf(page)];
    try {
      PromptVault v = this.vault();
      List<PromptVault.SogniSection> secs = SectionCollection.inGroup(v, this.app, group);
      if (secs.isEmpty()) {
        JOptionPane.showMessageDialog(this.dialog, lastSaid = group + ": nothing to send");
        return;
      }
      List<String> groups = new java.util.ArrayList<String>();
      groups.add(SectionCollection.TO_AUTO);
      groups.add(SectionCollection.TO_NO_GROUP);
      groups.addAll(SectionCollection.targetGroups(v, kind));
      Object got = JOptionPane.showInputDialog(this.dialog, "Into which group?", SectionCollection.toLabel(kind) + " (" + secs.size() + ")", JOptionPane.PLAIN_MESSAGE, null, groups.toArray(), groups.get(0));
      if (got == null) return;
      lastSaid = SectionCollection.moveAllTo(v, secs, kind, SectionCollection.TO_NO_GROUP.equals(got) ? null : got.toString());
    } catch (Exception ex) {
      lastSaid = "Could not move: " + ex.getMessage();
    }
    JOptionPane.showMessageDialog(this.dialog, lastSaid);
    this.refresh();
  }
}
