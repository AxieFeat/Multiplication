package xyz.ax1e.multiplication.app;

import desk.ui.theme.ColorMode;
import desk.ui.theme.DeskThemeManager;
import desk.ui.theme.ThemePalette;
import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.beans.InvalidationListener;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;

/** Scalable illustrations. Every attempted order adds one sweet, including on a retry. */
final class SweetCounter extends Region {
  private enum Picture { WINDOW, JAR, SWEET }

  private final Picture picture;
  private final Canvas canvas = new Canvas();
  private final InvalidationListener recolor = ignored -> paint();
  private final int capacity;
  private int count;
  private double drop = 1;

  static SweetCounter window(int count, int capacity) {
    var art = new SweetCounter(Picture.WINDOW, count, capacity);
    art.getStyleClass().add("shop-window");
    return art;
  }

  static SweetCounter jar(int count, int capacity) {
    var art = new SweetCounter(Picture.JAR, count, capacity);
    art.setId("candyJar");
    return art;
  }

  static SweetCounter wrapped(int colour) {
    var art = new SweetCounter(Picture.SWEET, colour, 1);
    art.setMinSize(22, 18);
    art.setMaxSize(22, 18);
    return art;
  }

  private SweetCounter(Picture picture, int count, int capacity) {
    this.picture = picture;
    this.count = count;
    this.capacity = capacity;
    canvas.setManaged(false);
    setMouseTransparent(true);
    getChildren().add(canvas);
    sceneProperty().addListener((o, before, after) -> {
      if (before != null) DeskThemeManager.revisionProperty().removeListener(recolor);
      if (after != null) {
        DeskThemeManager.revisionProperty().addListener(recolor);
        paint();
      }
    });
  }

  void fillTo(int answered) {
    if (count == answered) return;
    count = answered;
    if (Boolean.getBoolean("kidsmult.reduceMotion")) {
      paint();
      return;
    }
    new Transition() {
      {
        setCycleDuration(Duration.millis(480));
        setInterpolator(Interpolator.LINEAR);
      }

      @Override
      protected void interpolate(double t) {
        drop = t;
        paint();
      }
    }.play();
  }

  @Override
  protected void layoutChildren() {
    canvas.setWidth(getWidth());
    canvas.setHeight(getHeight());
    paint();
  }

  private void paint() {
    double w = canvas.getWidth(), h = canvas.getHeight();
    if (w <= 0 || h <= 0) return;
    var g = canvas.getGraphicsContext2D();
    var p = DeskThemeManager.palette();
    g.clearRect(0, 0, w, h);
    g.save();
    g.setLineCap(StrokeLineCap.ROUND);
    switch (picture) {
      case SWEET -> candy(g, flavour(p, count), w / 2, h / 2, .5, -12);
      case JAR -> {
        double s = Math.min(w / 112, h / 128);
        g.translate(w / 2, (h - s * 128) / 2);
        g.scale(s, s);
        jar(g, p);
      }
      case WINDOW -> shopWindow(g, p, w, h);
    }
    g.restore();
  }

  private static Color berry(ThemePalette p) {
    return p.danger().deriveColor(-17, 1, 1, 1);
  }

  private static Color flavour(ThemePalette p, int i) {
    return switch (i % 4) {
      case 0 -> p.purple();
      case 1 -> p.success().deriveColor(10, 1, 1, 1);
      case 2 -> p.warning().deriveColor(3, 1, 1, 1);
      default -> p.accent().deriveColor(-40, 1, 1, 1);
    };
  }

  private static LinearGradient gloss(Color color) {
    return new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
        new Stop(0, color.brighter()), new Stop(.56, color), new Stop(1, color.darker()));
  }

  private void shopWindow(GraphicsContext g, ThemePalette p, double w, double h) {
    Color pink = berry(p);
    var paper = p.surfaceBg();
    double s = Math.min(w / 530, h / 180);
    g.setFill(paper.interpolate(pink, .085));
    g.fillRoundRect(0, 0, w, h, 22, 22);
    // Scallops always meet in the centre of the shop window.
    int n = (int) Math.round(w / (80 * s)) * 2 + 1;
    double stripe = w / n;
    for (int i = 0; i < n; i++) {
      var tone = i % 2 == 0 ? pink : paper.interpolate(pink, .28);
      g.setFill(tone.darker());
      g.fillRoundRect(i * stripe, 3 * s, stripe + .2, 24 * s, 16 * s, 16 * s);
      g.setFill(tone);
      g.fillRoundRect(i * stripe, 0, stripe + .2, 24 * s, 16 * s, 16 * s);
      g.fillRect(i * stripe, 0, stripe + .2, 14 * s);
    }

    g.setFill(paper.interpolate(pink, .29));
    g.fillRoundRect(0, h - 13 * s, w, 13 * s, 12, 12);
    g.setFill(pink);
    g.fillRect(0, h - 13 * s, w, 4 * s);

    g.translate(w / 2, h - 13 * s);
    g.scale(s, s);
    g.setFill(p.ink().deriveColor(0, 1, 1, .10));
    for (int x : new int[] {-148, 0, 148}) g.fillOval(x - 63, -6, 126, 8);
    // A pot of lollipops and a plate of wrapped sweets frame the prize.
    pop(g, pink, -174, -84, 25, -14);
    pop(g, p.purple(), -132, -98, 31, 9);
    g.setFill(gloss(flavour(p, 3)));
    g.fillRoundRect(-178, -40, 60, 39, 14, 14);
    g.setFill(flavour(p, 3).brighter());
    g.fillRoundRect(-181, -45, 66, 12, 8, 8);
    sparkle(g, Color.WHITE, -148, -19, 9);

    g.setFill(p.purple());
    g.fillRoundRect(114, -8, 68, 8, 8, 8);
    g.setFill(gloss(p.purple().brighter()));
    g.fillRoundRect(82, -16, 132, 11, 12, 12);
    candy(g, flavour(p, 1), 117, -30, 1.35, -7);
    candy(g, flavour(p, 2), 178, -30, 1.35, 7);
    candy(g, pink, 148, -56, 1.35, -8);
    sparkle(g, p.warning(), -226, -57, 8);
    sparkle(g, p.warning(), 111, -88, 8);
    sparkle(g, pink, 205, -76, 6);
    sparkle(g, p.purple(), 189, -101, 9);
    sparkle(g, flavour(p, 1), -78, -85, 6);

    g.translate(0, -128);
    jar(g, p);
  }

  /** Drawn about x=0, from the knob at y=2 to the base at y=126. */
  private void jar(GraphicsContext g, ThemePalette p) {
    var rim = p.purple().interpolate(p.accent(), .42);
    var glass = p.surfaceBg().interpolate(rim, .12);
    g.setFill(glass);
    g.fillRoundRect(-47, 21, 94, 103, 26, 26);
    g.setStroke(rim);
    g.setLineWidth(3.2);
    g.strokeRoundRect(-47, 21, 94, 103, 26, 26);
    g.setStroke(rim.deriveColor(0, 1, 1, .22));
    g.setLineWidth(4);
    g.strokeLine(-33, 118, 33, 118);

    // Up to 20 orders, with a larger wrapper for short rounds.
    int columns = count <= 2 || capacity <= 8 ? 2 : capacity <= 15 ? 3 : 4;
    int rows = (capacity + columns - 1) / columns;
    double cell = 82.0 / columns;
    double size = count <= 2 ? .9 : Math.min(cell / 46, 3.6 / rows);
    for (int i = 0; i < count; i++) {
      int row = i / columns;
      int inRow = Math.min(columns, count - row * columns);
      double x = (i % columns - (inRow - 1) * .5) * cell;
      double y = 116 - (row + .5) * Math.min(20, 86.0 / rows);
      double angle = ((i * 13) % 23) - 11;
      if (i == count - 1 && drop < 1) {
        // Accelerate downwards, then bounce once as the sweet lands.
        double fall = Math.min(1, drop / .72);
        y = 36 + (y - 36) * fall * fall;
        if (drop > .72) y -= 6 * Math.sin(Math.PI * (drop - .72) / .28);
        angle -= (1 - drop) * 55;
      }
      var tone = i % 5 == 0 ? berry(p) : flavour(p, i);
      candy(g, tone, x, y, size, angle);
    }

    g.setStroke(Color.WHITE.deriveColor(0, 1, 1, .78));
    g.setLineWidth(4);
    g.strokeLine(-39, 36, -39, 50);
    g.strokeLine(-39, 57, -39, 59);
    g.setFill(gloss(p.warning()));
    g.fillOval(-8, 2, 16, 16);
    g.setFill(gloss(berry(p)));
    g.fillRoundRect(-41, 14, 82, 15, 11, 11);
    g.setStroke(Color.WHITE.deriveColor(0, 1, 1, .55));
    g.setLineWidth(2.4);
    g.strokeLine(-33, 17, 15, 17);
  }

  static void candy(GraphicsContext g, Color color, double x, double y, double s, double angle) {
    g.save();
    g.translate(x, y);
    g.rotate(angle);
    g.scale(s, s);
    g.setFill(color);
    for (int i = 0; i < 2; i++) {
      g.beginPath();
      g.moveTo(9, 0);
      g.lineTo(21, -7);
      g.lineTo(19, 0);
      g.lineTo(21, 7);
      g.closePath();
      g.fill();
      g.scale(-1, 1);
    }
    g.setFill(gloss(color));
    g.fillRoundRect(-12, -9, 24, 18, 17, 17);
    g.setStroke(Color.WHITE.deriveColor(0, 1, 1, .8));
    g.setLineWidth(3);
    g.strokeLine(-6, 5, 0, -6);
    g.strokeLine(0, 6, 6, -5);
    g.restore();
  }

  private static void pop(GraphicsContext g, Color color, double x, double y, double r, double angle) {
    g.save();
    g.translate(x, y);
    g.rotate(angle);
    g.setStroke(color.darker());
    g.setLineWidth(r * .14);
    g.strokeLine(0, 0, 0, r * 2.3);
    g.setFill(gloss(color));
    g.fillOval(-r, -r, 2 * r, 2 * r);
    g.setStroke(Color.WHITE.deriveColor(0, 1, 1, .87));
    g.setLineWidth(r * .15);
    g.beginPath();
    g.moveTo(0, 0);
    for (double t = .1; t < 13; t += .1)
      g.lineTo(Math.cos(t) * t * r / 16, Math.sin(t) * t * r / 16);
    g.stroke();
    g.restore();
  }

  private static void sparkle(GraphicsContext g, Color color, double x, double y, double r) {
    g.setFill(color);
    g.beginPath();
    g.moveTo(x, y - r);
    g.quadraticCurveTo(x, y, x + r, y);
    g.quadraticCurveTo(x, y, x, y + r);
    g.quadraticCurveTo(x, y, x - r, y);
    g.quadraticCurveTo(x, y, x, y - r);
    g.fill();
  }

  private record PlacedMotif(double x, double y, double radius) {}

  static void backdrop(GraphicsContext g, double w, double h, ThemePalette p, ColorMode mode) {
    g.save();
    g.setLineCap(StrokeLineCap.ROUND);
    g.setGlobalAlpha(mode.isDark() ? 0.32 : 0.38);

    double stepX = 72;
    double stepY = 56;
    double padding = 9; // защитный зазор между элементами
    int cols = (int) Math.ceil(w / stepX) + 2;
    int rows = (int) Math.ceil(h / stepY) + 2;

    var placed = new java.util.ArrayList<PlacedMotif>(cols * rows);

    // Сначала ставим акцентные леденцы вокруг рамки «Конфетной лавки».
    double cx = w * 0.5;
    double halfW = Math.min(CandyPages.WIDTH * 0.5 + 36, w * 0.48);
    double topY = 92;
    double botY = Math.min(h - 70, 620);
    double[] ringX = {cx - halfW, cx - halfW * 0.55, cx, cx + halfW * 0.55, cx + halfW};
    for (int i = 0; i < ringX.length; i++) {
      double rTop = 18;
      if (canPlace(placed, ringX[i], topY, rTop, padding)) {
        pop(g, i % 2 == 0 ? p.warning() : p.purple(), ringX[i], topY, 13, (i - 2) * 16);
        placed.add(new PlacedMotif(ringX[i], topY, rTop));
      }
      double rBot = 17;
      if (canPlace(placed, ringX[i], botY, rBot, padding)) {
        pop(g, i % 2 == 0 ? berry(p) : p.warning(), ringX[i], botY, 12, (2 - i) * 14);
        placed.add(new PlacedMotif(ringX[i], botY, rBot));
      }
    }

    // Затем заполняем сетку с проверкой радиуса.
    for (int row = -1; row < rows; row++) {
      double rowOffset = (row & 1) == 0 ? 0 : stepX * 0.5;
      for (int col = -1; col < cols; col++) {
        int seed = row * 31 + col * 17;
        int kind = Math.floorMod(seed, 5);
        double radius = kind < 3 ? 18 : 21; // леденцы чуть компактнее, обёртки конфет пошире

        double baseX = col * stepX + rowOffset;
        double baseY = row * stepY;

        double x = baseX + 11 * Math.sin(seed * 1.37);
        double y = baseY + 9 * Math.cos(seed * 0.91);

        if (!canPlace(placed, x, y, radius, padding)) {
          // Пробуем вернуть в центр ячейки без джиттера, чтобы не оставлять лишних дыр.
          x = baseX;
          y = baseY;
          if (!canPlace(placed, x, y, radius, padding)) continue;
        }

        motif(g, p, x, y, seed);
        placed.add(new PlacedMotif(x, y, radius));
      }
    }

    g.restore();
  }

  private static boolean canPlace(
          java.util.List<PlacedMotif> placed, double x, double y, double radius, double padding) {
    for (var item : placed) {
      double minDist = item.radius() + radius + padding;
      double dx = item.x() - x;
      double dy = item.y() - y;
      if (dx * dx + dy * dy < minDist * minDist) return false;
    }
    return true;
  }



  private static void motif(GraphicsContext g, ThemePalette p, double x, double y, int seed) {
    int m = Math.floorMod(seed, 20);
    switch (m) {
      case 0, 1, 2 -> pop(g, p.warning(), x, y, 13, 28);
      case 3, 4 -> pop(g, p.purple(), x, y, 12, -24);
      case 5, 6 -> pop(g, berry(p), x, y, 11.5, 14);
      case 7, 8, 9, 10, 11 -> candy(g, p.success(), x, y, 0.88, 22);
      case 12, 13, 14, 15, 16 -> candy(g, berry(p), x, y, 0.86, -20);
      default -> candy(g, p.accent().deriveColor(-40, 1, 1, 1), x, y, 0.86, 12);
    }
  }


}
