package xyz.ax1e.multiplication.app;

import desk.ui.theme.DeskTheme;

enum Design {
  CANDY("Candy", "Конфетная лавка", "candy.css", CandyPages.THEME, "Открыть лавку", "Выйти из лавки?"),
  JUNGLE("Jungle", "Полевой атлас", "expedition.css", JunglePages.THEME, "Отправиться в поход", "Завершить поход?"),
  OCEAN("Ocean", "Батискаф", "ocean.css", OceanPages.THEME, "Начать погружение", "Завершить погружение?");

  final String label, title, css, start, exit;
  final DeskTheme theme;

  Design(String label, String title, String css, DeskTheme theme, String start, String exit) {
    this.label = label;
    this.title = title;
    this.css = css;
    this.theme = theme;
    this.start = start;
    this.exit = exit;
  }
}
