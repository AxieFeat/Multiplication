package xyz.ax1e.multiplication.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MultiplicationCoreTest {

  @Test
  void quizGeneratesDistinctPlausibleOptionsAndBothQuestionTypes() {
    var quiz =
        MultiplicationQuiz.create(
            Difficulty.MEDIUM, TrainingMode.CLASSIC, List.of(6, 7, 8), 10, Set.of());
    assertEquals(10, quiz.totalQuestions());

    boolean sawChoice = false;
    boolean sawInput = false;
    while (!quiz.isFinished()) {
      var q = quiz.currentQuestion();
      assertEquals(q.left() * q.right(), q.correctAnswer());
      if (q.type() == MultiplicationQuiz.QuestionType.MULTIPLE_CHOICE) {
        sawChoice = true;
        assertEquals(4, q.options().size());
        assertEquals(4, Set.copyOf(q.options()).size(), "Choices must be unique");
        assertTrue(q.options().contains(q.correctAnswer()));
      } else {
        sawInput = true;
      }
      quiz.submitAnswer(q.correctAnswer(), 2_200L);
    }
    assertTrue(sawChoice);
    assertTrue(sawInput);
    assertEquals(10, quiz.correctCount());
    assertEquals(0, quiz.wrongCount());
    assertEquals(10, quiz.bestStreak());
    assertTrue(quiz.totalXpEarned() > 150);
  }

  @Test
  void bossModeTracksBossHealthAndMistakeRetryPreservesMissedQuestions() {
    var quiz =
        MultiplicationQuiz.create(
            Difficulty.HARD, TrainingMode.BOSS, List.of(7, 8, 9), 5, Set.of("7x8"));
    int initialHp = quiz.bossCurrentHp();
    assertTrue(initialHp > 0);

    var first = quiz.currentQuestion();
    var wrongRec = quiz.submitAnswer(first.correctAnswer() + 3, 4_000L);
    assertFalse(wrongRec.correct());
    assertEquals(initialHp, quiz.bossCurrentHp(), "Wrong answer must not damage boss");

    while (!quiz.isFinished()) {
      var q = quiz.currentQuestion();
      quiz.submitAnswer(q.correctAnswer(), 2_000L);
    }
    assertTrue(quiz.bossCurrentHp() < initialHp);
    assertEquals(1, quiz.mistakes().size());

    var retry =
        MultiplicationQuiz.fromMistakes(Difficulty.HARD, TrainingMode.CLASSIC, quiz.mistakes());
    assertEquals(1, retry.totalQuestions());
    assertEquals(first.correctAnswer(), retry.currentQuestion().correctAnswer());
  }

  @Test
  void mathCoachProducesMemorableTricksAndStarRatings() {
    assertTrue(MathCoach.explainTrick(7, 8).contains("56"));
    assertTrue(MathCoach.explainTrick(9, 7).contains("9"));
    assertTrue(MathCoach.explainTrick(5, 6).contains("10"));
    assertEquals(3, MathCoach.starsForAccuracy(100.0, true));
    assertEquals(2, MathCoach.starsForAccuracy(75.0, false));
    assertEquals(1, MathCoach.starsForAccuracy(50.0, false));
  }

  @Test
  void playerProfilePersistsXpMasteryAndUnlocksAchievements(@TempDir Path tempDir) {
    Path file = tempDir.resolve("profile.properties");
    var profile = new PlayerProfile(file);

    var quiz =
        MultiplicationQuiz.create(
            Difficulty.MEDIUM, TrainingMode.BOSS, List.of(6, 7, 8), 10, Set.of());
    while (!quiz.isFinished()) {
      var q = quiz.currentQuestion();
      quiz.submitAnswer(q.correctAnswer(), 1_800L);
    }

    var unlocked = profile.recordSession(quiz);
    assertTrue(unlocked.contains(PlayerProfile.Achievement.FIRST_MISSION));
    assertTrue(unlocked.contains(PlayerProfile.Achievement.SNIPER_100));
    assertTrue(unlocked.contains(PlayerProfile.Achievement.HOT_STREAK_5));
    assertTrue(unlocked.contains(PlayerProfile.Achievement.LIGHTNING_FAST));
    assertTrue(unlocked.contains(PlayerProfile.Achievement.BOSS_SLAYER));
    assertTrue(profile.totalXp() > 0);
    assertTrue(profile.masteredCellsCount() > 0);

    // Reload from disk and verify round-trip persistence
    var reloaded = new PlayerProfile(file);
    reloaded.load();
    assertEquals(profile.totalXp(), reloaded.totalXp());
    assertEquals(profile.bestStreak(), reloaded.bestStreak());
    assertEquals(profile.unlockedAchievements(), reloaded.unlockedAchievements());
    assertEquals(profile.masteredCellsCount(), reloaded.masteredCellsCount());
  }
}
