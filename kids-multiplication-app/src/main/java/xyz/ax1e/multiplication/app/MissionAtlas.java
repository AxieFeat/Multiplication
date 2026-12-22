package xyz.ax1e.multiplication.app;

import desk.ui.theme.ColorMode;
import desk.ui.theme.DeskThemeManager;
import desk.ui.theme.ThemePalette;
import javafx.beans.InvalidationListener;
import javafx.scene.AccessibleRole;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/** A still, theme-aware flight chart. Position tracks attempts, not speed or correctness. */
final class MissionAtlas extends Region {
  private static final String[] STOPS = {"Луна", "Марс", "Сатурн", "Нептун"};
  private static final double[] HEIGHTS = {.50, .33, .57, .36};

  private final Canvas map = new Canvas();
  private final boolean compact;
  private final InvalidationListener recolor = ignored -> paint();
  private double travel;

  MissionAtlas(int completed, int total, boolean compact) {
    this.compact = compact;
    setMinWidth(0);
    setMinHeight(compact ? 84 : 156);
    setPrefHeight(compact ? 84 : 190);
    setMaxHeight(compact ? 84 : 190);
    setAccessibleRole(AccessibleRole.IMAGE_VIEW);
    setFocusTraversable(false);
    map.setMouseTransparent(true);
    map.setManaged(false);
    getChildren().add(map);
    sceneProperty().addListener((o, oldScene, newScene) -> {
      if (oldScene != null) DeskThemeManager.revisionProperty().removeListener(recolor);
      if (newScene != null) {
        DeskThemeManager.revisionProperty().addListener(recolor);
        paint();
      }
    });
    setProgress(completed, total);
  }

  void setProgress(int completed, int total) {
    travel = total == 0 ? 0 : Math.clamp((double) completed / total, 0, 1);
    setAccessibleText("Маршрут: Луна, Марс, Сатурн, Нептун. Пройдено: " + completed + " из " + total);
    paint();
  }

  @Override
  protected void layoutChildren() {
    map.setWidth(getWidth());
    map.setHeight(getHeight());
    paint();
  }

  private void paint() {
    double w = map.getWidth(), h = map.getHeight();
    if (w < 1 || h < 1) return;
    var g = map.getGraphicsContext2D();
    var p = DeskThemeManager.palette();
    boolean night = DeskThemeManager.getColorMode() == ColorMode.DARK;
    Color horizon = night ? p.workspaceBg().interpolate(p.accent(), .28) : p.ink().interpolate(p.accent(), .29);
    Color sky = night ? p.surfaceBg() : p.ink();
    Color paper = night ? p.ink() : p.surfaceBg();
    g.clearRect(0, 0, w, h);
    g.save();
    g.beginPath();
    double r = Math.min(20, h / 4);
    g.moveTo(r, 0); g.lineTo(w - r, 0); g.quadraticCurveTo(w, 0, w, r);
    g.lineTo(w, h - r); g.quadraticCurveTo(w, h, w - r, h); g.lineTo(r, h);
    g.quadraticCurveTo(0, h, 0, h - r); g.lineTo(0, r); g.quadraticCurveTo(0, 0, r, 0);
    g.closePath(); g.clip();
    g.setFill(new LinearGradient(0, 0, 1, .6, true, CycleMethod.NO_CYCLE,
        new Stop(0, horizon), new Stop(1, sky)));
    g.fillRect(0, 0, w, h);

    // Registration arcs and hand-placed star field sit behind the navigable points.
    g.setLineWidth(1);
    g.setStroke(sky.interpolate(paper, .17));
    for (int i = 0; i < 3; i++)
      g.strokeOval(-w * .25 - i * 18, h * .53 - i * 15, w * .68 + i * 36, h * 1.8 + i * 30);
    g.setFill(sky.interpolate(paper, .56));
    for (int i = 0; i < (compact ? 27 : 53); i++) {
      double x = ((i * 181 + 37) % 941) / 941.0 * w, y = ((i * 61 + 23) % 127) / 127.0 * h;
      double size = i % 4 == 0 ? 2.5 : 1.5;
      g.fillOval(x, y, size, size);
      if (i % 11 == 0) spark(g, x, y, compact ? 3 : 4.5);
    }

    double left = w * .105, step = w * .79 / (STOPS.length - 1);
    double radius = Math.min(w * .036, compact ? 11 : 25);
    for (int i = 0; i < STOPS.length - 1; i++) {
      boolean crossed = travel * 3 >= i + 1;
      g.setStroke(crossed ? p.success().interpolate(paper, .23) : sky.interpolate(paper, .49));
      g.setLineWidth(crossed ? 2.8 : 1.5);
      if (!crossed) g.setLineDashes(3, 5);
      g.strokeLine(left + i * step, HEIGHTS[i] * h, left + (i + 1) * step, HEIGHTS[i + 1] * h);
      g.setLineDashes();
    }
    Color[] tones = {p.mutedInk().interpolate(paper, .55), p.danger().interpolate(p.warning(), .45),
        p.warning().interpolate(paper, .16), p.accent().interpolate(p.success(), .49)};
    for (int i = 0; i < STOPS.length; i++) {
      double x = left + i * step, y = HEIGHTS[i] * h, size = radius * (i == 0 ? .7 : i == 2 ? 1.22 : 1);
      planet(g, x, y, size, i, tones[i], sky, paper);
      g.setFill(paper);
      g.setFont(Font.font(p.fontFamily(), FontWeight.BOLD, compact ? 11 : 14));
      g.setTextAlign(TextAlignment.CENTER);
      g.fillText(STOPS[i], x, Math.min(h - 5, y + size + (compact ? 13 : 22)));
    }

    double position = travel * (STOPS.length - 1);
    int segment = Math.min(2, (int) position);
    double t = position - segment;
    double shipX = left + (segment + t) * step;
    double shipY = (HEIGHTS[segment] * (1 - t) + HEIGHTS[segment + 1] * t) * h - radius - (compact ? 8 : 18);
    g.save();
    g.translate(shipX, Math.max(compact ? 10 : 18, shipY));
    double scale = compact ? .67 : 1.06;
    g.scale(scale, scale);
    g.rotate(travel == 1 ? -12 : -24);
    g.setFill(p.warning());
    g.fillPolygon(new double[]{-5,-17,-8,-14,-4}, new double[]{-4,-6,0,5,4}, 5);
    g.setFill(p.danger().interpolate(paper, .24));
    g.fillPolygon(new double[]{5,-5,-9,-4,5}, new double[]{-1,-9,-9,0,2}, 5);
    g.fillPolygon(new double[]{4,-4,-9,-3,6}, new double[]{1,8,8,0,0}, 5);
    g.setFill(paper);
    g.beginPath(); g.moveTo(-7,-3); g.quadraticCurveTo(5,-9,15,0);
    g.quadraticCurveTo(5,8,-7,4); g.closePath(); g.fill();
    g.setFill(p.accent()); g.fillOval(3, -3, 6, 6);
    g.restore();
    g.restore();
  }

  private static void planet(GraphicsContext g, double x, double y, double r, int index,
      Color tone, Color sky, Color paper) {
    g.save();
    g.translate(x, y);
    g.setFill(tone);
    g.fillOval(-r, -r, 2 * r, 2 * r);
    g.save();
    g.beginPath(); g.arc(0, 0, r, r, 0, 360); g.closePath(); g.clip();
    g.setLineCap(StrokeLineCap.ROUND);
    if (index == 0) {
      g.setFill(tone.interpolate(sky, .20));
      g.fillOval(-r * .7, -r * .48, r * .60, r * .58);
      g.fillOval(r * .13, -r * .13, r * .48, r * .45);
      g.fillOval(-r * .22, r * .42, r * .30, r * .30);
    } else {
      g.rotate(index == 1 ? -18 : 13);
      g.setStroke(tone.interpolate(sky, .27)); g.setLineWidth(r * .22);
      g.strokeLine(-r, -.2 * r, .57 * r, -.2 * r);
      g.strokeLine(-.3 * r, .28 * r, r, .28 * r);
      g.setStroke(tone.interpolate(paper, .39)); g.setLineWidth(r * .13);
      g.strokeLine(-.65 * r, -.55 * r, .8 * r, -.55 * r);
    }
    g.restore();
    if (index == 2) {
      g.rotate(-16);
      g.setStroke(tone.interpolate(paper, .40)); g.setLineWidth(Math.max(2, r * .16));
      g.beginPath(); g.moveTo(-r * .78, -r * .23);
      g.bezierCurveTo(-r * 2.8, -r * .4, -r * 1.65, r * .7, .35 * r, r * .42);
      g.bezierCurveTo(r * 2.3, r * .15, r * 2.1, -r * .46, .92 * r, -r * .25); g.stroke();
    }
    g.restore();
  }

  private static void spark(GraphicsContext g, double x, double y, double r) {
    g.fillPolygon(new double[]{x,x+.23*r,x+r,x+.23*r,x,x-.23*r,x-r,x-.23*r},
        new double[]{y-r,y-.23*r,y,y+.23*r,y+r,y+.23*r,y,y-.23*r}, 8);
  }
}
