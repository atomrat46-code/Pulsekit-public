package pulsekit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * PyJav's Params: the loaded program's parameters, read from its Usage line or argparse calls.
 * A .wav, .mp3, .mid or .txt parameter gets a file button; anything else a text field. Switches are
 * saved per program; chosen files go into the arguments.
 */
public final class PyJavParams {
  private static final String PREFS = "pulsekit-pyjav-params";
  static final int PICK_FILE = 30;

  /** The file row waiting for the picker. */
  static String[] pendingValues;
  private static int pendingIndex = -1;
  private static TextView pendingLabel;
  /** The folder picked is MediaBrowser's (opened on it), not a program's folder switch. */
  static boolean pendingOpensMedia = true;
  /** The prompt field waiting for the picker's text file (Select file under --prompt). */
  private static EditText pendingPrompt;

  private PyJavParams() {}

  /** Params for the DrumMidi switches, as before programs listed their own. */
  public static void open(final Activity activity, final String program, String extra) {
    open(activity, program, extra, "Usage: java DrumMidi <input.wav> <output.mid> [--sens N] [--hat N] [--tom N] [--ride N] "
        + "[--crash N] [--bpm N] [--quantize N] [--no-hpss] [--no-cymbals]");
  }

  public static void open(final Activity activity, final String program, final String extra, String programText) {
    final String name = program == null || program.length() == 0 ? "program" : program;
    final List<ProgramParams.Param> ps = ProgramParams.parse(programText);
    if (ps.isEmpty()) {
      new AlertDialog.Builder(activity)
          .setTitle("Parameters · " + name)
          .setMessage("No parameters found in " + name + ". A line such as\nUsage: java Prog <input.wav> [song.mid] [--level N]\n"
              + "in the program lists them here.")
          .setPositiveButton("OK", null)
          .show();
      return;
    }
    final String[] values = ProgramParams.values(ps, load(activity, name), extra);
    // A video picked for a picture row fills it (and an empty second picture row) with its frames.
    shownParams = ps;
    shownValues = values;
    shownLabels = new TextView[ps.size()];
    // Rows left out of the run (their Use box unticked) keep their files beside the Params.
    final java.util.Set<String> off = new java.util.LinkedHashSet<String>();
    java.util.Map<String, String> offValues = ProgramParams.offValues(ps, load(activity, name + ProgramParams.OFF_KEY));
    for (int i = 0; i < ps.size(); i++) {
      String kept = offValues.get(ps.get(i).token);
      if (kept == null || !ProgramParams.canTurnOff(ps.get(i))) continue;
      values[i] = kept;
      off.add(ps.get(i).token);
    }
    final android.widget.CheckBox[] uses = new android.widget.CheckBox[ps.size()];
    final String[] before = values.clone();
    if (activity instanceof MainActivity) {
      String input = ((MainActivity) activity).pyJav.pkPyInputPath;
      for (int i = 0; i < ps.size(); i++) {
        ProgramParams.Param p = ps.get(i);
        if (p.flag || p.output) continue;
        if (values[i].length() == 0 && input != null && ProgramParams.isAudio(p) && input.toLowerCase().matches(".*\\.(wav|wave|mp3)$")) values[i] = input;
        break;
      }
    }
    final EditText[] fields = new EditText[ps.size()];
    shownFields = fields;
    // On/off switches (DrumMidi's --no-hpss and --no-cymbals) are checkboxes.
    final android.widget.CheckBox[] checks = new android.widget.CheckBox[ps.size()];
    int pad = dp(activity, 12);
    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(pad, pad, pad, pad);
    LinearLayout resets = new LinearLayout(activity);
    resets.setOrientation(LinearLayout.HORIZONTAL);
    android.widget.Button defaults = new android.widget.Button(activity);
    defaults.setText("Reset to defaults");
    defaults.setTag("params-defaults");
    resets.addView(defaults, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    if (ProgramParams.hasSuggested(ps)) {
      android.widget.Button suggested = new android.widget.Button(activity);
      suggested.setText("Reset to suggested values");
      suggested.setTag("params-suggested");
      resets.addView(suggested, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
      suggested.setOnClickListener(v -> {
        for (int i = 0; i < fields.length; i++) if (fields[i] != null) fields[i].setText(ps.get(i).suggested);
        for (int i = 0; i < checks.length; i++) if (checks[i] != null) checks[i].setChecked(DrumMidiArgs.on(ps.get(i).suggested));
      });
    }
    // (Reset to defaults, and DrumMidi's suggested values with their note, go last: the tabs come first, under the title.)
    final TextView note = new TextView(activity);
    note.setText(ProgramParams.note(ps));
    note.setTextSize(12);
    note.setPadding(0, dp(activity, 4), 0, dp(activity, 4));
    defaults.setOnClickListener(v -> {
      for (EditText f : fields) if (f != null) f.setText("");
      for (android.widget.CheckBox c : checks) if (c != null) c.setChecked(false);
    });
    // Where each row's views start in the page (vst_render's rows then go onto its tabs).
    final int[] rowStarts = new int[ps.size()];
    // Run sections… (Sogni programs): above Variations; what it does is set once the Params' OK is made, below.
    final Runnable[] runPick = new Runnable[1];
    boolean runPlaced = false;
    for (int i = 0; i < ps.size(); i++) {
      final ProgramParams.Param p = ps.get(i);
      final int index = i;
      if (SogniSections.shown(name) && !runPlaced && p.token.equals("--variations")) {
        box.addView(runSectionsButton(activity, runPick));
        runPlaced = true;
      }
      // Avatar_Randomizer's Output tab, after its folders (for a while): Fix moves the avatar files written into a wrong folder.
      if (p.token.equals("--to_program") && "Avatar_Randomizer.java".equals(name) && i > 0) {
        android.widget.Button fix = new android.widget.Button(activity);
        fix.setText("Fix");
        fix.setAllCaps(false);
        fix.setTag("params-avatar-folder-fix");
        TextView fixAbout = new TextView(activity);
        fixAbout.setText(AvatarFolderFix.TITLE + " (texts written into a wrong \"document\" folder inside the allowed one before 1106)");
        fixAbout.setPadding(0, dp(activity, 8), 0, dp(activity, 2));
        fix.setOnClickListener(v -> {
          java.util.List<String> dirs = new java.util.ArrayList<String>();
          for (int j = 0; j < ps.size(); j++) if (ps.get(j).token.equals("--outdir") || ps.get(j).token.equals("--image_outdir")) dirs.add(values[j]);
          fix.setEnabled(false);
          fix.setText("Fixing\u2026");
          android.widget.Toast.makeText(activity, "Fix: looking for the misplaced avatar files\u2026", android.widget.Toast.LENGTH_SHORT).show();
          new Thread(() -> {
            String said;
            try {
              said = AvatarFolderFix.fix(activity, dirs.toArray(new String[0]));
            } catch (Throwable ex) {
              said = "Fix failed: " + ex;
            }
            final String shownSaid = said;
            activity.runOnUiThread(() -> {
              fix.setEnabled(true);
              fix.setText("Fix");
              lastFixSaid = shownSaid;
              new AlertDialog.Builder(activity).setTitle("Fix").setMessage(shownSaid).setPositiveButton("OK", null).show();
            });
          }, "pulsekit-avatar-fix").start();
        });
        box.addView(fixAbout);
        LinearLayout fixRow = new LinearLayout(activity);
        fixRow.setOrientation(LinearLayout.HORIZONTAL);
        fixRow.addView(fix);
        box.addView(fixRow);
      }
      rowStarts[i] = box.getChildCount();
      if (p.action != null && activity instanceof MainActivity) {
        // A button, not a value (SogniChat's Document ready settings).
        TextView about = new TextView(activity);
        about.setText(p.label);
        about.setPadding(0, dp(activity, 8), 0, dp(activity, 2));
        box.addView(about);
        android.widget.Button act = new android.widget.Button(activity);
        act.setText(p.action);
        act.setAllCaps(false);
        act.setTag("params-action:" + p.token);
        if (p.token.equals(TextReady.DOC_READY_ROW)) act.setOnClickListener(v -> TextOffer.settings((MainActivity) activity, name));
        LinearLayout actRow = new LinearLayout(activity);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        actRow.addView(act);
        box.addView(actRow);
        continue;
      }
      if (p.flag && !p.takesValue) {
        android.widget.CheckBox check = new android.widget.CheckBox(activity);
        check.setText(p.label + "  " + p.token);
        check.setTag("params-check:" + p.token);
        check.setChecked(DrumMidiArgs.on(values[i]));
        check.setPadding(0, dp(activity, 4), 0, dp(activity, 4));
        checks[i] = check;
        // SogniChat's Autosend image: Configure after it (the program and the prompt its pictures go on with).
        if ((p.token.equals(AutoRender.AUTOSEND_IMAGE) || p.token.equals(AutoRender.AUTOSEND2) || p.token.equals(AnswerParts.RANDOM_AVATAR)) && activity instanceof MainActivity) {
          LinearLayout row = new LinearLayout(activity);
          row.setOrientation(LinearLayout.VERTICAL);
          row.addView(check);
          android.widget.Button conf = new android.widget.Button(activity);
          conf.setText("Configure");
          final boolean random = p.token.equals(AnswerParts.RANDOM_AVATAR), second = p.token.equals(AutoRender.AUTOSEND2);
          conf.setTag(random ? "params-random-configure" : second ? "params-autosend2-configure" : "params-autosend-configure");
          conf.setAllCaps(false);
          // (Avatar_Randomizer's own autosend settings, not SogniChat's.)
          final boolean randomizer = "Avatar_Randomizer.java".equals(name);
          conf.setOnClickListener(v -> {
            if (random) LogsScreen.configureRandom((MainActivity) activity);
            else if (second) {
              if (randomizer) PictureOffer.configureRandomSend2((MainActivity) activity);
              else PictureOffer.configureChatSend2((MainActivity) activity);
            } else if (randomizer) PictureOffer.configureRandomSend((MainActivity) activity);
            else PictureOffer.configureChatSend((MainActivity) activity);
          });
          row.addView(conf, new LinearLayout.LayoutParams(-2, -2));
          box.addView(row);
          continue;
        }
        if (p.more != null) {
          // The checkbox and its Word list button (a popup with the list, Close).
          LinearLayout row = new LinearLayout(activity);
          row.setOrientation(LinearLayout.VERTICAL);
          row.addView(check);
          android.widget.Button more = new android.widget.Button(activity);
          more.setText(TextReady.WORD_LIST);
          more.setTag("params-more:" + p.token);
          more.setAllCaps(false);
          final String title = p.moreTitle, text = p.more;
          // Auto-exclude's Word list: editable (add, delete, Save, Save as); other lists shown as they are.
          if (p.token.equals(TextReady.AUTO_EXCLUDE) && activity instanceof MainActivity) more.setOnClickListener(v -> wordListEditor((MainActivity) activity));
          else more.setOnClickListener(v -> moreShown = new android.app.AlertDialog.Builder(activity).setTitle(title).setMessage(text).setPositiveButton("Close", null).show());
          LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
          row.addView(more, lp);
          box.addView(row);
          continue;
        }
        box.addView(check);
        continue;
      }
      TextView label = new TextView(activity);
      label.setText(p.flag ? p.label + "  " + p.token : p.label + (p.optional ? "  (optional)" : ""));
      label.setPadding(0, dp(activity, 8), 0, dp(activity, 2));
      if (ParamsClip.has(name, p)) {
        // The prompt's and the LoRAs' Copy, Paste and Send to another Sogni program, after the label.
        LinearLayout withClip = new LinearLayout(activity);
        withClip.setOrientation(LinearLayout.HORIZONTAL);
        withClip.setGravity(android.view.Gravity.CENTER_VERTICAL);
        // (The prompt's row a little lower: off the tabs.)
        if (p.token.equals("--prompt")) withClip.setPadding(0, dp(activity, 10), 0, 0);
        withClip.addView(label);
        for (View b : clipButtons(activity, name, p.token, () -> fields[index])) withClip.addView(b);
        // The prompt's ★ (a favourite section) and G (a section in a group): the entries as they are now.
        if (p.token.equals("--prompt")) for (View b : markButtons(activity, SogniSections.app(name), ps, fields)) withClip.addView(b);
        // SC: Section Collection (the program's sections in groups).
        if (p.token.equals("--prompt") && SogniSections.shown(name)) {
          android.widget.Button sc = clipButton(activity, SectionCollection.BUTTON, "params-collection");
          sc.setContentDescription(SectionCollection.BUTTON_TIP);
          // (The LoRAs row as it is now: Add new section lists it first.)
          sc.setOnClickListener(v -> {
            String loras = "";
            for (int k = 0; k < ps.size(); k++) if (ps.get(k).token.equals("--loras") && fields[k] != null) loras = ProgramParams.oneLine(fields[k].getText().toString());
            SectionCollectionScreen.show(activity, SogniSections.app(name), loras, ps, null);
          });
          withClip.addView(sc);
        }
        // 💾: the prompt as it is now saved as a text file (a place picked).
        if (p.token.equals("--prompt") && activity instanceof MainActivity) {
          android.widget.Button disk = clipButton(activity, "\uD83D\uDCBE", "params-save-prompt");
          disk.setContentDescription("Save the prompt as a text file");
          disk.setOnClickListener(v -> SaveText.save((MainActivity) activity, SogniSections.app(name) + "-prompt.txt", fields[index] == null ? "" : fields[index].getText().toString()));
          withClip.addView(disk);
        }
        box.addView(withClip);
      } else {
        box.addView(label);
      }
      if (p.output && !p.optional) {
        TextView auto = new TextView(activity);
        auto.setText("Named by PyJav from the input file");
        auto.setTextSize(12);
        box.addView(auto);
        continue;
      }
      if (p.dir && p.typed) {
        // A folder as a path to write on (vst_render's --zip_outdir): Browse puts the picked folder in
        // the field; % codes and the like can then be added to it.
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final android.widget.EditText path = new android.widget.EditText(activity);
        path.setTag("params-dir-text:" + p.token);
        path.setSingleLine(true);
        path.setHint(p.hint);
        path.setText(values[i]);
        // A long path: a tap puts the cursor at its end (where codes are added), the end shown.
        endOnTap(path);
        path.addTextChangedListener(new android.text.TextWatcher() {
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

          public void onTextChanged(CharSequence s, int a, int b, int c) {}

          public void afterTextChanged(android.text.Editable s) {
            values[index] = s.toString().trim();
          }
        });
        android.widget.Button browse = new android.widget.Button(activity);
        browse.setText("Browse");
        browse.setTag("params-dir:" + p.token);
        browse.setOnClickListener(v -> {
          pendingPrompt = null;
          pendingValues = values;
          pendingIndex = index;
          pendingLabel = path;
          pendingOpensMedia = false;
          if (activity instanceof MainActivity) browseFolder((MainActivity) activity);
        });
        android.widget.Button clear = new android.widget.Button(activity);
        clear.setText("Clear");
        clear.setTag("params-clear:" + p.token);
        clear.setOnClickListener(v -> path.setText(""));
        row.addView(browse);
        row.addView(clear);
        useBox(activity, p, i, row, path, uses, off);
        spaced(activity, row);
        box.addView(row);
        box.addView(path);
        continue;
      }
      if (p.dir) {
        // A folder (MediaBrowser's directory): Browse picks it with the system's picker and opens the Media browser on it.
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        android.widget.Button browse = new android.widget.Button(activity);
        browse.setText("Browse");
        browse.setTag("params-dir:" + p.token);
        // Empty: the folder the Media browser last opened.
        // (A folder switch, as Midi2HydroPattern's --dir, stays empty until one is picked.)
        if (values[i].length() == 0 && !p.flag && activity instanceof MainActivity) {
          MediaBrowser.load((MainActivity) activity);
          values[i] = MediaDir.lastRoot;
        }
        final TextView chosen = new TextView(activity);
        chosen.setTag("params-chosen:" + p.token);
        chosen.setPadding(dp(activity, 8), 0, 0, 0);
        chosen.setText(MediaDir.label(values[i]));
        browse.setOnClickListener(v -> {
          pendingPrompt = null;
          pendingValues = values;
          pendingIndex = index;
          pendingLabel = chosen;
          pendingOpensMedia = !p.flag;
          if (activity instanceof MainActivity) browseFolder((MainActivity) activity);
        });
        row.addView(browse);
        // Download: Android lets no app pick it with Browse; the Media browser reads it through Android's own list.
        if (!p.flag && activity instanceof MainActivity) {
          android.widget.Button download = new android.widget.Button(activity);
          download.setText("Download");
          download.setTag("params-download:" + p.token);
          download.setOnClickListener(v -> {
            values[index] = MediaBrowser.DOWNLOADS;
            chosen.setText(MediaDir.label(values[index]));
            MediaBrowser.open((MainActivity) activity, MediaBrowser.DOWNLOADS);
          });
          row.addView(download);
        }
        if (p.pls) row.addView(playlistButton(activity, p, values, index, chosen));
        if (p.flag) {
          // Clear: a folder switch (CutWav's and SplitWav's --dir) goes back to unset, so one file is processed.
          android.widget.Button clear = new android.widget.Button(activity);
          clear.setText("Clear");
          clear.setTag("params-clear:" + p.token);
          clear.setOnClickListener(v -> {
            values[index] = "";
            chosen.setText(MediaDir.label(values[index]));
          });
          row.addView(clear);
        }
        // Input folder: its files counted (Files: 300, unprocessed: 80), off the screen's thread; again after Reset and Clear.
        final TextView counts = p.token.equals("--input_dir") ? new TextView(activity) : null;
        // (Counted as the run takes them: Include subfolders and the Strict duplicate rule as ticked now.)
        final Runnable recount = counts == null ? null : () -> {
          boolean deep = false, strict = false;
          for (int k = 0; k < ps.size(); k++) {
            String tk = ps.get(k).token;
            boolean on = checks[k] != null ? checks[k].isChecked() : DrumMidiArgs.on(values[k]);
            if (tk.equals("--subfolders")) deep = on;
            if (tk.equals(ChatFolder.STRICT)) strict = on;
          }
          // (The row switched off: no folder used, nothing counted: counting a big folder for nothing took memory and time.)
          if (checks[index] != null && !checks[index].isChecked()) {
            counts.setText("");
            return;
          }
          countFiles(activity, name, values[index], counts, deep, strict);
        };
        if (counts != null) {
          counts.setTag("params-dir-counts:" + p.token);
          counts.setTextSize(12);
          counts.setPadding(dp(activity, 12), 0, 0, dp(activity, 4));
          recount.run();
          // A new folder chosen (Browse, Clear): counted again.
          chosen.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence t, int a, int b, int c) {}
            public void onTextChanged(CharSequence t, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) {
              recount.run();
            }
          });
        }
        // Reset processed (Input folder): its files all unprocessed again, so Skip already processed runs them once more.
        if (p.token.equals("--input_dir")) {
          android.widget.Button reset = new android.widget.Button(activity);
          reset.setText("Reset processed");
          reset.setTag("params-reset-done:" + p.token);
          reset.setAllCaps(false);
          reset.setOnClickListener(v -> {
            final String key = values[index];
            if (key == null || key.isEmpty()) {
              resetSaid = "Reset processed: no input folder chosen";
              android.widget.Toast.makeText(activity, resetSaid, 0).show();
              return;
            }
            int n = ChatFolder.done(key).size();
            resetAsk = new android.app.AlertDialog.Builder(activity).setTitle("Reset processed")
                .setMessage(n == 0 ? "No file of " + MediaDir.label(key) + " is marked processed." : "Mark the " + n + (n == 1 ? " processed file" : " processed files") + " of " + MediaDir.label(key) + " unprocessed? Skip already processed then runs them again.")
                .setPositiveButton(n == 0 ? "OK" : "Reset", (d, w) -> {
                  if (n == 0) return;
                  int gone = ChatFolder.clearDone(key);
                  resetSaid = "Reset processed: " + gone + (gone == 1 ? " file" : " files") + " of " + MediaDir.label(key) + " unprocessed again";
                  android.widget.Toast.makeText(activity, resetSaid, 0).show();
                  recount.run();
                })
                .setNegativeButton(n == 0 ? null : "Cancel", null).show();
          });
          row.addView(reset);
        }
        useBox(activity, p, i, row, chosen, uses, off);
        spaced(activity, row);
        box.addView(row);
        box.addView(nameLine(activity, chosen));
        if (counts != null) box.addView(counts);
        continue;
      }
      if (p.isFile()) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        android.widget.Button pick = new android.widget.Button(activity);
        pick.setText("any".equals(p.ext) ? "Choose file" : "Choose ." + p.ext);
        pick.setTag("params-file:" + p.token);
        final TextView chosen = new TextView(activity);
        chosen.setTag("params-chosen:" + p.token);
        chosen.setPadding(dp(activity, 8), 0, 0, 0);
        chosen.setText(fileLabel(values[i]));
        shownLabels[i] = chosen;
        // Each row's Choose file opens where its own last file was (Reference image 1 and 2 apart).
        final String rowKey = p.token;
        if (ProgramParams.previewsPicture(p)) pictureRows.add(rowKey);
        else pictureRows.remove(rowKey);
        pick.setOnClickListener(v -> pickFile(activity, values, index, chosen, rowKey));
        row.addView(pick);
        if (p.refs) {
          // A picture can also come from the prompt library's reference files; greyed when it has none.
          android.widget.Button db = new android.widget.Button(activity);
          db.setText("Browse DB");
          db.setTag("params-db:" + p.token);
          // An audio row (DrumMidi's input) lists only sound files, a MIDI row (CompareHits) only MIDI files.
          // DrumMidi's input also lists MIDI files: one is played with the kit to a WAV for it.
          final boolean midiAsAudio = p.midiAsAudio;
          final String only = midiAsAudio ? RefBrowser.SOUNDS_OR_MIDIS
              : p.join || p.video || "mp4".equals(p.ext) ? RefBrowser.VIDEOS
              : ProgramParams.isAudio(p) ? RefBrowser.SOUNDS : "mid".equals(p.ext) ? RefBrowser.MIDIS : null;
          db.setEnabled(!RefBrowser.allFiles(activity, only).isEmpty());
          db.setOnClickListener(v -> {
            if (midiAsAudio) RefBrowser.browse(activity, only, (picked, file) -> RefBrowser.useAsAudio(activity, picked, file, values, index, chosen));
            else RefBrowser.browse(activity, values, index, chosen, only);
          });
          row.addView(db);
        }
        if (p.pls) row.addView(playlistButton(activity, p, values, index, chosen));
        if (p.newChat) {
          // SogniChat: New chat leaves the saved chat out, so the next run starts afresh.
          android.widget.Button fresh = new android.widget.Button(activity);
          fresh.setText("New chat");
          fresh.setTag("params-newchat:" + p.token);
          fresh.setOnClickListener(v -> {
            values[index] = "";
            chosen.setText(fileLabel(""));
          });
          row.addView(fresh);
        } else {
          // Clear: a file picked by mistake leaves the row (a second reference image, say).
          android.widget.Button clear = new android.widget.Button(activity);
          clear.setText("Clear");
          clear.setTag("params-clear:" + p.token);
          clear.setOnClickListener(v -> {
            values[index] = "";
            chosen.setText(fileLabel(""));
          });
          row.addView(clear);
        }
        if (p.join) {
          // SogniVideo's Join with this video: the file buttons work only when it is ticked; unticked
          // leaves the video out. PyJav unticks it after every run.
          final android.widget.CheckBox join = new android.widget.CheckBox(activity);
          join.setText("Join with this video");
          join.setTag("params-join:" + p.token);
          join.setChecked(values[i].length() > 0);
          final java.util.List<android.view.View> buttons = new java.util.ArrayList<android.view.View>();
          for (int c = 0; c < row.getChildCount(); c++) if (row.getChildAt(c) instanceof android.widget.Button) buttons.add(row.getChildAt(c));
          final boolean[] dbAny = new boolean[buttons.size()];
          for (int c = 0; c < buttons.size(); c++) dbAny[c] = buttons.get(c).isEnabled();
          final Runnable paint = () -> {
            for (int c = 0; c < buttons.size(); c++) {
              buttons.get(c).setEnabled(join.isChecked() && dbAny[c]);
              buttons.get(c).setAlpha(join.isChecked() ? 1f : 0.4f);
            }
          };
          join.setOnCheckedChangeListener((b, on) -> {
            if (!on) {
              values[index] = "";
              chosen.setText(fileLabel(""));
            }
            paint.run();
          });
          paint.run();
          // The label above the row is the checkbox here.
          box.removeView(label);
          box.addView(join);
        }
        useBox(activity, p, i, row, chosen, uses, off);
        box.addView(spaced(activity, row));
        box.addView(nameLine(activity, chosen));
        if (p.video) {
          // A video row: Recent lists the videos picked last (a first-frame thumbnail each).
          android.widget.Button recentV = new android.widget.Button(activity);
          recentV.setText(RecentRefs.RECENT);
          recentV.setTag("params-recent-video:" + p.token);
          recentV.setOnClickListener(v -> recentVideos(activity, values, index, chosen));
          LinearLayout vr = new LinearLayout(activity);
          vr.setOrientation(LinearLayout.HORIZONTAL);
          vr.addView(recentV);
          box.addView(vr);
        }
        if (ProgramParams.previewsPicture(p)) {
          // Preview: a thumbnail of the picked picture pops up; greyed while no picture is picked.
          final android.widget.Button preview = new android.widget.Button(activity);
          preview.setText("Preview");
          preview.setTag("params-preview:" + p.token);
          // Crop: the picture with the crop frame on; its long press has Use the crop in this row (upscale asked when needed).
          final android.widget.Button[] crop = new android.widget.Button[1];
          if (activity instanceof MainActivity) {
            crop[0] = new android.widget.Button(activity);
            crop[0].setText(CropBox.CROP_ROW);
            crop[0].setTag("params-crop:" + p.token);
            crop[0].setOnClickListener(v -> cropPicture((MainActivity) activity, values[index], (cropName, file) -> assign(activity, values, index, chosen, file.getAbsolutePath(), null)));
          }
          final Runnable paintPreview = () -> {
            boolean on = ProgramParams.isPicture(values[index]);
            preview.setEnabled(on);
            preview.setAlpha(on ? 1f : 0.4f);
            if (crop[0] != null) {
              crop[0].setEnabled(on);
              crop[0].setAlpha(on ? 1f : 0.4f);
            }
          };
          paintPreview.run();
          chosen.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence t, int a, int b, int c) {}
            public void onTextChanged(CharSequence t, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) { paintPreview.run(); }
          });
          // The preview has Upscale and Crop, and says when upscaling or cropping could be needed.
          preview.setOnClickListener(v -> previewPicture(activity, values[index], null,
              activity instanceof MainActivity ? () -> cropPicture((MainActivity) activity, values[index], (cropName, file) -> assign(activity, values, index, chosen, file.getAbsolutePath(), null)) : null));
          // Recent: the reference pictures used last as small thumbnails, beside Preview.
          android.widget.Button recent = new android.widget.Button(activity);
          recent.setText(RecentRefs.RECENT);
          recent.setTag("params-recent:" + p.token);
          recent.setOnClickListener(v -> recentRefs(activity, values, index, chosen));
          LinearLayout previewRow = new LinearLayout(activity);
          previewRow.setOrientation(LinearLayout.HORIZONTAL);
          previewRow.addView(preview);
          if (crop[0] != null) previewRow.addView(crop[0]);
          previewRow.addView(recent);
          box.addView(spaced(activity, previewRow), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        if ("mid".equals(p.ext) && activity instanceof MainActivity) {
          // DrumMidi's MIDI is kept with the file set it made (source.mid), not as a file to browse to.
          android.widget.Button fromSet = new android.widget.Button(activity);
          fromSet.setText("From file set");
          fromSet.setTag("params-fileset:" + p.token);
          fromSet.setOnClickListener(v -> pickFileSetMidi((MainActivity) activity, values, index, chosen));
          box.addView(fromSet, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        continue;
      }
      if (p.loraOff) {
        box.addView(loraOffRow(activity, p, ps, values, fields, i));
        continue;
      }
      if (p.token.equals(Chains.NAME) && activity instanceof MainActivity) {
        // The chains (A to Z) and New chain: Add new chain, its programs, and on Close it is picked here.
        box.addView(chainRow((MainActivity) activity, p, values[i], fields, i));
        continue;
      }
      if (p.dropdown && p.choices != null && p.choices.length > 0) {
        box.addView(dropdown(activity, p, values[i], fields, i));
        continue;
      }
      if (p.token.equals(BatchInput.TOKEN) && activity instanceof MainActivity) {
        // Batch log (SogniChat): Use, Pick (All batch logs or one); what is picked, and its texts counted (and those unprocessed).
        final int at = i;
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        final TextView chosen = new TextView(activity);
        chosen.setTag("params-chosen:" + p.token);
        chosen.setPadding(dp(activity, 8), 0, 0, 0);
        chosen.setText(BatchInput.label(values[i]));
        final TextView counts = new TextView(activity);
        counts.setTag("params-batch-counts:" + p.token);
        counts.setTextSize(12);
        counts.setPadding(dp(activity, 12), 0, 0, dp(activity, 4));
        final Runnable recount = () -> countBatch((MainActivity) activity, values[at], counts);
        android.widget.Button pick = new android.widget.Button(activity);
        pick.setText("Pick");
        pick.setAllCaps(false);
        pick.setTag("params-from-batch:" + p.token);
        pick.setOnClickListener(v -> fromBatchLog((MainActivity) activity, values, at, chosen, () -> {
          // (Picked: this row used, the Input folder not.)
          if (uses[at] != null) uses[at].setChecked(true);
          recount.run();
        }));
        row.addView(pick);
        // Reset processed: the picked texts unprocessed again (the next Runs sort them again).
        android.widget.Button reset = new android.widget.Button(activity);
        reset.setText("Reset processed");
        reset.setAllCaps(false);
        reset.setTag("params-reset-done:" + p.token);
        reset.setOnClickListener(v -> {
          final String sel = values[at];
          final java.io.File base = new java.io.File(activity.getFilesDir(), "sogni");
          if (sel == null || sel.trim().isEmpty()) {
            resetSaid = "Reset processed: no batch log picked";
            android.widget.Toast.makeText(activity, resetSaid, 0).show();
            return;
          }
          final int n = BatchInput.processed(base, sel);
          resetAsk = new android.app.AlertDialog.Builder(activity).setTitle("Reset processed").setMessage(BatchInput.resetAsk(base, sel))
              .setPositiveButton(n == 0 ? "OK" : "Reset", (d, w) -> {
                if (n == 0) return;
                int gone = BatchInput.reset(base, sel);
                resetSaid = "Reset processed: " + gone + (gone == 1 ? " text" : " texts") + " unprocessed again";
                android.widget.Toast.makeText(activity, resetSaid, 0).show();
                recount.run();
              })
              .setNegativeButton(n == 0 ? null : "Cancel", null).show();
        });
        row.addView(reset);
        useBox(activity, p, i, row, chosen, uses, off);
        spaced(activity, row);
        box.addView(row);
        box.addView(nameLine(activity, chosen));
        box.addView(counts);
        recount.run();
        continue;
      }
      EditText field = new EditText(activity);
      if (ProgramParams.longText(p)) {
        // A prompt or system text: wrapped over several lines, scrolling inside the field. The
        // dialog scrolls too, so a drag in the field is kept for the field while it can scroll.
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setSingleLine(false);
        field.setHorizontallyScrolling(false);
        field.setMinLines(2);
        field.setMaxLines(6);
        field.setVerticalScrollBarEnabled(true);
        // The field's own movement method scrolls it and keeps long-press selection (Select all,
        // Cut, Copy, Paste); a ScrollingMovementMethod would turn selection off.
        field.setLongClickable(true);
        field.setOnTouchListener((v, ev) -> {
          if (v.canScrollVertically(1) || v.canScrollVertically(-1)) v.getParent().requestDisallowInterceptTouchEvent(true);
          if ((ev.getAction() & android.view.MotionEvent.ACTION_MASK) == android.view.MotionEvent.ACTION_UP) v.getParent().requestDisallowInterceptTouchEvent(false);
          return false;
        });
      } else {
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT);
      }
      field.setHint(p.hint);
      field.setTag("params-field:" + p.token);
      field.setText(values[i]);
      fields[i] = field;
      if (p.checkList != null) {
        // A check list (Avatar_Randomizer's Config): a checkbox for each name; the row's value the ticked ones.
        box.addView(p.checkListWindow ? checkListWindowRow(activity, p, field) : checkListRow(activity, p, field));
        continue;
      }
      if (p.activityWindow) {
        box.addView(activitiesRow(activity, p, field));
        continue;
      }
      if (p.rolesWindow) {
        // Woman role's Config: its list (tick, Add, Edit, Delete); what is set shown under it.
        box.addView(rolesRow(activity, p, field));
        continue;
      }
      if (p.avoidWindow) {
        // Avoid list's Config: its window, a definition on each row; what is set shown under it.
        box.addView(avoidRow(activity, p, field));
        continue;
      }
      if (p.filmWindow) {
        // Film script's Config…: its window (Role, Length, a note); what is set shown under it.
        box.addView(filmRow(activity, p, field));
        continue;
      }
      if (p.postureWindow) {
        // Posture (Avatar_Randomizer): Posture… opens the list; what is set shown under it.
        box.addView(postureRow(activity, p, field));
        continue;
      }
      if (p.customActionWindow) {
        // Custom actions (Avatar_Randomizer): Config opens their window; what is set shown under it.
        box.addView(customActionRow(activity, p, field));
        continue;
      }
      if (p.textWindow) {
        // A long text in its own window (Avatar_Randomizer's Additional text): the button and the text's start.
        box.addView(textWindowRow(activity, p, field));
        continue;
      }
      if (p.pickGroups) {
        // Avatar_Randomizer's groups: typed, or ticked from the program's groups (Pick groups).
        box.addView(field);
        android.widget.Button pick = new android.widget.Button(activity);
        pick.setText(PICK_GROUPS);
        pick.setAllCaps(false);
        pick.setTag("params-pick-groups:" + p.token);
        final EditText target = field;
        pick.setOnClickListener(v -> {
          String from = "SogniPadd";
          for (int k = 0; k < ps.size(); k++) if (ps.get(k).token.equals("--from_program") && fields[k] != null && !fields[k].getText().toString().trim().isEmpty()) from = fields[k].getText().toString().trim();
          pickGroups(activity, from, target);
        });
        LinearLayout pickRow = new LinearLayout(activity);
        pickRow.setOrientation(LinearLayout.HORIZONTAL);
        pickRow.addView(pick);
        box.addView(spaced(activity, pickRow));
        continue;
      }
      if (p.importList) {
        // A list row with Import (vst_render's Kits left out): a text file's lines into it.
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(field, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        android.widget.Button load = new android.widget.Button(activity);
        load.setText("Import");
        load.setTag("params-import:" + p.token);
        final EditText target = field;
        load.setOnClickListener(v -> pickPromptFile(activity, target));
        row.addView(load);
        box.addView(row);
        continue;
      }
      if (ProgramParams.stylesFromFile(p)) {
        // SogniMusic's styles list from a text file: Select file or Browse DB (one style a line, or with | or , between).
        box.addView(field);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final EditText target = field;
        android.widget.Button select = new android.widget.Button(activity);
        select.setText("Select file");
        select.setTag("params-styles-file:" + p.token);
        select.setOnClickListener(v -> pickPromptFile(activity, target));
        row.addView(select);
        android.widget.Button db = new android.widget.Button(activity);
        db.setText("Browse DB");
        db.setTag("params-styles-db:" + p.token);
        db.setEnabled(!RefBrowser.allFiles(activity, RefBrowser.TEXTS).isEmpty());
        db.setOnClickListener(v -> {
          DbFilter.current = "T";
          RefBrowser.browse(activity, RefBrowser.TEXTS, (picked, file) -> promptFrom(activity, target, file));
        });
        row.addView(db);
        box.addView(spaced(activity, row));
        continue;
      }
      if (InputGroup.TOKEN.equals(p.token)) {
        // Input group: typed, or picked from the program's groups (Browse groups).
        box.addView(field);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final EditText target = field;
        android.widget.Button groups = new android.widget.Button(activity);
        groups.setText(InputGroup.BROWSE);
        groups.setTag("params-input-group:" + p.token);
        final String forApp = SogniSections.app(name);
        groups.setOnClickListener(v -> {
          try {
            final java.util.List<String> picks = SectionCollection.groupPicks(PromptVault.open(activity.getFilesDir()), forApp);
            lastGroups = new AlertDialog.Builder(activity).setTitle(forApp + ": " + SectionCollection.GROUP).setItems(picks.toArray(new String[0]), (d, w) -> target.setText(picks.get(w)))
                .setNegativeButton("Cancel", null).show();
          } catch (Exception ex) {
            android.widget.Toast.makeText(activity, "Could not read the groups: " + ex.getMessage(), 1).show();
          }
        });
        row.addView(groups);
        box.addView(spaced(activity, row));
        continue;
      }
      if (Chain.batchTextRow(p)) {
        // Batch prompt's text: typed, or from a text file (Select file) or a saved section (Browse sections).
        box.addView(field);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final EditText target = field;
        android.widget.Button select = new android.widget.Button(activity);
        select.setText("Select file");
        select.setTag("params-batch-file:" + p.token);
        select.setOnClickListener(v -> pickPromptFile(activity, target));
        row.addView(select);
        android.widget.Button secs = new android.widget.Button(activity);
        secs.setText(Chain.BROWSE_SECTIONS);
        secs.setTag("params-batch-sections:" + p.token);
        secs.setOnClickListener(v -> {
          if (activity instanceof MainActivity) TextOffer.pickSection((MainActivity) activity, target);
        });
        row.addView(secs);
        box.addView(spaced(activity, row));
        continue;
      }
      if (ProgramParams.promptFromFile(p)) {
        // The prompt from a text file (an Answer Prompt 1.txt made by Extract prompt): Select file or Browse DB.
        box.addView(field);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final EditText target = field;
        android.widget.Button select = new android.widget.Button(activity);
        select.setText("Select file");
        select.setTag("params-prompt-file:" + p.token);
        select.setOnClickListener(v -> pickPromptFile(activity, target));
        row.addView(select);
        android.widget.Button db = new android.widget.Button(activity);
        db.setText("Browse DB");
        db.setTag("params-prompt-db:" + p.token);
        db.setEnabled(!RefBrowser.allFiles(activity, RefBrowser.TEXTS).isEmpty());
        db.setOnClickListener(v -> {
          // A prompt is a text file: Browse DB starts on T.
          DbFilter.current = "T";
          RefBrowser.browse(activity, RefBrowser.TEXTS, (picked, file) -> promptFrom(activity, target, file));
        });
        row.addView(db);
        // Browse prompts: a prompt from the prompt library, by category.
        android.widget.Button prompts = new android.widget.Button(activity);
        prompts.setText("Browse prompts");
        prompts.setTag("params-prompt-browse:" + p.token);
        prompts.setOnClickListener(v -> PromptBrowser.show(activity, (title, text) -> {
          target.setText(text);
          target.setSelection(0);
        }));
        row.addView(prompts);
        box.addView(spaced(activity, row));
        // Recent prompts: the six used last with this program, one picked into the field.
        android.widget.Button recent = new android.widget.Button(activity);
        recent.setText(PromptHistory.RECENT + " \u25be");
        recent.setTag("params-prompt-recent:" + p.token);
        recent.setOnClickListener(v -> {
          final java.util.List<String> got = PromptHistory.recent(activity.getFilesDir(), name);
          if (got.isEmpty()) {
            android.widget.Toast.makeText(activity, "No prompts run with " + name + " yet", android.widget.Toast.LENGTH_SHORT).show();
            return;
          }
          String[] rows = new String[got.size()];
          for (int k = 0; k < rows.length; k++) rows[k] = PromptHistory.label(got.get(k));
          lastRecent = new AlertDialog.Builder(activity).setTitle(PromptHistory.RECENT + " \u00b7 " + name).setItems(rows, (d, w) -> {
            target.setText(got.get(w));
            target.setSelection(0);
          }).setNegativeButton("Cancel", null).show();
        });
        if (SogniSections.shown(name)) {
          // Browse sections: the program's saved Params (Save at the bottom), one picked into the rows.
          LinearLayout more = new LinearLayout(activity);
          more.setOrientation(LinearLayout.HORIZONTAL);
          more.addView(recent);
          android.widget.Button sections = new android.widget.Button(activity);
          sections.setText(SogniSections.BROWSE);
          sections.setTag("params-sections:" + p.token);
          sections.setOnClickListener(v -> browseSections(activity, SogniSections.app(name), ps, fields));
          more.addView(sections);
          box.addView(spaced(activity, more));
        } else {
          box.addView(recent);
        }
        continue;
      }
      if (p.choices != null && p.choices.length > 0) {
        // A list to pick from (SogniMusic's --genre: Pulsekit's style database); typing still works.
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(field, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        android.widget.Button choose = new android.widget.Button(activity);
        choose.setText("Choose");
        choose.setTag("params-choose:" + p.token);
        final EditText target = field;
        choose.setOnClickListener(v -> SearchList.show(activity, p.label, p.choices, -1, -1, null, at -> target.setText(p.choiceValue(at))));
        row.addView(choose);
        // Clear: shown while something is chosen or typed (SogniMusic's --workflow back to a new run).
        final android.widget.Button clearChoice = new android.widget.Button(activity);
        clearChoice.setText("Clear");
        clearChoice.setTag("params-clear:" + p.token);
        clearChoice.setOnClickListener(v -> target.setText(""));
        clearChoice.setVisibility(field.getText().length() > 0 ? android.view.View.VISIBLE : android.view.View.GONE);
        field.addTextChangedListener(new android.text.TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

          @Override
          public void onTextChanged(CharSequence s, int a, int b, int c) {}

          @Override
          public void afterTextChanged(android.text.Editable s) {
            clearChoice.setVisibility(s.length() > 0 ? android.view.View.VISIBLE : android.view.View.GONE);
          }
        });
        row.addView(clearChoice);
        box.addView(row);
        if (p.modelNote) {
          // SogniChat: image analyze mode (a DeepSeek vision model) or tools mode, as the model is picked.
          final TextView modeNote = new TextView(activity);
          modeNote.setTag("params-note:" + p.token);
          modeNote.setTextSize(12);
          modeNote.setPadding(dp(activity, 4), 0, 0, dp(activity, 6));
          modeNote.setText(ProgramParams.chatModelNote(field.getText().toString()));
          field.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void afterTextChanged(android.text.Editable s) {
              modeNote.setText(ProgramParams.chatModelNote(s.toString()));
            }
          });
          box.addView(modeNote);
        }
        continue;
      }
      box.addView(field);
    }
    // Input folder and Batch log: one of them used (ticking one unticks the other).
    {
      int dirAt = -1, batchAt = -1;
      for (int k = 0; k < ps.size(); k++) {
        if (ps.get(k).token.equals("--input_dir")) dirAt = k;
        if (ps.get(k).token.equals(BatchInput.TOKEN)) batchAt = k;
      }
      if (dirAt >= 0 && batchAt >= 0 && uses[dirAt] != null && uses[batchAt] != null) {
        final android.widget.CheckBox dirUse = uses[dirAt], batchUse = uses[batchAt];
        final android.widget.CompoundButton.OnCheckedChangeListener dirDim = usesListener(dirUse), batchDim = usesListener(batchUse);
        // (Both ticked when the row came: the Batch log only when one is picked.)
        if (dirUse.isChecked() && batchUse.isChecked()) {
          if (values[batchAt] == null || values[batchAt].isEmpty()) batchUse.setChecked(false);
          else dirUse.setChecked(false);
          if (batchDim != null) batchDim.onCheckedChanged(batchUse, batchUse.isChecked());
          if (dirDim != null) dirDim.onCheckedChanged(dirUse, dirUse.isChecked());
        }
        dirUse.setOnCheckedChangeListener((b, on) -> {
          if (dirDim != null) dirDim.onCheckedChanged(b, on);
          if (on && batchUse.isChecked()) batchUse.setChecked(false);
        });
        batchUse.setOnCheckedChangeListener((b, on) -> {
          if (batchDim != null) batchDim.onCheckedChanged(b, on);
          if (on && dirUse.isChecked()) dirUse.setChecked(false);
        });
      }
    }
    // Rows shown only when other rows are so (vst_render's Model A's number of kits when Model A is "the first N kits").
    final java.util.function.IntFunction<String> valueOf = j -> checks[j] != null ? (checks[j].isChecked() ? "on" : "") : fields[j] != null ? fields[j].getText().toString() : "";
    final java.util.Map<android.view.View, ProgramParams.Param> conds = new java.util.HashMap<android.view.View, ProgramParams.Param>();
    for (int i = 0; i < ps.size(); i++) {
      if (ps.get(i).showWhen == null) continue;
      int end = i + 1 < ps.size() ? rowStarts[i + 1] : box.getChildCount();
      for (int k = rowStarts[i]; k < end; k++) conds.put(box.getChildAt(k), ps.get(i));
    }
    rowShown = v -> {
      ProgramParams.Param c = conds.get(v);
      return c == null || ProgramParams.shown(c, ps, valueOf);
    };
    refreshRows = () -> {
      for (java.util.Map.Entry<android.view.View, ProgramParams.Param> e : conds.entrySet()) {
        boolean tabOk = tabOf.get(e.getKey()) == null || tabOf.get(e.getKey()).equals(paramsTab);
        e.getKey().setVisibility(tabOk && ProgramParams.shown(e.getValue(), ps, valueOf) ? android.view.View.VISIBLE : android.view.View.GONE);
      }
    };
    tabOf.clear();
    onTabs(activity, box, rowStarts, ps, values, uses);
    if (!conds.isEmpty()) {
      android.text.TextWatcher again = new android.text.TextWatcher() {
        @Override
        public void beforeTextChanged(CharSequence t, int a, int b, int c) {}

        @Override
        public void onTextChanged(CharSequence t, int a, int b, int c) {}

        @Override
        public void afterTextChanged(android.text.Editable t) {
          refreshRows.run();
        }
      };
      for (EditText f : fields) if (f != null) f.addTextChangedListener(again);
      for (int i = 0; i < checks.length; i++) if (checks[i] != null && ps.get(i).clears == null) checks[i].setOnCheckedChangeListener((b, on) -> refreshRows.run());
      refreshRows.run();
    }
    // Opened by Process as a reference: Back closes these Params unsaved and picks the program again
    // (there until used or another program is loaded; the program page has it too).
    final Runnable goBack = name.equals(backFor) ? back : null;
    final AlertDialog[] self = new AlertDialog[1];
    if (goBack != null) {
      android.widget.Button backButton = new android.widget.Button(activity);
      backButton.setText(BACK);
      backButton.setTag("params-back");
      backButton.setAllCaps(false);
      backButton.setOnClickListener(v -> {
        if (self[0] != null) self[0].dismiss();
        runBack(activity);
      });
      box.addView(backButton, 0);
    }
    if (ProgramParams.hasSuggested(ps)) box.addView(note);
    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    rlp.topMargin = dp(activity, 10);
    box.addView(resets, rlp);
    ScrollView scroll = new ScrollView(activity);
    scroll.addView(box);
    // The tabs above the rows, not among them: in view however far down the page is scrolled.
    android.view.View content = scroll;
    android.view.View tabStrip = box.findViewWithTag("params-tabs");
    if (tabStrip != null && tabStrip.getParent() == box) {
      box.removeView(tabStrip);
      LinearLayout outer = new LinearLayout(activity);
      outer.setOrientation(LinearLayout.VERTICAL);
      tabStrip.setPadding(box.getPaddingLeft(), dp(activity, 4), box.getPaddingRight(), dp(activity, 4));
      outer.addView(tabStrip, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
      outer.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
      content = outer;
    }
    // Resume: a batch of this program stopped or left unfinished (Batch files keeps it) gone on with from here.
    final BatchSave.Kept job = BatchQueue.current() == null ? BatchSave.jobOf(activity.getFilesDir(), name) : null;
    if (job != null && activity instanceof MainActivity && ((MainActivity) activity).pyJav != null) {
      LinearLayout outer = new LinearLayout(activity);
      outer.setOrientation(LinearLayout.VERTICAL);
      TextView resume = new TextView(activity);
      resume.setTag("params-resume");
      resume.setText("\u25b6 " + RESUME + " \u00b7 " + job.said() + " (" + job.state + " " + new java.text.SimpleDateFormat("d.M. HH:mm", java.util.Locale.ROOT).format(new java.util.Date(job.saved)) + ")");
      resume.setTextColor(0xFFFFFFFF);
      resume.setBackgroundColor(0xFF2E7D32);
      resume.setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 12), dp(activity, 8));
      resume.setOnClickListener(v -> {
        if (shown != null) shown.dismiss();
        ((MainActivity) activity).pyJav.pkResume(job);
      });
      // Discard: the kept batch let go for good (asked first), the bar gone.
      final LinearLayout bar = new LinearLayout(activity);
      bar.setOrientation(LinearLayout.HORIZONTAL);
      bar.addView(resume, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
      TextView discard = new TextView(activity);
      discard.setTag("params-resume-discard");
      discard.setText(RESUME_DISCARD);
      discard.setTextColor(0xFFFFFFFF);
      discard.setBackgroundColor(0xFF8E2E2E);
      discard.setGravity(android.view.Gravity.CENTER);
      discard.setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 12), dp(activity, 8));
      discard.setOnClickListener(v -> lastDiscardAsk = new AlertDialog.Builder(activity).setTitle(RESUME_DISCARD + "?")
          .setMessage("The kept batch (" + job.said() + ") is deleted: it is not offered to resume again.")
          .setPositiveButton(RESUME_DISCARD, (d, w) -> {
            BatchSave.remove(job);
            bar.setVisibility(View.GONE);
          })
          .setNegativeButton("Cancel", null).show());
      LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT);
      dl.leftMargin = dp(activity, 4);
      bar.addView(discard, dl);
      LinearLayout.LayoutParams top = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
      top.leftMargin = top.rightMargin = dp(activity, 12);
      top.topMargin = dp(activity, 6);
      outer.addView(bar, top);
      outer.addView(content, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
      content = outer;
    }
    // Answers kept when Pulsekit stopped while saving them (out of memory, closed by Android): saved again from here.
    final PendingAnswers.Kept pending = activity instanceof MainActivity && ((MainActivity) activity).pyJav != null ? PendingAnswers.read(activity.getFilesDir(), name) : null;
    if (pending != null) {
      LinearLayout outer = new LinearLayout(activity);
      outer.setOrientation(LinearLayout.VERTICAL);
      TextView again = new TextView(activity);
      again.setTag("params-save-again");
      again.setText("\u25b6 " + PendingAnswers.RESUME + " \u00b7 " + pending.said() + " (" + new java.text.SimpleDateFormat("d.M. HH:mm", java.util.Locale.ROOT).format(new java.util.Date(pending.saved)) + ")");
      again.setTextColor(0xFFFFFFFF);
      again.setBackgroundColor(0xFF2E7D32);
      again.setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 12), dp(activity, 8));
      again.setOnClickListener(v -> {
        if (shown != null) shown.dismiss();
        ((MainActivity) activity).pyJav.pkSaveAnswersAgain(pending);
      });
      LinearLayout.LayoutParams top = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
      top.leftMargin = top.rightMargin = dp(activity, 12);
      top.topMargin = dp(activity, 6);
      outer.addView(again, top);
      outer.addView(content, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
      content = outer;
    }
    shownFor = name;
    final android.content.DialogInterface.OnClickListener save = new android.content.DialogInterface.OnClickListener() {
      @Override
      public void onClick(android.content.DialogInterface dialog, int which) {
        for (int i = 0; i < fields.length; i++) {
          if (fields[i] != null) values[i] = fields[i].getText() == null ? "" : fields[i].getText().toString();
          // A several-line field is one argument: its lines joined.
          if (fields[i] != null && ProgramParams.longText(ps.get(i))) values[i] = ProgramParams.oneLine(values[i]);
          if (checks[i] != null) values[i] = checks[i].isChecked() ? "1" : "";
        }
        // The rows left out: kept beside the Params, not in them (a run takes the Params' switches).
        off.clear();
        for (int i = 0; i < uses.length; i++) if (uses[i] != null && !uses[i].isChecked()) off.add(ps.get(i).token);
        store(activity, name + ProgramParams.OFF_KEY, ProgramParams.build(ps, ProgramParams.onlyOff(ps, values, off)));
        System.arraycopy(ProgramParams.withoutOff(ps, values, off), 0, values, 0, values.length);
        String switches = ProgramParams.build(ps, values);
        // The Output name kept too: Select program starts the argument line from the usage (it was lost there).
        store(activity, name + ProgramParams.OUTPUT_KEY, ProgramParams.outputValue(ps, values));
        // The prompt kept among the program's six last (Recent prompts).
        for (int i = 0; i < ps.size(); i++) if (ProgramParams.promptFromFile(ps.get(i))) PromptHistory.add(activity.getFilesDir(), name, values[i]);
        activity.getSharedPreferences(PREFS, 0).edit().putString(name, switches).apply();
        boolean newInput = false;
        String input = null;
        for (int i = 0; i < ps.size(); i++) {
          ProgramParams.Param p = ps.get(i);
          if (p.flag || p.output) continue;
          // A folder is not PyJav's input file.
          input = p.dir ? null : values[i];
          newInput = !values[i].equals(before[i]);
          break;
        }
        String line = ProgramParams.line(ps, values, newInput ? "" : extra);
        try {
          // Only into the program it was opened for: another loaded since (ImageUpscaler from the
          // Media browser that Choose file opened) was given SogniPedit's --prompt.
          if (activity instanceof MainActivity && name.equals(((MainActivity) activity).pyName)) ((MainActivity) activity).pyJav.pkSetPyLine(line, newInput ? input : null);
        } catch (Throwable ignored) {
          /* the switches are still saved for the next run */
        }
      }
    };
    if (SogniSections.shown(name)) {
      // Run sections…: several sections (or a group) picked, the program run with each in turn; the Params close as with OK.
      runPick[0] = () -> pickRunSections(activity, SogniSections.app(name), picked -> {
        save.onClick(self[0], android.content.DialogInterface.BUTTON_POSITIVE);
        if (self[0] != null) self[0].dismiss();
        if (activity instanceof MainActivity && ((MainActivity) activity).pyJav != null) ((MainActivity) activity).pyJav.pkRunSections(name, ps, picked);
      });
      // (A program without Variations: at the end.)
      if (!runPlaced) box.addView(runSectionsButton(activity, runPick));
    }
    // Instrument sessions: ticking one unticks the others, unless Multi-instrument session is ticked.
    // (A folder row's Use box counts as its tick: Add to the AudioMixer and DrumMidi's folder untick each other.)
    for (int i = 0; i < checks.length; i++) {
      final android.widget.CheckBox tickBox = checks[i] != null ? checks[i] : uses[i];
      if (tickBox == null || ps.get(i).clears == null) continue;
      final int at = i;
      final android.widget.CompoundButton.OnCheckedChangeListener useOwn = checks[i] == null ? usesListener(tickBox) : null;
      tickBox.setOnCheckedChangeListener((b, on) -> {
        if (useOwn != null) useOwn.onCheckedChanged(b, on);
        if (!on) return;
        boolean[] now = new boolean[checks.length];
        for (int k = 0; k < checks.length; k++) now[k] = checks[k] != null ? checks[k].isChecked() : uses[k] != null && uses[k].isChecked();
        for (int k : ProgramParams.toClear(ps, at, now)) {
          if (checks[k] != null) checks[k].setChecked(false);
          else if (uses[k] != null) uses[k].setChecked(false);
        }
      });
    }
    AlertDialog.Builder built = new AlertDialog.Builder(activity)
        .setTitle("Parameters · " + name)
        .setView(content)
        .setNegativeButton("Cancel", null)
        .setPositiveButton("OK", save);
    // Save (bottom left): the text rows kept as one of the program's sections; the Params stay open.
    if (SogniSections.shown(name)) built.setNeutralButton(SogniSections.SAVE, null);
    shown = built
        // Back (or a tap outside) closes it as OK does, what was picked kept; Cancel leaves it all as it was.
        .setOnCancelListener(new android.content.DialogInterface.OnCancelListener() {
          @Override
          public void onCancel(android.content.DialogInterface dialog) {
            save.onClick(dialog, android.content.DialogInterface.BUTTON_POSITIVE);
          }
        })
        .show();
    self[0] = shown;
    // Wider than a dialog's usual width (the tabs' names fit their row): nearly the screen's width.
    if (shown.getWindow() != null) {
      // (Only wider: on a narrow screen the usual width is kept, so the buttons stay on one row.)
      android.util.DisplayMetrics dm = activity.getResources().getDisplayMetrics();
      if (dm.widthPixels / dm.density >= 380) shown.getWindow().setLayout(dm.widthPixels * 96 / 100, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
    }
    android.widget.Button saveSection = shown.getButton(AlertDialog.BUTTON_NEUTRAL);
    if (saveSection != null && SogniSections.shown(name)) {
      saveSection.setOnClickListener(v -> saveSection(activity, SogniSections.app(name), ps, fields));
      // Held: Save as (the section form), whatever section was loaded.
      saveSection.setOnLongClickListener(v -> {
        saveAs(activity, SogniSections.app(name), ps, fields);
        return true;
      });
    }
    // Export: in the window's buttons, between Save and Cancel (the rows Save keeps, written into a file picked).
    if (saveSection != null && SogniSections.shown(name) && saveSection.getParent() instanceof android.view.ViewGroup) {
      android.widget.Button export = new android.widget.Button(activity, null, android.R.attr.buttonBarButtonStyle);
      export.setText(ParamsClip.EXPORT);
      export.setTag("params-export-section");
      export.setOnClickListener(v -> exportSection(activity, SogniSections.app(name), ps, fields));
      android.view.ViewGroup bar = (android.view.ViewGroup) saveSection.getParent();
      bar.addView(export, bar.indexOfChild(saveSection) + 1);
    }
  }

  /** The tests: Export's file (else the system's save dialog), Paste's answer (true: replace), Send's program and answer. */
  static java.io.File exportTo;
  static Boolean pasteReplace;
  static String sendTo;
  static Boolean sendYes;
  static volatile String clipSaid = "";
  static AlertDialog lastClip;

  /** The input folder's files the program takes and how many are not processed yet ("Files: 300, unprocessed: 80"), counted off the screen's thread. */
  static void countFiles(final Activity activity, final String program, final String folder, final TextView into) {
    countFiles(activity, program, folder, into, false, false);
  }

  /** As above, as the run takes the files: `deep` its subfolders' too ("sub - name"), `strict` the copies ("name (1)") left out. */
  static void countFiles(final Activity activity, final String program, final String folder, final TextView into, final boolean deep, final boolean strict) {
    if (folder == null || folder.isEmpty()) {
      into.setText("");
      return;
    }
    into.setText("Counting the files\u2026");
    new Thread(() -> {
      String said;
      try {
        java.util.List<String> names = new java.util.ArrayList<String>();
        java.util.Map<String, Long> sizes = new java.util.HashMap<String, Long>();
        if (folder.startsWith("content://")) {
          android.net.Uri tree = android.net.Uri.parse(folder);
          java.util.List<String[]> kids = new java.util.ArrayList<String[]>();
          java.util.function.Predicate<String> takes = n -> "SogniChat.java".equals(program) ? ChatFolder.kind(n) : FolderRuns.kind(program, n);
          MidiFolder.listKids(activity, takes, tree, MidiFolder.startDoc(tree), "", deep, kids, 0);
          // (SogniChat's run names a subfolder's file "sub - name", and keeps its list by that name.)
          for (String[] k : kids) {
            String nm = "SogniChat.java".equals(program) ? k[1].replace("/", " - ") : k[1];
            names.add(nm);
            if (k.length > 2 && k[2] != null) sizes.put(nm, Long.valueOf(k[2]));
          }
        } else {
          java.io.File[] fs = new java.io.File(folder).listFiles();
          if (fs != null) for (java.io.File f : fs) if (f.isFile()) {
            names.add(f.getName());
            sizes.put(f.getName(), f.length());
          }
        }
        // Copies ("Image1 (1).png" beside "Image1.png"): the run leaves them out, so does the count.
        if (strict && "SogniChat.java".equals(program)) {
          java.util.Set<String> copies = new java.util.HashSet<String>(ChatFolder.copies(names, sizes));
          java.util.List<String> fewer = new java.util.ArrayList<String>();
          for (String n : names) if (!copies.contains(n)) fewer.add(n);
          names = fewer;
        }
        java.util.Set<String> done = ChatFolder.done(folder);
        int left = 0;
        for (String n : names) if (!done.contains(n) && !done.contains(n.replaceAll("^.*/", ""))) left++;
        said = "Files: " + names.size() + ", unprocessed: " + left;
      } catch (Throwable ex) {
        said = "Files: could not be counted (" + ex.getMessage() + ")";
      }
      final String line = said;
      activity.runOnUiThread(() -> {
        into.setText(line);
        countsSaid = line;
      });
    }, "pulsekit-count-files").start();
  }

  /** What the Input folder's count said last (the tests). */
  static volatile String countsSaid;
  /** Auto-exclude's Word list editor shown last (the tests). */
  static android.app.AlertDialog wordEditor;
  /** What the word list's Add said last (the tests). */
  static String wordAddSaid;
  static final String WORD_EDITS = "auto-exclude-edits.txt";

  static void loadWordEdits(Activity activity) {
    try {
      java.io.File f = new java.io.File(new java.io.File(activity.getFilesDir(), "sogni"), WORD_EDITS);
      TextReady.readEdits(f.isFile() ? new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8") : "");
    } catch (Exception ignored) {
      // the built-in list as it is
    }
  }

  static boolean saveWordEdits(Activity activity) {
    try {
      java.io.File dir = new java.io.File(activity.getFilesDir(), "sogni");
      dir.mkdirs();
      java.io.File f = new java.io.File(dir, WORD_EDITS);
      // The list as it was: a backup of its own (the newest ten kept), Restore brings one back.
      if (f.isFile() && f.length() > 0) {
        java.io.File backups = new java.io.File(dir, "auto-exclude-backups");
        backups.mkdirs();
        String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(new java.util.Date());
        java.nio.file.Files.copy(f.toPath(), new java.io.File(backups, "auto-exclude-" + stamp + ".txt").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        java.io.File[] all = backups.listFiles();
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

  /** The Word list's backups, the newest first. */
  static java.util.List<java.io.File> wordBackups(Activity activity) {
    java.io.File[] all = new java.io.File(new java.io.File(activity.getFilesDir(), "sogni"), "auto-exclude-backups").listFiles();
    java.util.List<java.io.File> out = new java.util.ArrayList<java.io.File>();
    if (all == null) return out;
    java.util.Arrays.sort(all);
    for (int k = all.length - 1; k >= 0; k--) out.add(all[k]);
    return out;
  }

  /**
   * Auto-exclude's Word list as an editor: a new word (or a conversion: ugly=beautiful; horrible= cuts the rest of the sentence;
   * horr* any letters) added at the top; each word On / Off (to test what it does), an added one Edit (a tap) and ✕; Save keeps
   * the edits (and a backup of the list before), Restore a backup, Save as writes the list to a file.
   */
  static void wordListEditor(final MainActivity app) {
    loadWordEdits(app);
    final java.util.List<String> added = new java.util.ArrayList<String>(TextReady.ADDED_WORDS);
    final java.util.List<String> off = new java.util.ArrayList<String>(TextReady.OFF_WORDS);
    final java.util.List<String> deleted = new java.util.ArrayList<String>(TextReady.DELETED_WORDS);
    final java.util.List<String> removed = new java.util.ArrayList<String>(TextReady.REMOVED_WORDS);
    LinearLayout col = new LinearLayout(app);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(dp(app, 16), dp(app, 8), dp(app, 16), 0);
    TextView how = new TextView(app);
    how.setText("A word leaves its sentence out; horr* any letters after horr. A conversion: ugly=beautiful puts beautiful for ugly; horrible= cuts horrible and the rest of its sentence (horr*= too). Off: kept in the list, not used.");
    how.setTextSize(12);
    col.addView(how);
    LinearLayout addRow = new LinearLayout(app);
    addRow.setOrientation(LinearLayout.HORIZONTAL);
    final EditText word = new EditText(app);
    word.setHint("New word, horr*, ugly=beautiful");
    word.setTag("words-new");
    word.setSingleLine(true);
    addRow.addView(word, new LinearLayout.LayoutParams(0, -2, 1f));
    android.widget.Button add = new android.widget.Button(app);
    add.setText("Add");
    add.setAllCaps(false);
    add.setTag("words-add");
    addRow.addView(add);
    col.addView(addRow);
    // Search: the list narrowed to the words with these letters (as typed).
    final EditText search = new EditText(app);
    search.setHint("\ud83d\udd0d Search the list");
    search.setTag("words-search");
    search.setSingleLine(true);
    col.addView(search, new LinearLayout.LayoutParams(-1, -2));
    final LinearLayout list = new LinearLayout(app);
    list.setOrientation(LinearLayout.VERTICAL);
    col.addView(list);
    final Runnable[] fill = new Runnable[1];
    fill[0] = () -> {
      list.removeAllViews();
      // {word, "+" added on, "~" added off, "" built-in on, "-" built-in off}
      java.util.List<String[]> items = new java.util.ArrayList<String[]>();
      for (String w : added) items.add(new String[] {w, "+"});
      for (String w : off) items.add(new String[] {w, "~"});
      for (String w : TextReady.builtInWords()) if (!removed.contains(w)) items.add(new String[] {w, deleted.contains(w) ? "-" : ""});
      // A to Z (case aside).
      java.util.Collections.sort(items, (x, y) -> {
        int c = x[0].compareToIgnoreCase(y[0]);
        return c != 0 ? c : x[0].compareTo(y[0]);
      });
      int onCount = 0;
      for (String[] it : items) if (it[1].equals("+") || it[1].isEmpty()) onCount++;
      String q = search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
      java.util.List<String[]> shownItems = new java.util.ArrayList<String[]>();
      for (String[] it : items) if (q.isEmpty() || it[0].toLowerCase(java.util.Locale.ROOT).contains(q)) shownItems.add(it);
      TextView count = new TextView(app);
      count.setText(onCount + " of " + items.size() + " on" + (added.isEmpty() && off.isEmpty() ? "" : " (" + (added.size() + off.size()) + " added)") + (q.isEmpty() ? "" : "; " + shownItems.size() + " with \"" + q + "\""));
      count.setTag("words-count");
      count.setTextSize(12);
      list.addView(count);
      for (final String[] it : shownItems) {
        final boolean isOn = it[1].equals("+") || it[1].isEmpty(), mine = it[1].equals("+") || it[1].equals("~");
        LinearLayout row = new LinearLayout(app);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView t = new TextView(app);
        t.setText(it[0] + (mine ? "  (added)" : "") + (isOn ? "" : "  (off)"));
        t.setTextSize(15);
        t.setAlpha(isOn ? 1f : 0.5f);
        t.setTag("words-item:" + it[0]);
        // Edit: a tap (a built-in word edited: taken out of the list, the new one added in its place, on or off as it was).
        t.setOnClickListener(v -> {
          final EditText e = new EditText(app);
          e.setSingleLine(true);
          e.setText(it[0]);
          e.setTag("words-edit-field");
          wordEdit = new android.app.AlertDialog.Builder(app).setTitle("Edit").setView(e)
              .setPositiveButton("OK", (d, w) -> {
                String now = e.getText().toString().trim();
                if (now.isEmpty()) return;
                if (now.equals(it[0])) return;
                if (mine) {
                  java.util.List<String> in = it[1].equals("+") ? added : off;
                  int at = in.indexOf(it[0]);
                  if (at >= 0) in.set(at, now);
                } else {
                  if (!deleted.contains(it[0])) deleted.add(it[0]);
                  if (!removed.contains(it[0])) removed.add(it[0]);
                  if (!added.contains(now) && !off.contains(now)) (isOn ? added : off).add(0, now);
                }
                fill[0].run();
              })
              .setNegativeButton("Cancel", null).show();
        });
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        // Off / On and ✕: outlined buttons apart from each other (they sat touching), on every entry.
        TextView toggle = app.outline(isOn ? "Off" : "On", false, null);
        toggle.setGravity(android.view.Gravity.CENTER);
        toggle.setMinWidth(dp(app, 52));
        toggle.setTag("words-toggle:" + it[0]);
        toggle.setOnClickListener(v -> {
          if (it[1].equals("+")) {
            added.remove(it[0]);
            off.add(it[0]);
          } else if (it[1].equals("~")) {
            off.remove(it[0]);
            added.add(it[0]);
          } else if (it[1].isEmpty()) deleted.add(it[0]);
          else deleted.remove(it[0]);
          fill[0].run();
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.leftMargin = dp(app, 8);
        row.addView(toggle, tl);
        // ✕: an added word deleted; a built-in one taken out of the list (not used; Restore brings a backup back).
        TextView del = app.outline("\u2715", false, v -> {
          if (mine) {
            added.remove(it[0]);
            off.remove(it[0]);
          } else {
            if (!deleted.contains(it[0])) deleted.add(it[0]);
            if (!removed.contains(it[0])) removed.add(it[0]);
          }
          fill[0].run();
        });
        del.setGravity(android.view.Gravity.CENTER);
        del.setMinWidth(dp(app, 44));
        del.setTag("words-delete:" + it[0]);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-2, -2);
        dl.leftMargin = dp(app, 16);
        row.addView(del, dl);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.topMargin = dp(app, 4);
        list.addView(row, rl);
      }
    };
    search.addTextChangedListener(new android.text.TextWatcher() {
      public void beforeTextChanged(CharSequence c, int a1, int a2, int a3) {}

      public void onTextChanged(CharSequence c, int a1, int a2, int a3) {}

      public void afterTextChanged(android.text.Editable e) {
        fill[0].run();
      }
    });
    add.setOnClickListener(v -> {
      String w = word.getText().toString().trim();
      if (w.isEmpty()) return;
      // Already there (case aside): said so; a word switched off or deleted is on again.
      boolean there = false, wasOff = false;
      for (String x : added) there |= x.equalsIgnoreCase(w);
      for (String x : TextReady.builtInWords()) there |= x.equalsIgnoreCase(w);
      for (String x : off) wasOff |= x.equalsIgnoreCase(w);
      for (String x : deleted) wasOff |= x.equalsIgnoreCase(w);
      deleted.remove(w);
      off.remove(w);
      if (!there) added.add(0, w);
      wordAddSaid = there ? (wasOff ? "\"" + w + "\" was in the list already (switched off): on again" : "\"" + w + "\" is in the list already")
          : "Added \"" + w + "\" to the list (Save keeps it)";
      android.widget.Toast.makeText(app, wordAddSaid, android.widget.Toast.LENGTH_SHORT).show();
      word.setText("");
      fill[0].run();
    });
    fill[0].run();
    android.widget.ScrollView sv = new android.widget.ScrollView(app);
    sv.addView(col);
    final Runnable apply = () -> {
      TextReady.ADDED_WORDS.clear();
      TextReady.ADDED_WORDS.addAll(added);
      TextReady.OFF_WORDS.clear();
      TextReady.OFF_WORDS.addAll(off);
      TextReady.DELETED_WORDS.clear();
      TextReady.DELETED_WORDS.addAll(deleted);
      TextReady.REMOVED_WORDS.clear();
      TextReady.REMOVED_WORDS.addAll(removed);
    };
    wordEditor = new android.app.AlertDialog.Builder(app).setTitle(TextReady.AUTO_WORDS_TITLE).setView(sv)
        .setPositiveButton("Save", null)
        .setNeutralButton("Save as", null)
        .setNegativeButton("Close", null).create();
    wordEditor.setOnShowListener(d -> {
      wordEditor.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
        apply.run();
        android.widget.Toast.makeText(app, saveWordEdits(app) ? "Word list saved: Auto-exclude works by it now (the list before kept as a backup)" : "Word list: could not be saved", 0).show();
      });
      android.widget.Button saveAs = wordEditor.getButton(android.app.AlertDialog.BUTTON_NEUTRAL);
      saveAs.setOnClickListener(v -> {
        StringBuilder sb = new StringBuilder();
        for (String w : added) sb.append(w).append('\n');
        for (String w : TextReady.builtInWords()) if (!deleted.contains(w)) sb.append(w).append('\n');
        SaveText.save(app, "auto-exclude-words.txt", sb.toString());
      });
      // Restore: one of the backups (made at each Save) into the editor (Save keeps it).
      if (saveAs.getParent() instanceof android.view.ViewGroup) {
        android.widget.Button restore = new android.widget.Button(app, null, android.R.attr.buttonBarButtonStyle);
        restore.setText("Restore");
        restore.setTag("words-restore-backup");
        restore.setOnClickListener(v -> {
          final java.util.List<java.io.File> bs = wordBackups(app);
          if (bs.isEmpty()) {
            android.widget.Toast.makeText(app, "No backups yet: Save makes one of the list before", 0).show();
            return;
          }
          String[] rows = new String[bs.size()];
          for (int k = 0; k < rows.length; k++) rows[k] = bs.get(k).getName().replace("auto-exclude-", "").replace(".txt", "");
          new android.app.AlertDialog.Builder(app).setTitle("Restore a backup").setItems(rows, (d2, w) -> {
            try {
              java.util.List<String> a0 = new java.util.ArrayList<String>(TextReady.ADDED_WORDS), o0 = new java.util.ArrayList<String>(TextReady.OFF_WORDS), d0 = new java.util.ArrayList<String>(TextReady.DELETED_WORDS),
                  r0 = new java.util.ArrayList<String>(TextReady.REMOVED_WORDS);
              TextReady.readEdits(new String(java.nio.file.Files.readAllBytes(bs.get(w).toPath()), "UTF-8"));
              added.clear();
              added.addAll(TextReady.ADDED_WORDS);
              off.clear();
              off.addAll(TextReady.OFF_WORDS);
              deleted.clear();
              deleted.addAll(TextReady.DELETED_WORDS);
              removed.clear();
              removed.addAll(TextReady.REMOVED_WORDS);
              // (Not used until Save.)
              TextReady.ADDED_WORDS.clear();
              TextReady.ADDED_WORDS.addAll(a0);
              TextReady.OFF_WORDS.clear();
              TextReady.OFF_WORDS.addAll(o0);
              TextReady.DELETED_WORDS.clear();
              TextReady.DELETED_WORDS.addAll(d0);
              TextReady.REMOVED_WORDS.clear();
              TextReady.REMOVED_WORDS.addAll(r0);
              fill[0].run();
            } catch (Exception ex) {
              android.widget.Toast.makeText(app, "Could not read the backup", 0).show();
            }
          }).setNegativeButton("Cancel", null).show();
        });
        android.view.ViewGroup bar = (android.view.ViewGroup) saveAs.getParent();
        bar.addView(restore, bar.indexOfChild(saveAs) + 1);
      }
    });
    wordEditor.show();
  }

  /** The Word list's Edit shown last (the tests). */
  static android.app.AlertDialog wordEdit;
  /** Params' Resume bar's words. */
  public static final String RESUME = "Resume batch";
  public static final String RESUME_DISCARD = "Discard";
  /** What Fix said last (the tests). */
  static volatile String lastFixSaid;
  /** Discard's question, shown last (the tests). */
  static AlertDialog lastDiscardAsk;

  /** Reset processed's question and what it said last (the tests). */
  static android.app.AlertDialog resetAsk;
  static volatile String resetSaid;
  /** The tests: Input group's list of groups shown last. */
  static AlertDialog lastGroups;

  /** The chain row: its list and New chain (the new chain listed and picked once the Chaining window closes). */
  static View chainRow(final MainActivity app, final ProgramParams.Param p, String value, final EditText[] fields, final int i) {
    final LinearLayout col = new LinearLayout(app);
    col.setOrientation(LinearLayout.VERTICAL);
    col.addView(dropdown(app, p, value, fields, i));
    android.widget.Button add = new android.widget.Button(app);
    add.setText(Chains.NEW_CHAIN);
    add.setAllCaps(false);
    add.setTag("params-new-chain");
    add.setOnClickListener(v -> {
      ChainingScreen.onClose = name -> {
        if (name == null || Chains.get(name) == null) return;
        // The list again, with the new chain, and it picked.
        for (ProgramParams.Param r : Chains.rows()) if (r.token.equals(Chains.NAME)) {
          p.choices = r.choices;
          p.choiceValues = r.choiceValues;
        }
        col.removeViewAt(0);
        col.addView(dropdown(app, p, name, fields, i), 0);
        fields[i].setText(name);
      };
      ChainingScreen.askNew(app);
    });
    LinearLayout row = new LinearLayout(app);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.addView(add);
    col.addView(row);
    return col;
  }

  /** The Additional text button, and its window shown last (the tests). */
  static final String ADDITIONAL_TEXT = "Additional text";
  static AlertDialog lastTextWindow;

  /** The row: the button (a window with a long text area and OK) and the text's start; the field (hidden) has the text, on one line. */
  /** A check list's own page (shown last: the tests). */
  static AlertDialog lastCheckListWindow;

  /** What a check list's value picks, in a line ("All", "Standing, Sitting", "All but Oral sex"). */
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

  /** A check list on a page of its own: Config opens it (checkboxes, → / ←, Check all), OK keeps what is picked; the pick shown under the button. */
  static View checkListWindowRow(final android.content.Context activity, final ProgramParams.Param p, final EditText field) {
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    field.setVisibility(View.GONE);
    col.addView(field);
    final TextView shown = new TextView(activity);
    shown.setTag("params-checklist-shown:" + p.token);
    shown.setTextSize(12);
    final Runnable show = () -> shown.setText(checkListSummary(field.getText().toString()));
    show.run();
    android.widget.Button open = new android.widget.Button(activity);
    open.setText("Config\u2026");
    open.setAllCaps(false);
    open.setTag("params-checklist-config:" + p.token);
    open.setOnClickListener(v -> {
      final EditText tmp = new EditText(activity);
      tmp.setText(field.getText().toString());
      ScrollView sv = new ScrollView(activity);
      LinearLayout in = new LinearLayout(activity);
      in.setOrientation(LinearLayout.VERTICAL);
      int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
      in.setPadding(pad, pad / 2, pad, 0);
      in.addView(checkListRow(activity, p, tmp));
      sv.addView(in);
      lastCheckListWindow = new AlertDialog.Builder(activity).setTitle(p.label.replaceAll(":.*$", "")).setView(sv)
          .setPositiveButton("OK", (d, w) -> {
            field.setText(tmp.getText().toString());
            show.run();
          })
          .setNegativeButton("Cancel", null).show();
    });
    col.addView(open, new LinearLayout.LayoutParams(-2, -2));
    col.addView(shown);
    return col;
  }

  /** Batch log's list shown last, and what it said (the tests). */
  static AlertDialog lastFromBatch;
  static volatile String fromBatchSaid;

  /** Batch log: the batch logs with texts listed (newest first); the one picked has its texts copied, its folder the input folder. */
  static void fromBatchLog(final MainActivity app, final String[] values, final int index, final TextView chosen, final Runnable picked) {
    // (Hundreds of batch logs read off the screen's thread.)
    app.setNow("Reading the batch logs\u2026");
    new Thread(() -> {
      final List<Object[]> logs = ChatFolder.batchTexts();
      app.runOnUiThread(() -> {
        if (logs.isEmpty()) {
          fromBatchSaid = "No batch log has text files";
          android.widget.Toast.makeText(app, fromBatchSaid, 0).show();
          return;
        }
        // All batch logs first; the texts are copied when the run starts (Max files the limit of a run).
        String[] rows = new String[logs.size() + 1];
        rows[0] = ChatFolder.allLabel(logs);
        for (int k = 0; k < logs.size(); k++) rows[k + 1] = ChatFolder.batchLabel(logs.get(k));
        lastFromBatch = new AlertDialog.Builder(app).setTitle("Input: which batch log's texts?").setItems(rows, (d, w) -> {
          values[index] = w == 0 ? BatchInput.ALL : BatchInput.valueOf(logs.get(w - 1));
          chosen.setText(w == 0 ? "All batch logs" : rows[w]);
          fromBatchSaid = "Batch log: " + chosen.getText();
          app.setNow(fromBatchSaid);
          if (picked != null) picked.run();
        }).setNegativeButton("Cancel", null).show();
      });
    }, "pulsekit-batch-list").start();
  }

  /** The Batch log row's count: its texts and those unprocessed (off the screen's thread). */
  static void countBatch(final MainActivity app, final String sel, final TextView into) {
    if (sel == null || sel.isEmpty()) {
      into.setText("");
      return;
    }
    into.setText("Counting the texts\u2026");
    new Thread(() -> {
      final String said = BatchInput.count(new java.io.File(app.getFilesDir(), "sogni"), sel);
      app.runOnUiThread(() -> into.setText(said));
    }, "pulsekit-batch-count").start();
  }

  /** Custom actions' window shown last (the tests). */
  static AlertDialog lastCustomAction;
  /** The Woman role window and its Edit / Delete question shown last (the tests). */
  static AlertDialog lastRoles, lastRoleAsk;

  static View rolesRow(final android.content.Context activity, final ProgramParams.Param p, final EditText field) {
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    field.setVisibility(View.GONE);
    col.addView(field);
    final TextView shown = new TextView(activity);
    shown.setTag("params-roles-shown:" + p.token);
    shown.setTextSize(12);
    final Runnable show = () -> shown.setText(ProgramParams.rolesSummary(field.getText().toString()));
    show.run();
    android.widget.Button open = new android.widget.Button(activity);
    open.setText("Config\u2026");
    open.setAllCaps(false);
    open.setTag("params-roles-config:" + p.token);
    open.setOnClickListener(v -> {
      final java.util.List<ProgramParams.Role> roles = ProgramParams.roles(field.getText().toString());
      final android.widget.ListView list = new android.widget.ListView(activity);
      list.setTag("params-roles-list");
      list.setChoiceMode(android.widget.ListView.CHOICE_MODE_MULTIPLE);
      final java.util.List<String> labels = new java.util.ArrayList<String>();
      final android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_list_item_multiple_choice, labels);
      list.setAdapter(adapter);
      final Runnable fill = () -> {
        labels.clear();
        for (ProgramParams.Role r : roles) labels.add(r.label());
        adapter.notifyDataSetChanged();
        for (int i = 0; i < roles.size(); i++) list.setItemChecked(i, roles.get(i).on);
      };
      fill.run();
      list.setOnItemClickListener((a0, v0, pos, id) -> roles.get(pos).on = list.isItemChecked(pos));
      // Long press: Edit or Delete the role.
      list.setOnItemLongClickListener((a0, v0, pos, id) -> {
        lastRoleAsk = new AlertDialog.Builder(activity).setTitle(roles.get(pos).name).setItems(new String[] {"Edit", "Delete"}, (d, w) -> {
          if (w == 1) {
            roles.remove(pos);
            fill.run();
          } else editRole(activity, roles.get(pos), () -> fill.run());
        }).setNegativeButton("Cancel", null).show();
        return true;
      });
      LinearLayout in = new LinearLayout(activity);
      in.setOrientation(LinearLayout.VERTICAL);
      int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
      in.setPadding(pad, pad / 2, pad, 0);
      TextView note = new TextView(activity);
      note.setText("Each character gets one of the ticked roles. Long press a role to edit or delete it.");
      in.addView(note);
      in.addView(list, new LinearLayout.LayoutParams(-1, Math.round(380 * activity.getResources().getDisplayMetrics().density)));
      lastRoles = new AlertDialog.Builder(activity).setTitle(ProgramParams.ROLES_TITLE).setView(in)
          .setPositiveButton("OK", (d, w) -> {
            field.setText(ProgramParams.rolesValue(roles));
            show.run();
          })
          .setNeutralButton("Add", null)
          .setNegativeButton("Cancel", null).show();
      lastRoles.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(x -> {
        ProgramParams.Role r = new ProgramParams.Role(ProgramParams.ROLE_PROFESSION, "", true);
        editRole(activity, r, () -> {
          if (r.name != null && !r.name.trim().isEmpty()) {
            roles.add(r);
            fill.run();
          }
        });
      });
    });
    col.addView(open, new LinearLayout.LayoutParams(-2, -2));
    col.addView(shown);
    return col;
  }

  /** The Activities window and its Edit / Delete question shown last (the tests). */
  static AlertDialog lastActivities, lastActivityAsk;

  static View activitiesRow(final android.content.Context activity, final ProgramParams.Param p, final EditText field) {
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    field.setVisibility(View.GONE);
    col.addView(field);
    final TextView shown = new TextView(activity);
    shown.setTag("params-activities-shown:" + p.token);
    shown.setTextSize(12);
    final Runnable show = () -> shown.setText(ProgramParams.activitiesSummary(field.getText().toString()));
    show.run();
    android.widget.Button open = new android.widget.Button(activity);
    open.setText("Config\u2026");
    open.setAllCaps(false);
    open.setTag("params-activities-config:" + p.token);
    open.setOnClickListener(v -> {
      final java.util.List<ProgramParams.Role> roles = ProgramParams.activities(field.getText().toString());
      final android.widget.ListView list = new android.widget.ListView(activity);
      list.setTag("params-activities-list");
      list.setChoiceMode(android.widget.ListView.CHOICE_MODE_MULTIPLE);
      final java.util.List<String> labels = new java.util.ArrayList<String>();
      final android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_list_item_multiple_choice, labels);
      list.setAdapter(adapter);
      final Runnable fill = () -> {
        labels.clear();
        for (ProgramParams.Role r : roles) labels.add(r.label());
        adapter.notifyDataSetChanged();
        for (int i = 0; i < roles.size(); i++) list.setItemChecked(i, roles.get(i).on);
      };
      fill.run();
      list.setOnItemClickListener((a0, v0, pos, id) -> roles.get(pos).on = list.isItemChecked(pos));
      // Long press: Edit or Delete the role.
      list.setOnItemLongClickListener((a0, v0, pos, id) -> {
        lastActivityAsk = new AlertDialog.Builder(activity).setTitle(roles.get(pos).name).setItems(new String[] {"Edit", "Delete"}, (d, w) -> {
          if (w == 1) {
            roles.remove(pos);
            fill.run();
          } else editActivity(activity, roles.get(pos), () -> fill.run());
        }).setNegativeButton("Cancel", null).show();
        return true;
      });
      LinearLayout in = new LinearLayout(activity);
      in.setOrientation(LinearLayout.VERTICAL);
      int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
      in.setPadding(pad, pad / 2, pad, 0);
      TextView note = new TextView(activity);
      note.setText("Each character gets one of the ticked activities. Long press one to edit or delete it.");
      in.addView(note);
      in.addView(list, new LinearLayout.LayoutParams(-1, Math.round(380 * activity.getResources().getDisplayMetrics().density)));
      lastActivities = new AlertDialog.Builder(activity).setTitle(ProgramParams.ACTIVITIES_TITLE).setView(in)
          .setPositiveButton("OK", (d, w) -> {
            field.setText(ProgramParams.activitiesValue(roles));
            show.run();
          })
          .setNeutralButton("Add", null)
          .setNegativeButton("Cancel", null).show();
      lastActivities.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(x -> {
        ProgramParams.Role r = new ProgramParams.Role("", "", true);
        editActivity(activity, r, () -> {
          if (r.name != null && !r.name.trim().isEmpty()) {
            roles.add(r);
            fill.run();
          }
        });
      });
    });
    col.addView(open, new LinearLayout.LayoutParams(-2, -2));
    col.addView(shown);
    return col;
  }

  /** Add or Edit an activity: its words, then `then`. */
  static void editActivity(final android.content.Context activity, final ProgramParams.Role r, final Runnable then) {
    final EditText name = new EditText(activity);
    name.setTag("params-activity-name");
    name.setHint("e.g. painting her nails, feeding the ducks");
    name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    name.setText(r.name);
    lastActivityEdit = new AlertDialog.Builder(activity).setTitle(r.name == null || r.name.isEmpty() ? "Add an activity" : "Edit the activity").setView(name)
        .setPositiveButton("OK", (d, w) -> {
          r.name = name.getText().toString().trim();
          then.run();
        })
        .setNegativeButton("Cancel", null).show();
  }

  static AlertDialog lastActivityEdit;

  /** The role's window shown last (the tests). */
  static AlertDialog lastRoleEdit;

  /** Add or Edit: the role's name and kind (Profession or Fantasy role), then `then`. */
  static void editRole(final android.content.Context activity, final ProgramParams.Role r, final Runnable then) {
    LinearLayout in = new LinearLayout(activity);
    in.setOrientation(LinearLayout.VERTICAL);
    int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
    in.setPadding(pad, pad / 2, pad, 0);
    final EditText name = new EditText(activity);
    name.setTag("params-role-name");
    name.setHint("e.g. Flight attendant, Pirate captain");
    name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
    name.setText(r.name);
    in.addView(name);
    final android.widget.Spinner kind = new android.widget.Spinner(activity);
    kind.setTag("params-role-kind");
    kind.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, new String[] {ProgramParams.ROLE_PROFESSION, ProgramParams.ROLE_FANTASY}));
    kind.setSelection(ProgramParams.ROLE_FANTASY.equals(r.kind) ? 1 : 0);
    in.addView(kind);
    lastRoleEdit = new AlertDialog.Builder(activity).setTitle(r.name == null || r.name.isEmpty() ? "Add a role" : "Edit the role").setView(in)
        .setPositiveButton("OK", (d, w) -> {
          r.name = name.getText().toString().trim();
          r.kind = kind.getSelectedItemPosition() == 1 ? ProgramParams.ROLE_FANTASY : ProgramParams.ROLE_PROFESSION;
          then.run();
        })
        .setNegativeButton("Cancel", null).show();
  }

  /** Film script's Custom additional text 1 or 2: Save and Load, as Additional text's (the Additional text table's Custom group). */
  static View customTextButtons(final android.content.Context activity, final EditText field, String which) {
    return saveLoadRow(activity, field, "params-film-add" + which + "-save", "params-film-add" + which + "-load", AvatarGroups.ADDITIONAL_CUSTOM,
        AvatarGroups::customAdditional, AvatarGroups::addCustomAdditional, AvatarGroups::replaceCustomAdditional, ProgramParams.ADDITIONAL_SAVED,
        ProgramParams.ADDITIONAL_THERE, ProgramParams.ADDITIONAL_NONE);
  }

  /** The Avoid list's window shown last (the tests). */
  static AlertDialog lastAvoid;

  static View avoidRow(final android.content.Context activity, final ProgramParams.Param p, final EditText field) {
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    field.setVisibility(View.GONE);
    col.addView(field);
    final TextView shown = new TextView(activity);
    shown.setTag("params-avoid-shown:" + p.token);
    shown.setTextSize(12);
    final Runnable show = () -> shown.setText(ProgramParams.avoidSummary(field.getText().toString()));
    show.run();
    android.widget.Button open = new android.widget.Button(activity);
    open.setText("Config\u2026");
    open.setAllCaps(false);
    open.setTag("params-avoid-config:" + p.token);
    open.setOnClickListener(v -> {
      final EditText area = new EditText(activity);
      area.setTag("params-avoid-text");
      area.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      area.setMinLines(10);
      area.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
      area.setText(String.join("\n", ProgramParams.avoidRows(field.getText().toString())));
      LinearLayout in = new LinearLayout(activity);
      in.setOrientation(LinearLayout.VERTICAL);
      int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
      in.setPadding(pad, pad / 2, pad, 0);
      TextView note = new TextView(activity);
      note.setText("A definition on each row: Sogni is told to avoid each, and to make people with natural postures, anatomy and genitalia.");
      in.addView(note);
      in.addView(area);
      ScrollView sv = new ScrollView(activity);
      sv.addView(in);
      lastAvoid = new AlertDialog.Builder(activity).setTitle(ProgramParams.AVOID_TITLE).setView(sv)
          .setPositiveButton("OK", (d, w) -> {
            field.setText(ProgramParams.avoidValue(area.getText().toString()));
            show.run();
          })
          .setNeutralButton(ProgramParams.AVOID_RESET, null)
          .setNegativeButton("Cancel", null).show();
      // Ready list: the ready definitions back in the window (OK keeps them).
      lastAvoid.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(x -> area.setText(String.join("\n", ProgramParams.AVOID_PREMADE)));
    });
    col.addView(open, new LinearLayout.LayoutParams(-2, -2));
    col.addView(shown);
    return col;
  }

  /** The Film script window shown last (the tests). */
  static AlertDialog lastFilm;

  static View filmRow(final android.content.Context activity, final ProgramParams.Param p, final EditText field) {
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    field.setVisibility(View.GONE);
    col.addView(field);
    final TextView shown = new TextView(activity);
    shown.setTag("params-film-shown:" + p.token);
    shown.setTextSize(12);
    final Runnable show = () -> shown.setText(ProgramParams.filmSummary(field.getText().toString()));
    show.run();
    android.widget.Button open = new android.widget.Button(activity);
    open.setText("Config\u2026");
    open.setAllCaps(false);
    open.setTag("params-film-config:" + p.token);
    open.setOnClickListener(v -> {
      String[] c = ProgramParams.filmParts(field.getText().toString());
      LinearLayout in = new LinearLayout(activity);
      in.setOrientation(LinearLayout.VERTICAL);
      int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
      in.setPadding(pad, pad / 2, pad, 0);
      TextView rl = new TextView(activity);
      rl.setText("Role: who writes the scene");
      in.addView(rl);
      final android.widget.Spinner role = new android.widget.Spinner(activity);
      role.setTag("params-film-role");
      role.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.FILM_ROLES));
      role.setSelection(java.util.Arrays.asList(ProgramParams.FILM_ROLE_VALUES).indexOf(c[0]));
      in.addView(role);
      TextView ll = new TextView(activity);
      ll.setText("Length of the scene");
      in.addView(ll);
      final android.widget.Spinner length = new android.widget.Spinner(activity);
      length.setTag("params-film-length");
      length.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.FILM_LENGTHS));
      length.setSelection(java.util.Arrays.asList(ProgramParams.FILM_LENGTH_VALUES).indexOf(c[1]));
      in.addView(length);
      TextView sl = new TextView(activity);
      sl.setText("Shots");
      in.addView(sl);
      final android.widget.Spinner shots = new android.widget.Spinner(activity);
      shots.setTag("params-film-shots");
      shots.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.FILM_SHOTS));
      shots.setSelection(c[13].isEmpty() ? 0 : Integer.parseInt(c[13]) - 1);
      in.addView(shots);
      final EditText note = new EditText(activity);
      note.setTag("params-film-note");
      note.setHint("(optional) a note for the script, e.g. a night scene, no dialogue");
      note.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      note.setMinLines(2);
      note.setText(c[2]);
      in.addView(note);
      final android.widget.CheckBox look = new android.widget.CheckBox(activity);
      look.setTag("params-film-look");
      look.setText(ProgramParams.FILM_LOOK);
      look.setChecked("on".equals(c[3]));
      in.addView(look);
      final android.widget.CheckBox bg = new android.widget.CheckBox(activity);
      bg.setTag("params-film-bg");
      bg.setText(ProgramParams.FILM_BG);
      bg.setChecked("on".equals(c[4]));
      in.addView(bg);
      // Default framing: the video's framing (restored after a zoom in); No zooming outside its boundaries.
      final java.util.List<String> frames = ProgramParams.filmFramings();
      final android.widget.CheckBox frameOn = new android.widget.CheckBox(activity);
      frameOn.setTag("params-film-frame-on");
      frameOn.setText(ProgramParams.FILM_FRAME);
      frameOn.setChecked(!c[5].isEmpty());
      in.addView(frameOn);
      final android.widget.Spinner frame = new android.widget.Spinner(activity);
      frame.setTag("params-film-frame");
      frame.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, frames));
      frame.setSelection(Math.max(0, frames.indexOf(c[5])));
      in.addView(frame);
      final android.widget.CheckBox noZoom = new android.widget.CheckBox(activity);
      noZoom.setTag("params-film-nozoom");
      noZoom.setText(ProgramParams.FILM_NO_ZOOM);
      noZoom.setChecked("on".equals(c[6]));
      in.addView(noZoom);
      final Runnable frameShown = () -> {
        frame.setEnabled(frameOn.isChecked());
        noZoom.setEnabled(frameOn.isChecked());
      };
      frameShown.run();
      frameOn.setOnCheckedChangeListener((b, on) -> frameShown.run());
      final android.widget.CheckBox nsfw = new android.widget.CheckBox(activity);
      nsfw.setTag("params-film-nsfw");
      nsfw.setText(ProgramParams.FILM_NSFW);
      nsfw.setChecked("on".equals(c[7]));
      in.addView(nsfw);
      final android.widget.CheckBox noSpeech = new android.widget.CheckBox(activity);
      noSpeech.setTag("params-film-nospeech");
      noSpeech.setText(ProgramParams.FILM_NO_SPEECH);
      noSpeech.setChecked("on".equals(c[25]));
      in.addView(noSpeech);
      final android.widget.CheckBox dialogOn = new android.widget.CheckBox(activity);
      dialogOn.setTag("params-film-dialog-on");
      dialogOn.setText(ProgramParams.FILM_DIALOG);
      dialogOn.setChecked("on".equals(c[31]));
      in.addView(dialogOn);
      final EditText dialog = new EditText(activity);
      dialog.setTag("params-film-dialog");
      dialog.setHint("e.g. Come closer, I want to show you something.");
      dialog.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      dialog.setText(c[32]);
      dialog.setEnabled(dialogOn.isChecked());
      dialogOn.setOnCheckedChangeListener((b3, on3) -> dialog.setEnabled(on3));
      in.addView(dialog);
      in.addView(saveLoadRow(activity, dialog, "params-film-dialog-save", "params-film-dialog-load", AvatarGroups.ACTION_DIALOG, AvatarGroups::customDialog,
          AvatarGroups::addCustomDialog, AvatarGroups::replaceCustomDialog, ProgramParams.DIALOG_SAVED, ProgramParams.DIALOG_THERE, ProgramParams.DIALOG_NONE));
      final android.widget.CheckBox lastFrame = new android.widget.CheckBox(activity);
      lastFrame.setTag("params-film-lastframe");
      lastFrame.setText(ProgramParams.FILM_LAST_FRAME);
      lastFrame.setChecked("on".equals(c[35]));
      final android.widget.CheckBox dialog2On = new android.widget.CheckBox(activity);
      dialog2On.setTag("params-film-dialog2-on");
      dialog2On.setText(ProgramParams.FILM_DIALOG2);
      dialog2On.setChecked("on".equals(c[33]));
      in.addView(dialog2On);
      final EditText dialog2 = new EditText(activity);
      dialog2.setTag("params-film-dialog2");
      dialog2.setHint("e.g. You look beautiful tonight.");
      dialog2.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      dialog2.setText(c[34]);
      dialog2.setEnabled(dialog2On.isChecked());
      dialog2On.setOnCheckedChangeListener((b5, on5) -> dialog2.setEnabled(on5));
      in.addView(dialog2);
      in.addView(saveLoadRow(activity, dialog2, "params-film-dialog2-save", "params-film-dialog2-load", AvatarGroups.ACTION_DIALOG, AvatarGroups::customDialog,
          AvatarGroups::addCustomDialog, AvatarGroups::replaceCustomDialog, ProgramParams.DIALOG_SAVED, ProgramParams.DIALOG_THERE, ProgramParams.DIALOG_NONE));
      in.addView(lastFrame);
      // Scene mood and Scene intensity: a list each (Custom: its own text below it).
      final android.widget.Spinner[] moodLists = new android.widget.Spinner[2];
      final EditText[] moodTexts = new EditText[2];
      final String[][] moodNames = {ProgramParams.FILM_MOODS, ProgramParams.FILM_INTENSITIES}, moodValues = {ProgramParams.FILM_MOOD_VALUES, ProgramParams.FILM_INTENSITY_VALUES};
      final String[] moodLabels = {"Scene mood", "Scene intensity"}, moodTags = {"mood", "intensity"};
      for (int k = 0; k < 2; k++) {
        TextView ml0 = new TextView(activity);
        ml0.setText(moodLabels[k]);
        in.addView(ml0);
        final android.widget.Spinner sp = new android.widget.Spinner(activity);
        sp.setTag("params-film-" + moodTags[k]);
        sp.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, moodNames[k]));
        String now = c[26 + k];
        sp.setSelection(ProgramParams.filmMoodIndex(moodValues[k], now));
        in.addView(sp);
        final EditText own = new EditText(activity);
        own.setTag("params-film-" + moodTags[k] + "-custom");
        own.setHint(k == 0 ? "Your own mood, e.g. bittersweet and nostalgic" : "Your own intensity, e.g. slow build-up to a wild finish");
        own.setText(now.startsWith("custom:") ? now.substring(7) : "");
        in.addView(own);
        final int last = moodNames[k].length - 1;
        final Runnable shownOwn = () -> own.setVisibility(sp.getSelectedItemPosition() == last ? View.VISIBLE : View.GONE);
        shownOwn.run();
        sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
          @Override
          public void onItemSelected(android.widget.AdapterView<?> a, View v3, int i, long id) {
            shownOwn.run();
          }

          @Override
          public void onNothingSelected(android.widget.AdapterView<?> a) {}
        });
        moodLists[k] = sp;
        moodTexts[k] = own;
      }
      TextView dl = new TextView(activity);
      dl.setText("Camera direction");
      in.addView(dl);
      final android.widget.Spinner camDir = new android.widget.Spinner(activity);
      camDir.setTag("params-film-camdir");
      camDir.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.CAMERA_DIRECTIONS));
      camDir.setSelection(Math.max(0, java.util.Arrays.asList(ProgramParams.CAMERA_DIRECTION_VALUES).indexOf(c[8])));
      in.addView(camDir);
      TextView hl = new TextView(activity);
      hl.setText("Camera height");
      in.addView(hl);
      final android.widget.Spinner camHeight = new android.widget.Spinner(activity);
      camHeight.setTag("params-film-camheight");
      camHeight.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.CAMERA_HEIGHTS));
      camHeight.setSelection(Math.max(0, java.util.Arrays.asList(ProgramParams.CAMERA_HEIGHT_VALUES).indexOf(c[9])));
      in.addView(camHeight);
      TextView zl = new TextView(activity);
      zl.setText("Zoom");
      in.addView(zl);
      final android.widget.Spinner zoom = new android.widget.Spinner(activity);
      zoom.setTag("params-film-zoom");
      zoom.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.CAMERA_ZOOMS));
      zoom.setSelection(Math.max(0, java.util.Arrays.asList(ProgramParams.CAMERA_ZOOM_VALUES).indexOf(c[29])));
      in.addView(zoom);
      TextView ml = new TextView(activity);
      ml.setText("Camera movement");
      in.addView(ml);
      final android.widget.Spinner move = new android.widget.Spinner(activity);
      move.setTag("params-film-move");
      move.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.FILM_MOVES));
      move.setSelection(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_MOVES_VALUES).indexOf(c[16])));
      in.addView(move);
      // From halfway: the camera's second direction and movement (the scene's first half with the ones above).
      TextView d2l = new TextView(activity);
      d2l.setText("Camera direction 2 (from halfway)");
      in.addView(d2l);
      final android.widget.Spinner camDir2 = new android.widget.Spinner(activity);
      camDir2.setTag("params-film-camdir2");
      camDir2.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.CAMERA_DIRECTIONS));
      camDir2.setSelection(Math.max(0, java.util.Arrays.asList(ProgramParams.CAMERA_DIRECTION_VALUES).indexOf(c[23])));
      in.addView(camDir2);
      TextView m2l = new TextView(activity);
      m2l.setText("Camera movement 2 (from halfway)");
      in.addView(m2l);
      final android.widget.Spinner move2 = new android.widget.Spinner(activity);
      move2.setTag("params-film-move2");
      move2.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.FILM_MOVES));
      move2.setSelection(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_MOVES_VALUES).indexOf(c[24])));
      in.addView(move2);
      TextView h2l = new TextView(activity);
      h2l.setText("Camera height 2 (from halfway)");
      in.addView(h2l);
      final android.widget.Spinner camHeight2 = new android.widget.Spinner(activity);
      camHeight2.setTag("params-film-camheight2");
      camHeight2.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.FILM_HEIGHTS2));
      camHeight2.setSelection(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_HEIGHTS2_VALUES).indexOf(c[28])));
      in.addView(camHeight2);
      TextView z2l = new TextView(activity);
      z2l.setText("Zoom 2 (from halfway)");
      in.addView(z2l);
      final android.widget.Spinner zoom2 = new android.widget.Spinner(activity);
      zoom2.setTag("params-film-zoom2");
      zoom2.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.FILM_ZOOMS2));
      zoom2.setSelection(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_ZOOMS2_VALUES).indexOf(c[30])));
      in.addView(zoom2);
      // Posture: as Avatar_Randomizer's (Custom: its own text), Random custom a saved custom pose.
      TextView pl = new TextView(activity);
      pl.setText("Posture");
      in.addView(pl);
      final android.widget.Spinner pose = new android.widget.Spinner(activity);
      pose.setTag("params-film-posture");
      final String[] poses = ProgramParams.filmPostures();
      pose.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, poses));
      pose.setSelection(ProgramParams.filmPostureIndex(c[10]));
      in.addView(pose);
      final EditText poseText = new EditText(activity);
      poseText.setTag("params-film-posture-custom");
      poseText.setHint("Your own posture, e.g. sitting on a swing");
      poseText.setText(ProgramParams.postureCustom(c[10]));
      in.addView(poseText);
      TextView lil = new TextView(activity);
      lil.setText("Lighting");
      final android.widget.Spinner light = new android.widget.Spinner(activity);
      light.setTag("params-film-light");
      light.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.FILM_LIGHTS));
      light.setSelection(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_LIGHT_VALUES).indexOf(c[11])));
      final Runnable poseShown = () -> poseText.setVisibility(pose.getSelectedItemPosition() == poses.length - 1 ? View.VISIBLE : View.GONE);
      poseShown.run();
      pose.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
        @Override
        public void onItemSelected(android.widget.AdapterView<?> a, View v2, int i, long id) {
          poseShown.run();
        }

        @Override
        public void onNothingSelected(android.widget.AdapterView<?> a) {}
      });
      in.addView(lil);
      in.addView(light);
      final android.widget.CheckBox sameAction = new android.widget.CheckBox(activity);
      sameAction.setTag("params-film-same-action");
      sameAction.setText(ProgramParams.FILM_SAME_ACTION);
      sameAction.setChecked("on".equals(c[12]));
      in.addView(sameAction);
      // Custom additional text: after the script's shots (in the script kept and rendered).
      final android.widget.CheckBox addOn = new android.widget.CheckBox(activity);
      addOn.setTag("params-film-add-on");
      addOn.setText(ProgramParams.FILM_ADD);
      addOn.setChecked("on".equals(c[14]));
      in.addView(addOn);
      final EditText add = new EditText(activity);
      add.setTag("params-film-add");
      add.setHint("e.g. Slow motion, cinematic, shallow depth of field");
      add.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      add.setText(c[15]);
      add.setEnabled(addOn.isChecked());
      addOn.setOnCheckedChangeListener((b2, on2) -> add.setEnabled(on2));
      in.addView(add);
      in.addView(customTextButtons(activity, add, ""));
      // Custom additional text 1 and 2: with Custom action text 1 or 2 (the one its avatar was given).
      final android.widget.CheckBox add1On = new android.widget.CheckBox(activity);
      add1On.setTag("params-film-add1-on");
      add1On.setText(ProgramParams.FILM_ADD1);
      add1On.setChecked("on".equals(c[19]));
      in.addView(add1On);
      final EditText add1 = new EditText(activity);
      add1.setTag("params-film-add1");
      add1.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      add1.setText(c[20]);
      add1.setEnabled(add1On.isChecked());
      add1On.setOnCheckedChangeListener((b4, on4) -> add1.setEnabled(on4));
      in.addView(add1);
      in.addView(customTextButtons(activity, add1, "1"));
      final android.widget.CheckBox add2On = new android.widget.CheckBox(activity);
      add2On.setTag("params-film-add2-on");
      add2On.setText(ProgramParams.FILM_ADD2);
      add2On.setChecked("on".equals(c[21]));
      in.addView(add2On);
      final EditText add2 = new EditText(activity);
      add2.setTag("params-film-add2");
      add2.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      add2.setText(c[22]);
      add2.setEnabled(add2On.isChecked());
      add2On.setOnCheckedChangeListener((b5, on5) -> add2.setEnabled(on5));
      in.addView(add2);
      in.addView(customTextButtons(activity, add2, "2"));
      // Auto render the video: the picture and the script to a program (once Auto render made the picture).
      final android.widget.CheckBox autoVideo = new android.widget.CheckBox(activity);
      autoVideo.setTag("params-film-auto-video");
      autoVideo.setText(ProgramParams.FILM_AUTO_VIDEO);
      autoVideo.setChecked("on".equals(c[17]));
      in.addView(autoVideo);
      final android.widget.Spinner videoProgram = new android.widget.Spinner(activity);
      videoProgram.setTag("params-film-video-program");
      videoProgram.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.FILM_VIDEO_PROGRAMS));
      videoProgram.setSelection(Math.max(0, java.util.Arrays.asList(ProgramParams.FILM_VIDEO_PROGRAMS).indexOf(c[18])));
      videoProgram.setEnabled(autoVideo.isChecked());
      autoVideo.setOnCheckedChangeListener((b3, on3) -> videoProgram.setEnabled(on3));
      in.addView(videoProgram);
      ScrollView sv = new ScrollView(activity);
      sv.addView(in);
      lastFilm = new AlertDialog.Builder(activity).setTitle(ProgramParams.FILM_TITLE).setView(sv)
          .setPositiveButton("OK", (d, w) -> {
            field.setText(ProgramParams.filmValue(role.getSelectedItemPosition(), length.getSelectedItemPosition(), note.getText().toString(), look.isChecked(), bg.isChecked(),
                frameOn.isChecked() ? frames.get(frame.getSelectedItemPosition()) : null, noZoom.isChecked(), nsfw.isChecked(),
                camDir.getSelectedItemPosition(), camHeight.getSelectedItemPosition(),
                ProgramParams.filmPostureValue(pose.getSelectedItemPosition(), poseText.getText().toString()), light.getSelectedItemPosition(), sameAction.isChecked(),
                shots.getSelectedItemPosition() + 1, addOn.isChecked(), add.getText().toString(), move.getSelectedItemPosition(),
                autoVideo.isChecked(), ProgramParams.FILM_VIDEO_PROGRAMS[Math.max(0, videoProgram.getSelectedItemPosition())],
                add1On.isChecked(), add1.getText().toString(), add2On.isChecked(), add2.getText().toString(),
                camDir2.getSelectedItemPosition(), move2.getSelectedItemPosition(), noSpeech.isChecked(),
                ProgramParams.filmMoodPick(ProgramParams.FILM_MOOD_VALUES, moodLists[0].getSelectedItemPosition(), moodTexts[0].getText().toString()),
                ProgramParams.filmMoodPick(ProgramParams.FILM_INTENSITY_VALUES, moodLists[1].getSelectedItemPosition(), moodTexts[1].getText().toString()),
                camHeight2.getSelectedItemPosition(), zoom.getSelectedItemPosition(), zoom2.getSelectedItemPosition(),
                dialogOn.isChecked(), dialog.getText().toString(), dialog2On.isChecked(), dialog2.getText().toString(), lastFrame.isChecked()));
            show.run();
          })
          .setNegativeButton("Cancel", null).show();
    });
    col.addView(open, new LinearLayout.LayoutParams(-2, -2));
    col.addView(shown);
    return col;
  }

  /** The Posture window shown last (the tests). */
  static AlertDialog lastPosture;
  /** The last custom pose's save (the tests wait for it). */
  static Thread lastPoseSave;
  /** Save's answer and Load's list shown last (the tests). */
  static volatile String lastPoseSaid;
  static AlertDialog lastPoseLoad;

  static View postureRow(final android.content.Context activity, final ProgramParams.Param p, final EditText field) {
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    field.setVisibility(View.GONE);
    col.addView(field);
    final TextView shown = new TextView(activity);
    shown.setTag("params-posture-shown:" + p.token);
    shown.setTextSize(12);
    final Runnable show = () -> shown.setText(ProgramParams.postureSummary(field.getText().toString()));
    show.run();
    android.widget.Button open = new android.widget.Button(activity);
    open.setText(ProgramParams.POSTURE_BUTTON);
    open.setAllCaps(false);
    open.setTag("params-posture:" + p.token);
    open.setOnClickListener(v -> {
      LinearLayout in = new LinearLayout(activity);
      in.setOrientation(LinearLayout.VERTICAL);
      int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
      in.setPadding(pad, pad / 2, pad, 0);
      final String[] choices = ProgramParams.postureChoices();
      final android.widget.Spinner list = new android.widget.Spinner(activity);
      list.setTag("params-posture-list");
      list.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, choices));
      in.addView(list);
      // Custom: its text field (the last custom pose used in it), Save (into the Pose table's Custom poses) and Load (one of them).
      final EditText own = new EditText(activity);
      own.setTag("params-posture-custom");
      own.setHint("Your own posture, e.g. sitting on a swing, one hand on the rope");
      own.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      own.setMinLines(2);
      String now = ProgramParams.postureCustom(field.getText().toString());
      own.setText(now.isEmpty() ? AvatarGroups.lastCustomPose() : now);
      in.addView(own);
      final LinearLayout buttons = saveLoadRow(activity, own, "params-posture-save", "params-posture-load", AvatarGroups.POSE_CUSTOM, AvatarGroups::customPoses,
          AvatarGroups::addCustomPose, AvatarGroups::replaceCustomPose, ProgramParams.POSE_SAVED, ProgramParams.POSE_THERE, ProgramParams.POSE_NONE);
      in.addView(buttons);
      // Random custom: a different saved custom pose for each picture (shown with two or more saved).
      final android.widget.CheckBox randomOwn = new android.widget.CheckBox(activity);
      randomOwn.setTag("params-posture-random-custom");
      randomOwn.setText(ProgramParams.RANDOM_CUSTOM);
      randomOwn.setChecked(ProgramParams.POSTURE_RANDOM_CUSTOM.equalsIgnoreCase(field.getText().toString().trim()));
      final boolean manyOwn = AvatarGroups.customPoses().size() > 1;
      in.addView(randomOwn);
      final int at = ProgramParams.postureIndex(field.getText().toString());
      list.setSelection(at);
      own.setVisibility(at == choices.length - 1 ? View.VISIBLE : View.GONE);
      buttons.setVisibility(own.getVisibility());
      randomOwn.setVisibility(at == choices.length - 1 && manyOwn ? View.VISIBLE : View.GONE);
      list.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
        @Override
        public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
          own.setVisibility(position == choices.length - 1 ? View.VISIBLE : View.GONE);
          buttons.setVisibility(own.getVisibility());
          randomOwn.setVisibility(position == choices.length - 1 && manyOwn ? View.VISIBLE : View.GONE);
        }

        @Override
        public void onNothingSelected(android.widget.AdapterView<?> parent) {
        }
      });
      lastPosture = new AlertDialog.Builder(activity).setTitle("Posture").setView(in)
          .setPositiveButton("OK", (d, w) -> {
            field.setText(ProgramParams.postureValue(list.getSelectedItemPosition(), own.getText().toString(), randomOwn.isChecked() && randomOwn.getVisibility() == View.VISIBLE));
            show.run();
            // The custom pose used: the text field starts with it next time.
            AvatarGroups.setLastCustomPose(ProgramParams.postureCustom(field.getText().toString()));
          })
          .setNegativeButton("Cancel", null).show();
    });
    col.addView(open, new LinearLayout.LayoutParams(-2, -2));
    col.addView(shown);
    return col;
  }

  /** Custom actions: Config… opens two text fields, Beginning or End, and Random one of the two; OK keeps them in the row. */
  /** Save's question shown last (the tests). */
  static AlertDialog lastSaveAsk;

  /** A save done off the screen's thread, its answer shown as a toast; `after` on the screen's thread. */
  static void saveInBackground(final android.content.Context activity, final java.util.function.Supplier<String> work, final Runnable after) {
    Thread th = new Thread(() -> {
      lastPoseSaid = work.get();
      if (activity instanceof Activity) ((Activity) activity).runOnUiThread(() -> {
        after.run();
        android.widget.Toast.makeText(activity, lastPoseSaid, android.widget.Toast.LENGTH_SHORT).show();
      });
    }, "pulsekit-custom-save");
    th.setDaemon(true);
    th.start();
    lastPoseSave = th;
  }

  /** The Save and Load… buttons under a text field: Save keeps its text in a group, Load… puts one of the group's into it. */
  static LinearLayout saveLoadRow(final android.content.Context activity, final EditText own, String saveTag, String loadTag, final String group,
      final java.util.function.Supplier<java.util.List<String>> list, final java.util.function.Predicate<String> add, final String saved, final String there, final String none) {
    return saveLoadRow(activity, own, saveTag, loadTag, group, list, add, null, saved, there, none);
  }

  /** As above; a text loaded and then changed: Save asks whether to replace the saved one (`replace`) or add it as a new one. */
  /** Load list's long press: its Edit / Delete menu and their windows shown last (the tests). */
  static AlertDialog lastCustomAsk;

  static LinearLayout saveLoadRow(final android.content.Context activity, final EditText own, String saveTag, String loadTag, final String group,
      final java.util.function.Supplier<java.util.List<String>> list, final java.util.function.Predicate<String> add,
      final java.util.function.BiPredicate<String, String> replace, final String saved, final String there, final String none) {
    final String[] loaded = {null};
    int gap = Math.round(8 * activity.getResources().getDisplayMetrics().density);
    LinearLayout buttons = new LinearLayout(activity);
    buttons.setOrientation(LinearLayout.HORIZONTAL);
    android.widget.Button save = new android.widget.Button(activity);
    save.setText(ProgramParams.POSE_SAVE);
    save.setTag(saveTag);
    save.setOnClickListener(v -> {
      final String t = own.getText().toString().trim();
      if (t.isEmpty()) return;
      final String was = loaded[0];
      // Loaded from the group and changed: replace the saved one, or add it as a new one (asked).
      if (replace != null && was != null && !was.equals(t)) {
        lastSaveAsk = new AlertDialog.Builder(activity).setTitle(ProgramParams.POSE_SAVE).setMessage(String.format(ProgramParams.SAVE_CHANGED, group))
            .setPositiveButton(ProgramParams.SAVE_REPLACE, (d, w) -> saveInBackground(activity, () -> {
              if (replace.test(was, t)) return String.format(ProgramParams.SAVE_REPLACED, group);
              return add.test(t) ? ProgramParams.SAVE_GONE : there;
            }, () -> loaded[0] = t))
            .setNeutralButton(ProgramParams.SAVE_AS_NEW, (d, w) -> saveInBackground(activity, () -> add.test(t) ? saved : there, () -> loaded[0] = t))
            .setNegativeButton("Cancel", null).show();
        return;
      }
      saveInBackground(activity, () -> add.test(t) ? saved : there, () -> loaded[0] = t);
    });
    android.widget.Button load = new android.widget.Button(activity);
    load.setText(ProgramParams.POSE_LOAD);
    load.setTag(loadTag);
    load.setOnClickListener(v -> {
      final java.util.List<String> items = list.get();
      if (items.isEmpty()) {
        android.widget.Toast.makeText(activity, none, android.widget.Toast.LENGTH_SHORT).show();
        return;
      }
      lastPoseLoad = new AlertDialog.Builder(activity).setTitle(group).setItems(items.toArray(new String[0]), (d2, which) -> {
            own.setText(items.get(which));
            loaded[0] = items.get(which);
          })
          .setNegativeButton("Cancel", null).show();
      // Long press: Edit or Delete the saved text (the list shown again after).
      final AlertDialog shownList = lastPoseLoad;
      if (AvatarGroups.tableOfCustom(group) != null) shownList.getListView().setOnItemLongClickListener((parent, view, pos, id) -> {
        final String text = items.get(pos);
        lastCustomAsk = new AlertDialog.Builder(activity).setTitle(text.length() > 60 ? text.substring(0, 60) + "\u2026" : text)
            .setItems(new String[] {"Edit", "Delete"}, (d3, w3) -> {
              if (w3 == 1) {
                lastCustomAsk = new AlertDialog.Builder(activity).setTitle("Delete").setMessage("Delete this text from " + group + "?\n\n" + text)
                    .setPositiveButton("Delete", (d4, w4) -> saveInBackground(activity, () -> AvatarGroups.deleteCustom(group, text) ? "Deleted from " + group : "It was not there any more", () -> {
                      shownList.dismiss();
                      load.performClick();
                    }))
                    .setNegativeButton("Cancel", null).show();
                return;
              }
              final EditText edit = new EditText(activity);
              edit.setTag("params-custom-edit");
              edit.setText(text);
              edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
              lastCustomAsk = new AlertDialog.Builder(activity).setTitle("Edit").setView(edit)
                  .setPositiveButton("Save", (d4, w4) -> {
                    final String now = edit.getText().toString().trim();
                    if (now.isEmpty() || now.equals(text)) return;
                    saveInBackground(activity, () -> AvatarGroups.editCustom(group, text, now) ? "Changed in " + group : "It was not there any more", () -> {
                      if (text.equals(loaded[0])) loaded[0] = now;
                      shownList.dismiss();
                      load.performClick();
                    });
                  })
                  .setNegativeButton("Cancel", null).show();
            })
            .setNegativeButton("Cancel", null).show();
        return true;
      });
    });
    for (android.widget.Button b : new android.widget.Button[] {save, load}) {
      b.setAllCaps(false);
      android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
      g.setCornerRadius(gap * 2);
      g.setStroke(Math.max(1, gap / 4), 0x99FFFFFF);
      g.setColor(0x00000000);
      b.setBackground(g);
      b.setPadding(gap * 2, gap, gap * 2, gap);
    }
    LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    half.setMargins(0, gap, gap / 2, gap);
    buttons.addView(save, half);
    LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    half2.setMargins(gap / 2, gap, 0, gap);
    buttons.addView(load, half2);
    return buttons;
  }

  static View customActionRow(final android.content.Context activity, final ProgramParams.Param p, final EditText field) {
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    field.setVisibility(View.GONE);
    col.addView(field);
    final TextView shown = new TextView(activity);
    shown.setTag("params-custom-shown:" + p.token);
    shown.setTextSize(12);
    final Runnable show = () -> shown.setText(ProgramParams.customSummary(field.getText().toString()));
    show.run();
    android.widget.Button open = new android.widget.Button(activity);
    open.setText("Config\u2026");
    open.setAllCaps(false);
    open.setTag("params-custom-config:" + p.token);
    open.setOnClickListener(v -> {
      String[] c = ProgramParams.customParts(field.getText().toString());
      LinearLayout in = new LinearLayout(activity);
      in.setOrientation(LinearLayout.VERTICAL);
      int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
      in.setPadding(pad, pad / 2, pad, 0);
      // Base text: written before a text whose "Base text first" box is ticked.
      final android.widget.CheckBox baseOn = new android.widget.CheckBox(activity);
      baseOn.setTag("params-custom-base-on");
      baseOn.setText(ProgramParams.CUSTOM_BASE_USE);
      baseOn.setChecked("on".equals(c[9]));
      in.addView(baseOn);
      final EditText base = new EditText(activity);
      base.setTag("params-custom-base");
      base.setText(c[6]);
      base.setHint("e.g. She is");
      base.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      base.setEnabled(baseOn.isChecked());
      baseOn.setOnCheckedChangeListener((b4, on4) -> base.setEnabled(on4));
      in.addView(base);
      in.addView(saveLoadRow(activity, base, "params-custom-base-save", "params-custom-base-load", AvatarGroups.ACTION_BASE, AvatarGroups::customBases,
          AvatarGroups::addCustomBase, AvatarGroups::replaceCustomBase, ProgramParams.BASE_SAVED, ProgramParams.BASE_THERE, ProgramParams.BASE_NONE));
      final android.widget.CheckBox[] bases = new android.widget.CheckBox[2];
      final EditText[] texts = new EditText[2];
      final android.widget.CheckBox[] uses = new android.widget.CheckBox[2];
      for (int k = 0; k < 2; k++) {
        // Its checkbox: unticked, the text kept but not used.
        uses[k] = new android.widget.CheckBox(activity);
        uses[k].setTag("params-custom-use" + (k + 1));
        uses[k].setText("Action text " + (k + 1));
        uses[k].setChecked("on".equals(c[4 + k]));
        in.addView(uses[k]);
        texts[k] = new EditText(activity);
        texts[k].setTag("params-custom-text" + (k + 1));
        texts[k].setText(c[2 + k]);
        texts[k].setHint(k == 0 ? "e.g. She smiles at the viewer." : "(optional) e.g. She waves with one hand.");
        texts[k].setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        texts[k].setMinLines(2);
        in.addView(texts[k]);
        // Save: the text into the Action table's Custom actions; Load…: one of them into it.
        in.addView(saveLoadRow(activity, texts[k], "params-custom-save" + (k + 1), "params-custom-load" + (k + 1), AvatarGroups.ACTION_CUSTOM,
            AvatarGroups::customActions, AvatarGroups::addCustomAction, AvatarGroups::replaceCustomAction, ProgramParams.ACTION_SAVED, ProgramParams.ACTION_THERE, ProgramParams.ACTION_NONE));
        bases[k] = new android.widget.CheckBox(activity);
        bases[k].setTag("params-custom-base" + (k + 1));
        bases[k].setText("Base text first (base text + this text)");
        bases[k].setChecked("on".equals(c[7 + k]));
        in.addView(bases[k]);
      }
      TextView wl = new TextView(activity);
      wl.setText("Where: at the beginning or end of the random action");
      in.addView(wl);
      final android.widget.Spinner at = new android.widget.Spinner(activity);
      at.setTag("params-custom-at");
      at.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.CUSTOM_AT));
      at.setSelection("beginning".equals(c[0]) ? 0 : 1);
      in.addView(at);
      TextView ml = new TextView(activity);
      ml.setText("With both texts ticked");
      in.addView(ml);
      final android.widget.Spinner mode = new android.widget.Spinner(activity);
      mode.setTag("params-custom-mode");
      mode.setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, ProgramParams.CUSTOM_MODES));
      mode.setSelection(java.util.Arrays.asList(ProgramParams.CUSTOM_MODE_WORDS).indexOf(c[1]));
      in.addView(mode);
      ScrollView sv = new ScrollView(activity);
      sv.addView(in);
      lastCustomAction = new AlertDialog.Builder(activity).setTitle("Custom action").setView(sv)
          .setPositiveButton("OK", (d, w) -> {
            field.setText(ProgramParams.customValue(at.getSelectedItemPosition() == 0, ProgramParams.CUSTOM_MODE_WORDS[Math.max(0, mode.getSelectedItemPosition())], texts[0].getText().toString(), texts[1].getText().toString(), uses[0].isChecked(), uses[1].isChecked(),
                base.getText().toString(), bases[0].isChecked(), bases[1].isChecked(), baseOn.isChecked()));
            show.run();
          })
          .setNegativeButton("Cancel", null).show();
    });
    col.addView(open, new LinearLayout.LayoutParams(-2, -2));
    col.addView(shown);
    return col;
  }

  static View textWindowRow(final android.content.Context activity, final ProgramParams.Param p, final EditText field) {
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    field.setVisibility(View.GONE);
    col.addView(field);
    final TextView shown = new TextView(activity);
    shown.setTag("params-textwindow-shown:" + p.token);
    shown.setTextSize(12);
    final Runnable show = () -> {
      String t = field.getText().toString().trim();
      shown.setText(t.isEmpty() ? "(" + p.hint + ")" : t.length() > 120 ? t.substring(0, 120) + "\u2026" : t);
    };
    show.run();
    android.widget.Button open = new android.widget.Button(activity);
    open.setText(ADDITIONAL_TEXT);
    open.setAllCaps(false);
    open.setTag("params-textwindow:" + p.token);
    open.setOnClickListener(v -> {
      final EditText area = new EditText(activity);
      area.setTag("params-textwindow-area:" + p.token);
      area.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      area.setSingleLine(false);
      area.setMinLines(8);
      area.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
      area.setText(field.getText().toString());
      area.setHint("Written last in each avatar, after the random sections");
      // Save: into the Additional text table's Custom group; Load…: one of them into the text.
      LinearLayout box = new LinearLayout(activity);
      box.setOrientation(LinearLayout.VERTICAL);
      int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
      box.setPadding(pad, pad / 2, pad, 0);
      box.addView(area);
      box.addView(saveLoadRow(activity, area, "params-textwindow-save:" + p.token, "params-textwindow-load:" + p.token, AvatarGroups.ADDITIONAL_CUSTOM,
          AvatarGroups::customAdditional, AvatarGroups::addCustomAdditional, AvatarGroups::replaceCustomAdditional, ProgramParams.ADDITIONAL_SAVED, ProgramParams.ADDITIONAL_THERE, ProgramParams.ADDITIONAL_NONE));
      android.widget.ScrollView sv = new android.widget.ScrollView(activity);
      sv.addView(box);
      lastTextWindow = new AlertDialog.Builder(activity).setTitle(ADDITIONAL_TEXT).setView(sv)
          .setPositiveButton("OK", (d, w) -> {
            // (On one line: the Params keep each value on one.)
            field.setText(area.getText().toString().replaceAll("\\s*\\n\\s*", " ").trim());
            show.run();
          })
          .setNegativeButton("Cancel", null).show();
    });
    LinearLayout row = new LinearLayout(activity);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.addView(open);
    col.addView(row);
    col.addView(shown);
    return col;
  }

  /** Avatar_Randomizer's group rows' button, and its window shown last (the tests). */
  static final String PICK_GROUPS = "Pick groups";
  static AlertDialog lastPickGroups;

  /** The program's groups (and their sections) ticked as the field has them; OK: the ticked ones into it ("A; B"). */
  static void pickGroups(final android.content.Context activity, final String program, final EditText target) {
    final java.util.List<String> names = new java.util.ArrayList<String>();
    final java.util.List<String> labels = new java.util.ArrayList<String>();
    try {
      for (String g : AvatarGroups.groups(program)) {
        String[] nc = g.split("\t");
        names.add(nc[0]);
        labels.add(nc[0] + " (" + (nc.length > 1 ? nc[1] : "0") + ")");
      }
    } catch (Exception ex) {
      android.widget.Toast.makeText(activity, "Could not read " + program + "'s groups: " + ex.getMessage(), 1).show();
      return;
    }
    if (names.isEmpty()) {
      android.widget.Toast.makeText(activity, SogniSections.app(program) + " has no groups", 1).show();
      return;
    }
    java.util.Set<String> have = new java.util.HashSet<String>();
    for (String n : target.getText().toString().split("[;,]")) if (!n.trim().isEmpty()) have.add(n.trim().toLowerCase(java.util.Locale.ROOT));
    final boolean[] on = new boolean[names.size()];
    for (int k = 0; k < on.length; k++) on[k] = have.contains(names.get(k).toLowerCase(java.util.Locale.ROOT));
    lastPickGroups = new AlertDialog.Builder(activity).setTitle(SogniSections.app(program) + ": " + PICK_GROUPS)
        .setMultiChoiceItems(labels.toArray(new String[0]), on, (d, w, checked) -> on[w] = checked)
        .setPositiveButton("OK", (d, w) -> {
          StringBuilder sb = new StringBuilder();
          for (int k = 0; k < on.length; k++) if (on[k]) sb.append(sb.length() == 0 ? "" : "; ").append(names.get(k));
          target.setText(sb.toString());
        })
        .setNeutralButton("None", (d, w) -> target.setText(""))
        .setNegativeButton("Cancel", null).show();
  }

  /** A check list: Check all / Uncheck all, a checkbox for each name (and any in the value not listed); the field (hidden) has the ticked ones. */
  /**
   * A checkbox list (Avatar_Randomizer's sections): ticked ones written into the field ("Hair; Eyes"). Each has → after it:
   * moved to the right-hand list, left out completely ("!Glasses" in the field); ← there puts it back on the left.
   */
  static View checkListRow(final android.content.Context activity, final ProgramParams.Param p, final EditText field) {
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    final java.util.LinkedHashSet<String> all = new java.util.LinkedHashSet<String>(java.util.Arrays.asList(p.checkList));
    final java.util.Set<String> ticked = new java.util.HashSet<String>();
    // Left out completely, in their order (the names as shown).
    final java.util.List<String> out = new java.util.ArrayList<String>();
    for (String n : field.getText().toString().split("[;,]")) {
      String t = n.trim();
      if (t.isEmpty()) continue;
      if (t.startsWith("!")) {
        t = t.substring(1).trim();
        if (t.isEmpty()) continue;
        String shown = t;
        for (String a : all) if (a.equalsIgnoreCase(t)) shown = a;
        if (!containsIgnoreCase(out, shown)) out.add(shown);
        if (!containsIgnoreCase(all, shown)) all.add(shown);
        continue;
      }
      if (!containsIgnoreCase(all, t)) all.add(t);
      ticked.add(t.toLowerCase(java.util.Locale.ROOT));
    }
    field.setVisibility(View.GONE);
    col.addView(field);
    if (!p.hint.isEmpty()) {
      TextView note = new TextView(activity);
      note.setText(p.hint);
      note.setTextSize(12);
      col.addView(note);
    }
    final android.widget.Button every = new android.widget.Button(activity);
    every.setAllCaps(false);
    every.setTag("params-checklist-all:" + p.token);
    col.addView(every, new LinearLayout.LayoutParams(-2, -2));
    // Two lists side by side: in the random selection (left), left out completely (right).
    LinearLayout lists = new LinearLayout(activity);
    lists.setOrientation(LinearLayout.HORIZONTAL);
    final LinearLayout left = new LinearLayout(activity), right = new LinearLayout(activity);
    left.setOrientation(LinearLayout.VERTICAL);
    right.setOrientation(LinearLayout.VERTICAL);
    right.setTag("params-checklist-out:" + p.token);
    lists.addView(left, new LinearLayout.LayoutParams(0, -2, 3f));
    lists.addView(right, new LinearLayout.LayoutParams(0, -2, 2f));
    col.addView(lists);
    final Runnable[] fill = new Runnable[1];
    final Runnable write = () -> {
      StringBuilder sb = new StringBuilder();
      for (String n : all) if (!containsIgnoreCase(out, n) && ticked.contains(n.toLowerCase(java.util.Locale.ROOT))) sb.append(sb.length() == 0 ? "" : "; ").append(n);
      boolean any = sb.length() > 0;
      for (String n : out) sb.append(sb.length() == 0 ? "" : "; ").append('!').append(n);
      field.setText(sb.toString());
      every.setText(any ? "Uncheck all" : "Check all");
    };
    every.setOnClickListener(v -> {
      boolean any = false;
      for (String n : all) if (!containsIgnoreCase(out, n) && ticked.contains(n.toLowerCase(java.util.Locale.ROOT))) any = true;
      for (String n : all) {
        if (containsIgnoreCase(out, n)) continue;
        if (any) ticked.remove(n.toLowerCase(java.util.Locale.ROOT));
        else ticked.add(n.toLowerCase(java.util.Locale.ROOT));
      }
      write.run();
      fill[0].run();
    });
    fill[0] = () -> {
      left.removeAllViews();
      right.removeAllViews();
      TextView outHead = new TextView(activity);
      outHead.setText(out.isEmpty() ? "Left out completely: none (\u2192 moves one here)" : "Left out completely");
      outHead.setTextSize(12);
      right.addView(outHead);
      for (final String n : all) {
        if (containsIgnoreCase(out, n)) continue;
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.CheckBox b = new android.widget.CheckBox(activity);
        b.setText(n);
        b.setTag("params-checklist:" + p.token + ":" + n);
        b.setChecked(ticked.contains(n.toLowerCase(java.util.Locale.ROOT)));
        b.setOnCheckedChangeListener((x, on) -> {
          if (on) ticked.add(n.toLowerCase(java.util.Locale.ROOT));
          else ticked.remove(n.toLowerCase(java.util.Locale.ROOT));
          write.run();
        });
        row.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView move = new TextView(activity);
        move.setText("\u2192");
        move.setTextSize(20);
        move.setPadding(16, 4, 16, 4);
        move.setTag("params-checklist-exclude:" + p.token + ":" + n);
        move.setContentDescription("Leave " + n + " out completely");
        move.setOnClickListener(v -> {
          out.add(n);
          write.run();
          fill[0].run();
        });
        row.addView(move);
        left.addView(row);
      }
      for (final String n : new java.util.ArrayList<String>(out)) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView back = new TextView(activity);
        back.setText("\u2190");
        back.setTextSize(20);
        back.setPadding(16, 4, 16, 4);
        back.setTag("params-checklist-include:" + p.token + ":" + n);
        back.setContentDescription("Put " + n + " back in the random selection");
        back.setOnClickListener(v -> {
          for (java.util.Iterator<String> it = out.iterator(); it.hasNext();) if (it.next().equalsIgnoreCase(n)) it.remove();
          write.run();
          fill[0].run();
        });
        row.addView(back);
        TextView name = new TextView(activity);
        name.setText(n);
        name.setTextSize(15);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        right.addView(row);
      }
    };
    fill[0].run();
    boolean any = false;
    for (String n : all) if (!containsIgnoreCase(out, n) && ticked.contains(n.toLowerCase(java.util.Locale.ROOT))) any = true;
    every.setText(any ? "Uncheck all" : "Check all");
    return col;
  }

  static boolean containsIgnoreCase(java.util.Collection<String> c, String s) {
    for (String x : c) if (x.equalsIgnoreCase(s)) return true;
    return false;
  }

  static void clipSay(Activity activity, String text) {
    clipSaid = text;
    android.widget.Toast.makeText(activity, text, android.widget.Toast.LENGTH_SHORT).show();
  }

  /** Export: the rows Save keeps, written into a file picked ("Prompt: ...", "Loras: ..."). */
  static void exportSection(final Activity activity, final String program, final List<ProgramParams.Param> ps, final EditText[] fields) {
    // Sections saved for the program: this entry, or all of them (asked).
    java.util.List<PromptVault.SogniSection> saved = java.util.Collections.emptyList();
    try {
      saved = PromptVault.open(activity.getFilesDir()).sogniSections(program);
    } catch (Exception ignored) {
      // none to offer
    }
    if (!saved.isEmpty()) {
      final java.util.List<PromptVault.SogniSection> all = saved;
      if (exportAll != null) {
        if (exportAll.booleanValue()) exportAllSections(activity, program, all);
        else exportEntry(activity, program, ps, fields);
        return;
      }
      lastExportAsk = new AlertDialog.Builder(activity)
          .setTitle(ParamsClip.EXPORT)
          .setMessage(ParamsClip.EXPORT_ASK)
          .setPositiveButton(ParamsClip.EXPORT_THIS, (d, w) -> exportEntry(activity, program, ps, fields))
          .setNeutralButton(ParamsClip.exportAllLabel(program, all.size()), (d, w) -> exportAllSections(activity, program, all))
          .setNegativeButton("Cancel", null)
          .show();
      return;
    }
    exportEntry(activity, program, ps, fields);
  }

  /** The tests: Export's answer when the program has saved sections (true: all of them), else asked; the question shown last. */
  static Boolean exportAll;
  static AlertDialog lastExportAsk;

  static void exportAllSections(Activity activity, String program, java.util.List<PromptVault.SogniSection> all) {
    writeExport(activity, ParamsClip.exportAllName(program), ParamsClip.exportAllText(program, all), "the " + all.size() + " " + program + " sections");
  }

  static void exportEntry(Activity activity, String program, List<ProgramParams.Param> ps, EditText[] fields) {
    java.util.Map<String, String> now = sectionFields(ps, fields);
    if (now.isEmpty()) {
      clipSay(activity, "Nothing to export: the prompt and the other rows are empty");
      return;
    }
    writeExport(activity, ParamsClip.exportName(program, now), ParamsClip.exportText(now), "the " + program + " section");
  }

  /** Export's file written: the one the tests give, else the system's save dialog (the name suggested). */
  static void writeExport(Activity activity, String name, String text, String what) {
    if (exportTo != null) {
      try {
        java.io.FileOutputStream out = new java.io.FileOutputStream(exportTo);
        try {
          out.write(text.getBytes("UTF-8"));
        } finally {
          out.close();
        }
        clipSay(activity, "Exported " + what + " into " + exportTo.getName());
      } catch (Exception ex) {
        clipSay(activity, "Could not export " + what + ": " + ex.getMessage());
      }
      return;
    }
    SaveText.save((MainActivity) activity, name, text);
  }

  /** The prompt's or LoRAs' Copy, Paste and Send buttons; `box` gives the row's field. */
  static List<View> clipButtons(final Activity activity, final String program, final String token, final java.util.function.Supplier<EditText> box) {
    final android.content.ClipboardManager clip = (android.content.ClipboardManager) activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
    android.widget.Button copy = clipButton(activity, ParamsClip.COPY, "params-copy:" + token);
    android.widget.Button paste = clipButton(activity, ParamsClip.PASTE, "params-paste:" + token);
    android.widget.Button send = clipButton(activity, ParamsClip.SEND, "params-send:" + token);
    copy.setOnClickListener(v -> {
      String text = box.get().getText().toString();
      if (text.trim().length() > 0) clip.setPrimaryClip(android.content.ClipData.newPlainText(ParamsClip.what(token), text));
      clipSay(activity, ParamsClip.copied(token, text));
    });
    paste.setOnClickListener(v -> {
      CharSequence got = clip.hasPrimaryClip() && clip.getPrimaryClip().getItemCount() > 0 ? clip.getPrimaryClip().getItemAt(0).coerceToText(activity) : null;
      if (got == null || got.toString().trim().isEmpty()) {
        clipSay(activity, "The clipboard has no text");
        return;
      }
      final String text = got.toString().trim();
      final EditText f = box.get();
      final Runnable put = () -> {
        f.setText(text);
        clipSay(activity, "Pasted into the " + ParamsClip.what(token));
      };
      if (f.getText().toString().trim().isEmpty()) put.run();
      else if (pasteReplace != null) {
        if (pasteReplace.booleanValue()) put.run();
      } else {
        lastClip = new AlertDialog.Builder(activity).setTitle("Paste").setMessage(ParamsClip.replaceAsk(token))
            .setPositiveButton("Replace", (d, w) -> put.run()).setNegativeButton("Cancel", null).show();
      }
    });
    send.setOnClickListener(v -> {
      final String text = box.get().getText().toString();
      if (text.trim().isEmpty()) {
        clipSay(activity, "No " + ParamsClip.what(token) + " to send");
        return;
      }
      final List<String> targets = ParamsClip.targets(program, token, s -> programTextOf(activity, s));
      if (targets.isEmpty()) {
        clipSay(activity, "No other Sogni program takes a " + ParamsClip.what(token));
        return;
      }
      final java.util.function.Consumer<String> go = target -> {
        final Runnable put = () -> {
          List<ProgramParams.Param> theirs = ProgramParams.parse(programTextOf(activity, target));
          store(activity, target, ParamsClip.put(theirs, load(activity, target), token, text));
          clipSay(activity, ParamsClip.sent(token, target));
        };
        if (sendYes != null) {
          if (sendYes.booleanValue()) put.run();
          return;
        }
        lastClip = new AlertDialog.Builder(activity).setTitle(ParamsClip.SEND_TITLE).setMessage(ParamsClip.sendAsk(token, target, text))
            .setPositiveButton("Send", (d, w) -> put.run()).setNegativeButton("Cancel", null).show();
      };
      if (sendTo != null) {
        if (targets.contains(sendTo)) go.accept(sendTo);
        else clipSay(activity, sendTo + " takes no " + ParamsClip.what(token));
        return;
      }
      String[] rows = new String[targets.size()];
      for (int i = 0; i < rows.length; i++) rows[i] = SogniSections.app(targets.get(i));
      lastClip = new AlertDialog.Builder(activity).setTitle(ParamsClip.SEND_TITLE).setItems(rows, (d, w) -> go.accept(targets.get(w)))
          .setNegativeButton("Cancel", null).show();
    });
    return java.util.Arrays.<View>asList(copy, paste, send);
  }

  /** A one-line field whose text is long (a folder's address): the cursor goes to its end when it is tapped or gets focus. */
  static void endOnTap(final EditText f) {
    f.setOnFocusChangeListener((v, has) -> {
      if (!has) return;
      f.setSelection(f.getText().length());
      f.post(() -> f.setSelection(f.getText().length()));
    });
    // (A tap on a field that has the focus already: to the end too, unless text is selected.)
    f.setOnClickListener(v -> {
      if (f.getSelectionStart() != f.getSelectionEnd()) return;
      f.setSelection(f.getText().length());
      f.post(() -> {
        if (f.getSelectionStart() == f.getSelectionEnd()) f.setSelection(f.getText().length());
      });
    });
  }

  static android.widget.Button clipButton(Activity activity, String symbol, String tag) {
    android.widget.Button b = new android.widget.Button(activity, null, android.R.attr.buttonStyleSmall);
    b.setText(symbol);
    b.setTag(tag);
    b.setAllCaps(false);
    b.setMinWidth(0);
    b.setMinimumWidth(0);
    // Narrow: the prompt row has Copy, Paste, Send, ★, G and SC after its label.
    b.setPadding(dp(activity, 5), 0, dp(activity, 5), 0);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    lp.leftMargin = dp(activity, 2);
    b.setLayoutParams(lp);
    return b;
  }

  /** A program's text for its Params (its bundled source); null when it is not there. */
  static String programTextOf(Activity activity, String program) {
    try {
      return PyJavHints.programText(program, new String(((MainActivity) activity).programMenus.read("Java", program), "UTF-8"), null);
    } catch (Exception ex) {
      return null;
    }
  }

  /** What Save or Browse sections said last, and the list shown last, for the tests. */
  static volatile String sectionSaid = "";
  static AlertDialog lastSections;

  /** The section rows' values now. */
  static java.util.Map<String, String> sectionFields(List<ProgramParams.Param> ps, EditText[] fields) {
    String[] now = new String[ps.size()];
    for (int i = 0; i < now.length; i++) now[i] = fields[i] == null || fields[i].getText() == null ? "" : fields[i].getText().toString();
    return SogniSections.fields(ps, now);
  }

  static void sectionSay(Activity activity, String text) {
    sectionSaid = text;
    android.widget.Toast.makeText(activity, text, android.widget.Toast.LENGTH_LONG).show();
  }

  /** Save: the rows kept as the program's section, unless the same one is saved already. True when they are saved now. */
  /** Save's overwrite question shown last (the tests). */
  static AlertDialog lastOverwrite;

  static boolean saveSection(final Activity activity, final String program, final List<ProgramParams.Param> ps, EditText[] fields) {
    final java.util.Map<String, String> now = sectionFields(ps, fields);
    if (now.isEmpty()) {
      sectionSay(activity, "Nothing to save: the prompt and the other rows are empty");
      return false;
    }
    try {
      final PromptVault vault = PromptVault.open(activity.getFilesDir());
      final String text = SogniSections.text(now);
      PromptVault.SogniSection same = vault.findSogniSection(program, text);
      if (same != null) {
        SogniSections.current(program, same);
        sectionSay(activity, "This section is saved already: " + SogniSections.label(same));
        return true;
      }
      // Entries that differ from the section loaded (or saved last): saved over it, or a new one through the section form.
      final PromptVault.SogniSection cur = SogniSections.current(vault, program);
      if (cur != null) {
        lastOverwrite = new AlertDialog.Builder(activity).setTitle(SogniSections.SAVE).setMessage(SogniSections.overwriteAsk(cur))
            .setPositiveButton(SogniSections.OVERWRITE, (d, w) -> {
              try {
                PromptVault.open(activity.getFilesDir()).updateSogniSection(cur.id, text);
                sectionSay(activity, "Saved over: " + SogniSections.label(cur));
              } catch (Exception ex) {
                sectionSay(activity, "Could not save the section: " + ex.getMessage());
              }
            })
            .setNeutralButton(SogniSections.SAVE_NEW, (d, w) -> saveAs(activity, program, ps, now))
            .setNegativeButton("Cancel", null).show();
        return false;
      }
      PromptVault.SogniSection sec = vault.addSogniSection(program, text);
      SogniSections.current(program, sec);
      sectionSay(activity, "Saved a " + program + " section: " + SogniSections.label(sec));
      return true;
    } catch (Exception ex) {
      sectionSay(activity, "Could not save the section: " + ex.getMessage());
      return false;
    }
  }

  /** Save held: Save as, the section form with the entries now (a new section, whatever was loaded). */
  static void saveAs(final Activity activity, final String program, final List<ProgramParams.Param> ps, EditText[] fields) {
    java.util.Map<String, String> now = sectionFields(ps, fields);
    if (now.isEmpty()) {
      sectionSay(activity, "Nothing to save: the prompt and the other rows are empty");
      return;
    }
    saveAs(activity, program, ps, now);
  }

  /** The section form with `now` filled in; OK adds it as a new section (the current one after). */
  static void saveAs(final Activity activity, final String program, final List<ProgramParams.Param> ps, final java.util.Map<String, String> now) {
    try {
      PromptVault vault = PromptVault.open(activity.getFilesDir());
      SectionCollection.Form init = SectionCollection.formOf(now);
      SectionCollectionScreen.form(activity, SectionCollection.ADD_SECTION, init, SectionCollection.lorasFor(vault, program, "", init),
          SectionCollection.groupPicks(vault, program), ps, f -> {
            try {
              String bad = SectionCollection.add(PromptVault.open(activity.getFilesDir()), program, f);
              if (bad != null) sectionSay(activity, bad);
              else {
                SogniSections.current(program, SectionCollection.lastAdded);
                sectionSay(activity, "Saved a " + program + " section: " + SogniSections.label(SectionCollection.lastAdded));
              }
            } catch (Exception ex) {
              sectionSay(activity, "Could not save the section: " + ex.getMessage());
            }
          });
    } catch (Exception ex) {
      sectionSay(activity, "Could not save the section: " + ex.getMessage());
    }
  }

  /** Browse sections: the program's saved sections; one picked fills the rows (the entries now saved first, when asked). */
  static void browseSections(final Activity activity, final String program, final List<ProgramParams.Param> ps, final EditText[] fields) {
    final List<PromptVault.SogniSection> all;
    try {
      all = PromptVault.open(activity.getFilesDir()).sogniSections(program);
    } catch (Exception ex) {
      sectionSay(activity, "Could not read the sections: " + ex.getMessage());
      return;
    }
    if (all.isEmpty()) {
      sectionSay(activity, "No " + program + " sections yet: Save keeps the entries as one");
      return;
    }
    // Search (the header): the sections that contain the term, or don't (* and ? wildcards).
    final List<PromptVault.SogniSection> kept = SogniSections.search(all, searchTerm, searchContains);
    // As Section Collection has them: each group (A to Z, then No group) and its sections under it; a tap on a
    // group closes it (or opens it again), held it lists its sections apart.
    final List<SogniSections.Group> groups = SogniSections.groups(kept);
    final List<Object> items = new ArrayList<Object>();
    List<String> labels = new ArrayList<String>();
    for (SogniSections.Group g : groups) {
      boolean shut = closedGroups.contains(groupKey(g));
      items.add(g);
      labels.add((shut ? "\u25b8 " : "\u25be ") + SogniSections.groupMarks(g) + g.lead + " (" + g.sections.size() + ")");
      if (shut) continue;
      for (PromptVault.SogniSection sec : g.sections) {
        items.add(sec);
        labels.add("      " + SogniSections.label(sec));
      }
    }
    String[] rows = labels.toArray(new String[0]);
    lastSections = new AlertDialog.Builder(activity).setCustomTitle(searchHeader(activity, program, ps, fields, kept.size(), all))
        .setItems(rows, (d, w) -> {
          Object r = items.get(w);
          if (r instanceof PromptVault.SogniSection) {
            showSection(activity, program, ps, fields, (PromptVault.SogniSection) r);
            return;
          }
          SogniSections.Group g = (SogniSections.Group) r;
          if (!closedGroups.remove(groupKey(g))) closedGroups.add(groupKey(g));
          browseSections(activity, program, ps, fields);
        })
        .setNeutralButton("Delete\u2026", (d, w) -> deleteSections(activity, program, all))
        .setNegativeButton("Cancel", null).show();
    // A list dialog keeps the keyboard from its views (ALT_FOCUSABLE_IM): let the search term have it.
    if (lastSections.getWindow() != null) {
      lastSections.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
          | android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
      lastSections.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
          | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
    }
    // Held: a group's sections; a section of its own, Load, Edit section, Remove section, Add to group….
    final AlertDialog list = lastSections;
    list.getListView().setOnItemLongClickListener((parent, view, position, id) -> {
      list.dismiss();
      Object r = items.get(position);
      if (r instanceof PromptVault.SogniSection) {
        sectionMenu(activity, program, ps, fields, (PromptVault.SogniSection) r);
        return true;
      }
      groupSections(activity, program, ps, fields, (SogniSections.Group) r);
      return true;
    });
  }

  /** Browse sections' groups closed (a tap on one), by name, while the app runs: the others are open. */
  static final java.util.Set<String> closedGroups = new java.util.HashSet<String>();

  static String groupKey(SogniSections.Group g) {
    return g.none ? "" : g.lead.toLowerCase(java.util.Locale.ROOT);
  }

  /** Browse sections' search: its term and way (Contains or Doesn't contain), kept while the app runs. */
  static String searchTerm = "";
  static boolean searchContains = true;

  /**
   * Browse sections' header: its title, then Search (a magnifying glass), Contains / Doesn't contain and
   * the term; Search (or the keyboard's Search) lists the sections again with them.
   */
  static View searchHeader(final Activity activity, final String program, final List<ProgramParams.Param> ps, final EditText[] fields, int found, List<PromptVault.SogniSection> all) {
    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(activity, 20), dp(activity, 16), dp(activity, 16), dp(activity, 4));
    TextView title = new TextView(activity);
    title.setText(SogniSections.BROWSE + " \u00b7 " + program);
    title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 20);
    // SC: Section Collection (the sections in groups); Browse sections lists them again after it closes.
    LinearLayout top = new LinearLayout(activity);
    top.setOrientation(LinearLayout.HORIZONTAL);
    top.setGravity(android.view.Gravity.CENTER_VERTICAL);
    top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    android.widget.Button sc = new android.widget.Button(activity);
    sc.setText(SectionCollection.BUTTON);
    sc.setTag("sections-collection");
    sc.setAllCaps(false);
    sc.setContentDescription(SectionCollection.BUTTON_TIP);
    sc.setOnClickListener(v -> {
      if (lastSections != null) lastSections.dismiss();
      SectionCollectionScreen.show(activity, program, load(activity, program + ".java") == null ? "" : SectionCollection.lorasIn(load(activity, program + ".java")), ps,
          () -> browseSections(activity, program, ps, fields));
    });
    top.addView(sc);
    box.addView(top);
    LinearLayout row = new LinearLayout(activity);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(android.view.Gravity.CENTER_VERTICAL);
    android.widget.ImageButton go = new android.widget.ImageButton(activity);
    go.setTag("sections-search");
    go.setImageResource(android.R.drawable.ic_menu_search);
    go.setContentDescription(SogniSections.SEARCH);
    final android.widget.Spinner how = new android.widget.Spinner(activity);
    how.setTag("sections-search-how");
    // Small text, so the term has the row's room (the list opens with the full words).
    android.widget.ArrayAdapter<String> ways = new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_item,
        new String[] {SogniSections.CONTAINS, SogniSections.NOT_CONTAINS}) {
      @Override
      public View getView(int position, View convertView, android.view.ViewGroup parent) {
        View v = super.getView(position, convertView, parent);
        if (v instanceof TextView) {
          ((TextView) v).setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
          v.setPadding(dp(activity, 2), 0, 0, 0);
        }
        return v;
      }
    };
    ways.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    how.setAdapter(ways);
    how.setSelection(searchContains ? 0 : 1);
    final EditText term = new EditText(activity);
    term.setTag("sections-search-term");
    term.setSingleLine(true);
    term.setHint("Search term (* ?)");
    term.setText(searchTerm);
    term.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
    term.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
    final Runnable run = () -> {
      searchTerm = term.getText().toString().trim();
      searchContains = how.getSelectedItemPosition() == 0;
      if (lastSections != null) lastSections.dismiss();
      browseSections(activity, program, ps, fields);
    };
    go.setOnClickListener(v -> run.run());
    term.setOnEditorActionListener((v, action, ev) -> {
      run.run();
      return true;
    });
    // The search button, the way (Contains / Doesn't contain) small, and the term with the rest of the row.
    row.addView(go, new LinearLayout.LayoutParams(dp(activity, 40), dp(activity, 40)));
    row.addView(how, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    row.addView(term, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    box.addView(row);
    TextView said = new TextView(activity);
    said.setTag("sections-search-found");
    said.setText(SogniSections.searchSaid(found, all.size(), searchTerm, searchContains) + SogniSections.groupsNote(all));
    said.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
    box.addView(said);
    return box;
  }

  /** A group's sections listed (for the tests). */
  static AlertDialog lastGroup, lastSectionShown;

  /** A group's sections, the newest first: a tap shows one fully; held, Load, Edit section, Remove section. */
  static void groupSections(final Activity activity, final String program, final List<ProgramParams.Param> ps, final EditText[] fields, final SogniSections.Group g) {
    String[] rows = new String[g.sections.size()];
    for (int i = 0; i < rows.length; i++) rows[i] = SogniSections.label(g.sections.get(i));
    lastGroup = new AlertDialog.Builder(activity).setTitle(g.lead)
        .setItems(rows, (d, w) -> showSection(activity, program, ps, fields, g.sections.get(w)))
        .setNeutralButton("Back", (d, w) -> browseSections(activity, program, ps, fields))
        .setNegativeButton("Cancel", null).show();
    final AlertDialog list = lastGroup;
    list.getListView().setOnItemLongClickListener((parent, view, position, id) -> {
      list.dismiss();
      sectionMenu(activity, program, ps, fields, g.sections.get(position));
      return true;
    });
  }

  /** A section shown fully (its entries, a line each): Load, Edit or remove…, Close. */
  static void showSection(final Activity activity, final String program, final List<ProgramParams.Param> ps, final EditText[] fields, final PromptVault.SogniSection sec) {
    TextView text = new TextView(activity);
    text.setTag("section-full-text");
    text.setText(SogniSections.full(sec));
    text.setTextIsSelectable(true);
    text.setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), dp(activity, 8));
    android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
    scroll.addView(text);
    lastSectionShown = new AlertDialog.Builder(activity).setTitle(SogniSections.label(sec)).setView(scroll)
        .setPositiveButton(SogniSections.LOAD, (d, w) -> pickSection(activity, program, ps, fields, sec))
        .setNeutralButton("Edit or remove\u2026", (d, w) -> sectionMenu(activity, program, ps, fields, sec))
        .setNegativeButton("Close", null).show();
    // ☆ after Edit or remove…: marks the section a favourite (★) or not, the dialog kept open.
    final AlertDialog shown = lastSectionShown;
    android.widget.Button edit = shown.getButton(AlertDialog.BUTTON_NEUTRAL);
    if (edit != null && edit.getParent() instanceof android.view.ViewGroup) {
      android.view.ViewGroup bar = (android.view.ViewGroup) edit.getParent();
      final android.widget.Button star = new android.widget.Button(activity, null, android.R.attr.buttonBarButtonStyle);
      star.setTag("section-star");
      star.setText(SogniSections.star(sec));
      star.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 22);
      star.setMinWidth(0);
      star.setMinimumWidth(dp(activity, 48));
      star.setOnClickListener(v -> {
        markSection(activity, sec, !sec.favourite, sec.fin);
        star.setText(SogniSections.star(sec));
        shown.setTitle(SogniSections.label(sec));
      });
      bar.addView(star, bar.indexOfChild(edit) + 1, new LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
    }
  }

  /** A section's favourite and final marks saved (said when they could not be). */
  static void markSection(Activity activity, PromptVault.SogniSection sec, boolean favourite, boolean fin) {
    try {
      PromptVault.open(activity.getFilesDir()).markSogniSection(sec.id, favourite, fin);
      sec.favourite = favourite;
      sec.fin = fin;
      sectionSaid = (favourite ? "Favourite: " : fin ? "Final: " : "Marks removed: ") + SogniSections.label(sec);
    } catch (Exception ex) {
      sectionSay(activity, "Could not mark the section: " + ex.getMessage());
    }
  }

  /** A section's long-press menu shown last, and Edit section's / Remove section's dialog (for the tests). */
  static AlertDialog lastSectionMenu, lastSectionEdit;

  static void sectionMenu(final Activity activity, final String program, final List<ProgramParams.Param> ps, final EditText[] fields, final PromptVault.SogniSection sec) {
    List<String> menu = new ArrayList<String>(java.util.Arrays.asList(SogniSections.LOAD, SogniSections.EDIT, SogniSections.REMOVE,
        sec.fin ? SogniSections.UNFINAL : SogniSections.FINAL, sec.favourite ? SogniSections.UNFAVOURITE : SogniSections.FAVOURITE, SogniSections.ADD_GROUP));
    if (sec.group != null && sec.group.length() > 0) menu.add(SogniSections.UNGROUP);
    String[] items = menu.toArray(new String[0]);
    lastSectionMenu = new AlertDialog.Builder(activity).setTitle(SogniSections.label(sec)).setItems(items, (d, w) -> {
      if (w == 0) pickSection(activity, program, ps, fields, sec);
      else if (w == 1) editSection(activity, program, ps, fields, sec);
      else if (w == 2) removeSection(activity, program, ps, fields, sec);
      else if (w == 5) addToGroup(activity, program, ps, fields, sec);
      else {
        // Final (F), favourite (★) or out of its group: done, and the list shown again.
        if (w == 3) markSection(activity, sec, sec.favourite, !sec.fin);
        else if (w == 4) markSection(activity, sec, !sec.favourite, sec.fin);
        else groupSection(activity, sec, "");
        browseSections(activity, program, ps, fields);
      }
    }).setNegativeButton("Cancel", null).show();
  }

  /** Add to group…'s list (the program's groups and New group…) and New group's name dialog (for the tests). */
  static AlertDialog lastGroupPick, lastGroupName;

  /** Add to group…: one of the program's groups, or New group… (its name asked); the list shown again. */
  static void addToGroup(final Activity activity, final String program, final List<ProgramParams.Param> ps, final EditText[] fields, final PromptVault.SogniSection sec) {
    List<String> names;
    try {
      names = SogniSections.groupNames(PromptVault.open(activity.getFilesDir()).sogniSections(program));
    } catch (Exception ex) {
      names = new ArrayList<String>();
    }
    final List<String> rows = new ArrayList<String>(names);
    rows.remove(sec.group == null ? "" : sec.group);
    rows.add(SogniSections.NEW_GROUP);
    lastGroupPick = new AlertDialog.Builder(activity).setTitle(SogniSections.ADD_GROUP).setItems(rows.toArray(new String[0]), (d, w) -> {
      if (w < rows.size() - 1) {
        groupSection(activity, sec, rows.get(w));
        browseSections(activity, program, ps, fields);
        return;
      }
      final EditText name = new EditText(activity);
      name.setTag("section-group-name");
      name.setSingleLine(true);
      name.setHint(SogniSections.GROUP_NAME);
      LinearLayout box = new LinearLayout(activity);
      box.setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), 0);
      box.addView(name, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
      lastGroupName = new AlertDialog.Builder(activity).setTitle(SogniSections.NEW_GROUP).setView(box)
          .setPositiveButton("Add", (d2, w2) -> {
            String n = name.getText().toString().trim();
            if (n.length() > 0) groupSection(activity, sec, n);
            browseSections(activity, program, ps, fields);
          })
          .setNegativeButton("Cancel", (d2, w2) -> browseSections(activity, program, ps, fields)).show();
    }).setNegativeButton("Cancel", (d, w) -> browseSections(activity, program, ps, fields)).show();
  }

  /** The prompt row's ★ and G last made, and G's group list (for the tests). */
  static android.widget.Button lastStar, lastGroupButton;
  static AlertDialog lastRowGroupPick;

  /** The prompt row's ★ (the entries now as a favourite section; again, not one) and G (as a section in a group). */
  static List<View> markButtons(final Activity activity, final String app, final List<ProgramParams.Param> ps, final EditText[] fields) {
    final android.widget.Button star = clipButton(activity, SogniSections.STAR_OFF, "params-star");
    final android.widget.Button group = clipButton(activity, SogniSections.GROUP_BUTTON, "params-group");
    // Its mark once the rows are filled (they are made after the label).
    // (Looked up off the screen's thread: the first look at tens of thousands of sections made each one's key, the screen
    // waiting for it until Android said Pulsekit was not responding.)
    star.post(() -> {
      final java.util.Map<String, String> now = sectionFields(ps, fields);
      new Thread(() -> {
        String mark;
        try {
          mark = SogniSections.starNow(PromptVault.open(activity.getFilesDir()), app, now);
        } catch (Exception ignored) {
          mark = SogniSections.STAR_OFF;
        }
        final String m = mark;
        activity.runOnUiThread(() -> star.setText(m));
      }, "pulsekit-star").start();
    });
    star.setOnClickListener(v -> {
      java.util.Map<String, String> now = sectionFields(ps, fields);
      if (now.isEmpty()) {
        sectionSay(activity, "Nothing to mark: the prompt and the other rows are empty");
        return;
      }
      star.setEnabled(false);
      new Thread(() -> {
        PromptVault.SogniSection found = null;
        String bad = null;
        try {
          found = SogniSections.sectionOf(PromptVault.open(activity.getFilesDir()), app, now);
        } catch (Exception ex) {
          bad = ex.getMessage();
        }
        final PromptVault.SogniSection sec = found;
        final String err = bad;
        activity.runOnUiThread(() -> {
          star.setEnabled(true);
          if (sec == null) {
            sectionSay(activity, "Could not save the section: " + err);
            return;
          }
          markSection(activity, sec, !sec.favourite, sec.fin);
          star.setText(SogniSections.star(sec));
          sectionSay(activity, sectionSaid);
        });
      }, "pulsekit-star-mark").start();
    });
    group.setOnClickListener(v -> {
      java.util.Map<String, String> now = sectionFields(ps, fields);
      if (now.isEmpty()) {
        sectionSay(activity, "Nothing to put in a group: the prompt and the other rows are empty");
        return;
      }
      group.setEnabled(false);
      new Thread(() -> {
        PromptVault.SogniSection found = null;
        List<String> got = null;
        String bad = null;
        try {
          PromptVault vault = PromptVault.open(activity.getFilesDir());
          found = SogniSections.sectionOf(vault, app, now);
          got = SogniSections.groupNames(vault.sogniSections(app));
        } catch (Exception ex) {
          bad = ex.getMessage();
        }
        final PromptVault.SogniSection sec0 = found;
        final List<String> names0 = got;
        final String err = bad;
        activity.runOnUiThread(() -> {
          group.setEnabled(true);
          if (sec0 == null) sectionSay(activity, "Could not save the section: " + err);
          else groupPick(activity, sec0, names0);
        });
      }, "pulsekit-group-mark").start();
    });
    lastStar = star;
    lastGroupButton = group;
    return java.util.Arrays.<View>asList(star, group);
  }

  /** G's list: the program's groups, New group, Ungroup; the section put into the one picked. */
  static void groupPick(final Activity activity, final PromptVault.SogniSection sec, final List<String> names) {
    {
      final List<String> rows = new ArrayList<String>(names);
      rows.remove(sec.group == null ? "" : sec.group);
      rows.add(SogniSections.NEW_GROUP);
      if (sec.group != null && sec.group.length() > 0) rows.add(SogniSections.UNGROUP);
      lastRowGroupPick = new AlertDialog.Builder(activity).setTitle(SogniSections.ADD_GROUP).setItems(rows.toArray(new String[0]), (d, w) -> {
        String pick = rows.get(w);
        if (pick.equals(SogniSections.UNGROUP)) {
          groupSection(activity, sec, "");
          sectionSay(activity, sectionSaid);
        } else if (!pick.equals(SogniSections.NEW_GROUP)) {
          groupSection(activity, sec, pick);
          sectionSay(activity, sectionSaid);
        } else {
          final EditText nameBox = new EditText(activity);
          nameBox.setTag("section-group-name");
          nameBox.setSingleLine(true);
          nameBox.setHint(SogniSections.GROUP_NAME);
          LinearLayout boxL = new LinearLayout(activity);
          boxL.setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), 0);
          boxL.addView(nameBox, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
          lastGroupName = new AlertDialog.Builder(activity).setTitle(SogniSections.NEW_GROUP).setView(boxL)
              .setPositiveButton("Add", (d2, w2) -> {
                String n = nameBox.getText().toString().trim();
                if (n.length() > 0) {
                  groupSection(activity, sec, n);
                  sectionSay(activity, sectionSaid);
                }
              }).setNegativeButton("Cancel", null).show();
        }
      }).setNegativeButton("Cancel", null).show();
    }
  }

  /** A section added to a group by name ("" takes it out). */
  static void groupSection(Activity activity, PromptVault.SogniSection sec, String group) {
    try {
      PromptVault.open(activity.getFilesDir()).groupSogniSection(sec.id, group);
      sec.group = group;
      sectionSaid = (group.length() > 0 ? "In group " + group + ": " : "Out of its group: ") + SogniSections.label(sec);
    } catch (Exception ex) {
      sectionSay(activity, "Could not change its group: " + ex.getMessage());
    }
  }

  /** Edit section: its entries, a line each ("Prompt: ...", "Loras: ..."); Save keeps them. */
  static void editSection(final Activity activity, final String program, final List<ProgramParams.Param> ps, final EditText[] fields, final PromptVault.SogniSection sec) {
    final EditText text = new EditText(activity);
    text.setTag("section-edit-text");
    text.setText(sec.text.trim());
    text.setMinLines(4);
    text.setGravity(android.view.Gravity.TOP);
    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(activity, 20), dp(activity, 8), dp(activity, 20), 0);
    box.addView(text);
    lastSectionEdit = new AlertDialog.Builder(activity).setTitle(SogniSections.EDIT).setView(box)
        .setPositiveButton("Save", (d, w) -> {
          String now = text.getText().toString().trim() + "\n";
          String problem = SogniSections.editProblem(now);
          if (problem != null) {
            sectionSay(activity, "Not saved: " + problem);
            return;
          }
          try {
            PromptVault.open(activity.getFilesDir()).updateSogniSection(sec.id, now);
            sec.text = now;
            sectionSay(activity, "Saved: " + SogniSections.label(sec));
          } catch (Exception ex) {
            sectionSay(activity, "Could not save the section: " + ex.getMessage());
          }
          browseSections(activity, program, ps, fields);
        })
        .setNegativeButton("Cancel", (d, w) -> browseSections(activity, program, ps, fields)).show();
  }

  /** Remove section: asked first. */
  static void removeSection(final Activity activity, final String program, final List<ProgramParams.Param> ps, final EditText[] fields, final PromptVault.SogniSection sec) {
    lastSectionEdit = new AlertDialog.Builder(activity).setTitle(SogniSections.REMOVE).setMessage(SogniSections.removeAsk(sec))
        .setPositiveButton("Remove", (d, w) -> {
          try {
            PromptVault.open(activity.getFilesDir()).deleteSogniSection(sec.id);
            sectionSay(activity, "Removed: " + SogniSections.label(sec));
          } catch (Exception ex) {
            sectionSay(activity, "Could not remove it: " + ex.getMessage());
          }
        })
        .setNegativeButton("Cancel", null).show();
  }

  static void pickSection(final Activity activity, final String program, final List<ProgramParams.Param> ps, final EditText[] fields, final PromptVault.SogniSection sec) {
    java.util.Map<String, String> now = sectionFields(ps, fields);
    boolean saved;
    try {
      saved = now.isEmpty() || PromptVault.open(activity.getFilesDir()).findSogniSection(program, SogniSections.text(now)) != null;
    } catch (Exception ex) {
      saved = false;
    }
    if (saved) {
      loadSection(activity, ps, fields, sec);
      return;
    }
    lastSections = new AlertDialog.Builder(activity).setTitle(SogniSections.BROWSE).setMessage(SogniSections.ASK)
        .setPositiveButton(SogniSections.SAVE_FIRST, (d, w) -> {
          if (saveSection(activity, program, ps, fields)) loadSection(activity, ps, fields, sec);
        })
        .setNeutralButton(SogniSections.DONT_SAVE, (d, w) -> loadSection(activity, ps, fields, sec))
        .setNegativeButton("Cancel", null).show();
  }

  /** The section's entries into the rows; the kept rows it does not set emptied. */
  static void loadSection(Activity activity, List<ProgramParams.Param> ps, EditText[] fields, PromptVault.SogniSection sec) {
    java.util.Map<String, String> f = SogniSections.read(sec.text);
    for (int i = 0; i < ps.size() && i < fields.length; i++) {
      if (fields[i] == null || !SogniSections.kept(ps.get(i))) continue;
      String v = f.get(ps.get(i).token);
      fields[i].setText(v == null ? "" : v);
    }
    SogniSections.current(sec.app, sec);
    sectionSay(activity, "Loaded: " + SogniSections.label(sec));
  }

  /** Run sections… as a button: what `run` holds when pressed. */
  static android.widget.Button runSectionsButton(Activity activity, final Runnable[] run) {
    android.widget.Button b = new android.widget.Button(activity);
    b.setText(SogniSections.RUN);
    b.setTag("params-run-sections");
    b.setAllCaps(false);
    b.setOnClickListener(v -> {
      if (run[0] != null) run[0].run();
    });
    return b;
  }

  /** Run sections…' picker shown last, and the tests' answer (the sections in, the indexes to run out; null: asked). */
  static AlertDialog lastRunPick, lastRunFull;
  static java.util.function.Function<List<PromptVault.SogniSection>, int[]> runSectionsAnswer;

  /** Run sections…' picker: the program's sections ticked by hand, or by favourites or a group; `go` gets the ones ticked. */
  static void pickRunSections(final Activity activity, final String app, final java.util.function.Consumer<List<PromptVault.SogniSection>> go) {
    final List<PromptVault.SogniSection> all;
    try {
      all = PromptVault.open(activity.getFilesDir()).sogniSections(app);
    } catch (Exception ex) {
      sectionSay(activity, "Could not read the sections: " + ex.getMessage());
      return;
    }
    if (all.isEmpty()) {
      sectionSay(activity, SogniSections.RUN_NONE);
      return;
    }
    if (runSectionsAnswer != null) {
      int[] idx = runSectionsAnswer.apply(all);
      if (idx == null) return;
      List<PromptVault.SogniSection> out = new java.util.ArrayList<PromptVault.SogniSection>();
      for (int i : idx) if (i >= 0 && i < all.size()) out.add(all.get(i));
      if (!out.isEmpty()) go.accept(out);
      return;
    }
    final String[] rows = new String[all.size()];
    final boolean[] on = new boolean[all.size()];
    for (int i = 0; i < rows.length; i++) {
      PromptVault.SogniSection sec = all.get(i);
      String g = sec.group == null || sec.group.trim().isEmpty() ? "" : "  [" + sec.group.trim() + "]";
      rows[i] = SogniSections.marks(sec) + SogniSections.label(sec) + g;
    }
    final List<String> picks = SogniSections.runPicks(all);
    final AlertDialog[] dlg = new AlertDialog[1];
    dlg[0] = new AlertDialog.Builder(activity).setTitle(SogniSections.RUN + " \u00b7 " + app)
        .setMultiChoiceItems(rows, on, (d, w, checked) -> on[w] = checked)
        .setPositiveButton("Run", (d, w) -> {
          List<PromptVault.SogniSection> out = new java.util.ArrayList<PromptVault.SogniSection>();
          for (int i = 0; i < on.length; i++) if (on[i]) out.add(all.get(i));
          if (out.isEmpty()) sectionSay(activity, "Run sections: no section ticked");
          else go.accept(out);
        })
        .setNeutralButton("Pick\u2026", null)
        .setNegativeButton("Cancel", null).show();
    lastRunPick = dlg[0];
    // Held: the section shown whole.
    dlg[0].getListView().setOnItemLongClickListener((parent, view, position, id) -> {
      lastRunFull = new AlertDialog.Builder(activity).setTitle(SogniSections.label(all.get(position))).setMessage(SogniSections.full(all.get(position)))
          .setPositiveButton("Close", null).show();
      return true;
    });
    // Pick…: none, the favourites or a group ticked at once.
    dlg[0].getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> new AlertDialog.Builder(activity).setTitle(SogniSections.RUN_ASK)
        .setItems(picks.toArray(new String[0]), (d2, w2) -> {
          boolean[] now = SogniSections.runPicked(all, picks.get(w2));
          android.widget.ListView lv = dlg[0].getListView();
          for (int i = 0; i < on.length; i++) {
            on[i] = now[i];
            lv.setItemChecked(i, now[i]);
          }
        }).setNegativeButton("Cancel", null).show());
  }

  static void deleteSections(final Activity activity, final String program, final List<PromptVault.SogniSection> all) {
    String[] rows = new String[all.size()];
    for (int i = 0; i < rows.length; i++) rows[i] = SogniSections.label(all.get(i));
    lastSections = new AlertDialog.Builder(activity).setTitle("Delete a " + program + " section").setItems(rows, (d, w) -> {
      try {
        PromptVault.open(activity.getFilesDir()).deleteSogniSection(all.get(w).id);
        sectionSay(activity, "Deleted: " + rows[w]);
      } catch (Exception ex) {
        sectionSay(activity, "Could not delete it: " + ex.getMessage());
      }
    }).setNegativeButton("Cancel", null).show();
  }

  /**
   * A file or folder switch's Use box, first in its row (ticked: the file is in the run; unticked:
   * it stays chosen, greyed, and the run leaves it out). Other rows are left as they are.
   */
  static void useBox(Activity activity, ProgramParams.Param p, int i, LinearLayout row, final TextView chosen, android.widget.CheckBox[] uses, java.util.Set<String> off) {
    if (!ProgramParams.canTurnOff(p)) return;
    final android.widget.CheckBox use = new android.widget.CheckBox(activity);
    use.setText("Use");
    use.setTag("params-use:" + p.token);
    use.setChecked(!off.contains(p.token));
    chosen.setAlpha(use.isChecked() ? 1f : 0.4f);
    android.widget.CompoundButton.OnCheckedChangeListener dim = (b, on) -> chosen.setAlpha(on ? 1f : 0.4f);
    use.setOnCheckedChangeListener(dim);
    use.setTag(R_USE_LISTENER, dim);
    uses[i] = use;
    row.addView(use, 0);
  }

  /** (A key for the Use box's own listener, kept on it for a later one to call too.) */
  static final int R_USE_LISTENER = 0x7f0b0f01;

  static android.widget.CompoundButton.OnCheckedChangeListener usesListener(android.view.View box) {
    Object o = box.getTag(R_USE_LISTENER);
    return o instanceof android.widget.CompoundButton.OnCheckedChangeListener ? (android.widget.CompoundButton.OnCheckedChangeListener) o : null;
  }

  /** The Params dialog shown last, and the program it is for. */
  static AlertDialog shown;
  static String shownFor;

  /** Another program loaded: its Params (still open under the Media browser Choose file opened) close. */
  static void closeOthers(String program) {
    AlertDialog d = shown;
    if (d != null && d.isShowing() && shownFor != null && !shownFor.equals(program)) d.dismiss();
  }

  /** Recent prompts' list shown last, for the tests. */
  static AlertDialog lastRecent;

  /** The Preview shown last, for the tests. */
  static AlertDialog lastParamsPreview;

  /** A thumbnail of the picture at path, in a small dialog (the file's name as its title). */
  static void previewPicture(Activity activity, String path) {
    previewPicture(activity, path, null);
  }

  /**
   * Crop on a picture row: the picture in the Preview with the crop frame on; the crop's long press
   * has Use the crop in this row (one that needs upscaling is asked Upscale first / Use as it is / Cancel), Save as…, Upscale.
   */
  static void cropPicture(MainActivity app, String path, RefBrowser.Picked row) {
    previewPicture(app, path, row);
  }

  /** The crop's actions on a Params row: the picture's bytes, the row, the Preview closed when the row is filled. */
  static final class RowCrop implements CropLayer.Actions, CropLayer.Fills {
    final MainActivity app;
    final byte[] bytes;
    final RefBrowser.Picked row;
    AlertDialog dialog;

    RowCrop(MainActivity app, byte[] bytes, RefBrowser.Picked row) {
      this.app = app;
      this.bytes = bytes;
      this.row = row;
    }

    public android.graphics.Bitmap cut(CropBox at) throws Exception {
      return CropLayer.cutBytes(this.bytes, at);
    }

    public String save(String name, byte[] png) throws Exception {
      String where = ArtJava.publish(this.app, name, png);
      if (where == null) throw new java.io.IOException("Download takes no file named " + name);
      return "Saved the crop as " + where;
    }

    public void upscale(String name, byte[] png) {
      RefImages.upscale(this.app, name, png, this.dialog, null);
    }

    public void fill(String name, byte[] png) {
      RefImages.forRow(this.app, name, png, this.dialog, null, this.row);
    }
  }

  /** As above; with `row` (Crop on a picture row) the crop frame is on from the start and its crop can fill the row. */
  static void previewPicture(Activity activity, String path, RefBrowser.Picked row) {
    previewPicture(activity, path, row, null);
  }

  /** As above; `crop` (a Params row's Preview): the Crop button, and the note on upscaling or cropping. */
  static void previewPicture(Activity activity, String path, RefBrowser.Picked row, Runnable crop) {
    // Picked from the library and gone from the temp folder since: written again first.
    try {
      InputOrigins.restore(activity.getFilesDir(), path, PromptVault.open(activity.getFilesDir()));
    } catch (Exception ignored) {
      // said below when it cannot be read
    }
    android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
    bounds.inJustDecodeBounds = true;
    android.graphics.BitmapFactory.decodeFile(path, bounds);
    int target = dp(activity, 280);
    int sample = 1;
    while (bounds.outWidth / (sample * 2) >= target && bounds.outHeight / (sample * 2) >= target) sample *= 2;
    android.graphics.BitmapFactory.Options opts = new android.graphics.BitmapFactory.Options();
    opts.inSampleSize = sample;
    android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeFile(path, opts);
    AlertDialog.Builder dialog = new AlertDialog.Builder(activity).setTitle(fileLabel(path)).setPositiveButton("Close", null);
    if (bitmap == null) {
      dialog.setMessage(new java.io.File(path).isFile() ? "The picture could not be read." : "The picture is not there any more (the phone emptied Pulsekit's temp folder): pick it again.");
    } else {
      android.widget.ImageView image = new android.widget.ImageView(activity);
      image.setTag("params-preview-image");
      image.setAdjustViewBounds(true);
      image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
      image.setMaxHeight(target);
      image.setPadding(dp(activity, 16), dp(activity, 12), dp(activity, 16), 0);
      image.setImageBitmap(bitmap);
      dialog.setMessage(bounds.outWidth + " \u00d7 " + bounds.outHeight);
      if (row != null && activity instanceof MainActivity) {
        // Crop: the frame over the picture (cut from the file at its full size).
        byte[] bytes = null;
        try {
          java.io.FileInputStream in = new java.io.FileInputStream(path);
          try {
            java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) all.write(buf, 0, n);
            bytes = all.toByteArray();
          } finally {
            in.close();
          }
        } catch (Exception ex) {
          bytes = null;
        }
        if (bytes != null) {
          android.widget.FrameLayout holder = new android.widget.FrameLayout(activity);
          holder.addView(image, new android.widget.FrameLayout.LayoutParams(-1, -2));
          RowCrop actions = new RowCrop((MainActivity) activity, bytes, row);
          CropLayer layer = CropLayer.over(activity, holder, image, fileLabel(path), actions);
          dialog.setView(holder);
          lastParamsPreview = dialog.show();
          actions.dialog = lastParamsPreview;
          layer.start();
          return;
        }
      }
      dialog.setView(image);
      if (activity instanceof MainActivity) {
        // Upscale: ImageUpscaler with this picture, its Params open; Return opens this program's Params again.
        final MainActivity app = (MainActivity) activity;
        dialog.setNeutralButton(UPSCALE_PREVIEW, (d, w) -> upscalePreview(app, path));
        // Crop: the picture with the crop frame on; its long press has Use the crop in this row.
        if (crop != null) dialog.setNegativeButton(CROP_PREVIEW, (d, w) -> crop.run());
        // Not 4:7, or smaller than the picture ImageUpscaler made last: said under its size.
        String note = previewNote(activity, path);
        if (note != null) dialog.setMessage(bounds.outWidth + " \u00d7 " + bounds.outHeight + "\n" + note);
      }
    }
    lastParamsPreview = dialog.show();
  }

  static final String UPSCALE_PREVIEW = "Upscale";

  static final String CROP_PREVIEW = "Crop";

  /** Preview's note for the picture (UpscaleCheck.previewNote): why upscaling or cropping could be needed, or null. */
  static String previewNote(Activity activity, String path) {
    try {
      InputOrigins.restore(activity.getFilesDir(), path, PromptVault.open(activity.getFilesDir()));
    } catch (Exception ignored) {
      // asked of what is there
    }
    try {
      java.io.File f = new java.io.File(path);
      if (!f.isFile()) return null;
      return UpscaleCheck.previewNote(activity.getFilesDir(), f.getName(), MediaDir.head(f));
    } catch (Exception ex) {
      return null;
    }
  }

  /**
   * Preview's Upscale: the Params closed (what was picked kept), then ImageUpscaler with the picture as
   * its input, its Params open; Return to the program opens its Params again.
   */
  static void upscalePreview(final MainActivity app, String path) {
    final String program = app.pyName;
    // Cancelled (as Back does): what was picked is saved.
    AlertDialog d = shown;
    if (d != null && d.isShowing()) d.cancel();
    app.openKitView("py");
    app.programMenus.selectProgram("Java", "ImageUpscaler.java");
    app.pyJav.pkUseInputPath(path);
    if (program != null) app.pyJav.pkSetReturn("Return to " + program.replaceAll("\\.java$", ""), () -> {
      app.openKitView("py");
      app.programMenus.selectProgram("Java", program);
      app.pyJav.pkOpenParams();
    });
    app.pyJav.pkOpenParams();
  }

  /**
   * The file or folder picked, on its own line under the row's buttons: the whole width for it, one
   * line, a long name shortened in the middle (its start and its ending, ".png", stay).
   */
  static TextView nameLine(Activity activity, TextView chosen) {
    chosen.setSingleLine(true);
    chosen.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
    chosen.setPadding(dp(activity, 12), 0, dp(activity, 8), dp(activity, 4));
    chosen.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    return chosen;
  }

  static String fileLabel(String path) {
    if (path == null || path.length() == 0) return "None";
    int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
    return slash >= 0 ? path.substring(slash + 1) : path;
  }

  /** Lists the file sets that keep a source MIDI; the one picked is copied into PyJav's input folder. */
  static void pickFileSetMidi(final MainActivity app, final String[] values, final int index, final TextView label) {
    final java.util.LinkedHashMap<String, String> sets = HitCompare.fileSetsWithMidi(Engine.fileSetSources(app.learned, app.learnedFills));
    if (sets.isEmpty()) {
      new AlertDialog.Builder(app)
          .setTitle("From file set")
          .setMessage("No file set keeps a source MIDI yet. Run DrumMidi_CRT in PyJav: its MIDI is kept with the file set it makes.")
          .setPositiveButton("OK", null)
          .show();
      return;
    }
    final String[] labels = sets.keySet().toArray(new String[0]);
    new AlertDialog.Builder(app)
        .setTitle("Source MIDI from file set")
        .setItems(labels, (d, which) -> {
          try {
            byte[] midi = HitCompare.fileSetMidi(sets.get(labels[which]));
            java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
            if (!dir.isDirectory()) dir.mkdirs();
            java.io.File out = new java.io.File(dir, ProgramParams.fileSetMidiFile(labels[which]));
            java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
            try {
              fos.write(midi);
            } finally {
              fos.close();
            }
            values[index] = out.getAbsolutePath();
            label.setText(labels[which] + " \u00b7 source.mid");
          } catch (Exception ex) {
            app.setNow("Could not copy that file set's MIDI");
          }
        })
        .setNegativeButton("Cancel", null).show();
  }

  /**
   * Choose file: the Media browser, on the Recent MB folder, Download or a favourite folder (its
   * tabs); the file tapped fills the row. "Other…" there opens the system's picker as before.
   */
  /** The Playlist list shown last (for the tests). */
  static AlertDialog lastPlaylists;

  /** Playlist: one of Pulsekit's playlists (.pls) for a batch program's folder or list; its files are staged for the run. */
  static android.widget.Button playlistButton(final Activity activity, ProgramParams.Param p, final String[] values, final int index, final TextView chosen) {
    android.widget.Button b = new android.widget.Button(activity);
    b.setText("Playlist");
    b.setTag("params-pls:" + p.token);
    b.setOnClickListener(v -> {
      final java.io.File dir = activity.getFilesDir();
      final List<String> names = Playlist.withFiles(dir);
      AlertDialog.Builder ask = new AlertDialog.Builder(activity).setTitle("Playlist").setNegativeButton("Cancel", null);
      if (names.isEmpty()) ask.setMessage("No playlists yet: Add to playlist on the thumbnails makes one");
      else ask.setItems(names.toArray(new String[0]), (d, w) -> {
        values[index] = Playlist.file(dir, names.get(w)).getAbsolutePath();
        chosen.setText(names.get(w) + Playlist.EXT);
      });
      lastPlaylists = ask.show();
    });
    return b;
  }

  static void pickFile(final Activity activity, final String[] values, final int index, final TextView label) {
    pickFile(activity, values, index, label, null);
  }

  /** The Params row whose system picker is open (its switch): the file picked there is its row's last. */
  static String pendingRow;

  /** The rows (switches) of the Params shown that take a picture: Choose file plays a video there, C fills the row. */
  static final java.util.Set<String> pictureRows = new java.util.HashSet<String>();

  /** As above, for the row `key` (its switch): it opens where that row's last file was. */
  static void pickFile(final Activity activity, final String[] values, final int index, final TextView label, final String key) {
    Runnable system = () -> {
      pendingPrompt = null;
      pendingValues = values;
      pendingIndex = index;
      pendingLabel = label;
      pendingRow = key;
      Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
      intent.addCategory(Intent.CATEGORY_OPENABLE);
      intent.setType("*/*");
      startIn(activity, intent, key);
      activity.startActivityForResult(intent, PICK_FILE);
    };
    if (!(activity instanceof MainActivity)) {
      system.run();
      return;
    }
    RefBrowser.Picked put = (name, file) -> assign(activity, values, index, label, file.getAbsolutePath(), null);
    if (key != null && key.length() > 0) MediaBrowser.chooseFor((MainActivity) activity, key, put, system, pictureRows.contains(key));
    else MediaBrowser.choose((MainActivity) activity, put, system);
  }

  /** A video row's Recent: the videos picked last, each with its first frame and name; a tap puts it in the row. */
  static AlertDialog lastRecentVideos;
  /** The thumbnail threads Recent videos started (the tests wait for them). */
  static final java.util.List<Thread> THUMB_THREADS = java.util.Collections.synchronizedList(new java.util.ArrayList<Thread>());

  static void recentVideos(final Activity activity, final String[] values, final int index, final TextView label) {
    final List<java.io.File> vids = RecentRefs.videos(activity.getFilesDir());
    if (vids.isEmpty()) {
      android.widget.Toast.makeText(activity, "No recent videos yet: the videos picked here are listed", android.widget.Toast.LENGTH_LONG).show();
      return;
    }
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(dp(activity, 12), dp(activity, 6), dp(activity, 12), dp(activity, 6));
    final int px = dp(activity, 56);
    final AlertDialog[] shown = new AlertDialog[1];
    for (final java.io.File f : vids) {
      LinearLayout row = new LinearLayout(activity);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(android.view.Gravity.CENTER_VERTICAL);
      row.setPadding(0, dp(activity, 4), 0, dp(activity, 4));
      row.setTag("params-recent-video-item:" + f.getName());
      final android.widget.ImageView thumb = new android.widget.ImageView(activity);
      thumb.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
      thumb.setBackgroundColor(0xFF2A2A2A);
      row.addView(thumb, new LinearLayout.LayoutParams(px, px));
      TextView name = new TextView(activity);
      name.setText(f.getName() + "  (" + (f.length() / (1024 * 1024)) + " MB)");
      name.setPadding(dp(activity, 10), 0, 0, 0);
      row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
      row.setOnClickListener(v -> {
        assign(activity, values, index, label, f.getAbsolutePath(), " \u00b7 recent");
        if (shown[0] != null) shown[0].dismiss();
      });
      col.addView(row);
      Thread t = new Thread(() -> {
        byte[] jpg = Thumbs.thumb(f.getAbsolutePath(), 112);
        if (jpg == null) return;
        final android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(jpg, 0, jpg.length);
        thumb.post(() -> thumb.setImageBitmap(bm));
      }, "pulsekit-recent-video-thumb");
      THUMB_THREADS.add(t);
      t.start();
    }
    ScrollView sv = new ScrollView(activity);
    sv.addView(col);
    shown[0] = lastRecentVideos = new AlertDialog.Builder(activity).setTitle("Recent videos").setView(sv).setNegativeButton("Cancel", null).show();
  }

  /** Recent's list shown last (for the tests). */
  static AlertDialog lastRecentRefs;

  /** Recent: the reference pictures used last, each a small thumbnail with its name; a tap puts it in the row. */
  static void recentRefs(final Activity activity, final String[] values, final int index, final TextView label) {
    final List<java.io.File> pics = RecentRefs.list(activity.getFilesDir());
    if (pics.isEmpty()) {
      android.widget.Toast.makeText(activity, "No recent reference pictures yet: the pictures picked here are listed", android.widget.Toast.LENGTH_LONG).show();
      return;
    }
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(dp(activity, 12), dp(activity, 6), dp(activity, 12), dp(activity, 6));
    final int px = dp(activity, 56);
    final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    final AlertDialog[] shown = new AlertDialog[1];
    for (final java.io.File f : pics) {
      LinearLayout row = new LinearLayout(activity);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(android.view.Gravity.CENTER_VERTICAL);
      row.setPadding(0, dp(activity, 4), 0, dp(activity, 4));
      row.setTag("params-recent-ref:" + f.getName());
      final android.widget.ImageView thumb = new android.widget.ImageView(activity);
      thumb.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
      row.addView(thumb, new LinearLayout.LayoutParams(px, px));
      TextView name = new TextView(activity);
      name.setText(f.getName());
      name.setPadding(dp(activity, 10), 0, 0, 0);
      row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
      row.setOnClickListener(v -> {
        assign(activity, values, index, label, f.getAbsolutePath(), " \u00b7 recent");
        if (shown[0] != null) shown[0].dismiss();
      });
      col.addView(row);
      new Thread(() -> {
        // Small: decoded at about the thumbnail's size.
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        int sample = 1;
        while (o.outWidth / (sample * 2) >= px && o.outHeight / (sample * 2) >= px) sample *= 2;
        o = new android.graphics.BitmapFactory.Options();
        o.inSampleSize = sample;
        final android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        if (b != null) main.post(() -> thumb.setImageBitmap(b));
      }, "pulsekit-recent-thumb").start();
    }
    android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
    scroll.addView(col);
    shown[0] = new AlertDialog.Builder(activity).setTitle("Recent reference pictures").setView(scroll).setNegativeButton("Cancel", null).show();
    lastRecentRefs = shown[0];
  }

  /** Select file for a prompt field (Params, the Prompts page): the picker's text file fills it. */
  static void pickPromptFile(Activity activity, EditText field) {
    pendingValues = null;
    pendingIndex = -1;
    pendingLabel = null;
    pendingPrompt = field;
    pendingRow = null;
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType("text/*");
    startIn(activity, intent);
    activity.startActivityForResult(intent, PICK_FILE);
  }

  static final String PICK_PREFS = "pulsekit-select-file";

  /** The file Select file picked last: the next one opens in its folder (a subfolder of Download too). */
  static void pickedLast(Activity activity, android.net.Uri uri) {
    android.content.SharedPreferences.Editor e = activity.getSharedPreferences(PICK_PREFS, 0).edit().putString("last", uri.toString());
    // A Params row's own: its next system picker opens there.
    if (pendingRow != null && pendingRow.length() > 0) e.putString("last:" + pendingRow, uri.toString());
    pendingRow = null;
    e.apply();
  }

  /** The picker opened where the last file picked is (Android 8 on). */
  static void startIn(Activity activity, Intent intent) {
    startIn(activity, intent, null);
  }

  /** As above; for a Params row (`key`), where that row's last file is (else the last of any). */
  static void startIn(Activity activity, Intent intent, String key) {
    android.content.SharedPreferences prefs = activity.getSharedPreferences(PICK_PREFS, 0);
    String last = key == null ? "" : prefs.getString("last:" + key, "");
    if (last.length() == 0) last = prefs.getString("last", "");
    if (last.length() > 0 && android.os.Build.VERSION.SDK_INT >= 26) intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, android.net.Uri.parse(last));
  }

  /** A text file's contents into a prompt field (a prompt sheet gives its prompt). */
  static void promptFrom(Activity activity, EditText field, java.io.File file) {
    try {
      java.io.FileInputStream in = new java.io.FileInputStream(file);
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      try {
        byte[] buf = new byte[65536];
        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
      } finally {
        in.close();
      }
      String text = ProgramParams.promptText(out.toByteArray());
      if (text.length() == 0) {
        android.widget.Toast.makeText(activity, file.getName() + " has no text", android.widget.Toast.LENGTH_LONG).show();
        return;
      }
      // An Import row (vst_render's Kits left out): the file's names, comma-separated.
      if (String.valueOf(field.getTag()).startsWith("params-field:") && importRow(String.valueOf(field.getTag()).substring("params-field:".length()))) {
        String list = ProgramParams.importedList(new String(out.toByteArray(), "UTF-8"));
        field.setText(list);
        int n = list.isEmpty() ? 0 : list.split(",").length;
        android.widget.Toast.makeText(activity, n + (n == 1 ? " name" : " names") + " from " + file.getName(), android.widget.Toast.LENGTH_SHORT).show();
        return;
      }
      // SogniMusic's --styles: the file's styles as its list ("Funk|Hard Rock|Metal").
      if ("params-field:--styles".equals(field.getTag())) {
        String list = ProgramParams.styleList(text);
        field.setText(list);
        int n = list.isEmpty() ? 0 : list.split("\\|").length;
        android.widget.Toast.makeText(activity, n + (n == 1 ? " style" : " styles") + " from " + file.getName(), android.widget.Toast.LENGTH_SHORT).show();
        return;
      }
      // A definitions file (App:, Prompt:, Loras:, ---- between them): its fields fill their rows.
      if (ParamDefs.looksLike(text) && defsFrom(activity, field, file.getName(), text)) return;
      field.setText(text);
      field.setSelection(0);
    } catch (Exception ex) {
      android.widget.Toast.makeText(activity, "Could not read " + file.getName(), android.widget.Toast.LENGTH_LONG).show();
    }
  }

  /**
   * A definitions file for the Params shown: the one for this program fills its rows (several: a
   * choice first). False when it holds no definitions (the text goes into the prompt as it is).
   */
  static boolean defsFrom(final Activity activity, final EditText prompt, String fileName, String text) {
    final List<ProgramParams.Param> ps = shownParams;
    java.util.Set<String> tokens = new java.util.HashSet<String>();
    if (ps != null) for (ProgramParams.Param p : ps) tokens.add(p.token);
    List<ParamDefs.Def> all = ParamDefs.parse(text, tokens);
    if (all.isEmpty()) return false;
    final List<ParamDefs.Def> mine = ParamDefs.forProgram(all, shownFor);
    if (mine.isEmpty()) {
      android.widget.Toast.makeText(activity, fileName + " is for " + ParamDefs.apps(all) + ", not " + shownFor, android.widget.Toast.LENGTH_LONG).show();
      return true;
    }
    if (mine.size() == 1) {
      fillDef(activity, prompt, mine.get(0));
      return true;
    }
    String[] labels = new String[mine.size()];
    for (int i = 0; i < labels.length; i++) labels[i] = mine.get(i).label();
    lastDefs = new AlertDialog.Builder(activity).setTitle(fileName + ": " + mine.size() + " definitions")
        .setItems(labels, (d, w) -> fillDef(activity, prompt, mine.get(w)))
        .setNegativeButton("Cancel", null).show();
    return true;
  }

  /** A definition's fields into the Params' rows (the prompt into its field); those the program has not are said. */
  static void fillDef(Activity activity, EditText prompt, ParamDefs.Def d) {
    List<String> filled = new java.util.ArrayList<String>(), missing = new java.util.ArrayList<String>();
    for (java.util.Map.Entry<String, String> e : d.fields.entrySet()) {
      EditText target = null;
      if (shownParams != null && shownFields != null) {
        for (int i = 0; i < shownParams.size() && i < shownFields.length; i++) if (shownParams.get(i).token.equals(e.getKey())) target = shownFields[i];
      }
      if (target == null && e.getKey().equals("--prompt")) target = prompt;
      if (target == null) {
        missing.add(e.getKey());
        continue;
      }
      target.setText(e.getValue());
      filled.add(e.getKey());
    }
    android.widget.Toast.makeText(activity, "Filled " + String.join(", ", filled) + (missing.isEmpty() ? "" : "; " + shownFor + " has no " + String.join(", ", missing)),
        android.widget.Toast.LENGTH_LONG).show();
  }

  /** The picker's file, copied into PyJav's input folder, for the waiting file row (or prompt field). */
  public static void filePicked(String path) {
    if (pendingPrompt != null) {
      EditText field = pendingPrompt;
      pendingPrompt = null;
      if (path != null && field.getContext() instanceof Activity) promptFrom((Activity) field.getContext(), field, new java.io.File(path));
      return;
    }
    if (pendingValues == null || pendingIndex < 0 || pendingIndex >= pendingValues.length || path == null) return;
    if (pendingLabel != null && pendingLabel.getContext() instanceof Activity) assign((Activity) pendingLabel.getContext(), pendingValues, pendingIndex, pendingLabel, path, null);
    else pendingValues[pendingIndex] = path;
    pendingValues = null;
    pendingIndex = -1;
    pendingLabel = null;
  }

  /** The Params shown (their rows, values and file rows' labels): a video picked for a picture row fills its frames in. */
  static List<ProgramParams.Param> shownParams;
  /** The text fields of the Params shown last (a definitions file fills several: ParamDefs). */
  static EditText[] shownFields;
  /** The choice of definitions shown last, for the tests. */
  static AlertDialog lastDefs;
  static String[] shownValues;

  /** Whether the Params shown have this row as an Import row. */
  static boolean importRow(String token) {
    if (shownParams == null) return false;
    for (ProgramParams.Param p : shownParams) if (p.token.equals(token) && p.importList) return true;
    return false;
  }

  /** The value in the Params shown of the row with this switch (a drop-down row's too), for the tests; null: no such row. */
  static String fieldsShown(String token) {
    if (shownParams == null || shownFields == null) return null;
    for (int i = 0; i < shownParams.size() && i < shownFields.length; i++) {
      if (shownParams.get(i).token.equals(token) && shownFields[i] != null) return shownFields[i].getText().toString();
    }
    return null;
  }
  /** The tab the Params page showed last (vst_render's), opened again next time. */
  static String paramsTab;

  /** The Params page's rows: each view's tab (vst_render's), whether its showWhen lets it show, and showing them again. */
  static final java.util.Map<android.view.View, String> tabOf = new java.util.HashMap<android.view.View, String>();
  static java.util.function.Predicate<android.view.View> rowShown = v -> true;
  static Runnable refreshRows = () -> {};

  /**
   * A drop-down row (vst_render's Model A, Model B...): its list picks the row's value, kept in a field that
   * is not shown (fields[i], as the typed rows' are); the field set (Defaults, a section) moves the list.
   */
  /**
   * Leave one LoRA out (SogniPadd's --lora_off): a dropdown of "(none)" and the LoRAs row's LoRAs, made again from that row's
   * text as it is now each time it is opened; the one picked is the row's value.
   */
  static android.view.View loraOffRow(final Activity activity, final ProgramParams.Param p, final List<ProgramParams.Param> ps, final String[] values, final EditText[] fields, int i) {
    final EditText field = new EditText(activity);
    field.setTag("params-field:" + p.token);
    field.setText(values[i] == null ? "" : values[i].trim());
    fields[i] = field;
    int lorasAt = -1;
    for (int k = 0; k < ps.size(); k++) if (ps.get(k).token.equals("--loras")) lorasAt = k;
    final int at = lorasAt;
    final String hint = at >= 0 ? ps.get(at).hint : "";
    final android.widget.Spinner list = new android.widget.Spinner(activity);
    list.setTag("params-dropdown:" + p.token);
    final List<String[]> shown = new java.util.ArrayList<String[]>();
    final boolean[] filling = {false};
    final Runnable refill = () -> {
      String loras = at >= 0 && fields[at] != null ? fields[at].getText().toString() : at >= 0 ? values[at] : "";
      shown.clear();
      shown.addAll(ProgramParams.loraOffChoices(loras, hint));
      List<String> labels = new java.util.ArrayList<String>();
      int sel = 0;
      String now = field.getText().toString().trim();
      for (int k = 0; k < shown.size(); k++) {
        labels.add(shown.get(k)[0]);
        if (shown.get(k)[1].equalsIgnoreCase(now)) sel = k;
      }
      android.widget.ArrayAdapter<String> items = new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_item, labels);
      items.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
      filling[0] = true;
      list.setAdapter(items);
      list.setSelection(sel);
      filling[0] = false;
    };
    refill.run();
    // Opened: its LoRAs as the LoRAs row has them now.
    list.setOnTouchListener((v, ev) -> {
      if (ev.getAction() == android.view.MotionEvent.ACTION_DOWN) refill.run();
      return false;
    });
    list.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
      @Override
      public void onItemSelected(android.widget.AdapterView<?> parent, View v, int pos, long id) {
        if (filling[0] || pos < 0 || pos >= shown.size()) return;
        String want = shown.get(pos)[1];
        if (!want.equals(field.getText().toString().trim())) field.setText(want);
      }

      @Override
      public void onNothingSelected(android.widget.AdapterView<?> parent) {}
    });
    loraOffRefill = refill;
    return list;
  }

  /** The drop-out row shown last: its choices made again (the tests). */
  static Runnable loraOffRefill;

  static android.view.View dropdown(Activity activity, final ProgramParams.Param p, String value, EditText[] fields, int i) {
    final EditText field = new EditText(activity);
    field.setTag("params-field:" + p.token);
    field.setText(value == null ? "" : value.trim());
    fields[i] = field;
    final android.widget.Spinner list = new android.widget.Spinner(activity);
    list.setTag("params-dropdown:" + p.token);
    android.widget.ArrayAdapter<String> items = new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_item, p.choices);
    items.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    list.setAdapter(items);
    final List<String> vals = java.util.Arrays.asList(p.choiceValues != null ? p.choiceValues : p.choices);
    list.setSelection(Math.max(0, vals.indexOf(field.getText().toString().trim())));
    list.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
      @Override
      public void onItemSelected(android.widget.AdapterView<?> parent, View v, int at, long id) {
        String want = p.choiceValue(at);
        if (!want.equals(field.getText().toString().trim())) field.setText(want);
      }

      @Override
      public void onNothingSelected(android.widget.AdapterView<?> parent) {}
    });
    field.addTextChangedListener(new android.text.TextWatcher() {
      @Override
      public void beforeTextChanged(CharSequence t, int a, int b, int c) {}

      @Override
      public void onTextChanged(CharSequence t, int a, int b, int c) {}

      @Override
      public void afterTextChanged(android.text.Editable t) {
        int at = Math.max(0, vals.indexOf(t.toString().trim()));
        if (list.getSelectedItemPosition() != at) list.setSelection(at);
      }
    });
    return list;
  }

  /**
   * vst_render's rows on tabs (Input, Output, Plugins, Settings): a strip of tab buttons above the
   * rows, each row shown only on its tab; the Plugins tab ends with the favourite, recently used and
   * folder lists. Nothing changes for a program without tabs.
   */
  static void onTabs(final Activity activity, final LinearLayout box, int[] rowStarts, final List<ProgramParams.Param> ps, final String[] values,
      final android.widget.CheckBox[] uses) {
    final List<String> names = ProgramParams.tabs(ps);
    if (names.isEmpty()) return;
    final int total = box.getChildCount();
    final java.util.Map<android.view.View, String> on = new java.util.LinkedHashMap<android.view.View, String>();
    String last = names.get(names.size() - 1);
    for (int i = 0; i < ps.size(); i++) {
      int end = i + 1 < ps.size() ? rowStarts[i + 1] : total;
      for (int k = rowStarts[i]; k < end; k++) {
        on.put(box.getChildAt(k), ps.get(i).tab != null ? ps.get(i).tab : last);
        tabOf.put(box.getChildAt(k), ps.get(i).tab != null ? ps.get(i).tab : last);
      }
    }
    android.view.View picks = pluginPicks(activity, ps, values, uses);
    box.addView(picks);
    on.put(picks, ProgramParams.PLUGINS);
    if (names.contains(ProgramParams.FILES)) {
      android.view.View files = filesPanel(activity);
      box.addView(files);
      on.put(files, ProgramParams.FILES);
    }
    final LinearLayout strip = new LinearLayout(activity);
    strip.setOrientation(LinearLayout.HORIZONTAL);
    strip.setTag("params-tabs");
    final List<android.widget.Button> buttons = new ArrayList<android.widget.Button>();
    // The tab open last, also after Pulsekit is started again (params-tab.txt).
    final File tabKept = PluginFiles.paramsTabFile(activity.getFilesDir());
    if (paramsTab == null && PluginFiles.kept(tabKept).length() > 0) paramsTab = PluginFiles.kept(tabKept);
    final java.util.function.Consumer<String> show = t -> {
      paramsTab = t;
      PluginFiles.keep(tabKept, t);
      for (java.util.Map.Entry<android.view.View, String> e : on.entrySet()) e.getKey().setVisibility(t.equals(e.getValue()) && rowShown.test(e.getKey()) ? android.view.View.VISIBLE : android.view.View.GONE);
      for (android.widget.Button b : buttons) {
        boolean open = ("params-tab:" + t).equals(b.getTag());
        float d = activity.getResources().getDisplayMetrics().density;
        android.graphics.drawable.GradientDrawable frame = new android.graphics.drawable.GradientDrawable();
        frame.setCornerRadius(6 * d);
        frame.setStroke(Math.max(1, Math.round(1.5f * d)), open ? 0xFFEDEDE8 : 0x99EDEDE8);
        frame.setColor(open ? 0x40EDEDE8 : 0x00000000);
        b.setBackground(frame);
        b.setAlpha(open ? 1f : 0.75f);
      }
    };
    // Each tab as wide as its name (a short one, bg, takes little room), one line each, in a rectangle of its own (the open one filled).
    final float dp = activity.getResources().getDisplayMetrics().density;
    for (final String t : names) {
      android.widget.Button b = new android.widget.Button(activity);
      b.setText(t);
      b.setTag("params-tab:" + t);
      b.setOnClickListener(v -> show.accept(t));
      b.setSingleLine(true);
      b.setAllCaps(false);
      b.setMinWidth(0);
      b.setMinimumWidth(0);
      b.setPadding(Math.round(4 * dp), Math.round(4 * dp), Math.round(4 * dp), Math.round(4 * dp));
      b.setMinHeight(0);
      b.setMinimumHeight(0);
      buttons.add(b);
      LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, Math.max(3, t.length()));
      blp.rightMargin = Math.round(3 * dp);
      strip.addView(b, blp);
    }
    box.addView(strip, rowStarts.length > 0 ? rowStarts[0] : box.getChildCount());
    show.accept(paramsTab != null && names.contains(paramsTab) ? paramsTab : names.get(0));
  }

  /** The Plugins tab's lists: Favourites, Recently used (vst_render's runs) and Plugin folders; a plugin tapped: Use as plugin 1 to 4. */
  static android.view.View pluginPicks(final Activity activity, final List<ProgramParams.Param> ps, final String[] values, final android.widget.CheckBox[] uses) {
    PluginLibrary.load(activity.getFilesDir());
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setTag("params-plugin-picks");
    col.setPadding(0, dp(activity, 10), 0, 0);
    List<String> fav = new ArrayList<String>();
    for (String f : PluginLibrary.favouritePaths()) {
      PluginLibrary.Type t = PluginLibrary.typeOf(new File(f));
      if (t != null && (PluginLibrary.VST3.equals(t.name) || PluginLibrary.VST2.equals(t.name))) fav.add(f);
    }
    pickList(activity, col, "Favourites", "params-favourites", fav, "No favourite plugins yet", ps, values, uses);
    pickList(activity, col, "Recently used", "params-recent", PluginLibrary.recent(), "None yet: the plugins of vst_render's runs", ps, values, uses);
    TextView head = new TextView(activity);
    head.setText("Plugin folders");
    head.setTextSize(14);
    head.setPadding(0, dp(activity, 8), 0, dp(activity, 2));
    col.addView(head);
    List<String> folders = new ArrayList<String>();
    String home = System.getProperty("user.home", "");
    for (String type : new String[] {PluginLibrary.VST3, PluginLibrary.VST2})
      for (String f : PluginLibrary.folders(type, true, home)) if (!folders.contains(f)) folders.add(f);
    TextView list = new TextView(activity);
    list.setTag("params-plugin-folders");
    list.setTextSize(12);
    list.setText(folders.isEmpty() ? "None on the phone: VST plugins play on the desktop (its Params' Folders\u2026 sets them)" : String.join("\n", folders));
    col.addView(list);
    return col;
  }

  static AlertDialog useMenu;

  /**
   * The Files &amp; locations tab: the note map, map.txt (Edit: its text, Pads &amp; notes beside it); Carla's
   * places are the desktop's (vst_render runs there).
   */
  static android.view.View filesPanel(final Activity activity) {
    LinearLayout col = new LinearLayout(activity);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setTag("params-files");
    col.setPadding(0, dp(activity, 10), 0, 0);
    TextView carla = new TextView(activity);
    carla.setTag("params-files-carla");
    carla.setTextSize(12);
    carla.setText("Carla's program and rack plugin: set on the desktop (its Files & locations tab), where vst_render plays the plugins.");
    col.addView(carla);
    // Note names: as the plugin names them (DigiDrum's C-4 is note 48); the pads, Test and map.txt follow it.
    TextView namesHead = new TextView(activity);
    namesHead.setText(PluginFiles.NOTE_NAMES);
    namesHead.setTextSize(14);
    namesHead.setPadding(0, dp(activity, 10), 0, dp(activity, 2));
    col.addView(namesHead);
    PluginFiles.loadNoteNames(activity.getFilesDir());
    final android.widget.Button naming = new android.widget.Button(activity);
    naming.setTag("params-files-note-names");
    naming.setAllCaps(false);
    naming.setText(PluginFiles.label());
    naming.setOnClickListener(v -> namesMenu = new AlertDialog.Builder(activity).setTitle("Note names").setItems(Engine.NOTE_NAMING_LABELS, (dd, which) -> {
      PluginFiles.saveNoteNames(activity.getFilesDir(), Engine.NOTE_NAMINGS[which]);
      naming.setText(PluginFiles.label());
      if (activity instanceof MainActivity) ((MainActivity) activity).playback.refreshPadLabels();
    }).setNegativeButton("Cancel", null).show());
    col.addView(naming);
    TextView head = new TextView(activity);
    head.setText(PluginFiles.NOTE_MAP);
    head.setTextSize(14);
    head.setPadding(0, dp(activity, 10), 0, dp(activity, 2));
    col.addView(head);
    final File map = PluginFiles.noteMap(activity.getFilesDir());
    LinearLayout row = new LinearLayout(activity);
    row.setOrientation(LinearLayout.HORIZONTAL);
    android.widget.Button edit = new android.widget.Button(activity);
    edit.setText("Edit");
    edit.setTag("params-files-map-edit");
    edit.setOnClickListener(v -> editNoteMap(activity, map));
    android.widget.Button notes = new android.widget.Button(activity);
    notes.setText(PluginFiles.PAD_NOTES);
    notes.setTag("params-files-pad-notes");
    notes.setOnClickListener(v -> padNotes(activity));
    row.addView(edit);
    row.addView(notes);
    col.addView(row);
    return col;
  }

  static AlertDialog mapEditor, padNotesShown, namesMenu;
  static EditText mapText;

  /** map.txt's editor: its text (the template when new); Save, Pads & notes, Cancel. */
  static void editNoteMap(final Activity activity, final File map) {
    final EditText text = new EditText(activity);
    text.setTag("params-files-map-text");
    text.setText(PluginFiles.mapText(map));
    text.setTypeface(android.graphics.Typeface.MONOSPACE);
    text.setTextSize(13);
    text.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
    text.setMinLines(12);
    mapText = text;
    mapEditor = new AlertDialog.Builder(activity).setTitle("Note map \u00b7 map.txt").setView(text)
        .setPositiveButton("Save", (d, w) -> android.widget.Toast.makeText(activity, PluginFiles.write(map, text.getText().toString()) ? "Saved map.txt" : "Could not save map.txt",
            android.widget.Toast.LENGTH_SHORT).show())
        .setNeutralButton(PluginFiles.PAD_NOTES, null).setNegativeButton("Cancel", null).show();
    // Pads & notes keeps the editor open.
    mapEditor.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> padNotes(activity));
  }

  /** Pulsekit's pads with their MIDI notes. */
  static void padNotes(Activity activity) {
    TextView t = new TextView(activity);
    t.setTag("params-pad-notes-text");
    t.setText(PluginFiles.padNotes());
    t.setTypeface(android.graphics.Typeface.MONOSPACE);
    t.setPadding(dp(activity, 16), dp(activity, 8), dp(activity, 16), 0);
    android.widget.ScrollView sv = new android.widget.ScrollView(activity);
    sv.addView(t);
    padNotesShown = new AlertDialog.Builder(activity).setTitle(PluginFiles.PAD_NOTES).setView(sv).setPositiveButton("OK", null).show();
  }

  private static void pickList(final Activity activity, LinearLayout col, String title, String tag, List<String> paths, String empty,
      final List<ProgramParams.Param> ps, final String[] values, final android.widget.CheckBox[] uses) {
    TextView head = new TextView(activity);
    head.setText(title);
    head.setTextSize(14);
    head.setPadding(0, dp(activity, 8), 0, dp(activity, 2));
    col.addView(head);
    if (paths.isEmpty()) {
      TextView none = new TextView(activity);
      none.setTag(tag + "-empty");
      none.setTextSize(12);
      none.setText(empty);
      col.addView(none);
      return;
    }
    for (final String path : paths) {
      TextView line = new TextView(activity);
      line.setTag(tag + ":" + new File(path).getName());
      line.setText(new File(path).getName());
      line.setPadding(0, dp(activity, 6), 0, dp(activity, 6));
      line.setOnClickListener(v -> {
        final List<String> rows = ProgramParams.pluginRows(ps);
        String[] items = new String[rows.size()];
        for (int i = 0; i < items.length; i++) items[i] = ProgramParams.useAs(rows.get(i));
        useMenu = new AlertDialog.Builder(activity).setTitle(new File(path).getName()).setItems(items, (d, which) -> usePlugin(ps, values, uses, rows.get(which), path))
            .setNegativeButton("Cancel", null).show();
      });
      // A long press: the same Use as plugin 1 to 4.
      line.setOnLongClickListener(v -> {
        v.performClick();
        return true;
      });
      col.addView(line);
    }
  }

  /** A plugin put on a row (and its Use ticked). */
  static void usePlugin(List<ProgramParams.Param> ps, String[] values, android.widget.CheckBox[] uses, String token, String path) {
    for (int i = 0; i < ps.size(); i++) {
      if (!ps.get(i).token.equals(token)) continue;
      values[i] = path;
      if (shownLabels != null && shownLabels[i] != null) shownLabels[i].setText(fileLabel(path));
      if (uses[i] != null) uses[i].setChecked(true);
    }
  }

  static TextView[] shownLabels;

  /**
   * A file picked for row `index`: its path, shown (`from`: " · from DB"); a video for a picture
   * row gives its first frame instead, and its last frame to the next picture row still empty
   * (read off the main thread; a video it cannot read stays as it is).
   */
  static void assign(final Activity activity, final String[] values, final int index, final TextView label, final String path, final String from) {
    final int[][] frames = values == shownValues ? ProgramParams.framesFor(shownParams, values, index, path) : new int[0][];
    if (frames.length == 0) {
      values[index] = path;
      label.setText(from == null ? fileLabel(path) : new java.io.File(path).getName() + from);
      // A picture: among the recent references (Recent beside a picture row); a video among the recent videos.
      if (path != null && MediaDir.kind(path) == MediaDir.PICTURE) {
        final java.io.File base = activity.getFilesDir();
        new Thread(() -> RecentRefs.add(base, new java.io.File(path)), "pulsekit-recent-ref").start();
      } else if (path != null && MediaDir.kind(path) == MediaDir.VIDEO) {
        final java.io.File base = activity.getFilesDir();
        Thread t = new Thread(() -> RecentRefs.addVideo(base, new java.io.File(path)), "pulsekit-recent-video");
        THUMB_THREADS.add(t);
        t.start();
      }
      return;
    }
    final String video = new java.io.File(path).getName();
    label.setText("Reading the frames of " + video + "\u2026");
    final TextView[] labels = shownLabels;
    new Thread(() -> {
      final String[] made = new String[frames.length];
      for (int k = 0; k < frames.length; k++) {
        byte[] png = VideoFrames.frame(path, frames[k][1], 0);
        if (png == null) continue;
        try {
          java.io.File dir = new java.io.File(activity.getCacheDir(), "pyjav-in");
          if (!dir.isDirectory()) dir.mkdirs();
          java.io.File out = new java.io.File(dir, video.replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + (frames[k][1] < 0 ? "-last.png" : "-first.png"));
          java.nio.file.Files.write(out.toPath(), png);
          made[k] = out.getAbsolutePath();
        } catch (Exception ex) {
          made[k] = null;
        }
      }
      activity.runOnUiThread(() -> {
        if (made[0] == null) {
          // No frame from it: the video itself, as picked.
          values[index] = path;
          label.setText(fileLabel(path));
          lastFramesNote = "none";
          android.widget.Toast.makeText(activity, "Could not read a frame of " + video, android.widget.Toast.LENGTH_SHORT).show();
          return;
        }
        for (int k = 0; k < frames.length; k++) {
          if (made[k] == null) continue;
          int row = frames[k][0];
          values[row] = made[k];
          TextView shown = row == index ? label : labels != null && row < labels.length ? labels[row] : null;
          if (shown != null) shown.setText(fileLabel(made[k]) + " \u00b7 " + (frames[k][1] < 0 ? "last" : "first") + " frame of " + video);
        }
        lastFramesNote = frames.length > 1 && made[1] != null ? "first and last frame" : "first frame";
      });
    }, "pulsekit-params-frames").start();
  }

  /** What the last video picked for a picture row gave (for the tests). */
  static String lastFramesNote;

  /** A picked folder's path under Download ("" for Download itself), or null when it is elsewhere. */
  static String underDownload(android.net.Uri tree) {
    try {
      String id = android.provider.DocumentsContract.getTreeDocumentId(tree);
      if (id == null) return null;
      if (!id.startsWith("primary:")) return null;
      id = id.substring(8);
      if (id.equals("Download")) return "";
      if (id.startsWith("Download/")) return id.substring(9);
      return null;
    } catch (Throwable ex) {
      return null;
    }
  }

  /** The folder picked for the waiting Directory row: kept readable, shown, and opened in the Media browser. */
  /** The Word list popup shown last (the tests). */
  static android.app.AlertDialog moreShown;

  /**
   * A Params row's Browse: Pulsekit's Media browser on its tabs (Recent MB folder, Download, favourites), Use this folder
   * puts the folder open in it in the row; Other… the system's picker (a folder no tab leads to).
   */
  /** Browse for a field outside Params (Autosend's Output folder): the folder into `into[0]`, its name into `label`. */
  static void browseFolderInto(final MainActivity app, String[] into, TextView label) {
    pendingPrompt = null;
    pendingValues = into;
    pendingIndex = 0;
    pendingLabel = label;
    pendingOpensMedia = false;
    browseFolder(app);
  }

  static void browseFolder(final MainActivity app) {
    MediaBrowser.chooseFolder(app, dir -> dirChosen(app, dir), () -> MediaBrowser.pick(app));
  }

  /** The folder Use this folder gave (a picked folder's address, or a path): in the row asking for it. */
  static void dirChosen(MainActivity app, String dir) {
    if (dir == null || dir.isEmpty()) return;
    if (pendingValues != null && pendingIndex >= 0 && pendingIndex < pendingValues.length) {
      pendingValues[pendingIndex] = dir;
      if (pendingLabel instanceof android.widget.EditText) pendingLabel.setText(dir);
      else if (pendingLabel != null) pendingLabel.setText(MediaDir.label(dir));
    }
    pendingValues = null;
    pendingIndex = -1;
    pendingLabel = null;
    pendingOpensMedia = true;
    app.setNow("Folder " + MediaDir.label(dir));
  }

  public static void dirPicked(MainActivity app, android.net.Uri tree) {
    if (tree == null) return;
    MediaBrowser.keep(app, tree);
    String dir = tree.toString();
    if (pendingValues != null && pendingIndex >= 0 && pendingIndex < pendingValues.length) {
      pendingValues[pendingIndex] = dir;
      // A path field (SogniMusic's --outdir, DrumMidi's --zip_outdir) shows the folder as it is, to write on:
      // a folder in Download as its path under Download (% codes can be added to it), another as Android's address.
      if (pendingLabel instanceof android.widget.EditText) {
        String under = underDownload(tree);
        if (under != null) {
          dir = under;
          pendingValues[pendingIndex] = dir;
        }
        pendingLabel.setText(dir);
      }
      else if (pendingLabel != null) pendingLabel.setText(MediaDir.label(dir));
    }
    pendingValues = null;
    pendingIndex = -1;
    pendingLabel = null;
    boolean open = pendingOpensMedia;
    pendingOpensMedia = true;
    if (open) MediaBrowser.open(app, dir);
  }

  /** After a run: --join (SogniVideo's Join with this video) out of the program's saved Params, so it is unticked next time. */
  public static void dropJoin(Activity activity, String program) {
    String saved = load(activity, program);
    if (saved == null || saved.indexOf("--join") < 0) return;
    activity.getSharedPreferences(PREFS, 0).edit().putString(program, ProgramParams.drop(saved, "--join")).apply();
  }

  /** The program's saved Params replaced by `args`. */
  /** A program's Params put back as they were: `args`, or none saved (null). */
  static void restore(Activity activity, String program, String args) {
    if (args != null) store(activity, program, args);
    else activity.getSharedPreferences(PREFS, 0).edit().remove(program).apply();
  }

  /** Back in the program's Params (opened by Process as a reference): what it does, once; and for which program. */
  static Runnable back;
  static String backFor;
  static final String BACK = "Back";

  static void setBack(String program, Runnable r) {
    back = r;
    backFor = program;
  }

  /** Back (in the Params or on the program page): used once, then gone; the program page's button hidden. */
  static void runBack(Activity activity) {
    Runnable r = back;
    back = null;
    backFor = null;
    if (activity instanceof MainActivity && ((MainActivity) activity).pyJav != null) ((MainActivity) activity).pyJav.pkShowBack();
    if (r != null) r.run();
  }

  static void store(Activity activity, String program, String args) {
    activity.getSharedPreferences(PREFS, 0).edit().putString(program, args).apply();
  }

  public static String load(Activity activity, String program) {
    if (activity == null || program == null) return null;
    SharedPreferences prefs = activity.getSharedPreferences(PREFS, 0);
    if (!prefs.contains(program)) return null;
    String args = prefs.getString(program, "");
    return args == null ? "" : args;
  }

  /** File paths stay. A saved string replaces DrumMidi flags. Null means nothing was saved. */
  public static String merge(String extra, String saved) {
    return DrumMidiArgs.merge(extra, saved);
  }

  /** File paths stay. Saved switches replace the program's own switches. */
  public static String merge(String programText, String extra, String saved) {
    return ProgramParams.merge(ProgramParams.parse(programText), extra, saved);
  }

  /**
   * A row of buttons with a gap between them (they sat edge to edge: Select file, Browse DB...; a
   * folder's Use, Browse and Clear read as one word, "UseBrowseClear").
   */
  static LinearLayout spaced(Activity activity, LinearLayout row) {
    row.setPadding(row.getPaddingLeft(), Math.max(row.getPaddingTop(), dp(activity, 4)), row.getPaddingRight(), row.getPaddingBottom());
    for (int i = 1; i < row.getChildCount(); i++) {
      android.view.View c = row.getChildAt(i);
      if (!(c instanceof android.widget.Button)) continue;
      android.view.ViewGroup.LayoutParams lp = c.getLayoutParams();
      LinearLayout.LayoutParams m = lp instanceof LinearLayout.LayoutParams ? (LinearLayout.LayoutParams) lp
          : new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
      m.leftMargin = dp(activity, row.getChildAt(i - 1) instanceof android.widget.CheckBox ? 16 : 8);
      c.setLayoutParams(m);
    }
    return row;
  }

  private static int dp(Activity activity, int n) {
    return Math.round(n * activity.getResources().getDisplayMetrics().density);
  }
}
