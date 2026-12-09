package xyz.ax1e.multiplication.app;

import desk.ui.control.SelectableTile;
import desk.ui.control.input.AnswerInputField;
import desk.ui.theme.ColorMode;
import desk.ui.theme.DeskThemeManager;
import desk.ui.theme.kids.KidsTheme;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import xyz.ax1e.multiplication.core.*;
import xyz.ax1e.multiplication.core.MultiplicationQuiz.Question;
import xyz.ax1e.multiplication.core.MultiplicationQuiz.QuestionType;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertNull;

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
      Platform.startup(latch::countDown);
      toolkitAvailable = latch.await(10, TimeUnit.SECONDS);
    } catch (IllegalStateException alreadyRunning) {
      toolkitAvailable = true;
    } catch (Throwable unavailable) {
      toolkitAvailable = false;
    }
  }

  @Test
  void launchRealWindowAndAuditAllScreens() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable, "JavaFX display toolkit unavailable");

    String outProp = System.getProperty("screenshotsDir");
    Path outDir = outProp == null || outProp.isBlank() ? null : Path.of(outProp);
    if (outDir != null) {
      Files.createDirectories(outDir);
    }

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

    runOnFxAndWait(() -> appHolder[0].getShell().getPageScroll().setVvalue(1.0), error);
    pause(200);
    capture(stageHolder[0], outDir, "02_start_light_bottom.png", error);

    // 2. Start screen (Dark - Space Explorer)
    runOnFxAndWait(
        () -> {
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
              // Pick a tile and fire it
              tiles.getFirst().fire();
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

    runOnFxAndWait(() -> appHolder[0].getShell().getPageScroll().setVvalue(1.0), error);
    pause(250);
    capture(stageHolder[0], outDir, "10_results_table_light.png", error);

    // 5. Boss Mode in Dark Theme (6 choices + Boss HP bar!)
    runOnFxAndWait(
        () -> {
          DeskThemeManager.setTheme(KidsTheme.INSTANCE);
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

  private static int extractExpectedAnswer(Parent root) {
    for (var lbl : findAll(root, javafx.scene.control.Label.class)) {
      String txt = lbl.getText();
      if (txt != null && txt.contains("×") && txt.contains("=")) {
        String[] parts = txt.replace("=", "").replace("?", "").strip().split("×");
        if (parts.length == 2) {
          try {
            return Integer.parseInt(parts[0].strip()) * Integer.parseInt(parts[1].strip());
          } catch (NumberFormatException ignored) {
          }
        }
      }
    }
    return 56;
  }

  private static void advanceNextQuestion(
      KidsMultiplicationApp app, AtomicReference<Throwable> error) throws InterruptedException {
    runOnFxAndWait(
        () -> {
          var root = app.getShell().getContentContainer();
          for (var btn : findAll(root, javafx.scene.control.Button.class)) {
            if (btn.isVisible()
                && !btn.isDisable()
                && (btn.getText().contains("Следующий") || btn.getText().contains("итоги"))) {
              btn.fire();
              break;
            }
          }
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
    latch.await(20, TimeUnit.SECONDS);
  }

  private static void pause(long millis) throws InterruptedException {
    Thread.sleep(millis);
  }
}
