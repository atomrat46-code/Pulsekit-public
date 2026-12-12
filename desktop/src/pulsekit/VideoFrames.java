package pulsekit;

import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Video frames for the VideoFrames program (PyJav's Java menu), which finds this class by name: a
 * program sees only rt.jar, but PyJav puts Pulsekit's own JAR on its class path. VLC (the one the
 * video player uses) reads the frame from the time asked for. The phone has a class of the same name.
 */
public final class VideoFrames {
  private VideoFrames() {}

  /** The video's length in milliseconds (0 when VLC is missing or cannot read it). */
  public static long length(String path) {
    if (!VlcPlayer.available()) return Ffmpeg.length(path);
    VlcPlayer.Probe p = VlcPlayer.probe(new File(path), 64);
    return p == null ? 0 : p.lengthMs;
  }

  /**
   * The frame at `ms` (a negative `ms` counts from the end: -1 is the last frame) as a PNG, at most
   * `maxSide` pixels across (0: up to 4096); null when VLC is missing or gives none.
   */
  public static byte[] frame(String path, long ms, int maxSide) {
    // (No VLC: ffmpeg, when it is installed.)
    if (!VlcPlayer.available()) return Ffmpeg.frame(path, ms, maxSide);
    File video = new File(path);
    long at = ms;
    boolean toEnd = ms < 0;
    if (toEnd) {
      // The last frame: played from a little before the end, the frame shown when it ends.
      long len = length(path);
      if (len <= 0) return null;
      at = Math.max(0, len - 1500);
    }
    VlcPlayer p = null;
    try {
      p = new VlcPlayer(video, true, maxSide > 0 ? maxSide : 4096, String.format(java.util.Locale.ROOT, ":start-time=%.3f", at / 1000.0));
      p.play();
      // The first frame shown from the start time (VLC decodes from the key frame before it up to it).
      BufferedImage frame = null;
      for (int i = 0; i < 400; i++) {
        int state = p.state();
        if (p.screen.frames > 0) {
          frame = p.screen.frame;
          if (!toEnd && (p.timeMs() + 60 >= at || state == VlcPlayer.ENDED)) break;
          if (toEnd && state == VlcPlayer.ENDED) break;
        }
        if (state == VlcPlayer.ERROR || state == VlcPlayer.ENDED && (p.screen.frames == 0 && i > 20 || toEnd)) break;
        Thread.sleep(20);
      }
      if (frame == null) return null;
      p.refreshSize();
      int vw = p.screen.visibleW > 0 ? Math.min(p.screen.visibleW, frame.getWidth()) : frame.getWidth();
      int vh = p.screen.visibleH > 0 ? Math.min(p.screen.visibleH, frame.getHeight()) : frame.getHeight();
      BufferedImage out = frame.getSubimage(0, 0, vw, vh);
      java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
      javax.imageio.ImageIO.write(out, "png", png);
      return png.size() == 0 ? null : png.toByteArray();
    } catch (Exception ex) {
      return null;
    } finally {
      if (p != null) p.release();
    }
  }

  /** ffmpeg, for a computer without VLC (when ffmpeg is installed). */
  static final class Ffmpeg {
    private Ffmpeg() {}

    static Boolean works;

    static boolean available() {
      if (works == null) {
        try {
          Process p = new ProcessBuilder("ffmpeg", "-version").redirectErrorStream(true).start();
          drain(p.getInputStream());
          works = p.waitFor() == 0;
        } catch (Exception ex) {
          works = false;
        }
      }
      return works;
    }

    static byte[] drain(java.io.InputStream in) throws java.io.IOException {
      java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      for (int r; (r = in.read(buf)) > 0;) b.write(buf, 0, r);
      return b.toByteArray();
    }

    static String run(java.util.List<String> cmd) {
      try {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(drain(p.getInputStream()), java.nio.charset.StandardCharsets.UTF_8);
        p.waitFor(60, java.util.concurrent.TimeUnit.SECONDS);
        return out;
      } catch (Exception ex) {
        return "";
      }
    }

    static long length(String path) {
      if (!available()) return 0;
      java.util.regex.Matcher m = java.util.regex.Pattern.compile("Duration: (\\d+):(\\d+):(\\d+)\\.(\\d+)").matcher(run(java.util.Arrays.asList("ffmpeg", "-hide_banner", "-i", path)));
      if (!m.find()) return 0;
      String frac = (m.group(4) + "000").substring(0, 3);
      return ((Long.parseLong(m.group(1)) * 60 + Long.parseLong(m.group(2))) * 60 + Long.parseLong(m.group(3))) * 1000 + Long.parseLong(frac);
    }

    static byte[] frame(String path, long ms, int maxSide) {
      if (!available()) return null;
      File out = null;
      try {
        out = File.createTempFile("pk-frame-", ".png");
        java.util.List<String> cmd = new java.util.ArrayList<String>(java.util.Arrays.asList("ffmpeg", "-hide_banner", "-y"));
        // The last frame: from a second before the end, the last one decoded kept (-update).
        if (ms < 0) cmd.addAll(java.util.Arrays.asList("-sseof", "-1", "-i", path, "-update", "1"));
        else cmd.addAll(java.util.Arrays.asList("-ss", String.format(java.util.Locale.ROOT, "%.3f", ms / 1000.0), "-i", path, "-frames:v", "1"));
        int side = maxSide > 0 ? maxSide : 4096;
        cmd.addAll(java.util.Arrays.asList("-vf", "scale='min(" + side + ",iw)':'min(" + side + ",ih)':force_original_aspect_ratio=decrease", out.getAbsolutePath()));
        run(cmd);
        byte[] png = out.isFile() && out.length() > 0 ? java.nio.file.Files.readAllBytes(out.toPath()) : null;
        return png == null || png.length == 0 ? null : png;
      } catch (Exception ex) {
        return null;
      } finally {
        if (out != null) out.delete();
      }
    }
  }
}
