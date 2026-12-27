package xyz.ax1e.multiplication.app;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.StringTokenizer;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.Stop;
import javafx.scene.shape.FillRule;

/** Scalable tracing of reef.png. The artwork uses its original 1344 by 756 view box. */
final class VectorReef {
  static final int WIDTH = 1344;
  static final int HEIGHT = 756;
  private record Layer(Paint paint, List<double[]> contours) {}
  private static final List<Layer> LAYERS = load();

  private VectorReef() {}

  // Each @layer line contains the original artwork's gradient stops (y, red, green, blue).
  // Subsequent lines are closed contours in tenths of a view-box unit, including holes.
  private static List<Layer> load() {
    var layers = new ArrayList<Layer>();
    var stream = Objects.requireNonNull(VectorReef.class.getResourceAsStream("reef.paths"));
    try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.US_ASCII))) {
      for (String line; (line = reader.readLine()) != null; ) {
        var tokens = new StringTokenizer(line);
        if (line.startsWith("@")) {
          tokens.nextToken();
          var stops = new ArrayList<Stop>();
          while (tokens.hasMoreTokens()) {
            double y = Double.parseDouble(tokens.nextToken());
            var color = Color.rgb(Integer.parseInt(tokens.nextToken()),
                Integer.parseInt(tokens.nextToken()), Integer.parseInt(tokens.nextToken()));
            stops.add(new Stop(y / HEIGHT, color));
          }
          Paint paint = stops.size() == 1 ? stops.getFirst().getColor()
              : new LinearGradient(0, 0, 0, HEIGHT, false, CycleMethod.NO_CYCLE, stops);
          layers.add(new Layer(paint, new ArrayList<>()));
        } else {
          var points = new double[tokens.countTokens()];
          for (int i = 0; i < points.length; i++) points[i] = Integer.parseInt(tokens.nextToken()) / 10.0;
          layers.getLast().contours.add(points);
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return layers;
  }

  static void draw(GraphicsContext g) {
    g.setFillRule(FillRule.EVEN_ODD);
    for (Layer layer : LAYERS) {
      g.setFill(layer.paint);
      if (layer.contours.isEmpty()) {
        g.fillRect(0, 0, WIDTH, HEIGHT);
        continue;
      }
      g.beginPath();
      for (var points : layer.contours) trace(g, points);
      g.fill();
    }
  }

  // Round subpixel tracing noise while keeping long straight masts and sharp fins.
  private static void trace(GraphicsContext g, double[] points) {
    int n = points.length;
    for (int i = 0; i < n; i += 2) {
      int prev = (i + n - 2) % n, next = (i + 2) % n;
      double x = points[i], y = points[i + 1];
      double dx = points[prev] - x, dy = points[prev + 1] - y;
      double t = Math.min(.5, .85 / Math.hypot(dx, dy));
      if (i == 0) g.moveTo(x + t * dx, y + t * dy);
      else g.lineTo(x + t * dx, y + t * dy);
      dx = points[next] - x;
      dy = points[next + 1] - y;
      t = Math.min(.5, .85 / Math.hypot(dx, dy));
      g.quadraticCurveTo(x, y, x + t * dx, y + t * dy);
    }
    g.closePath();
  }
}
