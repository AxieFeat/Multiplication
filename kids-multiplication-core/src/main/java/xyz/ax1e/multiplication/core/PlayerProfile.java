package xyz.ax1e.multiplication.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Persistent student progression profile storing XP, Hero Rank, best streak, unlocked achievements,
 * and per-cell 2..10 × 2..10 multiplication mastery scores.
 */
public final class PlayerProfile {
  public enum Rank {
    SEEKER(1, "Искатель чисел", 0),
    PILOT(2, "Пилот таблиц", 150),
    MASTER(3, "Мастер счёта", 400),
    KNIGHT(4, "Рыцарь Пифагора", 800),
    LEGEND(5, "Легенда умножения", 1400);

    public final int level;
    public final String title;
    public final int minXp;

    Rank(int level, String title, int minXp) {
      this.level = level;
      this.title = title;
      this.minXp = minXp;
    }

    public static Rank forXp(int xp) {
      Rank current = SEEKER;
      for (Rank r : values()) {
        if (xp >= r.minXp) current = r;
      }
      return current;
    }

    public Rank next() {
      int idx = ordinal() + 1;
      return idx < values().length ? values()[idx] : null;
    }
  }

  public enum Achievement {
    FIRST_MISSION("first_mission", "Первый старт", "Пройди свою первую тренировку до конца"),
    SNIPER_100("sniper_100", "Снайпер 100%", "Реши тренировку из 10+ примеров без единой ошибки"),
    HOT_STREAK_5("streak_5", "Огненная серия", "Набери серию из 5 верных ответов подряд"),
    LIGHTNING_FAST("lightning", "Молния", "Дай 3 сверхбыстрых ответа (быстрее 3.5 сек) за раунд"),
    BOSS_SLAYER("boss_slayer", "Укротитель Босса", "Одержи победу в режиме «Охота на Босса»"),
    TABLE_SCHOLAR("scholar", "Знаток Пифагора", "Освой минимум 25 ячеек таблицы умножения 2–10");

    public final String id;
    public final String title;
    public final String description;

    Achievement(String id, String title, String description) {
      this.id = id;
      this.title = title;
      this.description = description;
    }
  }

  private final Path storagePath;
  private boolean interfaceSoundsEnabled = true;
  private boolean answerSoundsEnabled = true;
  private boolean confettiEnabled = true;
  private int totalXp;
  private int bestStreak;
  private int completedSessions;
  private int totalSolvedCorrect;
  private final Set<Achievement> unlocked = EnumSet.noneOf(Achievement.class);
  // Mastery 0.0 .. 1.0 for 2..10 x 2..10
  private final double[][] mastery = new double[9][9];

  public PlayerProfile(Path storagePath) {
    this.storagePath = storagePath;
  }

  public static PlayerProfile loadDefault() {
    Path path =
        Path.of(System.getProperty("user.home", "."), ".kids-multiplication", "profile.properties");
    var profile = new PlayerProfile(path);
    profile.load();
    return profile;
  }

  /** Applies completed quiz results, updates mastery & achievements, and returns newly unlocked badges. */
  public List<Achievement> recordSession(MultiplicationQuiz quiz) {
    completedSessions++;
    totalXp += quiz.totalXpEarned();
    bestStreak = Math.max(bestStreak, quiz.bestStreak());
    totalSolvedCorrect += (int) quiz.correctCount();

    for (var ans : quiz.answers()) {
      int a = ans.question().left();
      int b = ans.question().right();
      updateCellMastery(a, b, ans.correct());
      updateCellMastery(b, a, ans.correct());
    }

    var newlyUnlocked = new ArrayList<Achievement>();
    unlockIf(newlyUnlocked, Achievement.FIRST_MISSION, completedSessions >= 1);
    unlockIf(
        newlyUnlocked,
        Achievement.SNIPER_100,
        quiz.totalQuestions() >= 10 && quiz.wrongCount() == 0);
    unlockIf(newlyUnlocked, Achievement.HOT_STREAK_5, quiz.bestStreak() >= 5);
    unlockIf(newlyUnlocked, Achievement.LIGHTNING_FAST, quiz.speedBonusCount() >= 3);
    unlockIf(
        newlyUnlocked,
        Achievement.BOSS_SLAYER,
        quiz.mode() == TrainingMode.BOSS && (quiz.isBossDefeated() || quiz.accuracyPercent() >= 80.0));
    unlockIf(newlyUnlocked, Achievement.TABLE_SCHOLAR, masteredCellsCount() >= 25);

    save();
    return List.copyOf(newlyUnlocked);
  }

  private void updateCellMastery(int a, int b, boolean correct) {
    if (a < 2 || a > 10 || b < 2 || b > 10) return;
    int r = a - 2;
    int c = b - 2;
    double prev = mastery[r][c];
    mastery[r][c] =
        correct
            ? Math.min(1.0, prev == 0.0 ? 0.82 : prev + 0.22)
            : Math.max(0.20, prev * 0.45);
  }

  private void unlockIf(List<Achievement> newlyUnlocked, Achievement ach, boolean condition) {
    if (condition && unlocked.add(ach)) {
      newlyUnlocked.add(ach);
    }
  }

  public boolean interfaceSoundsEnabled() {
    return interfaceSoundsEnabled;
  }

  public void setInterfaceSoundsEnabled(boolean enabled) {
    interfaceSoundsEnabled = enabled;
    save();
  }

  public boolean answerSoundsEnabled() {
    return answerSoundsEnabled;
  }

  public void setAnswerSoundsEnabled(boolean enabled) {
    answerSoundsEnabled = enabled;
    save();
  }

  public boolean confettiEnabled() {
    return confettiEnabled;
  }

  public void setConfettiEnabled(boolean enabled) {
    confettiEnabled = enabled;
    save();
  }

  public int totalXp() {
    return totalXp;
  }

  public Rank rank() {
    return Rank.forXp(totalXp);
  }

  public double progressToNextRank() {
    Rank cur = rank();
    Rank next = cur.next();
    if (next == null) return 1.0;
    return Math.clamp((double) (totalXp - cur.minXp) / (next.minXp - cur.minXp), 0.0, 1.0);
  }

  public int xpToNextRank() {
    Rank next = rank().next();
    return next == null ? 0 : Math.max(0, next.minXp - totalXp);
  }

  public int bestStreak() {
    return bestStreak;
  }

  public int completedSessions() {
    return completedSessions;
  }

  public int totalSolvedCorrect() {
    return totalSolvedCorrect;
  }

  public Set<Achievement> unlockedAchievements() {
    return Collections.unmodifiableSet(unlocked);
  }

  public double cellMastery(int factorA, int factorB) {
    if (factorA < 2 || factorA > 10 || factorB < 2 || factorB > 10) return 0.0;
    return mastery[factorA - 2][factorB - 2];
  }

  public int masteredCellsCount() {
    int count = 0;
    for (int r = 0; r < 9; r++) {
      for (int c = 0; c < 9; c++) {
        if (mastery[r][c] >= 0.80) count++;
      }
    }
    return count;
  }

  public Set<String> weakCanonicalPairs() {
    var weak = new HashSet<String>();
    for (int r = 0; r < 9; r++) {
      for (int c = 0; c < 9; c++) {
        double m = mastery[r][c];
        if (m > 0.0 && m < 0.60) {
          weak.add(MultiplicationQuiz.canonicalKey(r + 2, c + 2));
        }
      }
    }
    return weak;
  }

  public void resetProgress() {
    totalXp = 0;
    bestStreak = 0;
    completedSessions = 0;
    totalSolvedCorrect = 0;
    unlocked.clear();
    for (int r = 0; r < 9; r++) Arrays.fill(mastery[r], 0.0);
    save();
  }

  public void load() {
    if (storagePath == null || !Files.isRegularFile(storagePath)) return;
    var props = new Properties();
    try (InputStream in = Files.newInputStream(storagePath)) {
      props.load(in);
      answerSoundsEnabled = Boolean.parseBoolean(props.getProperty("answerSounds", "true"));
      interfaceSoundsEnabled = Boolean.parseBoolean(
          props.getProperty("interfaceSounds", Boolean.toString(answerSoundsEnabled)));
      confettiEnabled = Boolean.parseBoolean(props.getProperty("confetti", "true"));
      totalXp = parseInt(props.getProperty("xp"), 0);
      bestStreak = parseInt(props.getProperty("bestStreak"), 0);
      completedSessions = parseInt(props.getProperty("sessions"), 0);
      totalSolvedCorrect = parseInt(props.getProperty("totalCorrect"), 0);
      String achRaw = props.getProperty("achievements", "");
      for (String token : achRaw.split(",")) {
        for (Achievement a : Achievement.values()) {
          if (a.id.equals(token.strip())) unlocked.add(a);
        }
      }
      for (int r = 0; r < 9; r++) {
        for (int c = 0; c < 9; c++) {
          String val = props.getProperty("m." + (r + 2) + "." + (c + 2));
          if (val != null) {
            try {
              mastery[r][c] = Math.clamp(Double.parseDouble(val), 0.0, 1.0);
            } catch (NumberFormatException ignored) {
            }
          }
        }
      }
    } catch (IOException ignored) {
    }
  }

  public void save() {
    if (storagePath == null) return;
    var props = new Properties();
    props.setProperty("interfaceSounds", Boolean.toString(interfaceSoundsEnabled));
    props.setProperty("answerSounds", Boolean.toString(answerSoundsEnabled));
    props.setProperty("confetti", Boolean.toString(confettiEnabled));
    props.setProperty("xp", Integer.toString(totalXp));
    props.setProperty("bestStreak", Integer.toString(bestStreak));
    props.setProperty("sessions", Integer.toString(completedSessions));
    props.setProperty("totalCorrect", Integer.toString(totalSolvedCorrect));
    props.setProperty(
        "achievements",
        String.join(",", unlocked.stream().map(a -> a.id).toList()));
    for (int r = 0; r < 9; r++) {
      for (int c = 0; c < 9; c++) {
        if (mastery[r][c] > 0.0) {
          props.setProperty(
              "m." + (r + 2) + "." + (c + 2),
              String.format(Locale.ROOT, "%.2f", mastery[r][c]));
        }
      }
    }
    try {
      Path parent = storagePath.getParent();
      if (parent != null) Files.createDirectories(parent);
      try (OutputStream out = Files.newOutputStream(storagePath)) {
        props.store(out, "KidsMultiplication Progress");
      }
    } catch (IOException ignored) {
    }
  }

  private static int parseInt(String s, int fallback) {
    try {
      return s == null ? fallback : Integer.parseInt(s.strip());
    } catch (NumberFormatException e) {
      return fallback;
    }
  }
}
