package xyz.ax1e.multiplication.app;

import desk.ui.icon.Icons;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.VBox;

/** An inline, keyboard-operable disclosure; closed content is neither laid out nor focusable. */
final class VariantDisclosure {
  private VariantDisclosure() {}

  static VBox create(String id, String label, Node... content) {
    var toggle = new ToggleButton(label);
    toggle.setId(id);
    toggle.getStyleClass().addAll("button", "subtle-button");
    toggle.setAccessibleText(label);
    toggle.setAlignment(Pos.CENTER_LEFT);
    toggle.setMinHeight(44);
    toggle.setGraphic(Icons.of(Icons.CHEVRON_RIGHT));
    toggle.selectedProperty().addListener((o, old, open) ->
        toggle.setGraphic(Icons.of(open ? Icons.CHEVRON_DOWN : Icons.CHEVRON_RIGHT)));
    var body = new VBox(12, content);
    body.visibleProperty().bind(toggle.selectedProperty());
    body.managedProperty().bind(body.visibleProperty());
    return new VBox(10, toggle, body);
  }
}
