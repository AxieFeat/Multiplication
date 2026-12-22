package xyz.ax1e.multiplication.app;

import desk.ui.control.ChipGroup;
import desk.ui.control.SegmentedControl;
import desk.ui.control.SelectableTile;
import desk.ui.control.input.AnswerInputField;
import desk.ui.theme.ColorMode;
import desk.ui.theme.DeskThemeManager;
import desk.ui.theme.kids.KidsTheme;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.skin.VirtualFlow;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import xyz.ax1e.multiplication.core.*;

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

    runOnFxAndWait(() -> {
      disclosure(appHolder[0], "setupOptions", true);
      appHolder[0].getShell().getPageScroll().setVvalue(1.0);
    }, error);
    pause(200);
    capture(stageHolder[0], outDir, "02_start_light_bottom.png", error);

    // 2. Start screen (Dark - Space Explorer)
    runOnFxAndWait(
        () -> {
          disclosure(appHolder[0], "setupOptions", false);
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
              int expected = extractExpectedAnswer(root);
              tiles.stream().filter(t -> !t.getTitle().equals(Integer.toString(expected)))
                  .findFirst().orElseThrow().fire();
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
      disclosure(appHolder[0], "roundReview", true);
      appHolder[0].getShell().getPageScroll().setVvalue(1.0);
    }, error);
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

  @Test
  void auditAllTwelveFixesCloseUp() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable, "JavaFX display toolkit unavailable");

    String outProp = System.getProperty("screenshotsDir");
    Path outDir = outProp == null || outProp.isBlank() ? null : Path.of(outProp);
    if (outDir != null) {
      Files.createDirectories(outDir);
    }

    Path tempProfile = Files.createTempFile("kidsmult-fixes-", ".properties");
    var error = new AtomicReference<Throwable>();
    Stage[] stageHolder = new Stage[1];
    KidsMultiplicationApp[] appHolder = new KidsMultiplicationApp[1];

    runOnFxAndWait(
        () -> {
          DeskThemeManager.setTheme(KidsTheme.INSTANCE);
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
          disclosure(appHolder[0], "setupOptions", true);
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
          if (appHolder[0].getProfile().completedSessions() != 1)
            throw new AssertionError("Rendering the same result twice must not record a second session");
          disclosure(appHolder[0], "roundReview", true);
        },
        error);
    pause(550);
    capture(stageHolder[0], outDir, "fix08_09_results_top_dark.png", error);

    // Verify Fix 11 (4 stat cards height == ring card height) & Fix 12 (subtitle gap >= 13px)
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

          Node heading = root.lookup(".page-heading");
          Node desc = heading.lookup(".page-description");
          Button actionBtn = findAll((Parent) heading, Button.class).getFirst();
          double gap =
              desc.localToScene(desc.getBoundsInLocal()).getMinY()
                  - actionBtn.localToScene(actionBtn.getBoundsInLocal()).getMaxY();
          if (gap < 12.0) {
            throw new AssertionError("Subtitle is too close to header button: gap=" + gap);
          }
        },
        error);
    assertNull(error.get(), () -> "Fixes 11/12 failed: " + error.get());

    // Scroll to DataTable on Results screen (Dark mode) -> top corners, gear icon, painted rows
    runOnFxAndWait(() -> appHolder[0].getShell().getPageScroll().setVvalue(1.0), error);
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
  void quickStartIsQuietAndBothAnswerActionsWorkFromTheKeyboard() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable, "JavaFX display toolkit unavailable");
    var file = Files.createTempFile("kidsmult-play-", ".properties");
    var error = new AtomicReference<Throwable>();
    runOnFxAndWait(() -> {
      var app = new KidsMultiplicationApp(new PlayerProfile(file));
      var stage = new Stage();
      try {
        app.start(stage);
        var root = app.getShell().getContentContainer();
        if (!findAll(root, ChipGroup.class).isEmpty()
            || !findAll(root, SegmentedControl.class).isEmpty())
          throw new AssertionError("Advanced setup must stay out of the default play screen");
        ((Button) root.lookup("#quickStart")).fire();
        if (root.lookup("#questionPrompt") == null)
          throw new AssertionError("Quick start must open the first question immediately");
        var quiz = MultiplicationQuiz.create(Difficulty.EASY, TrainingMode.CLASSIC,
            List.of(2), 1, Set.of());
        app.startQuiz(quiz);
        int rightKey = quiz.currentQuestion().options().indexOf(quiz.currentQuestion().correctAnswer()) + 1;
        var key = javafx.scene.input.KeyCode.valueOf("DIGIT" + rightKey);
        for (int press = 0; press < 2; press++)
          stage.getScene().getRoot().fireEvent(new javafx.scene.input.KeyEvent(
              javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", key, false, false, false, false));
        if (quiz.answeredCount() != 1 || quiz.correctCount() != 1)
          throw new AssertionError("The correct shortcut must count exactly once");
        stage.getScene().getRoot().fireEvent(new javafx.scene.input.KeyEvent(
            javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", javafx.scene.input.KeyCode.ENTER,
            false, false, false, false));
        if (root.lookup("#storyEnding") == null)
          throw new AssertionError("The final question must open the epilogue");
        if (root.lookup("#roundReview") == null || !findAll(root, TableView.class).isEmpty())
          throw new AssertionError("Enter must open the concise result with its review folded");
        disclosure(app, "roundReview", true);
        if (findAll(root, TableView.class).getFirst().getItems().size() != 1)
          throw new AssertionError("One answered example should be available for review");
      } finally {
        stage.close();
      }
    }, error);
    Files.deleteIfExists(file);
    assertNull(error.get(), () -> "Play flow failed: " + error.get());
  }

  @Test
  void theStoryAdvancesWithTheQuestions() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable, "JavaFX display toolkit unavailable");
    var file = Files.createTempFile("kidsmult-story-", ".properties");
    var error = new AtomicReference<Throwable>();
    runOnFxAndWait(() -> {
      var app = new KidsMultiplicationApp(new PlayerProfile(file));
      var stage = new Stage();
      try {
        app.start(stage);
        var quiz = MultiplicationQuiz.create(Difficulty.EASY, TrainingMode.CLASSIC,
            List.of(2), 6, Set.of());
        for (int i = 0; i < quiz.totalQuestions(); i++) {
          app.startQuiz(quiz);
          var labels = findAll(app.getShell().getContentContainer(), Label.class);
          int chapter = 1 + i / 2;
          String expected = "ГЛАВА " + chapter + " ИЗ 3";
          if (labels.stream().noneMatch(l -> expected.equals(l.getText())))
            throw new AssertionError("Missing chapter marker " + expected);
          quiz.submitAnswer(quiz.currentQuestion().correctAnswer(), 700);
        }
      } finally {
        stage.close();
      }
    }, error);
    Files.deleteIfExists(file);
    assertNull(error.get(), () -> "Chapter progression failed: " + error.get());
  }

  @Test
  void auditFourSixAndEightChoicesLayouts() throws Exception {
    Assumptions.assumeTrue(toolkitAvailable, "JavaFX display toolkit unavailable");

    String outProp = System.getProperty("screenshotsDir");
    Path outDir = outProp == null || outProp.isBlank() ? null : Path.of(outProp);
    if (outDir != null) {
      Files.createDirectories(outDir);
    }

    Path tempProfile = Files.createTempFile("kidsmult-choices-", ".properties");
    var error = new AtomicReference<Throwable>();
    Stage[] stageHolder = new Stage[1];
    KidsMultiplicationApp[] appHolder = new KidsMultiplicationApp[1];

    runOnFxAndWait(
        () -> {
          DeskThemeManager.setTheme(KidsTheme.INSTANCE);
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
    capture(stageHolder[0], outDir, "choice_4_easy_light.png", error);

    // 2. MEDIUM -> 6 choices (3x2)
    advanceToChoiceCount(appHolder[0], Difficulty.MEDIUM, 6, error);
    pause(250);
    capture(stageHolder[0], outDir, "choice_6_medium_light.png", error);

    // 3. HARD (Dark) -> 8 choices (4x2) at 1080x800
    runOnFxAndWait(() -> DeskThemeManager.setColorMode(ColorMode.DARK), error);
    advanceToChoiceCount(appHolder[0], Difficulty.HARD, 8, error);
    pause(250);
    capture(stageHolder[0], outDir, "choice_8_hard_dark.png", error);

    // 4. HARD (Dark) -> 8 choices answered at minimum window width (720px) + verify 4x2 symmetry!
    runOnFxAndWait(
        () -> {
          stageHolder[0].setWidth(720);
          var tiles =
              findAll(appHolder[0].getShell().getContentContainer(), SelectableTile.class);
          if (tiles.size() != 8) {
            throw new AssertionError("Expected 8 SelectableTiles, got " + tiles.size());
          }
          tiles.getFirst().fire();
        },
        error);
    pause(300);
    runOnFxAndWait(
        () -> {
          var tiles =
              findAll(appHolder[0].getShell().getContentContainer(), SelectableTile.class);
          double row0Y = tiles.get(0).getLayoutY();
          double row1Y = tiles.get(4).getLayoutY();
          for (int i = 0; i < 4; i++) {
            if (Math.abs(tiles.get(i).getLayoutY() - row0Y) > 1.0) {
              throw new AssertionError("Top 4 tiles of 8-choice grid must align in row 0");
            }
          }
          for (int i = 4; i < 8; i++) {
            if (Math.abs(tiles.get(i).getLayoutY() - row1Y) > 1.0 || row1Y <= row0Y) {
              throw new AssertionError("Bottom 4 tiles of 8-choice grid must align in row 1");
            }
          }
        },
        error);
    assertNull(error.get(), () -> "8-choice layout check failed: " + error.get());
    capture(stageHolder[0], outDir, "choice_8_hard_answered_narrow_720.png", error);

    runOnFxAndWait(() -> stageHolder[0].close(), error);
    Files.deleteIfExists(tempProfile);
    assertNull(error.get(), () -> "4/6/8 choices audit failed: " + error.get());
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

  private static void disclosure(KidsMultiplicationApp app, String id, boolean open) {
    var root = app.getShell().getContentContainer();
    var toggle = (ToggleButton) root.lookup("#" + id);
    if (toggle == null) throw new AssertionError("Missing disclosure: " + id);
    if (toggle.isSelected() != open) toggle.fire();
    root.applyCss();
    root.layout();
  }

  private static int extractExpectedAnswer(Parent root) {
    String prompt = root.lookup("#questionPrompt").getAccessibleText();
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
