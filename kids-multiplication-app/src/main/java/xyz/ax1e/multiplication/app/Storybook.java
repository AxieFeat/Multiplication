package xyz.ax1e.multiplication.app;

import desk.ui.core.Ui;
import desk.ui.icon.Icons;
import desk.ui.layout.ResponsiveColumns;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

/** A picture book that advances with the real questions, not a second game state. */
final class Storybook {
  private static final String[] CHAPTERS = {"У калитки", "Мост через ручей", "Окошко башни"};
  private static final String[] LINES = {
      "Рано утром Лис нашёл на крыльце письмо.",
      "За ручьём началась тропа к библиотеке.",
      "На самом верху кто-то ждал письма."
  };

  private Storybook() {}

  static Node cover(Label setupSummary, Runnable start) {
    var picture = new StoryPlate(0, 250);
    var left = page("story-art-page", caption("СКАЗКИ С ЧИСЛАМИ"), picture,
        caption("Иллюстрация первая · У дома"));
    var play = Ui.primaryButton("Открыть книгу", Icons.BOOK, start);
    play.setId("quickStart");
    play.setMinHeight(50);
    setupSummary.getStyleClass().add("story-small");
    var right = page("story-title-page", caption("СКАЗКА № 01"), title("Лис и письмо"),
        text("Лис несёт письмо в башню. Решай примеры и переворачивай страницы вместе с ним."),
        play, setupSummary);
    return spread(left, right, 47, "storyCover");
  }

  static Node question(int index, int total, Label equation, String instruction) {
    int chapter = Math.min(2, 3 * index / total);
    var picture = new StoryPlate(chapter, 110);
    var left = page("story-art-page", caption("ГЛАВА " + (chapter + 1) + " ИЗ 3"),
        Ui.sectionTitle(CHAPTERS[chapter]), picture, text(LINES[chapter]));
    var right = page("story-title-page", caption("СТРАНИЦА " + (index + 1) + " ИЗ " + total),
        equation, text(instruction));
    left.setAccessibleText("Глава " + (chapter + 1) + ": " + CHAPTERS[chapter]);
    equation.getStyleClass().add("story-equation");
    return spread(left, right, 47, "storyQuestion");
  }

  static Node ending(long correct, long total, List<Node> actions) {
    var picture = new StoryPlate(3, 210);
    var left = page("story-art-page", caption("ПОСЛЕДНЯЯ ИЛЛЮСТРАЦИЯ"), picture,
        caption("Лисье письмо · Доставлено"));
    var buttons = new FlowPane(10, 8);
    buttons.setAlignment(Pos.CENTER_LEFT);
    actions.forEach(a -> {
      if (a instanceof Button b) b.setMinHeight(44);
      buttons.getChildren().add(a);
    });
    var right = page("story-title-page", caption("ЭПИЛОГ"), title("Письмо пришло!"),
        text("Окошко засветилось. Лис сел у камина и раскрыл новую книгу."),
        Ui.sectionTitle("Верно: " + correct + " из " + total), buttons);
    return spread(left, right, 43, "storyEnding");
  }

  private static VBox page(String kind, Node... nodes) {
    var page = new VBox(13, nodes);
    page.setAlignment(Pos.CENTER_LEFT);
    page.setMinWidth(0);
    page.getStyleClass().addAll("story-page", kind);
    return page;
  }

  private static Node spread(VBox a, VBox b, int split, String id) {
    var pages = new ResponsiveColumns(a, b, split, 555, 2);
    pages.setId(id);
    pages.getStyleClass().add("story-spread");
    var ribbon = new Region();
    ribbon.getStyleClass().add("story-ribbon");
    ribbon.setMaxSize(20, 32);
    ribbon.setMouseTransparent(true);
    StackPane.setAlignment(ribbon, Pos.TOP_RIGHT);
    StackPane.setMargin(ribbon, new Insets(-6, 20, 0, 0));
    var binding = new StackPane(pages, ribbon);
    binding.getStyleClass().add("story-binding");
    return binding;
  }

  private static Label title(String value) {
    var label = Ui.label(value, "story-title");
    label.setWrapText(true);
    return label;
  }

  private static Label caption(String value) {
    return Ui.label(value, "story-caption");
  }

  private static Label text(String value) {
    var label = Ui.label(value, "story-text");
    label.setWrapText(true);
    return label;
  }
}
