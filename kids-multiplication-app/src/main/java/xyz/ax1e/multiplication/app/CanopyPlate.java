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
    setPrefSize(372, stamped ? 208 : 288);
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
    Color canopy = p.success().deriveColor(12, .85, 1, 1);
    Color sky = p.surfaceBg().interpolate(canopy, dark ? .19 : .25);
    Color forest = p.success().interpolate(p.surfaceBg(), dark ? .53 : .16);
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
    Color navy = p.accent().deriveColor(-30, 1.3, .32, 1);
    Color blue = navy.interpolate(canopy, .21);
    Color ivory = p.warning().deriveColor(0, .08, 1.2, 1);
    Color gold = p.warning().deriveColor(3, .9, 1.15, 1);
    Color branch = canopy.deriveColor(6, 1, .5, 1);

    // Tail feathers behind the perch.
    shape(g, navy, "M155 150 L109 209 Q107 217 121 212 Q122 219 131 211 Q140 216 165 166Z");
    shape(g, blue, "M151 158 L114 208 Q127 205 161 171Z");
    shape(g, branch, "M106 198 Q210 177 309 165 L309 169 Q198 185 106 211Z");
    g.setLineCap(StrokeLineCap.ROUND);
    g.setStroke(branch); g.setLineWidth(2.4); g.strokeLine(267, 172, 293, 151);
    leaf(g, 287, 156, 32, 12, -32, canopy, branch);
    leaf(g, 282, 161, 20, 9, -92, forest, branch);

    // The breast and nape share a single curved silhouette.
    shape(g, navy, "M137 167 Q140 131 169 106 C181 94 170 55 207 57 "
        + "Q227 58 219 87 C238 118 217 143 196 155 Q193 181 163 172 L146 179Z");
    shape(g, blue, "M179 99 Q176 59 203 60 Q176 89 219 112 Q226 150 187 152 Q202 134 179 99Z");
    shape(g, ivory, "M214 61 Q199 58 190 81 C184 100 194 101 197 119 "
        + "C201 137 229 132 219 111 Q207 99 220 82Z");
    shape(g, fruit, "M145 160 L165 157 L150 178Z");
    shape(g, blue, "M130 175 C133 146 150 106 172 106 C206 104 188 162 130 175Z");
    shape(g, navy, "M131 173 Q164 162 182 134 Q173 166 131 173Z "
        + "M137 158 Q149 151 156 137 Q157 146 167 136 Q168 145 181 131 "
        + "Q171 150 165 141 Q156 150 154 143 Q149 154 137 158Z");
    shape(g, blue.brighter(), "M141 139 Q154 106 176 110 Q160 111 141 139Z");

    // Amber bill with a dark tip and a narrow highlight.
    shape(g, fruit, "M218 62 C250 52 294 70 291 104 Q272 92 228 96 Q213 90 218 62Z");
    shape(g, gold, "M218 62 C250 52 294 70 291 104 Q263 80 219 83Z");
    shape(g, ivory.interpolate(gold, .42), "M222 63 Q254 59 272 75 Q248 64 222 67Z");
    shape(g, navy, "M291 104 Q288 81 273 75 Q261 74 269 90Z");
    shape(g, navy, "M214 60 Q218 78 215 83 Q218 94 229 96 Q216 88 220 61Z");
    g.setFill(gold); g.fillOval(196, 67, 17, 17);
    g.setFill(blue.brighter()); g.fillOval(197, 68, 15, 15);
    g.setFill(navy); g.fillOval(200, 70, 11, 11);
    g.setFill(ivory); g.fillOval(205, 71, 4, 4);
    for (int i = 0; i < 2; i++) {
      g.save(); g.translate(i * 21, -4 * i);
      g.setLineWidth(3.6); g.setStroke(i == 0 ? gold : fruit);
      g.beginPath(); g.moveTo(172, 174); g.lineTo(178, 182);
      g.quadraticCurveTo(186, 182, 183, 191);
      g.moveTo(175, 181); g.quadraticCurveTo(180, 182, 178, 192); g.stroke();
      g.restore();
    }
    if (stamped) {
      g.translate(321, 42); g.rotate(9); g.setFill(cream); g.fillOval(-22, -22, 44, 44);
      g.setStroke(outline); g.setLineWidth(1.8); g.strokeOval(-17, -17, 34, 34);
      g.strokeLine(-8, 0, -2, 7); g.strokeLine(-2, 7, 10, -8);
    }
    g.restore();
  }

  private static void shape(GraphicsContext g, Color color, String path) {
    g.beginPath();
    g.appendSVGPath(path);
    g.setFill(color);
    g.fill();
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
