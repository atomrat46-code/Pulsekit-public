package pulsekit;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Input folders with videos in them: each video's first frame, as a picture, in its place (SogniChat asks about
 * the picture; SogniPedit and SogniVideo take it as their input picture). The frame is read by the platform
 * (`grab`: the phone's MediaMetadataRetriever, the computer's VLC) and kept as "<video>-first-frame.png|jpg"
 * in a folder of its own; a video whose frame cannot be read is left out, said in the run's notes.
 */
public final class FirstFrames {
  private FirstFrames() {}

  /** The video files whose first frame is taken. */
  public static final List<String> VIDEOS = java.util.Arrays.asList("mp4", "mov", "webm", "mkv", "m4v", "avi", "3gp");

  /** The platform's frame reader: a video -> its first frame as PNG or JPEG bytes (null: none). Null: no reader (videos left as they are). */
  public static volatile java.util.function.Function<File, byte[]> grab;
  /** Where the frames are written (the app's cache, else the temp folder). */
  public static volatile File dir;

  /** Each frame's file name -> the video it is from (the logs, Skip already processed: the video's name is kept). */
  public static final java.util.Map<String, String> VIDEO_OF = new java.util.concurrent.ConcurrentHashMap<String, String>();
  /** Each video's path -> its frame's file (read once). */
  static final java.util.Map<String, File> CACHE = new java.util.concurrent.ConcurrentHashMap<String, File>();
  /** The videos whose frame could not be read (not tried again by prepare: a folder run would wait on them forever). */
  static final java.util.Set<String> FAILED = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());

  /** A video's key: its path, date and size (an edited video's frame read again). */
  static String key(File f) {
    return f.getAbsolutePath() + "|" + f.lastModified() + "|" + f.length();
  }

  public static boolean video(String name) {
    if (name == null) return false;
    int dot = name.lastIndexOf('.');
    return dot > 0 && VIDEOS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
  }

  /** Whether videos are taken as their first frame (a reader is there). */
  public static boolean on() {
    return grab != null;
  }

  /** The video's first frame as a picture file (read now, or as read before); null when it cannot be read. */
  public static File frameOf(File video) {
    if (video == null || grab == null) return null;
    File have = CACHE.get(key(video));
    if (have != null && have.isFile()) return have;
    byte[] img;
    try {
      img = grab.apply(video);
    } catch (Throwable ex) {
      img = null;
    }
    if (img == null || img.length == 0) {
      FAILED.add(key(video));
      return null;
    }
    boolean png = img.length > 4 && (img[0] & 0xff) == 0x89 && img[1] == 'P' && img[2] == 'N' && img[3] == 'G';
    File into = dir != null ? dir : new File(System.getProperty("java.io.tmpdir"), "pulsekit-first-frames");
    into.mkdirs();
    File out = new File(into, MediaDir.firstFrameName(video.getName(), png ? "png" : "jpg"));
    try {
      java.nio.file.Files.write(out.toPath(), img);
    } catch (Exception ex) {
      FAILED.add(key(video));
      return null;
    }
    FAILED.remove(key(video));
    CACHE.put(key(video), out);
    VIDEO_OF.put(out.getName(), video.getName());
    return out;
  }

  /** The frames of the videos among `files` read ahead (off the screen's thread: a folder of videos takes a while). How many. */
  public static int prepare(List<File> files) {
    int n = 0;
    if (files == null || grab == null) return 0;
    for (File f : files) if (video(f.getName()) && frameOf(f) != null) n++;
    return n;
  }

  /** How many videos among `files` have no frame read yet (read them off the screen's thread first: prepare). */
  public static int unread(List<File> files) {
    int n = 0;
    if (files == null || grab == null) return 0;
    for (File f : files) {
      File have = video(f.getName()) ? CACHE.get(key(f)) : null;
      if (video(f.getName()) && (have == null || !have.isFile()) && !FAILED.contains(key(f))) n++;
    }
    return n;
  }

  /** `files` with each video replaced by its first frame; the videos with no frame left out (said in `notes`). */
  public static List<File> replaced(List<File> files, List<String> notes) {
    List<File> out = new ArrayList<File>();
    if (files == null) return out;
    int framed = 0;
    List<String> missed = new ArrayList<String>();
    for (File f : files) {
      if (!video(f.getName()) || grab == null) {
        out.add(f);
        continue;
      }
      File frame = frameOf(f);
      if (frame == null) missed.add(f.getName());
      else {
        out.add(frame);
        framed++;
      }
    }
    if (notes != null && framed > 0) notes.add("Note: " + framed + " video" + (framed == 1 ? "" : "s") + " taken as " + (framed == 1 ? "its" : "their") + " first frame");
    if (notes != null && !missed.isEmpty()) notes.add("Note: could not read the first frame of " + String.join(", ", missed) + ": left out");
    return out;
  }

  /** A file's name as the folder has it: a frame's is its video's ("clip-first-frame.png" -> "clip.mp4"). */
  public static String original(String name) {
    String v = name == null ? null : VIDEO_OF.get(name);
    return v != null ? v : name;
  }
}
