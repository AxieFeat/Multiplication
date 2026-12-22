package xyz.ax1e.multiplication.app;

import desk.ui.core.Ui;
import desk.ui.layout.ResponsiveColumns;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import xyz.ax1e.multiplication.core.PlayerProfile;
import xyz.ax1e.multiplication.core.PlayerProfile.Achievement;

/** A two-page sticker book. A filled sticker is always backed by a real earned achievement. */
final class StickerAlbum {
  private StickerAlbum() {}

  static Node cover(PlayerProfile profile, Button play, Button settings, Runnable collection) {
    var eyebrow = Ui.label("МАСТЕРСКАЯ УМНОЖЕНИЯ", "album-kicker");
    var name = Ui.label("Альбом\nнаклеек", "album-cover-title");
    var invite = Ui.muted("Решай примеры и открывай наклейки для своего альбома.");
    invite.getStyleClass().add("album-invite");
    var buttons = Ui.column(6, play, settings);
    buttons.setAlignment(Pos.CENTER_LEFT);
    var left = Ui.column(12, eyebrow, name, invite, buttons);
    left.setAlignment(Pos.CENTER_LEFT);
    left.getStyleClass().add("album-left");

    var board = new GridPane();
    board.getStyleClass().add("sticker-board");
    board.setAlignment(Pos.CENTER);
    board.setHgap(8);
    board.setVgap(8);
    int index = 0;
    for (var ach : Achievement.values()) {
      boolean earned = profile.unlockedAchievements().contains(ach);
      String caption = switch (ach) {
        case FIRST_MISSION -> "Ракета";
        case SNIPER_100 -> "Мишень";
        case HOT_STREAK_5 -> "Огонёк";
        case LIGHTNING_FAST -> "Искра";
        case BOSS_SLAYER -> "Щит";
        case TABLE_SCHOLAR -> "Книга";
      };
      var label = Ui.label(caption, "sticker-caption");
      var tile = Ui.column(2, badge(ach, earned), label);
      tile.setAlignment(Pos.CENTER);
      tile.getStyleClass().addAll("sticker-slot", earned ? "earned-slot" : "empty-slot");
      tile.setAccessibleText(caption + (earned ? " · получена: " : " · ещё не получена: ") + ach.description);
      Tooltip.install(tile, new Tooltip(tile.getAccessibleText()));
      board.add(tile, index % 3, index / 3);
      index++;
    }
    var tally = Ui.label("В коллекции: " + profile.unlockedAchievements().size() + " из " + index, "album-tab");
    var open = Ui.textButton("Посмотреть награды", collection);
    var right = Ui.column(8, tally, board, open);
    right.setAlignment(Pos.CENTER);
    right.getStyleClass().add("album-right");
    var spread = new ResponsiveColumns(left, right, 48, 560, 0);
    spread.getStyleClass().add("album-spread");
    return spread;
  }

  static Node progress(Node bar) {
    var tag = Ui.label("×", "album-folio");
    HBox.setHgrow(bar, Priority.ALWAYS);
    var card = Ui.row(14, tag, bar);
    card.getStyleClass().add("album-progress");
    return card;
  }

  static Node resultNote(PlayerProfile profile) {
    var seal = badge(Achievement.TABLE_SCHOLAR, true);
    var title = Ui.sectionTitle("Лист заполнен!");
    var caption = Ui.muted("Наклеек в альбоме: " + profile.unlockedAchievements().size()
        + " из " + Achievement.values().length);
    var note = Ui.row(18, seal, Ui.column(3, title, caption));
    note.getStyleClass().add("album-result");
    return note;
  }

  // Paper-cut silhouettes and ink details, drawn in a 48 × 48 square.
  private static Node badge(Achievement ach, boolean earned) {
    String base = switch (ach) {
      case FIRST_MISSION -> "M15 28 Q17 13 38 7 Q42 6 41 11 Q40 28 24 33 L18 38 L15 32 L9 30 Z";
      case SNIPER_100 -> "M24 5 A19 19 0 1 1 23.99 5 Z";
      case HOT_STREAK_5 -> "M24 4 Q27 16 32 19 L34 12 Q49 30 33 40 Q17 49 9 34 Q5 24 15 13 L16 22 Q22 17 24 4 Z";
      case LIGHTNING_FAST -> "M25 4 L39 4 L29 19 L40 19 L16 45 L21 28 L9 28 Z";
      case BOSS_SLAYER -> "M24 5 Q31 11 42 11 L40 25 Q39 36 24 43 Q9 36 8 25 L6 11 Q17 11 24 5 Z";
      case TABLE_SCHOLAR -> "M4 10 Q16 6 24 13 Q33 6 44 10 L43 35 Q32 33 24 40 Q16 33 5 35 Z";
    };
    String detail = switch (ach) {
      case FIRST_MISSION -> "M26 17 A4 4 0 1 0 34 17 A4 4 0 1 0 26 17 M11 34 L7 40 M14 36 L11 42";
      case SNIPER_100 -> "M24 12 A12 12 0 1 0 24.01 12 M24 19 A5 5 0 1 0 24.01 19";
      case HOT_STREAK_5 -> "M24 22 Q29 28 28 32 Q27 37 22 36 Q16 35 19 29 Q22 27 24 22 Z";
      case LIGHTNING_FAST -> "M15 22 L24 11 M33 29 L27 35";
      case BOSS_SLAYER -> "M15 24 L21 30 L33 17";
      case TABLE_SCHOLAR -> "M24 15 L24 33 M9 17 Q15 15 19 19 M29 19 Q35 15 40 17 M9 23 Q15 21 19 25 M29 25 Q35 21 40 23";
    };
    String tone = switch (ach) {
      case FIRST_MISSION, LIGHTNING_FAST -> "warm";
      case HOT_STREAK_5 -> "rose";
      case SNIPER_100, TABLE_SCHOLAR -> "violet";
      case BOSS_SLAYER -> "mint";
    };
    var cut = path(base, "sticker-cut", earned ? tone : "unearned");
    var ink = path(detail, "sticker-ink");
    var drawing = new Group(cut, ink);
    drawing.setRotate(switch (ach.ordinal() % 3) { case 0 -> -9; case 1 -> 7; default -> -4; });
    var tile = new StackPane(drawing);
    tile.setMinSize(50, 50);
    tile.setPrefSize(50, 50);
    tile.setMaxSize(50, 50);
    tile.setMouseTransparent(true);
    return tile;
  }

  private static SVGPath path(String drawing, String... classes) {
    var path = new SVGPath();
    path.setContent(drawing);
    path.getStyleClass().addAll(classes);
    return path;
  }
}
