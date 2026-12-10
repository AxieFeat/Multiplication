package xyz.ax1e.multiplication.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Difficulty presets tailored for elementary school progression (ages 8–11). */
public enum Difficulty {
  EASY(
      "Лёгкий",
      "Таблица 2–5",
      "Отличный старт: множители от 2 до 5, всегда 4 карточки выбора и спокойный ввод",
      2,
      5,
      4,
      4,
      0.70,
      10),
  MEDIUM(
      "Средний",
      "Таблица 2–9",
      "Вся школьная таблица умножения: 4 или 6 карточек выбора (50/50) и тренировка памяти",
      2,
      9,
      4,
      6,
      0.55,
      15),
  HARD(
      "Чемпион",
      "Таблица 3–12",
      "Повышенный вызов: числа до 12, 6 или 8 карточек выбора (50/50) и больше ручного ввода",
      3,
      12,
      6,
      8,
      0.45,
      22);

  public final String title;
  public final String rangeLabel;
  public final String description;
  public final int minFactor;
  public final int maxFactor;
  public final int minChoiceCount;
  public final int maxChoiceCount;
  public final double multipleChoiceRatio;
  public final int baseXpPerCorrect;

  Difficulty(
      String title,
      String rangeLabel,
      String description,
      int minFactor,
      int maxFactor,
      int minChoiceCount,
      int maxChoiceCount,
      double multipleChoiceRatio,
      int baseXpPerCorrect) {
    this.title = title;
    this.rangeLabel = rangeLabel;
    this.description = description;
    this.minFactor = minFactor;
    this.maxFactor = maxFactor;
    this.minChoiceCount = minChoiceCount;
    this.maxChoiceCount = maxChoiceCount;
    this.multipleChoiceRatio = multipleChoiceRatio;
    this.baseXpPerCorrect = baseXpPerCorrect;
  }

  /** Human-readable summary of choice card counts for UI hints. */
  public String choicesSummary() {
    return minChoiceCount == maxChoiceCount
        ? minChoiceCount + " карточки"
        : minChoiceCount + " или " + maxChoiceCount + " карточек (50/50)";
  }

  /** Picks a single choice count with 50/50 probability between min and max. */
  public int pickChoiceCount(Random rnd) {
    if (minChoiceCount == maxChoiceCount) return minChoiceCount;
    return rnd.nextBoolean() ? minChoiceCount : maxChoiceCount;
  }

  /**
   * Builds a shuffled 50/50 distribution of choice counts for {@code count} multiple-choice
   * questions so every question has an exact 50% chance of {@link #minChoiceCount} vs
   * {@link #maxChoiceCount} without streaks in short rounds.
   */
  public List<Integer> generateChoiceCounts(int count, Random rnd) {
    if (count <= 0) return List.of();
    var list = new ArrayList<Integer>(count);
    if (minChoiceCount == maxChoiceCount) {
      for (int i = 0; i < count; i++) list.add(minChoiceCount);
      return list;
    }
    int minQuota = count / 2;
    int maxQuota = count / 2;
    if (count % 2 != 0) {
      if (rnd.nextBoolean()) minQuota++;
      else maxQuota++;
    }
    for (int i = 0; i < minQuota; i++) list.add(minChoiceCount);
    for (int i = 0; i < maxQuota; i++) list.add(maxChoiceCount);
    Collections.shuffle(list, rnd);
    return list;
  }

  public List<Integer> defaultFactors() {
    var list = new ArrayList<Integer>();
    for (int f = minFactor; f <= maxFactor; f++) {
      list.add(f);
    }
    return List.copyOf(list);
  }
}
