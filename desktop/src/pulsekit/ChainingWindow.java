package pulsekit;

import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;

/**
 * Chaining (the desktop's, as the phone's Utils > Chaining): the chains, the one picked with its description and programs in
 * order (✕ takes one out, ↑ moves it up), Add new chain, Add chain program, Delete chain. A program's Params use one with
 * Chaining list: when its batch is over, its pictures go through the chain's programs, step by step.
 */
final class ChainingWindow {
    private ChainingWindow() {}

    /** The window shown last and what was said (the scenarios). */
    static JDialog last;
    static volatile String said = "";
    /** Answers in place of the questions (the scenarios): a new chain's name, its description; a program to add. */
    static volatile String newName, newAbout, addProgram;

    static void show(final java.awt.Component parent, String pick) {
        if (last != null) last.dispose();
        final JDialog d = new JDialog(javax.swing.SwingUtilities.getWindowAncestor(parent), Chains.TITLE);
        d.setModalityType(java.awt.Dialog.ModalityType.MODELESS);
        last = d;
        final JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 12, 10, 12));
        final java.util.List<String> names = Chains.names();
        final JComboBox<String> list = new JComboBox<String>(names.isEmpty() ? new String[] {"None, add new"} : names.toArray(new String[0]));
        list.setName("chaining-list");
        if (pick != null && names.contains(pick)) list.setSelectedItem(pick);
        list.setAlignmentX(0f);
        col.add(list);
        final JPanel detail = new JPanel();
        detail.setLayout(new BoxLayout(detail, BoxLayout.Y_AXIS));
        detail.setAlignmentX(0f);
        col.add(detail);
        final Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            detail.removeAll();
            String name = names.isEmpty() ? null : (String) list.getSelectedItem();
            Chains.Chain c = name == null ? null : Chains.get(name);
            if (c == null) detail.add(new JLabel("No chains yet. Add new chain, then Add chain program."));
            else {
                if (c.about.length() > 0) detail.add(new JLabel(c.about));
                JLabel order = new JLabel(c.steps.isEmpty() ? "No programs yet: Add chain program." : "Order: " + c.said());
                order.setName("chaining-order");
                detail.add(order);
                for (int i = 0; i < c.steps.size(); i++) {
                    final int at = i;
                    JPanel r = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
                    r.setAlignmentX(0f);
                    r.add(new JLabel((i + 1) + ". " + SogniSections.app(c.steps.get(i)) + (prompt(name, i).isEmpty() ? "" : " \u2699")));
                    // Configure: this step's own prompt (empty: its program's own).
                    JButton conf = new JButton("Configure");
                    conf.setName("chaining-configure:" + i);
                    conf.addActionListener(e -> {
                        javax.swing.JTextArea area = new javax.swing.JTextArea(prompt(name, at), 6, 40);
                        area.setLineWrap(true);
                        area.setWrapStyleWord(true);
                        String typed = configureAnswer;
                        if (typed == null) {
                            int ok = JOptionPane.showConfirmDialog(d, new javax.swing.JScrollPane(area), Chains.TITLE + " \u00b7 " + name + " \u00b7 step " + (at + 1) + " \u00b7 prompt (empty: the program's own)", JOptionPane.OK_CANCEL_OPTION);
                            if (ok != JOptionPane.OK_OPTION) return;
                            typed = area.getText();
                        }
                        setPrompt(name, at, typed);
                        said = "Chain " + name + ", step " + (at + 1) + ": " + SogniSections.app(Chains.get(name).steps.get(at)) + (typed.trim().isEmpty() ? " (its own prompt)" : ", with the prompt set");
                        fill[0].run();
                    });
                    r.add(conf);
                    if (i > 0) {
                        JButton up = new JButton("↑");
                        up.setName("chaining-up:" + i);
                        up.addActionListener(e -> {
                            java.util.List<String> s = new java.util.ArrayList<String>(Chains.get(name).steps);
                            java.util.Collections.swap(s, at, at - 1);
                            Chains.setSteps(name, s);
                            String p0 = prompt(name, at), p1 = prompt(name, at - 1);
                            setPrompt(name, at, p1);
                            setPrompt(name, at - 1, p0);
                            fill[0].run();
                        });
                        r.add(up);
                    }
                    JButton x = new JButton("✕");
                    x.setName("chaining-remove:" + i);
                    x.addActionListener(e -> {
                        java.util.List<String> s = new java.util.ArrayList<String>(Chains.get(name).steps);
                        s.remove(at);
                        Chains.setSteps(name, s);
                        for (int k = at; k < s.size(); k++) setPrompt(name, k, prompt(name, k + 1));
                        setPrompt(name, s.size(), "");
                        fill[0].run();
                    });
                    r.add(x);
                    detail.add(r);
                }
            }
            detail.revalidate();
            detail.repaint();
            d.pack();
        };
        list.addActionListener(e -> fill[0].run());
        JPanel buttons = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 6));
        buttons.setAlignmentX(0f);
        JButton add = new JButton("Add new chain");
        add.setName("chaining-add");
        add.addActionListener(e -> {
            String n = newName != null ? newName : JOptionPane.showInputDialog(d, "Chain name", "Add new chain", JOptionPane.QUESTION_MESSAGE);
            if (n == null) return;
            String about = newAbout != null ? newAbout : JOptionPane.showInputDialog(d, "Description (optional)", "Add new chain", JOptionPane.QUESTION_MESSAGE);
            if (!Chains.add(n.trim(), about == null ? "" : about)) {
                said = n.trim().isEmpty() ? "A chain needs a name" : "There is a chain named " + n.trim() + " already";
                JOptionPane.showMessageDialog(d, said);
                return;
            }
            said = "Added the chain " + n.trim();
            show(parent, n.trim());
        });
        buttons.add(add);
        JButton progs = new JButton("Add chain program");
        progs.setName("chaining-programs");
        progs.addActionListener(e -> {
            String name = names.isEmpty() ? null : (String) list.getSelectedItem();
            if (name == null) {
                said = "Add a chain first";
                JOptionPane.showMessageDialog(d, said);
                return;
            }
            java.util.List<String> choices = choices();
            Object p = addProgram != null ? addProgram
                : JOptionPane.showInputDialog(d, "Program to add after the chain's programs", "Add chain program", JOptionPane.QUESTION_MESSAGE, null, choices.toArray(), choices.isEmpty() ? null : choices.get(0));
            if (p == null) return;
            Chains.addStep(name, p.toString());
            said = "Chain " + name + ": " + Chains.get(name).said();
            fill[0].run();
        });
        buttons.add(progs);
        JButton del = new JButton("Delete chain");
        del.setName("chaining-delete");
        del.addActionListener(e -> {
            String name = names.isEmpty() ? null : (String) list.getSelectedItem();
            if (name == null) return;
            if (newName == null && JOptionPane.showConfirmDialog(d, "Delete the chain \"" + name + "\"?", "Delete chain?", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            Chains.delete(name);
            said = "Deleted the chain " + name;
            show(parent, null);
        });
        buttons.add(del);
        JButton close = new JButton("Close");
        close.addActionListener(e -> d.dispose());
        buttons.add(close);
        col.add(buttons);
        d.setContentPane(col);
        fill[0].run();
        d.setLocationRelativeTo(parent);
        d.setVisible(true);
    }

    /** Configure's answer in place of its window (the scenarios). */
    static volatile String configureAnswer;

    /** The steps' own prompts (Configure), kept as the phone keeps them, by chain and step. */
    static java.io.File promptsFile() {
        return new java.io.File(new java.io.File(System.getProperty("user.home", "."), ".pulsekit"), "chain-steps.properties");
    }

    static synchronized java.util.Properties prompts() {
        java.util.Properties p = new java.util.Properties();
        try (java.io.InputStream in = new java.io.FileInputStream(promptsFile())) {
            p.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // none yet
        }
        return p;
    }

    /** A step's own prompt ("": its program's own). */
    static String prompt(String chain, int step) {
        return prompts().getProperty(key(chain, step), "");
    }

    static synchronized void setPrompt(String chain, int step, String prompt) {
        java.util.Properties p = prompts();
        if (prompt == null || prompt.trim().isEmpty()) p.remove(key(chain, step));
        else p.setProperty(key(chain, step), prompt.trim());
        try (java.io.OutputStream out = new java.io.FileOutputStream(promptsFile())) {
            promptsFile().getParentFile().mkdirs();
            p.store(new java.io.OutputStreamWriter(out, java.nio.charset.StandardCharsets.UTF_8), "Chaining steps' own prompts");
        } catch (Exception ignored) {
            // not kept
        }
    }

    /** A step's key, as the phone's (pk-chainstep-<chain>-<step>). */
    static String key(String chain, int step) {
        return "pk-chainstep-" + chain.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "_") + "-" + step;
    }

    /** The programs a chain can have: the Java menu's (as the phone lists them), SogniChat_Chain after SogniChat. */
    static java.util.List<String> choices() {
        java.util.List<String> out = new java.util.ArrayList<String>();
        for (String p : AppSettings.programs(java.util.Arrays.asList(ProgramFiles.list("Java")))) if (p.endsWith(".java") && !out.contains(p)) out.add(p);
        int at = out.indexOf("SogniChat.java");
        if (!out.contains(Chains.CHAT_STEP)) out.add(at < 0 ? out.size() : at + 1, Chains.CHAT_STEP);
        // SogniPedit_Random_Chain: SogniPedit with a random outfit for each picture, after SogniPedit.
        int pe = out.indexOf("SogniPedit.java");
        if (!out.contains(RandomOutfit.STEP)) out.add(pe < 0 ? out.size() : pe + 1, RandomOutfit.STEP);
        return out;
    }
}
