# Localica

Localica is an offline music player for Android with playlists and multiple queues. This repository rebuilds it from an empty tree on a UI system that knows nothing about music.

## Purpose

The app says what is on a screen. A skin decides how that looks, moves and responds. The UI system is the only part that knows both, so the same system can serve another app, and the same app can wear another skin.

Everything here follows from eight [principles](docs/principles.md). The demo app, [Localica Catalogue](docs/catalogue.md), shows plain controls, a long list and what opens over a page, in light and dark.

The work is cut into milestones, and each one is something to hold and judge before the next begins:

1. The catalogue with plain controls.
2. Things that open, and Back.
3. The glass skin, which can be switched to while the app runs.
4. Holding, reordering, selection, the focused view and pinching.
5. Localica's screens on made-up data.
6. The real library and player, then Last.fm.

## Usage

Read the four documents below before changing anything.

| Document                                     | What it settles                                          |
| -------------------------------------------- | -------------------------------------------------------- |
| [Principles](docs/principles.md)             | The eight principles and the rules that follow from them |
| [Coding specification](CODING.md)            | Structure, formatting, linting, comments and tests       |
| [Documentation guidelines](DOCUMENTATION.md) | Where documentation lives and how it is written          |
| [Contributor instructions](AGENTS.md)        | How a person or a coding agent works in this repository  |

Every change must pass the structure check. With Node 22 and the packages named in the structure workflow installed, run it from the root:

```sh
node .hull/hull.mjs check --base origin/main
```

[AGENTS.md](AGENTS.md) lists every check a change must pass.

## Interface

Each module has its own page under `docs/` that lists what the module offers.

| Module                                 | What it is                                                         |
| -------------------------------------- | ------------------------------------------------------------------ |
| [`ui_spec`](docs/ui_spec.md)           | The language an app describes a screen in                          |
| [`ui_skin`](docs/ui_skin.md)           | What a skin gives, and the recipes that follow                     |
| [`ui_renderer`](docs/ui_renderer.md)   | Shows a screen in a skin and reports what a finger did             |
| [`skin_android`](docs/skin_android.md) | The plain Android skin, in light and dark                          |
| [`skin_glass`](docs/skin_glass.md)     | The glass skin, so far in Inter and with glass for all that floats |
| [`catalogue`](docs/catalogue.md)       | The demo app                                                       |

## Dependencies

The structure check runs on the vendored scorer in `.hull/`, which is copied unchanged from the Hull project. Build versions are pinned in `gradle/libs.versions.toml`.

## Outputs

The structure check prints one receipt and passes or fails. The build produces the [catalogue APK](docs/catalogue.md#outputs).
