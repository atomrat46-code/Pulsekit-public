package pulsekit;

import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;

/** A video's first frame as JPEG bytes (FirstFrames.grab on the phone); null when it cannot be read. */
final class VideoFirstFrame {
    private VideoFirstFrame() {}

    static byte[] jpeg(java.io.File video) {
        MediaMetadataRetriever media = new MediaMetadataRetriever();
        try {
            media.setDataSource(video.getAbsolutePath());
            Bitmap frame = media.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (frame == null) frame = media.getFrameAtTime();
            if (frame == null) return null;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            frame.compress(Bitmap.CompressFormat.JPEG, 92, out);
            return out.size() == 0 ? null : out.toByteArray();
        } catch (Throwable ex) {
            return null;
        } finally {
            try {
                media.release();
            } catch (Throwable ignored) {
                // released
            }
        }
    }
}
