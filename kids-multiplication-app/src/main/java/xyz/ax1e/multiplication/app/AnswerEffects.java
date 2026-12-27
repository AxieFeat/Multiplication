package xyz.ax1e.multiplication.app;

import desk.ui.control.input.ToggleSwitch;
import desk.ui.control.overlay.ModalDialog;
import desk.ui.core.Ui;
import desk.ui.icon.Icons;
import javafx.scene.Node;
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
  private Design design = Design.CANDY;

  void setDesign(Design design) {
    clear();
    burst = null;
    this.design = design;
  }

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
      var done = new ButtonType("Готово", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
      var pane = dialog.getDialogPane();
      pane.getButtonTypes().add(done);
      pane.lookupButton(done).setId("effectsDone");
      dialog.showAndWait();
    });
  }

  void prepare(Node card) {
    if (reduceMotion || !profile.confettiEnabled()) return;
    if (burst == null) burst = new Confetti(host, design);
    burst.prepare(card);
  }

  void answered(boolean correct) {
    if (profile.answerSoundsEnabled()) sounds.play(correct);
    if (!correct || reduceMotion || !profile.confettiEnabled()) {
      clear();
      return;
    }
    // Effects may have been enabled from settings during the current question.
    if (burst == null || burst.getParent() == null) prepare(host.lookup("#quizCard"));
    burst.launch();
  }

  void clear() {
    if (burst != null) burst.clear();
  }

  @Override
  public void close() {
    clear();
    sounds.close();
  }
}
