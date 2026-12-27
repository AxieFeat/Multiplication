package xyz.ax1e.multiplication.app;

import desk.ui.theme.DeskThemeManager;
import javafx.beans.InvalidationListener;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;

/** A hand-drawn underwater panorama in resolution-independent coordinates. */
final class ReefWindow extends Region {
  private final Canvas glass = new Canvas();
  private final InvalidationListener recolor = ignored -> paint();
  private final boolean foundTreasure;

  ReefWindow(boolean foundTreasure) {
    this.foundTreasure = foundTreasure;
    setMinWidth(0);
    setMinHeight(76);
    setPrefSize(760, foundTreasure ? 140 : 118);
    setMouseTransparent(true);
    getChildren().add(glass);
    sceneProperty().addListener((o, old, scene) -> {
      if (old != null) DeskThemeManager.revisionProperty().removeListener(recolor);
      if (scene != null) DeskThemeManager.revisionProperty().addListener(recolor);
      paint();
    });
  }

  @Override
  protected void layoutChildren() {
    if (getWidth() != glass.getWidth() || getHeight() != glass.getHeight()) {
      glass.setWidth(getWidth());
      glass.setHeight(getHeight());
      paint();
    }
  }

  private void paint() {
    double w = glass.getWidth(), h = glass.getHeight();
    if (w < 1 || h < 1) return;
    var p = DeskThemeManager.palette();
    var g = glass.getGraphicsContext2D();
    boolean dark = DeskThemeManager.isDark();
    Color waterline = p.success().interpolate(p.surfaceBg(), dark ? .59 : .57);
    Color deep = p.accent().interpolate(p.success(), .49).interpolate(p.surfaceBg(), dark ? .64 : .11);
    Color ink = dark ? p.surfaceBg() : p.ink().interpolate(deep, .35);
    Color sand = p.warning().interpolate(p.workspaceBg(), dark ? .18 : .61);
    Color coral = p.danger().interpolate(p.warning(), .30);
    Color sun = p.warning().deriveColor(9, .86, 1.12, 1);
    g.setTransform(1, 0, 0, 1, 0, 0); g.clearRect(0, 0, w, h);
    g.save();
    // On the start page the actual workspace reef shows through the card.
    if (foundTreasure) {
      // Rounded observation window. Never scale the submarine with the window aspect ratio.
      double r = 24;
      g.beginPath(); g.moveTo(r, 0); g.lineTo(w - r, 0); g.quadraticCurveTo(w, 0, w, r);
      g.lineTo(w, h - r); g.quadraticCurveTo(w, h, w - r, h); g.lineTo(r, h);
      g.quadraticCurveTo(0, h, 0, h - r); g.lineTo(0, r); g.quadraticCurveTo(0, 0, r, 0); g.clip();
      g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
          new Stop(0, waterline), new Stop(1, deep)));
      g.fillRect(0, 0, w, h);
      g.setFill(sand.deriveColor(0, 1, 1, .14));
      for (double x = -w * .25; x < w; x += Math.max(w * .25, 115)) {
        g.fillPolygon(new double[] {x, x + 24, x + 119, x + 80}, new double[] {0, 0, h, h}, 4);
      }
      // Silhouettes: schooling fish swim towards the observation window.
      for (int i = 0; i < 7; i++) {
        double x = w * (.12 + (i % 4) * .046), y = h * (.29 + .09 * (i / 4) + .08 * Math.sin(i * 2.5));
        double size = Math.min(20, w / 39);
        fish(g, x, y, size, deep.deriveColor(0, 1, 1, .68));
      }
      g.setFill(deep.interpolate(ink, .09));
      g.beginPath(); g.moveTo(0, h * .82); g.bezierCurveTo(w * .23, h * .65, w * .48, h * .99, w * .68, h * .81);
      g.quadraticCurveTo(w * .9, h * .72, w, h * .79); g.lineTo(w, h); g.lineTo(0, h); g.fill();
      g.setFill(ink.interpolate(deep, .54));
      g.beginPath(); g.moveTo(0, h * .89); g.bezierCurveTo(w * .19, h * .74, w * .32, h * .99, w * .52, h * .94);
      g.quadraticCurveTo(w * .81, h * .77, w, h * .93); g.lineTo(w, h); g.lineTo(0, h); g.fill();
      reeds(g, w * .06, h, h * .32, ink.interpolate(p.success(), .46));
      reeds(g, w * .90, h, h * .23, ink.interpolate(p.success(), .59));
      reeds(g, w * .96, h, h * .38, ink.interpolate(p.success(), .36));
      sprig(g, w * .15, h, h * .18, coral);
      sprig(g, w * .845, h * .97, h * .26, coral);
    }
    // Air bubbles are offset to keep them distinct from the portholes.
    double s = Math.min(w / 430, h / 103);
    double center = w * (foundTreasure ? .52 : .5);
    g.setStroke(sand.deriveColor(0, 1, 1, .9)); g.setLineWidth(1.5);
    for (int i = 0; i < 8; i++) {
      double x = center - (80 + i * 10) * s, y = h * .55 - (i * 3 + (i % 3) * 5) * s;
      double d = (3 + 2.1 * (i % 3)) * s; g.strokeOval(x, y, d, d);
    }
    if (foundTreasure) {
      chest(g, w, h, p.warning());
    } else {
      submarine(g, center, h * .62, s, sun, sand, waterline.interpolate(deep, .5), ink);
    }
    g.restore();
  }

  private static void chest(GraphicsContext g, double width, double height, Color amber) {
    double scale = Math.min(width / 470, height / 330);
    g.save();
    g.translate(width / 2, height / 2);
    g.scale(scale, scale);
    g.translate(-216, -140);

    Color wood = amber.deriveColor(-10, .53, .68, 1);
    Color shadow = wood.deriveColor(0, 1, .76, 1);
    Color gold = amber.deriveColor(-3, .65, 1.08, 1);
    Color gleam = gold.deriveColor(0, .44, 1.1, 1);
    Color edge = wood.deriveColor(0, .27, .22, 1);
    g.setLineWidth(5.5);
    g.setLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
    g.setStroke(edge);

    // Rounded lid and wooden panels under the brass frame.
    g.setFill(shadow);
    part(g, "M6 262 V84 Q7 35 33 9 H399 Q425 35 426 84 V262Z");
    g.setFill(wood);
    g.fillRoundRect(17, 17, 398, 43, 90, 38);
    g.fillRoundRect(18, 148, 396, 83, 95, 70);
    g.setFill(gold);
    part(g, "M0 102 V74 Q0 30 20 1 H52 Q38 14 38 78 H394 Q394 14 380 1 H412 Q432 30 432 74 V102Z");
    part(g, "M6 128 H37 V250 H395 V128 H426 V276 H6Z");
    part(g, "M0 106 H432 V146 H395 V128 H37 V146 H0Z");
    g.setFill(gleam);
    g.fillRoundRect(12, 13, 22, 8, 6, 6);
    g.fillRoundRect(398, 13, 22, 8, 6, 6);
    for (int x : new int[] {116, 316}) {
      g.save();
      g.translate(x, 0);
      g.setFill(gold);
      part(g, "M-13 260 V67 Q-13 18 -5 0 H21 Q13 16 13 67 V260Z");
      g.setFill(gleam);
      g.fillRoundRect(-6, 5, 19, 8, 5, 5);
      g.setFill(amber);
      for (int y : new int[] {73, 105, 247}) {
        g.fillRoundRect(-16, y, 32, 29, 4, 4);
        g.strokeRoundRect(-16, y, 32, 29, 4, 4);
      }
      g.restore();
    }
    for (int x : new int[] {0, 394}) {
      g.setFill(gold);
      g.fillRect(x, 238, 38, 42);
      g.strokeRect(x, 238, 38, 42);
    }
    g.setFill(amber);
    part(g, "M191 74 H241 V115 Q241 137 216 137 Q191 137 191 115Z");
    g.setFill(gleam);
    g.fillRoundRect(196, 78, 40, 6, 4, 4);
    g.setFill(shadow);
    g.fillOval(209, 91, 14, 14);
    g.fillRoundRect(211, 100, 10, 18, 5, 5);
    g.restore();
  }

  private static void submarine(GraphicsContext g, double x, double y, double s,
      Color hull, Color brass, Color glass, Color metal) {
    g.save();
    g.translate(x, y);
    g.scale(s, s);
    g.translate(-130, -69);
    g.setLineCap(StrokeLineCap.ROUND);
    g.setStroke(metal);
    g.setLineWidth(1.7);
    Color shade = hull.deriveColor(-10, 1, .96, 1);
    Color highlight = hull.deriveColor(0, .4, 1.1, 1);
    g.setFill(metal.interpolate(glass, .52));
    part(g, "M138 34 V22 Q138 12 149 12 H153 V19 H148 Q144 19 144 23 V34Z");
    g.setFill(hull);
    g.fillRoundRect(149, 10, 6, 12, 4, 4);
    g.strokeRoundRect(149, 10, 6, 12, 4, 4);
    part(g, "M120 47 L125 36 Q126 32 132 32 H154 Q158 32 159 36 L162 47Z");
    g.setFill(shade.darker());
    for (int i = 0; i < 4; i++) g.fillOval(130 + 7 * i, 37, 2.5, 2.5);

    g.setFill(hull);
    part(g, "M73 69 L69 49 Q68 46 72 47 H78 L95 69 L78 92 H70 Q68 92 69 89Z");
    part(g, "M62 69 C50 47 71 50 62 69 C50 92 71 89 62 69Z");
    g.setFill(brass);
    g.fillOval(58, 65, 9, 9);
    g.strokeOval(58, 65, 9, 9);

    g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
        new Stop(0, highlight), new Stop(.28, hull), new Stop(.74, hull), new Stop(1, shade)));
    part(g, "M65 68 Q105 41 163 45 C211 48 213 90 163 94 Q109 98 65 72Z");
    g.setFill(shade);
    g.beginPath();
    g.appendSVGPath("M78 77 Q112 89 162 86 Q187 85 197 75 Q190 92 161 93 Q112 96 78 77Z");
    g.fill();
    g.beginPath();
    g.moveTo(180, 48);
    g.quadraticCurveTo(174, 69, 181, 90);
    g.stroke();
    g.setFill(highlight);
    g.fillRoundRect(111, 50, 61, 3, 3, 3);
    g.setFill(shade);
    g.fillOval(69, 68, 19, 5);
    g.strokeOval(69, 68, 19, 5);
    for (int cx : new int[] {110, 136, 162}) {
      g.setStroke(metal);
      g.setFill(brass);
      g.setLineWidth(1.6);
      g.fillOval(cx - 10, 59, 20, 20);
      g.strokeOval(cx - 10, 59, 20, 20);
      g.setFill(glass);
      g.fillOval(cx - 7, 62, 14, 14);
      g.strokeOval(cx - 7, 62, 14, 14);
      g.setStroke(highlight);
      g.strokeLine(cx - 4, 69, cx, 65);
    }
    g.restore();
  }

  private static void part(GraphicsContext g, String path) {
    g.beginPath();
    g.appendSVGPath(path);
    g.fill();
    g.stroke();
  }

  private static void reeds(GraphicsContext g, double x, double y, double size, Color color) {
    g.setFill(color);
    for (int i = -2; i <= 2; i++) {
      double dx = i * size * .21, top = y - size * (1 - .09 * Math.abs(i));
      g.beginPath(); g.moveTo(x, y + 4);
      g.bezierCurveTo(x + dx - 14, y - size * .28, x + dx + 9, top + 16, x + dx, top);
      g.quadraticCurveTo(x + dx + 22, top + 17, x + 7, y + 4); g.fill();
    }
  }

  private static void sprig(GraphicsContext g, double x, double y, double h, Color color) {
    g.setStroke(color); g.setLineCap(StrokeLineCap.ROUND); g.setLineWidth(Math.max(2, h / 9));
    g.strokeLine(x, y, x, y - h); g.strokeLine(x, y - h * .31, x - h * .26, y - h * .57);
    g.strokeLine(x, y - h * .51, x + h * .25, y - h * .73);
    g.strokeLine(x - h * .23, y - h * .54, x - h * .23, y - h * .76);
  }

  private static void fish(GraphicsContext g, double x, double y, double size, Color color) {
    g.setFill(color); g.fillOval(x, y, size, size * .43);
    g.fillPolygon(new double[] {x + 2, x - size * .25, x - size * .25},
        new double[] {y + size * .22, y - size * .06, y + size * .5}, 3);
  }
}
