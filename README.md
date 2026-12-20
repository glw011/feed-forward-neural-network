# feed-forward-neural-network

[![build](https://github.com/glw011/feed-forward-neural-network/actions/workflows/build.yml/badge.svg?branch=cc%2Fdev)](https://github.com/glw011/feed-forward-neural-network/actions/workflows/build.yml)

A desktop app called **Bean Machine** for designing, training, and testing simple
feed-forward neural networks on the [MNIST](https://en.wikipedia.org/wiki/MNIST_database)
handwritten-digit dataset.

It is built so elementary-school students can explore neural networks hands-on, with no
programming. Its main example experiment:

> **Does a neural network always get better at reading handwritten digits when it has more
> hidden layers? If not, where does it start getting worse?**

The app lets a student create networks with different numbers of hidden layers, train each one
several times (trials), test them on 10,000 images they have never seen, and export the
accuracy results as CSV files to graph in Excel.

| Document | What's in it |
|---|---|
| [docs/USER_GUIDE.md](docs/USER_GUIDE.md) | How to use the app and run the experiment (for students) |
| [docs/SPEC.md](docs/SPEC.md) | Requirements, file formats, definition of done |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Module design, extension points, threading, persistence |
| [docs/ROADMAP.md](docs/ROADMAP.md) | Delivery plan (Alpha → Beta → v1.0) and issue map |

---

## Prerequisites

- **JDK 21** (any distribution). If it isn't installed, Gradle downloads a matching JDK automatically.
- Nothing else: the Gradle wrapper (`./gradlew`) downloads Gradle and all libraries.

## Common commands

| Command | What it does |
|---|---|
| `./gradlew build` | Compile everything and run the fast tests |
| `./gradlew test` | Run the fast tests only |
| `./gradlew :engine:test` | Run one module's tests |
| `./gradlew slowTest` | Run slow tests: full MNIST training (about 15 s) |
| `./gradlew :gui:run` | Launch the app |
| `./gradlew :gui:fatJar` | Build one runnable jar in `gui/build/dist/` (start it with `java -jar <file>.jar`; needs Java 21) |
| `./gradlew :gui:jpackage` | Build an installer for this OS in `gui/build/installers/` (`.deb`, `.msi`, or `.dmg`), with Java included |

On Windows, use `gradlew.bat` instead of `./gradlew`.

## Module map

```
engine/  io.github.glw011.ffnn.engine   neural-network math & training (JDK only)
data/    io.github.glw011.ffnn.data     datasets and file readers (JDK only)
app/     io.github.glw011.ffnn.app      services: workspace, persistence, experiments, CSV export
gui/     io.github.glw011.ffnn.gui      Swing + FlatLaf user interface
cli/     io.github.glw011.ffnn.cli      legacy command-line menus, compile-only (FR-90)
deprecated/                             original single-file implementation, kept for reference only
```

Dependencies only point downward: `gui → app → engine, data`. The engine never touches files
or the UI. See [ARCHITECTURE.md](docs/ARCHITECTURE.md) for details and extension points.

## App name and version

The app's name, id, and version live in **one file**:
[`app/src/main/resources/app.properties`](app/src/main/resources/app.properties).
Changing `app.name` there renames the app everywhere. A test fails if the name is hard-coded anywhere else.

### Renaming the app

1. Edit [`app.properties`](app/src/main/resources/app.properties):
   - `app.name` is the name people see: window title, About screen, workspace folder, installer and menu names.
   - `app.id` is used for file names: lowercase letters, digits and dashes, e.g. `my-lab`.
2. Rebuild: `./gradlew build :gui:fatJar` (or `:gui:jpackage` for an installer).
3. Start the app and check that the window title and the workspace folder (`~/Documents/<app.name>/`) use the new name.

Note: an existing workspace keeps its old folder name. The app remembers its location, or you can move it from **Settings**.
The [user guide](docs/USER_GUIDE.md) mentions the name in its text, so update that too.

## Development workflow

```
main      ◄── PR at each milestone (merged by the repository owner)
cc/dev    ◄── one squash-merged PR per issue, after CI passes
cc/<issue#>-<slug>
```

1. Branch `cc/<issue#>-<short-slug>` from `cc/dev`.
2. Open a PR into `cc/dev` that references the issue.
3. CI (`.github/workflows/build.yml`) builds and tests on Linux, Windows, and macOS.
4. When CI is green, squash-merge into `cc/dev` and close the issue.
5. At each milestone, `cc/dev` is merged into `main` by the repository owner.

Commit messages use `type: description` (`feat`, `fix`, `refactor`, `test`, `docs`, `build`, `ci`).

## Making a release

Installers are built by CI ([`.github/workflows/release.yml`](.github/workflows/release.yml)), because each
one has to be made on its own OS.

1. Set `app.version` in [`app.properties`](app/src/main/resources/app.properties) (e.g. `0.2.0`) and merge to `main`.
2. Tag that commit on `main` and push the tag: `git tag -a v0.2.0-beta -m "v0.2.0-beta" && git push origin v0.2.0-beta`.
   The tag must match `app.version`; a suffix such as `-beta` is allowed and makes a pre-release.
3. The workflow builds and tests on Linux, Windows, and macOS, then makes the `.deb`, `.msi`, `.dmg`, and the
   runnable jar and attaches them to a new GitHub Release with generated notes.

Notes:

- The installers bundle their own Java runtime, so nothing needs to be installed first.
- **Windows:** the `.msi` installs for the current user, with no administrator rights needed.
- **Linux:** install with `sudo apt install ./bean-machine-<version>.deb`.
- **macOS:** the `.dmg` isn't signed, so the first time, right-click the app and choose **Open**.
  macOS also needs a version that doesn't start with 0, so 0.x installers report version 1.0 inside the app
  bundle; the file name still has the real version.
- Pull requests that change packaging build the installers too, without releasing anything.

## Data attribution

MNIST is by Yann LeCun, Corinna Cortes, and Christopher J.C. Burges, and is available under the
[Creative Commons Attribution-Share Alike 3.0](https://creativecommons.org/licenses/by-sa/3.0/) license.
The data files are downloaded at build time and are not stored in this repository.
