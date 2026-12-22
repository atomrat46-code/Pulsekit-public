import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SogniMusic: music from a text description, made on Sogni's GPU network (generate_music).
 *
 * The API key comes from SOGNI_API_KEY, from --key_file (a text file with SOGNI_API_KEY=... or the
 * key alone), or from ~/.config/sogni/credentials. On the phone, choose the key file in Params:
 * PyJav copies it into its own folder. Each run spends Sogni credit (Spark) on your account.
 *
 * The default model is turbo (ACE-Step): quick, cheap, and it keeps the exact BPM, key and time
 * signature, which suits drum work. music3 (MiniMax Music 3) sings better but costs about 20x.
 *
 * --genre names the style (any name; PyJav's Params lists Pulsekit's style database, and PyJav
 * passes the app's current style when none is given). It leads the prompt.
 *
 * --workflow <id> downloads the result of a run that already finished (the id is printed as
 * "Workflow: ..."), without starting or paying for a new one.
 *
 * --saveprompt also writes the final prompt as sogni-<genre>.prompt: a Pulsekit prompt sheet
 * (category Music, type AI) that opens in PyJav and the Prompts page. A line of the settings
 * (tempo, duration, time signature, key) follows the prompt. It is written before the key is
 * checked, so a prompt can be exported without one.
 *
 * --drums_only and --instruments write the instrumentation into the prompt ("drums only, acoustic
 * drum kit alone, percussion only..."). Sogni has no stem or negative-prompt control, so this steers the model rather
 * than guaranteeing it; DrumMidi_CRT can still pull the drum hits out of a fuller mix.
 *
 * Instrument sessions: --drums_only, --drums_bass, --drums_guitar, --drums_bass_guitar, --drums_piano and
 * --drums_synth each ask for those instruments alone, in a prompt written for them (a rhythm-section duo, a
 * power trio, drums with a piano, drums with a synthesizer). --full_band asks for the whole band with its drums
 * all the way through, and a lead singer for --lyrics (the one session that sings). --piano_only, --synth_only, --bass_only and
 * --guitar_only ask for that instrument with no drums at all: clean piano and synth sound to lay over drums whose MIDI is known
 * (tools/accomp_mix.py layers:<folder>), to test DrumMidi under a real instrument.
 * One is picked, unless --multi_session: then each one given is a track of its own in the same
 * run (named with it: sogni-Funk-6f1262f1-drums_bass.mp3), measured and ranked as a comparison is.
 * With --random each drawn style is made in each session (and with each model in --model).
 *
 * --compare_models turbo,sft,music3 (or all) makes the same request with each model, each a run of
 * its own (paid for), its track named with the model (sogni-Rock-6f1262f1-turbo.mp3). PyJav then
 * measures the tracks (the drums' share of the sound, the tempo, the length) and ranks them. With
 * --compare_to_file_sets each track also goes through DrumMidi_CRT into a file set of its own,
 * "SogniMusic run N <model>", so the models' drum MIDI can be compared too.
 *
 * --random N makes N tracks, each in a style drawn from --styles ("Rock|Funk|Metal", or with commas
 * or one a line; PyJav passes Pulsekit's style list), no style twice until all are used, then again
 * (5 tracks from 3 styles: the 3, then 2 of them); --seed repeats a draw. A list in --model
 * (turbo,sft) makes each drawn style with each model. --bpm, --keyscale, --timesig and --duration
 * left out are drawn for each track too (a tempo that suits the style's name, any key, mostly 4/4,
 * 30 to 90 s). They are measured, made into file sets (--compare_to_file_sets) and zipped (--zip)
 * as a comparison is.
 *
 * --zip: PyJav zips everything the run makes (the tracks, their WAVs, DrumMidi's MIDI and
 * results.txt, the models' ranking, each run's log) into one zip in Download, to send in one go.
 * --zip_by_session (with or without --zip): with --multi_session, each session's files (its tracks,
 * WAVs, MIDI, logs) in a zip of its own (sogni-Funk-wf1-piano.zip); the ranking and the run's logs in each.
 * --zip_delete (with or without --zip): those files are deleted once the zip is saved; the zip
 * and the file sets made in Pulsekit stay.
 *
 * In Pulsekit, PyJav also keeps the track as a WAV (<track>.wav beside it) unless --no_wav. --test
 * then tests Pulsekit's drum import on it: DrumMidi_CRT on the WAV (with the tempo asked, and the
 * switches suggested for a mix when other instruments were asked for), then CompareHits on the WAV,
 * DrumMidi's MIDI and the song, in a report that starts with what the track was asked to be.
 *
 * --vst (Pulsekit on a computer): the drum MIDI DrumMidi_CRT makes of the track is then played
 * through a VST instrument by vst_render.py, with the plugin and settings saved in its Params (and
 * vst_render's own --test with --test). On a phone, which has no VST plugins, it is left out.
 *
 * --batchdir <folder>: the drum MIDI DrumMidi_CRT makes of the track also joins a batch folder (a
 * MidiDrumGen --count --outdir or MidiBatch folder), with its row in the folder's batch.txt, so one
 * vst_render.py --dir --test run renders both and CompareHits --batch sums them (base SogniMusic).
 *
 * --outdir <folder>: Pulsekit keeps the run's tracks, their WAVs and the zip (--zip) in this folder
 * (under the program files folder on a computer, under Download on the phone; made when missing).
 * % codes as in Downloads' subfolders: music%ddmmyy is music071126, run%n the first run1, run2...
 * not there yet.
 */
public final class SogniMusic {
  public static void main(String[] args) throws Exception {
    int code = run(args);
    // Inside Pulsekit (PyJav on the phone runs programs in the app's own process, and sets
    // pulsekit.work) System.exit would close the app, so only a separate run exits with the code.
    if (code != 0 && System.getProperty("pulsekit.work") == null) System.exit(code);
  }

  /** Printed first, so a run's log shows which SogniMusic ran. */
  static final String VERSION = "SogniMusic 2026-10-17";

  /**
   * The work folder this run writes in, read when the run starts. On the phone PyJav runs programs
   * inside the app and gives each run its own folder through pulsekit.work, one setting for the
   * whole app: a run still waiting when the next one starts would otherwise save into that one's
   * folder, and its file would be reported by the wrong run.
   */
  static String work;

  /** The prompt sheet --saveprompt wrote this run and its text, the file the run made, and its errors and warnings. */
  static File promptSheet;
  static String promptText;
  static String resultFile;
  static StringBuilder said;

  /** The program; returns its exit code (0 ok, 1 failed, 2 bad arguments). */
  static int run(String[] typed) throws Exception {
    noCompare = false;
    work = System.getProperty("pulsekit.work");
    promptSheet = null;
    promptText = null;
    resultFile = null;
    said = new StringBuilder();
    try {
      return steps(typed);
    } finally {
      finishPrompt();
    }
  }

  /**
   * Prints a line of the log. Errors and warnings (Failed, Note, Could not...) are also kept for the
   * saved prompt sheet's Result text.
   */
  static void say(String line) {
    System.out.println(line);
    String t = line == null ? "" : line.trim();
    if (said != null && (t.startsWith("Failed") || t.startsWith("Note") || t.startsWith("Could not") || t.startsWith("Sogni's fair use")
        || t.startsWith("Unknown argument"))) {
      said.append(t).append('\n');
    }
  }

  /**
   * Ends the sheet --saveprompt wrote with what the run made: "Result file: <the track or clip>",
   * and "Result text:" with the errors and warnings, or the run's last words when it made no file.
   * PromptRun.parse reads them back off the prompt.
   */
  static void finishPrompt() {
    if (promptSheet == null || promptText == null) return;
    String text = said == null ? "" : said.toString().trim();
    if (resultFile == null && text.length() == 0) text = "No result file was made";
    StringBuilder sb = new StringBuilder(promptText);
    sb.append("\n\n");
    if (resultFile != null) sb.append("Result file: ").append(resultFile).append('\n');
    if (text.length() > 0) sb.append("Result text:\n").append(text).append('\n');
    try {
      FileOutputStream fos = new FileOutputStream(promptSheet);
      try {
        fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
      } finally {
        fos.close();
      }
    } catch (IOException ex) {
      System.out.println("Could not add the result to " + promptSheet.getName());
    }
  }

  /** The run itself. */
  static int steps(String[] typed) throws Exception {
    say(VERSION);
    String[] args = tidy(typed);
    String out = null;
    String prompt = null;
    String keyFile = null;
    String keyscale = null;
    String model = "turbo";
    String lyrics = null;
    String apiBase = null;
    String workflowId = null;
    double bpm = 0;
    double duration = 30;
    int timesig = 0;
    String timesigText = null;
    double maxCost = 0;
    boolean confirm = false;
    boolean drumsOnly = false;
    boolean multiSession = false;
    List<String> sessions = new ArrayList<String>();
    boolean testing = false;
    String instruments = null;
    String genre = null;
    boolean savePrompt = false;
    boolean deleteFromSogni = false;
    String compareModels = null;
    int randomCount = 0;
    String styleList = null;
    // Which settings were given (--random draws the others for each track).
    boolean bpmGiven = false, keyGiven = false, timesigGiven = false, durationGiven = false;
    long seed = System.currentTimeMillis() % 100000;
    // Off only when asked, on every run.
    SogniApi.noFilter = false;
    // --variations: one result unless asked (a run in the app keeps the last run's count otherwise).
    SogniApi.variations = 1;
    for (int i = 0; i < args.length; i++) {
      String a = args[i];
      if (a.equals("--prompt") && i + 1 < args.length) prompt = args[++i];
      else if (a.equals("--bpm") && i + 1 < args.length) {
        bpm = number(a, args[++i]);
        bpmGiven = true;
      } else if (a.equals("--duration") && i + 1 < args.length) {
        duration = number(a, args[++i]);
        durationGiven = true;
      } else if (a.equals("--keyscale") && i + 1 < args.length) {
        keyscale = args[++i];
        keyGiven = keyscale.trim().length() > 0;
      } else if (a.equals("--timesig") && i + 1 < args.length) {
        timesigText = args[++i];
        timesig = timesig(timesigText);
        timesigGiven = true;
      }
      else if (a.equals("--model") && i + 1 < args.length) model = args[++i];
      else if (a.equals("--compare_models") && i + 1 < args.length) compareModels = args[++i];
      else if (a.equals("--random") && i + 1 < args.length) randomCount = (int) number(a, args[++i]);
      else if (a.equals("--styles") && i + 1 < args.length) styleList = args[++i];
      else if (a.equals("--seed") && i + 1 < args.length) seed = (long) number(a, args[++i]);
      // PyJav's, after a comparison: each track through DrumMidi into a file set of its own.
      else if (a.equals("--compare_to_file_sets")) continue;
      // PyJav's: everything the run makes (tracks, WAVs, MIDI, results, logs) zipped into Download at the end.
      else if (a.equals("--zip")) continue;
      // PyJav's: with --zip, the files zipped deleted once the zip is saved.
      else if (a.equals("--zip_delete")) continue;
      // PyJav's: each instrument session's files in a zip of its own.
      else if (a.equals("--zip_by_session")) continue;
      else if (a.equals("--lyrics") && i + 1 < args.length) lyrics = args[++i];
      else if (a.equals("--key_file") && i + 1 < args.length) keyFile = args[++i];
      else if (a.equals("--variations") && i + 1 < args.length) {
        if (!SogniApi.setVariations(args[++i])) return 2;
      }
      else if (a.equals("--max_cost") && i + 1 < args.length) maxCost = number(a, args[++i]);
      else if (a.equals("--api_base") && i + 1 < args.length) apiBase = args[++i];
      else if (a.equals("--workflow") && i + 1 < args.length) workflowId = args[++i].trim();
      else if (a.equals("--confirm_cost")) confirm = true;
      else if (a.equals("--drums_only")) {
        drumsOnly = true;
        if (!sessions.contains("drums")) sessions.add("drums");
      } else if (a.equals("--drums_bass") || a.equals("--drums_guitar") || a.equals("--drums_bass_guitar") || a.equals("--drums_piano") || a.equals("--drums_synth") || a.equals("--full_band")) {
        if (!sessions.contains(a.substring(2))) sessions.add(a.substring(2));
      } else if (a.equals("--piano_only") || a.equals("--synth_only") || a.equals("--bass_only") || a.equals("--guitar_only")) {
        String t = a.substring(2, a.length() - "_only".length());
        if (!sessions.contains(t)) sessions.add(t);
      } else if (a.equals("--multi_session")) multiSession = true;
      else if (a.equals("--instruments") && i + 1 < args.length) instruments = args[++i];
      else if (a.equals("--genre") && i + 1 < args.length) genre = args[++i];
      else if (a.equals("--saveprompt")) savePrompt = true;
      else if (a.equals("--delete_from_sogni")) deleteFromSogni = true;
      else if (a.equals("--no_filter")) SogniApi.noFilter = true;
      // PyJav's, after the run (the WAV copy, the test): nothing for the program to do.
      else if (a.equals("--test")) testing = true;
      else if (a.equals("--no_wav") || a.equals("--vst")) continue;
      else if (a.equals("--batchdir") && i + 1 < args.length) i++;
      // PyJav's: the folder the run's tracks, WAVs and zip are kept in (% codes filled in).
      else if (a.equals("--outdir") && i + 1 < args.length) i++;
      // PyJav's: the folder the zip (--zip) is saved in (% codes filled in); empty: --outdir's.
      else if (a.equals("--zip_outdir") && i + 1 < args.length) i++;
      // PyJav's: the tracks not measured or ranked after the run (--compare_to_file_sets still makes file sets).
      else if (a.equals("--no_compare")) noCompare = true;
      else if (a.equals("-h") || a.equals("--help")) {
        usage();
        return 0;
      } else if (!a.startsWith("--") && out == null) out = SogniApi.fillName(a, inWork("x").getParentFile());
      else {
        say("Unknown argument: " + a);
        usage();
        return 2;
      }
    }
    // The sessions in their own order (drums, drums_bass, drums_guitar, drums_bass_guitar, drums_piano, drums_synth).
    List<String> ordered = new ArrayList<String>();
    for (String t : new String[] {"drums", "drums_bass", "drums_guitar", "drums_bass_guitar", "drums_piano", "drums_synth", "full_band", "piano", "synth", "bass", "guitar"}) if (sessions.contains(t)) ordered.add(t);
    sessions = ordered;
    if (sessions.size() > 1 && !multiSession) {
      say("Failed: pick one instrument session (" + sessionSwitches(sessions) + "), or add --multi_session to make each a track of its own");
      return 2;
    }
    if (!sessions.isEmpty() && instruments != null && instruments.trim().length() > 0) {
      say("Failed: use " + (drumsOnly && sessions.size() == 1 ? "--drums_only" : "an instrument session") + " or --instruments, not both (for drums with other instruments: --instruments \"drums, bass\")");
      return 2;
    }
    // (Full band sings the lyrics: the one session with vocals.)
    if (!sessions.isEmpty() && !(sessions.size() == 1 && sessions.get(0).equals("full_band")) && lyrics != null && lyrics.trim().length() > 0) {
      say("Failed: " + (drumsOnly && sessions.size() == 1 ? "--drums_only makes a track" : "an instrument session makes tracks") + " without vocals, so leave out --lyrics");
      return 2;
    }
    // One session: as if it were the only switch. (--drums_only alone keeps its own prompt.)
    drumsOnly = sessions.size() == 1 && sessions.get(0).equals("drums");
    // The tracks' names say what plays in them (an instrument session's do already): sogni-Rock-1b198091-drums_bass-turbo.mp3.
    nameTag = sessions.isEmpty() ? instrumentsTag(drumsOnly, instruments) : sessions.size() == 1 ? sessions.get(0) : "";
    // --test makes drum MIDI from the track and checks it: a track without drums has nothing to find.
    if (testing && sessions.isEmpty() && !(instruments != null && instruments.toLowerCase().matches("(?s).*(drum|kit|percussion).*"))) {
      say("Warning: --test checks the drums DrumMidi finds in the track; add --drums_only, or drums in --instruments (\"drums, bass\")");
    }
    boolean steered = randomCount > 0 || !sessions.isEmpty() || (instruments != null && instruments.trim().length() > 0) || (genre != null && genre.trim().length() > 0);
    if ((prompt == null || prompt.trim().length() == 0) && !steered && workflowId == null) {
      say("Failed: give --prompt, --genre, --drums_only or --instruments, for example --prompt \"funk groove, slap bass, tight drums\"");
      usage();
      return 2;
    }
    String userPrompt = prompt;
    prompt = sessions.size() == 1 ? sessionPrompt(prompt, genre, sessions.get(0), lyrics != null && lyrics.trim().length() > 0) : musicPrompt(prompt, genre, drumsOnly, instruments, lyrics != null && lyrics.trim().length() > 0);
    if (Double.isNaN(bpm) || Double.isNaN(duration) || Double.isNaN(maxCost)) return 2;
    if (keyscale != null && keyscale.trim().length() > 0) {
      String k = keyscale(keyscale);
      if (k == null) {
        say("Failed: --keyscale is a key and mode, such as \"C major\", \"A minor\", \"F# minor\" or \"Bb major\" (also C, Am, F#m)");
        return 2;
      }
      keyscale = k;
    } else {
      keyscale = null;
    }
    if (timesig < 0 && timesigText != null && timesigText.trim().matches("\\d{1,2}\\s*/\\s*(2|4|8|16)")) {
      // A real meter Sogni cannot make (PyJav passes the app's, such as 5/4 or 7/8): Sogni's default is used.
      say("Note: Sogni makes 2/4, 3/4, 4/4 or 6/8, not " + timesigText.trim() + "; the music uses Sogni's default (4/4)");
      timesig = 0;
    }
    if (timesig < 0) {
      say("Failed: --timesig is beats per bar: 2, 3, 4 or 6 (also written 2/4, 3/4, 4/4 or 6/8)");
      return 2;
    }
    // A list in --model (turbo,sft or all) is a comparison, as --compare_models is, when that is left empty.
    List<String> randomModels = new ArrayList<String>();
    if (compareModels == null && model != null && (model.matches(".*[,; ].*") || model.trim().equalsIgnoreCase("all"))) {
      if (randomCount != 0) {
        // --random with a list of models: each drawn style made with each of them.
        for (String m : (model.trim().equalsIgnoreCase("all") ? "turbo,sft,music3" : model.trim().toLowerCase(java.util.Locale.ROOT)).split("[,; ]+")) {
          if (m.length() == 0 || randomModels.contains(m)) continue;
          if (!"turbo".equals(m) && !"sft".equals(m) && !"music3".equals(m)) {
            say("Failed: --model lists turbo, sft and music3 (or all), not " + m);
            return 2;
          }
          randomModels.add(m);
        }
        model = randomModels.isEmpty() ? "turbo" : randomModels.get(0);
      } else {
        compareModels = model;
        say("Note: --model " + model + " lists models: they are compared (as --compare_models)");
        String[] firstOne = model.trim().toLowerCase(java.util.Locale.ROOT).split("[,; ]+");
        model = firstOne.length == 0 || firstOne[0].equals("all") ? "turbo" : firstOne[0];
      }
    }
    if (randomModels.isEmpty()) randomModels.add(model);
    if (!"turbo".equals(model) && !"sft".equals(model) && !"music3".equals(model)) {
      say("Failed: --model is turbo, sft or music3 (a list, such as turbo,sft, compares them)");
      return 2;
    }
    List<String> models = new ArrayList<String>();
    if (compareModels != null) {
      String list = compareModels.trim().toLowerCase(java.util.Locale.ROOT);
      for (String m : (list.equals("all") ? "turbo,sft,music3" : list).split("[,; ]+")) {
        if (m.length() == 0 || models.contains(m)) continue;
        if (!"turbo".equals(m) && !"sft".equals(m) && !"music3".equals(m)) {
          say("Failed: --compare_models lists turbo, sft and music3 (or all), not " + m);
          return 2;
        }
        models.add(m);
      }
      if (models.size() < 2) {
        say("Failed: --compare_models needs two or more models, such as turbo,sft (or all)");
        return 2;
      }
      if (workflowId != null) {
        say("Failed: --compare_models starts new runs, so leave out --workflow");
        return 2;
      }
    }
    if (duration < 10 || duration > 600) {
      say("Failed: --duration is 10 to 600 seconds");
      return 2;
    }
    if (savePrompt && workflowId == null) {
      // After the checks, so the sheet holds the settings as sent ("C major", not "c").
      File sheet = savePrompt(promptName(genre), "Sogni " + model, prompt + settingsLine(bpm, duration, timesig, keyscale));
      say(sheet == null ? "Could not save the prompt" : "Saved prompt " + sheet.getName());
    }
    List<String> styles = new ArrayList<String>();
    if (randomCount != 0) {
      if (randomCount < 1 || randomCount > 50) {
        say("Failed: --random makes 1 to 50 tracks");
        return 2;
      }
      if (!models.isEmpty() || workflowId != null) {
        say("Failed: --random makes its own runs: leave out --compare_models and --workflow");
        return 2;
      }
      // The styles to draw from: --styles (PyJav passes Pulsekit's style list), else the --genre given.
      for (String st : (styleList == null ? "" : styleList).split("[|;,\n]")) if (st.trim().length() > 0 && !styles.contains(st.trim())) styles.add(st.trim());
      if (styles.isEmpty() && genre != null && genre.trim().length() > 0) styles.add(genre.trim());
      if (styles.isEmpty()) {
        say("Failed: --random needs styles to draw from: --styles \"Rock|Funk|Metal\" (PyJav gives Pulsekit's list)");
        return 2;
      }
    }
    String key = SogniApi.findKey(keyFile);
    if (key == null) {
      say("Failed: no Sogni API key. Choose a key file in File > Drum Midi Settings (Sogni API key file), give --key_file "
          + "with a text file holding SOGNI_API_KEY=<your key>, or set SOGNI_API_KEY. Get the key at https://dashboard.sogni.ai (account menu).");
      return 1;
    }
    SogniApi api = new SogniApi(apiBase, key);
    // --random, --compare_models and --multi_session each make one track a run (their steps after need one).
    if (randomCount > 0) {
      return random(api, randomCount, styles, seed, userPrompt, drumsOnly, instruments, sessions, randomModels, durationGiven ? duration : -1, bpmGiven ? bpm : -1,
          keyGiven ? keyscale : null, timesigGiven ? timesig : -1, lyrics, confirm, maxCost, deleteFromSogni);
    }
    if (sessions.size() > 1) {
      if (workflowId != null) {
        say("Failed: --multi_session starts new runs, so leave out --workflow");
        return 2;
      }
      return sessions(api, sessions, models.isEmpty() ? randomModels : models, out, genre, userPrompt, duration, bpm, keyscale, timesig, confirm, maxCost, deleteFromSogni);
    }
    if (!models.isEmpty()) return compare(api, models, out, genre, prompt, duration, bpm, keyscale, timesig, lyrics, confirm, maxCost, deleteFromSogni, testing);
    String input = musicInput(prompt, duration, bpm, keyscale, timesig, model, lyrics);
    if (workflowId != null) say("Fetching the result of workflow " + workflowId);
    else say("Music: " + prompt);
    say("Model " + model + ", " + SogniApi.number(duration) + " s"
        + (bpm > 0 ? ", " + SogniApi.number(bpm) + " BPM" : "") + (keyscale != null ? ", " + keyscale : "")
        + (timesig > 0 ? ", " + (timesig == 6 ? "6/8" : timesig + "/4") : ""));
    if (SogniApi.noFilter) say("Content filter: off (Sogni's Safe Content Filter does not check this run)");
    try {
      // --workflow fetches a run that already finished (paid for) instead of starting a new one.
      String id = workflowId != null && workflowId.length() > 0 ? workflowId : api.start(input, confirm, maxCost);
      say("Workflow: " + id);
      Map<String, Object> wf = api.waitFor(id, 15 * 60 * 1000L, new SogniApi.Log() {
        public void line(String s) {
          say(s);
        }
      });
      String status = SogniApi.str(wf.get("status"));
      List<Map<String, Object>> audio = SogniApi.audioArtifacts(wf);
      if (audio.isEmpty()) {
        say("Failed: " + why(api, id, wf));
        return 1;
      }
      // Each variation (--variations): the first as named, then <name>_Variated2, _Variated3...
      List<Map<String, Object>> keep = SogniApi.variationsOf(wf, audio);
      File file = null;
      for (int v = 0; v < keep.size(); v++) {
        String url = SogniApi.str(keep.get(v).get("url"));
        String mime = SogniApi.str(keep.get(v).get("mimeType"));
        String ext = SogniApi.extension(url, SogniApi.extension(mime, ".mp3"));
        // By default the track is named for its genre and run: sogni-Rock-Ballad-6f1262f1.mp3.
        File one = inWork(out != null ? out : trackName(genre, id) + (nameTag.isEmpty() ? "" : "-" + nameTag) + ext);
        // The file is named for what Sogni sent (an .mp3 is not written as .wav), and nothing is overwritten.
        String given = SogniApi.extension(one.getName(), null);
        if (given != null && !given.equals(ext)) one = new File(one.getPath().substring(0, one.getPath().length() - given.length()) + ext);
        // No extension typed (Song%n, say): Sogni's own.
        if (given == null) one = new File(one.getPath() + ext);
        String stem = one.getPath().substring(0, one.getPath().length() - (SogniApi.extension(one.getName(), null) == null ? 0 : ext.length()));
        if (v > 0) {
          stem = SogniApi.variationName(stem, v);
          one = new File(stem + ext);
        }
        for (int n = 1; one.exists(); n++) one = new File(stem + "(" + n + ")" + ext);
        byte[] data = api.download(url);
        FileOutputStream fos = new FileOutputStream(one);
        try {
          fos.write(data);
        } finally {
          fos.close();
        }
        say("Wrote " + one.getName() + " (" + (data.length / 1024) + " KB)");
        if (file == null) {
          file = one;
          resultFile = one.getName();
        }
      }
      if (keep.size() > 1) say("Variations: " + keep.size());
      if (!"completed".equals(status)) say("Note: workflow " + status);
      // --delete_from_sogni: the render deleted on Sogni now that it is saved here.
      if (deleteFromSogni) for (String line : api.deleteProjects(wf, inWork("sogni_workflow_record.txt"))) say(line);
      say("Succeeded: " + file.getName());
    } catch (SogniApi.ApiException ex) {
      say("Failed: " + ex.getMessage());
      return 1;
    } catch (IOException ex) {
      say("Failed: " + ex.getMessage());
      // Still going on Sogni: --workflow downloads it later, without starting (or paying for) a new run.
      String m = String.valueOf(ex.getMessage());
      if (m.startsWith("Timed out; the workflow ")) say("It may still finish on Sogni: run again with --workflow " + m.substring(24).split(" ")[0] + " to download it.");
      return 1;
    }
    return 0;
  }

  /**
   * The request for one model. Music 3 has no tempo, key or time-signature controls, so they go
   * into its prompt, and it makes at most 300 s.
   */
  static String musicInput(String prompt, double duration, double bpm, String keyscale, int timesig, String model, String lyrics) {
    if (!"music3".equals(model)) return SogniApi.musicInput("Pulsekit music", prompt, duration, bpm, keyscale, timesig, model, lyrics);
    // Tempo, key and meter lead the prompt, where Music 3 heeds them most ("120 BPM, C major, 4/4. Solo drum kit...").
    List<String> lead = new ArrayList<String>();
    if (bpm > 0) lead.add(SogniApi.number(bpm) + " BPM");
    if (keyscale != null) lead.add(keyscale);
    if (timesig > 0) lead.add(timesig == 6 ? "6/8" : timesig + "/4");
    String p = lead.isEmpty() ? prompt : String.join(", ", lead) + ". " + prompt;
    // Its length is a ceiling: an instrumental without sections ends early (25 s of 120), so it gets a section skeleton.
    String sections = lyrics != null && lyrics.trim().length() > 0 ? lyrics : music3Sections(duration);
    return SogniApi.musicInput("Pulsekit music", p, Math.min(duration, 300), 0, null, 0, model, sections);
  }

  /** Music 3's section tags for an instrumental of about `duration` seconds, one per line: enough of them to fill it. */
  static String music3Sections(double duration) {
    List<String> s = new ArrayList<String>();
    s.add("[Intro]");
    // About 20 s a section.
    int middle = Math.max(3, (int) Math.round(Math.min(duration, 300) / 20.0) - 2);
    String[] cycle = {"[Verse]", "[Chorus]", "[Verse]", "[Chorus]", "[Bridge]", "[Chorus]"};
    for (int i = 0; i < middle; i++) s.add(cycle[i % cycle.length]);
    s.add("[Outro]");
    return String.join("\n", s);
  }

  /**
   * --compare_models: the same request made by each model listed, all started at once, each track
   * saved with its model in its name (sogni-Rock-6f1262f1-turbo.mp3). PyJav then measures them and
   * ranks them ("Compared: <model> <file>" lines name them).
   */
  static int compare(SogniApi api, List<String> models, String out, String genre, String prompt, double duration, double bpm, String keyscale,
      int timesig, String lyrics, boolean confirm, double maxCost, boolean deleteFromSogni, boolean testing) throws Exception {
    say("Music: " + prompt);
    say("Comparing " + models.size() + " models (each is a run of its own, paid for): " + String.join(", ", models));
    if (testing) say("Note: --test checks one track; with --compare_models each track is measured and ranked instead (--compare_to_file_sets makes their drum MIDI)");
    if (models.contains("music3") && duration > 300) say("Note: music3 makes at most 300 s, so its track is shorter");
    List<String[]> jobs = new ArrayList<String[]>();
    for (String m : models) jobs.add(new String[] {m, m, prompt, genre});
    return runAll(api, jobs, out, true, duration, bpm, keyscale, timesig, lyrics, confirm, maxCost, deleteFromSogni);
  }

  /**
   * --random N: N tracks, each in a style drawn from `styles` (no style twice until all are used),
   * all started at once, each named for its style (sogni-Funk-6f1262f1.mp3). PyJav measures them
   * as it does a comparison ("Compared: <style> <file>"), and --compare_to_file_sets and --zip work the same.
   */
  static int random(SogniApi api, int count, List<String> styles, long seed, String userPrompt, boolean drumsOnly, String instruments, List<String> sessions,
      List<String> models, double duration, double bpm, String keyscale, int timesig, String lyrics, boolean confirm, double maxCost, boolean deleteFromSogni)
      throws Exception {
    java.util.Random r = new java.util.Random(seed);
    List<String> bag = new ArrayList<String>();
    List<String[]> jobs = new ArrayList<String[]>();
    List<String> drawn = new ArrayList<String>();
    if (bpm < 0) drawn.add("tempo");
    if (keyscale == null) drawn.add("key");
    if (timesig < 0) drawn.add("time signature");
    if (duration < 0) drawn.add("length");
    for (int i = 0; i < count; i++) {
      if (bag.isEmpty()) bag.addAll(styles);
      String style = bag.remove(r.nextInt(bag.size()));
      // The settings left out, drawn for the track (the same for each model and session, so they compare).
      double b = bpm >= 0 ? bpm : styleBpm(style, r);
      String k = keyscale != null ? keyscale : randomKey(r);
      int t = timesig >= 0 ? timesig : styleTimesig(style, r);
      double d = duration >= 0 ? duration : 30 + r.nextInt(61);
      // Each instrument session (--multi_session) a track of its own; one session, or none, as before.
      List<String> each = sessions.size() > 1 ? sessions : java.util.Collections.singletonList(sessions.size() == 1 ? sessions.get(0) : "");
      for (String session : each) {
        String p = session.length() > 0 ? sessionPrompt(userPrompt, style, session, lyrics != null && lyrics.trim().length() > 0) : musicPrompt(userPrompt, style, drumsOnly, instruments, lyrics != null && lyrics.trim().length() > 0);
        String tag = sessions.size() > 1 ? session : "";
        for (String m : models) {
          String end = (tag.length() > 0 ? "-" + tag : "") + (models.size() > 1 ? "-" + m : "");
          String label = promptName(style).substring(6) + end;
          jobs.add(new String[] {label, m, p, style, String.valueOf(b), k == null ? "" : k, String.valueOf(t), String.valueOf(d), end.length() > 0 ? end.substring(1) : "",
              m.equals(models.get(0)) ? "1" : ""});
        }
      }
    }
    say("Random styles: " + count + " tracks" + (sessions.size() > 1 ? ", each in " + sessions.size() + " instrument sessions (" + String.join(", ", sessions) + ")" : "")
        + (models.size() > 1 ? ", each made with " + String.join(" and ", models) : " with " + models.get(0)) + " ("
        + jobs.size() + (jobs.size() == 1 ? " run" : " runs") + ", each paid for), seed " + seed + (drawn.isEmpty() ? "" : "; drawn for each track: " + String.join(", ", drawn)));
    for (String[] j : jobs) {
      if (!"1".equals(j[9])) continue;
      say("Style " + j[3] + ": " + settingsLine(Double.parseDouble(j[4]), Double.parseDouble(j[7]), Integer.parseInt(j[6]), j[5].isEmpty() ? null : j[5]).trim()
          + " \u00b7 " + j[2]);
    }
    return runAll(api, jobs, null, false, duration, bpm, keyscale, timesig, lyrics, confirm, maxCost, deleteFromSogni);
  }

  /** A tempo that suits a style's name (drum and bass fast, a ballad slow...), else one between 85 and 135. */
  static double styleBpm(String style, java.util.Random r) {
    String s = style.toLowerCase(java.util.Locale.ROOT);
    int[][] ranges = {{170, 176}, {138, 142}, {136, 150}, {160, 190}, {120, 130}, {125, 135}, {84, 96}, {60, 76}, {68, 80}, {95, 105}, {100, 116}, {130, 150},
        {150, 180}, {110, 125}, {90, 100}};
    String[][] words = {{"dnb", "drum and bass", "drum & bass", "jungle", "neurofunk", "liquid", "darkstep", "atmospheric dnb"}, {"dubstep", "riddim"},
        {"trance", "hardstyle"}, {"punk", "hardcore", "speed metal", "thrash", "breakcore", "gabber"}, {"house", "garage", "disco", "amapiano"},
        {"techno", "electro", "complextro"}, {"hip-hop", "hip hop", "boom bap", "rap", "lo-fi", "lofi"}, {"ballad", "ambient", "chillout", "downtempo"},
        {"reggae", "dub", "trip-hop", "trip hop", "chopped"}, {"funk", "soul", "r&b", "neo soul", "afrobeat"}, {"rock", "pop", "indie", "country", "blues"},
        {"trap", "drill", "footwork"}, {"metal", "deathcore", "djent", "doom"}, {"latin", "salsa", "reggaeton", "dembow", "cumbia", "bachata", "baile"},
        {"jazz", "swing", "bossa"}};
    for (int i = 0; i < words.length; i++) {
      for (String w : words[i]) if (s.contains(w)) return ranges[i][0] + r.nextInt(ranges[i][1] - ranges[i][0] + 1);
    }
    return 85 + r.nextInt(51);
  }

  static final String[] KEYS = {"C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"};

  /** Any of the 24 keys ("F# minor"). */
  static String randomKey(java.util.Random r) {
    return KEYS[r.nextInt(KEYS.length)] + (r.nextBoolean() ? " major" : " minor");
  }

  /** The beats a bar a style's name says (a 6/8, a waltz), else mostly 4: 4 (8 in 10), 3 or 6. */
  static int styleTimesig(String style, java.util.Random r) {
    String s = style.toLowerCase(java.util.Locale.ROOT);
    if (s.contains("6/8")) return 6;
    if (s.contains("3/4") || s.contains("waltz")) return 3;
    int n = r.nextInt(10);
    return n < 8 ? 4 : n == 8 ? 3 : 6;
  }

  /**
   * Several runs at once, `jobs` as {label, model, prompt, genre}: all started, then each waited for
   * and downloaded. `oneName`: every track takes the first run's name and its label
   * (sogni-Rock-6f1262f1-turbo.mp3); else each is named for its own genre and run.
   */
  static int runAll(SogniApi api, List<String[]> jobs, String out, boolean oneName, double duration, double bpm, String keyscale, int timesig,
      String lyrics, boolean confirm, double maxCost, boolean deleteFromSogni) throws Exception {
    if (SogniApi.noFilter) say("Content filter: off (Sogni's Safe Content Filter does not check this run)");
    // Sogni runs at most MAX_ACTIVE workflows of an account at once: the rest wait, and each starts
    // when one before it is over (a start Sogni turns away for that reason is tried again later).
    List<String> ids = new ArrayList<String>();
    for (int i = 0; i < jobs.size(); i++) ids.add(null);
    boolean[] failed = new boolean[jobs.size()];
    List<Integer> active = new ArrayList<Integer>();
    List<String> made = new ArrayList<String>();
    String[] shared = {null};
    int next = 0;
    int waited = 0;
    int done = 0;
    // Runs that made nothing (did not start, or no audio).
    int lost = 0;
    // Sogni's start rate limit (429): the waits in a row for one run, and when the next start may be tried.
    int rateWaits = 0;
    long rateUntil = 0;
    if (jobs.size() > MAX_ACTIVE) say(jobs.size() + " runs, " + MAX_ACTIVE + " at a time (Sogni's limit): each starts when one before it is over");
    while (next < jobs.size() || !active.isEmpty()) {
      boolean full = false;
      while (next < jobs.size() && active.size() < MAX_ACTIVE && !full) {
        String[] j = jobs.get(next);
        // Waiting out the start rate limit: the runs going on are finished first.
        if (System.currentTimeMillis() < rateUntil && !active.isEmpty()) break;
        try {
          // A random track's own settings ({..., bpm, key, timesig, duration, model}), else the run's.
          String id = j.length > 7 ? api.start(musicInput(j[2], Double.parseDouble(j[7]), Double.parseDouble(j[4]), j[5].isEmpty() ? null : j[5],
              Integer.parseInt(j[6]), j[1], lyrics), confirm, maxCost) : api.start(musicInput(j[2], duration, bpm, keyscale, timesig, j[1], lyrics), confirm, maxCost);
          say(kindOf(oneName, j[0]) + j[0] + ": workflow " + id + (jobs.size() > MAX_ACTIVE ? " (" + (next + 1) + " of " + jobs.size() + ")" : ""));
          ids.set(next, id);
          active.add(next);
          // One name for all of them, from the first run (sogni-Rock-6f1262f1-turbo.mp3, sogni-Rock-6f1262f1-sft.mp3).
          if (shared[0] == null) shared[0] = out != null ? out.replaceAll("\\.[A-Za-z0-9]{2,4}$", "") : trackName(jobs.get(0)[3], id) + (nameTag.isEmpty() || jobs.get(0)[0].startsWith(nameTag) ? "" : "-" + nameTag);
          next++;
          waited = 0;
          rateWaits = 0;
        } catch (Exception ex) {
          if (startLimited(ex) && rateWaits < RATE_PATIENCE) {
            // Sogni's start rate limit (429: "Creative workflow start rate limit exceeded", met after some 320
            // starts in a row): the same run tried again after a wait, not given up (each later run failed at once).
            full = true;
            int wait = Math.max(RATE_WAIT_S, retryAfter(ex));
            if (rateWaits == 0 || rateWaits % 10 == 0) say("Sogni's start rate limit reached: waiting " + wait + " s before starting " + j[0] + " (" + (next + 1) + " of " + jobs.size() + ")");
            rateWaits++;
            // The runs going on finish meanwhile; with none, only the wait.
            if (active.isEmpty()) Thread.sleep(wait * 1000L);
            else rateUntil = System.currentTimeMillis() + wait * 1000L;
          } else if (tooManyActive(ex) && (!active.isEmpty() || waited < 20)) {
            // Others of the account's runs are going on: wait for one of these (or a while) and try again.
            full = true;
            if (active.isEmpty()) {
              if (waited == 0) say("Sogni has " + MAX_ACTIVE + " runs going on already: waiting to start " + j[0]);
              waited++;
              Thread.sleep(30000L);
            }
          } else {
            say(kindOf(oneName, j[0]) + j[0] + " did not start: " + ex.getMessage());
            failed[next] = true;
            next++;
            done++;
            lost++;
          }
        }
      }
      if (active.isEmpty()) continue;
      // The oldest run going on: waited for, downloaded, and its place given to the next.
      int i = active.remove(0);
      // Each run's variations (--variations): every one saved, under the run's label.
      List<String> files = finishRun(api, jobs.get(i), ids.get(i), oneName, shared[0], deleteFromSogni);
      if (files.isEmpty()) lost++;
      made.addAll(files);
      // The count so far (PyJav shows it on the status line: 12/300).
      done++;
      if (jobs.size() > 1) say("Tracks: " + done + " of " + jobs.size() + " done (" + made.size() + " made" + (lost > 0 ? ", " + lost + " failed" : "") + ")");
    }
    if (made.isEmpty()) {
      say("Failed: no track was made");
      return 1;
    }
    resultFile = made.get(0);
    say("Succeeded: " + String.join(", ", made));
    return 0;
  }

  /** What a run's label names in the log: a model ("Model sft"), an instrument session ("Session drums_bass"), or a style. */
  static String kindOf(boolean oneName, String label) {
    if (!oneName) return "Style ";
    return label.matches("drums(_bass|_guitar|_bass_guitar)?(-.*)?") ? "Session " : "Model ";
  }

  /** At most this many of an account's Sogni workflows run at once (Sogni turns away more). */
  static final int MAX_ACTIVE = 10;

  /** Whether Sogni turned a start away for the account's runs going on ("409 Too many active creative workflows"). */
  /** A start refused for Sogni's start rate limit (429), waited out (RATE_WAIT_S at least, Retry-After when longer) up to RATE_PATIENCE times in a row. */
  static final int RATE_WAIT_S = Integer.getInteger("sogni.rateWait", 60), RATE_PATIENCE = 60;

  /** --no_compare: the tracks are named "Track:", not "Compared:" (PyJav reads both). */
  static boolean noCompare;

  static boolean startLimited(Exception ex) {
    if (ex instanceof SogniApi.ApiException && ((SogniApi.ApiException) ex).status == 429) return true;
    String m = ex.getMessage() == null ? "" : ex.getMessage();
    return m.contains("(429)") || m.toLowerCase(java.util.Locale.ROOT).contains("rate limit");
  }

  static int retryAfter(Exception ex) {
    return ex instanceof SogniApi.ApiException ? Math.max(0, ((SogniApi.ApiException) ex).retryAfter) : 0;
  }

  static boolean tooManyActive(Exception ex) {
    String m = ex.getMessage() == null ? "" : ex.getMessage();
    return m.contains("Too many active") || m.contains("409") && m.toLowerCase(java.util.Locale.ROOT).contains("active");
  }

  /** A run's tracks (each variation): waited for, downloaded and written; their files' names, none when it made none. */
  static List<String> finishRun(SogniApi api, String[] job, String id, boolean oneName, String shared, boolean deleteFromSogni) {
    String label = job[0];
    String what = kindOf(oneName, label) + label;
    try {
      Map<String, Object> wf = api.waitFor(id, 15 * 60 * 1000L, new SogniApi.Log() {
        public void line(String s) {
          say(s);
        }
      });
      List<Map<String, Object>> audio = SogniApi.audioArtifacts(wf);
      List<String> names = new ArrayList<String>();
      if (audio.isEmpty()) {
        say(what + " made no audio: " + why(api, id, wf));
        return names;
      }
      List<Map<String, Object>> keep = SogniApi.variationsOf(wf, audio);
      String first = oneName ? shared + "-" + label : trackName(job[3], id) + (job.length > 8 && job[8].length() > 0 ? "-" + job[8] : nameTag.isEmpty() ? "" : "-" + nameTag);
      for (int v = 0; v < keep.size(); v++) {
        String url = SogniApi.str(keep.get(v).get("url"));
        String ext = SogniApi.extension(url, SogniApi.extension(SogniApi.str(keep.get(v).get("mimeType")), ".mp3"));
        // The first as named, then <name>_Variated2, _Variated3...
        String base = SogniApi.variationName(first, v);
        File file = inWork(base + ext);
        for (int n = 1; file.exists(); n++) file = inWork(base + "(" + n + ")" + ext);
        byte[] data = api.download(url);
        FileOutputStream fos = new FileOutputStream(file);
        try {
          fos.write(data);
        } finally {
          fos.close();
        }
        say("Wrote " + file.getName() + " (" + (data.length / 1024) + " KB)");
        // PyJav's line for each track (its file sets, the comparison): "Track:" when nothing is compared.
        // A variation keeps its run's label (model, style, session), so it goes where its run goes.
        say((noCompare ? "Track: " : "Compared: ") + label + " " + file.getName());
        names.add(file.getName());
      }
      if (keep.size() > 1) say(what + ": " + keep.size() + " variations");
      if (deleteFromSogni) for (String line : api.deleteProjects(wf, inWork("sogni_workflow_record.txt"))) say(line);
      return names;
    } catch (Exception ex) {
      say(what + " failed: " + ex.getMessage() + " (workflow " + id + ": --workflow " + id + " downloads it later)");
      return new ArrayList<String>();
    }
  }

  static void usage() {
    say("Usage: java SogniMusic [output.mp3] [--prompt text] [--genre style] [--saveprompt] [--multi_session] [--drums_only] [--drums_bass] [--drums_guitar] [--drums_bass_guitar] [--drums_piano] [--drums_synth] [--full_band] [--piano_only] [--synth_only] [--bass_only] [--guitar_only] [--instruments list] [--bpm N] [--duration seconds] "
        + "[--keyscale key] [--timesig 2|3|4|6] [--model turbo|sft|music3] [--compare_models turbo,sft,music3|all] [--compare_to_file_sets] [--no_compare] [--random N] [--styles list] [--seed N] [--zip] [--zip_delete] [--zip_by_session] [--lyrics text] [--key_file credentials.txt] [--no_filter] [--confirm_cost] [--max_cost N] [--variations N] [--workflow id] [--delete_from_sogni] [--no_wav] [--test] [--vst] [--batchdir <folder>] [--outdir <folder>] [--zip_outdir <folder>]");
  }

  /**
   * A file in the work folder. On the phone PyJav runs programs inside the app, where a bare name
   * would land in the process's own folder ("/", read-only), so names are placed under PyJav's
   * work folder (pulsekit.work, else user.dir); an absolute path stays as given.
   */
  static File inWork(String name) {
    File f = new File(name);
    if (f.isAbsolute()) return f;
    // Android ignores setting user.dir (it stays "/", read-only), so PyJav's own work folder comes first.
    String dir = work != null && work.length() > 0 ? work : System.getProperty("user.dir", ".");
    return new File(dir, name);
  }

  /**
   * Why a run made no audio: the failed step's own words, from the record or the event list. When
   * Sogni gives none, the record is saved as sogni_workflow_failed.json to look at.
   */
  static String why(SogniApi api, String id, Map<String, Object> wf) {
    String why = SogniApi.problem(wf);
    if (!why.startsWith("workflow ")) return why;
    try {
      List<String> found = new ArrayList<String>();
      SogniApi.reasons(api.events(id), found);
      if (!found.isEmpty()) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < found.size() && i < 3; i++) sb.append(i == 0 ? "" : "; ").append(found.get(i));
        return sb.toString();
      }
    } catch (IOException ignored) {
      // Fall back to the saved record.
    }
    try {
      File raw = inWork("sogni_workflow_failed.json");
      FileOutputStream fos = new FileOutputStream(raw);
      try {
        fos.write(SogniApi.toJson(wf).getBytes(StandardCharsets.UTF_8));
      } finally {
        fos.close();
      }
      return why + " (Sogni gave no reason; the workflow record is saved as " + raw.getName() + ")";
    } catch (IOException ex) {
      return why;
    }
  }

  /**
   * A key as Sogni takes it ("C major", "F# minor"): from "c", "Am", "f#m", "Bb", "a minor" and the
   * like. Null when it is not a key.
   */
  static String keyscale(String value) {
    java.util.regex.Matcher m = java.util.regex.Pattern
        .compile("^\\s*([A-Ga-g])\\s*(#|b|\u266f|\u266d|sharp|flat)?\\s*(m|min|minor|maj|major)?\\s*$", java.util.regex.Pattern.CASE_INSENSITIVE)
        .matcher(value);
    if (!m.matches()) return null;
    String note = m.group(1).toUpperCase();
    String acc = m.group(2) == null ? "" : m.group(2).toLowerCase();
    if (acc.equals("\u266f") || acc.equals("sharp")) acc = "#";
    if (acc.equals("\u266d") || acc.equals("flat")) acc = "b";
    String mode = m.group(3) == null ? "" : m.group(3).toLowerCase();
    return note + acc + (mode.startsWith("m") && !mode.startsWith("maj") ? " minor" : " major");
  }

  /**
   * Arguments as typed by hand: "--workflow wf_1" given as one argument becomes the switch and its
   * value, and a switch given twice in a row (--workflow --workflow wf_1) counts once.
   */
  static String[] tidy(String[] args) {
    List<String> out = new ArrayList<String>();
    for (String a : args) {
      String t = a == null ? "" : a.trim();
      int sp = t.startsWith("--") ? t.indexOf(' ') : -1;
      List<String> parts = new ArrayList<String>();
      if (sp > 0) {
        parts.add(t.substring(0, sp));
        parts.add(t.substring(sp + 1).trim());
      } else {
        parts.add(a);
      }
      for (String p : parts) {
        if (p.startsWith("--") && !out.isEmpty() && p.equals(out.get(out.size() - 1))) continue;
        out.add(p);
      }
    }
    return out.toArray(new String[0]);
  }

  /** A number for `flag`, or NaN after saying what is wrong. */
  static double number(String flag, String value) {
    try {
      return Double.parseDouble(value.trim());
    } catch (NumberFormatException ex) {
      say("Failed: " + flag + " needs a number, not \"" + value + "\"");
      return Double.NaN;
    }
  }

  /**
   * Beats per bar, as Sogni takes them: 2, 3, 4 or 6 (6/8). "4/4", "3/4", "2/4" and "6/8" are read
   * the same way. -1 for anything else.
   */
  static int timesig(String value) {
    String v = value == null ? "" : value.trim();
    if (v.equals("2") || v.equals("2/4")) return 2;
    if (v.equals("3") || v.equals("3/4")) return 3;
    if (v.equals("4") || v.equals("4/4")) return 4;
    if (v.equals("6") || v.equals("6/8")) return 6;
    return -1;
  }

  /**
   * The musical settings under the prompt in a saved sheet, as Sogni's own tools write them into a
   * prompt: "\n\nTempo: 120 BPM. Duration: 120 s. Time signature: 4/4. Key: C major." Unset ones
   * are left out.
   */
  static String settingsLine(double bpm, double duration, int timesig, String keyscale) {
    StringBuilder sb = new StringBuilder();
    if (bpm > 0) sb.append("Tempo: ").append(SogniApi.number(bpm)).append(" BPM. ");
    if (duration > 0) sb.append("Duration: ").append(SogniApi.number(duration)).append(" s. ");
    if (timesig > 0) sb.append("Time signature: ").append(timesig == 6 ? "6/8" : timesig + "/4").append(". ");
    if (keyscale != null && keyscale.length() > 0) sb.append("Key: ").append(keyscale).append(". ");
    return sb.length() == 0 ? "" : "\n\n" + sb.toString().trim();
  }

  /** sogni-<genre>-<first 8 signs of the run's id>: each run's track gets its own name. */
  /** What plays in the tracks, for their names ("" when the prompt alone says it). */
  static String nameTag = "";

  /** --drums_only: "drums"; --instruments "Drums, bass": "drums_bass" (at most 40 characters); else "". */
  static String instrumentsTag(boolean drumsOnly, String instruments) {
    if (drumsOnly) return "drums";
    if (instruments == null || instruments.trim().isEmpty()) return "";
    StringBuilder sb = new StringBuilder();
    for (String part : instruments.split("[,;/+&]")) {
      String w = part.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
      if (w.isEmpty()) continue;
      if (sb.length() > 0) sb.append('_');
      sb.append(w);
    }
    String t = sb.toString();
    return t.length() > 40 ? t.substring(0, 40).replaceAll("[_-]+$", "") : t;
  }

  static String trackName(String genre, String workflowId) {
    String id = workflowId == null ? "" : workflowId;
    int us = id.lastIndexOf('_');
    if (us >= 0) id = id.substring(us + 1);
    id = id.replaceAll("[^A-Za-z0-9]", "");
    if (id.length() > 8) id = id.substring(0, 8);
    return promptName(genre) + (id.length() == 0 ? "" : "-" + id);
  }

  /** "sogni-" and the genre, spaces and symbols as hyphens ("Deep House" → sogni-Deep-House). */
  static String promptName(String genre) {
    String g = genre == null ? "" : genre.trim().replaceAll("[^A-Za-z0-9]+", "-").replaceAll("^-+|-+$", "");
    return "sogni-" + (g.length() == 0 ? "music" : g);
  }

  /**
   * Writes `prompt` as a Pulsekit prompt sheet (PKPROMPT1, as PromptRun.encode writes it):
   * name, category Music, the model, type AI, then the prompt. Never over an existing file.
   */
  static File savePrompt(String name, String model, String prompt) {
    StringBuilder sb = new StringBuilder();
    sb.append("PKPROMPT1\n").append(name).append("\n\n\n\n\n");
    sb.append("Category: Music\n");
    sb.append("Model: ").append(model).append('\n');
    sb.append("Reference file 1: \n");
    sb.append("Reference file 2: \n");
    sb.append("Type: ai\n");
    sb.append("---\n");
    sb.append(prompt);
    File file = inWork(name + ".prompt");
    for (int n = 1; file.exists(); n++) file = inWork(name + "(" + n + ").prompt");
    try {
      FileOutputStream fos = new FileOutputStream(file);
      try {
        fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
      } finally {
        fos.close();
      }
      promptSheet = file;
      promptText = sb.toString();
      return file;
    } catch (IOException ex) {
      return null;
    }
  }

  /** The switches of the sessions given ("--drums_only and --drums_bass"). */
  static String sessionSwitches(List<String> sessions) {
    List<String> out = new ArrayList<String>();
    for (String s : sessions) out.add(s.equals("drums") ? "--drums_only" : solo(s) ? "--" + s + "_only" : "--" + s);
    return String.join(", ", out);
  }

  /**
   * --multi_session: the request made in each instrument session (and with each model in a list),
   * each a run of its own, named with its session (sogni-Funk-6f1262f1-drums_bass.mp3); PyJav
   * measures and ranks them as a comparison.
   */
  static int sessions(SogniApi api, List<String> sessions, List<String> models, String out, String genre, String userPrompt, double duration, double bpm,
      String keyscale, int timesig, boolean confirm, double maxCost, boolean deleteFromSogni) throws Exception {
    List<String[]> jobs = new ArrayList<String[]>();
    for (String session : sessions) {
      String p = sessionPrompt(userPrompt, genre, session, false);
      say("Session " + session + ": " + p);
      for (String m : models) jobs.add(new String[] {session + (models.size() > 1 ? "-" + m : ""), m, p, genre});
    }
    say("Instrument sessions: " + String.join(", ", sessions) + (models.size() > 1 ? ", each made with " + String.join(" and ", models) : " with " + models.get(0))
        + " (" + jobs.size() + " runs, each paid for)");
    return runAll(api, jobs, out, true, duration, bpm, keyscale, timesig, null, confirm, maxCost, deleteFromSogni);
  }

  /**
   * An instrument session's prompt: those instruments alone, in the words a music model follows
   * best. Only what is wanted is named (a music model hears "no synths" as "synths"; Sogni has no
   * negative prompt), and "drum and bass" (a genre) is never said for drums with bass.
   */
  static String sessionPrompt(String prompt, String genre, String session) {
    return sessionPrompt(prompt, genre, session, false);
  }

  /** `sung`: Full band has lyrics to sing (a singer asked for), else it plays as an instrumental band. */
  static String sessionPrompt(String prompt, String genre, String session, boolean sung) {
    if (session.equals("drums")) return musicPrompt(prompt, genre, true, null, false);
    if (session.equals("full_band")) return fullBandPrompt(prompt, genre, sung);
    if (solo(session)) return soloPrompt(prompt, genre, session);
    String g = genre == null ? "" : genre.trim();
    String style = prompt == null ? "" : prompt.trim();
    StringBuilder sb = new StringBuilder();
    if (session.equals("drums_bass")) sb.append("Rhythm section duo, drum kit and bass guitar only");
    else if (session.equals("drums_guitar")) sb.append("Duo, drum kit and electric guitar only");
    else if (session.equals("drums_piano")) sb.append("Duo, drum kit and acoustic piano only");
    else if (session.equals("drums_synth")) sb.append("Duo, drum kit and synthesizer only");
    else sb.append("Power trio, drum kit, bass guitar and electric guitar only");
    if (g.length() > 0) sb.append(", ").append(g).append(" groove");
    if (style.length() > 0) sb.append(", ").append(style);
    if (session.equals("drums_bass")) {
      sb.append(". Kick drum, snare drum, hi-hat, toms and cymbals locked with a bass guitar line. Just drums and bass guitar playing together, "
          + "dry studio recording, instrumental.");
    } else if (session.equals("drums_guitar")) {
      sb.append(". Kick drum, snare drum, hi-hat, toms and cymbals with one electric guitar playing riffs and chords. Just drums and guitar playing together, "
          + "dry studio recording, instrumental.");
    } else if (session.equals("drums_piano")) {
      sb.append(". Kick drum, snare drum, hi-hat, toms and cymbals with one acoustic piano playing chords and a melody. Just drums and piano playing together, "
          + "dry studio recording, instrumental.");
    } else if (session.equals("drums_synth")) {
      sb.append(". Kick drum, snare drum, hi-hat, toms and cymbals with one synthesizer playing chords and a lead line. Just drums and synthesizer playing together, "
          + "dry studio recording, instrumental.");
    } else {
      sb.append(". Kick drum, snare drum, hi-hat, toms and cymbals, a bass guitar line and one electric guitar. Just the three of them playing together, "
          + "dry studio recording, instrumental.");
    }
    return sb.toString();
  }

  /**
   * --full_band: the whole band, the drums named first and all the way through (a prompt listing instruments
   * alone made tracks without drums), with a lead singer when there are lyrics.
   */
  static String fullBandPrompt(String prompt, String genre, boolean sung) {
    String g = genre == null ? "" : genre.trim();
    String style = prompt == null ? "" : prompt.trim();
    StringBuilder sb = new StringBuilder(sung ? "Full band song with a lead singer" : "Full band instrumental");
    if (g.length() > 0) sb.append(", ").append(g);
    if (style.length() > 0) sb.append(", ").append(style);
    sb.append(". A drummer on an acoustic drum kit plays the beat from start to end: kick drum, snare drum, hi-hat, toms, crash and ride cymbals, "
        + "the drums loud and clear in the mix. With an electric bass guitar, electric guitars and a synthesizer");
    sb.append(sung ? ", and lead vocals singing the lyrics." : ", instrumental.");
    return sb.toString();
  }

  /** A session of one instrument with no drums (--piano_only, --synth_only, --bass_only, --guitar_only). */
  static boolean solo(String session) {
    return session.equals("piano") || session.equals("synth") || session.equals("bass") || session.equals("guitar");
  }

  /**
   * --piano_only, --synth_only, --bass_only, --guitar_only: the instrument alone, unaccompanied. Only it is
   * named (a music model hears "no drums" as "drums"): a solo performer in the style's groove.
   */
  static String soloPrompt(String prompt, String genre, String session) {
    String g = genre == null ? "" : genre.trim();
    String style = prompt == null ? "" : prompt.trim();
    String[] w = session.equals("piano") ? new String[] {"Solo acoustic piano, unaccompanied pianist", " piano piece",
        ". Chords and a melody on one acoustic piano, left hand and right hand, the piano alone, dry studio recording, instrumental."}
      : session.equals("synth") ? new String[] {"Solo synthesizer, one synth player alone", " synth part",
        ". A synth pad, a synth bass line and an arpeggiated lead on one synthesizer, the synthesizer alone, dry studio recording, instrumental."}
      : session.equals("bass") ? new String[] {"Solo electric bass guitar, one bassist alone", " bass line",
        ". A groove on one electric bass guitar, fingered and picked notes, the bass alone, dry studio recording, instrumental."}
      : new String[] {"Solo electric guitar, one guitarist alone", " guitar part",
        ". Rhythm guitar chords and riffs on one electric guitar, the guitar alone, dry studio recording, instrumental."};
    StringBuilder sb = new StringBuilder(w[0]);
    if (g.length() > 0) sb.append(", ").append(g).append(w[1]);
    if (style.length() > 0) sb.append(", ").append(style);
    sb.append(w[2]);
    return sb.toString();
  }

  /**
   * The prompt sent to Sogni: the genre and style description, then the instrumentation.
   * --drums_only asks for a solo drum kit; --instruments "bass, rhodes" for those instruments
   * alone. Without lyrics the track is asked to be instrumental.
   */
  static String musicPrompt(String prompt, String genre, boolean drumsOnly, String instruments, boolean lyrics) {
    StringBuilder sb = new StringBuilder();
    String g = genre == null ? "" : genre.trim();
    String style = prompt == null ? "" : prompt.trim();
    if (drumsOnly) {
      sb.append("Solo drum kit, drums only");
      if (g.length() > 0) sb.append(", ").append(g).append(" drum pattern");
      if (style.length() > 0) sb.append(", ").append(style);
      else if (g.length() == 0) sb.append(", tight groove");
      // Only drum words: a music model hears "no synths" as "synths" (Sogni has no negative prompt).
      sb.append(". Acoustic drum kit alone: kick drum, snare drum, hi-hat, toms, crash and ride cymbals. Percussion only, unaccompanied drummer, dry studio drum recording, instrumental.");
      return sb.toString();
    }
    if (g.length() > 0) style = style.length() > 0 ? g + ", " + style : g;
    List<String> list = new ArrayList<String>();
    if (instruments != null) {
      for (String part : instruments.split("[,;/]")) {
        String t = part.trim();
        if (t.length() > 0) list.add(t);
      }
    }
    if (list.isEmpty()) return style;
    if (style.length() > 0) sb.append(style).append(". ");
    sb.append(lyrics ? "Only these instruments: " : "Instrumental, only these instruments: ");
    for (int i = 0; i < list.size(); i++) {
      if (i > 0) sb.append(i == list.size() - 1 ? " and " : ", ");
      sb.append(list.get(i));
    }
    sb.append(". No other instruments");
    if (!lyrics) sb.append(", no vocals");
    sb.append('.');
    return sb.toString();
  }

  /** Sogni's hosted API: a copy of shared/src/pulsekit/SogniApi.java (android/build.sh checks they match). */
  static final class SogniApi {
    // --- SogniApi begin ---
    /** --variations: how many results a run asks Sogni for (numberOfVariations); each one is saved. */
    public static int variations = 1;
    /** The edit_image model (SogniPedit's --model): Krea 2 Identity Edit (v1.2) unless set; the V2 ones are krea-identity-edit-v2,
     * krea-general-edit-v2, dark-beast-krea2-identity-edit-v2 and dark-beast-krea2-general-edit-v2. */
    public static String editModel = "krea-identity-edit";
    public static final int MAX_VARIATIONS = 4;

    /** --variations N: 1 to MAX_VARIATIONS; false (said why) otherwise. */
    public static boolean setVariations(String text) {
      int n;
      try {
        n = Integer.parseInt(text.trim());
      } catch (Exception ex) {
        n = 0;
      }
      if (n < 1 || n > MAX_VARIATIONS) {
        System.out.println("Failed: --variations is 1 to " + MAX_VARIATIONS + " (how many results Sogni makes; each is saved)");
        return false;
      }
      variations = n;
      return true;
    }

    /** The results to save: each variation the workflow made (its artifacts), else the first one found. */
    public static List<Map<String, Object>> variationsOf(Map<String, Object> record, List<Map<String, Object>> made) {
      List<Map<String, Object>> art = new ArrayList<Map<String, Object>>();
      collectMedia(record.get("artifacts"), art);
      if (art.isEmpty() || made.size() <= 1) return new ArrayList<Map<String, Object>>(made.subList(0, Math.min(1, made.size())));
      return made;
    }
    public static final String BASE = "https://api.sogni.ai";
    public static final String APP_SOURCE = "pulsekit";
    /**
     * --no_filter: Sogni's Safe Content Filter off for what this run starts (a workflow, a chat
     * and the tools it runs), as Sogni's own tools' --no-filter. On by default: Sogni can then pause
     * a run for a safety review (waiting_for_user, safety_review_required). Set by each program on
     * every run (PyJav runs programs in the app, where this stays between runs).
     */
    public static boolean noFilter;
    public static final String[] DONE = {"completed", "partial_failure", "failed", "cancelled", "waiting_for_user"};

    /** Progress lines (status changes, waits). */
    public interface Log {
      void line(String s);
    }

    /** A request Sogni refused, with its HTTP status and, for 429, the seconds to wait. */
    public static final class ApiException extends IOException {
      public final int status;
      public final int retryAfter;

      public ApiException(String message, int status, int retryAfter) {
        super(message);
        this.status = status;
        this.retryAfter = retryAfter;
      }
    }

    public final String base;
    public final String apiKey;
    public int timeoutMs = 60000;

    public SogniApi(String base, String apiKey) {
      String b = base == null || base.length() == 0 ? BASE : base;
      while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
      this.base = b;
      this.apiKey = apiKey;
    }

    /** The key file set in Pulsekit's settings (File > Drum Midi Settings), or null. Set by ApiKeys. */
    public static String keyFileSetting;

    /**
     * The API key: SOGNI_API_KEY in the environment, else SOGNI_API_KEY=... (or the key alone) in
     * keyFile when given, in the settings' key file, or in ~/.config/sogni/credentials. Null when
     * none is found.
     */
    public static String findKey(String keyFile) {
      String env = System.getenv("SOGNI_API_KEY");
      if (env != null && env.trim().length() > 0) return env.trim();
      List<File> files = new ArrayList<File>();
      if (keyFile != null && keyFile.length() > 0) files.add(new File(keyFile));
      if (keyFileSetting != null && keyFileSetting.length() > 0) files.add(new File(keyFileSetting));
      String home = System.getProperty("user.home");
      if (home != null) files.add(new File(home, ".config/sogni/credentials"));
      for (File f : files) {
        String k = keyIn(f);
        if (k != null) return k;
      }
      return null;
    }

    /** The key in a file: a SOGNI_API_KEY=... line, or a line holding only the key. Null if none. */
    public static String keyIn(File f) {
      if (f == null || !f.isFile()) return null;
      try {
        return keyInText(new String(readAll(new java.io.FileInputStream(f)), StandardCharsets.UTF_8));
      } catch (IOException ex) {
        return null;
      }
    }

    public static String keyInText(String text) {
      if (text == null) return null;
      for (String line : text.split("\r?\n")) {
        String t = line.trim();
        if (t.startsWith("export ")) t = t.substring(7).trim();
        if (t.startsWith("SOGNI_API_KEY=")) {
          String v = t.substring(14).trim();
          if (v.length() > 1 && (v.startsWith("\"") && v.endsWith("\"") || v.startsWith("'") && v.endsWith("'"))) v = v.substring(1, v.length() - 1);
          if (v.length() > 0) return v;
        }
        // A file holding only the key.
        if (t.length() >= 16 && t.indexOf('=') < 0 && t.indexOf(' ') < 0 && !t.startsWith("#")) return t;
      }
      return null;
    }

    /**
     * A one-step generate_music workflow. Zero or empty values are left to Sogni's defaults
     * (30 s, 120 BPM, C major, 4/4, turbo).
     */
    public static String musicInput(String title, String prompt, double duration, double bpm, String keyscale, int timesig, String model, String lyrics) {
      Map<String, Object> args = new LinkedHashMap<String, Object>();
      args.put("prompt", prompt);
      if (duration > 0) args.put("duration", Double.valueOf(duration));
      if (bpm > 0) args.put("bpm", Double.valueOf(bpm));
      if (keyscale != null && keyscale.length() > 0) args.put("keyscale", keyscale);
      if (timesig > 0) args.put("timesig", Integer.valueOf(timesig));
      if (model != null && model.length() > 0) args.put("model", model);
      if (lyrics != null && lyrics.length() > 0) args.put("lyrics", lyrics);
      args.put("numberOfVariations", Integer.valueOf(variations));
      Map<String, Object> step = new LinkedHashMap<String, Object>();
      step.put("id", "music");
      step.put("toolName", "generate_music");
      step.put("arguments", args);
      List<Object> steps = new ArrayList<Object>();
      steps.add(step);
      Map<String, Object> input = new LinkedHashMap<String, Object>();
      if (title != null && title.length() > 0) input.put("title", title);
      input.put("steps", steps);
      return toJson(input);
    }

    /**
     * A one-step MiniMax H3 FastH3 video workflow. With no picture it is text-to-video
     * (generate_video); one picture (the first upload) is the start frame (animate_photo); two are
     * the first and last frames. `resolution` 768 or 0 is FastH3's own 768p canvas; 720, 1080 or 1440
     * pick the two-stage engine, which renders a canvas and delivers it at twice the size. Zero
     * duration is Sogni's default (5 s; H3 makes 5.17 to 15.08 s). `exact` sends the prompt as
     * written; `audio` false asks for a silent clip; `aspect` ("16:9", "9:16"...) only when given.
     */
    public static String videoInput(String title, String prompt, int pictures, double duration, int resolution, boolean audio, boolean exact, String aspect) {
      return videoInput(title, prompt, pictures, duration, resolution, audio, exact, aspect, null, null);
    }

    /**
     * H3's structured prompt ("integrated_multimodal_description: ... overall_soundscape: ...
     * non_diegetic_music: ...") with each field starting a paragraph again: Params joins a prompt's
     * lines into one, and Sogni reads the fields only at line starts ("received none"). A left-out
     * non_diegetic_music is added as N/A (no score). Any other prompt is sent as it is.
     */
    public static String h3Fields(String prompt) {
      if (prompt == null || prompt.indexOf("integrated_multimodal_description") < 0) return prompt;
      String out = prompt.replaceAll("\\s*(?<![A-Za-z0-9_])(integrated_multimodal_description|overall_soundscape|non_diegetic_music)\\s*:\\s*", "\n\n$1: ").trim();
      if (out.indexOf("non_diegetic_music:") < 0) out = out + "\n\nnon_diegetic_music: N/A";
      return out;
    }

    /** As above, with H3 video LoRAs in order (`strengths` positional; positive only, 0 off). */
    public static String videoInput(String title, String prompt, int pictures, double duration, int resolution, boolean audio, boolean exact, String aspect,
        List<String> loras, List<Double> strengths) {
      Map<String, Object> args = new LinkedHashMap<String, Object>();
      args.put("prompt", h3Fields(prompt));
      args.put("videoModel", videoModel(pictures, resolution));
      if (duration > 0) args.put("duration", Double.valueOf(duration));
      args.put("targetResolution", Integer.valueOf(resolution == 720 || resolution == 1080 || resolution == 1440 ? resolution : 768));
      if (!audio) args.put("generateAudio", Boolean.FALSE);
      if (exact) args.put("skipPromptProcessing", Boolean.TRUE);
      if (aspect != null && aspect.length() > 0) args.put("aspectRatio", aspect);
      args.put("numberOfVariations", Integer.valueOf(variations));
      if (loras != null && !loras.isEmpty()) {
        args.put("loras", new ArrayList<Object>(loras));
        List<Object> s = new ArrayList<Object>();
        for (Double d : strengths) s.add(d);
        args.put("loraStrengths", s);
      }
      Map<String, Object> step = new LinkedHashMap<String, Object>();
      step.put("id", "video");
      step.put("toolName", pictures > 0 ? "animate_photo" : "generate_video");
      step.put("arguments", args);
      if (pictures > 0) {
        // The uploaded pictures (media_references, in order) are the frames: -1 the first upload, -2 the second.
        args.put("sourceImageIndex", Integer.valueOf(-1));
        args.put("frameRole", pictures >= 2 ? "both" : "start");
        if (pictures >= 2) args.put("endImageIndex", Integer.valueOf(-2));
        List<Object> deps = new ArrayList<Object>();
        for (int i = 0; i < Math.min(pictures, 2); i++) {
          Map<String, Object> d = new LinkedHashMap<String, Object>();
          d.put("sourceStepId", "$input_media");
          d.put("targetArgument", i == 0 ? "sourceImageIndex" : "endImageIndex");
          d.put("transform", "image_index");
          d.put("sourceArtifactIndex", Integer.valueOf(i));
          d.put("mediaType", "image");
          d.put("required", Boolean.TRUE);
          deps.add(d);
        }
        step.put("dependsOn", deps);
      }
      List<Object> steps = new ArrayList<Object>();
      steps.add(step);
      Map<String, Object> input = new LinkedHashMap<String, Object>();
      if (title != null && title.length() > 0) input.put("title", title);
      input.put("steps", steps);
      return toJson(input);
    }

    /**
     * A one-step text-to-image workflow (generate_image) with `model` (a hosted model key such as
     * dark-beast-krea2), one picture out. Zero width and height leave Sogni's size (1024 square);
     * `aspect` ("16:9", "4:5"...) only when given; a negative seed is random. `loras` and `strengths`
     * are applied in order (Krea 2 based models only). Steps and sampler are left to the model: the
     * hosted generate_image tool takes none of them.
     */
    public static String imageInput(String title, String prompt, String model, int width, int height, String aspect, long seed, List<String> loras, List<Double> strengths) {
      Map<String, Object> args = new LinkedHashMap<String, Object>();
      args.put("prompt", prompt);
      if (model != null && model.length() > 0) args.put("model", model);
      if (width > 0) args.put("width", Integer.valueOf(width));
      if (height > 0) args.put("height", Integer.valueOf(height));
      if (aspect != null && aspect.length() > 0) args.put("aspectRatio", aspect);
      if (seed >= 0) args.put("seed", Long.valueOf(seed));
      args.put("numberOfVariations", Integer.valueOf(variations));
      if (loras != null && !loras.isEmpty()) {
        args.put("loras", new ArrayList<Object>(loras));
        List<Object> s = new ArrayList<Object>();
        for (Double d : strengths) s.add(d);
        args.put("loraStrengths", s);
      }
      Map<String, Object> step = new LinkedHashMap<String, Object>();
      step.put("id", "image");
      step.put("toolName", "generate_image");
      step.put("arguments", args);
      List<Object> steps = new ArrayList<Object>();
      steps.add(step);
      Map<String, Object> input = new LinkedHashMap<String, Object>();
      if (title != null && title.length() > 0) input.put("title", title);
      input.put("steps", steps);
      return toJson(input);
    }

    /**
     * A one-step Krea 2 Identity Edit workflow (edit_image, model krea-identity-edit): the uploaded
     * pictures are the references (the first is the one edited, a second one guides it), one picture
     * out. `loras` and `strengths` are Krea 2 LoRA ids and their strengths, in order (strengths
     * positional; each LoRA needs one). Steps, guidance and sampler are left to the model: the hosted
     * edit_image tool takes none of them.
     */
    public static String imageEditInput(String title, String prompt, int pictures, List<String> loras, List<Double> strengths) {
      Map<String, Object> args = new LinkedHashMap<String, Object>();
      args.put("prompt", prompt);
      args.put("model", editModel);
      args.put("sourceImageIndex", Integer.valueOf(-1));
      args.put("numberOfVariations", Integer.valueOf(variations));
      if (loras != null && !loras.isEmpty()) {
        args.put("loras", new ArrayList<Object>(loras));
        List<Object> s = new ArrayList<Object>();
        for (Double d : strengths) s.add(d);
        args.put("loraStrengths", s);
      }
      Map<String, Object> step = new LinkedHashMap<String, Object>();
      step.put("id", "edit");
      step.put("toolName", "edit_image");
      step.put("arguments", args);
      if (pictures > 0) {
        // The first upload is the picture edited; a second upload goes along as a context image.
        List<Object> deps = new ArrayList<Object>();
        Map<String, Object> d = new LinkedHashMap<String, Object>();
        d.put("sourceStepId", "$input_media");
        d.put("targetArgument", "sourceImageIndex");
        d.put("transform", "image_index");
        d.put("sourceArtifactIndex", Integer.valueOf(0));
        d.put("mediaType", "image");
        d.put("required", Boolean.TRUE);
        deps.add(d);
        step.put("dependsOn", deps);
      }
      List<Object> steps = new ArrayList<Object>();
      steps.add(step);
      Map<String, Object> input = new LinkedHashMap<String, Object>();
      if (title != null && title.length() > 0) input.put("title", title);
      input.put("steps", steps);
      return toJson(input);
    }

    /**
     * A promptless picture upscale (upscale_image: NVIDIA RTX VSR) of the first uploaded picture:
     * `scale` 2, 3 or 4, or `targetLongestEdge` pixels (512-15360) when it is more than 0. Sogni keeps
     * the shape, aligns both edges to 8 px and returns a JPG above 7680 px.
     */
    public static String upscaleInput(String title, int scale, int targetLongestEdge) {
      Map<String, Object> args = new LinkedHashMap<String, Object>();
      args.put("sourceImageIndex", Integer.valueOf(-1));
      if (targetLongestEdge > 0) args.put("targetLongestEdge", Integer.valueOf(targetLongestEdge));
      else args.put("scale", Integer.valueOf(scale < 2 ? 2 : scale > 4 ? 4 : scale));
      Map<String, Object> step = new LinkedHashMap<String, Object>();
      step.put("id", "upscale");
      step.put("toolName", "upscale_image");
      step.put("arguments", args);
      List<Object> deps = new ArrayList<Object>();
      Map<String, Object> d = new LinkedHashMap<String, Object>();
      d.put("sourceStepId", "$input_media");
      d.put("targetArgument", "sourceImageIndex");
      d.put("transform", "image_index");
      d.put("sourceArtifactIndex", Integer.valueOf(0));
      d.put("mediaType", "image");
      d.put("required", Boolean.TRUE);
      deps.add(d);
      step.put("dependsOn", deps);
      List<Object> steps = new ArrayList<Object>();
      steps.add(step);
      Map<String, Object> input = new LinkedHashMap<String, Object>();
      if (title != null && title.length() > 0) input.put("title", title);
      input.put("steps", steps);
      return toJson(input);
    }

    private static final java.util.regex.Pattern PROJECT_URL = java.util.regex.Pattern.compile(
      "/projects?/([0-9A-Fa-f]{8}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{12})");

    /**
     * The Sogni projects (renders) a workflow record names: projectId / project_id / projectIds
     * values anywhere in it, and project ids in its result links (.../projects/<id>/...). The ones
     * Sogni's app deletes with DELETE /v1/projects/<id>. In the order found, each once.
     */
    public static List<String> projectIds(Object record) {
      List<String> out = new ArrayList<String>();
      collectProjects(record, null, out);
      return out;
    }

    @SuppressWarnings("unchecked")
    private static void collectProjects(Object v, String key, List<String> out) {
      String k = key == null ? "" : key.toLowerCase(java.util.Locale.ROOT).replace("_", "");
      boolean named = k.equals("projectid") || k.equals("projectids") || k.equals("sogniprojectid");
      if (v instanceof Map) {
        for (Map.Entry<String, Object> e : ((Map<String, Object>) v).entrySet()) collectProjects(e.getValue(), e.getKey(), out);
      } else if (v instanceof List) {
        for (Object o : (List<Object>) v) collectProjects(o, named ? key : null, out);
      } else if (v instanceof String) {
        String t = ((String) v).trim();
        if (named && t.matches("[A-Za-z0-9_-]{6,80}")) {
          if (!out.contains(t)) out.add(t);
        } else {
          java.util.regex.Matcher m = PROJECT_URL.matcher(t);
          while (m.find()) if (!out.contains(m.group(1))) out.add(m.group(1));
        }
      }
    }

    /** Deletes a Sogni project (a render and its files), as Sogni's app does: DELETE /v1/projects/<id>. */
    public void deleteProject(String id) throws IOException {
      HttpURLConnection c = this.open("DELETE", "/v1/projects/" + enc(id));
      int code = c.getResponseCode();
      if (code / 100 != 2) throw failure(c, code);
      c.disconnect();
    }

    /**
     * Delete from Sogni after download: each project the workflow record names deleted; a line for
     * the log each. When it names none, `record` (when given) gets the record, so what Sogni sends
     * can be read, and a note says nothing was deleted.
     */
    public List<String> deleteProjects(Map<String, Object> wf, File record) {
      List<String> lines = new ArrayList<String>();
      List<String> ids = projectIds(wf);
      if (ids.isEmpty()) {
        String saved = "";
        if (record != null) {
          try {
            java.io.FileOutputStream fos = new java.io.FileOutputStream(record);
            try {
              fos.write(toJson(wf).getBytes(StandardCharsets.UTF_8));
            } finally {
              fos.close();
            }
            saved = "; Sogni's record of the run is saved as " + record.getName();
          } catch (IOException ex) {
            // the note says enough
          }
        }
        lines.add("Note: Sogni's record of this run names no project, so nothing was deleted on Sogni" + saved);
        return lines;
      }
      for (String id : ids) {
        try {
          this.deleteProject(id);
          lines.add("Deleted from Sogni: project " + id);
        } catch (IOException ex) {
          lines.add("Note: could not delete Sogni project " + id + " (" + ex.getMessage() + ")");
        }
      }
      return lines;
    }

    /** The picture results in a workflow record (its artifacts first, so an uploaded input is not taken for one). */
    public static List<Map<String, Object>> imageArtifacts(Map<String, Object> record) {
      List<Map<String, Object>> found = new ArrayList<Map<String, Object>>();
      collectMedia(record.get("artifacts"), found);
      if (found.isEmpty()) collectMedia(record, found);
      List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
      for (Map<String, Object> m : found) {
        String ext = mediaExtension(str(m.get("url")), mimeOf(m), "");
        if (ext.equals(".png") || ext.equals(".jpg") || ext.equals(".jpeg") || ext.equals(".webp")) out.add(m);
      }
      return out;
    }

    /** The FastH3 selector: t2v, i2v (a start frame) or flf2v (first and last frames); -2stage for 720, 1080 or 1440. */
    public static String videoModel(int pictures, int resolution) {
      String mode = pictures >= 2 ? "flf2v" : pictures == 1 ? "i2v" : "t2v";
      return "minimax-h3-fasth3-" + mode + "-turbo" + (resolution == 720 || resolution == 1080 || resolution == 1440 ? "-2stage" : "");
    }

    /** Starts a workflow from input JSON ({"steps": [...]}) and returns its id. */
    public String start(String inputJson, boolean confirmCost, double maxCost) throws IOException {
      return this.start(inputJson, confirmCost, maxCost, null, null);
    }

    /**
     * As above, with uploaded files (uploadMedia) as media_references for the steps, and a billing
     * mode ("subscription" for an Unlimited Plan; null for Sogni's default).
     */
    public String start(String inputJson, boolean confirmCost, double maxCost, List<Map<String, Object>> media, String billingMode) throws IOException {
      StringBuilder body = new StringBuilder();
      body.append("{\"input\":").append(inputJson);
      body.append(",\"token_type\":\"spark\",\"app_source\":").append(quote(APP_SOURCE));
      if (confirmCost) body.append(",\"confirm_cost\":true");
      if (maxCost > 0) body.append(",\"max_estimated_capacity_units\":").append(number(maxCost));
      if (media != null && !media.isEmpty()) body.append(",\"media_references\":").append(toJson(media));
      if (billingMode != null && billingMode.length() > 0) body.append(",\"billing_mode\":").append(quote(billingMode));
      if (noFilter) body.append(",\"safe_content_filter\":false");
      body.append('}');
      long started = System.currentTimeMillis();
      // Sogni's workflow capacity full ("100 active workflows", 429): waited for and asked again, not failed, up to 30 minutes.
      Object reply = null;
      for (long until = System.currentTimeMillis() + 30 * 60000L;;) {
        try {
          reply = this.request("POST", "/v1/creative-agent/workflows", body.toString());
          break;
        } catch (ApiException ex) {
          if (!capacityFull(ex) || System.currentTimeMillis() > until) throw ex;
          int wait = Math.max(ex.retryAfter, 30);
          System.out.println("Queued: Sogni's workflow capacity is full right now (not your usage); trying again in " + wait + " s");
          System.out.flush();
          sleep(wait * 1000L);
        }
      }
      Map<String, Object> wf = workflowOf(reply);
      String id = str(wf.get("workflowId"));
      if (id == null) id = str(wf.get("id"));
      // Only a real id (a word such as "require" in its place is not one: Resume could never find it).
      String odd = id != null && !validId(id) ? id : null;
      if (odd != null) id = null;
      // Elsewhere in the reply (another shape of it), else the workflow Sogni lists as just started.
      if (id == null) id = workflowIdIn(reply, 0);
      if (id == null) {
        System.out.println("Note: Sogni's reply had no workflow id where it used to be (" + (odd != null ? "\"" + odd + "\" in its place; " : "") + shapeOf(reply, 0) + "); looking for the workflow just started");
        id = this.newestWorkflow(started);
        if (id != null) System.out.println("Workflow " + id + " (the newest one on Sogni)");
      }
      if (id == null) throw new IOException("Sogni did not return a workflow id (its reply: " + shapeOf(reply, 0) + ")");
      return id;
    }

    /** Whether a text can be a workflow id: "wf_…", or letters, digits, - and _ with a digit among them (not a word such as "require"). */
    static boolean validId(String id) {
      if (id == null) return false;
      if (id.startsWith("wf_") && id.length() > 3) return true;
      return id.matches("[A-Za-z0-9_-]+") && id.matches(".*[0-9].*");
    }

    /** A workflow id anywhere in a reply: workflowId, workflow_id, or an id starting "wf_" (the shallowest first). */
    @SuppressWarnings("unchecked")
    static String workflowIdIn(Object o, int depth) {
      if (o == null || depth > 6) return null;
      if (o instanceof Map) {
        Map<String, Object> m = (Map<String, Object>) o;
        String[] keys = {"workflowId", "workflow_id", "workflowID"};
        for (String k : keys) if (m.get(k) instanceof String && validId((String) m.get(k))) return (String) m.get(k);
        if (m.get("id") instanceof String && ((String) m.get("id")).startsWith("wf_")) return (String) m.get("id");
        for (Object v : m.values()) {
          String found = workflowIdIn(v, depth + 1);
          if (found != null) return found;
        }
      } else if (o instanceof List) {
        for (Object v : (List<Object>) o) {
          String found = workflowIdIn(v, depth + 1);
          if (found != null) return found;
        }
      }
      return null;
    }

    /** A reply's fields without their values ("status, data{workflow{status, input}}"), for the log. */
    @SuppressWarnings("unchecked")
    static String shapeOf(Object o, int depth) {
      if (o instanceof List) return "[" + (((List<Object>) o).isEmpty() || depth > 3 ? "" : shapeOf(((List<Object>) o).get(0), depth + 1)) + "]";
      if (!(o instanceof Map)) return o == null ? "nothing" : "a value";
      StringBuilder sb = new StringBuilder();
      for (Map.Entry<String, Object> e : ((Map<String, Object>) o).entrySet()) {
        if (sb.length() > 0) sb.append(", ");
        sb.append(e.getKey());
        if (depth < 3 && (e.getValue() instanceof Map || e.getValue() instanceof List)) sb.append(e.getValue() instanceof Map ? "{" + shapeOf(e.getValue(), depth + 1) + "}" : shapeOf(e.getValue(), depth + 1));
      }
      return sb.toString();
    }

    /** The newest workflow Sogni lists that started at most two minutes before `since` (null: none, or the list failed). */
    @SuppressWarnings("unchecked")
    String newestWorkflow(long since) {
      try {
        Object r = this.request("GET", "/v1/creative-agent/workflows?limit=10", null);
        Object data = r instanceof Map ? ((Map<String, Object>) r).get("data") : null;
        Object list = data instanceof Map ? ((Map<String, Object>) data).get("workflows") : data instanceof List ? data : null;
        if (!(list instanceof List)) return null;
        String best = null;
        long bestAt = Long.MIN_VALUE;
        for (Object o : (List<Object>) list) {
          if (!(o instanceof Map)) continue;
          Map<String, Object> w = (Map<String, Object>) o;
          String id = str(w.get("workflowId"));
          if (id == null) id = str(w.get("id"));
          if (id == null) continue;
          long at = timeOf(w.get("createdAt") != null ? w.get("createdAt") : w.get("created_at"));
          if (at > 0 && at < since - 120000) continue;
          // Without times the list's first (newest) is taken.
          if (best == null || at > bestAt) {
            best = id;
            bestAt = at;
          }
          if (at <= 0) break;
        }
        return best;
      } catch (IOException ex) {
        return null;
      }
    }

    /** A time as Sogni writes it: milliseconds, seconds, or "2026-10-30T12:34:56.789Z"; 0 when unknown. */
    static long timeOf(Object v) {
      if (v instanceof Number) {
        long n = ((Number) v).longValue();
        return n < 100000000000L ? n * 1000 : n;
      }
      if (!(v instanceof String)) return 0;
      String t = ((String) v).trim();
      if (t.length() < 19) return 0;
      try {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.ROOT);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.parse(t.substring(0, 19)).getTime();
      } catch (java.text.ParseException ex) {
        return 0;
      }
    }

    /** The workflow record. */
    public Map<String, Object> workflow(String id) throws IOException {
      return workflowOf(this.request("GET", "/v1/creative-agent/workflows/" + enc(id), null));
    }

    /** The workflow's event list (what happened, step by step), as Sogni returns it. */
    public Object events(String id) throws IOException {
      return this.request("GET", "/v1/creative-agent/workflows/" + enc(id) + "/events", null);
    }

    // ---- Chat (Sogni Intelligence, OpenAI-style /v1/chat/completions) ----

    /** The hosted chat model Sogni's own tools use by default. */
    public static final String CHAT_MODEL = "qwen3.6-35b-a3b-gguf-iq4xs";

    /**
     * A plain text chat request: no Sogni tools, so the reply is text only. `turns` are
     * {role, text} pairs ("user" or "assistant") after the optional system text; a user turn can add
     * pictures after its text, as data: URIs (PNG or JPEG), which a vision model sees. maxTokens 0
     * leaves Sogni's default. `thinking` lets the model reason before it answers (slower, more tokens).
     */
    public static String chatInput(String model, String system, List<String[]> turns, int maxTokens, boolean thinking) {
      return chatInput(model, system, turns, maxTokens, thinking, null);
    }

    /**
     * As above, with Sogni's tool surface offered to the model ("creative-tools"), or null for none.
     * The tools are never run by the chat (sogni_tool_execution false): the model only proposes tool
     * calls (chatToolCalls), which the caller may run as a workflow (toolsInput, start) under a cost limit.
     */
    public static String chatInput(String model, String system, List<String[]> turns, int maxTokens, boolean thinking, String tools) {
      return chatInput(model, system, turns, maxTokens, thinking, tools, false);
    }

    /**
     * As above; `execute` lets Sogni run the tools inside the chat (sogni_tool_execution), with no cost
     * check here: for an Unlimited Plan, where only Sogni's fair use limits apply. The reply then names
     * the workflows it started (chatWorkflows).
     */
    public static String chatInput(String model, String system, List<String[]> turns, int maxTokens, boolean thinking, String tools, boolean execute) {
      return chatInput(model, system, turns, maxTokens, thinking, tools, execute, null);
    }

    /** As above, with uploaded files (uploadMedia) as media_references, for Sogni's tools to work on. */
    public static String chatInput(String model, String system, List<String[]> turns, int maxTokens, boolean thinking, String tools, boolean execute,
        List<Map<String, Object>> media) {
      Map<String, Object> body = new LinkedHashMap<String, Object>();
      body.put("model", model == null || model.length() == 0 ? CHAT_MODEL : model);
      body.put("messages", chatMessages(system, turns));
      if (maxTokens > 0) body.put("max_tokens", Integer.valueOf(maxTokens));
      body.put("token_type", "spark");
      body.put("app_source", APP_SOURCE);
      body.put("sogni_tools", tools == null || tools.length() == 0 ? (Object) Boolean.FALSE : tools);
      body.put("sogni_tool_execution", Boolean.valueOf(execute && tools != null && tools.length() > 0));
      Map<String, Object> kwargs = new LinkedHashMap<String, Object>();
      kwargs.put("enable_thinking", Boolean.valueOf(thinking));
      body.put("chat_template_kwargs", kwargs);
      if (media != null && !media.isEmpty()) body.put("media_references", media);
      // The filter for the chat's own check and for the tools Sogni runs in it.
      if (noFilter) body.put("safe_content_filter", Boolean.FALSE);
      return toJson(body);
    }

    /**
     * A durable chat run (POST /v1/chat/runs), for an Unlimited Plan: Sogni runs the model and its
     * tools on its side and the run goes on when the connection drops, so a long job (a video) does
     * not time out one long request (Cloudflare ends a request after about 100 s: error 524).
     * Pictures in `turns` are inline data: URIs; `media` are the uploads
     * (uploadMedia), named as media references and as the run's starting media.
     */
    public static String chatRunInput(String model, String system, List<String[]> turns, int maxTokens, boolean thinking, List<Map<String, Object>> media) {
      Map<String, Object> body = new LinkedHashMap<String, Object>();
      body.put("model", model == null || model.length() == 0 ? CHAT_MODEL : model);
      body.put("messages", chatMessages(system, turns));
      Map<String, Object> sampling = new LinkedHashMap<String, Object>();
      if (maxTokens > 0) sampling.put("max_tokens", Integer.valueOf(maxTokens));
      sampling.put("think", Boolean.valueOf(thinking));
      body.put("sampling", sampling);
      body.put("token_type", "spark");
      body.put("app_source", APP_SOURCE);
      if (noFilter) {
        Map<String, Object> runtime = new LinkedHashMap<String, Object>();
        runtime.put("safeContentFilter", Boolean.FALSE);
        body.put("runtime_config", runtime);
      }
      if (media != null && !media.isEmpty()) {
        body.put("media_references", media);
        Map<String, Object> context = new LinkedHashMap<String, Object>();
        List<Object> images = new ArrayList<Object>(), videos = new ArrayList<Object>(), audio = new ArrayList<Object>();
        for (Map<String, Object> m : media) {
          String kind = str(m.get("kind"));
          ("video".equals(kind) ? videos : "audio".equals(kind) ? audio : images).add(m.get("url"));
        }
        context.put("images", new ArrayList<Object>());
        context.put("videos", new ArrayList<Object>());
        context.put("audio", new ArrayList<Object>());
        context.put("uploadedImages", images);
        context.put("uploadedVideos", videos);
        context.put("uploadedAudio", audio);
        body.put("media_context", context);
      }
      return toJson(body);
    }

    /** OpenAI-style messages: the system text, then each turn; a turn's entries after its text are picture URLs. */
    static List<Object> chatMessages(String system, List<String[]> turns) {
      List<Object> messages = new ArrayList<Object>();
      if (system != null && system.trim().length() > 0) messages.add(message("system", system));
      for (String[] t : turns) {
        if (t.length <= 2) {
          messages.add(message(t[0], t[1]));
          continue;
        }
        // Text and pictures in one message, as OpenAI-style vision input.
        List<Object> parts = new ArrayList<Object>();
        Map<String, Object> text = new LinkedHashMap<String, Object>();
        text.put("type", "text");
        text.put("text", t[1]);
        parts.add(text);
        for (int i = 2; i < t.length; i++) {
          Map<String, Object> url = new LinkedHashMap<String, Object>();
          url.put("url", t[i]);
          Map<String, Object> image = new LinkedHashMap<String, Object>();
          image.put("type", "image_url");
          image.put("image_url", url);
          parts.add(image);
        }
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("role", t[0]);
        m.put("content", parts);
        messages.add(m);
      }
      return messages;
    }

    static Map<String, Object> message(String role, String text) {
      Map<String, Object> m = new LinkedHashMap<String, Object>();
      m.put("role", role);
      m.put("content", text);
      return m;
    }

    /**
     * Sends a chat request (chatInput) and returns Sogni's reply as it came. A 500, 502, 503 or 504 (the model's
     * request failed, Sogni's gateway got no answer from it in time, or it is busy) is asked again twice, after 15 s and 30 s.
     */
    public Object chat(String inputJson) throws IOException {
      for (int attempt = 0; ; attempt++) {
        try {
          return this.request("POST", "/v1/chat/completions", inputJson);
        } catch (ApiException ex) {
          if (attempt >= 2 || (ex.status != 500 && ex.status != 502 && ex.status != 503 && ex.status != 504 && (ex.status < 520 || ex.status > 524))) throw ex; // (also Cloudflare's 520-524: 524, no answer within about 100 s)
          int wait = 15 * (attempt + 1);
          System.out.println("Sogni answered " + ex.status + (ex.status == 504 ? " (gateway timeout: the model did not answer in time)" : ex.status == 500 ? " (the model's request failed)" : ex.status == 524 ? " (Cloudflare timeout: no answer within about 100 s)" : " (busy)") + "; asking again in " + wait + " s");
          try {
            Thread.sleep(wait * 1000L);
          } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw ex;
          }
        }
      }
    }

    /** The reply's text (choices[0].message.content, also inside "data"), without a <think> part; null if none. */
    @SuppressWarnings("unchecked")
    public static String chatReply(Object payload) {
      if (!(payload instanceof Map)) return null;
      Map<String, Object> p = (Map<String, Object>) payload;
      Object data = p.get("data");
      if (!(p.get("choices") instanceof List) && data instanceof Map) p = (Map<String, Object>) data;
      Object choices = p.get("choices");
      if (!(choices instanceof List) || ((List<Object>) choices).isEmpty()) return null;
      Object first = ((List<Object>) choices).get(0);
      if (!(first instanceof Map)) return null;
      Object m = ((Map<String, Object>) first).get("message");
      if (!(m instanceof Map)) m = ((Map<String, Object>) first).get("delta");
      if (!(m instanceof Map)) return null;
      String text = str(((Map<String, Object>) m).get("content"));
      if (text == null) return null;
      int close = text.lastIndexOf("</think>");
      if (close >= 0) text = text.substring(close + 8);
      return text.trim();
    }

    /** "120 in, 340 out" from the reply's token counts, or null. */
    @SuppressWarnings("unchecked")
    public static String chatUsage(Object payload) {
      if (!(payload instanceof Map)) return null;
      Object u = ((Map<String, Object>) payload).get("usage");
      if (!(u instanceof Map) && ((Map<String, Object>) payload).get("data") instanceof Map) u = ((Map<String, Object>) ((Map<String, Object>) payload).get("data")).get("usage");
      if (!(u instanceof Map)) return null;
      Object inN = ((Map<String, Object>) u).get("prompt_tokens");
      Object outN = ((Map<String, Object>) u).get("completion_tokens");
      String in = inN instanceof Number ? number(((Number) inN).doubleValue()) : str(inN);
      String out = outN instanceof Number ? number(((Number) outN).doubleValue()) : str(outN);
      if (in == null && out == null) return null;
      return (in == null ? "?" : in) + " in, " + (out == null ? "?" : out) + " out";
    }

    /** The tool calls in a chat reply, as {name, arguments JSON}; empty when the model proposed none. */
    @SuppressWarnings("unchecked")
    public static List<String[]> chatToolCalls(Object payload) {
      List<String[]> out = new ArrayList<String[]>();
      if (!(payload instanceof Map)) return out;
      Map<String, Object> p = (Map<String, Object>) payload;
      if (!(p.get("choices") instanceof List) && p.get("data") instanceof Map) p = (Map<String, Object>) p.get("data");
      Object choices = p.get("choices");
      if (!(choices instanceof List) || ((List<Object>) choices).isEmpty() || !(((List<Object>) choices).get(0) instanceof Map)) return out;
      Map<String, Object> first = (Map<String, Object>) ((List<Object>) choices).get(0);
      Object m = first.get("message") instanceof Map ? first.get("message") : first.get("delta");
      if (!(m instanceof Map)) return out;
      Object calls = ((Map<String, Object>) m).get("tool_calls");
      if (calls == null) calls = ((Map<String, Object>) m).get("toolCalls");
      if (!(calls instanceof List)) return out;
      for (Object c : (List<Object>) calls) {
        if (!(c instanceof Map)) continue;
        Object fn = ((Map<String, Object>) c).get("function");
        Map<String, Object> f = fn instanceof Map ? (Map<String, Object>) fn : (Map<String, Object>) c;
        String name = str(f.get("name"));
        if (name == null) continue;
        Object args = f.get("arguments");
        out.add(new String[] {name, args == null ? "{}" : args instanceof String ? (String) args : toJson(args)});
      }
      return out;
    }

    /** The workflow ids a chat reply says Sogni started (creative_workflows), in order; empty when none. */
    @SuppressWarnings("unchecked")
    public static List<String> chatWorkflows(Object payload) {
      List<String> out = new ArrayList<String>();
      if (!(payload instanceof Map)) return out;
      Map<String, Object> p = (Map<String, Object>) payload;
      Object list = p.get("creative_workflows");
      if (list == null) list = p.get("creativeWorkflows");
      if (list == null && p.get("data") instanceof Map) {
        Map<String, Object> d = (Map<String, Object>) p.get("data");
        list = d.get("creative_workflows") != null ? d.get("creative_workflows") : d.get("creativeWorkflows");
      }
      if (!(list instanceof List)) return out;
      for (Object o : (List<Object>) list) {
        String id = o instanceof Map ? str(((Map<String, Object>) o).get("workflowId")) : str(o);
        if (id == null && o instanceof Map) id = str(((Map<String, Object>) o).get("id"));
        if (id != null && !out.contains(id)) out.add(id);
      }
      return out;
    }

    /** A workflow input that runs these tool calls ({name, arguments JSON}), one step each. */
    public static String toolsInput(String title, List<String[]> calls) {
      List<Object> steps = new ArrayList<Object>();
      for (int i = 0; i < calls.size(); i++) {
        Object args;
        try {
          args = parseJson(calls.get(i)[1]);
        } catch (RuntimeException ex) {
          args = null;
        }
        Map<String, Object> step = new LinkedHashMap<String, Object>();
        step.put("id", "step" + (i + 1));
        step.put("toolName", calls.get(i)[0]);
        step.put("arguments", args instanceof Map ? args : new LinkedHashMap<String, Object>());
        steps.add(step);
      }
      Map<String, Object> input = new LinkedHashMap<String, Object>();
      if (title != null && title.length() > 0) input.put("title", title);
      input.put("steps", steps);
      return toJson(input);
    }

    /** The chat model ids Sogni offers (/v1/models). */
    @SuppressWarnings("unchecked")
    public List<String> chatModels() throws IOException {
      Object payload = this.request("GET", "/v1/models", null);
      List<String> out = new ArrayList<String>();
      Object list = payload instanceof Map ? ((Map<String, Object>) payload).get("data") : payload;
      if (list instanceof Map) list = ((Map<String, Object>) list).get("data");
      if (list instanceof List) {
        for (Object o : (List<Object>) list) {
          String id = o instanceof Map ? str(((Map<String, Object>) o).get("id")) : str(o);
          if (id != null) out.add(id);
        }
      }
      return out;
    }

    /**
     * Follows the workflow until it stops (completed, failed, cancelled, or waiting for the user)
     * and returns its record. Reads the event stream, one long request; if that breaks, looks again
     * every 20 seconds, waiting longer when Sogni asks (429).
     */
    public Map<String, Object> waitFor(String id, long timeoutMs, Log log) throws IOException {
      long end = System.currentTimeMillis() + timeoutMs;
      String last = null;
      try {
        last = this.stream(id, end, log);
      } catch (IOException ex) {
        if (log != null) log.line("Reconnecting: the event stream stopped (" + ex.getMessage() + "); checking every 20 s");
      }
      String note = null;
      while (true) {
        Map<String, Object> wf;
        try {
          wf = this.workflow(id);
        } catch (ApiException ex) {
          if (ex.status != 429 && ex.status < 500) throw ex;
          if (System.currentTimeMillis() > end) throw ex;
          int wait = Math.max(ex.retryAfter, 20);
          if (log != null) log.line(ex.status == 429 ? "Queued: Sogni asks to wait " + wait + " s" : "Reconnecting: Sogni answered " + ex.status + "; again in " + wait + " s");
          sleep(wait * 1000L);
          continue;
        } catch (IOException ex) {
          // The network went away for a moment (the phone changed networks, slept): asked again.
          if (System.currentTimeMillis() > end) throw ex;
          if (log != null) log.line("Reconnecting: " + (ex.getMessage() == null ? ex.toString() : ex.getMessage()) + "; again in 20 s");
          sleep(20000L);
          continue;
        }
        String status = str(wf.get("status"));
        if (status != null && !status.equals(last) && log != null) log.line("Status: " + status);
        last = status;
        String now = progressNote(wf, note);
        if (now != null && log != null) log.line(now);
        if (now != null) note = now;
        if (isDone(status)) return wf;
        if (System.currentTimeMillis() > end) throw new IOException("Timed out; the workflow " + id + " is still " + status + " on Sogni");
        sleep(20000L);
      }
    }

    /** Starts a durable chat run (chatRunInput); returns its record (runId, status). */
    public Map<String, Object> startChatRun(String inputJson) throws IOException {
      return runOf(this.request("POST", "/v1/chat/runs", inputJson));
    }

    /** A chat run's record: status, finalResponse, artifacts, childWorkflowIds, failureReason, waiting. */
    public Map<String, Object> chatRun(String id) throws IOException {
      return runOf(this.request("GET", "/v1/chat/runs/" + enc(id), null));
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> runOf(Object payload) throws IOException {
      if (!(payload instanceof Map)) throw new IOException("Unexpected reply from Sogni");
      Map<String, Object> p = (Map<String, Object>) payload;
      Object data = p.get("data");
      if (data instanceof Map && ((Map<String, Object>) data).get("run") instanceof Map) return (Map<String, Object>) ((Map<String, Object>) data).get("run");
      if (p.get("run") instanceof Map) return (Map<String, Object>) p.get("run");
      if (data instanceof Map) return (Map<String, Object>) data;
      return p;
    }

    /**
     * Follows a chat run until it stops (completed, partial_failure, failed, cancelled, or waiting
     * for the user) and returns its record. Reads the run's event stream, telling what the tools do;
     * if that breaks, looks again every 20 seconds.
     */
    public Map<String, Object> waitForRun(String id, long timeoutMs, Log log) throws IOException {
      long end = System.currentTimeMillis() + timeoutMs;
      String last = null;
      try {
        this.runStream(id, end, log);
      } catch (IOException ex) {
        if (log != null) log.line("Reconnecting: the event stream stopped (" + ex.getMessage() + "); checking every 20 s");
      }
      while (true) {
        Map<String, Object> run;
        try {
          run = this.chatRun(id);
        } catch (ApiException ex) {
          if (ex.status != 429 && ex.status < 500) throw ex;
          int wait = Math.max(ex.retryAfter, 20);
          if (log != null) log.line("Sogni asks to wait (" + ex.getMessage() + "); again in " + wait + " s");
          sleep(wait * 1000L);
          continue;
        }
        String status = str(run.get("status"));
        if (status != null && !status.equals(last) && !isDone(status) && log != null) log.line("Status: " + status);
        last = status;
        if (isDone(status)) return run;
        if (System.currentTimeMillis() > end) throw new IOException("Timed out; the chat run " + id + " is still " + status + " on Sogni");
        sleep(20000L);
      }
    }

    /** Reads a chat run's events until it stops or the stream ends, telling each tool call and its progress. */
    @SuppressWarnings("unchecked")
    void runStream(String id, long end, Log log) throws IOException {
      HttpURLConnection c = this.open("GET", "/v1/chat/runs/" + enc(id) + "/events/stream");
      c.setRequestProperty("Accept", "text/event-stream");
      c.setReadTimeout((int) Math.max(1000L, Math.min(Integer.MAX_VALUE, end - System.currentTimeMillis())));
      int code = c.getResponseCode();
      if (code / 100 != 2) throw failure(c, code);
      java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
      try {
        StringBuilder data = new StringBuilder();
        String event = null;
        long shownTens = -1;
        String shownStep = null;
        String line;
        while ((line = in.readLine()) != null) {
          if (line.startsWith("event:")) {
            event = line.substring(6).trim();
            continue;
          }
          if (line.startsWith("data:")) {
            data.append(data.length() > 0 ? "\n" : "").append(line.substring(5).trim());
            continue;
          }
          if (line.length() > 0 || data.length() == 0) continue;
          Map<String, Object> ev = null;
          try {
            Object o = parseJson(data.toString());
            if (o instanceof Map) ev = (Map<String, Object>) o;
          } catch (RuntimeException ignored) {
            // Not JSON: a keep-alive or a note.
          }
          data.setLength(0);
          String name = event;
          event = null;
          if (ev == null) continue;
          String type = str(ev.get("type"));
          if (type == null) type = name;
          Map<String, Object> pay = ev.get("payload") instanceof Map ? (Map<String, Object>) ev.get("payload") : ev;
          if ("run_status".equals(type) || "run_status".equals(name)) {
            if (isDone(str(pay.get("status")))) break;
            continue;
          }
          String tool = str(pay.get("toolName"));
          if (tool == null) tool = str(pay.get("name"));
          if ("tool_call_dispatched".equals(type)) {
            if (log != null) log.line("Tool: " + (tool == null ? "started" : tool));
            shownTens = -1;
            shownStep = null;
          } else if ("tool_call_progress".equals(type)) {
            String step = str(pay.get("stepLabel"));
            if (step == null) step = str(pay.get("jobLabel"));
            if (step != null && !step.equals(shownStep)) {
              if (log != null) log.line("  " + step);
              shownStep = step;
            }
            if (pay.get("progress") instanceof Number) {
              double p = ((Number) pay.get("progress")).doubleValue();
              long pct = Math.round(p <= 1 ? p * 100 : p);
              if (pct / 10 != shownTens) {
                shownTens = pct / 10;
                Object eta = pay.get("etaSeconds");
                if (log != null) log.line("  " + pct + "%" + (eta instanceof Number ? ", about " + Math.round(((Number) eta).doubleValue()) + " s left" : ""));
              }
            }
          } else if ("tool_call_resolved".equals(type)) {
            String st = str(pay.get("status"));
            if (log != null) log.line("Tool finished" + (tool == null ? "" : ": " + tool) + (st == null ? "" : " (" + st + ")"));
          } else if ("run_waiting_for_user".equals(type) || "run_completed".equals(type) || "run_failed".equals(type)
              || "run_partial_failure".equals(type) || "run_cancelled".equals(type)) {
            break;
          }
        }
      } finally {
        in.close();
        c.disconnect();
      }
    }

    /** The run's answer: finalResponse.content, else its last assistant message; without a <think> part. Null if none. */
    @SuppressWarnings("unchecked")
    public static String runReply(Map<String, Object> run) {
      String text = null;
      if (run.get("finalResponse") instanceof Map) text = str(((Map<String, Object>) run.get("finalResponse")).get("content"));
      if ((text == null || text.trim().length() == 0) && run.get("messages") instanceof List) {
        for (Object o : (List<Object>) run.get("messages")) {
          if (!(o instanceof Map) || !"assistant".equals(str(((Map<String, Object>) o).get("role")))) continue;
          Object c = ((Map<String, Object>) o).get("content");
          if (c instanceof String && ((String) c).trim().length() > 0) text = (String) c;
        }
      }
      if (text == null) return null;
      return text.replaceAll("(?s)<think>.*?</think>", "").trim();
    }

    /** The question a chat run answers: its last user message's text (request.messages, else messages); null if none. */
    @SuppressWarnings("unchecked")
    public static String runQuestion(Map<String, Object> run) {
      Object list = run.get("request") instanceof Map ? ((Map<String, Object>) run.get("request")).get("messages") : null;
      if (!(list instanceof List) || ((List<Object>) list).isEmpty()) list = run.get("messages");
      if (!(list instanceof List)) return null;
      String text = null;
      for (Object o : (List<Object>) list) {
        if (!(o instanceof Map) || !"user".equals(str(((Map<String, Object>) o).get("role")))) continue;
        Object c = ((Map<String, Object>) o).get("content");
        if (c instanceof String) text = (String) c;
        if (c instanceof List) {
          for (Object part : (List<Object>) c) {
            if (part instanceof Map && "text".equals(str(((Map<String, Object>) part).get("type")))) text = str(((Map<String, Object>) part).get("text"));
          }
        }
      }
      return text == null || text.trim().length() == 0 ? null : text.trim();
    }

    /** The chat model a run used (request.model, else model); null if it does not say. */
    @SuppressWarnings("unchecked")
    public static String runModel(Map<String, Object> run) {
      String m = run.get("request") instanceof Map ? str(((Map<String, Object>) run.get("request")).get("model")) : null;
      return m != null ? m : str(run.get("model"));
    }

    /** The pictures, audio and video a chat run made (its artifacts), once each. */
    public static List<Map<String, Object>> runArtifacts(Map<String, Object> run) {
      List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
      collectMedia(run.get("artifacts"), out);
      return out;
    }

    /** The workflow ids a chat run started (childWorkflowIds); empty when none. */
    @SuppressWarnings("unchecked")
    public static List<String> runWorkflows(Map<String, Object> run) {
      List<String> out = new ArrayList<String>();
      if (run.get("childWorkflowIds") instanceof List) {
        for (Object o : (List<Object>) run.get("childWorkflowIds")) if (str(o) != null) out.add(str(o));
      }
      return out;
    }

    /** Why a chat run stopped short: its failure reason, or what it waits for. */
    @SuppressWarnings("unchecked")
    public static String runProblem(Map<String, Object> run) {
      String why = str(run.get("failureReason"));
      if (why == null) why = str(run.get("cancellationReason"));
      if (why == null && run.get("waiting") instanceof Map) {
        Map<String, Object> w = (Map<String, Object>) run.get("waiting");
        String reason = str(w.get("reason"));
        String message = str(w.get("message"));
        why = "cost_approval_required".equals(reason) ? "it waits for a cost approval" : message != null ? message : reason != null ? "it waits: " + reason.replace('_', ' ') : null;
      }
      return why;
    }

    /** Reads the workflow's event stream until a final status or the stream ends; returns the last status seen. */
    String stream(String id, long end, Log log) throws IOException {
      HttpURLConnection c = this.open("GET", "/v1/creative-agent/workflows/" + enc(id) + "/events/stream");
      c.setRequestProperty("Accept", "text/event-stream");
      c.setReadTimeout((int) Math.max(1000L, Math.min(Integer.MAX_VALUE, end - System.currentTimeMillis())));
      int code = c.getResponseCode();
      if (code / 100 != 2) throw failure(c, code);
      String last = null;
      String note = null;
      java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
      try {
        StringBuilder data = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) {
          if (line.startsWith("data:")) {
            data.append(line.substring(5).trim());
            continue;
          }
          if (line.length() > 0) continue;
          if (data.length() == 0) continue;
          String status = null;
          Object ev = null;
          try {
            ev = parseJson(data.toString());
            if (ev instanceof Map) {
              Map<?, ?> m = (Map<?, ?>) ev;
              status = str(m.get("status"));
              if (status == null && m.get("data") instanceof Map) status = str(((Map<?, ?>) m.get("data")).get("status"));
              if (status == null && m.get("workflow") instanceof Map) status = str(((Map<?, ?>) m.get("workflow")).get("status"));
            }
          } catch (RuntimeException ignored) {
            // Not JSON: a keep-alive or a note.
          }
          data.setLength(0);
          if (status != null && !status.equals(last)) {
            if (log != null) log.line("Status: " + status);
            last = status;
          }
          String now = progressNote(ev, note);
          if (now != null && log != null) log.line(now);
          if (now != null) note = now;
          if (isDone(status)) break;
        }
      } finally {
        in.close();
        c.disconnect();
      }
      return last;
    }

    /**
     * "Progress: 40%" or "Queued: position 3" from a workflow event or record (its progress,
     * percent or queue position, at most a few levels down), when it says more than `last` did:
     * the percent moved by 5 or more (or reached 100), or the queue position changed. Else null.
     */
    public static String progressNote(Object record, String last) {
      Double pct = findNumber(record, new String[] {"progressPercent", "percent", "percentage", "progress"}, 0);
      if (pct != null) {
        double v = pct.doubleValue();
        if (v > 0 && v <= 1.0 && !String.valueOf(findRaw(record, "progress", 0)).matches("\\d+")) v = v * 100.0;
        int p = (int) Math.round(Math.max(0, Math.min(100, v)));
        String note = "Progress: " + p + "%";
        int before = -100;
        if (last != null && last.startsWith("Progress: ")) {
          try {
            before = Integer.parseInt(last.substring(10, last.length() - 1));
          } catch (NumberFormatException ignored) {
            before = -100;
          }
        }
        if (p - before >= 5 || (p == 100 && before != 100)) return note;
        return null;
      }
      Double pos = findNumber(record, new String[] {"queuePosition", "queue_position", "positionInQueue"}, 0);
      if (pos != null) {
        String note = "Queued: position " + pos.intValue();
        return note.equals(last) ? null : note;
      }
      return null;
    }

    private static Double findNumber(Object record, String[] keys, int depth) {
      if (!(record instanceof Map) || depth > 3) return null;
      Map<?, ?> m = (Map<?, ?>) record;
      for (String k : keys) {
        Object v = m.get(k);
        if (v instanceof Number) return Double.valueOf(((Number) v).doubleValue());
        if (v instanceof String && ((String) v).trim().matches("\\d+(\\.\\d+)?%?")) return Double.valueOf(((String) v).trim().replace("%", ""));
      }
      for (Object v : m.values()) {
        if (!(v instanceof Map)) continue;
        Double d = findNumber(v, keys, depth + 1);
        if (d != null) return d;
      }
      return null;
    }

    private static Object findRaw(Object record, String key, int depth) {
      if (!(record instanceof Map) || depth > 3) return null;
      Map<?, ?> m = (Map<?, ?>) record;
      if (m.containsKey(key)) return m.get(key);
      for (Object v : m.values()) {
        Object d = findRaw(v, key, depth + 1);
        if (d != null) return d;
      }
      return null;
    }

    public static boolean isDone(String status) {
      if (status == null) return false;
      for (String d : DONE) if (d.equals(status)) return true;
      return false;
    }

    /** Audio results anywhere in a workflow record: objects with a URL that is audio by type or extension. */
    public static List<Map<String, Object>> audioArtifacts(Object record) {
      List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
      collectAudio(record, out);
      return out;
    }

    /** The video results in a workflow record (its artifacts first, so an uploaded input is not taken for one). */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> videoArtifacts(Map<String, Object> record) {
      List<Map<String, Object>> found = new ArrayList<Map<String, Object>>();
      collectMedia(record.get("artifacts"), found);
      if (found.isEmpty()) collectMedia(record, found);
      List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
      for (Map<String, Object> m : found) {
        String ext = mediaExtension(str(m.get("url")), mimeOf(m), "");
        if (ext.equals(".mp4") || ext.equals(".webm") || ext.equals(".mov")) out.add(m);
      }
      return out;
    }

    /** Every picture, audio and video result in a workflow record (url plus its details), once each. */
    public static List<Map<String, Object>> mediaArtifacts(Object record) {
      List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
      collectMedia(record, out);
      return out;
    }

    @SuppressWarnings("unchecked")
    static void collectMedia(Object o, List<Map<String, Object>> out) {
      if (o instanceof Map) {
        Map<String, Object> m = (Map<String, Object>) o;
        String url = str(m.get("url"));
        if (url != null && url.startsWith("http") && mediaExtension(url, mimeOf(m), null) != null) {
          for (Map<String, Object> seen : out) if (url.equals(seen.get("url"))) return;
          out.add(m);
          return;
        }
        for (Object v : m.values()) collectMedia(v, out);
      } else if (o instanceof List) {
        for (Object v : (List<Object>) o) collectMedia(v, out);
      }
    }

    /** The MIME type a result names (mimeType, mediaType, contentType or type), or null. */
    public static String mimeOf(Map<String, Object> m) {
      for (String k : new String[] {"mimeType", "mediaType", "contentType", "type"}) {
        String v = str(m.get(k));
        if (v != null && v.indexOf('/') > 0) return v;
      }
      // A chat run's artifacts name only the kind.
      String kind = str(m.get("mediaType"));
      if ("video".equals(kind)) return "video/mp4";
      if ("image".equals(kind)) return "image/png";
      if ("audio".equals(kind)) return "audio/mpeg";
      return null;
    }

    /** A picture's, video's or audio file's extension from its URL path, else its MIME type; fallback when neither says. */
    public static String mediaExtension(String url, String mime, String fallback) {
      String path = url == null ? "" : url.toLowerCase();
      int q = path.indexOf('?');
      if (q >= 0) path = path.substring(0, q);
      for (String e : new String[] {".png", ".jpg", ".jpeg", ".webp", ".gif", ".mp4", ".webm", ".mov", ".glb"}) if (path.endsWith(e)) return e;
      String audio = extension(url, null);
      if (audio != null) return audio;
      String t = mime == null ? "" : mime.toLowerCase();
      if (t.startsWith("image/png")) return ".png";
      if (t.startsWith("image/jpeg") || t.startsWith("image/jpg")) return ".jpg";
      if (t.startsWith("image/webp")) return ".webp";
      if (t.startsWith("image/gif")) return ".gif";
      if (t.startsWith("video/mp4")) return ".mp4";
      if (t.startsWith("video/webm")) return ".webm";
      if (t.startsWith("video/quicktime")) return ".mov";
      if (t.startsWith("audio/")) return extension(t, ".mp3");
      return fallback;
    }

    @SuppressWarnings("unchecked")
    static void collectAudio(Object o, List<Map<String, Object>> out) {
      if (o instanceof Map) {
        Map<String, Object> m = (Map<String, Object>) o;
        String url = str(m.get("url"));
        if (url != null && url.startsWith("http") && isAudio(m, url)) {
          for (Map<String, Object> seen : out) if (url.equals(seen.get("url"))) return;
          out.add(m);
          return;
        }
        for (Object v : m.values()) collectAudio(v, out);
      } else if (o instanceof List) {
        for (Object v : (List<Object>) o) collectAudio(v, out);
      }
    }

    static boolean isAudio(Map<String, Object> m, String url) {
      for (String k : new String[] {"mediaType", "mimeType", "type", "contentType"}) {
        String v = str(m.get(k));
        if (v != null && v.toLowerCase().startsWith("audio")) return true;
      }
      return extension(url, null) != null;
    }

    /** ".mp3", ".wav", ".flac", ".m4a", ".ogg" or ".aac" from the URL path or a MIME type; fallback when neither says. */
    public static String extension(String url, String fallback) {
      String path = url == null ? "" : url.toLowerCase();
      int q = path.indexOf('?');
      if (q >= 0) path = path.substring(0, q);
      for (String e : new String[] {".mp3", ".wav", ".flac", ".m4a", ".ogg", ".aac"}) if (path.endsWith(e)) return e;
      if (path.startsWith("audio/")) {
        if (path.contains("mpeg") || path.contains("mp3")) return ".mp3";
        if (path.contains("wav")) return ".wav";
        if (path.contains("flac")) return ".flac";
        if (path.contains("mp4") || path.contains("m4a")) return ".m4a";
        if (path.contains("ogg")) return ".ogg";
      }
      return fallback;
    }

    /**
     * Uploads a file to Sogni's media storage, as Sogni's own CLI does, and returns it as a
     * media_references entry: {id media_ref_<n>, kind, mime_type, url, filename, ...}. `kind` is
     * "image", "audio" or "video"; `n` counts the request's files from 1. The file is stored for the
     * hosted tools (edit_image, animate_photo, sound_to_video, video_to_video...) to read.
     */
    public Map<String, Object> uploadMedia(String kind, String mime, byte[] data, int n, String filename) throws IOException {
      String id = "media_ref_" + n;
      String jobId = "pulsekit-" + System.currentTimeMillis() + "-" + n + "-" + Long.toHexString(Double.doubleToLongBits(Math.random()) & 0xffffffffL);
      String type = "audio".equals(kind) ? "referenceAudio" : "video".equals(kind) ? "referenceVideo" : "contextImage" + Math.min(n, 16);
      String query = "?type=" + enc(type) + "&jobId=" + enc(jobId) + "&contentType=" + enc(mime) + ("image".equals(kind) ? "&imageId=" : "&id=") + enc(id);
      String endpoint = "image".equals(kind) ? "/v1/image/" : "/v1/media/";
      String uploadUrl = storedUrl(this.request("GET", endpoint + "uploadUrl" + query, null), "uploadUrl");
      this.put(uploadUrl, mime, data);
      String url = storedUrl(this.request("GET", endpoint + "downloadUrl" + query, null), "downloadUrl");
      Map<String, Object> ref = new LinkedHashMap<String, Object>();
      ref.put("id", id);
      ref.put("source", APP_SOURCE);
      ref.put("flag", "audio".equals(kind) ? "--ref-audio" : "video".equals(kind) ? "--ref-video" : "-c/--context");
      ref.put("kind", kind);
      ref.put("mime_type", mime);
      ref.put("url", url);
      ref.put("filename", filename);
      ref.put("byte_length", Integer.valueOf(data.length));
      ref.put("prompt_label", filename);
      Map<String, Object> storage = new LinkedHashMap<String, Object>();
      storage.put("jobId", jobId);
      storage.put("type", type);
      ref.put("storage", storage);
      return ref;
    }

    /** The uploadUrl or downloadUrl in Sogni's reply (also inside "data"). */
    @SuppressWarnings("unchecked")
    static String storedUrl(Object payload, String key) throws IOException {
      if (payload instanceof Map) {
        Map<String, Object> p = (Map<String, Object>) payload;
        String v = str(p.get(key));
        if (v == null && p.get("data") instanceof Map) v = str(((Map<String, Object>) p.get("data")).get(key));
        if (v != null && v.length() > 0) return v;
      }
      throw new IOException("Sogni did not return " + key + " for the upload");
    }

    /** Sends a file to a signed upload URL (no key: the URL carries its own permission). */
    void put(String url, String mime, byte[] data) throws IOException {
      HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
      c.setRequestMethod("PUT");
      c.setConnectTimeout(this.timeoutMs);
      c.setReadTimeout(Math.max(this.timeoutMs, 300000));
      c.setDoOutput(true);
      c.setFixedLengthStreamingMode(data.length);
      c.setRequestProperty("Content-Type", mime);
      if (url.startsWith(this.base + "/")) this.authorize(c);
      OutputStream out = c.getOutputStream();
      try {
        out.write(data);
      } finally {
        out.close();
      }
      int code = c.getResponseCode();
      if (code / 100 != 2) throw failure(c, code);
      c.disconnect();
    }

    /** Downloads a result URL (signed; no key is sent to hosts other than the API). */
    public byte[] download(String url) throws IOException {
      HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
      c.setConnectTimeout(this.timeoutMs);
      c.setReadTimeout(this.timeoutMs);
      if (url.startsWith(this.base + "/")) this.authorize(c);
      int code = c.getResponseCode();
      if (code / 100 != 2) throw failure(c, code);
      try {
        byte[] data = readCounting(c.getInputStream(), c.getContentLengthLong());
        // The Sogni job id it carries: PyJav keeps it with the run's workflow (SogniHistory.jobs).
        String job = jobIn(data);
        if (job != null) System.out.println("Sogni job: " + job);
        return data;
      } finally {
        c.disconnect();
      }
    }

    /** The error a stopped workflow reports, or its waiting reason. */
    public static String problem(Map<String, Object> wf) {
      String status = str(wf.get("status"));
      if ("waiting_for_user".equals(status)) {
        String why = str(wf.get("waitingReason"));
        if (Boolean.TRUE.equals(wf.get("awaitingCostApproval")) || "cost_approval_required".equals(why)) {
          return "Sogni wants the cost approved. Run again with --confirm_cost.";
        }
        if ("safety_review_required".equals(why)) {
          return "Sogni's safety check paused this run (safety_review_required)" + (noFilter ? "" : ": try another picture or prompt, or run again with --no_filter (Content filter off)");
        }
        // ("permission_required": a pay-as-you-go model, Seedance, spends Premium Spark even on an Unlimited Plan; Sogni asks first.)
        if ("permission_required".equals(why)) {
          return "Sogni asks permission to charge Premium Spark (permission_required): this model, such as Seedance, is pay-as-you-go even on an Unlimited Plan. "
              + "Run again with --confirm_cost (Confirm the charge; --max_cost caps it), or pick a model the plan covers, such as LTX";
        }
        return "Sogni is waiting for input: " + (why == null ? "unknown reason" : why);
      }
      List<String> why = new ArrayList<String>();
      reasons(wf, why);
      if (!why.isEmpty()) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < why.size() && i < 3; i++) sb.append(i == 0 ? "" : "; ").append(why.get(i));
        return sb.toString();
      }
      return status == null ? "no status" : "workflow " + status;
    }

    /**
     * Error text anywhere in a record or event list: values of error, lastError, failureReason,
     * errorMessage and reason, or the message beside them. The workflow's own "workflow failed"
     * status says nothing, so the failed step's words are what count.
     */
    @SuppressWarnings("unchecked")
    public static void reasons(Object o, List<String> out) {
      if (o instanceof Map) {
        Map<String, Object> m = (Map<String, Object>) o;
        for (Map.Entry<String, Object> e : m.entrySet()) {
          String k = e.getKey().toLowerCase();
          Object v = e.getValue();
          boolean errorKey = k.equals("error") || k.equals("lasterror") || k.equals("failurereason") || k.equals("errormessage")
              || k.equals("reason") || k.equals("failure");
          if (errorKey && v instanceof String) addReason(out, (String) v);
          else if (errorKey && v instanceof Map) {
            Map<String, Object> em = (Map<String, Object>) v;
            String msg = str(em.get("message"));
            String code = str(em.get("code"));
            if (msg == null) msg = str(em.get("errorMessage"));
            if (msg != null) addReason(out, code != null && !msg.contains(code) ? msg + " (" + code + ")" : msg);
          }
        }
        String status = str(m.get("status"));
        if (status != null && (status.contains("fail") || status.contains("error")) && m.get("message") instanceof String) addReason(out, (String) m.get("message"));
        for (Object v : m.values()) if (v instanceof Map || v instanceof List) reasons(v, out);
      } else if (o instanceof List) {
        for (Object v : (List<Object>) o) reasons(v, out);
      }
    }

    static void addReason(List<String> out, String s) {
      String t = s == null ? "" : s.trim();
      if (t.length() == 0 || t.equalsIgnoreCase("workflow failed") || out.contains(t)) return;
      out.add(t);
    }

    // ---- HTTP ----

    /** The tests' Sogni: "METHOD path" to the reply (null: the real one). */
    static java.util.function.Function<String, Object> answer;

    Object request(String method, String path, String body) throws IOException {
      if (answer != null) return answer.apply(method + " " + path);
      HttpURLConnection c = this.open(method, path);
      if (body != null) {
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        OutputStream out = c.getOutputStream();
        try {
          out.write(body.getBytes(StandardCharsets.UTF_8));
        } finally {
          out.close();
        }
      }
      int code = c.getResponseCode();
      if (code / 100 != 2) throw failure(c, code);
      try {
        String text = new String(readAll(c.getInputStream()), StandardCharsets.UTF_8);
        return text.trim().length() == 0 ? new LinkedHashMap<String, Object>() : parseJson(text);
      } finally {
        c.disconnect();
      }
    }

    HttpURLConnection open(String method, String path) throws IOException {
      HttpURLConnection c = (HttpURLConnection) new URL(this.base + path).openConnection();
      c.setRequestMethod(method);
      c.setConnectTimeout(this.timeoutMs);
      c.setReadTimeout(this.timeoutMs);
      c.setRequestProperty("Accept", "application/json");
      this.authorize(c);
      return c;
    }

    void authorize(HttpURLConnection c) {
      c.setRequestProperty("Authorization", "Bearer " + this.apiKey);
      c.setRequestProperty("api-key", this.apiKey);
    }

    static ApiException failure(HttpURLConnection c, int code) {
      String text = "";
      try {
        InputStream err = c.getErrorStream();
        if (err != null) text = new String(readAll(err), StandardCharsets.UTF_8);
      } catch (IOException ignored) {
        // The status alone still says what went wrong.
      }
      String message = null;
      try {
        Object p = parseJson(text);
        if (p instanceof Map) {
          message = str(((Map<?, ?>) p).get("message"));
          Object e = ((Map<?, ?>) p).get("error");
          if (message == null && e instanceof Map) message = str(((Map<?, ?>) e).get("message"));
        }
      } catch (RuntimeException ignored) {
        if (text.trim().length() > 0 && text.length() < 300) message = text.trim();
      }
      int retry = 0;
      try {
        String ra = c.getHeaderField("Retry-After");
        if (ra != null) retry = Integer.parseInt(ra.trim());
      } catch (NumberFormatException ignored) {
        retry = 60;
      }
      String what = code == 401 ? "Sogni refused the API key (401)" : code == 429 ? "Sogni rate limit (429)" : "Sogni API error " + code;
      c.disconnect();
      return new ApiException(message == null ? what : what + ": " + message, code, retry);
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> workflowOf(Object payload) throws IOException {
      if (!(payload instanceof Map)) throw new IOException("Unexpected reply from Sogni");
      Map<String, Object> p = (Map<String, Object>) payload;
      Object data = p.get("data");
      if (data instanceof Map && ((Map<String, Object>) data).get("workflow") instanceof Map) return (Map<String, Object>) ((Map<String, Object>) data).get("workflow");
      if (p.get("workflow") instanceof Map) return (Map<String, Object>) p.get("workflow");
      if (data instanceof Map) return (Map<String, Object>) data;
      return p;
    }

    static String enc(String s) {
      try {
        return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
      } catch (java.io.UnsupportedEncodingException e) {
        return s;
      }
    }

    /**
     * The download, saying how far it is: "Downloading: 40% (12.3 of 30.1 MB)" at each tenth when
     * its size is known, else every 5 MB.
     */
    static byte[] readCounting(InputStream in, long total) throws IOException {
      try {
        // Sized to the download when its size is known, and handed over as it is (no second copy: a
        // video held twice ran the phone short of memory, and Android closed Pulsekit).
        ExactBytes out = new ExactBytes(total > 0 && total < Integer.MAX_VALUE ? (int) total : 65536);
        byte[] buf = new byte[65536];
        long got = 0, said = 0;
        int n;
        while ((n = in.read(buf)) > 0) {
          out.write(buf, 0, n);
          got += n;
          if (total > 0) {
            long tenth = got * 10 / total;
            if (tenth > said && tenth < 10) {
              said = tenth;
              System.out.println(String.format(java.util.Locale.ROOT, "Downloading: %d%% (%.1f of %.1f MB)", tenth * 10, got / 1048576.0, total / 1048576.0));
            }
          } else if (got / (5L << 20) > said) {
            said = got / (5L << 20);
            System.out.println(String.format(java.util.Locale.ROOT, "Downloading: %.1f MB", got / 1048576.0));
          }
        }
        return out.bytes();
      } finally {
        in.close();
      }
    }

    /** A ByteArrayOutputStream whose bytes are its own array when it was filled exactly (no copy). */
    static final class ExactBytes extends ByteArrayOutputStream {
      ExactBytes(int size) {
        super(size);
      }

      byte[] bytes() {
        return this.count == this.buf.length ? this.buf : this.toByteArray();
      }
    }

    static byte[] readAll(InputStream in) throws IOException {
      try {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
      } finally {
        in.close();
      }
    }

    /** Sogni's own capacity full ("Creative workflow capacity is currently full (100 active workflows)"): busy, not the user's limit. */
    public static boolean capacityFull(ApiException ex) {
      String m = String.valueOf(ex.getMessage()).toLowerCase(java.util.Locale.ROOT);
      return ex.status == 429 && (m.contains("capacity") || m.contains("active workflows"));
    }

    static void sleep(long ms) throws IOException {
      try {
        Thread.sleep(ms);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IOException("Interrupted");
      }
    }

    static String str(Object o) {
      return o == null ? null : String.valueOf(o);
    }

    // ---- JSON: just what these calls need ----

    public static String quote(String s) {
      StringBuilder sb = new StringBuilder("\"");
      for (int i = 0; i < s.length(); i++) {
        char ch = s.charAt(i);
        if (ch == '"' || ch == '\\') sb.append('\\').append(ch);
        else if (ch == '\n') sb.append("\\n");
        else if (ch == '\r') sb.append("\\r");
        else if (ch == '\t') sb.append("\\t");
        else if (ch < 0x20) sb.append(String.format("\\u%04x", Integer.valueOf(ch)));
        else sb.append(ch);
      }
      return sb.append('"').toString();
    }

    static String number(double d) {
      return d == Math.rint(d) && Math.abs(d) < 1e15 ? String.valueOf((long) d) : String.valueOf(d);
    }

    @SuppressWarnings("unchecked")
    public static String toJson(Object o) {
      if (o == null) return "null";
      if (o instanceof String) return quote((String) o);
      if (o instanceof Double || o instanceof Float) return number(((Number) o).doubleValue());
      if (o instanceof Number || o instanceof Boolean) return String.valueOf(o);
      StringBuilder sb = new StringBuilder();
      if (o instanceof Map) {
        sb.append('{');
        boolean first = true;
        for (Map.Entry<String, Object> e : ((Map<String, Object>) o).entrySet()) {
          if (!first) sb.append(',');
          first = false;
          sb.append(quote(e.getKey())).append(':').append(toJson(e.getValue()));
        }
        return sb.append('}').toString();
      }
      if (o instanceof List) {
        sb.append('[');
        boolean first = true;
        for (Object v : (List<Object>) o) {
          if (!first) sb.append(',');
          first = false;
          sb.append(toJson(v));
        }
        return sb.append(']').toString();
      }
      return quote(String.valueOf(o));
    }

    /** Maps, lists, strings, doubles, booleans and nulls. Throws IllegalArgumentException on bad JSON. */
    public static Object parseJson(String text) {
      int[] at = {0};
      Object v = value(text, at);
      skip(text, at);
      if (at[0] != text.length()) throw new IllegalArgumentException("Trailing text in JSON at " + at[0]);
      return v;
    }

    static Object value(String s, int[] at) {
      skip(s, at);
      if (at[0] >= s.length()) throw new IllegalArgumentException("JSON ended early");
      char ch = s.charAt(at[0]);
      if (ch == '{') {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        at[0]++;
        skip(s, at);
        if (s.charAt(at[0]) == '}') {
          at[0]++;
          return m;
        }
        while (true) {
          skip(s, at);
          String k = string(s, at);
          skip(s, at);
          expect(s, at, ':');
          m.put(k, value(s, at));
          skip(s, at);
          if (s.charAt(at[0]) == ',') {
            at[0]++;
            continue;
          }
          expect(s, at, '}');
          return m;
        }
      }
      if (ch == '[') {
        List<Object> l = new ArrayList<Object>();
        at[0]++;
        skip(s, at);
        if (s.charAt(at[0]) == ']') {
          at[0]++;
          return l;
        }
        while (true) {
          l.add(value(s, at));
          skip(s, at);
          if (s.charAt(at[0]) == ',') {
            at[0]++;
            continue;
          }
          expect(s, at, ']');
          return l;
        }
      }
      if (ch == '"') return string(s, at);
      if (s.startsWith("true", at[0])) {
        at[0] += 4;
        return Boolean.TRUE;
      }
      if (s.startsWith("false", at[0])) {
        at[0] += 5;
        return Boolean.FALSE;
      }
      if (s.startsWith("null", at[0])) {
        at[0] += 4;
        return null;
      }
      int start = at[0];
      while (at[0] < s.length() && "+-0123456789.eE".indexOf(s.charAt(at[0])) >= 0) at[0]++;
      if (start == at[0]) throw new IllegalArgumentException("Bad JSON at " + start);
      return Double.valueOf(s.substring(start, at[0]));
    }

    static String string(String s, int[] at) {
      expect(s, at, '"');
      StringBuilder sb = new StringBuilder();
      while (at[0] < s.length()) {
        char ch = s.charAt(at[0]++);
        if (ch == '"') return sb.toString();
        if (ch != '\\') {
          sb.append(ch);
          continue;
        }
        char e = s.charAt(at[0]++);
        if (e == 'n') sb.append('\n');
        else if (e == 't') sb.append('\t');
        else if (e == 'r') sb.append('\r');
        else if (e == 'b') sb.append('\b');
        else if (e == 'f') sb.append('\f');
        else if (e == 'u') {
          sb.append((char) Integer.parseInt(s.substring(at[0], at[0] + 4), 16));
          at[0] += 4;
        } else sb.append(e);
      }
      throw new IllegalArgumentException("Unterminated JSON string");
    }

    static void skip(String s, int[] at) {
      while (at[0] < s.length() && Character.isWhitespace(s.charAt(at[0]))) at[0]++;
    }

    static void expect(String s, int[] at, char ch) {
      if (at[0] >= s.length() || s.charAt(at[0]) != ch) throw new IllegalArgumentException("Expected " + ch + " in JSON at " + at[0]);
      at[0]++;
    }

    /** MiniMax H3 video LoRAs Sogni offers (October 2026): id, then the name its app shows. */
    public static final String[][] H3_LORAS = {
      {"h3-mystic-xxx-v4", "Mystic X v4"},
      {"h3-vbvr-video-reasoning", "VBVR Video Reasoning"},
      {"h3-better-motion", "Better Motion"},
      {"h3-natural-face-speech", "Natural Face & Speech"},
      {"h3-combat-base-v2", "Combat Base V2"},
    };

    /** Krea 2 LoRAs Sogni offers (October 2026): id, then the name its app shows. */
    public static final String[][] KREA2_LORAS = {
      {"krea2-mystic-x", "Mystic X"}, {"krea2-realism-engine", "Realism Engine v3"}, {"krea2-skin-detail", "Skin Detail"},
      {"krea2-breast", "Chest Size"}, {"krea2-weight", "Weight"}, {"krea2-height", "Height"}, {"krea2-age", "Age"},
      {"krea2-hourglass-figure", "Figure"}, {"krea2-chest-firmness", "Natural Sag → Firm"}, {"krea2-filter-bypass-2", "Krea2FilterBypass 2vector"},
      {"krea2-filter-bypass-3", "Krea2FilterBypass 3vector"}, {"krea2-detail-enhancer", "Detail Enhancer"}, {"krea2-amateur", "Professional ↔ Amateur"},
      {"krea2-candid", "Editorial ↔ Candid"}, {"krea2-realism", "Illustrated ↔ Realistic"}, {"krea2-bloomgirls", "BloomGirls UltraRealism"},
      {"krea2-aberrant", "Aberrant"}, {"krea2-afterlight", "Afterlight"}, {"krea2-purple-grainy", "Purple Grainy"},
      {"krea2-scene-complexity", "Scene Complexity"}, {"krea2-skin-tone", "Skin Tone"}, {"krea2-warm-light", "Warm Light"},
      {"krea2-wetness", "Wetness"}, {"krea2-zoom", "Zoom"}, {"krea2-nipple-projection", "Nipple Flat → Protruding"},
    };

    /**
     * A LoRA list as typed in Params: entries separated by commas, semicolons or new lines, each an
     * id with its strength (h3-better-motion:0.6) or the name Sogni's app shows (Better Motion 0.6,
     * or Better Motion: 0.6). Several id:strength pairs may also share an entry, separated by spaces.
     * Each result is {id, strength}: a name in `known` (any case, symbols ignored) becomes its id,
     * anything else is kept as typed for the program to check; the strength is null when not given.
     */
    public static List<String[]> loraList(String text, String[][] known) {
      List<String[]> out = new ArrayList<String[]>();
      if (text == null) return out;
      for (String entry : text.split("[,;\\r\\n]+")) {
        String e = entry.trim();
        if (e.length() == 0) continue;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*?)(?:\\s*:\\s*|\\s+)(-?\\d*\\.?\\d+)$").matcher(e);
        String name = m.matches() ? m.group(1).trim() : e;
        String strength = m.matches() ? m.group(2) : null;
        String id = loraId(name, known);
        if (id != null) {
          out.add(new String[] {id, strength});
          continue;
        }
        if (e.matches("[A-Za-z0-9][A-Za-z0-9._]*-[A-Za-z0-9._-]*(:-?\\d*\\.?\\d+)?(\\s+[A-Za-z0-9][A-Za-z0-9._]*-[A-Za-z0-9._-]*(:-?\\d*\\.?\\d+)?)+")) {
          // id:strength pairs separated by spaces (ids have hyphens; an unknown name is kept whole for the program to refuse).
          for (String token : e.split("\\s+")) {
            int colon = token.lastIndexOf(':');
            String tid = colon > 0 ? token.substring(0, colon) : token;
            String found = loraId(tid, known);
            out.add(new String[] {found != null ? found : tid, colon > 0 ? token.substring(colon + 1) : null});
          }
          continue;
        }
        out.add(new String[] {name, strength});
      }
      return out;
    }

    /** The id for a LoRA's id or shown name in `known` (any case, symbols and spaces ignored), or null. */
    public static String loraId(String name, String[][] known) {
      String key = loraKey(name);
      if (key.length() == 0 || known == null) return null;
      for (String[] k : known) {
        if (loraKey(k[0]).equals(key) || loraKey(k[1]).equals(key)) return k[0];
      }
      return null;
    }

    static String loraKey(String s) {
      return s == null ? "" : s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "");
    }

    /** "Better Motion (h3-better-motion), ..." for a message: the names `known` gives. */
    public static String loraNames(String[][] known) {
      StringBuilder sb = new StringBuilder();
      for (String[] k : known) sb.append(sb.length() > 0 ? ", " : "").append(k[1]).append(" (").append(k[0]).append(')');
      return sb.toString();
    }
    /**
     * The Sogni job id a made file carries in its metadata ("_sogni_job" in the prompt Sogni writes into
     * a PNG/JPEG/WebP text chunk, an MP3's ID3 tag or an MP4's tags), or null. Plain, UTF-16 (ID3) and
     * compressed (PNG zTXt/iTXt) text are read.
     */
    public static String jobIn(byte[] data) {
      if (data == null) return null;
      String job = jobAfter(data, data.length);
      if (job != null) return job;
      // UTF-16 text (ID3 frames): the same bytes without their zeros.
      byte[] narrow = new byte[data.length];
      int n = 0;
      for (byte b : data) if (b != 0) narrow[n++] = b;
      job = jobAfter(narrow, n);
      if (job != null) return job;
      // A PNG's compressed text chunks.
      if (data.length > 8 && (data[0] & 0xff) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') {
        int at = 8;
        while (at + 8 <= data.length) {
          int len = ((data[at] & 0xff) << 24) | ((data[at + 1] & 0xff) << 16) | ((data[at + 2] & 0xff) << 8) | (data[at + 3] & 0xff);
          String type = new String(data, at + 4, 4, StandardCharsets.ISO_8859_1);
          if (len < 0 || at + 8 + len > data.length) break;
          if (type.equals("zTXt") || type.equals("iTXt")) {
            int s = at + 8, end = s + len, k = s;
            while (k < end && data[k] != 0) k++;
            int from = -1;
            if (type.equals("zTXt")) from = k + 2;
            else if (k + 2 < end && data[k + 1] == 1) {
              int z = k + 3;
              for (int field = 0; field < 2 && z < end; z++) if (data[z] == 0) field++;
              from = z;
            }
            if (from > s && from < end) {
              byte[] text = inflate(data, from, end - from);
              job = text == null ? null : jobAfter(text, text.length);
              if (job != null) return job;
            }
          }
          if (type.equals("IEND")) break;
          at += 12 + len;
        }
      }
      return null;
    }

    /** jobIn of a file's first and last 2 MB (an MP4's tags may be at its end). */
    public static String jobIn(File f) {
      if (f == null || !f.isFile()) return null;
      try {
        java.io.RandomAccessFile in = new java.io.RandomAccessFile(f, "r");
        try {
          long size = in.length();
          int part = 2 * 1024 * 1024;
          byte[] head = new byte[(int) Math.min(size, part)];
          in.readFully(head);
          String job = jobIn(head);
          if (job != null || size <= part) return job;
          byte[] tail = new byte[(int) Math.min(size - part, part)];
          in.seek(size - tail.length);
          in.readFully(tail);
          return jobIn(tail);
        } finally {
          in.close();
        }
      } catch (IOException ex) {
        return null;
      }
    }

    /** The id after the first "_sogni_job" key in `data` (quotes, escapes, ':' and '=' skipped). */
    static String jobAfter(byte[] data, int length) {
      String text = new String(data, 0, length, StandardCharsets.ISO_8859_1);
      for (int at = text.indexOf("_sogni_job"); at >= 0; at = text.indexOf("_sogni_job", at + 1)) {
        int i = at + 10;
        while (i < text.length() && "\"\\': =\t".indexOf(text.charAt(i)) >= 0) i++;
        int s = i;
        while (i < text.length() && (Character.isLetterOrDigit(text.charAt(i)) || text.charAt(i) == '-' || text.charAt(i) == '_') && text.charAt(i) < 128) i++;
        if (i - s >= 8) return text.substring(s, i);
      }
      return null;
    }

    static byte[] inflate(byte[] data, int from, int length) {
      java.util.zip.Inflater z = new java.util.zip.Inflater();
      try {
        z.setInput(data, from, length);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        while (!z.finished() && out.size() < 4 * 1024 * 1024) {
          int n = z.inflate(buf);
          if (n == 0 && (z.needsInput() || z.needsDictionary())) break;
          out.write(buf, 0, n);
        }
        return out.toByteArray();
      } catch (java.util.zip.DataFormatException ex) {
        return null;
      } finally {
        z.end();
      }
    }
    /**
     * An aspect ratio's size when no width and height are given: its short side 1080 pixels, the long one from
     * the ratio (at most 2560), both multiples of 8 (16:9 is 1920x1080, 4:7 1080x1888). Null for no ratio.
     */
    public static int[] sizeFor(String aspect) {
      if (aspect == null || !aspect.trim().matches("\\d{1,2}:\\d{1,2}")) return null;
      String[] p = aspect.trim().split(":");
      double a = Integer.parseInt(p[0]), b = Integer.parseInt(p[1]);
      if (a <= 0 || b <= 0) return null;
      double w = a >= b ? 1080 * a / b : 1080, h = a >= b ? 1080 : 1080 * b / a;
      double over = Math.max(w, h) / 2560.0;
      if (over > 1) {
        w /= over;
        h /= over;
      }
      return new int[] {(int) Math.max(256, Math.round(w / 8.0) * 8), (int) Math.max(256, Math.round(h / 8.0) * 8)};
    }

    /** The %ar and %r codes of an output name for this run: the aspect ratio ("16x9") and the size ("1920x1080"). */
    public static void sizeCodes(String aspect, int width, int height) {
      System.setProperty("pulsekit.ar", aspect != null && aspect.trim().length() > 0 ? aspect.trim().replace(':', 'x') : width > 0 ? width + "x" + height : "");
      System.setProperty("pulsekit.res", width > 0 && height > 0 ? width + "x" + height : "");
    }

    /**
     * An output name's % codes filled in (as Downloads' subfolders): after a %, dd (day, 04), d (4), mm
     * (month, 11), m, yyyy (2026), yy (26) and n follow each other until another character; %% is a %.
     * %n is the first number from 1 no file in `dir`, or in the folders Pulsekit saves results in
     * (pulsekit.outdir), has as its name (any extension): Image%n is Image1,
     * then Image2. The extension, when one is typed, stays; the program adds its own otherwise.
     */
    public static String fillName(String name, File dir) {
      if (name == null || name.indexOf('%') < 0) return name;
      java.util.Calendar now = java.util.Calendar.getInstance();
      String one = fillCodes(name, now, 1);
      if (one.equals(fillCodes(name, now, 2))) return one;
      for (int n = 1; n < 100000; n++) {
        String made = fillCodes(name, now, n);
        if (!nameTaken(dir, made) && !takenInOutDirs(made) && !givenBefore(made)) {
          given(made);
          return made;
        }
      }
      return one;
    }

    /**
     * The names %n has given in this process (a batch's runs: their files may go to a folder %n cannot
     * see, or be moved away): kept in a system property, as each program has its own copy of this class.
     */
    static synchronized boolean givenBefore(String name) {
      String all = System.getProperty("pulsekit.given", "");
      return ("\n" + all + "\n").contains("\n" + new File(name).getName().replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + "\n");
    }

    static synchronized void given(String name) {
      String all = System.getProperty("pulsekit.given", "");
      System.setProperty("pulsekit.given", (all.isEmpty() ? "" : all + "\n") + new File(name).getName().replaceAll("\\.[A-Za-z0-9]{1,5}$", ""));
    }

    /** A file in `dir` (or the name's own folder) named `name`, any extension (or one of its variations). */
    static boolean nameTaken(File dir, String name) {
      File f = new File(name);
      File in = f.isAbsolute() ? f.getParentFile() : f.getParent() == null ? dir : new File(dir, f.getParent());
      String stem = f.getName().replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
      String[] all = in == null ? null : in.list();
      if (all == null) return false;
      for (String one : all) {
        String s = one.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
        if (s.equals(stem) || s.startsWith(stem + "_Variated") || s.startsWith(stem + "(")) return true;
      }
      return false;
    }

    /** A file of that name (any extension) in one of the folders Pulsekit saves results in (pulsekit.outdir or PULSEKIT_OUTDIR, path separated). */
    static boolean takenInOutDirs(String name) {
      String dirs = System.getProperty("pulsekit.outdir");
      if (dirs == null || dirs.length() == 0) dirs = System.getenv("PULSEKIT_OUTDIR");
      if (dirs == null || dirs.length() == 0) return false;
      for (String d : dirs.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
        if (d.length() > 0 && nameTaken(new File(d), new File(name).getName())) return true;
      }
      return false;
    }

    /** The % codes filled in, n as `n`. */
    static String fillCodes(String pattern, java.util.Calendar now, int n) {
      StringBuilder out = new StringBuilder();
      for (int i = 0; i < pattern.length(); i++) {
        char c = pattern.charAt(i);
        if (c != '%') {
          out.append(c);
          continue;
        }
        if (i + 1 < pattern.length() && pattern.charAt(i + 1) == '%') {
          out.append('%');
          i++;
          continue;
        }
        int j = i + 1;
        while (j < pattern.length()) {
          String rest = pattern.substring(j);
          if (rest.startsWith("ar")) {
            out.append(System.getProperty("pulsekit.ar", ""));
            j += 2;
          } else if (rest.startsWith("r")) {
            out.append(System.getProperty("pulsekit.res", ""));
            j += 1;
          } else if (rest.startsWith("yyyy")) {
            out.append(String.format(java.util.Locale.ROOT, "%04d", now.get(java.util.Calendar.YEAR)));
            j += 4;
          } else if (rest.startsWith("yy")) {
            out.append(String.format(java.util.Locale.ROOT, "%02d", now.get(java.util.Calendar.YEAR) % 100));
            j += 2;
          } else if (rest.startsWith("dd")) {
            out.append(String.format(java.util.Locale.ROOT, "%02d", now.get(java.util.Calendar.DAY_OF_MONTH)));
            j += 2;
          } else if (rest.startsWith("d")) {
            out.append(now.get(java.util.Calendar.DAY_OF_MONTH));
            j += 1;
          } else if (rest.startsWith("mm")) {
            out.append(String.format(java.util.Locale.ROOT, "%02d", now.get(java.util.Calendar.MONTH) + 1));
            j += 2;
          } else if (rest.startsWith("m")) {
            out.append(now.get(java.util.Calendar.MONTH) + 1);
            j += 1;
          } else if (rest.startsWith("n")) {
            out.append(n);
            j += 1;
          } else {
            break;
          }
        }
        if (j == i + 1) out.append('%');
        // %n% (as %g% is written): the % closing the codes is not part of the name.
        else if (j < pattern.length() && pattern.charAt(j) == '%' && !(j + 1 < pattern.length() && pattern.charAt(j + 1) == '%')) j++;
        i = j - 1;
      }
      return out.toString();
    }

    /** A variation's name (--variations): the first as named, then <name>_Variated2, _Variated3... */
    public static String variationName(String name, int v) {
      return v == 0 ? name : name + "_Variated" + (v + 1);
    }

    // --- SogniApi end ---
  }
}
