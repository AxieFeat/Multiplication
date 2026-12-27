package xyz.ax1e.multiplication.app;

import desk.ui.theme.DeskThemeManager;
import java.util.SplittableRandom;
import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.ObjectBinding;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;

/** Two fountains that follow the sides of the quiz card, even during a window resize. */
final class Confetti extends Pane {
  private static final double SECONDS = 2.45;
  // Bound drawing work on multi-monitor desktops. The fan itself always spans the full margin.
  private static final int MAX_PER_SIDE = 360;
  private final Piece[] pieces = new Piece[2 * MAX_PER_SIDE];
  private final Node viewport;
  private final StackPane host;
  private Node card;
  private final Canvas left = new Canvas();
  private final Canvas right = new Canvas();
  private final Transition animation = new Transition() {
    {
      setCycleDuration(Duration.seconds(SECONDS));
      setInterpolator(Interpolator.LINEAR);
      setOnFinished(e -> clear());
    }

    @Override
    protected void interpolate(double t) {
      render(t);
    }
  };
  private final ObjectBinding<Color[]> colors =
      Bindings.createObjectBinding(Confetti::colors, DeskThemeManager.revisionProperty());

  private final Design design;

  Confetti(StackPane host, Design design) {
    this.design = design;
    this.host = host;
    viewport = host.lookup(".page-scroll");
    setMouseTransparent(true);
    setMinSize(0, 0);
    setPrefSize(0, 0);
    left.setManaged(false);
    right.setManaged(false);
    getChildren().addAll(left, right);
  }

  /** Prepare the drawing surfaces and paths while the question is on screen. */
  void prepare(Node card) {
    this.card = card;
    // Sample only once. Resizing changes the scale and reveals more of the same burst.
    var random = new SplittableRandom();
    for (int i = 0; i < pieces.length; i++) {
      // Independent strides keep each volley spread across the margin at all densities.
      double rise = .13 + .86 * ((i * 7 % 17) + random.nextDouble()) / 17;
      double reach = .06 + .88 * ((i * 8 % 19) + random.nextDouble()) / 19;
      // Start a few leading pieces in flight so the answer frame is never blank.
      double delay = (i % MAX_PER_SIDE) % 11 == 2 ? -.02 : random.nextDouble(.22);
      pieces[i] = new Piece(delay, rise, reach, random.nextDouble(.68, 1.22),
          random.nextDouble(2 * Math.PI), random.nextDouble(4, 10));
    }
    host.getChildren().add(this);
    requestLayout();
  }

  void launch() {
    // When enabled mid-question the overlay may not have had its first layout yet.
    if (isNeedsLayout()) layout();
    setId("answerConfetti");
    render(0);
    animation.playFromStart();
  }

  void clear() {
    animation.stop();
    host.getChildren().remove(this);
    setId(null);
    card = null;
  }

  private static Color[] colors() {
    var p = DeskThemeManager.palette();
    return new Color[] {
        p.danger().deriveColor(-15, .95, 1, 1), p.warning().deriveColor(6, .95, 1, 1),
        p.success().deriveColor(10, .95, 1, 1), p.purple(),
        p.accent().deriveColor(-40, .9, 1, 1)
    };
  }

  @Override
  protected void layoutChildren() {
    double w = host.getWidth();
    var bounds = card == null ? null : host.sceneToLocal(card.localToScene(card.getLayoutBounds()));
    var area = viewport == null ? host.getLayoutBounds()
        : host.sceneToLocal(viewport.localToScene(viewport.getLayoutBounds()));
    // The canvas edges clip the particles. Keep the centre out of the repaint area.
    double l = bounds == null ? w * .15 : bounds.getMinX();
    double r = bounds == null ? w * .85 : bounds.getMaxX();
    fit(left, 0, area.getMinY(), Math.floor(l), area.getHeight());
    fit(right, Math.ceil(r), area.getMinY(), w - Math.ceil(r), area.getHeight());
  }

  private void fit(Canvas canvas, double x, double y, double width, double height) {
    // The host may have padding; these positions are in the host's coordinates.
    canvas.relocate(x - getLayoutX(), y - getLayoutY());
    canvas.setWidth(Math.max(0, width));
    canvas.setHeight(height);
    if (animation.getStatus() == Transition.Status.STOPPED) {
      canvas.getGraphicsContext2D().clearRect(0, 0, width, height);
    }
  }

  void render(double t) {
    fountain(left, 0, t * SECONDS);
    fountain(right, 1, t * SECONDS);
  }

  private void fountain(Canvas canvas, int side, double time) {
    double width = canvas.getWidth(), height = canvas.getHeight();
    if (width <= 0 || height <= 0) return;
    var g = canvas.getGraphicsContext2D();
    g.clearRect(0, 0, width, height);
    g.setLineCap(StrokeLineCap.ROUND);
    // Scale both the number and size of pieces with the available area. Very thin margins
    // have room for a single stream, even on a tall display.
    double extent = Math.sqrt(width * height);
    double size = Math.min(2.1, .53 + extent / 760);
    int count = Math.min(MAX_PER_SIDE, (int) Math.min(12 + .20 * extent, 10 + width * .58));
    if (design != Design.CANDY) count = Math.min(90, count / 2 + 4);
    double inset = Math.min(36 * size, height * .09);
    g.save();
    g.translate(side == 0 ? width : 0, height - inset);
    g.scale(side == 0 ? -1 : 1, 1);
    var inks = colors.get();
    for (int i = 0; i < count; i++) {
      var piece = pieces[side * MAX_PER_SIDE + i];
      piece.draw(g, i, inks[(i + 2 * side) % inks.length], time, width, height - 2 * inset, size, design);
    }
    // Stagger the fireworks so they open as the first shower starts falling.
    int bursts = design != Design.CANDY || width < 70 ? 0 : Math.min(8, 1 + (int) (extent / 210));
    for (int i = 0; i < bursts; i++) {
      double start = .36 + .10 * side + i * 1.08 / Math.max(1, bursts - 1);
      double x = width * (.28 + .44 * ((i * 3 + 1 + side) % 5) / 4.0);
      double y = -(height - 2 * inset) * (.22 + .58 * ((i * 3 + 6) % 7) / 6.0);
      firework(g, inks, i + side * 2, x, y, Math.min(.25 * width, 66 * size), (time - start) / .86);
    }
    g.restore();
  }

  /** A candy pops open in a ring of shooting stars, with a shorter ring of gold sparks. */
  private static void firework(GraphicsContext g, Color[] inks, int index, double x, double y,
                               double radius, double t) {
    if (t <= 0 || t >= 1) return;
    double spread = 1 - Math.pow(1 - t, 3);
    double fade = Math.min(1, t * 9) * (1 - t * t);
    Color color = inks[index % inks.length];
    g.save();
    g.translate(x, y + radius * .35 * t * t);
    g.scale(radius / 64, radius / 64);
    g.rotate(index * 31 + 16 * t);
    g.setGlobalAlpha(fade);
    for (int i = 0; i < 12; i++) {
      boolean outer = i % 2 == 0;
      double r = outer ? 62 : 43;
      g.setStroke(outer ? color : inks[1]);
      g.setLineWidth((outer ? 3.6 : 2.6) * (1 - t));
      g.strokeLine(0, r * spread * (.36 + t * .64), 0, r * spread);
      g.setFill(outer ? color : inks[1]);
      if (outer) {
        g.save();
        g.translate(0, r * spread);
        g.scale(.65, .65);
        sparkle(g);
        g.restore();
      } else {
        g.fillOval(-2.5, r * spread - 2.5, 5, 5);
      }
      g.rotate(30);
    }
    g.setGlobalAlpha(Math.min(1, fade * 1.35));
    SweetCounter.candy(g, color, 0, 0, .9 * Math.sin(Math.PI * Math.sqrt(t)), -14 + 35 * t);
    g.restore();
  }

  private record Piece(double delay, double rise, double reach, double scale, double phase, double spin) {
    void draw(GraphicsContext g, int index, Color color, double time, double span,
              double height, double size, Design design) {
      // A second volley launches from the outer corner and crosses the first fan.
      boolean second = index % 3 == 1;
      double age = time - delay - (second ? .32 : 0);
      if (age <= 0) return;
      double peak = .32 + .34 * rise;
      double fall = peak * (2.24 - .55 * scale);
      double u = (age - peak) / (age < peak ? peak : fall);
      if (u >= 1) return;
      double angle = phase + spin * age;
      double spread = 1 - Math.exp(-4.6 * age);
      double origin = second && span > 110 ? .90 : .09;
      double x = span * (origin + spread * (reach - origin + .046 * Math.sin(angle)));
      double y = -height * rise * (1 - u * u);
      double opacity = Math.min(1, Math.min(age / .025, (1 - u) / .5));
      double s = size * scale;
      g.save();
      if (design != Design.CANDY) {
        g.translate(x, y);
        g.rotate(Math.toDegrees(angle));
        g.setGlobalAlpha(.84 * opacity);
        double zoom = Math.min(s, span / 30);
        if (design == Design.OCEAN) {
          double turn = Math.cos(angle * 1.6);
          g.scale(zoom * (.16 + .84 * Math.abs(turn)), zoom);
          OceanArt.doubloon(g, DeskThemeManager.palette(), turn > 0);
        } else {
          g.scale(zoom, zoom * (.78 + .22 * Math.cos(angle)));
          JungleArt.draw(g, DeskThemeManager.palette(), index % 7);
        }
        g.restore();
        return;
      }
      // Leave a curved, tapering tail behind a few of the fastest pieces during takeoff.
      if (index % 8 == 3 && u < 0 && span > 60) {
        double dx = (x - span * origin) * (-u);
        double dy = y * u;
        g.setStroke(color);
        g.setGlobalAlpha(opacity * .69);
        g.setLineWidth(s * 3);
        g.beginPath();
        g.moveTo(x - dx, y + dy);
        g.quadraticCurveTo(x - dx * .28, y + dy * .66, x, y);
        g.stroke();
      }
      g.translate(x, y);
      g.scale(s, s);
      g.setGlobalAlpha(.88 * opacity);
      g.setFill(color);
      if (index % 7 == 0) {
        g.rotate(18 * reach + 13 * Math.sin(angle));
        g.scale(1, Math.min(1, age * 5));
        ribbon(g, angle);
      } else if (index % 13 == 0 && span > 78) {
        // A trailing streamer unrolls upward, then curls as its tip falls.
        g.rotate(40 * reach * (1 - u) + 10 * Math.cos(angle));
        g.setStroke(color);
        g.setLineWidth(4);
        double bend = 12 * Math.cos(angle);
        g.beginPath();
        g.moveTo(0, -31);
        g.bezierCurveTo(32 + bend, -12, -20, 9, -10, -5);
        g.bezierCurveTo(0, -18, 19 + bend, 18, 2, 36);
        g.stroke();
      } else if (index % 9 == 0) {
        g.rotate(15 * Math.cos(angle));
        double twinkle = .94 + .38 * Math.sin(angle * 1.45);
        g.scale(twinkle, twinkle);
        sparkle(g);
      } else if (index % 4 == 0) {
        g.fillOval(-4, -4, 8, 8);
      } else {
        g.rotate(Math.toDegrees(angle));
        double turn = Math.cos(angle * 1.35);
        g.scale(.24 + .76 * Math.abs(turn), 1);
        g.fillRoundRect(-4, -6, 8, 12, 2, 2);
        if (turn < 0) {
          g.setGlobalAlpha(-.42 * turn * opacity);
          g.setFill(Color.WHITE);
          g.fillRoundRect(-4, -6, 8, 6, 2, 2);
        }
      }
      g.restore();
    }
  }

  private static void ribbon(GraphicsContext g, double angle) {
    double curl = 16 + 4 * Math.sin(angle);
    g.beginPath();
    g.moveTo(0, -29);
    g.bezierCurveTo(-curl, -15, curl, -15, 0, 0);
    g.bezierCurveTo(-curl, 15, curl, 15, -3, 29);
    g.bezierCurveTo(curl + 6, 16, -curl + 6, 15, 6, 0);
    g.bezierCurveTo(curl + 6, -15, -curl + 6, -15, 0, -29);
    g.fill();
  }

  private static void sparkle(GraphicsContext g) {
    g.beginPath();
    g.moveTo(0, -9);
    g.quadraticCurveTo(1, -1, 8, 0);
    g.quadraticCurveTo(1, 1, 0, 9);
    g.quadraticCurveTo(-1, 1, -8, 0);
    g.quadraticCurveTo(-1, -1, 0, -9);
    g.fill();
  }
}
