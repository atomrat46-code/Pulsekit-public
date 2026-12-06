package pulsekit;

/**
 * Thumbnails for the Avatar_Thumbs program and the Avatar editor, found by name as VideoFrames is: a picture
 * shrunk (ImageIO) to at most `max` pixels across, as a JPEG; a video's first frame likewise (VideoFrames).
 */
public final class Thumbs {
  private Thumbs() {}

  public static byte[] thumb(String path, int max) {
    try {
      if (path == null) return null;
      int m = max <= 0 ? 256 : max;
      java.awt.image.BufferedImage in;
      if (FirstFrames.video(path)) {
        byte[] png = VideoFrames.frame(path, 0, m);
        if (png == null) return null;
        in = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
      } else in = javax.imageio.ImageIO.read(new java.io.File(path));
      if (in == null) return null;
      double k = Math.min(1.0, m / (double) Math.max(in.getWidth(), in.getHeight()));
      int w = Math.max(1, (int) Math.round(in.getWidth() * k)), h = Math.max(1, (int) Math.round(in.getHeight() * k));
      java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
      java.awt.Graphics2D g = out.createGraphics();
      g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      g.drawImage(in, 0, 0, w, h, null);
      g.dispose();
      java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
      javax.imageio.ImageIO.write(out, "jpg", bytes);
      return bytes.toByteArray();
    } catch (Throwable t) {
      return null;
    }
  }
}
