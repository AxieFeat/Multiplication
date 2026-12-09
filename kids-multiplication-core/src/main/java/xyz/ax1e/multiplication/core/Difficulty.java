package xyz.ax1e.multiplication.core;

import java.util.ArrayList;
import java.util.List;

/** Difficulty presets tailored for elementary school progression (ages 8–11). */
public enum Difficulty {
  EASY(
      "Лёгкий",
      "Таблица 2–5",
      "Отличный старт: множители от 2 до 5, 4 карточки выбора и спокойный ввод",
      2,
      5,
      4,
      0.70,
      10),
  MEDIUM(
      "Средний",
      "Таблица 2–9",
      "Вся школьная таблица умножения: 4 варианта ответа и тренировка памяти",
      2,
      9,
      4,
      0.55,
      15),
  HARD(
      "Чемпион",
      "Таблица 3–12",
      "Повышенный вызов: числа до 12, 6 вариантов ответа и больше ручного ввода",
      3,
      12,
      6,
      0.45,
      22);

  public final String title;
  public final String rangeLabel;
  public final String description;
  public final int minFactor;
  public final int maxFactor;
  public final int choiceCount;
  public final double multipleChoiceRatio;
  public final int baseXpPerCorrect;

  Difficulty(
      String title,
      String rangeLabel,
      String description,
      int minFactor,
      int maxFactor,
      int choiceCount,
      double multipleChoiceRatio,
      int baseXpPerCorrect) {
    this.title = title;
    this.rangeLabel = rangeLabel;
    this.description = description;
    this.minFactor = minFactor;
    this.maxFactor = maxFactor;
    this.choiceCount = choiceCount;
    this.multipleChoiceRatio = multipleChoiceRatio;
    this.baseXpPerCorrect = baseXpPerCorrect;
  }

  public List<Integer> defaultFactors() {
    var list = new ArrayList<Integer>();
    for (int f = minFactor; f <= maxFactor; f++) {
      list.add(f);
    }
    return List.copyOf(list);
  }
}
