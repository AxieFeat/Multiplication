package xyz.ax1e.multiplication.app;

import desk.ui.control.ChipGroup;
import desk.ui.control.SegmentedControl;
import desk.ui.control.SelectableTile;
import desk.ui.control.input.AnswerInputField;
import desk.ui.control.input.KeyPad;
import desk.ui.theme.ColorMode;
import desk.ui.theme.DeskThemeManager;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.skin.VirtualFlow;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import xyz.ax1e.multiplication.core.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Launches the real JavaFX Stage, walks through every screen & theme state of
 * {@link KidsMultiplicationApp}, and captures pixel-accurate PNG screenshots when
 * {@code -DscreenshotsDir=<path>} is set (and always verifies layout/CSS integrity).
 */
class VisualScreenshotAudit {
  private static volatile boolean toolkitAvailable;

  @BeforeAll
  static void bootJavaFx() {
    try {
      var latch = new CountDownLatch(1);
      Platform.startup(
          () -> {
            Platform.setImplicitExit(false);
            latch.countDown();
          });
      toolkitAvailable = latch.await(10, TimeUnit.SECONDS);
    } catch (IllegalStateException alreadyRunning) {
      Platform.runLater(() -> Platform.setImplicitExit(false));
      toolkitAvailable = true;
    } catch (Throwable unavailable) {
      toolkitAvailable = false;
    }
  }

  @Test
  void vectorReefMatchesOriginalArtwork() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable);
    var reference = ImageIO.read(OceanArt.class.getResource("reef.png"));
    int w = reference.getWidth(), h = reference.getHeight();
    var actual = new AtomicReference<WritableImage>();
    var error = new AtomicReference<Throwable>();
    runOnFxAndWait(() -> {
      var canvas = new Canvas(w, h);
      VectorReef.draw(canvas.getGraphicsContext2D());
      actual.set(canvas.snapshot(null, null));
    }, error);
    assertNull(error.get(), () -> String.valueOf(error.get()));
    var reader = actual.get().getPixelReader();
    long difference = 0;
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        int original = reference.getRGB(x, y);
        int rendered = reader.getArgb(x, y);
        for (int shift = 0; shift < 24; shift += 8) {
          difference += Math.abs(((original >> shift) & 255) - ((rendered >> shift) & 255));
        }
      }
    }
    double meanError = difference / (3.0 * w * h);
    assertTrue(meanError < 4, "Average channel error: " + meanError);
  }

  private static Path screenshotsDirectory() throws IOException {
    String outProp = System.getProperty("screenshotsDir");
    return outProp == null || outProp.isBlank() ? null : Files.createDirectories(Path.of(outProp));
  }

  @Test
  void candyShopPreviews() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable, "JavaFX display toolkit unavailable");
    Path outDir = screenshotsDirectory();
    var error = new AtomicReference<Throwable>();
    var profile = new PlayerProfile(null);
    profile.setAnswerSoundsEnabled(false);
    var app = new KidsMultiplicationApp(profile);
    var stage = new Stage[1];
    runOnFxAndWait(() -> {
      var window = new Stage();
      stage[0] = window;
      app.start(window);
      window.setX(0);
      window.setY(0);
      window.setWidth(1344 + window.getWidth() - window.getScene().getWidth());
      window.setHeight(680 + window.getHeight() - window.getScene().getHeight());
    }, error);
    try {
      pause(350);
      capture(stage[0], outDir, "home.png", error);
      runOnFxAndWait(() -> app.startQuiz(previewRound()), error);
      pause(350);
      capture(stage[0], outDir, "quiz.png", error);
      runOnFxAndWait(() -> {
        var root = app.getShell().getContentContainer();
        assertChoiceGrid(app, 4);
        assertJarCount(root, 0, 15);
        String answer = Integer.toString(extractExpectedAnswer(root));
        findAll(root, SelectableTile.class).stream().filter(t -> t.getTitle().equals(answer))
            .findFirst().orElseThrow().fire();
        assertJarCount(root, 1, 15);
      }, error);
      pause(560);
      capture(stage[0], outDir, "correct.png", error);
    } finally {
      if (stage[0] != null) runOnFxAndWait(stage[0]::close, new AtomicReference<>());
    }
    assertNull(error.get(), () -> "Candy shop preview failed: " + error.get());
  }

  private static MultiplicationQuiz previewRound() {
    // Keep both quiz snapshots on the same first order, before and after the answer.
    for (int attempt = 0; attempt < 150; attempt++) {
      var quiz = MultiplicationQuiz.create(
          Difficulty.MEDIUM, TrainingMode.CLASSIC, List.of(6, 7, 8), 15, Set.of());
      var first = quiz.currentQuestion();
      if (first.options().size() == 4 && Math.min(first.left(), first.right()) >= 4) return quiz;
    }
    throw new AssertionError("Could not generate an opening order with four choices");
  }

  @Test
  void launchRealWindowAndAuditAllScreens() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable, "JavaFX display toolkit unavailable");
    Path outDir = screenshotsDirectory();

    Path tempProfile = Files.createTempFile("kidsmult-audit-", ".properties");
    var error = new AtomicReference<Throwable>();

    Stage[] stageHolder = new Stage[1];
    KidsMultiplicationApp[] appHolder = new KidsMultiplicationApp[1];

    runOnFxAndWait(
        () -> {
          var p = new PlayerProfile(tempProfile);
          var warmup =
              MultiplicationQuiz.create(
                  Difficulty.EASY, TrainingMode.CLASSIC, List.of(2, 3, 4), 6, Set.of());
          while (!warmup.isFinished()) {
            var q = warmup.currentQuestion();
            warmup.submitAnswer(q.correctAnswer(), 2_100L);
          }
          p.recordSession(warmup);
          var app = new KidsMultiplicationApp(p);
          var stage = new Stage();
          app.start(stage);
          stageHolder[0] = stage;
          appHolder[0] = app;
        },
        error);
    assertNull(error.get());

    // 1. Start screen (Light) — top & scrolled bottom
    pause(450);
    capture(stageHolder[0], outDir, "01_start_light_top.png", error);

    runOnFxAndWait(() -> {
      var shell = appHolder[0].getShell();
      ((Button) shell.lookup("#showSetup")).fire();
      shell.applyCss();
      var selected = (Button) shell.lookup(".selectable-tile:selected");
      var normal = shell.lookupAll(".selectable-tile").stream()
          .filter(tile -> !tile.getPseudoClassStates().contains(
              javafx.css.PseudoClass.getPseudoClass("selected")))
          .map(Button.class::cast).findFirst().orElseThrow();
      assertNull(selected.getEffect());
      var regular = normal.getBackground().getFills();
      var highlighted = selected.getBackground().getFills();
      assertEquals(regular.size(), highlighted.size());
      for (int i = 0; i < regular.size(); i++) {
        assertEquals(regular.get(i).getInsets(), highlighted.get(i).getInsets());
        assertEquals(regular.get(i).getRadii(), highlighted.get(i).getRadii());
      }
      shell.getPageScroll().setVvalue(1.0);
    }, error);
    pause(200);
    capture(stageHolder[0], outDir, "02_start_light_bottom.png", error);

    // 2. Start screen (Dark - Space Explorer)
    runOnFxAndWait(
        () -> {
          ((Button) appHolder[0].getShell().lookup("#showSetup")).fire();
          appHolder[0].getShell().getPageScroll().setVvalue(0.0);
          DeskThemeManager.setColorMode(ColorMode.DARK);
        },
        error);
    pause(350);
    capture(stageHolder[0], outDir, "03_start_dark.png", error);

    // 3. Pythagoras Matrix & Achievements Drawer (Light)
    runOnFxAndWait(
        () -> {
          DeskThemeManager.setColorMode(ColorMode.LIGHT);
          appHolder[0].openPythagorasAndBadgesDrawer();
        },
        error);
    pause(450);
    capture(stageHolder[0], outDir, "04_pythagoras_drawer_light.png", error);

    // Reset start screen to close drawer cleanly, then start deterministic quiz
    runOnFxAndWait(
        () -> {
          // Remove drawer overlay by resetting start screen after pressing Escape or clearing extra overlay
          var shell = appHolder[0].getShell();
          while (shell.getChildren().size() > 3) {
            shell.getChildren().removeLast();
          }
          // Start a quiz guaranteed to have both MULTIPLE_CHOICE and TEXT_INPUT
          var quiz =
              MultiplicationQuiz.create(
                  Difficulty.MEDIUM, TrainingMode.CLASSIC, List.of(7, 8), 6, Set.of());
          appHolder[0].startQuiz(quiz);
        },
        error);
    pause(350);

    // Step through quiz to capture BOTH Multiple Choice (before & after wrong answer) AND Text Input + KeyPad!
    boolean capturedMc = false;
    boolean capturedInput = false;
    for (int step = 0; step < 6; step++) {
      SelectableTile[] firstWrongTile = new SelectableTile[1];
      AnswerInputField[] inputField = new AnswerInputField[1];
      runOnFxAndWait(
          () -> {
            var root = appHolder[0].getShell().getContentContainer();
            var tiles = findAll(root, SelectableTile.class);
            var inputs = findAll(root, AnswerInputField.class);
            if (!tiles.isEmpty()) {
              firstWrongTile[0] = tiles.getFirst();
            } else if (!inputs.isEmpty()) {
              inputField[0] = inputs.getFirst();
            }
          },
          error);

      if (firstWrongTile[0] != null && !capturedMc) {
        capturedMc = true;
        capture(stageHolder[0], outDir, "05_quiz_choice_light.png", error);
        // Click a wrong tile to audit wrong + correct highlight + MathCoach trick banner!
        runOnFxAndWait(
            () -> {
              var root = appHolder[0].getShell().getContentContainer();
              var tiles = findAll(root, SelectableTile.class);
              int answer = extractExpectedAnswer(root);
              var wrong = tiles.stream().filter(t -> !t.getTitle().equals(Integer.toString(answer)))
                  .findFirst().orElseThrow();
              int digit = tiles.indexOf(wrong) + 1;
              root.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "",
                  KeyCode.valueOf("DIGIT" + digit), false, false, false, false));
              if (wrong.getState() != SelectableTile.State.WRONG || !wrong.isLocked()) {
                throw new AssertionError("Digit shortcut must lock and mark the wrong tile");
              }
            },
            error);
        pause(400);
        capture(stageHolder[0], outDir, "06_quiz_choice_feedback_light.png", error);
        // Advance to next question
        advanceNextQuestion(appHolder[0], error);
        pause(300);
      } else if (inputField[0] != null && !capturedInput) {
        capturedInput = true;
        capture(stageHolder[0], outDir, "07_quiz_keypad_light.png", error);
        // Type answer and submit
        runOnFxAndWait(
            () -> {
              inputField[0].setText("42");
              inputField[0].getTextField().fireEvent(new javafx.event.ActionEvent());
            },
            error);
        pause(400);
        capture(stageHolder[0], outDir, "08_quiz_keypad_feedback_light.png", error);
        advanceNextQuestion(appHolder[0], error);
        pause(300);
      } else {
        // Answer remaining questions CORRECTLY so results screen shows mixed green & red rows + stars!
        runOnFxAndWait(
            () -> {
              var root = appHolder[0].getShell().getContentContainer();
              var tiles = findAll(root, SelectableTile.class);
              var inputs = findAll(root, AnswerInputField.class);
              int expected = extractExpectedAnswer(root);
              if (!tiles.isEmpty()) {
                for (var t : tiles) {
                  if (t.getTitle().equals(Integer.toString(expected))) {
                    t.fire();
                    return;
                  }
                }
                tiles.getFirst().fire();
              } else if (!inputs.isEmpty()) {
                inputs.getFirst().setText(Integer.toString(expected));
                inputs.getFirst().getTextField().fireEvent(new javafx.event.ActionEvent());
              }
            },
            error);
        pause(120);
        advanceNextQuestion(appHolder[0], error);
        pause(120);
      }
    }

    // 4. Results Screen (Light — top & scrolled to DataTable review)
    pause(550); // allow ring & chart timeline animations to finish!
    capture(stageHolder[0], outDir, "09_results_top_light.png", error);

    runOnFxAndWait(() -> {
      var shell = appHolder[0].getShell();
      if (!findAll(shell.getContentContainer(), TableView.class).isEmpty()) {
        throw new AssertionError("Results must not show a table before it is requested");
      }
      ((Button) shell.lookup("#showReview")).fire();
      shell.getPageScroll().setVvalue(1.0);
    }, error);
    pause(250);
    capture(stageHolder[0], outDir, "10_results_table_light.png", error);

    // 5. Boss Mode in Dark Theme (6 choices + Boss HP bar!)
    runOnFxAndWait(
        () -> {
          DeskThemeManager.setColorMode(ColorMode.DARK);
          var bossQuiz =
              MultiplicationQuiz.create(
                  Difficulty.HARD, TrainingMode.BOSS, List.of(7, 8, 9), 8, Set.of("7x8"));
          appHolder[0].startQuiz(bossQuiz);
        },
        error);
    pause(400);
    capture(stageHolder[0], outDir, "11_boss_mode_dark.png", error);

    // Close stage cleanly
    runOnFxAndWait(() -> stageHolder[0].close(), error);
    Files.deleteIfExists(tempProfile);
    assertNull(error.get(), () -> "Visual audit failed: " + error.get());
  }

  @Test
  void auditAllTwelveFixesCloseUp() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable, "JavaFX display toolkit unavailable");
    Path outDir = screenshotsDirectory();

    Path tempProfile = Files.createTempFile("kidsmult-fixes-", ".properties");
    var error = new AtomicReference<Throwable>();
    Stage[] stageHolder = new Stage[1];
    KidsMultiplicationApp[] appHolder = new KidsMultiplicationApp[1];

    runOnFxAndWait(
        () -> {
          DeskThemeManager.setColorMode(ColorMode.LIGHT);
          var profile = new PlayerProfile(tempProfile);
          var app = new KidsMultiplicationApp(profile);
          var stage = new Stage();
          app.start(stage);
          stageHolder[0] = stage;
          appHolder[0] = app;
        },
        error);
    assertNull(error.get());
    pause(400);

    // Fix 1: SegmentedControl indicator wall-squash (must NEVER escape bounds on overshoot)
    runOnFxAndWait(
        () -> {
          ((Button) appHolder[0].getShell().lookup("#showSetup")).fire();
          appHolder[0].getShell().getPageScroll().setVvalue(1.0);
          var segs = findAll(appHolder[0].getShell().getContentContainer(), SegmentedControl.class);
          var seg = segs.getLast();
          var optButtons = findAll(seg, Button.class);
          optButtons.getLast().fire(); // Jump to "20 примеров"
        },
        error);
    pause(380);
    // Now animate from "20 примеров" (right) back to "5 примеров" (left wall) and verify bounds!
    runOnFxAndWait(
        () -> {
          var segs = findAll(appHolder[0].getShell().getContentContainer(), SegmentedControl.class);
          var seg = segs.getLast();
          var optButtons = findAll(seg, Button.class);
          optButtons.getFirst().fire();
        },
        error);
    for (int frame = 0; frame < 15; frame++) {
      pause(24);
      final int f = frame;
      runOnFxAndWait(
          () -> {
            var seg =
                findAll(appHolder[0].getShell().getContentContainer(), SegmentedControl.class)
                    .getLast();
            var indicator = (javafx.scene.layout.Region) seg.lookup(".segmented-indicator");
            double ix = indicator.getLayoutX();
            double iw = indicator.getWidth();
            if (ix < 3.5 || ix + iw > seg.getWidth() - 3.5) {
              throw new AssertionError(
                  "SegmentedControl indicator escaped bounds: x="
                      + ix
                      + ", w="
                      + iw
                      + " vs segWidth="
                      + seg.getWidth());
            }
          },
          error);
      if (f == 9) {
        // Peak spring overshoot frame (~240ms into 280ms playful easeOutBack)
        captureNode(
            () ->
                findAll(appHolder[0].getShell().getContentContainer(), SegmentedControl.class)
                    .getLast()
                    .getParent(),
            outDir,
            "fix01_segmented_squash_left.png",
            Color.web("#fffaf0"),
            error);
      }
    }
    assertNull(error.get(), () -> "Fix 1 failed: " + error.get());

    // Fix 2: ChipGroup zero-jump & no checkmark on toggle
    runOnFxAndWait(
        () -> {
          appHolder[0].getShell().getPageScroll().setVvalue(0.5);
          var chipGroup =
              findAll(appHolder[0].getShell().getContentContainer(), ChipGroup.class).getFirst();
          var chips = findAll(chipGroup, ToggleButton.class);
          var widthsBefore = chips.stream().map(ToggleButton::getWidth).toList();
          var xBefore = chips.stream().map(ToggleButton::getLayoutX).toList();
          for (var c : chips) {
            if (c.getGraphic() != null) {
              throw new AssertionError("Chip must not render checkmark graphic");
            }
          }
          // Deselect ×3 (index 1) and ×8 (index 6)
          chips.get(1).fire();
          chips.get(6).fire();
          stageHolder[0].getScene().getRoot().applyCss();
          stageHolder[0].getScene().getRoot().layout();
          for (int i = 0; i < chips.size(); i++) {
            double dw = Math.abs(chips.get(i).getWidth() - widthsBefore.get(i));
            double dx = Math.abs(chips.get(i).getLayoutX() - xBefore.get(i));
            if (dw > 0.1 || dx > 0.1) {
              throw new AssertionError(
                  "Chip " + i + " shifted size/position on toggle: dw=" + dw + ", dx=" + dx);
            }
          }
        },
        error);
    assertNull(error.get(), () -> "Fix 2 failed: " + error.get());
    captureNode(
        () ->
            findAll(appHolder[0].getShell().getContentContainer(), ChipGroup.class)
                .getFirst()
                .getParent(),
        outDir,
        "fix02_chipgroup_no_jump.png",
        Color.web("#ffffff"),
        error);

    // Fix 6: AnswerInputField centered-prompt caret right at start of "Ответ..." after Backspace
    runOnFxAndWait(
        () -> {
          DeskThemeManager.setColorMode(ColorMode.DARK);
          var hardQuiz =
              MultiplicationQuiz.create(
                  Difficulty.HARD, TrainingMode.CLASSIC, List.of(7, 8), 15, Set.of());
          // Advance to the first TEXT_INPUT question deterministically
          while (!hardQuiz.isFinished()
              && hardQuiz.currentQuestion().type()
                  != MultiplicationQuiz.QuestionType.TEXT_INPUT) {
            hardQuiz.submitAnswer(hardQuiz.currentQuestion().correctAnswer(), 900L);
          }
          appHolder[0].startQuiz(hardQuiz);
        },
        error);
    pause(350);
    runOnFxAndWait(
        () -> {
          var field =
              findAll(appHolder[0].getShell().getContentContainer(), AnswerInputField.class)
                  .getFirst();
          field.focusInput();
          field.appendInput("5");
          stageHolder[0].getScene().getRoot().applyCss();
          stageHolder[0].getScene().getRoot().layout();
          field.backspace();
          stageHolder[0].getScene().getRoot().applyCss();
          stageHolder[0].getScene().getRoot().layout();

          var tf = field.getTextField();
          javafx.scene.shape.Path caret = null;
          Text prompt = null;
          for (Node n : findAllAllVisibility(tf, Node.class)) {
            if (n instanceof javafx.scene.shape.Path p && p.getStroke() != null) {
              caret = p;
            } else if (n instanceof Text t && "Ответ...".equals(t.getText())) {
              prompt = t;
            }
          }
          if (caret == null || prompt == null) {
            throw new AssertionError("Could not locate caret or prompt Text in AnswerInputField");
          }
          // Force caret blink phase visible for snapshot
          caret.opacityProperty().unbind();
          caret.setOpacity(1.0);
          Bounds caretScene = caret.localToScene(caret.getBoundsInLocal());
          Bounds promptScene = prompt.localToScene(prompt.getBoundsInLocal());
          double delta = caretScene.getMinX() - promptScene.getMinX();
          if (delta > 2.0 || delta < -10.0) {
            throw new AssertionError(
                "Caret X ("
                    + caretScene.getMinX()
                    + ") is not aligned at start of prompt X ("
                    + promptScene.getMinX()
                    + ")");
          }
        },
        error);
    assertNull(error.get(), () -> "Fix 6 failed: " + error.get());
    captureNode(
        () ->
            findAll(appHolder[0].getShell().getContentContainer(), AnswerInputField.class)
                .getFirst(),
        outDir,
        "fix06_answer_caret_dark.png",
        Color.web("#1d1a36"),
        error);

    // Fixes 3, 4, 5, 7, 8, 9, 10, 11, 12: 20-question Dark Mode Boss Results screen & DataTable
    runOnFxAndWait(
        () -> {
          var quiz20 =
              MultiplicationQuiz.create(
                  Difficulty.MEDIUM, TrainingMode.BOSS, List.of(6, 7, 8, 9), 20, Set.of());
          int idx = 0;
          while (!quiz20.isFinished()) {
            var q = quiz20.currentQuestion();
            // Wrong at row 1 (idx 0 - top), rows 3-4 (idx 2,3 - middle pair), row 7 (idx 6 - single),
            // and rows 19-20 (idx 18,19 - bottom pair with scrollbar!)
            boolean makeWrong =
                idx == 0 || idx == 2 || idx == 3 || idx == 6 || idx == 18 || idx == 19;
            int ans = makeWrong ? q.correctAnswer() + 3 : q.correctAnswer();
            quiz20.submitAnswer(ans, 500L + (idx * 220L));
            idx++;
          }
          appHolder[0].startQuiz(quiz20);
          appHolder[0].showResultsScreen();
          if (appHolder[0].getProfile().completedSessions() != 1) {
            throw new AssertionError("Showing the same receipt twice must not award XP twice");
          }
        },
        error);
    pause(550);
    capture(stageHolder[0], outDir, "fix08_09_results_top_dark.png", error);

    // Detailed charts are opt-in. The child first sees a result and what to do next.
    runOnFxAndWait(() -> {
      var shell = appHolder[0].getShell();
      if (shell.lookup(".stock-metric-card") != null || shell.lookup(".table-view") != null) {
        throw new AssertionError("Do not build hidden charts or tables for the result summary");
      }
      ((Button) shell.lookup("#showDetails")).fire();
      shell.applyCss();
      shell.layout();
    }, error);
    // Verify historical chart alignment after the child opens details.
    runOnFxAndWait(
        () -> {
          var root = appHolder[0].getShell().getContentContainer();
          Node ringCard = root.lookup(".stock-metric-card");
          var statCards = root.lookupAll(".stat-card").stream().toList();
          if (ringCard == null || statCards.size() != 4) {
            throw new AssertionError("Expected 1 ringCard and 4 statCards on Results screen");
          }
          Bounds ringBounds = ringCard.localToScene(ringCard.getBoundsInLocal());
          double minTop =
              statCards.stream()
                  .mapToDouble(n -> n.localToScene(n.getBoundsInLocal()).getMinY())
                  .min()
                  .orElse(0);
          double maxBottom =
              statCards.stream()
                  .mapToDouble(n -> n.localToScene(n.getBoundsInLocal()).getMaxY())
                  .max()
                  .orElse(0);
          if (Math.abs(minTop - ringBounds.getMinY()) > 1.5
              || Math.abs(maxBottom - ringBounds.getMaxY()) > 1.5) {
            throw new AssertionError(
                "4 stat cards ["
                    + minTop
                    + ".."
                    + maxBottom
                    + "] are not flush with ringCard ["
                    + ringBounds.getMinY()
                    + ".."
                    + ringBounds.getMaxY()
                    + "]");
          }

          var result = root.lookup(".result-count");
          if (result == null || !result.isVisible()) {
            throw new AssertionError("The score must be shown as text, not just decoration");
          }
        },
        error);
    assertNull(error.get(), () -> "Fixes 11/12 failed: " + error.get());

    // Show review separately from the optional charts.
    runOnFxAndWait(() -> {
      var shell = appHolder[0].getShell();
      ((Button) shell.lookup("#showDetails")).fire();
      ((Button) shell.lookup("#showReview")).fire();
      shell.getPageScroll().setVvalue(1.0);
    }, error);
    pause(250);
    capture(stageHolder[0], outDir, "fix03_04_table_top_dark.png", error);

    // Open gear column-settings Popup & verify CheckBox clickable width fills popup menu
    runOnFxAndWait(
        () -> {
          var table =
              findAll(appHolder[0].getShell().getContentContainer(), TableView.class).getFirst();
          Button gearBtn = (Button) table.lookup(".table-settings-button");
          gearBtn.fire();
        },
        error);
    pause(200);
    // Verify Popup CheckBox clickable width fills the entire menu width & capture popup snapshot
    runOnFxAndWait(
        () -> {
          for (var win : javafx.stage.Window.getWindows()) {
            if (win instanceof javafx.stage.Popup popup && popup.isShowing()) {
              Node menuBox = popup.getScene().getRoot().lookup(".column-settings-menu");
              if (menuBox instanceof javafx.scene.layout.Region box) {
                double menuInnerW = box.getWidth() - box.snappedLeftInset() - box.snappedRightInset();
                for (Node item : box.lookupAll(".column-settings-check")) {
                  if (item instanceof javafx.scene.control.CheckBox cb) {
                    if (Math.abs(cb.getWidth() - menuInnerW) > 1.5) {
                      throw new AssertionError(
                          "CheckBox width ("
                              + cb.getWidth()
                              + ") does not match popup inner width ("
                              + menuInnerW
                              + ")");
                    }
                  }
                }
                if (outDir != null) {
                  var params = new SnapshotParameters();
                  params.setFill(Color.web("#131126"));
                  WritableImage fxImg = box.snapshot(params, null);
                  int w = (int) fxImg.getWidth();
                  int h = (int) fxImg.getHeight();
                  BufferedImage awt = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                  PixelReader reader = fxImg.getPixelReader();
                  for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                      awt.setRGB(x, y, reader.getArgb(x, y));
                    }
                  }
                  try {
                    ImageIO.write(
                        awt, "png", outDir.resolve("fix08_column_settings_popup_dark.png").toFile());
                  } catch (Exception ex) {
                    throw new RuntimeException(ex);
                  }
                }
              }
            }
          }
        },
        error);
    assertNull(error.get(), () -> "Fix 8 failed: " + error.get());
    // Close popup, then scroll VirtualFlow to 100% bottom (Rows 19 & 20 painted + vertical scrollbar)
    runOnFxAndWait(
        () -> {
          var table =
              findAll(appHolder[0].getShell().getContentContainer(), TableView.class).getFirst();
          Button gearBtn = (Button) table.lookup(".table-settings-button");
          gearBtn.fire(); // hide popup
          @SuppressWarnings("unchecked")
          VirtualFlow<?> flow = (VirtualFlow<?>) table.lookup(".virtual-flow");
          if (flow != null) {
            flow.setPosition(1.0);
          } else {
            table.scrollTo(19);
          }
        },
        error);
    pause(250);
    // Simulate hover on Row 19 (painted row-danger) to visually verify hover color change!
    runOnFxAndWait(
        () -> {
          var table =
              findAll(appHolder[0].getShell().getContentContainer(), TableView.class).getFirst();
          for (Node rowNode : table.lookupAll(".table-row-cell")) {
            if (rowNode instanceof javafx.scene.control.TableRow<?> tr && tr.getIndex() == 18) {
              tr.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("hover"), true);
            }
          }
        },
        error);
    pause(80);
    capture(stageHolder[0], outDir, "fix04_06_table_bottom_dark.png", error);
    captureNode(
        () -> findAll(appHolder[0].getShell().getContentContainer(), TableView.class).getFirst(),
        outDir,
        "fix04_06_table_closeup_bottom_dark.png",
        Color.web("#1d1a36"),
        error);

    runOnFxAndWait(() -> stageHolder[0].close(), error);
    Files.deleteIfExists(tempProfile);
    assertNull(error.get(), () -> "Close-up fixes audit failed: " + error.get());
  }

  @Test
  void eachOrderAddsOneCandyAndOnlyCorrectAnswersGetConfetti() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable, "JavaFX display toolkit unavailable");
    var error = new AtomicReference<Throwable>();
    runOnFxAndWait(() -> {
      var profile = new PlayerProfile(null);
      profile.setAnswerSoundsEnabled(false);
      var app = new KidsMultiplicationApp(profile);
      var stage = new Stage();
      try {
        app.start(stage);
        var root = app.getShell().getContentContainer();
        var quiz = MultiplicationQuiz.create(Difficulty.MEDIUM, 6);
        app.startQuiz(quiz);
        var seen = EnumSet.noneOf(MultiplicationQuiz.QuestionType.class);
        for (int i = 0; i < quiz.totalQuestions(); i++) {
          assertNotNull(root.lookup("#quizCard"));
          assertNotNull(root.lookup("#candyJar"));
          var order = (Label) root.lookup("#orderNumber");
          assertEquals("ЗАКАЗ · " + (i + 1) + " ИЗ 6", order.getText().replaceAll("\\s+", " "));
          assertJarCount(root, i, 6);
          var question = quiz.currentQuestion();
          boolean correct = !seen.add(question.type()); // Miss the first of each kind.
          if (question.type() == MultiplicationQuiz.QuestionType.MULTIPLE_CHOICE) {
            findAll(root, SelectableTile.class).stream()
                .filter(t -> (Integer.parseInt(t.getTitle()) == question.correctAnswer()) == correct)
                .findFirst().orElseThrow().fire();
          } else {
            var keys = findAll(findAll(root, KeyPad.class).getFirst(), Button.class);
            int answer = question.correctAnswer() + (correct ? 0 : 1);
            for (char digit : Integer.toString(answer).toCharArray()) {
              keys.stream().filter(k -> String.valueOf(digit).equals(k.getText()))
                  .findFirst().orElseThrow().fire();
            }
            keys.stream().filter(k -> k.getStyleClass().contains("primary"))
                .findFirst().orElseThrow().fire();
          }
          assertEquals(i + 1, quiz.answeredCount());
          assertJarCount(root, i + 1, 6);
          var banner = root.lookup(".feedback-banner");
          assertTrue(banner.isVisible());
          assertTrue(banner.getPseudoClassStates().contains(
              PseudoClass.getPseudoClass(correct ? "correct" : "wrong")));
          assertEquals(correct && !Boolean.getBoolean("kidsmult.reduceMotion"),
              app.getShell().lookup("#answerConfetti") != null);
          if (quiz.isFinished()) {
            root.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                false, false, false, false));
          } else {
            ((Button) root.lookup("#nextQuestion")).fire();
          }
        }
        assertEquals(4, quiz.correctCount());
        assertNotNull(root.lookup("#shopResult"));
        assertNotNull(root.lookup(".result-count"));
        assertNotNull(root.lookup("#showReview"));
        assertTrue(findAll(root, TableView.class).isEmpty());
      } finally {
        stage.close();
      }
    }, error);
    assertNull(error.get(), () -> "Candy collection failed: " + error.get());
  }

  private static void assertJarCount(Parent root, int candies, int total) {
    var label = (Label) root.lookup("#jarCount");
    assertEquals("В банке " + candies + " из " + total, label.getText().replace(":", ""));
  }

  @Test
  void auditFourSixAndEightChoicesLayouts() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable, "JavaFX display toolkit unavailable");
    Path outDir = screenshotsDirectory();

    Path tempProfile = Files.createTempFile("kidsmult-choices-", ".properties");
    var error = new AtomicReference<Throwable>();
    Stage[] stageHolder = new Stage[1];
    KidsMultiplicationApp[] appHolder = new KidsMultiplicationApp[1];

    runOnFxAndWait(
        () -> {
          DeskThemeManager.setColorMode(ColorMode.LIGHT);
          var app = new KidsMultiplicationApp(new PlayerProfile(tempProfile));
          var stage = new Stage();
          app.start(stage);
          stageHolder[0] = stage;
          appHolder[0] = app;
        },
        error);
    assertNull(error.get());
    pause(300);

    // 1. EASY -> 4 choices (2x2)
    advanceToChoiceCount(appHolder[0], Difficulty.EASY, 4, error);
    pause(250);
    runOnFxAndWait(() -> assertChoiceGrid(appHolder[0], 4), error);
    capture(stageHolder[0], outDir, "choice_4_easy_light.png", error);

    // 2. MEDIUM -> 6 choices (3x2)
    advanceToChoiceCount(appHolder[0], Difficulty.MEDIUM, 6, error);
    pause(250);
    runOnFxAndWait(() -> assertChoiceGrid(appHolder[0], 6), error);
    capture(stageHolder[0], outDir, "choice_6_medium_light.png", error);

    // 3. HARD (Dark) -> 8 choices (4x2) at 1080x800
    runOnFxAndWait(() -> DeskThemeManager.setColorMode(ColorMode.DARK), error);
    advanceToChoiceCount(appHolder[0], Difficulty.HARD, 8, error);
    pause(250);
    runOnFxAndWait(() -> assertChoiceGrid(appHolder[0], 8), error);
    capture(stageHolder[0], outDir, "choice_8_hard_dark.png", error);

    // At minimum window size, include the longer feedback with a hint for an incorrect answer.
    runOnFxAndWait(
        () -> {
          stageHolder[0].setWidth(720);
          stageHolder[0].setHeight(620);
          var root = appHolder[0].getShell().getContentContainer();
          String expected = Integer.toString(extractExpectedAnswer(root));
          findAll(root, SelectableTile.class).stream().filter(t -> !expected.equals(t.getTitle()))
              .findFirst().orElseThrow().fire();
        },
        error);
    pause(450);
    capture(stageHolder[0], outDir, "choice_8_hard_answered_narrow_720.png", error);
    runOnFxAndWait(() -> {
      assertEquals(720, stageHolder[0].getWidth(), 1);
      assertEquals(620, stageHolder[0].getHeight(), 1);
      assertChoiceGrid(appHolder[0], 8);
      assertInViewport(appHolder[0], "#quizCard", ".feedback-banner", "#nextQuestion");
      appHolder[0].showStartScreen();
    }, error);
    pause(150);
    capture(stageHolder[0], outDir, "home_narrow_720.png", error);
    runOnFxAndWait(() -> assertInViewport(appHolder[0],
        "#shopHome", "#startRound", "#showSetup", "#showProfile"), error);

    runOnFxAndWait(stageHolder[0]::close, new AtomicReference<>());
    Files.deleteIfExists(tempProfile);
    assertNull(error.get(), () -> "4/6/8 choices audit failed: " + error.get());
  }

  private static void assertInViewport(KidsMultiplicationApp app, String... ids) {
    var scroll = app.getShell().getPageScroll();
    var viewport = scroll.lookup(".viewport");
    Bounds area = viewport.localToScene(viewport.getLayoutBounds());
    for (String id : ids) {
      Node part = scroll.lookup(id);
      assertTrue(part.isVisible(), id);
      Bounds box = part.localToScene(part.getLayoutBounds());
      assertTrue(area.contains(box), () -> id + " " + box + " exceeds viewport " + area);
    }
  }

  private static void assertChoiceGrid(KidsMultiplicationApp app, int count) {
    var tiles = findAll(app.getShell().getContentContainer(), SelectableTile.class);
    assertEquals(count, tiles.size());
    int columns = count / 2;
    var first = tiles.getFirst();
    var secondRow = tiles.get(columns);
    assertTrue(first.getWidth() > 0 && first.getHeight() > 0);
    assertTrue(secondRow.getLayoutY() >= first.getLayoutY() + first.getHeight());
    for (int i = 0; i < count; i++) {
      var tile = tiles.get(i);
      assertEquals(first.getWidth(), tile.getWidth(), 1);
      assertEquals(first.getHeight(), tile.getHeight(), 1);
      assertEquals(tiles.get(i % columns).getLayoutX(), tile.getLayoutX(), 1);
      assertEquals((i < columns ? first : secondRow).getLayoutY(), tile.getLayoutY(), 1);
      if (i % columns > 0) {
        var previous = tiles.get(i - 1);
        assertTrue(tile.getLayoutX() >= previous.getLayoutX() + previous.getWidth());
      }
    }
  }

  @Test
  void childCanStartWithoutSetupAndUseNumberShortcuts() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable, "JavaFX display toolkit unavailable");
    Path output = screenshotsDirectory();
    Path profilePath = Files.createTempFile("kidsmult-shop-", ".properties");
    var error = new AtomicReference<Throwable>();
    var stage = new Stage[1];
    var app = new KidsMultiplicationApp[1];
    var current = new MultiplicationQuiz[1];

    try {
      runOnFxAndWait(() -> {
        var profile = new PlayerProfile(profilePath);
        profile.setAnswerSoundsEnabled(false);
        app[0] = new KidsMultiplicationApp(profile);
        stage[0] = new Stage();
        app[0].start(stage[0]);
        var shell = app[0].getShell();
        var page = shell.getContentContainer();
        assertNotNull(page.lookup("#shopHome"));
        assertNotNull(page.lookup("#showProfile"));
        if (!findAll(page, SelectableTile.class).isEmpty()) {
          throw new AssertionError("Setup choices must not compete with the start button on entry");
        }
        var start = (Button) shell.lookup("#startRound");
        start.fire();
        if (page.lookup("#questionPrompt") == null || page.lookup("#startRound") != null) {
          throw new AssertionError("One click should start the round");
        }

        // There are seven choices and only three text inputs in this ten-question round;
        // a choice is guaranteed at or after index four without relying on a random seed.
        current[0] = MultiplicationQuiz.create(Difficulty.EASY, TrainingMode.CLASSIC,
            List.of(3, 4), 10, Set.of());
        while (current[0].answeredCount() < 4
            || current[0].currentQuestion().type() != MultiplicationQuiz.QuestionType.MULTIPLE_CHOICE) {
          current[0].submitAnswer(current[0].currentQuestion().correctAnswer(), 2500);
        }
        app[0].startQuiz(current[0]);
        shell.applyCss();
        shell.layout();
      }, error);
      assertNull(error.get());
      pause(350);
      capture(stage[0], output, "variant_quiz_progress_light.png", error);
      runOnFxAndWait(() -> {
        var shell = app[0].getShell();
        int before = current[0].answeredCount();
        int digit = current[0].currentQuestion().options()
            .indexOf(current[0].currentQuestion().correctAnswer()) + 1;
        var code = KeyCode.valueOf("DIGIT" + digit);
        for (int i = 0; i < 2; i++) {
          shell.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code,
              false, false, false, false));
        }
        if (current[0].answeredCount() != before + 1) {
          throw new AssertionError("A repeated shortcut must never count an extra answer");
        }
        Node previousPrompt = shell.lookup("#questionPrompt");
        shell.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
            false, false, false, false));
        Node nextPrompt = shell.lookup("#questionPrompt");
        if (nextPrompt == null || nextPrompt == previousPrompt) {
          throw new AssertionError("Enter should advance to the next question");
        }
      }, error);
      assertNull(error.get());
    } finally {
      if (stage[0] != null) runOnFxAndWait(() -> stage[0].close(), new AtomicReference<>());
      Files.deleteIfExists(profilePath);
    }
  }

  private static void advanceToChoiceCount(
      KidsMultiplicationApp app,
      Difficulty difficulty,
      int targetChoices,
      AtomicReference<Throwable> error)
      throws InterruptedException {
    runOnFxAndWait(
        () -> {
          var qz =
              MultiplicationQuiz.create(
                  difficulty, TrainingMode.CLASSIC, difficulty.defaultFactors(), 20, Set.of());
          while (!qz.isFinished()) {
            var q = qz.currentQuestion();
            if (q.type() == MultiplicationQuiz.QuestionType.MULTIPLE_CHOICE
                && q.options().size() == targetChoices) {
              break;
            }
            qz.submitAnswer(q.correctAnswer(), 1_200L);
          }
          if (qz.isFinished()) {
            throw new AssertionError(
                "Did not encounter " + targetChoices + "-option question for " + difficulty);
          }
          app.startQuiz(qz);
        },
        error);
  }

  private static <T extends Node> List<T> findAllAllVisibility(Parent root, Class<T> type) {
    var acc = new ArrayList<T>();
    collectAllVisibility(root, type, acc);
    return acc;
  }

  private static <T extends Node> void collectAllVisibility(
      Parent parent, Class<T> type, List<T> acc) {
    for (Node child : parent.getChildrenUnmodifiable()) {
      if (type.isInstance(child)) acc.add(type.cast(child));
      if (child instanceof Parent p) collectAllVisibility(p, type, acc);
    }
  }

  private static void captureNode(
      java.util.function.Supplier<Node> nodeSupplier,
      Path outDir,
      String fileName,
      Color bgFill,
      AtomicReference<Throwable> error)
      throws InterruptedException {
    if (outDir == null) return;
    runOnFxAndWait(
        () -> {
          Node node = nodeSupplier.get();
          node.getScene().getRoot().applyCss();
          node.getScene().getRoot().layout();
          var params = new SnapshotParameters();
          params.setFill(bgFill);
          WritableImage fxImg = node.snapshot(params, null);
          int w = (int) fxImg.getWidth();
          int h = (int) fxImg.getHeight();
          BufferedImage awt = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
          PixelReader reader = fxImg.getPixelReader();
          for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
              awt.setRGB(x, y, reader.getArgb(x, y));
            }
          }
          try {
            ImageIO.write(awt, "png", outDir.resolve(fileName).toFile());
          } catch (Exception ex) {
            throw new RuntimeException(ex);
          }
        },
        error);
  }

  private static int extractExpectedAnswer(Parent root) {
    String prompt = ((Label) root.lookup("#questionPrompt")).getText();
    String[] factors = prompt.substring(0, prompt.indexOf('=')).split("×");
    return Integer.parseInt(factors[0].strip()) * Integer.parseInt(factors[1].strip());
  }

  private static void advanceNextQuestion(
      KidsMultiplicationApp app, AtomicReference<Throwable> error) throws InterruptedException {
    runOnFxAndWait(
        () -> {
          var root = app.getShell().getContentContainer();
          var btn = (Button) root.lookup("#nextQuestion");
          if (btn == null || !btn.isVisible() || btn.isDisabled())
            throw new AssertionError("Expected an enabled next-question action after answering");
          btn.fire();
        },
        error);
  }

  private static <T extends Node> List<T> findAll(Parent root, Class<T> type) {
    var result = new ArrayList<T>();
    collect(root, type, result);
    return result;
  }

  private static <T extends Node> void collect(Parent parent, Class<T> type, List<T> acc) {
    for (Node child : parent.getChildrenUnmodifiable()) {
      if (type.isInstance(child) && child.isVisible()) {
        acc.add(type.cast(child));
      }
      if (child instanceof Parent p && child.isVisible()) {
        collect(p, type, acc);
      }
    }
  }

  private static void capture(
      Stage stage, Path outDir, String fileName, AtomicReference<Throwable> error)
      throws InterruptedException {
    runOnFxAndWait(
        () -> {
          Scene scene = stage.getScene();
          scene.getRoot().applyCss();
          scene.getRoot().layout();
          WritableImage fxImg = scene.snapshot(null);
          if (outDir != null) {
            int w = (int) fxImg.getWidth();
            int h = (int) fxImg.getHeight();
            BufferedImage awt = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            PixelReader reader = fxImg.getPixelReader();
            for (int y = 0; y < h; y++) {
              for (int x = 0; x < w; x++) {
                awt.setRGB(x, y, reader.getArgb(x, y));
              }
            }
            try {
              ImageIO.write(awt, "png", outDir.resolve(fileName).toFile());
            } catch (Exception ex) {
              throw new RuntimeException(ex);
            }
          }
        },
        error);
  }

  private static void runOnFxAndWait(Runnable action, AtomicReference<Throwable> error)
      throws InterruptedException {
    if (error.get() != null) return;
    var latch = new CountDownLatch(1);
    Platform.runLater(
        () -> {
          try {
            action.run();
          } catch (Throwable t) {
            error.compareAndSet(null, t);
          } finally {
            latch.countDown();
          }
        });
    if (!latch.await(15, TimeUnit.SECONDS)) {
      error.compareAndSet(null, new IllegalStateException("FX action timed out"));
    }
  }

  private static void pause(long millis) throws InterruptedException {
    Thread.sleep(millis);
  }
}
