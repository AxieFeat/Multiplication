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

/** A quiet, non-interactive trail of map pins. Shapes and accessible text do not rely on color. */
final class TrailProgress extends Region {
  private final int length;
  private final Canvas face = new Canvas();
  private final InvalidationListener recolor = ignored -> paint();
  private List<AnswerRecord> answers = List.of();
  private int current;

  private final boolean ocean;

  TrailProgress(int length, boolean ocean) {
    this.ocean = ocean;
    this.length = length;
    setMinWidth(0);
    setMinHeight(37);
    setPrefSize(545, 37);
    setMaxWidth(640);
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
    double radius = Math.max(2, Math.min(7, step * .29));
    g.setLineCap(StrokeLineCap.ROUND);
    g.setStroke(p.mutedInk().deriveColor(0, 1, 1, .52)); g.setLineWidth(1.7);
    g.setLineDashes(2, 5);
    double previousX = 0, previousY = 0;
    for (int i = 0; i < length; i++) {
      double x = length == 1 ? w / 2 : pad + step * i;
      double y = h * .55 + (ocean ? 0 : Math.sin(i * 1.37) * 5);
      if (i > 0) {
        g.beginPath(); g.moveTo(previousX, previousY);
        g.bezierCurveTo(previousX + step / 2, previousY, x - step / 2, y, x, y); g.stroke();
      }
      previousX = x; previousY = y;
    }
    g.setLineDashes();
    for (int i = 0; i < length; i++) {
      double x = length == 1 ? w / 2 : pad + step * i;
      double y = h * .55 + (ocean ? 0 : Math.sin(i * 1.37) * 5);
      boolean answered = i < answers.size();
      boolean right = answered && answers.get(i).correct();
      Color edge = answered ? (right ? p.success() : p.warning())
          : i == current ? (ocean ? p.accent() : p.success()) : p.mutedInk();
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
        g.setLineWidth(1.7); g.strokeLine(x, y - radius, x, y - radius - 7);
        g.setFill(edge);
        g.fillPolygon(new double[] {x, x + 7, x}, new double[] {y - radius - 8, y - radius - 6, y - radius - 3}, 3);
      }
    }
  }
}
