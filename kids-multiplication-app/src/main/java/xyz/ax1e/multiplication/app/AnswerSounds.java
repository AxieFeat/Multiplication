package xyz.ax1e.multiplication.app;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;

/** Short, softly enveloped notes. All mixer calls run off the JavaFX application thread. */
final class AnswerSounds implements AutoCloseable {
  private static final int RATE = 22_050;
  private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);

  private final ExecutorService audio =
      Executors.newSingleThreadExecutor(
          task -> {
            var thread = new Thread(task, "answer-audio");
            thread.setDaemon(true);
            return thread;
          });

  // Clips are confined to the audio worker; the FX thread only invalidates pending requests.
  private final Clip[] clips = new Clip[2];
  private volatile long request;
  private boolean closed;

  void play(boolean correct) {
    if (closed) return;
    long id = ++request;
    audio.execute(
        () -> {
          if (id != request) return;
          stopClips();
          int index = correct ? 1 : 0;
          Clip clip = clips[index];
          if (clip == null) {
            try {
              clip = AudioSystem.getClip();
              byte[] pcm = samples(correct);
              clip.open(FORMAT, pcm, 0, pcm.length);
              clips[index] = clip;
            } catch (LineUnavailableException | IllegalArgumentException | SecurityException unavailable) {
              if (clip != null) clip.close();
              return; // Normal on headless, muted or mixer-less devices; text feedback remains.
            }
          }
          if (id == request) {
            clip.setFramePosition(0);
            clip.start();
          }
        });
  }

  void stop() {
    if (closed) return;
    request++;
    audio.execute(this::stopClips);
  }

  private void stopClips() {
    for (var clip : clips) {
      if (clip != null && clip.isRunning()) clip.stop();
    }
  }

  @Override
  public void close() {
    if (closed) return;
    closed = true;
    request++;
    audio.execute(() -> {
      for (var clip : clips) {
        if (clip != null) clip.close();
      }
    });
    audio.shutdown();
  }

  static byte[] samples(boolean correct) {
    // A rising C–E–G chime for success; a soft, short F–E for a retry, never a harsh buzzer.
    double[] notes = correct ? new double[] {523.25, 659.25, 783.99} : new double[] {349.23, 329.63};
    int noteFrames = RATE * (correct ? 90 : 105) / 1000;
    byte[] pcm = new byte[notes.length * noteFrames * 2];
    for (int n = 0; n < notes.length; n++) {
      for (int i = 0; i < noteFrames; i++) {
        double seconds = (double) i / RATE;
        double envelope = Math.min(1, i / (RATE * .008))
            * Math.min(1, (noteFrames - 1 - i) / (RATE * .035)) * Math.exp(-7 * seconds);
        short value = (short) (3600 * envelope * Math.sin(2 * Math.PI * notes[n] * seconds));
        int offset = (n * noteFrames + i) * 2;
        pcm[offset] = (byte) value;
        pcm[offset + 1] = (byte) (value >> 8);
      }
    }
    return pcm;
  }
}
