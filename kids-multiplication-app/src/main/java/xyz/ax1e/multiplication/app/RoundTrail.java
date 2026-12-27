package xyz.ax1e.multiplication.app;

import desk.ui.core.Ui;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import xyz.ax1e.multiplication.core.MultiplicationQuiz;

final class RoundTrail extends VBox {
  private final TrailProgress progress;
  private final Label step = Ui.label("", "field-kicker");
  private final int number;
  private final String caption;

  RoundTrail(MultiplicationQuiz quiz, boolean ocean) {
    super(4);
    caption = ocean ? "ПОГРУЖЕНИЕ" : "ПРИВАЛ";
    var question = quiz.currentQuestion();
    number = question.number();
    progress = new TrailProgress(quiz.totalQuestions(), ocean);
    var expression = Ui.label(question.prompt(), "math-expression");
    expression.setId("questionPrompt");
    getChildren().addAll(step, expression, progress);
    getStyleClass().add("field-placard");
    setAlignment(Pos.CENTER);
    update(quiz);
  }

  void update(MultiplicationQuiz quiz) {
    String extra = switch (quiz.mode()) {
      case BOSS -> quiz.isBossDefeated() ? "Босс побеждён!"
          : "Босс  " + quiz.bossCurrentHp() + " / " + quiz.bossMaxHp();
      case BLITZ -> "Блиц  ·  Бонус за скорость";
      default -> "";
    };
    step.setText(caption + "  " + number + " / " + quiz.totalQuestions()
        + (extra.isEmpty() ? "" : "  ·  " + extra));
    progress.update(number - 1, quiz.answers());
  }
}
