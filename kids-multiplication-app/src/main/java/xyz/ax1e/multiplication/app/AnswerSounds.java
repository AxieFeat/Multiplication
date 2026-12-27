package xyz.ax1e.multiplication.app;

import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.UnsupportedAudioFileException;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;

/** WAV clips are loaded lazily on the audio worker and cached until the window closes. */
final class AnswerSounds implements AutoCloseable {
  private static final Path OVERRIDES =
      Path.of(System.getProperty("user.home", "."), ".kids-multiplication", "sounds");

  private final ExecutorService audio =
      Executors.newSingleThreadExecutor(
          task -> {
            var thread = new Thread(task, "answer-audio");
            thread.setDaemon(true);
            return thread;
          });

  // Clips are confined to the audio worker; the FX thread only invalidates pending requests.
  private final EnumMap<UiCue, Clip> clips = new EnumMap<>(UiCue.class);
  private volatile long request;
  private boolean closed;

  void play(boolean correct) {
    play(correct ? UiCue.CORRECT : UiCue.INCORRECT);
  }

  void play(UiCue cue) {
    if (closed) return;
    long id = ++request;
    audio.execute(
        () -> {
          if (id != request) return;
          stopClips();
          Clip clip = clips.get(cue);
          if (clip == null) {
            try (var stream = cue.open(OVERRIDES)) {
              clip = AudioSystem.getClip();
              clip.open(stream);
            } catch (IOException | UnsupportedAudioFileException | LineUnavailableException
                | IllegalArgumentException | SecurityException unavailable) {
              if (clip != null) clip.close();
              return;
            }
            clips.put(cue, clip);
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
    for (var clip : clips.values()) {
      if (clip.isRunning()) clip.stop();
    }
  }

  @Override
  public void close() {
    if (closed) return;
    closed = true;
    request++;
    audio.execute(() -> {
      for (var clip : clips.values()) {
        clip.close();
      }
    });
    audio.shutdown();
  }
}
