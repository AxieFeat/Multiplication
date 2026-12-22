package xyz.ax1e.multiplication.app;

import desk.ui.theme.DeskThemeManager;
import desk.ui.theme.ThemePalette;
import javafx.beans.InvalidationListener;
import javafx.scene.AccessibleRole;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;

/** A five-part desk toy drawn from primitives; silhouettes show where the next parts belong. */
final class RobotBlueprint extends Region {
  private static final int PARTS = 5;
  private final Canvas sheet = new Canvas();
  private final boolean pocket;
  private final InvalidationListener recolor = ignored -> paint();
  private int fitted;

  RobotBlueprint(int answered, int total, boolean pocket) {
    this.pocket = pocket;
    setMinWidth(0);
    setMinHeight(pocket ? 115 : 188);
    setPrefHeight(pocket ? 115 : 225);
    setMaxHeight(pocket ? 115 : 225);
    setAccessibleRole(AccessibleRole.IMAGE_VIEW);
    setFocusTraversable(false);
    sheet.setManaged(false);
    sheet.setMouseTransparent(true);
    getChildren().add(sheet);
    sceneProperty().addListener((o, oldScene, newScene) -> {
      if (oldScene != null) DeskThemeManager.revisionProperty().removeListener(recolor);
      if (newScene != null) {
        DeskThemeManager.revisionProperty().addListener(recolor);
        paint();
      }
    });
    setAssembly(answered, total);
  }

  void setAssembly(int answered, int total) {
    // Give the first part after the first try, but keep the antenna for the very last one.
    fitted = total <= 0 || answered <= 0 ? 0 : answered >= total ? PARTS
        : (int) Math.clamp((long) answered * PARTS / total, 1, PARTS - 1);
    setAccessibleText("Робот Бип. " + partsLabel());
    paint();
  }

  String partsLabel() {
    return "Детали: " + fitted + " из " + PARTS;
  }

  @Override
  protected void layoutChildren() {
    sheet.setWidth(getWidth());
    sheet.setHeight(getHeight());
    paint();
  }

  private void paint() {
    double w = sheet.getWidth(), h = sheet.getHeight();
    if (w < 1 || h < 1) return;
    var g = sheet.getGraphicsContext2D();
    ThemePalette p = DeskThemeManager.palette();
    Color paper = p.surfaceBg().interpolate(p.success(), .085);
    Color line = p.surfaceBg().interpolate(p.success(), .27);
    Color edge = p.ink().interpolate(p.success(), .30);
    Color ghost = paper.interpolate(edge, .54);
    g.clearRect(0, 0, w, h);
    g.setFill(paper);
    g.fillRoundRect(0, 0, w, h, 22, 22);
    g.save();
    // Inset the grid to leave room for the four corner registrations.
    g.beginPath(); g.rect(9, 9, Math.max(0, w - 18), Math.max(0, h - 18)); g.clip();
    g.setStroke(line); g.setLineWidth(.65);
    double grid = pocket ? 12 : 17;
    for (double x = (w / 2) % grid; x < w; x += grid) g.strokeLine(x, 0, x, h);
    for (double y = (h / 2) % grid; y < h; y += grid) g.strokeLine(0, y, w, y);
    g.restore();
    g.setLineWidth(2); g.setStroke(ghost);
    for (double x : new double[]{14, w - 14}) {
      for (double y : new double[]{14, h - 14}) {
        g.strokeLine(x - 3, y, x + 3, y);
        g.strokeLine(x, y - 3, x, y + 3);
      }
    }
    g.save();
    g.translate(w * .5, h * .53);
    double s = Math.min((w - 26) / 220, (h - 12) / 161);
    g.scale(s, s);
    g.setLineCap(StrokeLineCap.ROUND);
    if (!pocket) {
      // Dimension lines from a paper model kit.
      g.setStroke(ghost); g.setLineWidth(.9);
      g.strokeLine(-82, -62, -82, 61);
      for (double y : new double[]{-62, 61}) {
        g.strokeLine(-90, y, -71, y);
        g.strokeLine(-85, y + 3, -79, y - 3);
      }
      g.strokeLine(78, -13, 94, -13); g.strokeLine(94, -13, 101, -23);
      g.strokeOval(99, -29, 10, 10);
    }

    // Always outline the empty sockets; completed parts are solid and get real fasteners.
    part(g, fitted >= 1, p.success().interpolate(p.surfaceBg(), .22), edge, ghost);
    plate(g, -28, 36, 16, 23, 8, fitted >= 1);
    plate(g, 12, 36, 16, 23, 8, fitted >= 1);
    plate(g, -35, 54, 28, 11, 6, fitted >= 1);
    plate(g, 7, 54, 28, 11, 6, fitted >= 1);

    part(g, fitted >= 2, p.warning().interpolate(p.surfaceBg(), .24), edge, ghost);
    plate(g, -32, -4, 64, 46, 13, fitted >= 2);
    if (fitted >= 2) {
      g.setFill(p.surfaceBg()); g.fillRoundRect(-21, 6, 42, 16, 6, 6);
      g.setFill(p.success()); g.fillOval(-16, 10, 8, 8);
      g.setStroke(edge); g.setLineWidth(2.4);
      g.strokeLine(-1, 13, 12, 13); g.strokeLine(-15, 31, 15, 31);
    }

    part(g, fitted >= 3, p.success().interpolate(p.surfaceBg(), .31), edge, ghost);
    plate(g, -48, -1, 17, 26, 10, fitted >= 3);
    plate(g, 31, -1, 17, 26, 10, fitted >= 3);
    for (int sign : new int[]{-1, 1}) {
      g.setLineWidth(fitted >= 3 ? 5 : 1.5);
      g.strokeLine(sign * 41, 22, sign * 47, 33);
      g.strokeArc(sign * 47 - 8, 28, 16, 17, 207, 284, ArcType.OPEN);
    }

    part(g, fitted >= 4, p.success().interpolate(p.surfaceBg(), .46), edge, ghost);
    plate(g, -37, -49, 74, 44, 18, fitted >= 4);
    if (fitted >= 4) {
      g.setFill(edge);
      g.fillRoundRect(-28, -41, 56, 27, 14, 14);
      g.setFill(p.surfaceBg());
      g.fillOval(-18, -33, 6, 8); g.fillOval(12, -33, 6, 8);
      g.setStroke(p.surfaceBg()); g.setLineWidth(2);
      g.strokeArc(-5, -29, 10, 8, 210, 120, ArcType.OPEN);
      g.setFill(p.warning()); g.fillOval(-30, -16, 5, 5);
    }

    part(g, fitted >= 5, p.danger().interpolate(p.warning(), .48), edge, ghost);
    g.strokeLine(0, -50, 0, -62);
    plate(g, -5, -69, 10, 10, 10, fitted >= 5);
    if (fitted >= 5) {
      g.setStroke(p.warning()); g.setLineWidth(2.5);
      g.strokeArc(-14, -77, 28, 23, 22, 42, ArcType.OPEN);
      g.strokeArc(-14, -77, 28, 23, 117, 41, ArcType.OPEN);
    }
    g.restore();
  }

  private static void part(GraphicsContext g, boolean present, Color fill, Color edge, Color ghost) {
    g.setFill(fill);
    g.setStroke(present ? edge : ghost);
    g.setLineWidth(present ? 2.4 : 1.4);
    if (present) g.setLineDashes(); else g.setLineDashes(3, 3.5);
  }

  private static void plate(GraphicsContext g, double x, double y, double w, double h, double r,
      boolean present) {
    if (present) g.fillRoundRect(x, y, w, h, r, r);
    g.strokeRoundRect(x, y, w, h, r, r);
  }
}
