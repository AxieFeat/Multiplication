package xyz.ax1e.multiplication.core;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Self-contained multiplication quiz generator and sequential session state supporting custom
 * factor subsets, Boss battles, speed-bonus tracking, and focused mistake-retry sessions.
 */
public final class MultiplicationQuiz {
  public static final long SPEED_BONUS_THRESHOLD_MS = 3_500L;
  private static final Set<String> TRICKY_CANONICAL_PAIRS =
      Set.of(
          "6x7", "6x8", "6x9", "7x7", "7x8", "7x9", "8x8", "8x9", "4x7", "4x8", "6x6", "7x12",
          "8x12", "9x12", "11x12", "12x12");

  public enum QuestionType {
    MULTIPLE_CHOICE("Выбор карточки"),
    TEXT_INPUT("Ввод числа");

    public final String label;

    QuestionType(String label) {
      this.label = label;
    }
  }

  public record Question(
      int number,
      int left,
      int right,
      int correctAnswer,
      QuestionType type,
      List<Integer> options) {
    public String expression() {
      return left + " × " + right;
    }

    public String prompt() {
      return expression() + " = ?";
    }

    public String solved() {
      return expression() + " = " + correctAnswer;
    }

    public String formatLabel() {
      return type == QuestionType.MULTIPLE_CHOICE
          ? "Выбор из " + options.size()
          : type.label;
    }
  }

  public record AnswerRecord(
      Question question,
      int userAnswer,
      boolean correct,
      long durationMillis,
      int xpEarned,
      boolean speedBonus,
      int streakAfter) {}

  private final Difficulty difficulty;
  private final TrainingMode mode;
  private final List<Question> questions;
  private final List<AnswerRecord> answers = new ArrayList<>();
  private int currentStreak;
  private int bestStreak;
  private int totalXpEarned;
  private int bossMaxHp;
  private int bossCurrentHp;

  private MultiplicationQuiz(
      Difficulty difficulty, TrainingMode mode, List<Question> questions) {
    this.difficulty = Objects.requireNonNull(difficulty);
    this.mode = Objects.requireNonNull(mode);
    this.questions = List.copyOf(questions);
    this.bossMaxHp = questions.size() * 100;
    this.bossCurrentHp = this.bossMaxHp;
  }

  public static MultiplicationQuiz create(Difficulty difficulty, int questionCount) {
    return create(difficulty, TrainingMode.CLASSIC, difficulty.defaultFactors(), questionCount, Set.of());
  }

  public static MultiplicationQuiz create(
      Difficulty difficulty,
      TrainingMode mode,
      Collection<Integer> activeFactors,
      int questionCount,
      Set<String> weakCanonicalPairs) {
    int count = Math.max(1, questionCount);
    var rnd = ThreadLocalRandom.current();

    List<Integer> primaryFactors =
        (activeFactors == null || activeFactors.isEmpty())
            ? difficulty.defaultFactors()
            : activeFactors.stream().sorted().distinct().toList();

    var pairs = new ArrayList<int[]>();
    for (int a : primaryFactors) {
      for (int b = difficulty.minFactor; b <= difficulty.maxFactor; b++) {
        pairs.add(new int[] {rnd.nextBoolean() ? a : b, 0});
        // Preserve exact factor pair (a, b) with random left/right order
        int[] last = pairs.getLast();
        if (last[0] == a) last[1] = b;
        else last[1] = a;
      }
    }

    // In BOSS mode, prioritize tricky pairs & previously weak pairs at the front of the deck
    Collections.shuffle(pairs, rnd);
    if (mode == TrainingMode.BOSS) {
      pairs.sort(
          Comparator.comparingInt(
              p -> {
                String key = canonicalKey(p[0], p[1]);
                if (weakCanonicalPairs != null && weakCanonicalPairs.contains(key)) return 0;
                if (TRICKY_CANONICAL_PAIRS.contains(key)) return 1;
                if (p[0] >= 6 && p[1] >= 6) return 2;
                return 3;
              }));
    }

    // Guarantee both question types appear whenever count >= 2
    var types = new ArrayList<QuestionType>(count);
    if (count == 1) {
      types.add(QuestionType.MULTIPLE_CHOICE);
    } else {
      double ratio = mode == TrainingMode.BOSS ? 0.45 : difficulty.multipleChoiceRatio;
      int mcCount = Math.clamp(Math.round((float) (count * ratio)), 1, count - 1);
      for (int i = 0; i < mcCount; i++) types.add(QuestionType.MULTIPLE_CHOICE);
      for (int i = mcCount; i < count; i++) types.add(QuestionType.TEXT_INPUT);
      Collections.shuffle(types, rnd);
    }

    int totalMc = (int) types.stream().filter(t -> t == QuestionType.MULTIPLE_CHOICE).count();
    List<Integer> choiceCounts = difficulty.generateChoiceCounts(totalMc, rnd);
    int mcIndex = 0;

    var generated = new ArrayList<Question>(count);
    Set<String> recentKeys = new HashSet<>();
    int cursor = 0;
    for (int i = 0; i < count; i++) {
      if (cursor >= pairs.size()) {
        Collections.shuffle(pairs, rnd);
        cursor = 0;
        recentKeys.clear();
      }
      int[] pair = pairs.get(cursor++);
      String canonical = canonicalKey(pair[0], pair[1]);
      if (recentKeys.contains(canonical) && cursor < pairs.size()) {
        pair = pairs.get(cursor++);
      }
      recentKeys.add(canonicalKey(pair[0], pair[1]));

      int left = pair[0];
      int right = pair[1];
      int answer = left * right;
      var type = types.get(i);
      var options =
          type == QuestionType.MULTIPLE_CHOICE
              ? buildOptions(left, right, choiceCounts.get(mcIndex++))
              : List.<Integer>of();
      generated.add(new Question(i + 1, left, right, answer, type, options));
    }
    return new MultiplicationQuiz(difficulty, mode, generated);
  }

  /** Builds a focused practice session containing only the questions answered incorrectly. */
  public static MultiplicationQuiz fromMistakes(
      Difficulty difficulty, TrainingMode mode, List<AnswerRecord> mistakes) {
    var rnd = ThreadLocalRandom.current();
    var shuffled = new ArrayList<>(mistakes);
    Collections.shuffle(shuffled, rnd);
    int totalMc = shuffled.size() / 2;
    List<Integer> choiceCounts = difficulty.generateChoiceCounts(totalMc, rnd);
    int mcIndex = 0;
    var generated = new ArrayList<Question>(shuffled.size());
    for (int i = 0; i < shuffled.size(); i++) {
      var q = shuffled.get(i).question();
      var type = i % 2 == 0 ? QuestionType.TEXT_INPUT : QuestionType.MULTIPLE_CHOICE;
      var options =
          type == QuestionType.MULTIPLE_CHOICE
              ? buildOptions(q.left(), q.right(), choiceCounts.get(mcIndex++))
              : List.<Integer>of();
      generated.add(new Question(i + 1, q.left(), q.right(), q.correctAnswer(), type, options));
    }
    return new MultiplicationQuiz(difficulty, mode, generated);
  }

  public static String canonicalKey(int a, int b) {
    return Math.min(a, b) + "x" + Math.max(a, b);
  }

  private static List<Integer> buildOptions(int left, int right, int totalChoices) {
    var rnd = ThreadLocalRandom.current();
    int correct = left * right;
    var candidates = new LinkedHashSet<Integer>();

    int swappedDigits =
        correct >= 12 && (correct % 10) != 0 ? (correct % 10) * 10 + (correct / 10) : -1;
    int[] plausible = {
      left * (right + 1),
      left * (right - 1),
      (left + 1) * right,
      (left - 1) * right,
      (left + 1) * (right - 1),
      (left - 1) * (right + 1),
      (left + 1) * (right + 1),
      (left - 1) * (right - 1),
      swappedDigits,
      correct + 1,
      correct - 1,
      correct + 2,
      correct - 2,
      correct + 10,
      correct - 10,
      correct + left,
      correct - left,
      correct + right,
      correct - right,
      correct + left * 2,
      correct + right * 2
    };
    var pool = new ArrayList<Integer>();
    for (int value : plausible) {
      if (value > 0 && value != correct) pool.add(value);
    }
    Collections.shuffle(pool, rnd);

    candidates.add(correct);
    for (int distractor : pool) {
      if (candidates.size() >= totalChoices) break;
      candidates.add(distractor);
    }
    int fallback = Math.max(2, correct - 5);
    while (candidates.size() < totalChoices) {
      if (fallback != correct && fallback > 0) candidates.add(fallback);
      fallback++;
    }
    var result = new ArrayList<>(candidates);
    Collections.shuffle(result, rnd);
    return List.copyOf(result);
  }

  public Difficulty difficulty() {
    return difficulty;
  }

  public TrainingMode mode() {
    return mode;
  }

  public int totalQuestions() {
    return questions.size();
  }

  public int answeredCount() {
    return answers.size();
  }

  public boolean isFinished() {
    return answers.size() >= questions.size();
  }

  public Question currentQuestion() {
    return questions.get(answers.size());
  }

  public int currentStreak() {
    return currentStreak;
  }

  public int bestStreak() {
    return bestStreak;
  }

  public int totalXpEarned() {
    return totalXpEarned;
  }

  public int bossMaxHp() {
    return bossMaxHp;
  }

  public int bossCurrentHp() {
    return bossCurrentHp;
  }

  public boolean isBossDefeated() {
    return mode == TrainingMode.BOSS && bossCurrentHp <= 0;
  }

  public AnswerRecord submitAnswer(int userAnswer, long durationMillis) {
    if (isFinished()) throw new IllegalStateException("Quiz is already finished.");
    var question = currentQuestion();
    boolean ok = (userAnswer == question.correctAnswer());
    boolean fast = ok && durationMillis > 0 && durationMillis <= SPEED_BONUS_THRESHOLD_MS;

    int earnedXp = 0;
    if (ok) {
      currentStreak++;
      bestStreak = Math.max(bestStreak, currentStreak);
      earnedXp = difficulty.baseXpPerCorrect + Math.min(20, (currentStreak - 1) * 4);
      if (fast) {
        earnedXp += (mode == TrainingMode.BLITZ ? 15 : 8);
      }
      if (mode == TrainingMode.BOSS) {
        int damage = fast ? 125 : 105;
        bossCurrentHp = Math.max(0, bossCurrentHp - damage);
        earnedXp += 6;
      }
    } else {
      currentStreak = 0;
    }

    totalXpEarned += earnedXp;
    var record =
        new AnswerRecord(
            question, userAnswer, ok, durationMillis, earnedXp, fast, currentStreak);
    answers.add(record);
    return record;
  }

  public List<AnswerRecord> answers() {
    return List.copyOf(answers);
  }

  public long correctCount() {
    return answers.stream().filter(AnswerRecord::correct).count();
  }

  public long wrongCount() {
    return answers.stream().filter(a -> !a.correct()).count();
  }

  public long speedBonusCount() {
    return answers.stream().filter(AnswerRecord::speedBonus).count();
  }

  public double accuracyPercent() {
    return questions.isEmpty() ? 0.0 : (correctCount() * 100.0 / questions.size());
  }

  public double averageSeconds() {
    return answers.isEmpty()
        ? 0.0
        : answers.stream().mapToLong(AnswerRecord::durationMillis).average().orElse(0) / 1000.0;
  }

  public List<AnswerRecord> mistakes() {
    return answers.stream().filter(a -> !a.correct()).toList();
  }
}
