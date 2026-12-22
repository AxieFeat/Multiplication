package xyz.ax1e.multiplication.app;

import desk.ui.control.input.ToggleSwitch;
import desk.ui.control.overlay.ModalDialog;
import desk.ui.core.Ui;
import desk.ui.icon.Icons;
import desk.ui.theme.DeskThemeManager;
import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;
import javafx.util.Duration;
import xyz.ax1e.multiplication.core.PlayerProfile;

/** Optional sensory feedback. The banner always communicates the answer independently. */
final class AnswerEffects implements AutoCloseable {
  private final StackPane host;
  private final PlayerProfile profile;
  private final AnswerSounds sounds = new AnswerSounds();
  private final boolean reduceMotion = Boolean.getBoolean("kidsmult.reduceMotion");
  private Confetti burst;

  AnswerEffects(StackPane host, PlayerProfile profile) {
    this.host = host;
    this.profile = profile;
  }

  Button settingsButton(Window owner) {
    return Ui.iconButton("Звук и конфетти", "answerEffects", Icons.SLIDERS, () -> {
      var sound = new ToggleSwitch("Звуки ответов", profile.answerSoundsEnabled());
      sound.setOnAction(e -> {
        profile.setAnswerSoundsEnabled(sound.isSelected());
        if (!sound.isSelected()) sounds.stop();
      });
      var confetti = new ToggleSwitch("Конфетти при верном ответе", !reduceMotion && profile.confettiEnabled());
      confetti.setDisable(reduceMotion);
      confetti.setOnAction(e -> {
        profile.setConfettiEnabled(confetti.isSelected());
        if (!confetti.isSelected()) clear();
      });
      var dialog = new ModalDialog<ButtonType>(owner, "Звук и конфетти");
      dialog.setContent(Ui.column(12, sound, confetti));
      dialog.getDialogPane().getButtonTypes().add(new ButtonType("Готово", javafx.scene.control.ButtonBar.ButtonData.OK_DONE));
      dialog.showAndWait();
    });
  }

  void answered(boolean correct) {
    clear();
    if (profile.answerSoundsEnabled()) sounds.play(correct);
    if (!correct || reduceMotion || !profile.confettiEnabled()) return;
    burst = new Confetti(host.getWidth(), host.getHeight());
    host.getChildren().add(burst.canvas);
    burst.setOnFinished(e -> clear());
    burst.playFromStart();
  }

  void clear() {
    if (burst == null) return;
    burst.stop();
    host.getChildren().remove(burst.canvas);
    burst = null;
  }

  @Override
  public void close() {
    clear();
    sounds.close();
  }

  /** Two small paper fountains at the edges: no input interception, flashing, or covering the sum. */
  private static final class Confetti extends Transition {
    private final Canvas canvas;

    Confetti(double width, double height) {
      canvas = new Canvas(width, height);
      canvas.setId("answerConfetti");
      canvas.setManaged(false);
      canvas.setMouseTransparent(true);
      canvas.setFocusTraversable(false);
      setCycleDuration(Duration.millis(780));
      setInterpolator(Interpolator.LINEAR);
    }

    @Override
    protected void interpolate(double t) {
      var g = canvas.getGraphicsContext2D();
      double w = canvas.getWidth();
      double h = canvas.getHeight();
      g.clearRect(0, 0, w, h);
      var palette = DeskThemeManager.palette(); // Also follows mid-animation theme changes.
      g.setGlobalAlpha(Math.min(1, (1 - t) * 3.5));
      for (int i = 0; i < 32; i++) {
        int n = i / 2;
        double side = i % 2 == 0 ? 1 : -1;
        double distance = Math.min(260, w * .32) * (.2 + ((n * 7) % 17) / 18.0);
        double x = (side > 0 ? .08 : .92) * w + side * distance * t;
        double y = Math.min(h * .42, 330) - (170 + (n * 37) % 190) * t + 300 * t * t;
        g.setFill(switch (n % 4) {
          case 0 -> palette.accent();
          case 1 -> palette.success();
          case 2 -> palette.warning();
          default -> palette.purple();
        });
        g.save();
        g.translate(x, y);
        g.rotate(side * (n * 23 + t * (140 + n * 13)));
        g.fillRoundRect(-3, -5, 6, 10, 3, 3);
        g.restore();
      }
    }
  }
}
