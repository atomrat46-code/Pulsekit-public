package pulsekit;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;

/**
 * File > Logs: the log entries (Logs) of the type picked, the newest first. A click shows the
 * entry; its text can be selected and copied (Copy: the selected part, or the whole entry), the
 * entries picked (Export) or all of the list (Export all) exported into one text file, or deleted.
 * A right click on an entry: Open or Delete; on the type: Clear all its logs (asked first).
 */
final class LogsScreen {
    /** The files the entry shown names (a Batches entry's): name -> where. */
    static java.util.Map<String, String> shownFiles = java.util.Collections.<String, String>emptyMap();
    /** The preview last opened (the tests). */
    static String previewed;

    /** A file a batch log names: Image preview, Video preview or Text preview. */
    static void preview(Pulsekit app, String name, File f) {
        previewed = name;
        if (!f.isFile()) {
            app.setNow(name + " is gone from " + f.getParent());
            return;
        }
        int kind = MediaDir.kind(name);
        if (kind == MediaDir.PICTURE) {
            PyJav.titleNext = "Image preview";
            java.util.List<File> one = new java.util.ArrayList<File>();
            one.add(f);
            app.pyJav.offerPictures(one);
            PyJav.titleNext = null;
        } else if (kind == MediaDir.VIDEO) {
            PyJav.titleNext = "Video preview";
            app.pyJav.offerVideo(f, 1);
            PyJav.titleNext = null;
        } else if (kind == MediaDir.SOUND) {
            app.pyJav.offerAudio(f);
        } else {
            try {
                javax.swing.JTextArea t = new javax.swing.JTextArea(new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8), 20, 60);
                t.setEditable(false);
                t.setLineWrap(true);
                t.setWrapStyleWord(true);
                t.setName("logs-text-preview");
                javax.swing.JOptionPane.showMessageDialog(app, new javax.swing.JScrollPane(t), "Text preview: " + name, javax.swing.JOptionPane.PLAIN_MESSAGE);
            } catch (Exception ex) {
                app.setNow("Could not read " + name);
            }
        }
    }

    private LogsScreen() {}

    /** The type shown last. */
    static String type = Logs.ALL;

    static void show(final Pulsekit app) {
        final JDialog dialog = new JDialog(app, "Logs", true);
        dialog.setName("logs");
        final String[] types = new String[Logs.TYPES.length + 1];
        types[0] = Logs.ALL;
        System.arraycopy(Logs.TYPES, 0, types, 1, Logs.TYPES.length);
        final JComboBox<String> pick = new JComboBox<String>(types);
        pick.setName("logs-type");
        pick.setSelectedItem(type);
        // Each type with how many entries it has: "Program runs (12)" (counted when the list opens).
        pick.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean focus) {
                return super.getListCellRendererComponent(l, v + " (" + Logs.entries(String.valueOf(v)).size() + ")", i, sel, focus);
            }
        });
        final JLabel state = new JLabel();
        state.setName("logs-state");
        final DefaultListModel<Logs.Entry> model = new DefaultListModel<Logs.Entry>();
        final JList<Logs.Entry> list = new JList<Logs.Entry>(model);
        list.setName("logs-list");
        list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        list.setCellRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean focus) {
                return super.getListCellRendererComponent(l, v instanceof Logs.Entry ? ((Logs.Entry) v).label() : v, i, sel, focus);
            }
        });
        final JTextArea text = new JTextArea();
        text.setName("logs-text");
        text.setEditable(false);
        text.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 12));
        final Runnable fill = () -> {
            type = String.valueOf(pick.getSelectedItem());
            model.clear();
            for (Logs.Entry e : Logs.entries(type)) model.addElement(e);
            text.setText(model.isEmpty() ? Logs.EMPTY : "");
            state.setText(model.size() + " entries" + (Logs.on() ? "" : "  \u2014  Logging is off (General settings > Logging on): only failed runs are written"));
            if (!model.isEmpty()) list.setSelectedIndex(0);
        };
        list.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            Logs.Entry at = list.getSelectedValue();
            if (at == null) return;
            // Batches: the hidden lines (where its files are) left out; a click on a file's name opens its preview.
            String all = Logs.text(at);
            shownFiles = BatchLog.TYPE.equals(at.type) ? BatchLog.files(all) : java.util.Collections.<String, String>emptyMap();
            text.setText(BatchLog.TYPE.equals(at.type) ? BatchLog.shown(all) : all);
            text.setCaretPosition(0);
        });
        pick.addActionListener(e -> fill.run());
        text.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent ev) {
                if (ev.getButton() != java.awt.event.MouseEvent.BUTTON1 || shownFiles.isEmpty()) return;
                @SuppressWarnings("deprecation") int at = text.viewToModel(ev.getPoint());
                String all = text.getText();
                for (java.util.Map.Entry<String, String> f : shownFiles.entrySet()) {
                    for (int i = BatchLog.nameAt(all, f.getKey(), 0); i >= 0; i = BatchLog.nameAt(all, f.getKey(), i + f.getKey().length())) {
                        if (at >= i && at <= i + f.getKey().length()) {
                            preview(app, f.getKey(), new File(f.getValue()));
                            return;
                        }
                    }
                }
            }
        });
        // A right click on an entry: Open or Delete; on the type: Clear all its logs (asked first).
        list.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent ev) {
                popup(ev);
            }

            @Override
            public void mouseReleased(java.awt.event.MouseEvent ev) {
                popup(ev);
            }

            void popup(java.awt.event.MouseEvent ev) {
                if (!ev.isPopupTrigger()) return;
                int at = list.locationToIndex(ev.getPoint());
                if (at < 0) return;
                if (!list.isSelectedIndex(at)) list.setSelectedIndex(at);
                entryMenu(app, dialog, list, fill).show(list, ev.getX(), ev.getY());
            }
        });
        java.awt.event.MouseAdapter typeClick = new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent ev) {
                popup(ev);
            }

            @Override
            public void mouseReleased(java.awt.event.MouseEvent ev) {
                popup(ev);
            }

            void popup(java.awt.event.MouseEvent ev) {
                if (!ev.isPopupTrigger()) return;
                java.awt.Point p = javax.swing.SwingUtilities.convertPoint(ev.getComponent(), ev.getPoint(), pick);
                typeMenu(app, dialog, fill).show(pick, p.x, p.y);
            }
        };
        // The box's own parts (its arrow) take the clicks too.
        pick.addMouseListener(typeClick);
        for (java.awt.Component c : pick.getComponents()) c.addMouseListener(typeClick);
        JButton refresh = new JButton("Refresh");
        refresh.setName("logs-refresh");
        refresh.addActionListener(e -> fill.run());
        JButton copy = new JButton("Copy");
        copy.setName("logs-copy");
        copy.setToolTipText("The part of the entry selected, or the whole entry");
        copy.addActionListener(e -> {
            String part = text.getSelectedText();
            String all = part != null && part.length() > 0 ? part : text.getText();
            try {
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(all), null);
                app.setNow("Copied " + all.length() + " characters of the log");
            } catch (Exception ex) {
                app.setNow("Cannot copy: " + ex.getMessage());
            }
        });
        JButton export = new JButton("Export\u2026");
        export.setName("logs-export");
        export.setToolTipText("The entries picked into one text file");
        export.addActionListener(e -> exportThem(app, dialog, new ArrayList<Logs.Entry>(list.getSelectedValuesList())));
        JButton exportAll = new JButton("Export all\u2026");
        exportAll.setName("logs-export-all");
        exportAll.setToolTipText("Every entry in the list into one text file");
        exportAll.addActionListener(e -> {
            List<Logs.Entry> all = new ArrayList<Logs.Entry>();
            for (int i = 0; i < model.size(); i++) all.add(model.get(i));
            exportThem(app, dialog, all);
        });
        JButton delete = new JButton("Delete");
        delete.setName("logs-delete");
        delete.addActionListener(e -> {
            List<Logs.Entry> chosen = new ArrayList<Logs.Entry>(list.getSelectedValuesList());
            if (chosen.isEmpty()) return;
            if (askDelete && javax.swing.JOptionPane.showConfirmDialog(dialog, "Delete " + chosen.size() + " log entries?", "Delete logs",
                javax.swing.JOptionPane.OK_CANCEL_OPTION) != javax.swing.JOptionPane.OK_OPTION) return;
            app.setNow("Deleted " + Logs.delete(chosen) + " log entries");
            fill.run();
        });
        JButton close = new JButton("Close");
        close.addActionListener(e -> dialog.dispose());
        JPanel north = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        north.add(new JLabel("Type"));
        north.add(pick);
        north.add(refresh);
        north.add(state);
        JScrollPane left = new JScrollPane(list);
        left.setPreferredSize(new Dimension(420, 480));
        JScrollPane right = new JScrollPane(text);
        right.setPreferredSize(new Dimension(620, 480));
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 6));
        south.add(copy);
        south.add(export);
        south.add(exportAll);
        south.add(delete);
        south.add(close);
        JPanel content = new JPanel(new BorderLayout(0, 6));
        content.setBorder(BorderFactory.createEmptyBorder(8, 10, 4, 10));
        content.add(north, BorderLayout.NORTH);
        content.add(split, BorderLayout.CENTER);
        content.add(south, BorderLayout.SOUTH);
        fill.run();
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(app);
        dialog.setVisible(true);
    }

    /** Delete asks first (the tests do not). */
    static boolean askDelete = true;

    /** An entry's right-click menu: Open (shows it), Delete (the entries picked). */
    static javax.swing.JPopupMenu entryMenu(final Pulsekit app, final java.awt.Component parent, final JList<Logs.Entry> list, final Runnable fill) {
        javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
        m.setName("logs-entry-menu");
        javax.swing.JMenuItem open = new javax.swing.JMenuItem(Logs.OPEN);
        open.setName("logs-menu-open");
        open.addActionListener(e -> {
            int at = list.getSelectedIndex();
            if (at >= 0) {
                list.clearSelection();
                list.setSelectedIndex(at);
            }
        });
        javax.swing.JMenuItem delete = new javax.swing.JMenuItem(Logs.DELETE);
        delete.setName("logs-menu-delete");
        delete.addActionListener(e -> {
            List<Logs.Entry> chosen = new ArrayList<Logs.Entry>(list.getSelectedValuesList());
            if (chosen.isEmpty()) return;
            if (askDelete && javax.swing.JOptionPane.showConfirmDialog(parent, "Delete " + chosen.size() + " log entries?", "Delete logs",
                javax.swing.JOptionPane.OK_CANCEL_OPTION) != javax.swing.JOptionPane.OK_OPTION) return;
            app.setNow(Logs.deleted(Logs.delete(chosen)));
            fill.run();
        });
        m.add(open);
        m.add(delete);
        return m;
    }

    /** The type's right-click menu: Clear all its logs, asked first. */
    static javax.swing.JPopupMenu typeMenu(final Pulsekit app, final java.awt.Component parent, final Runnable fill) {
        javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
        m.setName("logs-type-menu");
        final String t = type;
        javax.swing.JMenuItem clear = new javax.swing.JMenuItem(Logs.clearAll(t));
        clear.setName("logs-menu-clear-all");
        clear.addActionListener(e -> {
            List<Logs.Entry> all = Logs.entries(t);
            if (all.isEmpty()) {
                app.setNow("No " + (Logs.ALL.equals(t) ? "" : t + " ") + "log entries to clear");
                return;
            }
            if (askDelete && javax.swing.JOptionPane.showConfirmDialog(parent, Logs.clearAllAsk(t, all.size()), Logs.clearAll(t),
                javax.swing.JOptionPane.OK_CANCEL_OPTION) != javax.swing.JOptionPane.OK_OPTION) return;
            app.setNow(Logs.deleted(Logs.delete(all)));
            fill.run();
        });
        m.add(clear);
        return m;
    }

    /** Where the tests export to (null: ask). */
    static java.util.function.Function<String, File> exportTo;

    static void exportThem(Pulsekit app, java.awt.Component parent, List<Logs.Entry> chosen) {
        if (chosen.isEmpty()) {
            app.setNow("No log entries to export");
            return;
        }
        File to = exportTo != null ? exportTo.apply(Logs.exportName(type)) : ask(parent, Logs.exportName(type));
        if (to == null) return;
        try {
            Logs.export(chosen, to);
            app.setNow("Exported " + chosen.size() + " log entries into " + to);
        } catch (Exception ex) {
            app.setNow("Cannot export: " + ex.getMessage());
        }
    }

    static File ask(java.awt.Component parent, String name) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(new File(System.getProperty("user.home", ".")), name));
        return fc.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile() : null;
    }
}
