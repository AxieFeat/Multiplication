package xyz.ax1e.multiplication.app;

import static org.junit.jupiter.api.Assertions.*;

import desk.ui.all.DeskKit;
import desk.ui.theme.ColorMode;
import desk.ui.theme.kids.KidsTheme;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import xyz.ax1e.multiplication.core.PlayerProfile;

class AnswerEffectsTest {
  @Test
  void bothCuesAreQuietShortDistinctAndFadeToSilence() {
    byte[] correct = AnswerSounds.samples(true);
    byte[] retry = AnswerSounds.samples(false);
    assertFalse(Arrays.equals(correct, retry));
    for (var pcm : new byte[][] {correct, retry}) {
      assertTrue(pcm.length > 22_050 * .25 && pcm.length < 22_050);
      int peak = 0;
      for (int i = 0; i < pcm.length; i += 2) {
        int value = (short) ((pcm[i] & 255) | (pcm[i + 1] << 8));
        peak = Math.max(peak, Math.abs(value));
        if (i == 0 || i == pcm.length - 2) assertEquals(0, value);
      }
      assertTrue(peak > 1000 && peak <= 3600);
    }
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
  void bothFountainsStayOutsideTheCardWhenResized() throws Exception {
    ensureJavaFx();
    onFx(() -> {
      var card = new Region();
      card.setId("quizCard");
      card.setMaxSize(672, 510);
      var host = new StackPane(card);
      var burst = new Confetti(host);
      host.getChildren().add(burst.canvas);
      var params = new SnapshotParameters();
      params.setFill(Color.TRANSPARENT);
      for (int width : new int[] {1080, 720}) {
        host.resize(width, 620);
        host.layout();
        burst.interpolate(.32);
        var image = burst.canvas.snapshot(params, null);
        assertEquals(width, image.getWidth());
        int left = 0, right = 0;
        var reader = image.getPixelReader();
        for (int y = 0; y < image.getHeight(); y++) {
          for (int x = 0; x < width; x++) {
            if (reader.getArgb(x, y) >>> 24 == 0) continue;
            if (x < card.getLayoutX()) left++;
            else if (x >= card.getLayoutX() + card.getWidth()) right++;
            else fail("Confetti covering the card at " + x + ", " + y);
          }
        }
        assertTrue(left > 0 && right > 0, "Both fountains should be visible");
      }
    });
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
        host.lookup("#answerConfetti").parentProperty().addListener((o, a, b) -> {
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
