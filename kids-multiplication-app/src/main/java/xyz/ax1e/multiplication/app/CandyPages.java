package xyz.ax1e.multiplication.app;

import desk.ui.control.SelectableTile;
import desk.ui.core.Ui;
import desk.ui.layout.ResponsiveColumns;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** A striped shopfront, a ticket for each order, and a receipt for the finished batch. */
final class CandyPages {
  private CandyPages() {}

  static Node cover(Label setup, Button openShop) {
    var counter = new SweetCounter(true, 169, 9, 12);
    var title = label("Конфетная лавка", "display-title");
    var caption = label("Решай примеры и наполняй банку разноцветными конфетами.", "story");
    var sign = Ui.column(7, label("СЛАДКАЯ МАСТЕРСКАЯ", "eyebrow"), title, caption);
    sign.setAlignment(Pos.CENTER);
    var order = Ui.column(9, setup, openShop);
    order.setAlignment(Pos.CENTER);
    var card = Ui.card(sign, counter, order);
    card.setAlignment(Pos.CENTER);
    card.getStyleClass().add("shopfront");
    return card;
  }

  static final class Ticket extends VBox {
    private final SweetCounter jar;
    private final Label jarLabel;

    Ticket(int index, int total, String prompt, String instruction) {
      var order = Ui.column(2, label("ЗАКАЗ  ·  " + (index + 1) + " ИЗ " + total, "eyebrow"),
          label(prompt, "math-expression"), label(instruction, "story"));
      order.setAlignment(Pos.CENTER_LEFT);
      jar = new SweetCounter(false, 78, index, total);
      jarLabel = label("В банке: " + index + " из " + total, "jar-caption");
      var jarCard = Ui.column(0, jar, jarLabel);
      jarCard.setAlignment(Pos.CENTER);
      getChildren().add(new ResponsiveColumns(order, jarCard, 71, 450, 13));
      getStyleClass().add("order-ticket");
    }

    void pack(int answered, int total) {
      jar.fillTo(answered, total);
      jarLabel.setText("В банке: " + answered + " из " + total);
    }
  }

  static Node receipt(long correct, long total, int xp, Node actions) {
    var jar = new SweetCounter(false, 118, (int) total, (int) total);
    var score = label("Верно: " + correct + " из " + total, "result-count");
    var thanks = Ui.column(7, label("КВИТАНЦИЯ ИЗ ЛАВКИ", "eyebrow"),
        label("Заказ готов!", "display-title"), score,
        label("Все примеры собраны. Опыт за тренировку: +" + xp + ".", "story"));
    thanks.setAlignment(Pos.CENTER_LEFT);
    var receipt = Ui.card(new ResponsiveColumns(jar, thanks, 25, 490, 16), Ui.divider(), actions);
    receipt.getStyleClass().add("receipt");
    return receipt;
  }

  static void decorateChoice(SelectableTile tile, int position) {
    tile.getStyleClass().add("flavour-" + position % 4);
    var mark = new Region();
    mark.setMinSize(23, 12);
    mark.setPrefSize(23, 12);
    mark.setMaxSize(23, 12);
    mark.getStyleClass().add("candy-mark");
    mark.setMouseTransparent(true);
    var labelAndStatus = tile.getGraphic();
    var wrapper = new StackPane(labelAndStatus, mark);
    StackPane.setAlignment(mark, Pos.CENTER_RIGHT);
    wrapper.setMaxWidth(Double.MAX_VALUE);
    tile.setGraphic(wrapper);
  }

  static Label label(String text, String style) {
    var label = Ui.label(text, style);
    label.setWrapText(true);
    label.setMinWidth(0);
    return label;
  }
}
