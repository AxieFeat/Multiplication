package xyz.ax1e.multiplication.app;

import desk.ui.all.DeskKit;
import desk.ui.chart.Charts;
import desk.ui.chart.HeatmapGrid;
import desk.ui.control.ChipGroup;
import desk.ui.control.SegmentedControl;
import desk.ui.control.SelectableTile;
import desk.ui.control.display.AccordionPane;
import desk.ui.control.display.StatusChip;
import desk.ui.control.feedback.Callout;
import desk.ui.control.feedback.FeedbackBanner;
import desk.ui.control.feedback.SegmentedProgressBar;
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
  private List<Achievement> resultBadges;
  private SegmentedProgressBar progressBar;
  private boolean currentAnswered;
  private long questionStartedNanos;
  private Runnable activeAdvanceAction;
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
            "Таблица умножения",
            Icons.GEAR,
            "Мастерская Бипа");
    shell.setMaxContentWidth(920);

    answerEffects = new AnswerEffects(shell.overlayRoot(), profile);
    primaryStage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, e -> answerEffects.close());

    var scene = new Scene(shell, 1080, 800);
    DeskKit.init(scene, KidsTheme.INSTANCE, ColorMode.LIGHT);
    scene.getStylesheets().add(Objects.requireNonNull(
        KidsMultiplicationApp.class.getResource("workshop.css")).toExternalForm());
    scene.addEventFilter(KeyEvent.KEY_PRESSED, this::handleGlobalKeys);

    primaryStage.setTitle("Мастерская Бипа · Таблица умножения");
    try (var iconStream = KidsMultiplicationApp.class.getResourceAsStream("icon.png")) {
      if (iconStream != null) {
        primaryStage.getIcons().add(new javafx.scene.image.Image(iconStream));
      }
    } catch (Exception ignored) {
      // Optional window icon
    }
    primaryStage.setMinWidth(720);
    primaryStage.setMinHeight(620);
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

    var pythagorasBtn = Ui.iconButton(
        "Таблица Пифагора и награды", "openCollection", Icons.GRID, this::openPythagorasAndBadgesDrawer);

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
            "В мастерскую",
            Icons.CLOSE,
            () -> {
              boolean ok =
                  ModalDialog.confirm(
                      stage,
                      "Отложить сборку?",
                      "Этот раунд ещё не закончен. Если выйти, его очки не сохранятся.",
                      "В мастерскую",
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
    shell.setLocation("Мастерская Бипа");
    configureIdleHeader();

    var start = launchButton("Начать сборку");
    start.setDisable(selectedFactors.isEmpty());
    var setup = Ui.buttonWithIcon("Настройка сборки", Icons.SLIDERS, this::showSetupScreen);
    setup.setId("roundSetup");
    setup.setMinHeight(44);
    var sketch = new RobotBlueprint(5, 5, false);
    var label = Ui.label("БИП–01  /  ВИД СПЕРЕДИ", "workshop-kicker");
    var figure = Ui.column(8, sketch, label);
    figure.setAlignment(Pos.CENTER);
    var actions = new FlowPane(10, 8, start, setup);
    var intro = Ui.column(10, Ui.label("НАБОР ДЛЯ СБОРКИ   •   01", "workshop-kicker"),
        title("Собери Бипа!"),
        Ui.muted("У Бипа пять деталей. Решай примеры, и на верстаке появится настоящий робот."),
        Ui.label(roundSummary(), "workshop-note"), actions);
    intro.setAlignment(Pos.CENTER_LEFT);
    var bench = Ui.card(new ResponsiveColumns(figure, intro, 41, 540, 20));
    bench.getStyleClass().add("workshop-board");
    var collection = Ui.buttonWithIcon("Моя коллекция", Icons.GRID, this::openPythagorasAndBadgesDrawer);
    collection.setMinHeight(42);
    var rank = Ui.column(3, Ui.sectionTitle("Книжка мастера"),
        Ui.muted(profile.rank().title + "  ·  " + profile.totalXp() + " XP"));
    shell.setPage(bench, Ui.card(Ui.row(12, rank, Ui.spacer(), collection)));
  }

  private Button launchButton(String caption) {
    var button = Ui.primaryButton(caption, Icons.PLAY, this::launchRound);
    button.setId("launchRound");
    button.setMinHeight(48);
    return button;
  }

  private void launchRound() {
    if (selectedFactors.isEmpty()) return;
    startQuiz(MultiplicationQuiz.create(selectedDifficulty, selectedMode, selectedFactors,
        selectedCount, profile.weakCanonicalPairs()));
  }

  private String roundSummary() {
    if (selectedFactors.isEmpty()) return "Выбери числа в разделе «Настройка сборки».";
    return selectedMode.title + "  ·  " + selectedCount + " " + pluralQuestions(selectedCount)
        + "  ·  " + selectedDifficulty.title;
  }

  private void showSetupScreen() {
    answerEffects.clear();
    shell.setLocation("Настройка сборки");
    var back = Ui.buttonWithIcon("К верстаку", Icons.ARROW_LEFT, this::showStartScreen);
    var launch = launchButton("Начать сборку");
    var summary = Ui.muted("");
    Runnable refresh = () -> {
      launch.setDisable(selectedFactors.isEmpty());
      summary.setText(selectedFactors.isEmpty() ? "Выбери хотя бы одно число." : roundSummary());
    };

    var mode = new SegmentedControl<TrainingMode>().setEqualWidths(true);
    for (var item : TrainingMode.values()) mode.addOption(item, item.title);
    mode.setValue(selectedMode);
    var hint = Ui.muted(selectedMode.description);
    mode.setOnChange(item -> {
      selectedMode = item;
      hint.setText(item.description);
      refresh.run();
    });

    var factors = new VBox(4);
    Runnable rebuildFactors = () -> {
      var chips = new ChipGroup<Integer>(true);
      for (int n = selectedDifficulty.minFactor; n <= selectedDifficulty.maxFactor; n++) {
        chips.addChip(n, "×" + n, selectedFactors.contains(n));
      }
      chips.setOnSelectionChange(chosen -> {
        selectedFactors = new LinkedHashSet<>(chosen);
        refresh.run();
      });
      factors.getChildren().setAll(chips);
    };
    var level = new SegmentedControl<Difficulty>().setEqualWidths(true);
    for (var item : Difficulty.values()) level.addOption(item, item.title);
    level.setValue(selectedDifficulty);
    level.setOnChange(item -> {
      selectedDifficulty = item;
      selectedFactors = new LinkedHashSet<>(item.defaultFactors());
      rebuildFactors.run();
      refresh.run();
    });
    var count = new SegmentedControl<Integer>().setEqualWidths(true);
    for (int n : new int[]{5, 10, 15, 20}) count.addOption(n, Integer.toString(n));
    count.setValue(selectedCount);
    count.setOnChange(n -> {
      selectedCount = n;
      refresh.run();
    });
    var keys = new ToggleSwitch("Кнопки с цифрами на экране", showOnScreenKeyPad);
    keys.selectedProperty().addListener((o, old, on) -> showOnScreenKeyPad = on);
    rebuildFactors.run();
    refresh.run();
    var actions = new FlowPane(10, 8, launch, back);
    shell.setPage(Ui.pageHeading("Настройка сборки", "Можно изменить только то, что хочется."),
        Ui.card(Ui.sectionTitle("Как играть?"), mode, hint),
        Ui.card(Ui.sectionTitle("Сложность"), level, Ui.label("Числа для тренировки", "strong"), factors),
        Ui.card(Ui.sectionTitle("Сколько примеров?"), count, keys, summary, actions));
  }

  private static Label title(String text) {
    var label = Ui.label(text, "workshop-title");
    label.setWrapText(true);
    label.setMinHeight(Region.USE_PREF_SIZE);
    return label;
  }

  // =========================================================================
  // 2. Active Quiz Screen: Sequential Questions, Boss HP, Immediate Feedback
  // =========================================================================

  public void startQuiz(MultiplicationQuiz newQuiz) {
    this.quiz = newQuiz;
    resultBadges = null;
    this.progressBar = new SegmentedProgressBar(newQuiz.totalQuestions());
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

    shell.setLocation("Мастерская Бипа");
    configureQuizHeader();
    updateProgressBar(currentIndex);

    var pageNodes = new ArrayList<Node>();
    // The accessible chart names the current stage; color is not the only progress cue.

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
      var bossHeader = Ui.row(8, Ui.label("Испытание босса", "strong"), Ui.spacer(), bossHpLabel);
      pageNodes.add(Ui.card(bossHeader, bossHpBar));
    }

    var instruction = Ui.sectionTitle(question.type() == QuestionType.MULTIPLE_CHOICE
        ? "Выбери ответ" : "Введи ответ");
    var shortcut = Ui.muted(question.type() == QuestionType.MULTIPLE_CHOICE
        ? "Клавиши 1–" + question.options().size() : "Проверка: Enter");
    var metaRow = Ui.row(8, instruction, Ui.spacer(), shortcut);
    String counter = "Пример " + (currentIndex + 1) + " из " + quiz.totalQuestions();
    var streak = Ui.muted(streakSummary());
    var journey = new RobotBlueprint(currentIndex, quiz.totalQuestions(), true);
    var parts = Ui.label(journey.partsLabel(), "workshop-note");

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
    nextButton.setId("nextQuestion");
    nextButton.setMinHeight(46);
    nextButton.setMinWidth(210);
    nextButton.setDisable(true);
    nextButton.setVisible(false);
    nextButton.setManaged(false);

    var actionRow = new HBox(10, Ui.spacer(), nextButton);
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
          journey.setAssembly(quiz.answeredCount(), quiz.totalQuestions());
          parts.setText(journey.partsLabel());
          streak.setText(streakSummary());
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

    var counterLabel = Ui.label(counter, "workshop-kicker");
    var formula = Ui.column(4, counterLabel, expressionLabel, parts);
    formula.setAlignment(Pos.CENTER);
    var workbench = Ui.card(new ResponsiveColumns(journey, formula, 30, 390, 14));
    workbench.getStyleClass().add("workshop-board");
    pageNodes.add(workbench);
    var questionCard = Ui.card(metaRow);
    questionCard.getStyleClass().add("math-prompt-card");
    questionCard.setSpacing(16);

    if (question.type() == QuestionType.MULTIPLE_CHOICE) {
      var grid = buildMultipleChoiceGrid(question, feedbackBanner, onAfterAnswer);
      questionCard.getChildren().addAll(grid, feedbackBanner, actionRow);
    } else {
      var inputPane = buildTextInputPane(question, feedbackBanner, onAfterAnswer);
      questionCard.getChildren().addAll(inputPane, feedbackBanner, actionRow);
    }

    pageNodes.add(questionCard);
    pageNodes.add(new AccordionPane(true).addSection("Журнал деталей", Ui.column(5, progressBar, streak), false));
    shell.setPage(pageNodes.toArray(Node[]::new));
  }

  private String streakSummary() {
    return "Серия верных ответов: " + quiz.currentStreak()
        + (quiz.mode() == TrainingMode.BLITZ ? " · Бонус за ответ быстрее 3,5 секунды" : "");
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
      tile.setAccessibleText("Ответ " + value + ", клавиша " + (i + 1));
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
        return width <= 0 || width >= 600 ? 4 : 2;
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

  private HBox buildTextInputPane(
      Question question, FeedbackBanner feedbackBanner, Runnable onAfterAnswer) {
    var answerField = new AnswerInputField("Ответ...", 4);
    answerField.setMinWidth(230);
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
                ? "Введи ответ с клавиатуры\nили кнопками справа"
                : "Введи число и нажми Enter");
    tipLabel.setStyle("-fx-text-alignment: center;");

    var leftCol = new VBox(12, answerField, checkButton, tipLabel);
    leftCol.setAlignment(Pos.CENTER);
    leftCol.setMaxWidth(260);

    var container = new HBox(28, leftCol);
    container.setAlignment(Pos.CENTER);

    if (showOnScreenKeyPad) {
      var keypad = KeyPad.forAnswerField(answerField, submit);
      keypad.setMinWidth(232);
      keypad.setPrefWidth(240);
      keypad.setMaxWidth(248);
      keypadRef[0] = keypad;
      container.getChildren().add(keypad);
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
      banner.show(false, "Почти получилось! Запомни подсказку:", detail);
    }
  }

  private void updateProgressBar(int activeIndex) {
    var states = new ArrayList<SegmentedProgressBar.StepState>(quiz.totalQuestions());
    for (var answer : quiz.answers()) {
      states.add(
          answer.correct()
              ? SegmentedProgressBar.StepState.CORRECT
              : SegmentedProgressBar.StepState.WRONG);
    }
    progressBar.update(activeIndex, states);
  }

  // =========================================================================
  // 3. Results Screen: Stars, Unlocked Badges, Charts & Full Answer Review
  // =========================================================================

  public void showResultsScreen() {
    if (quiz == null || !quiz.isFinished()) return;
    answerEffects.clear();
    currentAnswered = false;
    activeAdvanceAction = null;
    activeShortcutActions.clear();

    if (resultBadges == null) resultBadges = profile.recordSession(quiz);
    renderResultOverview();
  }

  private void renderResultOverview() {
    answerEffects.clear();
    configureIdleHeader();
    shell.setLocation("Готовая модель");
    long correct = quiz.correctCount();
    int total = quiz.totalQuestions();
    var repeat = Ui.primaryButton("Собрать ещё раз", Icons.PLAY, this::launchRound);
    repeat.setMinHeight(46);
    repeat.setId("repeatRound");
    var menu = Ui.buttonWithIcon("К верстаку", Icons.HOME, this::showStartScreen);
    menu.setId("returnHome");
    var review = Ui.buttonWithIcon("Протокол сборки", Icons.LIST, this::renderResultDetails);
    review.setId("roundDetails");
    var actions = new FlowPane(9, 8);
    var missed = quiz.mistakes();
    if (!missed.isEmpty()) {
      var practice = Ui.primaryButton("Повторить трудные (" + missed.size() + ")", Icons.REFRESH,
          () -> startQuiz(MultiplicationQuiz.fromMistakes(quiz.difficulty(), quiz.mode(), missed)));
      practice.setId("practiceMistakes");
      repeat.getStyleClass().remove("primary");
      actions.getChildren().add(practice);
    }
    actions.getChildren().addAll(repeat, menu);
    String summary = "Верно: " + correct + " из " + total + "  ·  +" + quiz.totalXpEarned() + " XP";
    String badgeLine = resultBadges.isEmpty() ? "Звание: " + profile.rank().title
        : "Новая награда: " + String.join(", ", resultBadges.stream().map(b -> b.title).toList());
    var model = new RobotBlueprint(total, total, false);
    var report = Ui.column(9, Ui.label("ПАСПОРТ МОДЕЛИ   •   БИП–01", "workshop-kicker"),
        title("Бип собран!"), Ui.sectionTitle(summary), Ui.muted(badgeLine), actions);
    report.setAlignment(Pos.CENTER_LEFT);
    var board = Ui.card(new ResponsiveColumns(model, report, 38, 540, 20));
    board.getStyleClass().add("workshop-board");
    shell.setPage(board, Ui.card(Ui.row(8, Ui.muted("Посмотреть каждый пример"), Ui.spacer(), review)));
  }

  private void renderResultDetails() {
    var newBadges = resultBadges;

    shell.setLocation("Протокол сборки");
    configureIdleHeader();

    long total = quiz.totalQuestions();
    long correct = quiz.correctCount();
    long wrong = quiz.wrongCount();
    double accuracy = quiz.accuracyPercent();
    double avgSeconds = quiz.averageSeconds();
    int starsCount = MathCoach.starsForAccuracy(accuracy, wrong == 0);

    var back = Ui.buttonWithIcon("К итогу", Icons.ARROW_LEFT, this::renderResultOverview);
    back.setId("resultOverview");
    var heading = Ui.pageHeading("Протокол сборки",
        quiz.mode().title + " · " + quiz.difficulty().title + " · " + total + " " + pluralQuestions((int) total),
        back);

    var pageNodes = new ArrayList<Node>();
    pageNodes.add(heading);

    // Stars & Rank reward banner card
    var starsWidget = new RatingControl(3, starsCount, true);
    var rewardRow =
        new HBox(
            14,
            starsWidget,
            new StatusChip("+" + quiz.totalXpEarned() + " XP", StatusChip.Tone.SUCCESS, Icons.STAR),
            new StatusChip(
                "Лучшая серия: ×" + quiz.bestStreak(), StatusChip.Tone.WARNING, Icons.FLAME),
            Ui.spacer(),
            Ui.label("Текущее звание: " + profile.rank().title, "strong"));
    rewardRow.setAlignment(Pos.CENTER_LEFT);
    pageNodes.add(Ui.card(rewardRow));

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
    pageNodes.add(metricsRow);

    // Filterable Review Table
    var filterControl = new SegmentedControl<ReviewFilter>();
    filterControl.addOption(ReviewFilter.ALL, "Все", Long.toString(total));
    filterControl.addOption(ReviewFilter.WRONG, "Ошибки", Long.toString(wrong));
    filterControl.addOption(ReviewFilter.CORRECT, "Верные", Long.toString(correct));

    var reviewHeader =
        new HBox(12, Ui.sectionTitle("Разбор каждого примера"), Ui.spacer(), filterControl);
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
    pageNodes.add(reviewCard);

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

    var rankProgress = new ProgressBar(profile.progressToNextRank());
    rankProgress.setMaxWidth(Double.MAX_VALUE);
    var rank = profile.rank();
    var rankCard = Ui.card(
        Ui.sectionTitle("Уровень " + rank.level + " · " + rank.title), rankProgress,
        Ui.muted(rank.next() == null ? "Достигнут высший уровень!" :
            "До следующего звания: " + profile.xpToNextRank() + " XP"),
        Ui.muted("Лучшая серия: " + profile.bestStreak()));
    var content =
        Ui.column(
            14,
            rankCard,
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
            520,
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
