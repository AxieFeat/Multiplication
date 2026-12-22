package xyz.ax1e.multiplication.app;

import desk.ui.theme.DeskThemeManager;
import desk.ui.theme.ThemePalette;
import javafx.beans.InvalidationListener;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

/** A little illustrated seed packet. Every attempt grows the same garden; mistakes never wilt it. */
final class GardenPatch extends Region {
  private final Canvas canvas = new Canvas();
  private final InvalidationListener themeChanged = ignored -> paint();
  private double growth;

  GardenPatch(double height, double growth) {
    this.growth = growth;
    setMinSize(0, height);
    setPrefSize(310, height);
    setMaxHeight(height);
    setMouseTransparent(true);
    getChildren().add(canvas);
    // Detached question cards must not be retained by the global theme manager.
    sceneProperty().addListener((o, old, scene) -> {
      if (old != null) DeskThemeManager.revisionProperty().removeListener(themeChanged);
      if (scene != null) {
        DeskThemeManager.revisionProperty().addListener(themeChanged);
        paint();
      }
    });
  }

  void grow(double fraction) {
    growth = Math.clamp(fraction, 0, 1);
    paint();
  }

  @Override
  protected void layoutChildren() {
    canvas.setWidth(getWidth());
    canvas.setHeight(getHeight());
    paint();
  }

  private void paint() {
    double w = canvas.getWidth();
    double h = canvas.getHeight();
    if (w <= 0 || h <= 0) return;
    GraphicsContext g = canvas.getGraphicsContext2D();
    ThemePalette p = DeskThemeManager.palette();
    Color green = p.success().interpolate(p.ink(), .25);
    Color sky = p.surfaceBg().interpolate(p.success(), .11);
    Color ochre = p.warning().interpolate(p.ink(), .18);
    g.clearRect(0, 0, w, h);
    g.save();
    g.beginPath();
    double r = Math.min(20, Math.min(w, h) / 4);
    g.moveTo(r, 0);
    g.arcTo(w, 0, w, r, r);
    g.arcTo(w, h, w - r, h, r);
    g.arcTo(0, h, 0, h - r, r);
    g.arcTo(0, 0, r, 0, r);
    g.closePath();
    g.clip();
    g.setFill(sky);
    g.fillRect(0, 0, w, h);

    // Flat fills extend to the full postcard even when its aspect ratio changes.
    g.setFill(sky.interpolate(p.success(), .14));
    g.fillOval(-.3 * w, .46 * h, 1.15 * w, .93 * h);
    g.setFill(sky.interpolate(p.success(), .26));
    g.fillOval(.25 * w, .54 * h, 1.35 * w, 1.05 * h);
    g.setFill(sky.interpolate(p.success(), .35));
    g.fillRect(0, .87 * h, w, .13 * h);

    double s = Math.min(w / 330, h / 174);
    g.translate((w - 330 * s) / 2, h - 174 * s);
    g.scale(s, s);
    g.setLineCap(StrokeLineCap.ROUND);
    g.setFill(p.surfaceBg());
    cloud(g, 51, 29);
    cloud(g, 168, 19);
    g.setFill(p.warning().interpolate(p.surfaceBg(), .22));
    g.fillOval(264, 21, 33, 33);
    g.setStroke(p.warning().interpolate(sky, .32));
    g.setLineWidth(2.6);
    for (int n = 0; n < 8; n++) {
      double angle = n * Math.PI / 4;
      g.strokeLine(280 + 21 * Math.cos(angle), 37 + 21 * Math.sin(angle),
          280 + 25 * Math.cos(angle), 37 + 25 * Math.sin(angle));
    }

    // One growing plant per bed, from two seed leaves to a full daisy.
    double[] heights = {43, 74, 59, 88, 52};
    for (int i = 0; i < heights.length; i++) {
      double x = 33 + i * 65;
      double top = 149 - heights[i] * (.24 + .76 * growth);
      g.setStroke(green);
      g.setLineWidth(3.2);
      g.strokeLine(x, 149, x, top);
      leaf(g, x - 1, (149 + top) / 2, -1, green);
      leaf(g, x + 1, (149 + top) / 2 - 4, 1, p.success());
      if (growth + .0001 >= .24 + i * .12) {
        Color petals = switch (i % 3) {
          case 0 -> p.warning().interpolate(sky, .17);
          case 1 -> p.purple().interpolate(sky, .37);
          default -> p.danger().interpolate(sky, .39);
        };
        g.setFill(petals);
        double radius = 4 + growth * 3;
        for (int k = 0; k < 7; k++) {
          double a = k * Math.PI * 2 / 7;
          g.fillOval(x + Math.cos(a) * radius - radius / 1.5,
              top + Math.sin(a) * radius - radius / 1.5, radius * 1.4, radius * 1.4);
        }
        g.setFill(ochre);
        g.fillOval(x - 3.8, top - 3.8, 7.6, 7.6);
      }
    }
    g.setFill(ochre.interpolate(sky, .24));
    g.fillRoundRect(14, 146, 302, 11, 5, 5);
    g.setFill(ochre.interpolate(sky, .10));
    g.fillRoundRect(20, 154, 290, 12, 4, 4);
    g.setStroke(ochre.interpolate(sky, .50));
    g.setLineWidth(1.8);
    g.strokeLine(37, 159, 84, 159);
    g.strokeLine(212, 161, 277, 161);
    g.restore();
  }

  private static void cloud(GraphicsContext g, double x, double y) {
    g.fillOval(x, y, 22, 14);
    g.fillOval(x + 13, y - 7, 24, 21);
    g.fillOval(x + 30, y + 1, 21, 13);
  }

  private static void leaf(GraphicsContext g, double x, double y, int side, Color color) {
    g.setFill(color);
    g.beginPath();
    g.moveTo(x, y);
    g.quadraticCurveTo(x + 1.5 * side, y - 12, x + 13 * side, y - 12);
    g.quadraticCurveTo(x + 14 * side, y - 2, x, y);
    g.closePath();
    g.fill();
  }
}
