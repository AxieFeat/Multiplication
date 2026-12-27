package xyz.ax1e.multiplication.app;

import static org.junit.jupiter.api.Assertions.*;

import desk.ui.all.DeskKit;
import desk.ui.theme.ColorMode;
import desk.ui.theme.DeskThemeManager;
import desk.ui.theme.kids.KidsTheme;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import xyz.ax1e.multiplication.core.PlayerProfile;
import xyz.ax1e.multiplication.core.Difficulty;
import xyz.ax1e.multiplication.core.MultiplicationQuiz;

class AnswerEffectsTest {
  @Test
  void designMenuKeepsDarkModeAndSwitchesBothWays() throws Exception {
    ensureJavaFx();
    onFx(() -> {
      Platform.setImplicitExit(false);
      var stage = new Stage();
      try {
        var app = new KidsMultiplicationApp(new PlayerProfile(null));
        app.start(stage);
        DeskThemeManager.setColorMode(ColorMode.DARK);
        var root = app.getShell();
        for (Design choice : new Design[] {Design.JUNGLE, Design.OCEAN, Design.CANDY, Design.JUNGLE}) {
          root.applyCss();
          root.layout();
          ((Button) root.lookup("#toggleLook")).fire();
          Window.getWindows().stream()
              .flatMap(w -> w.getScene().getRoot().lookupAll(".button").stream())
              .filter(Button.class::isInstance).map(Button.class::cast)
              .filter(b -> choice.label.equals(b.getText())).findFirst().orElseThrow().fire();
          assertTrue(DeskThemeManager.isDark());
          var check = new FutureTask<Void>(() -> {
            var done = (Button) root.lookup("#effectsDone");
            try {
              checkRaisedButton(done, choice);
            } finally {
              done.fire();
            }
          }, null);
          Platform.runLater(check);
          ((Button) root.lookup("#answerEffects")).fire();
          assertDoesNotThrow(() -> { check.get(); });
          if (choice == Design.JUNGLE) checkRaisedButton((Button) root.lookup("#startRound"), choice);
          if (choice != Design.CANDY) {
            var button = (Button) root.lookup("#toggleLook");
            var hover = javafx.css.PseudoClass.getPseudoClass("hover");
            button.pseudoClassStateChanged(hover, true);
            root.applyCss();
            var expected = choice == Design.JUNGLE ? Color.rgb(201, 237, 232) : Color.rgb(157, 235, 248);
            assertEquals(expected, button.getBackground().getFills().getLast().getFill());
            button.pseudoClassStateChanged(hover, false);
          }
          if (choice == Design.OCEAN) {
            DeskThemeManager.setColorMode(ColorMode.LIGHT);
            assertNotNull(root.lookup(".dive-cover"));
            root.resize(1344, 732);
            root.applyCss();
            root.layout();
            var surface = root.lookup(".dive-cover .glass-surface");
            var opening = root.lookup(".dive-cover").lookupAll("*").stream()
                .filter(ReefWindow.class::isInstance).findFirst().orElseThrow().getBoundsInParent();
            assertFalse(surface.getClip().contains(opening.getCenterX(), opening.getCenterY()));
            assertTrue(surface.getClip().contains(40, 40));
            var strip = root.lookup(".dive-strip .glass-surface");
            assertTrue(strip.getLayoutBounds().getHeight() > 0);
            var quiz = MultiplicationQuiz.create(Difficulty.EASY, 1);
            app.getProfile().setAnswerSoundsEnabled(false);
            app.startQuiz(quiz);
            root.applyCss();
            root.layout();
            assertNotNull(root.lookup("#questionPrompt"));
            var backing = root.lookup("#quizCard > .glass-surface");
            assertNotNull(backing);
            assertTrue(backing.getOpacity() > 0 && backing.getOpacity() < 1);
            assertEquals(1.0, root.lookup("#quizCard").getOpacity());
            String answer = "Ответ " + quiz.currentQuestion().correctAnswer() + ".";
            root.lookupAll(".choice-tile").stream().map(Button.class::cast)
                .filter(b -> b.getAccessibleText().startsWith(answer)).findFirst().orElseThrow().fire();
            assertEquals(1, quiz.correctCount());
            if (!Boolean.getBoolean("kidsmult.reduceMotion")) {
              assertInstanceOf(Confetti.class, root.lookup("#answerConfetti"));
            }
            root.applyCss();
            root.layout();
            var next = (Button) root.lookup("#nextQuestion");
            var card = root.lookup("#quizCard");
            assertEquals(card.localToScene(card.getLayoutBounds()).getCenterX(),
                next.localToScene(next.getLayoutBounds()).getCenterX(), 1.0);
            next.fire();
            assertNotNull(root.lookup(".dive-cover"));
            root.applyCss();
            root.layout();
            var treasure = root.lookup(".dive-cover").lookupAll("*").stream()
                .filter(ReefWindow.class::isInstance).findFirst().orElseThrow();
            var bounds = treasure.getBoundsInParent();
            var clip = root.lookup(".dive-cover .glass-surface").getClip();
            assertFalse(clip.contains(bounds.getCenterX(), bounds.getCenterY()));
            var params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            var image = treasure.snapshot(params, null);
            int midY = (int) image.getHeight() / 2;
            var pixels = image.getPixelReader();
            assertEquals(0, pixels.getArgb(30, midY) >>> 24);
            assertEquals(255, pixels.getArgb((int) image.getWidth() / 2, midY) >>> 24);
            app.showStartScreen();
            DeskThemeManager.setColorMode(ColorMode.DARK);
          }
          assertEquals(choice == Design.JUNGLE, root.lookup(".field-cover") != null);
          assertEquals(choice == Design.OCEAN, root.lookup(".dive-cover") != null);
          assertSame(choice.theme, DeskThemeManager.getTheme());
        }
        // Maximized 1920-wide desktop at 150% scaling, excluding the title bar.
        root.resize(1278, 647);
        root.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("short-window"), true);
        root.applyCss();
        root.layout();
        var profile = root.lookup("#showProfile");
        var viewport = root.getPageScroll().lookup(".viewport");
        assertTrue(profile.localToScene(profile.getLayoutBounds()).getMaxY()
            <= viewport.localToScene(viewport.getLayoutBounds()).getMaxY());
        ((Button) root.lookup("#startRound")).fire();
        assertNotNull(root.lookup(".field-placard"));
        assertNotNull(root.lookup("#questionPrompt"));
      } finally {
        stage.close();
        DeskThemeManager.setColorMode(ColorMode.LIGHT);
      }
    });
  }

  @Test
  void interfaceCuesUseBundledWavFiles() throws Exception {
    assertEquals(UiCue.CHIME, UiCue.menu(Design.CANDY));
    assertEquals(UiCue.DROP, UiCue.menu(Design.JUNGLE));
    assertEquals(UiCue.METAL, UiCue.menu(Design.OCEAN));
    assertEquals(UiCue.REGISTER, UiCue.result(Design.CANDY));
    assertEquals(UiCue.HORN, UiCue.result(Design.JUNGLE));
    assertEquals(UiCue.BELL, UiCue.result(Design.OCEAN));
    for (var cue : UiCue.values()) {
      try (var stream = cue.bundled()) {
        assertEquals(16, stream.getFormat().getSampleSizeInBits());
        assertEquals(stream.getFrameLength() * stream.getFormat().getFrameSize(),
            stream.readAllBytes().length);
      }
    }
  }

  @Test
  void personalWavOverridesOnlyItsCueAndInvalidFilesFallBack(
      @org.junit.jupiter.api.io.TempDir Path dir) throws Exception {
    var path = dir.resolve(UiCue.CLICK.file);
    Files.createDirectories(path.getParent());
    byte[] original;
    try (var stream = UiCue.CLICK.open(dir)) {
      original = stream.readAllBytes();
    }
    try (var source = UiCue.BELL.bundled()) {
      javax.sound.sampled.AudioSystem.write(source, javax.sound.sampled.AudioFileFormat.Type.WAVE,
          path.toFile());
    }
    try (var replacement = UiCue.CLICK.open(dir); var bell = UiCue.BELL.bundled()) {
      assertArrayEquals(bell.readAllBytes(), replacement.readAllBytes());
    }
    Files.writeString(path, "invalid wav");
    try (var fallback = UiCue.CLICK.open(dir)) {
      assertArrayEquals(original, fallback.readAllBytes());
    }
  }

  private static void checkRaisedButton(Button button, Design design) {
    button.applyCss();
    var fills = button.getBackground().getFills();
    assertEquals(4.0, fills.getLast().getInsets().getBottom());
    var face = (Color) fills.getLast().getFill();
    assertTrue(((Color) fills.getFirst().getFill()).getBrightness() < face.getBrightness());
    assertTrue(switch (design) {
      case CANDY -> face.getRed() > face.getBlue();
      case JUNGLE -> face.getGreen() > face.getBlue();
      case OCEAN -> face.getBlue() > face.getRed() && face.getBlue() > face.getGreen();
    });
    var hover = javafx.css.PseudoClass.getPseudoClass("hover");
    button.pseudoClassStateChanged(hover, true);
    button.applyCss();
    var hovered = (Color) button.getBackground().getFills().getLast().getFill();
    assertTrue(hovered.getBrightness() < face.getBrightness());
    button.pseudoClassStateChanged(hover, false);
  }

  private static void ensureJavaFx() throws InterruptedException {
    var ready = new CountDownLatch(1);
    try {
      Platform.startup(ready::countDown);
    } catch (IllegalStateException running) {
      Platform.runLater(ready::countDown);
    } catch (UnsupportedOperationException noDisplay) {
      Assumptions.abort("JavaFX display unavailable");
    }
    assertTrue(ready.await(10, TimeUnit.SECONDS));
  }

  @Test
  void bothFountainsExpandIntoFreeSpaceWithoutCoveringTheCard() throws Exception {
    ensureJavaFx();
    for (Design design : Design.values()) verifyFountains(design);
  }

  private static void verifyFountains(Design design) throws Exception {
    onFx(() -> {
      var card = new Region();
      card.setId("quizCard");
      card.setMaxSize(900, 510);
      var host = new StackPane(card);
      host.setPadding(new Insets(0, 24, 0, 24));
      var burst = new Confetti(host, design);
      burst.prepare(card);
      var params = new SnapshotParameters();
      params.setFill(Color.TRANSPARENT);
      // Compare the same burst at the same instant to keep the particle paths consistent.
      int laptopPixels = 0;
      for (int[] size : new int[][] {{1344, 680}, {1920, 1080}, {2560, 1440}, {720, 620}}) {
        int width = size[0], height = size[1];
        host.resize(width, height);
        host.layout();
        burst.render(.32);
        var image = host.snapshot(params, null);
        assertEquals(width, image.getWidth());
        assertEquals(height, image.getHeight());
        int pixels = 0, minX = width, maxX = -1, minY = height;
        double left = card.getLayoutX(), right = left + card.getWidth();
        var reader = image.getPixelReader();
        for (int y = 0; y < height; y++) {
          for (int x = 0; x < width; x++) {
            if (reader.getArgb(x, y) >>> 24 == 0) continue;
            if (x >= left && x < right) fail("Confetti covering the card at " + x + ", " + y);
            pixels++;
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
          }
        }
        assertTrue(minX < left && maxX >= right, "Both fountains should be visible at " + width);
        if (width == 1344) laptopPixels = pixels;
        if (width >= 1920) {
          assertTrue(pixels > laptopPixels, "More confetti should be visible at " + width);
          assertTrue(minX < left / 2 && maxX > (width + right) / 2,
              "Both fountains should reach the outer half of each margin at " + width);
          assertTrue(minY < card.getLayoutY(), "Confetti should rise above the card at " + height);
        }
      }
    });
  }

  @Test
  void confettiIsVisibleInTheAnswerFrameAndReusesBothSurfaces() throws Exception {
    ensureJavaFx();
    onFx(() -> {
      var card = new Region();
      card.setMaxSize(900, 510);
      var host = new StackPane(card);
      host.resize(1344, 680);
      var profile = new PlayerProfile(null);
      profile.setAnswerSoundsEnabled(false);
      var params = new SnapshotParameters();
      params.setFill(Color.TRANSPARENT);
      try (var effects = new AnswerEffects(host, profile)) {
        effects.prepare(card);
        host.layout();
        var layer = (Confetti) host.getChildren().getLast();
        var surfaces = java.util.List.copyOf(layer.getChildren());
        assertEquals(2, surfaces.size());
        for (int attempt = 0; attempt < 2; attempt++) {
          if (attempt > 0) {
            effects.prepare(card);
            host.layout();
          }
          for (var surface : surfaces) assertFalse(hasPaper(surface.snapshot(params, null)));
          effects.answered(true);
          assertSame(layer, host.lookup("#answerConfetti"));
          assertEquals(surfaces, layer.getChildren());
          // No timer tick or sleep between the answer and these snapshots.
          for (var surface : surfaces) assertTrue(hasPaper(surface.snapshot(params, null)));
          effects.clear();
        }
      }
    });
  }

  private static boolean hasPaper(Image image) {
    var reader = image.getPixelReader();
    for (int y = 0; y < image.getHeight(); y++) {
      for (int x = 0; x < image.getWidth(); x++) {
        if ((reader.getArgb(x, y) >>> 24) > 64) return true;
      }
    }
    return false;
  }

  @Test
  void confettiNeverTakesInputAndDisappearsOnCompletionOrDismissal() throws Exception {
    ensureJavaFx();
    var expired = new CountDownLatch(1);
    var stage = new Stage[1];
    try {
      onFx(() -> {
        Platform.setImplicitExit(false);
        var host = new StackPane();
        var profile = new PlayerProfile(null);
        profile.setAnswerSoundsEnabled(false);
        var effects = new AnswerEffects(host, profile);
        stage[0] = new Stage();
        var scene = new Scene(host, 720, 620);
        DeskKit.init(scene, KidsTheme.INSTANCE, ColorMode.LIGHT);
        stage[0].setScene(scene);
        stage[0].show();
        effects.answered(false);
        assertNull(host.lookup("#answerConfetti"));
        effects.answered(true);
        var paper = host.lookup("#answerConfetti");
        assertNotNull(paper);
        assertTrue(paper.isMouseTransparent());
        assertFalse(paper.isFocusTraversable());
        effects.clear();
        assertNull(paper.getParent());
        profile.setConfettiEnabled(false);
        effects.answered(true);
        assertNull(host.lookup("#answerConfetti"));
        profile.setConfettiEnabled(true);
        effects.answered(true);
        var restarted = (Confetti) host.lookup("#answerConfetti");
        assertSame(paper, restarted);
        assertTrue(restarted.getChildren().getFirst().getBoundsInLocal().getWidth() > 0);
        restarted.parentProperty().addListener((o, a, b) -> {
          if (b == null) expired.countDown();
        });
        stage[0].setOnHidden(e -> effects.close());
      });
      assertTrue(expired.await(5, TimeUnit.SECONDS), "Finished animation left its canvas attached");
    } finally {
      onFx(() -> { if (stage[0] != null) stage[0].close(); });
    }
  }

  private static void onFx(Runnable runnable) throws Exception {
    var task = new FutureTask<Void>(runnable, null);
    Platform.runLater(task);
    task.get(10, TimeUnit.SECONDS);
  }
}
