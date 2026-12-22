package xyz.ax1e.multiplication.app;

import desk.ui.core.Ui;
import java.util.ArrayList;
import java.util.List;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Affine;
import xyz.ax1e.multiplication.core.MultiplicationQuiz;

/** A short hike over a rainbow; every marked step represents one real quiz answer. */
final class RainbowRoad {
  private RainbowRoad() {}

  static Node start(Button play, Button plan, String description) {
    var sky = new Landscape();
    var eyebrow = Ui.label("ШКОЛА ОБЛАКОВ", "road-kicker");
    var name = Ui.label("Радужные ступеньки", "road-title");
    name.setWrapText(true);
    name.setAlignment(Pos.CENTER);
    var hint = Ui.muted("Решай по одному примеру и поднимайся выше.");
    hint.getStyleClass().add("road-invite");
    var caption = Ui.label(description, "road-caption");
    var scene = Ui.column(5, eyebrow, name, hint, sky, play, caption);
    scene.setAlignment(Pos.CENTER);
    scene.getStyleClass().add("road-poster");
    var planRow = Ui.row(0, Ui.spacer(), plan, Ui.spacer());
    return Ui.column(8, scene, planRow);
  }

  static Node finish(long correct, int total) {
    var mark = path("M6 17 Q4 10 11 8 Q15 0 23 5 Q28 5 31 11 Q37 11 37 17 Q37 22 31 22 L12 22 Q7 22 6 17Z", "road-cloud");
    var hill = Ui.row(12, new Group(mark), Ui.sectionTitle("Маршрут пройден"), Ui.spacer(), Ui.label(correct + " из " + total + " верно", "road-pill"));
    hill.getStyleClass().add("road-finish");
    return hill;
  }

  static final class Trail extends Region {
    private final Polyline path = new Polyline();
    private final Group track = new Group(path);
    private final List<Group> markers = new ArrayList<>();
    private int count;

    Trail() {
      getStyleClass().add("road-track");
      path.getStyleClass().add("road-line");
      track.setManaged(false);
      getChildren().add(track);
      setMinHeight(60);
      setPrefHeight(60);
      setMaxHeight(60);
      setAccessibleRole(AccessibleRole.PROGRESS_INDICATOR);
    }

    void update(MultiplicationQuiz quiz) {
      count = quiz.totalQuestions();
      track.getChildren().setAll(path);
      markers.clear();
      var answers = quiz.answers();
      for (int i = 0; i < count; i++) {
        boolean done = i < answers.size();
        var dot = new Circle(done || i == answers.size() ? 7 : 4.5);
        dot.getStyleClass().add(done ? (answers.get(i).correct() ? "road-right" : "road-retry")
            : i == answers.size() ? "road-current" : "road-later");
        var marker = new Group(dot);
        if (done) {
          String symbol = answers.get(i).correct() ? "M-3 0 L-1 2 L3 -3" : "M-3 0 L3 0";
          marker.getChildren().add(path(symbol, "road-mark"));
        }
        markers.add(marker);
        track.getChildren().add(marker);
      }
      setAccessibleText("Пройдено ступенек: " + answers.size() + " из " + count
          + ". Правильно: " + quiz.correctCount() + ".");
      requestLayout();
    }

    @Override
    protected void layoutChildren() {
      double width = getWidth();
      double usable = Math.max(0, width - 38);
      var points = path.getPoints();
      points.clear();
      for (int i = 0; i < count; i++) {
        double f = count > 1 ? i / (double) (count - 1) : .5;
        double x = 19 + usable * f;
        double y = 44 - Math.floor(f * 4) * 7;
        if (i > 0) {
          points.add(x);
          points.add(markers.get(i - 1).getTranslateY());
        }
        points.add(x);
        points.add(y);
        markers.get(i).setTranslateX(x);
        markers.get(i).setTranslateY(y);
      }
    }
  }

  /** Resizes the original vector artwork as one drawing; semantic CSS colors follow live themes. */
  private static final class Landscape extends Region {
    private final Group ink = new Group();

    Landscape() {
      setMinSize(120, 115);
      setPrefSize(460, 162);
      setMaxSize(680, 172);
      setMouseTransparent(true);
      var sun = new Circle(333, 42, 18);
      sun.getStyleClass().add("road-sun");
      ink.getChildren().addAll(
          sun,
          path("M12 66 Q8 59 16 55 Q18 44 29 47 Q36 39 44 48 Q53 46 56 53 Q65 53 65 61 Q64 68 55 68 H20 Q14 68 12 66Z", "road-cloud"),
          path("M390 76 Q387 69 395 64 Q398 56 407 59 Q412 51 422 57 Q430 57 431 65 Q440 64 441 71 Q442 78 432 78 L398 78Z", "road-cloud"),
          path("M0 151 Q72 111 126 134 Q184 150 245 124 Q340 88 460 126 V162 H0Z", "road-hill-far"));
      // Four parallel painted bands form the bridge; the curves remain crisp at all resolutions.
      String[] bands = {"rose", "sunny", "mint", "iris"};
      for (int i = 0; i < bands.length; i++) {
        var arc = path("M90 140 C118 3 276 -18 330 126", "road-band", bands[i]);
        arc.setTranslateY(i * 6);
        ink.getChildren().add(arc);
      }
      ink.getChildren().addAll(
          path("M0 153 C80 126 130 153 197 132 Q260 96 320 115 Q397 91 460 117 V162 H0Z", "road-hill"),
          path("M24 153 Q109 145 171 142 T294 127 Q330 118 380 120", "road-footpath"),
          path("M374 119 L374 86", "road-pole"),
          path("M375 86 Q382 81 387 86 T402 85 L396 97 Q388 101 383 96 Q378 93 375 96 Z", "road-flag"),
          path("M63 143 Q57 140 59 136 Q52 128 60 124 Q61 114 70 115 Q75 108 83 115 Q93 115 94 124 Q103 125 103 133 Q105 141 96 144 Z", "road-cloud"),
          path("M70 130 L70 132 M87 130 L87 132 M75 136 Q79 140 83 135", "road-face"),
          path("M69 145 L66 149 M88 145 L90 149", "road-face"),
          path("M144 40 L148 36 M150 29 L150 25 M138 32 L134 30", "road-glint"));
      ink.setManaged(false);
      getChildren().add(ink);
    }

    @Override
    protected void layoutChildren() {
      double scale = Math.min(getWidth() / 460, getHeight() / 162);
      ink.getTransforms().setAll(new Affine(scale, 0, (getWidth() - 460 * scale) / 2,
          0, scale, (getHeight() - 162 * scale) / 2));
    }
  }

  private static SVGPath path(String drawing, String... classes) {
    var path = new SVGPath();
    path.setContent(drawing);
    path.getStyleClass().addAll(classes);
    return path;
  }
}
