package pulsekit;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

/**
 * Document ready (TextReady): after a SogniChat run, the text it wrote, cut at a delimiter (Cut after,
 * Cut before or No cut; remembered for the program), with Copy and Send as prompt (into a Sogni
 * program's Params, asked first) and Close.
 */
final class TextOffer {
    /** The dialog shown last, for the tests. */
    static AlertDialog last;
    /** The tests: Send's program (else a list) and answer (else asked); what was said last. */
    static String sendTo;
    static Boolean sendYes;
    static volatile String said = "";

    private TextOffer() {}

    static boolean offer(final MainActivity app, String program, JavaRun.Result result) {
        return offer(app, program, result, null);
    }

    /** As above; `outputDir` (--output_dir): the answer is saved there when Document ready closes (as shown, %g filled in). */
    static boolean offer(final MainActivity app, String program, JavaRun.Result result, String outputDir) {
        return offer(app, program, result, outputDir, null);
    }

    /** As above; `preset` (Send to program and group): a button sends the text there with one click. */
    static boolean offer(final MainActivity app, String program, JavaRun.Result result, String outputDir, String[] preset) {
        return offer(app, program, result, outputDir, preset, null);
    }

    /** As above; `autoTarget` (Auto render): the text as shown rendered by that program once Document ready closes. */
    static boolean offer(final MainActivity app, String program, JavaRun.Result result, String outputDir, String[] preset, String autoTarget) {
        if (result == null || !TextReady.wanted(program)) return false;
        JavaRun.FileOut f = TextReady.textOf(result.files);
        if (f == null) return false;
        show(app, program, f.name, TextReady.text(f.bytes), outputDir, preset, autoTarget);
        return true;
    }

    /** The answer saved into the output folder (`given`, its codes filled in, %g the group sent to) under its chat's name. */
    static String saveInto(MainActivity app, String given, String fileName, String text, String group) {
        String sub = ArtJava.subOf(TextReady.outDir(given, group));
        String got = ArtJava.publish(app, ChatFolder.cutName(fileName, true, group), text.getBytes(java.nio.charset.StandardCharsets.UTF_8), sub);
        return got == null ? "Could not save the answer into " + given : "Answer saved: " + got;
    }

    /** The tests: Send to group's program and group (else lists); the group it used last (%g). */
    static String groupProgram, groupName;
    static volatile String sentGroup;

    /**
     * SogniChat --input_dir / --output_dir: each answer it wrote cut at the delimiter Document ready
     * used last for it, saved into --output_dir (under Download, or a picked folder; % codes filled in)
     * with the chat's name, else beside the chats as <name>-trimmed.txt; `log` gets a line saying so.
     */
    /** What saveAnswers is doing now ("sending answer 3 of 20 to the group"), for the screen's Please wait line; null when idle. */
    static volatile String stage;

    /** The Send to program's group the Random avatars go into (and the word list's groups of their words). */
    static final String RANDOM_GROUP = "Random";
    /** Group by word list: the group of the avatar texts with no word of the list (sorted by hand later). */
    static final String UNSORTED = "Unsorted";
    /** The same for a scenery (no one in it): its background text. */
    static final String UNSORTED_BG = "Unsorted backgrounds";

    static java.util.List<String> notSortedNames(java.util.List<String[]> rows) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        for (String[] r : rows) out.add(r[0]);
        return out;
    }

    /** How many answers between database writes in a long save. */
    static final int FLUSH = 40;
    /** At least this long between those writes. */
    static long FLUSH_MS = 5 * 60000L;

    static int saveAnswers(MainActivity app, String program, java.util.List<String> argv, JavaRun.Result result, java.util.function.Consumer<String> log) {
        java.util.List<JavaRun.FileOut> answers = ChatFolder.answers(result == null ? null : result.files);
        if (answers.isEmpty()) return 0;
        String[] set = TextReady.setting(app.getFilesDir(), program);
        String given = ChatFolder.arg(argv, "--output_dir");
        // Send to program and group: each answer also a section there; the group is %g.
        String[] preset = TextReady.preset(argv);
        // (The database opened only when the answers go to a group: saving the answers alone needs none of it.)
        if (preset != null && TextReady.sendGroupOn) try {
            preset = TextReady.resolved(PromptVault.open(app.getFilesDir()), preset);
        } catch (Exception ignored) {
            // as given
        }
        String group = preset == null ? null : preset[1];
        String sub = given == null ? null : ArtJava.subOf(TextReady.outDir(given, group));
        // With Output name the raw chat was not written: the answers keep their names (not <name>-trimmed) in Download.
        boolean named = !ChatFolder.rawKept(program, "SogniChat.java".equals(program) ? PyJavParams.programTextOf(app, program) : null, argv);
        int n = 0, sent = 0, empty = 0;
        String where = null;
        // The sections sent kept with one encrypted save at the end (one for each took seconds: Android said not responding).
        PromptVault vault = null;
        try {
            // (Send to group's checkbox unticked: not sent.)
            vault = preset == null || !TextReady.sendGroupOn ? null : PromptVault.open(app.getFilesDir());
        } catch (Exception ignored) {
            // not sent
        }
        if (vault != null) vault.holdSaves();
        // Group by word list: its own vault when the answers are not sent (one save at the end too).
        PromptVault wordVault = vault;
        // Do not render: its ticked files only (none: the groups' sections alone); the avatar text made for the word list all the same.
        final boolean nr = AutoRender.noRender;
        final boolean writeAnswer = !nr || AutoRender.writeAnswer;
        final boolean writeAvatar = nr ? AutoRender.writeAvatar : AnswerParts.avatarsOn;
        final boolean writeBackground = nr ? AutoRender.writeBackground : AnswerParts.backgroundsOn;
        final boolean writeAction = nr ? AutoRender.writeAction : AnswerParts.actionsOn;
        final boolean groupAvatar = WordLists.inUse != null && (nr || AnswerParts.avatarsOn);
        // Random avatar: rendering, with Create avatars and Random avatar ticked; Do not render, its own box (the avatar text made for it).
        final boolean writeRandom = nr ? AutoRender.writeRandom : AnswerParts.avatarsOn && AnswerParts.randomAvatarOn;
        int collected = 0;
        if (wordVault == null && (groupAvatar || writeRandom)) {
            try {
                wordVault = PromptVault.open(app.getFilesDir());
                wordVault.holdSaves();
            } catch (Exception ignored) {
                wordVault = null;
            }
        }
        // Avatars tab: each answer's avatar and background texts written beside it (the batch log names them).
        final AnswerParts.Made madeParts = new AnswerParts.Made();
        // Random avatar's files ({name, where}), named in the batch log; its properties left out (Configure, Randomize).
        final java.util.List<String[]> randoms = new java.util.ArrayList<String[]>();
        int grouped = 0;
        // Group by word list: the avatar texts with none of its words ({name, where}).
        final java.util.List<String[]> unmatched = new java.util.ArrayList<String[]>();
        // Group by word list: the answers with no avatar section ({name, where}), matched as a whole text.
        final java.util.List<String[]> noAvatar = new java.util.ArrayList<String[]>();
        // Group by word list: {sent, there already} for each word, and the program's name (said in the log).
        final java.util.Map<String, int[]> wordCounts = new java.util.TreeMap<String, int[]>();
        final TextReady.GroupIndex[] groupIndex = {null};
        // (One index a program and database for the whole save: one kept at a time was made again from every section each time
        // an answer's sends went to another program, and ran Pulsekit out of memory.)
        final java.util.Map<String, TextReady.GroupIndex> groupIndexes = new java.util.HashMap<String, TextReady.GroupIndex>();
        String wordTo = null;
        // Random avatars into the Send to program's group Random ({added, there already}) and its word list groups (added).
        final int[] randomGrouped = new int[3];
        String randomTo = null;
        LogsScreen.loadRandomOff(app);
        String partsNote = "";
        // Process backgrounds only, Process actions: the Background and Action tables ({added, there already} each), one save at the end.
        final boolean toTables = AnswerParts.backgroundTable || AnswerParts.processActions;
        // (Sorted into parts at all: avatar, background or action files or tables, or word lists' avatar texts.)
        final boolean sortsParts = writeAvatar || writeBackground || writeAction || toTables || groupAvatar;
        final java.util.List<String[]> notSorted = new java.util.ArrayList<String[]>();
        PromptVault tableVault = wordVault;
        if (toTables && tableVault == null) {
            try {
                tableVault = PromptVault.open(app.getFilesDir());
                tableVault.holdSaves();
            } catch (Exception ex) {
                tableVault = null;
                if (log != null) log.accept("Background and Action tables: the database could not be opened (" + ex.getMessage() + ")");
            }
        }
        final int[] tabled = new int[10];
        try {
        int k = 0;
        // Written to the database every FLUSH answers, those answers then noted as saved: Pulsekit stopped by Android in a
        // long save (155 answers) loses nothing written, and Save the answers again goes on from there.
        final java.util.List<String> unflushed = new java.util.ArrayList<String>();
        long lastFlush = System.currentTimeMillis();
        for (JavaRun.FileOut f : answers) {
            // Memory nearly all in use: the kept indexes and fingerprints let go (the heap filled during a big save; Pulsekit was closed).
            if (TextReady.relieveMemory() && log != null) log.accept("Memory nearly full while saving: kept look-ups let go (made again as needed)");
            k++;
            // (At most every FLUSH_MS too: each write is the whole database, its sections too, a minute's work on the phone.)
            if (unflushed.size() >= FLUSH && System.currentTimeMillis() - lastFlush >= FLUSH_MS) {
                lastFlush = System.currentTimeMillis();
                stage = "answer " + k + " of " + answers.size() + ": writing the database (" + (k - 1) + " answers saved so far)";
                java.util.List<PromptVault> held = new java.util.ArrayList<PromptVault>();
                if (vault != null) held.add(vault);
                if (wordVault != null && wordVault != vault) held.add(wordVault);
                if (tableVault != null && tableVault != wordVault) held.add(tableVault);
                try {
                    for (PromptVault hv : held) hv.releaseSaves();
                    PendingAnswers.savedSome(app.getFilesDir(), unflushed);
                } catch (Exception ex) {
                    if (log != null) log.accept("The database could not be written (" + ex.getMessage() + "); it is written at the end");
                } finally {
                    for (PromptVault hv : held) hv.holdSaves();
                }
                unflushed.clear();
            }
            unflushed.add(f.name);
            stage = "answer " + k + " of " + answers.size() + ": cleaning its text";
            String text = TextReady.result(TextReady.text(f.bytes), set);
            // Nothing left of the answer once processed (a refusal, the cuts took it all; Custom text not counted): passed by, the next one goes on.
            if (text.trim().isEmpty() || TextReady.emptyAnswer(TextReady.text(f.bytes), set, text)) {
                empty++;
                if (log != null) log.accept("Skipped " + f.name + ": empty once processed (a refusal, or all cut: not saved, sent or rendered)");
                ChatFolder.answerEmpty(f.name);
                // Its file, when the run wrote one (the raw chat beside the chats): deleted, nothing left in it.
                for (java.util.Map.Entry<String, String> sv : ArtJava.SAVED.entrySet()) {
                    if (sv.getKey().equals(f.name) || sv.getKey().endsWith("/" + f.name)) LogsScreen.deleteFile(app, f.name, sv.getValue() != null ? sv.getValue() : sv.getKey());
                }
                continue;
            }
            // Its text that went into none of its parts (avatar, action, background): the Not sorted log.
            if (sortsParts) {
                stage = "answer " + k + " of " + answers.size() + ": its text in no part";
                for (String[] u : AnswerParts.unsorted(text)) notSorted.add(new String[] {f.name, u[0], u[1]});
            }
            if (vault != null) {
                stage = "answer " + k + " of " + answers.size() + ": into the database (group " + preset[1] + ")";
                try {
                    if (TextReady.sendToGroup(vault, preset[0], f.name, text, preset[1]).startsWith("Sent")) sent++;
                } catch (Exception ignored) {
                    // not sent; the answer is saved all the same
                }
            }
            String got;
            if (writeAnswer) {
                stage = "answer " + k + " of " + answers.size() + ": writing its file";
                got = ArtJava.publish(app, ChatFolder.cutName(f.name, given != null || named, group), text.getBytes(java.nio.charset.StandardCharsets.UTF_8), sub);
                if (got == null) continue;
                // Kept for Auto render: the answer renamed with the pictures made from it.
                AnswerNames.saved(f.name, got, ArtJava.SAVED.get(got));
                n++;
                where = got.contains("/") ? got.substring(0, got.lastIndexOf('/')) : "Download";
            } else {
                // Do not render, answer files unticked: not written, and the raw chat the run wrote deleted (the groups have it).
                got = null;
                collected++;
                for (java.util.Map.Entry<String, String> sv : new java.util.ArrayList<java.util.Map.Entry<String, String>>(ArtJava.SAVED.entrySet())) {
                    if (sv.getKey().equals(f.name) || sv.getKey().endsWith("/" + f.name)) LogsScreen.deleteFile(app, f.name, sv.getValue() != null ? sv.getValue() : sv.getKey());
                }
            }
            if (toTables && tableVault != null) {
                String source = ChatFolder.cutName(f.name, given != null || named, group).replaceAll("^.*/", "");
                try {
                    if (AnswerParts.backgroundTable) {
                        stage = "answer " + k + " of " + answers.size() + ": its background into the Background table";
                        String bg = AnswerParts.part(text, false);
                        boolean added = !bg.trim().isEmpty() && tableVault.addPart(PromptVault.BACKGROUND_PART, source, bg) != null;
                        if (!bg.trim().isEmpty()) tabled[added ? 0 : 1]++;
                        if (AnswerParts.backgroundsOnly && log != null) log.accept(AnswerParts.backgroundsOnlySaid(k, answers.size(), source, bg, added));
                    }
                    if (AnswerParts.processActions) {
                        stage = "answer " + k + " of " + answers.size() + ": its action into the Action table";
                        String ac = AnswerParts.actionPart(text);
                        if (!ac.trim().isEmpty()) tabled[tableVault.addPart(PromptVault.ACTION_PART, source, ac) != null ? 2 : 3]++;
                    }
                    // Its framing sentences (the shot, the crop, the camera): into the Framing table's Unsorted framings (Avatar_Randomizer's Mode).
                    String fr = AnswerParts.framingPart(text);
                    if (!fr.isEmpty()) {
                        stage = "answer " + k + " of " + answers.size() + ": its framing into the Framing table";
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
                    if (log != null) log.accept("Background and Action tables: could not add " + source + " (" + ex.getMessage() + ")");
                }
            }
            if (writeAvatar || groupAvatar || writeBackground || writeAction || writeRandom) {
                String cut = ChatFolder.cutName(f.name, given != null || named, group);
                String answerName = got != null ? (got.contains("/") ? got.substring(got.lastIndexOf('/') + 1) : got) : cut.replaceAll("^.*/", "");
                // (The answer's address: none when it was not written.)
                String answerAddr = got == null ? null : ArtJava.SAVED.get(got) != null ? ArtJava.SAVED.get(got) : got;
                String[] made = new String[6];
                for (int part = 0; part < 2; part++) {
                    boolean avatar = part == 0;
                    if (avatar ? !(writeAvatar || groupAvatar || writeRandom) : !writeBackground) continue;
                    String piece = AnswerParts.part(text, avatar);
                    // No avatar section (a picture of a place, a refusal): no avatar file; with a word list, the whole answer
                    // looked through instead (a scene to Setting's and Lighting's groups), named under Without an avatar section.
                    boolean whole = avatar && piece.trim().isEmpty() && WordLists.inUse != null && !text.trim().isEmpty();
                    if (piece.trim().isEmpty() && !whole) continue;
                    // (Not written: Do not render with avatar files unticked; the avatar text only into the word list's groups, by the answer's name.)
                    boolean unwritten = avatar && !whole && !writeAvatar;
                    if (whole) {
                        made[0] = answerName;
                        made[1] = answerAddr;
                        noAvatar.add(new String[] {made[0], made[1]});
                        piece = text;
                    } else if (unwritten) {
                        made[0] = answerName;
                        made[1] = answerAddr;
                    } else {
                    stage = "answer " + k + " of " + answers.size() + ": writing its " + (avatar ? "avatar" : "background");
                    String name = AnswerParts.fileName(answerName, avatar);
                    String at = ArtJava.publish(app, name, piece.getBytes(java.nio.charset.StandardCharsets.UTF_8), sub);
                    if (at == null) continue;
                    String addr = ArtJava.SAVED.get(at);
                    made[part * 2] = at.contains("/") ? at.substring(at.lastIndexOf('/') + 1) : at;
                    made[part * 2 + 1] = addr != null ? addr : at;
                    if (where == null) where = at.contains("/") ? at.substring(0, at.lastIndexOf('/')) : "Download";
                    // Auto render avatars: rendered in a round of its own when everything else is finished.
                    AnswerParts.forRound(f.name, made[part * 2], made[part * 2 + 1], piece, avatar);
                    }
                    // Group by word list: the avatar text into the Send to program's group of each word of the list it has.
                    if (avatar && WordLists.inUse != null) {
                        // (Each list in its own part: the avatar section, the background section or the whole answer.)
                        // (A scenery's: its background text, the lead-in left out; else the whole answer as before.)
                        String sceneBg = whole ? AnswerParts.part(text, false) : null;
                        String bgForList = WordLists.wantsBackground(WordLists.inUse) ? (whole ? (sceneBg != null && !sceneBg.isEmpty() ? sceneBg : text) : AnswerParts.partWith(text, false, false)) : null;
                        // A scenery (no one in it): the avatar's lists not looked through it (a landscape's red roofs are no red hair).
                        boolean scene = whole && AnswerParts.scenery(text);
                        // (Actions lists: the action text, what she does and her pose.)
                        String acForList = WordLists.wantsAction(WordLists.inUse) && !scene ? AnswerParts.actionPart(text) : null;
                        java.util.List<String[]> found = WordLists.matchParts(WordLists.inUse, scene ? null : piece, bgForList, text, acForList);
                        java.util.List<String> words = new java.util.ArrayList<String>();
                        for (String[] fw : found) words.add(fw[0]);
                        // No word of the list in it: named under Unmatched files (it needs a word or a rule).
                        if (words.isEmpty()) unmatched.add(new String[] {made[0], made[1], piece.trim().length() > 0 ? piece : text});
                        // ... and into the program's Unsorted group, to sort by hand later (the same text there: not again);
                        // a scenery (no one in it) into Unsorted backgrounds, its background text.
                        final String unsortedGroup = scene ? UNSORTED_BG : UNSORTED;
                        if (words.isEmpty() && (piece.trim().length() > 0 || text.trim().length() > 0)) {
                            try {
                                PromptVault wv = wordVault;
                                if (wv == null) throw new Exception("the database could not be opened");
                                String to = preset != null ? preset[0] : SogniSections.app("SogniPadd.java");
                                groupIndex[0] = TextReady.GroupIndex.of(groupIndexes, wv, to);
                                String sendText = scene && sceneBg != null && !sceneBg.isEmpty() ? sceneBg : piece.trim().length() > 0 ? piece : text;
                                // (In another group already, sorted there by hand: not into Unsorted again.)
                                String said = groupIndex[0].inAnyGroup(sendText) ? TextReady.ALREADY + "in a group: not into " + unsortedGroup + " again"
                                    : groupIndex[0].send(wv, made[0], sendText, unsortedGroup);
                                int[] c = wordCounts.get(unsortedGroup);
                                if (c == null) wordCounts.put(unsortedGroup, c = new int[2]);
                                if (said.startsWith("Sent") || said.startsWith(TextReady.REPLACED)) c[0]++;
                                else c[1]++;
                                wordTo = to;
                            } catch (Exception ex) {
                                if (log != null) log.accept("Group by word list: could not send " + made[0] + " to " + unsortedGroup + " (" + ex.getMessage() + ")");
                            }
                        }
                        if (!words.isEmpty()) {
                            try {
                                PromptVault wv = wordVault;
                                if (wv == null) throw new Exception("the database could not be opened");
                                String to = preset != null ? preset[0] : SogniSections.app("SogniPadd.java");
                                // The program's sections by group and text, made once for the answers (a text into each group it matches).
                                groupIndex[0] = TextReady.GroupIndex.of(groupIndexes, wv, to);
                                for (String[] fw : found) {
                                    String w = fw[0];
                                    String said = groupIndex[0].send(wv, made[0], fw[1], w);
                                    // Each word's count: sent, or there already (the same text in a group: not added again).
                                    int[] c = wordCounts.get(w);
                                    if (c == null) wordCounts.put(w, c = new int[2]);
                                    // (An older version of the answer replaced: counted as added.)
                                    if (said.startsWith("Sent") || said.startsWith(TextReady.REPLACED)) {
                                        grouped++;
                                        c[0]++;
                                    } else c[1]++;
                                    wordTo = to;
                                }
                            } catch (Exception ex) {
                                if (log != null) log.accept("Group by word list: could not send " + made[0] + " (" + ex.getMessage() + ")");
                            }
                        }
                    }
                    // (The whole answer, or an avatar text not written: no avatar file made of it, nothing to render or randomize.)
                    if (whole || unwritten) {
                        made[0] = null;
                        made[1] = null;
                        // (An avatar text not written: still one of Random avatar's.)
                        if (whole) continue;
                    }
                    // Random avatar: the EVERY-th avatar text makes a Random_Avatar file from the last ones.
                    if (avatar && writeRandom) {
                        String random = RandomTraits.after(piece);
                        if (random != null) {
                            String rname = AnswerParts.fileName("Random", "Avatar");
                            String rat = ArtJava.publish(app, rname, random.getBytes(java.nio.charset.StandardCharsets.UTF_8), sub);
                            if (rat != null) randoms.add(new String[] {rat.contains("/") ? rat.substring(rat.lastIndexOf('/') + 1) : rat, ArtJava.SAVED.get(rat) != null ? ArtJava.SAVED.get(rat) : rat});
                            // Auto render random avatars: rendered in the avatar round too.
                            if (rat != null) AnswerParts.forRound(f.name, rat.replaceAll("^.*/", ""), ArtJava.SAVED.get(rat) != null ? ArtJava.SAVED.get(rat) : rat, random, true);
                            // Into the Send to program's groups too: its own group Random, and the word list's groups of its words.
                            PromptVault rv = wordVault != null ? wordVault : vault;
                            if (rv != null) {
                                try {
                                    String to = preset != null ? preset[0] : SogniSections.app("SogniPadd.java");
                                    groupIndex[0] = TextReady.GroupIndex.of(groupIndexes, rv, to);
                                    String rn = rat != null ? rat.replaceAll("^.*/", "") : rname;
                                    if (groupIndex[0].send(rv, rn, random, RANDOM_GROUP).startsWith("Sent")) randomGrouped[0]++;
                                    else randomGrouped[1]++;
                                    // (A Random avatar has no background: its text is its avatar section and its whole answer.)
                                    if (WordLists.inUse != null) for (String[] fw : WordLists.matchParts(WordLists.inUse, random, null, random)) {
                                        if (groupIndex[0].send(rv, rn, random, fw[0]).startsWith("Sent")) randomGrouped[2]++;
                                    }
                                    randomTo = to;
                                } catch (Exception ex) {
                                    if (log != null) log.accept("Random avatar: could not send " + rname + " to the groups (" + ex.getMessage() + ")");
                                }
                            }
                        }
                    }
                }
                // Create actions: what she does, her pose and the other people (not rendered).
                if (writeAction) {
                    String piece = AnswerParts.actionPart(text);
                    if (!piece.trim().isEmpty()) {
                        stage = "answer " + k + " of " + answers.size() + ": writing its action";
                        String at = ArtJava.publish(app, AnswerParts.fileName(answerName, "Action"), piece.getBytes(java.nio.charset.StandardCharsets.UTF_8), sub);
                        if (at != null) {
                            String addr = ArtJava.SAVED.get(at);
                            made[4] = at.contains("/") ? at.substring(at.lastIndexOf('/') + 1) : at;
                            made[5] = addr != null ? addr : at;
                            if (where == null) where = at.contains("/") ? at.substring(0, at.lastIndexOf('/')) : "Download";
                        }
                    }
                }
                if (made[0] != null || made[2] != null || made[4] != null) {
                    AnswerParts.MADE_FOR.put(f.name, made);
                    madeParts.add(f.name, answerName, answerAddr, made[0], made[1], made[2], made[3], made[4], made[5]);
                }
            }
        }
        {
            // (No files written, Do not render: the word list's lines and its log all the same.)
            BatchLog.Entry partsLog = madeParts.isEmpty() ? null : madeParts.log(where);
            // Random avatars written with no other file (Do not render): a batch log of their own, else the run's.
            if (partsLog == null && !randoms.isEmpty()) {
                partsLog = ChatFolder.lastLog;
                if (partsLog == null) {
                    partsLog = BatchLog.begin("SogniChat: Random avatars (" + randoms.size() + ")", new java.util.ArrayList<String>(),
                        java.util.Collections.singletonList("Program: SogniChat.java (Do not render: its Random avatar files)"));
                    partsLog.state("finished", true);
                }
            }
            if (partsLog != null) for (String[] r : randoms) {
                partsLog.file(r[0], r[1]);
                partsLog.addAfter("Random avatar: " + r[0] + " (from the last " + RandomTraits.EVERY + " avatar texts)");
            }
            if (randomTo != null) {
                String rl = "Random avatars: " + randomGrouped[0] + " added to " + randomTo + "'s group " + RANDOM_GROUP + (randomGrouped[1] > 0 ? " (" + randomGrouped[1] + " there already)" : "")
                    + (WordLists.inUse != null ? "; " + randomGrouped[2] + " added to the groups of their words (" + WordLists.shown(WordLists.inUse) + ")" : "");
                if (partsLog != null) partsLog.addAfter(rl);
                if (log != null) log.accept(rl);
            }
            partsNote = (madeParts.isEmpty() ? "" : "; avatars, backgrounds and actions written: " + madeParts.count() + " (File > Logs, Batches)") + (grouped > 0 ? "; " + grouped + " avatar texts into word list groups (" + WordLists.shown(WordLists.inUse) + ")" : "");
            if (partsLog != null && grouped > 0) partsLog.addAfter("Group by word list (" + WordLists.shown(WordLists.inUse) + "): " + grouped + (grouped == 1 ? " avatar text" : " avatar texts") + " sent to the groups of their words");
            // Each word: how many avatar texts went into its group (and how many were there already).
            for (java.util.Map.Entry<String, int[]> e : wordCounts.entrySet()) {
                String line = e.getKey() + ": added to " + wordTo + "'s group " + e.getKey() + " " + e.getValue()[0] + (e.getValue()[0] == 1 ? " time" : " times")
                    + (e.getValue()[1] > 0 ? " (" + e.getValue()[1] + " there already, not added again)" : "");
                if (partsLog != null) partsLog.addAfter("Word list " + line);
            }
            // (One line in the output, not one for each group: the groups are in the batch log and File > Logs, Words and groups.)
            if (log != null && !wordCounts.isEmpty()) {
                int added = 0;
                for (int[] c : wordCounts.values()) added += c[0];
                log.accept("Word list " + WordLists.shown(WordLists.inUse) + ": " + added + " added to " + wordCounts.size() + (wordCounts.size() == 1 ? " group" : " groups")
                    + " (each in File > Logs, Words and groups)");
            }
            // Unmatched files: each named (a tap on the name opens it in Text preview), and in the Words and groups log.
            if (WordLists.inUse != null && (!unmatched.isEmpty() || !noAvatar.isEmpty() || !wordCounts.isEmpty())) {
                if (partsLog != null) {
                    partsLog.addAfter("Unmatched files (no word of " + WordLists.shown(WordLists.inUse) + "): " + unmatched.size());
                    for (String[] u : unmatched) {
                        if (u[1] != null) partsLog.file(u[0], u[1]);
                        partsLog.addAfter("  " + u[0]);
                    }
                    if (!noAvatar.isEmpty()) partsLog.addAfter("Without an avatar section (matched as a whole text): " + noAvatar.size());
                    for (String[] u : noAvatar) {
                        if (u[1] != null) partsLog.file(u[0], u[1]);
                        partsLog.addAfter("  " + u[0]);
                    }
                }
                StringBuilder wl = new StringBuilder();
                for (java.util.Map.Entry<String, int[]> e : wordCounts.entrySet()) wl.append(e.getKey()).append(": ").append(e.getValue()[0]).append(" added").append(e.getValue()[1] > 0 ? ", " + e.getValue()[1] + " there already" : "").append('\n');
                wl.append("\nUnmatched files (").append(unmatched.size()).append("):\n");
                for (String[] u : unmatched) wl.append(u[0]).append('\n');
                if (!noAvatar.isEmpty()) {
                    wl.append("\nWithout an avatar section (").append(noAvatar.size()).append("; matched as a whole text):\n");
                    for (String[] u : noAvatar) wl.append(u[0]).append('\n');
                }
                // (Hidden lines: where each named file is, so a tap on its name opens it.)
                for (String[] u : unmatched) if (u[1] != null) wl.append(BatchLog.FILE_MARK).append(u[0]).append('\t').append(u[1]).append('\n');
                for (String[] u : noAvatar) if (u[1] != null) wl.append(BatchLog.FILE_MARK).append(u[0]).append('\t').append(u[1]).append('\n');
                // (Not written, Do not render: its text kept hidden in the log instead, a tap on its name shows it.)
                for (String[] u : unmatched) if (u[1] == null && u.length > 2) wl.append(BatchLog.textLine(u[0], u[2]));
                Logs.put(Logs.WORDS, "Word list " + WordLists.shown(WordLists.inUse) + ": SogniChat's answers", wl.toString());
            }
            if (WordLists.inUse != null && wordCounts.isEmpty() && groupAvatar) {
                if (partsLog != null) partsLog.addAfter("Word list " + WordLists.inUse + ": no avatar text had one of its words");
                if (log != null) log.accept("Word list " + WordLists.inUse + ": no avatar text had one of its words");
            }
        }
        Logs.unsorted("SogniChat's answers", notSorted);
        if (!notSorted.isEmpty() && log != null) log.accept("Not sorted: text of " + new java.util.LinkedHashSet<String>(notSortedNames(notSorted)).size() + " answers went into none of their parts (File > Logs > " + Logs.UNSORTED + ")");
        } finally {
            if (tableVault != null && tableVault != wordVault) {
                stage = "saving the encrypted database";
                try {
                    tableVault.releaseSaves();
                } catch (Exception ex) {
                    if (log != null) log.accept("Could not save the Background and Action tables: " + ex.getMessage());
                }
            }
            if (wordVault != null && wordVault != vault) {
                try {
                    wordVault.releaseSaves();
                } catch (Exception ex) {
                    if (log != null) log.accept("Could not save the word list groups: " + ex.getMessage());
                }
            }
            if (vault != null) {
                stage = "saving the encrypted database";
                try {
                    vault.releaseSaves();
                } catch (Exception ex) {
                    if (log != null) log.accept("Could not save the sections sent: " + ex.getMessage());
                }
            }
            TextReady.GroupIndex.keep(groupIndexes);
        }
        String tableNote = !toTables ? "" : (AnswerParts.backgroundTable ? "; Background table: " + tabled[0] + " added" + (tabled[1] > 0 ? " (" + tabled[1] + " there already)" : "") : "")
            + (AnswerParts.processActions ? "; Action table: " + tabled[2] + " added" + (tabled[3] > 0 ? " (" + tabled[3] + " there already)" : "") : "")
            + (tabled[4] + tabled[5] > 0 ? "; Framing table: " + tabled[4] + " added" + (tabled[5] > 0 ? " (" + tabled[5] + " there already)" : "") : "")
            + (tabled[6] + tabled[7] > 0 ? "; Camera table: " + tabled[6] + " added" + (tabled[7] > 0 ? " (" + tabled[7] + " there already)" : "") : "")
            + (tabled[8] + tabled[9] > 0 ? "; Pose table: " + tabled[8] + " added" + (tabled[9] > 0 ? " (" + tabled[9] + " there already)" : "") : "");
        partsNote += tableNote;
        String line = AnswerParts.backgroundsOnly && n == 0 ? "Process backgrounds only: " + answers.size() + (answers.size() == 1 ? " answer" : " answers") + " processed, no files written" + ChatFolder.emptyNote(empty) + partsNote
            : (collected > 0 && n == 0 ? "Do not render: " + collected + (collected == 1 ? " answer" : " answers") + " collected, no answer files written"
            : n == 0 && empty > 0 && empty >= answers.size() ? "No answers saved: every one was empty once processed (a refusal, or the cuts took it all: Sogni cut, Auto-exclude, Remove section)"
            : n == 0 ? "Could not save the answers" + (given == null ? "" : " into " + given) : ChatFolder.saved(n, where, set)) + ChatFolder.sentNote(sent, preset) + ChatFolder.emptyNote(empty) + partsNote;
        said = line;
        if (log != null) log.accept(line);
        return n;
    }

    /**
     * An Auto render run made `files` from the answer `answer`: the saved answer renamed with their names
     * ("photo12 - Testi_5.txt"), off the screen's thread; `log` gets a line saying so.
     */
    static void renameWithPictures(final MainActivity app, final String answer, java.util.List<String> files, final java.util.function.Consumer<String> log, final BatchQueue batch) {
        final String where = answer == null ? null : AnswerNames.WHERE.get(answer);
        final java.util.List<String> pics = AnswerNames.made(files);
        if (where == null || pics.isEmpty()) return;
        // The batch log's entry (its preview of the answer reads it by its address).
        final BatchLog.Entry entry = batch == null ? null : batch.log;
        new Thread(() -> {
            String current = AnswerNames.nameIn(where);
            String next = AnswerNames.nameWith(current, pics);
            if (next == null) return;
            try {
                String saved = ArtJava.SAVED.get(where);
                android.net.Uri uri = saved != null && saved.startsWith("content:") ? android.net.Uri.parse(saved) : DownloadsScreen.uriFor(app, where);
                String address;
                if (uri != null && android.provider.DocumentsContract.isDocumentUri(app, uri)) {
                    android.net.Uri done = android.provider.DocumentsContract.renameDocument(app.getContentResolver(), uri, next);
                    address = (done != null ? done : uri).toString();
                    ArtJava.SAVED.put(where.substring(0, where.length() - current.length()) + next, address);
                } else if (uri != null) {
                    android.content.ContentValues v = new android.content.ContentValues();
                    v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, next);
                    if (app.getContentResolver().update(uri, v, null, null) < 1) throw new java.io.IOException("Download did not rename it");
                    address = uri.toString();
                    ArtJava.SAVED.put(where.substring(0, where.length() - current.length()) + next, address);
                } else {
                    java.io.File f = where.startsWith("Download/") ? new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), where.substring(9)) : new java.io.File(where);
                    java.io.File to = new java.io.File(f.getParentFile(), next);
                    if (!f.renameTo(to)) throw new java.io.IOException("could not rename it");
                    address = to.getAbsolutePath();
                }
                // The batch log reads the answer there (its address, not its name: a picked folder's name is not a path).
                if (entry != null) entry.fileNow(next, address);
                ChatFolder.answerFile(answer, next, address);
                AnswerNames.ADDRESS.put(answer, address);
                AnswerNames.WHERE.put(answer, where.substring(0, where.length() - current.length()) + next);
                if (log != null) app.runOnUiThread(() -> log.accept("Answer renamed: " + next));
            } catch (Exception ex) {
                // Not renamed: the log points to the answer as it is.
                if (entry != null) {
                    String saved = ArtJava.SAVED.get(where);
                    entry.fileNow(current, saved != null ? saved : where);
                }
                if (log != null) app.runOnUiThread(() -> log.accept("Could not rename the answer " + current + " with its pictures: " + ex.getMessage()));
            }
        }, "pulsekit-answer-name").start();
    }

    /** Document ready opened from the Settings tab (or with a test answer): it has Open test answer. */
    static volatile boolean testMode;
    /** What Open test answer said last (the tests). */
    static volatile String testSaid;

    /** SogniChat's Settings tab: Document ready with no answer (its settings, an empty text), and Open test answer. */
    static void settings(final MainActivity app, String program) {
        openTest(app, program == null || program.isEmpty() ? "SogniChat.java" : program, "(no answer: " + TextReady.OPEN_TEST + " loads one)", "");
    }

    static void openTest(final MainActivity app, final String program, String name, String text) {
        testMode = true;
        try {
            show(app, program, name, text);
        } finally {
            testMode = false;
        }
    }

    /** Open test answer: a text file picked (Media browser), Document ready again with it, to see what the settings make of it. */
    static void pickTest(final MainActivity app, final String program) {
        MediaBrowser.choose(app, (n, f) -> {
            try {
                String t = new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8);
                testSaid = "Test answer " + n + " (" + t.length() + " characters)";
                if (last != null && last.isShowing()) last.dismiss();
                openTest(app, program, n, t);
            } catch (Exception ex) {
                testSaid = "Could not read " + n + ": " + ex.getMessage();
            }
            app.setNow(testSaid);
        }, null);
    }

    static void show(final MainActivity app, final String program, String name, final String whole) {
        show(app, program, name, whole, null);
    }

    static void show(final MainActivity app, final String program, String name, final String whole, final String outputDir) {
        show(app, program, name, whole, outputDir, null);
    }

    static void show(final MainActivity app, final String program, String name, final String whole, final String outputDir, final String[] preset) {
        show(app, program, name, whole, outputDir, preset, null);
    }

    static void show(final MainActivity app, final String program, String name, final String whole, final String outputDir, String[] given, final String autoTarget) {
        // The preset group's % codes filled in once (Uudet%n: the next number not used yet).
        String[] at = given;
        try {
            at = TextReady.resolved(PromptVault.open(app.getFilesDir()), given);
        } catch (Exception ignored) {
            // as given
        }
        final String[] preset = at;
        final java.io.File dir = app.getFilesDir();
        // The group Send to group used (%g in the saved answer's names).
        final String[] group = {null};
        String[] set = TextReady.setting(dir, program);
        LinearLayout col = new LinearLayout(app);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(app.dp(20), app.dp(8), app.dp(20), 0);
        col.addView(app.text(name, 14, true));
        LinearLayout row = new LinearLayout(app);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final Spinner mode = new Spinner(app);
        mode.setTag("text-ready:mode");
        android.widget.ArrayAdapter<String> modes = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_dropdown_item, TextReady.MODES);
        mode.setAdapter(modes);
        mode.setSelection(Math.max(0, java.util.Arrays.asList(TextReady.MODES).indexOf(set[0])));
        row.addView(mode, new LinearLayout.LayoutParams(-2, -2));
        final EditText delim = new EditText(app);
        delim.setTag("text-ready:delimiter");
        delim.setSingleLine(true);
        delim.setHint(TextReady.DELIMITER);
        delim.setText(set[1]);
        row.addView(delim, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(row);
        // Remove note sections: "*Note: ... *" taken out of the text (remembered).
        final android.widget.CheckBox notes = new android.widget.CheckBox(app);
        notes.setTag("text-ready:remove-notes");
        notes.setText(TextReady.REMOVE_NOTES);
        notes.setTextColor(0xFFEDEDE8);
        notes.setTextSize(15);
        notes.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFFB9C9B4));
        notes.setChecked(TextReady.ON.equals(set[5]));
        // Sogni cut: "=== Sogni ===" and the lines after it to a blank line taken out (remembered); beside Remove note sections.
        final android.widget.CheckBox sogni = new android.widget.CheckBox(app);
        sogni.setTag("text-ready:sogni-cut");
        sogni.setText(TextReady.SOGNI_CUT);
        sogni.setTextColor(0xFFEDEDE8);
        sogni.setTextSize(15);
        sogni.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFFB9C9B4));
        sogni.setChecked(TextReady.ON.equals(set[6]));
        LinearLayout checks = new LinearLayout(app);
        checks.setOrientation(LinearLayout.HORIZONTAL);
        checks.addView(notes, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2);
        sp.leftMargin = app.dp(16);
        checks.addView(sogni, sp);
        col.addView(checks);
        // Remove section: from B to the next E, each such section taken out (remembered, B and E too).
        LinearLayout secRow = new LinearLayout(app);
        secRow.setOrientation(LinearLayout.HORIZONTAL);
        secRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        final android.widget.CheckBox section = new android.widget.CheckBox(app);
        section.setTag("text-ready:remove-section");
        section.setText(TextReady.REMOVE_SECTION);
        section.setTextColor(0xFFEDEDE8);
        section.setTextSize(15);
        section.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFFB9C9B4));
        section.setChecked(TextReady.ON.equals(set[TextReady.F_SECTION]));
        secRow.addView(section, new LinearLayout.LayoutParams(-2, -2));
        final EditText secB = new EditText(app);
        secB.setTag("text-ready:section-b");
        secB.setSingleLine(true);
        secB.setHint(TextReady.SECTION_B);
        secB.setText(set[TextReady.F_B]);
        secRow.addView(secB, new LinearLayout.LayoutParams(0, -2, 1f));
        final EditText secE = new EditText(app);
        secE.setTag("text-ready:section-e");
        secE.setSingleLine(true);
        secE.setHint(TextReady.SECTION_E);
        secE.setText(set[TextReady.F_E]);
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(0, -2, 1f);
        ep.leftMargin = app.dp(8);
        secRow.addView(secE, ep);
        col.addView(secRow);
        // Skip sentences with: each sentence holding one of these (";" between them) left out (remembered).
        LinearLayout skipRow = new LinearLayout(app);
        skipRow.setOrientation(LinearLayout.HORIZONTAL);
        skipRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView skipLabel = app.text(TextReady.SKIP_LABEL, 15, false);
        skipLabel.setTextColor(0xFFEDEDE8);
        skipRow.addView(skipLabel, new LinearLayout.LayoutParams(-2, -2));
        final EditText skip = new EditText(app);
        skip.setTag("text-ready:skip");
        skip.setSingleLine(true);
        skip.setHint(TextReady.SKIP_HINT);
        skip.setText(set.length > TextReady.F_SKIP ? set[TextReady.F_SKIP] : "");
        LinearLayout.LayoutParams skp = new LinearLayout.LayoutParams(0, -2, 1f);
        skp.leftMargin = app.dp(8);
        skipRow.addView(skip, skp);
        col.addView(skipRow);
        final TextView note = app.text("", 12, false);
        note.setTag("text-ready:note");
        col.addView(note);
        // Select file and Browse sections: their text goes after the answer (remembered: next time too); Clear takes it away.
        LinearLayout arow = new LinearLayout(app);
        arow.setOrientation(LinearLayout.HORIZONTAL);
        arow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        // Add: checked, the text after is added to the answer; unchecked, it is kept aside (remembered).
        final android.widget.CheckBox addAfter = new android.widget.CheckBox(app);
        addAfter.setTag("text-ready:add-after");
        addAfter.setText(TextReady.ADD_AFTER);
        addAfter.setChecked(!TextReady.OFF.equals(set[4]));
        // Light on the dark dialog (the theme's own colours can be dark there), its own room kept.
        addAfter.setTextColor(0xFFEDEDE8);
        addAfter.setTextSize(15);
        addAfter.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFFB9C9B4));
        // (Before the text after's field, its own row: checked, that text is added.)
        addAfter.setText("");
        addAfter.setContentDescription(TextReady.ADD_AFTER);
        addAfter.setPadding(0, 0, 0, 0);
        // Select: a list of Select file, Browse sections and Custom text (the first two's buttons kept, hidden, as the list's doers).
        // -/+: the two text fields (the file or section's, Custom text's) hidden or shown again (remembered; hidden, still added when ticked).
        final boolean[] fieldsShown = {set.length <= TextReady.F_SHOWN || !TextReady.OFF.equals(set[TextReady.F_SHOWN])};
        final android.widget.Button fold = new android.widget.Button(app, null, android.R.attr.buttonStyleSmall);
        fold.setTag("text-ready:fields");
        fold.setText(fieldsShown[0] ? TextReady.FIELDS_HIDE : TextReady.FIELDS_SHOW);
        fold.setContentDescription("Show or hide the text fields");
        fold.setMinWidth(0);
        fold.setMinimumWidth(0);
        fold.setPadding(app.dp(10), fold.getPaddingTop(), app.dp(10), fold.getPaddingBottom());
        arow.addView(fold, new LinearLayout.LayoutParams(-2, -2, 0f));
        final android.widget.Button pick = action(app, arow, TextReady.SELECT_MENU, "text-ready:select-menu");
        LinearLayout hiddenRow = new LinearLayout(app);
        hiddenRow.setVisibility(android.view.View.GONE);
        final android.widget.Button selectFile = action(app, hiddenRow, TextReady.SELECT_FILE, "text-ready:select-file");
        final android.widget.Button browse = action(app, hiddenRow, TextReady.BROWSE_SECTIONS, "text-ready:browse-sections");
        final android.widget.Button clear = action(app, arow, TextReady.CLEAR_TEXT, "text-ready:clear");
        // (The buttons share what is left: no minimum width pushing the checkbox out.)
        for (android.widget.Button b : new android.widget.Button[] {pick, clear}) {
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(app.dp(4), b.getPaddingTop(), app.dp(4), b.getPaddingBottom());
        }
        col.addView(arow);
        col.addView(hiddenRow);
        final EditText after = new EditText(app);
        after.setTag("text-ready:after");
        after.setHint("Added after the answer (Select file, Browse sections)");
        after.setText(set[2]);
        // Up to 4 lines, scrolled inside when longer.
        typed(after, 4);
        final LinearLayout afterRow = new LinearLayout(app);
        afterRow.setOrientation(LinearLayout.HORIZONTAL);
        afterRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        afterRow.addView(addAfter, new LinearLayout.LayoutParams(-2, -2, 0f));
        afterRow.addView(after, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(afterRow, new LinearLayout.LayoutParams(-1, -2));
        // Custom text: the user's own, added after the answer (remembered); shown once picked in Select or when it has text.
        final EditText custom = new EditText(app);
        custom.setTag("text-ready:custom");
        custom.setHint(TextReady.CUSTOM_HINT);
        custom.setText(set.length > TextReady.F_CUSTOM ? set[TextReady.F_CUSTOM] : "");
        typed(custom, 4);
        // Its own checkbox before it: checked, the custom text is added (remembered).
        final android.widget.CheckBox customAdd = new android.widget.CheckBox(app);
        customAdd.setTag("text-ready:custom-add");
        customAdd.setContentDescription(TextReady.CUSTOM_TEXT);
        customAdd.setChecked(set.length <= TextReady.F_CUSTOM_ADD || !TextReady.OFF.equals(set[TextReady.F_CUSTOM_ADD]));
        customAdd.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFFB9C9B4));
        customAdd.setPadding(0, 0, 0, 0);
        final LinearLayout customRow = new LinearLayout(app);
        customRow.setOrientation(LinearLayout.HORIZONTAL);
        customRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        customRow.addView(customAdd, new LinearLayout.LayoutParams(-2, -2, 0f));
        customRow.addView(custom, new LinearLayout.LayoutParams(0, -2, 1f));
        // Custom text's row: there once picked in Select or when it has text (and the fields are shown).
        final boolean[] customWanted = {custom.getText().length() > 0};
        final Runnable showFields = () -> {
            afterRow.setVisibility(fieldsShown[0] ? android.view.View.VISIBLE : android.view.View.GONE);
            customRow.setVisibility(fieldsShown[0] && customWanted[0] ? android.view.View.VISIBLE : android.view.View.GONE);
            fold.setText(fieldsShown[0] ? TextReady.FIELDS_HIDE : TextReady.FIELDS_SHOW);
        };
        showFields.run();
        col.addView(customRow, new LinearLayout.LayoutParams(-1, -2));
        // Copy, Save and Send as prompt (Close is the dialog's button).
        LinearLayout acts = new LinearLayout(app);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        final android.widget.Button copy = action(app, acts, TextReady.COPY, "text-ready:copy");
        final android.widget.Button save = action(app, acts, TextReady.SAVE, "text-ready:save");
        final android.widget.Button send = action(app, acts, TextReady.SEND, "text-ready:send");
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
        ap.topMargin = app.dp(6);
        col.addView(acts, ap);
        // Send to group: the text as a section in a Sogni program's group (that group is %g in the saved answer's names).
        LinearLayout acts2 = new LinearLayout(app);
        acts2.setOrientation(LinearLayout.HORIZONTAL);
        final android.widget.Button toGroup = action(app, acts2, TextReady.SEND_GROUP, "text-ready:send-group");
        // Send to program and group set in Params: there with one click.
        final android.widget.Button toPreset = preset == null ? null : action(app, acts2, TextReady.presetLabel(preset), "text-ready:send-preset");
        col.addView(acts2);
        // The actions under one File menu (the buttons above kept, hidden, as the menu's doers).
        acts.setVisibility(android.view.View.GONE);
        acts2.setVisibility(android.view.View.GONE);
        final java.util.List<android.widget.Button> doers = new java.util.ArrayList<android.widget.Button>(java.util.Arrays.asList(copy, save, send, toGroup));
        if (toPreset != null) doers.add(toPreset);
        // A menu bar's File: plain text at the top, no button.
        final TextView file = app.text(TextReady.FILE_MENU, 16, true);
        file.setTag("text-ready:file");
        file.setPadding(app.dp(4), app.dp(6), app.dp(16), app.dp(6));
        file.setClickable(true);
        android.util.TypedValue tv = new android.util.TypedValue();
        if (app.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true)) file.setBackgroundResource(tv.resourceId);
        file.setOnClickListener(v -> {
            android.widget.PopupMenu m = new android.widget.PopupMenu(app, file);
            for (int i = 0; i < doers.size(); i++) m.getMenu().add(0, i, i, doers.get(i).getText());
            m.setOnMenuItemClickListener(it -> {
                doers.get(it.getItemId()).performClick();
                return true;
            });
            lastMenu = m;
            m.show();
        });
        // The menu bar: File, then the text's buttons: to its start, a page up, a page down, to its end.
        LinearLayout bar = new LinearLayout(app);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        bar.addView(file, new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView[] navs = new TextView[4];
        final String[] navTags = {"text-ready:start", "text-ready:page-up", "text-ready:page-down", "text-ready:end"};
        final String[] navSyms = {"\u21e4", "\u25b2", "\u25bc", "\u21e5"};
        final String[] navSays = {"To the start", "A page up", "A page down", "To the end"};
        for (int k = 0; k < 4; k++) {
            TextView n = app.text(navSyms[k], 20, true);
            n.setTag(navTags[k]);
            n.setContentDescription(navSays[k]);
            n.setGravity(android.view.Gravity.CENTER);
            n.setPadding(app.dp(10), app.dp(4), app.dp(10), app.dp(4));
            n.setClickable(true);
            if (tv.resourceId != 0) n.setBackgroundResource(tv.resourceId);
            navs[k] = n;
            bar.addView(n, new LinearLayout.LayoutParams(-2, -2));
        }
        col.addView(bar, 0, new LinearLayout.LayoutParams(-1, -2));
        // The text as it will be copied, saved or sent: editable (a new cut, delimiter or text after makes it again).
        final EditText body = new EditText(app);
        body.setTextSize(15);
        body.setTag("text-ready:text");
        body.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        body.setMinLines(3);
        // Editable: a cursor and the keyboard; scrolled inside when longer than 14 lines.
        typed(body, 22);
        // Right under the line above (an EditText's own top padding is large).
        body.setPadding(body.getPaddingLeft(), app.dp(2), body.getPaddingRight(), body.getPaddingBottom());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = 0;
        col.addView(body, bp);
        // (No help line under it: the room is the text's.)
        navs[0].setOnClickListener(v -> page(body, Integer.MIN_VALUE));
        navs[1].setOnClickListener(v -> page(body, -1));
        navs[2].setOnClickListener(v -> page(body, 1));
        navs[3].setOnClickListener(v -> page(body, Integer.MAX_VALUE));
        final Runnable cut = () -> {
            String m = TextReady.MODES[Math.max(0, mode.getSelectedItemPosition())];
            String d = delim.getText().toString();
            String[] now = {m, d, after.getText().toString(), set[3], addAfter.isChecked() ? TextReady.ON : TextReady.OFF, notes.isChecked() ? TextReady.ON : TextReady.OFF,
                sogni.isChecked() ? TextReady.ON : TextReady.OFF, section.isChecked() ? TextReady.ON : TextReady.OFF, secB.getText().toString(), secE.getText().toString(),
                custom.getText().toString(), customAdd.isChecked() ? TextReady.ON : TextReady.OFF, fieldsShown[0] ? TextReady.ON : TextReady.OFF, skip.getText().toString(),
                set.length > TextReady.F_AUTO ? set[TextReady.F_AUTO] : TextReady.OFF};
            body.setText(TextReady.result(whole, now));
            note.setText(TextReady.note(whole, d, m));
            note.setVisibility(TextReady.noteShown(whole, d, m) ? android.view.View.VISIBLE : android.view.View.GONE);
            TextReady.rememberAll(dir, program, now);
        };
        after.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            public void afterTextChanged(android.text.Editable s) {
                cut.run();
            }
        });
        custom.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            public void afterTextChanged(android.text.Editable s) {
                cut.run();
            }
        });
        // Custom text's long press: Save (into a file), Add into program's group (a program, its group, the section's name), Clear.
        custom.setOnLongClickListener(v -> {
            customMenu(app, custom);
            return true;
        });
        pick.setOnClickListener(v -> {
            android.widget.PopupMenu m = new android.widget.PopupMenu(app, pick);
            final String[] items = {TextReady.SELECT_FILE, TextReady.BROWSE_SECTIONS, TextReady.CUSTOM_TEXT};
            for (int i = 0; i < items.length; i++) m.getMenu().add(0, i, i, items[i]);
            m.setOnMenuItemClickListener(it -> {
                // (Hidden fields shown again: what is picked goes into them.)
                if (it.getItemId() < 2 && !fieldsShown[0]) {
                    fieldsShown[0] = true;
                    showFields.run();
                    cut.run();
                }
                if (it.getItemId() == 0) selectFile.performClick();
                else if (it.getItemId() == 1) browse.performClick();
                else {
                    customWanted[0] = true;
                    fieldsShown[0] = true;
                    showFields.run();
                    cut.run();
                    custom.requestFocus();
                    custom.setSelection(custom.getText().length());
                    try {
                        ((android.view.inputmethod.InputMethodManager) app.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).showSoftInput(custom, 0);
                    } catch (Exception ignored) {
                        // typed in when tapped
                    }
                }
                return true;
            });
            lastPick = m;
            m.show();
        });
        clear.setOnClickListener(v -> after.setText(""));
        addAfter.setOnCheckedChangeListener((b, on) -> cut.run());
        customAdd.setOnCheckedChangeListener((b, on) -> cut.run());
        fold.setOnClickListener(v -> {
            fieldsShown[0] = !fieldsShown[0];
            showFields.run();
            cut.run();
        });
        notes.setOnCheckedChangeListener((b, on) -> cut.run());
        sogni.setOnCheckedChangeListener((b, on) -> cut.run());
        section.setOnCheckedChangeListener((b, on) -> cut.run());
        for (EditText f : new EditText[] {secB, secE, skip}) f.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            public void afterTextChanged(android.text.Editable s) {
                cut.run();
            }
        });
        selectFile.setOnClickListener(v -> PyJavParams.pickPromptFile(app, after));
        browse.setOnClickListener(v -> pickSection(app, after));
        mode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, android.view.View v, int pos, long id) {
                cut.run();
            }

            public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        delim.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            public void afterTextChanged(android.text.Editable s) {
                cut.run();
            }
        });
        cut.run();
        // (While an arrow pages the text, the screen ignores the cursor's "show me" asks: only the box scrolls.)
        final android.widget.ScrollView scroll = new android.widget.ScrollView(app) {
            @Override
            public boolean requestChildRectangleOnScreen(android.view.View child, android.graphics.Rect rect, boolean immediate) {
                return !paging && super.requestChildRectangleOnScreen(child, rect, immediate);
            }

            @Override
            public void requestChildFocus(android.view.View child, android.view.View focused) {
                if (paging) {
                    int y = getScrollY();
                    super.requestChildFocus(child, focused);
                    scrollTo(0, y);
                } else super.requestChildFocus(child, focused);
            }
        };
        scroll.addView(col);
        AlertDialog.Builder built = new AlertDialog.Builder(app)
            .setTitle(TextReady.TITLE)
            .setView(scroll)
            .setPositiveButton(TextReady.CLOSE, null);
        // Opened from the Settings tab: Open test answer (a text file, to see what the settings make of it).
        if (testMode) built.setNeutralButton(TextReady.OPEN_TEST, (d, w) -> pickTest(app, program));
        final AlertDialog dialog = built.create();
        copy.setOnClickListener(v -> {
            String t = body.getText().toString();
            android.content.ClipboardManager clip = (android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            if (t.trim().length() > 0) clip.setPrimaryClip(android.content.ClipData.newPlainText("text", t));
            say(app, TextReady.copied(t));
        });
        final String fileName = name;
        save.setOnClickListener(v -> save(app, TextReady.savedName(fileName), body.getText().toString()));
        // Send as prompt: what that program then makes has Back to this Document ready.
        send.setOnClickListener(v -> send(app, body.getText().toString(), reopen(app, program, fileName, whole, given, body.getText().toString())));
        toGroup.setOnClickListener(v -> sendToGroup(app, fileName, body.getText().toString(), g -> group[0] = g));
        if (toPreset != null) toPreset.setOnClickListener(v -> {
            try {
                String r = TextReady.sendToGroup(PromptVault.open(app.getFilesDir()), preset[0], fileName, body.getText().toString(), preset[1]);
                if (r.startsWith("Sent")) {
                    group[0] = preset[1];
                    sentGroup = preset[1];
                }
                say(app, r);
            } catch (Exception ex) {
                say(app, "Could not send the text: " + ex.getMessage());
            }
        });
        // --output_dir: the answer as shown saved there when Document ready closes (%g: the group sent to).
        dialog.setOnDismissListener(d -> {
            if (outputDir != null) say(app, saveInto(app, outputDir, fileName, body.getText().toString(), group[0]));
            // Auto render: the text as shown rendered by the Send to program.
            if (autoTarget != null && app.pyJav != null) {
                java.util.List<String[]> one = new java.util.ArrayList<String[]>();
                one.add(new String[] {fileName, body.getText().toString()});
                app.pyJav.pkStartAutoRender(autoTarget, one);
                // Its pictures' Back: this Document ready again, its text as it was (not saved or rendered again on closing).
                final String shownText = body.getText().toString();
                ReadyBack.set(autoTarget, TextReady.TITLE, reopen(app, program, fileName, whole, given, shownText));
            }
        });
        dialog.show();
        // The text's box as tall as the room under the rows above it: its text scrolls inside it (the
        // arrows page it), the screen around it stays (fitted again when the room changes: the keyboard, -/+).
        final int[] fitFor = {-1, -1};
        final Runnable fit = () -> {
            int room = scroll.getHeight() - body.getTop() - app.dp(4);
            if (room == fitFor[0] && body.getTop() == fitFor[1]) return;
            fitFor[0] = room;
            fitFor[1] = body.getTop();
            int least = body.getLineHeight() * 4 + body.getTotalPaddingTop() + body.getTotalPaddingBottom();
            body.setMaxLines(Integer.MAX_VALUE);
            body.setMaxHeight(Math.max(least, room));
        };
        scroll.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> v.post(fit));
        scroll.post(fit);
        // Its text boxes take the keyboard (a dialog's window can be set not to).
        if (dialog.getWindow() != null) {
            dialog.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        last = dialog;
    }

    /**
     * A text box typed in: several lines with a cursor and the keyboard, at most `lines` tall, its text
     * scrolled inside it when longer (the dialog's own scrolling left alone while a finger moves in it).
     */
    static void typed(final EditText box, int lines) {
        box.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        box.setSingleLine(false);
        box.setHorizontallyScrolling(false);
        box.setFocusable(true);
        box.setFocusableInTouchMode(true);
        box.setCursorVisible(true);
        box.setMaxLines(lines);
        box.setVerticalScrollBarEnabled(true);
        box.setScrollBarStyle(android.view.View.SCROLLBARS_INSIDE_INSET);
        box.setOnTouchListener((v, e) -> {
            if (v.canScrollVertically(1) || v.canScrollVertically(-1)) {
                v.getParent().requestDisallowInterceptTouchEvent(e.getActionMasked() != android.view.MotionEvent.ACTION_UP
                    && e.getActionMasked() != android.view.MotionEvent.ACTION_CANCEL);
            }
            return false;
        });
    }

    /** Send to group: a Sogni program, then one of its groups ("(no group)" first); the text added there as a section. */
    static void sendToGroup(final MainActivity app, final String fileName, final String text, final java.util.function.Consumer<String> used) {
        if (text.trim().isEmpty()) {
            say(app, "No text to send");
            return;
        }
        final java.util.List<String> apps = new java.util.ArrayList<String>();
        for (String s : TextReady.targets(p -> PyJavParams.programTextOf(app, p))) apps.add(SogniSections.app(s));
        if (apps.isEmpty()) {
            say(app, "No Sogni program takes a prompt");
            return;
        }
        final java.util.function.Consumer<String> toApp = a -> {
            final java.util.function.Consumer<String> toGroup = g -> {
                try {
                    String r = TextReady.sendToGroup(PromptVault.open(app.getFilesDir()), a, fileName, text, g);
                    if (r.startsWith("Sent")) {
                        sentGroup = g;
                        used.accept(g);
                    }
                    say(app, r);
                } catch (Exception ex) {
                    say(app, "Could not send the text: " + ex.getMessage());
                }
            };
            if (groupName != null) {
                toGroup.accept(groupName);
                return;
            }
            try {
                final java.util.List<String> picks = SectionCollection.groupPicks(PromptVault.open(app.getFilesDir()), a);
                new AlertDialog.Builder(app).setTitle(a + ": " + SectionCollection.GROUP).setItems(picks.toArray(new String[0]), (d, w) -> toGroup.accept(picks.get(w)))
                    .setNegativeButton("Cancel", null).show();
            } catch (Exception ex) {
                say(app, "Could not read the groups: " + ex.getMessage());
            }
        };
        if (groupProgram != null) {
            toApp.accept(groupProgram);
            return;
        }
        new AlertDialog.Builder(app).setTitle(TextReady.SEND_GROUP_PROGRAM).setItems(apps.toArray(new String[0]), (d, w) -> toApp.accept(apps.get(w)))
            .setNegativeButton("Cancel", null).show();
    }

    /** The tests: From sections' pick (its index; else a list is shown), and the list shown last. */
    static Integer sectionPick;
    static AlertDialog lastSections;

    /** From sections: the Sogni programs' saved sections listed; the one picked puts its prompt in `after`. */
    static void pickSection(MainActivity app, final EditText after) {
        final java.util.List<String> texts = new java.util.ArrayList<String>();
        java.util.List<String> labels;
        try {
            labels = TextReady.sectionChoices(PromptVault.open(app.getFilesDir()), texts);
        } catch (Exception ex) {
            say(app, "Could not read the sections: " + ex.getMessage());
            return;
        }
        if (labels.isEmpty()) {
            say(app, "No sections saved yet (Sogni Params' Save)");
            return;
        }
        if (sectionPick != null) {
            if (sectionPick.intValue() >= 0 && sectionPick.intValue() < texts.size()) after.setText(texts.get(sectionPick.intValue()));
            return;
        }
        lastSections = new AlertDialog.Builder(app).setTitle(TextReady.FROM_SECTIONS)
            .setItems(labels.toArray(new String[0]), (d, w) -> after.setText(texts.get(w)))
            .setNegativeButton("Cancel", null).show();
    }

    /** The tests: the Select list and the Custom text menu shown last; the section name typed (else asked). */
    static android.widget.PopupMenu lastPick, lastCustomMenu;
    static String customSectionName;
    static AlertDialog lastNameAsk;

    /** Custom text's long press menu: Save, Add into program's group, Clear, Cut, Copy, Paste. */
    static void customMenu(final MainActivity app, final EditText custom) {
        android.widget.PopupMenu m = new android.widget.PopupMenu(app, custom);
        final String[] items = {TextReady.CUSTOM_SAVE, TextReady.CUSTOM_GROUP, TextReady.CUSTOM_CLEAR, TextReady.CUT, TextReady.COPY_TEXT, TextReady.PASTE};
        for (int i = 0; i < items.length; i++) m.getMenu().add(0, i, i, items[i]);
        m.setOnMenuItemClickListener(it -> {
            String text = custom.getText().toString();
            int id = it.getItemId();
            if (id == 0) save(app, TextReady.CUSTOM_FILE, text.trim());
            else if (id == 1) customToGroup(app, text.trim());
            else if (id == 2) custom.setText("");
            else clip(app, custom, id - 3);
            return true;
        });
        lastCustomMenu = m;
        m.show();
    }

    /** Cut (0), Copy (1) or Paste (2) in a field: its selection, else its whole text (Paste: at the cursor, over a selection). */
    static void clip(MainActivity app, EditText f, int what) {
        android.content.ClipboardManager cm = (android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
        android.text.Editable e = f.getText();
        int a = Math.max(0, Math.min(f.getSelectionStart(), f.getSelectionEnd())), b = Math.max(0, Math.max(f.getSelectionStart(), f.getSelectionEnd()));
        if (what < 2) {
            if (a == b) {
                a = 0;
                b = e.length();
            }
            if (a == b) return;
            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("text", e.subSequence(a, b).toString()));
            if (what == 0) e.delete(a, b);
            return;
        }
        CharSequence got = null;
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) got = cm.getPrimaryClip().getItemAt(0).coerceToText(app);
        if (got == null || got.length() == 0) return;
        e.replace(a, b, got);
        f.setSelection(Math.min(e.length(), a + got.length()));
    }

    /** Add into program's group: a Sogni program, one of its groups, then the section's name (its first words suggested). */
    static void customToGroup(final MainActivity app, final String text) {
        if (text.isEmpty()) {
            say(app, "No text to add");
            return;
        }
        final java.util.List<String> apps = new java.util.ArrayList<String>();
        for (String s : TextReady.targets(p -> PyJavParams.programTextOf(app, p))) apps.add(SogniSections.app(s));
        if (apps.isEmpty()) {
            say(app, "No Sogni program takes a prompt");
            return;
        }
        final java.util.function.Consumer<String> toApp = a -> {
            final java.util.List<String> picks;
            try {
                picks = SectionCollection.groupPicks(PromptVault.open(app.getFilesDir()), a);
            } catch (Exception ex) {
                say(app, "Could not read the groups: " + ex.getMessage());
                return;
            }
            final java.util.function.Consumer<String> named = g -> {
                final java.util.function.Consumer<String> put = name -> {
                    try {
                        say(app, TextReady.toGroup(PromptVault.open(app.getFilesDir()), a, name, text, g));
                    } catch (Exception ex) {
                        say(app, "Could not add the text: " + ex.getMessage());
                    }
                };
                if (customSectionName != null) {
                    put.accept(customSectionName);
                    return;
                }
                final EditText name = new EditText(app);
                name.setTag("text-ready:section-name");
                name.setSingleLine(true);
                name.setText(TextReady.customName(text));
                name.selectAll();
                lastNameAsk = new AlertDialog.Builder(app).setTitle(a + ": " + TextReady.SECTION_NAME).setView(name)
                    .setPositiveButton("Add", (d, w) -> put.accept(name.getText().toString()))
                    .setNegativeButton("Cancel", null).show();
            };
            lastSections = new AlertDialog.Builder(app).setTitle(a + ": " + SectionCollection.GROUP).setItems(picks.toArray(new String[0]), (d, w) -> named.accept(picks.get(w)))
                .setNegativeButton("Cancel", null).show();
        };
        lastSections = new AlertDialog.Builder(app).setTitle(TextReady.SEND_GROUP_PROGRAM).setItems(apps.toArray(new String[0]), (d, w) -> toApp.accept(apps.get(w)))
            .setNegativeButton("Cancel", null).show();
    }

    /**
     * The text's cursor moved: to its start (MIN_VALUE), its end (MAX_VALUE), or a page up (-1) or down (1),
     * a page being the lines its box shows at once; the box scrolled so the cursor's line is at its top.
     */
    /** An arrow paging the text: the screen around it is not scrolled to the cursor meanwhile. */
    static volatile boolean paging;

    static void page(final EditText body, int how) {
        // The screen around the box stays where it is (only the text moves).
        android.view.ViewParent up = body.getParent();
        while (up != null && !(up instanceof android.widget.ScrollView)) up = up.getParent();
        final android.widget.ScrollView outer = (android.widget.ScrollView) up;
        final int outerY = outer == null ? 0 : outer.getScrollY();
        paging = true;
        body.post(() -> {
            if (outer != null) outer.scrollTo(0, outerY);
            paging = false;
        });
        body.requestFocus();
        int len = body.getText().length();
        if (how == Integer.MIN_VALUE || how == Integer.MAX_VALUE) {
            body.setSelection(how == Integer.MIN_VALUE ? 0 : len);
            if (how == Integer.MIN_VALUE) body.scrollTo(0, 0);
            return;
        }
        android.text.Layout l = body.getLayout();
        if (l == null) return;
        int shown = Math.max(1, (body.getHeight() - body.getTotalPaddingTop() - body.getTotalPaddingBottom()) / Math.max(1, body.getLineHeight()));
        int top = l.getLineForVertical(body.getScrollY());
        int target = Math.max(0, Math.min(l.getLineCount() - 1, top + how * shown));
        body.setSelection(l.getLineStart(target));
        final int y = Math.max(0, Math.min(l.getLineTop(target), Math.max(0, l.getHeight() - (body.getHeight() - body.getTotalPaddingTop() - body.getTotalPaddingBottom()))));
        body.scrollTo(0, y);
        body.post(() -> body.scrollTo(0, y));
    }

    /** The tests: the File menu shown last. */
    static android.widget.PopupMenu lastMenu;

    static android.widget.Button action(MainActivity app, LinearLayout row, String label, String tag) {
        android.widget.Button b = new android.widget.Button(app, null, android.R.attr.buttonStyleSmall);
        b.setText(label);
        b.setAllCaps(false);
        b.setTag(tag);
        row.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        return b;
    }

    /** The tests: Save's file (else the system's save dialog). */
    static java.io.File saveTo;

    /** Save: the text as shown (trimmed) into a file picked, its name suggested (answer-trimmed.txt). */
    static void save(MainActivity app, String name, String text) {
        if (text.trim().isEmpty()) {
            say(app, "No text to save");
            return;
        }
        if (saveTo != null) {
            try {
                java.nio.file.Files.write(saveTo.toPath(), text.getBytes("UTF-8"));
                say(app, "Saved the text into " + saveTo.getName());
            } catch (Exception ex) {
                say(app, "Could not save the text: " + ex.getMessage());
            }
            return;
        }
        SaveText.save(app, name, text);
    }

    /**
     * Send as prompt: the text into a Sogni program's Params as its prompt (the program picked, then asked);
     * then Document ready closes and that program opens with its Params.
     */
    /** Document ready opened again (Picture ready's Back), its text as shown then; not saved or rendered again on closing. */
    static Runnable reopen(final MainActivity app, final String program, final String fileName, final String whole, final String[] given, final String shownText) {
        return () -> {
            show(app, program, fileName, whole, null, given, null);
            if (last != null) {
                android.widget.EditText again = (android.widget.EditText) last.getWindow().getDecorView().findViewWithTag("text-ready:text");
                if (again != null) again.setText(shownText);
            }
        };
    }

    static void send(final MainActivity app, final String text) {
        send(app, text, null);
    }

    /** As below; `back`: the program's ready screens get Back to it. */
    static void send(final MainActivity app, final String text, final Runnable back) {
        if (text.trim().isEmpty()) {
            say(app, "No text to send");
            return;
        }
        final java.util.List<String> targets = TextReady.targets(s -> PyJavParams.programTextOf(app, s));
        if (targets.isEmpty()) {
            say(app, "No Sogni program takes a prompt");
            return;
        }
        final java.util.function.Consumer<String> go = target -> {
            final Runnable put = () -> {
                java.util.List<ProgramParams.Param> theirs = ProgramParams.parse(PyJavParams.programTextOf(app, target));
                PyJavParams.store(app, target, ParamsClip.put(theirs, PyJavParams.load(app, target), "--prompt", text));
                if (back != null) ReadyBack.set(target, TextReady.TITLE, back);
                say(app, ParamsClip.sent("--prompt", target));
                if (last != null) last.dismiss();
                app.openKitView("py");
                app.programMenus.selectProgram("Java", target);
                if (target.equals(app.pyName)) app.pyJav.pkOpenParams();
            };
            if (sendYes != null) {
                if (sendYes.booleanValue()) put.run();
                return;
            }
            new AlertDialog.Builder(app).setTitle(TextReady.SEND_TITLE + " " + SogniSections.app(target)).setMessage(ParamsClip.sendAsk("--prompt", target, text))
                .setPositiveButton("Send", (d, w) -> put.run()).setNegativeButton("Cancel", null).show();
        };
        if (sendTo != null) {
            if (targets.contains(sendTo)) go.accept(sendTo);
            else say(app, sendTo + " takes no prompt");
            return;
        }
        String[] rows = new String[targets.size()];
        for (int i = 0; i < rows.length; i++) rows[i] = SogniSections.app(targets.get(i));
        new AlertDialog.Builder(app).setTitle(TextReady.SEND_TITLE).setItems(rows, (d, w) -> go.accept(targets.get(w)))
            .setNegativeButton("Cancel", null).show();
    }

    static void say(MainActivity app, String text) {
        said = text;
        app.setNow(text);
    }
}
