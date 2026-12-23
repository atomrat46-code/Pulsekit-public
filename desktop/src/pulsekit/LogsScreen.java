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
import javax.swing.JOptionPane;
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
    /** The entry shown (as shown: its lines name the files that go together). */
    static String shownText = "";
    static final String PREV = "\u25c0", NEXT = "\u25b6", TEXT = "Text", PICTURE = "Picture";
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
            // A batch log's picture: ◀ ▶ (the pictures before and after it), Text (the text it was made from, or its answer), Go to.
            if (shownFiles.containsKey(name)) PyJav.extraNext = pictureButtons(app, name);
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
        } else if (DkKits.isKit(name)) {
            kitPreview(app, name, f);
        } else {
            try {
                textEditor(app, name, f, new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8));
            } catch (Exception ex) {
                app.setNow("Could not read " + name);
            }
        }
    }

    /** What a kit's preview did last (the tests); the tests' answer (null: asked). */
    static String kitSaid;
    static Integer kitAnswer;

    /** A DK_Tool kit (its zip or .sf2): Play test beat (vst_render's test beat through it, then WAV ready) or Load onto the pads (a new drum set). */
    static void kitPreview(final Pulsekit app, final String name, final File f) {
        Object[] opts = {DkKits.TEST_BEAT, DkKits.TO_PADS, "Close"};
        int a = kitAnswer != null ? kitAnswer.intValue() : javax.swing.JOptionPane.showOptionDialog(app, name + "\n\n" + DkKits.TEST_BEAT + ": a short beat through the kit (vst_render's test beat).\n"
            + DkKits.TO_PADS + ": the kit as a new drum set on the Pads page.", "Drum kit: " + name, javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (a == 0) {
            kitSaid = "Testing " + name + "\u2026";
            app.setNow(kitSaid);
            PluginsList.test(app.pyJav, f, false, log -> {
                kitSaid = PluginsList.verdict(name, log).split("\n")[0];
                app.setNow(kitSaid);
            });
        } else if (a == 1) {
            kitSaid = "Loading " + name + " onto the pads\u2026";
            app.setNow(kitSaid);
            if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".zip")) {
                PadKits.zipFile = f;
                app.playback.kits.addZip();
            } else {
                PadKits.addFile = f;
                app.playback.kits.add();
            }
        }
    }

    /** The batch log's buttons for its picture `name`: {label, what it does}. */
    static java.util.List<Object[]> pictureButtons(final Pulsekit app, final String name) {
        java.util.List<Object[]> out = new ArrayList<Object[]>();
        java.util.Set<String> inputs = LogTools.inputsOf(shownText, shownFiles);
        final String[] around = LogTools.mediaAround(shownFiles, inputs, name);
        if (around[0] != null) out.add(new Object[] {PREV, (Runnable) () -> preview(app, around[0], new File(shownFiles.get(around[0])))});
        if (around[1] != null) out.add(new Object[] {NEXT, (Runnable) () -> preview(app, around[1], new File(shownFiles.get(around[1])))});
        final String text = LogTools.mate(name, true, LogTools.matesOf(shownText, shownFiles), inputs);
        if (text != null) out.add(new Object[] {TEXT, (Runnable) () -> preview(app, text, new File(shownFiles.get(text)))});
        // Img and Txt to Avatar editor: the picture and the text it was made from as one profile (as the phone's Text menu has it).
        if (text != null && MediaDir.kind(name) == MediaDir.PICTURE) out.add(new Object[] {IMG_TXT, (Runnable) () -> imgTxtToEditor(app, name, text)});
        // Go to: only when the log has another picture to go to.
        if (around[0] != null || around[1] != null) out.add(new Object[] {LogTools.GO_TO, (Runnable) () -> askGoTo(app, null, false)});
        lastPictureButtons = out;
        return out;
    }

    static final String IMG_TXT = "Img and Txt to Avatar editor";

    /** Img and Txt to Avatar editor: the text's avatar and background parts, the picture its avatar's thumbnail (linked to it). */
    static void imgTxtToEditor(Pulsekit app, String picName, String textName) {
        String textAt = shownFiles.get(textName), picAt = shownFiles.get(picName);
        String text;
        try {
            text = new String(java.nio.file.Files.readAllBytes(new File(textAt).toPath()), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception ex) {
            app.setNow(textName + ": not read (" + textAt + ")");
            return;
        }
        AvatarDb.Entry e = new AvatarDb.Entry();
        e.name = textName.replaceAll("(?i)\\.txt$", "").replaceFirst("^answer_", "");
        String av = AnswerParts.part(text, true);
        e.text.put("avatar", av.trim().isEmpty() ? text.trim() : av);
        String bg = AnswerParts.part(text, false);
        if (!bg.trim().isEmpty()) e.text.put("background", bg);
        if (picAt != null) e.orig.put("avatar", picAt);
        AvatarEditorWindow.show(app, e);
    }

    /** The picture buttons made last (the tests). */
    static java.util.List<Object[]> lastPictureButtons;

    /** The Text preview shown last, and its text (the tests). */
    static JDialog textDialog;
    static JTextArea textArea;
    /** The tests: windows shown without waiting (not modal). */
    static boolean modal = true;

    /**
     * Text preview: the text, editable; ◀ ▶ the batch log's text before and after it, Go to a text by its number, Copy, Save,
     * Save as…; an avatar text's Entity selector (its sections and fields ticked on and off) and Render (a test render).
     */
    static void textEditor(final Pulsekit app, final String name, final File f, String content) {
        final JDialog d = new JDialog(app, "Text preview: " + name, modal);
        d.setName("text-preview");
        final JTextArea t = new JTextArea(content, 24, 70);
        t.setName("logs-text-preview");
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setCaretPosition(0);
        textDialog = d;
        textArea = t;
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        final String[] around = LogTools.textsAround(shownFiles, name);
        JButton prev = new JButton("\u25c0"), next = new JButton("\u25b6");
        prev.setName("text-prev");
        next.setName("text-next");
        prev.setToolTipText("The batch log's text before this one");
        next.setToolTipText("The batch log's text after this one");
        prev.setEnabled(around != null && around[0] != null);
        next.setEnabled(around != null && around[1] != null);
        prev.addActionListener(e -> {
            d.dispose();
            preview(app, around[0], new File(shownFiles.get(around[0])));
        });
        next.addActionListener(e -> {
            d.dispose();
            preview(app, around[1], new File(shownFiles.get(around[1])));
        });
        top.add(prev);
        top.add(next);
        if (!shownFiles.isEmpty()) {
            JButton go = new JButton(LogTools.GO_TO);
            go.setName("text-go-to");
            go.addActionListener(e -> askGoTo(app, d, true));
            top.add(go);
        }
        // Picture: what was made from this text (its avatar's or background's picture by name; an answer's own picture).
        final String pic = shownFiles.isEmpty() ? null : LogTools.mate(name, false, LogTools.matesOf(shownText, shownFiles), LogTools.inputsOf(shownText, shownFiles));
        if (pic != null) {
            JButton picture = new JButton(PICTURE);
            picture.setName("text-picture");
            picture.setToolTipText(pic);
            picture.addActionListener(e -> {
                d.dispose();
                preview(app, pic, new File(shownFiles.get(pic)));
            });
            top.add(picture);
        }
        JButton copy = new JButton("Copy");
        copy.setName("text-copy");
        copy.addActionListener(e -> {
            try {
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(t.getText()), null);
                app.setNow("Copied " + name);
            } catch (Exception ex) {
                app.setNow("Cannot copy: " + ex.getMessage());
            }
        });
        top.add(copy);
        {
            // Entity selector: the text as it opened, its sections and fields ticked on and off (the text changed at once).
            final String base = content;
            final java.util.Set<Integer> off = new java.util.TreeSet<Integer>();
            JButton entities = new JButton(LogTools.ENTITY_SELECTOR);
            entities.setName("text-entities");
            entities.addActionListener(e -> entitySelector(d, base, off, t));
            top.add(entities);
        }
        // Render: the text as it is now, by SogniPadd (an avatar's or background's as their rounds render them; any other with its Params as they are).
        JButton render = new JButton(LogTools.RENDER);
        render.setName("text-render");
        render.setToolTipText("The text as it is now rendered by SogniPadd; Picture ready shows it when it is made");
        render.addActionListener(e -> app.pyJav.testRender(name, t.getText()));
        top.add(render);
        // Action editor: the answer's action text (Create actions was on for it); an action text's Avatar editor and Background
        // editor: its answer's avatar and background texts (each only when there is one).
        String part = LogTools.partOf(name);
        String[][] mates = "Action".equals(part) ? new String[][] {LogTools.siblingAnywhere(name, "Avatar", shownFiles), LogTools.siblingAnywhere(name, "Background", shownFiles)}
            : new String[][] {LogTools.siblingAnywhere(name, "Action", shownFiles)};
        String[] labels = "Action".equals(part) ? new String[] {AnswerParts.AVATAR, AnswerParts.BACKGROUND} : new String[] {AnswerParts.ACTION};
        for (int i = 0; i < mates.length; i++) {
            final String[] m = mates[i];
            if (m == null) continue;
            JButton b = new JButton(labels[i]);
            b.setName("text-mate:" + labels[i]);
            b.setToolTipText(m[0]);
            b.addActionListener(e -> {
                d.dispose();
                preview(app, m[0], new File(m[1]));
            });
            top.add(b);
        }
        // The phone's other tools, on a row of their own: ☆/★, 🔍 (find; found, Add to word list), Send to program, Send to
        // program's group, Avatar editor and Background editor, Cut into model, Add to Avatars, Excl and 📖 (the selection).
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        {
            final long size = content == null ? 0 : content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            final JButton star = new JButton(MarkFile.isFavourite(name, size) ? "\u2605" : "\u2606");
            star.setName("text-favourite");
            star.setToolTipText("The text a favourite file (or not)");
            star.addActionListener(e -> {
                try {
                    MarkFile.toggleFavourite(PromptDb.vault(), name, size);
                } catch (Exception ex) {
                    app.setNow("Could not mark it: " + ex.getMessage());
                }
                star.setText(MarkFile.isFavourite(name, size) ? "\u2605" : "\u2606");
            });
            tools.add(star);
        }
        JButton find = new JButton("\uD83D\uDD0D");
        find.setName("text-find");
        find.setToolTipText("Find a word in the text; found, Add to word list");
        find.addActionListener(e -> findIn(app, d, t));
        tools.add(find);
        JButton send = new JButton("Send to program");
        send.setName("text-send");
        send.addActionListener(e -> {
            String target = app.pyJav.sendText(t.getText());
            if (target == null) return;
            d.dispose();
            app.showView("py");
            app.programMenus.selectListedProgram("Java", target);
        });
        tools.add(send);
        JButton toGroup = new JButton("Send to program's group");
        toGroup.setName("text-group");
        toGroup.addActionListener(e -> app.pyJav.sendToGroup(name, t.getText()));
        tools.add(toGroup);
        // Avatar editor and Background editor: the person's fields, or the background's, in an editor of their own (an avatar
        // file has no Avatar editor, a background file no Background editor).
        boolean isAction = name.matches("(?i).*_Action\\d*\\.txt$");
        boolean isAvatar = name.matches("(?i).*_Avatar\\d*\\.txt$") || isAction, isBackground = name.matches("(?i).*_Background\\d*\\.txt$") || isAction;
        if (!isAvatar) tools.add(button("Avatar editor", "text-avatar", () -> partEditor(app, name, t.getText(), true)));
        if (!isBackground) tools.add(button("Background editor", "text-background", () -> partEditor(app, name, t.getText(), false)));
        tools.add(button(AnswerParts.CUT_INTO_MODEL, "text-cut-model", () -> AvatarEditorWindow.cutIntoModel(app, name, t.getText(), null)));
        if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".txt") && f.isFile()) tools.add(button("Add to Avatars", "text-avatars", () -> AvatarEditorWindow.addToAvatars(app, f, null)));
        tools.add(button("Excl", "text-exclude", () -> excludeSelected(d, app, selectedIn(t))));
        tools.add(button("\uD83D\uDCD6", "text-wordlist", () -> JOptionPane.showMessageDialog(d, wordToList(d, selectedIn(t), -1))));
        JButton save = new JButton("Save");
        save.setName("text-save");
        save.addActionListener(e -> saveText(app, f, t.getText()));
        JButton saveAs = new JButton("Save as\u2026");
        saveAs.setName("text-save-as");
        saveAs.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(f.getParentFile());
            fc.setSelectedFile(f);
            if (fc.showSaveDialog(d) == JFileChooser.APPROVE_OPTION) saveText(app, fc.getSelectedFile(), t.getText());
        });
        JButton close = new JButton("Close");
        close.addActionListener(e -> d.dispose());
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 6));
        south.add(save);
        south.add(saveAs);
        south.add(close);
        JPanel content2 = new JPanel(new BorderLayout(0, 4));
        content2.setBorder(BorderFactory.createEmptyBorder(6, 8, 4, 8));
        // Its kind (Answer file, Avatar, Background, Action) and where it is, in small type above the buttons.
        JLabel about = new JLabel(LogTools.typeLabel(name) + " \u00b7 " + f.getAbsolutePath());
        about.setName("text-about");
        about.setFont(about.getFont().deriveFont(about.getFont().getSize2D() - 1f));
        JPanel north = new JPanel(new BorderLayout());
        north.add(about, BorderLayout.NORTH);
        north.add(top, BorderLayout.CENTER);
        north.add(tools, BorderLayout.SOUTH);
        content2.add(north, BorderLayout.NORTH);
        content2.add(new JScrollPane(t), BorderLayout.CENTER);
        content2.add(south, BorderLayout.SOUTH);
        d.setContentPane(content2);
        d.pack();
        d.setLocationRelativeTo(app);
        d.setVisible(true);
    }

    static JButton button(String text, String name, Runnable run) {
        JButton b = new JButton(text);
        b.setName(name);
        b.addActionListener(e -> run.run());
        return b;
    }

    /** The text selected in `t`, its spaces made one ("" when none). */
    static String selectedIn(JTextArea t) {
        String s = t.getSelectedText();
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }

    /** Avatar editor or Background editor: the text's avatar part (or background part) in the editor, as the phone's. */
    static void partEditor(Pulsekit app, String name, String text, boolean avatar) {
        AvatarDb.Entry e = new AvatarDb.Entry();
        e.name = name.replaceAll("(?i)\\.txt$", "").replaceFirst("^answer_", "");
        String part = AnswerParts.part(text, avatar);
        if (part.trim().isEmpty()) {
            app.setNow("No " + (avatar ? "avatar" : "background") + " in this text");
            return;
        }
        e.text.put(avatar ? "avatar" : "background", part);
        AvatarEditorWindow.show(app, e);
    }

    /** What Excl said last (the tests); its answer (0: the sentence, 1: to its end; null: asked). */
    static String exclSaid;
    static Integer exclAnswer;

    /** Excl: the selection into Auto-exclude's list, asked first: its whole sentence left out, or it and the rest of its sentence. */
    static void excludeSelected(java.awt.Component at, Pulsekit app, String text) {
        if (text.isEmpty()) {
            JOptionPane.showMessageDialog(at, exclSaid = "Select the text to exclude first");
            return;
        }
        String[] ways = {"Remove the whole sentence", "Remove it and the rest of its sentence"};
        int w = exclAnswer != null ? exclAnswer.intValue()
            : JOptionPane.showOptionDialog(at, "Exclude \"" + (text.length() > 60 ? text.substring(0, 60) + "\u2026" : text) + "\"", "Excl", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, ways, ways[0]);
        if (w < 0) return;
        String item = w == 0 ? text : text + "=";
        boolean there = false;
        for (String x : TextReady.ADDED_WORDS) there |= x.equalsIgnoreCase(item);
        if (!there) {
            TextReady.ADDED_WORDS.add(item);
            AutoExcludeWindow.save();
        }
        exclSaid = there ? "\"" + text + "\" is in the excluded list already"
            : "Excluded: \"" + text + "\" (" + (w == 0 ? "its whole sentence" : "it and the rest of its sentence") + " left out from now on)";
        app.setNow(exclSaid);
        if (exclAnswer == null) JOptionPane.showMessageDialog(at, exclSaid);
    }

    static void saveText(Pulsekit app, File to, String text) {
        try {
            java.nio.file.Files.write(to.toPath(), text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            app.setNow("Saved " + to.getName() + " in " + to.getParent());
        } catch (Exception ex) {
            app.setNow("Could not save " + to.getName() + ": " + ex.getMessage());
        }
    }

    /** The Entity selector shown last (the tests). */
    static JDialog entityDialog;

    /** Entity selector: each section and field of `base` with a checkbox (unticked: out of the text in `t`, at once). */
    static void entitySelector(java.awt.Window owner, final String base, final java.util.Set<Integer> off, final JTextArea t) {
        List<String> names = new ArrayList<String>();
        List<int[]> es = LogTools.entities(base.split("\n", -1), names);
        JPanel col = new JPanel();
        col.setLayout(new javax.swing.BoxLayout(col, javax.swing.BoxLayout.Y_AXIS));
        col.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        if (es.isEmpty()) col.add(new JLabel("No sections or fields in this text."));
        for (int k = 0; k < es.size(); k++) {
            final int n = k;
            javax.swing.JCheckBox c = new javax.swing.JCheckBox(names.get(k), !off.contains(k));
            c.setName("entity:" + names.get(k));
            if (es.get(k)[2] == 1) c.setFont(c.getFont().deriveFont(java.awt.Font.BOLD));
            else c.setBorder(BorderFactory.createEmptyBorder(0, 22, 0, 0));
            c.addActionListener(e -> {
                if (c.isSelected()) off.remove(n);
                else off.add(n);
                t.setText(LogTools.withoutEntities(base, off));
                t.setCaretPosition(0);
            });
            col.add(c);
        }
        final JDialog d = new JDialog(owner, LogTools.ENTITY_SELECTOR, java.awt.Dialog.ModalityType.MODELESS);
        d.setName("entity-selector");
        entityDialog = d;
        JButton close = new JButton("Close");
        close.addActionListener(e -> d.dispose());
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        south.add(close);
        JScrollPane sp = new JScrollPane(col);
        sp.setPreferredSize(new Dimension(320, Math.min(520, col.getPreferredSize().height + 12)));
        JPanel content = new JPanel(new BorderLayout());
        content.add(sp, BorderLayout.CENTER);
        content.add(south, BorderLayout.SOUTH);
        d.setContentPane(content);
        d.pack();
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }

    /** What Go to found (the tests), or why not; the tests' answer (null: asked). */
    static String goSaid, goAnswer;

    /** Go to: a number (SogniChat's Output name's prefix before it) or a name; the batch log's text by it opened. */
    static void askGoTo(Pulsekit app, java.awt.Window close, boolean textFile) {
        // The number goes after the Output name's prefix: SogniChat's for texts, SogniPadd's for pictures.
        String prefix = LogTools.prefixOf(app.pyJav.loadParams((textFile ? "SogniChat.java" : "SogniPadd.java") + ProgramParams.OUTPUT_KEY));
        String typed = goAnswer != null ? goAnswer : javax.swing.JOptionPane.showInputDialog(close != null ? close : app, "Number or name (e.g. 76: " + prefix + "76)", LogTools.GO_TO, javax.swing.JOptionPane.PLAIN_MESSAGE);
        if (typed == null) return;
        String found = LogTools.goFind(shownFiles.keySet(), typed, prefix, textFile);
        if (found == null) {
            goSaid = "No " + (typed.trim().matches("\\d+") ? prefix + typed.trim() : typed.trim()) + " in this batch log";
            app.setNow(goSaid);
            return;
        }
        goSaid = "Go to " + found;
        if (close != null) close.dispose();
        preview(app, found, new File(shownFiles.get(found)));
    }

    /** Zip's choice and where (the tests: null asks). */
    static Boolean zipTexts;
    static java.util.function.Function<String, File> zipTo;
    static volatile String zipSaid;

    /** Zip / Zip all: the batches' logs and their files (Texts only, or All files) into a zip saved where it is asked. */
    static void zip(final Pulsekit app, java.awt.Component parent, final List<Logs.Entry> entries, String name) {
        List<Logs.Entry> batches = new ArrayList<Logs.Entry>();
        for (Logs.Entry e : entries) if (BatchLog.TYPE.equals(e.type)) batches.add(e);
        if (batches.isEmpty()) {
            app.setNow("No batches to zip");
            return;
        }
        boolean texts;
        if (zipTexts != null) texts = zipTexts.booleanValue();
        else {
            Object[] opts = {LogTools.TEXTS_ONLY, LogTools.ALL_FILES, "Cancel"};
            int a = javax.swing.JOptionPane.showOptionDialog(parent, LogTools.ZIP_ASK, LogTools.ZIP, javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
            if (a != 0 && a != 1) return;
            texts = a == 0;
        }
        final File to = zipTo != null ? zipTo.apply(name) : ask(parent, name);
        if (to == null) return;
        final boolean onlyTexts = texts;
        final List<Logs.Entry> chosen = batches;
        app.setNow("Zipping " + chosen.size() + " batch" + (chosen.size() == 1 ? "" : "es") + "\u2026");
        Thread th = new Thread(() -> {
            String done;
            try (java.io.OutputStream out = new java.io.FileOutputStream(to)) {
                done = LogTools.writeZip(chosen, out, onlyTexts, (n, where) -> {
                    try {
                        File f = new File(where == null ? "" : where);
                        return f.isFile() ? java.nio.file.Files.readAllBytes(f.toPath()) : null;
                    } catch (Exception ex) {
                        return null;
                    }
                }, line -> javax.swing.SwingUtilities.invokeLater(() -> app.setNow(line)));
                done += " into " + to;
            } catch (Exception ex) {
                done = "Could not zip: " + ex.getMessage();
            }
            zipSaid = done;
            final String line = done;
            javax.swing.SwingUtilities.invokeLater(() -> app.setNow(line));
        }, "pulsekit-batch-zip");
        th.start();
        if (zipTo != null) try {
            th.join();
        } catch (InterruptedException ignored) {
            // the tests wait
        }
    }

    /** Randomize's texts and what Create made (the tests); the tests' ticks (null: the window asks). */
    static List<java.util.Map<String, String>> randomTexts;
    static String randomMade;
    static java.util.function.Function<List<Object[]>, List<String>> randomPick;

    /**
     * Randomize: random texts of the batch (its avatar files, else its answers' avatar parts); a window of their properties with
     * checkboxes; Create: a character of the ticked ones, each from a random text, saved as Random_Avatar<n>.txt in Downloads.
     */
    /** Copy and Export's question for a film script with both versions: its index in Logs.FILM_TAKE, or -1 (Cancel). */
    static Integer filmPickAnswer;

    static int filmPick(java.awt.Component parent, String what, String text) {
        if (filmPickAnswer != null) return filmPickAnswer;
        // (Edit: the versions and her appearance alone, not both; Copy and Export: her appearance alone when there is one.)
        String[] choices = "Edit".equals(what) ? Logs.filmEdits(text) : Logs.filmTakes(text);
        Object got = javax.swing.JOptionPane.showInputDialog(parent, "Which version?", what, javax.swing.JOptionPane.PLAIN_MESSAGE, null, choices, choices[0]);
        return got == null ? -1 : java.util.Arrays.asList(choices).indexOf(got);
    }

    /** The film script editor: the script editable; Save (this entry and the table), Save as (a new entry), Render (SogniTextVideo). */
    static void filmEditor(final Pulsekit app, java.awt.Window owner, final Logs.Entry e, final int which, String script, final Runnable refill) {
        final javax.swing.JDialog d = new javax.swing.JDialog(owner, which == 2 ? "Edit her appearance" : "Edit film script" + (which == 1 ? " (with her appearance)" : ""));
        final javax.swing.JTextArea area = new javax.swing.JTextArea(script, 18, 60);
        area.setName("film-edit-text");
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        TextMenu.attach(area);
        JButton save = new JButton("Save");
        save.setName("film-edit-save");
        save.addActionListener(ev -> {
            try {
                app.setNow(Logs.saveFilm(e, which, area.getText()));
            } catch (Exception ex) {
                app.setNow("Could not save: " + ex.getMessage());
            }
            if (refill != null) refill.run();
        });
        JButton saveAs = new JButton("Save as");
        saveAs.setName("film-edit-save-as");
        // Save as: into which group (the Film script table's, or New group…: its name asked, then made).
        saveAs.addActionListener(ev -> {
            java.util.List<String> items = new java.util.ArrayList<String>(Logs.filmGroups());
            items.add(Logs.NEW_GROUP);
            Object got = javax.swing.JOptionPane.showInputDialog(d, "Into which group?", "Save as", javax.swing.JOptionPane.PLAIN_MESSAGE, null, items.toArray(), items.get(0));
            if (got == null) return;
            String g = String.valueOf(got);
            if (g.equals(Logs.NEW_GROUP)) {
                g = javax.swing.JOptionPane.showInputDialog(d, "The new group's name", Logs.NEW_GROUP, javax.swing.JOptionPane.PLAIN_MESSAGE);
                if (g == null || g.trim().isEmpty()) return;
            }
            app.setNow(Logs.saveFilmAs(e, which, area.getText(), g.trim()));
            if (refill != null) refill.run();
        });
        JButton copy = new JButton("Copy");
        copy.setName("film-edit-copy");
        copy.addActionListener(ev -> {
            try {
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(area.getText()), null);
                app.setNow("Copied " + area.getText().length() + " characters");
            } catch (Exception ex) {
                app.setNow("Cannot copy: " + ex.getMessage());
            }
        });
        JButton render = new JButton("Render");
        render.setName("film-edit-render");
        render.addActionListener(ev -> {
            javax.swing.JComboBox<String> secs = new javax.swing.JComboBox<String>(ProgramParams.FILM_RENDER_SECONDS);
            secs.setSelectedIndex(5);
            if (javax.swing.JOptionPane.showConfirmDialog(d, secs, "Length of the video (seconds)", javax.swing.JOptionPane.OK_CANCEL_OPTION) != javax.swing.JOptionPane.OK_OPTION) return;
            app.pyJav.testRender("Film_script_edited", area.getText(), "SogniTextVideo.java", "--duration", String.valueOf(secs.getSelectedItem()));
        });
        JButton close = new JButton("Close");
        close.addActionListener(ev -> d.dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        buttons.add(save);
        buttons.add(saveAs);
        buttons.add(copy);
        buttons.add(render);
        buttons.add(close);
        JPanel root = new JPanel(new java.awt.BorderLayout());
        root.add(buttons, java.awt.BorderLayout.NORTH);
        root.add(new javax.swing.JScrollPane(area), java.awt.BorderLayout.CENTER);
        d.setContentPane(root);
        d.pack();
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }

    static final String RECOVER = "Recover answers";
    /** What Recover answers said last; Recover's answer in place of its question (the scenarios). */
    static volatile String recoverSaid = "";
    static volatile Boolean recoverSure;

    /**
     * Recover answers (as the phone's): a SogniChat run's answers read from its log (the whole output kept beside it), saved as
     * the run would have saved them (Output folder, Send to group, word lists, with SogniChat's Params as they are); the folder's
     * files the run answered whose answers the log left out marked unprocessed again. The entry marked recovered.
     */
    static void recoverAnswers(Pulsekit app, java.awt.Component parent, Logs.Entry at) {
        String log = Logs.fullText(at);
        final ChatRecover.Found f = ChatRecover.read(log);
        if (f.answers.isEmpty()) {
            recoverSaid = "No answers in this log to recover";
            if (recoverSure == null) javax.swing.JOptionPane.showMessageDialog(parent, recoverSaid, RECOVER, javax.swing.JOptionPane.PLAIN_MESSAGE);
            return;
        }
        String key = ChatFolder.key(f.argv);
        java.util.Set<String> got = new java.util.HashSet<String>(f.sources);
        java.util.List<String> missing = new java.util.ArrayList<String>();
        for (String n : ChatRecover.answeredInBatch(ChatRecover.started(log))) if (!got.contains(n)) missing.add(n);
        String msg = f.answers.size() + (f.answers.size() == 1 ? " answer" : " answers") + " found in this log. They are saved as the run would have saved them "
            + "(Output folder, Send to group, word lists), with SogniChat's Params as they are now."
            + (missing.isEmpty() ? "" : "\n\n" + missing.size() + (missing.size() == 1 ? " file" : " files") + " the run answered not in the log: marked unprocessed again.");
        boolean go = recoverSure != null ? recoverSure : javax.swing.JOptionPane.showConfirmDialog(parent, msg, RECOVER, javax.swing.JOptionPane.OK_CANCEL_OPTION) == javax.swing.JOptionPane.OK_OPTION;
        if (!go) return;
        int unmarked = key == null ? 0 : ChatFolder.unmark(key, missing);
        java.util.List<PythonRun.FileOut> files = new java.util.ArrayList<PythonRun.FileOut>();
        for (JavaRun.FileOut a : f.answers) files.add(new PythonRun.FileOut(a.name, a.bytes));
        if (app != null && app.pyJav != null) app.pyJav.saveAnswers("SogniChat.java", f.argv, files);
        if (at.file != null) ChatRecover.markRecovered(at.file, f.answers.size(), unmarked);
        recoverSaid = RECOVER + ": " + f.answers.size() + " answers saved" + (unmarked > 0 ? "; " + unmarked + " files to ask about again" : "");
        app.setNow(recoverSaid);
    }

    static void randomize(Pulsekit app, java.awt.Component parent) {
        boolean[] fromAvatars = {false};
        List<String> pool = LogTools.randomPool(shownFiles, fromAvatars);
        if (pool.isEmpty()) {
            app.setNow("Randomize: no texts in this batch log");
            return;
        }
        List<java.util.Map<String, String>> texts = LogTools.randomTexts(pool, fromAvatars[0], n -> {
            try {
                return new String(java.nio.file.Files.readAllBytes(new File(shownFiles.get(n)).toPath()), java.nio.charset.StandardCharsets.UTF_8);
            } catch (Exception ex) {
                return null;
            }
        });
        randomTexts = texts;
        if (texts.isEmpty()) {
            app.setNow("Randomize: none of the batch's texts could be read");
            return;
        }
        List<Object[]> choices = RandomTraits.choices(texts);
        List<String> chosen = new ArrayList<String>();
        if (randomPick != null) chosen = randomPick.apply(choices);
        else {
            JPanel col = new JPanel();
            col.setLayout(new javax.swing.BoxLayout(col, javax.swing.BoxLayout.Y_AXIS));
            col.add(new JLabel("From " + texts.size() + " random text" + (texts.size() == 1 ? "" : "s") + " of this batch: each ticked property from one of them, picked at random."));
            List<javax.swing.JCheckBox> boxes = new ArrayList<javax.swing.JCheckBox>();
            for (Object[] c : choices) {
                javax.swing.JCheckBox b = new javax.swing.JCheckBox(c[0] + "  (" + c[1] + ")", true);
                b.setName("random:" + c[0]);
                boxes.add(b);
                col.add(b);
            }
            Object[] opts = {RandomTraits.CREATE, "Close"};
            int a = javax.swing.JOptionPane.showOptionDialog(parent, new JScrollPane(col), RandomTraits.BUTTON, javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
            if (a != 0) return;
            for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isSelected()) chosen.add((String) choices.get(i)[0]);
        }
        if (chosen.isEmpty()) {
            app.setNow("Randomize: no property ticked");
            return;
        }
        String made = RandomTraits.create(texts, chosen, new java.util.Random());
        randomMade = made;
        File dir = new File(System.getProperty("user.home", "."), "Downloads");
        dir.mkdirs();
        File out = new File(dir, AnswerParts.fileName("Random", "Avatar"));
        saveText(app, out, made);
        textEditor(app, out.getName(), out, made);
    }

    /** 🔍's window shown last and what it said (the tests). */
    static JDialog findDialog;
    static String findSaid;

    /** 🔍: a text looked for in the entry (case aside): each find marked, Next scrolls to the next one, how many there are said. */
    static void findIn(final Pulsekit app, java.awt.Window owner, final JTextArea text) {
        final JDialog d = new JDialog(owner, "Find", java.awt.Dialog.ModalityType.MODELESS);
        d.setName("logs-find");
        findDialog = d;
        final javax.swing.JTextField field = new javax.swing.JTextField(lastFind == null ? "" : lastFind, 24);
        field.setName("logs-find-field");
        field.setToolTipText("Text to find (e.g. Testi_76, Avatar, failed)");
        final int[] at = {-1};
        JButton next = new JButton(LogTools.FIND_NEXT);
        next.setName("logs-find-next");
        Runnable find = () -> {
            String want = field.getText().trim();
            lastFind = want;
            String all = text.getText();
            javax.swing.text.Highlighter h = text.getHighlighter();
            h.removeAllHighlights();
            at[0] = LogTools.next(all, want, at[0]);
            if (at[0] < 0) {
                findSaid = want.isEmpty() ? "Type the text to find" : "No \"" + want + "\" in this entry";
                app.setNow(findSaid);
                return;
            }
            String low = all.toLowerCase(java.util.Locale.ROOT), w = want.toLowerCase(java.util.Locale.ROOT);
            try {
                for (int i = low.indexOf(w); i >= 0; i = low.indexOf(w, i + 1))
                    h.addHighlight(i, i + w.length(), new javax.swing.text.DefaultHighlighter.DefaultHighlightPainter(i == at[0] ? new java.awt.Color(0xB8860B) : new java.awt.Color(0x66, 0x5a, 0x2a)));
                text.setCaretPosition(at[0]);
                @SuppressWarnings("deprecation") java.awt.Rectangle r = text.modelToView(at[0]);
                if (r != null) text.scrollRectToVisible(r);
            } catch (Exception ignored) {
                // the marks are a help only
            }
            findSaid = "\"" + want + "\": " + (LogTools.index(all, want, at[0]) + 1) + " of " + LogTools.count(all, want);
            app.setNow(findSaid);
        };
        next.addActionListener(e -> find.run());
        field.addActionListener(e -> find.run());
        JButton close = new JButton("Close");
        close.addActionListener(e -> {
            text.getHighlighter().removeAllHighlights();
            d.dispose();
        });
        // Add to word list: the word looked for into a word list (as the phone's 🔍).
        JButton add = new JButton("Add to word list");
        add.setName("logs-find-add");
        add.addActionListener(e -> JOptionPane.showMessageDialog(d, wordToList(d, field.getText().trim(), -1)));
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        p.add(field);
        p.add(next);
        p.add(add);
        p.add(close);
        d.setContentPane(p);
        d.pack();
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }

    static String lastFind;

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
            // (Another log with files named, Words and groups: its names open too; a text with no file, its text kept in the log.)
            shownFiles = BatchLog.files(all);
            shownTexts = BatchLog.texts(all);
            shownEntry = at;
            shownAll = all;
            text.setText(BatchLog.shown(all));
            shownText = text.getText();
            text.setCaretPosition(0);
        });
        pick.addActionListener(e -> fill.run());
        text.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent ev) {
                if (ev.getButton() != java.awt.event.MouseEvent.BUTTON1 || shownFiles.isEmpty() && shownTexts.isEmpty()) return;
                @SuppressWarnings("deprecation") int at = text.viewToModel(ev.getPoint());
                String all = text.getText();
                for (java.util.Map.Entry<String, String> k : shownTexts.entrySet()) {
                    if (shownFiles.containsKey(k.getKey())) continue;
                    for (int i = BatchLog.nameAt(all, k.getKey(), 0); i >= 0; i = BatchLog.nameAt(all, k.getKey(), i + k.getKey().length())) {
                        if (at >= i && at <= i + k.getKey().length()) {
                            // (Not written as a file: Save puts it in Downloads.)
                            File home = new File(System.getProperty("user.home"));
                            File dl = new File(home, "Downloads");
                            textEditor(app, k.getKey(), new File(dl.isDirectory() ? dl : home, k.getKey()), k.getValue());
                            return;
                        }
                    }
                }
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
            // A film script with both versions (nothing selected): which one is asked first.
            Logs.Entry at = list.getSelectedValue();
            if ((part == null || part.isEmpty()) && at != null && Logs.FILMS.equals(at.type) && Logs.bothVersions(Logs.text(at))) {
                int which = filmPick(dialog, "Copy", Logs.text(at));
                if (which < 0) return;
                all = Logs.filmTake(Logs.text(at), which);
            }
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
        export.addActionListener(e -> {
            List<Logs.Entry> chosen = new ArrayList<Logs.Entry>(list.getSelectedValuesList());
            // One film script with both versions: which one is asked, it saved as a text file.
            if (chosen.size() == 1 && Logs.FILMS.equals(chosen.get(0).type) && Logs.bothVersions(Logs.text(chosen.get(0)))) {
                int which = filmPick(dialog, "Export", Logs.text(chosen.get(0)));
                if (which < 0) return;
                javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
                fc.setSelectedFile(new java.io.File(Logs.exportName(Logs.FILMS)));
                if (fc.showSaveDialog(dialog) != javax.swing.JFileChooser.APPROVE_OPTION) return;
                try {
                    java.nio.file.Files.write(fc.getSelectedFile().toPath(), Logs.filmTake(Logs.text(chosen.get(0)), which).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    app.setNow("Exported the film script into " + fc.getSelectedFile());
                } catch (Exception ex) {
                    app.setNow("Cannot export: " + ex.getMessage());
                }
                return;
            }
            exportThem(app, dialog, chosen);
        });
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
        // The batch tools: Zip (the batch picked), Zip all (every batch in the list), Randomize (a character from its texts), 🔍 Find.
        JButton zip = new JButton(LogTools.ZIP);
        zip.setName("logs-zip");
        zip.setToolTipText("The batch picked: its log and files into a zip (Texts only or All files)");
        zip.addActionListener(e -> {
            Logs.Entry at = list.getSelectedValue();
            if (at == null) return;
            zip(app, dialog, java.util.Collections.singletonList(at), LogTools.zipName(at));
        });
        JButton zipAll = new JButton(LogTools.ZIP_ALL);
        zipAll.setName("logs-zip-all");
        zipAll.setToolTipText("Every batch in the list: a folder each in one zip");
        zipAll.addActionListener(e -> {
            List<Logs.Entry> all = new ArrayList<Logs.Entry>();
            for (int i = 0; i < model.size(); i++) all.add(model.get(i));
            zip(app, dialog, all, "Batches.zip");
        });
        JButton random = new JButton(RandomTraits.BUTTON);
        random.setName("logs-randomize");
        random.setToolTipText("A character from the batch's texts: each property ticked from a random text");
        random.addActionListener(e -> randomize(app, dialog));
        JButton find = new JButton("\uD83D\uDD0D Find");
        find.setName("logs-find-button");
        find.addActionListener(e -> findIn(app, dialog, text));
        JPanel north = new JPanel();
        north.setLayout(new javax.swing.BoxLayout(north, javax.swing.BoxLayout.Y_AXIS));
        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        row1.add(new JLabel("Type"));
        row1.add(pick);
        row1.add(state);
        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        row2.add(refresh);
        row2.add(zip);
        row2.add(zipAll);
        row2.add(random);
        // Recover answers: a SogniChat run's answers read from its log and saved as the run would have saved them.
        JButton recover = new JButton(RECOVER);
        recover.setName("logs-recover");
        recover.setToolTipText("A SogniChat run's answers from its log, saved as the run would have saved them");
        recover.addActionListener(e -> {
            Logs.Entry at = list.getSelectedValue();
            if (at != null) recoverAnswers(app, dialog, at);
        });
        row2.add(recover);
        // Render: the selected film script entry's script run with SogniTextVideo (the results tried out).
        JButton filmRender = new JButton("Render film script");
        filmRender.setName("logs-film-render");
        filmRender.setToolTipText("A Film scripts entry's script rendered with SogniTextVideo");
        filmRender.addActionListener(e -> {
            Logs.Entry at = list.getSelectedValue();
            String all = at == null || !Logs.FILMS.equals(at.type) ? "" : Logs.text(at);
            String script = Logs.scriptOf(all), both = Logs.scriptWithLookOf(all);
            if (script.isEmpty()) {
                app.setNow("Render film script: pick a Film scripts entry first");
                return;
            }
            // How long (SogniTextVideo: 5 to 15 s) and which version.
            javax.swing.JComboBox<String> secs = new javax.swing.JComboBox<String>(ProgramParams.FILM_RENDER_SECONDS);
            secs.setSelectedIndex(5);
            javax.swing.JComboBox<String> version = new javax.swing.JComboBox<String>(ProgramParams.FILM_VERSIONS);
            JPanel ask = new JPanel(new java.awt.GridLayout(0, 1, 2, 2));
            ask.add(new JLabel("Length of the video (seconds)"));
            ask.add(secs);
            if (!both.isEmpty()) {
                ask.add(new JLabel("Version"));
                ask.add(version);
            }
            if (javax.swing.JOptionPane.showConfirmDialog(dialog, ask, "Render with SogniTextVideo", javax.swing.JOptionPane.OK_CANCEL_OPTION) != javax.swing.JOptionPane.OK_OPTION) return;
            int v = both.isEmpty() ? 0 : version.getSelectedIndex();
            String custom = null;
            if (v == 2) {
                // With her appearance + custom prompt: the prompt asked (the one used last in it), kept for next time.
                javax.swing.JTextArea area = new javax.swing.JTextArea(Logs.filmPrompt(), 6, 40);
                area.setLineWrap(true);
                area.setWrapStyleWord(true);
                TextMenu.attach(area);
                if (javax.swing.JOptionPane.showConfirmDialog(dialog, new javax.swing.JScrollPane(area), "Custom prompt (after her appearance)", javax.swing.JOptionPane.OK_CANCEL_OPTION) != javax.swing.JOptionPane.OK_OPTION) return;
                custom = area.getText().trim();
                Logs.keepFilmPrompt(custom);
            }
            app.pyJav.testRender("Film_script_" + at.file.getName().replaceAll("\\.[^.]*$", ""), Logs.filmVersion(all, v, custom),
                "SogniTextVideo.java", "--duration", String.valueOf(secs.getSelectedItem()));
        });
        row2.add(filmRender);
        // Edit film script: which version (when both), then its editor: Save, Save as, Render.
        JButton filmEdit = new JButton("Edit film script");
        filmEdit.setName("logs-film-edit");
        filmEdit.addActionListener(e -> {
            Logs.Entry at = list.getSelectedValue();
            String all = at == null || !Logs.FILMS.equals(at.type) ? "" : Logs.text(at);
            if (Logs.scriptOf(all).isEmpty()) {
                app.setNow("Edit film script: pick a Film scripts entry first");
                return;
            }
            int which = Logs.bothVersions(all) ? filmPick(dialog, "Edit", all) : 0;
            if (which < 0 || which > 2) return;
            filmEditor(app, dialog, at, which, which == 2 ? Logs.appearanceOf(all) : which == 1 ? Logs.scriptWithLookOf(all) : Logs.scriptOf(all), fill);
        });
        row2.add(filmEdit);
        // Extract: a SogniChat run's answers' sections (Avatar, Action, Background) from its log, the rest left out.
        JButton extract = new JButton(LogExtract.EXTRACT);
        extract.setName("logs-extract");
        extract.setToolTipText("A SogniChat run's answers' sections (Avatar, Action, Background) from its log, into one file or a file each");
        extract.addActionListener(e -> {
            if (shownEntry != null) extractAsk(app, dialog, shownEntry, shownAll);
        });
        row2.add(extract);
        // Not sorted: the text selected in the entry into the Action table.
        JButton toActions = new JButton(Logs.TO_ACTIONS);
        toActions.setName("logs-to-actions");
        toActions.setToolTipText("Not sorted: the selected text into the Action table (SogniChat's Process actions table)");
        toActions.addActionListener(e -> {
            if (shownEntry == null || !Logs.UNSORTED.equals(shownEntry.type)) {
                javax.swing.JOptionPane.showMessageDialog(dialog, "Open a " + Logs.UNSORTED + " entry and select its text first");
                return;
            }
            // (Nothing selected: the text copied instead.)
            String clip = null;
            try {
                clip = (String) java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor);
            } catch (Exception ignored) {
            }
            String[] got = Logs.selectedForActions(text.getText(), text.getSelectionStart(), text.getSelectionEnd(), clip);
            if (got == null) {
                javax.swing.JOptionPane.showMessageDialog(dialog, Logs.TO_ACTIONS_NONE);
                return;
            }
            // Into which group: by the Action tab's word lists, none, or one of the table's groups (Cancel: nothing added).
            java.util.List<String> groups = Logs.actionGroupChoices();
            Object g = javax.swing.JOptionPane.showInputDialog(dialog, "Into which group?", Logs.TO_ACTIONS, javax.swing.JOptionPane.PLAIN_MESSAGE, null, groups.toArray(), groups.get(0));
            if (g == null) return;
            javax.swing.JOptionPane.showMessageDialog(dialog, Logs.addAction(got, g.toString()));
        });
        // A right click (or long press): the selection (or the text copied) into one of the Action tab's word lists.
        toActions.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                if (!e.isPopupTrigger() && !javax.swing.SwingUtilities.isRightMouseButton(e)) return;
                if (shownEntry == null || !Logs.UNSORTED.equals(shownEntry.type)) return;
                String clip = null;
                try {
                    clip = (String) java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor);
                } catch (Exception ignored) {
                }
                String[] got = Logs.selectedForActions(text.getText(), text.getSelectionStart(), text.getSelectionEnd(), clip);
                javax.swing.JOptionPane.showMessageDialog(dialog, actionWord(dialog, got == null ? "" : got[1].replaceAll("\\s+", " ").trim()));
            }
        });
        row2.add(toActions);
        row2.add(find);
        // ▲ ▼: the entry's text a page up or down.
        JButton pageUp = new JButton("\u25b2");
        pageUp.setName("logs-page-up");
        JButton pageDown = new JButton("\u25bc");
        pageDown.setName("logs-page-down");
        row2.add(pageUp);
        row2.add(pageDown);
        // List ▲ ▼: the list of entries (Program runs' hundreds of runs) a page up or down.
        JButton listUp = new JButton("List \u25b2");
        listUp.setName("logs-list-page-up");
        JButton listDown = new JButton("List \u25bc");
        listDown.setName("logs-list-page-down");
        row2.add(listUp);
        row2.add(listDown);
        north.add(row1);
        north.add(row2);
        JScrollPane left = new JScrollPane(list);
        left.setPreferredSize(new Dimension(420, 480));
        JScrollPane right = new JScrollPane(text);
        right.setPreferredSize(new Dimension(620, 480));
        pageUp.addActionListener(e -> page(right, -1));
        pageDown.addActionListener(e -> page(right, 1));
        listUp.addActionListener(e -> page(left, -1));
        listDown.addActionListener(e -> page(left, 1));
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

    /** The entry shown: its texts with no file (@text lines), the entry and its whole text (Extract). */
    static java.util.Map<String, String> shownTexts = java.util.Collections.emptyMap();
    static Logs.Entry shownEntry;
    static String shownAll;

    /** The text moved a page up (-1) or down. */
    static void page(JScrollPane pane, int way) {
        javax.swing.JScrollBar bar = pane.getVerticalScrollBar();
        int step = Math.max(40, pane.getViewport().getExtentSize().height - 40);
        bar.setValue(Math.max(0, Math.min(bar.getMaximum(), bar.getValue() + way * step)));
    }

    /** What Extract said last; the scenarios' answers (kinds {avatar, action, background}, one file) and folder. */
    static volatile String extractSaid = "";
    static boolean[] extractKinds;
    static Boolean extractOne;
    static File extractDir;

    /** Extract: which sections (All, Avatar, Action, Background), then one file or a file each, into a folder picked. */
    static void extractAsk(Pulsekit app, java.awt.Component parent, Logs.Entry e, String all) {
        if (!LogExtract.has(all)) {
            extractSaid = "No SogniChat answers in this entry";
            javax.swing.JOptionPane.showMessageDialog(parent, extractSaid);
            return;
        }
        boolean[] k = extractKinds;
        boolean one;
        if (k == null) {
            final javax.swing.JCheckBox[] boxes = new javax.swing.JCheckBox[LogExtract.KINDS.length];
            JPanel p = new JPanel();
            p.setLayout(new javax.swing.BoxLayout(p, javax.swing.BoxLayout.Y_AXIS));
            p.add(new JLabel("The answers' sections to extract (the rest of the log is left out):"));
            for (int i = 0; i < boxes.length; i++) {
                boxes[i] = new javax.swing.JCheckBox(LogExtract.KINDS[i], true);
                p.add(boxes[i]);
            }
            boxes[0].addActionListener(ev -> {
                for (int i = 1; i < boxes.length; i++) boxes[i].setSelected(boxes[0].isSelected());
            });
            for (int i = 1; i < boxes.length; i++) boxes[i].addActionListener(ev -> boxes[0].setSelected(boxes[1].isSelected() && boxes[2].isSelected() && boxes[3].isSelected()));
            javax.swing.JRadioButton oneB = new javax.swing.JRadioButton("Into one file", true), each = new javax.swing.JRadioButton("Into separate files (a folder)");
            javax.swing.ButtonGroup g = new javax.swing.ButtonGroup();
            g.add(oneB);
            g.add(each);
            p.add(oneB);
            p.add(each);
            if (javax.swing.JOptionPane.showConfirmDialog(parent, p, LogExtract.EXTRACT + ": " + e.title, javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE)
                != javax.swing.JOptionPane.OK_OPTION) return;
            k = new boolean[] {boxes[1].isSelected(), boxes[2].isSelected(), boxes[3].isSelected()};
            one = oneB.isSelected();
        } else one = extractOne == null || extractOne;
        if (!k[0] && !k[1] && !k[2]) {
            extractSaid = "Nothing to extract: tick a kind of section";
            javax.swing.JOptionPane.showMessageDialog(parent, extractSaid);
            return;
        }
        File dir = extractDir;
        if (dir == null) {
            JFileChooser fc = new JFileChooser();
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            fc.setDialogTitle(LogExtract.EXTRACT + ": the folder to write into");
            if (fc.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return;
            dir = fc.getSelectedFile();
        }
        try {
            java.util.List<String[]> pieces = LogExtract.pieces(all, k[0], k[1], k[2], TextReady.setting(PromptDb.dir(), "SogniChat.java"));
            String base = ("log-" + e.title).replaceAll("[\\\\/:*?\"<>|]+", "_").replaceAll("\\s+", "_");
            if (base.length() > 60) base = base.substring(0, 60);
            base += "-" + LogExtract.said(k[0], k[1], k[2]);
            if (pieces.isEmpty()) extractSaid = "No such sections in the log's answers";
            else if (one) {
                File f = new File(dir, base + ".txt");
                java.nio.file.Files.write(f.toPath(), LogExtract.bytes(LogExtract.oneFile(pieces)));
                extractSaid = "Extracted " + pieces.size() + " sections into one file: " + f.getPath();
            } else {
                File sub = new File(dir, base);
                sub.mkdirs();
                for (String[] pc : pieces) java.nio.file.Files.write(new File(sub, pc[0]).toPath(), LogExtract.bytes(pc[1]));
                extractSaid = "Extracted " + pieces.size() + " sections into separate files: " + sub.getPath();
            }
        } catch (Exception ex) {
            extractSaid = "Could not extract: " + ex.getMessage();
        }
        app.setNow(extractSaid);
        if (extractKinds == null) javax.swing.JOptionPane.showMessageDialog(parent, extractSaid);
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

    /** The word into one of the Action tab's word lists: the list (or a new one), then its synonym group (or a word of its own, or a new group). What was done. */
    static String actionWord(java.awt.Component at, String word) {
        return wordToList(at, word, 1);
    }

    /** 📖: the word into a word list of Word lists' tab `tab` (-1: any list): the list (or a new one), then its synonym group. */
    static String wordToList(java.awt.Component at, String word, int tab) {
        if (word.isEmpty()) return "Select the text to add first";
        java.util.List<String> names = tab < 0 ? WordLists.names() : WordLists.namesIn(tab);
        java.util.List<String> items = new java.util.ArrayList<String>(names);
        items.add("New list\u2026");
        Object l = javax.swing.JOptionPane.showInputDialog(at, "Add \"" + word + "\" to which " + (tab < 0 ? "" : WordLists.TABS[tab] + " ") + "word list?", tab == 1 ? Logs.TO_ACTIONS : WordLists.TITLE, javax.swing.JOptionPane.PLAIN_MESSAGE, null, items.toArray(), items.get(0));
        if (l == null) return "Nothing added";
        if (!names.contains(l)) {
            String list = javax.swing.JOptionPane.showInputDialog(at, "List name, e.g. Poses", "New word list", javax.swing.JOptionPane.PLAIN_MESSAGE);
            if (list == null || list.trim().isEmpty()) return "Nothing added";
            WordLists.save(list.trim(), tab == 1 ? WordLists.withPart(word + "\n", WordLists.ACTION) : tab == 2 ? WordLists.withPart(word + "\n", WordLists.BACKGROUND) : word + "\n");
            return word + " added to the new word list " + list.trim();
        }
        String list = l.toString();
        java.util.List<String> groups = WordLists.groups(list);
        java.util.List<String> rows = new java.util.ArrayList<String>(groups);
        rows.add("A word of its own");
        rows.add("New synonym group\u2026");
        Object g = javax.swing.JOptionPane.showInputDialog(at, list + ": which synonym group?", WordLists.TITLE, javax.swing.JOptionPane.PLAIN_MESSAGE, null, rows.toArray(), rows.get(0));
        if (g == null) return "Nothing added";
        String group = groups.contains(g) ? g.toString() : null;
        if ("New synonym group\u2026".equals(g)) {
            group = javax.swing.JOptionPane.showInputDialog(at, "Group name, e.g. Kneeling", "New synonym group in " + list, javax.swing.JOptionPane.PLAIN_MESSAGE);
            if (group == null || group.trim().isEmpty()) return "Nothing added";
        }
        String said = WordLists.add(list, group, word);
        return said == null ? word + " is in " + list + " already" : said;
    }
}
