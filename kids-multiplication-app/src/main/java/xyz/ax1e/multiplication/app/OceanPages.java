package xyz.ax1e.multiplication.app;

import desk.ui.core.Ui;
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

final class OceanPages {
  private static final KidsTheme KIDS = KidsTheme.INSTANCE;
  static final DeskTheme THEME = CustomDeskTheme.builder("ocean", "Ocean")
      .onActivate(KIDS::onActivate)
      .stylesheets(KIDS::stylesheets)
      .palette(KIDS.palette(ColorMode.LIGHT), KIDS.palette(ColorMode.DARK))
      .motion(KIDS.motion())
      .surfaceCornerRadius(KIDS.surfaceCornerRadius())
      .drawHairlineChrome(KIDS.drawHairlineChrome())
      .backdrop(OceanArt::backdrop)
      .build();

  private OceanPages() {}

  static Node cover(Label summary, Button start) {
    var strip = Ui.card(Ui.label("В РЮКЗАКЕ", "field-kicker"), summary);
    strip.getStyleClass().add("dive-strip");
    return Ui.column(12, logbook(false, "Тайна затонувшего сундука",
        "Садись в батискаф. Решай примеры и доберись до сокровища!", start), strip);
  }

  static Node result(MultiplicationQuiz quiz, List<Node> actions) {
    var buttons = new FlowPane(12, 8);
    buttons.setAlignment(Pos.CENTER);
    buttons.getChildren().addAll(actions);
    return logbook(true, "Сундук найден!", "Верно " + quiz.correctCount() + " из "
        + quiz.totalQuestions() + "  ·  +" + quiz.totalXpEarned() + " XP", buttons);
  }

  private static VBox logbook(boolean finished, String title, String text, Node actions) {
    var heading = Ui.label(title, "dive-title");
    heading.setWrapText(true);
    var book = Ui.card(Ui.label(finished ? "БОРТОВОЙ ЖУРНАЛ  ·  ИТОГИ" : "БОРТОВОЙ ЖУРНАЛ  ·  01",
        "field-kicker"), heading, Ui.muted(text), new ReefWindow(finished), actions);
    book.setAlignment(Pos.CENTER);
    book.getStyleClass().add("dive-cover");
    return book;
  }
}
