package xyz.ax1e.multiplication.app;

import desk.ui.theme.DeskThemeManager;
import desk.ui.theme.ThemePalette;
import javafx.beans.InvalidationListener;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

/** Screen-printed field guide illustration; all pigments come from the active DeskUI palette. */
final class CanopyPlate extends Region {
  private final Canvas paper = new Canvas();
  private final InvalidationListener recolor = ignored -> paint();
  private final boolean stamped;

  CanopyPlate(boolean stamped) {
    this.stamped = stamped;
    setMinWidth(0);
    setPrefSize(372, stamped ? 208 : 270);
    setMinHeight(stamped ? 156 : 198);
    setMouseTransparent(true);
    getChildren().add(paper);
    sceneProperty().addListener((o, old, scene) -> {
      if (old != null) DeskThemeManager.revisionProperty().removeListener(recolor);
      if (scene != null) DeskThemeManager.revisionProperty().addListener(recolor);
      paint();
    });
  }

  @Override
  protected void layoutChildren() {
    if (paper.getWidth() != getWidth() || paper.getHeight() != getHeight()) {
      paper.setWidth(getWidth());
      paper.setHeight(getHeight());
      paint();
    }
  }

  private void paint() {
    double w = paper.getWidth(), h = paper.getHeight();
    if (w < 1 || h < 1) return;
    var g = paper.getGraphicsContext2D();
    ThemePalette p = DeskThemeManager.palette();
    boolean dark = DeskThemeManager.isDark();
    Color canopy = p.success().interpolate(p.accent(), .20);
    Color sky = p.surfaceBg().interpolate(canopy, dark ? .19 : .25);
    Color forest = p.success().interpolate(p.surfaceBg(), dark ? .53 : .22);
    Color outline = dark ? p.surfaceBg() : p.ink().interpolate(canopy, .28);
    Color cream = p.workspaceBg().interpolate(p.warning(), dark ? .77 : .13);
    Color fruit = p.warning().interpolate(p.danger(), .23);
    g.setTransform(1, 0, 0, 1, 0, 0);
    g.clearRect(0, 0, w, h);
    g.save();
    // Clip the print itself. The scene remains freely resizable, without raster assets.
    g.beginPath();
    g.moveTo(20, 0); g.lineTo(w - 20, 0); g.quadraticCurveTo(w, 0, w, 20);
    g.lineTo(w, h - 20); g.quadraticCurveTo(w, h, w - 20, h);
    g.lineTo(20, h); g.quadraticCurveTo(0, h, 0, h - 20);
    g.lineTo(0, 20); g.quadraticCurveTo(0, 0, 20, 0); g.closePath(); g.clip();
    g.setFill(sky); g.fillRect(0, 0, w, h);
    double scale = Math.min(w / 378, h / 234);
    g.translate(w * .50 - 189 * scale, h * .50 - 117 * scale); g.scale(scale, scale);

    // Distant terraces, low sun, travel route and compass printed into the paper.
    g.setFill(cream); g.fillOval(206, 12, 118, 118);
    g.setStroke(canopy.deriveColor(0, 1, 1, .32)); g.setLineWidth(1.3);
    for (int i = 0; i < 4; i++) {
      g.beginPath(); g.moveTo(-160, 52 + i * 10);
      g.bezierCurveTo(-30, 95 + i * 10, 41, 12 + i * 7, 119, 41 + i * 10);
      g.bezierCurveTo(167, 63 + i * 9, 188, 87 + i * 9, 245, 50 + i * 11); g.stroke();
    }
    g.setFill(forest); g.beginPath(); g.moveTo(-200, 195);
    g.bezierCurveTo(-2, 244, 59, 130, 136, 166);
    g.bezierCurveTo(233, 214, 297, 119, 568, 133);
    g.lineTo(579, 405); g.lineTo(-200, 405); g.closePath(); g.fill();
    g.setStroke(cream); g.setLineWidth(2); g.setLineDashes(3, 6);
    g.beginPath(); g.moveTo(-20, 215); g.bezierCurveTo(54, 248, 45, 154, 98, 182);
    g.bezierCurveTo(126, 201, 88, 232, 171, 235); g.stroke(); g.setLineDashes();
    for (double[] dot : new double[][] {{24, 214}, {84, 180}}) {
      g.setStroke(cream); g.strokeOval(dot[0] - 4, dot[1] - 4, 8, 8);
    }

    // Two-color leaves, offset like the layers of a linocut.
    for (int i = 0; i < 4; i++) {
      leaf(g, 27 + 17 * i, 8 - 3 * i, 88 - i * 9, 27, 119 - i * 23, forest, canopy);
      leaf(g, 348 + 14 * i, 236, 78 + i * 4, 23, -139 + i * 17, outline, canopy);
    }
    // A single, oversized toucan, keeping the details well away from text and buttons.
    g.setStroke(outline); g.setLineWidth(6); g.setLineCap(StrokeLineCap.ROUND);
    g.strokeLine(113, 197, 308, 167); g.setLineWidth(3.2);
    g.strokeLine(272, 172, 295, 154);
    leaf(g, 286, 159, 32, 13, -20, forest, sky);
    g.setFill(outline);
    g.beginPath(); g.moveTo(156, 142); g.lineTo(105, 213); g.quadraticCurveTo(124, 222, 169, 169);
    g.lineTo(141, 207); g.quadraticCurveTo(174, 193, 184, 159); g.closePath(); g.fill();
    g.setStroke(fruit); g.setLineWidth(4); g.strokeLine(175, 166, 177, 185);
    g.strokeLine(190, 160, 193, 183); g.strokeLine(173, 185, 183, 184); g.strokeLine(189, 183, 200, 181);
    g.setFill(outline); g.beginPath(); g.moveTo(150, 153);
    g.bezierCurveTo(126, 118, 154, 116, 161, 88); g.bezierCurveTo(166, 53, 217, 51, 226, 86);
    g.bezierCurveTo(235, 113, 209, 147, 195, 164); g.bezierCurveTo(177, 182, 152, 167, 150, 153);
    g.closePath(); g.fill();
    g.setFill(cream); g.beginPath(); g.moveTo(203, 73);
    g.bezierCurveTo(226, 65, 227, 93, 220, 109); g.quadraticCurveTo(206, 133, 195, 133);
    g.quadraticCurveTo(183, 103, 191, 83); g.closePath(); g.fill();
    g.setFill(fruit); g.beginPath(); g.moveTo(216, 75);
    g.bezierCurveTo(235, 58, 282, 58, 300, 75); g.quadraticCurveTo(292, 92, 250, 96);
    g.quadraticCurveTo(229, 98, 216, 91); g.closePath(); g.fill();
    g.setFill(outline); g.beginPath(); g.moveTo(284, 65); g.quadraticCurveTo(299, 68, 301, 75);
    g.quadraticCurveTo(296, 83, 282, 88); g.quadraticCurveTo(290, 76, 284, 65); g.fill();
    g.setFill(outline); g.fillOval(206, 78, 6, 6);
    g.setFill(forest); g.beginPath(); g.moveTo(148, 127);
    g.bezierCurveTo(151, 110, 178, 107, 184, 123); g.quadraticCurveTo(177, 151, 143, 162);
    g.quadraticCurveTo(148, 147, 148, 127); g.fill();
    for (int i = 0; i < 3; i++) {
      g.setStroke(sky); g.setLineWidth(1.6); g.strokeLine(157 + i * 6, 144 - i * 4, 167 + i * 6, 128 - i * 2);
    }
    if (stamped) {
      g.translate(321, 42); g.rotate(9); g.setFill(cream); g.fillOval(-22, -22, 44, 44);
      g.setStroke(outline); g.setLineWidth(1.8); g.strokeOval(-17, -17, 34, 34);
      g.strokeLine(-8, 0, -2, 7); g.strokeLine(-2, 7, 10, -8);
    }
    g.restore();
  }

  private static void leaf(GraphicsContext g, double x, double y, double length,
      double width, double angle, Color fill, Color spine) {
    g.save(); g.translate(x, y); g.rotate(angle);
    g.setFill(fill); g.beginPath(); g.moveTo(0, 0);
    g.quadraticCurveTo(length * .39, -width, length, 0);
    g.quadraticCurveTo(length * .53, width, 0, 0); g.closePath(); g.fill();
    g.setStroke(spine); g.setLineWidth(1.3); g.strokeLine(2, 0, length * .82, 0);
    g.restore();
  }
}
