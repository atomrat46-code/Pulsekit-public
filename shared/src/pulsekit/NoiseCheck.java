package pulsekit;

/**
 * A render that came out as pure noise (a failed render on Sogni's side: speckles all over, nothing in it). In a picture, pixels next
 * to each other are much alike and those farther apart less so; in noise, next ones differ as much as far ones.
 */
public final class NoiseCheck {
  private NoiseCheck() {}

  public static final String SAID = "Failed: the picture came out as noise (a failed render on Sogni's side; nothing wrong with the prompt). Retry failed renders it again";

  /**
   * Whether `gray` (w x h, 0-255, about 256 wide) is noise: speckles in every part of it (19 in 20 of its 16-pixel blocks vary
   * much inside), and no shapes at all (the blocks alike, no light or dark parts). A real render has smooth parts (her skin, a
   * wall, the sky) and light and dark ones. (Measured on a failed render: every block speckled, the blocks' brightness spread 12;
   * Pulsekit's own screens: half to seven in ten speckled, spread 18 to 43.)
   */
  public static boolean isNoise(int[] gray, int w, int h) {
    if (gray == null || w < 64 || h < 64) return false;
    final int b = 16;
    int blocks = 0, speckled = 0;
    double sumMeans = 0, sumSq = 0;
    for (int by = 0; by + b <= h; by += b) {
      for (int bx = 0; bx + b <= w; bx += b) {
        double sum = 0, sq = 0;
        for (int y = by; y < by + b; y++) {
          for (int x = bx; x < bx + b; x++) {
            int v = gray[y * w + x];
            sum += v;
            sq += v * (double) v;
          }
        }
        double m = sum / (b * b), sd = Math.sqrt(Math.max(0, sq / (b * b) - m * m));
        blocks++;
        if (sd > 18) speckled++;
        sumMeans += m;
        sumSq += m * m;
      }
    }
    if (blocks < 16) return false;
    double mean = sumMeans / blocks, spread = Math.sqrt(Math.max(0, sumSq / blocks - mean * mean));
    return speckled >= blocks * 0.95 && spread < 20;
  }
}
