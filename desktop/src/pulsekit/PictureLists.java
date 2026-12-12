package pulsekit;

import java.io.File;

/**
 * Picture ready's Add to PL and Add to thumbs PL (as the phone's): the picture, or a thumbnail of it (256 pixels,
 * "<name>_thumb.jpg" beside the playlists, its original kept in thumb-links.txt), into a playlist picked or a new one.
 */
final class PictureLists {
  private PictureLists() {}

  static final String ADD_PL = "Add to PL", ADD_THUMBS_PL = "Add to thumbs PL", NEW_PL = "Add new PL";
  static final String THUMB_LINKS = "thumb-links.txt";
  /** What it said last; the scenarios' playlist (in place of the question). */
  static volatile String said = "";
  static String pickNext;

  static File dir() {
    return Playlist.home != null ? Playlist.home : PromptDb.dir();
  }

  /** A playlist picked (`first` first): the list, or a name typed for a new one; null when cancelled. */
  static String pick(java.awt.Component parent, String title, String fileTitle, String first) {
    if (pickNext != null) return pickNext;
    java.util.List<String> names = new java.util.ArrayList<String>();
    String[] rows = Playlist.menuFor(dir(), fileTitle)[1];
    for (int i = 0; i < rows.length - 1; i++) names.add(rows[i]);
    if (first != null && !first.isEmpty()) {
      names.remove(first);
      names.add(0, first);
    }
    if (names.isEmpty()) names.add(Playlist.DEFAULT);
    javax.swing.JComboBox<String> box = new javax.swing.JComboBox<String>(names.toArray(new String[0]));
    // (A name typed: Add new PL.)
    box.setEditable(true);
    javax.swing.JPanel p = new javax.swing.JPanel(new java.awt.BorderLayout(0, 4));
    p.add(new javax.swing.JLabel("The playlist (a new name typed: " + NEW_PL + ")"), java.awt.BorderLayout.NORTH);
    p.add(box, java.awt.BorderLayout.CENTER);
    if (javax.swing.JOptionPane.showConfirmDialog(parent, p, title, javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE) != javax.swing.JOptionPane.OK_OPTION) return null;
    Object got = box.getSelectedItem();
    return got == null || got.toString().trim().isEmpty() ? null : got.toString().trim();
  }

  static void addPicture(Pulsekit app, File f) {
    String list = pick(app, ADD_PL + " · " + f.getName(), f.getName(), null);
    if (list == null) return;
    said = Playlist.addTo(dir(), list, f.getAbsolutePath(), f.getName());
    app.setNow(said);
  }

  static void addThumb(Pulsekit app, File f) {
    java.util.prefs.Preferences prefs = java.util.prefs.Preferences.userRoot().node("pulsekit/playlists");
    String list = pick(app, ADD_THUMBS_PL + " · " + f.getName(), f.getName().replaceAll("\\.[^.]+$", "") + "_thumb.jpg", prefs.get("thumbsPlaylist", "Thumbnails"));
    if (list == null) return;
    prefs.put("thumbsPlaylist", list);
    try {
      said = thumbInto(list, f);
    } catch (Exception ex) {
      said = "Could not make " + f.getName() + "'s thumbnail: " + ex.getMessage();
    }
    app.setNow(said);
  }

  static String thumbInto(String list, File f) throws Exception {
    byte[] jpg = PyJav.thumbJpeg(f.getAbsolutePath());
    if (jpg == null) return "Could not make a thumbnail of " + f.getName();
    File thumbs = new File(new File(Playlist.folder(dir()), "files"), "thumbs");
    thumbs.mkdirs();
    String tname = f.getName().replaceAll("\\.[^.]+$", "").replaceAll("[\\\\/:*?\"<>|]", "_") + "_thumb.jpg";
    File t = new File(thumbs, tname);
    java.nio.file.Files.write(t.toPath(), jpg);
    File links = new File(Playlist.folder(dir()), THUMB_LINKS);
    java.nio.file.Files.write(links.toPath(), (t.getAbsolutePath() + "\t" + f.getAbsolutePath() + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8),
        java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
    return Playlist.addTo(dir(), list, t.getAbsolutePath(), tname);
  }
}
