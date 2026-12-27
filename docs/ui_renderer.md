# Renderer

Shows a screen in a skin and reports what a finger did. It is the only part that knows both the [screen description](ui_spec.md) and the [skin contract](ui_skin.md), and one renderer serves every skin (P7.5 of the [principles](principles.md)).

## Purpose

`Renderer` fills the window with one scrolling page: the screen's title, then each group's title and elements. If a screen has a screen inside, that one is shown.

For now every element of the content is a row, also in a toolbar. A switch and a slider show only their words. The header and the tab bar are not shown.

| Contract line    | The page                                                                                                                     | A list                                                                                                                                                 |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Job              | Show a screen in a skin                                                                                                      | Show the elements of a group, however many                                                                                                             |
| Given            | A `Screen`, a `Skin` and what to call with an `Event`                                                                        | A `Group`                                                                                                                                              |
| Can be           | Light or dark, as the phone is set                                                                                           | Scrolled to any place                                                                                                                                  |
| Reports          | The events of its elements                                                                                                   | Nothing                                                                                                                                                |
| Always true      | Every color, also the answer to a touch, is the skin's for the phone's tone (P1.6). A change of tone keeps the scroll place  | A row is keyed by its id (P4.1). Elements are asked for only in view and, for their ids, a few hundred places around                                   |
| Relies on        | Compose: `isSystemInDarkTheme` follows the phone, `safeDrawing` is the space of the system bars, and a list's state is saved | Ids that are used once. Compose: a lazy list keeps its place by key and reads the keys of a few hundred places around it                               |
| How it is proven | By the types: a skin hands out only a `Shade`                                                                                | [`RendererTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/RendererTest.kt), a device test with a list of 50,000 |
| How it is judged | By eye on a phone: both looks, and the change between them                                                                   | By eye: the scrolling                                                                                                                                  |

| Contract line    | Words                                                                                            | An action                                                                                                                                         |
| ---------------- | ------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Show a title, a label, a subtitle or a detail                                                    | Show something to tap                                                                                                                             |
| Given            | The words and their `Lettering`                                                                  | An `Action`                                                                                                                                       |
| Can be           | One line or many                                                                                 | Switched on or off, in any role                                                                                                                   |
| Reports          | Nothing                                                                                          | `Tapped`, once, when the finger lifts inside it                                                                                                   |
| Always true      | All words are shown, on as many lines as they need, and read aloud. A title is read as a heading | Switched off or gone, a touch does nothing (P6.1). A finger that leaves it or scrolls reports nothing. It is read as one button, its icon never   |
| Relies on        | The app: a detail is a word or two, because the label gets the width it leaves                   | Compose: `clickable` reports a tap only if no one else took the finger, and is announced as disabled when it is. `painterResource` loads the icon |
| How it is proven | Not by a test                                                                                    | Not by a test                                                                                                                                     |
| How it is judged | By eye: the text styles                                                                          | By hand and by eye: the pressed look and the roles                                                                                                |

A row asks the skin for the recipe of its kind in a list and draws the recipe's parts. The recipe's material, shape, fill and flow are not used yet. Three things have no recipe:

| Thing              | Drawn with                         |
| ------------------ | ---------------------------------- |
| The page           | `materials.content`                |
| The screen's title | `text.largeTitle` in `colors.text` |
| A group's title    | `text.heading` in `colors.quiet`   |

When the description or the skin contract gains something, the compiler names each place the addition changes.

## Usage

An app keeps its state, describes it as a screen and answers each event with a new state:

```kotlin
setContent {
    var state by rememberSaveable { mutableStateOf(State()) }
    Renderer(catalogue(state), PlainSkin) { state = next(state, it) }
}
```

The [contributor instructions](../AGENTS.md#before-you-hand-in) say how to run the device test.

## Interface

| Name       | What it is                      |
| ---------- | ------------------------------- |
| `Renderer` | The one composable an app calls |

## Dependencies

- [`ui_spec`](ui_spec.md), for the screens it shows and the events it reports.
- [`ui_skin`](ui_skin.md), for the look.
- [`skin_android`](skin_android.md), only for the device test, which needs a skin to draw with.

## Outputs

An Android library. It draws the screen, reports events to the app and hands on `ui_skin`.
