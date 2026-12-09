# AGENTS_CONSUMER.md — Инструкция для AI-агентов по созданию приложений НА БАЗЕ DeskUI 2.0

> **Назначение документа**: Скопируй этот файл как `AGENTS.md` (или `CLAUDE.md` / `.cursorrules`) в корень **клиентского приложения**, использующего библиотеку **DeskUI 2.0**.
> *(Если ты разрабатываешь или расширяешь **сам UI Kit DeskUI**, читай корневой [../AGENTS.md](../AGENTS.md))*.

---

## 1. Философия и золотые правила DeskUI (Читать в первую очередь!)

1. **Никакого FXML и сырых системных окон (`Alert`, `Stage`-диалогов)**:
   * Весь интерфейс строится декларативно и лаконично в Java/Kotlin через фабрику `Ui`, компоненты `desk.ui.*` и адаптивные контейнеры (`WorkspaceShell`, `ResponsiveGrid`, `ResponsiveColumns`).
   * Вместо `javafx.scene.control.Alert` или создания новых `Stage` **всегда** используй встроенные в сцену оверлеи: `ModalDialog`, `Drawer`, `Popover`, `CommandPalette` и `shell.showToast(...)`. Они работают внутри `OverlayHost` (например, `WorkspaceShell`), имеют вуаль, ловушку фокуса, плавные анимации и автоматически наследуют активную тему.
2. **Никогда не хардкодь HEX-цвета и шрифты в коде экранов**:
   * Приложение на DeskUI обязано одинаково безупречно выглядеть в **Light Mode**, **Dark Mode**, строгой корпоративной теме **`StudioTheme`** и радикально иной детской игровой теме **`KidsTheme`** (шрифт Nunito, 3D-кнопки, крупные скругления).
   * В CSS используй **только** семантические токены `-desk-*` (например, `-desk-surface`, `-desk-ink`, `-desk-rule`, `-desk-accent`).
   * Если рисуешь на `Canvas` или создаёшь `Shape`, бери цвета из `DeskThemeManager.palette()` и подписывайся на `DeskThemeManager.revisionProperty()` для перерисовки при смене темы!
3. **Точка входа (JavaFX 21+ Launcher Pattern)**:
   * Всегда создавай отдельный класс-лаунчер (`Launcher`), не наследующий `javafx.application.Application`, который вызывает `Application.launch(MyApp.class, args)`. Это гарантирует запуск без ошибок модульного пути JVM из IDE, Gradle и fat-JAR.
4. **Адаптивность вместо фиксированных `prefWidth` / `HBox` на весь экран**:
   * Для карточек KPI, плиток выбора и сеток используй `ResponsiveGrid(minColumnWidth, maxColumns, nodes...)`.
   * Для двухколоночных разворотов (форма + превью, контент + инспектор) используй `ResponsiveColumns(left, right, leftPercent, breakpointPx, gap)`. На узком окне колонки автоматически сложатся вертикально без обрезки текста!

---

## 2. Карта модулей и пакетов (Zero Split Packages)

Подключение в `build.gradle.kts` потребителя:
```kotlin
dependencies {
    // Рекомендуемый вариант — весь UI Kit + темы одной зависимостью:
    implementation("desk.ui:deskui-all:2.0.0")
}
```
Либо гранулярно по модулям:

| Модуль Gradle | Пакеты | Что внутри |
|---|---|---|
| `deskui-core` | `desk.ui.core`<br>`desk.ui.theme`<br>`desk.ui.icon`<br>`desk.ui.i18n`<br>`desk.ui.util` | `Ui`, `DeskTheme`, `DeskThemeManager`, `StudioTheme`, `CustomDeskTheme`, `ColorMode`, `ThemePalette`, `MotionProfile`, `BackdropRenderer`, `Icons` (54 SVG), `DeskI18n`, `OverlayHost`, `RoundedCorners`, `SmoothPageScroll`, `SmoothListScroll`, `SearchHighlight`, `Validators`, `FxAnimations` |
| `deskui-controls` | `desk.ui.control`<br>`desk.ui.control.input`<br>`desk.ui.control.date`<br>`desk.ui.control.display`<br>`desk.ui.control.feedback`<br>`desk.ui.control.overlay` | `SegmentedControl`, `SelectableTile`, `SplitActionButton`, `ChipGroup`, `FormField`, `SearchBar`, `PasswordInputField`, `NumberSpinnerField`, `AnswerInputField`, `KeyPad`, `ToggleSwitch`, `SliderField`, `TagInputField`, `RatingControl`, `DateRangePicker`, `StatusChip`, `Avatar`, `Badge`, `KeyValueList`, `EmptyState`, `AccordionPane`, `TimelineView`, `FeedbackBanner`, `Callout`, `SegmentedProgressBar`, `StepIndicator`, `ProgressRing`, `Skeletons`, `CursorHint`, `ModalDialog`, `Drawer`, `Popover`, `CommandPalette` |
| `deskui-layout` | `desk.ui.layout` | `WorkspaceShell`, `ResponsiveColumns`, `ResponsiveGrid`, `TabStrip`, `Breadcrumbs` |
| `deskui-data` | `desk.ui.data` | `DataTable`, `PaginationBar` |
| `deskui-charts` | `desk.ui.chart` | `Charts` (`TrendPlot`, `TimePoint`, `Segment`, `BarRow`), `Sparkline`, `HeatmapGrid` |
| `deskui-theme-kids` | `desk.ui.theme.kids` | `KidsTheme` (игровой стиль 10+ со шрифтом Nunito, Light & Dark) |
| `deskui-all` | `desk.ui.all` | `DeskKit` (`DeskKit.init(...)`, `DeskKit.NORDIC_THEME`) |

> **ВНИМАНИЕ**: Старого плоского пакета `desk.ui.*` (из версии 1.0) больше не существует. Всегда импортируй классы из их доменных пакетов (например, `desk.ui.core.Ui`, `desk.ui.layout.WorkspaceShell`).

---

## 3. Быстрый шаблон приложения (Canonical App Blueprint)

### 3.1. Приложение с боковой навигацией (Multi-Page App)
```java
package app;

import desk.ui.all.DeskKit;
import desk.ui.control.overlay.CommandPalette;
import desk.ui.core.Ui;
import desk.ui.icon.Icons;
import desk.ui.layout.WorkspaceShell;
import desk.ui.theme.ColorMode;
import desk.ui.theme.StudioTheme;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.stage.Stage;

public final class MyDeskApp extends Application {
    @Override
    public void start(Stage stage) {
        // 1. Создаём оболочку (с кнопкой обновления данных или null, если она не нужна)
        var shell = new WorkspaceShell("MyProduct", Icons.BRAND, "MyProduct v1.0", this::reloadData);

        // 2. Добавляем переключатель Светлой/Тёмной темы в правую часть шапки одной строкой
        shell.addColorModeToggle();

        // 3. Регистрируем навигацию в сайдбаре
        shell.addGroup("ОСНОВНОЕ");
        Button[] homeBtn = new Button[1];
        homeBtn[0] = shell.addLink("Дашборд", "navHome", Icons.HOME, () -> {
            shell.setActiveLink(homeBtn[0]);
            shell.setLocation("Дашборд");
            shell.setPage(
                Ui.pageHeading("Дашборд", "Сводка ключевых показателей системы"),
                Ui.card(Ui.sectionTitle("Добро пожаловать"), Ui.muted("Контент страницы..."))
            );
        });

        // 4. Создаём сцену и подключаем DeskKit (автоматически регистрирует темы и следит за сменой)
        var scene = new Scene(shell, 1280, 820);
        DeskKit.init(scene, StudioTheme.INSTANCE, ColorMode.LIGHT);

        // 5. Опционально: подключаем глобальную палитру команд Ctrl+K
        new CommandPalette()
            .addCommand("Перейти на Дашборд", "Главный экран", Icons.HOME, "G H", homeBtn[0]::fire)
            .installShortcut(scene);

        homeBtn[0].fire(); // Открываем стартовую страницу
        stage.setTitle("MyProduct");
        stage.setScene(scene);
        stage.show();
    }

    private void reloadData() {}
}
```

### 3.2. Фокусное однопоточное приложение без сайдбара (Тренажёр, Мастер, Утилита)
```java
var shell = WorkspaceShell.minimal("Таблица умножения", Icons.ROCKET, "Учебный тренажёр");
shell.setMaxContentWidth(960); // Ограничивает ширину контента по центру для удобного чтения
shell.addColorModeToggle();

var scene = new Scene(shell, 1080, 760);
// Включаем детскую аркадную тему (10+) сразу при старте:
DeskKit.init(scene, desk.ui.theme.kids.KidsTheme.INSTANCE, ColorMode.LIGHT);
```

---

## 4. Система тем, Dark/Light Mode и радикальная кастомизация

### 4.1. Управление темами в рантайме (`DeskThemeManager`)
Все вызовы мгновенно обновляют CSS, классы корня (`.theme-<id>`, `.mode-light` / `.mode-dark`), фон `Scene` и перерисовывают все `Canvas`-компоненты без пересоздания экранов:

```java
DeskThemeManager.apply(scene);

// Переключение Светлой / Тёмной темы из коробки:
DeskThemeManager.setColorMode(ColorMode.DARK);
DeskThemeManager.setColorMode(ColorMode.LIGHT);
DeskThemeManager.toggleColorMode();
boolean dark = DeskThemeManager.isDark();

// Кардинальная смена визуального языка:
DeskThemeManager.setTheme(StudioTheme.INSTANCE); // Строгий инженерный SaaS
DeskThemeManager.setTheme(KidsTheme.INSTANCE);   // Детский игровой интерфейс (10 лет)
DeskThemeManager.setTheme(DeskKit.NORDIC_THEME); // Спокойный скандинавский изумрудный

// Динамическая перекраска акцентного цвета поверх любой темы (или null для сброса):
DeskThemeManager.setAccentOverride(Color.web("#7c3aed"));
DeskThemeManager.setAccentOverride(null);
```

### 4.2. Когда какую встроенную тему выбирать
* **`StudioTheme.INSTANCE`** (`desk.ui.theme.StudioTheme`) — админки, CRM/ERP, IDE-утилиты, аналитика, финтех, DevOps-панели. Характеристики: `Segoe UI` 14px, тонкие `1px` линии хрома, двойные слоёные рамки модалок, сдержанная анимация `MotionProfile.crisp()`, архитектурная сетка в правом нижнем углу.
* **`KidsTheme.INSTANCE`** (`desk.ui.theme.kids.KidsTheme`) — образовательные приложения для детей ~8–13 лет, викторины, языковые и математические тренажёры, игровые лаунчеры. Характеристики: встроенный округлый шрифт `Nunito` (`Regular`..`Black`), физические **3D-кнопки и плитки с нажатием** (в духе Duolingo / Nintendo), скругления `14–22px`, отсутствие строгих `1px` разделителей (`drawHairlineChrome() == false`), тёплый кремовый фон *Sunny Classroom* (Light) или космический *Space Explorer* (Dark) с ненавязчивыми символами `×`, `+`, `★`, пружинящие анимации `MotionProfile.playful()`.

### 4.3. Как создать собственную тему (`CustomDeskTheme` или `DeskTheme`)
```java
DeskTheme myTheme = CustomDeskTheme.builder("cyber", "Cyber Neon")
    .onActivate(() -> {
        // Font.loadFont(MyApp.class.getResourceAsStream("/fonts/JetBrainsMono-Regular.ttf"), 14);
    })
    .extendStudioWith(
        MyApp.class.getResource("/css/cyber-light.css").toExternalForm(),
        MyApp.class.getResource("/css/cyber-dark.css").toExternalForm()
    )
    .palette(myLightPalette, myDarkPalette)
    .motion(MotionProfile.playful())
    .drawHairlineChrome(false)
    .backdrop((g, w, h, palette, mode) -> { /* кастомная отрисовка фона */ })
    .surfaceCornerRadius(14.0)
    .build();

DeskThemeManager.setTheme(myTheme);
```

### 4.4. Справочник семантических CSS-токенов DeskUI
* **Фоны**: `-desk-workspace`, `-desk-surface`, `-desk-surface-elevated`, `-desk-surface-subtle`, `-desk-surface-input`, `-desk-table-header`.
* **Текст и иконки**: `-desk-ink`, `-desk-ink-secondary`, `-desk-quiet`, `-desk-muted`, `-desk-glyph`, `-desk-glyph-active`.
* **Границы и интерактивные подложки**: `-desk-rule`, `-desk-rule-subtle`, `-desk-rule-hover`, `-desk-wash`, `-desk-wash-hover`, `-desk-wash-active`, `-desk-control-hover`, `-desk-control-pressed`.
* **Двойные рамки**: `-desk-frame-outer`, `-desk-frame-shell`, `-desk-frame-inner`.
* **Акцент**: `-desk-accent-top`, `-desk-accent`, `-desk-accent-hover`, `-desk-accent-pressed`, `-desk-accent-wash`, `-desk-accent-border`, `-desk-accent-ink`, `-desk-on-accent`, `-desk-focus-ring`.
* **Семантика**: `-desk-success[-wash|-border|-ink]`, `-desk-warning[-wash|-border|-ink]`, `-desk-danger[-wash|-border|-ink]`, `-desk-info[-wash|-border|-ink]`.
* **Вуаль и тени**: `-desk-veil`, `-desk-shadow-soft`, `-desk-shadow-medium`.

---

## 5. Полный справочник компонентов и точных сигнатур API

### 5.1. Примитивы, типографика, кнопки и карточки (`desk.ui.core.Ui`)
* **Типографика**: `Ui.heroTitle(text)`, `Ui.pageTitle(text)`, `Ui.sectionTitle(text)`, `Ui.muted(text)`, `Ui.label(text, styleClasses...)`, `Ui.kbd(keyText)`, `Ui.code(snippet)`
* **Кнопки**: `Ui.primaryButton(text, action)`, `Ui.primaryButton(text, svgPath, action)`, `Ui.button(text, action)`, `Ui.buttonWithIcon(text, svgPath, action)`, `Ui.subtleButton(text, action)`, `Ui.successButton(text, action)`, `Ui.dangerButton(text, action)`, `Ui.textButton(text, action)`, `Ui.iconButton(tooltip, svgPath, action)`
* **Компоновка**: `Ui.card(children...)`, `Ui.elevatedCard(children...)`, `Ui.subtleCard(children...)`, `Ui.pageHeading(title, desc, actions...)`, `Ui.sectionHeading(title, actions...)`, `Ui.row(spacing, children...)`, `Ui.column(spacing, children...)`, `Ui.spacer()`, `Ui.vSpacer()`, `Ui.divider()`, `Ui.vDivider()`, `Ui.notice(text, Ui.NoticeTone)`

### 5.2. Иконки (`desk.ui.icon.Icons`)
* `Icons.of(path)`, `Icons.of(path, scale)`, `Icons.filled(path)`, `Icons.slot(path, size)`, `Icons.catalog()`
* Константы: `BRAND`, `HOME`, `SEARCH`, `MENU`, `SIDEBAR`, `GRID`, `LIST`, `LAYERS`, `COMPASS`, `CATALOG`, `BOOK`, `FOLDER`, `CHEVRON_LEFT`, `CHEVRON_RIGHT`, `CHEVRON_UP`, `CHEVRON_DOWN`, `CHEVRON_FIRST`, `CHEVRON_LAST`, `ARROW_RIGHT`, `ARROW_LEFT`, `ARROW_UP`, `ARROW_DOWN`, `EXTERNAL_LINK`, `ADD`, `MINUS`, `CLOSE`, `CHECK`, `PLAY`, `REFRESH`, `EDIT`, `COPY`, `DELETE`, `DOWNLOAD`, `UPLOAD`, `FILTER`, `SLIDERS`, `GEAR`, `BACKSPACE`, `SEND`, `CODE`, `TERMINAL`, `SUN`, `MOON`, `PALETTE`, `SPARKLES`, `EYE`, `EYE_OFF`, `LOCK`, `UNLOCK`, `SHIELD`, `USER`, `BELL`, `MAIL`, `GLOBE`, `CLOCK`, `CALENDAR`, `STATS`, `INFO`, `CHECK_CIRCLE`, `ALERT_TRIANGLE`, `HELP_CIRCLE`, `TAG`, `HASH`, `TROPHY`, `STAR`, `HEART`, `FLAME`, `LIGHTBULB`, `ROCKET`.

### 5.3. Селекторы и действия (`desk.ui.control.*`)
* `SegmentedControl<T>`: `addOption(val, label)`, `addOption(val, label, badge)`, `setEqualWidths(bool)`, `setOnChange(consumer)`
* `SelectableTile`: `new SelectableTile(title, subtitle, shortcutKey, iconPath)`, `SelectableTile.choice(text, key, onChoose)`, `setState(State)`, `setLocked(bool)`
* `ChipGroup<T>`: `new ChipGroup<>(multiSelect)`, `addChip(val, label, selected)`, `setOnSelectionChange(consumer)`
* `SplitActionButton`: `new SplitActionButton(text, primary, mainAction).addAction(label, action)`

### 5.4. Ввод данных, формы и даты (`desk.ui.control.input.*`, `desk.ui.control.date.*`)
* `FormField<C>` + `Validators` (`required`, `maxLength`, `email`, `integerRange`, `compose`)
* `PasswordInputField(prompt)`, `NumberSpinnerField(initial, min, max, step)`, `ToggleSwitch(text, selected)`, `SliderField(title, min, max, initial, formatter)`, `TagInputField(tags...)`, `RatingControl(maxStars, initial, readOnly)`
* `AnswerInputField(prompt, maxDigits)` + `KeyPad.forAnswerField(field, submitAction)`
* `SearchBar.create(queryField, id, clearId, onSubmit, onCleared)` + `SearchBar.toolbar(searchBox, actions...)`
* `DateRangePicker(initialRange, onChanged)`

### 5.5. Отображение, обратная связь и оверлеи (`desk.ui.control.display.*`, `feedback.*`, `overlay.*`)
* `StatusChip`, `Avatar`, `Badge`, `KeyValueList`, `EmptyState`, `AccordionPane`, `TimelineView`
* `Callout`, `FeedbackBanner`, `SegmentedProgressBar`, `StepIndicator`, `ProgressRing`, `Skeletons`, `CursorHint`
* `ModalDialog.confirm(...)`, `ModalDialog.form(...)`, `Drawer`, `Popover`, `CommandPalette`

### 5.6. Таблицы и графики (`desk.ui.data.*`, `desk.ui.chart.*`)
* `DataTable.configure(table, emptyText, rowHeight)`, `column(...)`, `badgeColumn(...)`, `graphicColumn(...)`, `actionColumn(...)`, `highlight(...)`, `updateRows(...)` + `PaginationBar`
* `Charts.statCard`, `statCardWithSparkline`, `heroMetricCard`, `ringCard`, `singleTrendCard`, `dualTrendCard`, `segmentedBarCard`, `horizontalBarsCard`, `Sparkline`, `HeatmapGrid`

---

## 6. Чек-лист самопроверки перед сдачей приложения
1. [ ] Корень `Scene` — `WorkspaceShell` (или `OverlayHost`), вызван `DeskKit.init(scene, ...)`.
2. [ ] Добавлен `shell.addColorModeToggle()` для переключения Light/Dark из коробки.
3. [ ] Для детских/игровых приложений активирован `KidsTheme.INSTANCE`.
4. [ ] Нет захардкоженных светлых HEX-цветов в Java и CSS.
5. [ ] Для кастомных `Popup` вызывается `DeskThemeManager.syncPopupScene(...)`.
6. [ ] Вместо системных `Alert` используются `ModalDialog` / `Drawer` / `Callout` / `showToast`.
