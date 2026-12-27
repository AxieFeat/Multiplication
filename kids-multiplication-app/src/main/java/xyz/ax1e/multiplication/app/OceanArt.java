package xyz.ax1e.multiplication.app;

import desk.ui.theme.ColorMode;
import desk.ui.theme.ThemePalette;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

import java.util.Objects;

final class OceanArt {
  private OceanArt() {}

  private static final Image REEF = Boolean.getBoolean("kidsmult.ocean.png") ? new Image(
      Objects.requireNonNull(OceanArt.class.getResource("reef.png")).toExternalForm()) : null;

  static void backdrop(GraphicsContext g, double w, double h, ThemePalette p, ColorMode mode) {
    // Fill the workspace without stretching the fish. Leave room for the dolphins above the reef.
    if (w <= 0 || h <= 0) return;
    double scale = Math.max(w / VectorReef.WIDTH, h / VectorReef.HEIGHT);
    double sw = w / scale, sh = h / scale;
    double x = (VectorReef.WIDTH - sw) / 2;
    double y = (VectorReef.HEIGHT - sh) * .35;
    if (REEF != null) {
      g.drawImage(REEF, x, y, sw, sh, 0, 0, w, h);
    } else {
      g.save();
      g.scale(scale, scale);
      g.translate(-x, -y);
      VectorReef.draw(g);
      g.restore();
    }
    if (mode == ColorMode.DARK) {
      g.save();
      g.setFill(p.workspaceBg().deriveColor(0, 1, 1, .56));
      g.fillRect(0, 0, w, h);
      g.restore();
    }
  }

  static void doubloon(GraphicsContext g, ThemePalette p, boolean skull) {
    Color gold = p.warning().deriveColor(10, .83, 1.12, 1);
    Color bright = gold.deriveColor(0, .39, 1.2, 1);
    Color shadow = gold.deriveColor(-7, 1, .39, 1);
    g.setFill(shadow);
    g.fillOval(-15, -14, 30, 30);
    g.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
        new Stop(0, bright), new Stop(.5, gold), new Stop(.8, bright), new Stop(1, gold)));
    g.fillOval(-14, -15, 28, 28);
    g.setStroke(shadow);
    g.setLineWidth(1);
    g.strokeOval(-14, -15, 28, 28);
    g.strokeOval(-11, -12, 22, 22);
    g.translate(0, -1);
    for (int i = 0; i < 16; i++) {
      g.rotate(22.5);
      g.strokeLine(0, -11, 0, -12.5);
    }
    g.setFill(shadow);
    if (skull) {
      g.setLineWidth(2);
      g.strokeLine(-8, -6, 8, 6);
      g.strokeLine(-8, 6, 8, -6);
      g.fillOval(-7, -8, 14, 13);
      g.fillRoundRect(-4, 2, 8, 6, 2, 2);
      g.setFill(bright);
      g.fillOval(-6, -7, 12, 11);
      g.fillRect(-3, 2, 6, 4);
      g.setFill(shadow);
      g.fillOval(-4.5, -3, 3.6, 3.5);
      g.fillOval(.9, -3, 3.6, 3.5);
      path(g, "M0 0 L-1.5 3 L1.5 3Z M-1 4 L-1 7 L0 7Z M1 4 L1 7 L2 7Z");
    } else {
      for (int i = 0; i < 4; i++) {
        g.rotate(90);
        path(g, "M-3 0 L0 -11 L3 0Z M1 -2 L7 -7 L2 -1Z");
      }
      g.setFill(bright);
      for (int i = 0; i < 4; i++) {
        g.rotate(90);
        path(g, "M0 0 L0 -9 L2 -2Z");
      }
    }
  }

  private static void path(GraphicsContext g, String svg) {
    g.beginPath();
    g.appendSVGPath(svg);
    g.fill();
  }
}
