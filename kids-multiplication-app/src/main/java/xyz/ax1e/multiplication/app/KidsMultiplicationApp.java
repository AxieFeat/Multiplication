package xyz.ax1e.multiplication.app;

import desk.ui.all.DeskKit;
import desk.ui.chart.Charts;
import desk.ui.chart.HeatmapGrid;
import desk.ui.control.ChipGroup;
import desk.ui.control.SegmentedControl;
import desk.ui.control.SelectableTile;
import desk.ui.control.display.Avatar;
import desk.ui.control.display.EmptyState;
import desk.ui.control.display.StatusChip;
import desk.ui.control.feedback.Callout;
import desk.ui.control.feedback.FeedbackBanner;
import desk.ui.control.input.AnswerInputField;
import desk.ui.control.input.KeyPad;
import desk.ui.control.input.RatingControl;
import desk.ui.control.input.ToggleSwitch;
import desk.ui.control.overlay.Drawer;
import desk.ui.control.overlay.ModalDialog;
import desk.ui.core.Ui;
import desk.ui.data.DataTable;
import desk.ui.i18n.DeskI18n;
import desk.ui.icon.Icons;
import desk.ui.layout.ResponsiveColumns;
import desk.ui.layout.ResponsiveGrid;
import desk.ui.layout.WorkspaceShell;
import desk.ui.theme.ColorMode;
import desk.ui.theme.DeskThemeManager;
import desk.ui.theme.StudioTheme;
import desk.ui.theme.kids.KidsTheme;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import xyz.ax1e.multiplication.core.*;
import xyz.ax1e.multiplication.core.MultiplicationQuiz.AnswerRecord;
import xyz.ax1e.multiplication.core.MultiplicationQuiz.Question;
import xyz.ax1e.multiplication.core.MultiplicationQuiz.QuestionType;
import xyz.ax1e.multiplication.core.PlayerProfile.Achievement;

import java.util.*;

/**
 * Creative, kid-friendly multiplication table trainer built on DeskUI 2.0 ({@link KidsTheme}).
 *
 * <p>Preserves strict sequential question discipline (no going back, immediate answer locking and
 * feedback, full review table & mistake-retry at the end) while adding engaging 10-year-old game
 * mechanics: Adventure/Blitz/Boss modes, memorable {@link MathCoach} rhymes & mental-math secrets,
 * on-screen {@link KeyPad}, persistent Hero Ranks, Achievements, and interactive Pythagoras Matrix.
 */
public final class KidsMultiplicationApp extends Application {
  private enum ReviewFilter {
    ALL,
    WRONG,
    CORRECT
  }

  private Stage stage;
  private WorkspaceShell shell;
  private AnswerEffects answerEffects;
  private PlayerProfile profile;

  public KidsMultiplicationApp() {}

  KidsMultiplicationApp(PlayerProfile customProfile) {
    this.profile = customProfile;
  }

  // Setup preferences
  private Difficulty selectedDifficulty = Difficulty.MEDIUM;
  private TrainingMode selectedMode = TrainingMode.CLASSIC;
  private int selectedCount = 10;
  private Set<Integer> selectedFactors = new LinkedHashSet<>(Difficulty.MEDIUM.defaultFactors());
  private boolean showOnScreenKeyPad = true;

  // Active quiz state
  private MultiplicationQuiz quiz;
  private DiveGauge progressBar;
  private boolean currentAnswered;
  private long questionStartedNanos;
  private Runnable activeAdvanceAction;
  private List<Achievement> sessionBadges;
  private final List<Runnable> activeShortcutActions = new ArrayList<>();

  @Override
  public void start(Stage primaryStage) {
    this.stage = primaryStage;
    DeskI18n.setLocale(DeskI18n.RU);
    if (this.profile == null) {
      this.profile = PlayerProfile.loadDefault();
    }

    shell =
        WorkspaceShell.minimal(
            "Батискаф",
            Icons.GLOBE,
            "Клуб подводных исследователей  ·  Таблица умножения");
    shell.setMaxContentWidth(940);
    shell.setDecorativeGridVisible(false);
    shell.getStylesheets().add(Objects.requireNonNull(
        KidsMultiplicationApp.class.getResource("bathyscaphe.css")).toExternalForm());

    answerEffects = new AnswerEffects(shell.overlayRoot(), profile);
    primaryStage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, e -> answerEffects.close());

    var scene = new Scene(shell, 1080, 800);
    DeskKit.init(scene, KidsTheme.INSTANCE, ColorMode.LIGHT);
    scene.addEventFilter(KeyEvent.KEY_PRESSED, this::handleGlobalKeys);

    primaryStage.setTitle("Батискаф · Таблица умножения");
    try (var iconStream = KidsMultiplicationApp.class.getResourceAsStream("icon.png")) {
      if (iconStream != null) {
        primaryStage.getIcons().add(new javafx.scene.image.Image(iconStream));
      }
    } catch (Exception ignored) {
      // Optional window icon
    }
    primaryStage.setMinWidth(540);
    primaryStage.setMinHeight(530);
    primaryStage.setScene(scene);
    primaryStage.show();

    showStartScreen();
  }

  protected PlayerProfile createProfile() {
    return PlayerProfile.loadDefault();
  }

  public WorkspaceShell getShell() {
    return shell;
  }

  public PlayerProfile getProfile() {
    return profile;
  }

  // =========================================================================
  // Header toolbar helpers
  // =========================================================================

  private void configureIdleHeader() {
    shell.getHeaderActions().getChildren().clear();

    var pythagorasBtn =
        Ui.iconButton(
            "Таблица Пифагора, мои награды и прогресс", "openCollection", Icons.GRID,
            this::openPythagorasAndBadgesDrawer);
    pythagorasBtn.getStyleClass().add("subtle-button");

    var themeStyleBtn =
        Ui.iconButton(
            "Переключить детский / строгий стиль",
            "toggleLook",
            Icons.SPARKLES,
            () -> {
              boolean kids = DeskThemeManager.getTheme() == KidsTheme.INSTANCE;
              DeskThemeManager.setTheme(kids ? StudioTheme.INSTANCE : KidsTheme.INSTANCE);
              shell.showToast(
                  kids ? "Включён строгий стиль" : "Включён детский стиль!",
                  kids ? "Desk Studio" : "Kids Arcade 10+",
                  WorkspaceShell.ToastTone.INFO);
            });

    shell.getHeaderActions().getChildren().addAll(pythagorasBtn, themeStyleBtn);
    shell.getHeaderActions().getChildren().add(answerEffects.settingsButton(stage));
    shell.addColorModeToggle();
  }

  private void configureQuizHeader() {
    shell.getHeaderActions().getChildren().clear();
    var abortButton =
        Ui.buttonWithIcon(
            "Выйти в меню",
            Icons.CLOSE,
            () -> {
              boolean ok =
                  ModalDialog.confirm(
                      stage,
                      "Прервать миссию?",
                      "Текущий раунд ещё не закончен. Если выйти сейчас, очки за этот раунд не сохранятся.",
                      "Выйти в меню",
                      true);
              if (ok) showStartScreen();
            });
    shell.getHeaderActions().getChildren().add(abortButton);
    shell.getHeaderActions().getChildren().add(answerEffects.settingsButton(stage));
    shell.addColorModeToggle();
  }

  // =========================================================================
  // Global keyboard shortcuts (1..8 for choices, Enter for next question)
  // =========================================================================

  private void handleGlobalKeys(KeyEvent event) {
    if (quiz == null) return;
    if (shell.lookup("#dialogOverlay") != null) return;

    if (currentAnswered && event.getCode() == KeyCode.ENTER && activeAdvanceAction != null) {
      event.consume();
      activeAdvanceAction.run();
      return;
    }

    if (!currentAnswered && !activeShortcutActions.isEmpty()) {
      int digit = digitFromKey(event.getCode());
      if (digit >= 1 && digit <= activeShortcutActions.size()) {
        event.consume();
        activeShortcutActions.get(digit - 1).run();
      }
    }
  }

  private static int digitFromKey(KeyCode code) {
    return switch (code) {
      case DIGIT1, NUMPAD1 -> 1;
      case DIGIT2, NUMPAD2 -> 2;
      case DIGIT3, NUMPAD3 -> 3;
      case DIGIT4, NUMPAD4 -> 4;
      case DIGIT5, NUMPAD5 -> 5;
      case DIGIT6, NUMPAD6 -> 6;
      case DIGIT7, NUMPAD7 -> 7;
      case DIGIT8, NUMPAD8 -> 8;
      case DIGIT9, NUMPAD9 -> 9;
      default -> -1;
    };
  }

  // =========================================================================
  // 1. Start Screen: Hero Profile + Mission Mode + Difficulty/Factors + Count
  // =========================================================================

  public void showStartScreen() {
    answerEffects.clear();
    quiz = null;
    currentAnswered = false;
    activeAdvanceAction = null;
    activeShortcutActions.clear();

    shell.setLocation("Причал");
    configureIdleHeader();

    Runnable launchMission =
        () ->
            startQuiz(
                MultiplicationQuiz.create(
                    selectedDifficulty,
                    selectedMode,
                    selectedFactors,
                    selectedCount,
                    profile.weakCanonicalPairs()));

    var go = Ui.primaryButton("Начать погружение", Icons.PLAY, launchMission);
    go.setId("startRound");
    var customize = Ui.textButton("Настроить погружение", this::showSetupScreen);
    customize.setId("roundSettings");
    var heading = Ui.column(5, Ui.label("БОРТОВОЙ ЖУРНАЛ   •   01", "dive-kicker"),
        title("Тайна затонувшего сундука", "dive-title"),
        Ui.muted("Садись в батискаф. Решай примеры и доберись до сокровища!"));
    heading.setAlignment(Pos.CENTER);
    heading.getStyleClass().add("dive-centered");
    var controls = wrapRow(go, customize);
    controls.setAlignment(Pos.CENTER);
    var deck = Ui.card(heading, new ReefWindow(false), controls,
        title(roundSummary(), "dive-caption"));
    deck.setAlignment(Pos.CENTER);
    deck.getStyleClass().add("dive-deck");
    shell.setPage(deck);
  }

  private static Label title(String text, String styleClass) {
    var label = Ui.label(text, styleClass);
    label.setWrapText(true);
    label.setMinHeight(Region.USE_PREF_SIZE);
    return label;
  }

  private static FlowPane wrapRow(Node... nodes) {
    var row = new FlowPane(12, 8, nodes);
    row.setAlignment(Pos.CENTER_LEFT);
    return row;
  }

  private String roundSummary() {
    boolean fullRange = selectedFactors.isEmpty() || selectedFactors.size()
        == selectedDifficulty.maxFactor - selectedDifficulty.minFactor + 1;
    String tables = fullRange ? selectedDifficulty.rangeLabel : String.join(", ",
        selectedFactors.stream().sorted().map(f -> "×" + f).toList());
    return selectedCount + " " + pluralQuestions(selectedCount) + "  ·  " + tables
        + "  ·  " + selectedMode.title;
  }

  private void showSetupScreen() {
    shell.setLocation("Пульт");
    Runnable launchMission = () -> startQuiz(MultiplicationQuiz.create(
        selectedDifficulty, selectedMode, selectedFactors, selectedCount, profile.weakCanonicalPairs()));
    // 2. Mission Mode Selection (Classic, Blitz, Boss)
    Map<TrainingMode, SelectableTile> modeTiles = new LinkedHashMap<>();
    String[] modeIcons = {Icons.BOOK, Icons.FLAME, Icons.TROPHY};
    var summaryHint = Ui.muted("");

    Runnable[] refreshUi = new Runnable[1];

    int mIdx = 0;
    for (var mode : TrainingMode.values()) {
      var tile =
          new SelectableTile(mode.title, switch (mode) {
                case CLASSIC -> "Без спешки";
                case BLITZ -> "Бонус за быстрый ответ";
                case BOSS -> "Одолей босса примерами";
              }, null, modeIcons[mIdx++]);
      tile.setOnChoose(
          () -> {
            selectedMode = mode;
            refreshUi[0].run();
          });
      modeTiles.put(mode, tile);
    }
    var modeGrid =
        new ResponsiveGrid(240, 3, 12, 12, modeTiles.values().toArray(Node[]::new));

    var modeSection =
        Ui.card(
            Ui.sectionTitle("Как будем играть?"),
            modeGrid);

    // 3. Difficulty & Custom Factor Chips
    Map<Difficulty, SelectableTile> difficultyTiles = new LinkedHashMap<>();
    var factorChipsWrapper = new VBox(8);

    Runnable rebuildFactorChips =
        () -> {
          var chips = new ChipGroup<Integer>(true);
          for (int f = selectedDifficulty.minFactor; f <= selectedDifficulty.maxFactor; f++) {
            chips.addChip(f, "×" + f, selectedFactors.contains(f));
          }
          chips.setOnSelectionChange(
              set -> {
                selectedFactors = new LinkedHashSet<>(set);
                refreshUi[0].run();
              });
          factorChipsWrapper
              .getChildren()
              .setAll(
                  Ui.label(
                      "Можно выбрать отдельные числа:",
                      "muted"),
                  chips);
        };

    for (var diff : Difficulty.values()) {
      var tile =
          new SelectableTile(
              diff.title,
              diff.rangeLabel,
              null);
      tile.setOnChoose(
          () -> {
            selectedDifficulty = diff;
            selectedFactors = new LinkedHashSet<>(diff.defaultFactors());
            rebuildFactorChips.run();
            refreshUi[0].run();
          });
      difficultyTiles.put(diff, tile);
    }
    var difficultyGrid =
        new ResponsiveGrid(240, 3, 12, 12, difficultyTiles.values().toArray(Node[]::new));

    var difficultySection =
        Ui.card(
            Ui.sectionHeading("Какие числа возьмём?"),
            difficultyGrid,
            Ui.divider(),
            factorChipsWrapper);

    // 4. Question Count + Launch Bar
    var countControl = new SegmentedControl<Integer>().setEqualWidths(true);
    for (int count : new int[] {5, 10, 15, 20}) {
      countControl.addOption(count, Integer.toString(count));
    }
    countControl.setValue(selectedCount);
    countControl.setOnChange(
        count -> {
          selectedCount = count;
          refreshUi[0].run();
        });

    var keypadToggle =
        new ToggleSwitch("Экранная клавиатура", showOnScreenKeyPad);
    keypadToggle
        .selectedProperty()
        .addListener((o, a, val) -> showOnScreenKeyPad = val);

    var startButton =
        Ui.primaryButton(
            "Погружаемся!",
            Icons.PLAY,
            launchMission);
    startButton.setMinHeight(48);
    startButton.setId("startCustomRound");

    var launchRow = wrapRow(keypadToggle, startButton);
    launchRow.setAlignment(Pos.CENTER_LEFT);

    var countSection =
        Ui.card(
            Ui.sectionTitle("Сколько примеров?"),
            countControl,
            summaryHint,
            Ui.divider(),
            launchRow);

    refreshUi[0] =
        () -> {
          modeTiles.forEach(
              (m, t) ->
                  t.setState(
                      m == selectedMode
                          ? SelectableTile.State.SELECTED
                          : SelectableTile.State.NORMAL));
          difficultyTiles.forEach(
              (d, t) ->
                  t.setState(
                      d == selectedDifficulty
                          ? SelectableTile.State.SELECTED
                          : SelectableTile.State.NORMAL));
          String factorsText =
              selectedFactors.isEmpty() || selectedFactors.size()
                      == (selectedDifficulty.maxFactor - selectedDifficulty.minFactor + 1)
                  ? selectedDifficulty.rangeLabel
                  : "множители "
                      + String.join(
                          ", ",
                          selectedFactors.stream().sorted().map(f -> "×" + f).toList());
          summaryHint.setText(selectedCount + " " + pluralQuestions(selectedCount) + " · " + factorsText);
        };

    rebuildFactorChips.run();
    refreshUi[0].run();

    var back = Ui.buttonWithIcon("На причал", Icons.ARROW_LEFT, this::showStartScreen);
    back.setId("backToHome");
    shell.setPage(Ui.pageHeading("Перед погружением", "", back),
        modeSection, difficultySection, countSection);
  }

  private Node buildHeroProfileCard() {
    var rank = profile.rank();
    var nextRank = rank.next();
    var avatar = Avatar.ofIcon(Icons.GLOBE, 42, true);

    var titleRow =
        new HBox(
            10,
            Ui.sectionTitle("Уровень " + rank.level + " · " + rank.title),
            new StatusChip(profile.totalXp() + " XP", StatusChip.Tone.INFO, Icons.STAR));
    titleRow.setAlignment(Pos.CENTER_LEFT);

    var xpBar = new ProgressBar(profile.progressToNextRank());
    xpBar.setMaxWidth(Double.MAX_VALUE);
    xpBar.setPrefHeight(10);

    String rankHint =
        nextRank == null
            ? "Максимальный ранг достигнут! Ты настоящая Легенда умножения!"
            : "До звания «" + nextRank.title + "» осталось " + profile.xpToNextRank() + " XP";

    var progressCol = new VBox(6, titleRow, xpBar, Ui.muted(rankHint));
    HBox.setHgrow(progressCol, Priority.ALWAYS);

    var chipsCol =
        new FlowPane(
            8,
            8,
            new StatusChip(
                "Рекорд серии: " + profile.bestStreak(), StatusChip.Tone.WARNING, Icons.FLAME),
            new StatusChip(
                "Освоено: " + profile.masteredCellsCount() + " / 81",
                StatusChip.Tone.SUCCESS,
                Icons.CHECK),
            new StatusChip(
                "Награды: "
                    + profile.unlockedAchievements().size()
                    + " / "
                    + Achievement.values().length,
                StatusChip.Tone.NEUTRAL,
                Icons.TROPHY));
    chipsCol.setAlignment(Pos.CENTER_LEFT);

    var topRow = new HBox(12, avatar, progressCol);
    topRow.setAlignment(Pos.CENTER_LEFT);

    return Ui.card(topRow, chipsCol);
  }

  // =========================================================================
  // 2. Active Quiz Screen: Sequential Questions, Boss HP, Immediate Feedback
  // =========================================================================

  public void startQuiz(MultiplicationQuiz newQuiz) {
    this.quiz = newQuiz;
    sessionBadges = null;
    this.progressBar = new DiveGauge(newQuiz.totalQuestions());
    showCurrentQuestion();
  }

  private void showCurrentQuestion() {
    answerEffects.clear();
    if (quiz == null) return;
    if (quiz.isFinished()) {
      showResultsScreen();
      return;
    }

    currentAnswered = false;
    activeAdvanceAction = null;
    activeShortcutActions.clear();
    questionStartedNanos = System.nanoTime();

    Question question = quiz.currentQuestion();
    int currentIndex = quiz.answeredCount();

    shell.setLocation(quiz.mode().title + " · " + quiz.difficulty().title);
    configureQuizHeader();
    updateProgressBar(currentIndex);

    var pageNodes = new ArrayList<Node>();
    // The route indicator belongs to the prompt, not to the app chrome.

    // Optional Boss Health Bar in BOSS mode!
    ProgressBar bossHpBar = null;
    Label bossHpLabel = null;
    if (quiz.mode() == TrainingMode.BOSS) {
      bossHpBar = new ProgressBar((double) quiz.bossCurrentHp() / quiz.bossMaxHp());
      bossHpBar.setMaxWidth(Double.MAX_VALUE);
      bossHpBar.setPrefHeight(12);
      bossHpLabel =
          Ui.label(
              "HP Босса: " + quiz.bossCurrentHp() + " / " + quiz.bossMaxHp(),
              "strong",
              "danger-text");
      var bossHeader = wrapRow(new StatusChip("Босс", StatusChip.Tone.WARNING, Icons.FLAME), bossHpLabel);
      bossHeader.setAlignment(Pos.CENTER_LEFT);
      pageNodes.add(Ui.card(bossHeader, bossHpBar));
    }

    boolean choice = question.type() == QuestionType.MULTIPLE_CHOICE;
    String instruction = choice ? "Выбери ответ" : "Введи число";
    String shortcut = choice ? "Клавиши 1–" + question.options().size() : "Проверка: Enter";
    var stepLabel = Ui.label("ПОГРУЖЕНИЕ  " + (currentIndex + 1) + " / " + quiz.totalQuestions(), "dive-kicker");
    var quietMeta = new ArrayList<Node>();
    quietMeta.add(Ui.label(instruction, "section-title"));
    quietMeta.add(Ui.muted(shortcut));
    if (quiz.mode() == TrainingMode.BLITZ) quietMeta.add(Ui.muted("Бонус до 3,5 с"));
    if (quiz.currentStreak() >= 2) quietMeta.add(Ui.muted("Серия: " + quiz.currentStreak()));
    var metaRow = wrapRow(quietMeta.toArray(Node[]::new));

    // Giant centered math expression
    var expressionLabel = Ui.label(question.prompt(), "math-expression");
    expressionLabel.setMaxWidth(Double.MAX_VALUE);
    expressionLabel.setAlignment(Pos.CENTER);

    var feedbackBanner = new FeedbackBanner();

    boolean isLast = currentIndex + 1 == quiz.totalQuestions();
    var nextButton =
        Ui.primaryButton(
            isLast ? "Показать итоги!" : "Следующий пример",
            () -> {
              if (quiz.isFinished()) showResultsScreen();
              else showCurrentQuestion();
            });
    nextButton.setGraphic(Icons.of(Icons.ARROW_RIGHT));
    nextButton.setContentDisplay(ContentDisplay.RIGHT);
    nextButton.setGraphicTextGap(8);
    nextButton.setMinHeight(46);
    nextButton.setMinWidth(210);
    nextButton.setDisable(true);
    nextButton.setVisible(false);
    nextButton.setManaged(false);

    var actionRow = new HBox(10, nextButton);
    actionRow.visibleProperty().bind(nextButton.visibleProperty());
    actionRow.managedProperty().bind(nextButton.managedProperty());
    actionRow.setAlignment(Pos.CENTER);

    final ProgressBar bossBarRef = bossHpBar;
    final Label bossLabelRef = bossHpLabel;

    Runnable onAfterAnswer =
        () -> {
          if (bossBarRef != null && bossLabelRef != null) {
            bossBarRef.setProgress((double) quiz.bossCurrentHp() / quiz.bossMaxHp());
            bossLabelRef.setText(
                quiz.isBossDefeated()
                    ? "Босс повержен! Победа!"
                    : "HP Босса: " + quiz.bossCurrentHp() + " / " + quiz.bossMaxHp());
          }
          nextButton.setDisable(false);
          nextButton.setVisible(true);
          nextButton.setManaged(true);
          activeAdvanceAction =
              () -> {
                if (quiz.isFinished()) showResultsScreen();
                else showCurrentQuestion();
              };
          Platform.runLater(nextButton::requestFocus);
        };

    Node answerPane = choice
        ? buildMultipleChoiceGrid(question, feedbackBanner, onAfterAnswer)
        : buildTextInputPane(question, feedbackBanner, onAfterAnswer);
    // Port side holds the equation; starboard holds the controls. At a narrow
    // window the instrument stacks above them without changing the shortcut order.
    expressionLabel.getStyleClass().add("dive-reading");
    var instrument = Ui.column(8, stepLabel, expressionLabel, progressBar);
    instrument.setAlignment(Pos.CENTER);
    instrument.getStyleClass().add("dive-instrument");
    var station = Ui.column(14, metaRow, answerPane);
    station.setAlignment(Pos.CENTER_LEFT);
    var cockpit = Ui.card(new ResponsiveColumns(instrument, station, 34, 785, 20),
        feedbackBanner, actionRow);
    cockpit.getStyleClass().add("dive-cockpit");
    pageNodes.add(cockpit);
    shell.setPage(pageNodes.toArray(Node[]::new));
  }

  private Node buildMultipleChoiceGrid(
      Question question, FeedbackBanner feedbackBanner, Runnable onAfterAnswer) {
    Map<Integer, SelectableTile> tiles = new LinkedHashMap<>();
    var options = question.options();
    var tileList = new ArrayList<Node>(options.size());

    for (int i = 0; i < options.size(); i++) {
      int value = options.get(i);
      var tile = SelectableTile.choice(Integer.toString(value), Integer.toString(i + 1), null);
      for (Node n : tile.lookupAll(".selectable-tile-title")) {
        if (n instanceof Label lbl) {
          lbl.setWrapText(false);
        }
      }
      Runnable choose =
          () -> {
            if (currentAnswered) return;
            currentAnswered = true;
            long elapsedMs = Math.max(100L, (System.nanoTime() - questionStartedNanos) / 1_000_000L);
            var record = quiz.submitAnswer(value, elapsedMs);

            tiles.forEach(
                (optVal, optTile) -> {
                  optTile.setLocked(true);
                  if (optVal == question.correctAnswer()) {
                    optTile.setState(SelectableTile.State.CORRECT);
                  } else if (optVal == value && !record.correct()) {
                    optTile.setState(SelectableTile.State.WRONG);
                  } else {
                    optTile.setState(SelectableTile.State.DIMMED);
                  }
                });

            updateProgressBar(quiz.answeredCount() - 1);
            showAnswerFeedback(feedbackBanner, question, record);
            onAfterAnswer.run();
          };
      tile.setOnChoose(choose);
      activeShortcutActions.add(choose);
      tiles.put(value, tile);
      tileList.add(tile);
    }

    return new BalancedChoiceGrid(tileList, 12, 12);
  }

  /**
   * Symmetric grid tailored for 4, 6, or 8 quiz choice cards so cards always form even rectangular
   * rows (2×2 for 4, 3×2 or 2×3 for 6, 4×2 or 2×4 for 8) without ragged orphan rows at any width.
   */
  private static final class BalancedChoiceGrid extends Region {
    private final double hGap;
    private final double vGap;

    BalancedChoiceGrid(List<Node> items, double hGap, double vGap) {
      this.hGap = hGap;
      this.vGap = vGap;
      setMinWidth(0);
      getChildren().addAll(items);
    }

    @Override
    public javafx.geometry.Orientation getContentBias() {
      return javafx.geometry.Orientation.HORIZONTAL;
    }

    private int resolveColumns(double width) {
      int n = getManagedChildren().size();
      if (n <= 1) return 1;
      if (n <= 4) {
        return width > 0 && width < 310 ? 1 : 2;
      }
      if (n == 6) {
        if (width > 0 && width < 310) return 1;
        return width <= 0 || width >= 490 ? 3 : 2;
      }
      if (n == 8) {
        if (width > 0 && width < 310) return 1;
        return width <= 0 || width >= 465 ? 4 : 2;
      }
      return width <= 0 || width >= 600 ? 4 : 2;
    }

    @Override
    protected double computePrefWidth(double height) {
      int n = getManagedChildren().size();
      int cols = n >= 8 ? 4 : (n >= 6 ? 3 : 2);
      return cols * 156 + (cols - 1) * hGap;
    }

    @Override
    protected double computeMinHeight(double width) {
      return computePrefHeight(width);
    }

    @Override
    protected double computePrefHeight(double width) {
      List<Node> visible = getManagedChildren();
      if (visible.isEmpty()) return 0;
      double effectiveW = width > 0 ? width : (getWidth() > 0 ? getWidth() : computePrefWidth(-1));
      int cols = resolveColumns(effectiveW);
      double colW = Math.max(1, (effectiveW - (cols - 1) * hGap) / cols);
      double totalH = 0;
      for (int rowStart = 0; rowStart < visible.size(); rowStart += cols) {
        double rowH = 0;
        int rowEnd = Math.min(visible.size(), rowStart + cols);
        for (int i = rowStart; i < rowEnd; i++) {
          Node child = visible.get(i);
          rowH = Math.max(rowH, Math.max(child.minHeight(colW), child.prefHeight(colW)));
        }
        if (rowStart > 0) totalH += vGap;
        totalH += Math.ceil(rowH);
      }
      return Math.ceil(totalH);
    }

    @Override
    protected void layoutChildren() {
      List<Node> visible = getManagedChildren();
      if (visible.isEmpty()) return;
      double w = getWidth();
      int cols = resolveColumns(w);
      double colW = Math.max(1, (w - (cols - 1) * hGap) / cols);
      double y = 0;
      for (int rowStart = 0; rowStart < visible.size(); rowStart += cols) {
        double rowH = 0;
        int rowEnd = Math.min(visible.size(), rowStart + cols);
        for (int i = rowStart; i < rowEnd; i++) {
          Node child = visible.get(i);
          rowH = Math.max(rowH, Math.max(child.minHeight(colW), child.prefHeight(colW)));
        }
        rowH = Math.ceil(rowH);
        for (int i = rowStart; i < rowEnd; i++) {
          int col = i - rowStart;
          double x = col * (colW + hGap);
          visible.get(i).resizeRelocate(x, y, colW, rowH);
        }
        y += rowH + vGap;
      }
    }
  }

  private Node buildTextInputPane(
      Question question, FeedbackBanner feedbackBanner, Runnable onAfterAnswer) {
    var answerField = new AnswerInputField("Ответ...", 4);
    answerField.setMinWidth(110);
    answerField.setPrefWidth(250);
    answerField.setMaxWidth(260);

    var checkButton = Ui.primaryButton("Проверить", Icons.CHECK, null);
    checkButton.setMinHeight(46);
    checkButton.setMaxWidth(Double.MAX_VALUE);
    checkButton.disableProperty().bind(answerField.getTextField().textProperty().isEmpty());

    KeyPad[] keypadRef = new KeyPad[1];

    Runnable submit =
        () -> {
          if (currentAnswered) return;
          String raw = answerField.getText().strip();
          if (raw.isEmpty()) return;
          int value;
          try {
            value = Integer.parseInt(raw);
          } catch (NumberFormatException ignored) {
            return;
          }

          currentAnswered = true;
          long elapsedMs = Math.max(100L, (System.nanoTime() - questionStartedNanos) / 1_000_000L);
          var record = quiz.submitAnswer(value, elapsedMs);

          answerField.setLocked(true);
          answerField.setResultState(record.correct());
          checkButton.setVisible(false);
          checkButton.setManaged(false);
          if (keypadRef[0] != null) {
            keypadRef[0].setDisable(true);
          }

          updateProgressBar(quiz.answeredCount() - 1);
          showAnswerFeedback(feedbackBanner, question, record);
          onAfterAnswer.run();
        };

    checkButton.setOnAction(e -> submit.run());
    answerField.setOnSubmit(submit);

    var tipLabel =
        Ui.muted(
            showOnScreenKeyPad
                ? "С клавиатуры или кнопками"
                : "Введи число и нажми Enter");
    tipLabel.setStyle("-fx-text-alignment: center;");

    var leftCol = new VBox(12, answerField, checkButton, tipLabel);
    leftCol.setAlignment(Pos.CENTER);
    leftCol.setMaxWidth(260);

    Node container = new StackPane(leftCol);

    if (showOnScreenKeyPad) {
      var keypad = KeyPad.forAnswerField(answerField, submit);
      keypad.setMinWidth(172);
      keypad.setPrefWidth(240);
      keypad.setMaxWidth(248);
      keypadRef[0] = keypad;
      container = new ResponsiveColumns(new StackPane(leftCol), new StackPane(keypad), 50, 415, 14);
    }

    Platform.runLater(answerField::focusInput);
    return container;
  }

  private void showAnswerFeedback(
      FeedbackBanner banner, Question question, AnswerRecord record) {
    answerEffects.answered(record.correct());
    if (record.correct()) {
      String detail =
          question.solved()
              + "  ·  +"
              + record.xpEarned()
              + " XP"
              + (record.speedBonus() ? "  ·  ⚡ Бонус скорости!" : "");
      banner.show(true, MathCoach.praiseTitle(record.streakAfter(), record.speedBonus()), detail);
    } else {
      String detail =
          "Твой ответ: "
              + record.userAnswer()
              + ", а правильно: "
              + question.solved()
              + ".\n💡 "
              + MathCoach.explainTrick(question.left(), question.right());
      banner.show(false, "Подсказка с борта", detail);
    }
  }

  private void updateProgressBar(int activeIndex) {
    progressBar.update(activeIndex, quiz.answers());
  }

  // =========================================================================
  // 3. Results Screen: Stars, Unlocked Badges, Charts & Full Answer Review
  // =========================================================================

  public void showResultsScreen() {
    answerEffects.clear();
    currentAnswered = false;
    activeAdvanceAction = null;
    activeShortcutActions.clear();

    if (sessionBadges == null) sessionBadges = profile.recordSession(quiz);
    List<Achievement> newBadges = sessionBadges;

    shell.setLocation("Итоги приключения · " + quiz.difficulty().title);
    configureIdleHeader();

    long total = quiz.totalQuestions();
    long correct = quiz.correctCount();
    long wrong = quiz.wrongCount();
    double accuracy = quiz.accuracyPercent();
    double avgSeconds = quiz.averageSeconds();
    int starsCount = MathCoach.starsForAccuracy(accuracy, wrong == 0);

    String headline =
        wrong == 0
            ? "Блестяще! Без ошибок!"
            : accuracy >= 80
                ? "Отличная миссия!"
                : accuracy >= 50
                    ? "Хорошая тренировка!"
                    : "Повторим ошибки?";
    String subtitle =
        String.format(
            Locale.forLanguageTag("ru"),
            "Режим «%s» (%s) · решено %d из %d правильно (%.0f%%) · +%d XP",
            quiz.mode().title,
            quiz.difficulty().title,
            correct,
            total,
            accuracy,
            quiz.totalXpEarned());

    // Header actions
    var retrySame =
        Ui.buttonWithIcon(
            "Ещё раунд",
            Icons.REFRESH,
            () ->
                startQuiz(
                    MultiplicationQuiz.create(
                        selectedDifficulty,
                        selectedMode,
                        selectedFactors,
                        selectedCount,
                        profile.weakCanonicalPairs())));
    var toMenu = Ui.button("В меню", this::showStartScreen);

    var actions = new ArrayList<Node>();
    var mistakes = quiz.mistakes();
    if (!mistakes.isEmpty()) {
      var retryMistakes =
          Ui.primaryButton(
              "Попробовать ещё раз (" + mistakes.size() + ")",
              Icons.PLAY,
              () -> startQuiz(MultiplicationQuiz.fromMistakes(quiz.difficulty(), quiz.mode(), mistakes)));
      actions.add(retryMistakes);
    } else {
      retrySame.getStyleClass().add("primary");
    }
    actions.add(retrySame);
    actions.add(toMenu);

    var reportToggle = new ToggleButton("Посмотреть журнал");
    reportToggle.setId("showReport");
    reportToggle.getStyleClass().add("button");
    var actionBar = wrapRow(actions.toArray(Node[]::new));
    var totalLine = Ui.sectionTitle("Верно: " + correct + " из " + total);
    var summary = Ui.column(8,
        Ui.label("КЛУБ ИССЛЕДОВАТЕЛЕЙ", "dive-kicker"),
        title("Сундук найден!", "dive-title"), totalLine, actionBar);
    var pageNodes = new ArrayList<Node>();
    summary.setAlignment(Pos.CENTER);
    actionBar.setAlignment(Pos.CENTER);
    var recovered = Ui.card(new ReefWindow(true), summary);
    recovered.setAlignment(Pos.CENTER);
    recovered.getStyleClass().add("dive-deck");
    pageNodes.add(recovered);
    var returnToTop = Ui.button("Свернуть", reportToggle::fire);
    var reportHeading = Ui.pageHeading(headline, subtitle, returnToTop);
    var report = Ui.column(16, reportHeading);
    report.setVisible(false);
    report.setManaged(false);
    reportToggle.selectedProperty().addListener((o, old, open) -> {
      report.setManaged(open);
      report.setVisible(open);
      reportToggle.setText(open ? "Свернуть подробности" : "Посмотреть журнал");
      if (!open) reportToggle.requestFocus();
    });

    // Stars & Rank reward banner card
    var starsWidget = new RatingControl(3, starsCount, true);
    var rewardRow =
        wrapRow(
            starsWidget,
            new StatusChip("+" + quiz.totalXpEarned() + " XP", StatusChip.Tone.SUCCESS, Icons.STAR),
            new StatusChip(
                "Лучшая серия: ×" + quiz.bestStreak(), StatusChip.Tone.WARNING, Icons.FLAME),
            Ui.label("Звание: " + profile.rank().title, "strong"));
    rewardRow.setAlignment(Pos.CENTER_LEFT);
    report.getChildren().add(Ui.card(rewardRow));

    // Newly unlocked achievements callout!
    if (!newBadges.isEmpty()) {
      String names =
          String.join(", ", newBadges.stream().map(b -> "«" + b.title + "»").toList());
      pageNodes.add(
          new Callout(
              Callout.Tone.SUCCESS,
              "Открыто новое достижение!",
              "Поздравляем! В твою коллекцию добавлена награда: " + names,
              true));
    }

    // Ring gauge + 4 KPI stat cards
    var ringColor =
        accuracy >= 80 ? Charts.green() : (accuracy >= 50 ? Charts.amber() : Charts.red());
    var ring = Charts.ringCard("Верные ответы", correct, total, ringColor);

    var topStatsRow =
        new ResponsiveColumns(
            Charts.statCard("Правильно", Long.toString(correct), null),
            Charts.statCard("Ошибки", Long.toString(wrong), null),
            50,
            240,
            14);
    var bottomStatsRow =
        new ResponsiveColumns(
            Charts.statCard(
                "Среднее время",
                String.format(Locale.forLanguageTag("ru"), "%.1f сек", avgSeconds),
                "Среднее время размышления над одним примером."),
            Charts.statCard(
                "Быстрых ответов ⚡",
                Long.toString(quiz.speedBonusCount()),
                "Ответы быстрее 3.5 секунд приносят дополнительный опыт."),
            50,
            240,
            14);
    VBox.setVgrow(topStatsRow, Priority.ALWAYS);
    VBox.setVgrow(bottomStatsRow, Priority.ALWAYS);

    var statGrid = new VBox(14, topStatsRow, bottomStatsRow);
    statGrid.setMaxHeight(Double.MAX_VALUE);

    var metricsRow = new ResponsiveColumns(ring, statGrid, 36, 620, 14);
    report.getChildren().add(metricsRow);

    long fastCorrect = quiz.speedBonusCount();
    long regularCorrect = Math.max(0, correct - fastCorrect);
    var distribution =
        Charts.segmentedBarCard(
            "Разбор скорости и точности",
            List.of(
                new Charts.Segment("Молниеносно (<3.5с)", fastCorrect, "segment-blue", Charts.blue().toString()),
                new Charts.Segment("Верно", regularCorrect, "segment-green", Charts.green().toString()),
                new Charts.Segment("Ошибки", wrong, "segment-red", Charts.red().toString())));
    report.getChildren().add(distribution);

    // Filterable Review Table
    var filterControl = new SegmentedControl<ReviewFilter>();
    filterControl.addOption(ReviewFilter.ALL, "Все", Long.toString(total));
    filterControl.addOption(ReviewFilter.WRONG, "Ошибки", Long.toString(wrong));
    filterControl.addOption(ReviewFilter.CORRECT, "Верные", Long.toString(correct));

    var reviewHeader = wrapRow(Ui.sectionTitle("Разбор каждого примера"), filterControl);
    reviewHeader.setAlignment(Pos.CENTER_LEFT);

    var table = buildReviewTable();
    Runnable applyFilter =
        () -> {
          var mode = filterControl.getValue();
          var filtered =
              quiz.answers().stream()
                  .filter(
                      a ->
                          switch (mode) {
                            case ALL -> true;
                            case WRONG -> !a.correct();
                            case CORRECT -> a.correct();
                          })
                  .toList();
          DataTable.updateRows(table, filtered);
        };
    filterControl.setOnChange(f -> applyFilter.run());
    applyFilter.run();

    var reviewCard = Ui.card(reviewHeader, table);
    report.getChildren().add(reviewCard);
    pageNodes.addAll(List.of(reportToggle, report));

    shell.setPage(pageNodes.toArray(Node[]::new));
  }

  private TableView<AnswerRecord> buildReviewTable() {
    var table =
        DataTable.configure(new TableView<AnswerRecord>(), "В этой категории примеров нет", 46);

    var numCol =
        DataTable.<AnswerRecord>column("№", r -> Integer.toString(r.question().number()), 68);
    var exprCol =
        DataTable.<AnswerRecord>column("Пример", r -> r.question().expression(), 115);
    var typeCol =
        DataTable.<AnswerRecord>column("Формат", r -> r.question().formatLabel(), 145);
    var userCol =
        DataTable.<AnswerRecord>column("Твой ответ", r -> Integer.toString(r.userAnswer()), 115);
    var rightCol =
        DataTable.<AnswerRecord>column(
            "Правильно", r -> Integer.toString(r.question().correctAnswer()), 115);
    var timeCol =
        DataTable.<AnswerRecord>column(
            "Время",
            r ->
                String.format(
                    Locale.forLanguageTag("ru"),
                    "%.1f с%s",
                    r.durationMillis() / 1000.0,
                    r.speedBonus() ? " ⚡" : ""),
            105);
    var statusCol =
        DataTable.<AnswerRecord>badgeColumn(
            "Итог",
            r -> r.correct() ? "Верно +" + r.xpEarned() : "Ошибка",
            r -> r.correct() ? StatusChip.Tone.SUCCESS : StatusChip.Tone.DANGER,
            135);

    table.getColumns().addAll(List.of(numCol, exprCol, typeCol, userCol, rightCol, timeCol, statusCol));

    DataTable.rowFill(table, r -> r.correct() ? null : "wrong");
    table.setRowFactory(
        ignored ->
            new TableRow<>() {
              @Override
              protected void updateItem(AnswerRecord item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().remove("row-danger");
                if (!empty && item != null && !item.correct()) {
                  getStyleClass().add("row-danger");
                }
              }
            });
    return table;
  }

  // =========================================================================
  // 4. Slide-over Drawer: Interactive Pythagoras Mastery Matrix & Achievements
  // =========================================================================

  public void openPythagorasAndBadgesDrawer() {
    List<String> headers = List.of("2", "3", "4", "5", "6", "7", "8", "9", "10");
    var heatmap = new HeatmapGrid(headers, headers);
    var trickCalloutBox = new VBox();

    for (int r = 0; r < 9; r++) {
      for (int c = 0; c < 9; c++) {
        int a = r + 2;
        int b = c + 2;
        double m = profile.cellMastery(a, b);
        String label = Integer.toString(a * b);
        String status =
            m >= 0.80 ? "Освоено!" : (m > 0.0 ? "Нужно закрепить" : "Ещё не тренировали");
        heatmap.setCell(
            r,
            c,
            new HeatmapGrid.CellData(
                label,
                m,
                a + " × " + b + " = " + (a * b) + " · " + status));
      }
    }

    heatmap.setOnCellClick(
        (r, c) -> {
          int a = r + 2;
          int b = c + 2;
          trickCalloutBox
              .getChildren()
              .setAll(
                  new Callout(
                      Callout.Tone.INFO,
                      a + " × " + b + " = " + (a * b),
                      MathCoach.explainTrick(a, b),
                      false));
        });
    trickCalloutBox
        .getChildren()
        .setAll(
            Ui.muted("Нажми на любую ячейку таблицы Пифагора, чтобы увидеть секрет запоминания!"));

    var badgesBox = new VBox(8);
    for (Achievement ach : Achievement.values()) {
      boolean has = profile.unlockedAchievements().contains(ach);
      var tile =
          new SelectableTile(
              (has ? "🏆 " : "🔒 ") + ach.title,
              ach.description,
              null);
      tile.setState(has ? SelectableTile.State.CORRECT : SelectableTile.State.DIMMED);
      tile.setLocked(true);
      badgesBox.getChildren().add(tile);
    }

    Drawer[] ref = new Drawer[1];
    var resetBtn =
        Ui.dangerButton(
            "Сбросить прогресс",
            () -> {
              if (ModalDialog.confirm(
                  stage,
                  "Сбросить весь прогресс?",
                  "Опыт, достижения и закрашенные ячейки таблицы Пифагора обнулятся.",
                  "Сбросить",
                  true)) {
                profile.resetProgress();
                ref[0].close();
                showStartScreen();
              }
            });
    var closeBtn = Ui.primaryButton("Закрыть", () -> ref[0].close());

    var content =
        Ui.column(
            14,
            buildHeroProfileCard(),
            Ui.sectionHeading(
                "Карта освоения таблицы 2–10",
                new StatusChip(
                    profile.masteredCellsCount() + " / 81", StatusChip.Tone.SUCCESS)),
            heatmap,
            trickCalloutBox,
            Ui.divider(),
            Ui.sectionHeading(
                "Коллекция наград",
                new StatusChip(
                    profile.unlockedAchievements().size() + " / " + Achievement.values().length,
                    StatusChip.Tone.WARNING)),
            badgesBox);
    content.setPadding(new Insets(2, 0, 8, 0));

    ref[0] =
        new Drawer(
            stage,
            "Таблица Пифагора и Награды",
            Drawer.Side.RIGHT,
            Math.min(520, Math.max(280, stage.getScene().getWidth() - 24)),
            content,
            resetBtn,
            closeBtn);
    ref[0].show();
  }

  private static String pluralQuestions(int count) {
    int last = count % 10;
    int tens = count % 100;
    if (tens >= 11 && tens <= 14) return "примеров";
    if (last == 1) return "пример";
    if (last >= 2 && last <= 4) return "примера";
    return "примеров";
  }
}
