package xyz.ax1e.multiplication.core;

/**
 * Kid-friendly pedagogical assistant providing memorable rhymes, mental-math decomposition tricks,
 * and dynamic streak praise for 10-year-old students.
 */
public final class MathCoach {
  private MathCoach() {}

  /** Generates a short, memorable mental-math tip or school rhyme for {@code left × right}. */
  public static String explainTrick(int left, int right) {
    int min = Math.min(left, right);
    int max = Math.max(left, right);
    int product = left * right;

    // Classic Russian school rhymes & famous mnemonics
    if (min == 7 && max == 8) {
      return "Супер-секрет цифр по порядку: 5, 6, 7, 8 → 56 = 7 × 8!";
    }
    if (min == 6 && max == 6) {
      return "Легко запомнить в рифму: «Шесть на шесть — тридцать шесть (36)!»";
    }
    if (min == 6 && max == 8) {
      return "Легко запомнить в рифму: «Шесть на восемь — сорок восемь (48)!»";
    }
    if (min == 4 && max == 6) {
      return "Легко запомнить в рифму: «Шесть на четыре — двадцать четыре (24)!»";
    }
    if (min == 8 && max == 8) {
      return "Квадрат восьмёрки в рифму: «Восемью восемь — шестьдесят четыре (64)!»";
    }
    if (min == 7 && max == 7) {
      return "Квадрат семёрки: 7 × 7 = 49 (на 1 меньше полтинника)!";
    }
    if (min == 5 && max == 5) {
      return "Рифма отличника: «Пятью пять — двадцать пять (25)!»";
    }

    // Rule of 9 (for 2..10)
    if ((left == 9 || right == 9) && min >= 2 && max <= 10) {
      int other = (left == 9) ? right : left;
      if (other == 9) {
        return "Секрет девятки: десятки на 1 меньше 9 (8), а 8 + 1 = 9 → 81!";
      }
      int tens = other - 1;
      int ones = 9 - tens;
      return "Секрет девятки: десятки на 1 меньше числа "
          + other
          + " (это "
          + tens
          + "), а сумма цифр равна 9 ("
          + tens
          + " + "
          + ones
          + ") → "
          + product
          + "!";
    }

    // Rule of 5
    if (left == 5 || right == 5) {
      int other = (left == 5) ? right : left;
      return "Трюк пятёрки: умножь "
          + other
          + " на 10 (= "
          + (other * 10)
          + ") и возьми половину → "
          + product
          + "!";
    }

    // Rule of 10
    if (left == 10 || right == 10) {
      int other = (left == 10) ? right : left;
      return "При умножении на 10 просто допиши ноль справа к числу " + other + " → " + product + "!";
    }

    // Rule of 11 (2..9)
    if ((left == 11 || right == 11) && min <= 9) {
      return "Зеркало 11: просто повтори цифру " + min + " два раза → " + product + "!";
    }

    // Rule of 4 (double twice)
    if (min == 4) {
      int half = max * 2;
      return "Умножить на 4 — это удвоить дважды: "
          + max
          + " + "
          + max
          + " = "
          + half
          + ", и ещё раз удвоить → "
          + product
          + "!";
    }

    // Neighbor step decomposition
    int stepBase = max * (min - 1);
    return "Удобно по шагам: "
        + max
        + " × "
        + (min - 1)
        + " = "
        + stepBase
        + ", плюс ещё "
        + max
        + " → "
        + product
        + "!";
  }

  public static String praiseTitle(int streak, boolean speedBonus) {
    if (streak >= 7) return "Легендарно! Серия " + streak + " подряд!";
    if (streak >= 5) return "Космос! " + streak + " верных подряд!";
    if (streak >= 3) return "Огненная серия ×" + streak + "!";
    if (speedBonus) return "Молниеносно и точно!";
    return "Верно! Молодец!";
  }

  /** Calculates 0..3 stars earned for a completed mission. */
  public static int starsForAccuracy(double accuracyPercent, boolean zeroMistakes) {
    if (zeroMistakes || accuracyPercent >= 92.0) return 3;
    if (accuracyPercent >= 70.0) return 2;
    if (accuracyPercent >= 40.0) return 1;
    return 0;
  }
}
