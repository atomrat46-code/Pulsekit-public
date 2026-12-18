package pulsekit;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Utils > Word lists (as the phone's): the lists, each with its words and Main category; New list, Delete, Export
 * (every list in a zip) and Import; the editor's Synonyms, Folder import (a folder's texts or a program's group
 * scanned into the groups of their words), Save as and Delete.
 */
final class WordListsWindow {
  private WordListsWindow() {}

  static JDialog last, editor;
  /** What it said last (the scenarios). */
  static volatile String said = "";
  /** The scenarios: answers in place of the questions (a Delete's yes, a folder, a zip). */
  static Boolean sure;
  static File pickFile;

  static final String IMPORT_KEY = "wordscan:";

  /** The tab shown (0 Avatar, 1 Action, 2 Background). */
  static int tab;

  static void show(final Pulsekit app) {
    if (last != null) last.dispose();
    final JDialog d = new JDialog(app, WordLists.TITLE, false);
    last = d;
    d.setName("wordlists");
    final DefaultListModel<String> model = new DefaultListModel<String>();
    final JList<String> list = new JList<String>(model);
    list.setName("wordlists-list");
    final List<String> names = new ArrayList<String>();
    final Runnable fill = () -> {
      model.clear();
      names.clear();
      names.addAll(WordLists.namesIn(tab));
      for (String n : names) model.addElement(n + "  (" + WordLists.count(n) + ") · " + WordLists.category(n));
      if (names.isEmpty()) model.addElement("No word lists under " + WordLists.TABS[tab] + " yet: New list makes one, Import brings a zip's.");
      d.setTitle(WordLists.TITLE + " · " + WordLists.TABS[tab]);
    };
    fill.run();
    // Tabs: Avatar (avatar and whole-answer lists), Action, Background; each with its own lists, New list, Export and Import.
    JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
    javax.swing.ButtonGroup bg = new javax.swing.ButtonGroup();
    for (int i = 0; i < WordLists.TABS.length; i++) {
      final int t = i;
      javax.swing.JToggleButton tb = new javax.swing.JToggleButton(WordLists.TABS[i], i == tab);
      tb.setName("wordlists-tab:" + WordLists.TABS[i]);
      tb.addActionListener(e -> {
        tab = t;
        fill.run();
      });
      bg.add(tb);
      tabs.add(tb);
    }
    d.getContentPane().add(tabs, BorderLayout.NORTH);
    list.addMouseListener(new java.awt.event.MouseAdapter() {
      @Override
      public void mouseClicked(java.awt.event.MouseEvent e) {
        int at = list.locationToIndex(e.getPoint());
        if (e.getClickCount() == 2 && at >= 0 && at < names.size()) edit(app, names.get(at));
      }
    });
    JButton open = button("Open", "wordlists-open", () -> {
      int at = list.getSelectedIndex();
      if (at >= 0 && at < names.size()) edit(app, names.get(at));
    });
    JButton add = button("New list", "wordlists-new", () -> edit(app, null));
    JButton del = button("Delete", "wordlists-delete", () -> {
      int at = list.getSelectedIndex();
      if (at < 0 || at >= names.size()) return;
      String n = names.get(at);
      if (!yes(d, "Delete " + n + "? Its file goes; its groups and their sections stay.")) return;
      WordLists.delete(n);
      said = "Word list " + n + " deleted";
      app.setNow(said);
      fill.run();
    });
    JButton export = button("Export", "wordlists-export", () -> {
      File to = pickFile != null ? pickFile : saveTo(d, "word-lists-" + WordLists.TABS[tab].toLowerCase(java.util.Locale.ROOT) + ".zip");
      if (to == null) return;
      try {
        java.nio.file.Files.write(to.toPath(), WordLists.zipOf(WordLists.namesIn(tab)));
        said = WordLists.namesIn(tab).size() + " " + WordLists.TABS[tab] + " word lists exported: " + to.getPath();
      } catch (Exception ex) {
        said = "Could not export: " + ex.getMessage();
      }
      app.setNow(said);
    });
    JButton imp = button("Import", "wordlists-import", () -> {
      File from = pickFile;
      if (from == null) {
        JFileChooser fc = new JFileChooser();
        if (fc.showOpenDialog(d) != JFileChooser.APPROVE_OPTION) return;
        from = fc.getSelectedFile();
      }
      try (java.io.InputStream in = new java.io.FileInputStream(from)) {
        // (Into this tab: the lists' main category the tab's.)
        List<String> got = WordLists.unzipInto(in, tab);
        said = got.size() + " word lists imported under " + WordLists.TABS[tab] + ": " + String.join(", ", got);
      } catch (Exception ex) {
        said = "Could not import " + from.getName() + ": " + ex.getMessage();
      }
      app.setNow(said);
      fill.run();
    });
    JButton close = button("Close", "wordlists-close", d::dispose);
    JPanel south = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
    for (JButton b : new JButton[] {open, add, del, export, imp, close}) south.add(b);
    d.getContentPane().add(new JScrollPane(list), BorderLayout.CENTER);
    d.getContentPane().add(south, BorderLayout.SOUTH);
    d.setSize(560, 420);
    d.setLocationRelativeTo(app);
    d.setVisible(true);
  }

  static JButton button(String text, String name, Runnable run) {
    JButton b = new JButton(text);
    b.setName(name);
    b.addActionListener(e -> run.run());
    return b;
  }

  static boolean yes(java.awt.Component parent, String q) {
    if (sure != null) return sure;
    return JOptionPane.showConfirmDialog(parent, q, WordLists.TITLE, JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION;
  }

  static File saveTo(java.awt.Component parent, String name) {
    JFileChooser fc = new JFileChooser();
    fc.setSelectedFile(new File(name));
    return fc.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile() : null;
  }

  /** The editor: name, Main category, words; Synonyms, Folder import, Save as, Delete; Save keeps it (by the name given). */
  static void edit(final Pulsekit app, final String name) {
    if (editor != null) editor.dispose();
    final JDialog d = new JDialog(app, name == null ? "New word list" : name, false);
    editor = d;
    d.setName("wordlist-editor");
    JPanel col = new JPanel();
    col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
    final JTextField title = new JTextField(name == null ? "" : name, 30);
    title.setName("wordlist-name");
    col.add(label("List name, e.g. Hair colours"));
    col.add(title);
    col.add(label(WordLists.CATEGORY + ": the part its words are looked for in"));
    final JComboBox<String> part = new JComboBox<String>(WordLists.PART_LABELS);
    part.setName("wordlist-part");
    part.setSelectedIndex(Math.max(0, java.util.Arrays.asList(WordLists.PARTS).indexOf(name == null ? WordLists.TAB_PARTS[tab] : WordLists.part(name))));
    col.add(part);
    col.add(label("One word per line (blond, brunette...); a phrase left out: \"-\" before it (Bow = bow, hair bow, -cupid's bow)"));
    final JTextArea words = new JTextArea(name == null ? "" : WordLists.withPart(WordLists.text(name), WordLists.AVATAR), 16, 40);
    words.setName("wordlist-words");
    final java.util.function.Supplier<String> text = () -> WordLists.withPart(words.getText(), WordLists.PARTS[Math.max(0, part.getSelectedIndex())]);
    JButton syn = button("Synonyms", "wordlist-synonyms", () -> synonyms(d, words));
    JButton imp = button("Folder import", "wordlist-import", () -> {
      String n = title.getText().trim();
      if (n.isEmpty()) {
        JOptionPane.showMessageDialog(d, "Give the list a name first");
        return;
      }
      // (Kept as it is now: the scan reads the list.)
      WordLists.save(n, text.get());
      folderImport(app, n);
    });
    JButton saveAs = button("Save as", "wordlist-save-as", () -> {
      File to = saveTo(d, WordLists.fileName(title.getText().trim().isEmpty() ? "wordlist" : title.getText().trim()));
      if (to == null) return;
      try {
        java.nio.file.Files.write(to.toPath(), text.get().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        said = "Saved " + to.getPath();
      } catch (Exception ex) {
        said = "Could not save: " + ex.getMessage();
      }
      app.setNow(said);
    });
    JButton save = button("Save", "wordlist-save", () -> {
      String n = title.getText().trim();
      if (n.isEmpty()) {
        said = "Word list: give it a name first";
        app.setNow(said);
        return;
      }
      // Renamed: the old name's file goes.
      if (name != null && !name.equals(n)) WordLists.delete(name);
      boolean ok = WordLists.save(n, text.get());
      said = ok ? "Word list " + n + " saved (" + WordLists.count(n) + " words)" : "Word list " + n + " could not be saved";
      app.setNow(said);
      if (ok) {
        d.dispose();
        show(app);
      }
    });
    JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
    row.add(save);
    row.add(syn);
    row.add(imp);
    row.add(saveAs);
    if (name != null) row.add(button("Delete", "wordlist-delete", () -> {
      if (!yes(d, "Delete " + name + "?")) return;
      WordLists.delete(name);
      said = "Word list " + name + " deleted";
      app.setNow(said);
      d.dispose();
      show(app);
    }));
    row.add(button("Close", "wordlist-close", d::dispose));
    d.getContentPane().add(col, BorderLayout.NORTH);
    d.getContentPane().add(new JScrollPane(words), BorderLayout.CENTER);
    d.getContentPane().add(row, BorderLayout.SOUTH);
    d.setSize(620, 560);
    d.setLocationRelativeTo(app);
    d.setVisible(true);
  }

  static JLabel label(String t) {
    JLabel l = new JLabel(t);
    l.setAlignmentX(0f);
    return l;
  }

  /** The scenarios: the words ticked and the group's name, in place of the questions. */
  static List<String> synonymsPicked;
  static String synonymsName;

  /** Synonyms: the list's words (not in a synonyms line yet) ticked; their group's name asked; the words go under it. */
  static void synonyms(JDialog owner, JTextArea words) {
    List<String> plain = new ArrayList<String>();
    for (String l : words.getText().split("\n")) if (!l.trim().isEmpty() && l.indexOf('=') < 0) plain.add(l.trim());
    if (plain.isEmpty()) {
      JOptionPane.showMessageDialog(owner, "No words to group: add words first");
      return;
    }
    List<String> picked = synonymsPicked;
    String gname = synonymsName;
    if (picked == null) {
      JPanel p = new JPanel();
      p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
      p.add(new JLabel("Tick the words that mean the same; they then make one group (redhead, red-head, red-haired: Red hair)."));
      List<JCheckBox> boxes = new ArrayList<JCheckBox>();
      for (String w : plain) {
        JCheckBox b = new JCheckBox(w);
        boxes.add(b);
        p.add(b);
      }
      if (JOptionPane.showConfirmDialog(owner, new JScrollPane(p), "Synonyms", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
      picked = new ArrayList<String>();
      for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isSelected()) picked.add(plain.get(i));
      if (picked.isEmpty()) return;
      gname = JOptionPane.showInputDialog(owner, "The group's name, e.g. Red hair", picked.get(0));
    }
    if (gname == null || gname.trim().isEmpty()) return;
    StringBuilder sb = new StringBuilder();
    boolean placed = false;
    for (String l : words.getText().split("\n")) {
      String t = l.trim();
      if (picked.contains(t)) {
        if (!placed) sb.append(WordLists.synonymsLine(gname.trim(), picked)).append('\n');
        placed = true;
        continue;
      }
      if (!t.isEmpty()) sb.append(t).append('\n');
    }
    if (!placed) sb.append(WordLists.synonymsLine(gname.trim(), picked)).append('\n');
    words.setText(sb.toString());
  }

  /** The scenarios: Folder import's folder (in place of the chooser). */
  static File importFolder;

  /**
   * Folder import: the texts of a folder (Include subfolders, Skip already processed, Reset) or of a program's group
   * scanned; each avatar section with a word of the list into the target program's group of that word; the output
   * shown and kept as a log (File > Logs, Words and groups).
   */
  static void folderImport(final Pulsekit app, final String list) {
    final java.util.prefs.Preferences prefs = java.util.prefs.Preferences.userRoot().node("pulsekit/wordscan");
    final JDialog d = new JDialog(app, "Folder import: " + list, false);
    d.setName("wordlist-folder-import");
    JPanel col = new JPanel();
    col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
    final JRadioButton fromFolder = new JRadioButton("Input folder", true), fromGroup = new JRadioButton("A program's group");
    javax.swing.ButtonGroup bg = new javax.swing.ButtonGroup();
    bg.add(fromFolder);
    bg.add(fromGroup);
    JPanel src = new JPanel(new FlowLayout(FlowLayout.LEFT));
    src.add(fromFolder);
    src.add(fromGroup);
    col.add(src);
    final String[] folder = {importFolder != null ? importFolder.getAbsolutePath() : prefs.get("folder", "")};
    final JLabel folderName = label(folder[0].isEmpty() ? "(no folder)" : folder[0]);
    final JLabel counts = label("");
    counts.setName("import-counts");
    final JCheckBox deep = new JCheckBox("Include subfolders", prefs.getBoolean("deep", false));
    final JCheckBox skip = new JCheckBox("Skip already processed", prefs.getBoolean("skip", true));
    final Runnable recount = () -> {
      if (folder[0].isEmpty()) {
        counts.setText("");
        return;
      }
      List<File> all = texts(new File(folder[0]), deep.isSelected());
      java.util.Set<String> done = ChatFolder.done(IMPORT_KEY + folder[0]);
      int un = 0;
      for (File f : all) if (!done.contains(rel(folder[0], f))) un++;
      counts.setText("Files: " + all.size() + ", unprocessed: " + un);
    };
    JPanel frow = new JPanel(new FlowLayout(FlowLayout.LEFT));
    frow.add(button("Browse", "import-browse", () -> {
      JFileChooser fc = new JFileChooser(folder[0].isEmpty() ? null : new File(folder[0]));
      fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
      if (fc.showOpenDialog(d) != JFileChooser.APPROVE_OPTION) return;
      folder[0] = fc.getSelectedFile().getAbsolutePath();
      folderName.setText(folder[0]);
      prefs.put("folder", folder[0]);
      recount.run();
    }));
    frow.add(button("Reset", "import-reset", () -> {
      if (folder[0].isEmpty()) return;
      int gone = ChatFolder.clearDone(IMPORT_KEY + folder[0]);
      said = "Reset: " + gone + (gone == 1 ? " file" : " files") + " unprocessed again";
      app.setNow(said);
      recount.run();
    }));
    deep.addActionListener(e -> {
      prefs.putBoolean("deep", deep.isSelected());
      recount.run();
    });
    skip.addActionListener(e -> prefs.putBoolean("skip", skip.isSelected()));
    for (java.awt.Component c : new java.awt.Component[] {frow, folderName, counts, deep, skip}) {
      ((javax.swing.JComponent) c).setAlignmentX(0f);
      col.add(c);
    }
    List<String> apps = new ArrayList<String>();
    try {
      apps.addAll(PromptDb.vault().sogniSectionApps());
    } catch (Exception ignored) {
      // SogniPadd only
    }
    if (!apps.contains("SogniPadd")) apps.add(0, "SogniPadd");
    final JComboBox<String> fromApp = new JComboBox<String>(apps.toArray(new String[0]));
    fromApp.setName("import-group-program");
    fromApp.setSelectedItem(prefs.get("app", "SogniPadd"));
    final JComboBox<String> fromName = new JComboBox<String>();
    fromName.setName("import-group-name");
    final Runnable groupsOf = () -> {
      fromName.removeAllItems();
      try {
        for (String g : SogniSections.groupNames(PromptDb.vault().sogniSections(String.valueOf(fromApp.getSelectedItem())))) fromName.addItem(g);
      } catch (Exception ignored) {
        // none
      }
      fromName.setSelectedItem(prefs.get("groupName", ""));
    };
    fromApp.addActionListener(e -> {
      prefs.put("app", String.valueOf(fromApp.getSelectedItem()));
      groupsOf.run();
    });
    groupsOf.run();
    fromName.addActionListener(e -> {
      if (fromName.getSelectedItem() != null) prefs.put("groupName", String.valueOf(fromName.getSelectedItem()));
    });
    JPanel grow = new JPanel(new FlowLayout(FlowLayout.LEFT));
    grow.add(new JLabel("Program"));
    grow.add(fromApp);
    grow.add(new JLabel("Group"));
    grow.add(fromName);
    grow.setAlignmentX(0f);
    col.add(grow);
    final JComboBox<String> toApp = new JComboBox<String>(apps.toArray(new String[0]));
    toApp.setName("import-target");
    toApp.setSelectedItem(prefs.get("target", "SogniPadd"));
    toApp.addActionListener(e -> prefs.put("target", String.valueOf(toApp.getSelectedItem())));
    JPanel trow = new JPanel(new FlowLayout(FlowLayout.LEFT));
    trow.add(new JLabel("Add into the groups of"));
    trow.add(toApp);
    trow.setAlignmentX(0f);
    col.add(trow);
    final JTextArea output = new JTextArea(14, 60);
    output.setName("import-output");
    output.setEditable(false);
    final JButton go = button("Import", "import-go", null);
    go.addActionListener(e -> {
      String target = String.valueOf(toApp.getSelectedItem());
      go.setEnabled(false);
      output.setText("Scanning…");
      final boolean byFolder = fromFolder.isSelected();
      final String f = folder[0], gApp = String.valueOf(fromApp.getSelectedItem()), gName = fromName.getSelectedItem() == null ? "" : String.valueOf(fromName.getSelectedItem());
      final boolean dp = deep.isSelected(), sk = skip.isSelected();
      Thread t = new Thread(() -> {
        String s = byFolder ? scanFolder(list, f, dp, sk, target) : scanGroup(list, gApp, gName, target);
        said = s;
        javax.swing.SwingUtilities.invokeLater(() -> {
          output.setText(s);
          go.setEnabled(true);
          recount.run();
        });
      }, "pulsekit-wordscan");
      t.start();
      scanning = t;
    });
    recount.run();
    JPanel south = new JPanel(new FlowLayout(FlowLayout.LEFT));
    south.add(go);
    south.add(button("Close", "import-close", d::dispose));
    d.getContentPane().add(col, BorderLayout.NORTH);
    d.getContentPane().add(new JScrollPane(output), BorderLayout.CENTER);
    d.getContentPane().add(south, BorderLayout.SOUTH);
    d.setSize(680, 600);
    d.setLocationRelativeTo(app);
    importer = d;
    d.setVisible(true);
  }

  static JDialog importer;
  /** The scan going on (the scenarios wait for it). */
  static volatile Thread scanning;

  static String rel(String folder, File f) {
    String p = f.getAbsolutePath();
    return p.startsWith(folder) ? p.substring(folder.length()).replaceAll("^[/\\\\]+", "").replace('\\', '/') : f.getName();
  }

  static List<File> texts(File dir, boolean deep) {
    List<File> out = new ArrayList<File>();
    File[] fs = dir.listFiles();
    if (fs == null) return out;
    java.util.Arrays.sort(fs);
    for (File f : fs) {
      if (f.isDirectory()) {
        if (deep) out.addAll(texts(f, true));
      } else if (f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) out.add(f);
    }
    return out;
  }

  /** A folder's texts scanned (those not done yet with Skip already processed); what it did. */
  static String scanFolder(String list, String folder, boolean deep, boolean skip, String target) {
    if (folder == null || folder.isEmpty()) return "Pick a folder first (Browse)";
    try {
      final List<File> all = texts(new File(folder), deep);
      final java.util.Set<String> done = skip ? ChatFolder.done(IMPORT_KEY + folder) : new java.util.HashSet<String>();
      final java.util.Iterator<File> it = all.iterator();
      final List<String> read = new ArrayList<String>();
      PromptVault vault = PromptDb.vault();
      vault.holdSaves();
      WordLists.Scan s;
      try {
        s = WordLists.scan(list, () -> {
          while (it.hasNext()) {
            File f = it.next();
            String r = rel(folder, f);
            if (done.contains(r)) continue;
            try {
              read.add(r);
              return new String[] {f.getName(), new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8), f.getAbsolutePath()};
            } catch (Exception ignored) {
              // left out
            }
          }
          return null;
        }, vault, target, null, null);
      } finally {
        vault.releaseSaves();
      }
      ChatFolder.markDone(IMPORT_KEY + folder, read);
      WordLists.log(list, folder, target, s);
      return s.summary(list, target) + "\n" + String.join("\n", s.lines) + "\n" + s.namesSaid();
    } catch (Exception ex) {
      return "Could not scan: " + ex.getMessage();
    }
  }

  /** A program's group scanned (each section's prompt as a text). */
  static String scanGroup(String list, String fromApp, String group, String target) {
    try {
      PromptVault vault = PromptDb.vault();
      final List<PromptVault.SogniSection> secs = new ArrayList<PromptVault.SogniSection>();
      for (PromptVault.SogniSection x : vault.sogniSections(fromApp)) if (SectionCollection.same(group, x.group)) secs.add(x);
      final java.util.Iterator<PromptVault.SogniSection> it = secs.iterator();
      vault.holdSaves();
      WordLists.Scan s;
      try {
        s = WordLists.scan(list, () -> {
          if (!it.hasNext()) return null;
          PromptVault.SogniSection x = it.next();
          return new String[] {SogniSections.label(x), SectionCollection.formOf(x).prompt};
        }, vault, target, null, null);
      } finally {
        vault.releaseSaves();
      }
      WordLists.log(list, fromApp + "'s group " + group, target, s);
      return s.summary(list, target) + "\n" + String.join("\n", s.lines) + "\n" + s.namesSaid();
    } catch (Exception ex) {
      return "Could not scan: " + ex.getMessage();
    }
  }
}
