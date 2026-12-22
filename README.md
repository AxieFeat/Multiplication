# KidsMultiplication

[English](README.md) | [Русский](README_ru.md) | [AI Agent Guide (AGENTS.md)](AGENTS.md)

Interactive, game-inspired multiplication table trainer for school children (ages 8–11), built on **DeskUI** (`KidsTheme` — playful tactile 3D arcade UI with `Nunito` typography and built-in Light & Dark modes).

## Fox and the letter

Turn a question at a time to help a fox deliver a letter. The three chapters advance with the actual quiz; the gate, footbridge and tower are original JavaFX illustrations. The cover starts a round immediately, with setup behind one disclosure and optional review after the ending.

[Book cover](docs/previews/home.png) · [An illustrated question](docs/previews/quiz.png)

---

## Features

* **3 Mission Formats**:
  * **Classic Practice** — sequential questions (4/6-card multiple choice + manual input with optional on-screen `KeyPad`), strict forward-only progression, and immediate answer locking & feedback.
  * **Turbo Blitz ⚡** — speed bonuses for answers solved under 3.5 seconds.
  * **Boss Hunt 🏆** — focuses on tricky school products (`6×7`, `7×8`, `8×9`) and previously missed pairs with a live Boss Health bar.
* **Smart `MathCoach`** — teaches memorable school rhymes and mental-math decomposition secrets right when a mistake happens.
* **Persistent Student Profile (`PlayerProfile`)** — saves XP, 5 Hero Ranks, 6 Achievements, and a 9×9 interactive Pythagoras Mastery Matrix (`HeatmapGrid`).
* **Full Post-Round Analytics & Mistake Retry** — 3-star rating, ring gauge, filterable `DataTable` review of every answer, and 1-click **"Retry Mistakes"** mode.

---

## Run

```powershell
.\gradlew.bat :kids-multiplication-app:run
```
