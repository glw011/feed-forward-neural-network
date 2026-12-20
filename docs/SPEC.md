# Bean Machine: Product Specification

| | |
|---|---|
| **Status** | DRAFT, awaiting review |
| **Last updated** | 2026-12-13 |
| **App name** | *Bean Machine* (set in `app.properties`; see [§9](#9-configuration--naming)) |
| **Companion docs** | [ARCHITECTURE.md](ARCHITECTURE.md) · [ROADMAP.md](ROADMAP.md) (delivery tiers: Alpha → Beta → v1.0 → v1.1) |

---

## 1. Purpose

Bean Machine is a desktop application that lets elementary-school students easily configure, train,
and test simple feed-forward neural networks on the MNIST handwritten-digit dataset, then export the
results for graphing in Excel.

It is designed around a classroom-style experiment, the app's main example:

> **Question:** If a neural network has more hidden layers, does it always get better at reading
> handwritten digits? If not, at what point does it start getting worse?
>
> - **Independent variable:** number of hidden layers.
> - **Controlled variables:** neurons per layer, epochs, batch size, learning rate, datasets.
> - **Dependent variable:** accuracy on the 10,000-image MNIST test set.
> - **Repeated trials:** each configuration is trained and tested N times from different random
>   starting weights; the trials are averaged.

The app grows out of the existing, unfinished CLI project in this repository. It must stay
**modular and extendable**, because new feature requests are expected as the project goes on.

### 1.1 Users

| User | Needs |
|---|---|
| **Student** (primary) | Simple, friendly screens; plain-language explanations; no way to lose work by accident; results they can graph easily. |
| **Developer / supervising adult** (secondary) | Advanced settings (per-layer sizes, seeds, custom datasets, weight import/export); a maintainable codebase to extend later. |

### 1.2 Glossary (developer-facing)

| Term | Meaning in this spec |
|---|---|
| **Network** | A named feed-forward neural network: its structure, weights, training settings, and history. Saved as one file. |
| **Training run** | One training of a network from fresh random weights, with given settings and seed. |
| **Test** | Classifying every image in a test dataset with the network's current weights and recording the results. |
| **Trial** | One training run followed by one test. |
| **Experiment run** | A batch of N trials on the same network configuration, started with one click. |
| **Workspace** | The folder where the app keeps networks, results, and imported datasets. |

---

## 2. Scope

Priorities use MoSCoW: **MUST** (required for v1.0 and the definition of done), **SHOULD**
(planned for v1.0, can slip without blocking release), **COULD** (only if time allows).

### 2.1 In scope

- Create, open, save, save-as, rename, and delete networks.
- Configure hidden layers in a simple mode (count × same size) and an advanced mode (size per layer).
- Train networks with live progress, cancel, and repeated trials.
- Test networks, with per-digit accuracy and a record of every misclassified image.
- Export results to CSV: a cumulative summary log, per-test detail files, and per-epoch learning curves.
- View misclassified (and correctly classified) digit images rendered from their pixel data.
- Draw a digit with the mouse and see what the network guesses.
- Import and export weights and biases as CSV.
- Import custom datasets.
- Built-in plain-language help: tooltips and a glossary.
- Cross-platform delivery: a runnable jar plus native installers for Linux, Windows, and macOS.
- Repair the training engine so it is mathematically correct, then cover it with automated tests.

### 2.2 Out of scope for v1.0 (candidates for later)

- ASCII-art digit rendering. The renderer is pluggable ([ARCHITECTURE §5](ARCHITECTURE.md#5-extension-points)), so it can be added later.
- In-app charts of experiment results. Excel is the charting tool for v1.0.
- Finishing the legacy CLI menus. It only has to compile ([FR-90](#fr-9-legacy-cli)).
- Network types other than fully-connected feed-forward (CNNs and similar). Optimizers other than mini-batch SGD.
- Multi-threaded or GPU training. The engine design must not rule these out later.
- Localization, cloud sync, sharing networks between users. (v1.1 adds moving a project between
  computers by file, [FR-10](#fr-10-projects-backups-and-moving-work-between-computers-v11); there is still no network sync.)

### 2.3 Likely future requests (design for, don't build)

Side-by-side comparison of networks, an in-app chart of the results log, a choice of activation
function, a "printable poster" export, themes/colours, sounds or celebrations when training finishes.

---

## 3. Functional requirements

Each requirement has an ID that GitHub issues will reference. Acceptance criteria (AC) use
*Given / When / Then* where it helps.

### FR-1 Home screen & navigation

| ID | Pri | Requirement |
|---|---|---|
| FR-10 | MUST | On launch, the app shows a **Home** screen with: **Create a new network**, **Open a saved network**, a list of recent networks (up to 5) for one-click opening, and a **Help / Glossary** button. |
| FR-11 | MUST | **Open** lists every network in the workspace, showing name, hidden-layer count, layer sizes, trained/untrained status, best accuracy so far, and last-modified date. Double-click or **Open** loads one. |
| FR-12 | MUST | From any network screen, a **Home** button returns to the Home screen. |
| FR-13 | MUST | If the open network has unsaved changes and the student goes Home, opens another network, or closes the window, the app asks **Save / Don't save / Cancel**. |
| FR-14 | SHOULD | Deleting a network from the Open list moves its file to a `trash/` folder in the workspace after a confirmation, so it can be recovered. |
| FR-15 | MUST | **Advanced mode:** a single app-wide toggle, shown as a switch in the window toolbar and in Settings. It is **off by default** and remembered between sessions. Turning it on unlocks: per-layer hidden sizes ([FR-21](#fr-2-creating-a-network)), editing of training settings ([FR-23](#fr-2-creating-a-network), [FR-48](#fr-4-training)), seed entry ([FR-46](#fr-4-training)), weights import/export ([FR-91/92](#fr-9-weights-custom-datasets-settings-help-legacy-cli)), and custom dataset import ([FR-93](#fr-9-weights-custom-datasets-settings-help-legacy-cli)). When it is off, those values are still **displayed** read-only wherever they're relevant, but the controls that change them are hidden. Turning Advanced mode off never changes or resets any values that were already set. |

**AC**
- Given a fresh install with an empty workspace, when the app launches, the Home screen shows "No saved networks yet" and the Create button is visible without scrolling.
- Given a network with unsaved changes, when the window close button is clicked, a Save / Don't save / Cancel dialog appears. Cancel leaves the app open and the network unchanged.

### FR-2 Creating a network

| ID | Pri | Requirement |
|---|---|---|
| FR-20 | MUST | The **New Network** screen asks for a **name**, a **training dataset** (default: MNIST training set), the **number of hidden layers** (0–20), and **neurons per hidden layer** (1–1024, default 64). All hidden layers get the same size. |
| FR-21 | MUST | In **Advanced mode** ([FR-15](#fr-1-home-screen--navigation)), the screen shows a table with one editable size per hidden layer, plus a **Use the same size for all layers** checkbox (on by default). Unticking it unlocks the per-layer table. Ticking it again while the sizes differ asks first, then sets every layer to the first layer's size. |
| FR-22 | MUST | Input and output layer sizes come from the chosen dataset (MNIST: 784 inputs, 10 outputs) and are displayed read-only. They are never typed in by hand. |
| FR-23 | MUST | **Training settings** are part of every network: **epochs** (1–100, default 5), **batch size** (1–1000, default 32), **learning rate** (0 < η ≤ 1, default 0.1). Outside Advanced mode they are shown read-only with their defaults. In Advanced mode they can be edited on this screen. They are saved with the network ([§6.5](#65-saved-network-nnetjson)). |
| FR-24 | MUST | Names may only use letters, digits, spaces, `-` and `_`; they are 1–40 characters and must be unique in the workspace, ignoring case. An invalid name shows an inline message explaining what to fix. A duplicate name offers **Pick another name** or **Replace the existing network**; Replace needs a second confirmation. |
| FR-25 | MUST | A live **network diagram** shows input → hidden layers → output as labelled boxes with neuron counts, plus the total number of weights and biases. It updates as settings change. |
| FR-26 | MUST | **Create** builds the network with fresh random weights (status *Untrained*), saves it, and opens the Network screen. |

**AC**
- Given hidden layers = 3 and neurons = 64, when Create is clicked, the saved network has structure 784-64-64-64-10 and status Untrained.
- Given hidden layers = 0, the network is created as 784-10, which is valid.
- Given the name "my/net", the Create button is disabled and an inline message names the invalid character.
- Given Advanced mode is off, the New Network screen shows epochs, batch size, and learning rate as read-only text, and has no per-layer size table.

### FR-3 Network screen (hub)

| ID | Pri | Requirement |
|---|---|---|
| FR-30 | MUST | After a network is opened or created, the **Network** screen shows the name, network diagram, status badge (*Untrained* / *Trained* / *Needs retraining*), training settings, best and latest test accuracy, and tabs: **Train**, **Test**, **Results**, **Try It** (draw a digit), **Weights**, **Settings**. |
| FR-31 | MUST | Toolbar: **Save**, **Save As…**, **Rename**, **Home**. An unsaved-changes indicator (e.g. `•` in the title) appears whenever the network differs from its saved file. |
| FR-32 | MUST | Any action that needs a trained network (Test, Try It, export weights) is disabled while the network is untrained, with a tooltip saying why ("Train your network first!"). |

### FR-4 Training

| ID | Pri | Requirement |
|---|---|---|
| FR-40 | MUST | The **Train** tab shows the network's current training settings (read-only), a **Number of trials** field (1–10, default 1), and a **Start** button. In Advanced mode, it also shows an **Edit training settings** button ([FR-48](#fr-4-training)). The number of trials is a choice for each run rather than a network setting, so it is available in both modes. |
| FR-41 | MUST | Each trial: (1) re-initialize weights from a new seed, (2) train for the configured epochs with mini-batch SGD, shuffling the training set every epoch, (3) test on the selected test dataset ([FR-5](#fr-5-testing)), (4) record the results. |
| FR-42 | MUST | While training runs: the UI stays responsive; a progress display shows trial *k / N*, epoch *e / E*, a progress bar for the current epoch, elapsed time, and estimated time remaining; the latest epoch's accuracy is shown. Other actions that change the network are disabled. |
| FR-43 | MUST | **Cancel** stops training within 1 second. The network goes back to the weights and status it had before the run started. Trials that already finished stay recorded in history. |
| FR-44 | MUST | After an experiment run of N trials, the network keeps the weights of the **trial with the highest test accuracy**. A summary dialog shows every trial's accuracy, the average, the minimum and maximum, and which trial was kept. **Unstable trials** ([EN-10](#en-engine)) are part of the experiment's data: each is recorded in history and in the results log with outcome *unstable*, and the run continues with the next trial. Average, minimum, maximum, and the kept trial use only the trials that completed; the summary lists the unstable ones. If every trial is unstable, the network keeps the weights and status it had before the run. |
| FR-45 | MUST | If the network is already trained, pressing Start first warns that retraining replaces its learned weights, and offers **Retrain this network**, **Save a copy first, then retrain**, or **Cancel**. Past history is always kept, and each history entry records which training run it came from. (An untrained network is not asked, even with unsaved changes: training it can't lose anything.) |
| FR-46 | MUST | Every training run records its **seed**. Under Advanced, a seed can be entered so that a run can be reproduced exactly. With N trials, trial *k* uses seed + (k − 1). |
| FR-47 | MUST | **Per-epoch tracking:** after every epoch the app records training loss, training accuracy, and test-set accuracy. This learning curve is stored in history and can be exported ([FR-62](#fr-6-results--csv-export)). |
| FR-48 | MUST | **Editing training settings (Advanced mode).** **Edit training settings** opens an editor for epochs, batch size, and learning rate, with the same validation as [FR-23](#fr-2-creating-a-network). For an **Untrained** network, saving applies the new settings with no warnings. For a **Trained** (or *Needs retraining*) network, there are two warnings: **(1)** when the editor opens, a notice says "Changing these settings means this network will need to be retrained before its results match the new settings." the student can **Continue** or **Cancel**. **(2)** On **Save**, an "Are you sure?" confirmation lists each old → new value and offers **Yes, change settings** or **Go back**. **Go back** returns to the editor with the edits intact. Only after confirming are the settings overwritten. The status then becomes ***Needs retraining***, and the network is marked as having unsaved changes. If nothing actually changed, Save just closes the editor without the second warning. |
| FR-48a | MUST | ***Needs retraining*** **status:** the current weights are kept, and so is the history, which records the settings each run actually used. Test and Try It stay available, with a banner saying "These results come from the old training settings — retrain to use the new ones." Test rows written in this state use the settings from the training run that produced the weights, never the new unused settings. Completing a training run sets the status back to *Trained*. Pressing Start in this state skips the FR-45 warning about replacing weights, because the student has already confirmed the change. |
| FR-48b | MUST | Changing the **structure** of an existing network (number or size of layers) is not allowed: the editor tells the student to create a new network with the layers they want. (Save As copies the layers too, so it is no way round this.) |
| FR-49 | SHOULD | When training finishes, the app shows a notification and a friendly message (e.g. "Training done! Your network got 97.3% right."). |

**AC**
- Given a network 784-64-10 with default settings and seed 42, two separate runs produce identical weights and identical test accuracy.
- Given N = 3 trials with accuracies 96.1%, 97.0%, and 96.5%, the network ends with the weights from trial 2, and the summary shows an average of 96.53%.
- Given a trained network in Advanced mode, when Edit training settings is clicked, warning (1) appears; Cancel closes it with no changes.
- Given warning (1) was accepted and the epochs were changed from 5 to 10, when Save is clicked, warning (2) lists "Epochs: 5 → 10". Go back keeps the edit in the editor; Yes changes the settings, sets the status to *Needs retraining*, and shows the unsaved-changes indicator.
- Given an untrained network, editing and saving training settings shows neither warning.
- Given training is in progress, when Cancel is clicked, training stops within 1 second and the status and weights match those from before Start.
- The default network (1 hidden layer × 64, default settings) reaches **≥ 95%** test accuracy on MNIST.

### FR-5 Testing

| ID | Pri | Requirement |
|---|---|---|
| FR-50 | MUST | The **Test** tab runs the network over a test dataset (default: the MNIST test set) and shows overall accuracy (big and clear), correct/total counts, and per-digit accuracy as a table plus a bar display. |
| FR-51 | MUST | A test records, for **every misclassified image**: its index in the dataset, the true label, the predicted label, and the full output probabilities. Correctly classified images are inferred as the complement and are not stored individually. |
| FR-52 | MUST | Each test result is added to the network's history with a timestamp, the dataset name, the training run it belongs to, and the settings used. |
| FR-53 | SHOULD | A **confusion grid** (true digit × guessed digit) is shown. Clicking a cell opens the image viewer filtered to that pair. |
| FR-54 | MUST | Running a test on its own (without training) is allowed for trained networks and is recorded as trial "–" (not part of an experiment run). |

### FR-6 Results & CSV export

| ID | Pri | Requirement |
|---|---|---|
| FR-60 | MUST | **Results log:** after every completed test, the app automatically appends rows to the cumulative CSV files in the workspace `results/` folder (format in [§6.1](#61-results-log-csv)). One file holds every trial, and a second holds one averaged row per experiment run. This is on by default and can be switched off in Settings. |
| FR-61 | MUST | **Detail export:** from the Test tab or Results tab, **Export details…** writes a CSV listing every misclassified image ([§6.2](#62-test-detail-csv)) to a location the student chooses (default `results/details/`). |
| FR-62 | MUST | **Learning-curve export:** writes the per-epoch metrics of a training run ([§6.3](#63-learning-curve-csv)). |
| FR-63 | MUST | The **Results** tab lists this network's history (date, trial, seed, settings, accuracy). Any entry can be re-exported. An **Open results folder** button opens the folder in the system file manager. |
| FR-64 | MUST | CSV files open correctly in Excel and LibreOffice Calc without any import settings: UTF-8 with BOM, comma separators, `.` decimals, a header row, ISO-8601 dates. |
| FR-65 | MUST | If a results file is locked (for example, open in Excel), the app does not crash or lose data. It tells the student to close the file, and retries or queues the write. |

**AC**
- Given 3 networks with 1, 2, and 3 hidden layers, each tested with 3 trials, the trials CSV has 9 rows and the runs CSV has 3 rows. In Excel, a scatter/line chart of `hidden_layers` against `avg_accuracy_pct` can be made straight from the runs CSV with no data cleanup.

### FR-7 Digit image viewer

| ID | Pri | Requirement |
|---|---|---|
| FR-70 | MUST | From a test result, **View mistakes** opens a viewer that draws each misclassified image from its pixel data as a scaled-up grayscale picture, shown as a grid of thumbnails. |
| FR-71 | MUST | Selecting a thumbnail shows a large version with the true label, the network's guess, and a bar chart of the network's confidence for each digit. Previous / Next buttons and arrow keys move between images. |
| FR-72 | MUST | Filters: by true digit, by guessed digit, and **show correct instead** (the complement set). |
| FR-73 | MUST | Rendering goes through a `DigitRenderer` abstraction. Image dimensions come from dataset metadata (MNIST: 28×28). For datasets with no image shape, the viewer is disabled and shows a short explanation. |

### FR-8 Try It (draw a digit)

| ID | Pri | Requirement |
|---|---|---|
| FR-80 | MUST | The **Try It** tab has a drawing canvas, a **Clear** button, and a live display of the network's guess and confidence bars for each digit. It updates while drawing. |
| FR-81 | MUST | The drawing is preprocessed the way MNIST images were made: crop to the bounding box, scale to fit 20×20, centre by centre of mass in a 28×28 frame, use anti-aliased grayscale, and normalize to 0–1. |
| FR-82 | SHOULD | A small preview shows the 28×28 image the network actually sees. |

### FR-9 Weights, custom datasets, settings, help, legacy CLI

| ID | Pri | Requirement |
|---|---|---|
| FR-90 | MUST | **Legacy CLI:** `NetworkCli` is updated only as far as needed to compile against the refactored engine. It is excluded from the GUI distribution. |
| FR-91 | MUST | **Export weights & biases** to CSV ([§6.4](#64-weights--biases-csv)). |
| FR-92 | MUST | **Import weights & biases** from CSV. The file's layer shapes must exactly match the network; if they don't, nothing changes and a clear error is shown. A successful import marks the network *Trained (imported)* and adds an entry to its history. |
| FR-93 | MUST | **Import custom dataset:** from Settings or the dataset picker. Supported formats: MNIST-style CSV (label first, then pixel values 0–255) and IDX image/label file pairs (gz or raw). On import, the student names the dataset, chooses its role (training/test), and optionally enters image width × height. The file is copied into `workspace/datasets/` and its metadata recorded. |
| FR-94 | MUST | Dataset validation: consistent row lengths, labels in range, at least 1 sample. Errors report the line or record number. A dataset can only be used with networks whose input/output sizes match it; others are greyed out with the reason shown. |
| FR-95 | MUST | **Settings:** Advanced mode on/off ([FR-15](#fr-1-home-screen--navigation)), workspace location (with a **Move workspace** helper), auto-append results log on/off, UI font size (Normal / Large), light/dark theme. |
| FR-96 | MUST | **Help:** every input and button that uses a technical term has a tooltip written at an elementary-school reading level. A **Glossary** screen explains at least: neural network, neuron, layer, hidden layer, input/output layer, weight, bias, training, epoch, batch, learning rate, accuracy, trial, seed, dataset, training vs. testing data, overfitting. Text lives in a resource bundle, not in code. |
| FR-97 | MUST | **About** screen: app name and version, plus MNIST attribution and its license (CC BY-SA 3.0). |
| FR-98 | MUST | Friendly errors: no stack traces in dialogs. Each error message says what happened and what to do. Full details go to a log file in the workspace `logs/` folder. |

### FR-10 Projects, backups, and moving work between computers (v1.1)

A **project** is a named collection of networks and results, such as *My Experiments* or
*Just For Fun*. Every network, results CSV, export, imported dataset, and trash item belongs to
exactly one project. The student uses projects to keep separate pieces of work apart. A project
can also be carried to another computer as one file, either one she exports on purpose or a
backup the app made on its own.

| ID | Pri | Requirement |
|---|---|---|
| FR-100 | MUST | **Project screen.** The app opens to a screen with **Create a New Project** and **Open an Existing Project**. The projects are listed with the most recently used one first and selected, so Enter reopens it. The list shows each project's name, number of networks, and when it was last used. The toolbar always shows the open project's name. **Switch project** is available from Home and goes back to this screen. |
| FR-101 | MUST | **Creating a project** asks for a name. Names follow the same rules as network names ([FR-24](#fr-2-creating-a-network)), and two projects can't share a name (ignoring case). The new project opens straight away. |
| FR-102 | MUST | **Renaming and deleting projects** from the project screen. A project can't be renamed or deleted while it is open. Renaming also renames its backups folder. A deleted project moves to the app's `Trash/` folder (recoverable by hand), and its backups are **kept**. Deleting asks for confirmation and says how many networks the project holds. |
| FR-103 | MUST | **Upgrading from v1.0.** On the first launch after the upgrade, if the workspace has v1.0 content (`networks/`, `results/`, `datasets/`, `trash/` at the top level), the app asks for a name for it (pre-filled with "My Experiments"). It first writes a backup of that content, then moves it into the new project. Nothing is deleted. If any step fails, the v1.0 content stays where it was and the error is shown. |
| FR-104 | MUST | **Export ("Take my work with me…")**, from Home and Settings, writes the open project to one `.beanmachine` file ([§6.6](#66-project-archive-beanmachine)) at a location the student chooses, such as a USB stick. The default file name is `<project> <yyyy-mm-dd>.beanmachine`. Unsaved changes are saved or discarded first ([FR-13](#fr-1-home-screen--navigation)). It runs in the background, and the student is told when the file is complete. |
| FR-105 | MUST | **Automatic backups.** When the app closes, and when the student switches to another project or creates one, the open project is written to `Backups/<project>/` in the same format as an export. This happens after any unsaved-changes prompt, while a short "Backing up…" message shows. File names carry the local date and time plus the epoch seconds, e.g. `My Experiments 2026-12-20 15-30 (1766244600).beanmachine`. Each project keeps its **5** newest backups, and older ones are deleted. **No backup is written if nothing changed** since the newest one (compared by content fingerprint), so the good backups are never pushed out by unchanged copies. Backups are written to a temporary file and then renamed, so an interrupted backup never replaces a complete one. If a backup fails, the app still closes, the reason is logged, and a message says the work itself is still saved. |
| FR-106 | MUST | **Import ("Bring in work from another computer…")**, from the project screen, Home, and Settings, reads a `.beanmachine` file (an export or a backup). The file's project is matched to a project on this computer by project id, then by name. **No match:** the project is created. **Match:** the file is merged into it ([FR-107](#fr-10-projects-backups-and-moving-work-between-computers-v11)), after an automatic backup of the local project labelled "before import". If the matched project is open, unsaved changes are handled first. The app then opens the imported project. |
| FR-107 | MUST | **Merge rules.** **Networks:** a network that only exists in the file is added. If both have it (same name), the histories are compared ([§6.5](#65-saved-network-nnetjson)). (a) If they are identical, the more recently saved copy is kept. (b) If one history continues the other (same training runs, tests and imports, plus more), the longer one is kept. (c) Otherwise the network changed on both computers: both are kept, and the incoming copy is renamed "<name> (other computer)", or "(other computer 2)" and so on. A local copy that is replaced moves to the project's trash. **Results CSVs:** rows are merged by file and header. Rows already present (an exact match) are skipped, and the rest are added in timestamp order. A file whose header differs goes to the next numbered file (`…-2.csv`), as in [FR-60](#fr-6-results--csv-export). **Detail exports:** copied if missing; a same-named file with different content gets a numbered name. **Datasets:** added if missing. If the id exists with different content, the incoming one gets a new id and the incoming networks that use it are updated. The trash in the file is ignored. |
| FR-108 | MUST | **Import summary.** After an import, a dialog lists what happened in plain words: networks added, updated, kept as "(other computer)" copies, and unchanged; results rows added; datasets added. |
| FR-109 | MUST | **Finding backups.** Settings shows the backups folder and has an **Open backups folder** button. The user guide explains how a grown-up can find the newest backup (in Finder or File Explorer) and email it. |
| FR-110 | SHOULD | Import refuses files that aren't Bean Machine archives, that were made by a newer app (higher `formatVersion`), or that are damaged (a fingerprint mismatch). Nothing changes, and a clear message is shown. |

---

## 4. Neural-network engine requirements

The current engine does not compile and cannot train (see [ARCHITECTURE §2](ARCHITECTURE.md#2-current-state-assessment)).
These requirements define "correct."

| ID | Pri | Requirement |
|---|---|---|
| EN-1 | MUST | Fully-connected feed-forward network with 0 or more hidden layers. |
| EN-2 | MUST | Hidden layers use **ReLU**. The output layer uses **softmax**, and the loss is **categorical cross-entropy**. |
| EN-3 | MUST | Weight initialization: **He-normal** for ReLU layers, **Xavier/Glorot** for the softmax layer. Biases start at 0. All randomness comes from one seeded RNG per training run. |
| EN-4 | MUST | Mini-batch SGD: gradients are averaged over the batch, and the last partial batch of each epoch is included. Weights update once per batch. |
| EN-5 | MUST | Activation, loss, initializer, and optimizer are **strategy interfaces** with registries keyed by a stable string id. Adding a new one does not require editing the network class. The ids are written to the save file. |
| EN-6 | MUST | A **numerical gradient check** (finite differences on a small network) agrees with backprop to a relative error of < 1e-5. It runs as an automated test. |
| EN-7 | MUST | The engine reports progress through a listener interface (batch, epoch, metrics) and checks a cancellation token between batches. It has **no** dependency on Swing, files, or the CLI. |
| EN-8 | MUST | Deterministic: the same seed, data, and settings give bit-identical weights on the same JVM. |
| EN-9 | MUST | Performance: one epoch of 784-64-64-10 on the 60,000-image MNIST training set takes ≤ 30 s on the development machine. |
| EN-10 | MUST | Numerical safety: if training produces NaN/Infinity, that trial stops and is recorded as **unstable** (with the epochs it finished), and the run moves on to the next trial ([FR-44](#fr-4-training)). The summary explains it in plain words, e.g. "Trial 2 became unstable: the numbers got too big for the network to learn. This often happens with very deep networks or a big learning rate." |

---

## 5. Data requirements

| ID | Pri | Requirement |
|---|---|---|
| DA-1 | MUST | The MNIST training (60,000) and test (10,000) sets are bundled in the app in their original compressed IDX format (~11 MB). They are **not committed to git**. A Gradle task downloads them from a configured mirror at build time and checks their SHA-256 checksums. |
| DA-2 | MUST | Pixel values are normalized to 0–1 (÷255). Labels are one-hot encoded. |
| DA-3 | MUST | Datasets carry metadata: name, role, number of samples, input size, number of classes, optional image width/height, and a source description. |
| DA-4 | MUST | The bundled MNIST data loads in ≤ 5 s and is cached in memory, so it is loaded only once per app session. |

---

## 6. File formats

All formats carry a version so they can be extended without breaking old files.

### 6.1 Results log CSV

The log lives in `workspace/results/`, with one pair of files per test dataset (e.g. `mnist-test_trials.csv`,
`mnist-test_runs.csv`). Splitting per dataset keeps the per-class columns consistent within each file.

**`<dataset>_trials.csv`**: one row per test.

```
timestamp, network_name, hidden_layers, layer_sizes, total_params, epochs, batch_size,
learning_rate, run_id, trial, trials_in_run, seed, outcome, train_seconds, test_dataset, test_images,
correct, incorrect, accuracy_pct, acc_class_0 … acc_class_9
```

- `layer_sizes` is written as e.g. `64|64|64`, or `none` for 0 hidden layers. Pipes avoid clashing with the comma separator.
- `trial` is `-` for a test run on its own.
- `outcome` is `completed`, `unstable` (the trial's training broke down; see EN-10), or `-` for a test on its own.
  An unstable row has empty test columns (`test_images` through the per-class columns).
- Percentages have 2 decimal places.

**`<dataset>_runs.csv`**: one row per finished experiment run (not cancelled ones). **This is the file to graph.**

```
timestamp, network_name, hidden_layers, layer_sizes, total_params, epochs, batch_size,
learning_rate, run_id, trials, completed_trials, unstable_trials, avg_accuracy_pct, min_accuracy_pct, max_accuracy_pct,
stdev_accuracy_pct, best_trial, avg_train_seconds
```

- The accuracy statistics, `best_trial`, and `avg_train_seconds` use completed trials only; they are empty if every trial was unstable.

### 6.2 Test detail CSV

`<network>_<run_id>_trial<k>_details.csv`, one row per misclassified image:

```
image_index, true_label, predicted_label, confidence_pct, prob_0 … prob_9
```

### 6.3 Learning curve CSV

`<network>_<run_id>_trial<k>_epochs.csv`:

```
epoch, train_loss, train_accuracy_pct, test_accuracy_pct, seconds
```

### 6.4 Weights & biases CSV

In long format, which is easy to read and to round-trip:

```
# ffnn-weights v1, structure=784-64-10
layer, neuron, input, value
1, 0, 0, 0.0123      ← weight from input 0 to neuron 0 of layer 1
1, 0, bias, 0.0      ← bias of neuron 0 of layer 1
…
```

Layer 1 is the first hidden layer (or the output layer if there are no hidden layers). The tag `ffnn-weights`
stays the same when the app is renamed, so files keep working; on import any `<name>-weights v1` tag is
accepted. Values are written at full precision, so importing a file gives back exactly the same network.

### 6.5 Saved network (`.nnet.json`)

The save file is JSON with `formatVersion` and a small `summary` first (name, hidden layer count and sizes,
structure, status, best accuracy, number of tests; the Open screen reads only this part), then `appVersion`,
`name`, `savedAt`, `structure` (input size, hidden sizes, output size, activation/loss/initializer ids),
`trainingSettings` (epochs, batch size, learning rate), `status` (`UNTRAINED` / `TRAINED` /
`NEEDS_RETRAINING` / `TRAINED_IMPORTED`), `weightsOrigin` (which run and trial the current weights came
from), `weights`, `biases`, and `history`. The history has two lists: `trainingRuns` (each trial's seed,
settings, per-epoch metrics, and outcome) and `tests` (each test's dataset, the run/trial whose weights
were tested, per-class counts, confusion matrix, and misclassifications with index, true and predicted
label, and probabilities). Tests are kept separate from runs because imported weights have no run.
Last comes `trainingDataset`, the id of the dataset the network learns from (FR-93); files without it
learn from the bundled MNIST training set. Unknown fields are ignored. Loading a file with a higher `formatVersion` shows a clear message instead of failing.
Saving writes to a temporary file and then renames it, so a crash cannot corrupt an existing file.

### 6.6 Project archive (`.beanmachine`)

Exports and backups use the same format: a ZIP file with the extension `.beanmachine`. It holds
`manifest.json` plus the project's `networks/`, `results/` (including `details/`), and `datasets/`
folders, with paths relative to the project. `trash/` is never included.
`manifest.json` holds `formatVersion` (1), `appVersion`, `kind` (`export` / `backup` / `before-import`),
`projectId` (a UUID from the project's `project.json`), `projectName`, `createdAt` (ISO-8601) and
`createdEpoch` (seconds), and `files`: each path with its size and SHA-256. `fingerprint` is the SHA-256 of
the sorted `path:sha256` lines. It tells "unchanged since the last backup" apart from a real change,
and it detects damage on import. Unknown fields are ignored. As with `.nnet.json`, fields are
only ever added.

---

## 7. UI / UX requirements

| ID | Pri | Requirement |
|---|---|---|
| UX-1 | MUST | Clean, uncluttered layout with FlatLaf (light by default). Large, clearly labelled primary buttons. At most one primary action per screen. |
| UX-2 | MUST | Every screen is usable at 1280×720 and resizes gracefully. |
| UX-3 | MUST | Every action is reachable by keyboard. Tab order is logical. The default button reacts to Enter. |
| UX-4 | MUST | Validate as the user types: invalid fields are highlighted with a short message next to them, and dialogs are not used for field errors. |
| UX-5 | MUST | No operation blocks the UI thread for more than 200 ms. Long work runs in the background with progress shown. |
| UX-6 | MUST | Destructive actions (replace, delete, retrain, import weights) always need a confirmation that names exactly what will be lost. |
| UX-7 | SHOULD | The app remembers the window size/position and the last opened network between sessions. |

---

## 8. Non-functional requirements

| ID | Pri | Requirement |
|---|---|---|
| NF-1 | MUST | Java 21. Gradle (wrapper committed). Dependencies are limited to FlatLaf, a JSON library (Gson or Jackson), and JUnit 5 / AssertJ for tests. Any other dependency needs approval. |
| NF-2 | MUST | Module boundaries as described in [ARCHITECTURE.md](ARCHITECTURE.md): the engine has no UI or I/O dependencies, and the GUI talks only to the service layer. |
| NF-3 | MUST | `./gradlew build` compiles and runs all tests on Linux, Windows, and macOS in GitHub Actions for every PR and every push to `main`. |
| NF-4 | MUST | Distribution: `./gradlew shadowJar` (or equivalent) produces one runnable jar. CI produces jpackage installers (`.deb`, `.msi`, `.dmg`) that bundle a Java runtime, so nothing needs to be preinstalled. |
| NF-5 | MUST | Test coverage: engine (math, gradient check, determinism, a learning sanity test on a small synthetic dataset), data loaders, persistence round-trip, CSV formats, and the service-layer workflows. The GUI is covered by a manual test checklist ([§11](#11-manual-acceptance-test-the-experiment-walkthrough)). |
| NF-6 | MUST | No data loss: atomic saves; results-log appends never truncate existing rows; a crash during training leaves the last saved network intact. |
| NF-7 | SHOULD | Code style: package-private by default; public APIs have Javadoc; no `System.exit` outside `main`. |

---

## 9. Configuration & naming

- `app.properties` (a classpath resource) holds `app.name` (**Bean Machine**), `app.id`
  (`bean-machine`, used for folder and installer names), and `app.version`. Every user-visible
  occurrence of the name reads from here. Renaming the app means editing this one file (plus the
  installer metadata, which Gradle reads from the same file).
- Default workspace: `~/Documents/<app.name>/`, or `~/<app.name>/` if there is no Documents folder.
  From v1.1 it contains `Projects/<project>/` (each with `project.json`, `networks/`, `results/`,
  `results/details/`, `datasets/`, `trash/`), `Backups/<project>/`, `Trash/` (deleted projects) and
  `logs/`. The bundled MNIST data lives inside the app, not in the workspace. **Move workspace**
  moves all of it.
- User preferences (workspace path, theme, font size, window bounds, last project) are stored
  through `java.util.prefs`, separately from the workspace. Per-project state (recent networks, last
  network) lives in the project's `project.json`, so it travels with the project.

---

## 10. Definition of Done

### 10.1 For each issue / PR

An issue is done when **all** of the following are true:

1. Every acceptance criterion in the issue is met and checked off.
2. The code is on a feature branch and merged by PR into the integration branch. The PR links the issue and the spec IDs it covers.
3. `./gradlew build` passes in CI on all three operating systems.
4. New logic has automated tests (UI-only changes are exempt but must update the manual checklist).
5. No new compiler warnings. No leftover TODOs without a linked issue.
6. User-visible text comes from the resource bundle, and tooltips are written at an elementary-school reading level.
7. Docs are updated if behaviour, formats, or architecture changed (SPEC, ARCHITECTURE, README, USER_GUIDE).

### 10.2 For the v1.0 release

v1.0 is done when:

1. Every **MUST** requirement in this spec is implemented and its issue closed.
2. The engine gradient check, determinism test, and MNIST accuracy check (default network ≥ 95%) pass.
3. The **experiment walkthrough** ([§11](#11-manual-acceptance-test-the-experiment-walkthrough)) is completed end to end on Linux and on at least one of Windows/macOS, using the installed app (not the IDE).
4. Installers for Linux, Windows, and macOS are attached to a GitHub Release, along with the runnable jar.
5. `README.md` (build/run/release for the developer) and `docs/USER_GUIDE.md` (illustrated, kid-friendly) are complete.
6. All SHOULD items are either done or have an open issue in a post-1.0 milestone.
7. The student has used the app for a real session, and any blocking feedback has been fixed or ticketed.

---

## 11. Manual acceptance test: the experiment walkthrough

1. Install the app from its installer on a machine with no Java installed, and launch it.
2. Create networks named `L0` … `L4` with 0, 1, 2, 3, 4 hidden layers × 64 neurons and default settings.
3. For each network, run **3 trials**. Check that progress, ETA, and cancel work (cancel once, then re-run).
4. Check that `results/mnist-test_runs.csv` has 5 rows and `…_trials.csv` has 15 rows, all with correct values.
5. Open `…_runs.csv` in Excel/LibreOffice and make a line chart of `hidden_layers` vs `avg_accuracy_pct` with no cleanup.
6. On `L2`, open **View mistakes**, filter for true digit 4, step through images with the arrow keys, then switch to **show correct**.
7. Export test details and the learning curve, and open both in Excel.
8. Use **Try It** to draw the digits 0–9. The network should guess most of them correctly.
9. Export the weights of `L1`, create a new 784-64-10 network, import them, and test it: accuracy must equal `L1`'s.
10. Close the app with unsaved changes and confirm the Save prompt. Reopen it and confirm the history is intact.
11. Rename the app in `app.properties`, rebuild, and confirm the window title and default workspace folder change.

---

## 12. Assumptions & open items

Assumptions made while writing this spec. Confirm or correct them during review.

| # | Assumption |
|---|---|
| A1 | Default hyper-parameters: 64 neurons/layer, 5 epochs, batch size 32, learning rate 0.1, 1 trial. These may be tuned during implementation if the ≥ 95% target needs it. |
| A2 | Hidden-layer limit is 0–20 and neurons per layer 1–1024. This is enough for the experiment to show a decline at higher depths. |
| A3 | The results log appends automatically (with a setting to turn it off), so the student can't forget to export. Detail and learning-curve exports are on demand. |
| A4 | Each trial tests on the selected test dataset (default: MNIST test). Test accuracy after every epoch is always recorded (it costs about 10% extra time). |
| A5 | Java packages move from `src.network.*` to a conventional base package (proposed `io.github.glw011.ffnn`) in a standard Gradle layout. This is name-independent, so it survives renaming the app. |
| A6 | `deprecated/NNp2.java` stays in the repository as a reference only and is not part of the build. |
| A7 | The current uncommitted work is snapshotted onto the `cc/dev` integration branch (created from `f36eb0a`) as the first roadmap step. See [ROADMAP.md](ROADMAP.md#branching). |
| A8 | Besides layer sizes and training settings, Advanced mode also gates seed entry, weights import/export, and custom dataset import, keeping the default screens simple for the student. Any of these can be moved back into the simple mode. |
| A9 | (v1.1) Backups stay on the same computer as the work. They protect against a damaged file or a mistake, not a lost disk. Exports to a USB stick or email cover that. Five backups per project at about 0.5 MB per network (compressed) is small enough to email (a 20-network project is about 10 MB). |
