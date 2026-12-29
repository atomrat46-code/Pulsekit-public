package pulsekit;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.media.MediaPlayer;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;
import java.util.ArrayList;
import java.util.List;

/**
 * After a run that made a video (SogniVideo's clip, a SogniChat tool result): a dialog plays it,
 * with Play/Pause, Stop (back to the start), Mute and a volume slider. The file is already kept
 * (Downloads or the program files folder); the dialog plays a copy in the app's cache, which is
 * replaced by the next video.
 */
final class VideoOffer {
    /** Video ready shown last (its Stop run hidden when the run is over). */
    static AlertDialog lastReady;

    /** The player's state: the last dialog's, for the tests too. */
    static final class Player {
        /** ReRender (a film script's video), or null. */
        Runnable rerender;
        VideoView view;
        MediaPlayer media;
        boolean playing;
        boolean muted;
        int volume = 100;
        TextView play;
        TextView mute;
        TextView level;
        /** "00:12 / 00:30": where the clip is, while the dialog shows. */
        TextView clock;
        boolean open;

        void tick() {
            if (!open || clock == null || view == null) return;
            int at = 0, all = 0;
            try {
                at = view.getCurrentPosition();
                all = view.getDuration();
            } catch (Exception ignored) {
                // not ready yet
            }
            clock.setText(FileSets.mixTime(at) + " / " + FileSets.mixTime(Math.max(0, all)));
            clock.postDelayed(this::tick, 250);
        }

        /** The dialog's window and the app's: the screen is kept on while it plays. */
        android.view.Window window;
        android.view.Window appWindow;

        void awake() {
            MediaBrowser.screenOn(window, playing);
            MediaBrowser.screenOn(appWindow, playing);
        }

        /** The volume MediaPlayer is given: none when muted, else the slider's share. */
        float gain() {
            return muted ? 0f : volume / 100f;
        }

        void applyVolume() {
            if (media != null) {
                try {
                    media.setVolume(gain(), gain());
                } catch (IllegalStateException ignored) {
                    // Released: the dialog is closing.
                }
            }
            if (level != null) level.setText(muted ? "muted" : volume + "%");
        }

        void playPause() {
            if (playing) {
                view.pause();
                playing = false;
            } else {
                view.start();
                playing = true;
            }
            play.setText(playing ? "Pause" : "Play");
            awake();
        }

        void stop() {
            view.pause();
            view.seekTo(0);
            playing = false;
            play.setText("Play");
            awake();
        }

        /** The clip's size: with its name, how the favourites and groups know it. */
        long clipSize;

        /** The Video ready dialog. */
        AlertDialog dialog;
        /** The long press's menu (for the tests). */
        AlertDialog menu;
        /** Where the last extracted frame was saved (for the tests). */
        String extracted;
        /** Opened from another screen (Downloads' Preview): a frame taken on as a reference closes it, Return opens it again. */
        RefImages.From from;

        /** Long press: paused, then Extract frame, Capture frame and process as a reference, Add to favourites, Add to group. */
        void frameMenu(final MainActivity app, final String path, final String clipName) {
            if (playing) playPause();
            final int ms = Math.max(0, view.getCurrentPosition());
            String[] base = TagDialogs.withUseLast(app, new String[] {"Extract frame", "Capture frame and process as a reference", PictureOffer.isFavourite(app, clipName, clipSize) ? FileFavourites.REMOVE_SHORT : FileFavourites.ADD_SHORT, FileGroups.ADD,
                MediaTags.ADD_TAG, MediaTags.ADD_CATEGORY, Playlist.ADD, FULL_SCREEN, VideoUp.BUTTON, VideoUp.EXTEND}, ReadyRecent.VIDEO);
            // A film script's video: ReRender, last.
            if (rerender != null) {
                base = java.util.Arrays.copyOf(base, base.length + 1);
                base[base.length - 1] = RERENDER;
            }
            final String[] frameItems = base;
            lastFrameItems = frameItems;
            menu = new AlertDialog.Builder(app)
                .setTitle("Frame at " + FileSets.mixTime(ms))
                .setItems(frameItems, (d, w) -> {
                    String it = frameItems[w];
                    if (it.equals(RERENDER) && rerender != null) rerender.run();
                    else if (it.equals(FULL_SCREEN)) fullScreen(app, path, ms);
                    else if (it.equals(VideoUp.EXTEND)) {
                        // Extend: SogniJoin with the clip (its Params open).
                        try {
                            byte[] data = java.nio.file.Files.readAllBytes(new java.io.File(path).toPath());
                            if (dialog != null && dialog.isShowing()) dialog.dismiss();
                            VideoUp.start(app, VideoUp.EXTEND_PROGRAM, clipName, data, null, null);
                        } catch (Exception ex) {
                            app.setNow("Could not read " + clipName);
                        }
                    }
                    else if (it.equals(VideoUp.BUTTON)) {
                        // Upscale: SogniVideoUpscale with the clip (its Params open).
                        try {
                            byte[] data = java.nio.file.Files.readAllBytes(new java.io.File(path).toPath());
                            if (dialog != null && dialog.isShowing()) dialog.dismiss();
                            VideoUp.start(app, clipName, data, null, null);
                        } catch (Exception ex) {
                            app.setNow("Could not read " + clipName);
                        }
                    }
                    else if (it.equals(Playlist.ADD)) PlaylistScreen.addReady(app, clipName, null, new java.io.File(path));
                    else if (w < 2) extractFrame(app, path, clipName, ms, w == 1);
                    else if (w == 2) PictureOffer.toggleFavourite(app, clipName, clipSize);
                    else if (it.equals(FileGroups.ADD)) GroupDialogs.addTo(app, PictureOffer.groupKeys(app, clipName, clipSize), clipName, null, ReadyRecent.VIDEO);
                    else if (it.equals(MediaTags.ADD_TAG)) TagDialogs.tags(app, clipName, clipSize, null, ReadyRecent.VIDEO);
                    else if (it.startsWith(ReadyRecent.USE_LAST)) TagDialogs.useLast(app, clipName, clipSize, ReadyRecent.VIDEO);
                    else if (it.equals(ReadyRecent.USE_ALL)) TagDialogs.useAll(app, clipName, clipSize, ReadyRecent.VIDEO, null, new java.io.File(path));
                    else TagDialogs.category(app, clipName, clipSize, null, ReadyRecent.VIDEO);
                })
                .setNegativeButton("Cancel", null)
                .show();
        }

        /**
         * The frame at `ms` as a PNG in Downloads' SC folder (clip-0m12s345.png), then shown in
         * Picture ready; with `process`, straight into Process as a reference (the program, its
         * prompt and Reference file 1 or 2), the video closed. Read and written off the main thread.
         */
        void extractFrame(final MainActivity app, final String path, final String clipName, final int ms, final boolean process) {
            app.setNow("Extracting the frame at " + FileSets.mixTime(ms) + "\u2026");
            final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
            new Thread(() -> {
                String said;
                byte[] png = null;
                String name = MediaDir.frameName(clipName, ms);
                android.media.MediaMetadataRetriever media = new android.media.MediaMetadataRetriever();
                try {
                    media.setDataSource(path);
                    android.graphics.Bitmap frame = media.getFrameAtTime(ms * 1000L, android.media.MediaMetadataRetriever.OPTION_CLOSEST);
                    if (frame == null) frame = media.getFrameAtTime(ms * 1000L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                    if (frame == null) throw new java.io.IOException("the phone gave no picture at " + FileSets.mixTime(ms));
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    frame.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
                    png = out.toByteArray();
                    String where = MediaBrowser.saveInto(app, new String[] {"", MediaBrowser.DOWNLOADS}, MediaDir.FRAMES_DIR, name, "image/png", png);
                    extracted = where;
                    said = "Saved the frame as " + where;
                } catch (Throwable ex) {
                    said = "Could not extract the frame: " + (ex.getMessage() == null ? ex.toString() : ex.getMessage());
                } finally {
                    try {
                        media.release();
                    } catch (Exception ignored) {}
                }
                final String shown = said;
                final byte[] made = png;
                main.post(() -> {
                    app.setNow(shown);
                    android.widget.Toast.makeText(app, shown, android.widget.Toast.LENGTH_SHORT).show();
                    if (made == null) return;
                    if (process) {
                        // As a reference: one that needs upscaling is asked Upscale first, Use as it is or Cancel.
                        if (dialog != null) dialog.dismiss();
                        RefImages.offer(app, name, made, from);
                        return;
                    }
                    List<JavaRun.FileOut> files = new ArrayList<JavaRun.FileOut>();
                    files.add(new JavaRun.FileOut(name, made));
                    RefImages.next = from;
                    PictureOffer.offer(app, new JavaRun.Result("Succeeded: " + name, files, 0));
                });
            }, "pulsekit-video-frame").start();
        }

        /** Full screen preview shown last, and its controls (shown while paused), for the tests. */
        android.app.Dialog full;
        android.view.View fullControls;
        /** The Video ready dialog's volume slider (the full screen one moves it too). */
        SeekBar volumeBar;

        /**
         * Full screen preview: the clip on the whole screen from where it is. A tap plays or pauses it;
         * paused, Loop video, Mute and the volume show at the bottom (hidden while it plays); a long
         * press (or Back) goes back to Video ready, which goes on from where it was left.
         */
        void fullScreen(final MainActivity app, String path, int ms) {
            final android.app.Dialog d = new android.app.Dialog(app, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
            final VideoView big = new VideoView(app);
            big.setTag("video-offer:full");
            android.widget.FrameLayout frame = new android.widget.FrameLayout(app);
            frame.setBackgroundColor(android.graphics.Color.BLACK);
            android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-1, -1, android.view.Gravity.CENTER);
            frame.addView(big, lp);
            final MediaPlayer[] fm = new MediaPlayer[1];
            final boolean[] loop = {app.getSharedPreferences(PREFS, 0).getBoolean(FULL_LOOP, false)};
            // Paused: Loop video, Mute and the volume at the bottom.
            final LinearLayout controls = app.row();
            controls.setTag("video-offer:full-controls");
            controls.setBackgroundColor(0xaa000000);
            controls.setPadding(app.dp(12), app.dp(8), app.dp(12), app.dp(8));
            controls.setGravity(android.view.Gravity.CENTER_VERTICAL);
            final android.widget.CheckBox loopBox = new android.widget.CheckBox(app);
            loopBox.setText("Loop video");
            loopBox.setTag("video-offer:full-loop");
            loopBox.setChecked(loop[0]);
            loopBox.setOnCheckedChangeListener((b, now) -> {
                loop[0] = now;
                try {
                    if (fm[0] != null) fm[0].setLooping(now);
                } catch (IllegalStateException ignored) {
                    // closing
                }
                app.getSharedPreferences(PREFS, 0).edit().putBoolean(FULL_LOOP, now).apply();
            });
            controls.addView(loopBox);
            final TextView level = app.text(muted ? "muted" : volume + "%", 13, false);
            level.setTag("video-offer:full-level");
            level.setMinWidth(app.dp(52));
            final Runnable sound = () -> {
                try {
                    if (fm[0] != null) fm[0].setVolume(gain(), gain());
                } catch (IllegalStateException ignored) {
                    // closing
                }
                level.setText(muted ? "muted" : volume + "%");
            };
            final TextView fullMute = app.pill(muted ? "Unmute" : "Mute", muted, null);
            fullMute.setTag("video-offer:full-mute");
            fullMute.setOnClickListener(v -> {
                toggleMute(app);
                fullMute.setText(muted ? "Unmute" : "Mute");
                app.paintChip(fullMute, muted);
                sound.run();
            });
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
            mlp.leftMargin = app.dp(8);
            controls.addView(fullMute, mlp);
            SeekBar bar = new SeekBar(app);
            bar.setMax(100);
            bar.setProgress(volume);
            bar.setTag("video-offer:full-volume");
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar s, int value, boolean fromUser) {
                    volume = value;
                    if (volumeBar != null) volumeBar.setProgress(value);
                    applyVolume();
                    sound.run();
                }

                @Override
                public void onStartTrackingTouch(SeekBar s) {}

                @Override
                public void onStopTrackingTouch(SeekBar s) {}
            });
            controls.addView(bar, new LinearLayout.LayoutParams(0, -2, 1f));
            controls.addView(level);
            controls.setVisibility(android.view.View.GONE);
            frame.addView(controls, new android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM));
            fullControls = controls;
            final Runnable paint = () -> controls.setVisibility(big.isPlaying() ? android.view.View.GONE : android.view.View.VISIBLE);
            d.setContentView(frame);
            big.setOnPreparedListener(mp -> {
                fm[0] = mp;
                try {
                    mp.setVolume(gain(), gain());
                    mp.setLooping(loop[0]);
                } catch (IllegalStateException ignored) {
                    // closing
                }
                big.seekTo(ms);
                big.start();
                paint.run();
            });
            big.setOnCompletionListener(mp -> paint.run());
            // A tap plays or pauses it; a long press goes back to Video ready.
            final android.view.GestureDetector gestures = new android.view.GestureDetector(app, new android.view.GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onDown(android.view.MotionEvent e) {
                    return true;
                }

                @Override
                public boolean onSingleTapUp(android.view.MotionEvent e) {
                    if (big.isPlaying()) big.pause();
                    else big.start();
                    paint.run();
                    return true;
                }

                @Override
                public void onLongPress(android.view.MotionEvent e) {
                    d.dismiss();
                }
            });
            android.view.View.OnTouchListener touch = (v, ev) -> gestures.onTouchEvent(ev);
            big.setOnTouchListener(touch);
            frame.setOnTouchListener(touch);
            d.setOnDismissListener(x -> {
                int at = 0;
                try {
                    at = big.getCurrentPosition();
                } catch (Exception ignored) {
                    // not started
                }
                fm[0] = null;
                big.stopPlayback();
                MediaBrowser.portraitAgain(app);
                if (view != null && at > 0) view.seekTo(at);
                MediaBrowser.screenOn(d.getWindow(), false);
            });
            big.setVideoPath(path);
            full = d;
            // Turned sideways, a wide clip fills the screen.
            MediaBrowser.mayTurn(app);
            d.show();
            MediaBrowser.screenOn(d.getWindow(), true);
        }

        void toggleMute(MainActivity app) {
            muted = !muted;
            mute.setText(muted ? "Unmute" : "Mute");
            app.paintChip(mute, muted);
            applyVolume();
            // The next Video ready starts muted or not, as this one was left.
            app.getSharedPreferences(PREFS, 0).edit().putBoolean(MUTED, muted).apply();
        }
    }

    static Player last;
    /** The long press's item: the clip on the whole screen. */
    static final String FULL_SCREEN = "Full screen preview";
    static final String PREFS = "video-ready";
    static final String MUTED = "muted";
    /** The volume slider, as the last Video ready was left (0-100). */
    static final String VOLUME = "volume";
    /** The full screen preview's Loop video, as it was left. */
    static final String FULL_LOOP = "full-loop";

    private VideoOffer() {}

    static boolean isVideo(String name) {
        return name != null && name.toLowerCase().matches(".+\\.(mp4|m4v|webm|mov)");
    }

    /** Shows the run's first video; false when it made none. */
    static final String RERENDER = "ReRender";
    /** The long press menu's items shown last (the tests). */
    static String[] lastFrameItems;

    /** ReRender for the next offer (a film script's video opened from its entry), taken by it; null: none. */
    static Runnable rerenderNext;
    /** Script and Picture for the next offer (a film script's video): its film script's text, the picture it was made from. */
    static Runnable scriptNext, pictureNext;
    static final String SCRIPT = "Script", PICTURE = "Picture";

    static boolean offer(final MainActivity app, final JavaRun.Result result) {
        final Runnable rerender = rerenderNext;
        rerenderNext = null;
        final Runnable script = scriptNext, picture = pictureNext;
        scriptNext = null;
        pictureNext = null;
        if (result == null || result.files == null) return false;
        List<JavaRun.FileOut> videos = new ArrayList<JavaRun.FileOut>();
        for (JavaRun.FileOut f : result.files) if (isVideo(f.name) && f.bytes != null && f.bytes.length > 0) videos.add(f);
        if (videos.isEmpty()) return false;
        JavaRun.FileOut clip = videos.get(0);
        // The run's own clip (its "Succeeded:" line): the first of its variations.
        String named = null;
        for (String line : String.valueOf(result.log).split("\n")) if (line.trim().startsWith("Succeeded: ")) named = line.trim().substring(11).trim();
        for (JavaRun.FileOut f : videos) if (named != null && f.name.equals(named)) clip = f;
        // A joined clip (SogniVideo's Join with this video) is the one to watch.
        for (JavaRun.FileOut f : videos) if (f.name.toLowerCase().matches(".+-merged(\\(\\d+\\))?\\.mp4")) clip = f;
        final String path = cacheCopy(app, clip.name, clip.bytes);
        if (path == null) return false;
        // A film script's Render: this video linked to its script's log entry (where it was saved).
        String saved = ArtJava.savedAddress(clip.name);
        ReadyBack.videoMade(clip.name, saved == null ? "" : saved);
        final Player p = new Player();
        p.rerender = rerender;
        p.from = RefImages.take();
        last = p;
        LinearLayout col = app.col();
        col.setPadding(app.dp(12), app.dp(8), app.dp(12), app.dp(8));
        // Opened from a batch log: Previous and Next go through its pictures and videos.
        final android.app.Dialog[] self = {null};
        PictureOffer.navRow(app, col, self);
        String others = videos.size() > 1 ? " (+" + (videos.size() - 1) + " more in Downloads)" : "";
        TextView name = app.text(clip.name + ", " + (clip.bytes.length / 1024) + " KB" + others, 13, false);
        name.setPadding(0, 0, 0, app.dp(6));
        col.addView(name);
        col.addView(ReadySave.row(app, clip.name, null, new java.io.File(path)));
        p.view = new VideoView(app);
        p.view.setTag("video-offer:view");
        // Muted or not as the last Video ready was left.
        p.muted = app.getSharedPreferences(PREFS, 0).getBoolean(MUTED, false);
        // And at the volume it was left at.
        p.volume = Math.max(0, Math.min(100, app.getSharedPreferences(PREFS, 0).getInt(VOLUME, 100)));
        // General settings > Show videos off: the clip is not shown (its items still are).
        if (!AppSettings.shows("V")) {
            p.view.setVisibility(android.view.View.GONE);
            TextView hidden = app.text("Not shown: Show videos is off in General settings.", 12, false);
            hidden.setTag("video-offer:hidden");
            col.addView(hidden);
        }
        final int width = app.getResources().getDisplayMetrics().widthPixels - app.dp(72);
        final LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, app.dp(240));
        col.addView(p.view, size);
        p.view.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                p.media = mp;
                p.applyVolume();
                // The clip's own shape: as wide as the dialog, at most 60% of the screen high.
                int w = mp.getVideoWidth(), h = mp.getVideoHeight();
                if (w > 0 && h > 0) {
                    // At most 45% of the screen high: Play, Mute and the volume slider show under it.
                    int max = app.getResources().getDisplayMetrics().heightPixels * 45 / 100;
                    size.height = Math.min(max, width * h / w);
                    p.view.setLayoutParams(size);
                }
                // The first frame, until Play.
                if (!p.playing) p.view.seekTo(1);
            }
        });
        p.view.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(MediaPlayer mp) {
                p.playing = false;
                p.play.setText("Play");
                p.awake();
            }
        });
        p.view.setVideoPath(path);
        // Long press: the clip pauses, and the frame shown can be extracted.
        final String clipName = clip.name;
        p.clipSize = clip.bytes.length;
        p.view.setOnLongClickListener(v -> {
            p.frameMenu(app, path, clipName);
            return true;
        });
        // A tap on the clip plays or pauses it (as Play / Pause).
        p.view.setOnClickListener(v -> p.playPause());
        LinearLayout buttons = app.row();
        buttons.setPadding(0, app.dp(10), 0, app.dp(4));
        p.play = app.pill("Play", true, v -> p.playPause());
        p.play.setTag("video-offer:play");
        TextView stop = app.pill("Stop", false, v -> p.stop());
        stop.setTag("video-offer:stop");
        p.mute = app.pill(p.muted ? "Unmute" : "Mute", p.muted, v -> p.toggleMute(app));
        p.mute.setTag("video-offer:mute");
        // Upscale: SogniVideoUpscale with the clip (its Params ask the size); Return opens this Video ready again.
        final JavaRun.FileOut upClip = clip;
        TextView upscale = app.pill(VideoUp.BUTTON, false, v -> {
            if (last != null && last.dialog != null && last.dialog.isShowing()) last.dialog.dismiss();
            VideoUp.start(app, upClip.name, upClip.bytes, "Return to Video ready", () -> offer(app, result));
        });
        upscale.setTag("video-offer:upscale");
        // Extend: SogniJoin (MiniMax H3 Extend Video) with the clip (its Params: what happens next); Return opens this Video ready again.
        TextView extend = app.pill(VideoUp.EXTEND, false, v -> {
            if (last != null && last.dialog != null && last.dialog.isShowing()) last.dialog.dismiss();
            VideoUp.start(app, VideoUp.EXTEND_PROGRAM, upClip.name, upClip.bytes, "Return to Video ready", () -> offer(app, result));
        });
        extend.setTag("video-offer:extend");
        TextView[] row = AppSettings.showSogni() ? new TextView[] {p.play, stop, p.mute, upscale, extend} : new TextView[] {p.play, stop, p.mute};
        for (TextView b : row) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(app.dp(3), 0, app.dp(3), 0);
            buttons.addView(b, lp);
        }
        col.addView(buttons);
        // ReRender (a film script's video): the same picture and script rendered again.
        // Script and Picture: the film script it was made from, and its picture.
        if (rerender != null || script != null || picture != null) {
            LinearLayout againRow = app.row();
            againRow.setPadding(0, app.dp(2), 0, app.dp(4));
            if (rerender != null) {
                TextView again = app.pill(RERENDER, false, v -> rerender.run());
                again.setTag("video-offer:rerender");
                againRow.addView(again, new LinearLayout.LayoutParams(-2, -2));
            }
            for (Object[] b : new Object[][] {{SCRIPT, script, "video-offer:script"}, {PICTURE, picture, "video-offer:picture"}}) {
                final Runnable run = (Runnable) b[1];
                if (run == null) continue;
                TextView t = app.pill((String) b[0], false, v -> run.run());
                t.setTag(b[2]);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                lp.leftMargin = app.dp(6);
                againRow.addView(t, lp);
            }
            col.addView(againRow);
        }
        // Where the clip is: mm:ss / mm:ss, ticking while it plays.
        p.clock = app.text("00:00 / 00:00", 13, false);
        p.clock.setTag("video-offer:clock");
        p.clock.setTypeface(android.graphics.Typeface.MONOSPACE);
        p.clock.setGravity(android.view.Gravity.CENTER);
        p.clock.setPadding(0, app.dp(4), 0, 0);
        col.addView(p.clock, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout volumeRow = app.row();
        volumeRow.setPadding(0, app.dp(6), 0, 0);
        volumeRow.addView(app.text("Volume", 13, false));
        SeekBar volume = new SeekBar(app);
        volume.setMax(100);
        volume.setProgress(p.volume);
        volume.setTag("video-offer:volume");
        p.volumeBar = volume;
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int value, boolean fromUser) {
                p.volume = value;
                p.applyVolume();
                // The next Video ready starts at this volume (the full screen slider moves this one too).
                app.getSharedPreferences(PREFS, 0).edit().putInt(VOLUME, value).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {}

            @Override
            public void onStopTrackingTouch(SeekBar s) {}
        });
        volumeRow.addView(volume, new LinearLayout.LayoutParams(0, -2, 1f));
        p.level = app.text(p.muted ? "muted" : p.volume + "%", 13, false);
        p.level.setTag("video-offer:level");
        p.level.setMinWidth(app.dp(52));
        volumeRow.addView(p.level);
        col.addView(volumeRow);
        android.widget.ScrollView scroll = new android.widget.ScrollView(app);
        scroll.addView(col);
        AlertDialog.Builder vb = new AlertDialog.Builder(app)
            .setTitle(PictureOffer.takeTitle("Video ready"))
            .setView(scroll)
            .setPositiveButton("Close", null);
        // Files made one after another (a batch, SogniChat's folder with Auto render): Stop run ends them.
        if (app.pyJav != null && app.pyJav.pkMultiRunning()) vb.setNegativeButton(BatchQueue.STOP_RUN, (d, w) -> PictureOffer.askStop(app));
        // Made by a chain (SogniPadd's Chain, Document ready's Auto render): Back to the screen that chained it.
        ReadyBack.addTo(vb);
        AlertDialog dialog = vb.create();
        lastReady = dialog;
        // Turned sideways: the clip full screen from where it is (upright again: back here).
        final SidewaysVideo.Small wide = new SidewaysVideo.Small() {
            @Override
            public boolean shown() {
                return p.open && dialog.isShowing() && (p.full == null || !p.full.isShowing()) && p.view.getVisibility() == android.view.View.VISIBLE;
            }

            @Override
            public android.app.Dialog wide() {
                int at = 0;
                try {
                    at = Math.max(0, p.view.getCurrentPosition());
                } catch (Exception ignored) {
                    // not ready
                }
                if (p.playing) p.playPause();
                p.fullScreen(app, path, at);
                return p.full;
            }
        };
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                SidewaysVideo.closed(wide);
                p.open = false;
                p.playing = false;
                p.awake();
                p.media = null;
                p.view.stopPlayback();
                // A film script's Render: its log entry back, where it was left.
                ReadyBack.videoClosed(app);
            }
        });
        p.dialog = dialog;
        self[0] = dialog;
        p.window = dialog.getWindow();
        p.appWindow = app.getWindow();
        SidewaysVideo.opened(app, wide);
        dialog.show();
        p.open = true;
        p.tick();
        return true;
    }

    /** The clip as a file the player can open (the kept copy is in Downloads, which has no path here); null if it cannot be written. */
    static String cacheCopy(MainActivity app, String name, byte[] data) {
        try {
            java.io.File dir = new java.io.File(app.getCacheDir(), "video-offer");
            java.io.File[] old = dir.listFiles();
            if (old != null) for (java.io.File f : old) f.delete();
            if (!dir.isDirectory()) dir.mkdirs();
            java.io.File out = new java.io.File(dir, name.replace(' ', '_').replace('/', '_'));
            java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
            try {
                fos.write(data);
            } finally {
                fos.close();
            }
            return out.getAbsolutePath();
        } catch (Exception ex) {
            return null;
        }
    }
}
