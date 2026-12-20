# Bean Machine: Implementation Roadmap

| | |
|---|---|
| **Status** | Approved in outline. Tiers and branching updated 2026-12-13. |
| **Spec / design** | [SPEC.md](SPEC.md) · [ARCHITECTURE.md](ARCHITECTURE.md) |

The work ships in **three tiers** so the student can start experimenting as early as possible:

| Tier | Target | Version | Delivers | Milestones |
|---|---|---|---|---|
| **Alpha** | end of week 1 | `v0.1.0-alpha` | The full experiment loop: create networks (incl. per-layer sizes), train with repeated trials, test, auto-logged results CSVs. Runnable jar on the Linux machine. | M0–M4 |
| **Beta** | end of week 2 | `v0.2.0-beta` | Mistake image viewer, Try It drawing, Advanced training-settings editor, detail and learning-curve exports, Settings/About, tooltips and glossary, installers, user guide. | M5 |
| **v1.0** | after beta | `v1.0.0` | Custom dataset import, weights CSV import/export, confusion grid, legacy CLI compile fix, UX polish, full acceptance run. Completes SPEC §10.2. | M6 |

The spec is unchanged. Tiers only decide *when* each requirement is delivered; SPEC §10.2
(v1.0 done) still requires every MUST.

---

## Conventions

### Branching

```
main      ◄── PR at each milestone (opened by Claude, merged by the owner)
  ▲
cc/dev    ◄── squash-merged PRs, one per issue (merged by Claude once CI is green)
  ▲
cc/<issue#>-<slug>   e.g. cc/7-gradient-check
```

- **Every branch Claude creates starts with `cc/`.** Any branch without that prefix (the owner's existing branches) are never modified, merged, rebased, pushed, or deleted by Claude.
- **`cc/dev`** is the integration (staging) branch. It is created from commit `f36eb0a`, the tip of the owner's local refactor branch, so the refactor history is kept; that branch itself is not touched.
- **Per issue:** branch `cc/<issue#>-<slug>` from `cc/dev` → push → PR into `cc/dev` with `Closes #N` → CI runs → once green, Claude squash-merges and deletes the merged `cc/` issue branch → next issue.
- **Per milestone:** when `cc/dev` is stable, Claude opens a `cc/dev → main` PR summarizing the milestone. **The owner reviews and merges it.** Claude never merges into `main`.
- Commit messages follow the repo's `type: description` style (`feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `build:`, `ci:`), with no attribution trailers.
- Release tags (`v0.1.0-alpha`, …) go on `main` after the owner merges.
- **Bootstrap exception:** CI doesn't exist until issue 0.3 is merged, so the PRs for 0.1 and 0.2 are merged after a local `./gradlew build` instead (0.1 is docs + snapshot only).

### Repository privacy

The repository is public (it may be read by students, parents and teachers). Docs,
issues, PRs, commits, and test fixtures use generic wording ("the student") and contain no personal details.

### GitHub organization

- **Milestones:** `M0 Foundation`, `M1 Engine`, `M2 Data`, `M3 App services`, `M4 GUI core (Alpha)`, `M5 Beta`, `M6 v1.0`.
- **Labels** (added alongside the defaults): `area: infra`, `area: engine`, `area: data`, `area: app`, `area: gui`, `area: docs`, `priority: must`, `priority: should`, `size: S`/`M`/`L`.
- Issue bodies: summary, spec references, acceptance-criteria checklist, dependencies, notes. Definition of done = SPEC §10.1.

---

## Dependency overview

```
M0 ──► M1 Engine ─┐
  └──► M2 Data ───┴─► M3 Services ──► M4 GUI core ══► ALPHA ──► M5 Beta ══► BETA ──► M6 ══► v1.0
```

M1 and M2 can be worked in parallel. Inside each milestone, most issues depend only on the first one.

---

# ALPHA (target: end of week 1)

## M0 · Foundation

| # | Issue | Labels | Spec | Depends |
|---|---|---|---|---|
| 0.1 | **Create `cc/dev` and snapshot the WIP.** Create `cc/dev` at `f36eb0a` and push it. On `cc/<issue#>-wip-snapshot`, commit the uncommitted working-tree changes as-is (`wip:` commit noting that it doesn't compile), add `.gitignore` (build outputs, IDE files, MNIST `*.gz`, workspace), and commit `docs/`. PR into `cc/dev`. Non-`cc/` branches are not touched. | infra, must, S | A7 | – |
| 0.2 | **Gradle multi-project skeleton + package migration.** Wrapper, Kotlin DSL, version catalog, Java 21 toolchain, modules `engine`/`data`/`app`/`gui`/`cli`, JUnit 5 + AssertJ. `git mv` the existing sources into the modules under `io.github.glw011.ffnn.*`. `deprecated/` stays outside the build; `cli` is excluded until 3.8. `./gradlew build` passes. | infra, must, M | NF-1, NF-2, A5, A6 | 0.1 |
| 0.3 | **CI workflow.** `build.yml`: ubuntu/windows/macos matrix running `./gradlew build` on PRs into `cc/dev` and `main` and on pushes to both, with Gradle caching. Add a README badge. Recommend that the owner enables branch protection (required checks) on `main` and `cc/dev`. | infra, must, S | NF-3 | 0.2 |
| 0.4 | **App identity config.** `app.properties` (`app.name=Bean Machine`, `app.id=bean-machine`, `app.version`) and an `AppConfig` reader. Gradle reads the version from the same file. | app, must, S | §9 | 0.2 |
| 0.5 | **Developer README.** Purpose, prerequisites, build/test/run commands, module map, links to the docs, and the branching workflow above. | docs, must, S | §10.2-5 | 0.2 |

## M1 · Engine

| # | Issue | Labels | Spec | Depends |
|---|---|---|---|---|
| 1.1 | **Strategy interfaces + registries.** `Activation`, `Loss`, `Initializer`, `Optimizer`, `Registry<T>`. Built-ins: ReLU, Softmax, Sigmoid, CrossEntropy (fused softmax gradient), HeNormal, XavierNormal, SGD. Unit tests. Remove the old `ActivFun`/`ActivationFunction`/`ActivFunType`/`NNMath` duplicates. | engine, must, M | EN-2, EN-3, EN-5 | 0.2 |
| 1.2 | **Network model.** `NetworkStructure`, `DenseLayer` (preallocated buffers), `Network` (`forward`, `predict`, `copy`, weight accessors), seeded initialization. Supports 0 hidden layers. Consolidates `Layer`/`Layer2`/`NeuralNetwork`. | engine, must, M | EN-1, EN-3 | 1.1 |
| 1.3 | **Backprop + mini-batch SGD trainer.** `Trainer`, `TrainingSettings`, per-epoch shuffle, batch-averaged gradients incl. the last partial batch, `TrainingListener`, `CancellationToken`, NaN guard. **Tests:** gradient check (< 1e-5), determinism, XOR/synthetic sanity, cancel, NaN guard. | engine, must, L | EN-4, EN-6–8, EN-10 | 1.2 |
| 1.4 | **Evaluator.** `TestResult` with per-class counts, confusion matrix, misclassifications (index, true, predicted, probabilities), accuracy. | engine, must, M | FR-51 | 1.2 |

## M2 · Data

| # | Issue | Labels | Spec | Depends |
|---|---|---|---|---|
| 2.1 | **Dataset model + readers.** `Dataset`, `DatasetMeta`, `ImageShape`, `DatasetReader` registry, `IdxReader` (gz/raw), `MnistCsvReader`, `DatasetValidator` with line/record errors. Fixture tests. | data, must, M | DA-2, DA-3, FR-94 | 0.2 |
| 2.2 | **MNIST bundling.** `downloadMnist` Gradle task with SHA-256 verification; resources git-ignored; lazy, thread-safe `BundledDatasets` cache (≤ 5 s load); attribution text. | data, infra, must, M | DA-1, DA-4, FR-97 | 2.1 |
| 2.3 | **MNIST accuracy integration test.** A `slow`-tagged test (Linux CI only) checks the default network reaches ≥ 95%; EN-9 benchmark; tune the A1 defaults if needed and update the spec. | engine, data, must, S | FR-4 AC, EN-9, A1 | 1.3, 1.4, 2.2 |

## M3 · App services (alpha subset)

| # | Issue | Labels | Spec | Depends |
|---|---|---|---|---|
| 3.1 | **Workspace + preferences.** `Workspace` (default location, folders, move) and observable `AppPreferences` (advanced mode, theme, font size, workspace path, recent networks, window bounds). | app, must, M | §9, FR-15, FR-95, UX-7 | 0.4 |
| 3.2 | **NetworkDocument, status & history.** `TrainingSettings`, `TrainingStatus` (incl. NEEDS_RETRAINING), `History`, dirty flag, change events, `updateTrainingSettings` → `SettingsChange` diff with the FR-48/48a rules, immutable structure, name validation. | app, must, M | FR-24, FR-48, FR-48a, FR-48b, FR-52 | 1.2, 1.4 |
| 3.3 | **Persistence.** `NetworkRepository` for `.nnet.json` v1: atomic save, format-version handling, list summaries, rename, case-insensitive duplicate check, delete to `trash/`. Round-trip + atomic-save tests. | app, must, L | §6.5, FR-11, FR-14, FR-24, NF-6 | 3.1, 3.2 |
| 3.4 | **Background tasks + ExperimentService.** `Task`/`TaskRunner`; N trials with seed + (k−1); per-epoch test evaluation; keep the best trial's weights; roll back on cancel while keeping finished trials; status transitions; `TestService` for a test on its own. | app, must, L | FR-41–47, FR-54, A4 | 1.3, 1.4, 3.2 |
| 3.5 | **CSV writer + ResultsLog.** `CsvWriter` (UTF-8 BOM, quoting, ISO dates); trials/runs CSVs per dataset (§6.1); auto-append toggle; locked-file retry/queue. Golden-file tests. | app, must, M | §6.1, FR-60, FR-64, FR-65 | 3.1, 3.4 |

## M4 · GUI core (Alpha) ⭐

| # | Issue | Labels | Spec | Depends |
|---|---|---|---|---|
| 4.1 | **GUI shell & infrastructure.** `main`, FlatLaf + font scaling, `MainFrame`/`CardLayout`, `Navigator` with the unsaved-changes check (incl. window close), `Messages` bundle, friendly error dialog + log file, `AdvancedGate` + toolbar Advanced switch, `Task`→`SwingWorker` adapter. | gui, must, L | FR-13, FR-15, FR-98, UX-1, UX-5 | 3.1, 3.4 |
| 4.2 | **Home & Open screens.** Create, Open, recent networks, Help placeholder, empty state; Open list with summary columns and delete to trash. | gui, must, M | FR-10–12, FR-14 | 4.1, 3.3 |
| 4.3 | **New Network screen.** Name validation + duplicate handling, dataset picker (MNIST), hidden layers × neurons, Advanced per-layer table with a "same size" checkbox, training settings (read-only, editable in Advanced), live `NetworkDiagram`, Create. `ValidatedField` widget. Basic tooltips for each field. | gui, must, L | FR-20–26, UX-4 | 4.1, 3.2, 3.3 |
| 4.4 | **Network hub.** Header, status badge, toolbar (Save/Save As/Rename/Home), unsaved indicator, `HubTab` registry, trained-only actions disabled with tooltips, *Needs retraining* banner. | gui, must, M | FR-30–32, FR-48a | 4.1, 3.3 |
| 4.5 | **Train tab.** Read-only settings, trials, Start, `ProgressPanel` (trial/epoch/ETA/accuracy), Cancel, FR-45 retrain dialog, trial summary dialog, completion message. | gui, must, L | FR-40–47, FR-49 | 4.4 |
| 4.7 | **Test tab.** Run test, large accuracy display, counts, per-digit table + `AccuracyBars`. *(The Export details button arrives in 3.6.)* | gui, must, M | FR-50–52, FR-54 | 4.4 |
| 4.8 | **Results tab.** History table, Open results folder, location of the auto-log files. *(Re-export buttons arrive in 3.6.)* | gui, must, M | FR-60, FR-63 | 4.4 |

**Alpha exit:** SPEC §11 steps 2–5 pass using the runnable jar on Linux. The owner merges
`cc/dev → main` and tags `v0.1.0-alpha`. **The student can start collecting data.**

---

# BETA (target: end of week 2)

## M5 · Beta

| # | Issue | Labels | Spec | Depends |
|---|---|---|---|---|
| 3.6 | **Detail + learning-curve exporters.** `Exporter` registry; test-detail CSV (§6.2) and learning-curve CSV (§6.3); adds Export details (Test tab) and re-export buttons (Results tab). | app, gui, must, M | FR-61, FR-62, FR-63 | 3.5, 4.7, 4.8 |
| 4.6 | **Training-settings editor (Advanced).** Edit button (Advanced only), warning (1) on open, old→new "Are you sure?" (2) on save with Go back, no warnings for untrained networks or when nothing changed, structure-change message. | gui, must, M | FR-48, FR-48a, FR-48b | 4.5 |
| 5.1 | **Digit image viewer.** `DigitRenderer` + `GrayscaleRenderer`, thumbnail grid, detail view with confidence bars, prev/next + arrow keys, filters, "show correct instead", disabled state for datasets without an image shape. | gui, must, L | FR-70–73 | 4.7 |
| 5.3 | **Try It tab.** Includes the `InferenceService` + MNIST-style preprocessing (unit-tested), `DrawingCanvas`, Clear, live guess + confidence bars, 28×28 preview. | app, gui, must, M | FR-80–82 | 4.4 |
| 5.6 | **Settings & About screens.** Advanced mode, workspace location + Move, auto-append toggle, font size, theme, remembered window/last network, About with MNIST attribution. | gui, must, M | FR-95, FR-97, UX-7 | 4.1 |
| 5.7 | **Help: tooltips + glossary.** All tooltip and glossary text at an elementary-school level in `messages.properties`; Glossary screen; review pass with the student. | gui, docs, must, M | FR-96 | 4.3–4.8, 5.1, 5.3 |
| 6.1 | **Packaging & release pipeline.** Fat jar; jpackage installers (`.deb`, `.msi`, `.dmg`) named and versioned from `app.properties`; `release.yml` on `v*` tags attaches the files to a GitHub Release. | infra, must, L | NF-4, §9 | 0.3, 4.1 |
| 6.3 | **User guide.** `docs/USER_GUIDE.md`, illustrated and kid-friendly, written around the experiment; README release/rename instructions. | docs, must, M | §10.2-5 | 5.1, 5.3 |

**Beta exit:** SPEC §11 steps 1–8 and 10–11 pass. The owner merges `cc/dev → main`, then
`v0.2.0-beta` is tagged and released.

---

# v1.0 (after beta)

## M6 · v1.0

| # | Issue | Labels | Spec | Depends |
|---|---|---|---|---|
| 3.7 | **Custom dataset import service.** Copy into `datasets/`, metadata, compatibility check. | app, data, must, M | FR-93, FR-94 | 2.1, 3.1 |
| 5.5 | **Custom dataset import UI (Advanced).** Import wizard; datasets appear in the pickers, with incompatible ones greyed out. | gui, must, M | FR-93, FR-94 | 3.7 |
| 3.9 | **Weights CSV export/import service.** §6.4 format, exact shape validation, TRAINED_IMPORTED status, round-trip test. | app, must, M | FR-91, FR-92 | 3.6 |
| 5.4 | **Weights tab (Advanced).** Export and Import with confirmation and mismatch errors. | gui, must, S | FR-91, FR-92, UX-6 | 3.9 |
| 5.2 | **Confusion grid.** On the Test tab; clicking a cell opens the filtered viewer. | gui, should, M | FR-53 | 5.1 |
| 3.8 | **Legacy CLI compile fix.** | app, must, S | FR-90 | 3.3 |
| 6.2 | **UX & accessibility pass.** Keyboard, 1280×720, EDT audit, wording of destructive-action prompts. | gui, must, M | UX-2, UX-3, UX-5, UX-6 | M5 |
| 6.4 | **v1.0 acceptance & release.** Full SPEC §11 on Linux plus Windows or macOS via the installers; feedback session with the student; owner merges to `main`; tag `v1.0.0`. | infra, must, M | §10.2 | all above |

---

# v1.1: projects and backups

## M7 · v1.1

Specified in SPEC [FR-10](SPEC.md#fr-10-projects-backups-and-moving-work-between-computers-v11) and [§6.6](SPEC.md#66-project-archive-beanmachine).
Purpose: the student works on two computers in alternate weeks. A project moves between them as
one file, and automatic backups guard against a forgotten USB stick or a damaged file.

| # | Issue | Labels | Spec | Depends |
|---|---|---|---|---|
| 7.1 | **Project model and workspace layout.** `ProjectLibrary` (list, create, rename, delete to `Trash/`), `project.json` (id, name, last used, recent and last network), per-project `Workspace`; app root with `Projects/`, `Backups/`, `Trash/`, `logs/`. | app, must, M | FR-100–FR-102, §9 | — |
| 7.2 | **Project archive writer and reader.** §6.6 ZIP + manifest, SHA-256 fingerprint, temp-file-then-rename, damaged and newer-version checks; `BackupService` (keep 5, skip if unchanged). | app, must, M | FR-104, FR-105, FR-110, §6.6 | 7.1 |
| 7.3 | **Import merge service.** Match by id then name; history-prefix network merge with "(other computer)" copies; CSV row merge; detail-file and dataset merge with id remap; "before import" backup; summary report. | app, must, L | FR-106–FR-108 | 7.2 |
| 7.4 | **v1.0 → v1.1 upgrade.** Detect top-level v1.0 content, back it up, move it into a named project; safe on failure. | app, gui, must, S | FR-103 | 7.1, 7.2 |
| 7.5 | **Project screen and switching.** Startup screen (create, open, rename, delete); toolbar project name; Switch project; per-project recent networks; rebuilds the app context for the chosen project. | gui, must, M | FR-100–FR-102 | 7.1 |
| 7.6 | **Export, import and backup UI.** Take my work with me… / Bring in work…; backup on close, switch and create with a "Backing up…" dialog; import summary dialog; Settings backups folder and Open backups folder button. | gui, must, M | FR-104–FR-109 | 7.2, 7.3, 7.5 |
| 7.7 | **Docs.** USER_GUIDE: projects, taking work to the other computer, finding and emailing a backup (Finder and File Explorer steps), new screenshots; ARCHITECTURE; README. | docs, must, S | §10.2-5 | 7.5, 7.6 |
| 7.8 | **v1.1 acceptance and release.** Round trip between two sandbox homes (export → import, diverged edits → "(other computer)", backup rotation, v1.0 upgrade) driven through the GUI; owner merges to `main`; tag `v1.1.0`. | infra, must, S | FR-10 | all above |

---

## Totals

| Tier | Issues | Rough effort (Claude implementing, owner reviewing) |
|---|---|---|
| Alpha (M0–M4) | 24 | ~5–7 days |
| Beta (M5) | 8 | ~4–6 days |
| v1.0 (M6) | 8 | after beta |
| v1.1 (M7) | 8 | ~3–4 days |
| **Total** | **48** | |

The main schedule risks are cross-OS installer problems (which can only be tested through CI),
time spent hand-testing the GUI, and review turnaround. If the alpha slips, the beta items to
cut first are 6.1 (installers; the jar is enough on the Linux machine) and 5.6 (Settings screen).
