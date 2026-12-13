package pulsekit;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JMenuItem;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Utils > Avatar browser / editor (as the phone's): a profile's avatar and action texts with their thumbnails (Render,
 * Picture…; a click opens the original), Include background files and autosend images; Scan (an input folder, a program's
 * group, a batch log) and Results; Search, Saved, ☆; File (Background editor, Action editor); Save as, Import, Export, Save.
 */
final class AvatarEditorWindow {
  private AvatarEditorWindow() {}

  static JDialog last;
  static AvatarDb.Entry shown;
  /** What it said last (the scenarios). */
  static volatile String said = "";
  static JTextField nameField;
  static final Map<String, JTextArea> TEXTS = new HashMap<String, JTextArea>();
  static final Map<String, JLabel> THUMBS = new HashMap<String, JLabel>();
  static JCheckBox withBackground, withAutosend;
  /** The File menu shown last (the scenarios). */
  static JPopupMenu fileMenu;
  /** Render's profile and section, waiting for its picture. */
  static AvatarDb.Entry waitingEntry;
  static String waitingKind;
  /** The scan's results (newest scan). */
  static volatile List<AvatarDb.Entry> lastScan = new ArrayList<AvatarDb.Entry>();
  static final String[] SOURCES = {"Input folder", "Program group", "Batch log"};
  static final String[] TYPES = {"all", "avatar", "action", "random_avatar", "favourites"};

  static File home() {
    return new File(System.getProperty("user.home", "."), ".pulsekit");
  }

  static void say(Pulsekit app, String s) {
    said = s;
    app.setNow(s);
  }

  static void show(final Pulsekit app, AvatarDb.Entry e) {
    if (AvatarDb.dir == null) AvatarDb.dir = new File(home(), "avatar-db");
    if (last != null) last.dispose();
    final AvatarDb.Entry entry = e == null ? new AvatarDb.Entry() : e;
    shown = entry;
    TEXTS.clear();
    THUMBS.clear();
    final JDialog d = new JDialog(app, AvatarDb.TITLE, false);
    last = d;
    d.setName("avatar-editor");
    JPanel col = new JPanel();
    col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
    sources(app, col);
    nameField = new JTextField(entry.name, 30);
    nameField.setName("avatar-editor-name");
    nameField.setToolTipText("Profile name");
    col.add(left(new JLabel("Profile name")));
    col.add(left(nameField));
    // File (the Background and Action tables), Search, Saved, ☆.
    JPanel top = row();
    final JButton file = new JButton("File ▾");
    file.setName("avatar-editor-file");
    file.addActionListener(ev -> {
      JPopupMenu m = new JPopupMenu();
      for (final int kind : new int[] {PromptVault.BACKGROUND_PART, PromptVault.ACTION_PART}) {
        JMenuItem it = new JMenuItem(PartTables.title(kind));
        it.setName("avatar-editor-file:" + kind);
        it.addActionListener(x -> PartTableWindow.show(app, kind));
        m.add(it);
      }
      fileMenu = m;
      m.show(file, 0, file.getHeight());
    });
    top.add(file);
    top.add(button("🔍 Search", "avatar-editor-search", () -> search(app)));
    top.add(button("Saved ▾", "avatar-editor-saved", () -> results(app, AvatarDb.all(), "Saved profiles")));
    final JButton star = new JButton(entry.favourite ? "★" : "☆");
    star.setName("avatar-editor-favourite");
    star.addActionListener(ev -> {
      entry.favourite = !entry.favourite;
      star.setText(entry.favourite ? "★" : "☆");
    });
    top.add(star);
    col.add(top);
    section(app, col, entry, "avatar", "Avatar");
    section(app, col, entry, "action", "Action");
    withBackground = new JCheckBox("Include background files", !entry.get("background").isEmpty() || entry.thumb.containsKey("background"));
    withBackground.setName("avatar-editor-with-background");
    final JButton bg = button("Background", "avatar-editor-background", () -> side(app, entry, "background"));
    withAutosend = new JCheckBox("Include autosend images", !entry.autosend.isEmpty());
    withAutosend.setName("avatar-editor-with-autosend");
    final JButton auto = button("Autosend img", "avatar-editor-autosend", () -> autosend(app, entry));
    bg.setVisible(withBackground.isSelected());
    auto.setVisible(withAutosend.isSelected());
    withBackground.addActionListener(ev -> bg.setVisible(withBackground.isSelected()));
    withAutosend.addActionListener(ev -> auto.setVisible(withAutosend.isSelected()));
    for (java.awt.Component c : new java.awt.Component[] {withBackground, bg, withAutosend, auto}) col.add(left((javax.swing.JComponent) c));
    // Save as, Import, Export.
    JPanel files = row();
    files.add(button("Save as", "avatar-editor-save-as", () -> {
      take(entry);
      String n = entry.name.isEmpty() ? "avatar" : entry.name.replaceAll("[\\\\/:*?\"<>|]", "_");
      File to = WordListsWindow.saveTo(d, n + AvatarDb.PROFILE_EXT);
      if (to == null) return;
      try {
        java.nio.file.Files.write(to.toPath(), AvatarDb.profile(entry).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        say(app, "Saved " + to.getPath());
      } catch (Exception ex) {
        say(app, "Could not save: " + ex.getMessage());
      }
    }));
    files.add(button("Import", "avatar-editor-import", () -> {
      JFileChooser fc = new JFileChooser();
      if (fc.showOpenDialog(d) == JFileChooser.APPROVE_OPTION) importFile(app, fc.getSelectedFile());
    }));
    files.add(button("Export", "avatar-editor-export", () -> {
      File to = exportTo != null ? exportTo : WordListsWindow.saveTo(d, "avatar-editor.zip");
      if (to == null) return;
      try {
        java.nio.file.Files.write(to.toPath(), AvatarDb.zip());
        say(app, "Exported " + AvatarDb.all().size() + " profiles: " + to.getPath());
      } catch (Exception ex) {
        say(app, "Could not export: " + ex.getMessage());
      }
    }));
    col.add(files);
    JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
    south.add(button("Save", "avatar-editor-save", () -> save(app, entry)));
    south.add(button("Close", "avatar-editor-close", d::dispose));
    d.getContentPane().add(new JScrollPane(col), BorderLayout.CENTER);
    d.getContentPane().add(south, BorderLayout.SOUTH);
    d.setSize(720, 820);
    d.setLocationRelativeTo(app);
    d.setVisible(true);
    // A scanned profile's pictures: their thumbnails made now (only thumbnails are kept).
    fillThumbs(entry);
  }

  /** The scenarios: Export's zip (in place of the chooser). */
  static File exportTo;

  static JPanel row() {
    JPanel r = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
    r.setAlignmentX(0f);
    return r;
  }

  static <T extends javax.swing.JComponent> T left(T c) {
    c.setAlignmentX(0f);
    return c;
  }

  static JButton button(String text, String name, Runnable run) {
    return WordListsWindow.button(text, name, run);
  }

  /** A section: its heading, thumbnail (Render, Picture…), text, Entity selector. */
  static void section(final Pulsekit app, JPanel col, final AvatarDb.Entry entry, final String kind, String title) {
    JLabel head = new JLabel(title);
    head.setFont(head.getFont().deriveFont(java.awt.Font.BOLD, 15f));
    col.add(left(head));
    JPanel r = row();
    final JLabel iv = new JLabel();
    iv.setName("avatar-editor-thumb:" + kind);
    iv.setPreferredSize(new Dimension(96, 96));
    iv.setOpaque(true);
    iv.setBackground(new java.awt.Color(0x2A2A2A));
    THUMBS.put(kind, iv);
    setThumb(iv, entry.thumb.get(kind));
    iv.addMouseListener(new java.awt.event.MouseAdapter() {
      @Override
      public void mouseClicked(java.awt.event.MouseEvent ev) {
        openOriginal(app, entry, kind);
      }
    });
    r.add(iv);
    r.add(button("Render", "avatar-editor-render:" + kind, () -> render(app, entry, kind)));
    r.add(button("Picture…", "avatar-editor-picture:" + kind, () -> pick(app, entry, kind)));
    col.add(r);
    final JTextArea t = new JTextArea(entry.get(kind), 6, 60);
    t.setName("avatar-editor-text:" + kind);
    t.setLineWrap(true);
    t.setWrapStyleWord(true);
    TEXTS.put(kind, t);
    col.add(left(new JScrollPane(t)));
    final String[] base = {null};
    final java.util.Set<Integer> off = new java.util.TreeSet<Integer>();
    JPanel tools = row();
    tools.add(button(LogTools.ENTITY_SELECTOR, "avatar-editor-entities:" + kind, () -> {
      if (base[0] == null) base[0] = t.getText();
      LogsScreen.entitySelector(last, base[0], off, t);
    }));
    // Cut into model: a section of the text into the Model collection (a subcollection of its name), as the phone's.
    tools.add(button(AnswerParts.CUT_INTO_MODEL, "avatar-editor-cut:" + kind, () -> cutIntoModel(app, (entry.name.isEmpty() ? title : entry.name) + "_" + title + ".txt", t.getText(), null)));
    // Add to avatars: the section's picture into the Avatars collection (its root or a subcollection).
    tools.add(button("Add to avatars", "avatar-editor-add-avatars:" + kind, () -> {
      String o = entry.orig.get(kind);
      if (o == null || !new File(o).isFile()) {
        say(app, "No picture for the " + kind + " yet: Render or Picture\u2026 first");
        return;
      }
      addToAvatars(app, new File(o), null);
    }));
    col.add(tools);
    // The Action: from the Action table (a row picked, or one at random), linked to its row.
    if (AvatarDb.tableOf(kind) >= 0) tableTools(app, col, entry, kind, t);
  }

  /** Each kind's link line ("Linked: Action table row 12 (Testi_5.txt)"). */
  static final java.util.Map<String, JLabel> LINKS = new java.util.HashMap<String, JLabel>();
  /** Scenarios: the row From table… takes (its id) instead of asking. */
  static volatile Long pickRow;

  /** From <table> table…, Random <kind>, and the link line: the kind's text from the Background or Action table. */
  static void tableTools(final Pulsekit app, JPanel col, final AvatarDb.Entry entry, final String kind, final JTextArea t) {
    final int table = AvatarDb.tableOf(kind);
    final String word = PartTables.word(table);
    JPanel r = row();
    r.add(button("From " + word + " table\u2026", "avatar-editor-from-table:" + kind, () -> pickFrom(app, entry, kind, t, rows(table))));
    r.add(button("Random " + word.toLowerCase(java.util.Locale.ROOT), "avatar-editor-random-table:" + kind, () -> {
      List<PromptVault.PartRow> rows = rows(table);
      if (rows.isEmpty()) say(app, AvatarDb.emptyTable(kind));
      else use(entry, kind, t, AvatarDb.random(rows, new java.util.Random()), rows);
    }));
    col.add(r);
    JLabel linked = new JLabel(AvatarDb.linkSaid(entry, kind, rows(table)));
    linked.setName("avatar-editor-link:" + kind);
    LINKS.put(kind, linked);
    col.add(left(linked));
  }

  static List<PromptVault.PartRow> rows(int table) {
    try {
      return PromptDb.vault().parts(table);
    } catch (Exception ex) {
      return new ArrayList<PromptVault.PartRow>();
    }
  }

  /** The row's text into the kind's field, the entry linked to it. */
  static void use(AvatarDb.Entry entry, String kind, JTextArea t, PromptVault.PartRow row, List<PromptVault.PartRow> rows) {
    if (row == null) return;
    AvatarDb.take(entry, kind, row);
    t.setText(entry.get(kind));
    JLabel l = LINKS.get(kind);
    if (l != null) l.setText(AvatarDb.linkSaid(entry, kind, rows));
  }

  /** From <table> table…: a search and the rows (a double click or Take takes one). */
  static void pickFrom(final Pulsekit app, final AvatarDb.Entry entry, final String kind, final JTextArea t, final List<PromptVault.PartRow> rows) {
    if (rows.isEmpty()) {
      say(app, AvatarDb.emptyTable(kind));
      return;
    }
    if (pickRow != null) {
      for (PromptVault.PartRow r : rows) if (r.id == pickRow) use(entry, kind, t, r, rows);
      return;
    }
    final javax.swing.JDialog d = new javax.swing.JDialog(last, PartTables.word(AvatarDb.tableOf(kind)) + " table", true);
    final javax.swing.JTextField search = new javax.swing.JTextField(30);
    search.setName("avatar-editor-table-search");
    final JLabel count = new JLabel();
    final javax.swing.DefaultListModel<String> model = new javax.swing.DefaultListModel<String>();
    final javax.swing.JList<String> list = new javax.swing.JList<String>(model);
    list.setName("avatar-editor-table-list");
    final List<PromptVault.PartRow> shown = new ArrayList<PromptVault.PartRow>();
    final Runnable fill = () -> {
      List<PromptVault.PartRow> found = PartTables.search(rows, search.getText());
      shown.clear();
      model.clear();
      for (int i = 0; i < found.size() && i < PartTables.SHOWN; i++) {
        shown.add(found.get(i));
        model.addElement("<html>" + PartTables.said(found.get(i)).replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>") + "</html>");
      }
      count.setText(found.size() + " of " + rows.size() + (found.size() > PartTables.SHOWN ? " (the first " + PartTables.SHOWN + " shown: search to narrow)" : ""));
    };
    fill.run();
    search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
      public void insertUpdate(javax.swing.event.DocumentEvent e) {
        fill.run();
      }

      public void removeUpdate(javax.swing.event.DocumentEvent e) {
        fill.run();
      }

      public void changedUpdate(javax.swing.event.DocumentEvent e) {
        fill.run();
      }
    });
    final Runnable takeIt = () -> {
      int i = list.getSelectedIndex();
      if (i < 0) return;
      use(entry, kind, t, shown.get(i), rows);
      d.dispose();
    };
    list.addMouseListener(new java.awt.event.MouseAdapter() {
      @Override
      public void mouseClicked(java.awt.event.MouseEvent ev) {
        if (ev.getClickCount() == 2) takeIt.run();
      }
    });
    JPanel p = new JPanel(new java.awt.BorderLayout(6, 6));
    JPanel top = new JPanel(new java.awt.BorderLayout(6, 6));
    top.add(search, java.awt.BorderLayout.NORTH);
    top.add(count, java.awt.BorderLayout.SOUTH);
    p.add(top, java.awt.BorderLayout.NORTH);
    javax.swing.JScrollPane sp = new javax.swing.JScrollPane(list);
    sp.setPreferredSize(new Dimension(560, 380));
    p.add(sp, java.awt.BorderLayout.CENTER);
    JPanel b = row();
    b.add(button("Take", "avatar-editor-table-take", takeIt));
    b.add(button("Cancel", "avatar-editor-table-cancel", d::dispose));
    p.add(b, java.awt.BorderLayout.SOUTH);
    p.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8));
    d.setContentPane(p);
    d.pack();
    d.setLocationRelativeTo(last);
    d.setVisible(true);
  }

  /** Cut into model: the section picked (`section`: the scenarios') kept as a file and linked into Model › <section>. */
  static void cutIntoModel(Pulsekit app, String name, String text, String section) {
    List<String[]> secs = AnswerParts.sections(text);
    if (secs.isEmpty()) {
      say(app, "No sections (bold headings) in this text to cut");
      return;
    }
    String[] names = new String[secs.size()];
    for (int i = 0; i < names.length; i++) names[i] = secs.get(i)[0];
    Object got = section != null ? section : JOptionPane.showInputDialog(last, "The section goes into the " + AnswerParts.MODEL + " collection, into a subcollection of its name.",
        AnswerParts.CUT_INTO_MODEL, JOptionPane.QUESTION_MESSAGE, null, names, names[0]);
    if (got == null) return;
    String body = null;
    for (String[] sec : secs) if (sec[0].equals(got)) body = sec[1];
    if (body == null) return;
    if (!CollectionsWindow.load()) {
      say(app, "Could not open the DB");
      return;
    }
    MediaCollections.Collection model = MediaCollections.named(AnswerParts.MODEL);
    if (model == null) model = MediaCollections.add(AnswerParts.MODEL);
    MediaCollections.Container k = MediaCollections.kid(model.top, String.valueOf(got));
    String stem = name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "").replaceAll("-avatar$", "");
    String fileName = (stem + " - " + k.name + ".txt").replaceAll("[\\\\/:*?\"<>|]", "_");
    File dir = new File(new File(home(), "model"), k.name.replaceAll("[\\\\/:*?\"<>|]", "_"));
    dir.mkdirs();
    File f = new File(dir, fileName);
    try {
      java.nio.file.Files.write(f.toPath(), body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    } catch (Exception ex) {
      say(app, "Could not write " + fileName + ": " + ex.getMessage());
      return;
    }
    boolean added = MediaCollections.addEntry(k, MediaCollections.KIND_FILE, f.getAbsolutePath(), fileName, f.length());
    CollectionsWindow.save(app);
    say(app, fileName + (added ? " added to " : " is in ") + MediaCollections.path(model, k) + (added ? "" : " already"));
  }

  /** Add to avatars: the picture into the Avatars collection, its root or a subcollection (`sub`: the scenarios'; "" the root). */
  static void addToAvatars(Pulsekit app, File pic, String sub) {
    if (!CollectionsWindow.load()) {
      say(app, "Could not open the DB");
      return;
    }
    MediaCollections.Collection have = MediaCollections.named("Avatars");
    MediaCollections.Collection c = have != null ? have : MediaCollections.add("Avatars");
    String where = sub;
    if (where == null) {
      List<String> rows = new ArrayList<String>();
      rows.add("Avatars (root)");
      List<MediaCollections.Container> subs = MediaCollections.containers(c);
      subs.remove(c.top);
      for (MediaCollections.Container k : subs) rows.add(k.name);
      rows.add("New subcollection\u2026");
      Object got = JOptionPane.showInputDialog(last, "Add " + pic.getName() + " to Avatars", "Add to avatars", JOptionPane.QUESTION_MESSAGE, null, rows.toArray(), rows.get(0));
      if (got == null) return;
      if (got.equals("Avatars (root)")) where = "";
      else if (got.equals("New subcollection\u2026")) {
        where = JOptionPane.showInputDialog(last, "New subcollection in Avatars");
        if (where == null || where.trim().isEmpty()) return;
      } else where = String.valueOf(got);
    }
    MediaCollections.Container k = where.trim().isEmpty() ? c.top : MediaCollections.kid(c.top, where.trim());
    boolean added = MediaCollections.addEntry(k, MediaCollections.KIND_FILE, pic.getAbsolutePath(), pic.getName(), pic.length());
    CollectionsWindow.save(app);
    say(app, pic.getName() + (added ? " added to " : " is in ") + MediaCollections.path(c, k) + (added ? "" : " already"));
  }

  static void pick(Pulsekit app, AvatarDb.Entry e, String kind) {
    JFileChooser fc = new JFileChooser();
    if (fc.showOpenDialog(last) == JFileChooser.APPROVE_OPTION) attach(app, e, kind, fc.getSelectedFile().getAbsolutePath());
  }

  static void setThumb(JLabel iv, String name) {
    File f = AvatarDb.thumbFile(name);
    if (f == null) {
      iv.setIcon(null);
      return;
    }
    try {
      java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(f);
      if (img == null) return;
      double k = Math.min(96.0 / img.getWidth(), 96.0 / img.getHeight());
      iv.setIcon(new ImageIcon(img.getScaledInstance(Math.max(1, (int) (img.getWidth() * k)), Math.max(1, (int) (img.getHeight() * k)), java.awt.Image.SCALE_SMOOTH)));
    } catch (Exception ignored) {
      iv.setIcon(null);
    }
  }

  /** Thumbnails of the profile's pictures that have none yet (a scanned profile's). */
  static void fillThumbs(AvatarDb.Entry e) {
    for (String kind : AvatarDb.KINDS) {
      String o = e.orig.get(kind);
      if (o != null && !o.isEmpty() && AvatarDb.thumbFile(e.thumb.get(kind)) == null) attach(null, e, kind, o);
    }
    for (final String[] a : e.autosend) if (a[0] == null || a[0].isEmpty()) {
      byte[] jpg = PyJav.thumbJpeg(a[1]);
      try {
        if (jpg != null) a[0] = AvatarDb.keepThumb(a[1], jpg);
      } catch (Exception ignored) {
        // none
      }
    }
  }

  /** A picture taken as the kind's: its thumbnail kept, linked to the original. */
  static void attach(Pulsekit app, AvatarDb.Entry e, String kind, String path) {
    byte[] jpg = PyJav.thumbJpeg(path);
    String name = null;
    try {
      if (jpg != null) name = AvatarDb.keepThumb(path, jpg);
    } catch (Exception ignored) {
      // said below
    }
    if (name == null) {
      if (app != null) say(app, "Could not make a thumbnail of " + new File(path).getName());
      return;
    }
    if ("autosend".equals(kind)) e.autosend.add(new String[] {name, path});
    else {
      e.thumb.put(kind, name);
      e.orig.put(kind, path);
      JLabel iv = THUMBS.get(kind);
      if (iv != null && e == shown) setThumb(iv, name);
    }
    if (app != null) say(app, "The " + kind + "'s picture: " + new File(path).getName());
  }

  /** A thumbnail clicked: its full-size original (gone: Browse for it). */
  static void openOriginal(Pulsekit app, AvatarDb.Entry e, String kind) {
    String o = e.orig.get(kind);
    if (o == null && e.thumb.get(kind) == null) {
      say(app, "No picture for the " + kind + " yet: Render or Picture…");
      return;
    }
    if (o != null && new File(o).isFile()) {
      LogsScreen.preview(app, new File(o).getName(), new File(o));
      return;
    }
    if (JOptionPane.showConfirmDialog(last, "The full-size picture" + (o == null ? "" : " " + o) + " is no longer there. Browse for it?", "Original not found",
        JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
    JFileChooser fc = new JFileChooser();
    if (fc.showOpenDialog(last) != JFileChooser.APPROVE_OPTION) return;
    e.orig.put(kind, fc.getSelectedFile().getAbsolutePath());
    LogsScreen.preview(app, fc.getSelectedFile().getName(), fc.getSelectedFile());
  }

  /** Render: the section's text rendered by SogniPadd; its picture becomes the section's. */
  static void render(Pulsekit app, AvatarDb.Entry e, String kind) {
    JTextArea t = TEXTS.get(kind);
    String text = t == null ? e.get(kind) : t.getText();
    if (text.trim().isEmpty()) {
      say(app, "Nothing to render: the " + kind + " text is empty");
      return;
    }
    waitingEntry = e;
    waitingKind = kind;
    app.pyJav.testRender((e.name.isEmpty() ? "Avatar" : e.name) + "_" + kind, text);
  }

  /** A Render's pictures: the first one the waiting section's. True when it was taken. */
  static boolean rendered(List<File> made) {
    if (waitingEntry == null || made == null) return false;
    for (File p : made) {
      if (!Chains.usable(p.getAbsolutePath())) continue;
      AvatarDb.Entry e = waitingEntry;
      String kind = waitingKind;
      waitingEntry = null;
      waitingKind = null;
      final String path = p.getAbsolutePath();
      javax.swing.SwingUtilities.invokeLater(() -> attach(null, e, kind, path));
      return true;
    }
    return false;
  }

  /** The window's fields into the profile. */
  static void take(AvatarDb.Entry e) {
    if (nameField != null) e.name = nameField.getText().trim();
    for (Map.Entry<String, JTextArea> t : TEXTS.entrySet()) e.text.put(t.getKey(), t.getValue().getText());
  }

  /** Save: into the editor's database. */
  static void save(Pulsekit app, AvatarDb.Entry e) {
    take(e);
    if (withBackground != null && !withBackground.isSelected()) {
      e.text.remove("background");
      e.thumb.remove("background");
      e.orig.remove("background");
      e.link.remove("background");
    }
    if (withAutosend != null && !withAutosend.isSelected()) e.autosend.clear();
    if (e.type == null || e.type.isEmpty()) e.type = "avatar";
    try {
      AvatarDb.Entry kept = AvatarDb.save(e.copy());
      e.id = kept.id;
      say(app, "Saved " + (kept.name.isEmpty() ? "the profile" : kept.name) + " in the Avatar editor's database (" + AvatarDb.all().size() + " profiles)");
    } catch (Exception ex) {
      say(app, "Could not save: " + ex.getMessage());
    }
  }

  /** Background: its text and thumbnail, Picture… and Render. */
  static void side(final Pulsekit app, final AvatarDb.Entry e, final String kind) {
    JPanel p = new JPanel();
    p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
    final JLabel iv = new JLabel();
    iv.setPreferredSize(new Dimension(160, 160));
    setThumb(iv, e.thumb.get(kind));
    THUMBS.put(kind, iv);
    p.add(left(iv));
    final JTextArea t = new JTextArea(e.get(kind), 8, 50);
    t.setLineWrap(true);
    t.setWrapStyleWord(true);
    JPanel r = row();
    r.add(button("Render", "avatar-editor-render:" + kind, () -> {
      e.text.put(kind, t.getText());
      render(app, e, kind);
    }));
    r.add(button("Picture…", "avatar-editor-picture:" + kind, () -> pick(app, e, kind)));
    p.add(r);
    p.add(left(new JScrollPane(t)));
    // The background: from the Background table (a row picked, or one at random), linked to its row.
    tableTools(app, p, e, kind, t);
    if (JOptionPane.showConfirmDialog(last, p, "Background", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) e.text.put(kind, t.getText());
  }

  /** Autosend img: the profile's autosend pictures (a click: the original); Picture… adds one. */
  static void autosend(final Pulsekit app, final AvatarDb.Entry e) {
    JPanel p = new JPanel();
    p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
    if (e.autosend.isEmpty()) p.add(new JLabel("No autosend pictures yet: Picture… adds one."));
    for (final String[] a : e.autosend) {
      JButton b = new JButton(new File(a[1]).getName());
      JLabel iv = new JLabel();
      setThumb(iv, a[0]);
      b.setIcon(iv.getIcon());
      b.addActionListener(x -> {
        if (new File(a[1]).isFile()) LogsScreen.preview(app, new File(a[1]).getName(), new File(a[1]));
        else say(app, "The original " + a[1] + " is no longer there");
      });
      p.add(left(b));
    }
    p.add(left(button("Picture…", "avatar-editor-picture:autosend", () -> pick(app, e, "autosend"))));
    JOptionPane.showMessageDialog(last, new JScrollPane(p), "Autosend images", JOptionPane.PLAIN_MESSAGE);
  }

  /** Search: words in a name or a text (* and ?), of a type. */
  static void search(final Pulsekit app) {
    JPanel p = new JPanel(new BorderLayout());
    JTextField t = new JTextField(24);
    JComboBox<String> type = new JComboBox<String>(TYPES);
    p.add(t, BorderLayout.NORTH);
    p.add(type, BorderLayout.SOUTH);
    if (JOptionPane.showConfirmDialog(last, p, "Search profiles", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
    List<AvatarDb.Entry> got = AvatarDb.search(t.getText(), String.valueOf(type.getSelectedItem()));
    results(app, got, "Found: " + got.size());
  }

  static JDialog resultsWin;

  /** The profiles listed (a thumbnail each); a click loads one into the editor, a right click marks it a favourite. */
  static void results(final Pulsekit app, final List<AvatarDb.Entry> list, String title) {
    if (resultsWin != null) resultsWin.dispose();
    final JDialog d = last != null ? new JDialog(last, title, false) : new JDialog(app, title, false);
    resultsWin = d;
    d.setName("avatar-results");
    JPanel col = new JPanel();
    col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
    if (list.isEmpty()) col.add(new JLabel("No profiles."));
    for (int i = 0; i < list.size() && i < 300; i++) {
      final AvatarDb.Entry e = list.get(i);
      final JButton b = new JButton(e.said());
      b.setName("avatar-result:" + i);
      b.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
      if (i < 60) {
        JLabel iv = new JLabel();
        setThumb(iv, e.thumb.containsKey("avatar") ? e.thumb.get("avatar") : e.thumb.get("action"));
        b.setIcon(iv.getIcon());
      }
      b.addActionListener(x -> {
        d.dispose();
        show(app, e);
      });
      b.addMouseListener(new java.awt.event.MouseAdapter() {
        @Override
        public void mousePressed(java.awt.event.MouseEvent ev) {
          if (!ev.isPopupTrigger() && !javax.swing.SwingUtilities.isRightMouseButton(ev)) return;
          e.favourite = !e.favourite;
          b.setText(e.said());
          try {
            AvatarDb.save(e.copy());
          } catch (Exception ignored) {
            // kept in the window
          }
        }
      });
      col.add(left(b));
    }
    d.getContentPane().add(new JScrollPane(col), BorderLayout.CENTER);
    d.setSize(560, 640);
    d.setLocationRelativeTo(last != null ? last : app);
    d.setVisible(true);
  }

  /** Import: a zip (Export's) merged in, or a profile file loaded into the editor. */
  static void importFile(Pulsekit app, File f) {
    try {
      if (f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".zip")) {
        int n;
        try (java.io.InputStream in = new java.io.FileInputStream(f)) {
          n = AvatarDb.unzip(in);
        }
        say(app, n == 0 ? f.getName() + " has no Avatar editor profiles" : "Imported " + n + (n == 1 ? " profile" : " profiles") + " from " + f.getName());
      } else {
        AvatarDb.Entry p = AvatarDb.readProfile(new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8));
        say(app, p == null ? f.getName() + " is not an avatar profile" : "Loaded the profile " + p.name);
        if (p != null) show(app, p);
      }
    } catch (Exception ex) {
      say(app, "Could not import " + f.getName() + ": " + ex.getMessage());
    }
  }

  /** Above the sections: the source (an input folder, a program's group, a batch log entry), Scan and Results. */
  static void sources(final Pulsekit app, JPanel col) {
    final java.util.prefs.Preferences prefs = java.util.prefs.Preferences.userRoot().node("pulsekit/avatarscan");
    final JComboBox<String> source = new JComboBox<String>(SOURCES);
    source.setName("avatar-scan-source");
    source.setSelectedIndex(Math.min(SOURCES.length - 1, prefs.getInt("source", 0)));
    final String[] folder = {prefs.get("folder", "")};
    final JLabel folderName = new JLabel(folder[0].isEmpty() ? "(no folder)" : folder[0]);
    final JCheckBox deep = new JCheckBox("Include subfolders", prefs.getBoolean("deep", false));
    final JPanel folderPart = row();
    folderPart.add(button("Browse", "avatar-scan-browse", () -> {
      JFileChooser fc = new JFileChooser(folder[0].isEmpty() ? null : new File(folder[0]));
      fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
      if (fc.showOpenDialog(last) != JFileChooser.APPROVE_OPTION) return;
      folder[0] = fc.getSelectedFile().getAbsolutePath();
      folderName.setText(folder[0]);
      prefs.put("folder", folder[0]);
    }));
    folderPart.add(folderName);
    folderPart.add(deep);
    final List<String> apps = new ArrayList<String>();
    try {
      apps.addAll(PromptDb.vault().sogniSectionApps());
    } catch (Exception ignored) {
      // none
    }
    if (!apps.contains("SogniPadd")) apps.add(0, "SogniPadd");
    final JComboBox<String> fromApp = new JComboBox<String>(apps.toArray(new String[0]));
    final JComboBox<String> fromGroup = new JComboBox<String>();
    final Runnable groupsOf = () -> {
      fromGroup.removeAllItems();
      try {
        for (String g : SogniSections.groupNames(PromptDb.vault().sogniSections(String.valueOf(fromApp.getSelectedItem())))) fromGroup.addItem(g);
      } catch (Exception ignored) {
        // none
      }
    };
    fromApp.addActionListener(ev -> groupsOf.run());
    groupsOf.run();
    final JPanel groupPart = row();
    groupPart.add(fromApp);
    groupPart.add(fromGroup);
    final List<Logs.Entry> logs = new ArrayList<Logs.Entry>();
    try {
      for (Logs.Entry le : Logs.entries(BatchLog.TYPE)) {
        logs.add(le);
        if (logs.size() >= 60) break;
      }
    } catch (Exception ignored) {
      // none
    }
    List<String> titles = new ArrayList<String>();
    for (Logs.Entry le : logs) titles.add(le.title);
    if (titles.isEmpty()) titles.add("(no batch logs)");
    final JComboBox<String> fromLog = new JComboBox<String>(titles.toArray(new String[0]));
    final JPanel logPart = row();
    logPart.add(fromLog);
    final Runnable showPart = () -> {
      int s = source.getSelectedIndex();
      folderPart.setVisible(s == 0);
      groupPart.setVisible(s == 1);
      logPart.setVisible(s == 2);
      if (last != null) last.getContentPane().revalidate();
    };
    source.addActionListener(ev -> {
      prefs.putInt("source", source.getSelectedIndex());
      showPart.run();
    });
    final JLabel status = new JLabel(lastScan.isEmpty() ? " " : "Last scan: " + lastScan.size() + " found");
    status.setName("avatar-scan-status");
    JPanel scanRow = row();
    scanRow.add(source);
    scanRow.add(button("Scan", "avatar-scan", () -> {
      int s = source.getSelectedIndex();
      prefs.putBoolean("deep", deep.isSelected());
      List<AvatarDb.Entry> got;
      String what;
      try {
        if (s == 0) {
          if (folder[0].isEmpty()) {
            say(app, "Browse for a folder first");
            return;
          }
          what = folder[0];
          Map<String, String> files = new java.util.LinkedHashMap<String, String>();
          walk(new File(folder[0]), deep.isSelected(), files);
          got = AvatarScan.fromFiles(files, AvatarEditorWindow::read);
        } else if (s == 1) {
          if (fromGroup.getSelectedItem() == null) {
            say(app, "The program has no groups");
            return;
          }
          what = fromApp.getSelectedItem() + "'s group " + fromGroup.getSelectedItem();
          List<PromptVault.SogniSection> in = new ArrayList<PromptVault.SogniSection>();
          for (PromptVault.SogniSection x : PromptDb.vault().sogniSections(String.valueOf(fromApp.getSelectedItem()))) if (SectionCollection.same(String.valueOf(fromGroup.getSelectedItem()), x.group)) in.add(x);
          got = AvatarScan.fromSections(in);
        } else {
          if (logs.isEmpty()) {
            say(app, "No batch logs yet");
            return;
          }
          Logs.Entry le = logs.get(Math.max(0, fromLog.getSelectedIndex()));
          what = le.title;
          got = AvatarScan.fromFiles(BatchLog.files(Logs.text(le)), AvatarEditorWindow::read);
        }
      } catch (Exception ex) {
        got = new ArrayList<AvatarDb.Entry>();
        what = "the source";
      }
      lastScan = got;
      status.setText("Scanned " + what + ": " + got.size() + (got.size() == 1 ? " profile" : " profiles"));
      say(app, status.getText());
    }));
    scanRow.add(button("Results", "avatar-scan-results", () -> results(app, lastScan, AvatarEditorWindow.RESULTS_TITLE + " · " + lastScan.size())));
    col.add(scanRow);
    col.add(folderPart);
    col.add(groupPart);
    col.add(logPart);
    col.add(left(status));
    showPart.run();
  }

  static final String RESULTS_TITLE = "Pick a file to open";

  static void walk(File dir, boolean deep, Map<String, String> out) {
    File[] fs = dir.listFiles();
    if (fs == null) return;
    java.util.Arrays.sort(fs);
    for (File f : fs) {
      if (f.isDirectory()) {
        if (deep) walk(f, true, out);
      } else out.put(f.getName(), f.getAbsolutePath());
    }
  }

  static String read(String where) {
    try {
      File f = where == null ? null : new File(where);
      return f != null && f.isFile() ? new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8) : null;
    } catch (Exception ex) {
      return null;
    }
  }
}
