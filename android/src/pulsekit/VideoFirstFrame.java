package pulsekit;

import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;

/** A video's first frame as JPEG bytes (FirstFrames.grab on the phone); null when it cannot be read. */
final class VideoFirstFrame {
    private VideoFirstFrame() {}

    /** A video's last frame as JPEG bytes (Extract last frame); null when it cannot be read. */
    static byte[] lastJpeg(java.io.File video) {
        MediaMetadataRetriever media = new MediaMetadataRetriever();
        try {
            media.setDataSource(video.getAbsolutePath());
            String d = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            long ms = d == null ? 0 : Long.parseLong(d.trim());
            Bitmap frame = null;
            // (A frame just before the end: the very end is often past the last one.)
            for (long back : new long[] {40, 120, 400, 1000}) {
                if (frame != null || ms <= back) break;
                frame = media.getFrameAtTime((ms - back) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST);
            }
            if (frame == null) frame = media.getFrameAtTime(Math.max(0, ms - 1) * 1000L, MediaMetadataRetriever.OPTION_PREVIOUS_SYNC);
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
