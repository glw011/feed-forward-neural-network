# Bean Machine: Architecture

| | |
|---|---|
| **Status** | DRAFT, awaiting review |
| **Last updated** | 2026-12-13 |
| **Spec** | [SPEC.md](SPEC.md) |

This document explains *how* the requirements in SPEC.md will be met and how the existing code
fits in. Its main goal is **modularity**: new features should be new classes that plug in, not
edits scattered across the codebase.

---

## 1. Guiding principles

1. **Layered, one-directional dependencies.** `gui → app (services) → engine`, and `app → io`. The engine knows nothing about files or Swing. The GUI never touches the engine directly.
2. **Strategy + registry for anything that might multiply.** Activation functions, losses, initializers, optimizers, dataset formats, CSV exporters, and digit renderers all use this pattern.
3. **Immutable configuration, mutable state kept in one place.** Settings and structure are Java `record`s. Weights live only inside the network model.
4. **All long work is a cancellable background task** that reports progress through listeners.
5. **Versioned file formats**, readers that tolerate unknown fields, and atomic writes.

---

## 2. Current state assessment

Snapshot of commit `f36eb0a` plus the uncommitted work in progress, on 2026-12-13.

| Area | Status | Notes |
|---|---|---|
| Build | ❌ | No build tool, no `main`, no tests. 7 compile errors in the uncommitted WIP (`Layer2`, `ReluActivation`, `SigmoidActivBCELoss` vs the `ActivFun` interface; the CLI calls a removed 6-argument `NetworkConfig` constructor). |
| Forward pass | ❌ | `Layer.activFun` is never assigned, so the first call throws a NullPointerException. |
| Backprop | ⚠️ | The structure is right (gradients accumulate per batch), but `activationDerivativeVal` is a stub and the loss derivative is hard-coded. |
| Weight update | ❌ | `updateWeightsAndBiases` applies bias gradients to weights, skips the output layer, and is never called. |
| Initialization | ⚠️ | Uniform [-1, 1], which is unsuitable for ReLU depth experiments. Also has no seed. |
| Testing / tracking | ⚠️ | `NetworkTracker` records misclassified indices and activations, a good base. `performTestRun` is a stub. |
| Persistence | ❌ | `NetworkSnapshot.save/load` and `NetworkContainer.loadNetwork` are stubs. |
| Data | ⚠️ | CSV reader works for MNIST-style CSV. The default MNIST loaders are stubs, and no data files are present. |
| CLI | ⚠️ | Selection, creation, and load menus are drafted. Train, test, weights, and save submenus are empty. |
| `deprecated/NNp2.java` | ✅ (reference) | Working monolithic SGD and the old ASCII renderer. Useful for cross-checking math; not reused directly. |

**What is reused:** the overall split into components, config, data, persist, stats, and training;
`NetworkContainer`'s role (it becomes the `Workbench` service); the `NetworkTracker`/`Misclassification`
idea; the `DataSet` CSV parsing logic; the Fisher-Yates shuffle; the activation enum + interface idea;
and the CLI's menu tree, which serves as the GUI's information architecture.

---

## 3. Target module layout

The project becomes a Gradle multi-project build. Separate modules make the layering a compile-time
rule rather than a convention.

```
feed-forward-neural-network/
├── settings.gradle.kts
├── gradle/libs.versions.toml          # dependency versions in one place
├── engine/      io.github.glw011.ffnn.engine      pure math, no dependencies
├── data/        io.github.glw011.ffnn.data        dataset model + format readers (IDX, CSV)
├── app/         io.github.glw011.ffnn.app         services, workspace, persistence, CSV export
├── gui/         io.github.glw011.ffnn.gui         Swing + FlatLaf, depends only on app (+ data model types)
├── cli/         io.github.glw011.ffnn.cli         legacy CLI, compile-only (FR-90)
├── docs/                                          SPEC, ARCHITECTURE, USER_GUIDE
└── deprecated/                                    NNp2.java, outside the build
```

```
            ┌────────┐
            │  gui   │      ┌───────┐
            └───┬────┘      │  cli  │
                │           └───┬───┘
                ▼               ▼
            ┌─────────────────────┐
            │         app         │  Workbench, ExperimentService, WorkspaceStore,
            │                     │  NetworkRepository, ResultsLog, exporters
            └───┬─────────────┬───┘
                ▼             ▼
            ┌────────┐   ┌────────┐
            │ engine │   │  data  │
            └────────┘   └────────┘
```

---

## 4. Key components

### 4.1 `engine`

| Type | Responsibility |
|---|---|
| `NetworkStructure` (record) | Input size, hidden sizes, output size, and ids for the hidden/output activation, loss, and initializer. |
| `Network` | Holds `DenseLayer[]`. Provides `forward(double[])`, `predict(double[]) → Prediction`, `copy()`, and weight access for persistence and CSV. |
| `DenseLayer` | Weights, biases, and its `Activation`; forward and backward passes; reusable scratch buffers, so there is no allocation per sample. |
| `Activation`, `Loss`, `Initializer`, `Optimizer` | Strategy interfaces. Built-ins: `ReLU`, `Softmax`, `Sigmoid`; `CrossEntropy` (fused softmax+CE gradient); `HeNormal`, `XavierNormal`; `SGD`. |
| `Registry<T>` | Maps a stable id to an implementation, e.g. `"relu"` → `ReLU`. Used by persistence and the UI pickers. |
| `TrainingSettings` (record) | Epochs, batch size, learning rate, seed. |
| `Trainer` | Runs the epoch/batch loop with mini-batch SGD and shuffling. Calls `TrainingListener` (onBatch, onEpochEnd with `EpochMetrics`) and checks a `CancellationToken`. |
| `Evaluator` | Runs the network over inputs and labels to produce a `TestResult` (per-class counts, confusion matrix, misclassifications). |
| `GradientCheck` | Test utility that compares backprop with finite differences (EN-6). |

The engine reads data through a small `Samples` interface (`size`, `copyInput(i, buffer)`, `label(i)`),
so it does not depend on the `data` module. Datasets can keep compact storage (MNIST pixels as bytes,
about 55 MB instead of about 440 MB as doubles) and are normalized one sample at a time. Batching and shuffling use per-run `java.util.random.RandomGenerator`
instances derived from the seed.

### 4.2 `data`

| Type | Responsibility |
|---|---|
| `Dataset` | Immutable: `DatasetMeta` (name, role, size, input size, class count, optional `ImageShape`, source) plus inputs and labels. |
| `DatasetReader` (strategy) | `IdxReader` (gz or raw), `MnistCsvReader`. Chosen by file signature or extension through a registry. |
| `BundledDatasets` | Loads MNIST from the classpath once, with a lazy, thread-safe cache (DA-4). |
| `DatasetValidator` | Implements the checks in FR-94, with errors that give the line or record number. |

### 4.3 `app` (service layer)

| Type | Responsibility |
|---|---|
| `AppConfig` | Reads `app.properties` (name, id, version). The single source of the app name. |
| `Workspace` | Resolves and creates the workspace folders; supports moving the workspace. |
| `NetworkDocument` | The "open network": `Network` + name + `TrainingSettings` + `TrainingStatus` + `History` + dirty flag. Fires change events. (This replaces and absorbs `NetworkContainer`.) |
| `TrainingStatus` (enum) | `UNTRAINED`, `TRAINED`, `NEEDS_RETRAINING`, `TRAINED_IMPORTED`. All transitions go through `NetworkDocument`. For example, `updateTrainingSettings(newSettings)` returns a `SettingsChange` diff, which the GUI uses for the "Are you sure?" dialog, and sets `NEEDS_RETRAINING` only when the network was trained and a value actually changed (FR-48/48a). |
| `AppPreferences` | Wraps `java.util.prefs`: Advanced mode, theme, font size, workspace path, recent networks, window bounds. Observable, so screens react when Advanced mode is toggled (FR-15). |
| `NetworkRepository` | Lists, loads, saves (atomically), renames, and deletes `.nnet.json` files. Handles format versions. |
| `DatasetLibrary` | Lists the bundled MNIST sets plus datasets imported into `workspace/datasets/<id>/` (copied files + `dataset.json` metadata). Importing is `prepare` (read and validate, FR-94) then `add` (name, role, optional image size; copied in atomically, FR-93). Loads and caches samples. |
| `Compatibility` | Whether a dataset fits a network: values per sample = inputs, classes ≤ outputs. Gives the reason as a kind plus the two numbers, so the GUI can word it. `DatasetSamples` can present a dataset with fewer classes as having as many as the network's outputs. |
| `ExperimentService` | Runs N trials as a `Task<ExperimentResult>`: re-initialize, train, evaluate each epoch, keep the best weights, roll back on cancel (FR-41…47). |
| `TestService`, `InferenceService` | Run a test on its own; predict a single preprocessed image. |
| `ResultsLog` | Appends trial and run rows to the per-dataset CSVs. If a file is locked, it retries and queues the write (FR-65). |
| `CsvExporter`s | `TestDetailsExporter`, `LearningCurveExporter` (registry: `Exporters`). They share a small `CsvWriter` (UTF-8 BOM, quoting). |
| `WeightsCsv` | Writes and reads weights and biases in the long format of SPEC §6.4. Import checks the exact shape (naming the difference) and that every value appears once; `importInto` changes the document only when the whole file is good, and records a `WeightsImport` in the history. |
| `Task<T>` / `TaskRunner` | Background-work abstraction: progress events, cancellation, completion. The GUI adapts it to `SwingWorker`; the CLI runs it inline. |

### 4.4 `gui`

- **Shell:** `MainFrame` with a `CardLayout` switching Home, NewNetwork, and NetworkHub screens. A `Navigator` handles moves between screens and runs the unsaved-changes check (FR-13).
- **Screens and tabs** are small classes that each implement `Screen` (`onShow`, `onHide`, `canLeave`). The NetworkHub tabs (Train, Test, Results, TryIt, Weights, Settings) are registered in a list, so **adding a tab means adding one class and one registration line**.
- **Reusable widgets:** `NetworkDiagram`, `AccuracyBars`, `ConfusionGrid`, `DigitThumbnailGrid`, `DrawingCanvas`, `ProgressPanel`, and `ValidatedField` (inline validation, UX-4).
- **Advanced mode:** an `AdvancedGate` helper registers each advanced-only control (per-layer table, training-settings editor, seed field, weights tab actions, dataset import). It shows or hides them all when `AppPreferences.advancedMode` changes, so new advanced features opt in with one line.
- **Rendering:** `DigitRenderer` interface → `GrayscaleRenderer` (v1.0). An ASCII renderer could be added later.
- **Text:** `messages.properties` (labels, tooltips, glossary, errors). `Messages.get(key)`.
- **Theme:** FlatLaf light/dark, with a global font scale for the Large-text option.

### 4.5 `cli`

`NetworkCli` moves here and is changed only enough to compile against `app` (FR-90). Its old types (`NeuralNetwork`, `NetworkContainer`, `DataSet`, …) are thin stand-ins in `cli.legacy` that delegate to `engine`, `data` and `app`. The menus are not finished and the module is not packaged with the GUI.

---

## 5. Extension points

| To add… | You implement… | And register in… |
|---|---|---|
| An activation / loss / initializer / optimizer | `Activation` / `Loss` / `Initializer` / `Optimizer` | `engine` registries (its id is saved in network files automatically) |
| A dataset file format | `DatasetReader` | `DatasetReaders` registry |
| An export format | `Exporter<T>` | `Exporters` registry (shows up in Export menus) |
| A network-screen feature | `HubTab` | `HubTabs` list |
| A digit visualization (e.g. ASCII) | `DigitRenderer` | renderer picker in the image viewer |
| A results field | a column in the `ResultsLog` schema | new columns are only ever appended, so old CSVs stay valid |

---

## 6. Threading model

- The Swing EDT is used only for UI work. Every `Task` runs on a single background executor, so only one long task runs at a time (FR-42).
- Progress events are throttled to about 10 per second before they reach the EDT.
- To check UX-5 (no UI-thread block over 200 ms), start the app with `-Dbeanmachine.edtWatchdog=200`. `EdtWatchdog` then logs every UI event that takes longer, with a stack trace of where the UI thread was.
- Cancellation: the `CancellationToken` is checked between batches, which keeps the response under 1 second (FR-43). On cancel, `ExperimentService` restores the snapshot of the weights it took before the run.
- Training is single-threaded so results stay deterministic (EN-8). Parallel batch computation could be added later behind the `Trainer` interface without changing callers.

---

## 7. Persistence details

- `.nnet.json` is written with Gson (or Jackson). Weights are stored as nested arrays.
- Atomic save: write `name.nnet.json.tmp`, call `fsync`, then `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)`.
- `formatVersion` starts at 1. Readers ignore unknown fields. A file with a newer version than the app supports produces a friendly error.
- History can grow (a misclassification list is ≤ 10k entries per test). If files become large, `history` can move to a sidecar file later without changing the API.

---

## 8. Build, CI, and release

- Gradle Kotlin DSL with a version catalog. Java toolchain 21.
- `:data:downloadMnist` fetches the four MNIST `.gz` files into `build/` with SHA-256 verification. `processResources` depends on it. The files are git-ignored.
- `:gui:shadowJar` produces the runnable jar. `:gui:jpackage` (via the `org.beryx.runtime` plugin or the jpackage CLI) produces the native installer for the current OS.
- GitHub Actions:
  - `build.yml`: matrix of ubuntu, windows, and macos; runs `./gradlew build` on PRs and on pushes to `main`.
  - `release.yml`: runs on a `v*` tag; builds installers on all three operating systems and attaches them, plus the jar, to a GitHub Release.

---

## 9. Testing strategy

| Layer | Tests |
|---|---|
| engine | Activation and loss math; gradient check; determinism (same seed gives identical weights); learning sanity (XOR / tiny synthetic data reaches ~100%); cancellation. |
| data | IDX and CSV readers (good and corrupt files); validation messages; MNIST checksum and shape. |
| app | Save/load round-trip (including history); atomic save under a simulated failure; results-log append and schema; exporter formats; weight CSV round-trip and shape mismatch; experiment service (best-trial selection, rollback on cancel). |
| integration (tagged `slow`) | Default network on real MNIST reaches ≥ 95%. Runs in CI on Linux only. |
| gui | Manual checklist (SPEC §11), plus a few headless smoke tests of the widget logic where practical. |
