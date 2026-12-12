package pulsekit;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;

/**
 * Utils > Auto-exclude list (as the phone's): a new word (or a conversion: ugly=beautiful; horrible= cuts the rest of
 * the sentence; horr* any letters) added at the top; each word On / Off, Edit (built-in ones too: the new one added in
 * its place) and Delete; Save keeps the edits (a backup of the list before), Restore a backup, Save as writes a file.
 */
final class AutoExcludeWindow {
  private AutoExcludeWindow() {}

  static final String EDITS = "auto-exclude-edits.txt";
  static JDialog last;
  /** What it said last (the scenarios). */
  static volatile String said = "";
  /** The scenarios: an Edit's new word in place of the question. */
  static String editTo;

  static File dir() {
    return new File(new File(System.getProperty("user.home", "."), ".pulsekit"), "sogni");
  }

  /** The edits read (Pulsekit's start, and the window's). */
  static void load() {
    try {
      File f = new File(dir(), EDITS);
      TextReady.readEdits(f.isFile() ? new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8") : "");
    } catch (Exception ignored) {
      // the built-in list as it is
    }
  }

  static boolean save() {
    try {
      File d = dir();
      d.mkdirs();
      File f = new File(d, EDITS);
      // The list as it was: a backup of its own (the newest ten kept).
      if (f.isFile() && f.length() > 0) {
        File backups = new File(d, "auto-exclude-backups");
        backups.mkdirs();
        String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(new java.util.Date());
        java.nio.file.Files.copy(f.toPath(), new File(backups, "auto-exclude-" + stamp + ".txt").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        File[] all = backups.listFiles();
        if (all != null && all.length > 10) {
          java.util.Arrays.sort(all);
          for (int k = 0; k < all.length - 10; k++) all[k].delete();
        }
      }
      java.nio.file.Files.write(f.toPath(), TextReady.editsText().getBytes("UTF-8"));
      return true;
    } catch (Exception ex) {
      return false;
    }
  }

  static void show(final Pulsekit app) {
    load();
    if (last != null) last.dispose();
    final List<String> added = new ArrayList<String>(TextReady.ADDED_WORDS), off = new ArrayList<String>(TextReady.OFF_WORDS);
    final List<String> deleted = new ArrayList<String>(TextReady.DELETED_WORDS), removed = new ArrayList<String>(TextReady.REMOVED_WORDS);
    final JDialog d = new JDialog(app, TextReady.AUTO_WORDS_TITLE, false);
    last = d;
    d.setName("auto-exclude");
    final JTextField word = new JTextField(24);
    word.setName("words-new");
    final JTextField search = new JTextField(14);
    search.setName("words-search");
    final JLabel count = new JLabel(" ");
    count.setName("words-count");
    final DefaultListModel<String> model = new DefaultListModel<String>();
    final JList<String> list = new JList<String>(model);
    list.setName("words-list");
    // {word, "+" added on, "~" added off, "" built-in on, "-" built-in off}
    final List<String[]> shown = new ArrayList<String[]>();
    final Runnable fill = () -> {
      List<String[]> items = new ArrayList<String[]>();
      for (String w : added) items.add(new String[] {w, "+"});
      for (String w : off) items.add(new String[] {w, "~"});
      for (String w : TextReady.builtInWords()) if (!removed.contains(w)) items.add(new String[] {w, deleted.contains(w) ? "-" : ""});
      java.util.Collections.sort(items, (x, y) -> {
        int c = x[0].compareToIgnoreCase(y[0]);
        return c != 0 ? c : x[0].compareTo(y[0]);
      });
      int on = 0;
      for (String[] it : items) if (it[1].equals("+") || it[1].isEmpty()) on++;
      String q = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
      shown.clear();
      model.clear();
      for (String[] it : items) {
        if (!q.isEmpty() && !it[0].toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
        shown.add(it);
        boolean isOn = it[1].equals("+") || it[1].isEmpty(), mine = it[1].equals("+") || it[1].equals("~");
        model.addElement(it[0] + (mine ? "  (added)" : "") + (isOn ? "" : "  (off)"));
      }
      count.setText(on + " of " + items.size() + " on" + (added.isEmpty() && off.isEmpty() ? "" : " (" + (added.size() + off.size()) + " added)") + (q.isEmpty() ? "" : "; " + shown.size() + " with \"" + q + "\""));
    };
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
    JButton add = WordListsWindow.button("Add", "words-add", () -> {
      String w = word.getText().trim();
      if (w.isEmpty()) return;
      boolean there = false, wasOff = false;
      for (String x : added) there |= x.equalsIgnoreCase(w);
      for (String x : TextReady.builtInWords()) there |= x.equalsIgnoreCase(w) && !removed.contains(x);
      for (String x : off) wasOff |= x.equalsIgnoreCase(w);
      for (String x : deleted) wasOff |= x.equalsIgnoreCase(w);
      deleted.remove(w);
      off.remove(w);
      if (!there) added.add(0, w);
      said = there ? (wasOff ? "\"" + w + "\" was in the list already (switched off): on again" : "\"" + w + "\" is in the list already") : "Added \"" + w + "\" to the list (Save keeps it)";
      app.setNow(said);
      word.setText("");
      fill.run();
    });
    word.addActionListener(e -> add.doClick());
    final java.util.function.Supplier<String[]> picked = () -> {
      int at = list.getSelectedIndex();
      return at >= 0 && at < shown.size() ? shown.get(at) : null;
    };
    JButton toggle = WordListsWindow.button("On / Off", "words-toggle", () -> {
      String[] it = picked.get();
      if (it == null) return;
      if (it[1].equals("+")) {
        added.remove(it[0]);
        off.add(it[0]);
      } else if (it[1].equals("~")) {
        off.remove(it[0]);
        added.add(it[0]);
      } else if (it[1].isEmpty()) deleted.add(it[0]);
      else deleted.remove(it[0]);
      fill.run();
    });
    // Edit: any word (a built-in one edited: out of the list, the new one added in its place, on or off as it was).
    JButton edit = WordListsWindow.button("Edit", "words-edit", () -> {
      String[] it = picked.get();
      if (it == null) return;
      String now = editTo != null ? editTo : JOptionPane.showInputDialog(d, "Edit", it[0]);
      if (now == null || now.trim().isEmpty() || now.trim().equals(it[0])) return;
      now = now.trim();
      boolean mine = it[1].equals("+") || it[1].equals("~"), isOn = it[1].equals("+") || it[1].isEmpty();
      if (mine) {
        List<String> in = it[1].equals("+") ? added : off;
        int at = in.indexOf(it[0]);
        if (at >= 0) in.set(at, now);
      } else {
        if (!deleted.contains(it[0])) deleted.add(it[0]);
        if (!removed.contains(it[0])) removed.add(it[0]);
        if (!added.contains(now) && !off.contains(now)) (isOn ? added : off).add(0, now);
      }
      fill.run();
    });
    list.addMouseListener(new java.awt.event.MouseAdapter() {
      @Override
      public void mouseClicked(java.awt.event.MouseEvent e) {
        if (e.getClickCount() == 2) edit.doClick();
      }
    });
    JButton del = WordListsWindow.button("Delete", "words-delete", () -> {
      String[] it = picked.get();
      if (it == null) return;
      if (it[1].equals("+") || it[1].equals("~")) {
        added.remove(it[0]);
        off.remove(it[0]);
      } else {
        if (!deleted.contains(it[0])) deleted.add(it[0]);
        if (!removed.contains(it[0])) removed.add(it[0]);
      }
      fill.run();
    });
    JButton saveB = WordListsWindow.button("Save", "words-save", () -> {
      TextReady.ADDED_WORDS.clear();
      TextReady.ADDED_WORDS.addAll(added);
      TextReady.OFF_WORDS.clear();
      TextReady.OFF_WORDS.addAll(off);
      TextReady.DELETED_WORDS.clear();
      TextReady.DELETED_WORDS.addAll(deleted);
      TextReady.REMOVED_WORDS.clear();
      TextReady.REMOVED_WORDS.addAll(removed);
      said = save() ? "Word list saved: Auto-exclude works by it now (the list before kept as a backup)" : "Word list: could not be saved";
      app.setNow(said);
    });
    JButton saveAs = WordListsWindow.button("Save as", "words-save-as", () -> {
      StringBuilder sb = new StringBuilder();
      for (String w : added) sb.append(w).append('\n');
      for (String w : TextReady.builtInWords()) if (!deleted.contains(w)) sb.append(w).append('\n');
      File to = WordListsWindow.saveTo(d, "auto-exclude-words.txt");
      if (to == null) return;
      try {
        java.nio.file.Files.write(to.toPath(), sb.toString().getBytes("UTF-8"));
        said = "Saved " + to.getPath();
      } catch (Exception ex) {
        said = "Could not save: " + ex.getMessage();
      }
      app.setNow(said);
    });
    JButton restore = WordListsWindow.button("Restore", "words-restore-backup", () -> {
      File[] all = new File(dir(), "auto-exclude-backups").listFiles();
      if (all == null || all.length == 0) {
        JOptionPane.showMessageDialog(d, "No backups yet: Save makes one of the list before");
        return;
      }
      java.util.Arrays.sort(all);
      String[] rows = new String[all.length];
      for (int k = 0; k < all.length; k++) rows[k] = all[all.length - 1 - k].getName().replace("auto-exclude-", "").replace(".txt", "");
      Object got = JOptionPane.showInputDialog(d, "Restore a backup (Save keeps it)", "Restore", JOptionPane.QUESTION_MESSAGE, null, rows, rows[0]);
      if (got == null) return;
      File f = new File(new File(dir(), "auto-exclude-backups"), "auto-exclude-" + got + ".txt");
      List<String> a0 = new ArrayList<String>(TextReady.ADDED_WORDS), o0 = new ArrayList<String>(TextReady.OFF_WORDS), d0 = new ArrayList<String>(TextReady.DELETED_WORDS),
          r0 = new ArrayList<String>(TextReady.REMOVED_WORDS);
      try {
        TextReady.readEdits(new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8"));
        added.clear();
        added.addAll(TextReady.ADDED_WORDS);
        off.clear();
        off.addAll(TextReady.OFF_WORDS);
        deleted.clear();
        deleted.addAll(TextReady.DELETED_WORDS);
        removed.clear();
        removed.addAll(TextReady.REMOVED_WORDS);
      } catch (Exception ex) {
        JOptionPane.showMessageDialog(d, "Could not read the backup");
      }
      // (Not used until Save.)
      TextReady.ADDED_WORDS.clear();
      TextReady.ADDED_WORDS.addAll(a0);
      TextReady.OFF_WORDS.clear();
      TextReady.OFF_WORDS.addAll(o0);
      TextReady.DELETED_WORDS.clear();
      TextReady.DELETED_WORDS.addAll(d0);
      TextReady.REMOVED_WORDS.clear();
      TextReady.REMOVED_WORDS.addAll(r0);
      fill.run();
    });
    JButton close = WordListsWindow.button("Close", "words-close", d::dispose);
    JPanel north = new JPanel(new BorderLayout());
    north.add(new JLabel("<html><body style='width:520px'>A word leaves its sentence out; horr* any letters after horr. A conversion: ugly=beautiful puts beautiful for ugly; "
        + "horrible= cuts horrible and the rest of its sentence. Off: kept in the list, not used. Edit: a double click.</body></html>"), BorderLayout.NORTH);
    JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
    addRow.add(word);
    addRow.add(add);
    addRow.add(new JLabel("🔍"));
    addRow.add(search);
    north.add(addRow, BorderLayout.CENTER);
    north.add(count, BorderLayout.SOUTH);
    JPanel south = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
    for (JButton b : new JButton[] {toggle, edit, del, saveB, saveAs, restore, close}) south.add(b);
    d.getContentPane().add(north, BorderLayout.NORTH);
    d.getContentPane().add(new JScrollPane(list), BorderLayout.CENTER);
    d.getContentPane().add(south, BorderLayout.SOUTH);
    fill.run();
    d.setSize(640, 560);
    d.setLocationRelativeTo(app);
    d.setVisible(true);
  }

  /** The list in the window's order (the scenarios). */
  static List<String> shownWords() {
    List<String> out = new ArrayList<String>();
    JList<?> l = last == null ? null : find(last.getContentPane(), "words-list");
    if (l != null) for (int i = 0; i < l.getModel().getSize(); i++) out.add(String.valueOf(l.getModel().getElementAt(i)));
    return out;
  }

  static JList<?> find(java.awt.Container c, String name) {
    for (java.awt.Component k : c.getComponents()) {
      if (k instanceof JList && name.equals(k.getName())) return (JList<?>) k;
      if (k instanceof java.awt.Container) {
        JList<?> got = find((java.awt.Container) k, name);
        if (got != null) return got;
      }
    }
    return null;
  }
}
