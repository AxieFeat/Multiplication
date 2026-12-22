package xyz.ax1e.multiplication.app;

import desk.ui.theme.DeskThemeManager;
import desk.ui.theme.ThemePalette;
import javafx.beans.InvalidationListener;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

/** Vector shop counter. Each attempted question fills the jar; sweets are never taken away. */
final class SweetCounter extends Region {
  private final Canvas canvas = new Canvas();
  private final InvalidationListener themeChanged = ignored -> paint();
  private final boolean fullShop;
  private int packed;
  private int capacity;

  SweetCounter(boolean fullShop, double height, int packed, int capacity) {
    this.fullShop = fullShop;
    this.capacity = Math.max(1, capacity);
    this.packed = Math.clamp(packed, 0, this.capacity);
    setMinSize(0, height);
    setPrefSize(fullShop ? 475 : 104, height);
    setMaxHeight(height);
    setMouseTransparent(true);
    getChildren().add(canvas);
    sceneProperty().addListener((o, old, scene) -> {
      if (old != null) DeskThemeManager.revisionProperty().removeListener(themeChanged);
      if (scene != null) {
        DeskThemeManager.revisionProperty().addListener(themeChanged);
        paint();
      }
    });
  }

  void fillTo(int count, int total) {
    capacity = Math.max(1, total);
    packed = Math.clamp(count, 0, capacity);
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
    Color berry = p.danger().interpolate(p.purple(), .38);
    Color milk = p.surfaceBg();
    g.clearRect(0, 0, w, h);
    g.save();
    g.setLineCap(StrokeLineCap.ROUND);
    if (!fullShop) {
      double scale = Math.min(w / 110, h / 128);
      g.translate((w - 110 * scale) / 2, h - scale * 128);
      g.scale(scale, scale);
      jar(g, 4, 1, p, berry, packed, capacity);
      g.restore();
      return;
    }

    // Scalloped fabric, evenly spaced across any window width.
    g.setFill(milk.interpolate(berry, .10));
    g.fillRoundRect(0, 0, w, h, 18, 18);
    int stripes = Math.max(5, (int) Math.round(w / 38));
    double sw = w / stripes;
    for (int i = 0; i < stripes; i++) {
      g.setFill(i % 2 == 0 ? berry : milk.interpolate(berry, .28));
      g.fillRoundRect(i * sw, 0, sw + .4, 25, 16, 16);
      g.fillRect(i * sw, 0, sw + .4, 13);
    }
    g.setFill(milk.interpolate(berry, .26));
    g.fillRoundRect(0, h - 15, w, 15, 8, 8);
    g.setFill(berry);
    g.fillRoundRect(0, h - 15, w, 4, 3, 3);

    double s = Math.min(w / 440, (h - 29) / 143);
    g.translate((w - 440 * s) / 2, h - 14 - 143 * s);
    g.scale(s, s);
    pop(g, 49, 56, 22, berry, p);
    pop(g, 82, 45, 28, p.purple(), p);
    g.setFill(p.accent().interpolate(milk, .27));
    g.fillRoundRect(42, 105, 50, 37, 12, 12);
    jar(g, 151, 14, p, berry, packed, capacity);
    sweet(g, 289, 121, p.success(), p);
    sweet(g, 323, 107, berry, p);
    sweet(g, 353, 123, p.warning(), p);
    g.setFill(p.purple().interpolate(milk, .34));
    g.fillRoundRect(268, 134, 110, 8, 6, 6);
    g.restore();
  }

  private static void jar(GraphicsContext g, double x, double y, ThemePalette p,
      Color berry, int packed, int capacity) {
    g.save();
    g.translate(x, y);
    Color milk = p.surfaceBg();
    g.setFill(milk.interpolate(p.accent(), .13));
    g.fillRoundRect(6, 22, 91, 103, 23, 23);
    g.setStroke(p.accent().interpolate(milk, .30));
    g.setLineWidth(3);
    g.strokeRoundRect(6, 22, 91, 103, 23, 23);
    g.setLineWidth(4);
    g.setStroke(milk);
    g.strokeLine(14, 45, 14, 63);
    Color[] flavors = {berry, p.warning(), p.success(), p.purple()};
    // The four round lengths (5, 10, 15, 20) fit at one sweet per answer,
    // including the shorter custom round that repeats only previously missed questions.
    int columns = Math.min(5, (int) Math.ceil(Math.sqrt(capacity)));
    int rows = (int) Math.ceil((double) capacity / columns);
    double stepX = 71.0 / columns;
    double stepY = Math.min(stepX, 83.0 / rows);
    double radius = Math.min(9, Math.min(stepX, stepY) * .40);
    g.setLineWidth(Math.max(1, radius * .24));
    for (int i = 0; i < packed; i++) {
      double cx = 16 + (i % columns + .5) * stepX;
      double cy = 120 - (i / columns + .5) * stepY;
      Color color = flavors[i % flavors.length];
      g.setFill(color);
      g.fillOval(cx - radius, cy - radius, 2 * radius, 2 * radius);
      g.setStroke(color.interpolate(milk, .70));
      g.strokeLine(cx - radius / 3, cy + radius / 3, cx + radius / 3, cy - radius / 3);
    }
    g.setFill(berry);
    g.fillRoundRect(12, 15, 80, 14, 6, 6);
    g.setFill(berry.interpolate(milk, .42));
    g.fillRoundRect(15, 15, 73, 4, 4, 4);
    g.setFill(p.warning());
    g.fillOval(43, 1, 17, 15);
    g.restore();
  }

  private static void pop(GraphicsContext g, double x, double y, double r,
      Color fill, ThemePalette p) {
    g.setStroke(p.mutedInk());
    g.setLineWidth(4);
    g.strokeLine(x, y + 7, x, 119);
    g.setFill(fill);
    g.fillOval(x - r, y - r, 2 * r, 2 * r);
    g.setStroke(fill.interpolate(p.surfaceBg(), .77));
    g.setLineWidth(3.4);
    g.beginPath();
    g.moveTo(x, y);
    for (int i = 1; i < 75; i++) {
      double a = i * .14;
      double rr = r * .0108 * i;
      g.lineTo(x + Math.cos(a) * rr, y + Math.sin(a) * rr);
    }
    g.stroke();
  }

  private static void sweet(GraphicsContext g, double x, double y, Color fill,
      ThemePalette p) {
    g.setFill(fill.interpolate(p.surfaceBg(), .24));
    g.fillPolygon(new double[] {x - 8, x - 19, x - 19}, new double[] {y, y - 7, y + 7}, 3);
    g.fillPolygon(new double[] {x + 8, x + 19, x + 19}, new double[] {y, y - 7, y + 7}, 3);
    g.setFill(fill);
    g.fillRoundRect(x - 11, y - 9, 22, 18, 15, 15);
    g.setStroke(fill.interpolate(p.surfaceBg(), .7));
    g.setLineWidth(2);
    g.strokeLine(x - 3, y + 4, x + 2, y - 4);
  }
}
