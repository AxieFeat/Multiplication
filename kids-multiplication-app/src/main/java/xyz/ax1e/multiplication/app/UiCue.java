package xyz.ax1e.multiplication.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

enum UiCue {
  LAMP("common/lamp.wav"),
  CORRECT("common/correct.wav"),
  INCORRECT("common/incorrect.wav"),
  CLICK("candy/click.wav"),
  CHIME("candy/chime.wav"),
  REGISTER("candy/register.wav"),
  DROP("jungle/drop.wav"),
  HORN("jungle/horn.wav"),
  METAL("ocean/metal.wav"),
  BELL("ocean/bell.wav");

  final String file;

  UiCue(String file) {
    this.file = file;
  }

  AudioInputStream open(Path directory) throws IOException, UnsupportedAudioFileException {
    var custom = directory.resolve(file);
    if (Files.isRegularFile(custom)) {
      try {
        return checked(AudioSystem.getAudioInputStream(custom.toFile()));
      } catch (IOException | UnsupportedAudioFileException | IllegalArgumentException invalid) {
        // A broken personal override must not silence the packaged cue.
      }
    }
    return bundled();
  }

  AudioInputStream bundled() throws IOException, UnsupportedAudioFileException {
    var url = UiCue.class.getResource("sounds/" + file);
    if (url == null) throw new IOException("Missing sound: " + file);
    return checked(AudioSystem.getAudioInputStream(url));
  }

  private static AudioInputStream checked(AudioInputStream stream) throws IOException,
      UnsupportedAudioFileException {
    var format = stream.getFormat();
    if (AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding()) && format.getSampleSizeInBits() == 16
        && format.getChannels() >= 1 && format.getChannels() <= 2
        && stream.getFrameLength() > 0 && stream.getFrameLength() <= format.getFrameRate() * 10) {
      return stream;
    }
    stream.close();
    throw new UnsupportedAudioFileException("Use 16-bit PCM mono or stereo, up to 10 seconds");
  }

  static UiCue tap(Design design) {
    return switch (design) {
      case CANDY -> CLICK;
      case JUNGLE -> DROP;
      case OCEAN -> METAL;
    };
  }

  static UiCue menu(Design design) {
    return design == Design.CANDY ? CHIME : tap(design);
  }

  static UiCue result(Design design) {
    return switch (design) {
      case CANDY -> REGISTER;
      case JUNGLE -> HORN;
      case OCEAN -> BELL;
    };
  }
}
