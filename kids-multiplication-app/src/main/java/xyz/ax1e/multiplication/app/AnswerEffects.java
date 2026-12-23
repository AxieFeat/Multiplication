package xyz.ax1e.multiplication.app;

import desk.ui.control.input.ToggleSwitch;
import desk.ui.control.overlay.ModalDialog;
import desk.ui.core.Ui;
import desk.ui.icon.Icons;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;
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
    burst = new Confetti(host);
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
}
