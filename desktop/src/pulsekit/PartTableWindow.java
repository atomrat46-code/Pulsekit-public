package pulsekit;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Background editor and Action editor (as the phone's, from the Avatar editor's File menu; here File > Background
 * editor / Action editor until the desktop has the Avatar editor): the database's Background or Action table. A
 * search, the rows (a double click edits one, a selection is what Extract and Delete take), Select all, Extract
 * (the selected rows, or all found, into a zip) and Delete.
 */
final class PartTableWindow {
  private PartTableWindow() {}

  /** What it said last (the scenarios). */
  static volatile String said = "";
  /** The window shown last (the scenarios). */
  static JDialog last;
  /** The scenarios' zip: written here, no chooser asked. */
  static File zipTo;

  static void show(JFrame owner, int kind) {
    if (last != null) last.dispose();
    final JDialog d = new JDialog(owner, PartTables.title(kind), false);
    last = d;
    d.setName("part-table:" + kind);
    final JTextField term = new JTextField(30);
    term.setName("part-table-term");
    final DefaultListModel<String> model = new DefaultListModel<String>();
    final JList<String> list = new JList<String>(model);
    list.setName("part-table-list");
    final JLabel count = new JLabel(" ");
    count.setName("part-table-count");
    final List<PromptVault.PartRow> shown = new ArrayList<PromptVault.PartRow>();
    final List<PromptVault.PartRow> all = new ArrayList<PromptVault.PartRow>();
    // (The rows the search found: Extract's with none selected.)
    final List<PromptVault.PartRow> foundRows = new ArrayList<PromptVault.PartRow>();
    final Runnable fill = () -> {
      all.clear();
      foundRows.clear();
      shown.clear();
      model.clear();
      try {
        all.addAll(PromptDb.vault().parts(kind));
      } catch (Exception ex) {
        said = "Could not open the database: " + ex.getMessage();
      }
      List<PromptVault.PartRow> found = PartTables.search(all, term.getText());
      foundRows.addAll(found);
      for (int i = 0; i < found.size() && i < PartTables.SHOWN; i++) {
        shown.add(found.get(i));
        model.addElement(PartTables.said(found.get(i)).replace('\n', ' '));
      }
      count.setText(found.size() + " of " + all.size() + (found.size() > PartTables.SHOWN ? " (the first " + PartTables.SHOWN + " shown; search to narrow)" : "")
          + (all.isEmpty() ? " · SogniChat's " + (kind == PromptVault.ACTION_PART ? "Process actions (Avatar tab)" : "Process backgrounds only (bg tab)") + " fills it" : ""));
      d.setTitle(PartTables.title(kind) + " · " + all.size());
    };
    JButton search = new JButton("Search");
    search.setName("part-table-search");
    search.addActionListener(e -> fill.run());
    term.addActionListener(e -> fill.run());
    list.addMouseListener(new java.awt.event.MouseAdapter() {
      @Override
      public void mouseClicked(java.awt.event.MouseEvent e) {
        int at = list.locationToIndex(e.getPoint());
        if (e.getClickCount() == 2 && at >= 0 && at < shown.size()) edit(d, kind, shown.get(at), fill);
      }
    });
    JButton selectAll = new JButton("Select all");
    selectAll.setName("part-table-select-all");
    selectAll.addActionListener(e -> {
      if (model.size() > 0) list.setSelectionInterval(0, model.size() - 1);
    });
    JButton extract = new JButton("Extract");
    extract.setName("part-table-extract");
    extract.addActionListener(e -> extract(d, kind, picked(list, shown), foundRows));
    JButton delete = new JButton("Delete");
    delete.setName("part-table-delete");
    delete.addActionListener(e -> {
      List<PromptVault.PartRow> rows = picked(list, shown);
      if (rows.isEmpty()) {
        said = "Select the rows to delete first";
        JOptionPane.showMessageDialog(d, said);
        return;
      }
      if (zipTo == null && JOptionPane.showConfirmDialog(d, "Delete " + rows.size() + (rows.size() == 1 ? " row" : " rows") + " from the " + PartTables.word(kind) + " table? This can't be undone.",
          "Delete", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
      List<Long> ids = new ArrayList<Long>();
      for (PromptVault.PartRow r : rows) ids.add(r.id);
      try {
        int n = PromptDb.vault().removeParts(ids);
        said = "Deleted " + n + (n == 1 ? " row" : " rows");
      } catch (Exception ex) {
        said = "Could not delete: " + ex.getMessage();
      }
      fill.run();
    });
    JButton close = new JButton("Close");
    close.addActionListener(e -> d.dispose());
    JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
    top.add(term);
    top.add(search);
    JPanel bottom = new JPanel(new BorderLayout());
    bottom.add(count, BorderLayout.NORTH);
    JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT));
    for (JButton b : new JButton[] {selectAll, extract, delete, close}) tools.add(b);
    bottom.add(tools, BorderLayout.SOUTH);
    d.getContentPane().add(top, BorderLayout.NORTH);
    d.getContentPane().add(new JScrollPane(list), BorderLayout.CENTER);
    d.getContentPane().add(bottom, BorderLayout.SOUTH);
    fill.run();
    d.setSize(720, 520);
    d.setLocationRelativeTo(owner);
    d.setVisible(true);
  }

  static List<PromptVault.PartRow> picked(JList<String> list, List<PromptVault.PartRow> shown) {
    List<PromptVault.PartRow> out = new ArrayList<PromptVault.PartRow>();
    for (int i : list.getSelectedIndices()) if (i < shown.size()) out.add(shown.get(i));
    return out;
  }

  /** A row in an editor of its own: Save keeps the text. */
  static void edit(JDialog owner, int kind, PromptVault.PartRow r, Runnable refill) {
    JTextArea text = new JTextArea(r.text, 16, 60);
    text.setLineWrap(true);
    text.setWrapStyleWord(true);
    JPanel p = new JPanel(new BorderLayout());
    if (r.source != null && !r.source.isEmpty()) p.add(new JLabel("From " + r.source), BorderLayout.NORTH);
    p.add(new JScrollPane(text), BorderLayout.CENTER);
    if (JOptionPane.showConfirmDialog(owner, p, PartTables.word(kind) + " " + r.id, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
    try {
      said = PromptDb.vault().updatePart(r.id, text.getText()) ? "Saved" : "It is not in the table any more";
    } catch (Exception ex) {
      said = "Could not save: " + ex.getMessage();
    }
    refill.run();
  }

  /** Extract: the selected rows (none selected: all the search found) into a zip picked (background-table.zip, action-table.zip). */
  static void extract(JDialog owner, int kind, List<PromptVault.PartRow> picked, List<PromptVault.PartRow> all) {
    List<PromptVault.PartRow> rows = picked.isEmpty() ? all : picked;
    if (rows.isEmpty()) {
      said = "The " + PartTables.word(kind) + " table is empty";
      JOptionPane.showMessageDialog(owner, said);
      return;
    }
    File to = zipTo;
    if (to == null) {
      javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
      fc.setSelectedFile(new File(PartTables.zipName(kind)));
      if (fc.showSaveDialog(owner) != javax.swing.JFileChooser.APPROVE_OPTION) return;
      to = fc.getSelectedFile();
    }
    try (java.io.OutputStream out = new java.io.BufferedOutputStream(new java.io.FileOutputStream(to))) {
      PartTables.zipTo(rows, out);
      said = "Extracted " + rows.size() + (picked.isEmpty() ? "" : " selected") + (rows.size() == 1 ? " row: " : " rows: ") + to.getPath();
    } catch (Exception ex) {
      said = "Could not extract: " + ex.getMessage();
    }
    if (zipTo == null) JOptionPane.showMessageDialog(owner, said);
  }
}
