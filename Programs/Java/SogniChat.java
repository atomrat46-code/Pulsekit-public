import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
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
 * SogniChat: a question to Sogni's hosted chat model (Sogni Intelligence), answered in text.
 *
 * Plain text chat: Sogni's creative tools are off, so a reply never starts a paid image or music
 * job; the chat itself spends a little Sogni credit (Spark). The key is found as SogniMusic finds
 * it: SOGNI_API_KEY, --key_file, the key file in File > Drum Midi Settings, or
 * ~/.config/sogni/credentials.
 *
 * --prompt is the question. --file adds a file after it, and can be given more than once:
 *   - text (a CompareHits or DrumMidi log, a lyric sheet, notes); a Pulsekit .prompt sheet gives
 *     its prompt text;
 *   - MIDI, turned into text the model can read: tempo, time signature, then each track bar by bar
 *     with its notes (drum names on channel 10);
 *   - a PNG or JPEG picture, sent as an image for a model that sees pictures;
 *   - with Sogni's tools on (--tools, --run_tools, --unlimited), also pictures (PNG, JPEG, WebP,
 *     GIF), audio (MP3, WAV, FLAC, M4A) and video (MP4, MOV, WebM) up to 100 MB: each is uploaded to
 *     Sogni's media storage, as Sogni's CLI does, and named in the request (media_ref_1...) for the
 *     tools to work on: edit or animate a picture, a video to a song, a video restyled.
 *   A picture bigger than the 1024 px on its longest side that Sogni shows the chat model is sent
 *   as a smaller copy: SogniChat shrinks a PNG itself; for a JPEG, --seen_copy <smaller picture>
 *   after its --file gives the copy (Pulsekit makes one before the run). The tools get the whole file.
 *   The saved conversation names these files; --continue does not send them again. --system says how to
 * answer ("You are a drum teacher. Answer briefly."). The reply is printed and saved as a .txt
 * (sogni-chat-<first words>.txt), which lands in Downloads on the phone. An output name given
 * first (kit-ideas) names everything a run saves: kit-ideas.txt, and any tool results
 * kit-ideas-1.png, kit-ideas-2.mp3...; the extensions come from what Sogni sends.
 *
 * --input_dir asks the same question about each file in a folder, one after another (by name; at
 * most --max_files, 20 when not given, in case the folder is a big one): each is its own chat, saved
 * as <output name>-<file>.txt, or with %f in the output name the file's name there (notes-%f), else
 * <file>.txt. --skip_done (Pulsekit's): the folder's files answered in earlier runs are left out, only
 * the new ones asked about. --output_dir is Pulsekit's: it cuts each answer at Document ready's delimiter (the one
 * used last) and saves it there; Params' Select file then puts one into a prompt. --send_program and
 * --send_group are Pulsekit's too: an input folder's answers also go into that program's group as
 * sections (%g in the output name and folder is that group); Document ready has a button for it.
 * --auto_render (Pulsekit's): the answer becomes the Send to program's prompt and is rendered with its
 * Params (each answer of an input folder), its prompt put back after. --silent_auto (Pulsekit's, with
 * --auto_render): no Document ready; the answer saved, sent to the group and rendered by itself.
 *
 * --saveprompt also writes the question as a Pulsekit prompt sheet named as the saved chat
 * (kit-ideas.prompt: category Writing, type AI, the --file names as its reference files, the system
 * text under the question), with the saved chat as its result file: Pulsekit keeps it in the prompt
 * library, the chat .txt as a result file.
 *
 * --models lists the chat models Sogni offers; --model picks one. A DeepSeek vision model is image
 * analyze mode (it reads the pictures sent; no Sogni tools with it); any other model is tools mode.
 *
 * --tools offers the model Sogni's creative tools (generate_image, generate_music, edit_image...).
 * The chat never runs them itself: the model proposes tool calls, which are shown and kept in the
 * saved conversation. --run_tools runs the proposed calls as a Sogni workflow (paid: --max_cost
 * caps it in capacity units, --confirm_cost confirms the charge), follows it, and saves what it
 * made beside the conversation (<name>-1.png, <name>-2.mp3...).
 *
 * --unlimited is for a Sogni Unlimited Plan, where cost does not matter and only Sogni's daily and
 * monthly fair use limits apply: the question goes to Sogni as a durable chat run, where Sogni runs
 * the model and its tools; SogniChat follows the run (the tools' progress) and saves its reply and
 * results the same way. The run goes on at Sogni when the connection drops or SogniChat stops
 * waiting (30 minutes): --run <run id> (the id is in the log) follows it again and keeps what it made. Past a fair use limit Sogni refuses
 * the task until the limit renews, and SogniChat says so.
 *
 * Sogni's Safe Content Filter is off for SogniChat's runs (the chat and the tools it runs), so a
 * run is not paused for a safety review; --filter_on turns it on.
 *
 * The saved file is the whole conversation (model, system text, each question and reply), so
 * --continue <that file> goes on from it: the earlier turns are sent again with the new --prompt,
 * and the longer conversation is saved as a new file (sogni-chat-<words>-2.txt, -3...). Its model
 * and system text carry on unless --model or --system are given. A file holding only a reply
 * (from SogniChat before this) continues as that one reply.
 */
public final class SogniChat {
  public static void main(String[] args) throws Exception {
    int code = run(args);
    // Inside Pulsekit (PyJav on the phone runs programs in the app's own process, and sets
    // pulsekit.work) System.exit would close the app, so only a separate run exits with the code.
    if (code != 0 && System.getProperty("pulsekit.work") == null) System.exit(code);
  }

  /** Printed first, so a run's log shows which SogniChat ran. */
  static final String VERSION = "SogniChat 2026-12-08";

  /** The first line of a saved conversation, and the lines that start each turn in it. */
  static final String HEAD = "SogniChat conversation";
  static final String YOU = "=== You ===";
  static final String SOGNI = "=== Sogni ===";

  /** The most of a --file that is sent: chat models read a limited amount of text. */
  static final int FILE_MAX = 60000;

  /** The largest picture sent (7 MB; a data: URI is a third bigger). */
  static final int IMAGE_MAX = 7 * 1024 * 1024;

  /** The longest side, in pixels, of a picture shown to the chat model (Sogni's limit). */
  static final int INLINE_SIDE = 1024;

  /** The largest file uploaded for Sogni's tools (Sogni's own limit: 100 MB). */
  static final int UPLOAD_MAX = 100 * 1024 * 1024;

  /**
   * The work folder this run writes in, read when the run starts. On the phone PyJav runs programs
   * inside the app and gives each run its own folder through pulsekit.work, one setting for the
   * whole app: a run still waiting when the next one starts would otherwise save into that one's
   * folder, and its file would be reported by the wrong run.
   */
  static String work;

  /** The program; returns its exit code (0 ok, 1 failed, 2 bad arguments). */
  static int run(String[] typed) throws Exception {
    work = System.getProperty("pulsekit.work");
    String[] given = tidy(typed);
    for (String a : given) if (a.equals("--input_dir") || a.equals("--dir_file") || a.equals("--listed")) return runFolder(given);
    System.out.println(VERSION);
    String[] args = given;
    lastMade = new ArrayList<String>();
    String out = null;
    String nameFor = null;
    String prompt = null;
    String system = null;
    List<String> files = new ArrayList<String>();
    List<String> copies = new ArrayList<String>();
    String earlier = null;
    String model = null;
    String keyFile = null;
    String apiBase = null;
    double maxTokens = 0;
    boolean thinking = false;
    boolean models = false;
    boolean tools = false;
    boolean runTools = false;
    boolean unlimited = false;
    boolean confirm = false;
    boolean savePrompt = false;
    double maxCost = 0;
    String rejoin = null;
    // SogniChat runs with Sogni's Safe Content Filter off unless --filter_on asks for it, on every run.
    SogniApi.noFilter = true;
    // --variations: one result unless asked (a run in the app keeps the last run's count otherwise).
    SogniApi.variations = 1;
    // Pulsekit runs programs in its own process: the last run's batch prompt and answer tool are not kept.
    batchPrompt = null;
    answerTool = null;
    for (int i = 0; i < args.length; i++) {
      String a = args[i];
      if (a.equals("--prompt") && i + 1 < args.length) prompt = args[++i];
      else if (a.equals("--system") && i + 1 < args.length) system = args[++i];
      else if ((a.equals("--file") || a.equals("--file2")) && i + 1 < args.length) {
        // (--file2: a second file in the same question; Pulsekit's SogniChat_Chain gives a pair so.)
        String f = args[++i].trim();
        if (f.length() > 0) {
          files.add(f);
          copies.add(null);
        }
      }
      else if (a.equals("--seen_copy") && i + 1 < args.length) {
        String c = args[++i].trim();
        if (!copies.isEmpty() && c.length() > 0) copies.set(copies.size() - 1, c);
      }
      else if (a.equals("--continue") && i + 1 < args.length) earlier = args[++i];
      // A folder run's file (runFolder): the output name's %f, or after it.
      else if (a.equals("--name_for") && i + 1 < args.length) nameFor = args[++i];
      else if (a.equals("--output_dir") && i + 1 < args.length) i++;
      // Pulsekit's: where its answers are sent as sections (an input folder's by themselves).
      else if ((a.equals("--send_program") || a.equals("--send_group")) && i + 1 < args.length) i++;
      // Pulsekit's too: the answer rendered by the Send to program.
      else if (a.equals("--auto_render") || a.equals("--silent_auto")) continue;
      // An input folder's rows given with no input folder (a one-file run): left out.
      else if (a.equals("--skip_done") || a.equals("--subfolders") || a.equals("--listed")) continue;
      else if ((a.equals("--max_files") || a.equals("--done_key")) && i + 1 < args.length) i++;
      else if (a.equals("--batch_prompt") && i + 1 < args.length) batchPrompt = args[++i].trim();
      else if (a.equals("--answer_tool") && i + 1 < args.length) answerTool = args[++i].trim().toLowerCase();
      else if (a.equals("--model") && i + 1 < args.length) model = args[++i].trim();
      else if (a.equals("--max_tokens") && i + 1 < args.length) maxTokens = number(a, args[++i]);
      else if (a.equals("--key_file") && i + 1 < args.length) keyFile = args[++i];
      else if (a.equals("--api_base") && i + 1 < args.length) apiBase = args[++i];
      else if (a.equals("--thinking")) thinking = true;
      else if (a.equals("--models")) models = true;
      else if (a.equals("--tools")) tools = true;
      else if (a.equals("--run_tools")) runTools = true;
      else if (a.equals("--unlimited")) unlimited = true;
      // --no_filter is the default now; kept so saved arguments that have it still work.
      else if (a.equals("--no_filter")) continue;
      else if (a.equals("--filter_on")) SogniApi.noFilter = false;
      else if (a.equals("--confirm_cost")) confirm = true;
      else if (a.equals("--saveprompt")) savePrompt = true;
      else if (a.equals("--variations") && i + 1 < args.length) {
        if (!SogniApi.setVariations(args[++i])) return 2;
      }
      else if (a.equals("--max_cost") && i + 1 < args.length) maxCost = number(a, args[++i]);
      else if (a.equals("--run") && i + 1 < args.length) {
        String id = args[++i].trim();
        if (id.length() > 0) rejoin = id;
      }
      else if (a.equals("--stop_at_usage") && i + 1 < args.length) i++; // (an input folder's: read in runFolder)
      else if ((a.equals("--require_section") || a.equals("--section_retries")) && i + 1 < args.length) i++; // (an input folder's too)
      else if (a.equals("-h") || a.equals("--help")) {
        usage();
        return 0;
      } else if (!a.startsWith("--") && out == null) out = a;
      else {
        System.out.println("Unknown argument: " + a);
        usage();
        return 2;
      }
    }
    // %f: the folder run's file (its name without the extension); without %f the name goes after the output name.
    if (nameFor != null) out = out == null || out.trim().isEmpty() ? nameFor : out.contains("%f") ? out.replace("%f", nameFor) : out.replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + "-" + nameFor;
    else if (out != null) out = out.replace("%f", "");
    if (out != null) out = SogniApi.fillName(out, inWork("x").getParentFile());
    if (Double.isNaN(maxTokens) || Double.isNaN(maxCost)) return 2;
    // An input folder's text file that is an answer already (avatar, background...): not sent to Sogni, written as
    // this file's answer as it is; Pulsekit processes it like Sogni's (Exclude word list, groups, database, renders).
    if (nameFor != null && rejoin == null && files.size() == 1) {
      String answer = answerText(new File(files.get(0).trim()));
      if (answer != null) {
        String fileName = new File(files.get(0).trim()).getName();
        System.out.println("Answer file " + fileName + ": processed as it is, not sent to Sogni");
        List<String[]> turns = new ArrayList<String[]>();
        turns.add(new String[] {"user", (prompt == null || prompt.trim().isEmpty() ? "" : prompt.trim() + "\n\n") + "[Answer file: " + fileName + "]"});
        turns.add(new String[] {"assistant", answer});
        File saved = save(out.trim().replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + ".txt", transcript(ANSWER_FILE_MODEL, system, turns));
        if (saved == null) {
          System.out.println("Failed: could not save the answer of " + fileName);
          return 1;
        }
        System.out.println("Wrote " + saved.getName());
        lastMade = new ArrayList<String>();
        lastMade.add(saved.getName());
        System.out.println("Succeeded: " + saved.getName());
        return 0;
      }
    }
    if (maxTokens < 0 || maxTokens > 32000) {
      System.out.println("Failed: --max_tokens is 1 to 32000 (leave it out for Sogni's default)");
      return 2;
    }
    if (rejoin != null) {
      // --run follows a chat run started earlier: its question is already at Sogni.
      if ((prompt != null && prompt.trim().length() > 0) || !files.isEmpty()) {
        System.out.println("Note: --run follows chat run " + rejoin + "; --prompt and --file are not sent");
      }
      prompt = null;
      files.clear();
      copies.clear();
      unlimited = true;
    }
    // A DeepSeek vision model is image analyze mode: it reads the pictures sent with the question;
    // no Sogni tools are offered with it (it does not call them), so --tools, --run_tools and
    // --unlimited are left out. Any other model is tools mode.
    boolean analyze = rejoin == null && model != null && model.toLowerCase().contains("deepseek");
    // --answer_tool runs as a workflow of its own: the Unlimited Plan pays for it even in image analyze mode.
    boolean answerPlan = unlimited;
    if (analyze) {
      System.out.println("Image analyze mode (" + model + "): it reads the pictures sent with --file; no other Sogni tools are available with this model");
      if (tools || runTools || unlimited) System.out.println("Note: " + (unlimited ? "--unlimited" : runTools ? "--run_tools" : "--tools") + " is not used in image analyze mode");
      tools = false;
      runTools = false;
      unlimited = false;
    } else if (!models) {
      System.out.println("Tools mode" + (tools || runTools || unlimited || rejoin != null ? "" : " (Sogni's tools are off: tick Offer Sogni tools or Unlimited Plan to use them)"));
    }
    // With Sogni's tools on, pictures, audio and video are uploaded for the tools to work on.
    boolean toolsOn = tools || runTools || unlimited;
    List<Attachment> attached = new ArrayList<Attachment>();
    for (int k = 0; k < files.size(); k++) {
      // (Uploaded for the tools, and for --answer_tool edit / animate, which work on the picture.)
      Attachment a = attachment(new File(files.get(k)), toolsOn || needsPicture(answerTool), copies.get(k));
      if (a == null) return 2;
      attached.add(a);
    }
    Conversation before = null;
    if (earlier != null && earlier.trim().length() > 0) {
      before = conversation(new File(earlier.trim()));
      if (before == null) return 2;
    }
    boolean asked = (prompt != null && prompt.trim().length() > 0) || !attached.isEmpty();
    if (!asked && !models && rejoin == null) {
      System.out.println(before != null
          ? "Failed: give --prompt with the next question to continue " + new File(earlier.trim()).getName()
          : "Failed: give --prompt (the question), --file (a text, MIDI or picture file to send), or both, "
              + "for example --prompt \"Suggest a fill for a rock groove at 120 BPM\"");
      usage();
      return 2;
    }
    // A continued conversation keeps its model and system text unless new ones are given.
    if (before != null && (model == null || model.length() == 0)) model = before.model;
    if (before != null && (system == null || system.trim().length() == 0)) system = before.system;
    String key = SogniApi.findKey(keyFile);
    if (key == null) {
      System.out.println("Failed: no Sogni API key. Choose a key file in File > Drum Midi Settings (Sogni API key file), give --key_file "
          + "with a text file holding SOGNI_API_KEY=<your key>, or set SOGNI_API_KEY. Get the key at https://dashboard.sogni.ai (account menu).");
      return 1;
    }
    SogniApi api = new SogniApi(apiBase, key);
    // A long answer takes a while to write; the reply comes in one piece.
    api.timeoutMs = 180000;
    try {
      if (models) {
        List<String> ids = api.chatModels();
        System.out.println("Chat models (" + ids.size() + "):");
        for (String id : ids) System.out.println("  " + id + (id.equals(SogniApi.CHAT_MODEL) ? "  (default)" : ""));
        if (!asked) {
          System.out.println("Succeeded: listed " + ids.size() + " models");
          return 0;
        }
      }
      // Files for the tools go to Sogni's media storage first; the request then names them.
      List<Map<String, Object>> media = new ArrayList<Map<String, Object>>();
      for (Attachment a : attached) {
        if (a.data == null) continue;
        Map<String, Object> ref = api.uploadMedia(a.kind, a.mime, a.data, media.size() + 1, a.name);
        a.ref = SogniApi.str(ref.get("id"));
        a.url = SogniApi.str(ref.get("url"));
        media.add(ref);
        System.out.println("Uploaded " + a.name + " (" + size(a.data.length) + ") as " + a.ref);
        a.data = null;
      }
      // The model sees pictures inline, as data: URIs (the smaller copy of a big one): Sogni takes no
      // picture URLs for it any more ("Only inline base64-encoded data URIs are supported for image inputs").
      String question = question(prompt, attached);
      List<String[]> turns = new ArrayList<String[]>();
      if (before != null) {
        turns.addAll(before.turns);
        System.out.println("Continuing " + new File(earlier.trim()).getName() + ": " + exchanges(before.turns) + " earlier "
            + (exchanges(before.turns) == 1 ? "exchange" : "exchanges"));
      }
      List<String> sent = new ArrayList<String>();
      sent.add("user");
      sent.add(question);
      for (Attachment a : attached) if (a.image != null) sent.add(a.image);
      turns.add(sent.toArray(new String[0]));
      List<String[]> runTurns = new ArrayList<String[]>(turns);
      String chosen = model == null || model.length() == 0 ? SogniApi.CHAT_MODEL : model;
      if (rejoin == null) {
        System.out.println("Model " + chosen + (thinking ? ", thinking" : ""));
        if (SogniApi.noFilter) System.out.println("Content filter: off (Sogni's Safe Content Filter does not check this run)");
        if (system != null && system.trim().length() > 0) System.out.println("System: " + system.trim());
        StringBuilder shown = new StringBuilder("Prompt: ").append(prompt == null ? "" : prompt.trim());
        for (Attachment a : attached) shown.append(shown.length() > 8 ? " " : "").append("[+ ").append(a.what).append(']');
        System.out.println(shown);
      }
      // --run_tools offers the tools too; the model only proposes calls, which run below as a workflow.
      // --unlimited (an Unlimited Plan: no cost, only fair use limits) lets Sogni run them in the chat.
      boolean offered = toolsOn;
      if (rejoin != null) {
        System.out.println("Sogni tools: Unlimited Plan, the chat run " + rejoin + " started earlier");
      } else if (unlimited) {
        System.out.println("Sogni tools: Unlimited Plan, run in the chat (no cost limit; Sogni's daily and monthly fair use limits apply)");
        if (maxCost > 0) System.out.println("Note: --max_cost is not used with the Unlimited Plan");
      } else if (offered) {
        System.out.println("Sogni tools: offered" + (runTools ? "; proposed calls run as a workflow (paid"
            + (maxCost > 0 ? ", at most " + SogniApi.number(maxCost) + " capacity units" : "") + ")" : "; proposed calls are shown, not run"));
      }
      if (runTools && !unlimited && !media.isEmpty()) {
        System.out.println("Note: uploaded files reach Sogni's tools inside the chat (Unlimited Plan); a proposed call run by --run_tools does not get them");
      }
      Object payload = null;
      String reply;
      List<String[]> calls = new ArrayList<String[]>();
      List<String> started = new ArrayList<String>();
      List<Map<String, Object>> runMedia = new ArrayList<Map<String, Object>>();
      String stopped = null;
      if (unlimited) {
        // A durable chat run: Sogni runs the model and the tools on its side and the run goes on
        // if the connection drops, so a video that takes minutes does not time out the request.
        String runId = rejoin;
        if (runId == null) {
          Map<String, Object> begun = api.startChatRun(SogniApi.chatRunInput(chosen, system, runTurns, (int) maxTokens, thinking, media));
          runId = SogniApi.str(begun.get("runId"));
          if (runId == null) runId = SogniApi.str(begun.get("id"));
          if (runId == null) {
            System.out.println("Failed: Sogni did not say which chat run it started");
            return 1;
          }
        }
        System.out.println("Chat run " + runId + (rejoin == null ? " started" : "") + "; following it (if this stops, --run " + runId + " follows it again)");
        Map<String, Object> run;
        try {
          run = api.waitForRun(runId, 30 * 60 * 1000L, new SogniApi.Log() {
            public void line(String s) {
              System.out.println(s);
            }
          });
        } catch (SogniApi.ApiException ex) {
          throw ex;
        } catch (IOException ex) {
          System.out.println("Failed: " + ex.getMessage() + ". The run goes on at Sogni: --run " + runId + " follows it again and keeps what it made.");
          return 1;
        }
        if (rejoin != null) {
          // The conversation saved is the run's own question and its answer.
          String q = SogniApi.runQuestion(run);
          if (q != null) {
            question = q;
            prompt = q.split("\n\n")[0];
          }
          String m = SogniApi.runModel(run);
          if (m != null) chosen = m;
          System.out.println("Model " + chosen);
          if (SogniApi.noFilter) System.out.println("Content filter: off (Sogni's Safe Content Filter does not check this run)");
          System.out.println("Prompt: " + (prompt == null ? "(not given by Sogni)" : prompt));
        }
        String status = SogniApi.str(run.get("status"));
        reply = SogniApi.runReply(run);
        runMedia = SogniApi.runArtifacts(run);
        if (runMedia.isEmpty()) started = SogniApi.runWorkflows(run);
        if (!"completed".equals(status)) {
          String why = SogniApi.runProblem(run);
          stopped = "the chat run " + runId + " " + ("waiting_for_user".equals(status) ? "is waiting" : status == null ? "stopped" : status.replace('_', ' '))
              + (why != null ? ": " + why : "");
          if (runMedia.isEmpty() && started.isEmpty() && (reply == null || reply.length() == 0)) {
            System.out.println("Failed: " + stopped);
            return 1;
          }
        }
      } else {
        long askedAt = System.currentTimeMillis();
        payload = api.chat(SogniApi.chatInput(chosen, system, turns, (int) maxTokens, thinking, offered ? "creative-tools" : null, false, media));
        // (Where a file's time goes: Sogni's answer, most of it.)
        System.out.println("Sogni answered in " + Math.round((System.currentTimeMillis() - askedAt) / 1000.0) + " s");
        reply = SogniApi.chatReply(payload);
        calls = SogniApi.chatToolCalls(payload);
        started = SogniApi.chatWorkflows(payload);
      }
      if ((reply == null || reply.length() == 0) && calls.isEmpty() && started.isEmpty() && runMedia.isEmpty()) {
        System.out.println("Failed: Sogni sent no reply text" + (thinking ? " (with --thinking the answer can run out of tokens: raise --max_tokens)" : ""));
        return 1;
      }
      if (reply == null) reply = "";
      if (!calls.isEmpty()) {
        // The saved conversation keeps the proposal, so a --continue knows what was suggested.
        StringBuilder proposed = new StringBuilder(reply.length() > 0 ? reply + "\n\n" : "").append(unlimited ? "[Sogni tool calls]" : "[Sogni tool calls proposed]");
        for (String[] c : calls) proposed.append("\n- ").append(c[0]).append(' ').append(c[1]);
        reply = proposed.toString();
      }
      // The saved conversation keeps the question's text; a picture is named in it, not stored.
      turns.set(turns.size() - 1, new String[] {"user", question});
      System.out.println();
      System.out.println(reply);
      System.out.println();
      if (stopped != null) System.out.println("Note: " + stopped);
      String usage = payload == null ? null : SogniApi.chatUsage(payload);
      if (usage != null) System.out.println("Tokens: " + usage);
      turns.add(new String[] {"assistant", reply});
      // An output name is a base: the chat is <name>.txt and results <name>-1.png...; an extension given is dropped.
      String name = out != null ? out.trim().replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + ".txt" : before != null ? continuedName(new File(earlier.trim()).getName(), exchanges(turns)) : replyName(prompt, files.isEmpty() ? null : files.get(0));
      File saved = save(name, transcript(chosen, system, turns));
      if (saved == null) System.out.println("Could not save the reply (it is in the log above)");
      else System.out.println("Wrote " + saved.getName());
      if (savePrompt && saved != null) {
        List<String> names = new ArrayList<String>();
        for (String f : files) names.add(new File(f.trim()).getName());
        File sheet = savePrompt(saved.getName().replaceAll("\\.[^.]*$", ""), chosen, prompt, system, names, saved.getName(), stopped);
        if (sheet == null) System.out.println("Could not save the prompt sheet");
        else System.out.println("Wrote " + sheet.getName() + " (the prompt, with " + saved.getName() + " as its result file)");
      }
      List<String> made = new ArrayList<String>();
      if (saved != null) made.add(saved.getName());
      if (unlimited && !runMedia.isEmpty()) {
        // The chat run made them: keep them beside the conversation.
        List<String> kept = saveMedia(api, runMedia, name.replaceAll("\\.[^.]*$", ""));
        made.addAll(kept);
      } else if (unlimited && !started.isEmpty()) {
        // Sogni ran the tools in the chat: follow what it started and keep the results.
        List<String> results = follow(api, started, name.replaceAll("\\.[^.]*$", ""));
        if (results == null) return 1;
        made.addAll(results);
      } else if (unlimited && !calls.isEmpty()) {
        // The model proposed calls but Sogni started nothing: run them, with no cost limit.
        List<String> results = runCalls(api, calls, name.replaceAll("\\.[^.]*$", ""), true, 0);
        if (results == null) return 1;
        made.addAll(results);
      } else if (!calls.isEmpty() && !runTools) {
        System.out.println("Not run: tick Run tools (--run_tools) to run the proposed " + (calls.size() == 1 ? "call" : "calls")
            + " (paid; --max_cost limits the spend). --continue with this conversation keeps the proposal.");
      } else if (!calls.isEmpty()) {
        String stem = name.replaceAll("\\.[^.]*$", "");
        List<String> results = runCalls(api, calls, stem, confirm, maxCost);
        if (results == null) return 1;
        made.addAll(results);
      } else if (offered) {
        System.out.println("No tool calls: the model answered in text");
      }
      // --answer_tool: the answer itself the prompt of one Sogni tool (a picture, an edit or animation of the picture given, a video, music).
      if (answerTool != null && !answerTool.isEmpty() && calls.isEmpty() && started.isEmpty() && runMedia.isEmpty()) {
        String[] call = answerCall(answerTool, reply, attached);
        if (call == null) {
          System.out.println("Note: --answer_tool " + answerTool + " not run: " + answerProblem(answerTool, reply, attached));
        } else {
          System.out.println("Answer to " + call[0] + " (--answer_tool " + answerTool + ")");
          List<String[]> one = withBatchPrompt(java.util.Collections.singletonList(call));
          String id = api.start(SogniApi.toolsInput("Pulsekit chat answer", one), confirm || answerPlan, answerPlan ? 0 : maxCost, needsPicture(answerTool) ? media : null,
              answerPlan ? "subscription" : null);
          List<String> ids = new ArrayList<String>();
          ids.add(id);
          List<String> results = follow(api, ids, name.replaceAll("\\.[^.]*$", ""));
          if (results == null) return 1;
          made.addAll(results);
        }
      }
      lastMade = made;
      System.out.println(made.isEmpty() ? "Succeeded" : "Succeeded: " + join(made));
    } catch (SogniApi.ApiException ex) {
      boolean picture = false;
      for (Attachment a : attached) if (a.image != null) picture = true;
      String said = String.valueOf(ex.getMessage()).toLowerCase();
      System.out.println("Failed: " + ex.getMessage() + (picture && ex.status == 400 && !said.contains("dimension") && !said.contains("exceeds") && !said.contains("base64") && !said.contains("url")
          ? " (a picture needs a model that sees pictures: try --model deepseek-v4-flash-vision-exp-dspark-1m)" : ""));
      if (unlimited && fairUse(ex)) {
        System.out.println("Sogni's fair use limit is reached, so it does not run the task now. Try again when the daily limit renews"
            + (ex.retryAfter > 0 ? " (Sogni says in about " + wait(ex.retryAfter) + ")" : "") + ".");
      }
      return 1;
    } catch (IOException ex) {
      System.out.println("Failed: " + ex.getMessage());
      return 1;
    }
    return 0;
  }

  /**
   * Stop at usage: why the folder stops (Sogni's fair-use usage, its highest percentage, at `limit` or over, or fast
   * rendering paused), or null to go on (under it, or not read: the file's own run says what is wrong).
   */
  @SuppressWarnings("unchecked")
  static String usageOver(String keyFile, int limit) {
    try {
      String key = SogniApi.findKey(keyFile);
      if (key == null) return null;
      Object reply = new SogniApi(null, key).request("GET", "/v1/subscriptions/usage", null);
      Object data = reply instanceof Map && ((Map<String, Object>) reply).get("data") instanceof Map ? ((Map<String, Object>) reply).get("data") : reply;
      Object fair = data instanceof Map ? ((Map<String, Object>) data).get("fairUse") : null;
      if (fair == null) return null;
      double max = highestPct(fair);
      boolean paused = fair instanceof Map && Boolean.TRUE.equals(((Map<String, Object>) fair).get("fastRenderingPaused"));
      if (max < limit && !paused) return null;
      String pct = max < 0 ? "?" : max == Math.rint(max) ? String.valueOf((long) max) : String.format(java.util.Locale.ROOT, "%.1f", max);
      return "Sogni usage " + pct + "% is " + (max >= limit ? "at or over" : "under") + " the stop limit (" + limit + "%)" + (paused ? ", and fast rendering is paused" : "");
    } catch (Exception ex) {
      System.out.println("Stop at usage: Sogni usage not read (" + ex.getMessage() + "); going on");
      return null;
    }
  }

  /** The highest percentage-like number (keys with pct or percent in them) in Sogni's fair-use part, or -1. */
  @SuppressWarnings("unchecked")
  static double highestPct(Object o) {
    double max = -1;
    if (o instanceof Map) for (Map.Entry<String, Object> e : ((Map<String, Object>) o).entrySet()) {
      String k = e.getKey().toLowerCase(java.util.Locale.ROOT);
      if (e.getValue() instanceof Number && (k.contains("pct") || k.contains("percent"))) max = Math.max(max, ((Number) e.getValue()).doubleValue());
      else max = Math.max(max, highestPct(e.getValue()));
    }
    else if (o instanceof List) for (Object x : (List<Object>) o) max = Math.max(max, highestPct(x));
    return max;
  }

  /** The files the last run() saved (its "Succeeded:" line), for a folder run's summary. */
  static List<String> lastMade = new ArrayList<String>();

  /** Output to both streams (a folder file's run: shown, and kept for why it got no answer). */
  static final class TeeOut extends OutputStream {
    final OutputStream a, b;

    TeeOut(OutputStream a, OutputStream b) {
      this.a = a;
      this.b = b;
    }

    @Override public void write(int c) throws IOException {
      a.write(c);
      b.write(c);
    }

    @Override public void write(byte[] d, int off, int len) throws IOException {
      a.write(d, off, len);
      b.write(d, off, len);
    }

    @Override public void flush() throws IOException {
      a.flush();
      b.flush();
    }
  }

  /** Why a folder file got no answer: its run's Failed line, else its last line. */
  static String whyNot(String said) {
    String last = null;
    for (String raw : said.replace("\r", "").split("\n")) {
      String l = raw.trim();
      if (l.startsWith("Failed") || l.startsWith("Stopped") || l.startsWith("Could not") || l.startsWith("Error")) return l;
      if (!l.isEmpty() && !l.startsWith("SogniChat ") && !l.startsWith("Tools mode")) last = l;
    }
    return last == null ? "nothing said" : last;
  }

  /** The model named in an answer file's conversation (nothing was asked). */
  static final String ANSWER_FILE_MODEL = "none (answer file, not sent to Sogni)";

  /**
   * An input folder's text file (.txt, .md): a Sogni answer already, processed as it is: a saved SogniChat conversation's last
   * reply, else its whole text. Null: not a text file (asked about as before), or empty.
   */
  static String answerText(File f) {
    String n = f.getName().toLowerCase(java.util.Locale.ROOT);
    if (!(n.endsWith(".txt") || n.endsWith(".md")) || !f.isFile() || f.length() > 2000000) return null;
    String t;
    try {
      t = new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).replace("\r", "");
    } catch (IOException ex) {
      return null;
    }
    if (t.startsWith(HEAD) && t.contains(SOGNI)) {
      String last = t.substring(t.lastIndexOf(SOGNI) + SOGNI.length()).trim();
      return last.isEmpty() ? null : last;
    }
    // Any other text file in an input folder is a Sogni answer already: processed, never sent again.
    return t.trim().isEmpty() ? null : t.trim();
  }

  /** The files SogniChat reads in a folder (--input_dir): as Pulsekit's ChatFolder.KINDS. */
  static final List<String> FOLDER_KINDS = java.util.Arrays.asList("txt", "md", "csv", "json", "log", "prompt", "mid", "midi", "png", "jpg", "jpeg", "webp",
      "gif", "mp3", "wav", "flac", "m4a", "mp4", "mov", "webm");

  /**
   * --input_dir: the same question about each of the folder's files (by name, at most --max_files,
   * 20 when not given), one after another, each its own chat saved as <output name>-<file>.txt (%f in
   * the output name: the file's name there), else <file>.txt. Pulsekit lists the folder before the run
   * and gives each file as --dir_file (with --seen_copy for a big JPEG); on its own SogniChat lists it.
   */
  /**
   * A picked folder's address as a path people read: content://...tree/raw%3A%2Fstorage%2Femulated%2F0%2FDownload%2FTestit
   * gives /storage/emulated/0/Download/Testit, primary:Download/Testit gives /storage/emulated/0/Download/Testit; a path as
   * it is; null when none is given.
   */
  static String folderLabel(String key) {
    if (key == null || key.trim().isEmpty()) return null;
    String k = key.trim();
    if (!k.startsWith("content:")) return k;
    try {
      String d = java.net.URLDecoder.decode(k, "UTF-8");
      int tree = d.indexOf("/tree/");
      String id = tree >= 0 ? d.substring(tree + 6) : d.substring(d.lastIndexOf('/') + 1);
      int doc = id.indexOf("/document/");
      if (doc >= 0) id = id.substring(0, doc);
      if (id.startsWith("raw:")) return id.substring(4);
      if (id.startsWith("primary:")) return "/storage/emulated/0/" + id.substring(8);
      int colon = id.indexOf(':');
      return colon >= 0 ? id.substring(0, colon) + " " + id.substring(colon + 1) : id;
    } catch (Exception ex) {
      return k;
    }
  }

  static int runFolder(String[] args) throws Exception {
    System.out.println(VERSION);
    String doneKey = null;
    String dir = null;
    int max = 20;
    List<String[]> items = new ArrayList<String[]>();
    List<String> rest = new ArrayList<String>();
    boolean listed = false;
    // Stop at usage (0: not read), and the key file to read it with.
    int stopAt = 0;
    String keyFile = null;
    for (int i = 0; i < args.length; i++) {
      String a = args[i];
      if (a.equals("--input_dir") && i + 1 < args.length) dir = args[++i].trim();
      else if (a.equals("--max_files") && i + 1 < args.length) {
        double n = number(a, args[++i]);
        if (Double.isNaN(n) || n < 1) {
          System.out.println("Failed: --max_files is 1 or more");
          return 2;
        }
        max = (int) n;
      } else if (a.equals("--dir_file") && i + 1 < args.length) {
        String f = args[++i];
        String copy = null;
        if (i + 2 < args.length && args[i + 1].equals("--seen_copy")) {
          copy = args[i + 2];
          i += 2;
        }
        items.add(new String[] {f, copy});
      } else if (a.equals("--listed") || a.equals("--skip_done") || a.equals("--subfolders")) {
        // Pulsekit listed the folder (--dir_file), with Skip already processed leaving out the files answered before.
        if (a.equals("--listed")) listed = true;
      } else if (a.equals("--done_key") && i + 1 < args.length) {
        doneKey = args[++i];
      } else if (a.equals("--stop_at_usage") && i + 1 < args.length) {
        String v = args[++i].trim();
        stopAt = v.matches("\\d+") ? Integer.parseInt(v) : 0;
      } else if (a.equals("--require_section") && i + 1 < args.length) {
        requireSection = args[++i].trim();
      } else if (a.equals("--section_retries") && i + 1 < args.length) {
        String v = args[++i].trim();
        sectionRetries = v.matches("\\d+") ? Math.min(5, Integer.parseInt(v)) : 2;
      } else {
        rest.add(a);
        if (a.equals("--key_file") && i + 1 < args.length) keyFile = args[i + 1];
      }
    }
    // The folder as picked (Pulsekit copies a picked folder before the run: its copy's name says nothing).
    String picked = folderLabel(doneKey);
    String where = picked != null ? picked : dir == null || dir.isEmpty() ? "the files given" : new File(dir).getName();
    if (items.isEmpty() && listed) {
      System.out.println("Nothing new in " + where + ": every file in it was answered before (Skip already processed)");
      System.out.println("Succeeded");
      return 0;
    }
    if (items.isEmpty()) {
      File d = dir == null || dir.isEmpty() ? null : new File(dir);
      if (d == null || !d.isDirectory()) {
        System.out.println("Failed: --input_dir needs a folder" + (d == null ? "" : " (" + dir + " is not one)"));
        return 2;
      }
      List<File> all = new ArrayList<File>();
      File[] got = d.listFiles();
      if (got != null) for (File f : got) {
        String n = f.getName();
        int dot = n.lastIndexOf('.');
        if (f.isFile() && dot > 0 && !n.startsWith(".") && FOLDER_KINDS.contains(n.substring(dot + 1).toLowerCase(java.util.Locale.ROOT))) {
          // (An empty file: nothing to ask about.)
          if (f.length() == 0) System.out.println("Note: " + n + " is empty (0 bytes), left out");
          else all.add(f);
        }
      }
      java.util.Collections.sort(all, new java.util.Comparator<File>() {
        public int compare(File x, File y) {
          int c = x.getName().compareToIgnoreCase(y.getName());
          return c != 0 ? c : x.getName().compareTo(y.getName());
        }
      });
      if (all.size() > max) System.out.println("Note: " + all.size() + " files in " + where + "; the first " + max + " by name are asked about (--max_files)");
      for (int i = 0; i < all.size() && i < max; i++) items.add(new String[] {all.get(i).getPath(), null});
    }
    if (items.isEmpty()) {
      System.out.println("Failed: no file SogniChat reads in " + where + " (text, MIDI, pictures, audio, video)");
      return 1;
    }
    System.out.println("Folder " + where + ": " + items.size() + " file" + (items.size() == 1 ? "" : "s") + ", the same question about each, one after another");
    List<String> made = new ArrayList<String>();
    List<String> failed = new ArrayList<String>();
    if (stopAt > 0) System.out.println("Stop at usage: Sogni's fair-use usage read before each file; at " + stopAt + "% or over the folder stops");
    boolean usageStopped = false;
    for (int k = 0; k < items.size(); k++) {
      // Stop at usage: Sogni's fair-use usage read before each file; at the limit or over, the rest left (the answers so far kept).
      if (stopAt > 0 && answerText(new File(items.get(k)[0].trim())) == null) {
        String over = usageOver(keyFile, stopAt);
        if (over != null) {
          System.out.println();
          System.out.println("Stopped: " + over + "; " + (items.size() - k) + " of " + items.size() + " files not asked about");
          usageStopped = true;
          break;
        }
      }
      File f = new File(items.get(k)[0].trim());
      String stem = f.getName().replaceAll("\\.[A-Za-z0-9]{1,5}$", "").replaceAll("[\\\\/:*?\"<>|]", "_");
      List<String> one = new ArrayList<String>(rest);
      one.add("--file");
      one.add(f.getPath());
      if (items.get(k)[1] != null) {
        one.add("--seen_copy");
        one.add(items.get(k)[1]);
      }
      one.add("--name_for");
      one.add(stem);
      System.out.println();
      System.out.println("=== File " + (k + 1) + " of " + items.size() + ": " + f.getName() + " ===");
      lastMade = new ArrayList<String>();
      long fileStart = System.currentTimeMillis();
      java.io.PrintStream was = System.out;
      ByteArrayOutputStream said = new ByteArrayOutputStream();
      // (What the file's run printed is also kept, for why it got no answer.)
      System.setOut(new java.io.PrintStream(new TeeOut(was, said), true, "UTF-8"));
      int code;
      try {
        code = run(one.toArray(new String[0]));
        // --require_section (Pulsekit's): an answer without that section (Sogni is not always consistent) asked again, the
        // incomplete one deleted; after the last try the answer is kept as it is.
        for (int tryNo = 2; code == 0 && requireSection != null && !requireSection.isEmpty() && tryNo <= sectionRetries + 1 && !lastMade.isEmpty()
            && !hasSection(lastMade, requireSection); tryNo++) {
          System.out.println("No **" + requireSection + "** section in the answer: asking again (try " + tryNo + " of " + (sectionRetries + 1) + ")");
          for (String m : lastMade) inWork(m).delete();
          lastMade = new ArrayList<String>();
          code = run(one.toArray(new String[0]));
        }
        if (code == 0 && requireSection != null && !requireSection.isEmpty() && !lastMade.isEmpty() && !hasSection(lastMade, requireSection))
          System.out.println("Still no **" + requireSection + "** section after " + (sectionRetries + 1) + " tries: the answer kept as it is");
      } finally {
        System.out.flush();
        System.setOut(was);
      }
      System.out.println("File " + (k + 1) + " done in " + Math.round((System.currentTimeMillis() - fileStart) / 1000.0) + " s");
      // (The model list once: asking Sogni for it again for each file only took time.)
      rest.remove("--models");
      if (code == 0 && !lastMade.isEmpty()) made.addAll(lastMade);
      else failed.add(f.getName() + " (" + whyNot(new String(said.toByteArray(), StandardCharsets.UTF_8)) + ")");
    }
    System.out.println();
    System.out.println("Folder " + (usageStopped ? "stopped at the usage limit" : "done") + ": " + made.size() + " of " + items.size() + " answered" + (failed.isEmpty() ? "" : "; not answered: " + join(failed)));
    if (made.isEmpty()) {
      System.out.println("Failed: none of the " + items.size() + " files was answered");
      return 1;
    }
    System.out.println("Succeeded: " + join(made));
    return 0;
  }

  /** --require_section and --section_retries (an input folder's): the section each answer needs, and how many times it is asked again. */
  static String requireSection;
  static int sectionRetries = 2;

  /** Whether the answer written (its last reply) has a **name** section with something in it. */
  static boolean hasSection(List<String> made, String name) {
    for (String m : made) {
      String t = answerText(inWork(m));
      if (t == null) continue;
      java.util.regex.Matcher h = java.util.regex.Pattern.compile("(?im)^[ \\t#>*-]*\\*\\*[ \\t]*" + java.util.regex.Pattern.quote(name) + "[ \\t]*:?[ \\t]*\\*\\*[ \\t]*:?(.*)$").matcher(t);
      while (h.find()) {
        // (Up to the next section's heading: an empty one followed by **Action:** is no section.)
        String after = t.substring(h.end());
        java.util.regex.Matcher next = java.util.regex.Pattern.compile("(?m)^[ \\t#>-]*\\*\\*[^*\\n]{1,40}\\*\\*").matcher(after);
        String rest = h.group(1) + (next.find() ? after.substring(0, next.start()) : after);
        if (rest.replaceAll("[^\\p{L}]", "").length() >= 3) return true;
      }
    }
    return false;
  }

  static void usage() {
    System.out.println("Usage: java SogniChat [output_name] [--prompt text] [--file notes.txt|song.mid|picture.jpg] [--file2 picture.png] [--continue chat.txt] [--system text] [--model id] "
        + "[--max_tokens N] [--thinking] [--models] [--tools] [--run_tools] [--unlimited] [--filter_on] [--run run_id] [--max_cost N] [--variations N] [--confirm_cost] [--saveprompt] [--key_file credentials.txt] [--input_dir folder] [--max_files N] [--skip_done] [--subfolders] [--output_dir folder] [--send_program name] [--send_group name] [--auto_render] [--silent_auto] [--stop_at_usage 95] [--batch_prompt text] [--answer_tool image|edit|animate|video|music]");
  }

  /**
   * Runs the model's tool calls as one Sogni workflow (a step each), follows it, and saves what it
   * made as <stem>-1.png, <stem>-2.mp3...: the file names, or null after saying why it failed.
   * Steps run side by side; a call that needs another's result is not linked to it.
   */
  /** --answer_tool: image, edit, animate, video or music (null: none). */
  static String answerTool;

  static final List<String> ANSWER_TOOLS = java.util.Arrays.asList("image", "edit", "animate", "video", "music");

  /** Edit and animate work on the picture given with --file (the first one). */
  static boolean needsPicture(String tool) {
    return "edit".equals(tool) || "animate".equals(tool);
  }

  /** Why --answer_tool cannot run with this answer and these files. */
  static String answerProblem(String tool, String reply, List<Attachment> attached) {
    if (!ANSWER_TOOLS.contains(tool)) return "it is image, edit, animate, video or music";
    if (reply == null || reply.trim().isEmpty()) return "the answer is empty";
    return "edit and animate need a picture given with --file";
  }

  /** The tool call ({name, arguments JSON}) that makes `tool`'s result from the answer, or null when it cannot. */
  static String[] answerCall(String tool, String answer, List<Attachment> attached) {
    if (!ANSWER_TOOLS.contains(tool) || answer == null || answer.trim().isEmpty()) return null;
    boolean picture = false;
    for (Attachment a : attached) if ("image".equals(a.kind) && a.ref != null) picture = true;
    if (needsPicture(tool) && !picture) return null;
    Map<String, Object> args = new LinkedHashMap<String, Object>();
    args.put("prompt", answer.trim());
    String name;
    if (tool.equals("image")) {
      name = "generate_image";
    } else if (tool.equals("edit")) {
      name = "edit_image";
      args.put("model", "krea-identity-edit");
      args.put("sourceImageIndex", Integer.valueOf(-1));
    } else if (tool.equals("animate")) {
      name = "animate_photo";
      args.put("videoModel", "minimax-h3-fasth3-i2v-turbo");
      args.put("sourceImageIndex", Integer.valueOf(-1));
      args.put("frameRole", "start");
    } else if (tool.equals("video")) {
      name = "generate_video";
      args.put("videoModel", "minimax-h3-fasth3-t2v-turbo");
    } else {
      name = "generate_music";
    }
    if (SogniApi.variations > 1) args.put("numberOfVariations", Integer.valueOf(SogniApi.variations));
    return new String[] {name, SogniApi.toJson(args)};
  }

  /** --batch_prompt (Pulsekit's Batch prompt): added after the prompt of each Sogni tool call the model makes (its pictures, videos, music). */
  static String batchPrompt;

  /** The tool calls with the batch prompt after each one's prompt (as they are without one). */
  @SuppressWarnings("unchecked")
  static List<String[]> withBatchPrompt(List<String[]> calls) {
    if (batchPrompt == null || batchPrompt.isEmpty()) return calls;
    List<String[]> out = new ArrayList<String[]>();
    for (String[] c : calls) {
      try {
        Object args = SogniApi.parseJson(c[1]);
        if (args instanceof Map && ((Map<String, Object>) args).get("prompt") instanceof String) {
          Map<String, Object> m = (Map<String, Object>) args;
          String p = ((String) m.get("prompt")).trim();
          if (!p.toLowerCase().endsWith(batchPrompt.toLowerCase())) m.put("prompt", p.isEmpty() ? batchPrompt : p + (p.matches(".*[.,;:!?]$") ? " " : ", ") + batchPrompt);
          out.add(new String[] {c[0], SogniApi.toJson(m)});
          continue;
        }
      } catch (Exception ignored) {
        // as it is
      }
      out.add(c);
    }
    System.out.println("Batch prompt added to the tools' prompts: " + batchPrompt);
    return out;
  }

  static List<String> runCalls(SogniApi api, List<String[]> calls, String stem, boolean confirm, double maxCost) throws IOException {
    calls = withBatchPrompt(calls);
    String id = api.start(SogniApi.toolsInput("Pulsekit chat", calls), confirm, maxCost);
    List<String> ids = new ArrayList<String>();
    ids.add(id);
    return follow(api, ids, stem);
  }

  /**
   * Follows these workflows to their end and saves every picture, audio and video they made as
   * <stem>-1.png, <stem>-2.mp3...: the file names, or null after saying why nothing was made.
   */
  static List<String> follow(SogniApi api, List<String> ids, String stem) throws IOException {
    List<Map<String, Object>> media = new ArrayList<Map<String, Object>>();
    List<String> notes = new ArrayList<String>();
    for (String id : ids) {
      System.out.println("Workflow: " + id);
      Map<String, Object> wf = api.waitFor(id, 20 * 60 * 1000L, new SogniApi.Log() {
        public void line(String s) {
          System.out.println(s);
        }
      });
      List<Map<String, Object>> found = SogniApi.mediaArtifacts(wf);
      media.addAll(found);
      String status = SogniApi.str(wf.get("status"));
      if (found.isEmpty()) {
        String why = SogniApi.problem(wf);
        notes.add(id + ": " + (why != null ? why : "status " + status));
      } else if (!"completed".equals(status)) {
        System.out.println("Note: workflow " + id + " " + status);
      }
    }
    if (media.isEmpty()) {
      System.out.println("Failed: no picture, audio or video was made (" + join(notes) + ")");
      return null;
    }
    for (String n : notes) System.out.println("Note: " + n);
    return saveMedia(api, media, stem);
  }

  /** Downloads each result and saves it as <stem>-1.png, <stem>-2.mp4...; returns the names saved. */
  static List<String> saveMedia(SogniApi api, List<Map<String, Object>> media, String stem) throws IOException {
    List<String> names = new ArrayList<String>();
    for (int i = 0; i < media.size(); i++) {
      String url = SogniApi.str(media.get(i).get("url"));
      String ext = SogniApi.mediaExtension(url, SogniApi.mimeOf(media.get(i)), ".bin");
      byte[] data = api.download(url);
      File file = saveData(stem + "-" + (i + 1) + ext, data);
      if (file == null) {
        System.out.println("Could not save " + stem + "-" + (i + 1) + ext);
        continue;
      }
      System.out.println("Wrote " + file.getName() + " (" + (data.length / 1024) + " KB)");
      names.add(file.getName());
    }
    return names;
  }

  /** A refusal for Sogni's fair use limits: a rate limit (429), or a message about a daily or monthly limit. */
  static boolean fairUse(SogniApi.ApiException ex) {
    String m = ex.getMessage() == null ? "" : ex.getMessage().toLowerCase();
    // (Sogni's own capacity full, "100 active workflows": busy, not the fair use limit.)
    if (SogniApi.capacityFull(ex)) return false;
    return ex.status == 429 || m.contains("fair use") || m.contains("daily limit") || m.contains("monthly limit") || m.contains("quota");
  }

  /** "3 h 20 min", "12 min" or "45 s" for a wait in seconds. */
  static String wait(int seconds) {
    if (seconds >= 3600) return (seconds / 3600) + " h " + ((seconds % 3600) / 60) + " min";
    if (seconds >= 60) return (seconds / 60) + " min";
    return seconds + " s";
  }

  /** "a, b, c". */
  static String join(List<String> names) {
    StringBuilder sb = new StringBuilder();
    for (String n : names) sb.append(sb.length() > 0 ? ", " : "").append(n);
    return sb.toString();
  }

  /** A --file as it is sent: text (a text file, or a MIDI file read out), a picture, audio or video. */
  static final class Attachment {
    String name;
    /** "text", "image", "audio" or "video". */
    String kind = "text";
    /** The text sent after the prompt, or null for a picture, audio or video. */
    String text;
    /** A picture as a data: URI the model sees, or null. */
    String image;
    /** The file's MIME type, and its bytes until it is uploaded for Sogni's tools (null when it is not). */
    String mime;
    byte[] data;
    /** Its media reference once uploaded (media_ref_1...), and the uploaded file's URL; null when not uploaded. */
    String ref;
    String url;
    /** The picture the model sees (the file, or a smaller copy: shrunk), sent inline. */
    byte[] seen;
    String seenMime;
    boolean shrunk;
    /** For the log: "notes.txt, 34 characters". */
    String what;
  }

  /**
   * What is sent as text: the prompt, then each file under its name. A picture, audio or video is
   * named (the picture also goes with the message); uploaded ones are listed by their media
   * reference, as Sogni's own CLI lists them, so the tools can be pointed at them.
   */
  static String question(String prompt, List<Attachment> attached) {
    StringBuilder sb = new StringBuilder(prompt == null ? "" : prompt.trim());
    StringBuilder refs = new StringBuilder();
    for (Attachment a : attached) {
      if (sb.length() > 0) sb.append("\n\n");
      if ("text".equals(a.kind)) {
        sb.append("File ").append(a.name).append(":\n").append(a.text);
        continue;
      }
      String what = "image".equals(a.kind) ? "Picture" : "audio".equals(a.kind) ? "Audio" : "Video";
      sb.append(what).append(' ').append(a.name).append(" is attached").append(a.ref != null ? " as " + a.ref : "").append('.');
      if (a.ref != null) {
        String flag = "audio".equals(a.kind) ? "--ref-audio" : "video".equals(a.kind) ? "--ref-video" : "-c/--context";
        refs.append("\n- ").append(a.ref).append(' ').append(a.kind).append(" (").append(flag).append("): ").append(a.name);
      }
    }
    if (refs.length() > 0) sb.append("\n\nAPI media references:").append(refs);
    return sb.toString();
  }

  /** "820 KB" or "3.4 MB". */
  static String size(long bytes) {
    if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
    return beats(bytes / (1024.0 * 1024.0)) + " MB";
  }

  /** A --file read by its contents: MIDI (MThd), a PNG or JPEG picture, or text. Null after saying why. */
  static Attachment attachment(File f, boolean tools, String copy) {
    byte[] data = readBytes(f, "--file");
    if (data == null) return null;
    Attachment a = new Attachment();
    a.name = f.getName();
    if (data.length >= 4 && data[0] == 'M' && data[1] == 'T' && data[2] == 'h' && data[3] == 'd') {
      a.text = midiText(f.getName(), data);
      if (a.text == null) return null;
      if (a.text.length() > FILE_MAX) {
        int cut = a.text.lastIndexOf('\n', FILE_MAX);
        a.text = a.text.substring(0, cut > 0 ? cut : FILE_MAX) + "\n(the rest of the song is left out: too long to send)";
        System.out.println("Note: " + f.getName() + " is long; its first part is sent");
      }
      a.what = f.getName() + " as text, " + a.text.length() + " characters";
      return a;
    }
    String[] media = mediaType(data);
    if (media != null) {
      a.kind = media[0];
      a.mime = media[1];
      boolean seen = "image/png".equals(a.mime) || "image/jpeg".equals(a.mime);
      byte[] inline = seen && data.length <= IMAGE_MAX ? data : null;
      String inlineMime = a.mime;
      int[] px = seen ? pixelSize(data) : null;
      byte[] given = copy == null ? null : readBytes(new File(copy), "--seen_copy");
      int[] givenPx = given == null ? null : pixelSize(given);
      if (seen && givenPx != null && Math.max(givenPx[0], givenPx[1]) <= INLINE_SIDE && given.length <= IMAGE_MAX) {
        // A smaller copy made before the run (Pulsekit makes one of a big JPEG): the model sees it.
        inline = given;
        inlineMime = pictureType(given);
        if (px != null) {
          System.out.println("Note: " + f.getName() + " is " + px[0] + "x" + px[1] + " pixels; the chat model sees a " + givenPx[0] + "x" + givenPx[1]
              + " copy (Sogni shows it pictures of up to " + INLINE_SIDE + " px on the longest side)" + (tools ? "; the tools get the full picture" : ""));
        }
      } else if (inline != null && px != null && Math.max(px[0], px[1]) > INLINE_SIDE) {
        // Sogni shows the chat model pictures of up to 1024 px on the longest side: a PNG is sent as
        // a smaller copy; the tools still get the whole file.
        inline = "image/png".equals(a.mime) ? smallerPng(data, INLINE_SIDE) : null;
        int[] small = inline == null ? null : pixelSize(inline);
        String big = f.getName() + " is " + px[0] + "x" + px[1] + " pixels";
        if (small != null) {
          System.out.println("Note: " + big + "; the chat model sees a " + small[0] + "x" + small[1] + " copy (Sogni shows it pictures of up to "
              + INLINE_SIDE + " px on the longest side)" + (tools ? "; the tools get the full picture" : ""));
        } else if (tools) {
          System.out.println("Note: " + big + ", more than the " + INLINE_SIDE + " px on the longest side Sogni shows the chat model,"
              + " so only the tools get it (uploaded at full size)");
        } else {
          System.out.println("Failed: " + big + "; Sogni shows the chat model pictures of up to " + INLINE_SIDE + " px on the longest side."
              + ("image/jpeg".equals(a.mime) ? " Pulsekit makes a smaller copy of a big JPEG before the run, but none was given (a Note above says why, when Pulsekit tried)."
                  + " Save it smaller or as a PNG (SogniChat sends a smaller copy of a PNG)" : " Save it smaller")
              + ", or, with a model that takes Sogni's tools, tick Offer Sogni tools, Run proposed tool calls or Unlimited Plan, and the file is uploaded for the tools at full size.");
          return null;
        }
      }
      if (!tools && inline == null) {
        System.out.println("Failed: " + f.getName() + " is " + ("image".equals(a.kind) ? "a picture the chat model cannot see (send a PNG or JPEG of up to "
            + (IMAGE_MAX / (1024 * 1024)) + " MB)" : a.kind + ", which the chat model cannot " + ("audio".equals(a.kind) ? "hear" : "watch"))
            + ". Sogni's tools can use it: tick Offer Sogni tools, Run proposed tool calls or Unlimited Plan, and the file is uploaded for them.");
        return null;
      }
      if (data.length > UPLOAD_MAX) {
        System.out.println("Failed: " + f.getName() + " is " + size(data.length) + "; Sogni takes files of up to " + size(UPLOAD_MAX));
        return null;
      }
      // The model sees a PNG or JPEG picture; with the tools on, every file is also uploaded for them.
      if (inline != null) {
        a.image = "data:" + inlineMime + ";base64," + base64(inline);
        a.seen = inline;
        a.seenMime = inlineMime;
        a.shrunk = inline != data;
      }
      if (tools) a.data = data;
      a.what = ("image".equals(a.kind) ? "picture " : a.kind + " ") + f.getName() + ", " + size(data.length);
      return a;
    }
    a.text = fileText(f);
    if (a.text == null) return null;
    a.what = f.getName() + ", " + a.text.length() + " characters";
    return a;
  }

  /**
   * {kind, MIME type} from a file's first bytes, for what Sogni's tools take: PNG, JPEG, WebP or GIF
   * pictures, MP3, WAV, FLAC or M4A audio, MP4, MOV or WebM video. Null for anything else.
   */
  static String[] mediaType(byte[] d) {
    String picture = pictureType(d);
    if (picture != null) return new String[] {"image", picture};
    if (starts(d, 0, "RIFF") && starts(d, 8, "WEBP")) return new String[] {"image", "image/webp"};
    if (starts(d, 0, "GIF8")) return new String[] {"image", "image/gif"};
    if (starts(d, 0, "RIFF") && starts(d, 8, "WAVE")) return new String[] {"audio", "audio/wav"};
    if (starts(d, 0, "fLaC")) return new String[] {"audio", "audio/flac"};
    if (starts(d, 0, "ID3") || (d.length >= 2 && (d[0] & 0xff) == 0xff && (d[1] & 0xe0) == 0xe0)) return new String[] {"audio", "audio/mpeg"};
    if (starts(d, 4, "ftyp")) {
      String brand = d.length >= 12 ? new String(d, 8, 4, StandardCharsets.ISO_8859_1) : "";
      if (brand.startsWith("M4A") || brand.startsWith("M4B")) return new String[] {"audio", "audio/mp4"};
      if (brand.startsWith("qt")) return new String[] {"video", "video/quicktime"};
      return new String[] {"video", "video/mp4"};
    }
    if (d.length >= 4 && (d[0] & 0xff) == 0x1a && (d[1] & 0xff) == 0x45 && (d[2] & 0xff) == 0xdf && (d[3] & 0xff) == 0xa3) return new String[] {"video", "video/webm"};
    return null;
  }

  static boolean starts(byte[] d, int at, String text) {
    if (d.length < at + text.length()) return false;
    for (int i = 0; i < text.length(); i++) if (d[at + i] != (byte) text.charAt(i)) return false;
    return true;
  }

  /** "image/png" or "image/jpeg" from the file's first bytes, else null. */
  static String pictureType(byte[] d) {
    if (d.length >= 8 && (d[0] & 0xff) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "image/png";
    if (d.length >= 3 && (d[0] & 0xff) == 0xff && (d[1] & 0xff) == 0xd8 && (d[2] & 0xff) == 0xff) return "image/jpeg";
    return null;
  }

  /** {width, height} of a PNG (its IHDR) or a JPEG (its SOF marker), or null when unread. */
  static int[] pixelSize(byte[] d) {
    String type = pictureType(d);
    if ("image/png".equals(type)) return d.length >= 24 && starts(d, 12, "IHDR") ? new int[] {bigInt(d, 16), bigInt(d, 20)} : null;
    if (!"image/jpeg".equals(type)) return null;
    int i = 2;
    while (i + 9 < d.length) {
      if ((d[i] & 0xff) != 0xff) return null;
      int m = d[i + 1] & 0xff;
      if (m == 0xff) {
        i++;
        continue;
      }
      if (m == 0x01 || (m >= 0xd0 && m <= 0xd8)) {
        i += 2;
        continue;
      }
      if (m >= 0xc0 && m <= 0xcf && m != 0xc4 && m != 0xc8 && m != 0xcc) {
        return new int[] {((d[i + 7] & 0xff) << 8) | (d[i + 8] & 0xff), ((d[i + 5] & 0xff) << 8) | (d[i + 6] & 0xff)};
      }
      i += 2 + (((d[i + 2] & 0xff) << 8) | (d[i + 3] & 0xff));
    }
    return null;
  }

  static int bigInt(byte[] d, int at) {
    return ((d[at] & 0xff) << 24) | ((d[at + 1] & 0xff) << 16) | ((d[at + 2] & 0xff) << 8) | (d[at + 3] & 0xff);
  }

  /**
   * A PNG at most `side` pixels on its longest side, made by averaging the pixels (no java.awt or
   * javax.imageio on Android). Reads 8- and 16-bit grey, RGB, palette, grey+alpha and RGBA PNGs
   * that are not interlaced; null for others or a damaged file.
   */
  static byte[] smallerPng(byte[] d, int side) {
    try {
      int w = 0, h = 0, depth = 0, type = -1;
      byte[] palette = null, alpha = null;
      ByteArrayOutputStream idat = new ByteArrayOutputStream();
      for (int i = 8; i + 8 <= d.length; ) {
        int len = bigInt(d, i), at = i + 8;
        if (len < 0 || at + len > d.length) return null;
        String kind = new String(d, i + 4, 4, StandardCharsets.ISO_8859_1);
        if (kind.equals("IHDR")) {
          w = bigInt(d, at);
          h = bigInt(d, at + 4);
          depth = d[at + 8] & 0xff;
          type = d[at + 9] & 0xff;
          if (d[at + 12] != 0) return null;
        } else if (kind.equals("PLTE")) {
          palette = java.util.Arrays.copyOfRange(d, at, at + len);
        } else if (kind.equals("tRNS")) {
          alpha = java.util.Arrays.copyOfRange(d, at, at + len);
        } else if (kind.equals("IDAT")) {
          idat.write(d, at, len);
        } else if (kind.equals("IEND")) {
          break;
        }
        i = at + len + 4;
      }
      int channels = type == 0 || type == 3 ? 1 : type == 2 ? 3 : type == 4 ? 2 : type == 6 ? 4 : 0;
      if (w <= 0 || h <= 0 || channels == 0 || (depth != 8 && depth != 16) || (type == 3 && (palette == null || depth != 8))) return null;
      int longest = Math.max(w, h);
      if (longest <= side) return d;
      int nw = Math.max(1, (int) ((long) w * side / longest)), nh = Math.max(1, (int) ((long) h * side / longest));
      boolean keepAlpha = type == 4 || type == 6 || (type == 3 && alpha != null);
      int step = depth / 8, bpp = channels * step;
      InputStream in = new java.util.zip.InflaterInputStream(new java.io.ByteArrayInputStream(idat.toByteArray()));
      byte[] row = new byte[w * bpp], prev = new byte[w * bpp];
      long[] sum = new long[nw * 4];
      int[] count = new int[nw];
      ByteArrayOutputStream raw = new ByteArrayOutputStream();
      int done = 0;
      for (int y = 0; y < h; y++) {
        int filter = in.read();
        if (filter < 0) return null;
        for (int got = 0; got < row.length; ) {
          int n = in.read(row, got, row.length - got);
          if (n < 0) return null;
          got += n;
        }
        unfilter(filter, row, prev, bpp);
        int oy = (int) ((long) y * nh / h);
        for (; done < oy; done++) shrunkRow(raw, sum, count, keepAlpha);
        for (int x = 0; x < w; x++) {
          int p = x * bpp, r, g, b, a = 255;
          if (type == 3) {
            int idx = row[p] & 0xff;
            if (idx * 3 + 2 >= palette.length) return null;
            r = palette[idx * 3] & 0xff;
            g = palette[idx * 3 + 1] & 0xff;
            b = palette[idx * 3 + 2] & 0xff;
            if (alpha != null && idx < alpha.length) a = alpha[idx] & 0xff;
          } else if (type == 0 || type == 4) {
            r = g = b = row[p] & 0xff;
            if (type == 4) a = row[p + step] & 0xff;
          } else {
            r = row[p] & 0xff;
            g = row[p + step] & 0xff;
            b = row[p + 2 * step] & 0xff;
            if (type == 6) a = row[p + 3 * step] & 0xff;
          }
          int ox = (int) ((long) x * nw / w);
          sum[ox * 4] += r;
          sum[ox * 4 + 1] += g;
          sum[ox * 4 + 2] += b;
          sum[ox * 4 + 3] += a;
          count[ox]++;
        }
        byte[] t = prev;
        prev = row;
        row = t;
      }
      for (; done < nh; done++) shrunkRow(raw, sum, count, keepAlpha);
      ByteArrayOutputStream png = new ByteArrayOutputStream();
      png.write(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'});
      byte[] head = new byte[13];
      putInt(head, 0, nw);
      putInt(head, 4, nh);
      head[8] = 8;
      head[9] = (byte) (keepAlpha ? 6 : 2);
      pngChunk(png, "IHDR", head);
      ByteArrayOutputStream packed = new ByteArrayOutputStream();
      java.util.zip.Deflater deflater = new java.util.zip.Deflater(9);
      java.util.zip.DeflaterOutputStream z = new java.util.zip.DeflaterOutputStream(packed, deflater);
      z.write(raw.toByteArray());
      z.close();
      deflater.end();
      pngChunk(png, "IDAT", packed.toByteArray());
      pngChunk(png, "IEND", new byte[0]);
      return png.toByteArray();
    } catch (Exception ex) {
      return null;
    }
  }

  /** Undoes a PNG row's filter in place; `prev` is the row above, already undone. */
  static void unfilter(int filter, byte[] row, byte[] prev, int bpp) throws IOException {
    if (filter == 0) return;
    for (int i = 0; i < row.length; i++) {
      int a = i >= bpp ? row[i - bpp] & 0xff : 0, b = prev[i] & 0xff, c = i >= bpp ? prev[i - bpp] & 0xff : 0, add;
      if (filter == 1) add = a;
      else if (filter == 2) add = b;
      else if (filter == 3) add = (a + b) / 2;
      else if (filter == 4) {
        int p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
        add = pa <= pb && pa <= pc ? a : pb <= pc ? b : c;
      } else throw new IOException("bad PNG filter " + filter);
      row[i] = (byte) (row[i] + add);
    }
  }

  /** Writes one row of the smaller picture (the averages so far) and starts the next. */
  static void shrunkRow(ByteArrayOutputStream raw, long[] sum, int[] count, boolean keepAlpha) {
    raw.write(0);
    for (int x = 0; x < count.length; x++) {
      int n = Math.max(1, count[x]);
      for (int c = 0; c < (keepAlpha ? 4 : 3); c++) raw.write((int) (sum[x * 4 + c] / n));
      count[x] = 0;
      for (int c = 0; c < 4; c++) sum[x * 4 + c] = 0;
    }
  }

  static void putInt(byte[] d, int at, int v) {
    d[at] = (byte) (v >>> 24);
    d[at + 1] = (byte) (v >>> 16);
    d[at + 2] = (byte) (v >>> 8);
    d[at + 3] = (byte) v;
  }

  static void pngChunk(ByteArrayOutputStream png, String kind, byte[] data) {
    byte[] len = new byte[4];
    putInt(len, 0, data.length);
    byte[] name = kind.getBytes(StandardCharsets.ISO_8859_1);
    java.util.zip.CRC32 crc = new java.util.zip.CRC32();
    crc.update(name);
    crc.update(data);
    byte[] check = new byte[4];
    putInt(check, 0, (int) crc.getValue());
    png.write(len, 0, 4);
    png.write(name, 0, 4);
    png.write(data, 0, data.length);
    png.write(check, 0, 4);
  }

  /** Base64 without java.util.Base64 (Android before API 26 has none). */
  static String base64(byte[] d) {
    String abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    StringBuilder sb = new StringBuilder((d.length + 2) / 3 * 4);
    for (int i = 0; i < d.length; i += 3) {
      int b0 = d[i] & 0xff;
      int b1 = i + 1 < d.length ? d[i + 1] & 0xff : 0;
      int b2 = i + 2 < d.length ? d[i + 2] & 0xff : 0;
      int v = (b0 << 16) | (b1 << 8) | b2;
      sb.append(abc.charAt((v >> 18) & 63)).append(abc.charAt((v >> 12) & 63));
      sb.append(i + 1 < d.length ? abc.charAt((v >> 6) & 63) : '=');
      sb.append(i + 2 < d.length ? abc.charAt(v & 63) : '=');
    }
    return sb.toString();
  }

  /**
   * A text file's contents, cut to FILE_MAX characters; a Pulsekit .prompt sheet (PKPROMPT1) gives
   * the prompt after its "---" line. Null, after saying why, when it cannot be read.
   */
  static String fileText(File f) {
    String text = readText(f, "--file");
    if (text == null) return null;
    if (text.startsWith("PKPROMPT1")) {
      int at = text.indexOf("\n---\n");
      if (at >= 0) text = text.substring(at + 5);
    }
    text = text.trim();
    if (text.length() == 0) {
      System.out.println("Failed: " + f.getName() + " is empty");
      return null;
    }
    if (text.length() > FILE_MAX) {
      System.out.println("Note: " + f.getName() + " is long; its first " + FILE_MAX + " characters are sent");
      text = text.substring(0, FILE_MAX);
    }
    return text;
  }

  /** A text file's contents, or null after saying why (`flag` names the switch it came from). */
  static String readText(File f, String flag) {
    byte[] data = readBytes(f, flag);
    if (data == null) return null;
    String text = new String(data, StandardCharsets.UTF_8);
    if (text.indexOf('\0') >= 0) {
      System.out.println("Failed: " + f.getName() + " is not a text file"
          + ("--file".equals(flag) ? ", a MIDI file, a picture, audio or video" : " (pick a sogni-chat .txt)"));
      return null;
    }
    return text.replace("\r\n", "\n");
  }

  /** A file's bytes, or null after saying why (`flag` names the switch it came from). */
  static byte[] readBytes(File f, String flag) {
    if (!f.isFile()) {
      System.out.println("Failed: " + flag + " " + f.getName() + " was not found");
      return null;
    }
    try {
      InputStream in = new FileInputStream(f);
      try {
        return SogniApi.readAll(in);
      } finally {
        in.close();
      }
    } catch (IOException ex) {
      System.out.println("Failed: could not read " + f.getName() + ": " + ex.getMessage());
      return null;
    }
  }

  // ---- MIDI as text ----

  /** General MIDI drum names (channel 10), by note number. */
  static final String[] DRUMS = {
    "Acoustic kick", "Kick", "Side stick", "Snare", "Clap", "Electric snare", "Low floor tom", "Closed hat",
    "High floor tom", "Pedal hat", "Low tom", "Open hat", "Low-mid tom", "High-mid tom", "Crash", "High tom",
    "Ride", "China", "Ride bell", "Tambourine", "Splash", "Cowbell", "Crash 2", "Vibraslap", "Ride 2",
    "High bongo", "Low bongo", "Muted high conga", "Open high conga", "Low conga", "High timbale",
    "Low timbale", "High agogo", "Low agogo", "Cabasa", "Maracas", "Short whistle", "Long whistle",
    "Short guiro", "Long guiro", "Claves", "High wood block", "Low wood block", "Muted cuica", "Open cuica",
    "Muted triangle", "Open triangle"
  };
  static final String[] NOTES = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};

  /**
   * A MIDI file as text a chat model can read: the tempo and time signature, then each track (and
   * channel) bar by bar, "Bar 3 | 1: Kick, Closed hat | 1.5: Closed hat | 2: Snare". Beats count
   * quarter notes from 1; a pitched note shows its length in beats, C4 (0.5). Null after saying why.
   */
  static String midiText(String name, byte[] b) {
    try {
      int division = u16(b, 12);
      if ((division & 0x8000) != 0 || division == 0) {
        System.out.println("Failed: " + name + " counts time in SMPTE frames, which SogniChat does not read");
        return null;
      }
      int format = u16(b, 8);
      int tracks = u16(b, 10);
      // {track, channel, tick, key, velocity, length in ticks (-1 until its note-off)}
      List<long[]> notes = new ArrayList<long[]>();
      Map<Integer, String> names = new LinkedHashMap<Integer, String>();
      double bpm = 0;
      int num = 0;
      int den = 4;
      int tempos = 0;
      int sigs = 0;
      long last = 0;
      int pos = 8 + (int) u32(b, 4);
      for (int t = 0; t < tracks && pos + 8 <= b.length; t++) {
        int len = (int) u32(b, pos + 4);
        boolean track = b[pos] == 'M' && b[pos + 1] == 'T' && b[pos + 2] == 'r' && b[pos + 3] == 'k';
        int end = Math.min(b.length, pos + 8 + len);
        int p = pos + 8;
        pos = pos + 8 + len;
        if (!track) continue;
        long tick = 0;
        int status = 0;
        Map<Integer, long[]> open = new LinkedHashMap<Integer, long[]>();
        while (p < end) {
          long[] delta = varLen(b, p);
          tick += delta[0];
          p = (int) delta[1];
          int c = b[p] & 0xff;
          if (c == 0xff) {
            int type = b[p + 1] & 0xff;
            long[] l = varLen(b, p + 2);
            int at = (int) l[1];
            int n = (int) l[0];
            if (type == 0x51 && n >= 3) {
              double next = 60000000.0 / (((b[at] & 0xff) << 16) | ((b[at + 1] & 0xff) << 8) | (b[at + 2] & 0xff));
              if (bpm == 0) bpm = next;
              else if (Math.abs(next - bpm) > 0.01) tempos++;
            } else if (type == 0x58 && n >= 2) {
              if (num == 0) {
                num = b[at] & 0xff;
                den = 1 << (b[at + 1] & 0xff);
              } else {
                sigs++;
              }
            } else if (type == 0x03 && n > 0 && !names.containsKey(Integer.valueOf(t))) {
              names.put(Integer.valueOf(t), new String(b, at, n, StandardCharsets.UTF_8).trim());
            }
            p = at + n;
          } else if (c == 0xf0 || c == 0xf7) {
            long[] l = varLen(b, p + 1);
            p = (int) (l[1] + l[0]);
          } else {
            if (c >= 0x80) {
              status = c;
              p++;
            }
            int kind = status & 0xf0;
            int ch = status & 0x0f;
            if (kind == 0xc0 || kind == 0xd0) {
              p += 1;
              continue;
            }
            int key = b[p] & 0x7f;
            int vel = b[p + 1] & 0x7f;
            p += 2;
            Integer slot = Integer.valueOf(ch * 128 + key);
            if (kind == 0x90 && vel > 0) {
              long[] note = {t, ch, tick, key, vel, -1};
              notes.add(note);
              open.put(slot, note);
              last = Math.max(last, tick);
            } else if (kind == 0x80 || kind == 0x90) {
              long[] note = open.remove(slot);
              if (note != null) note[5] = tick - note[2];
            }
          }
        }
      }
      if (num == 0) num = 4;
      if (bpm == 0) bpm = 120;
      double beatsPerBar = num * 4.0 / den;
      long barTicks = Math.max(1, Math.round(division * beatsPerBar));
      StringBuilder sb = new StringBuilder();
      sb.append("MIDI ").append(name).append(": format ").append(format).append(", ").append(tracks).append(tracks == 1 ? " track" : " tracks")
          .append(", ").append(notes.size()).append(" notes\n");
      sb.append("Tempo ").append(beats(bpm)).append(" BPM").append(tempos > 0 ? " (then " + tempos + " tempo changes)" : "")
          .append(", time signature ").append(num).append('/').append(den).append(sigs > 0 ? " (then " + sigs + " changes)" : "")
          .append(", ").append(last / barTicks + 1).append(" bars. Beats count quarter notes from 1.\n");
      if (notes.isEmpty()) return sb.append("(no notes)\n").toString();
      // One section per track and channel, in the order they first play.
      List<String> order = new ArrayList<String>();
      Map<String, List<long[]>> sections = new LinkedHashMap<String, List<long[]>>();
      for (long[] n : notes) {
        String k = n[0] + ":" + n[1];
        if (!sections.containsKey(k)) {
          sections.put(k, new ArrayList<long[]>());
          order.add(k);
        }
        sections.get(k).add(n);
      }
      for (String k : order) {
        List<long[]> list = sections.get(k);
        int t = (int) list.get(0)[0];
        int ch = (int) list.get(0)[1];
        boolean drums = ch == 9;
        String trackName = names.get(Integer.valueOf(t));
        sb.append("\nTrack ").append(t + 1).append(trackName != null && trackName.length() > 0 ? " \"" + trackName + "\"" : "")
            .append(", channel ").append(ch + 1).append(drums ? " (drums)" : "").append(": ").append(list.size()).append(" notes\n");
        java.util.Collections.sort(list, new java.util.Comparator<long[]>() {
          public int compare(long[] x, long[] y) {
            return x[2] != y[2] ? (x[2] < y[2] ? -1 : 1) : (int) (x[3] - y[3]);
          }
        });
        long bar = -1;
        long at = -1;
        StringBuilder line = null;
        for (long[] n : list) {
          long nb = n[2] / barTicks;
          if (nb != bar) {
            if (line != null) sb.append(line).append('\n');
            bar = nb;
            at = -1;
            line = new StringBuilder("Bar ").append(nb + 1);
          }
          if (n[2] != at) {
            at = n[2];
            line.append(" | ").append(beats(1 + (n[2] - nb * barTicks) / (double) division)).append(": ");
          } else {
            line.append(", ");
          }
          int key = (int) n[3];
          if (drums) line.append(key >= 35 && key - 35 < DRUMS.length ? DRUMS[key - 35] : "Drum " + key);
          else line.append(NOTES[key % 12]).append(key / 12 - 1).append(n[5] > 0 ? " (" + beats(n[5] / (double) division) + ")" : "");
        }
        if (line != null) sb.append(line).append('\n');
      }
      return sb.toString();
    } catch (RuntimeException ex) {
      System.out.println("Failed: " + name + " could not be read as MIDI (" + ex + ")");
      return null;
    }
  }

  /** 1, 1.5, 2.25: a beat position or length, to two decimals. */
  static String beats(double v) {
    String t = String.format(java.util.Locale.ROOT, "%.2f", v);
    while (t.endsWith("0")) t = t.substring(0, t.length() - 1);
    if (t.endsWith(".")) t = t.substring(0, t.length() - 1);
    return t;
  }

  static int u16(byte[] b, int at) {
    return ((b[at] & 0xff) << 8) | (b[at + 1] & 0xff);
  }

  static long u32(byte[] b, int at) {
    return ((long) (b[at] & 0xff) << 24) | ((b[at + 1] & 0xff) << 16) | ((b[at + 2] & 0xff) << 8) | (b[at + 3] & 0xff);
  }

  /** A MIDI variable-length number at `at`: {value, index after it}. */
  static long[] varLen(byte[] b, int at) {
    long v = 0;
    int p = at;
    for (int i = 0; i < 4; i++) {
      int c = b[p++] & 0xff;
      v = (v << 7) | (c & 0x7f);
      if ((c & 0x80) == 0) break;
    }
    return new long[] {v, p};
  }

  /** A saved conversation: its model and system text (null when it had none) and its turns as {role, text}. */
  static final class Conversation {
    String model;
    String system;
    final List<String[]> turns = new ArrayList<String[]>();
  }

  /**
   * The conversation saved in `f` (transcript writes it). A file without the SogniChat heading is
   * an earlier reply on its own, and continues as that reply. Null, after saying why, if unreadable.
   */
  static Conversation conversation(File f) {
    String text = readText(f, "--continue");
    if (text == null) return null;
    Conversation c = new Conversation();
    if (!text.startsWith(HEAD)) {
      if (text.trim().length() == 0) {
        System.out.println("Failed: " + f.getName() + " is empty");
        return null;
      }
      c.turns.add(new String[] {"assistant", text.trim()});
      return c;
    }
    String role = null;
    StringBuilder body = new StringBuilder();
    for (String line : text.split("\n", -1)) {
      if (line.equals(YOU) || line.equals(SOGNI)) {
        if (role != null) c.turns.add(new String[] {role, body.toString().trim()});
        role = line.equals(YOU) ? "user" : "assistant";
        body.setLength(0);
      } else if (role != null) {
        body.append(line).append('\n');
      } else if (line.startsWith("Model: ")) {
        c.model = line.substring(7).trim();
      } else if (line.startsWith("System: ")) {
        c.system = line.substring(8).trim();
      }
    }
    if (role != null) c.turns.add(new String[] {role, body.toString().trim()});
    if (c.turns.isEmpty()) {
      System.out.println("Failed: " + f.getName() + " holds no questions or replies to continue");
      return null;
    }
    return c;
  }

  /** The conversation as it is saved: a heading, the model and system text, then each turn under its marker. */
  static String transcript(String model, String system, List<String[]> turns) {
    StringBuilder sb = new StringBuilder(HEAD).append('\n');
    sb.append("Model: ").append(model).append('\n');
    if (system != null && system.trim().length() > 0) sb.append("System: ").append(system.trim().replaceAll("\\s*\n\\s*", " ")).append('\n');
    for (String[] t : turns) sb.append('\n').append("user".equals(t[0]) ? YOU : SOGNI).append('\n').append(t[1].trim()).append('\n');
    return sb.toString();
  }

  /** Questions answered: the replies in `turns`. */
  static int exchanges(List<String[]> turns) {
    int n = 0;
    for (String[] t : turns) if ("assistant".equals(t[0])) n++;
    return n;
  }

  /** sogni-chat-suggest-a-fill-3.txt for the third exchange of sogni-chat-suggest-a-fill(1).txt or -2.txt. */
  static String continuedName(String from, int exchanges) {
    String stem = from.replaceAll("\\.[^.]*$", "");
    stem = stem.replaceAll("\\s*\\(\\d+\\)$", "").replaceAll("-\\d+$", "");
    if (stem.length() == 0) stem = "sogni-chat";
    return stem + "-" + exchanges + ".txt";
  }

  /** sogni-chat-suggest-a-fill-for.txt: the first words of the prompt (or the file's name). */
  static String replyName(String prompt, String file) {
    String from = prompt != null && prompt.trim().length() > 0 ? prompt : (file == null ? "" : new File(file.trim()).getName().replaceAll("\\.[^.]*$", ""));
    StringBuilder sb = new StringBuilder();
    int words = 0;
    for (String w : from.toLowerCase().split("[^a-z0-9]+")) {
      if (w.length() == 0) continue;
      if (sb.length() > 0) sb.append('-');
      sb.append(w);
      if (++words == 4 || sb.length() > 30) break;
    }
    return "sogni-chat" + (sb.length() > 0 ? "-" + sb : "") + ".txt";
  }

  /**
   * --saveprompt: a Pulsekit prompt sheet (PKPROMPT1, as PromptRun.encode writes it) named as the
   * saved chat: category Writing, the chat model, the first two --file names as its reference files,
   * type AI, the question (and the system text under it), and the saved chat as its result file.
   * Pulsekit stores it in the prompt library after the run, the chat .txt as a result file. Never
   * over an existing file; null if it could not be written.
   */
  static File savePrompt(String name, String model, String prompt, String system, List<String> files, String result, String note) {
    String ref1 = files.size() > 0 ? files.get(0) : "";
    String ref2 = files.size() > 1 ? files.get(1) : "";
    StringBuilder sb = new StringBuilder();
    sb.append("PKPROMPT1\n").append(name).append("\n\n\n").append(ref1).append('\n').append(ref2).append('\n');
    sb.append("Category: Writing\n");
    sb.append("Model: Sogni chat ").append(model == null ? SogniApi.CHAT_MODEL : model).append('\n');
    sb.append("Reference file 1: ").append(ref1).append('\n');
    sb.append("Reference file 2: ").append(ref2).append('\n');
    sb.append("Type: ai\n");
    sb.append("---\n");
    sb.append(prompt == null ? "" : prompt.trim());
    if (system != null && system.trim().length() > 0) sb.append("\n\nSystem: ").append(system.trim());
    sb.append("\n\nResult file: ").append(result).append('\n');
    if (note != null && note.length() > 0) sb.append("Result text:\nNote: ").append(note).append('\n');
    return saveData(name + ".prompt", sb.toString().getBytes(StandardCharsets.UTF_8));
  }

  /** Writes a result beside the program's other files, never over an existing file. Null if it could not. */
  static File saveData(String name, byte[] data) {
    File file = inWork(name);
    String path = file.getPath();
    int dot = path.lastIndexOf('.');
    String stem = dot > path.lastIndexOf(File.separatorChar) ? path.substring(0, dot) : path;
    String ext = dot > path.lastIndexOf(File.separatorChar) ? path.substring(dot) : "";
    for (int n = 1; file.exists(); n++) file = new File(stem + "(" + n + ")" + ext);
    try {
      FileOutputStream fos = new FileOutputStream(file);
      try {
        fos.write(data);
      } finally {
        fos.close();
      }
      return file;
    } catch (IOException ex) {
      return null;
    }
  }

  /** Writes the reply beside the program's other files, never over an existing file. Null if it could not. */
  static File save(String name, String reply) {
    File file = inWork(name);
    String path = file.getPath();
    int dot = path.lastIndexOf('.');
    String stem = dot > path.lastIndexOf(File.separatorChar) ? path.substring(0, dot) : path;
    String ext = dot > path.lastIndexOf(File.separatorChar) ? path.substring(dot) : "";
    for (int n = 1; file.exists(); n++) file = new File(stem + "(" + n + ")" + ext);
    try {
      FileOutputStream fos = new FileOutputStream(file);
      try {
        fos.write((reply + "\n").getBytes(StandardCharsets.UTF_8));
      } finally {
        fos.close();
      }
      return file;
    } catch (IOException ex) {
      return null;
    }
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
   * Arguments as typed by hand: "--prompt hello" given as one argument becomes the switch and its
   * value, and a switch given twice in a row (--prompt --prompt hello) counts once.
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
      System.out.println("Failed: " + flag + " needs a number, not \"" + value + "\"");
      return Double.NaN;
    }
  }

  /** shared/src/pulsekit/SogniApi.java, copied here (programs see only the Java runtime); android/build.sh checks they match. */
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
          return "Sogni waits for a permission here (permission_required): this model, such as Seedance, is pay-as-you-go (Premium Spark) even on an Unlimited Plan, "
              + "and Confirm the charge (--confirm_cost) does not answer it. Pick a model the plan covers, such as LTX";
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
