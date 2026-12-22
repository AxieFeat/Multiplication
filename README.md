# KidsMultiplication

[English](README.md) | [Русский](README_ru.md) | [AI Agent Guide (AGENTS.md)](AGENTS.md)

Interactive, game-inspired multiplication table trainer for school children (ages 8–11), built on **DeskUI 2.0** (`KidsTheme` — playful tactile 3D arcade UI with `Nunito` typography and built-in Light & Dark modes).

---

## Cozy Garden edition

Plant a virtual garden one problem at a time. Every attempted answer grows the seedlings, including a mistake. The home screen is a seed packet with one start button; the final journal page keeps the score separate from the optional answer review.

[Home screen](docs/previews/home.png) · [A round in progress](docs/previews/quiz.png)

The header lets you mute sounds and switch off confetti separately. Digits 1–8 select answer tiles; Enter checks a typed answer or advances after feedback.

## Features

* **3 Mission Formats**:
  * **Classic Practice** — sequential questions (4/6/8-card multiple choice + manual input with optional on-screen `KeyPad`), strict forward-only progression, and immediate answer locking & feedback.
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
