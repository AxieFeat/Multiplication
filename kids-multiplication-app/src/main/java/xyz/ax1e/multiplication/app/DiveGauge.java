package xyz.ax1e.multiplication.app;

import desk.ui.theme.DeskThemeManager;
import javafx.beans.InvalidationListener;
import javafx.scene.AccessibleRole;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import xyz.ax1e.multiplication.core.MultiplicationQuiz.AnswerRecord;
import java.util.List;

/** A quiet, non-interactive instrument showing the string of pearls on this dive. Shapes and accessible text do not rely on color. */
final class DiveGauge extends Region {
  private final int length;
  private final Canvas face = new Canvas();
  private final InvalidationListener recolor = ignored -> paint();
  private List<AnswerRecord> answers = List.of();
  private int current;

  DiveGauge(int length) {
    this.length = length;
    setMinWidth(0);
    setMinHeight(28);
    setPrefSize(200, 28);
    setMaxWidth(250);
    setAccessibleRole(AccessibleRole.TEXT);
    setMouseTransparent(true);
    getChildren().add(face);
    sceneProperty().addListener((o, old, scene) -> {
      if (old != null) DeskThemeManager.revisionProperty().removeListener(recolor);
      if (scene != null) DeskThemeManager.revisionProperty().addListener(recolor);
      paint();
    });
  }

  void update(int current, List<AnswerRecord> answers) {
    this.current = current;
    this.answers = List.copyOf(answers);
    long right = answers.stream().filter(AnswerRecord::correct).count();
    setAccessibleText("Пример " + (current + 1) + " из " + length
        + ". Верных: " + right + ". Пока не получилось: " + (answers.size() - right) + ".");
    paint();
  }

  @Override
  protected void layoutChildren() {
    if (face.getWidth() != getWidth() || face.getHeight() != getHeight()) {
      face.setWidth(getWidth());
      face.setHeight(getHeight());
      paint();
    }
  }

  private void paint() {
    double w = face.getWidth(), h = face.getHeight();
    if (w < 1 || h < 1) return;
    var g = face.getGraphicsContext2D();
    var p = DeskThemeManager.palette();
    g.clearRect(0, 0, w, h);
    double pad = 12;
    double step = (w - 2 * pad) / Math.max(1, length - 1);
    double radius = Math.max(2, Math.min(5, step * .29));
    g.setLineCap(StrokeLineCap.ROUND);
    g.setStroke(p.mutedInk().deriveColor(0, 1, 1, .52)); g.setLineWidth(1.7);
    g.strokeLine(length == 1 ? w / 2 : pad, h / 2, length == 1 ? w / 2 : w - pad, h / 2);
    for (int i = 0; i < length; i++) {
      double x = length == 1 ? w / 2 : pad + step * i;
      double y = h / 2;
      boolean answered = i < answers.size();
      boolean right = answered && answers.get(i).correct();
      Color edge = answered ? (right ? p.success() : p.warning())
          : i == current ? p.accent() : p.mutedInk();
      g.setStroke(edge); g.setFill(answered ? edge : p.surfaceBg()); g.setLineWidth(i == current ? 2.4 : 1.3);
      g.fillOval(x - radius, y - radius, radius * 2, radius * 2);
      g.strokeOval(x - radius, y - radius, radius * 2, radius * 2);
      if (answered) {
        g.setStroke(DeskThemeManager.isDark() ? p.workspaceBg() : p.ink());
        g.setLineWidth(1.5);
        if (right) {
          g.strokeLine(x - radius * .55, y, x - radius * .12, y + radius * .43);
          g.strokeLine(x - radius * .12, y + radius * .43, x + radius * .58, y - radius * .48);
        } else {
          g.strokeLine(x - radius * .48, y, x + radius * .48, y);
        }
      } else if (i == current) {
        g.strokeOval(x - radius - 2.4, y - radius - 2.4, radius * 2 + 4.8, radius * 2 + 4.8);
      }
    }
  }
}
