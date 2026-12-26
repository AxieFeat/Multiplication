package xyz.ax1e.multiplication.app;

import desk.ui.theme.ColorMode;
import desk.ui.theme.ThemePalette;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

final class JungleArt {
  private JungleArt() {}

  static void backdrop(GraphicsContext g, double w, double h, ThemePalette p, ColorMode mode) {
    g.save();
    g.setGlobalAlpha(mode == ColorMode.DARK ? .3 : .53);
    for (int row = 0; row * 50 < h + 18; row++) {
      for (int col = 0; col * 62 < w + 18; col++) {
        int seed = row * 37 + col * 53 + row * col * 11;
        g.save();
        g.translate(col * 62 + (row % 2) * 29 + seed % 17 - 8, row * 50 + seed % 19 - 9);
        g.rotate(seed * 41 % 180);
        draw(g, p, (col * 5 + row * 3) % 7);
        g.restore();
      }
    }
    g.restore();
  }

  static void draw(GraphicsContext g, ThemePalette p, int kind) {
    Color green = p.success().deriveColor(kind == 3 ? 16 : 0, .86, .88, 1);
    if (kind == 0 || kind == 4) {
      for (int i = 0; i < 5; i++) {
        g.rotate(72);
        g.setFill(p.danger().deriveColor(-10, .82, 1, 1));
        g.fillOval(-5, -15, 10, 15);
        g.setFill(p.danger().interpolate(p.warning(), .58));
        g.fillOval(-3.4, -11, 6.8, 11);
      }
      g.setFill(p.warning());
      g.fillOval(-4, -4, 8, 8);
    } else if (kind == 1) {
      g.setFill(green);
      g.beginPath();
      g.appendSVGPath("M0 -16 Q-10 -15 -13 -6 L-6 -9 L-14 -3 Q-15 1 -13 5 L-5 -1 L-12 8 Q-9 14 0 13 Q8 14 12 7 L5 1 L14 4 L14 -2 L5 -7 L13 -5 Q10 -15 0 -16Z");
      g.fill();
      g.setStroke(green.darker());
      g.setLineWidth(1.3);
      g.strokeLine(0, -12, 0, 18);
    } else {
      Color ink = kind == 6 ? p.warning() : green;
      g.setFill(ink);
      g.beginPath();
      g.appendSVGPath("M-14 0 Q-2 -15 15 0 Q1 14 -14 0Z");
      g.fill();
      g.setStroke(ink.darker());
      g.setLineWidth(1.2);
      g.strokeLine(-18, 0, 10, 0);
    }
  }
}
