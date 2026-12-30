package pulsekit;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import pulsekit.Engine;

import static pulsekit.Pulsekit.*;

/** The PyJav page: programs, prompts, run modes, input/output files, results and Params. */
final class PyJav {
    final Pulsekit app;

    PyJav(Pulsekit app) {
        this.app = app;
        // JoinVideo --size, SogniVideo --join_size: VLC makes the videos one size first.
        JoinSizes.sizer = VideoRender.sizer();
        AudioMix.mp3 = Mp3Decode::parseStereo;
        AudioMix.aac = AudioMixerWindow::decodeAac;
        TrackRecorder.inputs = AudioMixerWindow.inputs();
        // SogniMusic, MidiDrumGen, DrumMidi_CRT --to_mixer: their results become mixer tracks.
        MixerOut.folder = AudioMixerWindow.folder();
        // A run's tracks wait for the question (which go in, replacing or joining the mixer's) when it is done.
        MixerOut.ask = true;
        MixerOut.kit = () -> {
            if (app.playback == null) return null;
            app.playback.fillMissingVoices();
            return app.playback.mixVoices();
        };
        MixerOut.changed = () -> javax.swing.SwingUtilities.invokeLater(AudioMixerWindow::refresh);
    }

    /** The arguments: one line for the program, wrapped over a few on screen (many VST paths do not fit one). */
    javax.swing.JTextArea pyExtra;

    JButton pyRecent;

    JLabel pyHint;

    JButton pyInputBtn;

    String pyInputToken;

    String pyOutputPath;

    String pyHintPlain = "";
    /** What the last run wrote in the output box; only that text can be saved as results. */
    String runLog;

    java.util.List<PyJavRecent.Item> pyRecentItems = new java.util.ArrayList<PyJavRecent.Item>();

    boolean pyRecentMute;

    JButton pyRun;

    String promptRunMode = "bash";

    JButton pyRunBash;

    JButton pyRunCmd;

    JButton pyRunAi;

    JPanel pyPromptModes;

    JLabel pyEditorCaption;

    String promptDescription = "";

    String promptCategory = "";

    String promptModel = "";

    String promptResult = "";

    String promptOutputName = "";

    boolean promptOutputInvented;

    JPanel buildPyPage() {
        JPanel jPanel = new JPanel(new BorderLayout(0, 8));
        jPanel.setOpaque(false);
        JLabel jLabel = new JLabel("PyJav");
        jLabel.setFont(new Font("SansSerif", 1, 20));
        jLabel.setForeground(FG);
        JPanel north = new JPanel();
        north.setOpaque(false);
        north.setLayout(new BoxLayout(north, 1));
        north.add(jLabel);
        north.add(Box.createVerticalStrut(8));
        // Recent: each program once; a click loads it, a right click lists its runs (Run starts it).
        this.pyRecent = new JButton("Select program \u25be");
        this.pyRecent.setName("pyjav-recent");
        this.pyRecent.setBackground(ELEV);
        this.pyRecent.setForeground(FG);
        this.pyRecent.setHorizontalAlignment(JButton.LEFT);
        this.pyRecent.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        this.pyRecent.setAlignmentX(0.0f);
        this.reloadPyRecent(0);
        this.pyRecent.addActionListener(ev -> this.recentMenu().show(this.pyRecent, 0, this.pyRecent.getHeight()));
        north.add(this.pyRecent);
        north.add(Box.createVerticalStrut(6));
        north.add(app.programMenus.buildProgramMenus());
        this.pyHint = new JLabel("Possible extra args appear here after you browse a file.");
        this.pyHint.setForeground(FG);
        this.pyHint.setAlignmentX(0.0f);
        north.add(Box.createVerticalStrut(6));
        north.add(this.pyHint);
        north.add(Box.createVerticalStrut(8));
        JPanel modes = new JPanel(new FlowLayout(0, 8, 0));
        modes.setOpaque(false);
        modes.setAlignmentX(0.0f);
        this.pyRunBash = app.action("bash", ELEV, FG, () -> this.selectPromptRun("bash"));
        this.pyRunCmd = app.action("cmd", ELEV, FG, () -> this.selectPromptRun("cmd"));
        this.pyRunAi = app.action("AI", ELEV, FG, () -> this.selectPromptRun("ai"));
        modes.add(this.pyRunBash);
        modes.add(this.pyRunCmd);
        modes.add(this.pyRunAi);
        this.pyPromptModes = modes;
        this.pyPromptModes.setVisible(false);
        north.add(modes);
        this.paintPromptModes();
        JPanel controls = new JPanel(new FlowLayout(0, 8, 0));
        controls.setOpaque(false);
        controls.setAlignmentX(0.0f);
        controls.add(app.action("Browse file", ELEV, FG, () -> this.browsePyFile()));
        this.pyInputBtn = app.action("Browse input", ELEV, FG, () -> this.browseInputFile());
        this.pyInputBtn.setVisible(false);
        controls.add(this.pyInputBtn);
        controls.add(app.action("Params", ELEV, FG, () -> this.openParams()));
        // Params and Run apart: a click meant for Params no longer starts a run.
        controls.add(javax.swing.Box.createHorizontalStrut(28));
        this.pyRun = app.action("Run", HIT, BG, () -> this.runPython());
        controls.add(this.pyRun);
        // Return: back to what opened this program (the Media browser, for Upscale/resize image).
        this.pyReturn = app.action("Return to Media browser", ELEV, FG, () -> this.doReturn());
        this.pyReturn.setName("pyjav-return");
        this.pyReturn.setVisible(this.returnTo != null);
        controls.add(this.pyReturn);
        // Back (Process as a reference): the program picked was not the one: its Params as before, the program asked again.
        this.pyBack = app.action("Back: pick another program", ELEV, FG, () -> this.runParamsBack());
        this.pyBack.setName("pyjav-back");
        this.pyBack.setVisible(false);
        controls.add(this.pyBack);
        // Stop batch: BatchRun's runs end after the one in progress.
        this.pyBatchStop = app.action("Stop batch", ELEV, FG, () -> this.stopBatch());
        this.pyBatchStop.setName("pyjav-batch-stop");
        this.pyBatchStop.setVisible(BatchQueue.current() != null);
        controls.add(this.pyBatchStop);
        // Stop script: a Python script running now (vst_render.py ends after the file in progress, then tests and zips).
        this.pyScriptStop = app.action("Stop", ELEV, FG, () -> this.stopScript());
        this.pyScriptStop.setName("pyjav-script-stop");
        this.pyScriptStop.setVisible(PythonRun.current != null);
        controls.add(this.pyScriptStop);
        // Arguments: a click shows or hides the args field. Hidden at first, as Params sets the args.
        final JButton extraLab = new JButton("Arguments \u25b8");
        extraLab.setName("pyjav-args-head");
        extraLab.setForeground(MUTED);
        extraLab.setContentAreaFilled(false);
        extraLab.setBorderPainted(false);
        extraLab.setFocusPainted(false);
        extraLab.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        // The arguments get a row of their own, as wide as the page.
        final JPanel argsRow = new JPanel(new BorderLayout());
        argsRow.setOpaque(false);
        argsRow.setAlignmentX(0.0f);
        argsRow.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        argsRow.setVisible(false);
        extraLab.addActionListener(e -> {
            boolean open = !this.pyExtra.isVisible();
            this.pyExtra.setVisible(open);
            argsRow.setVisible(open);
            extraLab.setText(open ? "Arguments \u25be" : "Arguments \u25b8");
            north.revalidate();
            north.repaint();
        });
        controls.add(extraLab);
        this.pyExtra = new javax.swing.JTextArea(1, 22);
        this.pyExtra.setLineWrap(true);
        this.pyExtra.setWrapStyleWord(true);
        this.pyExtra.setFont(javax.swing.UIManager.getFont("TextField.font"));
        // Still one line for the program: Enter adds no line, a pasted one becomes a space.
        this.pyExtra.getInputMap().put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, 0), "none");
        ((javax.swing.text.AbstractDocument) this.pyExtra.getDocument()).setDocumentFilter(new javax.swing.text.DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int offset, String text, javax.swing.text.AttributeSet attr) throws javax.swing.text.BadLocationException {
                super.insertString(fb, offset, text == null ? null : text.replaceAll("[\\r\\n]+", " "), attr);
            }

            @Override
            public void replace(FilterBypass fb, int offset, int length, String text, javax.swing.text.AttributeSet attrs) throws javax.swing.text.BadLocationException {
                super.replace(fb, offset, length, text == null ? null : text.replaceAll("[\\r\\n]+", " "), attrs);
            }
        });
        this.pyExtra.setVisible(false);
        this.pyExtra.setBackground(ELEV);
        this.pyExtra.setForeground(FG);
        this.pyExtra.setCaretColor(FG);
        this.pyExtra.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        this.pyExtra.setToolTipText("Optional extra command-line flags, e.g. --out groove.mid");
        // Three lines shown; more scroll.
        JScrollPane extraScroll = new JScrollPane(this.pyExtra, javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        extraScroll.setName("pyjav-args-scroll");
        extraScroll.setBorder(BorderFactory.createLineBorder(BORDER));
        int lineHeight = this.pyExtra.getFontMetrics(this.pyExtra.getFont()).getHeight();
        extraScroll.setPreferredSize(new Dimension(200, ARGS_LINES * lineHeight + 14));
        argsRow.add(extraScroll, BorderLayout.CENTER);
        north.add(controls);
        argsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, extraScroll.getPreferredSize().height + 6));
        north.add(argsRow);
        app.pyEditor = new JTextArea(PythonRun.defaultScript());
        app.codeSave.watch(app.pyEditor);
        app.pyEditor.setFont(new Font(Font.MONOSPACED, 0, 12));
        app.pyEditor.setBackground(ELEV);
        app.pyEditor.setForeground(FG);
        app.pyEditor.setCaretColor(FG);
        app.pyEditor.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        // Code's menu: Select all, Cut, Copy, Paste, Open in editor window, Save text as.
        TextMenu.attach(app.pyEditor, menu -> {
            menu.add(this.menuItem("Open in editor window", "code-editor", () -> this.openInEditor(true)));
            menu.add(this.menuItem("Save text as\u2026", "code-save-as", () -> SaveText.save(app, this.codeName(), app.pyEditor.getText())));
        });
        JScrollPane scroll = new JScrollPane(app.pyEditor);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER));
        app.pyLog = new JTextArea(6, 40);
        // Output's menu: Select all and Copy, Open in editor window, Save text as (and a run's results file).
        TextMenu.attach(app.pyLog, menu -> {
            menu.add(this.menuItem("Open in editor window", "output-editor", () -> this.openInEditor(false)));
            String results = this.runLog != null && this.runLog.equals(app.pyLog.getText()) ? PyJavHints.resultsFileName(app.pyName) : null;
            if (results != null) menu.add(this.menuItem("Save as " + results, "output-save-results", () -> SaveText.save(app, results, app.pyLog.getText())));
            menu.add(this.menuItem("Save text as\u2026", "output-save-as", () -> SaveText.save(app, this.outputName(), app.pyLog.getText())));
        });
        app.pyLog.setEditable(false);
        // Output is read, not edited (its newest lines last): Home and End go to its start and its end.
        app.pyLog.getInputMap().put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_HOME, 0), javax.swing.text.DefaultEditorKit.beginAction);
        app.pyLog.getInputMap().put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_END, 0), javax.swing.text.DefaultEditorKit.endAction);
        app.pyLog.setLineWrap(true);
        app.pyLog.setWrapStyleWord(true);
        app.pyLog.setFont(new Font(Font.MONOSPACED, 0, 11));
        app.pyLog.setBackground(ELEV);
        app.pyLog.setForeground(MUTED);
        app.pyLog.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        app.pyLog.setText("Output appears here.");
        JScrollPane logScroll = new JScrollPane(app.pyLog);
        logScroll.setBorder(BorderFactory.createLineBorder(BORDER));
        logScroll.setPreferredSize(new Dimension(100, 120));
        // The editor and the output each under a headline (Code or Prompt, Output), with room between.
        this.pyEditorCaption = new JLabel("Code");
        this.pyEditorCaption.setForeground(FG);
        this.pyEditorCaption.setFont(this.pyEditorCaption.getFont().deriveFont(Font.BOLD));
        this.pyEditorCaption.setBorder(BorderFactory.createEmptyBorder(10, 2, 4, 0));
        this.pyEditorCaption.setName("pyjav-editor-caption");
        JPanel editorBox = new JPanel(new BorderLayout());
        editorBox.setOpaque(false);
        editorBox.add((Component)this.pyEditorCaption, "North");
        editorBox.add((Component)scroll, "Center");
        JLabel outputHead = new JLabel("Output");
        outputHead.setForeground(FG);
        outputHead.setFont(outputHead.getFont().deriveFont(Font.BOLD));
        outputHead.setBorder(BorderFactory.createEmptyBorder(14, 2, 4, 0));
        outputHead.setName("pyjav-output-head");
        JPanel outputBox = new JPanel(new BorderLayout());
        outputBox.setOpaque(false);
        // A Sogni run's workflow id, copied with one click as soon as the run prints it.
        this.copyWorkflow = new JButton("Copy workflow id");
        this.copyWorkflow.setName("pyjav-copy-workflow");
        this.copyWorkflow.setVisible(false);
        this.copyWorkflow.addActionListener(e -> this.copyWorkflowId());
        JPanel outTop = new JPanel(new BorderLayout());
        outTop.setOpaque(false);
        outTop.add(outputHead, BorderLayout.WEST);
        // The run's state beside the headline: "Running… 10:05 elapsed", then how it ended.
        this.pyStatus = new JLabel(" ");
        this.pyStatus.setName("pyjav-status");
        this.pyStatus.setForeground(MUTED);
        this.pyStatus.setBorder(BorderFactory.createEmptyBorder(14, 12, 4, 0));
        outTop.add(this.pyStatus, BorderLayout.CENTER);
        outTop.add(this.copyWorkflow, BorderLayout.EAST);
        outputBox.add((Component)outTop, "North");
        outputBox.add((Component)logScroll, "Center");
        jPanel.add((Component)north, "North");
        // Code and Output share the rest; the line between them is dragged to give either more room.
        this.pySplit = new javax.swing.JSplitPane(javax.swing.JSplitPane.VERTICAL_SPLIT, editorBox, outputBox);
        this.pySplit.setName("pyjav-split");
        this.pySplit.setOpaque(false);
        this.pySplit.setBorder(BorderFactory.createEmptyBorder());
        this.pySplit.setContinuousLayout(true);
        this.pySplit.setResizeWeight(0.65);
        // Home and End are the text's keys, never the divider's (a split pane moves it with them).
        for (int key : new int[] {java.awt.event.KeyEvent.VK_HOME, java.awt.event.KeyEvent.VK_END})
            this.pySplit.getInputMap(javax.swing.JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(javax.swing.KeyStroke.getKeyStroke(key, 0), "none");
        this.pySplit.setDividerSize(8);
        editorBox.setMinimumSize(new Dimension(50, 60));
        outputBox.setMinimumSize(new Dimension(50, 60));
        jPanel.add((Component)this.pySplit, "Center");
        // The program run last (Recent's first) is open when PyJav starts, once the window is built.
        SwingUtilities.invokeLater(this::openLastProgram);
        return jPanel;
    }

    /** The program shown when PyJav starts: the one run last, with its parameters (not run). */
    String lastOpened;

    /**
     * PyJav starts with the program run last (Recent's first) and its parameters, not run, unless a
     * program was opened already (a file given to the app).
     */
    void openLastProgram() {
        if (!"drum_midi.py".equals(app.pyName)) return;
        this.reloadPyRecent(0);
        if (this.pyRecentItems == null || this.pyRecentItems.isEmpty()) return;
        PyJavRecent.Item last = this.pyRecentItems.get(0);
        this.applyPyRecent(last);
        this.lastOpened = last.name;
    }

    /** Code above, Output below: the divider between them is dragged. */
    javax.swing.JSplitPane pySplit;

    /** Recent prompts' menu shown last (for the tests). */
    static javax.swing.JPopupMenu lastRecent;

    /** Copy workflow id: shown once the run going on (or the last one) has printed "Workflow: <id>". */
    JButton copyWorkflow;
    String workflowId;

    /** The workflow id the run printed, on the button (null: hidden). */
    void showWorkflow(String id) {
        this.workflowId = id;
        if (this.copyWorkflow == null) return;
        this.copyWorkflow.setVisible(id != null);
        if (id != null) this.copyWorkflow.setText("Copy workflow id (" + (id.length() > 14 ? id.substring(0, 14) + "\u2026" : id) + ")");
    }

    /** The workflow id onto the clipboard. */
    void copyWorkflowId() {
        if (this.workflowId == null) return;
        try {
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(this.workflowId), null);
            // In Params' --workflow list too (when it is not there yet).
            SogniHistory.started(this.workflowId, app.pyName, System.currentTimeMillis());
            app.setNow("Copied workflow id " + this.workflowId);
        } catch (Exception ex) {
            app.setNow("Workflow id: " + this.workflowId);
        }
    }

    void browsePyFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Python, Java, or prompt");
        chooser.setFileFilter(new FileNameExtensionFilter("Python, Java, JavaScript, prompt, or playlist", "py", "java", "class", "jar", "js", "mjs", "cjs", "ts", "tsx", "prompt", "pls"));
        if (chooser.showOpenDialog(app) != 0) return;
        File file = chooser.getSelectedFile();
        if (file == null) return;
        try {
            byte[] data = Files.readAllBytes(file.toPath());
            String name = file.getName();
            String low = name.toLowerCase();
            boolean binary = low.endsWith(".jar") || low.endsWith(".class");
            if (!(low.endsWith(".py") || low.endsWith(".java") || low.endsWith(".prompt") || low.endsWith(".pls") || low.endsWith(".js") || low.endsWith(".mjs") || low.endsWith(".cjs") || low.endsWith(".ts") || low.endsWith(".tsx") || binary)) {
                if (app.pyLog != null) app.pyLog.setText("Pick a .py, .java, .js, .ts, .class, .jar, .prompt, or .pls file.");
                return;
            }
            if (low.endsWith(".jar") && JavaRun.zipEntry(data, "pattern.json") != null) {
                if (app.pyLog != null) app.pyLog.setText("That JAR is a kit snapshot, not a program.");
                return;
            }
            this.loadProgram(name, data, binary);
            app.codeSave.opened(file);
            app.pyInputPath = null;
            String src = binary ? "" : new String(data, StandardCharsets.UTF_8);
            String status = low.endsWith(".prompt")
                ? "Run as bash, cmd, or AI."
                : low.endsWith(".pls") ? PLS_HINT
                : PyJavHints.status(name, src, data);
            PyJavRecent.remember(this.pyRecentDir(), name, "", src, binary ? data : null);
            this.reloadPyRecent(0);
            this.showPyHint(status);
            if (low.endsWith(".prompt")) this.loadPromptRefs(src);
        } catch (Exception ex) {
            if (app.pyLog != null) app.pyLog.setText("Could not open that file: " + ex.getMessage());
        }
    }

    void showPromptModes() {
        boolean prompt = app.pyName != null && app.pyName.toLowerCase().endsWith(".prompt");
        if (this.pyPromptModes != null) this.pyPromptModes.setVisible(prompt);
        if (this.pyEditorCaption != null) this.pyEditorCaption.setText(prompt ? "Prompt" : "Code");
    }

    void selectPromptRun(String mode) {
        if (mode == null) mode = "bash";
        String chosen = PromptRun.normalizeType(mode);
        if (chosen.length() == 0 && "ai".equals(mode.toLowerCase())) chosen = "ai";
        if (chosen.length() == 0) chosen = "bash";
        this.promptRunMode = chosen;
        this.paintPromptModes();
        if (app.pyName != null && app.pyName.toLowerCase().endsWith(".prompt")) this.showPromptReport();
    }

    void paintPromptModes() {
        this.paintPromptMode(this.pyRunBash, "bash");
        this.paintPromptMode(this.pyRunCmd, "cmd");
        this.paintPromptMode(this.pyRunAi, "ai");
    }

    void showPromptReport() {
        DesktopAi.Found found = DesktopAi.present();
        String report = PromptRun.report(this.promptCategory, this.promptRunMode, found.grok, found.sogni, found.claude);
        if (this.promptOutputName != null && this.promptOutputName.length() > 0) report = report + "\nOutput file: " + this.promptOutputName;
        if (app.pyLog != null) app.pyLog.setText(report);
        if (this.pyHint != null) this.pyHint.setText(report);
    }

    /** Picks an output name. Asks when the format is unclear. Blank keeps a log. False means cancel. */
    boolean preparePromptOutput() {
        String defined = this.promptResult == null ? "" : this.promptResult.trim();
        String body = app.pyEditor == null ? "" : app.pyEditor.getText();
        String fileName = PromptRun.chooseOutputName(app.pyName, this.promptCategory, this.promptRunMode, this.promptModel, body, defined);
        this.promptOutputInvented = defined.length() == 0;
        if (this.promptOutputInvented && PromptRun.logOutput(fileName)) {
            String answer = JOptionPane.showInputDialog(app, "The output format is unclear. Enter a name and extension, or leave blank and PyJav will write a log.", "Output file name", JOptionPane.QUESTION_MESSAGE);
            if (answer == null) return false;
            answer = answer.trim();
            if (answer.length() > 0) fileName = PromptRun.chooseOutputName(app.pyName, this.promptCategory, this.promptRunMode, this.promptModel, body, answer);
        }
        this.promptOutputName = fileName;
        File dir = new File(System.getProperty("user.home", "."), ".pulsekit/pyjav-out");
        if (!dir.isDirectory()) dir.mkdirs();
        this.pyOutputPath = new File(dir, fileName).getAbsolutePath();
        return true;
    }

    void runDesktopAi(String body) {
        DesktopAi.Found found = DesktopAi.present();
        if (found.choices.isEmpty()) {
            String report = PromptRun.report(this.promptCategory, "ai", false, false, false);
            if (app.pyLog != null) app.pyLog.setText(report);
            return;
        }
        DesktopAi.Choice chosen = found.choices.get(0);
        if (found.choices.size() > 1) {
            String[] labels = new String[found.choices.size()];
            for (int i = 0; i < found.choices.size(); i++) labels[i] = found.choices.get(i).name;
            Object pick = JOptionPane.showInputDialog(app, "Which system should run this prompt?", "PyJav", JOptionPane.QUESTION_MESSAGE, null, labels, labels[0]);
            if (pick == null) {
                if (app.pyLog != null) app.pyLog.setText("Cancelled.");
                return;
            }
            for (int i = 0; i < found.choices.size(); i++) {
                if (found.choices.get(i).name.equals(pick)) chosen = found.choices.get(i);
            }
        }
        final DesktopAi.Choice choice = chosen;
        final String prompt = body == null ? "" : body;
        if (!"api".equals(choice.kind)) {
            String line = DesktopAi.launch(choice, prompt);
            String shown = PromptRun.report(this.promptCategory, "ai", found.grok, found.sogni, found.claude) + "\n" + line + "\nOutput file: " + this.promptOutputName;
            this.writePromptOutput(shown);
            if (app.pyLog != null) app.pyLog.setText(shown);
            this.runLog = shown;
            app.setNow(line);
            return;
        }
        if (app.pyLog != null) app.pyLog.setText("Running…");
        if (this.pyRun != null) this.pyRun.setEnabled(false);
        new Thread(() -> {
            final JavaRun.Result result = PromptRun.run(prompt, "ai");
            SwingUtilities.invokeLater(() -> {
                if (this.pyRun != null) this.pyRun.setEnabled(true);
                String shown = result == null || result.log == null || result.log.length() == 0 ? "(no output)" : result.log;
                shown = shown + "\nOutput file: " + this.promptOutputName;
                this.writePromptOutput(shown);
                if (app.pyLog != null) app.pyLog.setText(shown);
                this.runLog = shown;
                app.setNow("Grok");
            });
        }, "pulsekit-ai").start();
    }

    void writePromptOutput(String text) {
        if (!this.promptOutputInvented || this.promptOutputName == null || this.pyOutputPath == null) return;
        try {
            File file = new File(this.pyOutputPath);
            if (file.isFile() && file.length() > 0) return;
            if (!PromptRun.logOutput(this.promptOutputName)) return;
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            Files.write(file.toPath(), (text == null ? "" : text).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    void paintPromptMode(JButton button, String mode) {
        if (button == null) return;
        boolean on = mode.equals(this.promptRunMode);
        button.setBackground(on ? HIT : ELEV);
        button.setForeground(on ? BG : FG);
    }

    /** A playlist opened into the code area: Run plays it. */
    static final String PLS_HINT = "A playlist: Run plays it with PlayList.java (the Playlist window, Editor and Viewer).";

    /** The last playlist Run handed to PlayList.java, for the tests. */
    JavaRun.Result lastPlsRun;

    /**
     * A .pls in the code area run: the text (as edited) handed to PlayList.java; what it wrote kept
     * with the playlists and opened in the Playlist window.
     */
    void runPls(final String name, final String text) {
        if (app.pyLog != null) app.pyLog.setText("Running\u2026");
        app.setNow("PlayList.java: Running\u2026");
        new Thread(() -> {
            JavaRun.Result r;
            try {
                File in = new File(new File(PromptDb.dir(), "pyjav-in"), new File(name).getName());
                in.getParentFile().mkdirs();
                Files.write(in.toPath(), text.getBytes(StandardCharsets.UTF_8));
                java.util.List<String> argv = new java.util.ArrayList<String>();
                argv.add(in.getAbsolutePath());
                r = JavaRun.run("PlayList.java", new String(ProgramFiles.read("Java", "PlayList.java"), StandardCharsets.UTF_8), null, argv);
            } catch (Exception ex) {
                r = new JavaRun.Result("Failed: " + ex.getMessage(), new java.util.ArrayList<JavaRun.FileOut>(), 1);
            }
            final JavaRun.Result done = r;
            SwingUtilities.invokeLater(() -> {
                this.lastPlsRun = done;
                if (app.pyLog != null) app.pyLog.setText(done.log);
                String list = PlaylistWindow.kept(app, done);
                if (list != null) PlaylistWindow.open(app, list);
            });
        }, "pulsekit-pls").start();
    }

    private javax.swing.JMenuItem menuItem(String label, String name, Runnable click) {
        javax.swing.JMenuItem item = new javax.swing.JMenuItem(label);
        item.setName(name);
        item.addActionListener(e -> click.run());
        return item;
    }

    /** The Code area's file name (the program's, or script.py). */
    String codeName() {
        return app.pyName == null || app.pyName.isEmpty() ? "script.py" : app.pyName;
    }

    /** The Output's file name to offer: "SogniVideo-output.txt". */
    String outputName() {
        return this.codeName().replaceAll("\\.[A-Za-z0-9]+$", "") + "-output.txt";
    }

    /** Open in editor window: the Output's text, or the Code's (which Back to Code puts back). */
    void openInEditor(boolean code) {
        if (code) {
            TextEditorWindow.open(app, this.codeName() + " \u2014 Pulsekit editor", this.codeName(), app.pyEditor.getText(), edited -> app.pyEditor.setText(edited));
        } else {
            TextEditorWindow.open(app, this.outputName() + " \u2014 Pulsekit editor", this.outputName(), app.pyLog.getText(), null);
        }
    }

    /** The Install question shown last (for the tests). */
    static String lastPipQuestion;

    /**
     * Install for a script that stopped for a library that is not installed: the Python Pulsekit
     * runs is named (pip in a command window may install into another), and Install runs
     * python -m pip install for that Python, then the script again.
     */
    /** The Pythons offerPip looks through (the tests give their own); null: those on this computer. */
    static java.util.function.Supplier<java.util.List<PythonRun.Found>> pythonsFound;

    void offerPip(final java.util.List<String> packages) {
        new Thread(() -> {
            final String python = PythonRun.whichPython();
            // Another Python on the computer may have them already (pip in a command window installs into its own).
            PythonRun.Found other = null;
            java.util.List<PythonRun.Found> all = pythonsFound != null ? pythonsFound.get() : PythonRun.found();
            for (PythonRun.Found f : all) {
                if (f.path.equalsIgnoreCase(python)) continue;
                if (PythonRun.hasPackages(f.path, packages)) {
                    other = f;
                    break;
                }
            }
            String version = "";
            for (PythonRun.Found f : all) if (f.path.equalsIgnoreCase(python)) version = f.version;
            final PythonRun.Found useIt = other;
            final String pythonVersion = version;
            javax.swing.SwingUtilities.invokeLater(() -> {
                if (useIt != null) {
                    lastPipQuestion = PipMissing.otherHasIt(packages, python, useIt.label());
                    Object[] options = {"Use that Python", "Install here", "No"};
                    int answer = javax.swing.JOptionPane.showOptionDialog(app, lastPipQuestion, "Python for scripts",
                        javax.swing.JOptionPane.YES_NO_CANCEL_OPTION, javax.swing.JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
                    if (answer == 0) {
                        AppSettings.setPythonPath(useIt.path);
                        app.setNow("Scripts run with " + useIt.label() + ": running again");
                        this.runPython();
                        return;
                    }
                    if (answer != 1) {
                        app.setNow("Not installed: " + String.join(", ", packages) + " (General settings > " + AppSettings.PYTHON + " picks another Python)");
                        return;
                    }
                    this.pipInstall(packages, python, pythonVersion);
                    return;
                }
                lastPipQuestion = PipMissing.question(packages, python);
                Object[] options = {"Install", "No"};
                int answer = javax.swing.JOptionPane.showOptionDialog(app, lastPipQuestion, "Install " + String.join(", ", packages) + "?",
                    javax.swing.JOptionPane.YES_NO_OPTION, javax.swing.JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
                if (answer != 0) {
                    app.setNow("Not installed: " + String.join(", ", packages) + " (python -m pip install " + String.join(" ", packages) + " with " + python + ")");
                    return;
                }
                this.pipInstall(packages, python, pythonVersion);
            });
        }, "python-which").start();
    }

    /** python -m pip install for the Python Pulsekit runs, then the script again; a package with none for this Python is said so. */
    void pipInstall(final java.util.List<String> packages, final String python, final String version) {
        if (this.pyRun != null) this.pyRun.setEnabled(false);
        app.setNow("Installing " + String.join(", ", packages) + " for " + python + "\u2026");
        if (app.pyLog != null) app.pyLog.append("\n\nInstalling " + String.join(", ", packages) + " for " + python + "\u2026\n");
        final StringBuilder log = new StringBuilder();
        new Thread(() -> {
            boolean ok = PythonRun.pipInstall(packages, line -> {
                synchronized (log) {
                    log.append(line).append('\n');
                }
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (app.pyLog != null) app.pyLog.append(line + "\n");
                });
            });
            javax.swing.SwingUtilities.invokeLater(() -> {
                if (this.pyRun != null) this.pyRun.setEnabled(true);
                if (!ok) {
                    String said;
                    synchronized (log) {
                        said = log.toString();
                    }
                    if (PipMissing.noPackageFor(said)) {
                        String note = PipMissing.noPackageNote(packages, python, version);
                        app.setNow(note);
                        if (app.pyLog != null) app.pyLog.append("\n" + note + "\n");
                        javax.swing.JOptionPane.showMessageDialog(app, note, "No package for this Python", javax.swing.JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    app.setNow("pip could not install " + String.join(", ", packages) + ": see its output below");
                    return;
                }
                app.setNow("Installed " + String.join(", ", packages) + ": running again");
                this.runPython();
            });
        }, "pip-install").start();
    }

    /** Batch log's run: SogniChat's arguments with the copied texts' folder as its Input folder (taken by the next run). */

    void runPython() {
        if (app.pyEditor == null) return;
        final String listed = app.programMenus.listedSourceToRun();
        final String src = listed != null ? listed : app.pyEditor.getText();
        final String name = app.pyName == null || app.pyName.isEmpty() ? "drum_midi.py" : app.pyName;
        if (Chains.chainOnly(name)) {
            if (app.pyLog != null) app.pyLog.setText(name.replace(".java", "") + " " + Chains.CHAIN_ONLY);
            return;
        }
        // A playlist: PlayList.java plays it.
        if (name.toLowerCase().endsWith(".pls")) {
            this.runPls(name, src);
            return;
        }
        // A batch's next run goes on without asking (the run before may still be storing).
        boolean batchStep = this.batchStep;
        this.batchStep = false;
        if (!batchStep && this.mustWait(name, true)) return;
        final byte[] bytes = app.pyBytes;
        final boolean promptProg = name.toLowerCase().endsWith(".prompt");
        final String runSrc = promptProg ? PromptRun.withoutDescription(this.promptDescription, src) : src;
        if (promptProg && !this.preparePromptOutput()) {
            if (app.pyLog != null) app.pyLog.setText("Cancelled.");
            return;
        }
        if (promptProg && "ai".equals(this.promptRunMode)) {
            this.runDesktopAi(runSrc);
            return;
        }
        if (!promptProg) {
            this.promptOutputInvented = false;
            this.promptOutputName = "";
        }
        // Saved Params for this program replace its own switches; file paths stay.
        final java.util.List<ProgramParams.Param> runParams = ProgramParams.parse(PyJavHints.programText(name, src, bytes));
        final String field = this.pyExtra != null ? this.pyExtra.getText() : "";
        final String savedNow = this.loadParams(app.pyName);
        String extra0 = ProgramParams.merge(runParams, field, savedNow);
        // Avatar_Randomizer's Sogni writes them: SogniChat's Params with its requests' folder as the Input folder.
        this.sogniWroteArgv = null;
        if (this.sogniWrites != null && "SogniChat.java".equals(name)) {
            @SuppressWarnings("unchecked")
            java.util.List<String> ra = this.sogniWrites.length > 2 ? (java.util.List<String>) this.sogniWrites[2] : null;
            this.sogniWroteArgv = ra;
            @SuppressWarnings("unchecked")
            java.util.Map<String, String[]> af = this.sogniWrites.length > 3 ? (java.util.Map<String, String[]>) this.sogniWrites[3] : null;
            this.sogniWroteAfters = af;
            this.sogniWroteDir = (File) this.sogniWrites[0];
            this.sogniWroteAsked = this.sogniWrites.length > 6 && this.sogniWrites[6] instanceof Integer ? ((Integer) this.sogniWrites[6]).intValue() : ((Integer) this.sogniWrites[1]).intValue();
            this.sogniWroteRound = this.sogniWrites.length > 4 && this.sogniWrites[4] instanceof Integer ? ((Integer) this.sogniWrites[4]).intValue() : 0;
            @SuppressWarnings("unchecked")
            java.util.List<JavaRun.FileOut> kept = this.sogniWrites.length > 5 && this.sogniWrites[5] instanceof java.util.List ? (java.util.List<JavaRun.FileOut>) this.sogniWrites[5] : null;
            this.sogniWroteKept = kept;
            StringBuilder sb = new StringBuilder();
            // Blend with other: its picture (a video's first frame) sent with each request.
            File blend = SogniWrites.blendPicture(ra);
            if (ra != null && ra.contains("--blend_other")) this.testNote(SogniWrites.blendSaid(ra, blend));
            for (String a : SogniWrites.chatArgs(JavaRun.split(extra0), (File) this.sogniWrites[0], ((Integer) this.sogniWrites[1]).intValue(), blend))
                sb.append(sb.length() == 0 ? "" : " ").append(JavaRun.quoteArg(a));
            extra0 = sb.toString();
        }
        this.sogniWrites = null;
        final String extra = extra0;
        // SogniPedit's and SogniPadd's Input folder: a batch, the program run once for each file (FolderRuns);
        // its Input group: each section of the group; both set: asked which.
        final java.util.List<String> given = JavaRun.split(extra);
        // SogniChat's Batch log: the picked logs' text files copied into a folder of their own, that folder run as the Input folder.
        final String fromBatch = !batchStep && "SogniChat.java".equals(name) ? BatchInput.of(given) : null;
        if (fromBatch != null) {
            File base = new File(System.getProperty("user.home"), ".pulsekit");
            String said = BatchInput.copy(base, fromBatch, (n, where) -> {
                try {
                    File f = new File(where == null ? "" : where);
                    return f.isFile() ? java.nio.file.Files.readAllBytes(f.toPath()) : null;
                } catch (Exception ex) {
                    return null;
                }
            });
            java.util.List<Object[]> logs = BatchInput.logs(fromBatch);
            this.testNote("SogniChat: " + said);
            if (logs.isEmpty()) return;
            // Not sent to Sogni: the texts not processed yet (at most Max files) sorted as SogniChat's answers are
            // (word lists, groups, avatar and background files as its Params say), then marked processed.
            java.util.List<String> args = BatchInput.argsFor(given, BatchInput.folder(base, fromBatch, logs));
            java.util.List<String> notes = new java.util.ArrayList<String>();
            java.util.List<JavaRun.FileOut> texts = BatchInput.texts(args, notes);
            for (String n : notes) this.testNote(n);
            if (texts.isEmpty()) {
                this.testNote(BatchInput.NOTHING_LEFT);
                return;
            }
            this.testNote(BatchInput.sorting(texts.size()));
            TextReady.takeAutoExclude(PromptDb.dir(), name, args);
            AnswerParts.take(name, args);
            java.util.List<PythonRun.FileOut> files = new java.util.ArrayList<PythonRun.FileOut>();
            for (JavaRun.FileOut f : texts) files.add(new PythonRun.FileOut(f.name, f.bytes));
            this.saveAnswers(name, args, files);
            ChatFolder.markDone(ChatFolder.key(args), BatchInput.namesOf(texts));
            this.testNote("Batch log: " + texts.size() + " text" + (texts.size() == 1 ? "" : "s") + " sorted (marked processed)");
            return;
        }
        final String inGroup = !batchStep && FolderRuns.wanted(name) ? InputGroup.of(given) : null;
        final boolean inFolder = !batchStep && FolderRuns.folderRun(name, given);
        if (inGroup != null || inFolder) {
            String choice = null;
            if (inGroup != null && inFolder) {
                Object[] picks = {InputGroup.BOTH, InputGroup.FOLDER, InputGroup.GROUP};
                int ans = inputChoice != null ? inputChoice.intValue() : JOptionPane.showOptionDialog(app, InputGroup.ASK, "Input", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, picks, picks[0]);
                if (ans < 0) return;
                choice = String.valueOf(picks[ans]);
            }
            boolean doGroup = inGroup != null && !InputGroup.FOLDER.equals(choice);
            boolean doFolder = inFolder && !InputGroup.GROUP.equals(choice);
            if (doGroup) {
                java.util.List<PromptVault.SogniSection> secs;
                try {
                    secs = InputGroup.sections(PromptDb.vault(), name, inGroup);
                } catch (Exception ex) {
                    secs = new java.util.ArrayList<PromptVault.SogniSection>();
                }
                if (secs.isEmpty()) {
                    this.testNote(SogniSections.app(name) + ": no sections in group " + inGroup);
                    if (!doFolder) return;
                } else {
                    final java.util.List<ProgramParams.Param> rp = runParams;
                    final String folderProgram = name;
                    if (doFolder) this.afterBatch = () -> this.startFolderRun(folderProgram, rp, given);
                    this.testNote("Group " + inGroup + ": " + secs.size() + " section" + (secs.size() == 1 ? "" : "s") + " of " + SogniSections.app(name));
                    this.runSections(name, runParams, secs);
                    return;
                }
            }
            this.startFolderRun(name, runParams, given);
            return;
        }
        if ("vst_render.py".equals(name)) {
            VstLists.rememberKits(extra);
            VstLists.rememberPlugins(extra);
            // Pulsekit's map files where vst_render finds them (~/.pulsekit/maps): --test uses drum-kits.txt when --map is empty.
            VstLists.unpackMaps();
        }
        // Switches typed in the field (a --plugin by hand) go into the Params too: they stay for the next run.
        if (savedNow != null && ProgramParams.typed(runParams, field).length() > 0)
            this.saveParams(app.pyName, ProgramParams.build(runParams, ProgramParams.values(runParams, ProgramParams.typed(runParams, extra), "")));
        File outDir = new File(System.getProperty("user.home", "."), ".pulsekit");
        if (app.pyInputPath != null && app.pyInputPath.length() > 0) {
            File parent = new File(app.pyInputPath).getParentFile();
            if (parent != null) outDir = parent;
        }
        if (!outDir.isDirectory()) outDir.mkdirs();
        final String filled = PyJavHints.fillArgs(extra, this.pyHintPlain, this.pyInputToken, app.pyInputPath, outDir.getAbsolutePath());
        String hintedOut = PyJavHints.outputFile(app.pyInputPath, (this.pyHintPlain == null ? "" : this.pyHintPlain) + "\n" + extra, outDir.getAbsolutePath());
        if (!(promptProg && this.promptOutputInvented && this.pyOutputPath != null && this.pyOutputPath.length() > 0)) this.pyOutputPath = hintedOut;
        final String outPath = this.pyOutputPath == null ? "" : this.pyOutputPath;
        if (this.pyExtra != null && filled.length() > 0) this.pyExtra.setText(filled);
        PyJavRecent.remember(this.pyRecentDir(), name, filled, src, bytes);
        this.reloadPyRecent(0);
        java.util.List<String> runArgs;
        if ((app.pyInputPath != null && app.pyInputPath.length() > 0) || outPath.length() > 0) {
            runArgs = PyJavHints.programArgs(filled, this.pyInputToken, app.pyInputPath, this.pyHintPlain, outDir.getAbsolutePath());
        } else {
            runArgs = PythonRun.kitArgv(src, app.bpm(), app.style, app.bars, app.swingBar.getVal(), extra, app.tsNum, app.tsDen);
        }
        // A step of Midi2Wav's test (CompareHits on the test's files): exactly these arguments.
        if (this.forcedArgs != null) {
            runArgs = new java.util.ArrayList<String>(this.forcedArgs);
            this.forcedArgs = null;
        }
        // The key file from Drum Midi Settings for every program that takes one (ImageUpscaler's runs have an input file).
        runArgs = JavaRun.withKeyFile(this.programText(), new java.util.ArrayList<String>(runArgs));
        // Midi2Wav without a SoundFont: Pulsekit's kit (the active drum set) as one.
        if (JavaRun.needsKit(name, runArgs)) {
            try {
                File kitDir = new File(PromptDb.dir(), "pyjav-in");
                kitDir.mkdirs();
                File kit = new File(kitDir, "Pulsekit-kit.sf2");
                Files.write(kit.toPath(), AudioIo.encodeSf2(app.playback.mixVoices(), "Pulsekit"));
                runArgs = JavaRun.withKit(runArgs, kit.getAbsolutePath());
            } catch (Exception ex) {
                app.setNow("Could not write Pulsekit's kit as a SoundFont: " + ex.getMessage());
            }
        }
        // Hydrogen songs and patterns, and Reaper projects, given to a program: their MIDI.
        runArgs = DrumFiles.midiArgs(runArgs, new File(PromptDb.dir(), "pyjav-in"));
        // MediaBrowser without a folder: the one the Media browser opened last.
        if ("MediaBrowser.java".equals(name)) {
            MediaBrowser.loadLoop();
            runArgs = MediaDir.withLastRoot(runArgs);
        }
        // A batch (MidiDrumGen --count, vst_render.py --dir, CompareHits --batch): a plain folder name is
        // in the program files folder, not the run's temporary one.
        runArgs = ProgramFolder.batchFolders(name, runArgs, this.programFolder());
        // vst_render.py --padset: the Pads tab's drum set picked, written as a SoundFont for it.
        runArgs = JavaRun.withPadSet(name, runArgs, new File(new File(PromptDb.dir(), "pyjav-in"), "padsets"));
        // vst_render.py --test, --mp3 (Wav2Mp3 being in it) and the cymbal model bench: Pulsekit's DrumMidi_CRT.jar and this Java for it.
        if ("vst_render.py".equals(name) && JavaRun.needsDrumMidi(runArgs) || DkKits.PROGRAM.equals(name)) {
            try {
                runArgs = JavaRun.withDrumMidi(name, runArgs, new File(new File(PromptDb.dir(), "pyjav-in"), "DrumMidi_CRT.jar"), ProgramFiles.read("Java", "DrumMidi_CRT.jar"));
            } catch (Exception ex) {
                app.setNow("Could not hand DrumMidi_CRT.jar to the test: " + ex.getMessage());
            }
        }
        // Params' Save this run into DB: taken off (the program never sees it), stored after the run.
        boolean saving = false;
        while (runArgs.remove(PromptKeep.SAVE_RUN)) saving = true;
        this.saveRun = saving;
        // Params' Destination subfolder: taken off too, kept with the run's download (Move puts its files there).
        final String subPattern = DownloadMove.takeSub(runArgs);
        // Params' Batch folder: taken off; a batch's run (Run sections, an input folder, Auto render) keeps its files
        // there instead of Download (the folder's % codes filled in once, at the batch's first run).
        final String batchPattern = DownloadMove.takeBatch(runArgs);
        // SogniChat with Output name: its raw chat not written (the processed copy is saved under that name).
        final boolean rawKept = ChatFolder.rawKept(name, "SogniChat.java".equals(name) ? this.programText() : null, runArgs);
        this.chatRawKept = rawKept;
        final BatchQueue inBatchQ = BatchQueue.runOf(name);
        // A run of another program, not a batch's: its ready screens have no Back.
        if (inBatchQ == null && !name.equals(readyBackFor)) readyBack = null;
        // Params' Batch group: taken off; a batch's run gets %g in its output name filled in with it (its files go in it after).
        String groupPattern = DownloadMove.takeValue(runArgs, DownloadMove.BATCH_GROUP);
        // Params' Usage warning: read before a batch (batchNext), not the program's.
        DownloadMove.takeValue(runArgs, SogniUsage.WARN_PARAM);
        // Chain and Batch prompt: Pulsekit's (the chain starts when the run or batch is over).
        Chain.forChat(name, runArgs);
        Chain.strip(runArgs);
        Chains.strip(runArgs);
        InputGroup.strip(runArgs);
        BatchInput.strip(runArgs);
        // SogniChat's Auto-exclude words: kept with its Document ready setting (its answers processed so).
        TextReady.takeAutoExclude(PromptDb.dir(), name, runArgs);
        // Strict duplicate rule: Pulsekit's (SogniChat's folder listing reads it).
        ChatFolder.takeStrict(runArgs);
        // Persona (Sogni_RTV): the Avatars subcollection's pictures as references, its avatar text before the prompt.
        if (("Sogni_RTV.java".equals(name) || "SogniPedit.java".equals(name)) && runArgs.contains(Persona.TOKEN)) {
            try {
                MediaCollections.load(PromptDb.vault());
            } catch (Exception ignored) {
                // none known: said below
            }
            Persona.Fetch onDisk = e -> MediaCollections.KIND_FILE.equals(e.kind) && new File(e.ref).isFile() ? new File(e.ref) : null;
            if ("SogniPedit.java".equals(name)) Persona.applyPedit(runArgs, onDisk);
            else Persona.apply(runArgs, 12, 9, onDisk);
            if (Persona.said != null) this.testNote(Persona.said);
        }
        // SogniChat's Avatars tab: kept for its answers (Pulsekit's).
        AnswerParts.take(name, runArgs);
        // SogniPedit's Randomize outfit: a random outfit into its prompt, new for each run.
        String outfit = RandomOutfit.take(name, runArgs, g -> {
            try {
                return RandomOutfit.groupNames(PromptDb.vault(), g);
            } catch (Exception ex) {
                return new java.util.ArrayList<String>();
            }
        });
        if (outfit != null) this.testNote(outfit);
        if (inBatchQ != null && groupPattern.length() > 0) {
            if (inBatchQ.group == null) inBatchQ.group = BatchGroup.resolve(PromptDb.dir(), groupPattern);
            java.util.List<String> groupFilled = BatchGroup.withGroup(ProgramParams.parse(this.programText()), runArgs, inBatchQ.group);
            if (groupFilled != runArgs) {
                runArgs.clear();
                runArgs.addAll(groupFilled);
            }
        }
        if (inBatchQ != null && batchPattern.length() > 0 && inBatchQ.outFolder == null)
            inBatchQ.outFolder = ProgramFolder.outdir(DownloadMove.sizeCodes(BatchGroup.fillGroup(batchPattern, inBatchQ.group), runArgs), this.programFolder()).getAbsolutePath();
        final boolean savingRun = saving;
        // SogniChat: Auto render with no Send to program: run without it, or choose the program (kept in the Params).
        if (ChatFolder.autoWithoutProgram(name, runArgs)) {
            Object[] options = {ChatFolder.RUN_WITHOUT_AUTO, ChatFolder.CHOOSE_PROGRAM, "Cancel"};
            int ans = this.chatAnswer != null ? this.chatAnswer[0] : JOptionPane.showOptionDialog(app, ChatFolder.AUTO_NO_PROGRAM, "Auto render", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
            if (ans == 0) ChatFolder.withoutAuto(runArgs);
            else if (ans == 1) {
                Object chosen = this.chatAnswer != null ? ChatFolder.RENDER_PROGRAMS[this.chatAnswer[1]]
                    : JOptionPane.showInputDialog(app, "Render the answer with", "Auto render", JOptionPane.QUESTION_MESSAGE, null, ChatFolder.RENDER_PROGRAMS, ChatFolder.RENDER_PROGRAMS[0]);
                if (chosen == null) {
                    app.setNow("Not run");
                    return;
                }
                java.util.List<ProgramParams.Param> cps = ProgramParams.parse(this.programText());
                this.saveParams(name, ProgramParams.withValue(cps, this.loadParams(name), "--send_program", chosen.toString()));
                runArgs.add("--send_program");
                runArgs.add(chosen.toString());
            } else {
                app.setNow("Not run");
                return;
            }
        }
        // Silent auto mode with Output name, Output folder or Send to group empty: asked first.
        java.util.List<String> chatEmpty = ChatFolder.silentEmpty(name, "SogniChat.java".equals(name) ? ProgramParams.parse(this.programText()) : new java.util.ArrayList<ProgramParams.Param>(), runArgs);
        if (!chatEmpty.isEmpty()) {
            Object[] options = {ChatFolder.RUN_ANYWAY, "Cancel"};
            int ans = this.chatAnswer != null ? this.chatAnswer[2] : JOptionPane.showOptionDialog(app, ChatFolder.silentEmptyAsk(chatEmpty), "Silent auto mode", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[1]);
            if (ans != 0) {
                app.setNow("Not run");
                return;
            }
        }
        // PlayList --nogui without a list writes the Default playlist: its file given.
        final java.util.List<String> argv = Playlist.withDefault(name, runArgs, PromptDb.dir());
        // SogniMusic's test without drums asked for: said first (DrumMidi would find nothing to check).
        String drums = Midi2WavTest.drumsWarning(name, argv);
        if (drums != null) {
            Object[] options = {"Run anyway", "Cancel"};
            int ans = JOptionPane.showOptionDialog(app, drums, "SogniMusic test", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]);
            if (ans != 0) {
                app.setNow("Not run: SogniMusic's test needs drums");
                return;
            }
        }
        // A reconnect (the run timed out with its workflow still going on Sogni) carries on this run.
        final boolean reconnect = this.reconnectDownload != 0 || this.reconnectNote != null;
        if (!reconnect) this.reconnects = 0;
        final String note = this.reconnectNote;
        this.reconnectNote = null;
        if (app.pyLog != null) app.pyLog.setText(note == null ? "Running…" : note + "\nRunning…");
        if (this.pyRun != null) this.pyRun.setEnabled(false);
        // The run is pending (PendingOps) until what it stores in the prompt library is stored.
        PromptDb.dir();
        final String pending = PendingOps.guarded(name, false) ? PendingOps.add(name, PendingOps.files(argv), saving || PendingOps.storesInDb(argv)) : null;
        // File > Downloads: the Sogni run is in progress until its result is in.
        SogniDownloads.init(PromptDb.dir());
        final long download = this.reconnectDownload != 0 ? this.reconnectDownload
            : (pending != null || SogniDownloads.other(name)) && SogniDownloads.listed(name) ? SogniDownloads.started(name, System.currentTimeMillis()) : 0;
        this.reconnectDownload = 0;
        // Create again (File > Downloads): the arguments this run had.
        if (download != 0) SogniDownloads.args(download, filled);
        // The "Running…" line: the time it has run, and its latest news (queued, reconnecting, progress).
        final JavaRun.Live live = new JavaRun.Live();
        // Stop's run (JavaRun.live() is the program thread's own).
        this.runLive = live;
        this.liveArgv = argv;
        this.liveName = name;
        // Its workflow id and exact arguments kept with its download: Resume download if the app is closed.
        if (download != 0) {
            SogniDownloads.argv(download, argv);
            if (subPattern.length() > 0) SogniDownloads.subfolder(download, subPattern);
            live.download(download);
        }
        if (note != null) live.add(note + "\n");
        final String head = note == null ? "" : note + "\n";
        final javax.swing.Timer tick = new javax.swing.Timer(1000, null);
        final String[] lastLine = new String[] {app.pyLog == null ? null : app.pyLog.getText()};
        app.setNow(name + ": Running\u2026");
        final String[] lastTop = new String[] {name + ": Running\u2026"};
        // Kept by the program: shown again when it is picked after another (SogniPedit's Params looked at meanwhile).
        final Shown runShown = new Shown(live, head, lastLine, lastTop);
        RUNNING.put(name, runShown);
        this.showWorkflow(null);
        tick.addActionListener(ev -> {
            // Its workflow id, once printed: Copy workflow id.
            String wf = SogniDownloads.workflowIn(live.text());
            if (wf != null && !wf.equals(this.workflowId)) this.showWorkflow(wf);
            // DrumMidi without a hit for a while: asked whether to abort.
            String noHits = JavaRun.noHitsQuestion(name, live, System.currentTimeMillis());
            if (noHits != null) {
                live.askedAt = System.currentTimeMillis();
                tick.stop();
                Object[] options = {"Abort", "Keep waiting"};
                int ans = JOptionPane.showOptionDialog(app, noHits, name, JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]);
                if (ans == 0) {
                    live.abort();
                    app.setNow("Aborting " + name + "\u2026");
                    return;
                }
                live.askedAt = System.currentTimeMillis();
                tick.start();
            }
            // The top line shows the same time and news (while nothing else was put there).
            if (lastTop[0] != null && lastTop[0].equals(app.nowPlaying.getText())) {
                lastTop[0] = JavaRun.runningTop(name, live, System.currentTimeMillis());
                app.setNow(lastTop[0]);
            }
            if (this.pyStatus != null && name.equals(app.pyName)) this.pyStatus.setText(name + ": " + JavaRun.runningStatus(live, System.currentTimeMillis()));
            if (app.pyLog == null || lastLine[0] == null || !lastLine[0].equals(app.pyLog.getText())) return;
            // The lines printed so far, each with its time, the newest at the end (scrolled to).
            String tail = JavaRun.runningTail(live);
            String line = tail.length() == 0 ? "Running\u2026" : tail;
            if (!line.equals(app.pyLog.getText())) {
                app.pyLog.setText(line);
                app.pyLog.setCaretPosition(app.pyLog.getDocument().getLength());
            }
            lastLine[0] = line;
        });
        tick.start();
        new Thread(() -> {
            JavaRun.track(live);
            final boolean javaProg = !promptProg && isJavaName(name);
            java.util.List<String> runArgv = argv;
            if (promptProg) {
                runArgv = new java.util.ArrayList<String>(argv);
                runArgv.add("--pk-run");
                runArgv.add(this.promptRunMode);
                if (this.promptOutputInvented && outPath.length() > 0 && !runArgv.contains(outPath)) runArgv.add(outPath);
            }
            // Stop: Python scripts, and Java programs too (SogniMusic started with the wrong Params).
            if (this.pyScriptStop != null) SwingUtilities.invokeLater(() -> this.pyScriptStop.setVisible(true));
            final long runStarted = System.currentTimeMillis();
            // SogniMusic --outdir: the run's tracks, WAVs and zip kept in that folder (% codes filled in, made when missing).
            String outdirArg = ProgramFolder.outdirArg(name, argv);
            this.runOutDir = outdirArg == null ? null : ProgramFolder.outdir(outdirArg, this.programFolder());
            // The batch run's own folder (the avatar round's Avatar folder, Background folder) before the batch's.
            if (this.runOutDir == null && inBatchQ != null && inBatchQ.runOutDir().length() > 0) this.runOutDir = ProgramFolder.outdir(DownloadMove.sizeCodes(BatchGroup.fillGroup(inBatchQ.runOutDir(), inBatchQ.group), argv), this.programFolder());
            if (this.runOutDir == null && inBatchQ != null && inBatchQ.outFolder != null && batchPattern.length() > 0) this.runOutDir = new File(inBatchQ.outFolder);
            if (this.runOutDir != null && !this.runOutDir.isDirectory()) this.runOutDir.mkdirs();
            // Where the run's files are kept: an output name's %n counts the files there too.
            System.setProperty("pulsekit.outdir", (this.runOutDir != null ? this.runOutDir : this.programFolder()).getAbsolutePath());
            final PythonRun.Result result = promptProg
                ? asPython(JavaRun.run(name, runSrc, bytes, runArgv))
                : javaProg
                    ? asPython(JavaRun.run(name, src, bytes, argv))
                    : PythonRun.run(src, name, argv);
            // File > Logs (Logging on): the run's arguments, exit code and output.
            Logs.run(name, promptProg ? runArgv : argv, result.code, result.log, runStarted);
            // vst_render's test: its test beat's hits into the drum sound library.
            if ("vst_render.py".equals(name)) DrumLibraryWindow.fromRun(app, result.log);
            // DK_Tool: its kits into File > Logs, Batches (a kit's zip or .sf2 there: its test beat, or onto the pads).
            if (DkKits.PROGRAM.equals(name)) {
                int at = argv.indexOf("--songs");
                DkKits.log(result.log, at >= 0 && at + 1 < argv.size() ? argv.get(at + 1) : null);
            }
            // DrumMidi --make-set: the song's own drums as a new drum set on the Pads page.
            PadKits.fromSong(app, result.log);
            javax.swing.SwingUtilities.invokeLater(() -> {
                tick.stop();
                RUNNING.remove(name, runShown);
                if (this.pyScriptStop != null) this.pyScriptStop.setVisible(false);
                if (this.pyRun != null) this.pyRun.setEnabled(true);
                // The library work below runs on this same thread, before anything else can start.
                PendingOps.done(pending);
                // Timed out (or the network went away) while the workflow goes on on Sogni: joined again.
                java.util.List<String> again = javaProg && this.reconnects < JavaRun.RECONNECTS ? JavaRun.reconnectArgs(name, src, result.log, argv) : null;
                if (again != null) {
                    this.reconnects++;
                    if (savingRun) again.add(PromptKeep.SAVE_RUN);
                    DownloadMove.giveSub(again, subPattern);
                    String why = reconnectWhy(result.log);
                    this.reconnectNote = "Reconnecting to workflow " + JavaRun.workflowOf(again) + " (" + why + "; try " + this.reconnects + " of " + JavaRun.RECONNECTS + ")\u2026";
                    if (download != 0) SogniDownloads.reconnecting(download, this.reconnectNote);
                    this.reconnectDownload = download;
                    this.forcedArgs = again;
                    app.setNow(this.reconnectNote);
                    this.runPython();
                    return;
                }
                long ended = System.currentTimeMillis();
                if (this.pyStatus != null && name.equals(app.pyName)) this.pyStatus.setText(name + ": " + JavaRun.endedStatus(live, result.code, ended));
                String shown = result.log == null || result.log.isEmpty() ? "(no output)" : result.log;
                if (promptProg && this.promptOutputName.length() > 0) shown = shown + "\nOutput file: " + this.promptOutputName;
                this.writePromptOutput(shown);
                // What the prompt made is kept as its result file in the prompt library, when it has none yet.
                if (promptProg && this.pyOutputPath != null && this.promptOutputName.length() > 0) {
                    try {
                        File made = new File(this.pyOutputPath);
                        if (made.isFile()) PromptDb.storeResult(this.promptSource, this.promptOutputName, Files.readAllBytes(made.toPath()));
                    } catch (Exception ignored) {
                        // kept on disk only
                    }
                }
                // On screen the lines have the times they came (the output file above has the text as it was).
                if (app.pyLog != null) app.pyLog.setText(JavaRun.stampedLog(live, shown, ended));
                // A library the script needs is not installed for the Python Pulsekit runs: install it for that one.
                if (!javaProg && !promptProg && result.code != 0) {
                    java.util.List<String> packages = PipMissing.missing(result.log);
                    if (!packages.isEmpty()) this.offerPip(packages);
                }
                boolean loaded = false;
                int midis = 0;
                int audios = 0;
                int texts = 0;
                java.util.Map<String, File> savedAudio = new java.util.HashMap<String, File>();
                java.util.List<File> savedPictures = new java.util.ArrayList<File>();
                java.util.List<File> savedVideos = new java.util.ArrayList<File>();
                StringBuilder status = new StringBuilder();
                PythonRun.FileOut madeMidi = null;
                PythonRun.FileOut madeText = null;
                for (PythonRun.FileOut f : result.files) {
                    String lower = f.name.toLowerCase();
                    boolean midi = f.bytes != null && f.bytes.length >= 4
                        && f.bytes[0] == 'M' && f.bytes[1] == 'T' && f.bytes[2] == 'h' && f.bytes[3] == 'd';
                    if ((lower.endsWith(".mid") || lower.endsWith(".midi")) && midi) {
                        status.append(app.importLibrary.applyProgramMidi(f.bytes, f.name)).append('\n');
                        midis++;
                        loaded = true;
                        madeMidi = f;
                    } else if (lower.endsWith(".sng")) {
                        try {
                            java.util.List<Engine.Part> parts = Engine.decodeSng(f.bytes);
                            if (parts != null && !parts.isEmpty()) {
                                app.song.clear();
                                app.song.addAll(parts);
                                app.songLane = "original";
                                app.songEditor.refreshSong();
                                app.showView("song");
                                app.setNow(parts.size() + " parts from script");
                            }
                        } catch (Exception ex) {
                            if (app.pyLog != null) app.pyLog.append("\nCould not read " + f.name);
                        }
                    } else if (lower.endsWith(".prompt") && PromptSave.isSheetFile(new JavaRun.FileOut(f.name, f.bytes))) {
                        // A prompt sheet (--saveprompt) is saved after the run, once it is known where it goes
                        // (and not at all when it is the same as one in the library already): keepInLibrary.
                        continue;
                    } else if (lower.matches(".*\\.(mp3|wav|flac|m4a|ogg|aac|prompt|png|jpe?g|webp|gif|mp4|webm|mov|glb)$")) {
                        // Audio, a prompt sheet, a picture or a video a program wrote in its work folder (SogniMusic's
                        // track and --saveprompt, SogniChat's tool results): kept in Downloads, as on Android
                        // (SogniMusic --outdir: in its folder).
                        File saved = this.saveProgramFile(f.name, f.bytes, this.runOutDir);
                        status.append(saved == null ? "Could not save " + f.name : "Saved " + saved.getPath()).append('\n');
                        if (saved != null) {
                            audios++;
                            savedAudio.put(f.name, saved);
                            if (lower.matches(".*\\.(png|jpe?g|webp|gif)$")) savedPictures.add(saved);
                            if (lower.matches(".*\\.(mp4|m4v|webm|mov)$")) savedVideos.add(saved);
                        }
                    } else if (lower.endsWith(".txt")) {
                        // A text file a program wrote (SogniChat's reply): kept in Downloads, as on Android; not SogniChat's
                        // raw answer when its processed copy is saved (an Output folder given): only read for it.
                        madeText = f;
                        if (!rawKept) continue;
                        File saved = this.saveProgramFile(f.name, f.bytes);
                        status.append(saved == null ? "Could not save " + f.name : "Saved " + saved.getPath()).append('\n');
                        if (saved != null) texts++;
                    }
                }
                if (!promptProg && midis == 0 && this.pyOutputPath != null && this.pyOutputPath.length() > 0) {
                    java.io.File out = new java.io.File(this.pyOutputPath);
                    if (out.isFile()) {
                        try {
                            status.append(app.importLibrary.applyProgramMidi(java.nio.file.Files.readAllBytes(out.toPath()), out.getName())).append('\n');
                            midis++;
                            loaded = true;
                        } catch (Exception ex) {
                            status.append("Import failed: ").append(ex.getMessage() == null ? "could not read the output file" : ex.getMessage()).append('\n');
                        }
                    }
                }
                if (midis == 0 && promptProg) {
                    String line = result.log == null ? "" : result.log;
                    int nl = line.indexOf('\n');
                    String first = (nl < 0 ? line : line.substring(0, nl)).trim();
                    if (first.isEmpty()) first = result.code == 0 ? "Prompt finished" : "Prompt failed";
                    status.append(first).append('\n');
                } else if (midis == 0 && audios == 0 && texts == 0) {
                    // A program that says how it went (SogniChat --models, a bad argument) is believed, as on Android.
                    String verdict = null;
                    for (String line : (result.log == null ? "" : result.log).split("\n")) {
                        String t = line.trim();
                        if (t.startsWith("Succeeded") || t.startsWith("Failed:")) verdict = t;
                    }
                    status.append(verdict != null ? verdict : "Import failed: no MIDI file was written").append('\n');
                }
                if (this.pyHint != null && status.length() > 0) this.pyHint.setText(hintHtml(status.toString().trim()));
                if (status.length() > 0) app.setNow(status.toString().trim().split("\n")[0]);
                if (app.pyLog != null && status.length() > 0) {
                    app.pyLog.setText(status.toString() + (app.pyLog.getText() == null ? "" : "\n" + app.pyLog.getText()));
                }
                if (app.pyLog != null) this.runLog = app.pyLog.getText();
                SogniHistory.record(result.log, System.currentTimeMillis());
                if (SogniDownloads.workflowIn(result.log) != null) {
                    this.showWorkflow(SogniDownloads.workflowIn(result.log));
                    // Params' --workflow list: completed when it downloaded, failed else.
                    SogniHistory.finished(SogniDownloads.workflowIn(result.log), result.log.indexOf("Succeeded") >= 0);
                    // The Sogni job ids its files carry, kept with the workflow (a file's menu: Sogni job id).
                    SogniHistory.jobs(result.log, SogniDownloads.workflowIn(result.log));
                }
                // A prompt sheet the run saved (--saveprompt) goes into the prompt library, with its pictures and result;
                // MidiDrumGen's MIDI and SogniMusic's track too, when Drum Midi Settings says so.
                // Pending (File > Downloads) while what the run stores is stored.
                String verdict = "";
                for (String line : (result.log == null ? "" : result.log).split("\n")) {
                    String t = line.trim();
                    if (t.startsWith("Succeeded") || t.startsWith("Failed")) verdict = t;
                }
                if (download != 0) SogniDownloads.result(download, verdict, status.toString(), null);
                // The top line's "Running…" ends with the run: its verdict, as the log under Run ends.
                if (lastTop[0] != null && lastTop[0].equals(app.nowPlaying.getText())) app.setNow(verdict.length() > 0 ? name + ": " + verdict : name + ": done");
                this.lastSheetVersion = 0;
                final boolean[] moveAfterReady = {false};
                String kept = this.keepInLibrary(name, result, argv);
                if (kept.length() > 0 && app.pyLog != null) {
                    app.pyLog.append("\n" + kept);
                    this.runLog = app.pyLog.getText();
                }
                if (download != 0) {
                    SogniDownloads.saved(download, kept, null);
                    SogniDownloads.stored(download, this.lastSheetVersion);
                    SogniDownloads.done(download);
                    // Another program's run that saved no file: off the list. Move downloaded media files to, automatically
                    // (a run whose Destination subfolder or file names have group, category or tag codes: after its ready dialogs).
                    if (!SogniDownloads.dropIfEmpty(download)) {
                        if (SogniDownloads.waitsForChoices(download)) moveAfterReady[0] = true;
                        else DownloadsScreen.finished(app);
                    }
                }
                if (loaded) app.setNow("Script MIDI · " + name);
                // A run of a batch (BatchRun): what it made stays on disk, not shown; the next run follows.
                final BatchQueue batch = BatchQueue.current();
                final boolean inBatch = batch != null && batch.takes(name) && !batch.joining;
                // A run that made an audio file (SogniMusic's track): play it, or make drum MIDI from it.
                String made = PyJavHints.madeAudio(result.log);
                // SogniMusic's track is also kept as a WAV (unless --no_wav), beside the MP3.
                File musicWav = null;
                if (result.code == 0 && made != null && savedAudio.get(made) != null && made.toLowerCase().endsWith(".mp3") && Midi2WavTest.musicToWav(name, argv)) {
                    File mp3 = savedAudio.get(made);
                    File w = this.asWav(mp3);
                    if (w != null && !w.equals(mp3)) {
                        musicWav = w;
                        this.testNote("Saved " + w.getPath());
                    }
                }
                // SogniMusic --zip: what the run made (and its WAV) gathered for one zip, written when its last step is over.
                if (result.code == 0 && RunZip.wanted(name, argv)) {
                    RunZip z = RunZip.start(result.log, argv);
                    z.dir = this.runOutDir;
                    // --zip_outdir: the zip in a folder of its own (% codes filled in, made when missing).
                    String zipArg = ProgramFolder.zipOutdirArg(name, argv);
                    if (zipArg != null) {
                        z.dir = ProgramFolder.outdir(zipArg, this.programFolder());
                        if (!z.dir.isDirectory()) z.dir.mkdirs();
                    }
                    this.zipAdd(z, name, "", result);
                    // The tracks saved in Downloads are the zip's: --zip_delete deletes them too.
                    for (File copy : savedAudio.values()) z.addCopy(copy.getPath());
                    if (musicWav != null) z.add(musicWav.getName(), musicWav);
                    if (!MusicCompare.wanted(name, argv)) this.zipFinish();
                }
                // --to_mixer: the AudioMixer opens with the tracks the run added.
                if (MixerOut.opensAfter(name, argv, result.code, result.log)) SwingUtilities.invokeLater(() -> AudioMixerWindow.offer(app));
                // Midi2Wav's and SogniMusic's tests go on (DrumMidi, CompareHits) instead of offering the audio.
                boolean testing = this.testStep(name, argv, verdict, madeMidi, musicWav != null ? musicWav : made == null ? null : savedAudio.get(made), result.log);
                // A comparison's DrumMidi run ended: the next track's, or the chain stops on a failure.
                if (MusicCompare.chainStep(name)) {
                    MusicCompare.Chain chain = MusicCompare.chain();
                    if (RunZip.current() != null) this.zipAdd(RunZip.current(), name, chain == null ? "" : chain.logName(), result);
                    if (result.code == 0 && verdict.startsWith("Succeeded")) this.chainNext();
                    else if (result.code != 130) {
                        // One track that failed is said and passed over; Stop stops the chain.
                        this.testNote("No file set for " + (chain == null ? "this track" : chain.model()) + ": " + verdict);
                        this.chainNext();
                    } else {
                        MusicCompare.stopChain();
                        this.importHeld(chain);
                        this.testNote("File sets stopped: DrumMidi_CRT did not succeed");
                        this.zipFinish();
                    }
                }
                // SogniMusic --compare_models: its tracks measured and ranked, under the run's log.
                if (result.code == 0 && MusicCompare.wanted(name, argv)) this.compareModels(argv, savedAudio, result.log);
                if (!testing && !inBatch && made != null && savedAudio.containsKey(made)) this.offerAudio(savedAudio.get(made));
                // VideoFrames --upscale: the first frame goes on to ImageUpscaler (its Params open) instead of being shown.
                File frame = result.code == 0 && "VideoFrames.java".equals(name) && argv.contains("--upscale") ? this.firstFrame(savedPictures, argv, result.log) : null;
                if (frame != null) {
                    app.programMenus.selectListedProgram("Java", "ImageUpscaler.java");
                    this.setInputFile(frame);
                    this.openParams();
                }
                // The Avatar editor's Render: its picture taken as the section's (a thumbnail kept).
                else if (inBatch && batch.silent && "render".equals(batch.kind) && result.code == 0 && AvatarEditorWindow.rendered(savedPictures)) this.offerPictures(savedPictures);
                // Pictures it made (SogniChat's tool results) are shown.
                else if ((!inBatch || batch.silent) && !savedPictures.isEmpty() && result.code == 0) this.offerPictures(savedPictures);
                // A video it made (SogniVideo's clip, a SogniChat tool result) is offered for playing.
                if (!inBatch && !savedVideos.isEmpty() && result.code == 0) {
                    // A joined clip (SogniVideo's Join with this video) is the one to watch.
                    File watch = savedVideos.get(0);
                    // The run's own clip (its "Succeeded:" line): the first of its variations.
                    String named = null;
                    for (String line : String.valueOf(result.log).split("\n")) if (line.trim().startsWith("Succeeded: ")) named = line.trim().substring(11).trim();
                    for (File v : savedVideos) if (named != null && v.getName().equals(named)) watch = v;
                    for (File v : savedVideos) if (v.getName().toLowerCase().matches(".+-merged(\\(\\d+\\))?\\.mp4")) watch = v;
                    this.offerVideo(watch, savedVideos.size());
                }
                // SogniChat --input_dir / --output_dir: each answer cut at Document ready's delimiter (the one used last)
                // and saved, into the output folder when one is given (ChatFolder); a folder's run shows no Document ready.
                // (Silent auto mode too: no Document ready, the answer saved, sent and rendered by itself.)
                boolean chatFolder = ChatFolder.autoSaved(name, argv);
                // The folder's files answered kept (Skip already processed leaves them out next time), also after a run some failed in.
                if (ChatFolder.folderRun(name, argv)) ChatFolder.markDone(ChatFolder.key(argv), ChatFolder.answered(result.log));
                // (One answer with Document ready: saved when it closes, as shown there, %g the group Send to group used.)
                boolean readyShown = !inBatch && !chatFolder && madeText != null && result.code == 0 && TextReady.wanted(name);
                if (result.code == 0 && !readyShown && (chatFolder || PictureCopies.wants(name) && ChatFolder.arg(argv, "--output_dir") != null)) this.saveAnswers(name, argv, result.files);
                // Sogni writes them: SogniChat's answers become Avatar_Randomizer's avatars (its files, Avatar db and Auto render as its Params say).
                // (Answers of no use asked once more first: their requests in a SogniChat run of their own, the rest kept for after it.)
                if (result.code == 0 && "SogniChat.java".equals(name) && this.sogniWroteArgv != null && !this.sogniAskAgain(result, name)) {
                    java.util.List<String> ra = new java.util.ArrayList<String>(this.sogniWroteArgv);
                    this.sogniWroteArgv = null;
                    java.util.List<JavaRun.FileOut> all = new java.util.ArrayList<JavaRun.FileOut>();
                    if (this.sogniWroteKept != null) all.addAll(this.sogniWroteKept);
                    this.sogniWroteKept = null;
                    if (result.files != null) for (PythonRun.FileOut f : result.files) if (f != null) all.add(new JavaRun.FileOut(f.name, f.bytes));
                    // Requests with no answer among the run's files: looked for in the folders; those still missing named in the log.
                    java.util.List<String> missing = SogniWrites.missing(ChatFolder.answers(all), this.sogniWroteAfters);
                    if (!missing.isEmpty()) {
                        String ansDir = ChatFolder.arg(argv, "--output_dir");
                        java.util.List<JavaRun.FileOut> found = SogniWrites.findAnswers(missing, this.sogniWroteDir, ansDir != null ? new File(ansDir) : null);
                        all.addAll(found);
                        if (!found.isEmpty()) this.testNote("Sogni writes them: " + found.size() + " answer" + (found.size() == 1 ? "" : "s") + " not in the run's own files found in their folder and used");
                        missing = SogniWrites.missing(ChatFolder.answers(all), this.sogniWroteAfters);
                    }
                    int answered = ChatFolder.answers(all).size();
                    if (this.sogniWroteAsked > answered || !missing.isEmpty()) {
                        String fewer = "Sogni writes them: " + answered + " answers for " + this.sogniWroteAsked + " requests"
                            + (missing.isEmpty() ? " (SogniChat's run made fewer: its Output says which failed)"
                                : "; no answer found to: " + String.join(", ", missing) + " (not in the run's files nor its folders: SogniChat's Output says why, or the run went on after Pulsekit was closed)");
                        this.testNote(fewer);
                        Logs.write(Logs.ERRORS, "Sogni writes them: fewer answers", fewer);
                    }
                    SogniWrites.triesFrom(result.log);
                    java.util.List<String[]> wrote = SogniWrites.avatars(ChatFolder.answers(all), TextReady.setting(PromptDb.dir(), name), this.sogniWroteAfters);
                    String blendNotes = SogniWrites.blendNotesSaid();
                    if (blendNotes != null) {
                        this.testNote(blendNotes);
                        Logs.write(Logs.ERRORS, "Blend with other: avatars without a character", blendNotes);
                    }
                    String leftOut = SogniWrites.leftOutSaid(ChatFolder.answers(all).size());
                    if (leftOut != null) {
                        this.testNote(leftOut);
                        Logs.write(Logs.ERRORS, "Sogni writes them: answers left out", leftOut);
                    }
                    // Film script: Sogni's scripts kept in the Film script table (a group by role).
                    if (ra.contains("--film_script")) this.testNote(SogniWrites.filmSaid(SogniWrites.keepFilmScripts(ChatFolder.answers(all), this.sogniWroteAfters,
                        ChatFolder.arg(ra, "--film_config"))));
                    // Into groups by trait: each avatar into a group of each trait picked for it.
                    // (Blend with other: its avatars into the Blended group too.)
                    if (SogniWrites.groupsWanted(ra)) this.testNote(SogniWrites.groupsSaid(SogniWrites.traitGroups(wrote, ChatFolder.arg(ra, "--to_program")), ra));
                    String od = ChatFolder.arg(ra, "--outdir");
                    File dir = od != null && !od.trim().isEmpty() ? ProgramFolder.outdir(od, this.programFolder()) : this.programFolder();
                    dir.mkdirs();
                    java.util.List<PythonRun.FileOut> files = new java.util.ArrayList<PythonRun.FileOut>();
                    for (String[] r : wrote) {
                        byte[] b = r[1].getBytes(StandardCharsets.UTF_8);
                        try {
                            java.nio.file.Files.write(new File(dir, r[0]).toPath(), b);
                        } catch (Exception ex) {
                            this.testNote("Sogni writes them: " + r[0] + " not written (" + ex.getMessage() + ")");
                        }
                        files.add(new PythonRun.FileOut(r[0], b));
                        // Blend with other: the blended character's own text file beside it.
                        String ch = SogniWrites.characterFor(r[0], ra);
                        if (ch != null) try {
                            File cf = new File(dir, SogniWrites.characterName(r[0]));
                            java.nio.file.Files.write(cf.toPath(), SogniWrites.characterFile(ch).getBytes(StandardCharsets.UTF_8));
                            SogniWrites.BLENDED_FILE.put(r[0], cf.getAbsolutePath());
                            // Render blended characters: rendered after its avatar.
                            if (SogniWrites.renderCharacter(ra)) files.add(new PythonRun.FileOut(cf.getName(), SogniWrites.characterFile(ch).getBytes(StandardCharsets.UTF_8)));
                        } catch (Exception ex) {
                            this.testNote("Blend with other: " + SogniWrites.characterName(r[0]) + " not written (" + ex.getMessage() + ")");
                        }
                    }
                    this.testNote(SogniWrites.madeSaid(wrote.size()));
                    while (ra.remove(SogniWrites.TOKEN)) {
                        // its avatars now
                    }
                    this.afterRandomizer(ra, new PythonRun.Result("Succeeded", files, 0), "Succeeded", false);
                }
                // SogniChat's reply (the text it wrote) in Document ready, cut at its delimiter, with Copy and Send as prompt.
                if (!inBatch && !chatFolder && madeText != null && result.code == 0 && TextReady.wanted(name)) this.offerText(name, madeText.name, TextReady.text(madeText.bytes), ChatFolder.answerDir(argv, rawKept), TextReady.preset(argv), AutoRender.target(argv));
                // Auto render, an input folder: each answer rendered by the Send to program (no Document ready).
                if (!inBatch && chatFolder && result.code == 0 && AutoRender.target(argv) != null) this.autoRender(AutoRender.target(argv), name, result.files);
                // The ready dialogs closed (the group, category and tags picked): the files named with their codes
                // renamed, and the move held for them made.
                if (download != 0 && moveAfterReady[0]) this.afterReady(download);
                // MidiDrumGen's groove is played with the kit's sounds, with Play / Stop.
                // With --towav or --test it goes on to Midi2Wav (and its test) instead.
                if (madeMidi != null && result.code == 0 && Midi2WavTest.fromGen(name, argv)) this.genToWav(madeMidi, argv);
                else if (madeMidi != null && result.code == 0 && "MidiDrumGen.java".equals(name) && !argv.contains("--count")) this.offerMidi(madeMidi.name, madeMidi.bytes);
                // WAV ready's Convert hits into MIDI: MIDI ready on what DrumMidi_CRT made.
                else if (madeMidi != null && result.code == 0 && "DrumMidi_CRT.jar".equals(name) && this.hitsAsked) this.offerMidi(madeMidi.name, madeMidi.bytes);
                this.hitsAsked = false;
                // MediaBrowser: its folder in the Media browser.
                // Avatar_Randomizer: the avatars it made into the Avatar db, and rendered (Auto render), as on the phone.
                if ("Avatar_Randomizer.java".equals(name)) this.afterRandomizer(argv, result, verdict, inBatch);
                String browse = result.code == 0 && "MediaBrowser.java".equals(name) ? MediaDir.opened(result.log) : null;
                if (browse != null) app.mediaBrowser.open(new File(browse));
                // PlayList: the playlist it wrote (or merged) kept with the playlists, and opened in the Playlist window.
                String list = "PlayList.java".equals(name) ? PlaylistWindow.kept(app, result) : null;
                if (list != null) PlaylistWindow.open(app, list);
                // Collections: the Collections viewer (on the collection it names).
                if (result.code == 0 && "Collections.java".equals(name)) {
                    final String coll = MediaCollections.opened(result.log);
                    SwingUtilities.invokeLater(() -> CollectionsWindow.show(app, coll));
                }
                // Any other failure with its workflow known: asked whether to resume it (no new run is paid for).
                java.util.List<String> resume = javaProg && !inBatch && result.log != null && result.log.indexOf("Failed") >= 0 ? JavaRun.resumeArgs(name, src, result.log, argv) : null;
                if (resume != null) {
                    if (savingRun) resume.add(PromptKeep.SAVE_RUN);
                    DownloadMove.giveSub(resume, subPattern);
                    Object[] options = {"Resume", "No"};
                    if (JOptionPane.showOptionDialog(app, JavaRun.resumeQuestion(result.log, resume), "Resume " + name + "?", JOptionPane.DEFAULT_OPTION,
                        JOptionPane.QUESTION_MESSAGE, null, options, options[0]) == 0) {
                        this.reconnectNote = "Resuming workflow " + JavaRun.workflowOf(resume) + "\u2026";
                        this.forcedArgs = resume;
                        app.setNow(this.reconnectNote);
                        this.runPython();
                        return;
                    }
                }
                // BatchRun's plan starts the batch; each run of it (and JoinVideo at the end) leads to the next step.
                if (batch != null && batch.takes(name)) {
                    java.util.List<String> paths = new java.util.ArrayList<String>();
                    for (File f : savedVideos) paths.add(f.getAbsolutePath());
                    for (File f : savedPictures) paths.add(f.getAbsolutePath());
                    // Its Batch group: the run's files put in it.
                    if (result.code == 0 && !batch.joining && batch.group != null && batch.group.length() > 0) {
                        java.util.List<Object[]> fs = new java.util.ArrayList<Object[]>();
                        for (File f : savedVideos) fs.add(new Object[] {f.getName(), Long.valueOf(f.length())});
                        for (File f : savedPictures) fs.add(new Object[] {f.getName(), Long.valueOf(f.length())});
                        int put = BatchGroup.add(PromptDb.dir(), batch.group, fs);
                        if (put > 0 && app.pyLog != null) app.pyLog.append("\n" + BatchGroup.said(batch.group, put));
                    }
                    // SogniChat_Chain: the run's answer (its chat file's, cleaned with Auto-exclude) kept for the next step.
                    if (result.code == 0 && batch.chatPics != null && result.files != null && batch.next >= 1)
                        for (PythonRun.FileOut f : result.files) if (f != null && f.name != null && f.name.toLowerCase().endsWith(".txt") && f.bytes != null) {
                            String ans = Chains.answerOf(f.bytes, batch.chatRaw);
                            if (!ans.isEmpty()) {
                                batch.chatAnswers.put(batch.next - 1, ans);
                                break;
                            }
                        }
                    // Chain (SogniPadd): what the run made kept for the chain, which starts when the batch is over.
                    if (result.code == 0 && !batch.joining && !batch.chained && Chain.target(name, this.loadParams(name)) != null) batch.chainItems.addAll(chainItems(savedPictures, argv));
                    // Auto render of SogniChat's answers: the saved answer renamed with the pictures made from it.
                    if (result.code == 0 && !batch.joining && batch.next >= 1 && batch.next <= batch.labels.size()) this.renameAnswer(batch.labels.get(batch.next - 1), paths);
                    // Its sounds (SogniMusic's MP3s) too: named in the batch log, their names opening the player.
                    for (File f : savedAudio.values()) {
                        batch.sounds.add(f.getName());
                        batch.savedAt.put(f.getName(), f.getAbsolutePath());
                    }
                    batch.done(verdict, paths);
                    // No connection to Sogni: the batch pauses, kept from this run on (Pulsekit offers to go on when it starts next).
                    if (result.code != 0 && !batch.joining && !batch.silent && BatchSave.offline(verdict + "\n" + (result.log == null ? "" : result.log))) {
                        BatchSave.save(PromptDb.dir(), batch, Math.max(0, batch.next - 1));
                        batch.kept = true;
                        batch.stopping = true;
                        batch.ended("paused: no connection to Sogni (kept: Pulsekit offers to go on when it starts next)");
                        this.testNote("Batch paused: no connection to Sogni. Kept: " + (batch.runs.size() - Math.max(0, batch.next - 1)) + " runs left; File > Batch files resumes it (or Pulsekit offers to when it starts next)");
                        this.batchOver(batch);
                        return;
                    }
                    this.batchNext(batch);
                } else if (BatchQueue.start(name, argv, verdict, result.log) != null) {
                    this.batchNext(BatchQueue.current());
                } else if (result.code == 0 && batch == null && Chain.target(name, this.loadParams(name)) != null) {
                    // Chain after a single run: its pictures (or prompt) go on.
                    this.startChain(name, chainItems(savedPictures, argv));
                }
            });
        }, "pulsekit-pyjav").start();
    }

    /**
     * After a run that made pictures: each is shown under its name, scaled to fit, with Open (the
     * system viewer, for the first) and Close. A picture Java cannot read (WebP) is named only.
     */
    /** Picture ready's and Video ready's Back. */
    static final String READY_BACK = "Back";
    /** The tests: Picture ready's answer (else asked) and its buttons last. */
    static Integer pictureAnswer;
    static java.util.List<Object> lastPictureOptions;

    void offerPictures(java.util.List<File> pictures) {
        JPanel col = new JPanel();
        col.setLayout(new javax.swing.BoxLayout(col, javax.swing.BoxLayout.Y_AXIS));
        for (File f : pictures) {
            java.awt.image.BufferedImage img = null;
            // General settings > Show images off: the picture is not shown (its name and right-click items still are).
            boolean hidden = !AppSettings.shows("I");
            try {
                img = hidden ? null : javax.imageio.ImageIO.read(f);
            } catch (Exception ignored) {
                img = null;
            }
            JLabel name = new JLabel(f.getName() + (img == null ? (hidden ? " (not shown: Show images is off; a right click has its items)" : " (no preview)") : ""));
            name.setAlignmentX(0.0f);
            col.add(name);
            // Reference, Result, Save to file: under the name, above the picture.
            JPanel saves = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
            saves.setAlignmentX(0.0f);
            final File saveFrom = f;
            for (int k = 0; k < MediaDir.READY_SAVES.length; k++) {
                final String item = MediaDir.READY_SAVES[k];
                JButton b = new JButton(MediaDir.READY_SAVES_SHORT[k]);
                b.setName("ready-save:" + item + ":" + f.getName());
                b.setToolTipText(item);
                b.addActionListener(e -> this.saveReady(saveFrom, item));
                saves.add(b);
            }
            // Add to PL (a playlist picked, or a new one) and Add to thumbs PL (a thumbnail of it, its original kept with it), as the phone's.
            final File plFrom = f;
            JButton toPl = new JButton(PictureLists.ADD_PL);
            toPl.setName("picture-playlist:" + f.getName());
            toPl.addActionListener(e -> PictureLists.addPicture(app, plFrom));
            JButton toThumbs = new JButton(PictureLists.ADD_THUMBS_PL);
            toThumbs.setName("picture-thumbs-playlist:" + f.getName());
            toThumbs.addActionListener(e -> PictureLists.addThumb(app, plFrom));
            saves.add(toPl);
            saves.add(toThumbs);
            col.add(saves);
            if (hidden) {
                final File pic = f;
                name.setName("picture-offer:" + f.getName());
                GroupMenus.onRightClick(name, () -> GroupMenus.fileMenu(app, pic).show(name, 20, 20));
            }
            if (img == null) continue;
            double scale = Math.min(1.0, 480.0 / Math.max(img.getWidth(), img.getHeight()));
            java.awt.Image shown = img.getScaledInstance(Math.max(1, (int) (img.getWidth() * scale)), Math.max(1, (int) (img.getHeight() * scale)), java.awt.Image.SCALE_SMOOTH);
            JLabel view = new JLabel(new javax.swing.ImageIcon(shown));
            view.setName("picture-offer:" + f.getName());
            view.setToolTipText("Right click: Add to favourites, Add to group, Crop image");
            // Right click: Add to favourites, Add to group, Crop image.
            final File pic = f;
            GroupMenus.onRightClick(view, () -> {
                javax.swing.JPopupMenu m = GroupMenus.fileMenu(app, pic);
                javax.swing.JMenuItem crop = new javax.swing.JMenuItem(CropBox.CROP);
                crop.setName("picture-crop:" + pic.getName());
                crop.addActionListener(e -> this.cropReady(pic, view));
                m.add(crop);
                // Clean up skin and Remove people: SogniPedit on the picture with a prompt of its own (a new picture, the original kept).
                javax.swing.JMenuItem clean = new javax.swing.JMenuItem(AutoRender.CLEAN_UP);
                clean.setName("picture-clean:" + pic.getName());
                clean.addActionListener(e -> this.cleanUp(pic, false));
                m.add(clean);
                javax.swing.JMenuItem people = new javax.swing.JMenuItem(AutoRender.REMOVE_PEOPLE);
                people.setName("picture-people:" + pic.getName());
                people.addActionListener(e -> this.cleanUp(pic, true));
                m.add(people);
                this.lastReadyMenu = m;
                m.show(view, 20, 20);
            });
            view.setAlignmentX(0.0f);
            col.add(view);
            col.add(javax.swing.Box.createVerticalStrut(8));
        }
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(col);
        scroll.setPreferredSize(new java.awt.Dimension(520, Math.min(560, col.getPreferredSize().height + 8)));
        // Process as a reference: the picture (the first, or the one picked) into another program as its Reference file 1 or 2.
        // Files made one after another (a batch, SogniChat's folder with Auto render): Stop run ends them.
        final boolean multi = this.multiRunning();
        // Made by a chain (Document ready's Send or Auto render, SogniPadd's Chain): Back to the screen that chained it.
        final Runnable back = readyBack;
        java.util.List<Object> opts = new java.util.ArrayList<Object>(java.util.Arrays.asList("Process as a reference", "Open"));
        final java.util.List<Object[]> extras = extraNext;
        extraNext = null;
        if (extras != null) for (Object[] x : extras) opts.add(x[0]);
        if (multi) opts.add(BatchQueue.STOP_RUN);
        if (back != null) opts.add(READY_BACK);
        opts.add("Close");
        Object[] options = opts.toArray();
        int ans = pictureAnswer != null ? pictureAnswer.intValue() : JOptionPane.showOptionDialog(app, scroll, takeTitle(pictures.size() == 1 ? "Picture ready" : pictures.size() + " pictures ready"),
            JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[options.length - 1]);
        lastPictureOptions = opts;
        Object picked = ans >= 0 && ans < options.length ? options[ans] : "Close";
        if (extras != null) for (Object[] x : extras) if (x[0].equals(picked)) {
            ((Runnable) x[1]).run();
            return;
        }
        if (BatchQueue.STOP_RUN.equals(picked)) {
            this.stopMulti();
            return;
        }
        if (READY_BACK.equals(picked)) {
            back.run();
            return;
        }
        if (ans == 0) {
            File pick = pictures.get(0);
            if (pictures.size() > 1) {
                String[] names = new String[pictures.size()];
                for (int i = 0; i < names.length; i++) names[i] = pictures.get(i).getName();
                Object chosen = JOptionPane.showInputDialog(app, "Which picture?", "Process as a reference", JOptionPane.QUESTION_MESSAGE, null, names, names[0]);
                if (chosen == null) return;
                for (File f : pictures) if (f.getName().equals(chosen)) pick = f;
            }
            ProcessRefDialog.open(app, pick);
        } else if (ans == 1) {
            try {
                java.awt.Desktop.getDesktop().open(pictures.get(0));
            } catch (Exception ex) {
                app.setNow("Could not open a viewer for " + pictures.get(0).getName());
            }
        }
    }

    /**
     * After a run's ready dialogs (its files' group, category and tags picked there): its files named
     * with choice codes (an output name such as Img-%g) renamed with them filled in, their tags and groups
     * going along; then Move automatically, held for them, moves the run (its Destination subfolder's
     * codes filled in the same way).
     */
    void afterReady(long download) {
        FileGroups.load(PromptDb.dir());
        MediaTags.load(PromptDb.dir());
        for (SogniDownloads.Item item : SogniDownloads.namedWithChoices(download)) {
            File f = new File(item.where);
            if (!f.isFile()) continue;
            long size = f.length();
            String name = DownloadMove.nameFor(f.getName(), DownloadMove.choicesOf(f.getName(), size));
            String stem = name.replaceAll("\\.[A-Za-z0-9]{1,5}$", ""), ext = name.substring(stem.length());
            File to = new File(f.getParentFile(), name);
            for (int n = 1; to.exists(); n++) to = new File(f.getParentFile(), stem + " (" + n + ")" + ext);
            if (!f.renameTo(to)) continue;
            DownloadMove.carryChoices(f.getName(), to.getName(), size);
            SogniDownloads.moved(item, to.getName(), to.getAbsolutePath(), to.getAbsolutePath());
            Playlist.repoint(PromptDb.dir(), java.util.Collections.singleton(f.getAbsolutePath()), to.getAbsolutePath());
        }
        DownloadsScreen.finished(app);
    }

    /** Picture ready's right click menu shown last (for the tests). */
    javax.swing.JPopupMenu lastReadyMenu;

    /**
     * Picture ready's Crop image: the picture in the preview with the crop frame on; the crop's menu
     * has Save as… (beside the picture), Process as a reference and Upscale (both close Picture ready).
     */
    void cropReady(File pic, java.awt.Component from) {
        PromptDb db = app.promptDb;
        final Runnable leave = () -> {
            java.awt.Window w = SwingUtilities.getWindowAncestor(from);
            if (w != null) w.dispose();
        };
        db.previewFolder = pic.getAbsoluteFile().getParentFile();
        db.previewCropNow = true;
        db.previewLeave = leave;
        db.previewProcess = made -> {
            leave.run();
            SwingUtilities.invokeLater(() -> ProcessRefDialog.open(app, made));
        };
        try {
            db.preview(pic.getName(), java.nio.file.Files.readAllBytes(pic.toPath()));
        } catch (Exception ex) {
            app.setNow("Could not read " + pic.getName());
        } finally {
            db.previewFolder = null;
            db.previewCropNow = false;
            db.previewLeave = null;
            db.previewProcess = null;
        }
    }

    /**
     * Crop on a Sogni Params picture row: the picture in the Preview window with the crop frame on;
     * its menu has Use the crop in this row (one that needs upscaling is asked first), Save as…, Upscale.
     */
    void cropPicture(String path, java.util.function.Consumer<File> row) {
        File pic = new File(path);
        PromptDb db = app.promptDb;
        db.previewFolder = pic.getAbsoluteFile().getParentFile();
        db.previewCropNow = true;
        db.previewRow = row;
        try {
            db.preview(pic.getName(), java.nio.file.Files.readAllBytes(pic.toPath()));
        } catch (Exception ex) {
            app.setNow("Could not read " + pic.getName());
        } finally {
            db.previewFolder = null;
            db.previewCropNow = false;
            db.previewRow = null;
        }
    }

    static final String SELECT_DIR = "select-file-dir";

    /** Select file's chooser, open in the folder the last file was picked from (a subfolder too). */
    static JFileChooser selectChooser() {
        String last = java.util.prefs.Preferences.userNodeForPackage(PyJav.class).get(SELECT_DIR, "");
        File dir = last.length() > 0 ? new File(last) : null;
        return dir != null && dir.isDirectory() ? new JFileChooser(dir) : new JFileChooser();
    }

    /** A file Select file picked: its folder kept for the next one. */
    static void selected(File f) {
        File dir = f == null ? null : f.getAbsoluteFile().getParentFile();
        if (dir != null) java.util.prefs.Preferences.userNodeForPackage(PyJav.class).put(SELECT_DIR, dir.getAbsolutePath());
    }

    /** What Save or Browse sections said last; the tests' answers (a section's index to load; 0 save first, 1 load, 2 cancel). */
    static volatile String sectionSaid = "";
    static Integer pickSection;
    static Integer askSave;
    /** The tests: what is done with the section picked (0 load, 1 Edit section, 2 Remove section), Edit's text, Remove's answer (true: Remove). */
    static Integer sectionAction;
    static String sectionEditText;
    static Boolean sectionRemove;

    private void sectionSay(String text) {
        sectionSaid = text;
        app.setNow(text);
    }

    /** A row's value now (its text area, else its field). */
    /** Batch log's last word, and the tests' pick (the row's number; null: asked). */
    static volatile String fromBatchSaid;
    static Integer fromBatchAnswer;
    /** The tests: Batch log's Reset processed answered (null: asked). */
    static Boolean resetSure;

    /** A Config window's contents, and the value it makes when OK is pressed. */
    /**
     * Save and Load… for a text: Save keeps it in `group`; Load… puts one of the group's into it; a text loaded and then changed:
     * Save asks whether to replace the saved one or add it as a new one.
     */
    static JPanel saveLoadPanel(final javax.swing.text.JTextComponent own, String saveName, String loadName, final String group,
            final java.util.function.Supplier<java.util.List<String>> list, final java.util.function.Predicate<String> add,
            final java.util.function.BiPredicate<String, String> replace, final String saved, final String there, final String none) {
        final String[] loaded = {null};
        JButton save = new JButton(ProgramParams.POSE_SAVE);
        save.setName(saveName);
        save.addActionListener(ev -> {
            String t = own.getText().replace("\n", " ").trim();
            if (t.isEmpty()) return;
            String was = loaded[0];
            String said;
            if (replace != null && was != null && !was.equals(t)) {
                Object[] opts = {ProgramParams.SAVE_REPLACE, ProgramParams.SAVE_AS_NEW, "Cancel"};
                int pick = JOptionPane.showOptionDialog(save, String.format(ProgramParams.SAVE_CHANGED, group), ProgramParams.POSE_SAVE,
                    JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opts, opts[0]);
                if (pick == 0) said = replace.test(was, t) ? String.format(ProgramParams.SAVE_REPLACED, group) : add.test(t) ? ProgramParams.SAVE_GONE : there;
                else if (pick == 1) said = add.test(t) ? saved : there;
                else return;
            } else said = add.test(t) ? saved : there;
            loaded[0] = t;
            JOptionPane.showMessageDialog(save, said);
        });
        JButton load = new JButton(ProgramParams.POSE_LOAD);
        load.setName(loadName);
        load.addActionListener(ev -> {
            java.util.List<String> items = list.get();
            if (items.isEmpty()) {
                JOptionPane.showMessageDialog(load, none);
                return;
            }
            // The list with Edit and Delete beside it (the phone's long press), Load: the one selected into the text.
            final javax.swing.DefaultListModel<String> model = new javax.swing.DefaultListModel<String>();
            for (String it : items) model.addElement(it);
            final javax.swing.JList<String> jl = new javax.swing.JList<String>(model);
            jl.setName("params-custom-list");
            jl.setSelectedIndex(0);
            jl.setVisibleRowCount(12);
            JPanel pane = new JPanel(new java.awt.BorderLayout(4, 4));
            pane.add(new javax.swing.JScrollPane(jl), java.awt.BorderLayout.CENTER);
            if (AvatarGroups.tableOfCustom(group) != null) {
                JButton edit = new JButton("Edit\u2026"), del = new JButton("Delete");
                edit.setName("params-custom-edit");
                del.setName("params-custom-delete");
                edit.addActionListener(x -> {
                    String was = jl.getSelectedValue();
                    if (was == null) return;
                    String now = (String) JOptionPane.showInputDialog(pane, "The text", "Edit", JOptionPane.PLAIN_MESSAGE, null, null, was);
                    if (now == null || now.trim().isEmpty() || now.trim().equals(was)) return;
                    if (AvatarGroups.editCustom(group, was, now.trim())) {
                        model.set(jl.getSelectedIndex(), now.trim());
                        if (was.equals(loaded[0])) loaded[0] = now.trim();
                    }
                });
                del.addActionListener(x -> {
                    String was = jl.getSelectedValue();
                    if (was == null) return;
                    if (JOptionPane.showConfirmDialog(pane, "Delete this text from " + group + "?\n\n" + was, "Delete", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                    if (AvatarGroups.deleteCustom(group, was)) model.removeElement(was);
                });
                JPanel side = new JPanel(new java.awt.GridLayout(0, 1, 4, 4));
                side.add(edit);
                side.add(del);
                JPanel top = new JPanel(new java.awt.BorderLayout());
                top.add(side, java.awt.BorderLayout.NORTH);
                pane.add(top, java.awt.BorderLayout.EAST);
            }
            if (JOptionPane.showConfirmDialog(load, pane, group, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            Object got = jl.getSelectedValue();
            if (got == null) return;
            own.setText(String.valueOf(got));
            loaded[0] = String.valueOf(got);
        });
        JPanel buttons = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
        buttons.setAlignmentX(0f);
        buttons.add(save);
        buttons.add(load);
        return buttons;
    }

    static final class ConfigPane {
        JPanel panel;
        java.util.function.Supplier<String> value;
    }

    /** "Sitting; Standing; !Oral sex" as the line under Config ("Sitting, Standing; left out: Oral sex"; none: All). */
    static String checkListSummary(String value) {
        java.util.List<String> in = new java.util.ArrayList<String>(), out = new java.util.ArrayList<String>();
        for (String n : (value == null ? "" : value).split("[;,]")) {
            String t = n.trim();
            if (t.isEmpty()) continue;
            if (t.startsWith("!")) out.add(t.substring(1).trim());
            else in.add(t);
        }
        String s = in.isEmpty() ? "All" : String.join(", ", in);
        return out.isEmpty() ? s : s + (in.isEmpty() ? " but " : "; left out: ") + String.join(", ", out);
    }

    /** A check list's window: a row for each name, In (in the random selection) and Leave out; Check all. None in: every one. */
    static ConfigPane checkListPane(ProgramParams.Param p, String value) {
        final java.util.LinkedHashMap<String, String> names = new java.util.LinkedHashMap<String, String>();
        for (String n : p.checkList) names.put(n.toLowerCase(java.util.Locale.ROOT), n);
        java.util.Set<String> in = new java.util.HashSet<String>(), out = new java.util.HashSet<String>();
        for (String n : (value == null ? "" : value).split("[;,]")) {
            String t = n.trim();
            if (t.isEmpty()) continue;
            boolean left = t.startsWith("!");
            if (left) t = t.substring(1).trim();
            if (t.isEmpty()) continue;
            String k = t.toLowerCase(java.util.Locale.ROOT);
            if (!names.containsKey(k)) names.put(k, t);
            (left ? out : in).add(k);
        }
        JPanel panel = new JPanel(new java.awt.GridBagLayout());
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.insets = new java.awt.Insets(1, 4, 1, 4);
        c.gridy = 0;
        c.gridx = 0;
        c.gridwidth = 3;
        if (!p.hint.isEmpty()) {
            panel.add(new JLabel(p.hint), c);
            c.gridy++;
        }
        final JButton every = new JButton("Check all");
        every.setName("params-checklist-all:" + p.token);
        panel.add(every, c);
        c.gridy++;
        c.gridwidth = 1;
        final java.util.LinkedHashMap<String, javax.swing.JCheckBox[]> boxes = new java.util.LinkedHashMap<String, javax.swing.JCheckBox[]>();
        for (java.util.Map.Entry<String, String> e : names.entrySet()) {
            javax.swing.JCheckBox use = new javax.swing.JCheckBox(e.getValue(), in.contains(e.getKey()) && !out.contains(e.getKey()));
            use.setName("params-checklist:" + p.token + ":" + e.getValue());
            javax.swing.JCheckBox leave = new javax.swing.JCheckBox("Leave out", out.contains(e.getKey()));
            leave.setName("params-checklist-out:" + p.token + ":" + e.getValue());
            leave.addActionListener(x -> {
                if (leave.isSelected()) use.setSelected(false);
                use.setEnabled(!leave.isSelected());
            });
            use.setEnabled(!leave.isSelected());
            c.gridx = 0;
            panel.add(use, c);
            c.gridx = 1;
            panel.add(leave, c);
            c.gridy++;
            boxes.put(e.getValue(), new javax.swing.JCheckBox[] {use, leave});
        }
        every.addActionListener(x -> {
            boolean any = false;
            for (javax.swing.JCheckBox[] b : boxes.values()) any |= b[0].isSelected();
            for (javax.swing.JCheckBox[] b : boxes.values()) if (!b[1].isSelected()) b[0].setSelected(!any);
        });
        ConfigPane pane = new ConfigPane();
        pane.panel = panel;
        pane.value = () -> {
            StringBuilder sb = new StringBuilder();
            for (java.util.Map.Entry<String, javax.swing.JCheckBox[]> e : boxes.entrySet()) if (e.getValue()[0].isSelected() && !e.getValue()[1].isSelected()) sb.append(sb.length() == 0 ? "" : "; ").append(e.getKey());
            for (java.util.Map.Entry<String, javax.swing.JCheckBox[]> e : boxes.entrySet()) if (e.getValue()[1].isSelected()) sb.append(sb.length() == 0 ? "" : "; ").append('!').append(e.getKey());
            return sb.toString();
        };
        return pane;
    }

    /** Custom actions' window: Action text 1 and 2, Where (Beginning or End), Random (one of the two). */
    static ConfigPane customPane(String value) {
        String[] c = ProgramParams.customParts(value);
        JPanel panel = new JPanel();
        panel.setLayout(new javax.swing.BoxLayout(panel, javax.swing.BoxLayout.Y_AXIS));
        // Base text: written before a text whose "Base text first" box is ticked.
        final javax.swing.JCheckBox baseOn = new javax.swing.JCheckBox(ProgramParams.CUSTOM_BASE_USE, "on".equals(c[9]));
        baseOn.setName("params-custom-base-on");
        baseOn.setAlignmentX(0f);
        panel.add(baseOn);
        final javax.swing.JTextField base = new javax.swing.JTextField(c[6], 30);
        base.setName("params-custom-base");
        base.setAlignmentX(0f);
        base.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, base.getPreferredSize().height));
        TextMenu.attach(base);
        base.setEnabled(baseOn.isSelected());
        baseOn.addItemListener(ev -> base.setEnabled(baseOn.isSelected()));
        panel.add(base);
        panel.add(saveLoadPanel(base, "params-custom-base-save", "params-custom-base-load", AvatarGroups.ACTION_BASE, AvatarGroups::customBases,
            AvatarGroups::addCustomBase, AvatarGroups::replaceCustomBase, ProgramParams.BASE_SAVED, ProgramParams.BASE_THERE, ProgramParams.BASE_NONE));
        final javax.swing.JCheckBox[] bases = new javax.swing.JCheckBox[2];
        final javax.swing.JTextArea[] texts = new javax.swing.JTextArea[2];
        final javax.swing.JCheckBox[] uses = new javax.swing.JCheckBox[2];
        for (int k = 0; k < 2; k++) {
            // Its checkbox: unticked, the text kept but not used.
            uses[k] = new javax.swing.JCheckBox("Action text " + (k + 1) + (k == 1 ? " (optional)" : ""), "on".equals(c[4 + k]));
            uses[k].setName("params-custom-use" + (k + 1));
            uses[k].setAlignmentX(0f);
            panel.add(uses[k]);
            texts[k] = new javax.swing.JTextArea(c[2 + k], 2, 36);
            texts[k].setLineWrap(true);
            texts[k].setWrapStyleWord(true);
            texts[k].setName("params-custom-text" + (k + 1));
            TextMenu.attach(texts[k]);
            final javax.swing.JTextArea area = texts[k];
            javax.swing.JScrollPane sp = new javax.swing.JScrollPane(texts[k]);
            sp.setAlignmentX(0f);
            panel.add(sp);
            // Save: the text into the Action table's Custom actions; Load…: one of them into it.
            panel.add(saveLoadPanel(area, "params-custom-save" + (k + 1), "params-custom-load" + (k + 1), AvatarGroups.ACTION_CUSTOM, AvatarGroups::customActions,
                AvatarGroups::addCustomAction, AvatarGroups::replaceCustomAction, ProgramParams.ACTION_SAVED, ProgramParams.ACTION_THERE, ProgramParams.ACTION_NONE));
            bases[k] = new javax.swing.JCheckBox("Base text first (base text + this text)", "on".equals(c[7 + k]));
            bases[k].setName("params-custom-base" + (k + 1));
            bases[k].setAlignmentX(0f);
            panel.add(bases[k]);
        }
        JLabel wl = new JLabel("Where: at the beginning or end of the random action");
        wl.setAlignmentX(0f);
        panel.add(wl);
        final javax.swing.JComboBox<String> at = new javax.swing.JComboBox<String>(ProgramParams.CUSTOM_AT);
        at.setName("params-custom-at");
        at.setSelectedIndex("beginning".equals(c[0]) ? 0 : 1);
        at.setAlignmentX(0f);
        at.setMaximumSize(at.getPreferredSize());
        panel.add(at);
        JLabel ml = new JLabel("With both texts ticked");
        ml.setAlignmentX(0f);
        panel.add(ml);
        final javax.swing.JComboBox<String> mode = new javax.swing.JComboBox<String>(ProgramParams.CUSTOM_MODES);
        mode.setName("params-custom-mode");
        mode.setSelectedIndex(Math.max(0, java.util.Arrays.asList(ProgramParams.CUSTOM_MODE_WORDS).indexOf(c[1])));
        mode.setAlignmentX(0f);
        mode.setMaximumSize(mode.getPreferredSize());
        panel.add(mode);
        ConfigPane pane = new ConfigPane();
        pane.panel = panel;
        pane.value = () -> ProgramParams.customValue(at.getSelectedIndex() == 0, ProgramParams.CUSTOM_MODE_WORDS[Math.max(0, mode.getSelectedIndex())], texts[0].getText(), texts[1].getText(), uses[0].isSelected(), uses[1].isSelected(),
            base.getText(), bases[0].isSelected(), bases[1].isSelected(), baseOn.isSelected());
        return pane;
    }

    static java.util.Map<String, String> sectionFields(java.util.List<ProgramParams.Param> ps, JTextField[] fields, javax.swing.JTextArea[] areas) {
        String[] now = new String[ps.size()];
        for (int i = 0; i < now.length; i++) now[i] = areas[i] != null ? areas[i].getText() : fields[i] != null ? fields[i].getText() : "";
        return SogniSections.fields(ps, now);
    }

    /** The tests: Export's file (else a file picker), Paste's answer (true: replace), Send's program and answer. */
    static File exportTo;
    /** The tests: Export's answer when the program has saved sections (true: all of them), else asked. */
    static Boolean exportAll;
    static Boolean pasteReplace;
    static String sendTo;
    static Boolean sendYes;
    static volatile String clipSaid = "";

    private void clipSay(String text) {
        clipSaid = text;
        app.setNow(text);
    }

    /** Export: the rows Save keeps, written into a file picked ("Prompt: ...", "Loras: ..."). */
    void exportSection(java.awt.Component at, String program, java.util.List<ProgramParams.Param> ps, JTextField[] fields, javax.swing.JTextArea[] areas) {
        java.util.Map<String, String> now = sectionFields(ps, fields, areas);
        // Sections saved for the program: this entry, or all of them (asked).
        java.util.List<PromptVault.SogniSection> saved = java.util.Collections.emptyList();
        try {
            saved = PromptDb.vault().sogniSections(program);
        } catch (Exception ignored) {
            // none to offer
        }
        if (!saved.isEmpty()) {
            boolean all;
            if (exportAll != null) {
                all = exportAll.booleanValue();
            } else {
                Object[] options = {ParamsClip.EXPORT_THIS, ParamsClip.exportAllLabel(program, saved.size()), "Cancel"};
                int ans = JOptionPane.showOptionDialog(at, ParamsClip.EXPORT_ASK, ParamsClip.EXPORT, JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
                if (ans != 0 && ans != 1) return;
                all = ans == 1;
            }
            if (all) {
                this.exportText(at, program, ParamsClip.exportAllName(program), ParamsClip.exportAllText(program, saved), "the " + saved.size() + " " + program + " sections");
                return;
            }
        }
        if (now.isEmpty()) {
            this.clipSay("Nothing to export: the prompt and the other rows are empty");
            return;
        }
        this.exportText(at, program, ParamsClip.exportName(program, now), ParamsClip.exportText(now), "the " + program + " section");
    }

    /** Export's file written: the one the tests give, else one picked (its name suggested). */
    private void exportText(java.awt.Component at, String program, String name, String text, String what) {
        File to = exportTo;
        if (to == null) {
            JFileChooser chooser = selectChooser();
            chooser.setDialogTitle(ParamsClip.EXPORT + " " + what);
            chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), name));
            if (chooser.showSaveDialog(at) != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) return;
            to = chooser.getSelectedFile();
            if (to.isFile() && JOptionPane.showConfirmDialog(at, to.getName() + " is there already. Replace it?", ParamsClip.EXPORT, JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            selected(to);
        }
        try {
            Files.write(to.toPath(), text.getBytes(StandardCharsets.UTF_8));
            this.clipSay("Exported " + what + " into " + to.getName());
        } catch (Exception ex) {
            this.clipSay("Could not export " + what + ": " + ex.getMessage());
        }
    }

    /** The prompt's or LoRAs' Copy, Paste and Send buttons; `box` gives the row's text box. */
    java.util.List<JButton> clipButtons(final String program, final String token, final java.util.function.Supplier<javax.swing.text.JTextComponent> box) {
        JButton copy = new JButton(ParamsClip.COPY), paste = new JButton(ParamsClip.PASTE), send = new JButton(ParamsClip.SEND);
        copy.setName("params-copy:" + token);
        paste.setName("params-paste:" + token);
        send.setName("params-send:" + token);
        copy.setToolTipText(ParamsClip.COPY_TIP);
        paste.setToolTipText(ParamsClip.PASTE_TIP);
        send.setToolTipText(ParamsClip.SEND_TIP);
        for (JButton b : new JButton[] {copy, paste, send}) {
            b.setMargin(new java.awt.Insets(0, 4, 0, 4));
            b.setFocusable(false);
        }
        copy.addActionListener(e -> {
            String text = box.get().getText();
            if (text.trim().length() > 0) java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(text), null);
            this.clipSay(ParamsClip.copied(token, text));
        });
        paste.addActionListener(e -> {
            String clip = null;
            try {
                clip = (String) java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor);
            } catch (Exception ignored) {
                // no text there
            }
            if (clip == null || clip.trim().isEmpty()) {
                this.clipSay("The clipboard has no text");
                return;
            }
            javax.swing.text.JTextComponent t = box.get();
            if (t.getText().trim().length() > 0) {
                boolean yes = pasteReplace != null ? pasteReplace.booleanValue()
                    : JOptionPane.showConfirmDialog(paste, ParamsClip.replaceAsk(token), "Paste", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
                if (!yes) return;
            }
            t.setText(clip.trim());
            t.setCaretPosition(0);
            this.clipSay("Pasted into the " + ParamsClip.what(token));
        });
        send.addActionListener(e -> {
            final String text = box.get().getText();
            if (text.trim().isEmpty()) {
                this.clipSay("No " + ParamsClip.what(token) + " to send");
                return;
            }
            java.util.List<String> targets = ParamsClip.targets(program, token, PyJav::programTextOf);
            if (targets.isEmpty()) {
                this.clipSay("No other Sogni program takes a " + ParamsClip.what(token));
                return;
            }
            java.util.function.Consumer<String> go = target -> {
                boolean yes = sendYes != null ? sendYes.booleanValue()
                    : JOptionPane.showConfirmDialog(send, ParamsClip.sendAsk(token, target, text), ParamsClip.SEND_TITLE, JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
                if (!yes) return;
                java.util.List<ProgramParams.Param> theirs = ProgramParams.parse(programTextOf(target));
                this.saveParams(target, ParamsClip.put(theirs, this.loadParams(target), token, text));
                this.clipSay(ParamsClip.sent(token, target));
            };
            if (sendTo != null) {
                if (targets.contains(sendTo)) go.accept(sendTo);
                else this.clipSay(sendTo + " takes no " + ParamsClip.what(token));
                return;
            }
            javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
            for (final String target : targets) {
                javax.swing.JMenuItem item = new javax.swing.JMenuItem(SogniSections.app(target));
                item.setName("params-send-to:" + target);
                item.addActionListener(ev -> go.accept(target));
                m.add(item);
            }
            MenuCancel.add(m);
            m.show(send, 0, send.getHeight());
        });
        return java.util.Arrays.asList(copy, paste, send);
    }

    /** A program's text for its Params (its bundled source); null when it is not there. */
    static String programTextOf(String program) {
        try {
            return PyJavHints.programText(program, new String(ProgramFiles.read("Java", program), StandardCharsets.UTF_8), null);
        } catch (Exception ex) {
            return null;
        }
    }

    /** Save: the rows kept as the program's section, unless the same one is saved already. True when they are saved now. */
    boolean saveSection(java.awt.Component at, String program, java.util.List<ProgramParams.Param> ps, JTextField[] fields, javax.swing.JTextArea[] areas) {
        java.util.Map<String, String> now = sectionFields(ps, fields, areas);
        if (now.isEmpty()) {
            this.sectionSay("Nothing to save: the prompt and the other rows are empty");
            return false;
        }
        try {
            String text = SogniSections.text(now);
            PromptVault.SogniSection same = PromptDb.vault().findSogniSection(program, text);
            if (same != null) {
                SogniSections.current(program, same);
                this.sectionSay("This section is saved already: " + SogniSections.label(same));
                if (pickSection == null) JOptionPane.showMessageDialog(at, sectionSaid, SogniSections.SAVE, JOptionPane.PLAIN_MESSAGE);
                return true;
            }
            // Entries that differ from the section loaded (or saved last): saved over it, or a new one through the section form.
            PromptVault.SogniSection cur = SogniSections.current(PromptDb.vault(), program);
            if (cur != null) {
                Object[] options = {SogniSections.OVERWRITE, SogniSections.SAVE_NEW, "Cancel"};
                int ans = overwriteAnswer != null ? overwriteAnswer : JOptionPane.showOptionDialog(at, SogniSections.overwriteAsk(cur), SogniSections.SAVE,
                    JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
                if (ans == 0) {
                    PromptDb.vault().updateSogniSection(cur.id, text);
                    this.sectionSay("Saved over: " + SogniSections.label(cur));
                    return true;
                }
                if (ans != 1) return false;
                return this.saveAs(at, program, ps, now);
            }
            PromptVault.SogniSection sec = PromptDb.vault().addSogniSection(program, text);
            SogniSections.current(program, sec);
            this.sectionSay("Saved a " + program + " section: " + SogniSections.label(sec));
            return true;
        } catch (Exception ex) {
            this.sectionSay("Could not save the section: " + ex.getMessage());
            return false;
        }
    }

    /** Save held (or right-clicked): Save as, the section form with the entries now (a new section, whatever was loaded). */
    boolean saveAs(java.awt.Component at, String program, java.util.List<ProgramParams.Param> ps, JTextField[] fields, javax.swing.JTextArea[] areas) {
        java.util.Map<String, String> now = sectionFields(ps, fields, areas);
        if (now.isEmpty()) {
            this.sectionSay("Nothing to save: the prompt and the other rows are empty");
            return false;
        }
        return this.saveAs(at, program, ps, now);
    }

    /** The section form with `now` filled in; OK adds it as a new section (the current one after). */
    boolean saveAs(java.awt.Component at, String program, java.util.List<ProgramParams.Param> ps, java.util.Map<String, String> now) {
        try {
            SectionCollection.Form init = SectionCollection.formOf(now);
            SectionCollection.Form f = SectionCollectionWindow.form(at, SectionCollection.ADD_SECTION, init,
                SectionCollection.lorasFor(PromptDb.vault(), program, "", init), SectionCollection.groupPicks(PromptDb.vault(), program), ps);
            if (f == null) return false;
            String bad = SectionCollection.add(PromptDb.vault(), program, f);
            if (bad != null) {
                this.sectionSay(bad);
                return false;
            }
            SogniSections.current(program, SectionCollection.lastAdded);
            this.sectionSay("Saved a " + program + " section: " + SogniSections.label(SectionCollection.lastAdded));
            return true;
        } catch (Exception ex) {
            this.sectionSay("Could not save the section: " + ex.getMessage());
            return false;
        }
    }

    /** The tests' answer to Save's overwrite question (0 Overwrite, 1 Save as new, 2 Cancel; null: asked). */
    static Integer overwriteAnswer;

    /** Browse sections' list shown last, and the full view's answer for the tests (0 Load, 1 Edit, 2 Remove, -1 Close; null: asked). */
    javax.swing.JList<String> lastSectionsList;
    javax.swing.JPanel lastSectionMarks;
    static Integer sectionShownAnswer;
    String lastSectionShown;

    /** A section shown fully (its entries, a line each): what was picked, 0 Load, 1 Edit, 2 Remove, -1 Close. */
    int showSection(java.awt.Component at, PromptVault.SogniSection sec) {
        this.lastSectionShown = SogniSections.full(sec);
        if (sectionShownAnswer != null) return sectionShownAnswer.intValue();
        javax.swing.JTextArea text = new javax.swing.JTextArea(this.lastSectionShown, 10, 60);
        text.setName("section-full-text");
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        Object[] options = {SogniSections.LOAD, SogniSections.EDIT, SogniSections.REMOVE, "Close"};
        javax.swing.JPanel box = new javax.swing.JPanel(new java.awt.BorderLayout(0, 6));
        box.add(new javax.swing.JScrollPane(text), java.awt.BorderLayout.CENTER);
        box.add(this.markButtons(sec, null), java.awt.BorderLayout.SOUTH);
        int ans = JOptionPane.showOptionDialog(at, box, SogniSections.label(sec), JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        return ans >= 0 && ans <= 2 ? ans : -1;
    }

    /** A section's favourite and final marks saved; false when they could not be (said). */
    boolean markSection(PromptVault.SogniSection sec, boolean favourite, boolean fin) {
        try {
            PromptDb.vault().markSogniSection(sec.id, favourite, fin);
            sec.favourite = favourite;
            sec.fin = fin;
            this.sectionSaid = (favourite ? "Favourite: " : fin ? "Final: " : "Marks removed: ") + SogniSections.label(sec);
            return true;
        } catch (Exception ex) {
            this.sectionSay("Could not mark the section: " + ex.getMessage());
            return false;
        }
    }

    /**
     * The ☆/★ (favourite) and Mark as final buttons for a section: `sec` when it is fixed, else the one
     * `pick` gives now (Browse sections' selected row); `done` runs after a mark changes (the list redrawn).
     */
    javax.swing.JPanel markButtons(PromptVault.SogniSection sec, java.util.function.Supplier<PromptVault.SogniSection> pick, Runnable... done) {
        final java.util.function.Supplier<PromptVault.SogniSection> which = sec != null ? () -> sec : pick;
        final JButton star = new JButton(SogniSections.STAR_OFF);
        star.setName("section-star");
        star.setToolTipText("Favourite: \u2605 before its name in the list");
        final JButton fin = new JButton(SogniSections.FINAL);
        fin.setName("section-final");
        fin.setToolTipText("Final: F before its name in the list");
        final Runnable show = () -> {
            PromptVault.SogniSection s = which.get();
            star.setEnabled(s != null);
            fin.setEnabled(s != null);
            star.setText(s == null ? SogniSections.STAR_OFF : SogniSections.star(s));
            fin.setText(s != null && s.fin ? SogniSections.UNFINAL : SogniSections.FINAL);
        };
        star.addActionListener(e -> {
            PromptVault.SogniSection s = which.get();
            if (s == null || !this.markSection(s, !s.favourite, s.fin)) return;
            for (Runnable r : done) r.run();
            show.run();
        });
        fin.addActionListener(e -> {
            PromptVault.SogniSection s = which.get();
            if (s == null || !this.markSection(s, s.favourite, !s.fin)) return;
            for (Runnable r : done) r.run();
            show.run();
        });
        // Add to group…: a group of the program's picked or a new name typed (empty: out of its group).
        final JButton group = new JButton(SogniSections.ADD_GROUP);
        group.setName("section-group");
        group.setToolTipText("The section listed under a group of your own (the list shows those groups first)");
        group.addActionListener(e -> {
            PromptVault.SogniSection s = which.get();
            if (s == null) return;
            String name = this.askGroup(group, s);
            if (name == null || !this.groupSection(s, name)) return;
            for (Runnable r : done) r.run();
            show.run();
        });
        final Runnable shown = show;
        final Runnable showAll = () -> {
            shown.run();
            group.setEnabled(which.get() != null);
        };
        showAll.run();
        javax.swing.JPanel row = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
        row.add(star);
        row.add(fin);
        row.add(group);
        row.putClientProperty("refresh", showAll);
        return row;
    }

    /** The section quick menu shown last, for the tests. */
    javax.swing.JPopupMenu lastSectionMenu;

    /**
     * A section's quick menu (Browse sections: its right click or hold): Add to group, the program's groups
     * to pick (its own ticked), New group… and Take out of the group; the list made again after.
     */
    javax.swing.JPopupMenu sectionMenu(java.awt.Component at, final PromptVault.SogniSection sec, final Runnable after) {
        javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
        m.setName("section-menu");
        javax.swing.JMenu add = new javax.swing.JMenu(SogniSections.ADD_GROUP.replace("\u2026", ""));
        add.setName("section-menu-group");
        java.util.List<String> names;
        try {
            names = SogniSections.groupNames(PromptDb.vault().sogniSections(sec.app));
        } catch (Exception ex) {
            names = new java.util.ArrayList<String>();
        }
        String now = sec.group == null ? "" : sec.group.trim();
        for (final String g : names) {
            javax.swing.JCheckBoxMenuItem it = new javax.swing.JCheckBoxMenuItem(g, g.equalsIgnoreCase(now));
            it.setName("section-menu-group:" + g);
            it.addActionListener(e -> {
                if (this.groupSection(sec, g)) after.run();
            });
            add.add(it);
        }
        if (!names.isEmpty()) add.addSeparator();
        javax.swing.JMenuItem fresh = new javax.swing.JMenuItem(SogniSections.NEW_GROUP);
        fresh.setName("section-menu-new-group");
        fresh.addActionListener(e -> {
            String name = this.askGroup(at, sec);
            if (name != null && this.groupSection(sec, name)) after.run();
        });
        add.add(fresh);
        m.add(add);
        if (now.length() > 0) {
            javax.swing.JMenuItem out = new javax.swing.JMenuItem(SogniSections.UNGROUP + " (" + now + ")");
            out.setName("section-menu-ungroup");
            out.addActionListener(e -> {
                if (this.groupSection(sec, "")) after.run();
            });
            m.add(out);
        }
        this.lastSectionMenu = m;
        return m;
    }

    /** Search's magnifying glass: a ring and its handle, in the button's text colour. */
    static javax.swing.Icon searchIcon() {
        return new javax.swing.Icon() {
            public void paintIcon(java.awt.Component c, java.awt.Graphics g0, int x, int y) {
                java.awt.Graphics2D g = (java.awt.Graphics2D) g0.create();
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(c.getForeground());
                g.setStroke(new java.awt.BasicStroke(1.8f));
                g.drawOval(x + 1, y + 1, 9, 9);
                g.setStroke(new java.awt.BasicStroke(2.4f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
                g.drawLine(x + 9, y + 9, x + 13, y + 13);
                g.dispose();
            }

            public int getIconWidth() {
                return 15;
            }

            public int getIconHeight() {
                return 15;
            }
        };
    }

    /** Add to group…'s answer for the tests (null: asked). */
    static String groupAnswer;

    /** Add to group…: the group's name (the program's groups to pick, a new one typed; empty: out of its group), null when cancelled. */
    String askGroup(java.awt.Component at, PromptVault.SogniSection sec) {
        if (groupAnswer != null) return groupAnswer;
        java.util.List<String> names;
        try {
            names = SogniSections.groupNames(PromptDb.vault().sogniSections(sec.app));
        } catch (Exception ex) {
            names = new java.util.ArrayList<String>();
        }
        javax.swing.JComboBox<String> box = new javax.swing.JComboBox<String>(names.toArray(new String[0]));
        box.setName("section-group-name");
        box.setEditable(true);
        box.setSelectedItem(sec.group == null ? "" : sec.group);
        javax.swing.JPanel p = new javax.swing.JPanel(new java.awt.BorderLayout(0, 4));
        p.add(new javax.swing.JLabel("<html>" + SogniSections.GROUP_NAME + ": one of the list or a new one<br>(empty: " + SogniSections.UNGROUP.toLowerCase() + ")</html>"), java.awt.BorderLayout.NORTH);
        p.add(box, java.awt.BorderLayout.CENTER);
        if (JOptionPane.showConfirmDialog(at, p, SogniSections.ADD_GROUP, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return null;
        Object v = box.getEditor().getItem();
        return v == null ? "" : v.toString().trim();
    }

    /** The prompt row's ★ and G last made (for the tests). */
    JButton lastStar, lastGroupButton;

    /** The prompt row's ★ (the entries now as a favourite section; again, not one) and G (as a section in a group). */
    java.util.List<JButton> markButtons(final String app, final java.util.List<ProgramParams.Param> ps, final JTextField[] fields, final javax.swing.JTextArea[] areas) {
        final JButton star = new JButton(SogniSections.STAR_OFF);
        star.setName("params-star");
        star.setToolTipText(SogniSections.STAR_TIP);
        star.setMargin(new java.awt.Insets(1, 4, 1, 4));
        final JButton group = new JButton(SogniSections.GROUP_BUTTON);
        group.setName("params-group");
        group.setToolTipText(SogniSections.GROUP_TIP);
        group.setMargin(new java.awt.Insets(1, 4, 1, 4));
        // Its mark once the rows are filled (they are made after the label).
        SwingUtilities.invokeLater(() -> {
            try {
                star.setText(SogniSections.starNow(PromptDb.vault(), app, sectionFields(ps, fields, areas)));
            } catch (Exception ignored) {
                // ☆
            }
        });
        star.addActionListener(e -> {
            java.util.Map<String, String> now = sectionFields(ps, fields, areas);
            if (now.isEmpty()) {
                this.sectionSay("Nothing to mark: the prompt and the other rows are empty");
                return;
            }
            try {
                PromptVault.SogniSection sec = SogniSections.sectionOf(PromptDb.vault(), app, now);
                if (this.markSection(sec, !sec.favourite, sec.fin)) this.sectionSay(this.sectionSaid);
                star.setText(SogniSections.star(sec));
            } catch (Exception ex) {
                this.sectionSay("Could not save the section: " + ex.getMessage());
            }
        });
        group.addActionListener(e -> {
            java.util.Map<String, String> now = sectionFields(ps, fields, areas);
            if (now.isEmpty()) {
                this.sectionSay("Nothing to put in a group: the prompt and the other rows are empty");
                return;
            }
            try {
                PromptVault.SogniSection sec = SogniSections.sectionOf(PromptDb.vault(), app, now);
                String name = this.askGroup(group, sec);
                if (name != null && this.groupSection(sec, name)) this.sectionSay(this.sectionSaid);
            } catch (Exception ex) {
                this.sectionSay("Could not save the section: " + ex.getMessage());
            }
        });
        this.lastStar = star;
        this.lastGroupButton = group;
        return java.util.Arrays.asList(star, group);
    }

    /** A section added to a group by name ("" takes it out); false when it could not be (said). */
    boolean groupSection(PromptVault.SogniSection sec, String group) {
        try {
            PromptDb.vault().groupSogniSection(sec.id, group);
            sec.group = group;
            this.sectionSaid = (group.length() > 0 ? "In group " + group + ": " : "Out of its group: ") + SogniSections.label(sec);
            return true;
        } catch (Exception ex) {
            this.sectionSay("Could not change its group: " + ex.getMessage());
            return false;
        }
    }

    /** Browse sections: the program's sections; one picked fills the rows (the entries now saved first, when asked); Delete removes one. */
    void browseSections(java.awt.Component at, String program, java.util.List<ProgramParams.Param> ps, JTextField[] fields, javax.swing.JTextArea[] areas) {
        java.util.List<PromptVault.SogniSection> all;
        try {
            all = PromptDb.vault().sogniSections(program);
        } catch (Exception ex) {
            this.sectionSay("Could not read the sections: " + ex.getMessage());
            return;
        }
        if (all.isEmpty()) {
            this.sectionSay("No " + program + " sections yet: Save keeps the entries as one");
            if (pickSection == null) JOptionPane.showMessageDialog(at, sectionSaid, SogniSections.BROWSE, JOptionPane.PLAIN_MESSAGE);
            return;
        }
        int chosen;
        boolean delete = false, edit = false;
        if (pickSection != null) {
            chosen = pickSection;
            if (sectionAction != null && sectionAction == 1) edit = true;
            if (sectionAction != null && sectionAction == 2) delete = true;
        } else {
            // Grouped by the prompt's first sentences, A to Z: a group's right click (or hold) lists its
            // sections under it; a double click shows a section fully (Load, Edit, Remove there too).
            // The sections shown: all, or those the search above the list kept.
            final java.util.List<PromptVault.SogniSection> shownSecs = new java.util.ArrayList<PromptVault.SogniSection>(all);
            final java.util.List<SogniSections.Group> groups = SogniSections.groups(shownSecs);
            // The groups closed (by their name: Add to group… makes the groups again); the others are open,
            // each with its sections under it, as Section Collection lists them.
            final java.util.Set<String> closed = new java.util.HashSet<String>();
            final java.util.function.Function<SogniSections.Group, String> key = g -> (g.named ? "g:" : "p:") + g.lead.toLowerCase(java.util.Locale.ROOT);
            final java.util.List<Object> rows = new java.util.ArrayList<Object>();
            final javax.swing.DefaultListModel<String> model = new javax.swing.DefaultListModel<String>();
            final Runnable fill = () -> {
                rows.clear();
                model.clear();
                for (SogniSections.Group g : groups) {
                    rows.add(g);
                    boolean shut = closed.contains(key.apply(g));
                    model.addElement((shut ? "\u25b8 " : "\u25be ") + SogniSections.groupMarks(g) + g.lead + " (" + g.sections.size() + ")");
                    if (shut) continue;
                    for (PromptVault.SogniSection sec : g.sections) {
                        rows.add(sec);
                        model.addElement("      " + SogniSections.label(sec));
                    }
                }
            };
            fill.run();
            final javax.swing.JList<String> list = new javax.swing.JList<String>(model);
            list.setName("sections-list");
            // The first section selected (the first row is its group's).
            final Runnable selectFirst = () -> {
                int first = 0;
                while (first < rows.size() && !(rows.get(first) instanceof PromptVault.SogniSection)) first++;
                list.setSelectedIndex(first < rows.size() ? first : 0);
            };
            selectFirst.run();
            list.setVisibleRowCount(Math.min(12, Math.max(4, rows.size())));
            this.lastSectionsList = list;
            final java.util.function.IntConsumer toggle = i -> {
                if (i < 0 || i >= rows.size() || !(rows.get(i) instanceof SogniSections.Group)) return;
                SogniSections.Group g = (SogniSections.Group) rows.get(i);
                if (!closed.remove(key.apply(g))) closed.add(key.apply(g));
                fill.run();
                list.setSelectedIndex(rows.indexOf(g));
            };
            final java.util.function.IntFunction<PromptVault.SogniSection> sectionAt = i -> {
                if (i < 0 || i >= rows.size()) return null;
                Object r = rows.get(i);
                if (r instanceof PromptVault.SogniSection) return (PromptVault.SogniSection) r;
                SogniSections.Group g = (SogniSections.Group) r;
                return null;
            };
            final Runnable regroup = () -> {
                // The groups made again (a section may be in another one now), its group opened, it selected.
                PromptVault.SogniSection was = sectionAt.apply(list.getSelectedIndex());
                groups.clear();
                groups.addAll(SogniSections.groups(shownSecs));
                for (SogniSections.Group g : groups) if (was != null && g.sections.contains(was)) closed.remove(key.apply(g));
                fill.run();
                int pos = rows.indexOf(was);
                for (int i = 0; pos < 0 && i < rows.size(); i++) if (rows.get(i) instanceof SogniSections.Group && ((SogniSections.Group) rows.get(i)).sections.contains(was)) pos = i;
                list.setSelectedIndex(Math.max(0, pos));
            };
            // A section shown fully and an action picked there (0 Load, 1 Edit, 2 Remove).
            final PromptVault.SogniSection[] fullSec = new PromptVault.SogniSection[1];
            final int[] fullAct = {-1};
            list.addMouseListener(new java.awt.event.MouseAdapter() {
                javax.swing.Timer hold;

                @Override
                public void mousePressed(java.awt.event.MouseEvent e) {
                    final int i = list.locationToIndex(e.getPoint());
                    // A section's right click (or hold): its quick menu (Add to group); a group's opens or closes it.
                    final PromptVault.SogniSection one = sectionAt.apply(i);
                    if (SwingUtilities.isRightMouseButton(e) || e.isPopupTrigger()) {
                        if (one != null) {
                            list.setSelectedIndex(i);
                            PyJav.this.sectionMenu(list, one, regroup).show(list, e.getX(), e.getY());
                        } else toggle.accept(i);
                        return;
                    }
                    this.hold = new javax.swing.Timer(600, ev -> {
                        if (one == null) toggle.accept(i);
                        else {
                            list.setSelectedIndex(i);
                            PyJav.this.sectionMenu(list, one, regroup).show(list, e.getX(), e.getY());
                        }
                    });
                    this.hold.setRepeats(false);
                    this.hold.start();
                }

                @Override
                public void mouseReleased(java.awt.event.MouseEvent e) {
                    if (this.hold != null) this.hold.stop();
                }

                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    if (!SwingUtilities.isLeftMouseButton(e) || e.getClickCount() < 2) return;
                    int i = list.locationToIndex(e.getPoint());
                    PromptVault.SogniSection sec = sectionAt.apply(i);
                    if (sec == null) {
                        toggle.accept(i);
                        return;
                    }
                    int act = PyJav.this.showSection(list, sec);
                    // Its marks or group may have changed there: the list shows them.
                    list.setSelectedIndex(i);
                    regroup.run();
                    if (act < 0) return;
                    fullSec[0] = sec;
                    fullAct[0] = act;
                    java.awt.Window w = SwingUtilities.getWindowAncestor(list);
                    if (w != null) w.dispose();
                }
            });
            Object[] options = {SogniSections.LOAD, SogniSections.EDIT, SogniSections.REMOVE, "Cancel"};
            // ☆ and Mark as final under the list: the selected section marked, the list redrawn with the mark.
            final javax.swing.JPanel marks = this.markButtons(null, () -> sectionAt.apply(list.getSelectedIndex()), regroup);
            list.addListSelectionListener(e -> ((Runnable) marks.getClientProperty("refresh")).run());
            javax.swing.JPanel box = new javax.swing.JPanel(new java.awt.BorderLayout(0, 6));
            // Search (above the list): the sections that contain the term, or don't; * and ? as wildcards.
            final javax.swing.JComboBox<String> how = new javax.swing.JComboBox<String>(new String[] {SogniSections.CONTAINS, SogniSections.NOT_CONTAINS});
            how.setName("sections-search-how");
            final JTextField term = new JTextField(22);
            term.setName("sections-search-term");
            term.setToolTipText(SogniSections.SEARCH_HINT);
            final JButton search = new JButton(SogniSections.SEARCH, searchIcon());
            search.setName("sections-search");
            search.setToolTipText("Show the sections that match (an empty term shows them all)");
            final JLabel found = new JLabel(SogniSections.searchSaid(all.size(), all.size(), "", true) + SogniSections.groupsNote(all));
            found.setName("sections-search-found");
            Runnable doSearch = () -> {
                boolean contains = how.getSelectedIndex() == 0;
                shownSecs.clear();
                shownSecs.addAll(SogniSections.search(all, term.getText(), contains));
                groups.clear();
                groups.addAll(SogniSections.groups(shownSecs));
                // A search opens the groups again: every match is on show.
                closed.clear();
                fill.run();
                if (!rows.isEmpty()) selectFirst.run();
                found.setText(SogniSections.searchSaid(shownSecs.size(), all.size(), term.getText(), contains) + SogniSections.groupsNote(all));
            };
            search.addActionListener(e -> doSearch.run());
            term.addActionListener(e -> doSearch.run());
            javax.swing.JPanel searchRow = new javax.swing.JPanel(new java.awt.BorderLayout(6, 0));
            javax.swing.JPanel searchLeft = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
            searchLeft.add(search);
            searchLeft.add(how);
            searchRow.add(searchLeft, java.awt.BorderLayout.WEST);
            searchRow.add(term, java.awt.BorderLayout.CENTER);
            // SC: Section Collection (the sections in groups); the list as it is after it closes.
            final JButton sc = new JButton(SectionCollection.BUTTON);
            sc.setName("sections-collection");
            sc.setToolTipText(SectionCollection.BUTTON_TIP);
            sc.addActionListener(e -> {
                SectionCollectionWindow.show(sc, program, SectionCollection.lorasIn(this.loadParams(program + ".java")), ps);
                try {
                    all.clear();
                    all.addAll(PromptDb.vault().sogniSections(program));
                } catch (Exception ignored) {
                    // the list as it was
                }
                doSearch.run();
            });
            searchRow.add(sc, java.awt.BorderLayout.EAST);
            javax.swing.JPanel north = new javax.swing.JPanel(new java.awt.BorderLayout(0, 2));
            north.add(searchRow, java.awt.BorderLayout.NORTH);
            north.add(found, java.awt.BorderLayout.SOUTH);
            box.add(north, java.awt.BorderLayout.NORTH);
            box.add(new javax.swing.JScrollPane(list), java.awt.BorderLayout.CENTER);
            box.add(marks, java.awt.BorderLayout.SOUTH);
            this.lastSectionMarks = marks;
            PromptVault.SogniSection sec;
            int ans;
            while (true) {
                ans = JOptionPane.showOptionDialog(at, box, SogniSections.BROWSE + " \u00b7 " + program, JOptionPane.DEFAULT_OPTION,
                    JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
                if (fullSec[0] != null) {
                    sec = fullSec[0];
                    ans = fullAct[0];
                    break;
                }
                if (ans < 0 || ans > 2) return;
                int i = list.getSelectedIndex();
                sec = sectionAt.apply(i);
                if (sec != null) break;
                // A group picked: its sections open under it (when it was closed), to pick one.
                if (i < 0) return;
                if (rows.get(i) instanceof SogniSections.Group && closed.contains(key.apply((SogniSections.Group) rows.get(i)))) toggle.accept(i);
            }
            chosen = all.indexOf(sec);
            if (ans == 1) edit = true;
            else if (ans == 2) delete = true;
        }
        if (chosen < 0 || chosen >= all.size()) return;
        PromptVault.SogniSection sec = all.get(chosen);
        if (delete) {
            // Remove section: asked first.
            boolean sure = sectionRemove != null ? sectionRemove.booleanValue()
                : JOptionPane.showConfirmDialog(at, SogniSections.removeAsk(sec), SogniSections.REMOVE, JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION;
            if (!sure) return;
            try {
                PromptDb.vault().deleteSogniSection(sec.id);
                this.sectionSay("Removed: " + SogniSections.label(sec));
            } catch (Exception ex) {
                this.sectionSay("Could not remove it: " + ex.getMessage());
            }
            return;
        }
        if (edit) {
            // Edit section: its entries, a line each ("Prompt: ...", "Loras: ...").
            String now;
            if (sectionEditText != null) now = sectionEditText;
            else {
                javax.swing.JTextArea text = new javax.swing.JTextArea(sec.text.trim(), 8, 50);
                text.setName("section-edit-text");
                text.setLineWrap(true);
                text.setWrapStyleWord(true);
                if (JOptionPane.showConfirmDialog(at, new javax.swing.JScrollPane(text), SogniSections.EDIT, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
                now = text.getText();
            }
            now = now.trim() + "\n";
            String problem = SogniSections.editProblem(now);
            if (problem != null) {
                this.sectionSay("Not saved: " + problem);
                return;
            }
            try {
                PromptDb.vault().updateSogniSection(sec.id, now);
                sec.text = now;
                this.sectionSay("Saved: " + SogniSections.label(sec));
            } catch (Exception ex) {
                this.sectionSay("Could not save the section: " + ex.getMessage());
            }
            return;
        }
        java.util.Map<String, String> now = sectionFields(ps, fields, areas);
        boolean saved;
        try {
            saved = now.isEmpty() || PromptDb.vault().findSogniSection(program, SogniSections.text(now)) != null;
        } catch (Exception ex) {
            saved = false;
        }
        if (!saved) {
            Object[] options = {SogniSections.SAVE_FIRST, SogniSections.DONT_SAVE, "Cancel"};
            int ans = askSave != null ? askSave : JOptionPane.showOptionDialog(at, SogniSections.ASK, SogniSections.BROWSE, JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
            if (ans == 0 && !this.saveSection(at, program, ps, fields, areas)) return;
            if (ans != 0 && ans != 1) return;
        }
        java.util.Map<String, String> f = SogniSections.read(sec.text);
        for (int i = 0; i < ps.size(); i++) {
            if (!SogniSections.kept(ps.get(i))) continue;
            String v = f.get(ps.get(i).token);
            if (areas[i] != null) areas[i].setText(v == null ? "" : v);
            else if (fields[i] != null) fields[i].setText(v == null ? "" : v);
        }
        SogniSections.current(program, sec);
        this.sectionSay("Loaded: " + SogniSections.label(sec));
    }

    /** The Params shown last: their switches and text rows (a definitions file fills several). */
    java.util.List<ProgramParams.Param> shownParams;
    JTextField[] shownFields;
    javax.swing.JTextArea[] shownAreas;
    /** The tests: the definition picked when a file has several (null: ask). */
    static Integer pickDef;

    /** A text file's styles into SogniMusic's --styles row ("Funk|Hard Rock|Metal"). */
    void stylesFrom(JTextField field, File file) {
        try {
            String list = ProgramParams.styleList(ProgramParams.promptText(java.nio.file.Files.readAllBytes(file.toPath())));
            field.setText(list);
            int n = list.isEmpty() ? 0 : list.split("\\|").length;
            app.setNow(n + (n == 1 ? " style" : " styles") + " from " + file.getName());
        } catch (Exception ex) {
            app.setNow("Could not read " + file.getName());
        }
    }

    /** A list file's names into a row (Import: vst_render's Kits left out). */
    void importList(JTextField field, File file) {
        try {
            String list = ProgramParams.importedList(new String(java.nio.file.Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8));
            field.setText(list);
            int n = list.isEmpty() ? 0 : list.split(",").length;
            app.setNow(n + (n == 1 ? " name" : " names") + " from " + file.getName());
        } catch (Exception ex) {
            app.setNow("Could not read " + file.getName());
        }
    }

    /** A text file's contents into a prompt field (a prompt sheet gives its prompt). */
    void promptFrom(javax.swing.JTextArea area, File file) {
        try {
            String text = ProgramParams.promptText(java.nio.file.Files.readAllBytes(file.toPath()));
            if (text.length() == 0) {
                app.setNow(file.getName() + " has no text");
                return;
            }
            // A definitions file (App:, Prompt:, Loras:, ---- between them): its fields fill their rows.
            if (ParamDefs.looksLike(text) && this.defsFrom(area, file.getName(), text)) return;
            area.setText(text);
            area.setCaretPosition(0);
        } catch (Exception ex) {
            app.setNow("Could not read " + file.getName());
        }
    }

    /** A definitions file for the Params shown: the one for this program fills its rows (several: a choice). False: no definitions. */
    boolean defsFrom(javax.swing.JTextArea prompt, String fileName, String text) {
        java.util.Set<String> tokens = new java.util.HashSet<String>();
        if (this.shownParams != null) for (ProgramParams.Param p : this.shownParams) tokens.add(p.token);
        java.util.List<ParamDefs.Def> all = ParamDefs.parse(text, tokens);
        if (all.isEmpty()) return false;
        String program = app.pyName;
        java.util.List<ParamDefs.Def> mine = ParamDefs.forProgram(all, program);
        if (mine.isEmpty()) {
            app.setNow(fileName + " is for " + ParamDefs.apps(all) + ", not " + program);
            return true;
        }
        ParamDefs.Def d = mine.get(0);
        if (mine.size() > 1) {
            String[] labels = new String[mine.size()];
            for (int i = 0; i < labels.length; i++) labels[i] = mine.get(i).label();
            int at = pickDef != null ? pickDef : java.util.Arrays.asList(labels).indexOf(JOptionPane.showInputDialog(app, fileName + ": " + mine.size() + " definitions",
                "Definitions", JOptionPane.PLAIN_MESSAGE, null, labels, labels[0]));
            if (at < 0) return true;
            d = mine.get(at);
        }
        java.util.List<String> filled = new java.util.ArrayList<String>(), missing = new java.util.ArrayList<String>();
        for (java.util.Map.Entry<String, String> e : d.fields.entrySet()) {
            javax.swing.text.JTextComponent target = null;
            if (this.shownParams != null) {
                for (int i = 0; i < this.shownParams.size(); i++) {
                    if (!this.shownParams.get(i).token.equals(e.getKey())) continue;
                    if (this.shownAreas != null && i < this.shownAreas.length && this.shownAreas[i] != null) target = this.shownAreas[i];
                    else if (this.shownFields != null && i < this.shownFields.length && this.shownFields[i] != null) target = this.shownFields[i];
                }
            }
            if (target == null && e.getKey().equals("--prompt")) target = prompt;
            if (target == null) {
                missing.add(e.getKey());
                continue;
            }
            target.setText(e.getValue());
            target.setCaretPosition(0);
            filled.add(e.getKey());
        }
        app.setNow("Filled " + String.join(", ", filled) + (missing.isEmpty() ? "" : "; " + program + " has no " + String.join(", ", missing)));
        return true;
    }

    /** The first of the computer's usual VST3 and VST2 folders that exists (vst_render.py's plugin rows), else null. */
    /** Where a plugin was last picked from (kept between sessions), or the usual VST folder. */
    static File lastVstFolder() {
        String kept = java.util.prefs.Preferences.userNodeForPackage(PyJav.class).get(LAST_VST_KEY, "");
        if (kept.length() > 0 && new File(kept).isDirectory()) return new File(kept);
        return vstFolder();
    }

    /**
     * Where a folder row's Browse opens: the folder it names, its % codes left off (K:\Samples\%n opens
     * K:\Samples), else the nearest folder above it that is there; null: none (the chooser's own).
     */
    static File startFolder(String now) {
        String t = now == null ? "" : now.trim();
        if (t.isEmpty()) return null;
        File f = new File(t);
        while (f != null && f.getPath().contains("%")) f = f.getParentFile();
        while (f != null && !f.isDirectory()) f = f.getParentFile();
        return f;
    }

    static final String CHOOSE_PLUGIN_KEY = "choosePluginFolder";

    /** The folder Choose plugin's browser was last in (null: none yet, or gone). */
    static File lastChooseFolder() {
        String kept = java.util.prefs.Preferences.userNodeForPackage(PyJav.class).get(CHOOSE_PLUGIN_KEY, "");
        return kept.length() > 0 && new File(kept).isDirectory() ? new File(kept) : null;
    }

    static void rememberChooseFolder(File dir) {
        if (dir == null || !dir.isDirectory()) return;
        java.util.prefs.Preferences node = java.util.prefs.Preferences.userNodeForPackage(PyJav.class);
        node.put(CHOOSE_PLUGIN_KEY, dir.getAbsolutePath());
        try {
            node.flush();
        } catch (java.util.prefs.BackingStoreException ignored) {
            // kept for this session
        }
    }

    static void rememberVstFolder(File dir) {
        if (dir == null) return;
        java.util.prefs.Preferences node = java.util.prefs.Preferences.userNodeForPackage(PyJav.class);
        node.put(LAST_VST_KEY, dir.getAbsolutePath());
        try {
            node.flush();
        } catch (java.util.prefs.BackingStoreException ignored) {
            // kept for this session
        }
    }

    static final String LAST_VST_KEY = "lastVstFolder";

    static File vstFolder() {
        List<File> dirs = vstFolders();
        return dirs.isEmpty() ? null : dirs.get(0);
    }

    /** The usual VST folders of this computer that exist (VST3 first). */
    static List<File> vstFolders() {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        String home = System.getProperty("user.home", "");
        String[] dirs;
        if (os.contains("win")) {
            String pf = System.getenv("ProgramFiles") == null ? "C:\\Program Files" : System.getenv("ProgramFiles");
            dirs = new String[] {pf + "\\Common Files\\VST3", pf + "\\Common Files\\VST2", pf + "\\VSTPlugins", pf + "\\Steinberg\\VSTPlugins"};
        } else if (os.contains("mac")) {
            dirs = new String[] {"/Library/Audio/Plug-Ins/VST3", "/Library/Audio/Plug-Ins/VST", home + "/Library/Audio/Plug-Ins/VST3"};
        } else {
            dirs = new String[] {home + "/.vst3", "/usr/lib/vst3", home + "/.vst", "/usr/lib/vst", "/usr/local/lib/vst3"};
        }
        List<File> found = new java.util.ArrayList<File>();
        for (String d : dirs) if (new File(d).isDirectory()) found.add(new File(d));
        return found;
    }

    static void collectButtons(java.awt.Container c, List<JButton> out) {
        for (java.awt.Component k : c.getComponents()) {
            if (k instanceof JButton) out.add((JButton) k);
            else if (k instanceof java.awt.Container) collectButtons((java.awt.Container) k, out);
        }
    }

    /**
     * The run's prompt sheets (--saveprompt): one the same as a version in the library already is not
     * saved again; the others go where Save prompt says (or where the sheet says, when General
     * settings does not ask), as the prompt's next version, and are written to disk with that version
     * number and the date. Lines for the log.
     */
    /** The next run's arguments as they are (a step of Midi2Wav's test), or null. */
    java.util.List<String> forcedArgs;
    /** A reconnect's File > Downloads run (it carries on that run), its note, and how many were made for this run. */
    long reconnectDownload;
    String reconnectNote;
    int reconnects;

    /** Why a run is joined again: "timed out after 1200 s", or its failure. */
    static String reconnectWhy(String log) {
        String why = "timed out";
        for (String line : (log == null ? "" : log).split("\n")) {
            String t = line.trim();
            if (t.startsWith("Timed out (")) why = "timed out after " + t.substring(11).replace(").", "").replace(")", "");
            else if (t.startsWith("Failed: ")) why = t.substring(8);
        }
        return why.length() > 100 ? why.substring(0, 100) + "\u2026" : why;
    }

    /**
     * Midi2Wav's test (--test), one step a run: after Midi2Wav, DrumMidi_CRT on its WAV; after
     * DrumMidi, CompareHits on the WAV, DrumMidi's MIDI and the song; then CompareHits on the MIDI
     * played against DrumMidi's; then the report. True when the test took this run (no audio offer).
     */
    boolean testStep(String name, java.util.List<String> argv, String verdict, PythonRun.FileOut madeMidi, File wav, String log) {
        Midi2WavTest t = Midi2WavTest.current();
        if (Midi2WavTest.musicSteps(name, argv, true)) {
            // A comparison is measured and ranked instead (MusicCompare): the one-track test does not apply.
            if (!verdict.startsWith("Succeeded") || MusicCompare.wanted(name, argv)) return false;
            t = Midi2WavTest.startMusic(argv, wav != null && wav.getName().toLowerCase().endsWith(".wav") ? wav : null, this.loadParams("DrumMidi_CRT.jar"));
            if (t == null) {
                this.testNote("Test stopped: no WAV was made of the track");
                return false;
            }
            final java.util.List<String> drumArgs = t.drumMidiArgs();
            this.testNote("Test: " + t.expect.drumMidiWhy(t.drumSaved));
            this.testNote((t.testing ? "Test: " : t.vst ? "VST: " : "Batch folder: ") + "DrumMidi_CRT on " + wav.getName() + ", then "
                + (t.testing ? "CompareHits" : t.vst ? "vst_render.py" : "its MIDI into " + new File(t.batchDir).getName()));
            SwingUtilities.invokeLater(() -> {
                app.pyInputPath = null;
                app.programMenus.selectListedProgram("Java", "DrumMidi_CRT.jar");
                this.forcedArgs = drumArgs;
                this.runPython();
            });
            // The track is offered as usual unless the test (or the VST render) takes the run.
            return t.testing || t.vst;
        }
        // Midi2Wav --dir --test: DrumMidi_CRT --dir on the folder's WAVs, then CompareHits --batch.
        if (Midi2WavTest.batchWanted(name, argv)) {
            t = Midi2WavTest.startBatch(verdict, argv);
            if (t == null) return false;
            final java.util.List<String> drumArgs = t.batchDrumArgs();
            this.testNote("Test: DrumMidi_CRT on every WAV in " + new File(t.batch).getName() + ", then CompareHits --batch");
            SwingUtilities.invokeLater(() -> {
                app.pyInputPath = null;
                app.programMenus.selectListedProgram("Java", "DrumMidi_CRT.jar");
                this.forcedArgs = drumArgs;
                this.runPython();
            });
            return true;
        }
        if (Midi2WavTest.wanted(name, argv)) {
            t = Midi2WavTest.start(verdict, argv, wav);
            if (t == null) return false;
            this.testNote("Test: DrumMidi_CRT on " + wav.getName() + ", then CompareHits");
            SwingUtilities.invokeLater(() -> {
                this.audioInputPath = wav.getAbsolutePath();
                app.programMenus.selectListedProgram("Java", "DrumMidi_CRT.jar");
                this.runPython();
            });
            return true;
        }
        if (t == null) return false;
        final Midi2WavTest test = t;
        try {
            if (t.stage == Midi2WavTest.BATCH_DRUMS && "DrumMidi_CRT.jar".equals(name)) {
                if (!t.batchDrumsDone(verdict)) {
                    this.testNote("Test stopped: DrumMidi_CRT made no MIDI (" + (verdict.length() == 0 ? "no result" : verdict) + ")");
                    return true;
                }
                this.testNote("Test: CompareHits --batch " + new File(t.batch).getName());
                SwingUtilities.invokeLater(() -> this.runTestCompare(test.batchCompareArgs()));
                return true;
            }
            if (t.stage == Midi2WavTest.BATCH_COMPARE && "CompareHits.java".equals(name)) {
                t.batchCompareDone(log);
                SwingUtilities.invokeLater(() -> this.showTestReport(test));
                return true;
            }
            if (t.stage == Midi2WavTest.DRUM_MIDI && "DrumMidi_CRT.jar".equals(name)) {
                byte[] drums = madeMidi != null ? madeMidi.bytes : null;
                String drumsName = madeMidi != null ? madeMidi.name : null;
                if (drums == null && this.pyOutputPath != null && new File(this.pyOutputPath).isFile()) {
                    drums = Files.readAllBytes(new File(this.pyOutputPath).toPath());
                    drumsName = new File(this.pyOutputPath).getName();
                }
                if (!t.drumMidiDone(drums, drumsName, app.learned, app.importedSongs)) {
                    this.testNote("Test stopped: DrumMidi_CRT made no MIDI");
                    return true;
                }
                if (t.batchNote.length() > 0) this.testNote(t.batchNote);
                // SogniMusic's --vst (or --batchdir) without --test: DrumMidi's MIDI goes straight on to vst_render.py, or that was all.
                if (!t.testing) {
                    if (t.vst) SwingUtilities.invokeLater(() -> this.toVst(test.drums, false));
                    return true;
                }
                this.testNote("Test: CompareHits on " + new File(t.wav).getName() + ", " + new File(t.drums).getName() + (t.song.length() > 0 ? ", " + new File(t.song).getName() : " (no song was made)"));
                SwingUtilities.invokeLater(() -> this.runTestCompare(test.compareArgs()));
                return true;
            }
            if ((t.stage == Midi2WavTest.COMPARE || t.stage == Midi2WavTest.AGAINST_PLAYED) && "CompareHits.java".equals(name) && !verdict.startsWith("Succeeded")) {
                Midi2WavTest.stop();
                this.testNote("Test stopped: CompareHits did not run (" + (verdict.length() == 0 ? "no result" : verdict) + ")");
                return true;
            }
            if (t.stage == Midi2WavTest.COMPARE && "CompareHits.java".equals(name)) {
                if (t.compareDone(log)) {
                    this.testNote("Test: CompareHits --truth: " + new File(t.drums).getName() + (t.song.length() > 0 ? " and the song" : "") + " against the drums played (" + new File(t.played).getName() + ")");
                    SwingUtilities.invokeLater(() -> this.runTestCompare(test.againstPlayedArgs()));
                } else {
                    SwingUtilities.invokeLater(() -> this.showTestReport(test));
                }
                return true;
            }
            if (t.stage == Midi2WavTest.AGAINST_PLAYED && "CompareHits.java".equals(name)) {
                t.againstPlayedDone(log);
                SwingUtilities.invokeLater(() -> this.showTestReport(test));
                return true;
            }
        } catch (Exception ex) {
            this.testNote("Test stopped: " + ex.getMessage());
        }
        // Another program ran in between: the test is over.
        Midi2WavTest.stop();
        return false;
    }

    /** SogniMusic --compare_models: each model's track (as saved) measured in the background, then the ranking under the log. */
    void compareModels(final java.util.List<String> argv, final java.util.Map<String, File> saved, final String log) {
        final boolean measure = !argv.contains(MusicCompare.NO_COMPARE);
        this.testNote(measure ? "Measuring the models' tracks…" : "Not compared (--no_compare)" + (argv.contains(MusicCompare.TO_FILE_SETS) ? ": the tracks into file sets" : ""));
        final java.util.Map<String, File> files = new java.util.HashMap<String, File>(saved);
        new Thread(() -> {
            String report;
            try {
                report = !measure ? null : MusicCompare.of(argv, log, name -> {
                    File f = files.get(name);
                    try {
                        byte[] data = f == null ? null : Files.readAllBytes(f.toPath());
                        return data == null ? null : "wav".equals(AudioIo.sniff(data)) ? AudioIo.parseWav(data) : Mp3Decode.parse(data);
                    } catch (Exception ex) {
                        return null;
                    }
                });
            } catch (Throwable ex) {
                report = "Could not compare the models' tracks: " + ex;
            }
            final String shown = !measure ? "" : report == null ? "Fewer than two tracks to compare" : report;
            // Kept beside the tracks (Downloads): the log under the run is gone after the next run.
            final File kept = report == null ? null : this.saveProgramFile(MusicCompare.reportName(log), report.getBytes(StandardCharsets.UTF_8));
            // --compare_to_file_sets: each track as a WAV, then DrumMidi_CRT on each into a file set of its own.
            final java.util.List<String[]> wavs = new java.util.ArrayList<String[]>();
            if (argv.contains(MusicCompare.TO_FILE_SETS)) {
                for (String[] t : MusicCompare.tracks(log)) {
                    File mp3 = files.get(t[1]);
                    File wav = mp3 == null ? null : this.asWav(mp3);
                    if (wav != null && wav.getName().toLowerCase().endsWith(".wav")) {
                        wavs.add(new String[] {t[0], wav.getAbsolutePath()});
                        if (RunZip.current() != null) RunZip.current().add(wav.getName(), wav);
                    }
                }
            }
            SwingUtilities.invokeLater(() -> {
                if (shown.length() > 0) for (String line : shown.split("\n")) this.testNote(line);
                if (kept != null) this.testNote("Saved " + kept.getPath());
                if (kept != null && RunZip.current() != null) RunZip.current().add(kept.getName(), kept);
                if (!argv.contains(MusicCompare.TO_FILE_SETS)) {
                    this.zipFinish();
                    return;
                }
                MusicCompare.Chain c = MusicCompare.startChain(argv, Engine.fileSetSources(app.learned, app.learnedFills), wavs, this.loadParams("DrumMidi_CRT.jar"), log);
                if (c == null) {
                    this.testNote("No tracks with drums for DrumMidi (Piano only, Synth only have none): no file sets made");
                    this.zipFinish();
                } else {
                    c.report = shown;
                    this.testNote("File sets: DrumMidi_CRT on each track, into " + c.run + " <model>");
                    this.chainNext();
                }
            });
        }, "pulsekit-compare-models").start();
    }

    /** --zip: a run's files and its log into the zip being gathered (`about`: what the run made, for its log's name). */
    void zipAdd(RunZip z, String program, String about, PythonRun.Result result) {
        if (z == null || result == null) return;
        for (PythonRun.FileOut f : result.files) z.add(f.name, f.bytes);
        z.addLog(program, about, result.log);
    }

    /** --zip: the files gathered written into one zip in the program files folder (Downloads), off the screen's thread. */
    void zipFinish() {
        final RunZip z = RunZip.finish();
        if (z == null) return;
        this.testNote("Zipping " + z.size() + " files into " + z.name + "…");
        DownloadMove.zipping.incrementAndGet();
        new Thread(() -> {
            StringBuilder text = new StringBuilder();
            try {
                File tmp = File.createTempFile("run-zip", ".zip");
                try {
                    // Parts of at most 25 MB each (sending often stops at 30 MB), each a zip of its own.
                    java.util.List<java.util.List<ZipPack.Source>> parts = z.parts(RunZip.PART);
                    for (int i = 0; i < parts.size(); i++) {
                        ZipPack.write(tmp, parts.get(i), null);
                        String name = z.partName(i, parts.size());
                        File saved = this.saveProgramFile(name, Files.readAllBytes(tmp.toPath()), z.dir);
                        text.append(text.length() == 0 ? "" : "\n").append(saved == null ? "Could not save " + name
                            : "Zipped " + parts.get(i).size() + " files (" + (tmp.length() / (1024 * 1024)) + " MB): saved " + saved.getPath());
                    }
                } finally {
                    tmp.delete();
                }
                // --zip_delete: only when every part is saved.
                if (z.deleteAfter && !text.toString().contains("Could not save")) text.append("\n").append(z.deleteZipped());
            } catch (Throwable ex) {
                text.append(text.length() == 0 ? "" : "\n").append("Could not zip the run's files: " + (ex.getMessage() == null ? ex.toString() : ex.getMessage()));
            }
            final String shown = text.toString();
            SwingUtilities.invokeLater(() -> {
                for (String line : shown.split("\n")) this.testNote(line);
            });
            // Move automatically, held up until the zip was saved.
            DownloadMove.zipping.decrementAndGet();
            DownloadsScreen.zipSaved(app);
        }, "pulsekit-run-zip").start();
    }

    /** The comparison's next DrumMidi_CRT run (its MIDI named for the file set it makes), or the chain's end. */
    void chainNext() {
        MusicCompare.Chain c = MusicCompare.chain();
        if (c == null) return;
        final java.util.List<String> drumArgs = c.next();
        if (drumArgs == null) {
            this.importHeld(c);
            this.testNote("File sets made: " + (c.made.isEmpty() ? "none" : String.join(", ", c.made)));
            for (String line : c.report.split("\n")) if (line.length() > 0) this.testNote(line);
            this.zipFinish();
            // One message for the whole chain: what it made (after the zip has started, so it does not wait).
            final String summary = c.summary();
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(app, summary, "Succeeded", JOptionPane.INFORMATION_MESSAGE);
                // --to_mixer: once the message is closed, which tracks go into the mixer is asked.
                AudioMixerWindow.offer(app);
            });
            return;
        }
        Double asked = c.askedBpm();
        this.testNote("DrumMidi_CRT " + c.index() + " of " + c.size() + ": " + c.model() + " into the file set " + c.setNow()
            + (asked == null ? "" : " at the tempo asked, " + (asked.doubleValue() == Math.rint(asked.doubleValue()) ? Long.toString(asked.longValue()) : asked.toString()) + " BPM"));
        SwingUtilities.invokeLater(() -> {
            app.pyInputPath = null;
            app.programMenus.selectListedProgram("Java", "DrumMidi_CRT.jar");
            this.forcedArgs = drumArgs;
            this.runPython();
        });
    }

    /** A --random run's tracks: one file set a model ("SogniMusic run 4 sft"), all its tracks in it. */
    void importHeld(MusicCompare.Chain c) {
        if (c == null) return;
        MusicCompare.heldImport = true;
        try {
            for (Object[] h : c.heldSets()) {
                @SuppressWarnings("unchecked") java.util.List<Engine.MidiBars> tracks = (java.util.List<Engine.MidiBars>) h[2];
                @SuppressWarnings("unchecked") java.util.List<String> names = (java.util.List<String>) h[3];
                @SuppressWarnings("unchecked") java.util.List<byte[]> midis = (java.util.List<byte[]>) h[4];
                AudioIo.stageTracks(tracks, names, midis);
                String r = app.importLibrary.applyProgramMidi((byte[]) h[1], (String) h[0]);
                AudioIo.stageTracks(null, null, null);
                this.testNote(r + " (" + tracks.size() + (tracks.size() == 1 ? " track)" : " tracks)"));
            }
            // The tracks' MIDI files kept with the sets (fset-audio), the list showing them.
            if (!c.heldSets().isEmpty()) {
                app.fileSets.storeAudioDir();
                app.styleLibrary.refreshLearnedChips();
            }
        } finally {
            MusicCompare.heldImport = false;
        }
    }

    private void testNote(String line) {
        app.setNow(line);
        if (app.pyLog != null) {
            app.pyLog.append("\n" + line);
            this.runLog = app.pyLog.getText();
        }
    }

    /** VideoFrames' first picture: the first saved, else the first "Wrote" one in its --outdir; null when none. */
    File firstFrame(java.util.List<File> saved, java.util.List<String> argv, String log) {
        for (File f : saved) if (f.getName().toLowerCase().endsWith(".png")) return f;
        int at = argv.indexOf("--outdir");
        if (at < 0 || at + 1 >= argv.size() || log == null) return null;
        for (String line : log.split("\n")) {
            String t = line.trim();
            if (!t.startsWith("Wrote ")) continue;
            String n = t.substring(6).replaceAll(" \\(\\d+x\\d+\\)$", "").trim();
            File f = new File(argv.get(at + 1), n);
            if (f.isFile()) return f;
        }
        return null;
    }

    /** MidiDrumGen --towav / --test: its MIDI played into a WAV by Midi2Wav (and tested); with --vst by vst_render.py. */
    void genToWav(PythonRun.FileOut midi, java.util.List<String> genArgv) {
        try {
            File dir = new File(PromptDb.dir(), "pyjav-in");
            dir.mkdirs();
            File f = new File(dir, midi.name);
            Files.write(f.toPath(), midi.bytes);
            if (Midi2WavTest.genToVst("MidiDrumGen.java", genArgv)) {
                this.toVst(f.getAbsolutePath(), genArgv.contains(Midi2WavTest.FLAG));
                return;
            }
            String source = ProgramFiles.bundledSource("Midi2Wav.java");
            final java.util.List<String> args = Midi2WavTest.genToWavArgs(f.getAbsolutePath(), genArgv, source, this.loadParams("Midi2Wav.java"));
            this.testNote("Next: Midi2Wav on " + midi.name + (args.contains(Midi2WavTest.FLAG) ? ", then its test" : ""));
            SwingUtilities.invokeLater(() -> {
                app.pyInputPath = null;
                app.programMenus.selectListedProgram("Java", "Midi2Wav.java");
                this.forcedArgs = args;
                this.runPython();
            });
        } catch (Exception ex) {
            this.testNote("Could not hand " + midi.name + " to Midi2Wav: " + ex.getMessage());
        }
    }

    /**
     * --vst (SogniMusic, MidiDrumGen): the MIDI played through a VST by vst_render.py, with the
     * plugin and settings saved in its Params, and its own --test when `test`.
     */
    void toVst(String midiPath, boolean test) {
        final java.util.List<String> args = Midi2WavTest.vstArgs(midiPath, ProgramFiles.bundledSource("vst_render.py"), this.loadParams("vst_render.py"), test);
        if (args == null) {
            this.testNote("No VST render: pick the plugin (and Edit its kit), a Carla project or a DrumGizmo kit, in vst_render.py's Params and save them; --vst uses those");
            return;
        }
        this.testNote("Next: vst_render.py on " + new File(midiPath).getName() + (test ? ", then its test" : ""));
        SwingUtilities.invokeLater(() -> {
            app.pyInputPath = null;
            app.programMenus.selectListedProgram("Python", "vst_render.py");
            this.forcedArgs = args;
            this.runPython();
        });
    }

    /** Set for the batch's own runs: Run goes on without asking. */
    boolean batchStep;
    javax.swing.JComponent pyBatchStop;

    /**
     * The batch's next step: its next run, else JoinVideo on its clips (--join), else the summary.
     * Each run is the program's own, with the arguments BatchRun planned.
     */
    /** Stop at usage: what was said last (the tests); the usage reply used instead of Sogni's (the tests). */
    static volatile String usageStopSaid;
    static volatile Object usageReplyForTests;
    /** Retry failed asked when a batch's runs failed (off in the scenarios but the ones about it); what it said last. */
    static boolean askRetry = true;
    static volatile String retrySaid;

    /** SogniChat's flow (its Auto render, avatar round, autosends): its own Stop at usage applies to it. */
    boolean chatFlow(BatchQueue q) {
        return q.chatAuto || q.avatarRound || AutoRender.KIND1.equals(q.kind) || AutoRender.KIND2.equals(q.kind);
    }

    /** Stop at usage: Sogni's usage read off the window's thread; under the limit the batch goes on, at it or over it is stopped. */
    void usageStopCheck(final BatchQueue q) {
        new Thread(() -> {
            Object got;
            try {
                got = usageReplyForTests != null ? usageReplyForTests : SogniUsage.fetch();
            } catch (Throwable ex) {
                got = ex;
            }
            final Object reply = got;
            SwingUtilities.invokeLater(() -> {
                if (reply instanceof Throwable) {
                    this.testNote("Stop at usage: Sogni usage not read (" + ((Throwable) reply).getMessage() + "); the batch goes on");
                    this.batchNext(q);
                    return;
                }
                String why = SogniUsage.over(reply, q.usageStop);
                if (why == null) {
                    q.usageShort = SogniUsage.brief(reply);
                    this.batchNext(q);
                    return;
                }
                q.stopWhy = why;
                q.stopping = true;
                usageStopSaid = "Stopped: " + why + ". " + SogniSections.app(q.program) + "'s batch stopped before run " + (q.next + 1) + " of " + q.runs.size()
                    + " (what was to come after it left out too)";
                this.testNote(usageStopSaid);
                app.setNow(usageStopSaid);
                if (q.alsoLog != null) q.alsoLog.addAfter(usageStopSaid);
                q.notes.add(usageStopSaid);
                this.batchOver(q);
            });
        }, "pulsekit-usage-stop").start();
    }

    /**
     * Runs failed (a lost connection, "Unexpected end of stream"): asked once whether to run them again before what comes after.
     * True when they run again (the batch goes on with them).
     */
    boolean askRetryFailed(BatchQueue q) {
        if (!askRetry || q.stopping || q.kept || q.retryAsked || q.joining || q.failedRuns().isEmpty()) return false;
        q.retryAsked = true;
        String question = q.retryQuestion();
        retrySaid = question;
        Object[] options = {"Retry failed", "Go on"};
        int ans = JOptionPane.showOptionDialog(app, question, "Retry failed runs?", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
        if (ans != 0) return false;
        if (BatchQueue.current() != null) {
            this.testNote("Retry failed: another batch is running; going on without the failed runs");
            return false;
        }
        int n = q.retryFailed();
        this.testNote("Retry failed: " + n + (n == 1 ? " run" : " runs") + " of " + SogniSections.app(q.program) + " again");
        if (q.log != null) q.log.state("retrying " + n + " failed", false);
        BatchQueue.again(q);
        this.batchNext(q);
        return true;
    }

    void batchNext(final BatchQueue q) {
        if (q == null) return;
        // SogniChat's own Stop at usage: its Auto render, avatar round and autosends too.
        if (q.usageStop == 0 && q.next == 0 && this.chatFlow(q)) q.usageStop = SogniUsage.stopLimit(" " + this.loadParams("SogniChat.java"));
        // Stop at usage (Avatar_Randomizer's, SogniChat's): Sogni's usage read before each run; at the limit or over, the batch stops.
        if (q.usageStop > 0 && q.hasNext() && q.usageReadFor != q.next) {
            q.usageReadFor = q.next;
            this.usageStopCheck(q);
            return;
        }
        // Params' Usage warning: Sogni's fair-use usage read before the first run (off the window's thread); at it or over, asked.
        if (!q.usageChecked && q.next == 0) {
            q.usageChecked = true;
            final int warnAt = SogniUsage.threshold(this.loadParams(q.program));
            if (warnAt > 0) {
                this.testNote("Reading Sogni usage…");
                new Thread(() -> {
                    Object got;
                    try {
                        got = SogniUsage.fetch();
                    } catch (Throwable ex) {
                        got = ex;
                    }
                    final Object reply = got;
                    SwingUtilities.invokeLater(() -> {
                        if (reply instanceof Throwable) {
                            q.usage = "Sogni usage: could not read it (" + ((Throwable) reply).getMessage() + ")";
                            q.usageShort = "Sogni usage: not read";
                            this.testNote("Sogni usage: could not read it (" + ((Throwable) reply).getMessage() + "); the batch goes on");
                            this.batchNext(q);
                            return;
                        }
                        q.usage = SogniUsage.line(reply);
                        q.usageShort = SogniUsage.brief(reply);
                        this.testNote(q.usage);
                        String ask = SogniUsage.ask(reply, warnAt);
                        if (ask == null) {
                            this.batchNext(q);
                            return;
                        }
                        Object[] options = {"Run anyway", "Stop batch"};
                        int ans = JOptionPane.showOptionDialog(app, ask, "Sogni usage", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]);
                        if (ans == 0) this.batchNext(q);
                        else {
                            q.stopping = true;
                            this.testNote("Batch: not run (Sogni usage at or over the warning)");
                            this.batchOver(q);
                        }
                    });
                }, "pulsekit-usage").start();
                return;
            }
        }
        if (this.pyBatchStop != null) this.pyBatchStop.setVisible(true);
        // Its pictures kept for a chain (the program's Chaining list, a chain's step, Avatar_Randomizer's Use chain).
        if (q.next == 0 && !q.collect) q.collect = this.collectsForChain(q);
        final String program;
        java.util.List<String> args;
        if (q.hasNext()) {
            program = q.program;
            // Kept on disk from this run on (as the phone's): Pulsekit closing, or no connection, loses nothing (Batch files, Resume).
            // (Not while failed runs are retried: the runs after one of them succeeded already.)
            if (!q.retrying && !q.silent) BatchSave.save(PromptDb.dir(), q, q.next);
            args = q.nextArgs();
            this.testNote(q.progress());
        } else if (q.joinNext()) {
            program = "JoinVideo.java";
            try {
                args = q.joinArgs(new File(PromptDb.dir(), "pyjav-in"));
            } catch (Exception ex) {
                this.testNote("Batch: could not list the clips for JoinVideo (" + ex.getMessage() + ")");
                this.batchOver(q);
                return;
            }
            this.testNote("Batch: JoinVideo on the " + q.clips().size() + " clips, in order");
        } else {
            this.batchOver(q);
            return;
        }
        final java.util.List<String> run = args;
        final String sectionParams = q.bySections() && program.equals(q.program) ? q.params.get(q.next - 1) : null;
        SwingUtilities.invokeLater(() -> {
            if (sectionParams != null) {
                // Run sections: the run reads the Params with the section's entries; they are put back as they were at once.
                app.programMenus.selectListedProgram("Java", program);
                String was = this.loadParams(program);
                // The argument line's own switches (the prompt the Params wrote there) would win over the section's: left out for the run.
                if (runSectionsBefore != null) runSectionsBefore.run();
                String line = this.pyExtra != null ? this.pyExtra.getText() : null;
                if (line != null) this.pyExtra.setText(q.withFile(ProgramParams.strip(q.ps, line)));
                this.saveParams(program, sectionParams);
                this.batchStep = true;
                try {
                    this.runPython();
                } finally {
                    this.saveParams(program, was == null ? "" : was);
                    if (line != null) this.pyExtra.setText(line);
                }
                return;
            }
            app.pyInputPath = null;
            app.programMenus.selectListedProgram("Java", program);
            this.forcedArgs = run;
            this.batchStep = true;
            this.runPython();
        });
    }

    /** Run sections… picked in the Params, started once they close. */
    java.util.List<PromptVault.SogniSection> runSectionsPending;
    /** The tests' Run sections answer: the picker's sections in, the indexes to run out (null: asked). */
    static java.util.function.Function<java.util.List<PromptVault.SogniSection>, int[]> runSectionsAnswer;
    /** What Run sections said at the end (its summary), for the tests; what they do before each run starts. */
    static String runSectionsSaid;
    static Runnable runSectionsBefore;

    /** Run sections…' picker: the program's sections ticked by hand, or by favourites or a group. Null: cancelled. */
    java.util.List<PromptVault.SogniSection> pickRunSections(java.awt.Component at, String appName) {
        java.util.List<PromptVault.SogniSection> all;
        try {
            all = PromptVault.open(PromptDb.dir()).sogniSections(appName);
        } catch (Exception ex) {
            app.setNow("Could not read the sections: " + ex.getMessage());
            return null;
        }
        if (all.isEmpty()) {
            if (runSectionsAnswer == null) JOptionPane.showMessageDialog(at, SogniSections.RUN_NONE, SogniSections.RUN, JOptionPane.PLAIN_MESSAGE);
            runSectionsSaid = SogniSections.RUN_NONE;
            return null;
        }
        java.util.List<PromptVault.SogniSection> out = new java.util.ArrayList<PromptVault.SogniSection>();
        if (runSectionsAnswer != null) {
            int[] idx = runSectionsAnswer.apply(all);
            if (idx == null) return null;
            for (int i : idx) if (i >= 0 && i < all.size()) out.add(all.get(i));
            return out;
        }
        JPanel list = new JPanel();
        list.setLayout(new javax.swing.BoxLayout(list, javax.swing.BoxLayout.Y_AXIS));
        final javax.swing.JCheckBox[] ticks = new javax.swing.JCheckBox[all.size()];
        for (int i = 0; i < ticks.length; i++) {
            PromptVault.SogniSection sec = all.get(i);
            String g = sec.group == null || sec.group.trim().isEmpty() ? "" : "  [" + sec.group.trim() + "]";
            ticks[i] = new javax.swing.JCheckBox(SogniSections.marks(sec) + SogniSections.label(sec) + g);
            ticks[i].setName("run-section:" + i);
            // Pointed at: the section whole.
            ticks[i].setToolTipText("<html>" + SogniSections.full(sec).replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>") + "</html>");
            list.add(ticks[i]);
        }
        javax.swing.JComboBox<String> picks = new javax.swing.JComboBox<String>(SogniSections.runPicks(all).toArray(new String[0]));
        picks.addActionListener(e -> {
            boolean[] on = SogniSections.runPicked(all, (String) picks.getSelectedItem());
            for (int i = 0; i < ticks.length; i++) ticks[i].setSelected(on[i]);
        });
        JPanel box = new JPanel(new BorderLayout(0, 6));
        box.add(new JLabel("<html><body style='width:420px'>" + SogniSections.RUN_ASK + "</body></html>"), BorderLayout.NORTH);
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(list);
        scroll.setPreferredSize(new java.awt.Dimension(520, Math.min(360, list.getPreferredSize().height + 12)));
        box.add(scroll, BorderLayout.CENTER);
        box.add(picks, BorderLayout.SOUTH);
        Object[] options = {"Run", "Cancel"};
        int ans = JOptionPane.showOptionDialog(at, box, SogniSections.RUN + " \u00b7 " + appName, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        if (ans != 0) return null;
        for (int i = 0; i < ticks.length; i++) if (ticks[i].isSelected()) out.add(all.get(i));
        if (out.isEmpty()) app.setNow("Run sections: no section ticked");
        return out;
    }

    /** Run sections: the program run with each picked section in turn (a batch: Stop batch ends it after the run in progress). */
    void runSections(String program, java.util.List<ProgramParams.Param> ps, java.util.List<PromptVault.SogniSection> picked) {
        if (BatchQueue.current() != null) {
            app.setNow("A batch is running: Run sections waits until it is over");
            return;
        }
        BatchQueue q = BatchQueue.sections(program, this.loadParams(program), ps, picked);
        if (q == null) return;
        this.testNote("Sections: " + picked.size() + " run" + (picked.size() == 1 ? "" : "s") + " of " + SogniSections.app(program) + ", one after another");
        this.batchNext(q);
    }

    /** Input folder (SogniPedit, SogniPadd): the folder's files, one run each, as a batch (Stop batch ends it). */
    void startFolderRun(String program, java.util.List<ProgramParams.Param> ps, java.util.List<String> argv) {
        if (BatchQueue.current() != null) {
            app.setNow("A batch is running: the folder's runs wait until it is over");
            return;
        }
        String folder = ChatFolder.arg(argv, "--input_dir");
        File dir = new File(folder);
        if (app.pyLog != null) app.pyLog.setText("");
        if (!dir.isDirectory()) {
            this.testNote(SogniSections.app(program) + ": the input folder is not there: " + folder);
            return;
        }
        // Videos in it: their first frames read first, off the window's thread (then this again, the frames ready).
        final java.util.List<File> listed = FolderRuns.files(program, dir, argv.contains("--subfolders"));
        final int unread = FolderRuns.pictures(program) ? FirstFrames.unread(listed) : 0;
        if (unread > 0) {
            this.testNote(SogniSections.app(program) + ": reading the first frame of " + unread + " video" + (unread == 1 ? "" : "s") + "\u2026");
            new Thread(() -> {
                FirstFrames.prepare(listed);
                SwingUtilities.invokeLater(() -> this.startFolderRun(program, ps, argv));
            }, "pulsekit-first-frames").start();
            return;
        }
        java.util.List<String> notes = new java.util.ArrayList<String>();
        try {
            BatchQueue q = FolderRuns.start(program, ps, this.loadParams(program), argv, listed, folder, PromptDb.vault(), notes, dir);
            for (String n : notes) this.testNote(SogniSections.app(program) + ": " + n);
            if (q == null) return;
            this.testNote("Files: " + q.runs.size() + " run" + (q.runs.size() == 1 ? "" : "s") + " of " + SogniSections.app(program) + " on " + dir.getName() + ", one after another");
            this.batchNext(q);
        } catch (Exception ex) {
            this.testNote("Could not start the folder's runs: " + ex.getMessage());
        }
    }

    void batchOver(BatchQueue q) {
        BatchQueue.stop();
        // Runs failed: asked once whether to retry them before what comes after.
        if (this.askRetryFailed(q)) return;
        // Its batch log: finished or stopped.
        if (!q.kept) q.ended(q.stopping ? (q.stopWhy != null ? "stopped: " + q.stopWhy : "stopped (Stop batch)") : "finished: " + q.ok + " of " + q.runs.size() + " succeeded" + (q.failed > 0 ? ", " + q.failed + " failed" : ""));
        // Over (done or stopped): nothing to go on with, unless it was kept (paused).
        if (!q.kept) BatchSave.clear(PromptDb.dir(), q);
        // Stop batch: what was left kept as a cancelled job (Batch files' Resume, Params' Resume).
        if (q.stopping && !q.kept && !q.discard && !q.silent && !q.joining && !q.retrying) {
            File job = BatchSave.stash(PromptDb.dir(), q, q.next, BatchSave.CANCELLED, AutoRender.takeWaiting());
            if (job != null) this.testNote("Stop batch: what was left kept in File > Batch files, to resume later");
        }
        if (this.pyBatchStop != null) this.pyBatchStop.setVisible(false);
        this.testNote(q.summary());
        // Its pictures through the chain picked (a chain's step: its next step).
        if (!q.stopping && !q.kept) this.afterChain(q);
        // Auto render of SogniChat's answers over (not stopped): its avatars rendered last, in a round of their own.
        if (q.chatAuto && !q.avatarRound && !q.stopping && AnswerParts.roundWaiting()) {
            final String target = q.program;
            SwingUtilities.invokeLater(() -> this.startAvatarRound(target));
            return;
        }
        // Input folder and group both: the folder's runs after the group's (not after Stop batch).
        Runnable after = this.afterBatch;
        this.afterBatch = null;
        if (after != null && !q.stopping) {
            SwingUtilities.invokeLater(after);
            return;
        }
        // Chain: the batch's pictures (or prompts) go on to the program picked (not after Stop batch).
        if (!q.chained && !q.stopping && !q.chainItems.isEmpty()) {
            final java.util.List<Chain.Item> items = new java.util.ArrayList<Chain.Item>(q.chainItems);
            final String from = q.program;
            SwingUtilities.invokeLater(() -> this.startChain(from, items));
        }
        // Run sections: what each section's run made, in a window too.
        if (q.bySections()) {
            runSectionsSaid = q.summary();
            // Render, Clean up: Picture ready shows what it made; no summary window.
            if (runSectionsAnswer == null && !q.silent) {
                javax.swing.JTextArea text = new javax.swing.JTextArea(q.summary(), Math.min(16, q.said.size() + 2), 60);
                text.setEditable(false);
                text.setLineWrap(true);
                text.setWrapStyleWord(true);
                JOptionPane.showMessageDialog(app, new javax.swing.JScrollPane(text), SogniSections.RUN + " \u00b7 " + SogniSections.app(q.program), JOptionPane.PLAIN_MESSAGE);
            }
        }
    }

    /** What Resume did last (the scenarios); whether the kept batch was offered this start. */
    static volatile String resumeSaid = "";
    static boolean resumeOffered;
    /** The scenarios: the start's question answered (0 Go on, 1 Later, 2 Discard). */
    static Integer resumeAnswer;

    /** A batch kept when Pulsekit closed (or paused offline): Go on, Later (asked next start) or Discard (as the phone's). */
    void offerResume() {
        if (resumeOffered) return;
        resumeOffered = true;
        // Batch logs left "running" by a Pulsekit that closed: marked unfinished.
        try {
            BatchLog.markUnfinished();
        } catch (Throwable ignored) {
            // as they are
        }
        final BatchSave.Kept k = BatchSave.load(PromptDb.dir());
        if (k == null || BatchQueue.current() != null) return;
        String when = new java.text.SimpleDateFormat("d.M. HH:mm", java.util.Locale.ROOT).format(new java.util.Date(k.saved));
        Object[] opts = {"Go on", "Later", "Discard"};
        int ans = resumeAnswer != null ? resumeAnswer : JOptionPane.showOptionDialog(app, k.said() + "\nKept " + when + ". Go on with it now?", "Unfinished batch",
            JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opts, opts[0]);
        if (ans == 0) this.resume(k);
        else if (ans == 2) {
            BatchSave.clear(PromptDb.dir());
            app.setNow("The kept batch was discarded");
        }
    }

    /** A kept batch or job gone on with: its runs left, as a batch again (Batch files' Resume, the start's Go on). */
    void resume(BatchSave.Kept k) {
        if (BatchQueue.current() != null) {
            resumeSaid = "A batch is running: the kept one waits";
            app.setNow(resumeSaid);
            return;
        }
        String text = programTextOf(k.program);
        // A stopped job's file goes (the batch keeps its place again before each run; stopped again, it is kept again).
        if (k.file != null && !k.file.getName().equals(BatchSave.FILE)) BatchSave.remove(k);
        int pics = BatchSave.sendAgain(k);
        if (k.runs.isEmpty()) {
            resumeSaid = "Going on with the kept job: " + k.said();
            this.testNote(resumeSaid);
            if (pics > 0) this.testNote("Its " + pics + (pics == 1 ? " picture" : " pictures") + " to send on (Autosend image) are not sent on by the desktop yet");
            else if (!k.chain.isEmpty()) {
                java.util.List<Chain.Item> items = new java.util.ArrayList<Chain.Item>();
                for (String[] c : k.chain) items.add(new Chain.Item(c[0], c[1], c[2].isEmpty() ? null : c[2]));
                this.startChain(k.program, items);
            }
            return;
        }
        BatchQueue q = BatchSave.resume(k, text == null ? new java.util.ArrayList<ProgramParams.Param>() : ProgramParams.parse(text));
        app.showView("py");
        app.programMenus.selectListedProgram("Java", k.program);
        resumeSaid = "Going on with the kept batch: " + k.said();
        this.testNote(resumeSaid);
        this.batchNext(q);
    }

    javax.swing.JComponent pyScriptStop;
    /** The program run in progress (its Live: Stop aborts it). */
    volatile JavaRun.Live runLive;

    /** Stop script: asks the script to stop; pressed again, it is ended at once. */
    void stopScript() {
        // A Java program (SogniMusic, DrumMidi...): stopped at once (its process ended).
        JavaRun.Live live = this.runLive;
        if (PythonRun.current == null && live != null && !live.done && !live.aborted()) {
            live.abort();
            this.testNote("Stopped by Stop.");
            app.setNow("Stopping " + app.pyName + "\u2026");
            if (this.pyScriptStop != null) this.pyScriptStop.setVisible(false);
            return;
        }
        if (PythonRun.stop()) {
            this.testNote("Stopping: the step in progress ends after its file (vst_render.py then tests and zips what it made; Stop script again skips the next step too; pressed twice quickly, it ends the script now).");
            app.setNow("Stopping the script…");
        } else {
            this.testNote("The script was ended.");
            if (this.pyScriptStop != null) this.pyScriptStop.setVisible(false);
        }
    }

    /** The tests: SogniChat's questions answered ({Auto render's choice, the program picked, Silent auto mode's}); null: asked. */
    static int[] chatAnswer;

    /** The last SogniChat run's raw chat was written (no Output name). */
    volatile boolean chatRawKept = true;

    /** The running program's arguments and name (Picture ready's Stop run: a folder run). */
    java.util.List<String> liveArgv;
    String liveName;

    /** Files made one after another: a batch going, or a folder run (SogniChat's input folder) in progress. */
    boolean multiRunning() {
        if (BatchQueue.going()) return true;
        JavaRun.Live live = this.runLive;
        return live != null && !live.done && !live.aborted() && this.liveArgv != null
            && (ChatFolder.folderRun(this.liveName, this.liveArgv) || FolderRuns.folderRun(this.liveName, this.liveArgv));
    }

    /** Picture ready's and Video ready's Stop run: the batch stopped and the run in progress too. */
    void stopMulti() {
        this.stopBatch();
        JavaRun.Live live = this.runLive;
        if (live != null && !live.done && !live.aborted()) this.stopScript();
    }

    /** Stop batch: no run after the one in progress (JoinVideo is left out too). */
    void stopBatch() {
        BatchQueue q = BatchQueue.current();
        if (q == null) {
            if (this.pyBatchStop != null) this.pyBatchStop.setVisible(false);
            return;
        }
        q.stopping = true;
        this.testNote("Batch: stopping after the run in progress");
    }

    void runTestCompare(java.util.List<String> args) {
        app.pyInputPath = null;
        app.programMenus.selectListedProgram("Java", "CompareHits.java");
        this.forcedArgs = args;
        this.runPython();
    }

    /** The test's report: both comparisons, in a window (also kept as <wav>-test.txt beside the WAV). */
    void showTestReport(Midi2WavTest t) {
        String text = t.text();
        File saved = null;
        try {
            File f = new File(new File(t.wav).getParentFile(), new File(t.wav).getName().replaceAll("(?i)\\.wav$", "") + "-test.txt");
            Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
            saved = f;
        } catch (Exception ignored) {
            // shown only
        }
        this.testNote("Test done" + (saved == null ? "" : ": report saved as " + saved.getPath()));
        javax.swing.JTextArea area = new javax.swing.JTextArea(text, 24, 80);
        area.setName("midi2wav-test-report");
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        area.setCaretPosition(0);
        JOptionPane.showMessageDialog(app, new JScrollPane(area), t.expect != null ? "SogniMusic test" : "Midi2Wav test", JOptionPane.PLAIN_MESSAGE);
        // SogniMusic's --vst: DrumMidi's MIDI of the track then plays through the VST (and vst_render's own test).
        if (t.vst && t.drums.length() > 0) this.toVst(t.drums, true);
    }

    /** The prompt library version the last run's sheet was stored as (File > Downloads: Delete with it). */
    long lastSheetVersion;

    String saveSheets(File dir, JavaRun.Result r, java.util.List<String> argv) {
        java.util.List<PromptSave.Pending> sheets = PromptSave.sheets(r);
        // A failed run's sheet is neither asked about nor saved: the log says so.
        String failed = PromptSave.failedNotes(r);
        if (sheets.isEmpty()) return failed;
        PromptSave.load(dir);
        StringBuilder out = new StringBuilder(failed);
        PromptVault vault = null;
        try {
            vault = PromptVault.open(dir);
        } catch (Exception ignored) {
            // store says why
        }
        for (PromptSave.Pending p : sheets) {
            String same = PromptSave.unchanged(vault, p.sheet, r, argv);
            String line;
            if (same != null) {
                line = PromptSave.unchangedNote(p.sheet, same);
            } else {
                PromptSave.Choice c = PromptSave.ask() ? SavePromptDialog.ask(app, vault, p.sheet, PromptSave.mediaOf(r, p.sheet)) : null;
                if (PromptSave.ask() && c == null) {
                    line = PromptSave.cancelledNote(p.sheet);
                } else {
                    PromptSave.Saved saved = c == null ? PromptSave.storeAsIs(dir, p, r, argv) : PromptSave.store(dir, p, r, argv, c);
                    line = saved.note;
                    if (saved.versionId != 0) this.lastSheetVersion = saved.versionId;
                    if (saved.bytes != null) {
                        File at = this.saveProgramFile(saved.fileName, saved.bytes);
                        line = line + "\n" + (at == null ? "Could not save " + saved.fileName : "Saved " + at.getPath());
                    }
                }
            }
            out.append(out.length() > 0 ? "\n" : "").append(line);
        }
        return out.toString();
    }

    /** The run's prompt sheets, and its MIDI or track when Drum Midi Settings says so, into the prompt library; a line for the log. */
    String keepInLibrary(String name, PythonRun.Result result, java.util.List<String> argv) {
        java.util.List<JavaRun.FileOut> files = new java.util.ArrayList<JavaRun.FileOut>();
        for (PythonRun.FileOut f : result.files) files.add(new JavaRun.FileOut(f.name, f.bytes));
        JavaRun.Result r = new JavaRun.Result(result.log, files, result.code);
        File dir = PromptDb.dir();
        String kept = this.saveSheets(dir, r, argv);
        if (DrumMidiSettingsPage.genToDb && "MidiDrumGen.java".equals(name)) {
            String gen = PromptKeep.keepMidiDrumGen(dir, r, argv);
            if (gen.length() > 0) kept = kept.length() > 0 ? kept + "\n" + gen : gen;
        }
        // JoinVideo with --addtodb: the joined video goes in as a result file.
        if ("JoinVideo.java".equals(name)) {
            String joined = PromptKeep.keepJoined(dir, r, argv);
            if (joined.length() > 0) kept = kept.length() > 0 ? kept + "\n" + joined : joined;
        }
        // SogniVideo: a joined clip (Join with this video) goes in as a result file, and Join is unticked
        // for the next run.
        if ("SogniVideo.java".equals(name)) {
            String merged = PromptKeep.keepMerged(dir, r);
            if (merged.length() > 0) kept = kept.length() > 0 ? kept + "\n" + merged : merged;
            if (this.pyExtra != null && this.pyExtra.getText().indexOf("--join") >= 0) this.pyExtra.setText(ProgramParams.drop(this.pyExtra.getText(), "--join"));
            String saved = this.loadParams(name);
            if (saved != null && saved.indexOf("--join") >= 0) this.saveParams(name, ProgramParams.drop(saved, "--join"));
        }
        // ImageUpscaler with --addtodb: the picture as a Reference file; --output_dir original: a copy beside the input picture.
        if ("ImageUpscaler.java".equals(name)) {
            // Its size: Add to DB asks about smaller pictures.
            if (r.code == 0) UpscaleCheck.remember(dir, r);
            String up = PromptKeep.keepUpscaled(dir, r, argv);
            if (up.length() > 0) kept = kept.length() > 0 ? kept + "\n" + up : up;
            String copy = this.copyToOriginal(r, argv);
            if (copy.length() > 0) kept = kept.length() > 0 ? kept + "\n" + copy : copy;
        }
        // Midi2Wav with --addtodb: the MIDI and the SoundFont as reference files, the WAV as result file
        // (once, when Save this run into DB is ticked too).
        if ("Midi2Wav.java".equals(name) && argv.contains("--addtodb") && !this.saveRun) {
            String run = PromptKeep.keepRun(dir, r, argv, name);
            if (run.length() > 0) kept = kept.length() > 0 ? kept + "\n" + run : run;
        }
        if (this.saveRun) {
            this.saveRun = false;
            String run = PromptKeep.keepRun(dir, r, argv, name);
            if (run.length() > 0) kept = kept.length() > 0 ? kept + "\n" + run : run;
        }
        if (DrumMidiSettingsPage.musicToDb && "SogniMusic.java".equals(name)) {
            String music = PromptKeep.keepSogniMusic(dir, r, argv);
            if (music.length() > 0) kept = kept.length() > 0 ? kept + "\n" + music : music;
        }
        return kept;
    }

    /**
     * After a MidiDrumGen run: the groove played with Pulsekit's kit sounds (the imported SoundFont,
     * through the active drum set), as a file set plays its source MIDI. Play / Stop and Close; the
     * MIDI is already imported as a file set. Nothing is shown when it has no drums for the kit.
     */
    /** What saveAnswers said last (the tests). */
    static volatile String answersSaid = "";

    /**
     * SogniChat --input_dir / --output_dir: each answer it wrote cut at the delimiter Document ready used
     * last for it, saved into --output_dir (% codes filled in, made when missing) with the chat's name, else
     * beside the chats as <name>-trimmed.txt; the run's log says where.
     */
    /** The saved answer `answer` renamed with the pictures an Auto render run made from it ("photo12 - Testi_5.txt"). */
    void renameAnswer(String answer, java.util.List<String> files) {
        String where = answer == null ? null : AnswerNames.WHERE.get(answer);
        if (where == null) return;
        File f = new File(where);
        String next = AnswerNames.nameWith(f.getName(), AnswerNames.made(files));
        if (next == null || !f.isFile()) return;
        File to = new File(f.getParentFile(), next);
        if (!to.exists() && f.renameTo(to)) {
            AnswerNames.WHERE.put(answer, to.getAbsolutePath());
            ChatFolder.answerFile(answer, next, to.getAbsolutePath());
            if (app.pyLog != null) app.pyLog.append("\nAnswer renamed: " + next);
        } else if (app.pyLog != null) app.pyLog.append("\nCould not rename the answer " + f.getName() + " with its pictures");
    }

    void saveAnswers(String program, java.util.List<String> argv, java.util.List<PythonRun.FileOut> files) {
        java.util.List<JavaRun.FileOut> all = new java.util.ArrayList<JavaRun.FileOut>();
        for (PythonRun.FileOut f : files) all.add(new JavaRun.FileOut(f.name, f.bytes));
        java.util.List<JavaRun.FileOut> answers = ChatFolder.answers(all);
        if (answers.isEmpty()) return;
        String[] set = TextReady.setting(PromptDb.dir(), program);
        String given = ChatFolder.arg(argv, "--output_dir");
        // Send to program and group: each answer also a section there; the group is %g.
        String[] preset = TextReady.preset(argv);
        try {
            preset = TextReady.resolved(PromptDb.vault(), preset);
        } catch (Exception ignored) {
            // as given
        }
        String group = preset == null ? null : preset[1];
        File dir = given != null ? ProgramFolder.outdir(TextReady.outDir(given, group), this.programFolder()) : this.runOutDir != null ? this.runOutDir : this.programFolder();
        dir.mkdirs();
        int n = 0, sent = 0, empty = 0;
        // The sections sent kept with one encrypted save at the end, not one for each.
        PromptVault held = null;
        try {
            held = preset == null || !TextReady.sendGroupOn ? null : PromptDb.vault();
        } catch (Exception ignored) {
            // not sent: the answers are saved all the same
        }
        if (held != null) held.holdSaves();
        // Avatars tab: each answer's avatar and background texts written beside it (the batch log names them).
        AnswerParts.Made madeParts = new AnswerParts.Made();
        // Process backgrounds only, Process actions: the Background and Action tables ({added, there already} each), one save at the end.
        final boolean toTables = AnswerParts.backgroundTable || AnswerParts.processActions;
        final java.util.List<String[]> notSorted = new java.util.ArrayList<String[]>();
        PromptVault tableVault = null;
        if (toTables) {
            try {
                tableVault = PromptDb.vault();
                if (tableVault != held) tableVault.holdSaves();
            } catch (Exception ex) {
                if (app.pyLog != null) app.pyLog.append("\nBackground and Action tables: the database could not be opened (" + ex.getMessage() + ")");
            }
        }
        final int[] tabled = new int[10];
        try {
        for (JavaRun.FileOut f : answers) {
            // Nothing left once processed (the cuts took it all): this file is passed by, the next one goes on.
            String cleanedNow = TextReady.result(TextReady.text(f.bytes), set);
            if (cleanedNow.trim().isEmpty() || TextReady.emptyAnswer(TextReady.text(f.bytes), set, cleanedNow)) {
                empty++;
                if (app.pyLog != null) app.pyLog.append("\nSkipped " + f.name + ": empty once processed (a refusal, or all cut: not saved, sent or rendered)");
                ChatFolder.answerEmpty(f.name);
                // Its file, when the run wrote one beside the chats: deleted, nothing left in it.
                for (File d : new File[] {this.runOutDir, this.programFolder()}) {
                    File raw = d == null ? null : new File(d, f.name);
                    if (raw != null && raw.isFile()) raw.delete();
                }
                continue;
            }
            // Its text that went into none of its parts (avatar, action, background): the Not sorted log.
            if (AnswerParts.avatarsOn || AnswerParts.backgroundsOn || AnswerParts.actionsOn || toTables || WordLists.inUse != null) {
                for (String[] u : AnswerParts.unsorted(TextReady.result(TextReady.text(f.bytes), set))) notSorted.add(new String[] {f.name, u[0], u[1]});
            }
            if (preset != null && TextReady.sendGroupOn) {
                try {
                    if (TextReady.sendToGroup(PromptDb.vault(), preset[0], f.name, TextReady.result(TextReady.text(f.bytes), set), preset[1]).startsWith("Sent")) sent++;
                } catch (Exception ignored) {
                    // not sent; the answer is saved all the same
                }
            }
            if (toTables && tableVault != null) {
                String text = TextReady.result(TextReady.text(f.bytes), set);
                String source = ChatFolder.cutName(f.name, given != null || !this.chatRawKept, group);
                try {
                    if (AnswerParts.backgroundTable) {
                        String bg = AnswerParts.part(text, false);
                        boolean added = !bg.trim().isEmpty() && tableVault.addPart(PromptVault.BACKGROUND_PART, source, bg) != null;
                        if (!bg.trim().isEmpty()) tabled[added ? 0 : 1]++;
                        if (AnswerParts.backgroundsOnly && app.pyLog != null) app.pyLog.append("\n" + AnswerParts.backgroundsOnlySaid(answers.indexOf(f) + 1, answers.size(), source, bg, added));
                    }
                    if (AnswerParts.processActions) {
                        String ac = AnswerParts.actionPart(text);
                        if (!ac.trim().isEmpty()) tabled[tableVault.addPart(PromptVault.ACTION_PART, source, ac) != null ? 2 : 3]++;
                    }
                    // Its framing sentences (the shot, the crop, the camera): into the Framing table's Unsorted framings.
                    String fr = AnswerParts.framingPart(text);
                    if (!fr.isEmpty()) {
                        PromptVault.PartRow fRow = tableVault.addPart(PromptVault.FRAMING_PART, source, fr);
                        if (fRow != null) tableVault.groupSogniSection(fRow.id, AvatarGroups.framingGroupFor(fr));
                        tabled[fRow != null ? 4 : 5]++;
                    }
                    // Its camera sentences (where the camera is, how high): into the Camera table, a group by direction and height.
                    String cm = AnswerParts.cameraPart(text);
                    if (!cm.isEmpty()) {
                        PromptVault.PartRow cRow = tableVault.addPart(PromptVault.CAMERA_PART, source, cm);
                        if (cRow != null) tableVault.groupSogniSection(cRow.id, AvatarGroups.cameraGroupFor(cm));
                        tabled[cRow != null ? 6 : 7]++;
                    }
                    // Its pose sentences (she stands, sits, kneels...): into the Pose table, a group by posture.
                    String po = AnswerParts.posePart(text);
                    if (!po.isEmpty()) {
                        PromptVault.PartRow pRow = tableVault.addPart(PromptVault.POSE_PART, source, po);
                        if (pRow != null) tableVault.groupSogniSection(pRow.id, AvatarGroups.poseGroupFor(po));
                        tabled[pRow != null ? 8 : 9]++;
                    }
                } catch (Exception ex) {
                    if (app.pyLog != null) app.pyLog.append("\nBackground and Action tables: could not add " + source + " (" + ex.getMessage() + ")");
                }
            }
            // Process backgrounds only: no answer file; the raw chat the run wrote deleted (the table has what was wanted).
            if (AnswerParts.backgroundsOnly) {
                for (File d : new File[] {this.runOutDir, this.programFolder()}) {
                    File raw = d == null ? null : new File(d, f.name);
                    if (raw != null && raw.isFile()) raw.delete();
                }
                continue;
            }
            // With Output name the raw chat was not written: the answers keep their names (not <name>-trimmed).
            String name = ChatFolder.cutName(f.name, given != null || !this.chatRawKept, group);
            File to = new File(dir, name);
            String stem = name.replaceAll("\\.txt$", "");
            for (int k = 2; to.exists(); k++) to = new File(dir, stem + "-" + k + ".txt");
            try {
                String text = TextReady.result(TextReady.text(f.bytes), set);
                Files.write(to.toPath(), text.getBytes(StandardCharsets.UTF_8));
                n++;
                // Kept for Auto render: the answer renamed with the pictures made from it.
                AnswerNames.saved(f.name, to.getAbsolutePath());
                String[] made = new String[6];
                for (int part = 0; part < 2; part++) {
                    boolean avatar = part == 0;
                    if (avatar ? !AnswerParts.avatarsOn : !AnswerParts.backgroundsOn) continue;
                    String piece = AnswerParts.part(text, avatar);
                    if (piece.trim().isEmpty()) continue;
                    File pf = new File(dir, AnswerParts.fileName(to.getName(), avatar));
                    Files.write(pf.toPath(), piece.getBytes(StandardCharsets.UTF_8));
                    made[part * 2] = pf.getName();
                    made[part * 2 + 1] = pf.getAbsolutePath();
                    // Auto render avatars: rendered in a round of its own when everything else is finished.
                    AnswerParts.forRound(f.name, made[part * 2], made[part * 2 + 1], piece, avatar);
                }
                // Create actions: what she does, her pose and the other people (not rendered).
                if (AnswerParts.actionsOn) {
                    String piece = AnswerParts.actionPart(text);
                    if (!piece.trim().isEmpty()) {
                        File pf = new File(dir, AnswerParts.fileName(to.getName(), "Action"));
                        Files.write(pf.toPath(), piece.getBytes(StandardCharsets.UTF_8));
                        made[4] = pf.getName();
                        made[5] = pf.getAbsolutePath();
                    }
                }
                if (made[0] != null || made[2] != null || made[4] != null) AnswerParts.MADE_FOR.put(f.name, made);
                if (made[0] != null || made[2] != null || made[4] != null) madeParts.add(f.name, to.getName(), to.getAbsolutePath(), made[0], made[1], made[2], made[3], made[4], made[5]);
            } catch (Exception ex) {
                if (app.pyLog != null) app.pyLog.append("\nCould not save " + name + ": " + ex.getMessage());
            }
        }
        } finally {
            if (tableVault != null && tableVault != held) {
                try {
                    tableVault.releaseSaves();
                } catch (Exception ex) {
                    if (app.pyLog != null) app.pyLog.append("\nCould not save the Background and Action tables: " + ex.getMessage());
                }
            }
            if (held != null) {
                try {
                    held.releaseSaves();
                } catch (Exception ex) {
                    if (app.pyLog != null) app.pyLog.append("\nCould not save the sections sent: " + ex.getMessage());
                }
            }
        }
        Logs.unsorted("SogniChat's answers", notSorted);
        if (!notSorted.isEmpty() && app.pyLog != null) {
            java.util.Set<String> names = new java.util.LinkedHashSet<String>();
            for (String[] r : notSorted) names.add(r[0]);
            app.pyLog.append("\nNot sorted: text of " + names.size() + " answers went into none of their parts (File > Logs > " + Logs.UNSORTED + ")");
        }
        String tableNote = !toTables ? "" : (AnswerParts.backgroundTable ? "; Background table: " + tabled[0] + " added" + (tabled[1] > 0 ? " (" + tabled[1] + " there already)" : "") : "")
            + (AnswerParts.processActions ? "; Action table: " + tabled[2] + " added" + (tabled[3] > 0 ? " (" + tabled[3] + " there already)" : "") : "")
            + (tabled[4] + tabled[5] > 0 ? "; Framing table: " + tabled[4] + " added" + (tabled[5] > 0 ? " (" + tabled[5] + " there already)" : "") : "")
            + (tabled[6] + tabled[7] > 0 ? "; Camera table: " + tabled[6] + " added" + (tabled[7] > 0 ? " (" + tabled[7] + " there already)" : "") : "")
            + (tabled[8] + tabled[9] > 0 ? "; Pose table: " + tabled[8] + " added" + (tabled[9] > 0 ? " (" + tabled[9] + " there already)" : "") : "");
        answersSaid = AnswerParts.backgroundsOnly ? "Process backgrounds only: " + answers.size() + (answers.size() == 1 ? " answer" : " answers") + " processed, no files written" + ChatFolder.emptyNote(empty) + tableNote
            : ChatFolder.saved(n, dir.getPath(), set) + ChatFolder.sentNote(sent, preset) + ChatFolder.emptyNote(empty) + tableNote;
        if (!madeParts.isEmpty()) {
            madeParts.log(dir.getPath());
            answersSaid += "; avatars and backgrounds written: " + madeParts.count() + " (File > Logs, Batches)";
        }
        if (app.pyLog != null) app.pyLog.append("\n" + answersSaid);
        app.setNow(answersSaid);
    }

    /** The tests: Document ready's buttons pressed in turn (0 Copy, 1 Save, 2 Send as prompt, 3 Close), the panel shown last,
     *  Save's file (else one picked) and the program whose Params Send as prompt opened. */
    static java.util.Deque<Integer> textReadyAnswers;
    static JPanel lastTextReady;
    static File textSaveTo;
    static volatile String openedAfterSend;

    /** Save: the text as shown (trimmed) into a file picked, its name suggested (answer-trimmed.txt). */
    void saveText(String name, String text) {
        if (text.trim().isEmpty()) {
            this.clipSay("No text to save");
            return;
        }
        File to = textSaveTo;
        if (to == null) {
            javax.swing.JFileChooser ch = new javax.swing.JFileChooser();
            ch.setSelectedFile(new File(System.getProperty("user.home", "."), name));
            if (ch.showSaveDialog(app) != javax.swing.JFileChooser.APPROVE_OPTION) return;
            to = ch.getSelectedFile();
        }
        try {
            Files.write(to.toPath(), text.getBytes(StandardCharsets.UTF_8));
            this.clipSay("Saved the text into " + to.getName());
        } catch (Exception ex) {
            this.clipSay("Could not save the text: " + ex.getMessage());
        }
    }

    /**
     * Document ready (TextReady): the text a run wrote, cut at a delimiter (Cut after, Cut before or No
     * cut; remembered for the program), with Copy, Send as prompt (into a Sogni program's Params) and Close.
     */
    void offerText(String program, String fileName, String whole) {
        this.offerText(program, fileName, whole, null);
    }

    /** The tests: Send to group's program and group (else asked); the group it used last (%g); what the output folder save said. */
    static String groupProgram, groupName;
    static volatile String sentGroup, answerSaid = "";

    /** As above; `outputDir` (--output_dir): the answer as shown saved there when Document ready closes (%g: the group sent to). */
    void offerText(String program, String fileName, String whole, String outputDir) {
        this.offerText(program, fileName, whole, outputDir, null);
    }

    /** As above; `preset` (Send to program and group): a button sends the text there with one click. */
    void offerText(String program, String fileName, String whole, String outputDir, String[] preset) {
        this.offerText(program, fileName, whole, outputDir, preset, null);
    }

    /** As above; `autoTarget` (Auto render): the text as shown rendered by that program once Document ready closes. */
    void offerText(String program, String fileName, String whole, String outputDir, String[] given, String autoTarget) {
        // The preset group's % codes filled in once (Uudet%n: the next number not used yet).
        String[] preset = given;
        try {
            preset = TextReady.resolved(PromptDb.vault(), given);
        } catch (Exception ignored) {
            // as given
        }
        final String[] group = {null};
        try {
            this.offerTextLoop(program, fileName, whole, group, preset);
        } finally {
            if (outputDir != null) {
                answerSaid = this.saveInto(outputDir, fileName, lastTextReadyText, group[0]);
                if (app.pyLog != null) app.pyLog.append("\n" + answerSaid);
                app.setNow(answerSaid);
            }
            if (autoTarget != null) {
                java.util.List<String[]> one = new java.util.ArrayList<String[]>();
                one.add(new String[] {fileName, lastTextReadyText});
                this.startAutoRender(autoTarget, one);
                // Its pictures' Back: this Document ready again.
                this.readyBackToText(autoTarget, program, fileName, whole, given, lastTextReadyText);
            }
        }
    }

    /** Auto render of an input folder's answers: each cut as Document ready would (its delimiter and text after). */
    void autoRender(String target, String chat, java.util.List<PythonRun.FileOut> files) {
        String[] set = TextReady.setting(PromptDb.dir(), chat);
        java.util.List<String[]> answers = new java.util.ArrayList<String[]>();
        for (PythonRun.FileOut f : files) {
            if (!f.name.toLowerCase().endsWith(".txt")) continue;
            String r = TextReady.result(TextReady.text(f.bytes), set);
            // (Empty once processed: not rendered.)
            if (!r.trim().isEmpty()) answers.add(new String[] {f.name, r});
        }
        this.startAutoRender(target, answers);
    }

    /** What Auto render did last (the tests). */
    static volatile String autoRenderSaid = "";

    /** Input folder and group both: the tests' answer (else asked); what runs after the group's batch. */
    static Integer inputChoice;
    Runnable afterBatch;

    /** What Chain did last (the tests). */
    static volatile String chainSaid = "";

    /** A run's saved pictures for a chain, with the run's prompt; a run without one, its prompt alone. */
    static java.util.List<Chain.Item> chainItems(java.util.List<File> pictures, java.util.List<String> argv) {
        java.util.List<Chain.Item> out = new java.util.ArrayList<Chain.Item>();
        String prompt = Chain.promptOf(argv);
        for (File f : pictures) if (f.isFile()) out.add(new Chain.Item(f.getName(), prompt, f.getAbsolutePath()));
        if (out.isEmpty() && prompt.length() > 0) out.add(new Chain.Item("prompt", prompt, null));
        return out;
    }

    /** Chain: `from`'s pictures (or prompts) run by the program its Params chain to, one run each as a batch. */
    void startChain(String from, java.util.List<Chain.Item> items) {
        String fromSaved = this.loadParams(from);
        String target = Chain.target(from, fromSaved);
        if (target == null || items.isEmpty()) return;
        if (BatchQueue.current() != null) {
            chainSaid = "A batch is running: Chain left out";
            this.testNote(chainSaid);
            return;
        }
        String text = programTextOf(target);
        if (text == null) {
            chainSaid = "Chain: " + target + " not found";
            this.testNote(chainSaid);
            return;
        }
        BatchQueue q = Chain.start(from, target, ProgramParams.parse(text), this.loadParams(target), items, Chain.batchPrompt(fromSaved));
        if (q == null) {
            chainSaid = "Chain: nothing for " + SogniSections.app(target) + " (no " + (Chain.takesPicture(target) ? "pictures" : "prompt") + ")";
            this.testNote(chainSaid);
            return;
        }
        chainSaid = "Chain: " + q.runs.size() + " run" + (q.runs.size() == 1 ? "" : "s") + " of " + SogniSections.app(target);
        this.testNote(chainSaid);
        // Their Back: the program that chained them.
        this.readyBackToProgram(target, from);
        this.batchNext(q);
    }

    /** Auto render: the answers rendered by `target` with its Params (the answer its prompt), one run each as a batch. */
    /** Auto render avatars: each avatar text rendered by `target` in a round of its own (after everything else), its pictures <answer>_Avatar_img<the avatar's number>. */
    void startAvatarRound(String target) {
        if (BatchQueue.current() != null) return;
        String text = programTextOf(target);
        if (text == null) return;
        BatchQueue q = AutoRender.startAvatars(target, ProgramParams.parse(text), this.loadParams(target));
        if (q == null) return;
        this.readyBackToProgram(target, "SogniChat.java");
        avatarRoundSaid = "Auto render avatars: " + q.runs.size() + " run" + (q.runs.size() == 1 ? "" : "s") + " of " + SogniSections.app(target) + " (pictures named <answer>_Avatar_img<n> or <answer>_Background_img<n>, as their text)";
        this.testNote(avatarRoundSaid);
        this.batchNext(q);
    }

    /** What Clean up, Remove people or Render said last (the tests). */
    static volatile String cleanUpSaid;

    /** Clean up skin (`people` false) or Remove people: SogniPedit run once on the picture; Picture ready shows what it made. */
    void cleanUp(File pic, boolean people) {
        String target = "SogniPedit.java";
        if (BatchQueue.current() != null) {
            cleanUpSaid = "A batch is running: " + (people ? "Remove people" : "Clean up") + " waits until it is over";
            app.setNow(cleanUpSaid);
            return;
        }
        String text = programTextOf(target);
        if (text == null) {
            cleanUpSaid = (people ? "Remove people: " : "Clean up: ") + target + " not found";
            app.setNow(cleanUpSaid);
            return;
        }
        BatchQueue q = AutoRender.startCleanUp(target, ProgramParams.parse(text), this.loadParams(target), pic.getAbsolutePath(), pic.getName(), people);
        if (q == null) {
            cleanUpSaid = (people ? "Remove people" : "Clean up") + ": SogniPedit takes no picture here";
            app.setNow(cleanUpSaid);
            return;
        }
        cleanUpSaid = (people ? "Removing people from " : "Cleaning up ") + pic.getName() + " with SogniPedit\u2026 (Picture ready shows it when it is made)";
        app.setNow(cleanUpSaid);
        this.testNote(cleanUpSaid);
        this.batchNext(q);
    }

    /** Render (an avatar text's Text preview): the text rendered once by SogniPadd as the avatar round renders it. */
    void testRender(String name, String text) {
        testRender(name, text, "SogniPadd.java");
    }

    /** As above with another program: a film script's Render runs SogniTextVideo on it. */
    void testRender(String name, String text, String target) {
        testRender(name, text, target, null, null);
    }

    /** As above with one row set for this run (a film script's Render: SogniTextVideo's --duration). */
    void testRender(String name, String text, String target, String token, String value) {
        if (text == null || text.trim().isEmpty()) {
            cleanUpSaid = "Nothing to render: the text is empty";
            app.setNow(cleanUpSaid);
            return;
        }
        if (BatchQueue.current() != null) {
            cleanUpSaid = "A batch is running: Render waits until it is over";
            app.setNow(cleanUpSaid);
            return;
        }
        String program = programTextOf(target);
        if (program == null) {
            cleanUpSaid = "Render: " + target + " not found";
            app.setNow(cleanUpSaid);
            return;
        }
        java.util.List<ProgramParams.Param> tps = ProgramParams.parse(program);
        String saved = this.loadParams(target);
        if (token != null && value != null) saved = AutoRender.withValue(tps, saved, token, value);
        BatchQueue q = AutoRender.startTest(target, tps, saved, name == null ? "Avatar" : name, text);
        if (q == null) return;
        cleanUpSaid = "Rendering " + (name == null ? "the avatar text" : name) + " with " + SogniSections.app(target) + "\u2026 (" + ("SogniPadd.java".equals(target) ? "Picture ready shows it when it is made" : "its Output says when it is made") + ")";
        app.setNow(cleanUpSaid);
        this.testNote(cleanUpSaid);
        this.batchNext(q);
    }

    /** The avatar round's line said last (the tests). */
    static volatile String avatarRoundSaid;

    /** What Chaining did last (the scenarios). */
    static volatile String chainingSaid = "";

    /** The chain Avatar_Randomizer's Params picked (Use chain), or null. */
    Chains.Chain randomChain() {
        return Chains.picked(this.loadParams("Avatar_Randomizer.java"));
    }

    /** Whether a batch's pictures are kept for a chain. */
    boolean collectsForChain(BatchQueue q) {
        if (q.chainName != null) return true;
        if (q.kind != null && q.kind.startsWith(AutoRender.RANDOM_KIND)) return this.randomChain() != null;
        return !q.silent && !q.chained && Chains.picked(this.loadParams(q.program)) != null;
    }

    /** A batch over (not stopped): a chain's step → its next step; else the chain its program (or Avatar_Randomizer) picked. */
    void afterChain(BatchQueue q) {
        final java.util.List<String> pics = new java.util.ArrayList<String>(q.pictures);
        final BatchLog.Entry log = q.log;
        if (q.chainName != null && q.chatPics != null) {
            // SogniChat_Chain: its answers to the next step, each with its picture(s).
            final Chains.Chain c = Chains.get(q.chainName);
            final int next = q.chainStep + 1;
            final java.util.Map<String, String> answers = new java.util.LinkedHashMap<String, String>();
            final java.util.List<String> withAnswers = new java.util.ArrayList<String>();
            for (java.util.Map.Entry<Integer, String> a : q.chatAnswers.entrySet()) {
                if (a.getKey() >= q.chatPics.size()) continue;
                for (String p : q.chatPics.get(a.getKey())) {
                    answers.put(new File(p).getName(), a.getValue());
                    withAnswers.add(p);
                }
            }
            // Group by word list (SogniChat's): the answers into the Send to program's groups of their words.
            if (!q.chatRaw && q.chatWordList != null && !q.chatWordList.isEmpty() && !q.chatAnswers.isEmpty()) {
                java.util.List<String[]> named = new java.util.ArrayList<String[]>();
                for (java.util.Map.Entry<Integer, String> a : q.chatAnswers.entrySet()) {
                    if (a.getKey() >= q.chatPics.size() || q.chatPics.get(a.getKey()).isEmpty()) continue;
                    named.add(new String[] {new File(q.chatPics.get(a.getKey()).get(0)).getName().replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + ".txt", a.getValue()});
                }
                String to = SogniSections.app(q.chatSendTo == null || q.chatSendTo.isEmpty() ? "SogniPadd.java" : q.chatSendTo.endsWith(".java") ? q.chatSendTo : q.chatSendTo + ".java");
                try {
                    chainGroupSaid = Chains.groupAnswers(PromptDb.vault(), to, q.chatWordList, named);
                } catch (Exception ex) {
                    chainGroupSaid = "SogniChat_Chain: could not put the answers into the groups (" + ex.getMessage() + ")";
                }
                if (chainGroupSaid != null) {
                    this.testNote(chainGroupSaid);
                    if (log != null) log.addAfter(chainGroupSaid);
                }
            }
            if (c != null && next < c.steps.size() && !withAnswers.isEmpty()) SwingUtilities.invokeLater(() -> {
                this.stepAnswers = answers;
                this.startChainStep(c, next, withAnswers, log);
            });
            else {
                chainingSaid = Chains.TITLE + " \"" + q.chainName + "\": done (" + (q.chainStep + 1) + " of " + (c == null ? "?" : String.valueOf(c.steps.size())) + " steps, " + q.chatAnswers.size() + (q.chatAnswers.size() == 1 ? " answer" : " answers") + " made last)";
                this.testNote(chainingSaid);
                if (log != null) log.addAfter(chainingSaid);
            }
            return;
        }
        if (q.chainName != null && q.passPics != null) pics.clear();
        if (q.chainName != null && q.passPics != null) pics.addAll(q.passPics);
        if (q.chainName != null) {
            final Chains.Chain c = Chains.get(q.chainName);
            final int next = q.chainStep + 1;
            if (c != null && next < c.steps.size() && !pics.isEmpty()) SwingUtilities.invokeLater(() -> this.startChainStep(c, next, pics, log));
            else {
                chainingSaid = Chains.TITLE + " \"" + q.chainName + "\": done (" + (q.chainStep + 1) + " of " + (c == null ? "?" : String.valueOf(c.steps.size())) + " steps, " + pics.size() + (pics.size() == 1 ? " picture" : " pictures") + " made last)";
                this.testNote(chainingSaid);
                if (log != null) log.addAfter(chainingSaid);
            }
            return;
        }
        if (pics.isEmpty()) return;
        final Chains.Chain own = q.kind != null && q.kind.startsWith(AutoRender.RANDOM_KIND) ? this.randomChain() : q.silent || q.chained ? null : Chains.picked(this.loadParams(q.program));
        if (own != null) SwingUtilities.invokeLater(() -> this.startChainStep(own, 0, pics, log));
    }

    /** A chain's step: its program on the pictures (as its Params are), one run each; its pictures go on to the next step. */
    void startChainStep(Chains.Chain c, int step, java.util.List<String> pics, BatchLog.Entry log) {
        if (step >= c.steps.size() || pics.isEmpty()) return;
        if (BatchQueue.current() != null) {
            javax.swing.Timer t = new javax.swing.Timer(10000, e -> this.startChainStep(c, step, pics, log));
            t.setRepeats(false);
            t.start();
            return;
        }
        // SogniChat_Chain before it: each picture's answer, its prompt here (taken once).
        java.util.Map<String, String> answerOf = this.stepAnswers;
        this.stepAnswers = null;
        String target = c.steps.get(step);
        if (Chains.CHAT_STEP.equals(target)) {
            this.startChatChainStep(c, step, pics, log);
            return;
        }
        // SogniPedit_Random_Chain: SogniPedit on each picture (and its _alt twin), each with a random outfit for its prompt.
        if (RandomOutfit.STEP.equals(target)) {
            // SogniPedit_Random_Chain's own Params: its prompt, outfit groups and colours.
            String rText = this.loadParams(RandomOutfit.STEP);
            java.util.List<String> rOwn = JavaRun.split(rText == null ? "" : rText);
            String ownGroups = ChatFolder.arg(rOwn, "--outfit_groups");
            boolean colors = !rOwn.contains("--no_colors");
            java.util.List<String> names;
            try {
                names = RandomOutfit.groupNames(PromptDb.vault(), ownGroups != null && !ownGroups.trim().isEmpty() ? ownGroups
                    : ChatFolder.arg(JavaRun.split(this.loadParams("SogniPedit.java") == null ? "" : this.loadParams("SogniPedit.java")), RandomOutfit.GROUPS));
            } catch (Exception ex) {
                names = new java.util.ArrayList<String>();
            }
            String lead = ChainingWindow.prompt(c.name, step);
            if (lead == null || lead.trim().isEmpty()) lead = ChatFolder.arg(rOwn, "--prompt");
            answerOf = new java.util.LinkedHashMap<String, String>();
            java.util.Random r = new java.util.Random();
            for (java.util.List<String> g : Chains.pairs(pics)) {
                String p = RandomOutfit.withLead(lead, RandomOutfit.prompt(names, r, colors));
                for (String f : g) answerOf.put(new File(f).getName(), p);
            }
            randomOutfitSaid = answerOf.isEmpty() ? null : answerOf.values().iterator().next();
            target = "SogniPedit.java";
        }
        String program = programTextOf(target);
        // Avatar_Thumbs: once on all the pictures, the same pictures to the next step.
        if (program != null && Chains.passesOn(target)) {
            this.startPassStep(c, step, pics, log, target, program);
            return;
        }
        java.util.List<Object[]> all = new java.util.ArrayList<Object[]>();
        for (String p : pics) all.add(new Object[] {new File(p).getName().replaceFirst("^\\d{6,}-", ""), p, log});
        // The step's own prompt (Configure in the Chaining window).
        String stepPrompt = ChainingWindow.prompt(c.name, step);
        BatchQueue q = program == null ? null : Chains.startStep(c, step, ProgramParams.parse(program), this.loadParams(target), all, PyJavHints.status(target, program, null), stepPrompt, null, false, null, null, false, false);
        if (q != null && answerOf != null) {
            // Each run's prompt: SogniChat_Chain's answer for its picture.
            java.util.List<ProgramParams.Param> tps = ProgramParams.parse(program);
            for (int i = 0; i < q.params.size() && i < q.sentPictures.size(); i++) {
                String an = answerOf.get(new File(q.sentPictures.get(i)).getName());
                if (an != null) q.params.set(i, Chains.withPrompt(tps, q.params.get(i), an));
            }
        }
        // A program of a prompt only (SogniPadd) after SogniChat_Chain: one run for each answer, the answer its prompt.
        if (q == null && answerOf != null && program != null) {
            java.util.List<ProgramParams.Param> tps = ProgramParams.parse(program);
            String saved = this.loadParams(target);
            java.util.List<String> params = new java.util.ArrayList<String>(), labels = new java.util.ArrayList<String>();
            java.util.Set<String> seen = new java.util.LinkedHashSet<String>();
            for (java.util.Map.Entry<String, String> e : answerOf.entrySet()) {
                if (!seen.add(e.getValue())) continue;
                params.add(Chains.withPrompt(tps, saved, e.getValue()));
                labels.add(e.getKey());
            }
            q = BatchQueue.files(target, tps, params, labels, labels, null);
            if (q != null) {
                q.kind = "chain: " + c.name;
                q.chainName = c.name;
                q.chainStep = step;
                q.noShow = true;
            }
        }
        if (q == null) {
            chainingSaid = Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " (" + SogniSections.app(target) + ") passed over: "
                + (program == null ? (Chains.CHAT_STEP.equals(target) || Chains.passesOn(target) ? "not on the desktop yet" : "its source was not found") : "it takes none of these files");
            this.testNote(chainingSaid);
            if (log != null) log.addAfter(chainingSaid);
            if (step + 1 < c.steps.size()) this.startChainStep(c, step + 1, pics, log);
            return;
        }
        q.alsoLog = log;
        q.collect = true;
        chainingSaid = Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " of " + c.steps.size() + ", " + SogniSections.app(target) + " on " + pics.size() + (pics.size() == 1 ? " picture" : " pictures");
        this.testNote(chainingSaid);
        this.batchNext(q);
    }

    /** SogniChat_Chain's answers for the next step, by its pictures' names (taken by startChainStep). */
    java.util.Map<String, String> stepAnswers;
    /** What SogniChat_Chain's word list groups said last; SogniPedit_Random_Chain's first prompt last (the scenarios). */
    static volatile String chainGroupSaid, randomOutfitSaid;

    /** A step that passes its pictures on (Avatar_Thumbs): its program once on a list of all of them; the next step gets the same pictures. */
    void startPassStep(Chains.Chain c, int step, java.util.List<String> pics, BatchLog.Entry log, String target, String program) {
        File list = new File(new File(new File(System.getProperty("user.home", "."), ".pulsekit"), "chain-lists"), "step-" + System.currentTimeMillis() + ".txt");
        try {
            list.getParentFile().mkdirs();
            Files.write(list.toPath(), (String.join("\n", pics) + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            chainingSaid = Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " (" + SogniSections.app(target) + ") passed over: its list could not be written";
            this.testNote(chainingSaid);
            if (step + 1 < c.steps.size()) this.startChainStep(c, step + 1, pics, log);
            return;
        }
        java.util.List<ProgramParams.Param> ps = ProgramParams.parse(program);
        String label = pics.size() + (pics.size() == 1 ? " picture" : " pictures");
        BatchQueue q = BatchQueue.files(target, ps, java.util.Collections.singletonList(Chains.listParams(ps, this.loadParams(target), list.getAbsolutePath())),
            java.util.Collections.singletonList(label), java.util.Collections.singletonList(label), null);
        if (q == null) return;
        q.passPics = new java.util.ArrayList<String>(pics);
        q.kind = "chain: " + c.name;
        q.chainName = c.name;
        q.chainStep = step;
        q.silent = true;
        q.noShow = true;
        q.alsoLog = log;
        chainingSaid = Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " of " + c.steps.size() + ", " + SogniSections.app(target) + " on " + label + " (the same pictures go on to the next step)";
        this.testNote(chainingSaid);
        this.batchNext(q);
    }

    /** SogniChat_Chain: SogniChat asked about the pictures (a picture and its "_alt" twin in one question); each answer kept for the next step. */
    void startChatChainStep(Chains.Chain c, int step, java.util.List<String> pics, BatchLog.Entry log) {
        String chat = programTextOf("SogniChat.java");
        if (chat == null) {
            chainingSaid = Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " (SogniChat_Chain) passed over: SogniChat's source was not found";
            this.testNote(chainingSaid);
            if (log != null) log.addAfter(chainingSaid);
            return;
        }
        String stepPrompt = ChainingWindow.prompt(c.name, step);
        java.util.List<String> saved = JavaRun.split(this.loadParams("SogniChat.java") == null ? "" : this.loadParams("SogniChat.java"));
        // SogniChat_Chain's own Params (its prompt, model, Exclude words, groups); empty ones: SogniChat's.
        String ownText = this.loadParams(Chains.CHAT_STEP);
        java.util.List<String> own = JavaRun.split(ownText == null ? "" : ownText);
        String ownPrompt = ChatFolder.arg(own, "--prompt"), ownModel = ChatFolder.arg(own, "--model");
        String prompt = stepPrompt != null && !stepPrompt.trim().isEmpty() ? stepPrompt : ownPrompt != null && !ownPrompt.trim().isEmpty() ? ownPrompt : ChatFolder.arg(saved, "--prompt");
        String model = ownModel != null && !ownModel.trim().isEmpty() ? ownModel : ChatFolder.arg(saved, "--model");
        boolean noFilter = saved.contains("--no_filter");
        java.util.List<java.util.List<String>> groups = Chains.pairs(pics);
        java.util.List<String> params = new java.util.ArrayList<String>(), labels = new java.util.ArrayList<String>();
        for (java.util.List<String> g : groups) {
            params.add(Chains.chatParams(prompt, model, noFilter, g));
            StringBuilder l = new StringBuilder();
            for (String f : g) l.append(l.length() == 0 ? "" : " + ").append(new File(f).getName());
            labels.add(l.toString());
        }
        BatchQueue q = BatchQueue.files("SogniChat.java", ProgramParams.parse(chat), params, labels, labels, null);
        if (q == null) return;
        q.chatPics = groups;
        // SogniChat's Params: its answers as they are, or cleaned and into the Send to program's groups of the word list's words.
        // (Exclude words: ticked unless its Params were saved without it.)
        q.chatRaw = ownText != null && !own.contains("--exclude_words");
        q.chatWordList = own.contains("--to_groups") ? ChatFolder.arg(own, "--word_list") : null;
        q.chatSendTo = ChatFolder.arg(own, "--to_program");
        q.kind = "chain: " + c.name;
        q.chainName = c.name;
        q.chainStep = step;
        q.silent = true;
        q.noShow = true;
        q.alsoLog = log;
        chainingSaid = Chains.TITLE + " \"" + c.name + "\": step " + (step + 1) + " of " + c.steps.size() + ", SogniChat_Chain on " + pics.size() + (pics.size() == 1 ? " file" : " files") + " (" + groups.size() + (groups.size() == 1 ? " question" : " questions") + ")";
        this.testNote(chainingSaid);
        this.batchNext(q);
    }

    /** What Avatar_Randomizer's after-run did last (the tests). */
    static volatile String randomRenderSaid = "", avatarDbSaid = "";
    /** Avatar_Randomizer's Sogni writes them: {its requests' folder, how many} for the SogniChat run started next; what it said last. */
    Object[] sogniWrites;
    /** Sogni writes them: Avatar_Randomizer's arguments, kept for the SogniChat run that asks its requests. */
    java.util.List<String> sogniWroteArgv;
    java.util.Map<String, String[]> sogniWroteAfters;
    File sogniWroteDir;
    int sogniWroteAsked;
    /** Sogni writes them: 1 once its answers of no use were asked again; the good answers kept from the first run meanwhile. */
    int sogniWroteRound;
    java.util.List<JavaRun.FileOut> sogniWroteKept;

    /** The first SogniChat run back: the requests whose answer is of no use asked once more in a run of their own. True when asked again. */
    boolean sogniAskAgain(PythonRun.Result result, String name) {
        if (this.sogniWroteRound >= 1 || this.sogniWroteDir == null) return false;
        java.util.List<JavaRun.FileOut> all = new java.util.ArrayList<JavaRun.FileOut>();
        if (result.files != null) for (PythonRun.FileOut f : result.files) if (f != null) all.add(new JavaRun.FileOut(f.name, f.bytes));
        java.util.List<JavaRun.FileOut> answers = ChatFolder.answers(all);
        java.util.List<String> again = SogniWrites.unusable(answers, TextReady.setting(PromptDb.dir(), name), this.sogniWroteAfters);
        if (again.isEmpty()) return false;
        File dir2 = SogniWrites.folder(new File(System.getProperty("user.home"), ".pulsekit"));
        int n2 = SogniWrites.copyRequests(this.sogniWroteDir, dir2, again);
        if (n2 == 0) return false;
        final Object[] w = {dir2, Integer.valueOf(n2), new java.util.ArrayList<String>(this.sogniWroteArgv), this.sogniWroteAfters, Integer.valueOf(1),
            SogniWrites.without(answers, again), Integer.valueOf(this.sogniWroteAsked)};
        this.sogniWroteArgv = null;
        this.testNote(SogniWrites.askedAgainSaid(n2));
        javax.swing.SwingUtilities.invokeLater(() -> {
            app.programMenus.selectListedProgram("Java", "SogniChat.java");
            this.sogniWrites = w;
            this.runPython();
        });
        return true;
    }
    static volatile String sogniWritesSaid;
    /** Avatar_Randomizer's Stop at usage, for the render it starts. */
    int nextUsageStop;

    /**
     * After Avatar_Randomizer: its avatars (its files, else those it put in a group) into the Avatar editor's database (Avatar db),
     * and rendered by its render program (Auto render), each picture named Random_Avatar_<date>_<n>_img.
     */
    void afterRandomizer(java.util.List<String> argv, PythonRun.Result result, String verdict, boolean inBatch) {
        // Sogni writes them: its requests asked by SogniChat in one run (its Params), the answers sorted as its are.
        if (result != null && result.code == 0 && argv != null && argv.contains(SogniWrites.TOKEN) && !inBatch) {
            java.util.List<JavaRun.FileOut> all = new java.util.ArrayList<JavaRun.FileOut>();
            if (result.files != null) for (PythonRun.FileOut f : result.files) if (f != null) all.add(new JavaRun.FileOut(f.name, f.bytes));
            java.util.List<JavaRun.FileOut> requests = SogniWrites.requests(all);
            if (!requests.isEmpty()) {
                File dir = SogniWrites.folder(new File(System.getProperty("user.home"), ".pulsekit"));
                int n = SogniWrites.write(requests, dir, SogniWrites.avoidLine(TextReady.setting(PromptDb.dir(), "SogniChat.java")));
                sogniWritesSaid = SogniWrites.said(n);
                this.testNote(sogniWritesSaid);
                final Object[] w = {dir, Integer.valueOf(n), new java.util.ArrayList<String>(argv), SogniWrites.afters(all)};
                javax.swing.SwingUtilities.invokeLater(() -> {
                    app.programMenus.selectListedProgram("Java", "SogniChat.java");
                    this.sogniWrites = w;
                    this.runPython();
                });
            }
            return;
        }
        java.util.List<String[]> randoms = AvatarGroups.takeMade();
        java.util.List<String[]> files = new java.util.ArrayList<String[]>();
        if (result != null && result.files != null) for (PythonRun.FileOut f : result.files)
            if (f != null && f.name != null && f.name.startsWith("Random_Avatar") && f.name.endsWith(".txt") && f.bytes != null) files.add(new String[] {f.name, new String(f.bytes, StandardCharsets.UTF_8)});
        if (!files.isEmpty()) randoms = files;
        boolean ok = result != null && result.code == 0 || verdict != null && verdict.startsWith("Stopped");
        if (!ok || argv == null || randoms.isEmpty()) return;
        if (argv.contains(AvatarDb.TO_DB)) {
            int added = 0;
            for (String[] r : randoms) {
                try {
                    AvatarDb.addRandom(r[0], r[1]);
                    added++;
                } catch (Exception ex) {
                    this.testNote("Avatar db: " + r[0] + " not added (" + ex.getMessage() + ")");
                }
            }
            avatarDbSaid = "Avatar db: " + added + " avatar" + (added == 1 ? "" : "s") + " added to the Avatar editor's database" + (argv.contains("--auto_render") ? " (their pictures' thumbnails as they are rendered)" : "");
            this.testNote(avatarDbSaid);
        }
        if (argv.contains("--auto_render") && !inBatch) {
            this.nextUsageStop = SogniUsage.stopLimit(" " + String.join(" ", argv));
            this.renderRandoms(randoms, ChatFolder.arg(argv, "--render_program"), ChatFolder.arg(argv, "--image_outdir"));
        }
    }

    /** Avatar_Randomizer's Auto render: each avatar as the render program's prompt, one run each, its Params put back after. */
    void renderRandoms(java.util.List<String[]> avatars, String renderer, String imageDir) {
        String target = renderer == null || renderer.trim().isEmpty() ? "SogniPadd.java" : renderer.trim();
        if (!target.toLowerCase().matches(".+\\.(java|py|jar)$")) target = target + ".java";
        if (BatchQueue.current() != null) {
            randomRenderSaid = "Avatar_Randomizer: Auto render left out (a batch is running)";
            this.testNote(randomRenderSaid);
            return;
        }
        String text = programTextOf(target);
        if (text == null) {
            randomRenderSaid = "Avatar_Randomizer: Auto render left out (" + target + " not found)";
            this.testNote(randomRenderSaid);
            return;
        }
        java.util.List<String[]> answers = new java.util.ArrayList<String[]>();
        for (String[] a : avatars) answers.add(new String[] {a[0], a[1], a[0].replaceAll("\\.txt$", "") + "_img", "avatar"});
        BatchQueue q = AutoRender.start(target, ProgramParams.parse(text), this.loadParams(target), answers, true);
        if (q == null) {
            randomRenderSaid = "Avatar_Randomizer: Auto render left out (" + SogniSections.app(target) + " has no prompt row)";
            this.testNote(randomRenderSaid);
            return;
        }
        q.chatAuto = false;
        q.kind = AutoRender.RANDOM_KIND;
        q.usageStop = this.nextUsageStop;
        this.nextUsageStop = 0;
        q.notes.clear();
        q.notes.add("Avatar_Randomizer's Auto render: each avatar as " + SogniSections.app(target) + "'s prompt; its Params put back after");
        if (imageDir != null && !imageDir.trim().isEmpty()) {
            q.outDirs.clear();
            for (int i = 0; i < q.runs.size(); i++) q.outDirs.add(imageDir.trim());
        }
        randomRenderSaid = "Avatar_Randomizer: rendering " + q.runs.size() + " avatar" + (q.runs.size() == 1 ? "" : "s") + " with " + SogniSections.app(target) + " (pictures named Random_Avatar_<date>_<n>_img)";
        this.testNote(randomRenderSaid);
        this.batchNext(q);
    }

    /** A picture's thumbnail as JPEG (at most `max` pixels on its long side), or null (Avatar db's thumbnails). */
    static byte[] thumbJpeg(String path) {
        try {
            java.awt.image.BufferedImage in = javax.imageio.ImageIO.read(new File(path));
            if (in == null) return null;
            int max = 256, w = in.getWidth(), h = in.getHeight();
            double k = Math.min(1.0, max / (double) Math.max(w, h));
            int tw = Math.max(1, (int) Math.round(w * k)), th = Math.max(1, (int) Math.round(h * k));
            java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(tw, th, java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = out.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(in, 0, 0, tw, th, null);
            g.dispose();
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(out, "jpg", b);
            return b.toByteArray();
        } catch (Exception ex) {
            return null;
        }
    }

    void startAutoRender(String target, java.util.List<String[]> answers) {
        if (BatchQueue.current() != null) {
            autoRenderSaid = "A batch is running: Auto render left out";
            this.testNote(autoRenderSaid);
            return;
        }
        String text = programTextOf(target);
        if (text == null) {
            autoRenderSaid = "Auto render: " + target + " not found";
            this.testNote(autoRenderSaid);
            return;
        }
        BatchQueue q = AutoRender.start(target, ProgramParams.parse(text), this.loadParams(target), answers);
        if (q == null) {
            if (AnswerParts.roundWaiting()) this.startAvatarRound(target);
            return;
        }
        // Its pictures' Back: SogniChat's page (Document ready, when it chained them, sets itself after this).
        this.readyBackToProgram(target, "SogniChat.java");
        autoRenderSaid = "Auto render: " + q.runs.size() + " run" + (q.runs.size() == 1 ? "" : "s") + " of " + SogniSections.app(target);
        this.testNote(autoRenderSaid);
        this.batchNext(q);
    }

    /** The text Document ready showed last (as edited), for the output folder's save. */
    static volatile String lastTextReadyText = "";

    /** The answer saved into the output folder (its codes filled in, %g the group sent to) under its chat's name (a number after it when taken). */
    String saveInto(String given, String fileName, String text, String group) {
        File dir = ProgramFolder.outdir(TextReady.outDir(given, group), this.programFolder());
        dir.mkdirs();
        String name = ChatFolder.cutName(fileName, true, group);
        File to = new File(dir, name);
        String stem = name.replaceAll("\\.txt$", "");
        for (int k = 2; to.exists(); k++) to = new File(dir, stem + "-" + k + ".txt");
        try {
            Files.write(to.toPath(), text.getBytes(StandardCharsets.UTF_8));
            return "Answer saved: " + to.getPath();
        } catch (Exception ex) {
            return "Could not save the answer into " + dir + ": " + ex.getMessage();
        }
    }

    /** Send to group: a Sogni program, then one of its groups; the text added there as a section. The group, or null. */
    String sendToGroup(String fileName, String text) {
        if (text.trim().isEmpty()) {
            this.clipSay("No text to send");
            return null;
        }
        java.util.List<String> apps = new java.util.ArrayList<String>();
        for (String p : TextReady.targets(PyJav::programTextOf)) apps.add(SogniSections.app(p));
        if (apps.isEmpty()) {
            this.clipSay("No Sogni program takes a prompt");
            return null;
        }
        try {
            String a = groupProgram;
            if (a == null) {
                Object got = JOptionPane.showInputDialog(app, TextReady.SEND_GROUP_PROGRAM, TextReady.SEND_GROUP, JOptionPane.QUESTION_MESSAGE, null, apps.toArray(), apps.get(0));
                if (got == null) return null;
                a = String.valueOf(got);
            }
            String g = groupName;
            if (g == null) {
                java.util.List<String> picks = SectionCollection.groupPicks(PromptDb.vault(), a);
                Object got = JOptionPane.showInputDialog(app, a + ": " + SectionCollection.GROUP, TextReady.SEND_GROUP, JOptionPane.QUESTION_MESSAGE, null, picks.toArray(), picks.get(0));
                if (got == null) return null;
                g = String.valueOf(got);
            }
            String r = TextReady.sendToGroup(PromptDb.vault(), a, fileName, text, g);
            this.clipSay(r);
            if (!r.startsWith("Sent")) return null;
            sentGroup = g;
            return g;
        } catch (Exception ex) {
            this.clipSay("Could not send the text: " + ex.getMessage());
            return null;
        }
    }

    /** Document ready's text: the cursor to its start (MIN_VALUE), its end (MAX_VALUE), or a page up (-1) or down (1), the box scrolled with it. */
    static void textPage(javax.swing.JTextArea body, int how) {
        body.requestFocusInWindow();
        int len = body.getDocument().getLength();
        if (how == Integer.MIN_VALUE || how == Integer.MAX_VALUE) {
            body.setCaretPosition(how == Integer.MIN_VALUE ? 0 : len);
            return;
        }
        java.awt.Rectangle vis = body.getVisibleRect();
        int y = Math.max(0, Math.min(body.getHeight() - vis.height, vis.y + how * vis.height));
        body.scrollRectToVisible(new java.awt.Rectangle(0, y, 1, vis.height));
        int at = body.viewToModel(new java.awt.Point(0, y + 1));
        if (at >= 0) body.setCaretPosition(Math.min(len, at));
        body.scrollRectToVisible(new java.awt.Rectangle(0, y, 1, vis.height));
    }

    /** Picture ready's and Video ready's Back: to the screen that chained the run (null: none), and the program it is for. */
    static volatile Runnable readyBack;
    static volatile String readyBackFor, readyBackTo;

    void readyBackSet(String forProgram, String to, Runnable r) {
        readyBackFor = forProgram;
        readyBackTo = to;
        readyBack = r;
    }

    /** Back to a program's page. */
    void readyBackToProgram(String forProgram, final String program) {
        this.readyBackSet(forProgram, SogniSections.app(program), () -> {
            app.showView("py");
            app.programMenus.selectListedProgram("Java", program);
        });
    }

    /** Back to Document ready, its text as it was (not saved or rendered again on closing). */
    void readyBackToText(String forProgram, final String program, final String fileName, final String whole, final String[] preset, final String shown) {
        this.readyBackSet(forProgram, TextReady.TITLE, () -> {
            textReadyAgain = shown;
            this.offerText(program, fileName, whole, null, preset, null);
        });
    }

    /** Document ready opened again by Back: its text as it was then. */
    static volatile String textReadyAgain;

    /** The tests: the Select list and Custom text's menu of the Document ready shown last; the section name (else asked). */
    static javax.swing.JPopupMenu lastPickMenu, lastCustomMenu;
    static String customSectionName;

    /** Custom text's Add into program's group: a Sogni program, one of its groups, then the section's name (its first words suggested). */
    String customToGroup(String text) {
        if (text.trim().isEmpty()) {
            this.clipSay("No text to add");
            return null;
        }
        java.util.List<String> apps = new java.util.ArrayList<String>();
        for (String p : TextReady.targets(PyJav::programTextOf)) apps.add(SogniSections.app(p));
        if (apps.isEmpty()) {
            this.clipSay("No Sogni program takes a prompt");
            return null;
        }
        try {
            String a = groupProgram;
            if (a == null) {
                Object got = JOptionPane.showInputDialog(app, TextReady.SEND_GROUP_PROGRAM, TextReady.CUSTOM_GROUP, JOptionPane.QUESTION_MESSAGE, null, apps.toArray(), apps.get(0));
                if (got == null) return null;
                a = String.valueOf(got);
            }
            String g = groupName;
            if (g == null) {
                java.util.List<String> picks = SectionCollection.groupPicks(PromptDb.vault(), a);
                Object got = JOptionPane.showInputDialog(app, a + ": " + SectionCollection.GROUP, TextReady.CUSTOM_GROUP, JOptionPane.QUESTION_MESSAGE, null, picks.toArray(), picks.get(0));
                if (got == null) return null;
                g = String.valueOf(got);
            }
            String name = customSectionName;
            if (name == null) {
                Object got = JOptionPane.showInputDialog(app, a + ": " + TextReady.SECTION_NAME, TextReady.CUSTOM_GROUP, JOptionPane.QUESTION_MESSAGE, null, null, TextReady.customName(text));
                if (got == null) return null;
                name = String.valueOf(got);
            }
            String r = TextReady.toGroup(PromptDb.vault(), a, name, text, g);
            this.clipSay(r);
            return r;
        } catch (Exception ex) {
            this.clipSay("Could not add the text: " + ex.getMessage());
            return null;
        }
    }

    void offerTextLoop(String program, String fileName, String whole, String[] group, String[] preset) {
        File dir = PromptDb.dir();
        String[] set = TextReady.setting(dir, program);
        JPanel panel = new JPanel(new java.awt.BorderLayout(0, 6));
        JPanel top = new JPanel(new java.awt.BorderLayout(6, 4));
        top.add(new JLabel(fileName), java.awt.BorderLayout.NORTH);
        final javax.swing.JComboBox<String> mode = new javax.swing.JComboBox<String>(TextReady.MODES);
        mode.setName("text-ready:mode");
        mode.setSelectedItem(set[0]);
        final javax.swing.JTextField delim = new javax.swing.JTextField(set[1], 18);
        delim.setName("text-ready:delimiter");
        delim.setToolTipText(TextReady.HINT);
        top.add(mode, java.awt.BorderLayout.WEST);
        top.add(delim, java.awt.BorderLayout.CENTER);
        // Remove note sections: "*Note: ... *" taken out of the text (remembered).
        final javax.swing.JCheckBox notes = new javax.swing.JCheckBox(TextReady.REMOVE_NOTES, TextReady.ON.equals(set[5]));
        notes.setName("text-ready:remove-notes");
        final javax.swing.JCheckBox sogni = new javax.swing.JCheckBox(TextReady.SOGNI_CUT, TextReady.ON.equals(set[6]));
        sogni.setName("text-ready:sogni-cut");
        JPanel checks = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
        checks.add(notes);
        checks.add(sogni);
        // Remove section: from B to the next E, each such section taken out (remembered, B and E too).
        final javax.swing.JCheckBox section = new javax.swing.JCheckBox(TextReady.REMOVE_SECTION, TextReady.ON.equals(set[TextReady.F_SECTION]));
        section.setName("text-ready:remove-section");
        final javax.swing.JTextField secB = new javax.swing.JTextField(set[TextReady.F_B], 10), secE = new javax.swing.JTextField(set[TextReady.F_E], 10);
        secB.setName("text-ready:section-b");
        secE.setName("text-ready:section-e");
        checks.add(section);
        checks.add(new JLabel(TextReady.SECTION_B));
        checks.add(secB);
        checks.add(new JLabel(TextReady.SECTION_E));
        checks.add(secE);
        // Skip sentences with: each sentence holding one of these (";" between them) left out (remembered).
        final javax.swing.JTextField skip = new javax.swing.JTextField(set.length > TextReady.F_SKIP ? set[TextReady.F_SKIP] : "", 16);
        skip.setName("text-ready:skip");
        skip.setToolTipText(TextReady.SKIP_HINT);
        checks.add(new JLabel(TextReady.SKIP_LABEL));
        checks.add(skip);
        top.add(checks, java.awt.BorderLayout.EAST);
        final JLabel note = new JLabel();
        note.setName("text-ready:note");
        top.add(note, java.awt.BorderLayout.SOUTH);
        panel.add(top, java.awt.BorderLayout.NORTH);
        final javax.swing.JTextArea body = new javax.swing.JTextArea(14, 52);
        body.setName("text-ready:text");
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        // Editable: the text as it will be copied, saved or sent (a new cut, delimiter or text after makes it again).
        body.setEditable(true);
        TextMenu.attach(body);
        // Above the text: to its start, a page up, a page down, to its end (a page: what the box shows at once).
        JPanel textHolder = new JPanel(new java.awt.BorderLayout(0, 2));
        JPanel navRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 4, 0));
        String[][] navs = {{"text-ready:start", "\u21e4", "To the start"}, {"text-ready:page-up", "\u25b2", "A page up"}, {"text-ready:page-down", "\u25bc", "A page down"}, {"text-ready:end", "\u21e5", "To the end"}};
        for (int k = 0; k < navs.length; k++) {
            JButton nb = new JButton(navs[k][1]);
            nb.setName(navs[k][0]);
            nb.setToolTipText(navs[k][2]);
            nb.setMargin(new java.awt.Insets(1, 8, 1, 8));
            final int how = k == 0 ? Integer.MIN_VALUE : k == 1 ? -1 : k == 2 ? 1 : Integer.MAX_VALUE;
            nb.addActionListener(e -> textPage(body, how));
            navRow.add(nb);
        }
        textHolder.add(navRow, java.awt.BorderLayout.NORTH);
        textHolder.add(new javax.swing.JScrollPane(body), java.awt.BorderLayout.CENTER);
        panel.add(textHolder, java.awt.BorderLayout.CENTER);
        // Select file and Browse sections: their text goes after the answer (remembered: next time too); Clear takes it away.
        JPanel bottom = new JPanel(new java.awt.BorderLayout(6, 4));
        JPanel arow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
        arow.add(new JLabel(TextReady.AFTER + ":"));
        // Add: checked, the text after is added to the answer; unchecked, it is kept aside (remembered).
        final javax.swing.JCheckBox addAfter = new javax.swing.JCheckBox(TextReady.ADD_AFTER, !TextReady.OFF.equals(set[4]));
        addAfter.setName("text-ready:add-after");
        addAfter.setToolTipText("Checked: the text after is added");
        // -/+: the two text fields hidden or shown again (remembered; hidden, still added when ticked).
        final boolean[] fieldsShown = {set.length <= TextReady.F_SHOWN || !TextReady.OFF.equals(set[TextReady.F_SHOWN])};
        final JButton fold = new JButton(fieldsShown[0] ? TextReady.FIELDS_HIDE : TextReady.FIELDS_SHOW);
        fold.setName("text-ready:fields");
        fold.setToolTipText("Show or hide the text fields");
        fold.setMargin(new java.awt.Insets(1, 8, 1, 8));
        arow.add(fold, 0);
        // Select: a list of Select file, Browse sections and Custom text (the first two's buttons kept, hidden, as its doers).
        final JButton pick = new JButton(TextReady.SELECT_MENU);
        pick.setName("text-ready:select-menu");
        arow.add(pick);
        JButton selectFile = new JButton(TextReady.SELECT_FILE);
        selectFile.setName("text-ready:select-file");
        selectFile.setVisible(false);
        arow.add(selectFile);
        JButton browse = new JButton(TextReady.BROWSE_SECTIONS);
        browse.setName("text-ready:browse-sections");
        browse.setVisible(false);
        arow.add(browse);
        JButton clear = new JButton(TextReady.CLEAR_TEXT);
        clear.setName("text-ready:clear");
        arow.add(clear);
        bottom.add(arow, java.awt.BorderLayout.NORTH);
        final javax.swing.JTextArea after = new javax.swing.JTextArea(set[2], 3, 52);
        after.setName("text-ready:after");
        after.setLineWrap(true);
        after.setWrapStyleWord(true);
        // Each text with its checkbox before it: checked, that text is added.
        final JPanel afterRow = new JPanel(new java.awt.BorderLayout(4, 0));
        afterRow.add(addAfter, java.awt.BorderLayout.WEST);
        afterRow.add(new javax.swing.JScrollPane(after), java.awt.BorderLayout.CENTER);
        bottom.add(afterRow, java.awt.BorderLayout.CENTER);
        // Custom text: the user's own, added after the answer (remembered); its right-click menu: Save, Add into program's group, Clear.
        final javax.swing.JTextArea custom = new javax.swing.JTextArea(set.length > TextReady.F_CUSTOM ? set[TextReady.F_CUSTOM] : "", 3, 52);
        custom.setName("text-ready:custom");
        custom.setLineWrap(true);
        custom.setWrapStyleWord(true);
        custom.setToolTipText(TextReady.CUSTOM_HINT);
        final javax.swing.JCheckBox customAdd = new javax.swing.JCheckBox("", set.length <= TextReady.F_CUSTOM_ADD || !TextReady.OFF.equals(set[TextReady.F_CUSTOM_ADD]));
        customAdd.setName("text-ready:custom-add");
        customAdd.setToolTipText("Checked: the custom text is added");
        final JPanel customScroll = new JPanel(new java.awt.BorderLayout(4, 0));
        customScroll.add(customAdd, java.awt.BorderLayout.WEST);
        javax.swing.JScrollPane customPane = new javax.swing.JScrollPane(custom);
        customPane.setBorder(javax.swing.BorderFactory.createTitledBorder(TextReady.CUSTOM_TEXT));
        customScroll.add(customPane, java.awt.BorderLayout.CENTER);
        final boolean[] customWanted = {custom.getText().length() > 0};
        final Runnable showFields = () -> {
            afterRow.setVisible(fieldsShown[0]);
            customScroll.setVisible(fieldsShown[0] && customWanted[0]);
            fold.setText(fieldsShown[0] ? TextReady.FIELDS_HIDE : TextReady.FIELDS_SHOW);
            panel.revalidate();
            java.awt.Window w = SwingUtilities.getWindowAncestor(panel);
            if (w != null) w.pack();
        };
        showFields.run();
        bottom.add(customScroll, java.awt.BorderLayout.SOUTH);
        final javax.swing.JPopupMenu customMenu = new javax.swing.JPopupMenu();
        customMenu.setName("text-ready:custom-menu");
        javax.swing.JMenuItem cSave = new javax.swing.JMenuItem(TextReady.CUSTOM_SAVE);
        cSave.addActionListener(e -> this.saveText(TextReady.CUSTOM_FILE, custom.getText().trim()));
        javax.swing.JMenuItem cGroup = new javax.swing.JMenuItem(TextReady.CUSTOM_GROUP);
        cGroup.addActionListener(e -> this.customToGroup(custom.getText().trim()));
        javax.swing.JMenuItem cClear = new javax.swing.JMenuItem(TextReady.CUSTOM_CLEAR);
        cClear.addActionListener(e -> custom.setText(""));
        customMenu.add(cSave);
        customMenu.add(cGroup);
        customMenu.add(cClear);
        // Cut, Copy, Paste: the selection (Cut and Copy: the whole text when nothing is selected).
        javax.swing.JMenuItem cCut = new javax.swing.JMenuItem(TextReady.CUT);
        cCut.addActionListener(e -> {
            if (custom.getSelectionStart() == custom.getSelectionEnd()) custom.selectAll();
            custom.cut();
        });
        javax.swing.JMenuItem cCopy = new javax.swing.JMenuItem(TextReady.COPY_TEXT);
        cCopy.addActionListener(e -> {
            if (custom.getSelectionStart() == custom.getSelectionEnd()) custom.selectAll();
            custom.copy();
        });
        javax.swing.JMenuItem cPaste = new javax.swing.JMenuItem(TextReady.PASTE);
        cPaste.addActionListener(e -> custom.paste());
        customMenu.addSeparator();
        customMenu.add(cCut);
        customMenu.add(cCopy);
        customMenu.add(cPaste);
        custom.setComponentPopupMenu(customMenu);
        lastCustomMenu = customMenu;
        final javax.swing.JPopupMenu pickMenu = new javax.swing.JPopupMenu();
        javax.swing.JMenuItem pFile = new javax.swing.JMenuItem(TextReady.SELECT_FILE);
        pFile.addActionListener(e -> {
            fieldsShown[0] = true;
            showFields.run();
            selectFile.doClick();
        });
        javax.swing.JMenuItem pSec = new javax.swing.JMenuItem(TextReady.BROWSE_SECTIONS);
        pSec.addActionListener(e -> {
            fieldsShown[0] = true;
            showFields.run();
            browse.doClick();
        });
        javax.swing.JMenuItem pCustom = new javax.swing.JMenuItem(TextReady.CUSTOM_TEXT);
        pCustom.addActionListener(e -> {
            customWanted[0] = true;
            fieldsShown[0] = true;
            showFields.run();
            custom.requestFocusInWindow();
        });
        pickMenu.add(pFile);
        pickMenu.add(pSec);
        pickMenu.add(pCustom);
        lastPickMenu = pickMenu;
        pick.addActionListener(e -> pickMenu.show(pick, 0, pick.getHeight()));
        panel.add(bottom, java.awt.BorderLayout.SOUTH);
        final Runnable cut = () -> {
            String m = String.valueOf(mode.getSelectedItem());
            String d = delim.getText();
            String[] now = {m, d, after.getText(), set[3], addAfter.isSelected() ? TextReady.ON : TextReady.OFF, notes.isSelected() ? TextReady.ON : TextReady.OFF, sogni.isSelected() ? TextReady.ON : TextReady.OFF,
                section.isSelected() ? TextReady.ON : TextReady.OFF, secB.getText(), secE.getText(), custom.getText(),
                customAdd.isSelected() ? TextReady.ON : TextReady.OFF, fieldsShown[0] ? TextReady.ON : TextReady.OFF, skip.getText(),
                set.length > TextReady.F_AUTO ? set[TextReady.F_AUTO] : TextReady.OFF};
            body.setText(TextReady.result(whole, now));
            body.setCaretPosition(0);
            note.setText(TextReady.note(whole, d, m));
            note.setVisible(TextReady.noteShown(whole, d, m));
            TextReady.rememberAll(dir, program, now);
        };
        mode.addActionListener(e -> cut.run());
        addAfter.addActionListener(e -> cut.run());
        customAdd.addActionListener(e -> cut.run());
        fold.addActionListener(e -> {
            fieldsShown[0] = !fieldsShown[0];
            showFields.run();
            cut.run();
        });
        notes.addActionListener(e -> cut.run());
        sogni.addActionListener(e -> cut.run());
        section.addActionListener(e -> cut.run());
        for (javax.swing.JTextField f : new javax.swing.JTextField[] {secB, secE, skip}) f.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }

            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }
        });
        clear.addActionListener(e -> after.setText(""));
        selectFile.addActionListener(e -> {
            String t = this.pickFileText(selectFile);
            if (t != null) after.setText(t);
        });
        browse.addActionListener(e -> {
            String t = this.pickSectionText(browse);
            if (t != null) after.setText(t);
        });
        custom.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }

            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }
        });
        after.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }

            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }
        });
        delim.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }

            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                cut.run();
            }
        });
        cut.run();
        // Opened again by Picture ready's Back: the text as it was shown then.
        if (textReadyAgain != null) {
            body.setText(textReadyAgain);
            body.setCaretPosition(0);
            textReadyAgain = null;
        }
        lastTextReady = panel;
        // Send to program and group set in Params: a button for it (5), before Close.
        Object[] options = preset == null ? new Object[] {TextReady.COPY, TextReady.SAVE, TextReady.SEND, TextReady.SEND_GROUP, TextReady.CLOSE}
            : new Object[] {TextReady.COPY, TextReady.SAVE, TextReady.SEND, TextReady.SEND_GROUP, TextReady.CLOSE, TextReady.presetLabel(preset)};
        try {
            while (true) {
                int ans = textReadyAnswers != null ? (textReadyAnswers.isEmpty() ? 4 : textReadyAnswers.poll().intValue())
                    : JOptionPane.showOptionDialog(app, panel, TextReady.TITLE, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[4]);
                if (ans == 5 && preset != null) {
                    lastTextReadyText = body.getText();
                    try {
                        String r = TextReady.sendToGroup(PromptDb.vault(), preset[0], fileName, body.getText(), preset[1]);
                        if (r.startsWith("Sent")) {
                            group[0] = preset[1];
                            sentGroup = preset[1];
                        }
                        this.clipSay(r);
                    } catch (Exception ex) {
                        this.clipSay("Could not send the text: " + ex.getMessage());
                    }
                    continue;
                }
                lastTextReadyText = body.getText();
                if (ans == 0) {
                    String t = body.getText();
                    if (t.trim().length() > 0) {
                        try {
                            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(t), null);
                        } catch (Exception ignored) {
                            // no clipboard (headless)
                        }
                    }
                    this.clipSay(TextReady.copied(t));
                } else if (ans == 1) {
                    this.saveText(TextReady.savedName(fileName), body.getText());
                } else if (ans == 2) {
                    String target = this.sendText(body.getText());
                    if (target != null) {
                        // What that program makes: Back to this Document ready.
                        this.readyBackToText(target, program, fileName, whole, preset, body.getText());
                        // The program sent to opens, with its Params.
                        app.showView("py");
                        app.programMenus.selectListedProgram("Java", target);
                        if (target.equals(app.pyName)) {
                            if (textReadyAnswers != null) openedAfterSend = target;
                            else SwingUtilities.invokeLater(this::openParams);
                        }
                        return;
                    }
                } else if (ans == 3) {
                    String g = this.sendToGroup(fileName, body.getText());
                    if (g != null) group[0] = g;
                } else {
                    return;
                }
            }
        } finally {
            lastTextReadyText = body.getText();
        }
    }

    /** The tests: Select text's file (From file; else one picked) and section (From sections: its index; else a list). */
    static File textAfterFile;
    static Integer textAfterSection;

    /** From file: a text file's text (as Params' Select file reads a prompt file), or null. */
    String pickFileText(java.awt.Component at) {
        File f = textAfterFile;
        if (f == null) {
            JFileChooser ch = selectChooser();
            if (ch.showOpenDialog(at) != JFileChooser.APPROVE_OPTION) return null;
            f = ch.getSelectedFile();
            selected(f);
        }
        try {
            String t = ProgramParams.promptText(Files.readAllBytes(f.toPath()));
            if (t.isEmpty()) this.clipSay(f.getName() + " has no text");
            return t.isEmpty() ? null : t;
        } catch (Exception ex) {
            this.clipSay("Could not read " + f.getName());
            return null;
        }
    }

    /** From sections: the Sogni programs' saved sections listed; the prompt of the one picked, or null. */
    String pickSectionText(java.awt.Component at) {
        java.util.List<String> texts = new java.util.ArrayList<String>();
        java.util.List<String> labels;
        try {
            labels = TextReady.sectionChoices(PromptDb.vault(), texts);
        } catch (Exception ex) {
            this.clipSay("Could not read the sections: " + ex.getMessage());
            return null;
        }
        if (labels.isEmpty()) {
            this.clipSay("No sections saved yet (Sogni Params' Save)");
            return null;
        }
        int k;
        if (textAfterSection != null) k = textAfterSection.intValue();
        else {
            Object got = JOptionPane.showInputDialog(at, "Text after the answer: a saved section's prompt", TextReady.FROM_SECTIONS,
                JOptionPane.PLAIN_MESSAGE, null, labels.toArray(), labels.get(0));
            k = got == null ? -1 : labels.indexOf(got);
        }
        return k >= 0 && k < texts.size() ? texts.get(k) : null;
    }

    /** Send as prompt: the text into a Sogni program's Params as its prompt (picked, then asked); the program when sent. */
    String sendText(String text) {
        if (text.trim().isEmpty()) {
            this.clipSay("No text to send");
            return null;
        }
        java.util.List<String> targets = TextReady.targets(PyJav::programTextOf);
        if (targets.isEmpty()) {
            this.clipSay("No Sogni program takes a prompt");
            return null;
        }
        String target = sendTo;
        if (target == null) {
            Object[] rows = new Object[targets.size()];
            for (int i = 0; i < rows.length; i++) rows[i] = SogniSections.app(targets.get(i));
            Object got = JOptionPane.showInputDialog(app, "Put the text into which program's Params, as its prompt?", TextReady.SEND_TITLE,
                JOptionPane.QUESTION_MESSAGE, null, rows, rows[0]);
            if (got == null) return null;
            target = targets.get(java.util.Arrays.asList(rows).indexOf(got));
        } else if (!targets.contains(target)) {
            this.clipSay(target + " takes no prompt");
            return null;
        }
        boolean yes = sendYes != null ? sendYes.booleanValue()
            : JOptionPane.showConfirmDialog(app, ParamsClip.sendAsk("--prompt", target, text), TextReady.SEND_TITLE + " " + SogniSections.app(target), JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
        if (!yes) return null;
        java.util.List<ProgramParams.Param> theirs = ProgramParams.parse(programTextOf(target));
        this.saveParams(target, ParamsClip.put(theirs, this.loadParams(target), "--prompt", text));
        this.clipSay(ParamsClip.sent("--prompt", target));
        return target;
    }

    void offerMidi(String midiName, byte[] midi) {
        short[] pcm;
        try {
            pcm = AudioIo.renderMidiDrums(midi, app.playback.mixVoices(), 22050);
        } catch (Exception ex) {
            pcm = null;
        }
        if (pcm == null || pcm.length == 0) return;
        byte[] pcmBytes = new byte[pcm.length * 2];
        for (int i = 0; i < pcm.length; i++) {
            pcmBytes[2 * i] = (byte) pcm[i];
            pcmBytes[2 * i + 1] = (byte) (pcm[i] >> 8);
        }
        int seconds = Math.round(pcm.length / 22050f);
        String length = (seconds / 60) + ":" + String.format(java.util.Locale.US, "%02d", seconds % 60);
        // The MIDI as a file for its items (the MIDI editor, Midi2Wav, vst_render, the default SoundFont).
        File file = new File(new File(PromptDb.dir(), "pyjav-in"), midiName.replace('/', '_').replace('\\', '_'));
        try {
            file.getParentFile().mkdirs();
            Files.write(file.toPath(), midi);
        } catch (Exception ex) {
            file = null;
        }
        javax.sound.sampled.Clip clip = null;
        try {
            while (true) {
                boolean playing = clip != null && clip.isRunning();
                // Add to composer stack: the file set's patterns and fills, as blocks to compose with.
                // Then favourites, group, tags, category, playlist and the MIDI's own items.
                FileFavourites.load(PromptDb.dir());
                java.util.List<Object> opts = new java.util.ArrayList<Object>();
                opts.add(playing ? "Stop" : "Play");
                opts.add("Add to composer stack");
                java.util.List<String> more = file == null ? new java.util.ArrayList<String>() : TagDialogs.withUseLast(midiItems(MarkFile.isFavourite(file.getName(), file.length())), ReadyRecent.MIDI);
                opts.addAll(more);
                opts.add("Close");
                Object[] options = opts.toArray();
                int ans = JOptionPane.showOptionDialog(app, midiName + " (" + length + ") is imported as a file set.\n\n"
                    + "Play sounds it with Pulsekit's kit (your imported SoundFont, if any).", "MIDI ready",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
                if (ans == 1) {
                    String set = app.importLibrary.lastPackedSet;
                    if (set == null) {
                        app.setNow("No file set of " + midiName + " to put on the stack");
                        break;
                    }
                    Composer c = app.composerPage.composer();
                    int added = c.addFileSet(set, app.learned, app.learnedFills);
                    c.save(PromptDb.dir());
                    app.setNow(Composer.stackedNote(midiName, added));
                    break;
                }
                if (ans >= 2 && ans < 2 + more.size()) {
                    if (clip != null && clip.isRunning()) clip.stop();
                    if (this.midiItem(file, midiName, more.get(ans - 2))) break;
                    continue;
                }
                if (ans != 0) break;
                if (playing) {
                    clip.stop();
                    continue;
                }
                try {
                    if (clip == null) {
                        clip = javax.sound.sampled.AudioSystem.getClip();
                        clip.open(new javax.sound.sampled.AudioFormat(22050f, 16, 1, true, false), pcmBytes, 0, pcmBytes.length);
                        SoundOut.volume(clip);
                    }
                    clip.setFramePosition(0);
                    clip.start();
                } catch (Exception ex) {
                    app.setNow("No audio output for the MIDI");
                    break;
                }
            }
        } finally {
            if (clip != null) {
                clip.stop();
                clip.close();
            }
        }
    }

    /** MIDI ready's items after Play and Add to composer stack: favourites, group, tags, category, playlist, the MIDI's own. */
    static java.util.List<String> midiItems(boolean favourite) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        out.add(favourite ? FileFavourites.REMOVE_SHORT : FileFavourites.ADD_SHORT);
        out.add(FileGroups.ADD);
        out.add(MediaTags.ADD_TAG);
        out.add(MediaTags.ADD_CATEGORY);
        out.add(Playlist.ADD);
        for (String k : MediaDir.kindItems("x.mid", true)) if (!MediaDir.TO_COMPOSER.equals(k)) out.add(k);
        return out;
    }

    /** One of MIDI ready's items; true when it leaves MIDI ready (a program opened, the editor). */
    boolean midiItem(File file, String name, String item) {
        String kind = ReadyRecent.MIDI;
        if (item.equals(FileFavourites.ADD_SHORT) || item.equals(FileFavourites.REMOVE_SHORT)) GroupMenus.toggleFavourite(app, file);
        else if (item.equals(FileGroups.ADD)) GroupMenus.ask(app, GroupMenus.keys(file), name, kind);
        else if (item.equals(MediaTags.ADD_TAG)) TagDialogs.tags(app, app, file.getName(), file.length(), null, kind);
        else if (item.startsWith(ReadyRecent.USE_LAST)) TagDialogs.useLast(app, file.getName(), file.length(), kind);
        else if (item.equals(ReadyRecent.USE_ALL)) TagDialogs.useAll(app, file, kind);
        else if (item.equals(MediaTags.ADD_CATEGORY)) TagDialogs.category(app, app, file.getName(), file.length(), null, kind);
        else if (item.equals(Playlist.ADD)) PlaylistWindow.askAdd(app, file.getAbsolutePath(), name);
        else if (item.equals(MediaDir.PLAY_SF)) MediaBrowser.playDefault(app, file, name);
        else if (item.equals(MediaDir.TO_FILE_SET)) MediaBrowser.toFileSet(app, file, name);
        else if (item.equals(MediaDir.MIDI_EDIT)) {
            // Save keeps the edited MIDI in the program files folder as <name>-edited.mid.
            final String edited = name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + "-edited.mid";
            try {
                MidiEditScreen.openFile(app, name, Files.readAllBytes(file.toPath()), m -> {
                    File saved = this.saveProgramFile(edited, m);
                    return saved == null ? edited : saved.getPath();
                });
            } catch (Exception ex) {
                app.setNow("Could not read " + name);
            }
            return true;
        } else if (item.equals(MediaDir.RENDER_SF2) || item.equals(MediaDir.RENDER_PLUGIN)) {
            app.showView("py");
            if (item.equals(MediaDir.RENDER_PLUGIN)) app.programMenus.selectListedProgram("Python", "vst_render.py");
            else app.programMenus.selectListedProgram("Java", "Midi2Wav.java");
            this.setInputFile(file);
            SwingUtilities.invokeLater(this::openParams);
            return true;
        }
        return false;
    }

    /**
     * After a run that made a video: Play opens a player page in the browser (Java has no video
     * decoder) with the same controls as on the phone: Play/Pause, Stop, Mute and a volume slider.
     * Open uses the system player; Close leaves it saved.
     */
    /** The next ready dialog's title instead of "Picture ready" / "Video ready" (the batch log's previews), once. */
    static String titleNext;
    /** The next ready dialog's buttons of its own ({label, Runnable}: the batch log's ◀ ▶, Text, Go to), after Open; once. */
    static java.util.List<Object[]> extraNext;

    static String takeTitle(String usual) {
        String t = titleNext;
        titleNext = null;
        return t != null ? t : usual;
    }

    /** Video ready's Upscale: SogniVideoUpscale with the clip as its input. */
    static final String VIDEO_UPSCALE = "Upscale";

    void offerVideo(File video, int count) {
        String more = count > 1 ? "\n" + (count - 1) + " more " + (count == 2 ? "video is" : "videos are") + " saved beside it." : "";
        // With VLC the video plays here (right click: Extract frame); without it, in the browser.
        boolean vlc = VlcPlayer.available();
        int ans;
        // Add to favourites, Add to group, the tags, the category and Add to playlist come back to the question.
        while (true) {
            FileFavourites.load(PromptDb.dir());
            java.util.List<String> videoItems = TagDialogs.withUseLast(java.util.Arrays.asList("Play", "Open", MarkFile.isFavourite(video.getName(), video.length()) ? FileFavourites.REMOVE_SHORT : FileFavourites.ADD_SHORT, FileGroups.ADD,
                MediaTags.ADD_TAG, MediaTags.ADD_CATEGORY, Playlist.ADD, MediaDir.SAVE_REF, MediaDir.SAVE_RESULT, MediaDir.SAVE_DISK, "Close"), ReadyRecent.VIDEO);
            // Files made one after another (a batch, SogniChat's folder with Auto render): Stop run ends them.
            if (this.multiRunning()) videoItems.add(videoItems.size() - 1, BatchQueue.STOP_RUN);
            // Upscale: SogniVideoUpscale with the clip (its Params ask the size).
            if (AppSettings.showSogni() && !AppSettings.musicOnly()) videoItems.add(videoItems.size() - 1, VIDEO_UPSCALE);
            // Made by a chain: Back to the screen that chained it.
            final Runnable vback = readyBack;
            if (vback != null) videoItems.add(videoItems.size() - 1, READY_BACK);
            Object[] options = videoItems.toArray();
            ans = JOptionPane.showOptionDialog(app, video.getName() + " (" + (video.length() / 1024) + " KB) is saved in " + video.getParent() + "." + more
                + (vlc ? "\n\nPlay plays it here; a right click on the picture pauses it and has Extract frame."
                    : "\n\nPlay opens it in the browser with Play/Pause, Stop, Mute and volume."), takeTitle("Video ready"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
            String it = ans < 0 ? "Close" : videoItems.get(ans);
            if (it.equals(BatchQueue.STOP_RUN)) {
                this.stopMulti();
                break;
            }
            if (it.equals(READY_BACK) && vback != null) {
                vback.run();
                return;
            }
            if (it.equals(VIDEO_UPSCALE)) {
                app.programMenus.selectListedProgram("Java", "SogniVideoUpscale.java");
                this.setInputFile(video);
                SwingUtilities.invokeLater(this::openParams);
                return;
            }
            if (ans == 2) GroupMenus.toggleFavourite(app, video);
            else if (it.equals(FileGroups.ADD)) GroupMenus.ask(app, GroupMenus.keys(video), video.getName(), ReadyRecent.VIDEO);
            else if (it.equals(MediaTags.ADD_TAG)) TagDialogs.tags(app, app, video.getName(), video.length(), null, ReadyRecent.VIDEO);
            else if (it.startsWith(ReadyRecent.USE_LAST)) TagDialogs.useLast(app, video.getName(), video.length(), ReadyRecent.VIDEO);
            else if (it.equals(ReadyRecent.USE_ALL)) TagDialogs.useAll(app, video, ReadyRecent.VIDEO);
            else if (it.equals(MediaTags.ADD_CATEGORY)) TagDialogs.category(app, app, video.getName(), video.length(), null, ReadyRecent.VIDEO);
            else if (java.util.Arrays.asList(MediaDir.READY_SAVES).contains(it)) this.saveReady(video, it);
            else if (it.equals(Playlist.ADD)) PlaylistWindow.askAdd(app, video.getAbsolutePath(), video.getName());
            else break;
        }
        try {
            if (ans == 0 && vlc) {
                try {
                    app.promptDb.vlcPreview(video.getName(), video);
                    return;
                } catch (Exception ex) {
                    app.setNow(ex.getMessage() != null ? ex.getMessage() : "VLC could not play " + video.getName());
                }
            }
            if (ans == 0) java.awt.Desktop.getDesktop().browse(this.videoPage(video).toURI());
            else if (ans == 1) java.awt.Desktop.getDesktop().open(video);
        } catch (Exception ex) {
            app.setNow("Could not open a player for " + video.getName());
        }
    }

    /** A player page for `video` in the temp folder: the clip with Play/Pause, Stop, Mute and a volume slider. */
    File videoPage(File video) throws java.io.IOException {
        return this.videoPage(video, false);
    }

    /** As above, with Loop (ticked when `loop` says so), Zoom −, Zoom +, Fit (a drag moves a zoomed video) and Speed. */
    File videoPage(File video, boolean loop) throws java.io.IOException {
        return this.videoPage(video, loop, 100, 1, 1);
    }

    /** As above, starting at `volume` (0..100), `zoom` (1..4) and `speed` (the Media browser's last ones). */
    File videoPage(File video, boolean loop, int volume, double zoom, double speed) throws java.io.IOException {
        StringBuilder speeds = new StringBuilder();
        for (double v : MediaDir.SPEEDS) {
            speeds.append("<option value=\"").append(v).append('"').append(v == MediaDir.speed(speed) ? " selected" : "").append('>').append(MediaDir.speedLabel(v)).append("</option>");
        }
        File dir = new File(System.getProperty("java.io.tmpdir", "."), "pulsekit-player");
        if (!dir.isDirectory()) dir.mkdirs();
        String name = video.getName().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
        String src = video.toURI().toString().replace("\"", "%22");
        String html = "<!doctype html>\n<html><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n"
            + "<title>" + name + "</title>\n<style>\n"
            + "body{margin:0;background:#111;color:#eee;font:15px sans-serif;display:flex;flex-direction:column;align-items:center;padding:16px}\n"
            + "#box{max-width:100%;max-height:70vh;overflow:hidden;border-radius:8px;background:#000;cursor:grab}\n"
            + "video{display:block;max-width:100%;max-height:70vh;background:#000;transform-origin:center}\n"
            + ".bar{display:flex;gap:8px;align-items:center;margin-top:12px;flex-wrap:wrap;justify-content:center}\n"
            + "button{background:#2a2a2a;color:#eee;border:1px solid #444;border-radius:16px;padding:7px 16px;font:inherit;cursor:pointer}\n"
            + "button.on{background:#c7f04b;color:#111;border-color:#c7f04b}\ninput[type=range]{width:200px}\n</style></head>\n<body>\n"
            + "<div>" + name + "</div>\n"
            + "<div id=\"box\"><video id=\"v\" src=\"" + src + "\" preload=\"auto\" playsinline" + (loop ? " loop" : "") + "></video></div>\n"
            + "<div class=\"bar\"><button id=\"play\" class=\"on\">Play</button><button id=\"stop\">Stop</button><button id=\"mute\">Mute</button>"
            + "<label><input id=\"loop\" type=\"checkbox\"" + (loop ? " checked" : "") + "> Loop</label>"
            + " <span id=\"time\">00:00 / 00:00</span></div>\n"
            + "<div class=\"bar\"><button id=\"zout\">Zoom &minus;</button><button id=\"zin\">Zoom +</button><button id=\"fit\">Fit</button> <span id=\"zoom\">100%</span>"
            + " &nbsp;Speed <select id=\"speed\">" + speeds + "</select></div>\n"
            + "<div class=\"bar\">Volume <input id=\"volume\" type=\"range\" min=\"0\" max=\"100\" value=\"" + volume + "\"> <span id=\"level\">" + volume + "%</span></div>\n"
            + "<script>\n"
            + "var v=document.getElementById('v'),play=document.getElementById('play'),mute=document.getElementById('mute'),vol=document.getElementById('volume'),level=document.getElementById('level');\n"
            + "function show(){play.textContent=v.paused?'Play':'Pause';mute.textContent=v.muted?'Unmute':'Mute';mute.className=v.muted?'on':'';level.textContent=v.muted?'muted':vol.value+'%';}\n"
            + "play.onclick=function(){if(v.paused)v.play();else v.pause();};\n"
            + "document.getElementById('stop').onclick=function(){v.pause();v.currentTime=0;};\n"
            + "mute.onclick=function(){v.muted=!v.muted;show();};\n"
            + "vol.oninput=function(){v.volume=vol.value/100;show();};\n"
            + "document.getElementById('loop').onchange=function(){v.loop=this.checked;};\n"
            + "var sp=document.getElementById('speed');sp.onchange=function(){v.playbackRate=v.defaultPlaybackRate=parseFloat(sp.value);};\n"
            + "v.volume=vol.value/100;v.playbackRate=v.defaultPlaybackRate=parseFloat(sp.value);\n"
            + "var steps=[1,1.25,1.5,2,2.5,3,4],z=" + MediaDir.clampZoom(zoom) + ",px=0,py=0,box=document.getElementById('box');\n"
            + "function paint(){if(z==1){px=0;py=0;}var mx=v.clientWidth*(z-1)/2,my=v.clientHeight*(z-1)/2;px=Math.max(-mx,Math.min(mx,px));py=Math.max(-my,Math.min(my,py));"
            + "v.style.transform='translate('+px+'px,'+py+'px) scale('+z+')';document.getElementById('zoom').textContent=Math.round(z*100)+'%';}\n"
            + "function step(up){var i;if(up){for(i=0;i<steps.length;i++)if(steps[i]>z+0.001){z=steps[i];break;}}else{var n=1;for(i=0;i<steps.length;i++)if(steps[i]<z-0.001)n=steps[i];z=n;}paint();}\n"
            + "document.getElementById('zin').onclick=function(){step(true);};document.getElementById('zout').onclick=function(){step(false);};\n"
            + "document.getElementById('fit').onclick=function(){z=1;paint();};\n"
            + "box.onwheel=function(e){e.preventDefault();step(e.deltaY<0);};\n"
            + "var dx=null,dy=0;box.onmousedown=function(e){dx=e.clientX-px;dy=e.clientY-py;};window.onmouseup=function(){dx=null;};\n"
            + "window.onmousemove=function(e){if(dx!==null&&z>1){px=e.clientX-dx;py=e.clientY-dy;paint();}};\n"
            + "function clock(t){t=Math.max(0,Math.floor(t||0));var s=t%60,m=Math.floor(t/60);return (m<10?'0':'')+m+':'+(s<10?'0':'')+s;}\n"
            + "function tick(){document.getElementById('time').textContent=clock(v.currentTime)+' / '+clock(isFinite(v.duration)?v.duration:0);}\n"
            + "v.ontimeupdate=v.ondurationchange=tick;\n"
            + "v.onloadedmetadata=function(){paint();tick();};\n"
            + "v.onplay=v.onpause=v.onended=show;\nshow();paint();\n</script>\n</body></html>\n";
        File page = new File(dir, video.getName().replaceAll("[^A-Za-z0-9._-]", "_") + ".html");
        Files.write(page.toPath(), html.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return page;
    }

    /**
     * After a run that made an audio file: Make drum MIDI (the file becomes the audio input and
     * DrumMidi_CRT.jar runs on it, importing the drums as a file set), Play (the system player), or Close.
     */
    void offerAudio(File audio) {
        // Favourites, group, tags, category, playlist and Convert into WAV come back to the question.
        // A WAV (Convert into WAV's) has Convert hits into MIDI instead: DrumMidi_CRT on it, then MIDI ready.
        String name = audio.getName();
        String kind = ReadyRecent.kind(name);
        boolean mp3 = name.toLowerCase().endsWith(".mp3");
        boolean wav = name.toLowerCase().matches(".+\\.(wav|wave)");
        String it;
        File madeWav = null;
        while (true) {
            FileFavourites.load(PromptDb.dir());
            java.util.List<String> items = TagDialogs.withUseLast(java.util.Arrays.asList("Make drum MIDI", "Play", MarkFile.isFavourite(name, audio.length()) ? FileFavourites.REMOVE_SHORT : FileFavourites.ADD_SHORT,
                FileGroups.ADD, MediaDir.SAVE_REF, MediaDir.SAVE_RESULT, MediaDir.SAVE_DISK, MediaTags.ADD_TAG, MediaTags.ADD_CATEGORY, Playlist.ADD, wav ? HITS_TO_MIDI : TO_WAV, "Close"), kind);
            Object[] options = items.toArray();
            int ans = JOptionPane.showOptionDialog(app, name + " is saved in " + audio.getParent() + ".\n\n"
                + (wav ? "Convert hits into MIDI runs DrumMidi_CRT on it, then shows the MIDI it made."
                    : "Make drum MIDI runs DrumMidi_CRT on it and imports the drums as a file set."), mp3 ? "MP3 ready" : wav ? "WAV ready" : "Audio ready",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
            it = ans < 0 ? "Close" : items.get(ans);
            if (ans == 2) GroupMenus.toggleFavourite(app, audio);
            else if (it.equals(FileGroups.ADD)) GroupMenus.ask(app, GroupMenus.keys(audio), name, kind);
            else if (java.util.Arrays.asList(MediaDir.READY_SAVES).contains(it)) this.saveReady(audio, it);
            else if (it.equals(MediaTags.ADD_TAG)) TagDialogs.tags(app, app, name, audio.length(), null, kind);
            else if (it.startsWith(ReadyRecent.USE_LAST)) TagDialogs.useLast(app, name, audio.length(), kind);
            else if (it.equals(ReadyRecent.USE_ALL)) TagDialogs.useAll(app, audio, kind);
            else if (it.equals(MediaTags.ADD_CATEGORY)) TagDialogs.category(app, app, name, audio.length(), null, kind);
            else if (it.equals(Playlist.ADD)) PlaylistWindow.askAdd(app, audio.getAbsolutePath(), name);
            else if (it.equals(TO_WAV)) {
                if (!mp3) app.setNow(name + " is a WAV already");
                else {
                    File w = this.asWav(audio);
                    if (w != audio) {
                        app.setNow("Saved " + w.getName() + " beside " + name);
                        // WAV ready follows on it.
                        madeWav = w;
                        break;
                    }
                }
            } else break;
        }
        if (madeWav != null) {
            this.offerAudio(madeWav);
        } else if (it.equals("Make drum MIDI") || it.equals(HITS_TO_MIDI)) {
            // DrumMidi_CRT.jar carries an MP3 decoder, so the audio is given as it is.
            this.audioInputPath = audio.getAbsolutePath();
            app.programMenus.selectListedProgram("Java", "DrumMidi_CRT.jar");
            if (it.equals(HITS_TO_MIDI)) {
                // This WAV, whatever input the program had before; MIDI ready when it is done.
                this.setInputFile(audio);
                this.hitsAsked = true;
            }
            this.runPython();
        } else if (it.equals("Play")) {
            if (SoundClip.plays(audio)) SoundClip.window(app, audio);
            else try {
                java.awt.Desktop.getDesktop().open(audio);
            } catch (Exception ex) {
                app.setNow("Could not open a player for " + audio.getName());
            }
        }
    }

    /** The last Add to DB's line (for the tests). */
    String lastDbAdd;

    String lastDbAddText() {
        return this.lastDbAdd;
    }

    /** Where Save into disk… opens: the folder saved into last. */
    static final String READY_SAVE_DIR = "readySaveDir";
    /** The tests' answer for Save into disk… (the file to save as); null asks. */
    static java.util.function.Function<String, File> saveAsFor;

    /**
     * The ready screens' saves (Picture, Video, MP3 and WAV ready): into the prompt library as a
     * reference or result file (then which group it goes in), or into a folder on disk (the folder
     * saved into last offered first).
     */
    void saveReady(File f, String item) {
        if (MediaDir.SAVE_DISK.equals(item)) {
            java.util.prefs.Preferences prefs = java.util.prefs.Preferences.userNodeForPackage(PyJav.class);
            File to;
            if (saveAsFor != null) to = saveAsFor.apply(f.getName());
            else {
                String last = prefs.get(READY_SAVE_DIR, "");
                JFileChooser chooser = new JFileChooser(last.length() > 0 && new File(last).isDirectory() ? new File(last) : null);
                chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), f.getName()));
                to = chooser.showSaveDialog(app) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
            }
            if (to == null) return;
            try {
                Files.copy(f.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                if (to.getAbsoluteFile().getParentFile() != null) prefs.put(READY_SAVE_DIR, to.getAbsoluteFile().getParentFile().getAbsolutePath());
                this.lastDbAdd = "Saved " + to.getName() + " in " + to.getAbsoluteFile().getParent();
            } catch (Exception ex) {
                this.lastDbAdd = "Could not save " + f.getName() + ": " + ex.getMessage();
            }
            app.setNow(this.lastDbAdd);
            return;
        }
        byte[] bytes = null;
        try {
            if (!MediaDir.tooBig(f.length())) bytes = Files.readAllBytes(f.toPath());
        } catch (Exception ignored) {
            // said below
        }
        String said = bytes == null && MediaDir.tooBig(f.length()) ? f.getName() + " is over the library's 128 MB, so it is not in the DB"
            : MediaDir.addToDb(PromptDb.dir(), f.getName(), bytes, MediaDir.SAVE_RESULT.equals(item));
        this.lastDbAdd = said;
        app.setNow(said);
        // Its group asked for, unless it is in one already (Add to group on the ready screen).
        FileGroups.load(PromptDb.dir());
        if (said.contains(" is in the DB as a ") && FileGroups.groupsOf(GroupMenus.keys(f)).isEmpty()) GroupMenus.afterAdd(app, f.getName(), f.length());
    }

    /** WAV / MP3 ready's Add to DB: as a result or a reference file in the prompt library, then which group it goes in. */
    void addAudioToDb(File audio) {
        Object[] options = {MediaDir.DB_KINDS[0], MediaDir.DB_KINDS[1], "Cancel"};
        int ans = JOptionPane.showOptionDialog(app, "Add " + audio.getName() + " to the prompt library as a result file (what a prompt or run made) or a reference file?",
            MediaDir.ADD_TO_DB, JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
        if (ans != 0 && ans != 1) return;
        byte[] bytes = null;
        try {
            if (!MediaDir.tooBig(audio.length())) bytes = Files.readAllBytes(audio.toPath());
        } catch (Exception ignored) {
            // said below
        }
        String said = bytes == null && MediaDir.tooBig(audio.length()) ? audio.getName() + " is over the library's 128 MB, so it is not in the DB"
            : MediaDir.addToDb(PromptDb.dir(), audio.getName(), bytes, ans == 0);
        this.lastDbAdd = said;
        app.setNow(said);
        if (said.contains(" is in the DB as a ")) GroupMenus.afterAdd(app, audio.getName(), audio.length());
    }

    /** WAV ready's: DrumMidi_CRT on the WAV, then MIDI ready on the MIDI it made. */
    static final String HITS_TO_MIDI = "Convert hits into MIDI";
    /** Convert hits into MIDI asked: MIDI ready follows the DrumMidi_CRT run. */
    boolean hitsAsked;

    static final String TO_WAV = "Convert into WAV";

    /** An MP3 as a mono 16-bit WAV beside it (song.mp3 → song.wav); other files, or a failed decode, as they are. */
    File asWav(File audio) {
        if (audio == null || !audio.getName().toLowerCase().endsWith(".mp3")) return audio;
        try {
            AudioIo.Pcm pcm = Mp3Decode.parse(Files.readAllBytes(audio.toPath()));
            String name = audio.getName();
            File wav = new File(audio.getParentFile(), name.substring(0, name.length() - 4) + ".wav");
            Files.write(wav.toPath(), AudioIo.encodeWav(AudioIo.floatsToShorts(pcm.samples), pcm.sr));
            return wav;
        } catch (Exception ex) {
            app.setNow("Could not make a WAV from " + audio.getName() + "; using the MP3");
            return audio;
        }
    }

    /** Writes a program's file to the program files folder (else ~/Downloads, or ~/.pulsekit), never over an existing file. */
    /** The program files folder from Drum Midi Settings, else ~/Downloads (or ~/.pulsekit). */
    File programFolder() {
        File home = new File(System.getProperty("user.home", "."));
        File dir = ProgramFolder.get() != null ? new File(ProgramFolder.get()) : new File(home, "Downloads");
        if (ProgramFolder.get() == null && !dir.isDirectory()) dir = new File(home, ".pulsekit");
        return dir;
    }

    /** SogniMusic --outdir: the folder the run going on (or ended last) keeps its files in; null: the program files folder. */
    volatile File runOutDir;

    File saveProgramFile(String name, byte[] data) {
        return this.saveProgramFile(name, data, null);
    }

    /** As above, into `into` (null: the program files folder). */
    File saveProgramFile(String name, byte[] data, File into) {
        try {
            File dir = into != null ? into : this.programFolder();
            if (!dir.isDirectory()) dir.mkdirs();
            String safe = name.replace('\\', '_').replace('/', '_');
            int dot = safe.lastIndexOf('.');
            String stem = dot > 0 ? safe.substring(0, dot) : safe;
            String ext = dot > 0 ? safe.substring(dot) : "";
            File out = new File(dir, safe);
            for (int n = 1; out.exists(); n++) out = new File(dir, stem + "(" + n + ")" + ext);
            Files.write(out.toPath(), data);
            return out;
        } catch (Exception ex) {
            return null;
        }
    }

    File pyRecentDir() {
        File dir = new File(System.getProperty("user.home", "."), ".pulsekit");
        if (!dir.isDirectory()) dir.mkdirs();
        return dir;
    }

    void reloadPyRecent(int select) {
        this.pyRecentItems = PyJavRecent.load(this.pyRecentDir());
    }

    /**
     * Recent's menu: each program once, the one run last first. A click runs it (without parameters
     * when such a run is remembered, else with its last ones); a right click lists its runs.
     */
    javax.swing.JPopupMenu recentMenu() {
        this.reloadPyRecent(0);
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        menu.setName("pyjav-recent-menu");
        java.util.List<String> programs = PyJavRecent.programs(this.pyRecentItems);
        if (programs.isEmpty()) {
            javax.swing.JMenuItem none = new javax.swing.JMenuItem("No recent programs");
            none.setEnabled(false);
            menu.add(none);
        }
        ProgramStars.load(PromptDb.dir());
        for (final String name : programs) {
            final javax.swing.JMenuItem item = new javax.swing.JMenuItem(ProgramStars.label(name));
            item.setName("pyjav-recent:" + name);
            item.setToolTipText("A right click lists its recent parameters");
            item.addActionListener(e -> this.loadRecent(PyJavRecent.tapped(this.pyRecentItems, name)));
            item.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mousePressed(java.awt.event.MouseEvent e) {
                    if (!SwingUtilities.isRightMouseButton(e)) return;
                    menu.setVisible(false);
                    runsMenu(name).show(pyRecent, 0, pyRecent.getHeight());
                }
            });
            menu.add(item);
        }
        MenuCancel.add(menu);
        return menu;
    }

    /** The tests: Delete from the list's answer (null: asked). */
    static Boolean recentDeleteAnswer;

    /** A program's runs (the last first); a click loads it with those parameters. */
    javax.swing.JPopupMenu runsMenu(String name) {
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        menu.setName("pyjav-recent-runs");
        java.util.List<PyJavRecent.Item> runs = PyJavRecent.runsOf(this.pyRecentItems, name);
        for (int i = 0; i < runs.size(); i++) {
            final PyJavRecent.Item run = runs.get(i);
            javax.swing.JMenuItem item = new javax.swing.JMenuItem(PyJavRecent.argsLabel(run));
            item.setName("pyjav-recent-run:" + i);
            item.addActionListener(e -> {
                this.recentAsRun = true;
                this.loadRecent(run);
            });
            menu.add(item);
        }
        // The star, last: bright when the program is starred; a click stars it or takes the star off.
        final boolean starred = ProgramStars.is(name);
        javax.swing.JMenuItem star = new javax.swing.JMenuItem(starred ? "\u2605 Starred" : "\u2606 Star " + name);
        star.setName("pyjav-recent-star");
        star.addActionListener(e -> app.setNow(name + (ProgramStars.toggle(name) ? " is starred" : " is no longer starred")));
        menu.addSeparator();
        menu.add(star);
        // Delete: the program off the list (a copy no longer needed: setup_demucs (2).py); its file stays where it is.
        javax.swing.JMenuItem delete = new javax.swing.JMenuItem("Remove " + name + " from the list\u2026");
        delete.setName("pyjav-recent-delete");
        delete.addActionListener(e -> {
            String ask = "Delete " + name + " from Select program's list? Its recent parameters go with it; the program file itself stays.";
            boolean yes = recentDeleteAnswer != null ? recentDeleteAnswer
                : JOptionPane.showConfirmDialog(this.pyRecent, ask, "Delete from the list", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
            if (!yes) return;
            int gone = PyJavRecent.forget(this.pyRecentDir(), name);
            this.reloadPyRecent(0);
            app.setNow(gone > 0 ? name + " is no longer in Select program's list" : name + " was not in the list");
        });
        menu.add(delete);
        MenuCancel.add(menu);
        return menu;
    }

    /** Recent: the run picked is loaded and run. */
    /** Select program: the program and its parameters are loaded; Run starts it. */
    void loadRecent(PyJavRecent.Item item) {
        if (item == null) return;
        this.applyPyRecent(item);
    }

    /** The next applyPyRecent is one of the program's runs, chosen from its list: its arguments as they were. */
    boolean recentAsRun;

    void applyPyRecent(PyJavRecent.Item item) {
        if (item == null) return;
        app.pyInputPath = null;
        boolean binary = item.bytes != null && item.bytes.length > 0;
        // A bundled program (Programs/Java or Python) runs as the app ships it now, not the copy
        // saved when it last ran, so fixes reach programs picked from Recent.
        String bundled = binary ? null : ProgramFiles.bundledSource(item.name);
        String source = bundled != null ? bundled : item.source;
        // A bundled binary (DrumMidi_CRT.jar) likewise: Pulsekit's own, not the copy kept with Recent.
        byte[] shipped = binary ? ProgramFiles.bundledBytes(item.name) : null;
        byte[] data = binary ? (shipped != null ? shipped : item.bytes) : (source == null ? new byte[0] : source.getBytes(StandardCharsets.UTF_8));
        this.rememberProgram(item.name, data, binary, false);
        app.pyInputPath = null;
        this.showPyHint(PyJavHints.status(item.name, source, item.bytes));
        // The hint fills args from the program's usage; the recent item's own args win. Picked again
        // (not one of its runs chosen): the saved Params' switches, not the last run's.
        String args = item.extra == null ? "" : item.extra;
        String saved = this.recentAsRun ? null : this.loadParams(item.name);
        this.recentAsRun = false;
        if (saved != null) args = ProgramParams.withSaved(ProgramParams.parse(PyJavHints.programText(item.name, source, binary ? data : null)), args, saved);
        // The Output name as its Params have it now (the last run's line may have had none, or another).
        String keptOut = saved == null ? null : this.loadParams(item.name + ProgramParams.OUTPUT_KEY);
        if (keptOut != null) args = ProgramParams.withOutput(ProgramParams.parse(PyJavHints.programText(item.name, source, binary ? data : null)), args, keptOut, true);
        if (this.pyExtra != null) this.pyExtra.setText(args);
        // Its run still going (another program looked at meanwhile): shown again.
        this.showRunning(item.name);
    }

    void showPyHint(String status) {
        this.pyHintPlain = status == null ? "" : status;
        // Another program loaded: Return (to the Media browser or the Prompts page) was for the one before.
        if (this.returnTo != null && !String.valueOf(app.pyName).equals(this.returnFor)) this.setReturn(null);
        // So is Process as a reference's Back.
        if (this.paramsBack != null && !String.valueOf(app.pyName).equals(this.paramsBackFor)) this.setParamsBack(null, null);
        else this.showParamsBack();
        // The audio input carries over to a program that takes a sound (not to SogniPedit, which
        // would name its picture after it).
        if (app.pyInputPath == null && this.audioInputPath != null && new File(this.audioInputPath).isFile() && PyJavHints.takesAudio(app.pyName, this.pyHintPlain)) {
            app.pyInputPath = this.audioInputPath;
        }
        // The hint shows above; the output box is only for what a run writes.
        if (app.pyLog != null) app.pyLog.setText("Output appears here.");
        if (this.pyHint != null) this.pyHint.setText(hintHtml(this.pyHintPlain));
        this.pyInputToken = PyJavHints.firstInput(this.pyHintPlain);
        File outDir = new File(System.getProperty("user.home", "."), ".pulsekit");
        if (!outDir.isDirectory()) outDir.mkdirs();
        String out = PyJavHints.outputFile(app.pyInputPath, this.pyHintPlain, outDir.getAbsolutePath());
        // A new program starts from its own usage, not the last program's args (DrumMidi's output.mid).
        String filled = PyJavHints.fillArgs("", this.pyHintPlain, this.pyInputToken, app.pyInputPath, outDir.getAbsolutePath());
        // The Output name given in its Params last, back in (the usage alone had lost it).
        String keptOut = this.loadParams(app.pyName + ProgramParams.OUTPUT_KEY);
        if (keptOut != null && !keptOut.isEmpty()) {
            try {
                filled = ProgramParams.withOutput(ProgramParams.parse(this.programText()), filled, keptOut);
            } catch (Exception ignored) {
                // the usage's line as it is
            }
        }
        if (this.pyExtra != null) this.pyExtra.setText(filled);
        if (out.length() > 0) {
            this.pyOutputPath = out;
            String note = this.pyHintPlain + "\nOutput file: " + out + "\nExtra args: " + filled;
            if (this.pyHint != null) this.pyHint.setText(hintHtml(note));
        }
        if (this.pyInputBtn != null) {
            this.pyInputBtn.setVisible(this.pyInputToken != null);
            if (this.pyInputToken != null) this.pyInputBtn.setText("Browse " + this.pyInputToken);
        }
    }

    /** Last WAV/MP3 imported as PyJav input; programs opened later still get it. */
    String audioInputPath;

    /** Imported WAV or MP3 becomes the input of the PyJav program, e.g. MidiDrumGen.java. */
    void useAudioInput(File file) {
        // Most programs (DrumMidi_CRT) read WAV only: an MP3 is given as a WAV made beside it.
        file = this.asWav(file);
        this.audioInputPath = file.getAbsolutePath();
        app.showView("py");
        this.setInputFile(file);
        app.setNow("PyJav input \u00b7 " + file.getName() + " \u00b7 run MidiDrumGen.java to make MIDI");
    }

    void browseInputFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(this.pyInputToken == null ? "Input file" : this.pyInputToken);
        chooser.setAcceptAllFileFilterUsed(true);
        if (chooser.showOpenDialog(app) != 0) return;
        File file = chooser.getSelectedFile();
        if (file == null) return;
        this.setInputFile(file);
    }

    File paramsFile() {
        return new File(new File(System.getProperty("user.home", "."), ".pulsekit"), "pyjav-params.properties");
    }

    /** Saved DrumMidi switches for a program, or null when none were saved. */
    String loadParams(String program) {
        if (program == null) return null;
        java.util.Properties props = new java.util.Properties();
        File f = this.paramsFile();
        if (!f.isFile()) return null;
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            props.load(in);
        } catch (Exception ignored) {
            return null;
        }
        return props.getProperty(program);
    }

    /** A program's Params put back as they were: `args`, or none saved (null). */
    void restoreParams(String program, String args) {
        if (args != null) {
            this.saveParams(program, args);
            return;
        }
        java.util.Properties props = new java.util.Properties();
        File f = this.paramsFile();
        if (!f.isFile()) return;
        try {
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                props.load(in);
            }
            props.remove(program);
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
                props.store(out, "PyJav Params per program");
            }
        } catch (Exception ignored) {
            // left as it is
        }
    }

    /** Back in the program's Params (opened by Process as a reference): what it does, once; and for which program. */
    Runnable paramsBack;
    String paramsBackFor;

    void setParamsBack(String program, Runnable back) {
        this.paramsBack = back;
        this.paramsBackFor = back == null ? null : program;
        this.showParamsBack();
    }

    /** The program page's Back: shown while Process as a reference's Back is for the program loaded. */
    javax.swing.JComponent pyBack;

    void showParamsBack() {
        if (this.pyBack != null) this.pyBack.setVisible(this.paramsBack != null && String.valueOf(app.pyName).equals(this.paramsBackFor));
    }

    /** Back (in the Params or on the program page): used once, then gone. */
    void runParamsBack() {
        Runnable r = this.paramsBack;
        this.setParamsBack(null, null);
        if (r != null) r.run();
    }

    static final String PARAMS_BACK = "Back";

    void saveParams(String program, String args) {
        java.util.Properties props = new java.util.Properties();
        File f = this.paramsFile();
        try {
            if (f.isFile()) {
                try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                    props.load(in);
                }
            }
            props.setProperty(program, args);
            // vst_render's kit names typed in the Params are listed (with their plugin) from now on, not only after a run.
            if ("vst_render.py".equals(program)) VstLists.rememberKits(args);
            f.getParentFile().mkdirs();
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
                props.store(out, "PyJav Params per program");
            }
        } catch (Exception ignored) {
            // kept in the args field for this session
        }
    }

    /** The loaded program's text, for its parameters: the listed program, the editor, or a .class/.jar's strings. */
    String programText() {
        String listed = app.programMenus.listedSourceToRun();
        String src = listed != null ? listed : (app.pyEditor != null ? app.pyEditor.getText() : "");
        return PyJavHints.programText(app.pyName, src, app.pyBytes);
    }

    /**
     * Params: the loaded program's parameters, read from its Usage line or argparse calls. A .wav,
     * .mp3 or .mid parameter gets a file button, anything else a text field. Switches are saved per
     * program; with Reset to defaults, and Reset to suggested values when the program has them.
     */
    /** This run's "Save this run into DB" (Params). */
    boolean saveRun;

    /** What Return opens (the Media browser that started ImageUpscaler), or null: the button is hidden. */
    Runnable returnTo;
    javax.swing.JComponent pyReturn;
    String returnFor;

    void setReturn(Runnable back) {
        this.setReturn("Return to Media browser", back);
    }

    /** Return: back to what opened this program, the button saying where ("Return to Prompts"). */
    void setReturn(String label, Runnable back) {
        this.returnTo = back;
        // It belongs to the program loaded now: another one loaded (from Recent, a script) drops it.
        this.returnFor = back == null ? null : app.pyName;
        if (this.pyReturn != null) {
            this.pyReturn.setVisible(back != null);
            if (label != null && this.pyReturn instanceof javax.swing.AbstractButton) ((javax.swing.AbstractButton) this.pyReturn).setText(label);
        }
    }

    void doReturn() {
        Runnable back = this.returnTo;
        this.setReturn(null);
        if (back != null) back.run();
    }

    /** ImageUpscaler with --output_dir original: the picture it made, copied into the input picture's folder; a line for the log, or "". */
    String copyToOriginal(JavaRun.Result r, java.util.List<String> argv) {
        int at = argv == null ? -1 : argv.indexOf("--output_dir");
        if (at < 0 || at + 1 >= argv.size() || !"original".equalsIgnoreCase(argv.get(at + 1).trim())) return "";
        JavaRun.FileOut made = PromptKeep.made(r);
        if (made == null) return "";
        File in = app.pyInputPath == null || app.pyInputPath.isEmpty() ? null : new File(app.pyInputPath);
        File folder = in == null ? null : in.getAbsoluteFile().getParentFile();
        if (folder == null || !folder.isDirectory()) return "Output folder: the input picture's folder is not known; " + made.name + " is in the program files folder";
        String stem = made.name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
        String ext = made.name.substring(stem.length());
        File f = new File(folder, made.name);
        for (int n = 1; f.exists(); n++) f = new File(folder, stem + " (" + n + ")" + ext);
        try {
            Files.write(f.toPath(), made.bytes);
            return "Output folder: copy saved as " + f.getPath();
        } catch (Exception ex) {
            return "Output folder: could not save a copy in " + folder.getPath() + (ex.getMessage() == null ? "" : " (" + ex.getMessage() + ")");
        }
    }

    /** True when Run must not go on: a run stores in the prompt library and the answer to "Are you sure…" was No. */
    boolean mustWait(String program, boolean running) {
        // Params always open; Run asks first only while a run stores in the prompt library.
        if (!running || !PendingOps.mustAsk(program)) return false;
        String text = PendingOps.askText(PendingOps.storingCount());
        int ans = JOptionPane.showConfirmDialog(app, text, "Run again?", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (ans == JOptionPane.YES_OPTION) return false;
        app.setNow("Not run: the current task is not complete");
        return true;
    }

    /** ImageUpscaler's input picture (the first argument that is a picture file): its --aspect suggestion, or null. */
    String[] aspectTip() {
        if (this.pyExtra == null) return null;
        for (String a : JavaRun.split(this.pyExtra.getText())) {
            if (a.startsWith("--")) continue;
            File f = new File(a);
            if (!f.isFile() || MediaDir.kind(f.getName()) != MediaDir.PICTURE) continue;
            int[] wh = UpscaleCheck.size(MediaDir.head(f));
            return wh == null ? null : UpscaleCheck.suggestAspect(wh[0], wh[1]);
        }
        return null;
    }

    void openParams() {
        final String program = app.pyName == null || app.pyName.isEmpty() ? "program" : app.pyName;
        if (this.mustWait(program, false)) return;
        final java.util.List<ProgramParams.Param> ps = ProgramParams.parse(this.programText());
        // vst_render: its map files and the kit names given before, to pick from.
        for (ProgramParams.Param p : ps) {
            if (p.token.equals("--map") || p.token.equals("--map2") || p.token.equals("--map3") || p.token.equals("--map4")) {
                String[][] maps = VstLists.mapChoices();
                if (maps[0].length > 0) {
                    p.choices = maps[0];
                    p.choiceValues = maps[1];
                }
            } else if (p.token.equals("--max_wait")) {
                // The longest Stop timer times now (Edit settings keeps each plugin's): what an empty field means.
                p.label = p.label + ". Longest Stop timer now: " + VstLists.longestLoads();
            } else if (p.token.startsWith("--kit_name")) {
                // Choose there is the pack and set chooser (KitChooser): shown even before any kit was named.
                String[] kits = VstLists.kitNames();
                p.choices = kits.length > 0 ? kits : new String[] {""};
            } else if (p.token.equals("--aspect") && "ImageUpscaler.java".equals(program)) {
                // ImageUpscaler: the shape suggested for the input picture, first in the list.
                String[] tip = this.aspectTip();
                if (tip != null && p.choices != null) {
                    java.util.List<String> labels = new java.util.ArrayList<String>(java.util.Arrays.asList(p.choices));
                    java.util.List<String> values = new java.util.ArrayList<String>(java.util.Arrays.asList(p.choiceValues != null ? p.choiceValues : p.choices));
                    int at = values.indexOf(tip[0]);
                    if (at >= 0) {
                        labels.remove(at);
                        values.remove(at);
                    }
                    labels.add(0, tip[0] + " (suggested)");
                    values.add(0, tip[0]);
                    p.choices = labels.toArray(new String[0]);
                    p.choiceValues = values.toArray(new String[0]);
                    p.hint = "suggested " + tip[0] + ": " + tip[1];
                }
            }
        }
        if (ps.isEmpty()) {
            JOptionPane.showMessageDialog(app, "No parameters found in " + program + ". A line such as\n"
                + "Usage: java Prog <input.wav> [song.mid] [--level N]\nin the program lists them here.",
                "Parameters \u00b7 " + program, JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        final String extra = this.pyExtra != null ? this.pyExtra.getText() : "";
        // Opened by Process as a reference: Back (once) closes these Params unsaved and picks the program again.
        // There until used or another program is loaded (the program page has it too).
        final Runnable back = program.equals(this.paramsBackFor) ? this.paramsBack : null;
        final boolean[] wentBack = {false};
        final String[] values = ProgramParams.values(ps, this.loadParams(program), extra);
        for (int i = 0; i < ps.size(); i++) {
            ProgramParams.Param p = ps.get(i);
            if (p.flag || p.output) continue;
            String input = app.pyInputPath;
            if (values[i].length() == 0 && input != null && ProgramParams.isAudio(p)
                && input.toLowerCase().matches(".*\\.(wav|wave|mp3)$")) values[i] = input;
            break;
        }
        // Rows left out of the run (their Use box unticked) keep their files beside the Params.
        final java.util.Set<String> off = new java.util.LinkedHashSet<String>();
        java.util.Map<String, String> offValues = ProgramParams.offValues(ps, this.loadParams(program + ProgramParams.OFF_KEY));
        for (int i = 0; i < ps.size(); i++) {
            String kept = offValues.get(ps.get(i).token);
            if (kept == null || !ProgramParams.canTurnOff(ps.get(i))) continue;
            values[i] = kept;
            off.add(ps.get(i).token);
        }
        final javax.swing.JCheckBox[] uses = new javax.swing.JCheckBox[ps.size()];
        // vst_render: its folder rows pick from every folder used before (the ones set now among them), and
        // a session (Save session, the sessions list) sets its rows through these setters.
        final boolean vst = "vst_render.py".equals(program);
        final java.util.Map<Integer, java.util.function.Consumer<String>> setters = new java.util.HashMap<Integer, java.util.function.Consumer<String>>();
        if (vst) for (int i = 0; i < ps.size(); i++) VstSessions.rememberFolder(ps.get(i).token, values[i]);
        final String[] before = values.clone();
        // The file rows' labels: a video picked for a picture row fills it (and an empty second picture row) with its frames.
        final JLabel[] fileLabels = new JLabel[ps.size()];
        final JTextField[] fields = new JTextField[ps.size()];
        // A prompt or system text: a wrapping area of a few lines that scrolls.
        final javax.swing.JTextArea[] areas = new javax.swing.JTextArea[ps.size()];
        // A definitions file (ParamDefs) fills several rows: the Params' rows kept for it.
        this.shownParams = ps;
        this.shownFields = fields;
        this.shownValues = values;
        this.shownAreas = areas;
        // On/off switches (DrumMidi's --no-hpss and --no-cymbals) are checkboxes.
        final javax.swing.JCheckBox[] checks = new javax.swing.JCheckBox[ps.size()];
        this.shownChecks = checks;
        JPanel form = new JPanel(new GridLayout(0, 2, 8, 6));
        // Where each row's label and field start in the form (vst_render's rows then go onto its tabs).
        final int[] rowStarts = new int[ps.size()];
        for (int i = 0; i < ps.size(); i++) {
            final ProgramParams.Param p = ps.get(i);
            final int index = i;
            rowStarts[i] = form.getComponentCount();
            JLabel rowLabel = new JLabel(p.flag ? p.label + "  " + p.token : p.label + (p.optional ? "  (optional)" : ""));
            if (ParamsClip.has(program, p)) {
                // The prompt's and the LoRAs' Copy, Paste and Send to another Sogni program, after the label.
                JPanel withClip = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 2, 0));
                withClip.add(rowLabel);
                for (JButton b : this.clipButtons(program, p.token, () -> areas[index] != null ? areas[index] : fields[index])) withClip.add(b);
                // The prompt's ★ (a favourite section) and G (a section in a group): the entries as they are now.
                if (p.token.equals("--prompt")) for (JButton b : this.markButtons(SogniSections.app(program), ps, fields, areas)) withClip.add(b);
                // SC: Section Collection (the program's sections in groups).
                if (p.token.equals("--prompt") && SogniSections.shown(program)) {
                    final JButton sc = new JButton(SectionCollection.BUTTON);
                    sc.setName("params-collection");
                    sc.setToolTipText(SectionCollection.BUTTON_TIP);
                    sc.setMargin(new java.awt.Insets(1, 4, 1, 4));
                    // (The LoRAs row as it is now: Add new section lists it first.)
                    sc.addActionListener(e -> {
                        String loras = "";
                        for (int k = 0; k < ps.size(); k++) {
                            if (!ps.get(k).token.equals("--loras")) continue;
                            if (areas[k] != null) loras = ProgramParams.oneLine(areas[k].getText());
                            else if (fields[k] != null) loras = fields[k].getText();
                        }
                        SectionCollectionWindow.show(sc, SogniSections.app(program), loras, ps);
                    });
                    withClip.add(sc);
                }
                form.add(withClip);
            } else {
                form.add(rowLabel);
            }
            if (p.output && !p.optional) {
                form.add(new JLabel("Named by PyJav from the input file"));
                continue;
            }
            if (p.flag && !p.takesValue) {
                javax.swing.JCheckBox check = new javax.swing.JCheckBox("On", DrumMidiArgs.on(values[i]));
                check.setName("params-check:" + p.token);
                checks[i] = check;
                if (p.more != null) {
                    // The checkbox and its Word list button (a popup with the list, Close).
                    JPanel row = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
                    row.add(check);
                    JButton more = new JButton(TextReady.WORD_LIST);
                    more.setName("params-more:" + p.token);
                    final String title = p.moreTitle, text = p.more;
                    more.addActionListener(ev -> {
                        javax.swing.JTextArea area = new javax.swing.JTextArea(text, 18, 48);
                        area.setLineWrap(true);
                        area.setWrapStyleWord(true);
                        area.setEditable(false);
                        area.setCaretPosition(0);
                        JOptionPane.showOptionDialog(more, new javax.swing.JScrollPane(area), title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, new Object[] {"Close"}, "Close");
                    });
                    row.add(more);
                    form.add(row);
                    continue;
                }
                form.add(check);
                continue;
            }
            if (p.loraOff) {
                form.add(this.loraOffBox(p, ps, values, fields, areas, i));
                continue;
            }
            if (p.dropdown && p.choices != null && p.choices.length > 0) {
                form.add(this.dropdown(p, values[i], fields, i));
                continue;
            }
            if (p.dir && p.typed) {
                // A folder as a path to write on (vst_render's --zip_outdir): Browse puts the picked
                // folder's full path in the field; % codes and the like can then be added to it.
                JPanel row = new JPanel(new BorderLayout(6, 0));
                // vst_render: an editable list of the folders used before (% codes can still be typed).
                final javax.swing.JComboBox<String> used = vst && VstSessions.folderKey(p.token) != null
                    ? new javax.swing.JComboBox<String>(VstSessions.folders(p.token).toArray(new String[0])) : null;
                if (used != null) {
                    used.setEditable(true);
                    used.setName("params-folders:" + p.token);
                    used.setSelectedItem(values[i]);
                }
                final javax.swing.JTextField path = used != null ? (javax.swing.JTextField) used.getEditor().getEditorComponent() : new javax.swing.JTextField(values[i], 30);
                if (used != null) path.setText(values[i]);
                path.setName("params-dir-text:" + p.token);
                path.setToolTipText(p.hint);
                path.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                    void keep() {
                        values[index] = path.getText().trim();
                    }

                    public void insertUpdate(javax.swing.event.DocumentEvent e) {
                        keep();
                    }

                    public void removeUpdate(javax.swing.event.DocumentEvent e) {
                        keep();
                    }

                    public void changedUpdate(javax.swing.event.DocumentEvent e) {
                        keep();
                    }
                });
                JButton browse = new JButton("Browse");
                browse.setName("params-dir:" + p.token);
                browse.addActionListener(e -> {
                    String[] had = path.getText().trim().isEmpty() ? new String[0] : path.getText().trim().split("\\s*;\\s*");
                    // The folder picked (the Media browser's Use this folder, or Other…: the system's chooser) into the field.
                    java.util.function.Consumer<File> put = f -> {
                        String picked = f.getAbsolutePath();
                        // Several folders (the benches' input folders): the one picked added to them, once.
                        String v = p.several ? ParamsFolders.add(path.getText(), picked) : picked;
                        if (used != null) used.setSelectedItem(v);
                        path.setText(v);
                    };
                    app.mediaBrowser.chooseFolder(put, () -> {
                        JFileChooser chooser = new JFileChooser(startFolder(had.length > 0 ? had[had.length - 1] : path.getText()));
                        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                        chooser.setDialogTitle("Directory");
                        if (chooser.showOpenDialog(app) == JFileChooser.APPROVE_OPTION) put.accept(chooser.getSelectedFile());
                    });
                });
                row.add(browse, BorderLayout.WEST);
                row.add(used != null ? used : path, BorderLayout.CENTER);
                JButton clear = new JButton("Clear");
                clear.setName("params-clear:" + p.token);
                clear.addActionListener(e -> path.setText(""));
                setters.put(i, v -> {
                    if (used != null) used.setSelectedItem(v);
                    path.setText(v);
                });
                row.add(clear, BorderLayout.EAST);
                form.add(this.withUse(p, i, row, path, uses, off));
                continue;
            }
            if (p.dir) {
                // A folder (MediaBrowser's directory): Browse picks it and opens the Media browser on it.
                JPanel row = new JPanel(new BorderLayout(6, 0));
                // Empty: the folder the Media browser last opened.
                // (A folder switch, as Midi2HydroPattern's --dir, stays empty until one is picked.)
                if (values[i].length() == 0 && !p.flag) {
                    MediaBrowser.loadLoop();
                    values[i] = MediaDir.lastRoot;
                }
                final JLabel chosen = new JLabel(MediaDir.label(values[i]));
                chosen.setName("params-chosen:" + p.token);
                // vst_render: the folder picked from a list of every folder used before (full paths, the
                // last used first; "None" for none); Browse adds one. The label is then not shown, but
                // what sets it (Browse, Clear, a playlist) moves the list too.
                final javax.swing.JComboBox<String> used = vst && p.flag && VstSessions.folderKey(p.token) != null ? new javax.swing.JComboBox<String>() : null;
                if (used != null) {
                    used.setName("params-folders:" + p.token);
                    used.addItem("");
                    for (String f : VstSessions.folders(p.token)) used.addItem(f);
                    used.setRenderer(new javax.swing.DefaultListCellRenderer() {
                        @Override
                        public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int at, boolean sel, boolean focus) {
                            String v = value == null ? "" : value.toString();
                            return super.getListCellRendererComponent(list, v.isEmpty() ? "None" : v, at, sel, focus);
                        }
                    });
                    final boolean[] syncing = {false};
                    Runnable follow = () -> {
                        if (syncing[0]) return;
                        syncing[0] = true;
                        String v = values[index];
                        if (v.length() > 0 && ((javax.swing.DefaultComboBoxModel<String>) used.getModel()).getIndexOf(v) < 0) used.insertItemAt(v, 1);
                        used.setSelectedItem(v);
                        syncing[0] = false;
                    };
                    follow.run();
                    chosen.addPropertyChangeListener("text", e -> follow.run());
                    used.addActionListener(e -> {
                        if (syncing[0]) return;
                        Object v = used.getSelectedItem();
                        values[index] = v == null ? "" : v.toString();
                        syncing[0] = true;
                        chosen.setText(MediaDir.label(values[index]));
                        syncing[0] = false;
                    });
                    setters.put(i, v -> {
                        values[index] = v;
                        chosen.setText(MediaDir.label(v));
                        follow.run();
                    });
                }
                JButton browse = new JButton("Browse");
                browse.setName("params-dir:" + p.token);
                browse.addActionListener(e -> {
                    // The folder picked (the Media browser's Use this folder, or Other…: the system's chooser).
                    java.util.function.Consumer<File> put = picked -> {
                        values[index] = picked.getAbsolutePath();
                        chosen.setText(MediaDir.label(values[index]));
                        if (!p.flag) app.mediaBrowser.open(picked);
                    };
                    app.mediaBrowser.chooseFolder(put, () -> {
                        JFileChooser chooser = new JFileChooser(startFolder(values[index]));
                        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                        chooser.setDialogTitle("Directory");
                        if (chooser.showOpenDialog(app) == JFileChooser.APPROVE_OPTION) put.accept(chooser.getSelectedFile());
                    });
                });
                if (p.pls) {
                    // A playlist (.pls) in place of the folder: one of Pulsekit's playlists.
                    JPanel picks = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
                    picks.add(browse);
                    picks.add(playlistButton(p, values, index, chosen));
                    row.add(picks, BorderLayout.WEST);
                } else row.add(browse, BorderLayout.WEST);
                row.add(used != null ? used : chosen, BorderLayout.CENTER);
                if (p.flag) {
                    // Clear: a folder switch (CutWav's and SplitWav's --dir) goes back to unset, so one file is processed.
                    JButton clear = new JButton("Clear");
                    clear.setName("params-clear:" + p.token);
                    clear.addActionListener(e -> {
                        values[index] = "";
                        chosen.setText(MediaDir.label(values[index]));
                    });
                    row.add(clear, BorderLayout.EAST);
                }
                form.add(this.withUse(p, i, row, used != null ? used : chosen, uses, off));
                continue;
            }
            if (p.isFile()) {
                JPanel row = new JPanel(new BorderLayout(6, 0));
                final JLabel chosen = new JLabel(values[i].length() == 0 ? "None" : new File(values[i]).getName());
                chosen.setName("params-chosen:" + p.token);
                fileLabels[i] = chosen;
                final JButton[] rowEdit = new JButton[1];
                JButton pick = new JButton(p.plugin ? "Choose plugin" : "any".equals(p.ext) ? "Choose file" : "Choose ." + p.ext);
                pick.setName("params-file:" + p.token);
                // A VST plugin: the system's chooser in the VST folders; a .vst3 bundle folder can be picked as it is.
                if (p.plugin) pick.addActionListener(e -> {
                    // The folder Choose plugin was last in (whichever row), else the row's plugin's folder, else the usual VST folder.
                    File start = lastChooseFolder();
                    if (start == null) start = values[index].length() > 0 ? new File(values[index]).getParentFile() : lastVstFolder();
                    JFileChooser chooser = new JFileChooser(start);
                    chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
                    chooser.setDialogTitle("Plugin (.dll, .vst3, .clap, .lv2) or SoundFont (.sf2, .sfz)");
                    int answer = chooser.showOpenDialog(app);
                    // Where it was left, picked or not: the next Choose plugin opens there.
                    rememberChooseFolder(chooser.getCurrentDirectory());
                    if (answer != JFileChooser.APPROVE_OPTION) return;
                    values[index] = chooser.getSelectedFile().getAbsolutePath();
                    chosen.setText(chooser.getSelectedFile().getName());
                    rememberVstFolder(chooser.getSelectedFile().getParentFile());
                    rememberChooseFolder(chooser.getSelectedFile().getParentFile());
                    this.editRow = rowEdit[0];
                    this.dllNotice(pick, chooser.getSelectedFile());
                    this.editRow = null;
                    this.kitForPlugin(pick, p.token, values[index]);
                });
                // Choose file: the Media browser (Recent MB folder, Download, favourites); Other… is the system's chooser.
                // Each row's Choose file opens where its own last file was (Reference image 1 and 2 apart).
                else pick.addActionListener(e -> app.mediaBrowser.chooseFor(p.token, f -> this.assignFile(ps, values, index, fileLabels, f.getAbsolutePath(), null), () -> {
                    JFileChooser chooser = new JFileChooser(values[index].length() > 0 ? new File(values[index]).getParentFile() : null);
                    String[] exts = "mid".equals(p.ext) ? new String[] {"mid", "midi", "h2song", "h2pattern", "rpp"} : "wav".equals(p.ext) ? new String[] {"wav", "wave"}
                        : "sf2".equals(p.ext) ? new String[] {"sf2", "sfz", "zip", "gz", "tgz", "tar"}
                        : p.pls ? new String[] {p.ext, "pls"} : new String[] {p.ext};
                    if (!"any".equals(p.ext)) chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("." + p.ext + " files", exts));
                    if (chooser.showOpenDialog(app) != JFileChooser.APPROVE_OPTION) return;
                    this.assignFile(ps, values, index, fileLabels, chooser.getSelectedFile().getAbsolutePath(), null);
                }, ProgramParams.previewsPicture(p)));
                if (p.newChat) {
                    // SogniChat: New chat leaves the saved chat out, so the next run starts afresh.
                    JButton fresh = new JButton("New chat");
                    fresh.setName("params-newchat:" + p.token);
                    fresh.addActionListener(e -> {
                        values[index] = "";
                        chosen.setText("None");
                    });
                    JPanel picks = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
                    picks.add(pick);
                    picks.add(fresh);
                    row.add(picks, BorderLayout.WEST);
                } else if (p.refs) {
                    // A file can also come from the prompt library (its reference or result files); greyed when it has none.
                    // An audio row lists only sound files (DrumMidi's input also MIDI files, played with the kit to a WAV),
                    // a MIDI row only MIDI files.
                    final boolean midiAsAudio = p.midiAsAudio;
                    final String only = midiAsAudio ? PromptDb.SOUNDS_OR_MIDIS
                        : p.join || "mp4".equals(p.ext) ? PromptDb.VIDEOS
                        : ProgramParams.isAudio(p) ? PromptDb.SOUNDS : "mid".equals(p.ext) ? PromptDb.MIDIS : null;
                    JButton db = new JButton("Browse DB");
                    db.setName("params-db:" + p.token);
                    db.setEnabled(!PromptDb.allFiles(only).isEmpty());
                    db.addActionListener(e -> app.promptDb.browse(only, (picked, file) -> {
                        if (midiAsAudio) {
                            app.promptDb.useAsAudio(picked, file, values, index, chosen);
                        } else {
                            this.assignFile(ps, values, index, fileLabels, file.getAbsolutePath(), picked + " \u00b7 from DB");
                        }
                    }));
                    JPanel picks = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
                    picks.add(pick);
                    picks.add(db);
                    // A picture row: Recent, the reference pictures used last as small thumbnails.
                    if (ProgramParams.previewsPicture(p)) {
                        JButton recent = new JButton(RecentRefs.RECENT);
                        recent.setName("params-recent:" + p.token);
                        recent.addActionListener(e -> this.recentRefs(recent, ps, values, index, fileLabels));
                        picks.add(recent);
                    }
                    picks.add(this.clearButton(p, values, index, chosen));
                    row.add(picks, BorderLayout.WEST);
                } else {
                    JPanel picks = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
                    picks.add(pick);
                    if (p.pls) picks.add(playlistButton(p, values, index, chosen));
                    if (p.plugin) {
                        // (The Plugins list is beside Plugin folders, below: Use as… puts a plugin on any row.)
                        // Edit settings: the chosen plugin's own window (load a kit or patch, close it): kept for its runs,
                        // as the Plugins list's Edit settings does, without going there.
                        JButton editSettings = new JButton("Edit settings");
                        rowEdit[0] = editSettings;
                        this.editButtons.put(p.token, editSettings);
                        editSettings.setName("params-plugin-edit:" + p.token);
                        editSettings.setToolTipText("Opens the plugin's window: its kit or patch is kept for vst_render's runs");
                        // Stop timer: pressed when the kit has loaded (its load time is how long a test waits for it).
                        final JButton stopTimer = PluginsList.stopTimerButton("params-plugin-timer:" + p.token);
                        editSettings.addActionListener(e -> {
                            if (values[index].length() == 0 || !new File(values[index]).exists()) {
                                app.setNow("Choose a plugin first (" + p.token + ")");
                                return;
                            }
                            File plug = new File(values[index]);
                            this.pluginChecked(p.token);
                            // No kit name on the row: asked when the window is closed (the kit is picked in the plugin's own
                            // list), and the settings then kept under it too.
                            final java.util.List<String> kitNow = rowKit(ps, values, this.shownParams == ps ? this.shownFields : null, p.token);
                            final boolean nameAfter = kitNow.isEmpty();
                            // The kit named's settings as they are now: put back if the kit loaded turns out to be another.
                            final java.util.Map<String, byte[]> kept = nameAfter ? null : keptKitFiles(plug, kitNow.get(1));
                            if (DllInfo.BRIDGED.equals(DllInfo.problem(plug)) || DllInfo.isLv2(plug)) carlaRack();
                            editSettings.setEnabled(false);
                            stopTimer.setEnabled(true);
                            stopTimer.setText("Stop timer");
                            app.setNow(PluginsList.testing(plug, true));
                            final javax.swing.Timer tick = PluginsList.ticker(pr -> app.setNow("Edit settings \u00b7 " + plug.getName() + ": " + pr));
                            // The row's kit name: its settings saved for that kit (one plugin, a kit a row).
                            PluginsList.test(this, plug, true, rowKit(ps, values, this.shownParams == ps ? this.shownFields : null, p.token), log -> {
                                tick.stop();
                                editSettings.setEnabled(true);
                                stopTimer.setEnabled(false);
                                app.setNow(PluginsList.summary(log));
                                // The kit's name, asked now that it was picked in the window: the settings kept under it too.
                                if (nameAfter) this.nameSavedKit(editSettings, ps, p.token, plug, log);
                                else this.confirmSavedKit(editSettings, ps, p.token, plug, log, kitNow.get(1), kept);
                                // What it came to, always in a window: why it did not open (a 32-bit plugin without Carla,
                                // not a plugin...), else what was saved (and where Carla's project is, for a 32-bit one).
                                String failed = PluginsList.failed(log);
                                pluginTestSaid = failed == null ? "" : failed;
                                // A plugin tested before: its settings saved, said in the status line only (Test shows the result).
                                if (PluginsList.lastEditQuiet) app.setNow("Edit settings \u00b7 " + plug.getName() + ": settings saved \u00b7 " + PluginsList.summary(log).split("\n")[0]);
                                else if (!pluginTestQuiet)
                                    JOptionPane.showMessageDialog(editSettings, PluginsList.result(plug, true, log), "Edit settings \u00b7 " + plug.getName(),
                                        failed != null ? JOptionPane.WARNING_MESSAGE : JOptionPane.PLAIN_MESSAGE);
                            });
                        });
                        picks.add(editSettings);
                        picks.add(stopTimer);
                        // Test: the plugin plays the test beat (its own window not opened); says whether it plays drums.
                        JButton test = new JButton("Test");
                        test.setName("params-plugin-test:" + p.token);
                        test.setToolTipText("Plays the test beat through this plugin and says whether its drums are heard");
                        test.addActionListener(e -> this.testPluginRow(test, ps, values, p.token, values[index]));
                        picks.add(test);
                    }
                    picks.add(this.clearButton(p, values, index, chosen));
                    row.add(picks, BorderLayout.WEST);
                }
                row.add(chosen, BorderLayout.CENTER);
                // Plugin 1 to 4: a plugin dragged from Favourites or Recently used lands here.
                if (p.plugin && p.token.matches("--plugin\\d?")) {
                    javax.swing.TransferHandler drop = this.pluginDrop(ps, values, fileLabels, uses, p.token);
                    row.setTransferHandler(drop);
                    chosen.setTransferHandler(drop);
                }
                if ("mid".equals(p.ext)) {
                    // DrumMidi's MIDI is kept with the file set it made (source.mid), not as a file to browse to.
                    JButton fromSet = new JButton("From file set");
                    fromSet.setName("params-fileset:" + p.token);
                    fromSet.addActionListener(e -> {
                        String path = this.pickFileSetMidi();
                        if (path == null) return;
                        values[index] = path;
                        chosen.setText(new File(path).getName());
                    });
                    row.add(fromSet, BorderLayout.EAST);
                }
                if (ProgramParams.previewsPicture(p)) {
                    // Preview: a thumbnail of the picked picture pops up; greyed while no picture is picked.
                    final JButton preview = new JButton("Preview");
                    preview.setName("params-preview:" + p.token);
                    preview.setEnabled(ProgramParams.isPicture(values[i]));
                    chosen.addPropertyChangeListener("text", e -> preview.setEnabled(ProgramParams.isPicture(values[index])));
                    // The preview has Upscale and Crop, and says when upscaling or cropping could be needed.
                    preview.addActionListener(e -> this.previewPicture(values[index], f -> this.assignFile(ps, values, index, fileLabels, f.getAbsolutePath(), null)));
                    // Crop: the picture with the crop frame on; its menu has Use the crop in this row (upscale asked when needed).
                    final JButton crop = new JButton(CropBox.CROP_ROW);
                    crop.setName("params-crop:" + p.token);
                    crop.setEnabled(ProgramParams.isPicture(values[i]));
                    chosen.addPropertyChangeListener("text", e -> crop.setEnabled(ProgramParams.isPicture(values[index])));
                    crop.addActionListener(e -> this.cropPicture(values[index], f -> this.assignFile(ps, values, index, fileLabels, f.getAbsolutePath(), null)));
                    JPanel looks = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 4, 0));
                    looks.add(preview);
                    looks.add(crop);
                    row.add(looks, BorderLayout.EAST);
                }
                if (p.join) {
                    // SogniVideo's Join with this video: the file buttons work only when it is ticked;
                    // unticked leaves the video out. PyJav unticks it after every run.
                    final javax.swing.JCheckBox join = new javax.swing.JCheckBox("Join with this video", values[i].length() > 0);
                    join.setName("params-join:" + p.token);
                    final List<JButton> buttons = new java.util.ArrayList<JButton>();
                    collectButtons(row, buttons);
                    final boolean[] usable = new boolean[buttons.size()];
                    for (int b = 0; b < buttons.size(); b++) usable[b] = buttons.get(b).isEnabled();
                    final Runnable paint = () -> {
                        for (int b = 0; b < buttons.size(); b++) buttons.get(b).setEnabled(join.isSelected() && usable[b]);
                    };
                    join.addActionListener(e -> {
                        if (!join.isSelected()) {
                            values[index] = "";
                            chosen.setText("None");
                        }
                        paint.run();
                    });
                    paint.run();
                    // The checkbox takes the place of the row's label.
                    form.remove(form.getComponentCount() - 1);
                    form.add(join);
                    JPanel holder = new JPanel(new BorderLayout());
                    holder.add(row, BorderLayout.CENTER);
                    form.add(holder);
                    continue;
                }
                form.add(this.withUse(p, i, row, chosen, uses, off));
                continue;
            }
            if (ProgramParams.longText(p)) {
                javax.swing.JTextArea area = new javax.swing.JTextArea(values[i], 3, 24);
                area.setLineWrap(true);
                area.setWrapStyleWord(true);
                area.setName("params-field:" + p.token);
                if (p.hint.length() > 0) area.setToolTipText(p.hint);
                // Right click or a long press: Select all, Cut, Copy, Paste (as on the phone).
                TextMenu.attach(area);
                areas[i] = area;
                if (ProgramParams.promptFromFile(p)) {
                    // The prompt from a text file (an Answer Prompt 1.txt made by Extract prompt): Select file or Browse DB.
                    JPanel holder = new JPanel(new BorderLayout(0, 4));
                    holder.add(new javax.swing.JScrollPane(area), BorderLayout.CENTER);
                    JPanel picks = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
                    JButton select = new JButton("Select file");
                    select.setName("params-prompt-file:" + p.token);
                    select.addActionListener(e -> {
                        JFileChooser chooser = selectChooser();
                        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Text files", "txt", "text", "md", "prompt"));
                        if (chooser.showOpenDialog(app) != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) return;
                        selected(chooser.getSelectedFile());
                        this.promptFrom(area, chooser.getSelectedFile());
                    });
                    JButton db = new JButton("Browse DB");
                    db.setName("params-prompt-db:" + p.token);
                    db.setEnabled(!PromptDb.allFiles(PromptDb.TEXTS).isEmpty());
                    db.addActionListener(e -> {
                        // A prompt is a text file: Browse DB starts on T.
                        DbFilter.current = "T";
                        app.promptDb.browse(PromptDb.TEXTS, (picked, file) -> this.promptFrom(area, file));
                    });
                    // Browse prompts: a prompt from the prompt library, by category.
                    JButton prompts = new JButton("Browse prompts");
                    prompts.setName("params-prompt-browse:" + p.token);
                    prompts.addActionListener(e -> PromptBrowser.show(app, (title, text) -> {
                        area.setText(text);
                        area.setCaretPosition(0);
                    }));
                    // Recent prompts: the six used last with this program, one picked into the field.
                    JButton recent = new JButton(PromptHistory.RECENT + " \u25be");
                    recent.setName("params-prompt-recent:" + p.token);
                    recent.addActionListener(e -> {
                        java.util.List<String> got = PromptHistory.recent(PromptDb.dir(), program);
                        if (got.isEmpty()) {
                            app.setNow("No prompts run with " + program + " yet");
                            return;
                        }
                        javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
                        for (final String one : got) {
                            javax.swing.JMenuItem item = new javax.swing.JMenuItem(PromptHistory.label(one));
                            item.addActionListener(ev -> {
                                area.setText(one);
                                area.setCaretPosition(0);
                            });
                            m.add(item);
                        }
                        MenuCancel.add(m);
                        lastRecent = m;
                        m.show(recent, 0, recent.getHeight());
                    });
                    picks.add(select);
                    picks.add(db);
                    picks.add(prompts);
                    picks.add(recent);
                    if (SogniSections.shown(program)) {
                        // Browse sections: the program's saved Params (Save at the bottom), one picked into the rows.
                        JButton sections = new JButton(SogniSections.BROWSE);
                        sections.setName("params-sections:" + p.token);
                        sections.addActionListener(e -> this.browseSections(sections, SogniSections.app(program), ps, fields, areas));
                        picks.add(sections);
                    }
                    holder.add(picks, BorderLayout.SOUTH);
                    form.add(holder);
                    continue;
                }
                if (Chain.batchTextRow(p)) {
                    // Batch prompt's text: typed, or from a text file (Select file) or a saved section (Browse sections).
                    JPanel holder = new JPanel(new BorderLayout(0, 4));
                    holder.add(new javax.swing.JScrollPane(area), BorderLayout.CENTER);
                    JPanel picks = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
                    JButton select = new JButton("Select file");
                    select.setName("params-batch-file:" + p.token);
                    select.addActionListener(e -> {
                        String t = this.pickFileText(select);
                        if (t != null) area.setText(t);
                    });
                    JButton secs = new JButton(Chain.BROWSE_SECTIONS);
                    secs.setName("params-batch-sections:" + p.token);
                    secs.addActionListener(e -> {
                        String t = this.pickSectionText(secs);
                        if (t != null) area.setText(t);
                    });
                    picks.add(select);
                    picks.add(secs);
                    holder.add(picks, BorderLayout.SOUTH);
                    form.add(holder);
                    continue;
                }
                form.add(new javax.swing.JScrollPane(area));
                continue;
            }
            if (p.token.equals(BatchInput.TOKEN)) {
                // Batch log (SogniChat): Use, Pick (All batch logs or one); what is picked, and its texts counted (and those unprocessed).
                final int at = i;
                final JLabel chosen = new JLabel(BatchInput.label(values[i]));
                chosen.setName("params-chosen:" + p.token);
                final JLabel counts = new JLabel(BatchInput.count(new File(System.getProperty("user.home"), ".pulsekit"), values[i]));
                counts.setName("params-batch-counts:" + p.token);
                JButton pick = new JButton("Pick");
                pick.setName("params-from-batch:" + p.token);
                pick.addActionListener(e -> {
                    java.util.List<Object[]> logs = ChatFolder.batchTexts();
                    if (logs.isEmpty()) {
                        JOptionPane.showMessageDialog(pick, fromBatchSaid = "No batch log has text files");
                        return;
                    }
                    String[] rows = new String[logs.size() + 1];
                    rows[0] = ChatFolder.allLabel(logs);
                    for (int k = 0; k < logs.size(); k++) rows[k + 1] = ChatFolder.batchLabel(logs.get(k));
                    Object got = fromBatchAnswer != null ? rows[fromBatchAnswer.intValue()]
                        : JOptionPane.showInputDialog(pick, "Input: which batch log's texts?", ChatFolder.FROM_BATCH, JOptionPane.PLAIN_MESSAGE, null, rows, rows[0]);
                    if (got == null) return;
                    int w = java.util.Arrays.asList(rows).indexOf(got);
                    values[at] = w == 0 ? BatchInput.ALL : BatchInput.valueOf(logs.get(w - 1));
                    chosen.setText(BatchInput.label(values[at]));
                    counts.setText(BatchInput.count(new File(System.getProperty("user.home"), ".pulsekit"), values[at]));
                    fromBatchSaid = "Batch log: " + chosen.getText();
                    // (Picked: this row used, the Input folder not.)
                    if (uses[at] != null && !uses[at].isSelected()) uses[at].doClick();
                });
                // Reset processed: the picked texts unprocessed again (the next Runs sort them again).
                JButton reset = new JButton("Reset processed");
                reset.setName("params-reset-done:" + p.token);
                reset.addActionListener(e -> {
                    File base = new File(System.getProperty("user.home"), ".pulsekit");
                    String sel = values[at];
                    if (sel == null || sel.trim().isEmpty()) {
                        JOptionPane.showMessageDialog(reset, fromBatchSaid = "Reset processed: no batch log picked");
                        return;
                    }
                    int n = BatchInput.processed(base, sel);
                    boolean go = n > 0 && (resetSure != null ? resetSure.booleanValue()
                        : JOptionPane.showConfirmDialog(reset, BatchInput.resetAsk(base, sel), "Reset processed", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION);
                    if (n == 0 && resetSure == null) JOptionPane.showMessageDialog(reset, BatchInput.resetAsk(base, sel));
                    if (!go) return;
                    int gone = BatchInput.reset(base, sel);
                    fromBatchSaid = "Reset processed: " + gone + (gone == 1 ? " text" : " texts") + " unprocessed again";
                    counts.setText(BatchInput.count(base, sel));
                });
                JPanel buttons = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
                buttons.add(pick);
                buttons.add(reset);
                JPanel row = new JPanel(new BorderLayout(6, 0));
                row.add(buttons, BorderLayout.WEST);
                row.add(chosen, BorderLayout.CENTER);
                row.add(counts, BorderLayout.SOUTH);
                form.add(this.withUse(p, i, row, chosen, uses, off));
                continue;
            }
            JTextField field = new JTextField(values[i], 10);
            field.setName("params-field:" + p.token);
            if (p.hint.length() > 0) field.setToolTipText("Default: " + p.hint);
            TextMenu.attach(field);
            fields[i] = field;
            if (p.activityWindow) {
                // Activities' Config: its list (ticked: selected), Add, Edit and Delete.
                final JLabel shownA = new JLabel(ProgramParams.activitiesSummary(field.getText()));
                shownA.setName("params-activities-shown:" + p.token);
                JButton cfgA = new JButton("Config\u2026");
                cfgA.setName("params-activities-config:" + p.token);
                cfgA.addActionListener(e -> {
                    final java.util.List<ProgramParams.Role> roles = ProgramParams.activities(field.getText());
                    final javax.swing.DefaultListModel<String> model = new javax.swing.DefaultListModel<String>();
                    final javax.swing.JList<String> list = new javax.swing.JList<String>(model);
                    list.setName("params-activities-list");
                    list.setVisibleRowCount(16);
                    final Runnable fill = () -> {
                        model.clear();
                        java.util.List<Integer> on = new java.util.ArrayList<Integer>();
                        for (int k = 0; k < roles.size(); k++) {
                            model.addElement(roles.get(k).label());
                            if (roles.get(k).on) on.add(k);
                        }
                        int[] sel = new int[on.size()];
                        for (int k = 0; k < sel.length; k++) sel[k] = on.get(k);
                        list.setSelectedIndices(sel);
                    };
                    fill.run();
                    JPanel pane = new JPanel(new BorderLayout(4, 4));
                    pane.add(new JLabel("Each character gets one of the selected (ticked) activities; Ctrl-click to select more."), BorderLayout.NORTH);
                    pane.add(new javax.swing.JScrollPane(list), BorderLayout.CENTER);
                    JPanel btns = new JPanel();
                    JButton add = new JButton("Add"), edit = new JButton("Edit"), del = new JButton("Delete");
                    java.util.function.Consumer<ProgramParams.Role> ask = r -> {
                        JTextField nm = new JTextField(r.name, 20);
                        JPanel q = new JPanel(new java.awt.GridLayout(0, 1, 2, 2));
                        q.add(nm);
                        if (JOptionPane.showConfirmDialog(cfgA, q, "Activity", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                        r.name = nm.getText().trim();
                    };
                    final Runnable keepSel = () -> {
                        for (int k = 0; k < roles.size(); k++) roles.get(k).on = list.isSelectedIndex(k);
                    };
                    add.addActionListener(x -> {
                        keepSel.run();
                        ProgramParams.Role r = new ProgramParams.Role("", "", true);
                        ask.accept(r);
                        if (!r.name.isEmpty()) roles.add(r);
                        fill.run();
                    });
                    edit.addActionListener(x -> {
                        int at = list.getLeadSelectionIndex();
                        keepSel.run();
                        if (at >= 0 && at < roles.size()) ask.accept(roles.get(at));
                        fill.run();
                    });
                    del.addActionListener(x -> {
                        int at = list.getLeadSelectionIndex();
                        keepSel.run();
                        if (at >= 0 && at < roles.size()) roles.remove(at);
                        fill.run();
                    });
                    btns.add(add);
                    btns.add(edit);
                    btns.add(del);
                    pane.add(btns, BorderLayout.SOUTH);
                    if (JOptionPane.showConfirmDialog(cfgA, pane, ProgramParams.ACTIVITIES_TITLE, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
                    keepSel.run();
                    field.setText(ProgramParams.activitiesValue(roles));
                    shownA.setText(ProgramParams.activitiesSummary(field.getText()));
                });
                JPanel rowA2 = new JPanel(new BorderLayout(6, 2));
                rowA2.add(cfgA, BorderLayout.WEST);
                rowA2.add(shownA, BorderLayout.CENTER);
                form.add(this.withUse(p, i, rowA2, field, uses, off));
                continue;
            }
            if (p.rolesWindow) {
                // Woman role's Config: its list (ticked: selected), Add, Edit and Delete.
                final JLabel shownR = new JLabel(ProgramParams.rolesSummary(field.getText()));
                shownR.setName("params-roles-shown:" + p.token);
                JButton cfgR = new JButton("Config\u2026");
                cfgR.setName("params-roles-config:" + p.token);
                cfgR.addActionListener(e -> {
                    final java.util.List<ProgramParams.Role> roles = ProgramParams.roles(field.getText());
                    final javax.swing.DefaultListModel<String> model = new javax.swing.DefaultListModel<String>();
                    final javax.swing.JList<String> list = new javax.swing.JList<String>(model);
                    list.setName("params-roles-list");
                    list.setVisibleRowCount(16);
                    final Runnable fill = () -> {
                        model.clear();
                        java.util.List<Integer> on = new java.util.ArrayList<Integer>();
                        for (int k = 0; k < roles.size(); k++) {
                            model.addElement(roles.get(k).label());
                            if (roles.get(k).on) on.add(k);
                        }
                        int[] sel = new int[on.size()];
                        for (int k = 0; k < sel.length; k++) sel[k] = on.get(k);
                        list.setSelectedIndices(sel);
                    };
                    fill.run();
                    JPanel pane = new JPanel(new BorderLayout(4, 4));
                    pane.add(new JLabel("Each character gets one of the selected (ticked) roles; Ctrl-click to select more."), BorderLayout.NORTH);
                    pane.add(new javax.swing.JScrollPane(list), BorderLayout.CENTER);
                    JPanel btns = new JPanel();
                    JButton add = new JButton("Add"), edit = new JButton("Edit"), del = new JButton("Delete");
                    java.util.function.Consumer<ProgramParams.Role> ask = r -> {
                        JTextField nm = new JTextField(r.name, 20);
                        javax.swing.JComboBox<String> kd = new javax.swing.JComboBox<String>(new String[] {ProgramParams.ROLE_PROFESSION, ProgramParams.ROLE_FANTASY});
                        kd.setSelectedIndex(ProgramParams.ROLE_FANTASY.equals(r.kind) ? 1 : 0);
                        JPanel q = new JPanel(new java.awt.GridLayout(0, 1, 2, 2));
                        q.add(nm);
                        q.add(kd);
                        if (JOptionPane.showConfirmDialog(cfgR, q, "Role", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                        r.name = nm.getText().trim();
                        r.kind = kd.getSelectedIndex() == 1 ? ProgramParams.ROLE_FANTASY : ProgramParams.ROLE_PROFESSION;
                    };
                    final Runnable keepSel = () -> {
                        for (int k = 0; k < roles.size(); k++) roles.get(k).on = list.isSelectedIndex(k);
                    };
                    add.addActionListener(x -> {
                        keepSel.run();
                        ProgramParams.Role r = new ProgramParams.Role(ProgramParams.ROLE_PROFESSION, "", true);
                        ask.accept(r);
                        if (!r.name.isEmpty()) roles.add(r);
                        fill.run();
                    });
                    edit.addActionListener(x -> {
                        int at = list.getLeadSelectionIndex();
                        keepSel.run();
                        if (at >= 0 && at < roles.size()) ask.accept(roles.get(at));
                        fill.run();
                    });
                    del.addActionListener(x -> {
                        int at = list.getLeadSelectionIndex();
                        keepSel.run();
                        if (at >= 0 && at < roles.size()) roles.remove(at);
                        fill.run();
                    });
                    btns.add(add);
                    btns.add(edit);
                    btns.add(del);
                    pane.add(btns, BorderLayout.SOUTH);
                    if (JOptionPane.showConfirmDialog(cfgR, pane, ProgramParams.ROLES_TITLE, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
                    keepSel.run();
                    field.setText(ProgramParams.rolesValue(roles));
                    shownR.setText(ProgramParams.rolesSummary(field.getText()));
                });
                JPanel rowR = new JPanel(new BorderLayout(6, 2));
                rowR.add(cfgR, BorderLayout.WEST);
                rowR.add(shownR, BorderLayout.CENTER);
                form.add(this.withUse(p, i, rowR, field, uses, off));
                continue;
            }
            if (p.avoidWindow) {
                // Avoid list's Config: an editable list, a definition on each row.
                final JLabel shownA = new JLabel(ProgramParams.avoidSummary(field.getText()));
                shownA.setName("params-avoid-shown:" + p.token);
                JButton cfgA = new JButton("Config\u2026");
                cfgA.setName("params-avoid-config:" + p.token);
                cfgA.addActionListener(e -> {
                    javax.swing.JTextArea area = new javax.swing.JTextArea(String.join("\n", ProgramParams.avoidRows(field.getText())), 12, 40);
                    area.setName("params-avoid-text");
                    TextMenu.attach(area);
                    JPanel pane = new JPanel(new BorderLayout(4, 4));
                    pane.add(new JLabel("A definition on each row: Sogni is told to avoid each, and to make people with natural postures, anatomy and genitalia."), BorderLayout.NORTH);
                    pane.add(new javax.swing.JScrollPane(area), BorderLayout.CENTER);
                    JButton ready = new JButton(ProgramParams.AVOID_RESET);
                    ready.addActionListener(x -> area.setText(String.join("\n", ProgramParams.AVOID_PREMADE)));
                    pane.add(ready, BorderLayout.SOUTH);
                    if (JOptionPane.showConfirmDialog(cfgA, pane, ProgramParams.AVOID_TITLE, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
                    field.setText(ProgramParams.avoidValue(area.getText()));
                    shownA.setText(ProgramParams.avoidSummary(field.getText()));
                });
                JPanel rowA = new JPanel(new BorderLayout(6, 2));
                rowA.add(cfgA, BorderLayout.WEST);
                rowA.add(shownA, BorderLayout.CENTER);
                form.add(this.withUse(p, i, rowA, field, uses, off));
                continue;
            }
            if (p.filmWindow) {
                // Film script's Config…: Role, Length and a note; what is set shown beside it.
                final JLabel shown = new JLabel(ProgramParams.filmSummary(field.getText()));
                shown.setName("params-film-shown:" + p.token);
                JButton cfg = new JButton("Config\u2026");
                cfg.setName("params-film-config:" + p.token);
                cfg.addActionListener(e -> {
                    String[] c = ProgramParams.filmParts(field.getText());
                    JPanel pane = new JPanel();
                    pane.setLayout(new javax.swing.BoxLayout(pane, javax.swing.BoxLayout.Y_AXIS));
                    javax.swing.JComboBox<String> role = new javax.swing.JComboBox<String>(ProgramParams.FILM_ROLES);
                    role.setName("params-film-role");
                    role.setSelectedIndex(java.util.Arrays.asList(ProgramParams.FILM_ROLE_VALUES).indexOf(c[0]));
                    javax.swing.JComboBox<String> length = new javax.swing.JComboBox<String>(ProgramParams.FILM_LENGTHS);
                    length.setName("params-film-length");
                    length.setSelectedIndex(java.util.Arrays.asList(ProgramParams.FILM_LENGTH_VALUES).indexOf(c[1]));
                    JTextField note = new JTextField(c[2], 30);
                    note.setName("params-film-note");
                    TextMenu.attach(note);
                    javax.swing.JCheckBox look = new javax.swing.JCheckBox(ProgramParams.FILM_LOOK, "on".equals(c[3]));
                    look.setName("params-film-look");
                    javax.swing.JCheckBox bg = new javax.swing.JCheckBox(ProgramParams.FILM_BG, "on".equals(c[4]));
                    bg.setName("params-film-bg");
                    final java.util.List<String> frames = ProgramParams.filmFramings();
                    javax.swing.JCheckBox frameOn = new javax.swing.JCheckBox(ProgramParams.FILM_FRAME, !c[5].isEmpty());
                    frameOn.setName("params-film-frame-on");
                    javax.swing.JComboBox<String> frame = new javax.swing.JComboBox<String>(frames.toArray(new String[0]));
                    frame.setName("params-film-frame");
                    frame.setSelectedIndex(Math.max(0, frames.indexOf(c[5])));
                    javax.swing.JCheckBox noZoom = new javax.swing.JCheckBox(ProgramParams.FILM_NO_ZOOM, "on".equals(c[6]));
                    noZoom.setName("params-film-nozoom");
                    Runnable frameShown = () -> {
                        frame.setEnabled(frameOn.isSelected());
                        noZoom.setEnabled(frameOn.isSelected());
                    };
                    frameShown.run();
                    frameOn.addActionListener(x -> frameShown.run());
                    javax.swing.JCheckBox nsfw = new javax.swing.JCheckBox(ProgramParams.FILM_NSFW, "on".equals(c[7]));
                    nsfw.setName("params-film-nsfw");
                    javax.swing.JCheckBox noSpeech = new javax.swing.JCheckBox(ProgramParams.FILM_NO_SPEECH, "on".equals(c[25]));
                    noSpeech.setName("params-film-nospeech");
                    javax.swing.JCheckBox dialogOn = new javax.swing.JCheckBox(ProgramParams.FILM_DIALOG, "on".equals(c[31]));
                    dialogOn.setName("params-film-dialog-on");
                    JTextField dialog = new JTextField(c[32], 30);
                    dialog.setName("params-film-dialog");
                    dialog.setEnabled(dialogOn.isSelected());
                    dialogOn.addItemListener(ev -> dialog.setEnabled(dialogOn.isSelected()));
                    javax.swing.JCheckBox lastFrame = new javax.swing.JCheckBox(ProgramParams.FILM_LAST_FRAME, "on".equals(c[35]));
                    lastFrame.setName("params-film-lastframe");
                    javax.swing.JCheckBox dialog2On = new javax.swing.JCheckBox(ProgramParams.FILM_DIALOG2, "on".equals(c[33]));
                    dialog2On.setName("params-film-dialog2-on");
                    JTextField dialog2 = new JTextField(c[34], 30);
                    dialog2.setName("params-film-dialog2");
                    dialog2.setEnabled(dialog2On.isSelected());
                    dialog2On.addItemListener(ev -> dialog2.setEnabled(dialog2On.isSelected()));
                    javax.swing.JComboBox<String> mood = new javax.swing.JComboBox<String>(ProgramParams.FILM_MOODS);
                    mood.setName("params-film-mood");
                    mood.setSelectedIndex(ProgramParams.filmMoodIndex(ProgramParams.FILM_MOOD_VALUES, c[26]));
                    JTextField moodOwn = new JTextField(c[26].startsWith("custom:") ? c[26].substring(7) : "", 30);
                    moodOwn.setName("params-film-mood-custom");
                    TextMenu.attach(moodOwn);
                    moodOwn.setEnabled(mood.getSelectedIndex() == ProgramParams.FILM_MOODS.length - 1);
                    mood.addActionListener(x -> moodOwn.setEnabled(mood.getSelectedIndex() == ProgramParams.FILM_MOODS.length - 1));
                    javax.swing.JComboBox<String> intensity = new javax.swing.JComboBox<String>(ProgramParams.FILM_INTENSITIES);
                    intensity.setName("params-film-intensity");
                    intensity.setSelectedIndex(ProgramParams.filmMoodIndex(ProgramParams.FILM_INTENSITY_VALUES, c[27]));
                    JTextField intensityOwn = new JTextField(c[27].startsWith("custom:") ? c[27].substring(7) : "", 30);
                    intensityOwn.setName("params-film-intensity-custom");
                    TextMenu.attach(intensityOwn);
                    intensityOwn.setEnabled(intensity.getSelectedIndex() == ProgramParams.FILM_INTENSITIES.length - 1);
                    intensity.addActionListener(x -> intensityOwn.setEnabled(intensity.getSelectedIndex() == ProgramParams.FILM_INTENSITIES.length - 1));
                    javax.swing.JComboBox<String> camDir = new javax.swing.JComboBox<String>(ProgramParams.CAMERA_DIRECTIONS);
                    camDir.setName("params-film-camdir");
                    camDir.setSelectedIndex(Math.max(0, java.util.Arrays.asList(ProgramParams.CAMERA_DIRECTION_VALUES).indexOf(c[8])));
                    javax.swing.JComboBox<String> camHeight = new javax.swing.JComboBox<String>(ProgramParams.CAMERA_HEIGHTS);
                    camHeight.setName("params-film-camheight");
                    javax.swing.JComboBox<String> move = new javax.swing.JComboBox<String>(ProgramParams.FILM_MOVES);
                    move.setName("params-film-move");
                    javax.swing.JComboBox<String> camDir2 = new javax.swing.JComboBox<String>(ProgramParams.CAMERA_DIRECTIONS);
                    camDir2.setName("params-film-camdir2");
                    camDir2.setSelectedIndex(Math.max(0, java.util.Arrays.asList(ProgramParams.CAMERA_DIRECTION_VALUES).indexOf(c[23])));
                    javax.swing.JComboBox<String> move2 = new javax.swing.JComboBox<String>(ProgramParams.FILM_MOVES);
                    move2.setName("params-film-move2");
                    move2.setSelectedIndex(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_MOVES_VALUES).indexOf(c[24])));
                    javax.swing.JComboBox<String> camHeight2 = new javax.swing.JComboBox<String>(ProgramParams.FILM_HEIGHTS2);
                    camHeight2.setName("params-film-camheight2");
                    camHeight2.setSelectedIndex(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_HEIGHTS2_VALUES).indexOf(c[28])));
                    javax.swing.JComboBox<String> zoom = new javax.swing.JComboBox<String>(ProgramParams.CAMERA_ZOOMS);
                    zoom.setName("params-film-zoom");
                    zoom.setSelectedIndex(Math.max(0, java.util.Arrays.asList(ProgramParams.CAMERA_ZOOM_VALUES).indexOf(c[29])));
                    javax.swing.JComboBox<String> zoom2 = new javax.swing.JComboBox<String>(ProgramParams.FILM_ZOOMS2);
                    zoom2.setName("params-film-zoom2");
                    zoom2.setSelectedIndex(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_ZOOMS2_VALUES).indexOf(c[30])));
                    move.setSelectedIndex(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_MOVES_VALUES).indexOf(c[16])));
                    final String[] poses = ProgramParams.filmPostures();
                    javax.swing.JComboBox<String> pose = new javax.swing.JComboBox<String>(poses);
                    pose.setName("params-film-posture");
                    pose.setSelectedIndex(ProgramParams.filmPostureIndex(c[10]));
                    JTextField poseText = new JTextField(ProgramParams.postureCustom(c[10]), 30);
                    poseText.setName("params-film-posture-custom");
                    TextMenu.attach(poseText);
                    poseText.setEnabled(pose.getSelectedIndex() == poses.length - 1);
                    pose.addActionListener(x -> poseText.setEnabled(pose.getSelectedIndex() == poses.length - 1));
                    javax.swing.JComboBox<String> light = new javax.swing.JComboBox<String>(ProgramParams.FILM_LIGHTS);
                    light.setName("params-film-light");
                    javax.swing.JCheckBox sameAction = new javax.swing.JCheckBox(ProgramParams.FILM_SAME_ACTION, "on".equals(c[12]));
                    sameAction.setName("params-film-same-action");
                    javax.swing.JComboBox<String> shots = new javax.swing.JComboBox<String>(ProgramParams.FILM_SHOTS);
                    shots.setName("params-film-shots");
                    shots.setSelectedIndex(c[13].isEmpty() ? 0 : Integer.parseInt(c[13]) - 1);
                    javax.swing.JCheckBox addOn = new javax.swing.JCheckBox(ProgramParams.FILM_ADD, "on".equals(c[14]));
                    addOn.setName("params-film-add-on");
                    JTextField add = new JTextField(c[15], 30);
                    add.setName("params-film-add");
                    TextMenu.attach(add);
                    add.setEnabled(addOn.isSelected());
                    addOn.addActionListener(x -> add.setEnabled(addOn.isSelected()));
                    javax.swing.JCheckBox add1On = new javax.swing.JCheckBox(ProgramParams.FILM_ADD1, "on".equals(c[19]));
                    add1On.setName("params-film-add1-on");
                    JTextField add1 = new JTextField(c[20], 30);
                    add1.setName("params-film-add1");
                    TextMenu.attach(add1);
                    add1.setEnabled(add1On.isSelected());
                    add1On.addActionListener(x -> add1.setEnabled(add1On.isSelected()));
                    javax.swing.JCheckBox add2On = new javax.swing.JCheckBox(ProgramParams.FILM_ADD2, "on".equals(c[21]));
                    add2On.setName("params-film-add2-on");
                    JTextField add2 = new JTextField(c[22], 30);
                    add2.setName("params-film-add2");
                    TextMenu.attach(add2);
                    add2.setEnabled(add2On.isSelected());
                    add2On.addActionListener(x -> add2.setEnabled(add2On.isSelected()));
                    javax.swing.JCheckBox autoVideo = new javax.swing.JCheckBox(ProgramParams.FILM_AUTO_VIDEO, "on".equals(c[17]));
                    autoVideo.setName("params-film-auto-video");
                    javax.swing.JComboBox<String> videoProgram = new javax.swing.JComboBox<String>(ProgramParams.FILM_VIDEO_PROGRAMS);
                    videoProgram.setName("params-film-video-program");
                    videoProgram.setSelectedIndex(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_VIDEO_PROGRAMS).indexOf(c[18])));
                    videoProgram.setEnabled(autoVideo.isSelected());
                    autoVideo.addActionListener(x -> videoProgram.setEnabled(autoVideo.isSelected()));
                    light.setSelectedIndex(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_LIGHT_VALUES).indexOf(c[11])));
                    camHeight.setSelectedIndex(Math.max(0, java.util.Arrays.asList(ProgramParams.CAMERA_HEIGHT_VALUES).indexOf(c[9])));
                    for (java.awt.Component x : new java.awt.Component[] {new JLabel("Role: who writes the scene"), role, new JLabel("Length of the scene"), length, new JLabel("Shots"), shots, new JLabel("A note for the script (optional)"), note, look, bg, frameOn, frame, noZoom, nsfw, noSpeech, dialogOn, dialog, saveLoadPanel(dialog, "params-film-dialog-save", "params-film-dialog-load", AvatarGroups.ACTION_DIALOG,
                        AvatarGroups::customDialog, AvatarGroups::addCustomDialog, AvatarGroups::replaceCustomDialog, ProgramParams.DIALOG_SAVED, ProgramParams.DIALOG_THERE,
                        ProgramParams.DIALOG_NONE), dialog2On, dialog2, saveLoadPanel(dialog2, "params-film-dialog2-save", "params-film-dialog2-load", AvatarGroups.ACTION_DIALOG,
                        AvatarGroups::customDialog, AvatarGroups::addCustomDialog, AvatarGroups::replaceCustomDialog, ProgramParams.DIALOG_SAVED, ProgramParams.DIALOG_THERE,
                        ProgramParams.DIALOG_NONE), lastFrame, new JLabel("Scene mood (Custom: your own below)"), mood, moodOwn, new JLabel("Scene intensity (Custom: your own below)"), intensity, intensityOwn, new JLabel("Camera direction"), camDir, new JLabel("Camera height"), camHeight, new JLabel("Zoom"), zoom, new JLabel("Camera movement"), move, new JLabel("Camera direction 2 (from halfway)"), camDir2, new JLabel("Camera movement 2 (from halfway)"), move2, new JLabel("Camera height 2 (from halfway)"), camHeight2, new JLabel("Zoom 2 (from halfway)"), zoom2, new JLabel("Posture (Custom: your own text below)"), pose, poseText, new JLabel("Lighting"), light, sameAction, addOn, add, customButtons(add, ""), add1On, add1, customButtons(add1, "1"), add2On, add2, customButtons(add2, "2"), autoVideo, videoProgram}) {
                        ((javax.swing.JComponent) x).setAlignmentX(0f);
                        pane.add(x);
                    }
                    int ok = JOptionPane.showConfirmDialog(cfg, pane, ProgramParams.FILM_TITLE, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                    if (ok != JOptionPane.OK_OPTION) return;
                    field.setText(ProgramParams.filmValue(role.getSelectedIndex(), length.getSelectedIndex(), note.getText(), look.isSelected(), bg.isSelected(),
                        frameOn.isSelected() ? (String) frame.getSelectedItem() : null, noZoom.isSelected(), nsfw.isSelected(),
                        camDir.getSelectedIndex(), camHeight.getSelectedIndex(),
                        ProgramParams.filmPostureValue(pose.getSelectedIndex(), poseText.getText()), light.getSelectedIndex(), sameAction.isSelected(),
                        shots.getSelectedIndex() + 1, addOn.isSelected(), add.getText(), move.getSelectedIndex(),
                        autoVideo.isSelected(), (String) videoProgram.getSelectedItem(), add1On.isSelected(), add1.getText(), add2On.isSelected(), add2.getText(),
                        camDir2.getSelectedIndex(), move2.getSelectedIndex(), noSpeech.isSelected(),
                        ProgramParams.filmMoodPick(ProgramParams.FILM_MOOD_VALUES, mood.getSelectedIndex(), moodOwn.getText()),
                        ProgramParams.filmMoodPick(ProgramParams.FILM_INTENSITY_VALUES, intensity.getSelectedIndex(), intensityOwn.getText()),
                        camHeight2.getSelectedIndex(), zoom.getSelectedIndex(), zoom2.getSelectedIndex(), dialogOn.isSelected(), dialog.getText(), dialog2On.isSelected(), dialog2.getText(), lastFrame.isSelected()));
                    shown.setText(ProgramParams.filmSummary(field.getText()));
                });
                JPanel row = new JPanel(new BorderLayout(6, 2));
                row.add(cfg, BorderLayout.WEST);
                row.add(shown, BorderLayout.CENTER);
                form.add(this.withUse(p, i, row, field, uses, off));
                continue;
            }
            if (p.textWindow) {
                // Additional text 1 and 2: Save (into the Additional text table's Custom group) and Load… (one of them) beside it.
                JPanel buttons = saveLoadPanel(field, "params-textwindow-save:" + p.token, "params-textwindow-load:" + p.token, AvatarGroups.ADDITIONAL_CUSTOM,
                    AvatarGroups::customAdditional, AvatarGroups::addCustomAdditional, AvatarGroups::replaceCustomAdditional, ProgramParams.ADDITIONAL_SAVED,
                    ProgramParams.ADDITIONAL_THERE, ProgramParams.ADDITIONAL_NONE);
                JPanel row = new JPanel(new BorderLayout(6, 0));
                row.add(field, BorderLayout.CENTER);
                row.add(buttons, BorderLayout.EAST);
                form.add(this.withUse(p, i, row, field, uses, off));
                continue;
            }
            if (p.postureWindow) {
                // Posture: Posture… opens its list (Custom: a text of one's own); what is set shown beside it.
                final JLabel shown = new JLabel(ProgramParams.postureSummary(field.getText()));
                shown.setName("params-posture-shown:" + p.token);
                JButton open = new JButton(ProgramParams.POSTURE_BUTTON);
                open.setName("params-posture:" + p.token);
                open.addActionListener(e -> {
                    final String[] choices = ProgramParams.postureChoices();
                    JPanel pane = new JPanel();
                    pane.setLayout(new javax.swing.BoxLayout(pane, javax.swing.BoxLayout.Y_AXIS));
                    final javax.swing.JComboBox<String> list = new javax.swing.JComboBox<String>(choices);
                    list.setName("params-posture-list");
                    list.setAlignmentX(0f);
                    String nowPose = ProgramParams.postureCustom(field.getText());
                    final JTextField own = new JTextField(nowPose.isEmpty() ? AvatarGroups.lastCustomPose() : nowPose, 30);
                    own.setName("params-posture-custom");
                    own.setAlignmentX(0f);
                    TextMenu.attach(own);
                    // Save: into the Pose table's Custom poses; Load: one of them into the text field.
                    final JPanel buttons = saveLoadPanel(own, "params-posture-save", "params-posture-load", AvatarGroups.POSE_CUSTOM, AvatarGroups::customPoses,
                        AvatarGroups::addCustomPose, AvatarGroups::replaceCustomPose, ProgramParams.POSE_SAVED, ProgramParams.POSE_THERE, ProgramParams.POSE_NONE);
                    // Random custom: a different saved custom pose for each picture (with two or more saved).
                    final javax.swing.JCheckBox randomOwn = new javax.swing.JCheckBox(ProgramParams.RANDOM_CUSTOM, ProgramParams.POSTURE_RANDOM_CUSTOM.equalsIgnoreCase(field.getText().trim()));
                    randomOwn.setName("params-posture-random-custom");
                    randomOwn.setAlignmentX(0f);
                    final boolean manyOwn = AvatarGroups.customPoses().size() > 1;
                    list.setSelectedIndex(ProgramParams.postureIndex(field.getText()));
                    own.setVisible(list.getSelectedIndex() == choices.length - 1);
                    buttons.setVisible(own.isVisible());
                    randomOwn.setVisible(own.isVisible() && manyOwn);
                    list.addActionListener(ev -> {
                        own.setVisible(list.getSelectedIndex() == choices.length - 1);
                        buttons.setVisible(own.isVisible());
                        randomOwn.setVisible(own.isVisible() && manyOwn);
                        pane.revalidate();
                        java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(pane);
                        if (w != null) w.pack();
                    });
                    pane.add(list);
                    pane.add(own);
                    pane.add(buttons);
                    pane.add(randomOwn);
                    int ok = JOptionPane.showConfirmDialog(open, pane, "Posture", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                    if (ok != JOptionPane.OK_OPTION) return;
                    field.setText(ProgramParams.postureValue(list.getSelectedIndex(), own.getText(), randomOwn.isSelected() && randomOwn.isVisible()));
                    shown.setText(ProgramParams.postureSummary(field.getText()));
                    AvatarGroups.setLastCustomPose(ProgramParams.postureCustom(field.getText()));
                });
                JPanel row = new JPanel(new BorderLayout(6, 2));
                row.add(open, BorderLayout.WEST);
                row.add(shown, BorderLayout.CENTER);
                form.add(this.withUse(p, i, row, field, uses, off));
                continue;
            }
            if (p.checkList != null || p.customActionWindow) {
                // A check list (Action groups, Background groups, Sections) or Custom actions: Config… opens its window, OK
                // keeps it in the field (which can still be typed in); what is set shown under it.
                final boolean custom = p.customActionWindow;
                final JLabel shown = new JLabel(custom ? ProgramParams.customSummary(field.getText()) : checkListSummary(field.getText()));
                shown.setName((custom ? "params-custom-shown:" : "params-checklist-shown:") + p.token);
                JButton cfg = new JButton("Config\u2026");
                cfg.setName((custom ? "params-custom-config:" : "params-checklist-config:") + p.token);
                cfg.addActionListener(e -> {
                    ConfigPane pane = custom ? customPane(field.getText()) : checkListPane(p, field.getText());
                    javax.swing.JScrollPane sp = new javax.swing.JScrollPane(pane.panel);
                    sp.setPreferredSize(new java.awt.Dimension(520, custom ? 320 : 420));
                    int ok = JOptionPane.showConfirmDialog(cfg, sp, custom ? "Custom action" : p.label.replaceAll(":.*$", ""), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                    if (ok != JOptionPane.OK_OPTION) return;
                    field.setText(pane.value.get());
                    shown.setText(custom ? ProgramParams.customSummary(field.getText()) : checkListSummary(field.getText()));
                });
                field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                    void again() {
                        shown.setText(custom ? ProgramParams.customSummary(field.getText()) : checkListSummary(field.getText()));
                    }
                    public void insertUpdate(javax.swing.event.DocumentEvent e) { again(); }
                    public void removeUpdate(javax.swing.event.DocumentEvent e) { again(); }
                    public void changedUpdate(javax.swing.event.DocumentEvent e) { again(); }
                });
                JPanel row = new JPanel(new BorderLayout(6, 2));
                row.add(field, BorderLayout.CENTER);
                row.add(cfg, BorderLayout.EAST);
                row.add(shown, BorderLayout.SOUTH);
                form.add(this.withUse(p, i, row, field, uses, off));
                continue;
            }
            if (InputGroup.TOKEN.equals(p.token)) {
                // Input group: typed, or picked from the program's groups (Browse groups).
                JButton groups = new JButton(InputGroup.BROWSE);
                groups.setName("params-input-group:" + p.token);
                groups.addActionListener(e -> {
                    try {
                        java.util.List<String> picks = SectionCollection.groupPicks(PromptDb.vault(), SogniSections.app(program));
                        Object got = JOptionPane.showInputDialog(groups, SogniSections.app(program) + ": " + SectionCollection.GROUP, InputGroup.BROWSE, JOptionPane.QUESTION_MESSAGE, null, picks.toArray(), picks.get(0));
                        if (got != null) field.setText(String.valueOf(got));
                    } catch (Exception ex) {
                        app.setNow("Could not read the groups: " + ex.getMessage());
                    }
                });
                JPanel row = new JPanel(new BorderLayout(6, 0));
                row.add(field, BorderLayout.CENTER);
                row.add(groups, BorderLayout.EAST);
                form.add(this.withUse(p, i, row, field, uses, off));
                continue;
            }
            if (p.token.equals("--parts")) {
                // Parts: Use, what the split is, and Configure… (each plugin chosen and the drums it plays).
                final javax.swing.JLabel shown = new javax.swing.JLabel(PartsDialog.summary(values[i], this.pluginRows(ps, values, uses)));
                shown.setName("params-parts-summary");
                JButton configure = new JButton("Configure\u2026");
                configure.setName("params-parts-configure");
                configure.addActionListener(e -> {
                    String[] plugins = this.pluginRows(ps, values, uses);
                    PartsDialog.Panel panel = new PartsDialog.Panel(field.getText(), plugins);
                    lastParts = panel;
                    int ok = partsAnswer != null ? partsAnswer.apply(panel)
                        : JOptionPane.showConfirmDialog(configure, panel, "Parts \u00b7 which plugin plays which drums", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                    if (ok != JOptionPane.OK_OPTION) return;
                    field.setText(panel.result());
                    shown.setText(PartsDialog.summary(panel.result(), plugins));
                });
                JPanel row = new JPanel(new BorderLayout(6, 0));
                row.add(configure, BorderLayout.WEST);
                row.add(shown, BorderLayout.CENTER);
                form.add(this.withUse(p, i, row, configure, uses, off));
                continue;
            }
            if (p.importList) {
                // A list row with Import (vst_render's Kits left out): a text file's lines into it.
                JPanel row = new JPanel(new BorderLayout(6, 0));
                JButton load = new JButton("Import\u2026");
                load.setName("params-import:" + p.token);
                load.addActionListener(e -> {
                    JFileChooser chooser = selectChooser();
                    chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Text files", "txt", "text"));
                    if (chooser.showOpenDialog(app) != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) return;
                    selected(chooser.getSelectedFile());
                    this.importList(field, chooser.getSelectedFile());
                });
                row.add(field, BorderLayout.CENTER);
                row.add(load, BorderLayout.EAST);
                form.add(row);
                continue;
            }
            if (ProgramParams.stylesFromFile(p)) {
                // SogniMusic's styles list from a text file: Select file or Browse DB (one style a line, or with | or , between).
                JPanel row = new JPanel(new BorderLayout(6, 0));
                JPanel picks = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
                JButton select = new JButton("Select file");
                select.setName("params-styles-file:" + p.token);
                select.addActionListener(e -> {
                    JFileChooser chooser = selectChooser();
                    chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Text files", "txt", "text", "md"));
                    if (chooser.showOpenDialog(app) != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) return;
                    selected(chooser.getSelectedFile());
                    this.stylesFrom(field, chooser.getSelectedFile());
                });
                JButton db = new JButton("Browse DB");
                db.setName("params-styles-db:" + p.token);
                db.setEnabled(!PromptDb.allFiles(PromptDb.TEXTS).isEmpty());
                db.addActionListener(e -> {
                    DbFilter.current = "T";
                    app.promptDb.browse(PromptDb.TEXTS, (picked, file) -> this.stylesFrom(field, file));
                });
                picks.add(select);
                picks.add(db);
                row.add(field, BorderLayout.CENTER);
                row.add(picks, BorderLayout.SOUTH);
                form.add(row);
                continue;
            }
            if (p.choices != null && p.choices.length > 0) {
                // A list to pick from (SogniMusic's --genre: Pulsekit's style database); typing still works.
                JPanel row = new JPanel(new BorderLayout(6, 0));
                JButton choose = new JButton("Choose");
                choose.setName("params-choose:" + p.token);
                choose.addActionListener(e -> {
                    if (p.token.startsWith("--kit_name")) {
                        // vst_render's Kit loaded: the row's plugin's packs and their sets (KitChooser).
                        String plugin = "";
                        String plugToken = "--plugin" + p.token.substring("--kit_name".length());
                        for (int k = 0; k < ps.size(); k++) if (ps.get(k).token.equals(plugToken)) plugin = values[k];
                        String kit = KitChooser.choose(choose, plugin, field.getText());
                        if (kit != null) field.setText(kit);
                        return;
                    }
                    int now = java.util.Arrays.asList(p.choiceValues != null ? p.choiceValues : p.choices).indexOf(field.getText().trim());
                    int picked = SearchList.choose(app, "Choose \u00b7 " + p.label, p.choices, now, now, "Choose");
                    if (picked >= 0) field.setText(p.choiceValue(picked));
                });
                row.add(field, BorderLayout.CENTER);
                if (p.token.startsWith("--kit_name")) {
                    // Typed: the row's plugin's packs, then the pack's sets, offered under the field (KitSuggest).
                    final String plugToken = "--plugin" + p.token.substring("--kit_name".length());
                    KitSuggest.attach(field, () -> {
                        for (int k = 0; k < ps.size(); k++) if (ps.get(k).token.equals(plugToken)) return values[k];
                        return "";
                    });
                    // Left: tidied ("SSD 5 Classic: Classic Rock" is "SSD 5 Classic:Classic Rock").
                    field.addFocusListener(new java.awt.event.FocusAdapter() {
                        @Override
                        public void focusLost(java.awt.event.FocusEvent e) {
                            String tidy = KitPacks.tidy(field.getText());
                            if (!tidy.equals(field.getText())) field.setText(tidy);
                        }
                    });
                    // A plugin dragged from Favourites or Recently used onto Kit loaded: the row's plugin, not its path typed in.
                    field.setTransferHandler(this.kitFieldDrop(field.getTransferHandler(), this.pluginDrop(ps, values, fileLabels, uses, plugToken)));
                }
                if (p.token.startsWith("--map")) {
                    // vst_render's map: one of its files above, or another text file.
                    JButton browse = new JButton("Browse");
                    browse.setName("params-map-browse:" + p.token);
                    browse.addActionListener(e -> {
                        JFileChooser chooser = new JFileChooser(VstLists.mapsDir());
                        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Map files", "txt"));
                        if (chooser.showOpenDialog(app) != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) return;
                        String path = chooser.getSelectedFile().getAbsolutePath();
                        VstLists.rememberMap(path);
                        field.setText(path);
                    });
                    JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
                    buttons.add(choose);
                    buttons.add(browse);
                    buttons.add(choiceClear(p, field));
                    row.add(buttons, BorderLayout.EAST);
                } else {
                    JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
                    buttons.add(choose);
                    buttons.add(choiceClear(p, field));
                    row.add(buttons, BorderLayout.EAST);
                }
                form.add(row);
                if (p.modelNote) {
                    // SogniChat: image analyze mode (a DeepSeek vision model) or tools mode, as the model is picked.
                    final JLabel note = new JLabel(ProgramParams.chatModelNote(field.getText()));
                    note.setName("params-note:" + p.token);
                    field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                        @Override
                        public void insertUpdate(javax.swing.event.DocumentEvent e) {
                            note.setText(ProgramParams.chatModelNote(field.getText()));
                        }

                        @Override
                        public void removeUpdate(javax.swing.event.DocumentEvent e) {
                            note.setText(ProgramParams.chatModelNote(field.getText()));
                        }

                        @Override
                        public void changedUpdate(javax.swing.event.DocumentEvent e) {
                            note.setText(ProgramParams.chatModelNote(field.getText()));
                        }
                    });
                    // The form is two columns (label, field): the note sits under the field.
                    form.add(new JLabel(""));
                    form.add(note);
                }
                continue;
            }
            form.add(field);
        }
        JPanel resets = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton defaults = new JButton("Reset to defaults");
        defaults.addActionListener(e -> {
            for (JTextField f : fields) if (f != null) f.setText("");
            for (javax.swing.JTextArea a : areas) if (a != null) a.setText("");
            for (javax.swing.JCheckBox c : checks) if (c != null) c.setSelected(false);
        });
        resets.add(defaults);
        if (ProgramParams.hasSuggested(ps)) {
            JButton suggested = new JButton("Reset to suggested values");
            suggested.addActionListener(e -> {
                for (int i = 0; i < fields.length; i++) if (fields[i] != null) fields[i].setText(ps.get(i).suggested);
                for (int i = 0; i < areas.length; i++) if (areas[i] != null) areas[i].setText(ps.get(i).suggested);
                for (int i = 0; i < checks.length; i++) if (checks[i] != null) checks[i].setSelected(DrumMidiArgs.on(ps.get(i).suggested));
            });
            resets.add(suggested);
        }
        JPanel box = new JPanel(new BorderLayout(0, 8));
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        // Resume: a batch of this program stopped or left unfinished (Batch files keeps it) gone on with from here (as the phone's).
        final BatchSave.Kept job = BatchQueue.current() == null ? BatchSave.jobOf(PromptDb.dir(), program) : null;
        if (job != null) {
            JButton resumeJob = new JButton("\u25b6 Resume batch \u00b7 " + job.said() + " (" + job.state + " "
                + new java.text.SimpleDateFormat("d.M. HH:mm", java.util.Locale.ROOT).format(new java.util.Date(job.saved)) + ")");
            resumeJob.setName("params-resume");
            resumeJob.setForeground(java.awt.Color.WHITE);
            resumeJob.setBackground(new java.awt.Color(0x2E7D32));
            resumeJob.setOpaque(true);
            resumeJob.setAlignmentX(0.0f);
            resumeJob.addActionListener(e -> {
                java.awt.Window w = SwingUtilities.getWindowAncestor(resumeJob);
                if (w != null) w.dispose();
                this.resume(job);
            });
            // Discard: the kept batch let go for good (asked first), the bar gone.
            JButton discardJob = new JButton("Discard");
            discardJob.setName("params-resume-discard");
            JPanel resumeBar = new JPanel(new BorderLayout(4, 0));
            resumeBar.setAlignmentX(0.0f);
            resumeBar.add(resumeJob, BorderLayout.CENTER);
            resumeBar.add(discardJob, BorderLayout.EAST);
            discardJob.addActionListener(e -> {
                if (JOptionPane.showConfirmDialog(discardJob, "The kept batch (" + job.said() + ") is deleted: it is not offered to resume again.", "Discard?",
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                BatchSave.remove(job);
                resumeBar.setVisible(false);
                resumeBar.revalidate();
            });
            top.add(resumeBar);
        }
        if (vst) {
            // vst_render: Save session and the saved sessions at the left, the resets at the right.
            JPanel bar = new JPanel(new BorderLayout(12, 0));
            bar.add(this.sessionBar(ps, values, fields, checks, uses, fileLabels, setters), BorderLayout.WEST);
            bar.add(resets, BorderLayout.EAST);
            bar.setAlignmentX(0.0f);
            top.add(bar);
        } else {
            resets.setAlignmentX(0.0f);
            top.add(resets);
        }
        JLabel note = new JLabel("<html><body style='width:380px'>" + ProgramParams.note(ps) + " Empty fields use the default shown when you point at them.</body></html>");
        note.setAlignmentX(0.0f);
        top.add(note);
        box.add(top, BorderLayout.NORTH);
        // A long form (vst_render's) scrolls: the dialog stays within the screen, its buttons on it.
        // (and as wide: long labels make it wider than a small screen).
        // vst_render's rows on tabs (Input, Output, Plugins, Settings): one page is not all of it at once.
        // Input folder and Batch log: one of them used (ticking one unticks the other).
        {
            int dirAt = -1, batchAt = -1;
            for (int k = 0; k < ps.size(); k++) {
                if (ps.get(k).token.equals("--input_dir")) dirAt = k;
                if (ps.get(k).token.equals(BatchInput.TOKEN)) batchAt = k;
            }
            if (dirAt >= 0 && batchAt >= 0 && uses[dirAt] != null && uses[batchAt] != null) {
                final javax.swing.JCheckBox dirUse = uses[dirAt], batchUse = uses[batchAt];
                if (dirUse.isSelected() && batchUse.isSelected()) {
                    if (values[batchAt] == null || values[batchAt].isEmpty()) batchUse.doClick();
                    else dirUse.doClick();
                }
                dirUse.addActionListener(e -> {
                    if (dirUse.isSelected() && batchUse.isSelected()) batchUse.doClick();
                });
                batchUse.addActionListener(e -> {
                    if (batchUse.isSelected() && dirUse.isSelected()) dirUse.doClick();
                });
            }
        }
        this.showRows(form, rowStarts, ps, fields, checks);
        java.awt.Component formView = this.onTabs(form, rowStarts, ps, values, fileLabels, uses);
        javax.swing.JScrollPane formScroll = new javax.swing.JScrollPane(formView, javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        formScroll.setName("params-scroll");
        formScroll.setBorder(null);
        formScroll.getVerticalScrollBar().setUnitIncrement(16);
        formScroll.getHorizontalScrollBar().setUnitIncrement(16);
        java.awt.Dimension formSize = formView.getPreferredSize();
        java.awt.Rectangle screen = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int room = screen.height - top.getPreferredSize().height - PARAMS_FRAME;
        // vst_render's tabs: as tall as the screen has room for (a long tab, Settings, without scrolling where it fits).
        boolean tabbed = formView instanceof javax.swing.JTabbedPane;
        formScroll.setPreferredSize(new java.awt.Dimension(Math.min(formSize.width + formScroll.getVerticalScrollBar().getPreferredSize().width, screen.width - PARAMS_SIDES),
            tabbed ? Math.max(PARAMS_MIN_FORM, Math.min(formSize.height + 8, room)) : Math.min(formSize.height, Math.max(PARAMS_MIN_FORM, room))));
        box.add(formScroll, BorderLayout.CENTER);
        // The window can be made bigger (or smaller) by dragging its edge: the rows follow.
        box.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) == 0 || !box.isShowing()) return;
            java.awt.Window w = SwingUtilities.getWindowAncestor(box);
            if (w instanceof javax.swing.JDialog && !((javax.swing.JDialog) w).isResizable()) ((javax.swing.JDialog) w).setResizable(true);
        });
        if (SogniSections.shown(program)) {
            // Save (bottom left): the text rows kept as one of the program's sections; the Params stay open.
            JButton saveSection = new JButton(SogniSections.SAVE);
            saveSection.setName("params-save-section");
            // Held (0.6 s) or right-clicked: Save as (the section form), whatever section was loaded.
            final boolean[] held = {false};
            final javax.swing.Timer hold = new javax.swing.Timer(600, e -> {
                held[0] = true;
                this.saveAs(saveSection, SogniSections.app(program), ps, fields, areas);
            });
            hold.setRepeats(false);
            saveSection.setToolTipText("Hold or right-click: Save as (a new section, with its name and group)");
            saveSection.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mousePressed(java.awt.event.MouseEvent e) {
                    held[0] = false;
                    if (SwingUtilities.isRightMouseButton(e)) {
                        held[0] = true;
                        saveAs(saveSection, SogniSections.app(program), ps, fields, areas);
                    } else hold.restart();
                }

                @Override
                public void mouseReleased(java.awt.event.MouseEvent e) {
                    hold.stop();
                }
            });
            saveSection.addActionListener(e -> {
                if (held[0]) {
                    held[0] = false;
                    return;
                }
                this.saveSection(saveSection, SogniSections.app(program), ps, fields, areas);
            });
            // Export: the same rows written into a file picked, not the prompt library.
            JButton exportSection = new JButton(ParamsClip.EXPORT);
            exportSection.setName("params-export-section");
            exportSection.addActionListener(e -> this.exportSection(exportSection, SogniSections.app(program), ps, fields, areas));
            // Run sections…: several sections (or a group) picked, the program run with each in turn; the Params close as with OK.
            JButton runSections = new JButton(SogniSections.RUN);
            runSections.setName("params-run-sections");
            runSections.setToolTipText(SogniSections.RUN_TIP);
            runSections.addActionListener(e -> {
                java.util.List<PromptVault.SogniSection> picked = this.pickRunSections(runSections, SogniSections.app(program));
                if (picked == null || picked.isEmpty()) return;
                this.runSectionsPending = picked;
                JOptionPane pane = (JOptionPane) SwingUtilities.getAncestorOfClass(JOptionPane.class, runSections);
                if (pane != null) pane.setValue(JOptionPane.OK_OPTION);
            });
            JPanel south = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
            south.add(saveSection);
            south.add(exportSection);
            south.add(runSections);
            box.add(south, BorderLayout.SOUTH);
        }
        if (back != null) {
            JButton goBack = new JButton(PARAMS_BACK);
            goBack.setName("params-back");
            goBack.setToolTipText("Back to Process as a reference: another program for the picture (these Params as they were)");
            goBack.addActionListener(e -> {
                wentBack[0] = true;
                java.awt.Window w = SwingUtilities.getWindowAncestor(goBack);
                if (w != null) w.dispose();
            });
            java.awt.Component southNow = ((BorderLayout) box.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
            if (southNow instanceof JPanel) ((JPanel) southNow).add(goBack, 0);
            else {
                JPanel south = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
                south.add(goBack);
                box.add(south, BorderLayout.SOUTH);
            }
        }
        // Instrument sessions: ticking one unticks the others, unless Multi-instrument session is ticked.
        // (A folder row's Use box counts as its tick: Add to the AudioMixer and DrumMidi's folder untick each other.)
        for (int i = 0; i < checks.length; i++) {
            final javax.swing.JCheckBox tick = checks[i] != null ? checks[i] : uses[i];
            if (tick == null || ps.get(i).clears == null) continue;
            final int at = i;
            tick.addActionListener(e -> {
                if (!tick.isSelected()) return;
                boolean[] now = new boolean[checks.length];
                for (int k = 0; k < checks.length; k++) now[k] = checks[k] != null ? checks[k].isSelected() : uses[k] != null && uses[k].isSelected();
                for (int k : ProgramParams.toClear(ps, at, now)) {
                    if (checks[k] != null) checks[k].setSelected(false);
                    // (A click, so its own listener greys the row.)
                    else if (uses[k] != null && uses[k].isSelected()) uses[k].doClick();
                }
            });
        }
        int ans = JOptionPane.showConfirmDialog(app, box, "Parameters \u00b7 " + program, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (wentBack[0]) {
            SwingUtilities.invokeLater(() -> this.runParamsBack());
            return;
        }
        // Closed with the window's X: what was picked is kept, as with OK; Cancel leaves it all as it was.
        final java.util.List<PromptVault.SogniSection> runSecs = this.runSectionsPending;
        this.runSectionsPending = null;
        if (ans != JOptionPane.OK_OPTION && ans != JOptionPane.CLOSED_OPTION) return;
        for (int i = 0; i < fields.length; i++) if (fields[i] != null) values[i] = fields[i].getText();
        // vst_render's kit names: no spaces around the pack's colon or at the ends.
        for (int i = 0; i < ps.size() && i < values.length; i++) if (ps.get(i).token.startsWith("--kit_name") && values[i] != null) values[i] = KitPacks.tidy(values[i]);
        for (int i = 0; i < areas.length; i++) if (areas[i] != null) values[i] = ProgramParams.oneLine(areas[i].getText());
        for (int i = 0; i < checks.length; i++) if (checks[i] != null) values[i] = checks[i].isSelected() ? "1" : "";
        // The rows left out: kept beside the Params, not in them (a run takes the Params' switches).
        off.clear();
        for (int i = 0; i < uses.length; i++) if (uses[i] != null && !uses[i].isSelected()) off.add(ps.get(i).token);
        if (vst) for (int i = 0; i < ps.size(); i++) VstSessions.rememberFolder(ps.get(i).token, values[i]);
        this.saveParams(program + ProgramParams.OFF_KEY, ProgramParams.build(ps, ProgramParams.onlyOff(ps, values, off)));
        System.arraycopy(ProgramParams.withoutOff(ps, values, off), 0, values, 0, values.length);
        this.saveParams(program, ProgramParams.build(ps, values));
        // The Output name kept too: Select program starts the argument line from the usage (it was lost there).
        this.saveParams(program + ProgramParams.OUTPUT_KEY, ProgramParams.outputValue(ps, values));
        // Run sections…: the runs start once the Params are saved (each the Params with a section's entries).
        if (runSecs != null) SwingUtilities.invokeLater(() -> this.runSections(program, ps, runSecs));
        // The prompt kept among the program's six last (Recent prompts).
        for (int i = 0; i < ps.size(); i++) if (ProgramParams.promptFromFile(ps.get(i))) PromptHistory.add(PromptDb.dir(), program, values[i]);
        // Another program loaded meanwhile (ImageUpscaler from the Media browser Choose file opened):
        // its argument line is not this program's (it was given SogniPedit's --prompt).
        if (!program.equals(app.pyName)) {
            app.setNow("Params of " + program + " saved");
            return;
        }
        String input = null;
        boolean newInput = false;
        for (int i = 0; i < ps.size(); i++) {
            ProgramParams.Param p = ps.get(i);
            if (p.flag || p.output) continue;
            input = values[i];
            newInput = !values[i].equals(before[i]);
            break;
        }
        String line = ProgramParams.line(ps, values, newInput ? "" : extra);
        if (newInput && input != null && input.length() > 0 && new File(input).isFile()) this.setInputFile(new File(input));
        if (this.pyExtra != null) this.pyExtra.setText(line);
        app.setNow("Params saved");
    }

    /** The Params dialog's title bar, OK/Cancel row and margins, and the least of the form shown. */
    static final int PARAMS_FRAME = 160, PARAMS_MIN_FORM = 200, PARAMS_SIDES = 80;

    /**
     * A file or folder switch's row with its Use box in front (ticked: the file is in the run;
     * unticked: it stays chosen, greyed, and the run leaves it out). Other rows as they are.
     */
    /**
     * vst_render's Save session, its sessions list and Delete (the Params' top left). Save session asks a
     * name (the current session's offered: the same name replaces it) and a description, and keeps the
     * session's rows (VstSessions.TOKENS) as they are now, with the date; picking a session in the list puts
     * its rows into the Params (the others stay).
     */
    /** The tests: Save session's name field shown last, and the dialog's answer (fills the fields; false: Cancel). */
    static JTextField lastSessionAsk;
    static java.util.function.BiPredicate<JTextField, JTextField> sessionAnswer;

    JPanel sessionBar(final java.util.List<ProgramParams.Param> ps, final String[] values, final JTextField[] fields, final javax.swing.JCheckBox[] checks,
            final javax.swing.JCheckBox[] uses, final JLabel[] fileLabels, final java.util.Map<Integer, java.util.function.Consumer<String>> setters) {
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton save = new JButton("Save session");
        save.setName("params-save-session");
        final javax.swing.JComboBox<String> list = new javax.swing.JComboBox<String>();
        list.setName("params-sessions");
        JButton delete = new JButton("Delete");
        delete.setName("params-delete-session");
        delete.setToolTipText("Delete the session picked in the list (the Params stay as they are)");
        final java.util.List<VstSessions.Session> shown = new java.util.ArrayList<VstSessions.Session>();
        final boolean[] filling = {false};
        final Runnable fill = () -> {
            filling[0] = true;
            list.removeAllItems();
            shown.clear();
            shown.addAll(VstSessions.load());
            list.addItem(shown.isEmpty() ? "No sessions saved" : "Sessions\u2026");
            int at = 0;
            for (int k = 0; k < shown.size(); k++) {
                list.addItem(shown.get(k).label());
                if (shown.get(k).name.equalsIgnoreCase(VstSessions.current())) at = k + 1;
            }
            list.setSelectedIndex(at);
            list.setToolTipText(at > 0 && !shown.get(at - 1).description.isEmpty() ? shown.get(at - 1).description : "Saved sessions: pick one to load its folders, plugins and settings");
            delete.setEnabled(at > 0);
            filling[0] = false;
        };
        fill.run();
        list.addActionListener(e -> {
            if (filling[0]) return;
            int at = list.getSelectedIndex();
            delete.setEnabled(at > 0);
            if (at <= 0 || at > shown.size()) return;
            VstSessions.Session s = shown.get(at - 1);
            java.util.Map<String, String> before = this.pluginRows(ps, values, fields);
            this.loadSession(s, ps, values, fields, checks, uses, fileLabels, setters);
            // Plugins or kits another than the rows had: a check of those rows recommended (said in red on the Plugins tab).
            java.util.Map<String, String> after = this.pluginRows(ps, values, fields);
            for (String t : after.keySet()) if (!after.get(t).equals(before.get(t)) && after.get(t).length() > 1) this.pluginCheckRows.add(t);
            this.pluginCheckSession = s.name;
            this.showPluginCheck();
            VstSessions.setCurrent(s.name);
            list.setToolTipText(s.description.isEmpty() ? s.label() : s.description);
            app.setNow("Session loaded: " + s.name);
        });
        // Save session as…: a new one (name and description blank); Save session: the one loaded, its name offered.
        JButton saveAs = new JButton("Save session as\u2026");
        saveAs.setName("params-save-session-as");
        saveAs.setToolTipText("Save the Params as a new session (a name of its own)");
        final java.util.function.Consumer<Boolean> saving = asNew -> {
            VstSessions.Session now = asNew ? null : VstSessions.find(VstSessions.current());
            JTextField name = new JTextField(now == null ? "" : now.name, 28);
            name.setName("session-name");
            JTextField about = new JTextField(now == null ? "" : now.description, 28);
            about.setName("session-description");
            JPanel ask = new JPanel(new GridLayout(0, 1, 0, 4));
            ask.add(new JLabel("Session name"));
            ask.add(name);
            ask.add(new JLabel("Description (optional)"));
            ask.add(about);
            ask.add(new JLabel("<html><body style='width:320px'>Kept: the Input and Output tabs' folders, the plugins, kit names and maps, Test, the cymbal model comparison and the hit model bench (on or off, and when), the Cymbal model and Hit model tabs' folders, files and choices, Kits left out too. The date is added.</body></html>"));
            java.awt.Window w = SwingUtilities.getWindowAncestor(save);
            lastSessionAsk = name;
            boolean ok = sessionAnswer != null ? sessionAnswer.test(name, about)
                : JOptionPane.showConfirmDialog(w, ask, asNew ? "Save session as" : "Save session", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
            if (!ok) return;
            String n = VstSessions.clean(name.getText());
            if (n.isEmpty()) return;
            VstSessions.Session old = VstSessions.find(n);
            if (old != null && (now == null || !old.name.equalsIgnoreCase(now.name))
                && JOptionPane.showConfirmDialog(w, "Replace the session \"" + old.name + "\" (" + old.date + ")?", "Save session", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            try {
                VstSessions.put(new VstSessions.Session(n, about.getText(), VstSessions.now(), this.sessionArgs(ps, values, fields, checks, uses)));
                fill.run();
                app.setNow("Session saved: " + n);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(w, "Could not save the session: " + ex.getMessage(), "Save session", JOptionPane.WARNING_MESSAGE);
            }
        };
        save.addActionListener(e -> saving.accept(Boolean.FALSE));
        saveAs.addActionListener(e -> saving.accept(Boolean.TRUE));
        delete.addActionListener(e -> {
            int at = list.getSelectedIndex();
            if (at <= 0 || at > shown.size()) return;
            VstSessions.Session s = shown.get(at - 1);
            java.awt.Window w = SwingUtilities.getWindowAncestor(delete);
            if (JOptionPane.showConfirmDialog(w, "Delete the session \"" + s.name + "\"?", "Delete session", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            try {
                VstSessions.remove(s.name);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(w, "Could not delete the session: " + ex.getMessage(), "Delete session", JOptionPane.WARNING_MESSAGE);
            }
            fill.run();
        });
        left.add(save);
        left.add(saveAs);
        left.add(list);
        left.add(delete);
        return left;
    }

    /** The session's rows as they are now in the Params, as arguments (a row whose Use box is off: empty). */
    String sessionArgs(java.util.List<ProgramParams.Param> ps, String[] values, JTextField[] fields, javax.swing.JCheckBox[] checks, javax.swing.JCheckBox[] uses) {
        String[] now = new String[ps.size()];
        for (int i = 0; i < ps.size(); i++) {
            now[i] = "";
            if (!VstSessions.TOKENS.contains(ps.get(i).token) || uses[i] != null && !uses[i].isSelected()) continue;
            now[i] = checks[i] != null ? (checks[i].isSelected() ? "1" : "") : fields[i] != null ? fields[i].getText().trim() : values[i];
        }
        return ProgramParams.build(ps, now);
    }

    /** Puts a session's rows into the open Params (a switch clicked, so the rows it shows or hides follow). */
    void loadSession(VstSessions.Session s, java.util.List<ProgramParams.Param> ps, String[] values, JTextField[] fields, javax.swing.JCheckBox[] checks,
            javax.swing.JCheckBox[] uses, JLabel[] fileLabels, java.util.Map<Integer, java.util.function.Consumer<String>> setters) {
        java.util.Set<String> switches = new java.util.HashSet<String>();
        for (ProgramParams.Param p : ps) if (p.flag && !p.takesValue) switches.add(p.token);
        java.util.Map<String, String> rows = VstSessions.rows(s.args, switches);
        for (int i = 0; i < ps.size(); i++) {
            String v = rows.get(ps.get(i).token);
            if (v == null) continue;
            if (uses[i] != null && !uses[i].isSelected() && v.length() > 0) uses[i].doClick();
            if (checks[i] != null) {
                if (checks[i].isSelected() != DrumMidiArgs.on(v)) checks[i].doClick();
            } else if (setters.containsKey(i)) setters.get(i).accept(v);
            else if (fields[i] != null) fields[i].setText(v);
            else {
                values[i] = v;
                if (fileLabels[i] != null) fileLabels[i].setText(v.isEmpty() ? "None" : new File(v).getName());
            }
        }
    }

    /** Film script's Custom additional text 1 or 2: Save and Load, as Additional text's (the Additional text table's Custom group). */
    JPanel customButtons(final JTextField field, String which) {
        return saveLoadPanel(field, "params-film-add" + which + "-save", "params-film-add" + which + "-load", AvatarGroups.ADDITIONAL_CUSTOM,
            AvatarGroups::customAdditional, AvatarGroups::addCustomAdditional, AvatarGroups::replaceCustomAdditional, ProgramParams.ADDITIONAL_SAVED,
            ProgramParams.ADDITIONAL_THERE, ProgramParams.ADDITIONAL_NONE);
    }

    java.awt.Component withUse(ProgramParams.Param p, int i, JPanel row, javax.swing.JComponent chosen, javax.swing.JCheckBox[] uses, java.util.Set<String> off) {
        if (!ProgramParams.canTurnOff(p)) return row;
        final javax.swing.JCheckBox use = new javax.swing.JCheckBox("Use", !off.contains(p.token));
        use.setName("params-use:" + p.token);
        use.setToolTipText("Unticked: the file or folder stays chosen, and the run leaves it out");
        uses[i] = use;
        Runnable paint = () -> chosen.setEnabled(use.isSelected());
        use.addActionListener(e -> paint.run());
        paint.run();
        JPanel wrap = new JPanel(new BorderLayout(4, 0));
        wrap.add(use, BorderLayout.WEST);
        wrap.add(row, BorderLayout.CENTER);
        return wrap;
    }

    /** What the last video picked for a picture row gave (for the tests). */
    String lastFramesNote;

    /**
     * A file picked for Params row `index`: its path, shown (`shown`: "x.png · from DB"); a video
     * for a picture row gives its first frame instead, and its last frame to the next picture row
     * still empty (read with VLC off the Swing thread; a video it cannot read stays as it is).
     */
    /** Recent's menu shown last (for the tests). */
    static javax.swing.JPopupMenu lastRecentRefs;

    /** Recent: the reference pictures used last, each a small thumbnail with its name; a click puts it in the row. */
    void recentRefs(java.awt.Component at, java.util.List<ProgramParams.Param> ps, String[] values, int index, JLabel[] labels) {
        java.util.List<File> pics = RecentRefs.list(PromptDb.dir());
        javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
        if (pics.isEmpty()) {
            javax.swing.JMenuItem none = new javax.swing.JMenuItem("No recent reference pictures yet");
            none.setEnabled(false);
            m.add(none);
        }
        for (final File f : pics) {
            javax.swing.JMenuItem it = new javax.swing.JMenuItem(f.getName());
            it.setName("params-recent-ref:" + f.getName());
            try {
                java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(f);
                if (img != null) {
                    int side = 48;
                    double k = Math.min(side / (double) img.getWidth(), side / (double) img.getHeight());
                    it.setIcon(new javax.swing.ImageIcon(img.getScaledInstance(Math.max(1, (int) (img.getWidth() * k)), Math.max(1, (int) (img.getHeight() * k)), java.awt.Image.SCALE_SMOOTH)));
                }
            } catch (Exception ignored) {
                // its name only
            }
            it.addActionListener(e -> this.assignFile(ps, values, index, labels, f.getAbsolutePath(), f.getName() + " \u00b7 recent"));
            m.add(it);
        }
        MenuCancel.add(m);
        lastRecentRefs = m;
        if (at.isShowing()) m.show(at, 0, at.getHeight());
    }

    void assignFile(java.util.List<ProgramParams.Param> ps, String[] values, int index, JLabel[] labels, String path, String shown) {
        final int[][] frames = ProgramParams.framesFor(ps, values, index, path);
        if (frames.length == 0) {
            values[index] = path;
            if (labels[index] != null) labels[index].setText(shown != null ? shown : new File(path).getName());
            // A picture: among the recent references (Recent beside a picture row).
            if (path != null && MediaDir.kind(path) == MediaDir.PICTURE) RecentRefs.add(PromptDb.dir(), new File(path));
            return;
        }
        final String video = new File(path).getName();
        if (labels[index] != null) labels[index].setText("Reading the frames of " + video + "\u2026");
        new Thread(() -> {
            final String[] made = new String[frames.length];
            for (int k = 0; k < frames.length; k++) {
                byte[] png = VideoFrames.frame(path, frames[k][1], 0);
                if (png == null) continue;
                try {
                    File dir = new File(PromptDb.dir(), "pyjav-in");
                    dir.mkdirs();
                    File out = new File(dir, video.replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + (frames[k][1] < 0 ? "-last.png" : "-first.png"));
                    Files.write(out.toPath(), png);
                    made[k] = out.getAbsolutePath();
                } catch (Exception ex) {
                    made[k] = null;
                }
            }
            SwingUtilities.invokeLater(() -> {
                if (made[0] == null) {
                    // No frame from it (no VLC): the video itself, as picked.
                    values[index] = path;
                    if (labels[index] != null) labels[index].setText(video + " (no frame could be read)");
                    this.lastFramesNote = "none";
                    return;
                }
                for (int k = 0; k < frames.length; k++) {
                    if (made[k] == null) continue;
                    int row = frames[k][0];
                    values[row] = made[k];
                    if (labels[row] != null) labels[row].setText(new File(made[k]).getName() + " \u00b7 " + (frames[k][1] < 0 ? "last" : "first") + " frame of " + video);
                }
                this.lastFramesNote = frames.length > 1 && made[1] != null ? "first and last frame" : "first frame";
            });
        }, "pulsekit-params-frames").start();
    }

    /** A file set's source MIDI, copied into ~/.pulsekit/pyjav-in for a program; null when none is picked. */
    /** The Preview shown last, for the tests. */
    javax.swing.JDialog lastParamsPreview;

    /** A thumbnail of the picture at path, in a small dialog (the file's name as its title). */
    void previewPicture(String path) {
        this.previewPicture(path, null);
    }

    /** As above; `row` (the picture's Params row): Crop there, its crop can fill the row. */
    void previewPicture(String path, java.util.function.Consumer<File> row) {
        java.awt.image.BufferedImage image = null;
        try {
            image = javax.imageio.ImageIO.read(new File(path));
        } catch (Exception ignored) {
        }
        JOptionPane pane;
        if (image == null) {
            pane = new JOptionPane("The picture could not be read (Java shows PNG, JPEG, GIF and BMP).", JOptionPane.INFORMATION_MESSAGE);
        } else {
            int max = 320;
            double scale = Math.min(1.0, Math.min(max / (double) image.getWidth(), max / (double) image.getHeight()));
            int w = Math.max(1, (int) Math.round(image.getWidth() * scale));
            int h = Math.max(1, (int) Math.round(image.getHeight() * scale));
            JLabel thumb = new JLabel(new javax.swing.ImageIcon(image.getScaledInstance(w, h, java.awt.Image.SCALE_SMOOTH)));
            thumb.setName("params-preview-image");
            JLabel size = new JLabel(image.getWidth() + " \u00d7 " + image.getHeight());
            JPanel box = new JPanel(new BorderLayout(0, 6));
            box.add(thumb, BorderLayout.CENTER);
            // Upscale: ImageUpscaler with this picture, its Params open; Return opens this program's Params again.
            JButton upscale = new JButton(UPSCALE_PREVIEW);
            upscale.setName("params-preview-upscale");
            upscale.addActionListener(e -> this.upscalePreview(path, upscale));
            JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 6, 0));
            if (row != null) {
                // Crop: the picture with the crop frame on; its menu has Use the crop in this row.
                JButton crop = new JButton(CROP_PREVIEW);
                crop.setName("params-preview-crop");
                crop.addActionListener(e -> {
                    java.awt.Window shown = SwingUtilities.getWindowAncestor(crop);
                    if (shown != null) shown.dispose();
                    this.cropPicture(path, row);
                });
                actions.add(crop);
            }
            actions.add(upscale);
            JPanel foot = new JPanel(new BorderLayout(8, 4));
            foot.add(size, BorderLayout.WEST);
            foot.add(actions, BorderLayout.EAST);
            // Not 4:7, or smaller than the picture ImageUpscaler made last: said under the picture.
            String note = previewNote(path);
            if (note != null) {
                JLabel says = new JLabel("<html><body style='width:300px'>" + note.replace("&", "&amp;").replace("<", "&lt;") + "</body></html>");
                says.setName("params-preview-note");
                foot.add(says, BorderLayout.SOUTH);
            }
            box.add(foot, BorderLayout.SOUTH);
            pane = new JOptionPane(box, JOptionPane.PLAIN_MESSAGE);
        }
        javax.swing.JDialog dialog = pane.createDialog(app, new File(path).getName());
        dialog.setModal(false);
        this.lastParamsPreview = dialog;
        dialog.setVisible(true);
    }

    static final String UPSCALE_PREVIEW = "Upscale";

    static final String CROP_PREVIEW = "Crop";

    /** Preview's note for the picture (UpscaleCheck.previewNote): why upscaling or cropping could be needed, or null. */
    static String previewNote(String path) {
        try {
            File f = new File(path);
            return f.isFile() ? UpscaleCheck.previewNote(PromptDb.dir(), f.getName(), MediaDir.head(f)) : null;
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * Preview's Upscale: the Preview and the Params closed (what was picked kept, as with the window's X),
     * then ImageUpscaler with the picture as its input, its Params open; Return to the program opens its Params.
     */
    void upscalePreview(String path, java.awt.Component from) {
        final String program = app.pyName;
        java.awt.Window preview = SwingUtilities.getWindowAncestor(from);
        if (preview != null) preview.dispose();
        for (java.awt.Window w : java.awt.Window.getWindows()) {
            if (w instanceof javax.swing.JDialog && w.isShowing() && String.valueOf(((javax.swing.JDialog) w).getTitle()).startsWith("Parameters \u00b7 ")) w.dispose();
        }
        final Runnable back = program == null ? null : () -> {
            app.showView("py");
            app.programMenus.selectListedProgram("Java", program);
            SwingUtilities.invokeLater(() -> app.pyJav.openParams());
        };
        SwingUtilities.invokeLater(() -> {
            RefImages.upscale(app, new File(path), null, null);
            if (back != null) this.setReturn("Return to " + program.replaceAll("\\.java$", ""), back);
        });
    }

    /** Clear: a file picked by mistake leaves the row (a second reference image, say). */
    /** A run going on: its live news and the "Running…" line and top line it set last. */
    static final class Shown {
        final JavaRun.Live live;
        final String head;
        final String[] lastLine, lastTop;

        Shown(JavaRun.Live live, String head, String[] lastLine, String[] lastTop) {
            this.live = live;
            this.head = head;
            this.lastLine = lastLine;
            this.lastTop = lastTop;
        }
    }

    /** Beside Output's headline: the run's state and time ("vst_render.py: Running… 10:05 elapsed"). */
    JLabel pyStatus;

    /** How many lines of the arguments show at once. */
    static final int ARGS_LINES = 3;

    /** The runs going on, by program. */
    static final java.util.Map<String, Shown> RUNNING = new java.util.concurrent.ConcurrentHashMap<String, Shown>();

    /** The program picked again while its run goes on: its "Running…" line (time and news) shown again and kept up. */
    boolean showRunning(String name) {
        Shown r = name == null ? null : RUNNING.get(name);
        if (r == null || r.live.done || r.live.aborted()) return false;
        long now = System.currentTimeMillis();
        String tail = JavaRun.runningTail(r.live);
        String line = tail.length() == 0 ? "Running\u2026" : tail;
        if (app.pyLog != null) {
            app.pyLog.setText(line);
            app.pyLog.setCaretPosition(app.pyLog.getDocument().getLength());
        }
        if (this.pyStatus != null) this.pyStatus.setText(name + ": " + JavaRun.runningStatus(r.live, now));
        r.lastLine[0] = line;
        r.lastTop[0] = JavaRun.runningTop(name, r.live, now);
        app.setNow(r.lastTop[0]);
        return true;
    }

    /** The menu Playlist showed last (for the tests). */
    static javax.swing.JPopupMenu lastPlaylistMenu;

    /** Playlist: one of Pulsekit's playlists (.pls) for a batch program's folder or list. */
    static JButton playlistButton(ProgramParams.Param p, final String[] values, final int index, final JLabel chosen) {
        final JButton b = new JButton("Playlist");
        b.setName("params-pls:" + p.token);
        b.setToolTipText("One of Pulsekit's playlists: its files are the ones used");
        b.addActionListener(e -> {
            javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
            java.util.List<String> names = Playlist.withFiles(PromptDb.dir());
            if (names.isEmpty()) {
                javax.swing.JMenuItem none = new javax.swing.JMenuItem("No playlists yet");
                none.setEnabled(false);
                m.add(none);
            }
            for (final String n : names) {
                javax.swing.JMenuItem it = new javax.swing.JMenuItem(n);
                it.setName("params-pls-pick:" + n);
                it.addActionListener(ev -> {
                    values[index] = Playlist.file(PromptDb.dir(), n).getAbsolutePath();
                    chosen.setText(n + Playlist.EXT);
                });
                m.add(it);
            }
            MenuCancel.add(m);
            lastPlaylistMenu = m;
            if (b.isShowing()) m.show(b, 0, b.getHeight());
        });
        return b;
    }

    /**
     * A drop-down row (vst_render's Model A, Model B...): its list picks the row's value, kept in a field
     * that is not shown (fields[i], as the typed rows' are); the field set (Suggested, Defaults) moves the list.
     */
    /** Leave one LoRA out (SogniPadd's --lora_off): "(none)" and the LoRAs row's LoRAs, made again from that row's text each time it opens. */
    javax.swing.JComboBox<String> loraOffBox(final ProgramParams.Param p, final java.util.List<ProgramParams.Param> ps, final String[] values, final JTextField[] fields, final javax.swing.JTextArea[] areas, int i) {
        final JTextField field = new JTextField(values[i] == null ? "" : values[i].trim(), 10);
        field.setName("params-field:" + p.token);
        fields[i] = field;
        int lorasAt = -1;
        for (int k = 0; k < ps.size(); k++) if (ps.get(k).token.equals("--loras")) lorasAt = k;
        final int at = lorasAt;
        final String hint = at >= 0 ? ps.get(at).hint : "";
        final javax.swing.JComboBox<String> list = new javax.swing.JComboBox<String>();
        list.setName("params-dropdown:" + p.token);
        final java.util.List<String[]> shown = new java.util.ArrayList<String[]>();
        final boolean[] filling = {false};
        final Runnable refill = () -> {
            String loras = at < 0 ? "" : fields[at] != null ? fields[at].getText() : areas[at] != null ? areas[at].getText() : values[at];
            shown.clear();
            shown.addAll(ProgramParams.loraOffChoices(loras, hint));
            filling[0] = true;
            list.removeAllItems();
            int sel = 0;
            for (int k = 0; k < shown.size(); k++) {
                list.addItem(shown.get(k)[0]);
                if (shown.get(k)[1].equalsIgnoreCase(field.getText().trim())) sel = k;
            }
            list.setSelectedIndex(sel);
            filling[0] = false;
        };
        refill.run();
        list.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {
                refill.run();
            }

            public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {}

            public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {}
        });
        list.addActionListener(e -> {
            if (filling[0]) return;
            int k = list.getSelectedIndex();
            if (k >= 0 && k < shown.size()) field.setText(shown.get(k)[1]);
        });
        return list;
    }

    javax.swing.JComboBox<String> dropdown(final ProgramParams.Param p, String value, JTextField[] fields, int i) {
        final JTextField field = new JTextField(value == null ? "" : value.trim(), 10);
        field.setName("params-field:" + p.token);
        fields[i] = field;
        final javax.swing.JComboBox<String> list = new javax.swing.JComboBox<String>(p.choices);
        list.setName("params-dropdown:" + p.token);
        final java.util.List<String> vals = java.util.Arrays.asList(p.choiceValues != null ? p.choiceValues : p.choices);
        final boolean[] syncing = {false};
        list.setSelectedIndex(Math.max(0, vals.indexOf(field.getText().trim())));
        list.addActionListener(e -> {
            if (syncing[0]) return;
            syncing[0] = true;
            field.setText(p.choiceValue(Math.max(0, list.getSelectedIndex())));
            syncing[0] = false;
        });
        field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            void follow() {
                if (syncing[0]) return;
                syncing[0] = true;
                list.setSelectedIndex(Math.max(0, vals.indexOf(field.getText().trim())));
                syncing[0] = false;
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                follow();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                follow();
            }

            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                follow();
            }
        });
        return list;
    }

    /**
     * Rows shown only when other rows are so (ProgramParams.shown: Model A's number of kits when Model A is
     * "the first N kits"): hidden or shown again as the switches are ticked and the values picked.
     */
    void showRows(JPanel form, int[] rowStarts, final List<ProgramParams.Param> ps, final JTextField[] fields, final javax.swing.JCheckBox[] checks) {
        final java.awt.Component[] all = form.getComponents();
        final java.util.List<Runnable> rows = new java.util.ArrayList<Runnable>();
        final java.util.function.IntFunction<String> valueOf = j -> checks[j] != null ? (checks[j].isSelected() ? "on" : "") : fields[j] != null ? fields[j].getText() : "";
        for (int i = 0; i < ps.size(); i++) {
            final ProgramParams.Param p = ps.get(i);
            if (p.showWhen == null) continue;
            int end = i + 1 < ps.size() ? rowStarts[i + 1] : all.length;
            final java.awt.Component[] mine = java.util.Arrays.copyOfRange(all, rowStarts[i], end);
            rows.add(() -> {
                boolean show = ProgramParams.shown(p, ps, valueOf);
                for (java.awt.Component c : mine) {
                    if (c.isVisible() == show) continue;
                    c.setVisible(show);
                    if (c.getParent() != null) {
                        c.getParent().revalidate();
                        c.getParent().repaint();
                    }
                }
            });
        }
        if (rows.isEmpty()) return;
        final Runnable update = () -> {
            for (Runnable r : rows) r.run();
        };
        for (javax.swing.JCheckBox c : checks) if (c != null) c.addItemListener(e -> update.run());
        for (JTextField f : fields) {
            if (f == null) continue;
            f.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                public void insertUpdate(javax.swing.event.DocumentEvent e) {
                    update.run();
                }

                public void removeUpdate(javax.swing.event.DocumentEvent e) {
                    update.run();
                }

                public void changedUpdate(javax.swing.event.DocumentEvent e) {
                    update.run();
                }
            });
        }
        update.run();
    }

    /** The tab the Params page showed last (vst_render's), opened again next time. */
    static String paramsTab;

    /**
     * The form's rows moved onto their tabs (ProgramParams.tabs), the Plugins tab with the favourite,
     * recently used and folder lists under its rows; the form itself when the rows have no tabs.
     */
    java.awt.Component onTabs(JPanel form, int[] rowStarts, final List<ProgramParams.Param> ps, final String[] values, final JLabel[] fileLabels, final javax.swing.JCheckBox[] uses) {
        List<String> names = ProgramParams.tabs(ps);
        if (names.isEmpty()) return form;
        java.awt.Component[] all = form.getComponents();
        java.util.LinkedHashMap<String, JPanel> pages = new java.util.LinkedHashMap<String, JPanel>();
        // Each page's rows: the label only as wide as the page's labels, the rest for the row's buttons and names.
        for (String t : names) pages.put(t, new JPanel(new java.awt.GridBagLayout()));
        java.util.Map<String, int[]> rowsIn = new java.util.HashMap<String, int[]>();
        String last = names.get(names.size() - 1);
        for (int i = 0; i < ps.size(); i++) {
            int end = i + 1 < ps.size() ? rowStarts[i + 1] : all.length;
            String tab = ps.get(i).tab != null ? ps.get(i).tab : last;
            JPanel page = pages.get(tab);
            int[] at = rowsIn.computeIfAbsent(tab, x -> new int[] {0, 0});
            for (int k = rowStarts[i]; k < end; k++) {
                java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
                c.gridx = at[1] % 2;
                c.gridy = at[1] / 2;
                c.weightx = c.gridx == 0 ? 0 : 1;
                c.fill = java.awt.GridBagConstraints.HORIZONTAL;
                c.anchor = java.awt.GridBagConstraints.WEST;
                c.insets = new java.awt.Insets(3, 0, 3, c.gridx == 0 ? 12 : 0);
                // A long label wraps (two lines) instead of widening the label column.
                if (c.gridx == 0 && all[k] instanceof JLabel) {
                    JLabel l = (JLabel) all[k];
                    String text = l.getText();
                    if (text != null && !text.startsWith("<html>") && l.getPreferredSize().width > TAB_LABEL_WIDTH) {
                        l.setToolTipText(text);
                        l.setText("<html><body style='width:" + TAB_LABEL_WIDTH + "px'>" + text.replace("&", "&amp;").replace("<", "&lt;") + "</body></html>");
                    }
                }
                page.add(all[k], c);
                at[1]++;
            }
        }
        final javax.swing.JTabbedPane tabs = new javax.swing.JTabbedPane();
        tabs.setName("params-tabs");
        for (java.util.Map.Entry<String, JPanel> e : pages.entrySet()) {
            JPanel holder = new JPanel(new BorderLayout(0, 10));
            holder.add(e.getValue(), BorderLayout.NORTH);
            if (ProgramParams.PLUGINS.equals(e.getKey())) {
                holder.add(this.pluginPicks(ps, values, fileLabels, uses), BorderLayout.CENTER);
                // Plugin check recommended (a session with other plugins or kits loaded): in red at the top.
                JPanel top = new JPanel(new BorderLayout(0, 6));
                this.pluginCheckNote = new JLabel();
                this.pluginCheckNote.setName("params-plugin-check");
                this.pluginCheckNote.setForeground(new java.awt.Color(0xE5, 0x48, 0x4D));
                this.pluginCheckRows.clear();
                this.showPluginCheck();
                top.add(this.pluginCheckNote, BorderLayout.NORTH);
                top.add(e.getValue(), BorderLayout.CENTER);
                holder.remove(e.getValue());
                holder.add(top, BorderLayout.NORTH);
            }
            if (ProgramParams.FILES.equals(e.getKey())) holder.add(this.filesPanel(), BorderLayout.CENTER);
            // The benches' tabs: Delete extracted files (on with Settings' Don't delete the benches' unzipped files).
            if (ProgramParams.MODEL.equals(e.getKey()) || ProgramParams.HITS.equals(e.getKey())) holder.add(this.deleteExtractedRow(e.getKey(), ps), BorderLayout.CENTER);
            holder.setName("params-tab:" + e.getKey());
            tabs.addTab(e.getKey(), holder);
        }
        // The tab open last, also after Pulsekit is started again (~/.pulsekit/params-tab.txt).
        final File home = new File(System.getProperty("user.home", "."));
        if (paramsTab == null && PluginFiles.kept(PluginFiles.paramsTabFile(home)).length() > 0) paramsTab = PluginFiles.kept(PluginFiles.paramsTabFile(home));
        int at = paramsTab == null ? -1 : names.indexOf(paramsTab);
        if (at >= 0) tabs.setSelectedIndex(at);
        tabs.addChangeListener(e -> {
            paramsTab = tabs.getTitleAt(tabs.getSelectedIndex());
            PluginFiles.keep(PluginFiles.paramsTabFile(home), paramsTab);
        });
        return tabs;
    }

    /** A .dll picked for a plugin row: said at once when it is a 32-bit plugin (Carla's bridge plays it) or no plugin. */
    void dllNotice(java.awt.Component at, File f) {
        String problem = DllInfo.problem(f);
        if (problem == null && f != null && DllInfo.isSoundFont(f)) app.setNow(DllInfo.SOUNDFONT);
        if (problem == null) return;
        File rack = DllInfo.BRIDGED.equals(problem) ? carlaRack() : null;
        String text = DllInfo.BRIDGED.equals(problem) ? DllInfo.bridgedNote(f, rack) : "\u2718 " + problem;
        pluginTestSaid = text;
        app.setNow(text.split("\n")[0]);
        if (pluginTestQuiet) return;
        if (rack != null && editRow != null) {
            // A 32-bit plugin and Carla's rack found: its window (the rack, the plugin in it) opened now, when asked.
            int ans = JOptionPane.showOptionDialog(at, text + "\n\nOpen it in Carla's rack now to load its kit (Edit settings)?", "Plugin \u00b7 " + f.getName(),
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, new Object[] {"Open in Carla", "Not now"}, "Open in Carla");
            if (ans == 0) editRow.doClick();
        } else {
            JOptionPane.showMessageDialog(at, text, "Plugin \u00b7 " + f.getName(), DllInfo.BRIDGED.equals(problem) ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        }
    }

    /** The row's Edit settings while its plugin is being chosen (Open in Carla presses it). */
    private JButton editRow;

    /** Carla's rack in the plugin folders (and Carla's usual places), kept for vst_render when found. */
    static File carlaRack() {
        File rack = DllInfo.carlaRack(pluginFolders());
        DllInfo.keepRack(PromptDb.dir(), rack);
        return rack;
    }

    /** The VST folders Pulsekit looks in (Plugin folders). */
    static List<String> pluginFolders() {
        PluginLibrary.load(PromptDb.dir());
        String home = System.getProperty("user.home", ".");
        List<String> out = new ArrayList<String>(PluginLibrary.folders(PluginLibrary.VST3, false, home));
        for (String f : PluginLibrary.folders(PluginLibrary.VST2, false, home)) if (!out.contains(f)) out.add(f);
        return out;
    }

    /** The tests: the Params' plugin Test said last (the verdict), and whether to show it in a window. */
    static volatile String pluginTestSaid = "";
    static boolean pluginTestQuiet;

    /** Parts' window shown last, and the tests' answer to it (null: asked). */
    static PartsDialog.Panel lastParts;
    static java.util.function.Function<PartsDialog.Panel, Integer> partsAnswer;

    /** Plugin rows 1 to 4's files (null: none chosen, or its row unticked). */
    String[] pluginRows(List<ProgramParams.Param> ps, String[] values, javax.swing.JCheckBox[] uses) {
        String[] out = new String[4];
        for (int i = 0; i < ps.size() && i < values.length; i++) {
            String t = ps.get(i).token;
            if (!t.matches("--plugin[234]?")) continue;
            if (uses != null && i < uses.length && uses[i] != null && !uses[i].isSelected()) continue;
            int r = t.equals("--plugin") ? 1 : t.charAt(t.length() - 1) - '0';
            out[r - 1] = values[i] == null || values[i].trim().isEmpty() ? null : values[i];
        }
        return out;
    }

    /** The row's kit name as vst_render's --kit_name (its settings are that kit's), or none. */
    static List<String> rowKit(List<ProgramParams.Param> ps, String[] values, String pluginToken) {
        return rowKit(ps, values, null, pluginToken);
    }

    /**
     * The row's kit name as the open Params show it now: its field's text (typed or chosen, not yet OK'd:
     * values has it only after OK), else values'. Test and Edit settings then use the kit on screen.
     */
    static List<String> rowKit(List<ProgramParams.Param> ps, String[] values, JTextField[] fields, String pluginToken) {
        List<String> out = new ArrayList<String>();
        String kitToken = "--kit_name" + pluginToken.substring("--plugin".length());
        for (int i = 0; i < ps.size() && i < values.length; i++) {
            if (!ps.get(i).token.equals(kitToken)) continue;
            String kit = fields != null && i < fields.length && fields[i] != null ? KitPacks.tidy(fields[i].getText()) : values[i];
            if (kit != null && kit.trim().length() > 0) {
                out.add("--kit_name");
                out.add(kit.trim());
            }
        }
        return out;
    }

    /** Tests: the answer the kit name question gets (null: asked; "" the plugin's own settings, no kit name). */
    static String kitNameAnswer;
    /** What the kit name question said last (for the tests). */
    static String lastKitNameAsk;

    /** Tests: the answer to "is the kit loaded the one named?" (null: asked). */
    static Boolean kitSameAnswer;
    /** That question as asked last (for the tests). */
    static String lastKitSameAsk;

    /** A kit's settings file as vst_render names it: ~/.pulsekit/vst/<plugin> [<kit>].state. */
    static File kitStateFile(File plug, String kit) {
        String name = plug.getName().replaceAll("(?i)\\.(vst3|dll|clap|lv2|so|component|vst)$", "");
        return new File(new File(new File(System.getProperty("user.home"), ".pulsekit"), "vst"), name + " [" + kit.replaceAll("[\\\\/:*?\"<>|]", "_") + "].state");
    }

    /** The kit's settings files as they are (path to bytes; a file not there: null), to put back. */
    static java.util.Map<String, byte[]> keptKitFiles(File plug, String kit) {
        java.util.Map<String, byte[]> out = new java.util.LinkedHashMap<String, byte[]>();
        File f = kitStateFile(plug, kit);
        for (String end : new String[] {"", ".params.json", ".load"}) {
            File one = new File(f.getPath() + end);
            try {
                out.put(one.getPath(), one.isFile() ? java.nio.file.Files.readAllBytes(one.toPath()) : null);
            } catch (Exception ex) {
                out.put(one.getPath(), null);
            }
        }
        return out;
    }

    /**
     * Edit settings with a kit named on the row, its window closed: is the kit loaded the one named? No: its
     * name asked (the field set to it), the settings just saved kept as that kit's, and the named kit's own
     * settings put back as they were (or none, when it had none). Yes, or no name given: as saved.
     */
    void confirmSavedKit(java.awt.Component at, List<ProgramParams.Param> ps, String pluginToken, File plug, String log, String named, java.util.Map<String, byte[]> kept) {
        lastKitNamed = null;
        String wrote = null;
        for (String l : log.split("\n")) if (l.trim().startsWith("Wrote Plugin settings: ")) wrote = l.trim().substring("Wrote Plugin settings: ".length()).trim();
        if (wrote == null || !wrote.toLowerCase(java.util.Locale.ROOT).endsWith(".state")) return;
        lastKitSameAsk = "Is the kit loaded in " + plugName(plug.getPath()) + " now " + named + " (its drum package and kit)? "
            + "No: you are asked its name, and " + named + " keeps its own settings.";
        Boolean same = kitSameAnswer;
        if (same == null) {
            int got = JOptionPane.showConfirmDialog(at, "<html><body style='width:340px'>" + lastKitSameAsk + "</body></html>", "Kit loaded \u00b7 " + plugName(plug.getPath()),
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            same = got != JOptionPane.NO_OPTION;
        }
        if (same) return;
        JTextField field = null;
        String kitToken = "--kit_name" + pluginToken.substring("--plugin".length());
        if (this.shownFields != null && this.shownParams == ps)
            for (int i = 0; i < ps.size() && i < this.shownFields.length; i++) if (ps.get(i).token.equals(kitToken)) field = this.shownFields[i];
        if (field != null) field.setText("");
        boolean go = this.askRowKit(at, ps, pluginToken, plug);
        java.util.List<String> kit = rowKit(ps, new String[ps.size()], this.shownParams == ps ? this.shownFields : null, pluginToken);
        if (!go || kit.isEmpty() || kit.get(1).equals(named)) {
            if (field != null && (!go || kit.isEmpty())) field.setText(named);
            return;
        }
        File to = kitStateFile(plug, kit.get(1));
        try {
            for (String end : new String[] {"", ".params.json", ".load"}) {
                File from = new File(wrote + end);
                if (from.isFile()) java.nio.file.Files.copy(from.toPath(), new File(to.getPath() + end).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            // The named kit's own settings as they were before the window was opened.
            if (kept != null) for (java.util.Map.Entry<String, byte[]> e : kept.entrySet()) {
                File f = new File(e.getKey());
                if (e.getValue() == null) f.delete();
                else java.nio.file.Files.write(f.toPath(), e.getValue());
            }
            lastKitNamed = "Settings kept for " + kit.get(1) + ": " + to.getName() + "; " + named + "'s put back as they were";
        } catch (Exception ex) {
            lastKitNamed = "The settings could not be kept for " + kit.get(1) + ": " + ex.getMessage();
        }
        app.setNow(lastKitNamed);
    }

    /** What naming the kit after Edit settings did last (for the tests). */
    static String lastKitNamed;

    /**
     * Edit settings run with Kit loaded empty, its settings saved as the plugin's own ("Wrote Plugin settings:
     * ...\SSDSampler5.state"): the kit's name asked (askRowKit), then those settings copied as that kit's
     * ("SSDSampler5 [SSD5 Classic Metal_Cracky].state", its .params.json and .load too), so Test and runs of the
     * row play it. No name: they stay the plugin's own.
     */
    void nameSavedKit(java.awt.Component at, List<ProgramParams.Param> ps, String pluginToken, File plug, String log) {
        lastKitNamed = null;
        String wrote = null;
        for (String l : log.split("\n")) if (l.trim().startsWith("Wrote Plugin settings: ")) wrote = l.trim().substring("Wrote Plugin settings: ".length()).trim();
        if (wrote == null || !wrote.toLowerCase(java.util.Locale.ROOT).endsWith(".state") || wrote.contains("[")) return;
        if (!this.askRowKit(at, ps, pluginToken, plug)) return;
        java.util.List<String> kit = rowKit(ps, new String[ps.size()], this.shownParams == ps ? this.shownFields : null, pluginToken);
        if (kit.isEmpty()) return;
        String safe = kit.get(1).replaceAll("[\\\\/:*?\"<>|]", "_");
        String base = wrote.substring(0, wrote.length() - ".state".length());
        File to = new File(base + " [" + safe + "].state");
        try {
            for (String end : new String[] {"", ".params.json", ".load"}) {
                File from = new File(wrote + end);
                if (from.isFile()) java.nio.file.Files.copy(from.toPath(), new File(to.getPath() + end).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            lastKitNamed = "Settings kept for " + kit.get(1) + ": " + to.getName();
        } catch (Exception ex) {
            lastKitNamed = "The settings could not be kept for " + kit.get(1) + ": " + ex.getMessage();
        }
        app.setNow(lastKitNamed);
    }

    /**
     * Which kit was loaded? Its name (the kits named for the plugin before offered) goes into the row's Kit
     * loaded. Without a name the settings stay the plugin's own. False: cancelled.
     */
    boolean askRowKit(java.awt.Component at, List<ProgramParams.Param> ps, String pluginToken, File plug) {
        String kitToken = "--kit_name" + pluginToken.substring("--plugin".length());
        JTextField field = null;
        if (this.shownFields != null && this.shownParams == ps) {
            for (int i = 0; i < ps.size() && i < this.shownFields.length; i++) if (ps.get(i).token.equals(kitToken)) field = this.shownFields[i];
        }
        if (field == null) return true;
        lastKitNameAsk = "Which kit did you load in " + plugName(plug.getPath()) + "? Its settings are kept under this name (Kit loaded), "
            + "so Test and runs of this row play it. Leave it empty to keep them as the plugin's own settings, without a kit name.";
        String name = kitNameAnswer;
        if (name == null) {
            java.util.List<String> known = VstLists.kitsOnlyFor(plug.getPath());
            javax.swing.JComboBox<String> box = new javax.swing.JComboBox<String>(known.toArray(new String[0]));
            box.setEditable(true);
            box.setSelectedItem("");
            JPanel ask = new JPanel(new BorderLayout(0, 6));
            ask.add(new JLabel("<html><body style='width:320px'>" + lastKitNameAsk + "</body></html>"), BorderLayout.NORTH);
            ask.add(box, BorderLayout.CENTER);
            int got = JOptionPane.showConfirmDialog(at, ask, "Kit loaded \u00b7 " + plugName(plug.getPath()), JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (got != JOptionPane.OK_OPTION) return false;
            Object v = box.getEditor().getItem();
            name = v == null ? "" : v.toString();
        }
        name = KitPacks.tidy(name.trim());
        if (name.length() > 0) {
            field.setText(name);
            // A new name (its pack and set) onto the kit lists now, for this plugin: Choose and the next question offer it.
            VstLists.rememberKits("--plugin \"" + plug.getPath() + "\" --kit_name \"" + name + "\"");
        }
        return true;
    }

    /** A plugin row's Test: vst_render --check with the row's map and DrumMidi's jar (the kit's drums heard or not). */
    void testPluginRow(final JButton test, List<ProgramParams.Param> ps, String[] values, String token, String path) {
        if (path == null || path.length() == 0 || !new File(path).exists()) {
            app.setNow("Choose a plugin first (" + token + ")");
            return;
        }
        this.pluginChecked(token);
        final File plug = new File(path);
        String problem = DllInfo.problem(plug);
        if (DllInfo.BRIDGED.equals(problem) || DllInfo.isLv2(plug)) carlaRack();
        if (problem != null && !DllInfo.BRIDGED.equals(problem)) {
            pluginTestSaid = "\u2718 " + problem;
            app.setNow(pluginTestSaid);
            if (!pluginTestQuiet) JOptionPane.showMessageDialog(test, pluginTestSaid, "Test \u00b7 " + plug.getName(), JOptionPane.PLAIN_MESSAGE);
            return;
        }
        List<String> extra = new ArrayList<String>();
        String mapToken = token.equals("--plugin") ? "--map" : token.replace("--plugin", "--map");
        for (int i = 0; i < ps.size(); i++) if (ps.get(i).token.equals(mapToken) && values[i] != null && values[i].trim().length() > 0) {
            extra.add("--map");
            extra.add(values[i].trim());
        }
        extra.addAll(rowKit(ps, values, this.shownParams == ps ? this.shownFields : null, token));
        VstLists.unpackMaps();
        try {
            File jar = new File(new File(PromptDb.dir(), "pyjav-in"), "DrumMidi_CRT.jar");
            List<String> with = JavaRun.withDrumMidi("vst_render.py", new ArrayList<String>(java.util.Arrays.asList("--test")), jar, ProgramFiles.read("Java", "DrumMidi_CRT.jar"));
            with.remove("--test");
            extra.addAll(with);
        } catch (Exception ex) {
            // without the jar: only whether it plays
        }
        test.setEnabled(false);
        app.setNow(PluginsList.testing(plug, false));
        // While it runs: the time taken on the button, what it is doing in the status line.
        final javax.swing.Timer tick = PluginsList.ticker(p -> {
            test.setText(p.split(" ")[0]);
            app.setNow("Testing " + plug.getName() + ": " + p);
        });
        PluginsList.test(pluginTestQuiet ? null : this, plug, false, extra, log -> {
            tick.stop();
            test.setText("Test");
            test.setEnabled(true);
            String v = PluginsList.verdict(plug.getName(), log);
            pluginTestSaid = v;
            app.setNow(v.split("\n")[0]);
            // A plugin whose pads are on other notes: Test's note map from their sounds, put in map.txt when asked.
            lastSuggestion = PluginFiles.suggestion(log);
            if (pluginTestQuiet) return;
            if (lastSuggestion == null) {
                JOptionPane.showMessageDialog(test, v, "Test \u00b7 " + plug.getName(), JOptionPane.PLAIN_MESSAGE);
                return;
            }
            this.offerSuggestion(test, plug, v, lastSuggestion);
        });
    }

    /** Test's suggested note map shown last (for the tests). */
    static PluginFiles.Suggestion lastSuggestion;

    /**
     * Test's verdict with its suggested note map: Add to map.txt (the plugin's section replaced or added),
     * Edit first (map.txt's editor with the lines in it), or Not now.
     */
    void offerSuggestion(java.awt.Component at, File plug, String verdict, PluginFiles.Suggestion s) {
        File home = new File(System.getProperty("user.home", "."));
        javax.swing.JTextArea text = new javax.swing.JTextArea(verdict + "\n\nSome of its drums are on other notes. A note map from their sounds (each pad played alone), for map.txt:\n\n"
            + PluginFiles.suggestionText(s), 22, 80);
        text.setEditable(false);
        text.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 12));
        int ans = JOptionPane.showOptionDialog(at, new JScrollPane(text), "Test \u00b7 " + plug.getName(), JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null,
            new Object[] {"Add to map.txt", "Edit first", "Not now"}, "Add to map.txt");
        File map = PluginFiles.noteMap(home);
        if (ans == 0) {
            boolean ok = PluginFiles.addSuggestion(home, s);
            app.setNow(ok ? "Added [" + s.section + "] to " + map.getPath() + ": Test again to hear it" : "Could not write " + map.getPath());
        } else if (ans == 1) {
            String before = PluginFiles.mapText(map);
            PluginFiles.write(map, PluginFiles.withSection(before, s.section, s.lines));
            if (!this.editNoteMap(at, map)) PluginFiles.write(map, before);
        }
    }

    /** The widest a tab page's label is before it wraps (vst_render's Params: room for the rows' buttons and names). */
    static final int TAB_LABEL_WIDTH = 300;

    /** A plugin's file name for a list: "Riot Drums.vst3". */
    static String plugName(String path) {
        return new File(path).getName();
    }

    /**
     * The Plugins tab's lists: Favourites (the Plugins list's and Plugin Browser's), Recently used (vst_render's
     * runs) and Plugin folders (where VST3 and VST2 plugins are looked for; Folders… changes them). A plugin
     * clicked: Use as plugin 1 to 4 fills that row (and ticks its Use).
     */
    static final String PICKS_TIP = "Favourites and Recently used: click a plugin to use it as plugin 1 to 4, or drag it onto a plugin row";

    /** The Params' switches as shown (their boxes), for the benches' Delete extracted files. */
    javax.swing.JCheckBox[] shownChecks;
    /** The Params' values as typed (folder rows keep theirs here, not in a field). */
    String[] shownValues;
    /** The tests' answer to Delete extracted files' question (null: asked), and what it did. */
    static Boolean deleteExtractedYes;
    static String deleteExtractedSaid;

    /** A row's text now, by its switch ("" when it is not there or empty). */
    String shownValue(List<ProgramParams.Param> ps, String token) {
        for (int i = 0; i < ps.size(); i++) {
            if (!ps.get(i).token.equals(token)) continue;
            javax.swing.text.JTextComponent c = this.shownAreas != null && this.shownAreas[i] != null ? this.shownAreas[i] : this.shownFields != null ? this.shownFields[i] : null;
            if (c != null) return c.getText().trim();
            return this.shownValues != null && this.shownValues[i] != null ? this.shownValues[i].trim() : "";
        }
        return "";
    }

    /** A folder as vst_render takes it: relative ones under the program files folder. */
    File benchPath(String path) {
        File f = new File(path);
        return f.isAbsolute() ? f : new File(this.programFolder(), path);
    }

    /**
     * The benches' unzip folders as vst_render works them out: the cymbal bench's (its Unzip folder, else
     * kits in its work folder), and for the Hit model tab the hit bench's too (both share the cymbal
     * bench's when they run together).
     */
    List<File> benchUnzipFolders(String tab, List<ProgramParams.Param> ps) {
        List<File> out = new ArrayList<File>();
        String outdir = this.shownValue(ps, "--outdir");
        String cymIn = this.shownValue(ps, "--bench_dir").isEmpty() ? this.shownValue(ps, "--dir") : this.shownValue(ps, "--bench_dir");
        String cymUnzip = this.shownValue(ps, "--bench_unzip");
        if (cymUnzip.isEmpty() && !(outdir.isEmpty() && cymIn.isEmpty())) {
            String work = this.shownValue(ps, "--bench_work");
            cymUnzip = new File(work.isEmpty() ? new File(outdir.isEmpty() ? cymIn : outdir, "cymbal-bench").getPath() : work, "kits").getPath();
        }
        if (!cymUnzip.isEmpty()) out.add(this.benchPath(cymUnzip));
        if (ProgramParams.HITS.equals(tab)) {
            String hitUnzip = this.shownValue(ps, "--hit_unzip");
            String hitIn = this.shownValue(ps, "--hit_dir");
            if (hitUnzip.isEmpty() && !(outdir.isEmpty() && hitIn.isEmpty())) hitUnzip = new File(new File(outdir.isEmpty() ? hitIn : outdir, "hit-bench"), "kits").getPath();
            if (!hitUnzip.isEmpty()) {
                File h = this.benchPath(hitUnzip);
                if (!out.contains(h)) out.add(0, h);
            }
        }
        return out;
    }

    /** Delete extracted files: the benches' unzip folders emptied, asked first; on only with Don't delete ticked. */
    JPanel deleteExtractedRow(final String tab, final List<ProgramParams.Param> ps) {
        JPanel row = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 4));
        final JButton del = new JButton(ProgramParams.DELETE_EXTRACTED);
        del.setName("params-delete-extracted:" + tab);
        javax.swing.JCheckBox keep = null;
        for (int i = 0; i < ps.size(); i++) if (ps.get(i).token.equals("--bench_keep") && this.shownChecks != null) keep = this.shownChecks[i];
        final javax.swing.JCheckBox keepBox = keep;
        final Runnable state = () -> {
            boolean on = keepBox != null && keepBox.isSelected();
            del.setEnabled(on);
            del.setToolTipText(on ? "The kits' unpacked renders deleted (DrumMidi's kept results stay)" : ProgramParams.DELETE_EXTRACTED_OFF);
        };
        state.run();
        if (keepBox != null) keepBox.addItemListener(ev -> state.run());
        del.addActionListener(ev -> {
            List<File> there = new ArrayList<File>();
            for (File f : this.benchUnzipFolders(tab, ps)) if (f.isDirectory()) there.add(f);
            if (there.isEmpty()) {
                deleteExtractedSaid = "No extracted files to delete";
                app.setNow(deleteExtractedSaid);
                return;
            }
            StringBuilder list = new StringBuilder();
            for (File f : there) list.append("\n").append(f.getPath());
            boolean yes = deleteExtractedYes != null ? deleteExtractedYes.booleanValue()
                : JOptionPane.showConfirmDialog(del, "Delete the extracted files in:" + list + "\n\nDrumMidi's kept results stay; the next bench unpacks the kits' zips again. Are you sure?",
                    ProgramParams.DELETE_EXTRACTED, JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
            if (!yes) return;
            int gone = 0;
            for (File f : there) {
                File[] in = f.listFiles();
                if (in != null) for (File k : in) {
                    deleteTree(k);
                    gone++;
                }
            }
            deleteExtractedSaid = "Deleted the extracted files: " + gone + (gone == 1 ? " kit" : " kits") + " in " + there.size() + (there.size() == 1 ? " folder" : " folders");
            app.setNow(deleteExtractedSaid);
        });
        row.add(del);
        return row;
    }

    static void deleteTree(File f) {
        File[] in = f.isDirectory() && !java.nio.file.Files.isSymbolicLink(f.toPath()) ? f.listFiles() : null;
        if (in != null) for (File k : in) deleteTree(k);
        f.delete();
    }

    JPanel pluginPicks(final List<ProgramParams.Param> ps, final String[] values, final JLabel[] fileLabels, final javax.swing.JCheckBox[] uses) {
        PluginLibrary.load(PromptDb.dir());
        final String home = System.getProperty("user.home", ".");
        final javax.swing.DefaultListModel<String> favModel = new javax.swing.DefaultListModel<String>(), recentModel = new javax.swing.DefaultListModel<String>(),
            folderModel = new javax.swing.DefaultListModel<String>();
        final Runnable fill = () -> {
            favModel.clear();
            for (String f : PluginLibrary.favouritePaths()) {
                PluginLibrary.Type t = PluginLibrary.typeOf(new File(f));
                if (t != null && (PluginLibrary.VST3.equals(t.name) || PluginLibrary.VST2.equals(t.name))) favModel.addElement(f);
            }
            recentModel.clear();
            for (String f : PluginLibrary.recent()) recentModel.addElement(f);
            folderModel.clear();
            for (String type : new String[] {PluginLibrary.VST3, PluginLibrary.VST2})
                for (String f : PluginLibrary.folders(type, false, home)) if (!folderModel.contains(f)) folderModel.addElement(f);
        };
        fill.run();
        JPanel lists = new JPanel(new GridLayout(1, 3, 8, 0));
        // One line above the lists says what a click does (under each list, the form's last pixels cut it off).
        JPanel out = new JPanel(new BorderLayout(0, 4));
        out.setName("params-plugin-picks");
        JLabel tip = new JLabel(PICKS_TIP);
        tip.setName("params-plugin-picks-tip");
        tip.setFont(tip.getFont().deriveFont(11f));
        out.add(tip, BorderLayout.NORTH);
        out.add(lists, BorderLayout.CENTER);
        lists.add(this.pickList("Favourites", "params-favourites", favModel, ps, values, fileLabels, uses, "No favourites yet (Plugins list: Add to favourites)"));
        lists.add(this.pickList("Recently used", "params-recent", recentModel, ps, values, fileLabels, uses, "None yet: the plugins of vst_render's runs"));
        JPanel folders = new JPanel(new BorderLayout(0, 4));
        javax.swing.JList<String> folderList = new javax.swing.JList<String>(folderModel);
        folderList.setName("params-plugin-folders");
        folderList.setVisibleRowCount(5);
        folders.add(new JScrollPane(folderList), BorderLayout.CENTER);
        JButton change = new JButton("Folders\u2026");
        change.setName("params-plugin-folders-change");
        change.setToolTipText("Where VST3 and VST2 plugins are looked for (the Plugin Browser's folders)");
        change.addActionListener(e -> {
            if (PluginBrowser.foldersDialog(SwingUtilities.getWindowAncestor(change))) {
                fill.run();
                // New folders: the Plugins list looks through them next time.
                PluginsList.kept = null;
            }
        });
        // (Beside the title, not under the list: there the row's height hid it.)
        JPanel head = new JPanel(new BorderLayout(6, 0));
        head.add(new JLabel("Plugin folders"), BorderLayout.WEST);
        change.setMargin(new java.awt.Insets(0, 6, 0, 6));
        // Scan: the folders looked through again (a plugin installed, or one taken away); Plugins list: the
        // plugins found, Use as… puts one on a row (Plugin 1 to 4, CLAP plugin, Effect plugin).
        JButton scan = new JButton("Scan");
        scan.setName("params-plugin-scan");
        scan.setMargin(new java.awt.Insets(0, 6, 0, 6));
        scan.setToolTipText("Look through the plugin folders again: the Plugins list shows what is there now");
        scan.addActionListener(e -> app.setNow("Scan: " + PluginsList.rescan() + " in the plugin folders"));
        JButton listButton = new JButton("Plugins list");
        listButton.setName("params-plugins-list");
        listButton.setMargin(new java.awt.Insets(0, 6, 0, 6));
        listButton.setToolTipText("The installed plugins: test one, load its kit, or use it as plugin 1 to 4, the CLAP plugin or the effect");
        listButton.addActionListener(e -> {
            File picked = PluginsList.show(this, SwingUtilities.getWindowAncestor(listButton), "", ProgramParams.useTargets(ps));
            if (picked == null || PluginsList.usedAs == null) return;
            rememberVstFolder(picked.getParentFile());
            this.usePlugin(ps, values, fileLabels, uses, PluginsList.usedAs, picked.getAbsolutePath());
        });
        JPanel headButtons = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 4, 0));
        headButtons.add(change);
        headButtons.add(scan);
        headButtons.add(listButton);
        head.add(headButtons, BorderLayout.EAST);
        folders.add(head, BorderLayout.NORTH);
        lists.add(folders);
        // A plugin made a favourite (or a run made recent) while the Params are open, in the Plugin Browser
        // or the Plugins list: the lists again each time the Params window comes back to the front.
        final Runnable refresh = () -> SwingUtilities.invokeLater(() -> refreshPicks(favModel, recentModel, fill));
        PluginLibrary.changed.add(refresh);
        out.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & (java.awt.event.HierarchyEvent.SHOWING_CHANGED | java.awt.event.HierarchyEvent.DISPLAYABILITY_CHANGED)) == 0) return;
            if (out.isShowing()) {
                if (!PluginLibrary.changed.contains(refresh)) PluginLibrary.changed.add(refresh);
                java.awt.Window w = SwingUtilities.getWindowAncestor(out);
                if (w != null && !Boolean.TRUE.equals(out.getClientProperty("picks-refresh"))) {
                    out.putClientProperty("picks-refresh", Boolean.TRUE);
                    // Back to the front (from the Plugin Browser, a run): Recently used may have changed too.
                    w.addWindowListener(new java.awt.event.WindowAdapter() {
                        @Override
                        public void windowActivated(java.awt.event.WindowEvent we) {
                            refreshPicks(favModel, recentModel, fill);
                        }

                        @Override
                        public void windowClosed(java.awt.event.WindowEvent we) {
                            PluginLibrary.changed.remove(refresh);
                        }
                    });
                }
            } else if (!out.isDisplayable()) {
                PluginLibrary.changed.remove(refresh);
            }
        });
        return out;
    }

    /** The Plugins tab's lists again, when what they show changed (the list's selection kept otherwise). */
    static void refreshPicks(javax.swing.DefaultListModel<String> favModel, javax.swing.DefaultListModel<String> recentModel, Runnable fill) {
        java.util.List<String> fav = java.util.Collections.list(favModel.elements()), recent = java.util.Collections.list(recentModel.elements());
        javax.swing.DefaultListModel<String> f2 = new javax.swing.DefaultListModel<String>();
        for (String f : PluginLibrary.favouritePaths()) {
            PluginLibrary.Type t = PluginLibrary.typeOf(new File(f));
            if (t != null && (PluginLibrary.VST3.equals(t.name) || PluginLibrary.VST2.equals(t.name))) f2.addElement(f);
        }
        if (fav.equals(java.util.Collections.list(f2.elements())) && recent.equals(PluginLibrary.recent())) return;
        fill.run();
    }

    /**
     * The Files &amp; locations tab: Carla's program and rack plugin (Browse keeps them in ~/.pulsekit, where
     * vst_render looks first) and the note map, map.txt (Edit: its text, with the pads' notes at hand).
     */
    JPanel filesPanel() {
        final File home = new File(System.getProperty("user.home", "."));
        JPanel out = new JPanel(new java.awt.GridBagLayout());
        out.setName("params-files");
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.fill = java.awt.GridBagConstraints.HORIZONTAL;
        c.insets = new java.awt.Insets(4, 0, 4, 8);
        c.gridy = 0;
        this.locationRow(out, c, "carla-app", PluginFiles.CARLA_APP, PluginFiles.carlaAppFile(home), () -> null, true);
        this.locationRow(out, c, "carla-rack", PluginFiles.CARLA_RACK, PluginFiles.carlaRackFile(home), () -> carlaRack(), false);
        // Note names: as the plugin names them (DigiDrum's C-4 is note 48); the pads, Test and map.txt follow it.
        c.gridx = 0;
        c.weightx = 0;
        out.add(new JLabel("<html><body style='width:" + TAB_LABEL_WIDTH + "px'>" + PluginFiles.NOTE_NAMES + "</body></html>"), c);
        PluginFiles.loadNoteNames(home);
        final javax.swing.JComboBox<String> naming = new javax.swing.JComboBox<String>(Engine.NOTE_NAMING_LABELS);
        naming.setName("params-files-note-names");
        for (int k = 0; k < Engine.NOTE_NAMINGS.length; k++) if (Engine.NOTE_NAMINGS[k] == Engine.noteOctaveAt0) naming.setSelectedIndex(k);
        naming.addActionListener(e -> {
            PluginFiles.saveNoteNames(home, Engine.NOTE_NAMINGS[naming.getSelectedIndex()]);
            app.playback.refreshPadLabels();
            app.setNow("Note names: " + PluginFiles.label() + " (Kick 36 is " + Engine.noteName(36) + ")");
        });
        JPanel namingRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        namingRow.add(naming);
        c.gridx = 1;
        c.weightx = 1;
        out.add(namingRow, c);
        c.gridy++;
        c.gridx = 0;
        c.weightx = 0;
        out.add(new JLabel("<html><body style='width:" + TAB_LABEL_WIDTH + "px'>" + PluginFiles.NOTE_MAP + "</body></html>"), c);
        JPanel mapRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        final File map = PluginFiles.noteMap(home);
        final JLabel mapAt = new JLabel(map.isFile() ? map.getPath() : map.getPath() + " (not made yet)");
        mapAt.setName("params-files-map-path");
        JButton edit = new JButton("Edit");
        edit.setName("params-files-map-edit");
        edit.setToolTipText("Opens map.txt: which notes go to which of the plugin's pads (Pads & notes shows Pulsekit's)");
        edit.addActionListener(e -> {
            if (this.editNoteMap(edit, map)) mapAt.setText(map.getPath());
        });
        JButton notes = new JButton(PluginFiles.PAD_NOTES);
        notes.setName("params-files-pad-notes");
        notes.addActionListener(e -> padNotesWindow(notes));
        mapRow.add(edit);
        mapRow.add(notes);
        mapRow.add(mapAt);
        c.gridx = 1;
        c.weightx = 1;
        out.add(mapRow, c);
        return out;
    }

    /** A location row: its label, the path kept (or found), Browse… and Clear. */
    private void locationRow(JPanel out, java.awt.GridBagConstraints c, String name, String label, final File kept, final java.util.function.Supplier<File> found,
        final boolean isApp) {
        c.gridx = 0;
        c.weightx = 0;
        out.add(new JLabel("<html><body style='width:" + TAB_LABEL_WIDTH + "px'>" + label + "</body></html>"), c);
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        final JLabel at = new JLabel();
        at.setName("params-files-path:" + name);
        final Runnable show = () -> at.setText(PluginFiles.shown(PluginFiles.kept(kept), PluginFiles.kept(kept).length() > 0 ? null : found.get()));
        show.run();
        JButton browse = new JButton("Browse\u2026");
        browse.setName("params-files-browse:" + name);
        browse.addActionListener(e -> {
            String now = PluginFiles.kept(kept);
            JFileChooser chooser = new JFileChooser(now.length() > 0 ? new File(now).getParentFile() : lastVstFolder());
            chooser.setDialogTitle(isApp ? "Carla's program (Carla.exe)" : "Carla's rack plugin (CarlaVstShell.dll, Carla-Rack)");
            chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
            if (chooser.showOpenDialog(browse) != JFileChooser.APPROVE_OPTION) return;
            this.keepLocation(browse, kept, chooser.getSelectedFile(), isApp);
            show.run();
        });
        JButton clear = new JButton("Clear");
        clear.setName("params-files-clear:" + name);
        clear.addActionListener(e -> {
            PluginFiles.keep(kept, "");
            show.run();
        });
        row.add(browse);
        row.add(clear);
        row.add(at);
        c.gridx = 1;
        c.weightx = 1;
        out.add(row, c);
        c.gridy++;
    }

    /** A Carla location picked: kept (and said when it is not what the row is for). */
    void keepLocation(java.awt.Component at, File kept, File picked, boolean isApp) {
        boolean right = isApp ? PluginFiles.isCarlaApp(picked) : DllInfo.isRack(picked);
        PluginFiles.keep(kept, picked.getAbsolutePath());
        String said = (right ? "Kept: " : "Kept, though it is not named as Carla's " + (isApp ? "program (Carla.exe)" : "rack (CarlaVstShell.dll, Carla-Rack)") + ": ") + picked.getPath();
        app.setNow(said);
        locationSaid = said;
    }

    /** What a Carla location's Browse said last (for the tests). */
    static String locationSaid = "";

    /**
     * The note map's editor: its text (the template when new); Pads &amp; notes, Check (the map's clear
     * errors, as vst_render says them at a run), Save copy as…; Find, Replace and Replace all; a right-click
     * menu (Cut, Copy, Paste, Select all, and the section clicked: Copy, Cut, Paste after it, Delete…).
     * Save checks the map first and asks when it finds errors. True when saved.
     */
    boolean editNoteMap(java.awt.Component at, File map) {
        final javax.swing.JTextArea text = new javax.swing.JTextArea(PluginFiles.mapText(map), 22, 70);
        JPanel box = this.mapEditor(text, map);
        while (true) {
            int ans = JOptionPane.showOptionDialog(at, box, "Note map \u00b7 map.txt", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                new Object[] {"Save", "Cancel"}, "Save");
            if (ans != 0) return false;
            List<String> problems = PluginFiles.mapProblems(text.getText());
            if (!problems.isEmpty()) {
                int go = JOptionPane.showOptionDialog(at, "The check found " + problems.size() + " problem" + (problems.size() == 1 ? "" : "s") + ":\n\n" + String.join("\n", problems),
                    "Note map \u00b7 check", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE, null, new Object[] {"Back to editing", "Save anyway"}, "Back to editing");
                if (go != 1) continue;
            }
            boolean ok = PluginFiles.write(map, text.getText());
            app.setNow(ok ? "Saved " + map.getPath() : "Could not save " + map.getPath());
            return ok;
        }
    }

    /** The note map editor's panel around its text (see editNoteMap). */
    JPanel mapEditor(final javax.swing.JTextArea text, final File map) {
        text.setName("params-files-map-text");
        text.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 13));
        JPanel box = new JPanel(new BorderLayout(0, 6));
        box.setName("params-files-map-editor");
        box.add(new JScrollPane(text), BorderLayout.CENTER);
        JButton notes = new JButton(PluginFiles.PAD_NOTES);
        notes.setName("params-files-map-pad-notes");
        notes.addActionListener(e -> padNotesWindow(notes));
        JButton check = new JButton("Check");
        check.setName("params-files-map-check");
        check.setToolTipText("Clear errors: a line that is no note=note, the kick or snare left out, a tom sent to the kick's or snare's notes, a note or section twice");
        check.addActionListener(e -> {
            List<String> problems = PluginFiles.mapProblems(text.getText());
            mapCheckSaid = problems.isEmpty() ? "No clear errors found" : String.join("\n", problems);
            JOptionPane.showMessageDialog(check, problems.isEmpty() ? "No clear errors found." : "The check found " + problems.size() + " problem" + (problems.size() == 1 ? "" : "s")
                + ":\n\n" + mapCheckSaid, "Note map \u00b7 check", problems.isEmpty() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        });
        JButton copyAs = new JButton("Save copy as\u2026");
        copyAs.setName("params-files-map-save-copy");
        copyAs.setToolTipText("The text as it is now into another file; map.txt stays as it was");
        copyAs.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser(map.getParentFile());
            chooser.setSelectedFile(new File(map.getParentFile(), "map-copy.txt"));
            if (chooser.showSaveDialog(copyAs) != JFileChooser.APPROVE_OPTION) return;
            File to = chooser.getSelectedFile();
            app.setNow(PluginFiles.write(to, text.getText()) ? "Saved a copy: " + to.getPath() : "Could not save " + to.getPath());
        });
        JButton importMap = new JButton("Import\u2026");
        importMap.setName("params-files-map-import");
        importMap.setToolTipText("Another map file in place of map.txt (asks first; map.txt is kept as map-backup-<date>.txt)");
        importMap.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser(map.getParentFile());
            chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Map files", "txt"));
            if (chooser.showOpenDialog(importMap) != JFileChooser.APPROVE_OPTION) return;
            this.importNoteMap(importMap, text, chooser.getSelectedFile());
        });
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        top.add(new JLabel(map.getPath()));
        top.add(notes);
        top.add(check);
        top.add(importMap);
        top.add(copyAs);
        box.add(top, BorderLayout.NORTH);
        // Find and replace (case aside).
        final javax.swing.JTextField find = new javax.swing.JTextField(12), with = new javax.swing.JTextField(12);
        find.setName("params-files-map-find");
        with.setName("params-files-map-replace-with");
        final JLabel said = new JLabel(" ");
        said.setName("params-files-map-find-said");
        JButton next = new JButton("Find next");
        next.setName("params-files-map-find-next");
        final Runnable findNext = () -> {
            int from = text.getSelectionEnd();
            int found = PluginFiles.findNext(text.getText(), find.getText(), from);
            if (found < 0) {
                said.setText(find.getText().length() == 0 ? " " : "Not found");
                return;
            }
            text.requestFocusInWindow();
            text.select(found, found + find.getText().length());
            said.setText(found < from ? "From the start again" : " ");
        };
        next.addActionListener(e -> findNext.run());
        find.addActionListener(e -> findNext.run());
        JButton replace = new JButton("Replace");
        replace.setName("params-files-map-replace");
        replace.addActionListener(e -> {
            String sel = text.getSelectedText();
            if (sel != null && sel.equalsIgnoreCase(find.getText()) && find.getText().length() > 0) text.replaceSelection(with.getText());
            findNext.run();
        });
        JButton all = new JButton("Replace all");
        all.setName("params-files-map-replace-all");
        all.addActionListener(e -> {
            int[] n = new int[1];
            String now = PluginFiles.replaceAll(text.getText(), find.getText(), with.getText(), n);
            if (n[0] > 0) text.setText(now);
            said.setText(n[0] == 0 ? "Not found" : "Replaced " + n[0]);
        });
        JPanel findRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        findRow.add(new JLabel("Find"));
        findRow.add(find);
        findRow.add(next);
        findRow.add(new JLabel("Replace with"));
        findRow.add(with);
        findRow.add(replace);
        findRow.add(all);
        findRow.add(said);
        box.add(findRow, BorderLayout.SOUTH);
        text.setComponentPopupMenu(null);
        text.addMouseListener(new java.awt.event.MouseAdapter() {
            void maybe(java.awt.event.MouseEvent ev) {
                if (!ev.isPopupTrigger()) return;
                int offset = text.viewToModel(ev.getPoint());
                if (text.getSelectionStart() == text.getSelectionEnd() || offset < text.getSelectionStart() || offset > text.getSelectionEnd()) text.setCaretPosition(Math.max(0, offset));
                mapMenu(text, offset).show(text, ev.getX(), ev.getY());
            }

            @Override
            public void mousePressed(java.awt.event.MouseEvent ev) {
                maybe(ev);
            }

            @Override
            public void mouseReleased(java.awt.event.MouseEvent ev) {
                maybe(ev);
            }
        });
        lastMapText = text;
        lastMapEditor = box;
        return box;
    }

    /**
     * Import: a map file in place of map.txt, when it is one (note=note lines) and the user says so; map.txt
     * is kept as map-backup-<date>.txt first, and the editor shows the map imported. What it said.
     */
    String importNoteMap(java.awt.Component at, javax.swing.JTextArea text, File from) {
        final File home = new File(System.getProperty("user.home", "."));
        String t = PluginFiles.read(from);
        String why = PluginFiles.notAMap(t);
        if (why != null) {
            mapImportSaid = from.getName() + " is not a note map: " + why;
            if (!pluginTestQuiet) JOptionPane.showMessageDialog(at, mapImportSaid, "Note map \u00b7 import", JOptionPane.WARNING_MESSAGE);
            return mapImportSaid;
        }
        List<String> problems = PluginFiles.mapProblems(t);
        String ask = "Replace your note map (map.txt) with " + from.getName() + "?\nYour map now is kept as a backup beside it (map-backup-<date>.txt)."
            + (problems.isEmpty() ? "" : "\n\nThe check finds in it:\n" + String.join("\n", problems));
        if (!pluginTestQuiet && JOptionPane.showConfirmDialog(at, ask, "Note map \u00b7 import", JOptionPane.YES_NO_OPTION,
            problems.isEmpty() ? JOptionPane.QUESTION_MESSAGE : JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            mapImportSaid = "Not imported";
            return mapImportSaid;
        }
        File backup = PluginFiles.importMap(home, t);
        text.setText(t);
        text.setCaretPosition(0);
        mapImportSaid = "Imported " + from.getName() + " as map.txt" + (backup != null ? "; the map before is kept as " + backup.getName() : "");
        app.setNow(mapImportSaid);
        return mapImportSaid;
    }

    static String mapImportSaid = "";

    /** The note map editor's right-click menu at `offset`: Cut, Copy, Paste, Select all; the section there. */
    javax.swing.JPopupMenu mapMenu(final javax.swing.JTextArea text, int offset) {
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        menu.setName("params-files-map-menu");
        boolean selected = text.getSelectionStart() != text.getSelectionEnd();
        javax.swing.JMenuItem cut = new javax.swing.JMenuItem("Cut"), copy = new javax.swing.JMenuItem("Copy"), paste = new javax.swing.JMenuItem("Paste"),
            selectAll = new javax.swing.JMenuItem("Select all");
        cut.setEnabled(selected);
        copy.setEnabled(selected);
        cut.addActionListener(e -> text.cut());
        copy.addActionListener(e -> text.copy());
        paste.addActionListener(e -> text.paste());
        selectAll.addActionListener(e -> text.selectAll());
        menu.add(cut);
        menu.add(copy);
        menu.add(paste);
        menu.add(selectAll);
        menu.addSeparator();
        final int[] at = PluginFiles.sectionAt(text.getText(), offset);
        final String name = at == null ? null : PluginFiles.sectionName(text.getText(), at);
        String clip = clipboardText();
        final boolean isSection = clip != null && clip.trim().startsWith("[") && clip.trim().split("\n", 2)[0].trim().endsWith("]");
        javax.swing.JMenuItem copySec = new javax.swing.JMenuItem(name == null ? "Copy section" : "Copy section [" + name + "]");
        javax.swing.JMenuItem cutSec = new javax.swing.JMenuItem(name == null ? "Cut section" : "Cut section [" + name + "]");
        javax.swing.JMenuItem pasteSec = new javax.swing.JMenuItem(name == null ? "Paste section at the end" : "Paste section after [" + name + "]");
        javax.swing.JMenuItem deleteSec = new javax.swing.JMenuItem(name == null ? "Delete section\u2026" : "Delete section [" + name + "]\u2026");
        copySec.setEnabled(at != null);
        cutSec.setEnabled(at != null);
        deleteSec.setEnabled(at != null);
        pasteSec.setEnabled(isSection);
        copySec.addActionListener(e -> copyText(text.getText().substring(at[0], at[1])));
        cutSec.addActionListener(e -> {
            copyText(text.getText().substring(at[0], at[1]));
            text.setText(PluginFiles.withoutSection(text.getText(), at));
            text.setCaretPosition(Math.min(at[0], text.getText().length()));
        });
        pasteSec.addActionListener(e -> {
            String c = clipboardText();
            if (c != null) text.setText(PluginFiles.pasteSection(text.getText(), at, c));
        });
        deleteSec.addActionListener(e -> {
            int lines = text.getText().substring(at[0], at[1]).trim().split("\n").length;
            if (JOptionPane.showConfirmDialog(text, "Delete the section [" + name + "] (" + lines + " line" + (lines == 1 ? "" : "s") + ")?", "Note map \u00b7 delete section",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) return;
            text.setText(PluginFiles.withoutSection(text.getText(), at));
            text.setCaretPosition(Math.min(at[0], text.getText().length()));
        });
        menu.add(copySec);
        menu.add(cutSec);
        menu.add(pasteSec);
        menu.add(deleteSec);
        lastMapMenu = menu;
        return menu;
    }

    static String clipboardText() {
        try {
            return (String) java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor);
        } catch (Exception ex) {
            return null;
        }
    }

    static void copyText(String t) {
        try {
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(t), null);
        } catch (Exception ex) {
            // (no clipboard: nothing copied)
        }
    }

    /** The map editor's panel and right-click menu shown last, and what Check said (for the tests). */
    static JPanel lastMapEditor;
    static javax.swing.JPopupMenu lastMapMenu;
    static String mapCheckSaid = "";

    /** The note map editor's text shown last (for the tests). */
    static javax.swing.JTextArea lastMapText;

    /** Pulsekit's pads with their MIDI notes, beside the map's editor (not modal). */
    static void padNotesWindow(java.awt.Component at) {
        javax.swing.JTextArea t = new javax.swing.JTextArea(PluginFiles.padNotes());
        t.setEditable(false);
        t.setName("params-pad-notes-text");
        t.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 13));
        javax.swing.JDialog d = new javax.swing.JDialog(SwingUtilities.getWindowAncestor(at), PluginFiles.PAD_NOTES, java.awt.Dialog.ModalityType.MODELESS);
        d.setName("params-pad-notes");
        d.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        d.add(new JScrollPane(t));
        d.pack();
        d.setLocationRelativeTo(at);
        d.setVisible(true);
        lastPadNotes = d;
    }

    static javax.swing.JDialog lastPadNotes;

    /** One of the Plugins tab's plugin lists: a click shows Use as plugin 1 to 4. */
    JPanel pickList(String title, String name, javax.swing.DefaultListModel<String> model, final List<ProgramParams.Param> ps, final String[] values,
        final JLabel[] fileLabels, final javax.swing.JCheckBox[] uses, String empty) {
        JPanel box = new JPanel(new BorderLayout(0, 4));
        box.add(new JLabel(title), BorderLayout.NORTH);
        final javax.swing.JList<String> list = new javax.swing.JList<String>(model);
        list.setName(name);
        list.setVisibleRowCount(5);
        list.setToolTipText(empty);
        list.setCellRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> l, Object v, int i, boolean sel, boolean focus) {
                java.awt.Component c = super.getListCellRendererComponent(l, plugName(String.valueOf(v)), i, sel, focus);
                ((javax.swing.JComponent) c).setToolTipText(String.valueOf(v));
                return c;
            }
        });
        list.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent ev) {
                int at = list.locationToIndex(ev.getPoint());
                if (at < 0) return;
                list.setSelectedIndex(at);
                useMenu(ps, values, fileLabels, uses, list.getModel().getElementAt(at)).show(list, ev.getX(), ev.getY());
            }
        });
        // Dragged onto a plugin row: that row's plugin.
        list.setDragEnabled(true);
        list.setTransferHandler(new javax.swing.TransferHandler() {
            @Override
            public int getSourceActions(javax.swing.JComponent c) {
                return COPY;
            }

            @Override
            protected java.awt.datatransfer.Transferable createTransferable(javax.swing.JComponent c) {
                String v = list.getSelectedValue();
                return v == null ? null : new java.awt.datatransfer.StringSelection(v);
            }
        });
        box.add(new JScrollPane(list), BorderLayout.CENTER);
        return box;
    }

    /** A plugin row taking a plugin dragged from Favourites or Recently used (or a plugin file from the desktop). */
    javax.swing.TransferHandler pluginDrop(final List<ProgramParams.Param> ps, final String[] values, final JLabel[] fileLabels, final javax.swing.JCheckBox[] uses,
        final String token) {
        return new javax.swing.TransferHandler() {
            @Override
            public boolean canImport(TransferSupport s) {
                return s.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.stringFlavor) || s.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor);
            }

            @Override
            public boolean importData(TransferSupport s) {
                try {
                    String path;
                    if (s.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor)) {
                        List<?> files = (List<?>) s.getTransferable().getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor);
                        if (files.isEmpty()) return false;
                        path = ((File) files.get(0)).getAbsolutePath();
                    } else {
                        path = String.valueOf(s.getTransferable().getTransferData(java.awt.datatransfer.DataFlavor.stringFlavor)).trim();
                    }
                    if (path.length() == 0 || !new File(path).exists()) return false;
                    usePlugin(ps, values, fileLabels, uses, token, path);
                    return true;
                } catch (Exception ex) {
                    return false;
                }
            }
        };
    }

    /**
     * Kit loaded's field: a plugin dropped on it (a plugin file's path, from Favourites, Recently used or the
     * desktop) goes to its row's plugin (pluginDrop); other text is typed in as before (`text`).
     */
    javax.swing.TransferHandler kitFieldDrop(final javax.swing.TransferHandler text, final javax.swing.TransferHandler plugin) {
        return new javax.swing.TransferHandler() {
            @Override
            public boolean canImport(TransferSupport s) {
                return plugin.canImport(s) || text != null && text.canImport(s);
            }

            @Override
            public boolean importData(TransferSupport s) {
                if (isPluginPath(s) && plugin.importData(s)) return true;
                return text != null && text.importData(s);
            }

            @Override
            public int getSourceActions(javax.swing.JComponent c) {
                return text == null ? NONE : text.getSourceActions(c);
            }

            @Override
            protected java.awt.datatransfer.Transferable createTransferable(javax.swing.JComponent c) {
                // (The field's own copy and drag of its text, as before.)
                if (!(c instanceof javax.swing.text.JTextComponent)) return null;
                String sel = ((javax.swing.text.JTextComponent) c).getSelectedText();
                return sel == null ? null : new java.awt.datatransfer.StringSelection(sel);
            }

            @Override
            public void exportToClipboard(javax.swing.JComponent c, java.awt.datatransfer.Clipboard clip, int action) {
                if (text != null) text.exportToClipboard(c, clip, action);
            }

            @Override
            public boolean importData(javax.swing.JComponent c, java.awt.datatransfer.Transferable t) {
                return text != null && text.importData(c, t);
            }
        };
    }

    /** What is dropped is a plugin: a file list, or one line of text naming a plugin file (.vst3, .dll, .clap...). */
    static boolean isPluginPath(javax.swing.TransferHandler.TransferSupport s) {
        try {
            if (s.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor)) return true;
            if (!s.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.stringFlavor)) return false;
            String v = String.valueOf(s.getTransferable().getTransferData(java.awt.datatransfer.DataFlavor.stringFlavor)).trim();
            return !v.contains("\n") && v.toLowerCase(java.util.Locale.ROOT).matches(".*\\.(vst3|dll|clap|lv2|so|vst|component|sf2|sfz)$");
        } catch (Exception ex) {
            return false;
        }
    }

    /** The menu a listed plugin shows: Use as plugin 1 to 4 (the page's plugin rows). */
    javax.swing.JPopupMenu useMenu(final List<ProgramParams.Param> ps, final String[] values, final JLabel[] fileLabels, final javax.swing.JCheckBox[] uses, final String path) {
        javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
        m.setName("params-use-menu");
        // The plugin's drum packs and sets (KitChooser.kits): a set picked sets the row's plugin and its Kit loaded.
        java.util.Map<String, java.util.List<String>> packs = new java.util.LinkedHashMap<String, java.util.List<String>>();
        for (java.util.Map.Entry<String, java.util.List<String>> e : KitPacks.packs(KitChooser.kits(path)).entrySet()) {
            java.util.List<String> sets = new java.util.ArrayList<String>();
            for (String set : e.getValue()) if (!VstLists.NOT_KITS.contains(set.toLowerCase(java.util.Locale.ROOT))) sets.add(set);
            if (!sets.isEmpty()) packs.put(e.getKey(), sets);
        }
        for (final String token : ProgramParams.pluginRows(ps)) {
            if (packs.isEmpty() || !token.matches("--plugin\\d?")) {
                javax.swing.JMenuItem item = new javax.swing.JMenuItem(ProgramParams.useAs(token));
                item.setName("params-use-as:" + token);
                item.addActionListener(e -> this.usePlugin(ps, values, fileLabels, uses, token, path));
                m.add(item);
                continue;
            }
            javax.swing.JMenu item = new javax.swing.JMenu(ProgramParams.useAs(token));
            item.setName("params-use-as:" + token);
            javax.swing.JMenuItem plain = new javax.swing.JMenuItem("The plugin only (Kit loaded as before)");
            plain.setName("params-use-plain:" + token);
            plain.addActionListener(e -> this.usePlugin(ps, values, fileLabels, uses, token, path));
            item.add(plain);
            item.addSeparator();
            for (java.util.Map.Entry<String, java.util.List<String>> e : packs.entrySet()) {
                final String pack = e.getKey();
                javax.swing.JComponent into = item;
                if (!KitPacks.NO_PACK.equals(pack) || packs.size() > 1) {
                    javax.swing.JMenu sub = new javax.swing.JMenu(pack);
                    sub.setName("params-use-pack:" + token + ":" + pack);
                    item.add(sub);
                    into = sub;
                }
                for (final String set : e.getValue()) {
                    javax.swing.JMenuItem one = new javax.swing.JMenuItem(set);
                    one.setName("params-use-kit:" + token + ":" + KitPacks.join(pack, set));
                    one.addActionListener(ev -> this.usePluginKit(ps, values, fileLabels, uses, token, path, KitPacks.join(pack, set)));
                    into.add(one);
                }
            }
            m.add(item);
        }
        MenuCancel.add(m);
        lastUseMenu = m;
        return m;
    }

    /** The Use as plugin menu shown last (for the tests). */
    static javax.swing.JPopupMenu lastUseMenu;

    /** The plugin rows a session loaded with another plugin or kit (their --plugin tokens): a check recommended. */
    final java.util.Set<String> pluginCheckRows = new java.util.TreeSet<String>();
    String pluginCheckSession = "";
    /** The Plugins tab's red line saying it. */
    JLabel pluginCheckNote;

    /** Each plugin row's plugin and kit ("path\tkit"), by its --plugin token. */
    java.util.Map<String, String> pluginRows(List<ProgramParams.Param> ps, String[] values, JTextField[] fields) {
        java.util.Map<String, String> out = new java.util.TreeMap<String, String>();
        for (int i = 0; i < ps.size(); i++) {
            String t = ps.get(i).token;
            if (!t.matches("--plugin\\d?")) continue;
            String kit = "";
            String kt = "--kit_name" + t.substring("--plugin".length());
            for (int k = 0; k < ps.size(); k++) if (ps.get(k).token.equals(kt)) kit = fields != null && k < fields.length && fields[k] != null ? fields[k].getText().trim() : String.valueOf(values[k] == null ? "" : values[k]).trim();
            out.put(t, String.valueOf(values[i] == null ? "" : values[i]).trim() + "\t" + KitPacks.tidy(kit));
        }
        return out;
    }

    /** The red line: the rows still to check (Test or Edit settings on a row takes it off), hidden when none. */
    void showPluginCheck() {
        if (this.pluginCheckNote == null) return;
        java.util.List<String> rows = new java.util.ArrayList<String>();
        for (String t : this.pluginCheckRows) rows.add("plugin " + (t.equals("--plugin") ? "1" : t.substring("--plugin".length())));
        lastPluginCheck = rows.isEmpty() ? "" : "Plugin check recommended: " + String.join(", ", rows) + (rows.size() == 1 ? " has" : " have") + " another plugin or kit with the session "
            + this.pluginCheckSession + ". Test " + (rows.size() == 1 ? "it" : "them") + " (or Edit settings) to be sure the kits named are the ones played.";
        this.pluginCheckNote.setText(lastPluginCheck.isEmpty() ? "" : "<html><body style='width:600px'>" + lastPluginCheck + "</body></html>");
        this.pluginCheckNote.setVisible(!lastPluginCheck.isEmpty());
    }

    /** What the red line says now (for the tests). */
    static String lastPluginCheck = "";

    /** A row tested or its settings edited: off the list of rows to check. */
    void pluginChecked(String token) {
        if (this.pluginCheckRows.remove(token)) this.showPluginCheck();
    }

    /** Each plugin row's Edit settings (by its --plugin token), for the offer to open it. */
    final java.util.Map<String, JButton> editButtons = new java.util.HashMap<String, JButton>();
    /** Tests: the answer to the offer (null: asked); what it asked last. */
    static Boolean editOfferAnswer;
    static String lastEditOffer;

    /** Whether settings are saved for the kit (the plugin's own without one), a kit's name spaced otherwise too. */
    static boolean settingsSaved(File plug, String kit) {
        File want = kit == null || kit.trim().isEmpty()
            ? new File(kitStateFile(plug, "x").getParentFile(), plug.getName().replaceAll("(?i)\\.(vst3|dll|clap|lv2|so|component|vst)$", "") + ".state")
            : kitStateFile(plug, kit.trim());
        if (want.isFile()) return true;
        String loose = want.getName().replaceAll("\\s+", "").toLowerCase(java.util.Locale.ROOT);
        File[] all = want.getParentFile().listFiles();
        if (all != null) for (File f : all) if (f.getName().replaceAll("\\s+", "").toLowerCase(java.util.Locale.ROOT).equals(loose)) return true;
        return false;
    }

    /**
     * A plugin put on a row (Choose plugin, Favourites, Recently used, the Plugins list, a pack's set): no
     * settings saved for its kit yet (or for the plugin, no kit named) — Edit settings offered, to load it now.
     * Saved before: nothing asked.
     */
    void offerEdit(java.awt.Component at, String pluginToken, String path) {
        if (path == null || path.isEmpty() || !new File(path).exists() || !pluginToken.matches("--plugin\\d?")) return;
        List<ProgramParams.Param> ps = this.shownParams;
        JTextField[] fields = this.shownFields;
        String kit = "";
        String kitToken = "--kit_name" + pluginToken.substring("--plugin".length());
        if (ps != null && fields != null) for (int i = 0; i < ps.size() && i < fields.length; i++) if (ps.get(i).token.equals(kitToken) && fields[i] != null) kit = KitPacks.tidy(fields[i].getText());
        File plug = new File(path);
        if (settingsSaved(plug, kit)) {
            lastEditOffer = null;
            return;
        }
        lastEditOffer = "No settings are saved for " + (kit.isEmpty() ? plugName(path) : kit + " in " + plugName(path)) + " yet, so it would play "
            + (kit.isEmpty() ? "as it starts" : "the kit Edit settings saved last") + ". Open Edit settings now to load " + (kit.isEmpty() ? "its kit" : kit) + "?";
        JButton edit = this.editButtons.get(pluginToken);
        boolean yes = editOfferAnswer != null ? editOfferAnswer.booleanValue()
            : JOptionPane.showConfirmDialog(at, "<html><body style='width:340px'>" + lastEditOffer + "</body></html>", "Edit settings \u00b7 " + plugName(path),
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
        if (yes && edit != null && editOfferAnswer == null) edit.doClick();
    }

    /** A plugin put on a row (and its Use ticked). */
    void usePlugin(List<ProgramParams.Param> ps, String[] values, JLabel[] fileLabels, javax.swing.JCheckBox[] uses, String token, String path) {
        for (int i = 0; i < ps.size(); i++) {
            if (!ps.get(i).token.equals(token)) continue;
            values[i] = path;
            if (fileLabels[i] != null) {
                fileLabels[i].setText(plugName(path));
                // The row brought into view: the lists are below the plugin rows, plugin 4 may be scrolled away.
                final JLabel shown = fileLabels[i];
                SwingUtilities.invokeLater(() -> {
                    java.awt.Container row = shown.getParent();
                    if (row instanceof javax.swing.JComponent) ((javax.swing.JComponent) row).scrollRectToVisible(new java.awt.Rectangle(0, 0, row.getWidth(), row.getHeight()));
                });
            }
            if (uses[i] != null) uses[i].setSelected(true);
            app.setNow(plugName(path) + " is " + ProgramParams.useAs(token).substring(7));
            this.kitForPlugin(fileLabels[i], token, path);
        }
    }

    /** A plugin put on a row with the kit loaded in it (a pack's set picked in Use as plugin's menu): its Kit loaded set. */
    void usePluginKit(List<ProgramParams.Param> ps, String[] values, JLabel[] fileLabels, javax.swing.JCheckBox[] uses, String token, String path, String kit) {
        String kitToken = "--kit_name" + token.substring("--plugin".length());
        for (int i = 0; i < ps.size(); i++) {
            if (ps.get(i).token.equals(token)) {
                values[i] = path;
                if (fileLabels[i] != null) fileLabels[i].setText(plugName(path));
                if (uses[i] != null) uses[i].setSelected(true);
            }
            if (ps.get(i).token.equals(kitToken)) {
                if (this.shownFields != null && i < this.shownFields.length && this.shownFields[i] != null) this.shownFields[i].setText(kit);
                values[i] = kit;
            }
        }
        app.setNow(plugName(path) + " is " + ProgramParams.useAs(token).substring(7) + ", its Kit loaded " + kit);
        this.offerEdit(this.editButtons.get(token), token, path);
    }

    /** The tests: the kit question's answer (true: the most recently used kit), else asked; its text shown last. */
    static Boolean kitAskYes;
    static String lastKitAsk;

    /**
     * A plugin chosen for a row (Choose plugin, Plugins list, Favourites or Recently used, dropped): its
     * kit row (--kit_name for --plugin, --kit_name2 for --plugin2...) set from the kits named for it
     * before (VstLists.kitsFor). None but the saved kit: left blank (vst_render names it). One: that
     * one. More: asked whether the most recently used is the one loaded (No: blank, unless the row's
     * kit is one of the plugin's already).
     */
    void kitForPlugin(java.awt.Component at, String pluginToken, String path) {
        java.util.List<ProgramParams.Param> ps = this.shownParams;
        JTextField[] fields = this.shownFields;
        if (ps == null || fields == null || path == null || path.isEmpty() || !pluginToken.matches("--plugin\\d?")) return;
        String kitToken = "--kit_name" + pluginToken.substring("--plugin".length());
        int row = -1;
        for (int i = 0; i < ps.size() && i < fields.length; i++) if (ps.get(i).token.equals(kitToken) && fields[i] != null) row = i;
        if (row < 0) return;
        JTextField field = fields[row];
        // Its own kits only: a name also given with another plugin was left on a row from that one.
        java.util.List<String> kits = VstLists.kitsOnlyFor(path);
        String now = field.getText().trim();
        String plug = plugName(path).replaceAll("\\.(?i:vst3|dll|clap|lv2|so|component)$", "");
        if (kits.isEmpty()) {
            field.setText("");
            app.setNow(plug + ": no kit named for it before; Kit loaded left blank (vst_render names it saved or default kit)");
        } else if (kits.size() == 1) {
            field.setText(kits.get(0));
            app.setNow(plug + ": Kit loaded set to " + kits.get(0) + " (the only kit named for it)");
        } else {
            String recent = kits.get(0);
            lastKitAsk = plug + " has " + kits.size() + " kits named for it before:\n" + String.join(", ", kits)
                + "\n\nIs the most recently used, " + recent + ", the kit loaded in it now?";
            boolean yes = kitAskYes != null ? kitAskYes.booleanValue()
                : JOptionPane.showConfirmDialog(at, lastKitAsk, "Kit loaded", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
            if (yes) {
                field.setText(recent);
                app.setNow(plug + ": Kit loaded set to " + recent);
            } else if (!kits.contains(now)) {
                field.setText("");
                app.setNow(plug + ": Kit loaded left blank: name the kit loaded in it (its list has " + kits.size() + ")");
            }
        }
        this.offerEdit(at, pluginToken, path);
    }

    /** Clear beside a list's Choose: shown while something is chosen or typed (SogniMusic's --workflow back to a new run). */
    private JButton choiceClear(ProgramParams.Param p, final javax.swing.text.JTextComponent field) {
        final JButton clear = new JButton("Clear");
        clear.setName("params-clear:" + p.token);
        clear.addActionListener(e -> field.setText(""));
        clear.setVisible(field.getText().trim().length() > 0);
        field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            void now() {
                boolean show = field.getText().trim().length() > 0;
                if (clear.isVisible() != show) {
                    clear.setVisible(show);
                    clear.getParent().revalidate();
                }
            }
            public void insertUpdate(javax.swing.event.DocumentEvent e) { now(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { now(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { now(); }
        });
        return clear;
    }

    private JButton clearButton(ProgramParams.Param p, final String[] values, final int index, final JLabel chosen) {
        JButton clear = new JButton("Clear");
        clear.setName("params-clear:" + p.token);
        clear.addActionListener(e -> {
            values[index] = "";
            chosen.setText("None");
        });
        return clear;
    }

    String pickFileSetMidi() {
        java.util.LinkedHashMap<String, String> sets = HitCompare.fileSetsWithMidi(Engine.fileSetSources(app.learned, app.learnedFills));
        if (sets.isEmpty()) {
            JOptionPane.showMessageDialog(app, "No file set keeps a source MIDI yet. Run DrumMidi_CRT in PyJav: its MIDI is kept with the file set it makes.",
                "From file set", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        String[] labels = sets.keySet().toArray(new String[0]);
        Object pick = JOptionPane.showInputDialog(app, "Source MIDI from file set", "From file set",
            JOptionPane.PLAIN_MESSAGE, null, labels, labels[0]);
        if (pick == null) return null;
        try {
            File dir = new File(new File(System.getProperty("user.home", "."), ".pulsekit"), "pyjav-in");
            if (!dir.isDirectory()) dir.mkdirs();
            File out = new File(dir, ProgramParams.fileSetMidiFile(pick.toString()));
            Files.write(out.toPath(), HitCompare.fileSetMidi(sets.get(pick.toString())));
            return out.getAbsolutePath();
        } catch (Exception ex) {
            app.setNow("Could not copy that file set's MIDI");
            return null;
        }
    }

    void setInputFile(File file) {
        if (this.pyExtra == null) return;
        app.pyInputPath = file.getAbsolutePath();
        File folder = file.getParentFile() == null ? new File(System.getProperty("user.home", "."), ".pulsekit") : file.getParentFile();
        String note = PyJavHints.outputNotice(this.pyExtra.getText(), this.pyHintPlain, app.pyInputPath, folder.getAbsolutePath());
        String args = PyJavHints.fillArgs(this.pyExtra.getText(), this.pyHintPlain, this.pyInputToken, app.pyInputPath, folder.getAbsolutePath());
        this.pyOutputPath = PyJavHints.outputFile(app.pyInputPath, this.pyHintPlain, folder.getAbsolutePath());
        this.pyExtra.setText(args);
        if (app.pyLog != null) app.pyLog.setText(note);
        if (this.pyHint != null) this.pyHint.setText(hintHtml(note));
    }

    /** The opened prompt sheet as it was read (its name, category and reference file names), for the prompt library. */
    String promptSource = "";

    /**
     * An opened .prompt's reference files out of the prompt library (its final version, or the one
     * with its file names), into PyJav's input folder; the first is the run's input. Says which.
     */
    void loadPromptRefs(String text) {
        PromptDb.Refs refs = PromptDb.refsFor(text, app.pyName);
        if (refs.description.length() > 0) this.promptDescription = refs.description;
        if (refs.resultName.length() > 0 && (this.promptResult == null || this.promptResult.isEmpty())) this.promptResult = refs.resultName;
        if (refs.ref1Path.length() > 0 && (app.pyInputPath == null || app.pyInputPath.isEmpty())) app.pyInputPath = refs.ref1Path;
        if (app.pyEditor != null) {
            String now = app.pyEditor.getText();
            String next = PromptRun.withoutDescription(this.promptDescription, now);
            if (!now.equals(next)) app.pyEditor.setText(next);
        }
        if (app.pyLog != null) app.pyLog.setText(refs.note);
        if (this.pyHint != null) this.pyHint.setText(hintHtml(this.pyHintPlain + "\n" + refs.note));
    }

    void loadProgram(String name, byte[] data, boolean binary) {
        this.rememberProgram(name, data, binary, true);
    }

    void rememberProgram(String name, byte[] data, boolean binary, boolean open) {
        app.pyName = name == null || name.isEmpty() ? "script.py" : name;
        app.pyBytes = binary ? data : null;
        if (app.pyEditor != null) {
            app.pyEditor.setEditable(!binary);
            if (binary) {
                app.pyEditor.setText("// " + app.pyName + "\n// Binary program. Run uses this file.\n// Extra args are passed to java.\n");
            } else {
                String text = new String(data, StandardCharsets.UTF_8);
                if (app.pyName.toLowerCase().endsWith(".prompt")) {
                    this.promptSource = text;
                    PromptRun.Sheet sheet = PromptRun.parse(text);
                    this.promptCategory = sheet == null || sheet.category == null ? "" : sheet.category;
                    this.promptModel = sheet == null || sheet.model == null ? "" : sheet.model;
                    this.promptResult = sheet == null || sheet.result == null ? "" : sheet.result;
                    this.promptDescription = sheet == null || sheet.description == null ? "" : sheet.description;
                    this.promptOutputName = "";
                    this.selectPromptRun(PromptRun.runMode(text, sheet));
                    if (sheet != null && sheet.body != null) text = PromptRun.withoutDescription(this.promptDescription, sheet.body);
                }
                app.pyEditor.setText(text);
            }
        }
        this.showPromptModes();
        app.programMenus.paintProgramMenus();
        if (!open) return;
        app.showView("py");
        app.setNow("PyJav · " + app.pyName);
    }
}
