package xyz.ax1e.multiplication.core;

/** Engaging mission formats keeping sequential question discipline while adding game variety. */
public enum TrainingMode {
  CLASSIC(
      "Тренировка",
      "Спокойный темп: карточки выбора, ввод ответа и умные подсказки тренера"),
  BLITZ(
      "Турбо-блиц",
      "Бонус «Молния» за быстрые ответы быстрее 3.5 сек и двойные очки серии"),
  BOSS(
      "Охота на Босса",
      "Самые коварные примеры таблицы! Каждый верный ответ отнимает здоровье у Босса");

  public final String title;
  public final String description;

  TrainingMode(String title, String description) {
    this.title = title;
    this.description = description;
  }
}
