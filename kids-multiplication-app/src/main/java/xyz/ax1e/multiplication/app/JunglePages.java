package xyz.ax1e.multiplication.app;

import desk.ui.core.Ui;
import desk.ui.layout.ResponsiveColumns;
import desk.ui.theme.ColorMode;
import desk.ui.theme.CustomDeskTheme;
import desk.ui.theme.DeskTheme;
import desk.ui.theme.kids.KidsTheme;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import xyz.ax1e.multiplication.core.MultiplicationQuiz;

import java.util.List;

final class JunglePages {
  private static final KidsTheme KIDS = KidsTheme.INSTANCE;
  static final DeskTheme THEME = CustomDeskTheme.builder("jungle", "Jungle")
      .onActivate(KIDS::onActivate)
      .stylesheets(KIDS::stylesheets)
      .palette(KIDS.palette(ColorMode.LIGHT), KIDS.palette(ColorMode.DARK))
      .motion(KIDS.motion())
      .surfaceCornerRadius(KIDS.surfaceCornerRadius())
      .drawHairlineChrome(KIDS.drawHairlineChrome())
      .backdrop(JungleArt::backdrop)
      .build();

  private JunglePages() {}

  static Node cover(Label summary, Button start) {
    var words = Ui.column(12,
        Ui.label("ПОЛЕВОЙ АТЛАС    /    ВЫПУСК 01", "field-kicker"),
        title("С Туком в джунгли"),
        Ui.muted("Помоги Туку найти тропу, решая примеры."), start);
    var strip = new FlowPane(18, 2, Ui.label("В РЮКЗАКЕ", "field-kicker"), summary);
    strip.setAlignment(Pos.CENTER_LEFT);
    strip.getStyleClass().add("field-strip");
    return Ui.column(12, spread(words, false), strip);
  }

  static Node result(MultiplicationQuiz quiz, List<Node> actions) {
    var buttons = new FlowPane(12, 8);
    buttons.getChildren().addAll(actions);
    var words = Ui.column(12,
        Ui.label("ПОЛЕВОЙ АТЛАС  /  ЗАПИСЬ ГОТОВА", "field-kicker"),
        title("Поход завершён!"),
        Ui.label("Верно " + quiz.correctCount() + " из " + quiz.totalQuestions()
            + "  ·  +" + quiz.totalXpEarned() + " XP", "field-line"), buttons);
    return spread(words, true);
  }

  private static Label title(String text) {
    var label = Ui.label(text, "field-title");
    label.setWrapText(true);
    return label;
  }

  private static Node spread(VBox words, boolean finished) {
    words.setAlignment(Pos.CENTER_LEFT);
    var cover = Ui.card(new ResponsiveColumns(words, new CanopyPlate(finished),
        finished ? 59 : 48, 655, 22));
    cover.getStyleClass().add("field-cover");
    return cover;
  }

  static final class Trail extends VBox {
    private final TrailProgress progress;
    private final Label step = Ui.label("", "field-kicker");
    private final int number;

    Trail(MultiplicationQuiz quiz) {
      super(4);
      var question = quiz.currentQuestion();
      number = question.number();
      progress = new TrailProgress(quiz.totalQuestions());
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
      step.setText("ПРИВАЛ  " + number + " / " + quiz.totalQuestions()
          + (extra.isEmpty() ? "" : "  ·  " + extra));
      progress.update(number - 1, quiz.answers());
    }
  }
}
