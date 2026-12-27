package xyz.ax1e.multiplication.app;

import desk.ui.all.DeskKit;
import desk.ui.chart.Charts;
import desk.ui.chart.HeatmapGrid;
import desk.ui.control.ChipGroup;
import desk.ui.control.SegmentedControl;
import desk.ui.control.SelectableTile;
import desk.ui.control.display.Avatar;
import desk.ui.control.display.StatusChip;
import desk.ui.control.feedback.Callout;
import desk.ui.control.feedback.FeedbackBanner;
import desk.ui.control.input.AnswerInputField;
import desk.ui.control.input.KeyPad;
import desk.ui.control.input.RatingControl;
import desk.ui.control.input.ToggleSwitch;
import desk.ui.control.overlay.Drawer;
import desk.ui.control.overlay.ModalDialog;
import desk.ui.control.overlay.Popover;
import desk.ui.core.Ui;
import desk.ui.data.DataTable;
import desk.ui.i18n.DeskI18n;
import desk.ui.icon.Icons;
import desk.ui.layout.ResponsiveColumns;
import desk.ui.layout.ResponsiveGrid;
import desk.ui.layout.WorkspaceShell;
import desk.ui.theme.ColorMode;
import desk.ui.theme.DeskThemeManager;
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
import java.util.function.Supplier;

/**
 * Multiplication practice in a candy shop, built on DeskUI.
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

  private Design design = Design.CANDY;
  private Stage stage;
  private WorkspaceShell shell;
  private Button colorModeButton;
  private AnswerEffects answerEffects;
  private PlayerProfile profile;

  public KidsMultiplicationApp() {}

  KidsMultiplicationApp(PlayerProfile customProfile) {
    this.profile = customProfile;
  }

  // Setup preferences
  private Difficulty selectedDifficulty = Difficulty.MEDIUM;
  private TrainingMode selectedMode = TrainingMode.CLASSIC;
  private int selectedCount = 15;
  private Set<Integer> selectedFactors = new LinkedHashSet<>(Difficulty.MEDIUM.defaultFactors());
  private boolean showOnScreenKeyPad = true;

  // Active quiz state
  private MultiplicationQuiz quiz;
  private List<Achievement> sessionBadges;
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
            "Конфетная лавка",
            Icons.STAR,
            "Тренажёр таблицы умножения");
    shell.setMaxContentWidth(CandyPages.WIDTH);
    shell.getContentContainer().setAlignment(Pos.CENTER);
    shell.getContentContainer().setMinHeight(Region.USE_PREF_SIZE);
    shell.getPageScroll().setFitToHeight(true);
    colorModeButton = shell.addColorModeToggle();

    answerEffects = new AnswerEffects(shell.overlayRoot(), profile);
    colorModeButton.addEventFilter(javafx.event.ActionEvent.ACTION, e -> answerEffects.play(UiCue.LAMP));
    primaryStage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, e -> answerEffects.close());

    var scene = new Scene(shell, 1080, 800);
    DeskKit.init(scene, CandyPages.THEME, ColorMode.LIGHT);
    scene.getStylesheets().add(Objects.requireNonNull(
        getClass().getResource("actions.css")).toExternalForm());
    scene.getStylesheets().add(designStylesheet());
    var compact = javafx.css.PseudoClass.getPseudoClass("short-window");
    var laptop = javafx.css.PseudoClass.getPseudoClass("laptop");
    scene.heightProperty().addListener((o, old, h) -> {
      shell.pseudoClassStateChanged(compact, h.doubleValue() < 680);
      shell.pseudoClassStateChanged(laptop, h.doubleValue() < 710);
    });
    scene.addEventFilter(KeyEvent.KEY_PRESSED, this::handleGlobalKeys);

    primaryStage.setTitle("Конфетная лавка · Таблица умножения");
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

  private void showPage(Node... items) {
    // Keep the content centred even though the shell reserves extra space below a page.
    var page = new VBox(12, items);
    var padding = shell.getContentContainer().getPadding();
    VBox.setMargin(page, new Insets(12 - padding.getTop(), 0, 12 - padding.getBottom(), 0));
    shell.setPage(page);
  }

  private void configureIdleHeader() {
    shell.setDecorativeGridVisible(true);
    shell.getStyleClass().remove("playing");
    shell.getHeaderActions().getChildren().clear();

    var pythagorasBtn =
        Ui.buttonWithIcon("Моя таблица", Icons.GRID,
            this::openPythagorasAndBadgesDrawer);
    pythagorasBtn.setId("openProgress");
    answerEffects.tapOn(pythagorasBtn);

    shell.getHeaderActions().getChildren().addAll(pythagorasBtn, designButton());
    shell.getHeaderActions().getChildren().add(answerEffects.settingsButton(stage));
    shell.getHeaderActions().getChildren().add(colorModeButton);
  }

  private Button designButton() {
    var options = Ui.column(6);
    var menu = new Popover(options);
    for (Design choice : Design.values()) {
      options.getChildren().add(designOption(menu, choice));
    }

    var button = Ui.iconButton("Выбрать дизайн", "toggleLook", Icons.SPARKLES, null);
    answerEffects.tapOn(button);
    button.setOnAction(event -> menu.toggle(button));
    return button;
  }

  private Button designOption(Popover menu, Design choice) {
    String name = choice.label;
    boolean active = design == choice;
    var option = active
        ? Ui.primaryButton(name, Icons.CHECK, menu::hide)
        : Ui.button(name, () -> {
          menu.hide();
          switchDesign(choice);
        });
    option.setAccessibleText(active ? name + ", текущий дизайн" : name);
    answerEffects.tapOn(option);
    option.setMaxWidth(Double.MAX_VALUE);
    return option;
  }

  private void switchDesign(Design choice) {
    var scene = stage.getScene();
    scene.getStylesheets().remove(designStylesheet());
    design = choice;
    answerEffects.setDesign(design);
    DeskThemeManager.setTheme(design.theme);
    scene.getStylesheets().add(designStylesheet());
    String title = design.title;
    shell.setAppTitle(title);
    shell.setFooterText(design == Design.OCEAN
        ? "Клуб подводных исследователей  ·  Таблица умножения" : "Тренажёр таблицы умножения");
    var mark = (StackPane) shell.lookup(".header-brand .brand-mark");
    mark.getChildren().setAll(Icons.of(design == Design.OCEAN ? Icons.COMPASS : Icons.STAR));
    stage.setTitle(title + " · Таблица умножения");
    shell.setMaxContentWidth(design == Design.CANDY ? CandyPages.WIDTH : 990);
    if (quiz != null && quiz.isFinished()) showResultsScreen();
    else showStartScreen();
  }

  private String designStylesheet() {
    return Objects.requireNonNull(
        getClass().getResource(design.css)).toExternalForm();
  }

  private void configureQuizHeader() {
    shell.setDecorativeGridVisible(design == Design.OCEAN);
    if (!shell.getStyleClass().contains("playing")) shell.getStyleClass().add("playing");
    shell.getHeaderActions().getChildren().clear();
    var abortButton =
        Ui.buttonWithIcon(
            "В меню",
            Icons.CLOSE,
            () -> {
              boolean ok =
                  ModalDialog.confirm(
                      stage,
                      design.exit,
                      "Текущий раунд ещё не закончен. Если выйти сейчас, очки за этот раунд не сохранятся.",
                      "Выйти в меню",
                      true);
              if (ok) showStartScreen();
            });
    abortButton.addEventFilter(javafx.event.ActionEvent.ACTION, e -> answerEffects.play(UiCue.menu(design)));
    shell.getHeaderActions().getChildren().add(abortButton);
    shell.getHeaderActions().getChildren().add(answerEffects.settingsButton(stage));
    shell.getHeaderActions().getChildren().add(colorModeButton);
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

    // 2. Mission Mode Selection (Classic, Blitz, Boss)
    Map<TrainingMode, SelectableTile> modeTiles = new LinkedHashMap<>();
    String[] modeIcons = {Icons.BOOK, Icons.FLAME, Icons.TROPHY};
    var summaryHint = Ui.label("", "round-summary");
    summaryHint.setWrapText(true);

    Runnable[] refreshUi = new Runnable[1];

    int mIdx = 0;
    for (var mode : TrainingMode.values()) {
      var tile =
          new SelectableTile(mode.title, switch (mode) {
                case CLASSIC -> "Решай в своём темпе";
                case BLITZ -> "Бонус за быстрый ответ";
                case BOSS -> "Верный ответ ослабляет босса";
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
            Ui.sectionTitle("Как играем?"),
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
                      "Какие таблицы повторим?",
                      "muted"),
                  chips);
        };

    for (var diff : Difficulty.values()) {
      var tile =
          new SelectableTile(
              diff.title + " · " + diff.rangeLabel,
              diff.minChoiceCount == diff.maxChoiceCount ? diff.minChoiceCount + " карточки" :
                  diff.minChoiceCount + " или " + diff.maxChoiceCount + " карточек",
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
            Ui.sectionTitle("Числа и сложность"),
            difficultyGrid,
            Ui.divider(),
            factorChipsWrapper);

    // 4. Question Count + Launch Bar
    var countControl = new SegmentedControl<Integer>().setEqualWidths(true);
    for (int count : new int[] {5, 10, 15, 20}) {
      countControl.addOption(count, count + " " + pluralQuestions(count));
    }
    countControl.setValue(selectedCount);
    countControl.setOnChange(
        count -> {
          selectedCount = count;
          refreshUi[0].run();
        });

    var keypadToggle =
        new ToggleSwitch("Клавиатура на экране", showOnScreenKeyPad);
    keypadToggle
        .selectedProperty()
        .addListener((o, a, val) -> showOnScreenKeyPad = val);

    var startButton = Ui.primaryButton(design.start, Icons.PLAY, launchMission);
    startButton.setId("startRound");
    startButton.getStyleClass().add("shop-action");

    var launchRow = new FlowPane(16, 8, keypadToggle,
        Ui.primaryButton(design.start, Icons.PLAY, launchMission));
    launchRow.setAlignment(Pos.CENTER);
    var countSection = Ui.card(Ui.sectionTitle("Сколько примеров?"), countControl, launchRow);

    // Keep the factor chips outside these action filters, including when rebuilt.
    answerEffects.tapOn(modeGrid, difficultyGrid, countControl, launchRow, startButton);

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
          summaryHint.setText(selectedCount + " " + pluralQuestions(selectedCount) + "  ·  "
              + factorsText + "  ·  " + selectedMode.title);
        };

    rebuildFactorChips.run();
    refreshUi[0].run();

    showPage(
        switch (design) {
          case CANDY -> CandyPages.cover(summaryHint, startButton);
          case JUNGLE -> JunglePages.cover(summaryHint, startButton);
          case OCEAN -> OceanPages.cover(summaryHint, startButton);
        },
        disclosure("showSetup", "Настроить игру",
            () -> Ui.column(12, modeSection, difficultySection, countSection)),
        disclosure("showProfile", "Мой уровень", this::buildHeroProfileCard));
  }

  /** A keyboard-operable disclosure; expensive tables and charts are built only when requested. */
  private Node disclosure(String id, String title, Supplier<Node> content) {
    var toggle = Ui.buttonWithIcon(title, Icons.CHEVRON_RIGHT, null);
    toggle.setMaxWidth(Double.MAX_VALUE);
    toggle.setAlignment(Pos.CENTER_LEFT);
    toggle.setId(id);
    toggle.setAccessibleText(title);
    toggle.setAccessibleHelp("Развернуть");
    toggle.getStyleClass().add("shop-disclosure");
    boolean oceanHome = design == Design.OCEAN && quiz == null;
    var box = new VBox(8, oceanHome ? OceanPages.glassButton(toggle) : toggle);
    answerEffects.tapOn(toggle);
    toggle.setOnAction(event -> {
      if (box.getChildren().size() == 1) box.getChildren().add(content.get());
      else {
        var body = box.getChildren().get(1);
        body.setManaged(!body.isManaged());
        body.setVisible(body.isManaged());
      }
      boolean expanded = box.getChildren().get(1).isManaged();
      toggle.setGraphic(Icons.of(expanded ? Icons.CHEVRON_DOWN : Icons.CHEVRON_RIGHT));
      toggle.setAccessibleHelp(expanded ? "Свернуть" : "Развернуть");
      if (expanded) {
        shell.applyCss();
        shell.layout();
        var scroll = shell.getPageScroll();
        var page = scroll.getContent();
        double distance = page.getLayoutBounds().getHeight() - scroll.getViewportBounds().getHeight();
        var bounds = page.sceneToLocal(toggle.localToScene(toggle.getLayoutBounds()));
        if (distance > 0) scroll.setVvalue(Math.clamp((bounds.getMinY() - 12) / distance, 0, 1));
      }
    });
    return box;
  }

  private Node buildHeroProfileCard() {
    var rank = profile.rank();
    var nextRank = rank.next();
    var avatar = Avatar.ofIcon(Icons.STAR, 45, true);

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

    var topRow = new HBox(16, avatar, progressCol);
    topRow.setAlignment(Pos.CENTER_LEFT);

    return Ui.card(topRow, chipsCol);
  }

  // =========================================================================
  // 2. Active Quiz Screen: Sequential Questions, Boss HP, Immediate Feedback
  // =========================================================================

  public void startQuiz(MultiplicationQuiz newQuiz) {
    if (this.quiz != newQuiz) sessionBadges = null;
    this.quiz = newQuiz;
    if (!quiz.isFinished()) configureQuizHeader();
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
    VBox card;
    Runnable updateProgress;
    if (design != Design.CANDY) {
      var trail = new RoundTrail(quiz, design == Design.OCEAN);
      card = Ui.card(trail);
      card.setId("quizCard");
      card.getStyleClass().add("field-answers");
      if (design == Design.OCEAN) OceanPages.addSurface(card);
      updateProgress = () -> trail.update(quiz);
    } else {
      var order = new CandyPages.Order(quiz);
      card = CandyPages.card("quizCard");
      card.getChildren().add(order);
      updateProgress = () -> order.answered(quiz);
    }

    var feedbackBanner = new FeedbackBanner();

    boolean isLast = question.number() == quiz.totalQuestions();
    var nextButton =
        Ui.primaryButton(
            isLast ? "Посмотреть итог" : "Следующий пример", this::showCurrentQuestion);
    nextButton.setId("nextQuestion");
    nextButton.setGraphic(Icons.of(Icons.ARROW_RIGHT));
    nextButton.setContentDisplay(ContentDisplay.RIGHT);
    nextButton.setGraphicTextGap(8);
    nextButton.getStyleClass().add("shop-action");
    nextButton.setVisible(false);
    nextButton.managedProperty().bind(nextButton.visibleProperty());

    Runnable onAfterAnswer =
        () -> {
          updateProgress.run();
          nextButton.setVisible(true);
          activeAdvanceAction = nextButton::fire;
          Platform.runLater(() -> {
            if (nextButton.getScene() != null) nextButton.requestFocus();
          });
        };

    var answers = question.type() == QuestionType.MULTIPLE_CHOICE
        ? buildMultipleChoiceGrid(question, feedbackBanner, onAfterAnswer)
        : buildTextInputPane(question, feedbackBanner, onAfterAnswer);
    card.getChildren().addAll(answers, feedbackBanner);
    if (design == Design.CANDY) {
      card.getChildren().add(nextButton);
    } else {
      var nextRow = new StackPane(nextButton);
      nextRow.managedProperty().bind(nextButton.visibleProperty());
      nextRow.visibleProperty().bind(nextButton.visibleProperty());
      card.getChildren().add(nextRow);
    }
    showPage(card);
    answerEffects.prepare(card);
  }

  private Node buildMultipleChoiceGrid(
      Question question, FeedbackBanner feedbackBanner, Runnable onAfterAnswer) {
    Map<Integer, SelectableTile> tiles = new LinkedHashMap<>();
    var options = question.options();
    var tileList = new ArrayList<Node>(options.size());

    for (int i = 0; i < options.size(); i++) {
      int value = options.get(i);
      var tile = SelectableTile.choice(Integer.toString(value), Integer.toString(i + 1), null);
      if (design == Design.CANDY) CandyPages.decorate(tile, i);
      tile.setAccessibleText("Ответ " + value + ". Клавиша " + (i + 1));
      if (options.size() == 8) tile.getStyleClass().add("small-choice");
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
      if (width > 0 && width < 310) return 1;
      return width <= 0 || width >= 584 ? 4 : 2;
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
            keypadRef[0].setVisible(false);
            keypadRef[0].setManaged(false);
          }

          showAnswerFeedback(feedbackBanner, question, record);
          onAfterAnswer.run();
        };

    checkButton.setOnAction(e -> submit.run());
    answerField.setOnSubmit(submit);

    var leftCol = new VBox(12, answerField, checkButton);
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
              + (record.speedBonus() ? "  ·  Бонус за скорость!" : "");
      banner.show(true, MathCoach.praiseTitle(record.streakAfter(), record.speedBonus()), detail);
    } else {
      banner.show(false, "Правильный ответ  ·  " + question.solved(),
          MathCoach.explainTrick(question.left(), question.right()));
    }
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

    boolean firstVisit = sessionBadges == null;
    if (firstVisit) sessionBadges = profile.recordSession(quiz);
    List<Achievement> newBadges = sessionBadges;

    configureIdleHeader();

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
              "Повторить сложные (" + mistakes.size() + ")",
              Icons.PLAY,
              () -> startQuiz(MultiplicationQuiz.fromMistakes(quiz.difficulty(), quiz.mode(), mistakes)));
      answerEffects.tapOn(retryMistakes);
      actions.add(retryMistakes);
    } else {
      retrySame.getStyleClass().add("primary");
    }
    answerEffects.tapOn(retrySame);
    toMenu.addEventFilter(javafx.event.ActionEvent.ACTION, e -> answerEffects.play(UiCue.menu(design)));
    actions.add(retrySame);
    actions.add(toMenu);

    showPage(switch (design) {
          case CANDY -> CandyPages.result(quiz, actions);
          case JUNGLE -> JunglePages.result(quiz, actions);
          case OCEAN -> OceanPages.result(quiz, actions);
        },
        disclosure("showReview", "Мои ответы", this::buildReviewCard),
        disclosure("showDetails", "Подробности и награды", () -> buildSessionDetails(newBadges)));
    if (firstVisit) answerEffects.play(UiCue.result(design));
  }

  private Node buildSessionDetails(List<Achievement> newBadges) {
    long total = quiz.totalQuestions();
    long correct = quiz.correctCount();
    long wrong = quiz.wrongCount();
    double accuracy = quiz.accuracyPercent();
    var stars = new RatingControl(3, MathCoach.starsForAccuracy(accuracy, wrong == 0), true);
    var reward = new FlowPane(12, 8, stars,
        new StatusChip("Лучшая серия: " + quiz.bestStreak(), StatusChip.Tone.WARNING, Icons.FLAME),
        Ui.label("Звание: " + profile.rank().title, "strong"));
    reward.setAlignment(Pos.CENTER_LEFT);
    var details = Ui.column(12, Ui.card(reward));
    if (!newBadges.isEmpty()) {
      String names = String.join(", ", newBadges.stream().map(b -> "«" + b.title + "»").toList());
      details.getChildren().add(new Callout(Callout.Tone.SUCCESS, "Новые награды", names, false));
    }
    var color = accuracy >= 80 ? Charts.green() : (accuracy >= 50 ? Charts.amber() : Charts.red());
    var ring = Charts.ringCard("Верные ответы", correct, total, color);
    var top = new ResponsiveColumns(Charts.statCard("Верно", Long.toString(correct), null),
        Charts.statCard("Повторить", Long.toString(wrong), null), 50, 240, 14);
    var bottom = new ResponsiveColumns(Charts.statCard("Среднее время",
            String.format(Locale.forLanguageTag("ru"), "%.1f с", quiz.averageSeconds()), null),
        Charts.statCard("Быстрые ответы", Long.toString(quiz.speedBonusCount()), null), 50, 240, 14);
    VBox.setVgrow(top, Priority.ALWAYS);
    VBox.setVgrow(bottom, Priority.ALWAYS);
    var metrics = new VBox(14, top, bottom);
    metrics.setMaxHeight(Double.MAX_VALUE);
    details.getChildren().add(new ResponsiveColumns(ring, metrics, 36, 620, 14));
    return details;
  }

  private Node buildReviewCard() {
    var filter = new SegmentedControl<ReviewFilter>();
    filter.addOption(ReviewFilter.ALL, "Все", Integer.toString(quiz.totalQuestions()));
    filter.addOption(ReviewFilter.WRONG, "Повторить", Long.toString(quiz.wrongCount()));
    filter.addOption(ReviewFilter.CORRECT, "Верные", Long.toString(quiz.correctCount()));
    var table = buildReviewTable();
    Runnable apply = () -> DataTable.updateRows(table, quiz.answers().stream()
        .filter(a -> switch (filter.getValue()) {
          case ALL -> true;
          case WRONG -> !a.correct();
          case CORRECT -> a.correct();
        }).toList());
    filter.setOnChange(f -> apply.run());
    apply.run();
    return Ui.card(filter, table);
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
