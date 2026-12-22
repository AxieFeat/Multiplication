package xyz.ax1e.multiplication.app;

import desk.ui.core.Ui;
import desk.ui.layout.ResponsiveColumns;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Compositions for seed packets, planted beds, and the final page of the garden journal. */
final class GardenPages {
  private GardenPages() {}

  static Node cover(Label setup, Button plant) {
    var words = Ui.column(12, label("БЛОКНОТ САДОВНИКА", "eyebrow"),
        label("Вырасти свой сад", "display-title"),
        label("Решай примеры и наблюдай, как из семян появляются цветы.", "story"),
        setup, plant);
    words.setAlignment(Pos.CENTER_LEFT);
    var poster = new GardenPatch(222, 1);
    var cover = Ui.card(new ResponsiveColumns(words, poster, 52, 555, 22));
    cover.getStyleClass().add("garden-cover");
    return cover;
  }

  static final class Bed extends VBox {
    private final GardenPatch patch;

    Bed(int index, int total, String prompt, String instruction) {
      super(5);
      var text = Ui.column(3, label("ГРЯДКА  ·  " + (index + 1) + " ИЗ " + total, "eyebrow"),
          label(prompt, "math-expression"), label(instruction, "story"));
      text.setAlignment(Pos.CENTER_LEFT);
      patch = new GardenPatch(103, (double) index / total);
      getChildren().add(new ResponsiveColumns(text, patch, 68, 440, 16));
      getStyleClass().add("garden-question");
    }

    void water(int answered, int total) {
      patch.grow((double) answered / total);
    }
  }

  static Node harvest(long correct, long total, int xp, Node actions) {
    var note = Ui.column(9,
        label("СТРАНИЦА ИЗ БЛОКНОТА", "eyebrow"),
        label("Грядка расцвела!", "display-title"),
        label("Верно: " + correct + " из " + total, "result-count"),
        label("Опыт за тренировку: +" + xp + ".", "story"));
    note.setAlignment(Pos.CENTER_LEFT);
    var card = Ui.card(new ResponsiveColumns(new GardenPatch(177, 1), note, 45, 535, 22),
        Ui.divider(), actions);
    card.getStyleClass().add("garden-cover");
    return card;
  }

  static Label label(String text, String style) {
    var label = Ui.label(text, style);
    label.setWrapText(true);
    label.setMinWidth(0);
    return label;
  }
}
