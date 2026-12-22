package xyz.ax1e.multiplication.app;

import desk.ui.theme.DeskThemeManager;
import desk.ui.theme.ThemePalette;
import javafx.beans.InvalidationListener;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

/** Original four-panel illustrations printed in the active theme's inks. */
final class StoryPlate extends Region {
  private final Canvas canvas = new Canvas();
  private final InvalidationListener recolor = ignored -> paint();
  private final int plate;

  StoryPlate(int plate, double height) {
    this.plate = plate;
    setPrefHeight(height);
    setMinHeight(height);
    setMaxHeight(height);
    setMinWidth(0);
    setMouseTransparent(true);
    getChildren().add(canvas);
    sceneProperty().addListener((o, previous, current) -> {
      if (previous != null) DeskThemeManager.revisionProperty().removeListener(recolor);
      if (current != null) {
        DeskThemeManager.revisionProperty().addListener(recolor);
        paint();
      }
    });
  }

  @Override
  protected void layoutChildren() {
    canvas.setWidth(getWidth());
    canvas.setHeight(getHeight());
    paint();
  }

  private void paint() {
    var g = canvas.getGraphicsContext2D();
    double width = canvas.getWidth(), height = canvas.getHeight();
    if (width <= 0 || height <= 0) return;
    var p = DeskThemeManager.palette();
    var paper = p.surfaceBg();
    g.clearRect(0, 0, width, height);
    double scale = Math.min(width / 252, height / 166);
    g.save();
    g.translate((width - 252 * scale) / 2, (height - 166 * scale) / 2);
    g.scale(scale, scale);
    // Block-print skyline, sun, and two layers of hills.
    g.setFill(mix(paper, p.accent(), plate == 3 ? .32 : .11));
    g.fillRoundRect(1, 3, 250, 150, 100, 100);
    g.setFill(mix(paper, p.warning(), .85));
    g.fillOval(30, 15, 31, 31);
    g.setStroke(mix(paper, p.accent(), .38));
    g.setLineWidth(1.3);
    for (int i = 0; i < 3; i++) {
      int x = 68 + i * 33, y = 31 + (i % 2) * 11;
      g.strokeLine(x, y, x + 7, y);
      g.strokeLine(x + 11, y, x + 13, y);
    }
    g.setFill(mix(paper, p.purple(), .27));
    g.beginPath();
    g.moveTo(6, 105);
    g.bezierCurveTo(49, 50, 76, 80, 111, 66);
    g.bezierCurveTo(160, 26, 201, 49, 246, 94);
    g.lineTo(239, 124);
    g.lineTo(18, 123);
    g.closePath();
    g.fill();
    g.setFill(mix(paper, p.success(), .49));
    g.beginPath();
    g.moveTo(5, 110);
    g.bezierCurveTo(71, 66, 101, 109, 171, 83);
    g.bezierCurveTo(211, 70, 235, 84, 249, 102);
    g.lineTo(230, 129);
    g.lineTo(19, 129);
    g.closePath();
    g.fill();

    tree(g, p, 42, 101, .8);
    tree(g, p, 57, 98, .62);
    tree(g, p, 220, 91, .55);
    village(g, p);
    // A ribbon of river takes the place of the path in the middle chapter.
    g.setStroke(mix(paper, plate == 1 ? p.accent() : p.warning(), .43));
    g.setLineWidth(9);
    g.setLineCap(StrokeLineCap.ROUND);
    g.beginPath();
    g.moveTo(186, 98);
    g.bezierCurveTo(168, 111, 128, 104, 119, 114);
    g.bezierCurveTo(115, 124, 166, 120, 157, 136);
    g.stroke();
    if (plate == 1) bridge(g, p);
    fox(g, p, plate == 3 ? 121 : 48, 96, .91);
    // Quiet printer's hatch marks below the illustration.
    g.setStroke(mix(paper, p.ink(), .34));
    g.setLineWidth(1.4);
    for (int i = 0; i < 14; i++) {
      int x = 18 + i * 16;
      int y = 142 + i % 3 * 3;
      g.strokeLine(x, y, x + 4 + i % 4, y - 1);
    }
    g.restore();
  }

  private void village(GraphicsContext g, ThemePalette p) {
    var stone = mix(p.surfaceBg(), p.warning(), .31);
    var roof = mix(p.purple(), p.ink(), .22);
    g.setFill(stone);
    if (plate == 0) {
      g.fillRoundRect(161, 67, 45, 37, 3, 3);
      polygon(g, roof, 153, 69, 182, 44, 211, 69);
      g.setFill(mix(p.ink(), p.purple(), .3));
      g.fillRoundRect(183, 85, 10, 19, 5, 5);
      g.setFill(p.warning());
      g.fillOval(168, 77, 9, 9);
      g.setStroke(p.ink());
      g.setLineWidth(2.2);
      for (int i = 0; i < 4; i++) g.strokeLine(146 + i * 6, 91, 146 + i * 6, 104);
      g.strokeLine(144, 95, 169, 97);
    } else {
      int x = plate == 1 ? 190 : 170;
      g.fillRoundRect(x, 49, 33, 54, 4, 4);
      polygon(g, roof, x - 5, 51, x + 16, 24, x + 38, 51);
      g.setFill(plate == 3 ? p.warning() : roof);
      g.fillRoundRect(x + 10, 63, 12, 17, 7, 7);
      g.setStroke(mix(p.surfaceBg(), p.ink(), .4));
      g.setLineWidth(1.2);
      g.strokeLine(x + 16, 64, x + 16, 80);
      g.strokeLine(x + 11, 72, x + 21, 72);
      if (plate == 3) {
        g.setStroke(p.warning());
        g.setLineWidth(2);
        for (int i = 0; i < 3; i++)
          g.strokeLine(x + 35, 57 + 8 * i, x + 44, 52 + 10 * i);
      }
    }
  }

  private static void tree(GraphicsContext g, ThemePalette p, double x, double y, double s) {
    g.save();
    g.translate(x, y);
    g.scale(s, s);
    g.setStroke(mix(p.purple(), p.ink(), .4));
    g.setLineWidth(3);
    g.strokeLine(0, -26, 0, 1);
    g.setFill(mix(p.surfaceBg(), p.success(), .78));
    g.fillOval(-11, -42, 22, 30);
    g.setStroke(mix(p.success(), p.ink(), .28));
    g.setLineWidth(1.3);
    g.strokeLine(0, -32, 0, -10);
    g.strokeLine(0, -19, 5, -25);
    g.restore();
  }

  private static void bridge(GraphicsContext g, ThemePalette p) {
    g.setStroke(mix(p.ink(), p.warning(), .45));
    g.setLineWidth(4);
    g.strokeLine(120, 113, 165, 104);
    g.strokeLine(119, 101, 164, 92);
    g.setLineWidth(2);
    for (int i = 0; i < 5; i++)
      g.strokeLine(120 + i * 11, 98 - i * 2, 120 + i * 11, 114 - i * 2);
  }

  private static void fox(GraphicsContext g, ThemePalette p, double x, double y, double s) {
    g.save();
    g.translate(x, y);
    g.scale(s, s);
    Color orange = mix(p.warning(), p.danger(), .31);
    Color outline = mix(p.ink(), p.warning(), .22);
    g.setFill(orange);
    g.beginPath();
    g.moveTo(10, 25);
    g.bezierCurveTo(-20, 33, -29, 11, -32, -3);
    g.bezierCurveTo(-12, -3, 5, 3, 10, 25);
    g.fill();
    polygon(g, p.surfaceBg(), -32, -3, -17, -1, -24, 4, -26, 10);
    g.setFill(orange);
    g.fillOval(2, 6, 34, 30);
    polygon(g, orange, 17, 5, 13, -17, 28, -10, 41, -21, 42, 1, 52, 4, 37, 13, 23, 12);
    polygon(g, p.surfaceBg(), 27, 4, 52, 4, 36, 13);
    polygon(g, outline, 48, 3, 53, 3, 51, 7);
    g.setFill(outline);
    g.fillOval(32, -4, 3.5, 4);
    g.fillRoundRect(7, 31, 10, 5, 4, 4);
    g.fillRoundRect(25, 30, 10, 5, 4, 4);
    polygon(g, p.accent(), 17, 9, 37, 11, 32, 15, 18, 15);
    polygon(g, p.accent(), 21, 14, 25, 14, 20, 24, 15, 23);
    g.restore();
  }

  private static Color mix(Color from, Color to, double amount) {
    return from.interpolate(to, amount);
  }

  private static void polygon(GraphicsContext g, Color color, double... coordinates) {
    g.setFill(color);
    g.beginPath();
    g.moveTo(coordinates[0], coordinates[1]);
    for (int i = 2; i < coordinates.length; i += 2)
      g.lineTo(coordinates[i], coordinates[i + 1]);
    g.closePath();
    g.fill();
  }
}
