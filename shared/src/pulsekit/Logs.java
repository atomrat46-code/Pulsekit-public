package pulsekit;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * File > Logs: one file per entry in the logs folder (~/.pulsekit/logs on the desktop, the app's
 * files/logs on Android), written only while General settings > Logging on is ticked. Its types:
 * the program runs (arguments, exit code, output), errors (what closed Pulsekit or went wrong),
 * the sound devices (what File > Sound devices found and did) and Pulsekit's starts (version,
 * system, Java). The newest are kept, KEEP of each type.
 */
public final class Logs {
  private Logs() {}

  public static final String RUNS = "Program runs";
  public static final String ERRORS = "Errors";
  public static final String SOUND = "Sound devices";
  public static final String STARTS = "Pulsekit starts";
  /** SFZ and SF2 kits loaded onto the pads: which sample each pad took. */
  public static final String KITS = "Kits";
  /** Word lists' scans (Folder import) and their groups: files read, words matched, sections added. */
  public static final String WORDS = "Words and groups";
  /** SogniChat's answers' text that went into none of their parts (avatar, action, background). */
  public static final String UNSORTED = "Not sorted";
  /** Sogni's film scripts (Avatar_Randomizer's Additional film script): one entry each, its Render runs SogniTextVideo on it. */
  public static final String FILMS = "Film scripts";
  public static final String[] TYPES = {RUNS, BatchLog.TYPE, WORDS, UNSORTED, FILMS, ERRORS, SOUND, KITS, STARTS};
  /** A film script entry's script starts after this line. */
  public static final String SCRIPT_MARK = "Script:";

  /** Its version with her appearance starts after this line (when kept). */
  public static final String SCRIPT_LOOK_MARK = "Script with her appearance:";

  /** A film script entry's script ("" when it has none). */
  public static String scriptOf(String text) {
    return markedPart(text, SCRIPT_MARK);
  }

  /** A film script entry's version with her appearance ("" when it has none). */
  public static String scriptWithLookOf(String text) {
    return markedPart(text, SCRIPT_LOOK_MARK);
  }

  /** Copy and Export's question for a film script entry with both versions. */
  public static final String[] FILM_TAKE = {"The script only", "With her appearance", "Both versions", "Her appearance only"};

  /** A film script entry's appearance alone (from its version with her appearance), "" when none. */
  public static String appearanceOf(String text) {
    String look = scriptWithLookOf(text);
    if (!look.startsWith("Her appearance:")) return "";
    int end = look.indexOf("\n\n");
    return (end < 0 ? look : look.substring(0, end)).substring("Her appearance:".length()).trim();
  }

  /** Render's and Reference's custom prompt (with her appearance before it): the one used last, kept beside the logs. */
  public static String filmPrompt() {
    try {
      File f = new File(dir(), "film-prompt.txt");
      return f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : "";
    } catch (Exception ex) {
      return "";
    }
  }

  public static void keepFilmPrompt(String prompt) {
    try {
      dir().mkdirs();
      Files.write(new File(dir(), "film-prompt.txt").toPath(), (prompt == null ? "" : prompt.trim()).getBytes(StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // asked again empty next time
    }
  }

  /** A film entry's text of a version (FILM_VERSIONS: 0 the script, 1 with her appearance, 2 her appearance and `custom`). */
  public static String filmVersion(String text, int version, String custom) {
    if (version == 2) return SogniWrites.withAppearance(appearanceOf(text), custom == null ? "" : custom.trim());
    return version == 1 ? scriptWithLookOf(text) : scriptOf(text);
  }

  /** Copy and Export's choices for an entry (its appearance alone only when it has one). */
  public static String[] filmTakes(String text) {
    return appearanceOf(text).isEmpty() ? java.util.Arrays.copyOf(FILM_TAKE, 3) : FILM_TAKE;
  }

  /** Edit's choices: the two versions, and the appearance alone when there is one. */
  public static String[] filmEdits(String text) {
    String[] v = {"The script only", "With her appearance"};
    return appearanceOf(text).isEmpty() ? v : new String[] {v[0], v[1], "Her appearance only"};
  }

  /** Whether a log entry's text is a film script with both versions (Copy and Export ask which). */
  public static boolean bothVersions(String text) {
    return !scriptOf(text).isEmpty() && !scriptWithLookOf(text).isEmpty();
  }

  /** The text Copy and Export take for the choice (FILM_TAKE's index): the script, the one with her appearance, or both. */
  public static String filmTake(String text, int choice) {
    if (choice == 0) return scriptOf(text);
    if (choice == 1) return scriptWithLookOf(text);
    if (choice == 3) return appearanceOf(text);
    return SCRIPT_MARK + "\n" + scriptOf(text) + "\n\n" + SCRIPT_LOOK_MARK + "\n" + scriptWithLookOf(text);
  }

  /** A film script entry's role (its "Role:" line), "Film scripts" when none. */
  public static String roleOf(String text) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^Role: (.+)$").matcher(text == null ? "" : text);
    return m.find() ? m.group(1).trim() : "Film scripts";
  }

  /** Edit's Save: the entry's version (0 the script, 1 with her appearance) replaced in its file and in the Film script table. */
  public static String saveFilm(Entry e, int which, String edited) throws Exception {
    // Her appearance alone (2): put back into the version with her appearance, the script after it as it is.
    if (which == 2) {
      String t = text(e), look = scriptWithLookOf(t), old = appearanceOf(t);
      int end = look.indexOf("\n\n");
      String rest = end < 0 ? "" : look.substring(end);
      String now = edited == null ? "" : edited.trim().replaceAll("\\s*\\n\\s*", " ");
      if (now.isEmpty() || old.isEmpty()) return "Nothing saved: no appearance to change";
      return saveFilm(e, 1, "Her appearance: " + now + rest);
    }
    String text = text(e), mark = which == 1 ? SCRIPT_LOOK_MARK : SCRIPT_MARK;
    String old = markedPart(text, mark), now = edited == null ? "" : edited.trim();
    if (now.isEmpty()) return "Nothing saved: the script is empty";
    int at = text.indexOf("\n" + mark + "\n");
    if (at < 0) return "Nothing saved: the entry has no such script";
    int from = at + mark.length() + 2, to = from + text.substring(from).indexOf(old) + old.length();
    String body = text.substring(0, from) + now + text.substring(Math.max(from, to));
    Files.write(e.file.toPath(), body.getBytes(StandardCharsets.UTF_8));
    String group = roleOf(text) + (which == 1 ? SogniWrites.LOOK_GROUP : "");
    boolean table = AvatarGroups.replaceCustom(PromptVault.FILM_APP, group, old, now) || AvatarGroups.addFilmScript(group, now, "edited");
    return "Saved the film script" + (table ? " (the Film script table too)" : "");
  }

  /** Edit's Save as: the edited script kept as a new Film scripts entry, and in the Film script table (its role's group). */
  /** Save as's groups: the Film script table's groups, A to Z. */
  public static List<String> filmGroups() {
    List<String> out = new ArrayList<String>();
    for (String g : AvatarGroups.tableGroups(PromptVault.FILM_APP)) if (!g.equals(AvatarGroups.NO_GROUP)) out.add(g);
    return out;
  }

  /** Save as's list: its groups, then New group…. */
  public static final String NEW_GROUP = "New group\u2026";

  /** Save as into `group` (picked, or made with New group): a new entry, and the table's row in that group. */
  public static String saveFilmAs(Entry e, int which, String edited, String group) {
    String g = group == null ? "" : group.trim();
    if (g.isEmpty()) return saveFilmAs(e, which, edited);
    String text = text(e), now = edited == null ? "" : edited.trim();
    if (which == 2) {
      String look = scriptWithLookOf(text);
      int end = look.indexOf("\n\n");
      now = "Her appearance: " + now + (end < 0 ? "" : look.substring(end));
    }
    if (now.isEmpty()) return "Nothing saved: the script is empty";
    put(FILMS, g + ": edited", "Role: " + roleOf(text) + "\nGroup: " + g + "\nEdited from: " + e.title + "\n\n" + SCRIPT_MARK + "\n" + now);
    AvatarGroups.addFilmScript(g, now, "edited", true);
    return "Saved as a new Film scripts entry, in the group " + g;
  }

  public static String saveFilmAs(Entry e, int which, String edited) {
    // (Her appearance alone: kept with the script after it, as the version with her appearance.)
    if (which == 2) {
      String look = scriptWithLookOf(text(e));
      int end = look.indexOf("\n\n");
      return saveFilmAs(e, 1, "Her appearance: " + (edited == null ? "" : edited.trim()) + (end < 0 ? "" : look.substring(end)));
    }
    String text = text(e), now = edited == null ? "" : edited.trim();
    if (now.isEmpty()) return "Nothing saved: the script is empty";
    String role = roleOf(text), group = role + (which == 1 ? SogniWrites.LOOK_GROUP : "");
    // (One version: the text as edited, with her appearance or not.)
    put(FILMS, role + ": edited", "Role: " + role + "\nEdited from: " + e.title + (which == 1 ? " (with her appearance)" : "") + "\n\n" + SCRIPT_MARK + "\n" + now);
    AvatarGroups.addFilmScript(group, now, "edited");
    return "Saved as a new Film scripts entry";
  }

  /** A rendered video's line in a film script entry ("Video: name (time)"), its @file line after it (where it is). */
  public static final String VIDEO_MARK = "Video:";

  /**
   * A video rendered from the entry's script: its name (and when) written after the script, with BatchLog's @file line (where it
   * is: the name opens it; gone, its folder is asked for, or ignored); its row in the Film script table noted too.
   */
  public static synchronized void linkVideo(Entry e, String script, String name, String where) {
    linkVideo(e, script, name, where, null);
  }

  /** As above; `program`: what rendered it (ReRender runs it again), said after the time. */
  public static synchronized void linkVideo(Entry e, String script, String name, String where, String program) {
    if (e == null || name == null || name.isEmpty()) return;
    try {
      String text = text(e);
      String when = new SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.ROOT).format(new Date());
      String by = program == null || program.isEmpty() ? "" : ", " + SogniSections.app(program);
      String add = (text.endsWith("\n") ? "" : "\n") + "\n" + VIDEO_MARK + " " + name + " (" + when + by + ")\n"
          + BatchLog.FILE_MARK + name + "\t" + (where == null || where.isEmpty() ? name : where) + "\n";
      Files.write(e.file.toPath(), (text + add).getBytes(StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // the table's note still
    }
    AvatarGroups.noteFilmScript(script, VIDEO_MARK + " " + name + (where == null || where.isEmpty() ? "" : " at " + where));
  }

  /** A film script entry's avatar (its Random_Avatar file) and the picture rendered of it ("Picture: name"). */
  public static final String AVATAR_MARK = "Avatar:", PICTURE_MARK = "Picture:";
  /** The film script entries waiting for their avatar's picture, by the avatar's name (the render's label). */
  static final java.util.Map<String, File> PICTURE_WAITING = new java.util.concurrent.ConcurrentHashMap<String, File>();
  /** A picture made before its entry was written: kept for it ({local, address}). */
  static final java.util.Map<String, String[]> PICTURE_EARLY = new java.util.concurrent.ConcurrentHashMap<String, String[]>();
  /** A film script entry's picture thumbnail: beside it. */
  public static final String THUMB = ".thumb.jpg";

  public static void pictureWaits(String avatar, File entry) {
    pictureWaits(avatar, entry, "", "");
  }

  /** As above; `program` (Auto render the video, "" none): the picture and `script` sent to it once the picture is made. */
  public static void pictureWaits(String avatar, File entry, String program, String script) {
    String[] early = PICTURE_EARLY.remove(avatar);
    if (program != null && !program.isEmpty()) VIDEO_TO.put(avatar, new String[] {program, script});
    PICTURE_WAITING.put(avatar, entry);
    if (early != null) pictureMade(avatar, early[0], early[1]);
  }

  /** The render's picture of an avatar (`label`): its film script entry (any) notes it, its thumbnail kept; what to log, or null. */
  public static String pictureMade(String label, String local, String address) {
    if (label == null || local == null) return null;
    File f = PICTURE_WAITING.remove(label);
    if (f == null) {
      // (The entry still being written: kept for it a while.)
      if (label.startsWith("Random_Avatar_") && PICTURE_EARLY.size() < 200) PICTURE_EARLY.put(label, new String[] {local, address});
      return null;
    }
    String name = new File(local).getName(), where = address != null && !address.isEmpty() ? address : local;
    synchronized (Logs.class) {
      try {
        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        String add = (text.endsWith("\n") ? "" : "\n") + "\n" + PICTURE_MARK + " " + name + "\n" + BatchLog.FILE_MARK + name + "\t" + where + "\n";
        Files.write(f.toPath(), (text + add).getBytes(StandardCharsets.UTF_8));
      } catch (Exception ex) {
        return null;
      }
    }
    java.util.function.Function<String, byte[]> maker = AvatarDb.thumbMaker;
    byte[] jpg = maker == null ? null : maker.apply(local);
    if (jpg != null) try {
      Files.write(thumbOf(f).toPath(), jpg);
    } catch (Exception ignored) {
      // the name opens it still
    }
    // Auto render the video: the picture and the script to its program, once the batches going are over.
    String[] to = VIDEO_TO.remove(label);
    if (to != null && FILM_SEND.size() < 200) {
      synchronized (FILM_SEND) {
        boolean there = false;
        for (String[] s : FILM_SEND) if (s[1].equals(name)) there = true;
        if (!there) FILM_SEND.add(new String[] {to[0], name, local, to[1], f.getPath()});
      }
    }
    return "Film scripts: " + name + " shown with its script";
  }

  /** Auto render the video: the avatars that will get no video, and why (said in the video batch's log). */
  static final java.util.Map<String, String> FILM_MISSED = new java.util.concurrent.ConcurrentHashMap<String, String>();

  public static void filmMissed(String avatar, String cause) {
    if (avatar != null && !avatar.isEmpty() && FILM_MISSED.size() < 200) FILM_MISSED.put(avatar, cause);
  }

  /** The avatars of Auto render the video that got no video, each with its likely cause, taken (sorted). */
  public static List<String> takeFilmMisses() {
    java.util.TreeMap<String, String> all = new java.util.TreeMap<String, String>(FILM_MISSED);
    FILM_MISSED.clear();
    // Scripts still waiting for their picture once the renders are over: the picture was never made.
    for (String avatar : new ArrayList<String>(VIDEO_TO.keySet())) {
      VIDEO_TO.remove(avatar);
      PICTURE_WAITING.remove(avatar);
      all.put(avatar, "its picture was not made (the render failed, was stopped or gave no picture), so it had nothing to send");
    }
    List<String> out = new ArrayList<String>();
    for (java.util.Map.Entry<String, String> e : all.entrySet()) out.add(e.getKey() + ": " + e.getValue());
    return out;
  }

  /** Auto render the video: each avatar's {program, script} by its name, until its picture is made. */
  static final java.util.Map<String, String[]> VIDEO_TO = new java.util.concurrent.ConcurrentHashMap<String, String[]>();
  /** ReRender: the picture and the script sent to `program` again, its video linked to the entry as the first was. */
  public static void filmSendAgain(String program, String picture, String local, String script, File entry) {
    synchronized (FILM_SEND) {
      FILM_SEND.add(new String[] {program, picture, local, script, entry.getPath()});
    }
  }

  /** The pictures waiting to be sent: {program, picture name, its file, the script, the film entry's file}. */
  public static final List<String[]> FILM_SEND = new ArrayList<String[]>();
  /** The film entries waiting for their video, by the picture's name (the send's label): {entry file, script}. */
  public static final java.util.Map<String, String[]> VIDEO_WAITING = new java.util.concurrent.ConcurrentHashMap<String, String[]>();

  /**
   * VIDEO_WAITING kept on disk: a film video batch gone on with after Android closed Pulsekit (its kept batch) still links each
   * video to its script's entry.
   */
  static final String VIDEO_WAITING_FILE = "film-videos-waiting.txt";
  static boolean videoWaitingLoaded;

  static synchronized void saveVideoWaiting() {
    StringBuilder sb = new StringBuilder();
    for (java.util.Map.Entry<String, String[]> e : VIDEO_WAITING.entrySet()) {
      sb.append(esc(e.getKey()));
      for (String v : e.getValue()) sb.append('\t').append(esc(v));
      sb.append('\n');
    }
    try {
      File d = dir();
      d.mkdirs();
      Files.write(new File(d, VIDEO_WAITING_FILE).toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    } catch (Exception ignored) {
      // linked only while Pulsekit runs
    }
  }

  static synchronized void loadVideoWaiting() {
    if (videoWaitingLoaded) return;
    videoWaitingLoaded = true;
    File f = new File(dir(), VIDEO_WAITING_FILE);
    if (!f.isFile()) return;
    try {
      for (String line : new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).split("\n")) {
        String[] p = line.split("\t", -1);
        if (p.length < 3) continue;
        String[] v = new String[p.length - 1];
        for (int i = 1; i < p.length; i++) v[i - 1] = unesc(p[i]);
        VIDEO_WAITING.putIfAbsent(unesc(p[0]), v);
      }
    } catch (Exception ignored) {
      // none
    }
  }

  static String esc(String s) {
    return s == null ? "" : s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "");
  }

  static String unesc(String s) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '\\' && i + 1 < s.length()) {
        char n = s.charAt(++i);
        b.append(n == 'n' ? '\n' : n == 't' ? '\t' : n);
      } else b.append(c);
    }
    return b.toString();
  }

  /** The sends of one program (the first waiting), taken off the list; empty when none wait. */
  public static List<String[]> takeFilmSends() {
    List<String[]> out = new ArrayList<String[]>();
    synchronized (FILM_SEND) {
      if (FILM_SEND.isEmpty()) return out;
      String program = FILM_SEND.get(0)[0];
      for (java.util.Iterator<String[]> it = FILM_SEND.iterator(); it.hasNext();) {
        String[] s = it.next();
        if (!s[0].equals(program)) continue;
        out.add(s);
        it.remove();
        VIDEO_WAITING.put(s[1], new String[] {s[4], s[3], s[0]});
      }
    }
    if (!out.isEmpty()) saveVideoWaiting();
    return out;
  }

  /** A run of the video send made `name` (a video) of picture `label`: linked in its film entry; what to log, or null. */
  public static String filmVideoMade(String label, String name, String where) {
    return filmVideoMade(label, name, where, null);
  }

  /** As above; `local`: the video's file, its first frame kept as its thumbnail in the entry. */
  /** Videos linked off the caller's thread (off in the tests: linked at once). */
  public static volatile boolean linkInBackground = true;

  public static String filmVideoMade(String label, String name, String where, String local) {
    if (label != null && !VIDEO_WAITING.containsKey(label)) loadVideoWaiting();
    final String[] w = label == null ? null : VIDEO_WAITING.remove(label);
    if (w == null) return null;
    saveVideoWaiting();
    // (On the screen's thread the Film script table's note saved the database: 2.5 s each video.)
    if (linkInBackground) {
      Thread t = new Thread(() -> linkMade(w, name, where, local), "pulsekit-film-link");
      t.setDaemon(true);
      t.start();
      return "Film scripts: " + name + " linked to its script";
    }
    return linkMade(w, name, where, local);
  }

  static String linkMade(String[] w, String name, String where, String local) {
    File f = new File(w[0]);
    Entry e = f.isFile() ? cachedRead(f) : null;
    if (e == null) return null;
    linkVideo(e, w[1], name, where, w.length > 2 ? w[2] : null);
    // Extract last frame: the video's last frame saved as a picture and linked in the entry.
    lastFrame(e, name, local);
    java.util.function.Function<String, byte[]> maker = AvatarDb.thumbMaker;
    byte[] jpg = maker == null || local == null ? null : maker.apply(local);
    if (jpg != null) try {
      Files.write(videoThumbOf(e.file, name).toPath(), jpg);
    } catch (Exception ignored) {
      // its name opens it still
    }
    return "Film scripts: " + name + " linked to its script";
  }

  /** A film entry asking for its videos' last frames (Extract last frame), and the line its picture is named on. */
  public static final String LAST_FRAME_WANTED = "Last frame: saved when its video is made", LAST_FRAME_MARK = "Last frame:";
  /** The platform's: a video's last frame as JPEG bytes (null: none), and where a picture is saved (its address; null: not saved). */
  public static volatile java.util.function.Function<String, byte[]> lastFrameOf;
  public interface PictureSaver {
    String save(String video, String name, byte[] data);
  }
  public static volatile PictureSaver pictureSaver;
  /** What the last frame's saving said last (the tests). */
  public static volatile String lastFrameSaid;

  /** The entry's video's last frame saved (the entry asks for it, the video is here) and linked in the entry; what was done, said. */
  static synchronized String lastFrame(Entry e, String video, String local) {
    try {
      String text = text(e);
      if (!text.contains(LAST_FRAME_WANTED) || local == null || lastFrameOf == null || pictureSaver == null) return null;
      byte[] jpg = lastFrameOf.apply(local);
      if (jpg == null || jpg.length == 0) return lastFrameSaid = "Last frame of " + video + ": could not be read";
      String name = video.replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + "_last_frame.jpg";
      String at = pictureSaver.save(local, name, jpg);
      if (at == null) return lastFrameSaid = "Last frame of " + video + ": could not be saved";
      String add = (text.endsWith("\n") ? "" : "\n") + LAST_FRAME_MARK + " " + name + "\n" + BatchLog.FILE_MARK + name + "\t" + at + "\n";
      Files.write(e.file.toPath(), (text + add).getBytes(StandardCharsets.UTF_8));
      return lastFrameSaid = "Last frame of " + video + " saved: " + name;
    } catch (Exception ex) {
      return lastFrameSaid = "Last frame of " + video + ": " + ex.getMessage();
    }
  }

  public static File thumbOf(File entry) {
    return new File(entry.getPath() + THUMB);
  }

  /** A video's thumbnail (its first frame) beside its film entry. */
  public static File videoThumbOf(File entry, String video) {
    return new File(entry.getPath() + ".v-" + video.replaceAll("[^A-Za-z0-9._-]", "_") + ".jpg");
  }

  /** The files kept beside an entry (its thumbnails), removed with it. */
  static void deleteBeside(File entry) {
    File[] all = entry.getParentFile() == null ? null : entry.getParentFile().listFiles();
    if (all != null) for (File f : all) if (f.getName().startsWith(entry.getName() + ".") && f.getName().endsWith(".jpg")) f.delete();
  }

  /** The picture named in a film script entry ({name, where}), null when none. */
  public static String[] pictureOf(String text) {
    if (text == null) return null;
    for (String line : text.split("\n")) if (line.startsWith(PICTURE_MARK + " ")) {
      String name = line.substring(PICTURE_MARK.length() + 1).trim();
      String where = BatchLog.files(text).get(name);
      return new String[] {name, where == null ? name : where};
    }
    return null;
  }

  /** The film script entry whose picture is `picture` (the newest), null when none: a video's picture opened from its batch log. */
  public static Entry filmOfPicture(String picture) {
    if (picture == null || picture.isEmpty()) return null;
    for (Entry e : entries(FILMS)) {
      String[] p = pictureOf(text(e));
      if (p != null && p[0].equals(picture)) return e;
    }
    return null;
  }

  /** The film script entry a video is linked in (the newest), null when none: ReRender wherever the video is opened from. */
  public static Entry filmOfVideo(String video) {
    if (video == null || video.isEmpty()) return null;
    for (Entry e : entries(FILMS)) if (videosOf(text(e)).contains(video)) return e;
    return null;
  }

  /** The program that rendered a video of the entry ("SogniVideo.java"), from its line; "" when not said. */
  public static String videoProgramOf(String text, String video) {
    if (text == null || video == null) return "";
    for (String line : text.split("\n")) {
      if (!line.startsWith(VIDEO_MARK + " " + video + " (")) continue;
      java.util.regex.Matcher m = java.util.regex.Pattern.compile(",\\s*([A-Za-z0-9_]+)\\)\\s*$").matcher(line);
      return m.find() ? m.group(1) + ".java" : "";
    }
    return "";
  }

  /** The videos rendered from an entry's script (their names, oldest first). */
  public static List<String> videosOf(String text) {
    List<String> out = new ArrayList<String>();
    if (text == null) return out;
    for (String line : text.split("\n")) if (line.startsWith(VIDEO_MARK + " ")) out.add(line.substring(VIDEO_MARK.length() + 1).replaceAll("\\s*\\([^)]*\\)$", "").trim());
    return out;
  }

  static String markedPart(String text, String mark) {
    if (text == null) return "";
    int at = text.indexOf("\n" + mark + "\n");
    if (at < 0) return "";
    String rest = text.substring(at + mark.length() + 2);
    // (Up to the other version's line, or the videos rendered from it.)
    for (String other : new String[] {"\n" + SCRIPT_MARK + "\n", "\n" + SCRIPT_LOOK_MARK + "\n", "\n" + VIDEO_MARK + " ", "\n" + PICTURE_MARK + " ", "\n" + BatchLog.FILE_MARK}) {
      int end = rest.indexOf(other);
      if (end >= 0) rest = rest.substring(0, end);
    }
    return rest.trim();
  }

  /** The answers' Not sorted text ({answer name, heading, sentences}) as one entry; nothing when there is none. */
  public static void unsorted(String from, List<String[]> rows) {
    if (rows == null || rows.isEmpty()) return;
    StringBuilder sb = new StringBuilder("Text of the answers that went into none of their parts (avatar, action, background): a heading or a word the parts\n"
        + "do not know yet, or a sentence an Auto-exclude rule could take.\n" + AnswerParts.ON_PURPOSE_SAID + "\n");
    java.util.Set<String> answers = new java.util.LinkedHashSet<String>();
    String last = null;
    for (String[] r : rows) {
      answers.add(r[0]);
      if (!r[0].equals(last)) sb.append("\n").append(r[0]).append('\n');
      last = r[0];
      sb.append("  ").append(r[1]).append(": ").append(r[2]).append('\n');
    }
    put(UNSORTED, from + ": " + answers.size() + (answers.size() == 1 ? " answer" : " answers") + ", " + rows.size() + (rows.size() == 1 ? " heading" : " headings"), sb.toString());
  }
  /** Not sorted: the selected text put into the Action table (SogniChat's Process actions table). */
  public static final String TO_ACTIONS = "Selected \u2192 Actions";
  public static final String TO_ACTIONS_NONE = "Select the text to add first (press and drag over it), or copy it, then tap " + TO_ACTIONS;

  /**
   * The text selected (`start` to `end`) in a Not sorted entry, ready for the Action table: {source answer, text}; null when
   * nothing is selected. The log's own lines ("  Heading: sentence") give the sentence only; the answer it is from is its source.
   */
  public static String[] forActions(String text, int start, int end) {
    if (text == null) return null;
    int a = Math.max(0, Math.min(start, end)), b = Math.min(text.length(), Math.max(start, end));
    if (b <= a) return null;
    // (Selected from mid-line: the whole heading's line not wanted, only what was picked.)
    String picked = text.substring(a, b);
    StringBuilder out = new StringBuilder();
    for (String line : picked.split("\n")) {
      String l = line;
      if (l.startsWith("answer_") || l.trim().isEmpty()) continue;
      // "  Heading: Label: The sentence." -> "The sentence."
      if (l.startsWith("  ")) l = l.replaceFirst("^\\s+[^:]{1,80}?:\\s+", "");
      l = l.replaceFirst("^\\s*(?:[A-Z][A-Za-z /&()-]{0,30}:\\s+)+", "").trim();
      if (!l.isEmpty()) out.append(out.length() == 0 ? "" : " ").append(l);
    }
    if (out.length() == 0) return null;
    // The answer above the selection: the row's source.
    String source = "";
    int at = text.lastIndexOf("\nanswer_", a);
    int from = at >= 0 ? at + 1 : text.startsWith("answer_") ? 0 : -1;
    if (from >= 0) {
      int to = text.indexOf('\n', from);
      source = text.substring(from, to < 0 ? text.length() : to).trim();
    }
    return new String[] {source, out.toString()};
  }

  /** The selection into the Action table; what was done, said. */
  public static String toActions(String text, int start, int end) {
    return toActions(text, start, end, null);
  }

  /** The same; nothing selected, the text copied (`clip`) instead, its answer found in the log when it is there. */
  public static String toActions(String text, int start, int end, String clip) {
    String[] got = selectedForActions(text, start, end, clip);
    return got == null ? TO_ACTIONS_NONE : addAction(got, null);
  }

  /** The selection (else the text copied) as {its answer, the text}; null: nothing to add. */
  public static String[] selectedForActions(String text, int start, int end, String clip) {
    String[] got = forActions(text, start, end);
    if (got == null && clip != null && !clip.trim().isEmpty() && text != null) {
      String c = clip.trim();
      int at = text.indexOf(c);
      got = at >= 0 ? forActions(text, at, at + c.length()) : forActions(c, 0, c.length());
    }
    return got;
  }

  /** Selected → Actions' question: into which of the Action table's groups (By word lists first, then No group, then its groups). */
  public static List<String> actionGroupChoices() {
    List<String> out = new ArrayList<String>();
    out.add(SectionCollection.TO_AUTO);
    out.add(SectionCollection.TO_NO_GROUP);
    try {
      out.addAll(SectionCollection.tableGroups(AvatarGroups.open(), PromptVault.ACTION_PART));
    } catch (Exception ignored) {
      // the two
    }
    return out;
  }

  /** {answer, text} into the Action table, into `group` (TO_AUTO: by the Action tab's word lists; null or TO_NO_GROUP: none). */
  public static String addAction(String[] got, String group) {
    try {
      PromptVault v = AvatarGroups.open();
      PromptVault.PartRow r = v.addPart(PromptVault.ACTION_PART, got[0], got[1]);
      String shortText = got[1].length() > 60 ? got[1].substring(0, 57) + "..." : got[1];
      if (r == null) return "The Action table has this text already: " + shortText;
      String g = group == null || SectionCollection.TO_NO_GROUP.equals(group) ? null
          : SectionCollection.TO_AUTO.equals(group) ? SectionCollection.autoGroup(PromptVault.ACTION_APP, got[1]) : group;
      if (g != null) v.groupSogniSection(r.id, g);
      return "Added to the Action table (row " + r.id + (g == null ? "" : ", group " + g) + "): " + shortText;
    } catch (Exception e) {
      return "Could not add to the Action table: " + e.getMessage();
    }
  }

  /** The type list's first choice: the entries of every type. */
  public static final String ALL = "All logs";
  public static final String SETTING = "Logging on (File > Logs)";
  public static final String SETTING_NOTE = "Ticked, Pulsekit writes logs (program runs, errors, sound devices, kits, its starts) that File > Logs "
      + "shows, exports and copies; unticked, only program runs that failed are written.";
  public static final String EMPTY = "No logs yet. Program runs that fail are logged always; tick General settings > Logging on to log everything.";
  static final int KEEP = 50;
  /** Batches keep more: their logs are how a batch's files are looked at and zipped later. */
  static final int KEEP_BATCHES = 200;

  /** How many entries of `type` are kept. */
  static int keep(String type) {
    return BatchLog.TYPE.equals(type) ? KEEP_BATCHES : KEEP;
  }

  /** As above, by a file name's ending ("_batches.log"). */
  static int keepForEnding(String ending) {
    return ending.equals("_" + slug(BatchLog.TYPE) + EXT) ? KEEP_BATCHES : KEEP;
  }
  /** A run's output longer than this is cut in the middle. */
  static final int MAX_CHARS = 400000;
  static final String EXT = ".log";

  private static volatile File dir;
  private static int count;

  /** Where the logs go (set when Pulsekit starts). */
  public static void setDir(File d) {
    dir = d;
  }

  public static File dir() {
    File d = dir;
    return d != null ? d : new File(new File(System.getProperty("user.home", "."), ".pulsekit"), "logs");
  }

  public static boolean on() {
    return AppSettings.logging();
  }

  /** One entry of the logs folder. */
  public static final class Entry {
    public final File file;
    public final String type;
    public final String title;
    public final long when;

    Entry(File file, String type, String title, long when) {
      this.file = file;
      this.type = type;
      this.title = title;
      this.when = when;
    }

    /** The list's line: time, type and title. */
    public String label() {
      return time(this.when) + "  " + this.type + ": " + this.title;
    }
  }

  /** Writes an entry when logging is on; its file, or null (off, or it could not be written). */
  public static File write(String type, String title, String text) {
    if (!on()) return null;
    return put(type, title, text);
  }

  static synchronized File put(String type, String title, String text) {
    try {
      File d = dir();
      d.mkdirs();
      long now = System.currentTimeMillis();
      String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.ROOT).format(new Date(now));
      File f = new File(d, stamp + "-" + String.format(Locale.ROOT, "%03d", count++ % 1000) + "_" + slug(type) + EXT);
      String body = "Type: " + type + "\nTitle: " + oneLine(title) + "\nTime: " + time(now) + "\n\n" + cut(text == null ? "" : text) + "\n";
      Files.write(f.toPath(), body.getBytes(StandardCharsets.UTF_8));
      prune(type);
      return f;
    } catch (Exception ex) {
      return null;
    }
  }

  /** The entries of `type` (ALL or null: every type), the newest first. */
  public static List<Entry> entries(String type) {
    List<Entry> out = new ArrayList<Entry>();
    File[] files = dir().listFiles();
    if (files == null) return out;
    // (One type's entries: its files by their names' ending, the others not read.)
    String end = type == null || ALL.equals(type) ? EXT : "_" + slug(type) + EXT;
    for (File f : files) {
      if (!f.getName().endsWith(end)) continue;
      Entry e = cachedRead(f);
      if (e == null) continue;
      if (type == null || ALL.equals(type) || type.equals(e.type)) out.add(e);
    }
    // The names start with the time (to the millisecond), so the newest come first by name.
    Collections.sort(out, (a, b) -> b.file.getName().compareTo(a.file.getName()));
    return out;
  }

  static Entry cachedRead(File f) {
    long mod = f.lastModified();
    Object[] c = READ.get(f.getName());
    if (c != null && ((Long) c[0]).longValue() == mod) return (Entry) c[1];
    if (!f.isFile()) return null;
    Entry e = read(f);
    if (e != null) READ.put(f.getName(), new Object[] {Long.valueOf(mod), e});
    return e;
  }

  static Entry read(File f) {
    String type = "", title = f.getName();
    try (java.io.BufferedReader in = Files.newBufferedReader(f.toPath(), StandardCharsets.UTF_8)) {
      for (int i = 0; i < 3; i++) {
        String line = in.readLine();
        if (line == null) break;
        if (line.startsWith("Type: ")) type = line.substring(6);
        else if (line.startsWith("Title: ")) title = line.substring(7);
      }
    } catch (Exception ex) {
      return null;
    }
    long when = f.lastModified();
    try {
      when = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.ROOT).parse(f.getName().substring(0, 19)).getTime();
    } catch (Exception ex) {
      // the file's time
    }
    return type.isEmpty() ? null : new Entry(f, type, title, when);
  }

  /** The entry's whole text. */
  public static String text(Entry e) {
    try {
      return new String(Files.readAllBytes(e.file.toPath()), StandardCharsets.UTF_8);
    } catch (Exception ex) {
      return "(cannot read " + e.file + ": " + ex.getMessage() + ")";
    }
  }

  /** The entries' texts one after another into `to` (Export). */
  public static void export(List<Entry> entries, File to) throws Exception {
    if (to.getParentFile() != null) to.getParentFile().mkdirs();
    java.io.OutputStream out = new java.io.FileOutputStream(to);
    try {
      write(entries, out);
    } finally {
      out.close();
    }
  }

  /** The entries' texts one after another into `out`, an entry at a time (Export all: hundreds of them held as one text ran the phone out of memory). */
  public static void write(List<Entry> entries, java.io.OutputStream out) throws java.io.IOException {
    java.io.Writer w = new java.io.BufferedWriter(new java.io.OutputStreamWriter(out, StandardCharsets.UTF_8));
    for (Entry e : entries) {
      w.write(BatchLog.shown(text(e)));
      w.write("\n----------------------------------------\n\n");
    }
    w.flush();
  }

  /** The entries' texts one after another, a line between them. */
  public static String joined(List<Entry> entries) {
    StringBuilder sb = new StringBuilder();
    // (A batch log's hidden lines, where its files are, left out.)
    for (Entry e : entries) sb.append(BatchLog.shown(text(e))).append("\n----------------------------------------\n\n");
    return sb.toString();
  }

  /** The name Export suggests: pulsekit-logs-<type>-<time>.txt. */
  public static String exportName(String type) {
    return "pulsekit-logs-" + slug(type == null ? ALL : type) + "-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".txt";
  }

  /** Deletes the entries (Delete); how many went. */
  /** An entry's long-press menu (File > Logs). */
  public static final String OPEN = "Open";
  public static final String DELETE = "Delete";
  public static final String[] ENTRY_MENU = {OPEN, DELETE};

  /** A type tab's long press: "Clear all Program runs logs" (All logs: "Clear all logs"). */
  public static String clearAll(String type) {
    return ALL.equals(type) ? "Clear all logs" : "Clear all " + type + " logs";
  }

  /** Its confirmation: "Delete all 12 Program runs log entries?" */
  public static String clearAllAsk(String type, int n) {
    return "Delete all " + n + (ALL.equals(type) ? "" : " " + type) + " log " + (n == 1 ? "entry" : "entries") + "?";
  }

  /** What deleting said: "Deleted 12 log entries". */
  public static String deleted(int n) {
    return "Deleted " + n + " log " + (n == 1 ? "entry" : "entries");
  }

  public static int delete(List<Entry> entries) {
    int n = 0;
    for (Entry e : entries) {
      fullOf(e.file).delete();
      thumbOf(e.file).delete();
      deleteBeside(e.file);
      if (e.file.delete()) n++;
    }
    return n;
  }

  /** A program run: its arguments, exit code, how long it took and its output. */
  public static File run(String name, List<String> argv, int code, String log, long started) {
    // A run that failed is written even when logging is off (130: stopped with Stop, not a failure).
    boolean failed = code != 0 && code != 130;
    if (!on() && !failed) return null;
    long took = System.currentTimeMillis() - started;
    StringBuilder sb = new StringBuilder();
    sb.append("Program: ").append(name).append('\n');
    sb.append("Arguments:");
    if (argv != null) {
      for (int i = 0; i < argv.size(); i++) {
        // A password or key given as an argument is not written into the log.
        boolean secret = i > 0 && argv.get(i - 1).toLowerCase(Locale.ROOT).matches("--?(.*password.*|api_?key|token|secret)");
        sb.append(' ').append(secret ? "(hidden)" : JavaRun.quoteArg(argv.get(i)));
      }
    }
    sb.append('\n');
    sb.append("Exit code: ").append(code).append('\n');
    sb.append("Took: ").append(took / 1000.0).append(" s\n");
    // vst_render (thousands of files a run) and DK_Tool (DrumMidi on every song): its outcome, files written, failures and the bench and model lines kept, not every line.
    boolean brief = "vst_render.py".equals(name) || DkKits.PROGRAM.equals(name);
    sb.append("Started: ").append(time(started)).append(brief ? "\n\n" : "\n\nOutput:\n").append(brief ? summary(log) : log == null ? "" : log);
    String title = name + (code == 0 ? " finished" : " failed (exit code " + code + ")");
    File f = failed ? put(RUNS, title, sb.toString()) : write(RUNS, title, sb.toString());
    lastRun = f;
    // A long run's whole output kept beside its entry (the entry itself is cut in its middle, for the log viewer):
    // Recover answers reads it from there.
    if (f != null && sb.length() > MAX_CHARS) {
      try {
        java.nio.file.Files.write(fullOf(f).toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
      } catch (Exception ignored) {
        // only the cut entry
      }
    }
    return f;
  }

  /** The whole text of a long entry, beside it ("<entry>.full"): not one of the entries (not .txt). */
  public static final String FULL = ".full";

  static File fullOf(File entry) {
    return new File(entry.getParentFile(), entry.getName() + FULL);
  }

  /** An entry's whole text: the kept full one of a long run, else the entry as it is. */
  public static String fullText(Entry e) {
    File full = e == null || e.file == null ? null : fullOf(e.file);
    if (full != null && full.isFile()) {
      try {
        return new String(Files.readAllBytes(full.toPath()), StandardCharsets.UTF_8);
      } catch (Exception ignored) {
        // the entry's own
      }
    }
    return text(e);
  }

  /** The Program runs entry written last (a SogniChat run's: marked once its answers are saved, so no Recover answers on it). */
  public static volatile File lastRun;

  /** The lines of a long run's output kept in its summary: its outcome, its zips, its bench's and models' steps, what failed. */
  static final java.util.regex.Pattern SUMMARY_KEEP = java.util.regex.Pattern.compile("^\\s*(?:Failed|Succeeded|Runs:|Plugins:|Zip|Zipped|vst_render:|Kits?\\b|Hit model|Cymbal|Leave one out|Learning|==|Stopped|Results zip|Unzip folder|Skipped|Error|Traceback|Wrote .*test beat|Not a number|DK |Note:|Song:)");
  static final int KEEP_MAX = 200, TAIL = 15;

  /** A long run's output as a summary: how many lines, files written and failures, the lines SUMMARY_KEEP names (at most KEEP_MAX), its last lines. */
  public static String summary(String log) {
    String[] lines = log == null ? new String[0] : log.split("\n");
    int wrote = 0, failed = 0;
    List<String> kept = new java.util.ArrayList<String>();
    int more = 0;
    for (String l : lines) {
      String t = l.trim();
      if (t.startsWith("Wrote ") && t.matches("(?i)Wrote .*\\.(?:wav|mp3|flac|ogg)\\b.*")) wrote++;
      if (t.startsWith("Failed")) failed++;
      if (!SUMMARY_KEEP.matcher(l).find()) continue;
      if (kept.size() < KEEP_MAX) kept.add(l);
      else more++;
    }
    StringBuilder sb = new StringBuilder("Summary (the whole output, " + lines.length + " lines, is not kept for this program):\n");
    sb.append("Files written: ").append(wrote).append('\n').append("Failed: ").append(failed).append("\n\nKey lines:\n");
    for (String l : kept) sb.append(l).append('\n');
    if (more > 0) sb.append("\u2026 and ").append(more).append(" more\n");
    sb.append("\nLast lines:\n");
    for (int i = Math.max(0, lines.length - TAIL); i < lines.length; i++) sb.append(lines[i]).append('\n');
    return sb.toString();
  }

  /** An error with its stack trace. */
  public static File error(String what, Throwable error) {
    StringWriter trace = new StringWriter();
    if (error != null) error.printStackTrace(new PrintWriter(trace));
    return write(ERRORS, what + (error == null ? "" : ": " + error), trace.toString());
  }

  /** Pulsekit started: `about` (version, system) and Java's own properties. */
  public static File started(String about) {
    StringBuilder sb = new StringBuilder(about == null ? "" : about.trim() + "\n");
    String[] keys = {"java.version", "java.vendor", "java.vm.name", "os.name", "os.version", "os.arch", "user.dir", "file.encoding"};
    for (String k : keys) if (System.getProperty(k) != null) sb.append(k).append(": ").append(System.getProperty(k)).append('\n');
    Runtime rt = Runtime.getRuntime();
    sb.append("Memory: ").append(rt.maxMemory() / (1024 * 1024)).append(" MB at most, processors: ").append(rt.availableProcessors()).append('\n');
    pruneAll();
    return write(STARTS, "Pulsekit started", sb.toString());
  }

  /** Errors nothing else caught go into the log too (then to what handled them before). */
  public static void catchErrors() {
    final Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
    if (before instanceof Catcher) return;
    Thread.setDefaultUncaughtExceptionHandler(new Catcher(before));
  }

  static final class Catcher implements Thread.UncaughtExceptionHandler {
    final Thread.UncaughtExceptionHandler before;

    Catcher(Thread.UncaughtExceptionHandler before) {
      this.before = before;
    }

    @Override
    public void uncaughtException(Thread thread, Throwable error) {
      try {
        error("Uncaught on thread " + thread.getName(), error);
      } catch (Throwable ignored) {
        // no log
      }
      if (this.before != null) this.before.uncaughtException(thread, error);
      else error.printStackTrace();
    }
  }

  static String time(long ms) {
    return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date(ms));
  }

  static String slug(String type) {
    return type.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
  }

  static String oneLine(String s) {
    return s == null ? "" : s.replace('\n', ' ').replace('\r', ' ');
  }

  private static String cut(String s) {
    if (s.length() <= MAX_CHARS) return s;
    int half = MAX_CHARS / 2;
    return s.substring(0, half) + "\n\n[... " + (s.length() - MAX_CHARS) + " characters left out ...]\n\n" + s.substring(s.length() - half);
  }

  /** The newest KEEP of the type stay. */
  private static void prune(String type) {
    // By the files' names alone (they end in the type and start with the time): reading every entry for each one
    // written, hundreds of them, kept SogniChat's answers waiting.
    File[] files = dir().listFiles();
    if (files == null) return;
    String end = "_" + slug(type) + EXT;
    List<String> names = new ArrayList<String>();
    for (File f : files) if (f.getName().endsWith(end)) names.add(f.getName());
    int keep = keep(type);
    if (names.size() <= keep) return;
    Collections.sort(names, Collections.reverseOrder());
    for (int i = keep; i < names.size(); i++) {
      new File(dir(), names.get(i)).delete();
      new File(dir(), names.get(i) + FULL).delete();
      new File(dir(), names.get(i) + THUMB).delete();
      deleteBeside(new File(dir(), names.get(i)));
      READ.remove(names.get(i));
    }
  }

  /** Every type pruned to KEEP (by the files' names), so a lower KEEP takes the older ones at once (the app's start, File > Logs). */
  public static void pruneAll() {
    File[] files = dir().listFiles();
    if (files == null) return;
    java.util.Map<String, List<String>> byType = new java.util.HashMap<String, List<String>>();
    for (File f : files) {
      String n = f.getName();
      int u = n.lastIndexOf('_');
      if (!n.endsWith(EXT) || u < 0) continue;
      List<String> l = byType.get(n.substring(u));
      if (l == null) byType.put(n.substring(u), l = new ArrayList<String>());
      l.add(n);
    }
    for (java.util.Map.Entry<String, List<String>> t : byType.entrySet()) {
      List<String> names = t.getValue();
      int keep = keepForEnding(t.getKey());
      if (names.size() <= keep) continue;
      Collections.sort(names, Collections.reverseOrder());
      for (int i = keep; i < names.size(); i++) {
        new File(dir(), names.get(i)).delete();
        new File(dir(), names.get(i) + FULL).delete();
        new File(dir(), names.get(i) + THUMB).delete();
        deleteBeside(new File(dir(), names.get(i)));
        READ.remove(names.get(i));
      }
    }
  }

  /** The entries read (by file name, with the time it was last changed): the list asks for hundreds each time it is shown. */
  private static final java.util.Map<String, Object[]> READ = new java.util.concurrent.ConcurrentHashMap<String, Object[]>();
}
