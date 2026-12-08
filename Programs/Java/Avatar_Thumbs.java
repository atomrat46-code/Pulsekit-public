import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Avatar_Thumbs: small JPEG thumbnails of avatar, action, background and autosend pictures (a video: its
 * first frame), each linked to its full-size original in thumbs.txt (thumb, original's path, type), which
 * the Avatar editor reads. Input: a picture or video, a folder, or a list of paths (a batch log's files).
 *
 * Usage: java Avatar_Thumbs <picture|video|folder> [--list paths.txt] [--subfolders] [--types avatar,action,background,autosend,random_avatar,other] [--size N] [--outdir <folder>] [--playlist] [--to_playlist <name>]
 *
 *   <picture|video|folder>  one file, or every picture and video in the folder.
 *   --list paths.txt        a file of paths, one a line (a batch log's files): those, instead of or besides the input.
 *   --subfolders            the folder's subfolders too.
 *   --types a,b             only these types (by the name: _Avatar, _Action, _Background, _autosend, random_avatar; else other).
 *   --size N                the thumbnails' largest side in pixels (default 256).
 *   --outdir <folder>       where the thumbnails and thumbs.txt go (default: beside PyJav's other output).
 *   --playlist              also Avatar_Thumbs.m3u, the thumbnails as a playlist (the Media browser opens it).
 *   --to_playlist <name>    in Pulsekit: the thumbnails added to its playlist of that name (made when new).
 *
 * In a chain (Utils > Chaining) it runs once on all the step's pictures, and the next step gets the
 * original pictures, not the thumbnails.
 *
 * Inside Pulsekit the pictures are read by the app (Android's decoder, ImageIO on the desktop); elsewhere by ImageIO.
 */
public final class Avatar_Thumbs {
  private Avatar_Thumbs() {}

  static final String USAGE = "Usage: java Avatar_Thumbs <picture|video|folder> [--list paths.txt] [--subfolders] [--types avatar,action,background,autosend,random_avatar,other] [--size N] [--outdir <folder>] [--playlist] [--to_playlist <name>]";
  static final String[] TYPES = {"avatar", "action", "background", "autosend", "random_avatar", "other"};

  public static void main(String[] args) throws Exception {
    int code = run(args);
    if (code != 0 && System.getProperty("pulsekit.work") == null) System.exit(code);
  }

  /** A file's type by its name. */
  static String type(String name) {
    String n = name.toLowerCase(Locale.ROOT);
    if (n.contains("random_avatar") || n.contains("random avatar")) return "random_avatar";
    if (n.contains("_autosend")) return "autosend";
    if (n.contains("_avatar")) return "avatar";
    if (n.contains("_action")) return "action";
    if (n.contains("_background")) return "background";
    return "other";
  }

  static boolean picture(String name) {
    return name.toLowerCase(Locale.ROOT).matches(".+\\.(png|jpe?g|webp|bmp|gif)");
  }

  static boolean video(String name) {
    return name.toLowerCase(Locale.ROOT).matches(".+\\.(mp4|m4v|mov|webm|mkv|3gp)");
  }

  static void collect(File dir, boolean deep, List<File> out) {
    File[] fs = dir.listFiles();
    if (fs == null) return;
    java.util.Arrays.sort(fs);
    for (File f : fs) {
      if (f.isDirectory()) {
        if (deep) collect(f, true, out);
      } else if (picture(f.getName()) || video(f.getName())) out.add(f);
    }
  }

  static int run(String[] args) throws Exception {
    String input = null, list = null, outdir = null, toPlaylist = null;
    boolean deep = false, playlist = false;
    int size = 256;
    List<String> types = new ArrayList<String>();
    try {
      for (int i = 0; i < args.length; i++) {
        String a = args[i];
        if (a.equals("--list") && i + 1 < args.length) list = args[++i];
        else if (a.equals("--subfolders")) deep = true;
        else if (a.equals("--types") && i + 1 < args.length) {
          for (String t : args[++i].split("[,; ]+")) if (t.trim().length() > 0) types.add(t.trim().toLowerCase(Locale.ROOT));
        } else if (a.equals("--size") && i + 1 < args.length) size = Integer.parseInt(args[++i].trim());
        else if (a.equals("--outdir") && i + 1 < args.length) outdir = args[++i];
        else if (a.equals("--playlist")) playlist = true;
        else if (a.equals("--to_playlist") && i + 1 < args.length) toPlaylist = args[++i].trim();
        else if (a.startsWith("--")) {
          System.out.println("Failed: unknown switch " + a);
          System.out.println(USAGE);
          return 2;
        } else if (input == null) input = a;
      }
    } catch (NumberFormatException ex) {
      System.out.println("Failed: --size takes a number of pixels");
      return 2;
    }
    for (String t : types) {
      if (!java.util.Arrays.asList(TYPES).contains(t)) {
        System.out.println("Failed: --types takes avatar, action, background, autosend, random_avatar or other, not " + t);
        return 2;
      }
    }
    List<File> files = new ArrayList<File>();
    if (input != null && input.trim().length() > 0) {
      File in = new File(input.trim());
      if (in.isDirectory()) collect(in, deep, files);
      else if (in.isFile()) files.add(in);
      else {
        System.out.println("Failed: " + input + " is not there");
        return 1;
      }
    }
    if (list != null) {
      File lf = new File(list.trim());
      if (!lf.isFile()) {
        System.out.println("Failed: the list " + list + " is not there");
        return 1;
      }
      String text = new String(java.nio.file.Files.readAllBytes(lf.toPath()), "UTF-8");
      for (String line : text.split("\r?\n")) {
        String p = line.trim();
        if (p.length() == 0 || p.startsWith("#")) continue;
        File f = new File(p);
        if (f.isFile() && (picture(f.getName()) || video(f.getName()))) files.add(f);
        else System.out.println("Not there (left out): " + p);
      }
    }
    if (files.isEmpty()) {
      System.out.println("Failed: no pictures or videos to make thumbnails of");
      System.out.println(USAGE);
      return 2;
    }
    String work = System.getProperty("pulsekit.work");
    File out = outdir != null && outdir.trim().length() > 0 ? new File(outdir.trim()) : work != null && work.length() > 0 ? new File(work) : new File(".");
    if (!out.isDirectory() && !out.mkdirs()) {
      System.out.println("Failed: could not make " + out.getPath());
      return 1;
    }
    Maker maker = maker();
    System.out.println("Avatar_Thumbs: " + files.size() + " file" + (files.size() == 1 ? "" : "s") + ", read by " + maker.name());
    StringBuilder index = new StringBuilder("# thumb\toriginal\ttype\n");
    StringBuilder m3u = new StringBuilder("#EXTM3U\n");
    int made = 0, failed = 0, skipped = 0;
    List<String> madePaths = new ArrayList<String>();
    java.util.Map<String, Integer> byType = new java.util.TreeMap<String, Integer>();
    for (File f : files) {
      String t = type(f.getName());
      if (!types.isEmpty() && !types.contains(t)) {
        skipped++;
        continue;
      }
      byte[] jpg = maker.thumb(f.getAbsolutePath(), size);
      if (jpg == null || jpg.length == 0) {
        System.out.println("Could not read " + f.getName());
        failed++;
        continue;
      }
      String name = f.getName().replaceAll("\\.[A-Za-z0-9]{1,5}$", "") + "_thumb.jpg";
      File to = new File(out, name);
      FileOutputStream fos = new FileOutputStream(to);
      try {
        fos.write(jpg);
      } finally {
        fos.close();
      }
      index.append(name).append('\t').append(f.getAbsolutePath()).append('\t').append(t).append('\n');
      madePaths.add(to.getAbsolutePath());
      m3u.append(name).append('\n');
      Integer n = byType.get(t);
      byType.put(t, n == null ? 1 : n + 1);
      System.out.println("Wrote " + name + " (" + t + ", " + jpg.length / 1024 + " KB) from " + f.getName());
      made++;
    }
    if (made == 0) {
      System.out.println("Failed: no thumbnails made" + (skipped > 0 ? " (" + skipped + " not of the types asked)" : ""));
      return 1;
    }
    write(new File(out, "thumbs.txt"), index.toString());
    System.out.println("Wrote thumbs.txt (each thumbnail with its original)");
    if (playlist) {
      write(new File(out, "Avatar_Thumbs.m3u"), m3u.toString());
      System.out.println("Wrote Avatar_Thumbs.m3u");
    }
    if (toPlaylist != null && toPlaylist.length() > 0) System.out.println("Playlist: " + toPlaylist(toPlaylist, madePaths));
    System.out.println("Succeeded: " + made + " thumbnail" + (made == 1 ? "" : "s") + " " + byType + (failed > 0 ? ", " + failed + " could not be read" : "")
        + (skipped > 0 ? ", " + skipped + " of other types left out" : ""));
    return 0;
  }

  /** The thumbnails into Pulsekit's playlist `name` (its Playlist class, by reflection); what it says. */
  static String toPlaylist(String name, List<String> paths) {
    try {
      ClassLoader cl = Thread.currentThread().getContextClassLoader();
      if (cl == null) cl = Avatar_Thumbs.class.getClassLoader();
      java.lang.reflect.Method m = Class.forName("pulsekit.Playlist", true, cl).getMethod("addFromProgram", String.class, List.class);
      return String.valueOf(m.invoke(null, name, paths));
    } catch (Throwable ex) {
      return "not added to " + name + " (only inside Pulsekit)";
    }
  }

  static void write(File f, String text) throws Exception {
    FileOutputStream fos = new FileOutputStream(f);
    try {
      fos.write(text.getBytes("UTF-8"));
    } finally {
      fos.close();
    }
  }

  /** What makes the thumbnails: Pulsekit's own class, or ImageIO. */
  interface Maker {
    String name();

    byte[] thumb(String path, int max);
  }

  static Maker maker() {
    try {
      ClassLoader cl = Thread.currentThread().getContextClassLoader();
      if (cl == null) cl = Avatar_Thumbs.class.getClassLoader();
      final java.lang.reflect.Method m = Class.forName("pulsekit.Thumbs", true, cl).getMethod("thumb", String.class, int.class);
      return new Maker() {
        public String name() {
          return "Pulsekit";
        }

        public byte[] thumb(String path, int max) {
          try {
            return (byte[]) m.invoke(null, path, Integer.valueOf(max));
          } catch (Exception ex) {
            return null;
          }
        }
      };
    } catch (Throwable notInApp) {
      // ImageIO below
    }
    return new Maker() {
      public String name() {
        return "ImageIO";
      }

      public byte[] thumb(String path, int max) {
        try {
          if (video(path)) return null;
          Class<?> io = Class.forName("javax.imageio.ImageIO");
          Object img = io.getMethod("read", File.class).invoke(null, new File(path));
          if (img == null) return null;
          Class<?> bi = Class.forName("java.awt.image.BufferedImage");
          int w = ((Integer) bi.getMethod("getWidth").invoke(img)).intValue(), h = ((Integer) bi.getMethod("getHeight").invoke(img)).intValue();
          double k = Math.min(1.0, max / (double) Math.max(w, h));
          int tw = Math.max(1, (int) Math.round(w * k)), th = Math.max(1, (int) Math.round(h * k));
          Object small = bi.getConstructor(int.class, int.class, int.class).newInstance(Integer.valueOf(tw), Integer.valueOf(th), Integer.valueOf(1));
          Object g = bi.getMethod("createGraphics").invoke(small);
          Class<?> gc = Class.forName("java.awt.Graphics");
          gc.getMethod("drawImage", Class.forName("java.awt.Image"), int.class, int.class, int.class, int.class, Class.forName("java.awt.image.ImageObserver"))
              .invoke(g, img, Integer.valueOf(0), Integer.valueOf(0), Integer.valueOf(tw), Integer.valueOf(th), null);
          gc.getMethod("dispose").invoke(g);
          java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
          io.getMethod("write", Class.forName("java.awt.image.RenderedImage"), String.class, java.io.OutputStream.class).invoke(null, small, "jpg", bytes);
          return bytes.toByteArray();
        } catch (Throwable t) {
          return null;
        }
      }
    };
  }
}
