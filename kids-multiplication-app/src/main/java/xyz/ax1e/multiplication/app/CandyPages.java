package xyz.ax1e.multiplication.app;

import desk.ui.control.SelectableTile;
import desk.ui.core.Ui;
import desk.ui.theme.ColorMode;
import desk.ui.theme.CustomDeskTheme;
import desk.ui.theme.DeskTheme;
import desk.ui.theme.kids.KidsTheme;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import xyz.ax1e.multiplication.core.MultiplicationQuiz;
import xyz.ax1e.multiplication.core.TrainingMode;

import java.util.List;

/** Shared layout and artwork for the shop, a single order and the end of the round. */
final class CandyPages {
  static final double WIDTH = 900;
  private static final KidsTheme KIDS = KidsTheme.INSTANCE;
  static final DeskTheme THEME = CustomDeskTheme.builder("candy", "Конфетная лавка")
      .onActivate(KIDS::onActivate)
      .stylesheets(KIDS::stylesheets)
      .palette(KIDS.palette(ColorMode.LIGHT), KIDS.palette(ColorMode.DARK))
      .motion(KIDS.motion())
      .surfaceCornerRadius(KIDS.surfaceCornerRadius())
      .drawHairlineChrome(KIDS.drawHairlineChrome())
      .backdrop(SweetCounter::backdrop)
      .build();

  private CandyPages() {}

  static Node cover(Label summary, Button play) {
    summary.getStyleClass().add("shop-summary");
    var heading = centered(6, Ui.label("СЛАДКАЯ МАСТЕРСКАЯ", "shop-caption"),
        Ui.label("Конфетная лавка", "hero-title", "shop-title"),
        Ui.label("Решай примеры и собирай конфеты в банку!", "shop-copy"));
    return card("shopHome", heading, SweetCounter.window(11, 15), centered(10, summary, play));
  }

  static VBox card(String id, Node... children) {
    var box = centered(14, children);
    box.getStyleClass().add("shop-card");
    box.setId(id);
    return box;
  }

  static final class Order extends HBox {
    private final SweetCounter jar;
    private final Label count = Ui.label("", "shop-copy", "jar-count");
    private final Label hint;
    private final int total;
    private final ProgressBar health;
    private final Label boss;

    Order(MultiplicationQuiz quiz) {
      super(12);
      var q = quiz.currentQuestion();
      total = quiz.totalQuestions();
      var number = Ui.label("ЗАКАЗ  ·  " + q.number() + " ИЗ " + total, "shop-caption");
      number.setId("orderNumber");
      var header = new HBox(12, number);
      header.setAlignment(Pos.CENTER_LEFT);
      if (quiz.mode() == TrainingMode.BOSS) {
        health = new ProgressBar();
        health.setPrefSize(118, 11);
        health.setMinWidth(48);
        boss = Ui.label("", "strong", "danger-text");
        header.getChildren().addAll(health, boss);
        updateBoss(quiz);
      } else {
        health = null;
        boss = null;
        if (quiz.mode() == TrainingMode.BLITZ)
          header.getChildren().add(Ui.label("Блиц  ·  Бонус за скорость", "strong"));
      }
      var equation = Ui.label(q.prompt(), "math-expression");
      equation.setId("questionPrompt");
      equation.setAccessibleText(q.prompt());
      hint = Ui.label(q.type() == MultiplicationQuiz.QuestionType.MULTIPLE_CHOICE
          ? "Выбери ответ  ·  Клавиши 1–" + q.options().size()
          : "Введи ответ и нажми Enter", "shop-copy");
      var problem = new VBox(7, header, equation, hint);
      problem.setAlignment(Pos.BOTTOM_LEFT);
      HBox.setHgrow(problem, Priority.ALWAYS);

      jar = SweetCounter.jar(quiz.answeredCount(), total);
      count.setId("jarCount");
      count.setText(jarLabel(quiz.answeredCount()));
      var progress = centered(4, jar, count);
      progress.setAlignment(Pos.BOTTOM_CENTER);
      progress.getStyleClass().add("order-progress");
      getChildren().addAll(problem, progress);
      getStyleClass().add("order");
      setAlignment(Pos.CENTER);
    }

    private String jarLabel(int answered) {
      return "В банке " + answered + " из " + total;
    }

    private void updateBoss(MultiplicationQuiz quiz) {
      health.setProgress((double) quiz.bossCurrentHp() / quiz.bossMaxHp());
      boss.setText(quiz.isBossDefeated() ? "Босс побеждён!" :
          "Босс  " + quiz.bossCurrentHp() + " / " + quiz.bossMaxHp());
    }

    void answered(MultiplicationQuiz quiz) {
      if (health != null) updateBoss(quiz);
      count.setText(jarLabel(quiz.answeredCount()));
      jar.fillTo(quiz.answeredCount());
      hint.setText("Нажми Enter, чтобы продолжить");
    }
  }

  static void decorate(SelectableTile tile, int index) {
    tile.getStyleClass().add("flavour-" + index % 4);
    // SelectableTile clears this slot itself when it reveals the result.
    if (tile.getGraphic().lookup(".selectable-tile-title") instanceof Label title)
      title.setWrapText(false);
    if (tile.getGraphic().lookup(".tile-status-icon") instanceof StackPane status)
      status.getChildren().add(SweetCounter.wrapped(index));
  }

  static Node result(MultiplicationQuiz quiz, List<Node> actions) {
    int correct = (int) quiz.correctCount();
    int total = quiz.totalQuestions();
    var buttons = new FlowPane(12, 8);
    buttons.setAlignment(Pos.CENTER);
    buttons.getChildren().addAll(actions);
    String title = correct == total ? "Всё верно!" : "Заказы готовы!";
    var summary = Ui.label("Верно " + correct + " из " + total + "  ·  +" + quiz.totalXpEarned() + " XP",
        "shop-copy", "result-count");
    return card("shopResult", centered(5, Ui.label("ИТОГИ РАУНДА", "shop-caption"),
        Ui.label(title, "hero-title", "shop-title"), summary),
        SweetCounter.window(total, total), buttons);
  }

  private static VBox centered(double gap, Node... children) {
    var box = new VBox(gap, children);
    box.setAlignment(Pos.CENTER);
    return box;
  }
}
