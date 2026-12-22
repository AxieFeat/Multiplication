package xyz.ax1e.multiplication.app;

import desk.ui.core.Ui;
import desk.ui.icon.Icons;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import xyz.ax1e.multiplication.core.MultiplicationQuiz.AnswerRecord;
import xyz.ax1e.multiplication.core.MultiplicationQuiz.Question;

import java.util.List;

/** A single play mat with toy number blocks. Its counters always reflect the active quiz. */
final class BlockPlayground {
  private BlockPlayground() {}

  static Node start(Label summary, Runnable play) {
    var a = block("2", "mint");
    var b = block("×", "honey");
    var c = block("3", "violet");
    a.setRotate(-9);
    a.setTranslateY(8);
    b.setTranslateY(-6);
    c.setRotate(9);
    c.setTranslateY(8);
    var toys = new HBox(12, a, b, c);
    toys.setAlignment(Pos.CENTER);
    toys.setMouseTransparent(true);
    var start = Ui.primaryButton("Играть", Icons.PLAY, play);
    start.setId("quickStart");
    start.getStyleClass().add("block-start");
    var deck = new VBox(16, tag("МАСТЕРСКАЯ СЧЁТА"), toys, title("Числа из кубиков"),
        Ui.muted("Собери ответ на каждой карточке."), start, summary);
    deck.setAlignment(Pos.CENTER);
    deck.getStyleClass().add("block-mat");
    deck.setId("blocksHome");
    return deck;
  }

  static Node problem(Question q, int index, int total, String instruction) {
    var equation = new HBox(11, block(Integer.toString(q.left()), "mint"), operator("×"),
        block(Integer.toString(q.right()), "honey"), operator("="), block("?", "slot"));
    equation.setAlignment(Pos.CENTER);
    equation.setAccessibleRole(AccessibleRole.TEXT);
    equation.setAccessibleText(q.prompt());
    equation.setId("questionPrompt");
    var top = tag("ХОД " + (index + 1) + " ИЗ " + total);
    var hint = Ui.label(instruction, "block-instruction");
    hint.setWrapText(true);
    var problem = new VBox(15, top, equation, hint);
    problem.setAlignment(Pos.CENTER);
    return problem;
  }

  static Node finish(List<AnswerRecord> answers, List<Node> actions) {
    var row = new FlowPane(6, 6);
    row.setMaxWidth(420);
    row.setAlignment(Pos.CENTER);
    for (var answer : answers) {
      var mark = Ui.label(answer.correct() ? "✓" : "·", "result-block",
          answer.correct() ? "block-solved" : "block-practice");
      mark.setAlignment(Pos.CENTER);
      mark.setAccessibleText("Ход " + answer.question().number() + ": "
          + (answer.correct() ? "верно" : "можно потренировать"));
      row.getChildren().add(mark);
    }
    long correct = answers.stream().filter(AnswerRecord::correct).count();
    var actionsRow = new FlowPane(10, 8);
    actionsRow.setAlignment(Pos.CENTER);
    actions.forEach(a -> {
      if (a instanceof Button b) b.setMinHeight(46);
      actionsRow.getChildren().add(a);
    });
    var board = new VBox(14, tag("РАУНД ЗАВЕРШЁН"), title("Кубики собраны!"),
        Ui.sectionTitle("Верно: " + correct + " из " + answers.size()), row,
        Ui.muted("Каждый кубик — один твой ответ."), actionsRow);
    board.setAlignment(Pos.CENTER);
    board.getStyleClass().add("block-mat");
    board.setId("blocksResult");
    return board;
  }

  private static Label operator(String symbol) {
    return Ui.label(symbol, "block-operator");
  }

  private static StackPane block(String value, String material) {
    var mark = Ui.label(value, "block-number");
    mark.setAlignment(Pos.CENTER);
    var face = new StackPane(mark);
    face.getStyleClass().addAll("toy-face", "toy-" + material);
    return face;
  }

  private static Label title(String value) {
    var title = Ui.label(value, "block-title");
    title.setWrapText(true);
    return title;
  }

  private static Label tag(String value) {
    return Ui.label(value, "block-tag");
  }
}
