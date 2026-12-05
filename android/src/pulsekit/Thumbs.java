package pulsekit;

/**
 * Thumbnails for the Avatar_Thumbs program and the Avatar editor, found by name as VideoFrames is: a picture
 * shrunk (Android's decoder) to at most `max` pixels across, as a JPEG; a video's first frame likewise. The
 * desktop has a class of the same name (ImageIO).
 */
public final class Thumbs {
  private Thumbs() {}

  public static byte[] thumb(String path, int max) {
    try {
      if (path == null) return null;
      int m = max <= 0 ? 256 : max;
      android.graphics.Bitmap bm;
      if (FirstFrames.video(path)) {
        byte[] png = VideoFrames.frame(path, 0, m);
        if (png == null) return null;
        bm = android.graphics.BitmapFactory.decodeByteArray(png, 0, png.length);
      } else {
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeFile(path, o);
        if (o.outWidth <= 0 || o.outHeight <= 0) return null;
        int s = 1;
        while (o.outWidth / (s * 2) >= m && o.outHeight / (s * 2) >= m) s *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = s;
        bm = android.graphics.BitmapFactory.decodeFile(path, o);
      }
      if (bm == null) return null;
      float k = Math.min(1f, m / (float) Math.max(bm.getWidth(), bm.getHeight()));
      if (k < 1f) bm = android.graphics.Bitmap.createScaledBitmap(bm, Math.max(1, Math.round(bm.getWidth() * k)), Math.max(1, Math.round(bm.getHeight() * k)), true);
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out);
      return out.toByteArray();
    } catch (Throwable t) {
      return null;
    }
  }
}
