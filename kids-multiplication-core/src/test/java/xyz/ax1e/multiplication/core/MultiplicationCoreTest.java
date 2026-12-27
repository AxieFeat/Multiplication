package xyz.ax1e.multiplication.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MultiplicationCoreTest {

  @Test
  void sensoryPreferencesSurviveReloadAndProgressReset(@TempDir Path temp) {
    var path = temp.resolve("profile.properties");
    var profile = new PlayerProfile(path);
    assertTrue(profile.answerSoundsEnabled());
    assertTrue(profile.interfaceSoundsEnabled());
    assertTrue(profile.confettiEnabled());
    profile.setAnswerSoundsEnabled(false);
    profile.setInterfaceSoundsEnabled(false);
    profile.setConfettiEnabled(false);
    profile.resetProgress();
    var restored = new PlayerProfile(path);
    restored.load();
    assertFalse(restored.answerSoundsEnabled());
    assertFalse(restored.interfaceSoundsEnabled());
    assertFalse(restored.confettiEnabled());
  }

  @Test
  void quizGeneratesDistinctPlausibleOptionsAndBothQuestionTypes() {
    // 1. EASY: always 4 options
    var easyQuiz =
        MultiplicationQuiz.create(
            Difficulty.EASY, TrainingMode.CLASSIC, List.of(2, 3, 4, 5), 10, Set.of());
    while (!easyQuiz.isFinished()) {
      var q = easyQuiz.currentQuestion();
      if (q.type() == MultiplicationQuiz.QuestionType.MULTIPLE_CHOICE) {
        assertEquals(4, q.options().size(), "EASY must always present 4 options");
        assertEquals(4, Set.copyOf(q.options()).size(), "Choices must be unique");
        assertTrue(q.options().contains(q.correctAnswer()));
      }
      easyQuiz.submitAnswer(q.correctAnswer(), 2_000L);
    }

    // 2. MEDIUM: 50/50 mix of 4 and 6 options
    var quiz =
        MultiplicationQuiz.create(
            Difficulty.MEDIUM, TrainingMode.CLASSIC, List.of(6, 7, 8), 10, Set.of());
    assertEquals(10, quiz.totalQuestions());

    boolean sawChoice4 = false;
    boolean sawChoice6 = false;
    boolean sawInput = false;
    while (!quiz.isFinished()) {
      var q = quiz.currentQuestion();
      assertEquals(q.left() * q.right(), q.correctAnswer());
      if (q.type() == MultiplicationQuiz.QuestionType.MULTIPLE_CHOICE) {
        int n = q.options().size();
        assertTrue(n == 4 || n == 6, "MEDIUM must present 4 or 6 options, got " + n);
        if (n == 4) sawChoice4 = true;
        if (n == 6) sawChoice6 = true;
        assertEquals(n, Set.copyOf(q.options()).size(), "Choices must be unique");
        assertTrue(q.options().contains(q.correctAnswer()));
      } else {
        sawInput = true;
      }
      quiz.submitAnswer(q.correctAnswer(), 2_200L);
    }
    assertTrue(sawChoice4, "MEDIUM 50/50 must include 4-option questions");
    assertTrue(sawChoice6, "MEDIUM 50/50 must include 6-option questions");
    assertTrue(sawInput);
    assertEquals(10, quiz.correctCount());
    assertEquals(0, quiz.wrongCount());
    assertEquals(10, quiz.bestStreak());
    assertTrue(quiz.totalXpEarned() > 150);

    // 3. HARD: 50/50 mix of 6 and 8 options
    var hardQuiz =
        MultiplicationQuiz.create(
            Difficulty.HARD, TrainingMode.CLASSIC, List.of(7, 8, 9, 12), 12, Set.of());
    boolean sawHard6 = false;
    boolean sawHard8 = false;
    while (!hardQuiz.isFinished()) {
      var q = hardQuiz.currentQuestion();
      if (q.type() == MultiplicationQuiz.QuestionType.MULTIPLE_CHOICE) {
        int n = q.options().size();
        assertTrue(n == 6 || n == 8, "HARD must present 6 or 8 options, got " + n);
        if (n == 6) sawHard6 = true;
        if (n == 8) sawHard8 = true;
        assertEquals(n, Set.copyOf(q.options()).size(), "Choices must be unique");
        assertTrue(q.options().contains(q.correctAnswer()));
      }
      hardQuiz.submitAnswer(q.correctAnswer(), 2_100L);
    }
    assertTrue(sawHard6, "HARD 50/50 must include 6-option questions");
    assertTrue(sawHard8, "HARD 50/50 must include 8-option questions");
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
